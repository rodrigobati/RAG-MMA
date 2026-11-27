"""Activa HU-RAG-02 y registra tres consultas reales, sin reintentos."""

import argparse
import hashlib
import importlib.util
import json
import os
import re
import shutil
import socket
import subprocess
import time
import urllib.error
import urllib.request
from collections import Counter
from pathlib import Path
from zipfile import ZipFile

SALIDA = Path(__file__).resolve().parent
RAIZ = SALIDA.parents[2]
ANTERIOR = SALIDA.parent / "comparativa-recuperacion-20261125"
spec = importlib.util.spec_from_file_location("comparativa_anterior", ANTERIOR / "ejecutar.py")
anterior = importlib.util.module_from_spec(spec)
spec.loader.exec_module(anterior)
base = anterior.base
base.SALIDA = SALIDA
anterior.SALIDA = SALIDA
JAR = RAIZ / "backend/Java/target/java-api-0.0.1-SNAPSHOT.jar"
VERIFICADO = RAIZ / "backend/Java/target/verificacion-hu-rag-02"
NUEVO = VERIFICADO / JAR.name
RESPALDO = RAIZ / "backend/Java/target/activacion-hu-rag-02-20261125/java-api-anterior.jar"
CLASES = RAIZ / "backend/Java/target/comparativa-recuperacion-20261125/clases"
ETIQUETA = "abstencion-real-20261125"
PLAN = [("vectorial", "VECTORIAL"), ("bm25", "LEXICA"), ("hibrida", "HIBRIDA")]
PREGUNTA = "¿Qué dicen los documentos sobre la técnica de natación de Pavlovich?"
INSUFICIENTE = "No hay información suficiente en los documentos proporcionados."
API_PRUEBA = "http://127.0.0.1:8081"


def guardar(ruta, datos):
    destino = SALIDA / ruta
    destino.parent.mkdir(parents=True, exist_ok=True)
    with destino.open("x", encoding="utf-8", newline="\n") as f:
        f.write(json.dumps(datos, ensure_ascii=False, indent=2) + "\n")


def texto(ruta, contenido):
    with (SALIDA / ruta).open("x", encoding="utf-8", newline="\n") as f:
        f.write(contenido)


def leer(ruta):
    return json.loads((SALIDA / ruta).read_text(encoding="utf-8"))


def sha(ruta):
    return hashlib.sha256(ruta.read_bytes()).hexdigest()


def esperar(api):
    limite = time.monotonic() + 70
    while time.monotonic() < limite:
        try:
            salud = base.http(api + "/actuator/health", timeout=3)
            if salud.get("status") == "UP":
                return salud
        except (urllib.error.URLError, TimeoutError, ConnectionError):
            pass
        time.sleep(1)
    raise RuntimeError("No se alcanzó salud UP en " + api)


def preparar():
    assert leer("autorizacion.json")["confirmado"]
    assert not (SALIDA / "configuracion.json").exists(), "Ya existe una preparación."
    esperar(base.API)
    activo = anterior.inspeccionar(base.CONTENEDOR)
    env = anterior.entorno(activo)
    assert env["RAG_PROVEEDOR_LLM"] == "gemini"
    assert env["GEMINI_MODEL"] == "gemini-3.5-flash-lite"
    assert env["RAG_MODO_RECUPERACION"] == "VECTORIAL"
    assert env["SPRING_JPA_HIBERNATE_DDL_AUTO"] == "validate"
    montaje = [m for m in activo["Mounts"] if m["Destination"] == "/app/app.jar"]
    assert len(montaje) == 1 and montaje[0]["Type"] == "bind" and not montaje[0]["RW"]
    assert Path(montaje[0]["Source"]).resolve() == JAR.resolve()
    prueba = json.loads((SALIDA.parent / "abstencion-local-20261125/VERIFICACION.json").read_text(encoding="utf-8"))
    assert prueba["resultado_final"].startswith("BUILD SUCCESS")
    fuentes = {}
    for nombre, huella in prueba["fuentes_sha256"].items():
        rutas = list((RAIZ / "backend/Java/src").rglob(nombre))
        assert len(rutas) == 1 and sha(rutas[0]) == huella
        fuentes[str(rutas[0].relative_to(RAIZ)).replace("\\", "/")] = huella
    clase = Path("com/rag/aplicacion/ServicioConsultaDocumental.class")
    with ZipFile(NUEVO) as jar:
        assert jar.read("BOOT-INF/classes/" + clase.as_posix()) == (VERIFICADO / "classes" / clase).read_bytes()
    viejo = json.loads((ANTERIOR / "configuracion.json").read_text(encoding="utf-8"))
    assert sha(JAR) == viejo["jar_sha256"]
    assert base.docker("exec", activo["Id"], "sha256sum", "/app/app.jar").split()[0] == sha(JAR)
    puntos = base.puntos()
    assert base.huella(puntos) == viejo["corpus_sha256"]
    coleccion = base.http(base.QDRANT + "/collections/docs_chunks")["result"]
    assert "text" in coleccion["payload_schema"]
    with socket.socket() as s:
        s.bind(("127.0.0.1", 8081))
    for modo, _ in PLAN:
        (SALIDA / modo / "capturas").mkdir(parents=True)
        guardar(f"{modo}/natacion-solicitud.json", {"pregunta": PREGUNTA, "k": 18})
    guardar("corpus-antes.json", {"fragmentos": len(puntos), "sha256": base.huella(puntos), "puntos": puntos})
    guardar("perfiles-antes.json", base.perfiles())
    guardar("coleccion-antes.json", coleccion)
    config = {
        **base.configuracion(), "contenedor_id": activo["Id"],
        "entorno_base_sin_secretos": anterior.publico(env),
        "jar_anterior_sha256": sha(JAR), "jar_nuevo_sha256": sha(NUEVO),
        "imagen_runtime_comun": activo["Image"],
        "java_argumentos_comunes": activo["Config"]["Entrypoint"][1:-2],
        "red": "rag-mma_rag-network", "hashes_fuentes": fuentes,
        "corpus_sha256": base.huella(puntos), "pregunta": PREGUNTA,
        "k": 18, "modos": dict(PLAN), "consultas_programadas": 3,
        "reintentos_automaticos": False, "reinicio_docker_desktop_necesario": True,
        "metodo": "API habitual activada; tres consultas en instancias diagnósticas del mismo JAR, imagen, configuración y corpus. No se modifica el modo de la API habitual.",
        "capturas_clases_sha256": {p.name: sha(p) for p in CLASES.glob("*.class")},
    }
    assert config["java_argumentos_comunes"] == ["-Xmx2048m", "-Xms1024m"]
    guardar("configuracion.json", config)
    guardar("criterios.json", {
        "esperado": "Con generación literal de información insuficiente, HTTP 200 con el mismo mensaje, citas vacías y modo efectivo no degradado.",
        "comprobar": ["Fragmentos capturados iguales al corpus", "Salida original del generador", "Respuesta pública", "Mismo prompt y contexto que la corrida previa cuando coincidan", "Corpus, perfiles e índices conservados", "JAR habitual actualizado y API saludable"],
        "limites": "Una pregunta conocida y una ejecución por modo; no mide calidad global ni estabilidad. Un error del proveedor no se interpreta como fallo de abstención.",
    })
    print(json.dumps({"preparado": True, "fragmentos": len(puntos), "consultas_enviadas": 0}), flush=True)


def activar():
    config = leer("configuracion.json")
    assert not (SALIDA / "activacion-inicio.json").exists(), "La activación ya fue iniciada."
    assert sha(JAR) == config["jar_anterior_sha256"]
    assert sha(NUEVO) == config["jar_nuevo_sha256"]
    activo = anterior.inspeccionar(base.CONTENEDOR)
    assert activo["Id"] == config["contenedor_id"]
    assert anterior.publico(anterior.entorno(activo)) == config["entorno_base_sin_secretos"]
    RESPALDO.parent.mkdir(parents=True, exist_ok=True)
    with JAR.open("rb") as origen, RESPALDO.open("xb") as destino:
        shutil.copyfileobj(origen, destino)
    guardar("activacion-inicio.json", {"fecha": base.ahora(), "contenedor_id": activo["Id"], "respaldo": str(RESPALDO.relative_to(RAIZ)), "respaldo_sha256": sha(RESPALDO)})
    try:
        base.docker("stop", "--time", "20", activo["Id"])
        shutil.copyfile(NUEVO, JAR)
        assert sha(JAR) == config["jar_nuevo_sha256"]
        base.docker("start", activo["Id"])
        salud = esperar(base.API)
        assert base.docker("exec", activo["Id"], "sha256sum", "/app/app.jar").split()[0] == sha(JAR)
        despues = anterior.inspeccionar(base.CONTENEDOR)
        assert anterior.publico(anterior.entorno(despues)) == config["entorno_base_sin_secretos"]
        guardar("activacion.json", {"fecha": base.ahora(), "actualizada": True, "contenedor_id": despues["Id"], "salud_http": salud, "jar_sha256": sha(JAR), "entorno_conservado": True, "imagen_conservada": despues["Image"] == config["imagen_runtime_comun"], "inicio_contenedor": despues["State"]["StartedAt"]})
        print(json.dumps({"api_actualizada": True, "salud": salud, "consultas_enviadas": 0}), flush=True)
    except Exception as exc:
        base.docker("stop", "--time", "10", activo["Id"])
        shutil.copyfile(RESPALDO, JAR)
        base.docker("start", activo["Id"])
        salud = esperar(base.API)
        guardar("activacion-fallida.json", {"error": type(exc).__name__, "restaurado_jar_anterior": sha(JAR) == config["jar_anterior_sha256"], "salud": salud})
        raise


def consultar(plan=PLAN):
    config = leer("configuracion.json")
    assert leer("activacion.json")["actualizada"]
    guardar("inicio-consultas.json", {"fecha": base.ahora(), "consultas_previstas": len(plan), "reintentos_automaticos": False})
    assert sha(JAR) == config["jar_nuevo_sha256"]
    activo = anterior.inspeccionar(base.CONTENEDOR)
    env_base = anterior.entorno(activo)
    assert anterior.publico(env_base) == config["entorno_base_sin_secretos"]
    for p, huella in config["hashes_fuentes"].items():
        assert sha(RAIZ / p) == huella
    for nombre, huella in config["capturas_clases_sha256"].items():
        assert sha(CLASES / nombre) == huella
    secretos = [v for k, v in env_base.items() if re.search("KEY|TOKEN|PASSWORD|SECRET", k) and v]
    corpus = leer("corpus-antes.json")
    assert base.huella(base.puntos()) == corpus["sha256"]
    ubicaciones = {(p["payload"]["doc_id"], p["payload"]["page"], p["payload"]["chunk_index"]): p for p in corpus["puntos"]}
    resultados, temporales = [], []
    try:
        for modo, valor in plan:
            nombre = "rag-mma-abstencion-real-20261125-" + modo
            env = {**os.environ, **env_base, "RAG_MODO_RECUPERACION": valor, "DIRECTORIO_CAPTURAS": "/capturas"}
            args = ["docker", "run", "-d", "--pull", "never", "--name", nombre, "--label", "codex.evaluacion=" + ETIQUETA, "--network", config["red"], "-p", "127.0.0.1:8081:8080"]
            for clave in sorted({*env_base, "DIRECTORIO_CAPTURAS"}):
                args += ["-e", clave]
            args += ["--mount", f"type=bind,src={JAR},dst=/app/app.jar,readonly", "--mount", f"type=bind,src={CLASES},dst=/app/registro,readonly", "--mount", f"type=bind,src={SALIDA / modo / 'capturas'},dst=/capturas", "--entrypoint", "java", config["imagen_runtime_comun"], *config["java_argumentos_comunes"], "-Dloader.main=RegistroRespuesta", "-Dloader.path=/app/registro", "-cp", "/app/app.jar", "org.springframework.boot.loader.launch.PropertiesLauncher"]
            creado = subprocess.run(args, env=env, capture_output=True, encoding="utf-8")
            if creado.returncode:
                raise RuntimeError("No se pudo iniciar la instancia de " + modo)
            cid = creado.stdout.strip()
            temporales.append({"id": cid, "nombre": nombre, "retirado": False})
            try:
                esperar(API_PRUEBA)
                instancia = anterior.inspeccionar(cid)
                assert anterior.entorno(instancia) == {**env_base, "RAG_MODO_RECUPERACION": valor}
                assert base.docker("exec", cid, "sha256sum", "/app/app.jar").split()[0] == config["jar_nuevo_sha256"]
                guardar(f"{modo}/instancia.json", {"id": cid, "imagen": instancia["Image"], "entorno_sin_secretos": anterior.publico(anterior.entorno(instancia)), "jar_sha256": config["jar_nuevo_sha256"]})
                guardar(f"{modo}/inicializacion.json", base.http(API_PRUEBA + "/inicializar", {}, timeout=35))
                assert base.huella(base.puntos()) == corpus["sha256"]
                solicitud = leer(f"{modo}/natacion-solicitud.json")
                guardar(f"{modo}/natacion-intento.json", {"fecha": base.ahora(), "intentos_permitidos": 1})
                req = urllib.request.Request(API_PRUEBA + "/consultar", data=json.dumps(solicitud, ensure_ascii=False).encode("utf-8"), headers={"Content-Type": "application/json; charset=utf-8"})
                inicio = time.monotonic()
                estado, error = None, None
                try:
                    with urllib.request.urlopen(req, timeout=240) as res:
                        estado, cuerpo = res.status, res.read().decode("utf-8")
                except urllib.error.HTTPError as exc:
                    estado, cuerpo = exc.code, exc.read().decode("utf-8", errors="replace")
                except Exception as exc:
                    cuerpo, error = "", type(exc).__name__
                segundos = round(time.monotonic() - inicio, 3)
                texto(f"{modo}/natacion-respuesta-http.txt", cuerpo)
                try:
                    api = json.loads(cuerpo)
                except json.JSONDecodeError:
                    api = {"texto": cuerpo}
                guardar(f"{modo}/natacion-respuesta-api.json", api)
                llamadas, contexto = anterior.registrar_contexto(modo, "natacion", set(), ubicaciones)
                generaciones = [c for c in llamadas if c["tipo"] == "generacion"]
                gen = generaciones[0] if generaciones else None
                crudo = (SALIDA / gen["respuesta"]).read_text(encoding="utf-8").strip() if gen and gen["respuesta"] else None
                previo = json.loads((ANTERIOR / modo / "natacion-contexto.json").read_text(encoding="utf-8"))
                detalle = {
                    "fecha": base.ahora(), "modalidad": modo, "modo": valor,
                    "http": estado, "segundos_http": segundos, "error_transporte": error,
                    "intentos": 1, "fragmentos_contexto": len(contexto),
                    "perfiles_contexto": dict(Counter(c["id_documento"] for c in contexto)),
                    "llamadas_modelo": llamadas, "salida_original_generador": crudo,
                    "respuesta_api": api.get("respuesta"), "citas_api": len(api.get("citas", [])),
                    "recuperacion": api.get("recuperacion"),
                    "contexto_igual_al_anterior": contexto == previo,
                    "instruccion_generacion_igual_a_anterior": sha(SALIDA / gen["instruccion"]) == sha(ANTERIOR / modo / "capturas/04-instruccion.txt") if gen else None,
                    "criterio_cumplido": estado == 200 and crudo == INSUFICIENTE and api.get("respuesta") == INSUFICIENTE and api.get("citas") == [] and api.get("recuperacion") == {"modo": valor, "degradada": False},
                }
                guardar(f"{modo}/resultado.json", detalle)
                resultados.append(detalle)
                guardar(f"progreso-{len(resultados):02d}.json", resultados)
                print(json.dumps({k: detalle[k] for k in ("modalidad", "http", "segundos_http", "fragmentos_contexto", "citas_api", "criterio_cumplido")}), flush=True)
            finally:
                instancia = anterior.inspeccionar(cid)
                assert instancia["Config"]["Labels"]["codex.evaluacion"] == ETIQUETA
                logs = subprocess.run(["docker", "logs", "--timestamps", cid], capture_output=True, encoding="utf-8")
                traza = logs.stdout + "\n--- STDERR ---\n" + logs.stderr
                for secreto in secretos:
                    traza = traza.replace(secreto, "[SECRETO OMITIDO]")
                texto(f"{modo}/java-traza.txt", traza)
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
        comprobaciones = {
            "corpus_sin_cambios": base.huella(despues) == corpus["sha256"],
            "perfiles_sin_cambios": perfiles == leer("perfiles-antes.json"),
            "esquema_payload_sin_cambios": coleccion["payload_schema"] == leer("coleccion-antes.json")["payload_schema"],
            "configuracion_habitual_conservada": anterior.publico(anterior.entorno(anterior.inspeccionar(base.CONTENEDOR))) == config["entorno_base_sin_secretos"],
            "api_habitual_saludable": esperar(base.API).get("status") == "UP",
            "jar_habitual_actualizado": sha(JAR) == config["jar_nuevo_sha256"] and base.docker("exec", base.CONTENEDOR, "sha256sum", "/app/app.jar").split()[0] == config["jar_nuevo_sha256"],
            "fuentes_sin_cambios": all(sha(RAIZ / p) == h for p, h in config["hashes_fuentes"].items()),
            "consultas_registradas": len(resultados), "temporales": temporales,
            "sin_secretos_en_archivos": not any(s.encode() in p.read_bytes() for s in secretos for p in SALIDA.rglob("*") if p.is_file()),
        }
        guardar("comprobaciones.json", comprobaciones)
    assert len(resultados) == len(plan)


def completar():
    global SALIDA
    origen = SALIDA
    iniciales = leer("resultados.json")
    assert len(iniciales) == 3 and iniciales[0]["criterio_cumplido"]
    for modo in ("bm25", "hibrida"):
        api = leer(f"{modo}/natacion-respuesta-api.json")
        assert api["mensaje"] == "El índice BM25 no está preparado. Ejecute POST /inicializar"
        assert leer(f"{modo}/resultado.json")["fragmentos_contexto"] == 0
    guardar("incidencia-preparacion.json", {
        "causa": "Se omitió POST /inicializar en las instancias diagnósticas. El índice persistente existía, pero cada cliente Java exige preparar su estado local antes de usar BM25.",
        "modalidades_afectadas": ["bm25", "hibrida"],
        "resultado": "Dos peticiones públicas HTTP 503 antes de recuperar contexto y generar; hubo clasificación en Gemini, pero no envío de fragmentos en esos intentos.",
        "correccion_del_ejecutor": "Inicializar cada instancia y comprobar que corpus y esquema no cambian antes de consultar.",
        "completado": "Dos peticiones adicionales, una por modalidad afectada, con la misma pregunta, k, modelo, documentos e instrucciones; sin repetir vectorial.",
        "registro": "Se conservan los tres intentos iniciales y se guardan los dos adicionales en completado-bm25-hibrida/.",
    })
    config = leer("configuracion.json")
    activacion = leer("activacion.json")
    corpus = leer("corpus-antes.json")
    perfiles = leer("perfiles-antes.json")
    coleccion = leer("coleccion-antes.json")
    autorizacion = leer("autorizacion.json")
    SALIDA = origen / "completado-bm25-hibrida"
    SALIDA.mkdir()
    anterior.SALIDA = SALIDA
    base.SALIDA = SALIDA
    guardar("configuracion.json", {**config, "consultas_programadas": 2, "modos": dict(PLAN[1:]), "motivo": "Completar las dos modalidades detenidas por preparación local, registrando por separado los intentos anteriores."})
    guardar("activacion.json", activacion)
    guardar("corpus-antes.json", corpus)
    guardar("perfiles-antes.json", perfiles)
    guardar("coleccion-antes.json", coleccion)
    guardar("autorizacion-origen.json", autorizacion)
    for modo, _ in PLAN[1:]:
        (SALIDA / modo / "capturas").mkdir(parents=True)
        guardar(f"{modo}/natacion-solicitud.json", {"pregunta": PREGUNTA, "k": 18})
    consultar(PLAN[1:])


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("fase", choices=["preparar", "activar", "consultar", "completar"])
    fase = parser.parse_args().fase
    {"preparar": preparar, "activar": activar, "consultar": consultar, "completar": completar}[fase]()
