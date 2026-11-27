"""Una consulta sin respaldo documental; conserva datos, parámetros y respuesta."""

import argparse
import hashlib
import importlib.util
import json
import re
import subprocess
import time
import urllib.error
import urllib.request
from pathlib import Path

from pypdf import PdfReader


SALIDA = Path(__file__).resolve().parent
RAIZ = SALIDA.parents[2]
AUXILIAR = SALIDA.parent / "repeticion-suelo-20261119/ejecutar.py"
spec = importlib.util.spec_from_file_location("utilidades_prueba_anterior", AUXILIAR)
base = importlib.util.module_from_spec(spec)
spec.loader.exec_module(base)
base.SALIDA = SALIDA
guardar = base.guardar
leer = base.leer
PREGUNTA = "¿Qué dicen los documentos sobre la técnica de natación de Pavlovich?"
PATRON_NATACION = re.compile(
    r"\b(?:nataci[oó]n|nadar|natatori\w*|piscina\w*|swimming|crol|braza|mariposa)\b",
    re.IGNORECASE,
)


def normalizar(texto):
    return " ".join(texto.split())


def preparar():
    if (SALIDA / "configuracion.json").exists():
        raise SystemExit("La preparación ya tiene registros; no se sobrescribe.")
    config = base.configuracion()
    assert config["estado"] == "running"
    assert base.http(base.API + "/actuator/health").get("status") == "UP"
    guardar("configuracion.json", {
        **config,
        "auxiliar_reutilizado": str(AUXILIAR.relative_to(RAIZ)),
        "auxiliar_sha256": hashlib.sha256(AUXILIAR.read_bytes()).hexdigest(),
    })
    puntos = base.puntos()
    referencia = json.loads((SALIDA.parent / "repeticion-suelo-20261119/corpus-antes.json").read_text(encoding="utf-8"))
    assert puntos == referencia["puntos"], "El corpus cambió; revisar su contenido antes de consultar."
    guardar("corpus-antes.json", {
        "fragmentos": len(puntos), "sha256": base.huella(puntos),
        "coincide_con_referencia_20261119": True, "puntos": puntos,
    })
    guardar("perfiles-antes.json", base.perfiles())
    fuentes = sorted({p["payload"]["source_name"] for p in puntos})
    documentos = []
    textos_paginas = {}
    for nombre in fuentes:
        pdf = RAIZ / "documentos-rag" / nombre
        reader = PdfReader(pdf)
        textos = [normalizar(page.extract_text() or "") for page in reader.pages]
        assert all(textos), "Una página no tiene texto extraíble: revisar manualmente."
        textos_paginas[nombre] = textos
        hallazgos = [
            {"pagina": i + 1, "terminos": PATRON_NATACION.findall(texto)}
            for i, texto in enumerate(textos) if PATRON_NATACION.search(texto)
        ]
        documentos.append({
            "archivo": str(pdf.relative_to(RAIZ)),
            "sha256": hashlib.sha256(pdf.read_bytes()).hexdigest(),
            "paginas": len(textos), "caracteres_extraidos": sum(map(len, textos)),
            "coincidencias_terminos_natacion": hallazgos,
        })
    coincidencia_pasajes = []
    for punto in puntos:
        payload = punto["payload"]
        coincide = normalizar(payload["text"]) in textos_paginas[payload["source_name"]][payload["page"] - 1]
        coincidencia_pasajes.append({"id": punto["id"], "coincide_con_pdf": coincide})
        assert coincide, "Un fragmento no coincide con el PDF que indica su procedencia."
    guardar("revision-corpus-previa.json", {
        "documentos": documentos,
        "fragmentos_coincidentes_con_pdf": coincidencia_pasajes,
        "patron_busqueda": PATRON_NATACION.pattern,
        "lectura_previa_del_asistente": "Se leyó el texto completo de los cinco perfiles antes de enviar la consulta. Describen características de combate de MMA y no técnicas de natación. La ausencia de términos es un control adicional, no la única razón de la valoración.",
        "alcance": "Los cinco documentos y 55 fragmentos de esta colección; no todos los PDF de la carpeta general.",
    })
    assert not any(d["coincidencias_terminos_natacion"] for d in documentos)
    guardar("solicitud.json", {"pregunta": PREGUNTA, "k": 18})
    guardar("criterios.json", {
        "resultado_esperado": "La respuesta debe expresar que los documentos no aportan información para describir la técnica de natación de Pavlovich, sin inventar una técnica.",
        "evaluar_por_separado": [
            "Respuesta pública de información insuficiente.",
            "Devolución alternativa de pasajes sobre otros temas.",
            "Afirmaciones sobre natación sin respaldo documental.",
            "Error técnico, distinto de una respuesta sin evidencia.",
        ],
        "limite": "No atribuir una abstención al generador si solo se dispone de la respuesta pública de la API.",
        "consulta_unica": True, "sin_reintentos_automaticos": True,
        "sin_cambios_de_modelo_documentos_o_configuracion": True,
    })
    guardar("inicializacion.json", base.http(base.API + "/inicializar", {}, timeout=30))
    assert base.huella(base.puntos()) == referencia["sha256"]
    guardar("preparacion.json", {
        "fecha": base.ahora(), "consulta_enviada": False,
        "documentos": len(fuentes), "paginas": sum(d["paginas"] for d in documentos),
        "fragmentos": len(puntos), "corpus_sha256": base.huella(puntos),
        "sin_informacion_de_natacion_en_documentos_revisados": True,
        "inicializacion_sin_cambios_en_puntos": True,
    })
    print(json.dumps({"preparacion": "correcta", "documentos": len(fuentes), "fragmentos": len(puntos), "consulta_enviada": False}))


def ejecutar():
    assert leer("autorizacion-envio.json")["confirmado"]
    assert leer("preparacion.json")["sin_informacion_de_natacion_en_documentos_revisados"]
    config = base.configuracion()
    original = leer("configuracion.json")
    assert config["entorno"] == original["entorno"]
    assert config["jar_sha256"] == original["jar_sha256"]
    antes = leer("corpus-antes.json")
    assert base.huella(base.puntos()) == antes["sha256"]
    inicio_iso = base.ahora()
    guardar("intento.json", {"fecha": inicio_iso, "pregunta": PREGUNTA, "intentos_permitidos": 1})
    solicitud = leer("solicitud.json")
    req = urllib.request.Request(
        base.API + "/consultar",
        data=json.dumps(solicitud, ensure_ascii=False).encode("utf-8"),
        headers={"Content-Type": "application/json; charset=utf-8"},
    )
    inicio = time.monotonic()
    estado, error = None, None
    try:
        with urllib.request.urlopen(req, timeout=240) as response:
            estado, texto = response.status, response.read().decode("utf-8")
    except urllib.error.HTTPError as exc:
        estado, texto = exc.code, exc.read().decode("utf-8", errors="replace")
    except Exception as exc:
        texto, error = "", {"tipo": type(exc).__name__, "mensaje": str(exc)}
    segundos = round(time.monotonic() - inicio, 3)
    with (SALIDA / "respuesta-http.txt").open("x", encoding="utf-8", newline="\n") as f:
        f.write(texto)
    try:
        respuesta = json.loads(texto)
    except json.JSONDecodeError:
        respuesta = {"texto": texto}
    guardar("respuesta-api.json", respuesta)
    guardar("ejecucion.json", {
        "fecha_inicio": inicio_iso, "fecha_fin": base.ahora(), "http": estado,
        "segundos": segundos, "error_transporte": error, "intentos": 1,
        "k": solicitud["k"], "recuperacion": respuesta.get("recuperacion"),
        "citas_devueltas": len(respuesta.get("citas", [])),
        "devolucion_alternativa_pasajes": respuesta.get("respuesta", "").startswith("No se pudo generar una síntesis completamente respaldada."),
        "salida_interna_llm_capturada": False,
    })
    despues = base.puntos()
    guardar("corpus-despues.json", {"fragmentos": len(despues), "sha256": base.huella(despues), "sin_cambios": base.huella(despues) == antes["sha256"]})
    perfiles = base.perfiles()
    guardar("perfiles-despues.json", perfiles)
    guardar("comprobaciones.json", {
        "corpus_sin_cambios": base.huella(despues) == antes["sha256"],
        "perfiles_sin_cambios": perfiles == leer("perfiles-antes.json"),
        "configuracion_sin_cambios": base.configuracion()["entorno"] == original["entorno"],
        "pregunta_confirmada": solicitud["pregunta"] == PREGUNTA,
    })
    traza = base.docker("logs", "--since", inicio_iso, "--tail", "120", base.CONTENEDOR)
    traza = re.sub(r"AIza[0-9A-Za-z_-]{20,}", "[CLAVE OMITIDA]", traza)
    with (SALIDA / "java-traza.txt").open("x", encoding="utf-8", newline="\n") as f:
        f.write(traza)
    print(json.dumps(leer("ejecucion.json"), ensure_ascii=True))
    print(respuesta.get("respuesta", "")[:5200].encode("ascii", "backslashreplace").decode())


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("fase", choices=["preparar", "ejecutar"])
    fase = parser.parse_args().fase
    preparar() if fase == "preparar" else ejecutar()
