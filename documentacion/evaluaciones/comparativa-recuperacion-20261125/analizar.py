"""Revisa los registros locales. No consulta modelos, servicios ni bases de datos."""

import ast
import hashlib
import json
import re
import unicodedata
from collections import Counter
from pathlib import Path

from pypdf import PdfReader

SALIDA = Path(__file__).resolve().parent
RAIZ = SALIDA.parents[2]
MODOS = ("vectorial", "bm25", "hibrida")
CASOS = ("suelo", "natacion")
INSUFICIENTE = "No hay información suficiente en los documentos proporcionados."


def leer(ruta):
    return json.loads((SALIDA / ruta).read_text(encoding="utf-8"))


def normalizar(texto):
    return re.sub(r"\s+", "", unicodedata.normalize("NFKC", texto)).casefold()


def sha(ruta):
    return hashlib.sha256(ruta.read_bytes()).hexdigest()


def referencia(c):
    return {
        k: c[k]
        for k in ("id", "id_punto", "id_documento", "pagina", "indice_fragmento")
    }


def analizar():
    configuracion = leer("configuracion.json")
    corpus = leer("corpus-antes.json")
    puntos = {str(p["id"]): p for p in corpus["puntos"]}
    huella = hashlib.sha256(json.dumps(
        corpus["puntos"], ensure_ascii=False, sort_keys=True, separators=(",", ":")
    ).encode("utf-8")).hexdigest()
    assert huella == corpus["sha256"] == configuracion["corpus_sha256"]
    assert len(puntos) == 55

    paginas, documentos = {}, []
    terminos = re.compile(r"nataci\w*|natato\w*|nadar|nadando|nado|piscin\w*|swimm\w*")
    for doc in leer("documentos-verificados.json"):
        ruta = RAIZ / doc["archivo"]
        assert sha(ruta) == doc["sha256"]
        textos = [p.extract_text() or "" for p in PdfReader(ruta).pages]
        assert len(textos) == doc["paginas"]
        paginas[ruta.name] = [normalizar(t) for t in textos]
        plano = unicodedata.normalize("NFKD", "\n".join(textos)).casefold()
        plano = "".join(c for c in plano if not unicodedata.combining(c))
        documentos.append({
            "archivo": doc["archivo"], "sha256_coincide": True,
            "paginas": len(textos), "terminos_natacion": terminos.findall(plano),
        })
    for p in puntos.values():
        carga = p["payload"]
        assert normalizar(carga["text"]) in paginas[carga["source_name"]][carga["page"] - 1]

    ejemplos = {
        "topuria_grappling_ofensivo": ("topuria-prueba", 1, 1),
        "topuria_transicion_pie_suelo": ("topuria-prueba", 2, 3),
        "topuria_derribos_control_continuacion": ("topuria-prueba", 2, 4),
        "pavlovich_poco_grappling_ofensivo": ("sergei-pavlovich-perfil-tecnico-y-competitivo", 2, 1),
        "pavlovich_regresar_de_pie": ("sergei-pavlovich-perfil-tecnico-y-competitivo", 2, 4),
    }
    resultados, plantillas, clasificadores = [], {c: [] for c in CASOS}, {c: [] for c in CASOS}
    citas_comprobadas, contextos_comprobados = 0, 0
    for modo in MODOS:
        instancia = leer(f"{modo}/instancia.json")
        esperado = {**configuracion["entorno_base_sin_secretos"],
                    "RAG_MODO_RECUPERACION": configuracion["modos"][modo]}
        assert instancia["entorno_sin_secretos"] == esperado
        assert instancia["imagen"] == configuracion["imagen_runtime_comun"]
        log = (SALIDA / modo / "java-traza.txt").read_text(encoding="utf-8")
        tipos = re.findall(r"Tipo de consulta: (\w+)", log)
        assert tipos == ["SEMANTICA", "SEMANTICA"]
        for caso in CASOS:
            registro = leer(f"{modo}/{caso}-ejecucion.json")
            solicitud = leer(f"{modo}/{caso}-solicitud.json")
            assert solicitud == {"pregunta": configuracion["preguntas"][caso], "k": 18}
            assert registro["intentos"] == 1
            contexto = leer(f"{modo}/{caso}-contexto.json")
            api = leer(f"{modo}/{caso}-respuesta-api.json")
            assert len(contexto) == 18
            assert len({c["id_punto"] for c in contexto}) == 18
            for c in contexto:
                carga = puntos[c["id_punto"]]["payload"]
                assert c["id_documento"] == carga["doc_id"]
                assert c["pagina"] == carga["page"]
                assert c["indice_fragmento"] == carga["chunk_index"]
                assert c["nombre_fuente"] == carga["source_name"]
                assert c["texto"] == carga["text"]
                contextos_comprobados += 1
            por_id = {c["id"]: c for c in contexto}
            for cita in api.get("citas", []):
                c = por_id[cita["id"]]
                for campo in ("id_punto", "id_documento", "nombre_fuente", "pagina", "indice_fragmento", "texto"):
                    assert cita[campo] == c[campo]
                carga = puntos[c["id_punto"]]["payload"]
                assert cita["caracter_inicio"] == carga["char_start"]
                assert cita["caracter_fin"] == carga["char_end"]
                assert cita["localizador"] == f"{c['id_documento']}:p{c['pagina']}:f{c['indice_fragmento']}"
                citas_comprobadas += 1
            llamadas = registro["llamadas_modelo"]
            assert [c["tipo"] for c in llamadas] == ["clasificacion", "generacion"]
            for llamada in llamadas:
                assert sha(SALIDA / llamada["instruccion"]) == llamada["instruccion_sha256"]
            clasificador, generador = llamadas
            clasificadores[caso].append((SALIDA / clasificador["instruccion"]).read_text(encoding="utf-8"))
            instruccion = (SALIDA / generador["instruccion"]).read_text(encoding="utf-8")
            prefijo, contenido = instruccion.split("CONTEXTO:\n", 1)
            _, sufijo = contenido.rsplit("\nRespuesta:", 1)
            plantillas[caso].append(prefijo + "CONTEXTO:\n<FRAGMENTOS>\nRespuesta:" + sufijo)
            if generador["respuesta"] is not None:
                crudo = (SALIDA / generador["respuesta"]).read_text(encoding="utf-8").strip()
                assert crudo == registro["salida_original_generador"] == INSUFICIENTE
                validador = leer(f"{modo}/{caso}-validacion.json")
                assert not validador["verificable_segun_codigo"]
                assert validador["texto_aceptado"] == ""
                assert registro["http"] == 200 and registro["devolucion_alternativa_pasajes"]
                assert len(api["citas"]) == 18
                refs = re.findall(r"\[(C\d+)\]", api["respuesta"])
                assert refs == list(por_id)
            else:
                assert registro["http"] == 503
                assert api["codigo"] == "DEPENDENCIA_NO_DISPONIBLE"
                assert api["mensaje"] == "Gemini respondió con estado HTTP 503"
            cobertura = {}
            if caso == "suelo":
                for etiqueta, ubicacion in ejemplos.items():
                    cobertura[etiqueta] = [referencia(c) for c in contexto
                        if (c["id_documento"], c["pagina"], c["indice_fragmento"]) == ubicacion]
            conteo = Counter(c["id_documento"] for c in contexto)
            resultados.append({
                "modalidad": modo, "caso": caso, "http": registro["http"],
                "segundos_http": registro["segundos_http"], "ruta_efectiva": "SEMANTICA",
                "clasificacion_con_fallo_503": clasificador["respuesta"] is None,
                "fragmentos_topuria": conteo["topuria-prueba"],
                "fragmentos_pavlovich": conteo["sergei-pavlovich-perfil-tecnico-y-competitivo"],
                "fragmentos_otros": sum(v for k, v in conteo.items()
                    if k not in {"topuria-prueba", "sergei-pavlovich-perfil-tecnico-y-competitivo"}),
                "generacion": "abstencion_literal" if generador["respuesta"] else "sin_respuesta_503",
                "salida_api": "pasajes_con_18_citas" if registro["http"] == 200 else "error_503",
                "ejemplos_evidencia_suelo": cobertura,
            })
    assert all(len(set(v)) == 1 for v in plantillas.values())
    assert all(len(set(v)) == 1 for v in clasificadores.values())
    assert contextos_comprobados == 108 and citas_comprobadas == 72
    assert len(list(SALIDA.glob("*/*-intento.json"))) == 6
    instrucciones = list(SALIDA.glob("*/capturas/*-instruccion.txt"))
    respuestas = list(SALIDA.glob("*/capturas/*-respuesta.txt"))
    assert len(instrucciones) == 12 and len(respuestas) == 9
    for ruta in SALIDA.glob("*.py"):
        ast.parse(ruta.read_text(encoding="utf-8"), filename=str(ruta))
    informe = {
        "tipo": "Comprobación local de artefactos; sin llamadas externas ni correcciones de la aplicación.",
        "corpus_sha256": huella,
        "documentos": documentos,
        "fragmentos_corpus_coinciden_con_pdf": len(puntos),
        "ocurrencias_contexto_coinciden_con_corpus": contextos_comprobados,
        "citas_api_coinciden_con_contexto_y_procedencia": citas_comprobadas,
        "parametros_comunes_e_imagen_iguales": True,
        "plantilla_generacion_igual_por_pregunta": True,
        "instruccion_clasificacion_igual_por_pregunta": True,
        "ruta_efectiva_semantica_en_las_seis": True,
        "consultas_api": 6, "llamadas_puerto_modelo": len(instrucciones),
        "respuestas_puerto_modelo_capturadas": len(respuestas),
        "fallos_modelo": {"clasificacion_503": 1, "generacion_503": 2},
        "metodo_revision_ejemplos": "Identificación por documento, página y fragmento de cinco pasajes concretos; no es un etiquetado exhaustivo de relevancia.",
        "resultados": resultados,
    }
    (SALIDA / "revision-local.json").write_text(
        json.dumps(informe, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n"
    )
    print(json.dumps({
        "consultas": 6, "contextos_comprobados": contextos_comprobados,
        "citas_comprobadas": citas_comprobadas, "fragmentos_verificados_pdf": len(puntos),
        "resultados": resultados,
    }, ensure_ascii=False))


if __name__ == "__main__":
    analizar()
