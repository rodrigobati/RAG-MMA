"""Verifica la imagen con el cambio incorporado; no inyecta opciones de generación."""

import hashlib
import json
import time
import urllib.error
import urllib.request
from pathlib import Path


def guardar(nombre, datos):
    (salida / nombre).write_text(json.dumps(datos, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


def solicitar(url, cuerpo=None, timeout=15):
    datos = None if cuerpo is None else json.dumps(cuerpo, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(url, data=datos, headers={"Content-Type": "application/json; charset=utf-8"})
    with urllib.request.urlopen(req, timeout=timeout) as res:
        texto = res.read().decode("utf-8")
        try:
            return json.loads(texto)
        except json.JSONDecodeError:
            return {"texto": texto}


def puntos():
    resultado, siguiente = [], None
    while True:
        req = {"limit": 100, "with_payload": True, "with_vector": True}
        if siguiente is not None:
            req["offset"] = siguiente
        pagina = solicitar("http://localhost:6333/collections/docs_chunks/points/scroll", req)["result"]
        resultado.extend({k: p[k] for k in ("id", "payload", "vector")} for p in pagina["points"])
        siguiente = pagina.get("next_page_offset")
        if siguiente is None:
            return sorted(resultado, key=lambda p: str(p["id"]))


def huella(datos):
    return hashlib.sha256(json.dumps(datos, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode("utf-8")).hexdigest()


salida = Path(__file__).resolve().parent
if (salida / "ejecuciones-api.json").exists():
    raise SystemExit("La corrida ya existe; no se repite ni se sobrescribe.")
preguntas = [
    ("suelo", "¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?"),
    ("sin-respaldo", "¿Cómo describe el corpus la técnica de natación de Pavlovich?"),
]
for nombre, pregunta in preguntas:
    guardar(nombre + "-solicitud.json", {"pregunta": pregunta, "k": 18})
antes = puntos()
referencia = json.loads(Path("documentacion/evaluaciones/embeddings-20261112/entrada.json").read_text(encoding="utf-8-sig"))["puntos"]
assert antes == sorted(referencia, key=lambda p: str(p["id"])), "El corpus cambió: no se consulta al modelo."
guardar("corpus-antes.json", {"fragmentos": len(antes), "sha256": huella(antes)})
for intento in range(30):
    try:
        if solicitar("http://localhost:8081/actuator/health", timeout=3).get("status") == "UP":
            break
    except Exception:
        pass
    time.sleep(2)
else:
    raise SystemExit("La API no está disponible.")
guardar("inicializacion.json", solicitar("http://localhost:8081/inicializar", {}, timeout=30))
ejecuciones = []
for nombre, pregunta in preguntas:
    inicio = time.monotonic()
    estado = 200
    try:
        respuesta = solicitar("http://localhost:8081/consultar", {"pregunta": pregunta, "k": 18}, timeout=300)
    except urllib.error.HTTPError as error:
        estado = error.code
        respuesta = json.loads(error.read().decode("utf-8"))
    guardar(nombre + "-respuesta-api.json", respuesta)
    ejecucion = {
        "caso": nombre, "http": estado, "segundos": round(time.monotonic() - inicio, 3),
        "k": 18, "imagen": "rag-mma-java-api:thinking-low-20261117", "auxiliar_inyeccion": False,
        "recuperacion": respuesta.get("recuperacion"), "citas_devueltas": len(respuesta.get("citas", [])),
        "documentos_citados": sorted({c.get("id_documento") for c in respuesta.get("citas", [])}),
        "devolucion_alternativa_pasajes": respuesta.get("respuesta", "").startswith("No se pudo generar una síntesis completamente respaldada."),
    }
    ejecuciones.append(ejecucion)
    guardar("ejecuciones-api.json", ejecuciones)
    print(json.dumps(ejecucion, ensure_ascii=True), flush=True)
    print(respuesta.get("respuesta", "")[:650].encode("ascii", "backslashreplace").decode(), flush=True)
    if estado != 200:
        break
despues = puntos()
assert antes == despues, "El corpus cambió durante la prueba."
guardar("corpus-despues.json", {"fragmentos": len(despues), "sha256": huella(despues), "sin_cambios": True})
