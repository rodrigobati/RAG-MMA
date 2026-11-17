import hashlib
import json
import re
import sys
import time
import urllib.error
import urllib.request
from collections import Counter
from datetime import datetime, timedelta, timezone
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")
salida = Path(__file__).resolve().parent
raiz = salida.parents[2]
temporal = raiz / "backend/Java/target/bm25-hibrida-k18-20261117"
if (salida / "ejecuciones.json").exists():
    raise RuntimeError("Esta carpeta ya contiene resultados; usar una carpeta nueva para otra corrida")
patron_contexto = re.compile(
    r"\[(C\d+)\] Documento: (.*?) \| ID documento: (.*?) \| Página: (\d+) \| Fragmento: (\d+)\n(.*?)\n---\n",
    re.DOTALL,
)


def guardar(ruta, valor):
    ruta.write_text(json.dumps(valor, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def solicitar(url, cuerpo=None, timeout=15):
    datos = None if cuerpo is None else json.dumps(cuerpo, ensure_ascii=False).encode("utf-8")
    solicitud = urllib.request.Request(url, data=datos, headers={"Content-Type": "application/json; charset=utf-8"})
    with urllib.request.urlopen(solicitud, timeout=timeout) as respuesta:
        texto = respuesta.read().decode("utf-8")
        try:
            return json.loads(texto)
        except json.JSONDecodeError:
            return {"texto": texto}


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


def huella(valor):
    return hashlib.sha256(json.dumps(valor, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode("utf-8")).hexdigest()


def esperar(url):
    limite = time.monotonic() + 60
    while time.monotonic() < limite:
        try:
            if solicitar(url, timeout=3).get("status") == "UP":
                return
        except (urllib.error.URLError, TimeoutError):
            pass
        time.sleep(2)
    raise RuntimeError("La API temporal no está disponible: " + url)


antes = leer_puntos()
referencia = json.loads((raiz / "documentacion/evaluaciones/embeddings-20261112/entrada.json").read_text(encoding="utf-8-sig"))
if antes != sorted(referencia["puntos"], key=lambda p: str(p["id"])):
    raise RuntimeError("El corpus difiere de la referencia; no se llamó a Gemini")
guardar(temporal / "puntos-antes.json", antes)
coleccion_antes = solicitar("http://localhost:6333/collections/docs_chunks")["result"]
guardar(salida / "coleccion-antes.json", coleccion_antes)
if "text" not in coleccion_antes.get("payload_schema", {}):
    raise RuntimeError("Falta el índice BM25 de referencia; no se ejecutaron consultas")
por_ubicacion = {(p["payload"]["doc_id"], p["payload"]["page"], p["payload"]["chunk_index"]): p for p in antes}
guardar(salida / "configuracion.json", {
    "fecha": datetime.now(timezone(timedelta(hours=-3))).isoformat(),
    "proveedor": "gemini", "modelo": "gemini-3.5-flash-lite", "k": 18,
    "modalidades": {"bm25": "LEXICA", "hibrida": "HIBRIDA"},
    "coleccion": "docs_chunks", "fragmentos": len(antes), "corpus_sha256": huella(antes),
    "vectorizador": "sentence-transformers/all-MiniLM-L6-v2", "dimensiones": 384,
    "distancia": "Cosine", "umbral_vectorial": 0.2,
    "limite_vectorial_hibrida": 30, "limite_lexico_hibrida": 30, "constante_rrf": 60,
    "saturacion_bm25": 1.2, "normalizacion_bm25": 0.75,
    "jar_sha256": hashlib.sha256((raiz / "backend/Java/target/java-api-0.0.1-SNAPSHOT.jar").read_bytes()).hexdigest(),
    "qdrant_version": solicitar("http://localhost:6333/")["version"],
})
print("Corpus: 55 fragmentos idénticos a la referencia; índice BM25 presente.", flush=True)
resumen = []
try:
    for modo, puerto in (("bm25", 8081), ("hibrida", 8082)):
        carpeta = salida / modo
        capturas = carpeta / "capturas"
        base = f"http://localhost:{puerto}"
        esperar(base + "/actuator/health")
        guardar(carpeta / "inicializacion.json", solicitar(base + "/inicializar", {}, timeout=30))
        print(modo + ": índice validado y recuperación preparada.", flush=True)
        for nombre in ("estilos", "suelo"):
            archivo_final = carpeta / (nombre + "-respuesta-api.json")
            if archivo_final.exists():
                raise RuntimeError("Ya hay resultados para " + modo + "/" + nombre + "; no se sobrescriben")
            solicitud = json.loads((raiz / "backend/Java/target/comprobacion-k18-20261116" / (nombre + "-solicitud.json")).read_text(encoding="utf-8"))
            guardar(carpeta / (nombre + "-solicitud.json"), solicitud)
            archivos_previos = {p.name for p in capturas.glob("*-instruccion.txt")}
            inicio = time.monotonic()
            estado = 200
            try:
                respuesta = solicitar(base + "/consultar", solicitud, timeout=300)
            except urllib.error.HTTPError as error:
                estado = error.code
                contenido = error.read().decode("utf-8", errors="replace")
                try:
                    respuesta = json.loads(contenido)
                except json.JSONDecodeError:
                    respuesta = {"error": contenido}
            duracion = round(time.monotonic() - inicio, 3)
            guardar(archivo_final, respuesta)
            llamadas, contexto = [], []
            for archivo in sorted(capturas.glob("*-instruccion.txt")):
                if archivo.name in archivos_previos:
                    continue
                instruccion = archivo.read_bytes().decode("utf-8")
                es_generacion = instruccion.startswith("Respondé la pregunta usando exclusivamente el CONTEXTO.")
                archivo_respuesta = archivo.with_name(archivo.name.replace("-instruccion.txt", "-respuesta.txt"))
                llamadas.append({"tipo": "generacion" if es_generacion else "clasificacion", "instruccion": str(archivo.relative_to(carpeta)).replace("\\", "/"),
                                 "respuesta": str(archivo_respuesta.relative_to(carpeta)).replace("\\", "/") if archivo_respuesta.exists() else None})
                if not es_generacion:
                    continue
                for cid, fuente, docid, pagina, indice, texto in patron_contexto.findall(instruccion):
                    punto = por_ubicacion[(docid, int(pagina), int(indice))]
                    if texto != punto["payload"]["text"]:
                        raise RuntimeError("El contexto no coincide con el pasaje original: " + cid)
                    contexto.append({"id": cid, "id_punto": punto["id"], "id_documento": docid, "nombre_fuente": fuente,
                                     "pagina": int(pagina), "indice_fragmento": int(indice), "texto": texto})
            guardar(carpeta / (nombre + "-contexto.json"), contexto)
            detalle = {"modalidad": modo, "pregunta": nombre, "http": estado, "segundos_http": duracion,
                       "intentos": 1, "llamadas_modelo": llamadas, "fragmentos_contexto": len(contexto),
                       "perfiles_contexto": dict(Counter(c["id_documento"] for c in contexto)),
                       "citas_api": len(respuesta.get("citas", [])),
                       "perfiles_citas_api": dict(Counter(c["id_documento"] for c in respuesta.get("citas", []))),
                       "devolucion_de_pasajes": respuesta.get("respuesta", "").startswith("No se pudo generar")}
            guardar(carpeta / (nombre + "-ejecucion.json"), detalle)
            resumen.append(detalle)
            guardar(salida / "ejecuciones.json", resumen)
            print(json.dumps({k: detalle[k] for k in ("modalidad", "pregunta", "http", "segundos_http", "fragmentos_contexto", "perfiles_contexto", "citas_api", "devolucion_de_pasajes")}, ensure_ascii=False), flush=True)
finally:
    despues = leer_puntos()
    guardar(temporal / "puntos-despues.json", despues)
    coleccion_despues = solicitar("http://localhost:6333/collections/docs_chunks")["result"]
    guardar(salida / "coleccion-despues.json", coleccion_despues)
    comprobacion = {"corpus_sin_cambios": antes == despues, "corpus_sha256_antes": huella(antes), "corpus_sha256_despues": huella(despues),
                    "esquema_payload_sin_cambios": coleccion_antes["payload_schema"] == coleccion_despues["payload_schema"],
                    "consultas_registradas": len(resumen)}
    guardar(salida / "comprobaciones.json", comprobacion)
    print(json.dumps(comprobacion), flush=True)
if antes != despues or len(resumen) != 4 or any(r["http"] != 200 for r in resumen):
    sys.exit(1)
