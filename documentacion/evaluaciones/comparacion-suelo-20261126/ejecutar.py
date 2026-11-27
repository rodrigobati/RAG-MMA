"""Tres consultas de suelo con Gemini; conserva entradas, salidas y errores."""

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
PREVIA = SALIDA.parent / "comparativa-recuperacion-20261125"
spec = importlib.util.spec_from_file_location("utilidades_comparativa", PREVIA / "ejecutar.py")
util = importlib.util.module_from_spec(spec)
spec.loader.exec_module(util)
util.SALIDA = SALIDA
base = util.base
base.SALIDA = SALIDA
guardar, leer, sha = util.guardar, util.leer, util.sha
PLAN = [("vectorial", "VECTORIAL"), ("bm25", "LEXICA"), ("hibrida", "HIBRIDA")]
PREGUNTA = "¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?"
INSUFICIENTE = "No hay información suficiente en los documentos proporcionados."
ETIQUETA = "comparacion-suelo-20261126"
JAR = RAIZ / "backend/Java/target/java-api-0.0.1-SNAPSHOT.jar"
CLASES = util.CLASES
API = "http://127.0.0.1:8081"


def preparar():
    assert leer("autorizacion.json")["confirmado"]
    assert not (SALIDA / "configuracion.json").exists(), "Ya existe la preparación."
    activo = util.inspeccionar(base.CONTENEDOR)
    env = util.entorno(activo)
    assert activo["State"]["Status"] == "running"
    assert base.http(base.API + "/actuator/health")["status"] == "UP"
    assert env["RAG_PROVEEDOR_LLM"] == "gemini" and env["GEMINI_MODEL"] == "gemini-3.5-flash-lite"
    assert env["RAG_MODO_RECUPERACION"] == "VECTORIAL"
    assert env["SPRING_JPA_HIBERNATE_DDL_AUTO"] == "validate"
    activacion = json.loads((SALIDA.parent / "abstencion-real-20261125/activacion.json").read_text(encoding="utf-8"))
    assert sha(JAR) == activacion["jar_sha256"]
    assert base.docker("exec", activo["Id"], "sha256sum", "/app/app.jar").split()[0] == sha(JAR)
    puntos = base.puntos()
    anterior = json.loads((PREVIA / "corpus-antes.json").read_text(encoding="utf-8"))
    assert base.huella(puntos) == anterior["sha256"]
    coleccion = base.http(base.QDRANT + "/collections/docs_chunks")["result"]
    assert "text" in coleccion["payload_schema"]
    with socket.socket() as s:
        s.bind(("127.0.0.1", 8081))
    fuentes = ["ServicioConsultaDocumental", "ServicioRecuperacionDocumental", "ValidadorRespuestaDocumental"]
    rutas = [f"backend/Java/src/main/java/com/rag/aplicacion/{n}.java" for n in fuentes]
    rutas.append("backend/Java/src/main/java/com/rag/infraestructura/gemini/ClienteGemini.java")
    config = {
        **base.configuracion(), "contenedor_id": activo["Id"],
        "entorno_base_sin_secretos": util.publico(env), "jar_sha256": sha(JAR),
        "imagen_runtime_comun": activo["Image"],
        "java_argumentos_comunes": activo["Config"]["Entrypoint"][1:-2],
        "red": "rag-mma_rag-network", "corpus_sha256": base.huella(puntos),
        "pregunta": PREGUNTA, "k": 18, "modos": dict(PLAN),
        "consultas_programadas": 3, "reintentos_automaticos": False,
        "hashes_fuentes": {p: sha(RAIZ / p) for p in rutas},
        "capturas_clases_sha256": {p.name: sha(p) for p in CLASES.glob("*.class")},
        "instrumentacion": "Registro del texto de entrada y salida del puerto ModeloLenguaje; se devuelve el mismo objeto sin modificar su contenido.",
    }
    assert config["java_argumentos_comunes"] == ["-Xmx2048m", "-Xms1024m"]
    assert "RegistroRespuesta.class" in config["capturas_clases_sha256"]
    guardar("configuracion.json", config)
    guardar("corpus-antes.json", {"fragmentos": len(puntos), "sha256": base.huella(puntos), "puntos": puntos})
    guardar("perfiles-antes.json", base.perfiles())
    guardar("coleccion-antes.json", coleccion)
    guardar("criterios.json", {
        "tipo": "Una pregunta conocida; comparación exploratoria, una ejecución por modalidad.",
        "esperado": "Comparación básica entre el grappling ofensivo y las transiciones de Topuria y la preferencia por combatir de pie de Pavlovich, limitada a los pasajes realmente recuperados.",
        "evidencias_a_revisar": ["Topuria p1:f1, grappling y transiciones a control/finalización", "Topuria p2:f3, transición de pie a suelo", "Topuria p2:f4, continuación sobre derribos con control inmediato", "Pavlovich p2:f1, poco uso de grappling ofensivo", "Pavlovich p2:f4, intención de regresar de pie"],
        "dimensiones": ["Presencia de pasajes pertinentes de ambos perfiles", "Salida original del generador", "Respuesta pública y filtrado de líneas", "Respaldo de cada afirmación por sus citas", "Abstención, tiempos y errores"],
        "controles": "Mismo JAR activado con HU-RAG-02, imagen, corpus, vectores, modelo Gemini, plantilla, parámetros comunes y k final de 18. Solo cambia el modo de recuperación.",
        "limites": "Caso ya conocido; sin métricas globales, evaluación independiente, estabilidad ni ranking general de métodos. Las citas por identificador no garantizan respaldo semántico.",
        "reintentos_automaticos": False,
    })
    for modo, _ in PLAN:
        (SALIDA / modo / "capturas").mkdir(parents=True)
        guardar(f"{modo}/suelo-solicitud.json", {"pregunta": PREGUNTA, "k": 18})
    print(json.dumps({"preparado": True, "fragmentos": len(puntos), "consultas_enviadas": 0}), flush=True)


def ejecutar():
    assert leer("autorizacion.json")["confirmado"]
    config = leer("configuracion.json")
    guardar("inicio-corrida.json", {"fecha": base.ahora(), "consultas_programadas": 3, "reintentos_automaticos": False})
    assert sha(JAR) == config["jar_sha256"]
    for p, h in config["hashes_fuentes"].items():
        assert sha(RAIZ / p) == h
    for p, h in config["capturas_clases_sha256"].items():
        assert sha(CLASES / p) == h
    env_base = util.entorno(util.inspeccionar(base.CONTENEDOR))
    assert util.publico(env_base) == config["entorno_base_sin_secretos"]
    secretos = [v for k, v in env_base.items() if re.search("KEY|TOKEN|PASSWORD|SECRET", k) and v]
    corpus = leer("corpus-antes.json")
    assert base.huella(base.puntos()) == corpus["sha256"]
    ubicaciones = {(p["payload"]["doc_id"], p["payload"]["page"], p["payload"]["chunk_index"]): p for p in corpus["puntos"]}
    resultados, temporales = [], []
    try:
        for modo, valor in PLAN:
            nombre = "rag-mma-suelo-20261126-" + modo
            env = {**os.environ, **env_base, "RAG_MODO_RECUPERACION": valor, "DIRECTORIO_CAPTURAS": "/capturas"}
            args = ["docker", "run", "-d", "--pull", "never", "--name", nombre, "--label", "codex.evaluacion=" + ETIQUETA, "--network", config["red"], "-p", "127.0.0.1:8081:8080"]
            for clave in sorted({*env_base, "DIRECTORIO_CAPTURAS"}):
                args += ["-e", clave]
            args += ["--mount", f"type=bind,src={JAR},dst=/app/app.jar,readonly", "--mount", f"type=bind,src={CLASES},dst=/app/registro,readonly", "--mount", f"type=bind,src={SALIDA / modo / 'capturas'},dst=/capturas", "--entrypoint", "java", config["imagen_runtime_comun"], *config["java_argumentos_comunes"], "-Dloader.main=RegistroRespuesta", "-Dloader.path=/app/registro", "-cp", "/app/app.jar", "org.springframework.boot.loader.launch.PropertiesLauncher"]
            inicio = subprocess.run(args, env=env, capture_output=True, encoding="utf-8")
            if inicio.returncode:
                raise RuntimeError("No se pudo crear la instancia " + modo)
            cid = inicio.stdout.strip()
            temporales.append({"id": cid, "nombre": nombre, "retirado": False})
            try:
                util.esperar()
                instancia = util.inspeccionar(cid)
                assert util.entorno(instancia) == {**env_base, "RAG_MODO_RECUPERACION": valor}
                assert base.docker("exec", cid, "sha256sum", "/app/app.jar").split()[0] == config["jar_sha256"]
                guardar(f"{modo}/instancia.json", {"id": cid, "imagen": instancia["Image"], "entorno_sin_secretos": util.publico(util.entorno(instancia)), "jar_sha256": config["jar_sha256"]})
                guardar(f"{modo}/inicializacion.json", base.http(API + "/inicializar", {}, timeout=35))
                assert base.huella(base.puntos()) == corpus["sha256"]
                assert base.http(base.QDRANT + "/collections/docs_chunks")["result"]["payload_schema"] == leer("coleccion-antes.json")["payload_schema"]
                guardar(f"{modo}/suelo-intento.json", {"fecha": base.ahora(), "intentos_permitidos": 1})
                solicitud = leer(f"{modo}/suelo-solicitud.json")
                req = urllib.request.Request(API + "/consultar", data=json.dumps(solicitud, ensure_ascii=False).encode("utf-8"), headers={"Content-Type": "application/json; charset=utf-8"})
                t = time.monotonic()
                estado, error = None, None
                try:
                    with urllib.request.urlopen(req, timeout=240) as res:
                        estado, cuerpo = res.status, res.read().decode("utf-8")
                except urllib.error.HTTPError as exc:
                    estado, cuerpo = exc.code, exc.read().decode("utf-8", errors="replace")
                except Exception as exc:
                    cuerpo, error = "", type(exc).__name__
                segundos = round(time.monotonic() - t, 3)
                util.texto_archivo(SALIDA / modo / "suelo-respuesta-http.txt", cuerpo)
                try:
                    api = json.loads(cuerpo)
                except json.JSONDecodeError:
                    api = {"texto": cuerpo}
                guardar(f"{modo}/suelo-respuesta-api.json", api)
                util.texto_archivo(SALIDA / modo / "respuesta-publica.txt", api.get("respuesta", api.get("mensaje", "")))
                llamadas, contexto = util.registrar_contexto(modo, "suelo", set(), ubicaciones)
                generaciones = [c for c in llamadas if c["tipo"] == "generacion"]
                gen = generaciones[0] if generaciones else None
                crudo = (SALIDA / gen["respuesta"]).read_text(encoding="utf-8") if gen and gen["respuesta"] else None
                if crudo is not None:
                    ids = ",".join(c["id"] for c in contexto)
                    esperado = hashlib.sha256(api.get("respuesta", "").encode("utf-8")).hexdigest()
                    comando = ["exec", cid, "java", "-Dloader.main=RevisarValidacion", "-Dloader.path=/app/registro", "-cp", "/app/app.jar", "org.springframework.boot.loader.launch.PropertiesLauncher", "/capturas/" + Path(gen["respuesta"]).name, ids, esperado]
                    guardar(f"{modo}/validacion-formato.json", json.loads(base.docker(*comando)))
                tipo = "error" if estado != 200 else "abstencion" if api.get("respuesta") == INSUFICIENTE else "pasajes" if api.get("respuesta", "").startswith("No se pudo generar una síntesis") else "sintesis_filtrada"
                detalle = {
                    "fecha": base.ahora(), "modalidad": modo, "modo": valor,
                    "http": estado, "segundos_http": segundos, "error_transporte": error,
                    "intentos": 1, "fragmentos_contexto": len(contexto),
                    "perfiles_contexto": dict(Counter(c["id_documento"] for c in contexto)),
                    "llamadas_modelo": llamadas, "salida_original_generador": crudo,
                    "respuesta_api": api.get("respuesta"), "citas_api": len(api.get("citas", [])),
                    "recuperacion": api.get("recuperacion"), "tipo_salida": tipo,
                }
                guardar(f"{modo}/resultado.json", detalle)
                resultados.append(detalle)
                guardar(f"progreso-{len(resultados):02d}.json", resultados)
                print(json.dumps({k: detalle[k] for k in ("modalidad", "http", "segundos_http", "fragmentos_contexto", "citas_api", "tipo_salida")}), flush=True)
            finally:
                instancia = util.inspeccionar(cid)
                assert instancia["Config"]["Labels"]["codex.evaluacion"] == ETIQUETA
                logs = subprocess.run(["docker", "logs", "--timestamps", cid], capture_output=True, encoding="utf-8")
                traza = logs.stdout + "\n--- STDERR ---\n" + logs.stderr
                for secreto in secretos:
                    traza = traza.replace(secreto, "[SECRETO OMITIDO]")
                util.texto_archivo(SALIDA / modo / "java-traza.txt", traza)
                base.docker("stop", "--time", "10", cid)
                base.docker("rm", cid)
                temporales[-1]["retirado"] = True
    finally:
        despues = base.puntos()
        perfiles = base.perfiles()
        coleccion = base.http(base.QDRANT + "/collections/docs_chunks")["result"]
        guardar("corpus-despues.json", {"fragmentos": len(despues), "sha256": base.huella(despues)})
        guardar("perfiles-despues.json", perfiles)
        guardar("coleccion-despues.json", coleccion)
        guardar("resultados.json", resultados)
        guardar("comprobaciones.json", {
            "corpus_sin_cambios": base.huella(despues) == corpus["sha256"],
            "perfiles_sin_cambios": perfiles == leer("perfiles-antes.json"),
            "esquema_payload_sin_cambios": coleccion["payload_schema"] == leer("coleccion-antes.json")["payload_schema"],
            "configuracion_habitual_conservada": util.publico(util.entorno(util.inspeccionar(base.CONTENEDOR))) == config["entorno_base_sin_secretos"],
            "api_habitual_saludable": base.http(base.API + "/actuator/health")["status"] == "UP",
            "jar_sin_cambios": sha(JAR) == config["jar_sha256"],
            "fuentes_sin_cambios": all(sha(RAIZ / p) == h for p, h in config["hashes_fuentes"].items()),
            "consultas_registradas": len(resultados), "temporales": temporales,
            "sin_secretos_en_archivos": not any(s.encode() in p.read_bytes() for s in secretos for p in SALIDA.rglob("*") if p.is_file()),
        })
    assert len(resultados) == 3


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("fase", choices=["preparar", "ejecutar"])
    args = parser.parse_args()
    {"preparar": preparar, "ejecutar": ejecutar}[args.fase]()
