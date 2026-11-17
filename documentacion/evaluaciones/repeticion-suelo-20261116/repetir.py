import hashlib
import json
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")
salida = Path(__file__).resolve().parent
raiz = salida.parents[2]
temporal = raiz / "backend/Java/target/repeticion-suelo-20261116"
temporal.mkdir(parents=True, exist_ok=True)


def guardar(nombre, datos):
    (salida / nombre).write_text(json.dumps(datos, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def solicitar(url, cuerpo=None, timeout=15):
    datos = None if cuerpo is None else json.dumps(cuerpo, ensure_ascii=False).encode("utf-8")
    peticion = urllib.request.Request(url, data=datos, headers={"Content-Type": "application/json; charset=utf-8"})
    with urllib.request.urlopen(peticion, timeout=timeout) as respuesta:
        return json.load(respuesta)


def leer_puntos():
    puntos, siguiente = [], None
    while True:
        cuerpo = {"limit": 100, "with_payload": True, "with_vector": True}
        if siguiente is not None:
            cuerpo["offset"] = siguiente
        pagina = solicitar("http://localhost:6333/collections/docs_chunks/points/scroll", cuerpo)["result"]
        puntos.extend({k: p[k] for k in ("id", "payload", "vector")} for p in pagina["points"])
        siguiente = pagina.get("next_page_offset")
        if siguiente is None:
            return sorted(puntos, key=lambda p: str(p["id"]))


def huella(puntos):
    return hashlib.sha256(json.dumps(puntos, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode("utf-8")).hexdigest()


for intento in range(12):
    try:
        if solicitar("http://localhost:8081/actuator/health", timeout=3).get("status") == "UP":
            break
    except (urllib.error.URLError, TimeoutError):
        pass
    time.sleep(2)
else:
    raise RuntimeError("La instancia temporal no llegó a estar disponible")

antes = leer_puntos()
(temporal / "puntos-antes.json").write_text(json.dumps(antes, ensure_ascii=False), encoding="utf-8")
referencia = json.loads((raiz / "documentacion/evaluaciones/embeddings-20261112/entrada.json").read_text(encoding="utf-8-sig"))
if antes != sorted(referencia["puntos"], key=lambda p: str(p["id"])):
    raise RuntimeError("El corpus difiere del corpus de referencia; no se llamó a Gemini")

solicitud = json.loads((raiz / "backend/Java/target/comprobacion-k18-20261116/suelo-solicitud.json").read_text(encoding="utf-8"))
guardar("solicitud.json", solicitud)
archivos = ["backend/Java/target/java-api-0.0.1-SNAPSHOT.jar",
            "backend/Java/src/main/java/com/rag/aplicacion/ServicioConsultaDocumental.java",
            "backend/Java/src/main/java/com/rag/aplicacion/ServicioRecuperacionDocumental.java",
            "backend/Java/src/main/java/com/rag/aplicacion/ValidadorRespuestaDocumental.java",
            "backend/Java/src/main/java/com/rag/infraestructura/gemini/ClienteGemini.java"]
configuracion = {
    "fecha": datetime.now(timezone(timedelta(hours=-3))).isoformat(),
    "proveedor": "gemini", "modelo": "gemini-3.5-flash-lite", "k": solicitud["k"],
    "modo": "VECTORIAL", "coleccion": "docs_chunks", "fragmentos": len(antes),
    "vectorizador": "sentence-transformers/all-MiniLM-L6-v2", "dimensiones": 384,
    "distancia": "Cosine", "umbral": 0.2, "corpus_sha256": huella(antes),
    "api": "http://localhost:8081/consultar", "instancia": "temporal con registro del puerto ModeloLenguaje",
    "sha256_archivos": {nombre: hashlib.sha256((raiz / nombre).read_bytes()).hexdigest() for nombre in archivos},
}
guardar("configuracion.json", configuracion)
print("Corpus de referencia comprobado; se ejecuta una consulta con k=18.", flush=True)
inicio = time.monotonic()
estado = 200
try:
    respuesta = solicitar("http://localhost:8081/consultar", solicitud, timeout=300)
except urllib.error.HTTPError as error:
    estado = error.code
    respuesta = {"error_http": estado, "cuerpo": error.read().decode("utf-8", errors="replace")}
finally:
    despues = leer_puntos()
    (temporal / "puntos-despues.json").write_text(json.dumps(despues, ensure_ascii=False), encoding="utf-8")
    guardar("corpus.json", {"sin_cambios": antes == despues, "sha256_antes": huella(antes), "sha256_despues": huella(despues)})

guardar("respuesta-api.json", respuesta)
guardar("ejecucion.json", {"http": estado, "segundos": round(time.monotonic() - inicio, 3),
                           "intentos": 1, "corpus_sin_cambios": antes == despues})
print(json.dumps({"http": estado, "segundos": round(time.monotonic() - inicio, 3),
                  "corpus_sin_cambios": antes == despues, "respuesta": respuesta.get("respuesta", "")[:500]}, ensure_ascii=False), flush=True)
if estado != 200 or antes != despues:
    sys.exit(1)
