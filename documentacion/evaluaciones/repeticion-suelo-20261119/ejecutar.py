"""Repite una sola consulta en la API existente y conserva sus entradas y salidas."""

import argparse
import hashlib
import json
import re
import subprocess
import time
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path


SALIDA = Path(__file__).resolve().parent
RAIZ = SALIDA.parents[2]
CONTENEDOR = "rag-mma-java-api-1"
API = "http://localhost:8080"
QDRANT = "http://localhost:6333"
PREGUNTA = "¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?"
ENTORNO_PERMITIDO = {
    "RAG_PROVEEDOR_LLM", "GEMINI_MODEL", "RAG_MODO_RECUPERACION",
    "RAG_LIMITE_VECTORIAL", "RAG_LIMITE_LEXICO", "RAG_CONSTANTE_RRF",
    "RAG_BM25_SATURACION", "RAG_BM25_NORMALIZACION",
    "QDRANT_COLECCION", "QDRANT_DIMENSIONES", "QDRANT_DISTANCIA",
    "QDRANT_UMBRAL_PUNTUACION", "SPRING_JPA_HIBERNATE_DDL_AUTO",
}


def ahora():
    return datetime.now(timezone(timedelta(hours=-3))).isoformat()


def guardar(nombre, datos):
    destino = SALIDA / nombre
    with destino.open("x", encoding="utf-8", newline="\n") as archivo:
        archivo.write(json.dumps(datos, ensure_ascii=False, indent=2) + "\n")


def leer(nombre):
    return json.loads((SALIDA / nombre).read_text(encoding="utf-8"))


def huella(datos):
    return hashlib.sha256(json.dumps(
        datos, ensure_ascii=False, sort_keys=True, separators=(",", ":")
    ).encode("utf-8")).hexdigest()


def http(url, cuerpo=None, timeout=15):
    datos = None if cuerpo is None else json.dumps(cuerpo, ensure_ascii=False).encode("utf-8")
    solicitud = urllib.request.Request(
        url, data=datos, headers={"Content-Type": "application/json; charset=utf-8"}
    )
    with urllib.request.urlopen(solicitud, timeout=timeout) as respuesta:
        texto = respuesta.read().decode("utf-8")
        try:
            return json.loads(texto)
        except json.JSONDecodeError:
            return {"texto": texto}


def docker(*argumentos):
    resultado = subprocess.run(
        ["docker", *argumentos], check=True, capture_output=True, encoding="utf-8"
    )
    return resultado.stdout


def configuracion():
    contenedor = json.loads(docker("inspect", CONTENEDOR))[0]
    entorno = dict(e.split("=", 1) for e in contenedor["Config"]["Env"])
    git = ["git", "-c", f"safe.directory={RAIZ.as_posix()}"]
    revision = subprocess.run(
        [*git, "rev-parse", "HEAD"], cwd=RAIZ,
        check=True, capture_output=True, encoding="utf-8"
    ).stdout.strip()
    estado_git = subprocess.run(
        [*git, "status", "--short"], cwd=RAIZ,
        check=True, capture_output=True, encoding="utf-8"
    ).stdout
    jar = RAIZ / "backend/Java/target/java-api-0.0.1-SNAPSHOT.jar"
    hash_local = hashlib.sha256(jar.read_bytes()).hexdigest()
    hash_contenedor = docker("exec", CONTENEDOR, "sha256sum", "/app/app.jar").split()[0]
    assert hash_local == hash_contenedor, "El JAR del contenedor no coincide con el archivo local."
    return {
        "fecha": ahora(), "api": API, "contenedor": CONTENEDOR,
        "estado": contenedor["State"]["Status"],
        "salud": contenedor["State"].get("Health", {}).get("Status"),
        "inicio_contenedor": contenedor["State"]["StartedAt"],
        "imagen_id": contenedor["Image"],
        "imagen_configurada": contenedor["Config"]["Image"],
        "entorno": {k: entorno[k] for k in sorted(ENTORNO_PERMITIDO) if k in entorno},
        "jar_sha256": hash_local, "jar_local_coincide_con_contenedor": True,
        "revision_git": revision, "estado_git_previo": estado_git,
        "model_name_vectores": "sentence-transformers/all-MiniLM-L6-v2",
        "k_solicitado": 18,
        "cambios_de_configuracion": False,
    }


def puntos():
    resultado, offset = [], None
    while True:
        cuerpo = {"limit": 100, "with_payload": True, "with_vector": True}
        if offset is not None:
            cuerpo["offset"] = offset
        pagina = http(QDRANT + "/collections/docs_chunks/points/scroll", cuerpo)["result"]
        resultado.extend({k: punto[k] for k in ("id", "payload", "vector")} for punto in pagina["points"])
        offset = pagina.get("next_page_offset")
        if offset is None:
            return sorted(resultado, key=lambda p: str(p["id"]))


def perfiles():
    return http(API + "/mcp/luchadores")


def preparar():
    if (SALIDA / "preparacion.json").exists():
        raise SystemExit("La preparación ya existe; no se sobrescribe.")
    if (SALIDA / "configuracion.json").exists():
        # Recupera la preparación interrumpida al interpretar como JSON la
        # respuesta de texto de /inicializar. Aún no se envió /consultar.
        assert not (SALIDA / "intento.json").exists()
        config = configuracion()
        original = leer("configuracion.json")
        assert config["entorno"] == original["entorno"]
        assert config["jar_sha256"] == original["jar_sha256"]
        antes = leer("corpus-antes.json")
        assert huella(puntos()) == antes["sha256"]
        assert perfiles() == leer("perfiles-antes.json")
        guardar("incidencia-preparacion.json", {
            "fase": "preparacion",
            "descripcion": "El primer /inicializar devolvió una respuesta HTTP satisfactoria de texto. El auxiliar esperaba JSON y se interrumpió antes de /consultar. Se corrigió únicamente el lector de respuestas del auxiliar y se repitió la inicialización idempotente.",
            "consultas_al_modelo_antes_de_recuperar": 0,
        })
        guardar("inicializacion.json", http(API + "/inicializar", {}, timeout=30))
        assert huella(puntos()) == antes["sha256"]
        guardar("preparacion.json", {
            "fecha": ahora(), "servicio_disponible": True,
            "corpus_sha256": antes["sha256"], "fragmentos": antes["fragmentos"],
            "inicializacion_sin_cambios_en_puntos": True,
            "consulta_enviada": False, "modelo": config["entorno"].get("GEMINI_MODEL"),
            "modo": config["entorno"].get("RAG_MODO_RECUPERACION"),
        })
        print(json.dumps({"preparado": True, "fragmentos": antes["fragmentos"],
                          "consulta_enviada": False, "modo": config["entorno"].get("RAG_MODO_RECUPERACION")}))
        return
    config = configuracion()
    guardar("configuracion.json", config)
    assert http(API + "/actuator/health").get("status") == "UP"
    guardar("qdrant.json", http(QDRANT + "/collections/docs_chunks"))
    actuales = puntos()
    referencia = json.loads((RAIZ / "documentacion/evaluaciones/embeddings-20261112/entrada.json").read_text(encoding="utf-8-sig"))["puntos"]
    referencia = sorted(referencia, key=lambda p: str(p["id"]))
    assert actuales == referencia, "El corpus difiere de la referencia: no se enviará la consulta."
    guardar("corpus-antes.json", {
        "fragmentos": len(actuales), "sha256": huella(actuales),
        "puntos": actuales, "coincide_con_referencia": True,
    })
    guardar("perfiles-antes.json", perfiles())
    guardar("solicitud.json", {"pregunta": PREGUNTA, "k": 18})
    guardar("criterios.json", {
        "decision": "Comprobar si la API actual entrega una comparación respaldada por sus citas para esta pregunta.",
        "alcance": "Una consulta; sin nueva ingesta, cambios de parámetros, modelo o código, ni diapositivas.",
        "criterios": [
            "Distinguir una comparación redactada de una abstención o una devolución alternativa de pasajes.",
            "Identificar las afirmaciones sobre Topuria y Pavlovich.",
            "Contrastar cada afirmación con sus citas y con la página fuente del PDF.",
            "Conservar el texto original y registrar datos añadidos, cortes u omisiones.",
            "No inferir calidad general, estabilidad ni mejoras causales a partir de una ejecución.",
        ],
        "sin_reintentos_automaticos": True,
        "nota_comparacion": "El contenedor actual está configurado en VECTORIAL; el ejemplo guardado del 17 de noviembre usa HIBRIDA. Se preserva la configuración actual y no se trata la repetición como un control idéntico.",
    })
    inicializacion = http(API + "/inicializar", {}, timeout=30)
    guardar("inicializacion.json", inicializacion)
    assert puntos() == actuales, "La inicialización modificó los puntos del corpus."
    guardar("preparacion.json", {
        "fecha": ahora(), "servicio_disponible": True,
        "corpus_sha256": huella(actuales), "fragmentos": len(actuales),
        "inicializacion_sin_cambios_en_puntos": True,
        "consulta_enviada": False, "modelo": config["entorno"].get("GEMINI_MODEL"),
        "modo": config["entorno"].get("RAG_MODO_RECUPERACION"),
    })
    print(json.dumps({"preparado": True, "fragmentos": len(actuales), "consulta_enviada": False,
                      "modo": config["entorno"].get("RAG_MODO_RECUPERACION")}, ensure_ascii=True))


def ejecutar():
    preparacion = leer("preparacion.json")
    assert preparacion["servicio_disponible"]
    config = configuracion()
    original = leer("configuracion.json")
    assert config["entorno"] == original["entorno"]
    assert config["jar_sha256"] == original["jar_sha256"]
    antes = leer("corpus-antes.json")
    assert huella(puntos()) == antes["sha256"]
    guardar("intento.json", {"fecha": ahora(), "consulta": PREGUNTA, "intentos_permitidos": 1})
    solicitud = leer("solicitud.json")
    req = urllib.request.Request(
        API + "/consultar", data=json.dumps(solicitud, ensure_ascii=False).encode("utf-8"),
        headers={"Content-Type": "application/json; charset=utf-8"},
    )
    inicio = time.monotonic()
    estado, error = None, None
    try:
        with urllib.request.urlopen(req, timeout=240) as res:
            estado, texto = res.status, res.read().decode("utf-8")
    except urllib.error.HTTPError as exc:
        estado, texto = exc.code, exc.read().decode("utf-8", errors="replace")
    except Exception as exc:
        texto, error = "", {"tipo": type(exc).__name__, "mensaje": str(exc)}
    segundos = round(time.monotonic() - inicio, 3)
    with (SALIDA / "respuesta-http.txt").open("x", encoding="utf-8", newline="\n") as archivo:
        archivo.write(texto)
    try:
        respuesta = json.loads(texto)
    except json.JSONDecodeError:
        respuesta = {"texto": texto}
    guardar("respuesta-api.json", respuesta)
    guardar("ejecucion.json", {
        "fecha_fin": ahora(), "http": estado, "segundos": segundos, "error_transporte": error,
        "intentos": 1, "k": solicitud["k"], "recuperacion": respuesta.get("recuperacion"),
        "citas_devueltas": len(respuesta.get("citas", [])),
        "devolucion_alternativa_pasajes": respuesta.get("respuesta", "").startswith("No se pudo generar una síntesis completamente respaldada."),
        "no_se_capturo_salida_interna_del_llm": True,
    })
    despues = puntos()
    guardar("corpus-despues.json", {
        "fragmentos": len(despues), "sha256": huella(despues),
        "sin_cambios": huella(despues) == antes["sha256"],
    })
    despues_perfiles = perfiles()
    guardar("perfiles-despues.json", despues_perfiles)
    guardar("comprobaciones.json", {
        "corpus_sin_cambios": huella(despues) == antes["sha256"],
        "perfiles_sin_cambios": despues_perfiles == leer("perfiles-antes.json"),
        "configuracion_sin_cambios": config["entorno"] == original["entorno"],
        "pregunta_igual_a_la_original": solicitud == json.loads((RAIZ / "documentacion/evaluaciones/implementacion-thinking-low-20261117/suelo-solicitud.json").read_text(encoding="utf-8")),
    })
    traza = docker("logs", "--since", original["inicio_contenedor"], "--tail", "160", CONTENEDOR)
    traza = re.sub(r"AIza[0-9A-Za-z_-]{20,}", "[CLAVE OMITIDA]", traza)
    with (SALIDA / "java-traza.txt").open("x", encoding="utf-8", newline="\n") as archivo:
        archivo.write(traza)
    print(json.dumps(leer("ejecucion.json"), ensure_ascii=True))
    print(respuesta.get("respuesta", "")[:4500].encode("ascii", "backslashreplace").decode())


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("fase", choices=["preparar", "ejecutar"])
    fase = parser.parse_args().fase
    preparar() if fase == "preparar" else ejecutar()
