import hashlib
import json
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")
raiz = Path(__file__).resolve().parents[4]
salida = Path(__file__).resolve().parent
anterior = raiz / "backend/Java/target/prueba-cinco-perfiles-gemini-20261106-220201"


def guardar(nombre, valor):
    (salida / nombre).write_text(
        json.dumps(valor, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )


def solicitar(url, cuerpo=None, timeout=15):
    datos = None if cuerpo is None else json.dumps(cuerpo).encode("utf-8")
    solicitud = urllib.request.Request(
        url, data=datos, headers={"Content-Type": "application/json; charset=utf-8"}
    )
    with urllib.request.urlopen(solicitud, timeout=timeout) as respuesta:
        return json.load(respuesta)


def leer_puntos():
    puntos = []
    siguiente = None
    while True:
        cuerpo = {"limit": 100, "with_payload": True, "with_vector": True}
        if siguiente is not None:
            cuerpo["offset"] = siguiente
        pagina = solicitar("http://localhost:6333/collections/docs_chunks/points/scroll", cuerpo)["result"]
        puntos.extend({clave: punto[clave] for clave in ("id", "payload", "vector")} for punto in pagina["points"])
        siguiente = pagina.get("next_page_offset")
        if siguiente is None:
            return sorted(puntos, key=lambda punto: str(punto["id"]))


def huella(puntos):
    texto = json.dumps(puntos, ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(texto.encode("utf-8")).hexdigest()


salud = solicitar("http://localhost:8080/actuator/health")
if salud.get("status") != "UP":
    raise RuntimeError("La API no está disponible")

antes = leer_puntos()
guardar("puntos-antes.json", antes)
entrada = json.loads((raiz / "documentacion/evaluaciones/embeddings-20261112/entrada.json").read_text(encoding="utf-8-sig"))
esperados = sorted(entrada["puntos"], key=lambda punto: str(punto["id"]))
if antes != esperados:
    raise RuntimeError("El corpus actual difiere del corpus guardado; no se ejecutaron consultas a Gemini")

jar = raiz / "backend/Java/target/java-api-0.0.1-SNAPSHOT.jar"
configuracion = {
    "fecha": datetime.now(timezone(timedelta(hours=-3))).isoformat(),
    "proveedor": "gemini", "modelo": "gemini-3.5-flash-lite", "k": 18,
    "modo": "VECTORIAL", "coleccion": "docs_chunks", "fragmentos": len(antes),
    "vectorizador": "sentence-transformers/all-MiniLM-L6-v2", "dimensiones": 384,
    "distancia": "Cosine", "umbral": 0.2, "corpus_sha256": huella(antes),
    "jar_sha256": hashlib.sha256(jar.read_bytes()).hexdigest(),
    "referencia_k6": str(anterior.relative_to(raiz)),
}
guardar("configuracion.json", configuracion)
print("Corpus comprobado:", len(antes), "fragmentos idénticos a los guardados", flush=True)

ejecuciones = []
try:
    for nombre in ("estilos", "suelo"):
        solicitud = json.loads((anterior / f"{nombre}-solicitud.json").read_text(encoding="utf-8-sig"))
        solicitud["k"] = 18
        guardar(f"{nombre}-solicitud.json", solicitud)
        for intento in (1, 2):
            inicio = time.monotonic()
            estado = 200
            try:
                respuesta = solicitar("http://localhost:8080/consultar", solicitud, timeout=300)
            except urllib.error.HTTPError as error:
                estado = error.code
                respuesta = {"error_http": estado, "cuerpo": error.read().decode("utf-8", errors="replace")}
            except Exception as error:
                estado = 0
                respuesta = {"error": type(error).__name__, "mensaje": str(error)}
            guardar(f"{nombre}-intento{intento}.json", respuesta)
            ejecucion = {"pregunta": nombre, "intento": intento, "http": estado,
                         "segundos": round(time.monotonic() - inicio, 3),
                         "citas": len(respuesta.get("citas", [])),
                         "perfiles_citados": sorted({c["id_documento"] for c in respuesta.get("citas", [])}),
                         "respuesta": respuesta.get("respuesta", "")}
            ejecuciones.append(ejecucion)
            guardar("ejecuciones.json", ejecuciones)
            print(json.dumps(ejecucion, ensure_ascii=False), flush=True)
            if estado != 503 or intento == 2:
                break
            time.sleep(2)
finally:
    despues = leer_puntos()
    guardar("puntos-despues.json", despues)
    resultado = {"corpus_sin_cambios": antes == despues, "corpus_sha256_antes": huella(antes),
                 "corpus_sha256_despues": huella(despues),
                 "preguntas_con_http_200": sorted({e["pregunta"] for e in ejecuciones if e["http"] == 200})}
    guardar("comprobaciones.json", resultado)
    print(json.dumps(resultado), flush=True)

if antes != despues or len(resultado["preguntas_con_http_200"]) != 2:
    sys.exit(1)
