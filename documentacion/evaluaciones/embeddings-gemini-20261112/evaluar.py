"""Evalúa embeddings de Gemini por API, sin cargar modelos locales ni usar bases."""

import argparse
import hashlib
import json
import math
import os
import platform
import time
import urllib.error
import urllib.request
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone
from pathlib import Path


def guardar(ruta, datos):
    ruta.write_text(
        json.dumps(datos, ensure_ascii=False, indent=2, allow_nan=False) + "\n",
        encoding="utf-8", newline="\n",
    )


def cargar_clave(ruta):
    clave = os.environ.get("GEMINI_API_KEY", "").strip()
    if not clave and ruta.exists():
        for linea in ruta.read_text(encoding="utf-8-sig").splitlines():
            nombre, separador, valor = linea.strip().partition("=")
            if separador and nombre == "GEMINI_API_KEY":
                clave = valor.strip().strip('"').strip("'")
    if not clave:
        raise RuntimeError("Falta GEMINI_API_KEY en el entorno o archivo indicado")
    return clave


def solicitar(url, clave, cuerpo=None):
    datos = None if cuerpo is None else json.dumps(cuerpo).encode("utf-8")
    cabeceras = {"x-goog-api-key": clave, "Content-Type": "application/json"}
    for intento in range(3):
        inicio = time.perf_counter()
        try:
            solicitud = urllib.request.Request(url, data=datos, headers=cabeceras)
            with urllib.request.urlopen(solicitud, timeout=45) as respuesta:
                return json.load(respuesta), time.perf_counter() - inicio
        except urllib.error.HTTPError as error:
            mensaje = error.read().decode("utf-8", errors="replace").replace(
                clave, "[REDACTADO]"
            )
            if error.code in (429, 500, 503) and intento < 2:
                print(f"HTTP {error.code}; reintento {intento + 1}", flush=True)
                time.sleep(5 * (intento + 1))
                continue
            raise RuntimeError(f"Gemini HTTP {error.code}: {mensaje[:3000]}") from None
        except urllib.error.URLError as error:
            raise RuntimeError(
                "Error de red con Gemini: " + str(error.reason).replace(clave, "[REDACTADO]")
            ) from None


def normalizar(vector):
    assert len(vector) == 768 and all(math.isfinite(v) for v in vector)
    norma = math.sqrt(sum(v * v for v in vector))
    assert norma > 0
    normalizado = [v / norma for v in vector]
    assert abs(sum(v * v for v in normalizado) - 1) < 1e-10
    return normalizado


def etiqueta(punto):
    p = punto["payload"]
    return f'{p["doc_id"]}:p{p["page"]}:f{p["chunk_index"]}'


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--entrada", type=Path, required=True)
    parser.add_argument("--salida", type=Path, required=True)
    parser.add_argument("--env", type=Path, required=True)
    args = parser.parse_args()
    clave = cargar_clave(args.env)
    entrada_bytes = args.entrada.read_bytes()
    entrada = json.loads(entrada_bytes.decode("utf-8"))
    puntos = sorted(entrada["puntos"], key=lambda p: p["id"])
    preguntas = entrada["preguntas"]
    assert len(puntos) == 55 and len({p["id"] for p in puntos}) == 55
    assert len(preguntas) == 2
    args.salida.mkdir(parents=True, exist_ok=True)
    modelo = "gemini-embedding-001"
    base = "https://generativelanguage.googleapis.com/v1beta/models/" + modelo
    configuracion = {
        "inicio_utc": datetime.now(timezone.utc).isoformat(),
        "modelo": modelo,
        "dimension": 768,
        "normalizacion": "L2 posterior a la respuesta, según la documentación de Google",
        "tarea_documentos": "RETRIEVAL_DOCUMENT",
        "tarea_preguntas": "RETRIEVAL_QUERY",
        "control_longitud": "countTokens por texto antes de generar embeddings",
        "k": 6, "umbral": 0.2, "filtro": None, "lote": 8,
        "python": platform.python_version(),
        "entrada_sha256": hashlib.sha256(entrada_bytes).hexdigest(),
        "script_sha256": hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
        "alcance": "Embeddings remotos y ranking exacto en memoria. Sin inferencia local, bases ni generación.",
        "criterio": (
            "Seguir los tres pasajes de Pavlovich del diagnóstico previo y leer "
            "los seis resultados. La presencia documental no implica pertinencia. "
            "Dos preguntas conocidas no constituyen una evaluación general. "
            "El umbral se conserva para comparación; su calibración depende del modelo."
        ),
    }
    guardar(args.salida / "configuracion.json", configuracion)
    modelo_api, _ = solicitar(base, clave)
    guardar(args.salida / "modelo-api.json", modelo_api)
    entradas = [
        {"id": p["id"], "texto": p["payload"]["text"], "tarea": "RETRIEVAL_DOCUMENT"}
        for p in puntos
    ] + [
        {"id": p["id"], "texto": p["pregunta"], "tarea": "RETRIEVAL_QUERY"}
        for p in preguntas
    ]
    def contar(entrada):
        cuerpo = {"contents": [{"parts": [{"text": entrada["texto"]}]}]}
        respuesta, _ = solicitar(base + ":countTokens", clave, cuerpo)
        return {"id": entrada["id"], "tokens": respuesta["totalTokens"]}

    with ThreadPoolExecutor(max_workers=4) as ejecutor:
        longitudes = list(ejecutor.map(contar, entradas))
    guardar(args.salida / "longitudes.json", longitudes)
    assert all(e["tokens"] <= modelo_api["inputTokenLimit"] for e in longitudes), (
        "Hay textos que exceden el límite del modelo; no se generan embeddings"
    )
    print("Gemini: longitudes verificadas para los 57 textos", flush=True)
    vectores = []
    llamadas = []
    for inicio in range(0, len(entradas), 8):
        lote = entradas[inicio: inicio + 8]
        cuerpo = {"requests": [
            {
                "model": "models/" + modelo,
                "content": {"parts": [{"text": e["texto"]}]},
                "taskType": e["tarea"],
                "outputDimensionality": 768,
            }
            for e in lote
        ]}
        numero = inicio // 8 + 1
        guardar(args.salida / f"lote-{numero:02d}-solicitud.json", cuerpo)
        respuesta, segundos = solicitar(base + ":batchEmbedContents", clave, cuerpo)
        guardar(args.salida / f"lote-{numero:02d}-respuesta.json", respuesta)
        embeddings = respuesta["embeddings"]
        assert len(embeddings) == len(lote), "Cantidad de embeddings incorrecta"
        vectores.extend(normalizar(e["values"]) for e in embeddings)
        llamadas.append({"lote": numero, "textos": len(lote), "segundos": segundos})
        print(f"Gemini: {len(vectores)}/57 textos vectorizados", flush=True)
    assert len(vectores) == 57
    guardar(args.salida / "vectores.json", {
        "orden_puntos": [p["id"] for p in puntos],
        "orden_preguntas": [p["id"] for p in preguntas],
        "vectores": vectores,
    })
    resultados = []
    for pregunta, consulta in zip(preguntas, vectores[55:]):
        puntuaciones = [sum(a*b for a, b in zip(v, consulta)) for v in vectores[:55]]
        orden = sorted(range(55), key=lambda i: (-puntuaciones[i], puntos[i]["id"]))
        ranking = [
            {
                "posicion": posicion, "id": puntos[i]["id"],
                "fragmento": etiqueta(puntos[i]),
                "doc_id": puntos[i]["payload"]["doc_id"],
                "coseno": puntuaciones[i],
            }
            for posicion, i in enumerate(orden, 1)
        ]
        seleccionados = [r for r in ranking if r["coseno"] >= 0.2][:6]
        resultados.append({
            "id_pregunta": pregunta["id"], "pregunta": pregunta["pregunta"],
            "ranking": ranking, "seleccionados": seleccionados,
            "documentos_presentes": dict(Counter(r["doc_id"] for r in seleccionados)),
            "pasajes_diagnostico_pavlovich": [
                r for r in ranking
                if r["fragmento"] in {
                    "sergei-pavlovich-perfil-tecnico-y-competitivo:p2:f1",
                    "sergei-pavlovich-perfil-tecnico-y-competitivo:p2:f3",
                    "sergei-pavlovich-perfil-tecnico-y-competitivo:p2:f4",
                }
            ],
        })
    guardar(args.salida / "resultados.json", {
        "consultas": resultados, "llamadas": llamadas,
        "entrada_conservada": args.entrada.read_bytes() == entrada_bytes,
        "fin_utc": datetime.now(timezone.utc).isoformat(),
    })
    print(json.dumps({
        "modelo": modelo, "dimension": 768,
        "consultas": [
            {
                "id": r["id_pregunta"],
                "top6": [p["fragmento"] for p in r["seleccionados"]],
                "posiciones_pavlovich": [
                    (p["fragmento"], p["posicion"]) for p in r["pasajes_diagnostico_pavlovich"]
                ],
            }
            for r in resultados
        ],
    }, ensure_ascii=True), flush=True)


if __name__ == "__main__":
    main()
