"""Comparación aislada de dos embeddings sobre la copia documental conservada.

No consulta ni modifica bases de datos y no ejecuta clasificación o generación.
Ejecutar con las bibliotecas de la imagen vectorial del proyecto.
"""

import argparse
import hashlib
import importlib.metadata
import json
import platform
import time
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path

import numpy as np
import torch
from sentence_transformers import SentenceTransformer


def guardar(ruta, contenido):
    ruta.write_text(
        json.dumps(contenido, ensure_ascii=False, indent=2, allow_nan=False) + "\n",
        encoding="utf-8",
        newline="\n",
    )


def etiqueta(punto):
    p = punto["payload"]
    return f'{p["doc_id"]}:p{p["page"]}:f{p["chunk_index"]}'


def evaluar(modelo, puntos, preguntas, configuracion):
    textos = [p["payload"]["text"] for p in puntos]
    entradas = textos + [p["pregunta"] for p in preguntas]
    tokens = modelo.tokenizer(
        entradas, add_special_tokens=True, truncation=False, padding=False,
        verbose=False,
    )["input_ids"]
    longitudes = [len(t) for t in tokens]
    limite = modelo.max_seq_length
    inicio = time.perf_counter()
    vectores = modelo.encode(
        entradas,
        batch_size=8,
        normalize_embeddings=True,
        convert_to_numpy=True,
        show_progress_bar=False,
    )
    duracion = time.perf_counter() - inicio
    assert vectores.shape == (57, 384), vectores.shape
    assert np.isfinite(vectores).all(), "Vectores no finitos"
    assert np.allclose(np.linalg.norm(vectores, axis=1), 1, atol=1e-5)
    documentos, consultas = vectores[:55], vectores[55:]
    resultados = []
    for pregunta, consulta in zip(preguntas, consultas):
        puntuaciones = documentos @ consulta
        orden = sorted(
            range(len(puntos)),
            key=lambda i: (-float(puntuaciones[i]), puntos[i]["id"]),
        )
        ranking = [
            {
                "posicion": posicion,
                "id": puntos[i]["id"],
                "fragmento": etiqueta(puntos[i]),
                "doc_id": puntos[i]["payload"]["doc_id"],
                "coseno": float(puntuaciones[i]),
            }
            for posicion, i in enumerate(orden, 1)
        ]
        seleccionados = [
            r for r in ranking if r["coseno"] >= configuracion["umbral"]
        ][: configuracion["k"]]
        resultados.append(
            {
                "id_pregunta": pregunta["id"],
                "pregunta": pregunta["pregunta"],
                "ranking": ranking,
                "seleccionados": seleccionados,
                "documentos_presentes": dict(
                    Counter(r["doc_id"] for r in seleccionados)
                ),
                "pasajes_diagnostico_pavlovich": [
                    r
                    for r in ranking
                    if r["fragmento"]
                    in configuracion["pasajes_diagnostico_pavlovich"]
                ],
            }
        )
    return (
        {
            "dimension": documentos.shape[1],
            "max_seq_length": limite,
            "normalizacion": True,
            "lote": 8,
            "tiempo_encode_57_textos_segundos": duracion,
            "fragmentos_truncados": sum(n > limite for n in longitudes[:55]),
            "preguntas_truncadas": sum(n > limite for n in longitudes[55:]),
            "longitudes": [
                {
                    "id": etiqueta(puntos[i]) if i < 55 else preguntas[i - 55]["id"],
                    "tokens_con_especiales": n,
                    "truncado": n > limite,
                }
                for i, n in enumerate(longitudes)
            ],
            "consultas": resultados,
        },
        vectores,
    )


def main():
    argumentos = argparse.ArgumentParser()
    argumentos.add_argument("--salida", type=Path, required=True)
    argumentos.add_argument("--cache", type=Path, required=True)
    args = argumentos.parse_args()
    entrada_ruta = args.salida / "entrada.json"
    huella_inicial = hashlib.sha256(entrada_ruta.read_bytes()).hexdigest()
    entrada = json.loads(entrada_ruta.read_text(encoding="utf-8"))
    puntos = sorted(entrada["puntos"], key=lambda p: p["id"])
    assert len(puntos) == 55 and len({p["id"] for p in puntos}) == 55
    assert len(entrada["preguntas"]) == 2
    anteriores = np.asarray([p["vector"] for p in puntos], dtype=np.float32)
    assert anteriores.shape == (55, 384) and np.isfinite(anteriores).all()
    torch.set_num_threads(4)
    configuracion = {
        "inicio_utc": datetime.now(timezone.utc).isoformat(),
        "imagen": "sha256:84d291cb10958d05b5fb27b002752a015a31a578ac1225414bc543162d13f3c1",
        "python": platform.python_version(),
        "bibliotecas": {
            p: importlib.metadata.version(p)
            for p in ("torch", "sentence-transformers", "transformers", "numpy")
        },
        "hilos_torch": torch.get_num_threads(),
        "entrada_sha256": huella_inicial,
        "script_sha256": hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
        "k": 6,
        "umbral": 0.2,
        "filtro": None,
        "metodo": "Coseno exacto con vectores normalizados; sin Qdrant ni LLM.",
        "criterio": (
            "Comparación exploratoria de dos preguntas conocidas. Registrar rankings, "
            "pasajes pertinentes del diagnóstico previo, presencia documental y "
            "truncamiento. No hay etiquetado exhaustivo ni métrica global de calidad. "
            "El umbral se mantiene como control; su calibración puede variar por modelo."
        ),
        "pasajes_diagnostico_pavlovich": [
            "sergei-pavlovich-perfil-tecnico-y-competitivo:p2:f1",
            "sergei-pavlovich-perfil-tecnico-y-competitivo:p2:f3",
            "sergei-pavlovich-perfil-tecnico-y-competitivo:p2:f4",
        ],
        "modelos": [
            {
                "alias": "actual",
                "nombre": "sentence-transformers/all-MiniLM-L6-v2",
                "revision": "1110a243fdf4706b3f48f1d95db1a4f5529b4d41",
            },
            {
                "alias": "multilingue",
                "nombre": "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2",
                "revision": "e8f8c211226b894fcb81acc59f3b34ba3efd5f42",
            },
        ],
    }
    guardar(args.salida / "configuracion.json", configuracion)
    for especificacion in configuracion["modelos"]:
        alias = especificacion["alias"]
        print(f"Cargando {alias}: {especificacion['nombre']}", flush=True)
        inicio = time.perf_counter()
        opciones = (
            {"local_files_only": True}
            if alias == "actual"
            else {"cache_folder": str(args.cache)}
        )
        modelo = SentenceTransformer(
            especificacion["nombre"],
            revision=especificacion["revision"],
            device="cpu",
            **opciones,
        )
        carga_segundos = time.perf_counter() - inicio
        resultado, vectores = evaluar(
            modelo, puntos, entrada["preguntas"], configuracion
        )
        resultado["modelo"] = especificacion
        resultado["tiempo_carga_incluida_descarga_segundos"] = carga_segundos
        if alias == "actual":
            resultado["diferencia_maxima_vectores_indice_anterior"] = float(
                np.max(np.abs(vectores[:55] - anteriores))
            )
            suelo = next(
                c for c in resultado["consultas"] if c["id_pregunta"] == "suelo"
            )
            resultado["reproduce_top6_diagnostico_anterior"] = (
                [r["id"] for r in suelo["seleccionados"]]
                == entrada["top6_suelo_anterior"]
            )
            assert resultado["reproduce_top6_diagnostico_anterior"], (
                "La base no reproduce los seis puntos del diagnóstico anterior"
            )
            assert resultado["diferencia_maxima_vectores_indice_anterior"] < 1e-4
        guardar(args.salida / f"{alias}.json", resultado)
        guardar(
            args.salida / f"vectores-{alias}.json",
            {
                "orden_puntos": [p["id"] for p in puntos],
                "orden_preguntas": [p["id"] for p in entrada["preguntas"]],
                "vectores": vectores.tolist(),
            },
        )
        print(
            json.dumps(
                {
                    "modelo": alias,
                    "fragmentos_truncados": resultado["fragmentos_truncados"],
                    "tiempo_encode_segundos": resultado[
                        "tiempo_encode_57_textos_segundos"
                    ],
                    "consultas": [
                        {
                            "id": c["id_pregunta"],
                            "top6": [r["fragmento"] for r in c["seleccionados"]],
                            "posiciones_pavlovich": [
                                (r["fragmento"], r["posicion"])
                                for r in c["pasajes_diagnostico_pavlovich"]
                            ],
                        }
                        for c in resultado["consultas"]
                    ],
                },
                ensure_ascii=False,
            ),
            flush=True,
        )
        del modelo
    assert hashlib.sha256(entrada_ruta.read_bytes()).hexdigest() == huella_inicial
    guardar(
        args.salida / "comprobaciones.json",
        {
            "entrada_conservada": True,
            "dimension_y_normalizacion_verificadas": True,
            "base_reproduce_diagnostico_previo": True,
            "base_reproduce_vectores_previos_tolerancia_1e-4": True,
            "fin_utc": datetime.now(timezone.utc).isoformat(),
        },
    )


if __name__ == "__main__":
    main()
