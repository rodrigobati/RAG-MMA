"""Seis consultas: dos preguntas por modo, con la aplicación y el corpus conservados."""

import argparse
import hashlib
import importlib.util
import json
import os
import re
import socket
import subprocess
import time
import urllib.error
import urllib.request
from collections import Counter
from pathlib import Path

SALIDA = Path(__file__).resolve().parent
RAIZ = SALIDA.parents[2]
AUXILIAR = SALIDA.parent / "repeticion-suelo-20261119/ejecutar.py"
spec = importlib.util.spec_from_file_location("utilidades_corrida", AUXILIAR)
base = importlib.util.module_from_spec(spec)
spec.loader.exec_module(base)
base.SALIDA = SALIDA
PLAN = [("vectorial", "VECTORIAL"), ("bm25", "LEXICA"), ("hibrida", "HIBRIDA")]
PREGUNTAS = [
    ("suelo", "¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?"),
    ("natacion", "¿Qué dicen los documentos sobre la técnica de natación de Pavlovich?"),
]
PATRON = re.compile(r"\[(C\d+)\] Documento: (.*?) \| ID documento: (.*?) \| Página: (\d+) \| Fragmento: (\d+)\n(.*?)\n---\n", re.DOTALL)
ETIQUETA = "comparativa-recuperacion-20261125"
CLASES = RAIZ / "backend/Java/target" / ETIQUETA / "clases"
JAR = RAIZ / "backend/Java/target/java-api-0.0.1-SNAPSHOT.jar"
API = "http://127.0.0.1:8081"


def guardar(ruta, datos):
    p = SALIDA / ruta
    p.parent.mkdir(parents=True, exist_ok=True)
    with p.open("x", encoding="utf-8", newline="\n") as f:
        f.write(json.dumps(datos, ensure_ascii=False, indent=2) + "\n")


def leer(ruta):
    return json.loads((SALIDA / ruta).read_text(encoding="utf-8"))


def sha(p):
    return hashlib.sha256(Path(p).read_bytes()).hexdigest()


def texto_archivo(p, texto):
    with Path(p).open("x", encoding="utf-8", newline="\n") as f:
        f.write(texto)


def inspeccionar(nombre):
    return json.loads(base.docker("inspect", nombre))[0]


def entorno(c):
    return {k: v for k, v in (e.split("=", 1) for e in c["Config"]["Env"])
            if k.startswith(("RAG_", "GEMINI_", "OPENAI_", "QDRANT_", "SPRING_", "HTTP_", "CORS_", "INGESTA_", "OLLAMA_")) or k == "URL_VECTORES"}


def publico(env):
    return {k: "[PRESENTE; OMITIDO]" if re.search("KEY|TOKEN|PASSWORD|SECRET", k) else v for k, v in sorted(env.items())}


def preparar():
    assert leer("autorizacion.json")["confirmado"]
    if (SALIDA / "configuracion.json").exists():
        raise SystemExit("Ya existen registros; no se sobrescriben.")
    config = base.configuracion()
    activo = inspeccionar(base.CONTENEDOR)
    env = entorno(activo)
    assert env["RAG_PROVEEDOR_LLM"] == "gemini" and env["GEMINI_MODEL"] == "gemini-3.5-flash-lite"
    assert env["SPRING_JPA_HIBERNATE_DDL_AUTO"] == "validate"
    entry = activo["Config"]["Entrypoint"]
    assert entry[0] == "java" and "-jar" in entry
    assert base.http(base.API + "/actuator/health").get("status") == "UP"
    with socket.socket() as s:
        s.bind(("127.0.0.1", 8081))
    puntos = base.puntos()
    ref = json.loads((SALIDA.parent / "sin-respaldo-natacion-20261125/corpus-antes.json").read_text(encoding="utf-8"))
    assert puntos == ref["puntos"]
    coleccion = base.http(base.QDRANT + "/collections/docs_chunks")["result"]
    assert "text" in coleccion.get("payload_schema", {}), "Falta el índice léxico; no se modifica automáticamente."
    guardar("corpus-antes.json", {"fragmentos": len(puntos), "sha256": base.huella(puntos), "puntos": puntos})
    guardar("coleccion-antes.json", coleccion)
    guardar("perfiles-antes.json", base.perfiles())
    revision = json.loads((SALIDA.parent / "sin-respaldo-natacion-20261125/revision-corpus-previa.json").read_text(encoding="utf-8"))
    for doc in revision["documentos"]:
        assert sha(RAIZ / doc["archivo"]) == doc["sha256"]
    guardar("documentos-verificados.json", revision["documentos"])
    CLASES.mkdir(parents=True, exist_ok=True)
    auxiliares = {}
    for nombre in ["RegistroRespuesta.class", "RegistroRespuesta$1.class", "RevisarValidacion.class"]:
        origen = RAIZ / "backend/Java/target/bm25-hibrida-k18-20261117/clases" / nombre
        destino = CLASES / nombre
        with destino.open("xb") as f:
            f.write(origen.read_bytes())
        auxiliares[str(destino.relative_to(RAIZ))] = sha(destino)
    for nombre in ["RegistroRespuesta.java", "RevisarValidacion.java"]:
        origen = SALIDA.parent / "bm25-hibrida-k18-20261117" / nombre
        destino = SALIDA / nombre
        with destino.open("xb") as f:
            f.write(origen.read_bytes())
        auxiliares[str(destino.relative_to(RAIZ))] = sha(destino)
    fuentes = ["ServicioConsultaDocumental", "ServicioRecuperacionDocumental", "ValidadorRespuestaDocumental"]
    archivos = [f"backend/Java/src/main/java/com/rag/aplicacion/{n}.java" for n in fuentes]
    archivos.append("backend/Java/src/main/java/com/rag/infraestructura/gemini/ClienteGemini.java")
    guardar("configuracion.json", {
        **config, "fecha_preparacion": base.ahora(), "entorno_base_sin_secretos": publico(env),
        "imagen_runtime_comun": activo["Image"], "java_argumentos_comunes": entry[1:entry.index("-jar")],
        "modos": dict(PLAN), "preguntas": dict(PREGUNTAS), "k": 18, "corpus_sha256": base.huella(puntos),
        "qdrant_version": base.http(base.QDRANT + "/")["version"],
        "hashes_fuentes": {p: sha(RAIZ / p) for p in archivos}, "auxiliares": auxiliares,
        "registrador": "Copia instrucciones y respuestas del puerto ModeloLenguaje y devuelve el mismo objeto, sin modificar contenido u opciones.",
        "orden": "VECTORIAL: suelo/natacion; LEXICA: suelo/natacion; HIBRIDA: suelo/natacion. Una instancia temporal por vez.",
    })
    guardar("criterios.json", {
        "tipo": "Comparación exploratoria de dos casos conocidos; una ejecución por pregunta y modo.",
        "variable": "Modo de recuperación: VECTORIAL, LEXICA o HIBRIDA.",
        "controles": "Mismo JAR, runtime, corpus, vectores, modelo y cliente Gemini, instrucciones, parámetros comunes y k final de 18. Misma instrumentación en las tres instancias.",
        "suelo": ["Comprobar evidencia de grappling y transiciones de Topuria y preferencia por combatir de pie de Pavlovich.", "Distinguir comparación redactada, abstención y devolución de pasajes.", "Contrastar detalles con citas asignadas; separar respaldo del contexto completo y del PDF completo."],
        "natacion": "Los cinco documentos revisados no describen una técnica de natación de Pavlovich. Distinguir abstención original, respuesta pública insuficiente, pasajes y contenido sin respaldo.",
        "medidas": "HTTP, tiempos observados, fuentes representadas, citas y revisión documental. Sin precisión o recall sin etiquetado exhaustivo.",
        "limites": "Casos ya usados en diagnósticos, sin evaluación independiente ni medición de estabilidad. La generación puede variar con controles iguales; no inferir superioridad general.",
        "reintentos_automaticos": False, "consultas_programadas": 6,
    })
    for modo, _ in PLAN:
        for caso, pregunta in PREGUNTAS:
            guardar(f"{modo}/{caso}-solicitud.json", {"pregunta": pregunta, "k": 18})
        (SALIDA / modo / "capturas").mkdir()
    print(json.dumps({"preparado": True, "fragmentos": len(puntos), "consultas_enviadas": 0}))


def esperar():
    limite = time.monotonic() + 70
    while time.monotonic() < limite:
        try:
            if base.http(API + "/actuator/health", timeout=3).get("status") == "UP":
                return
        except (urllib.error.URLError, TimeoutError, ConnectionError):
            pass
        time.sleep(1)
    raise RuntimeError("La instancia temporal no está disponible.")


def registrar_contexto(modo, caso, previos, por_ubicacion):
    llamadas, contexto = [], []
    for p in sorted((SALIDA / modo / "capturas").glob("*-instruccion.txt")):
        if p.name in previos:
            continue
        instruccion = p.read_text(encoding="utf-8")
        gen = instruccion.startswith("Respondé la pregunta usando exclusivamente el CONTEXTO.")
        res = p.with_name(p.name.replace("-instruccion.txt", "-respuesta.txt"))
        llamadas.append({"tipo": "generacion" if gen else "clasificacion", "instruccion": str(p.relative_to(SALIDA)).replace("\\", "/"), "respuesta": str(res.relative_to(SALIDA)).replace("\\", "/") if res.exists() else None, "instruccion_sha256": sha(p)})
        if gen:
            for cid, fuente, docid, pagina, indice, texto in PATRON.findall(instruccion):
                punto = por_ubicacion[(docid, int(pagina), int(indice))]
                assert texto == punto["payload"]["text"], "El contexto difiere del corpus."
                contexto.append({"id": cid, "id_punto": punto["id"], "id_documento": docid, "nombre_fuente": fuente, "pagina": int(pagina), "indice_fragmento": int(indice), "texto": texto})
    guardar(f"{modo}/{caso}-contexto.json", contexto)
    return llamadas, contexto


def ejecutar():
    assert leer("autorizacion.json")["confirmado"]
    guardar("inicio-corrida.json", {"fecha": base.ahora(), "solicitudes_previstas": 6, "reintentos_automaticos": False})
    config = leer("configuracion.json")
    activo = inspeccionar(base.CONTENEDOR)
    env_base = entorno(activo)
    assert publico(env_base) == config["entorno_base_sin_secretos"]
    assert sha(JAR) == config["jar_sha256"]
    for p, valor in {**config["hashes_fuentes"], **config["auxiliares"]}.items():
        assert sha(RAIZ / p) == valor
    antes = leer("corpus-antes.json")
    assert base.huella(base.puntos()) == antes["sha256"]
    ubicaciones = {(p["payload"]["doc_id"], p["payload"]["page"], p["payload"]["chunk_index"]): p for p in antes["puntos"]}
    secretos = [v for k, v in env_base.items() if re.search("KEY|TOKEN|PASSWORD|SECRET", k)]
    resumen, temporales = [], []
    try:
        for modo, valor in PLAN:
            nombre = "rag-mma-comparativa-20261125-" + modo
            proceso_env = {**os.environ, **env_base, "RAG_MODO_RECUPERACION": valor, "DIRECTORIO_CAPTURAS": "/capturas"}
            args = ["docker", "run", "-d", "--pull", "never", "--name", nombre, "--label", "codex.evaluacion=" + ETIQUETA, "--network", "rag-mma_rag-network", "-p", "127.0.0.1:8081:8080"]
            for clave in sorted({*env_base, "DIRECTORIO_CAPTURAS"}):
                args += ["-e", clave]
            args += ["--mount", f"type=bind,src={JAR},dst=/app/app.jar,readonly", "--mount", f"type=bind,src={CLASES},dst=/app/registro,readonly", "--mount", f"type=bind,src={SALIDA / modo / 'capturas'},dst=/capturas", "--entrypoint", "java", config["imagen_runtime_comun"], *config["java_argumentos_comunes"], "-Dloader.main=RegistroRespuesta", "-Dloader.path=/app/registro", "-cp", "/app/app.jar", "org.springframework.boot.loader.launch.PropertiesLauncher"]
            inicio = subprocess.run(args, env=proceso_env, capture_output=True, encoding="utf-8")
            if inicio.returncode:
                raise RuntimeError("No se pudo iniciar la instancia de " + modo)
            cid = inicio.stdout.strip()
            temporales.append({"id": cid, "nombre": nombre, "retirado": False})
            try:
                esperar()
                instancia = inspeccionar(cid)
                assert entorno(instancia) == {**env_base, "RAG_MODO_RECUPERACION": valor}
                assert base.docker("exec", cid, "sha256sum", "/app/app.jar").split()[0] == config["jar_sha256"]
                guardar(f"{modo}/instancia.json", {"id": cid, "nombre": nombre, "imagen": instancia["Image"], "entorno_sin_secretos": publico(entorno(instancia)), "solo_cambia_modo_en_entorno_aplicacion": True, "jar_sha256": config["jar_sha256"], "entrypoint": instancia["Config"]["Entrypoint"], "argumentos": instancia["Config"]["Cmd"]})
                guardar(f"{modo}/inicializacion.json", base.http(API + "/inicializar", {}, timeout=35))
                assert base.huella(base.puntos()) == antes["sha256"]
                print(modo + ": listo, corpus conservado.", flush=True)
                for caso, pregunta in PREGUNTAS:
                    solicitud = leer(f"{modo}/{caso}-solicitud.json")
                    assert solicitud == {"pregunta": pregunta, "k": 18}
                    guardar(f"{modo}/{caso}-intento.json", {"fecha": base.ahora(), "intentos_permitidos": 1})
                    previos = {p.name for p in (SALIDA / modo / "capturas").glob("*-instruccion.txt")}
                    req = urllib.request.Request(API + "/consultar", data=json.dumps(solicitud, ensure_ascii=False).encode("utf-8"), headers={"Content-Type": "application/json; charset=utf-8"})
                    t = time.monotonic()
                    estado, error = None, None
                    try:
                        with urllib.request.urlopen(req, timeout=240) as res:
                            estado, texto = res.status, res.read().decode("utf-8")
                    except urllib.error.HTTPError as exc:
                        estado, texto = exc.code, exc.read().decode("utf-8", errors="replace")
                    except Exception as exc:
                        texto, error = "", {"tipo": type(exc).__name__, "mensaje": str(exc)}
                    segundos = round(time.monotonic() - t, 3)
                    texto_archivo(SALIDA / modo / (caso + "-respuesta-http.txt"), texto)
                    try:
                        respuesta = json.loads(texto)
                    except json.JSONDecodeError:
                        respuesta = {"texto": texto}
                    guardar(f"{modo}/{caso}-respuesta-api.json", respuesta)
                    llamadas, contexto = registrar_contexto(modo, caso, previos, ubicaciones)
                    generaciones = [c for c in llamadas if c["tipo"] == "generacion" and c["respuesta"]]
                    crudo = (SALIDA / generaciones[0]["respuesta"]).read_text(encoding="utf-8").strip() if generaciones else None
                    detalle = {"fecha_fin": base.ahora(), "modalidad": modo, "modo": valor, "caso": caso, "http": estado, "segundos_http": segundos, "error_transporte": error, "intentos": 1, "llamadas_modelo": llamadas, "fragmentos_contexto": len(contexto), "perfiles_contexto": dict(Counter(c["id_documento"] for c in contexto)), "citas_api": len(respuesta.get("citas", [])), "recuperacion": respuesta.get("recuperacion"), "abstencion_literal_generador": crudo == "No hay información suficiente en los documentos proporcionados.", "salida_original_generador": crudo, "devolucion_alternativa_pasajes": respuesta.get("respuesta", "").startswith("No se pudo generar una síntesis completamente respaldada.")}
                    if generaciones:
                        ids = ",".join(c["id"] for c in contexto)
                        esperado = hashlib.sha256(respuesta.get("respuesta", "").encode("utf-8")).hexdigest()
                        validar = ["exec", cid, "java", "-Dloader.main=RevisarValidacion", "-Dloader.path=/app/registro", "-cp", "/app/app.jar", "org.springframework.boot.loader.launch.PropertiesLauncher", "/capturas/" + Path(generaciones[0]["respuesta"]).name, ids, esperado]
                        guardar(f"{modo}/{caso}-validacion.json", json.loads(base.docker(*validar)))
                    guardar(f"{modo}/{caso}-ejecucion.json", detalle)
                    resumen.append(detalle)
                    guardar(f"progreso-{len(resumen):02d}.json", resumen)
                    print(json.dumps({k: detalle[k] for k in ["modalidad", "caso", "http", "segundos_http", "fragmentos_contexto", "citas_api", "abstencion_literal_generador", "devolucion_alternativa_pasajes"]}), flush=True)
            finally:
                instancia = inspeccionar(cid)
                assert instancia["Config"]["Labels"]["codex.evaluacion"] == ETIQUETA
                logs = subprocess.run(["docker", "logs", "--timestamps", cid], capture_output=True, encoding="utf-8")
                texto = logs.stdout + "\n--- STDERR ---\n" + logs.stderr
                for secreto in secretos:
                    if secreto:
                        texto = texto.replace(secreto, "[SECRETO OMITIDO]")
                texto_archivo(SALIDA / modo / "java-traza.txt", texto)
                base.docker("stop", "--time", "10", cid)
                base.docker("rm", cid)
                temporales[-1]["retirado"] = True
    finally:
        despues = base.puntos()
        guardar("corpus-despues.json", {"fragmentos": len(despues), "sha256": base.huella(despues), "sin_cambios": base.huella(despues) == antes["sha256"]})
        coleccion = base.http(base.QDRANT + "/collections/docs_chunks")["result"]
        guardar("coleccion-despues.json", coleccion)
        perfiles = base.perfiles()
        guardar("perfiles-despues.json", perfiles)
        guardar("ejecuciones.json", resumen)
        guardar("comprobaciones.json", {"corpus_sin_cambios": base.huella(despues) == antes["sha256"], "perfiles_sin_cambios": perfiles == leer("perfiles-antes.json"), "esquema_payload_sin_cambios": coleccion["payload_schema"] == leer("coleccion-antes.json")["payload_schema"], "api_original_sin_cambios": publico(entorno(inspeccionar(base.CONTENEDOR))) == config["entorno_base_sin_secretos"], "fuentes_sin_cambios": all(sha(RAIZ / p) == v for p, v in config["hashes_fuentes"].items()), "jar_sin_cambios": sha(JAR) == config["jar_sha256"], "peticiones_registradas": len(resumen), "temporales": temporales, "sin_secretos_en_archivos": not any(s.encode() in p.read_bytes() for s in secretos if s for p in SALIDA.rglob("*") if p.is_file())})
    assert len(resumen) == 6


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("fase", choices=["preparar", "ejecutar"])
    args = p.parse_args()
    preparar() if args.fase == "preparar" else ejecutar()
