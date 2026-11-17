"""Comprueba un caso del endpoint temporal, sin reintentos de consultas ni cambios de datos."""

import hashlib
import json
import re
import sys
import time
import urllib.error
import urllib.request
from collections import Counter
from pathlib import Path


def guardar(ruta, valor):
    ruta.write_text(json.dumps(valor, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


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
        solicitud = {"limit": 100, "with_payload": True, "with_vector": True}
        if siguiente is not None:
            solicitud["offset"] = siguiente
        pagina = solicitar("http://localhost:6333/collections/docs_chunks/points/scroll", solicitud)["result"]
        resultado.extend({k: p[k] for k in ("id", "payload", "vector")} for p in pagina["points"])
        siguiente = pagina.get("next_page_offset")
        if siguiente is None:
            return sorted(resultado, key=lambda p: str(p["id"]))


def huella(valor):
    return hashlib.sha256(json.dumps(valor, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode("utf-8")).hexdigest()


caso = sys.argv[1]
assert caso in ("suelo", "sin-respaldo", "sin-respaldo-documental")
salida = Path(__file__).resolve().parent / "06-flujo-completo-low"
capturas = salida / "capturas"
if (salida / f"{caso}-ejecucion.json").exists():
    raise SystemExit("Ya existe esta ejecución; no se sobrescribe ni se repite.")
control = json.loads((salida.parent / "05-lite-thinking-low/preparacion.json").read_text(encoding="utf-8"))
preguntas = {
    "suelo": control["pregunta"],
    "sin-respaldo": "¿Qué estudios universitarios completó Ilia Topuria y qué universidad expidió su título?",
    "sin-respaldo-documental": "¿Cómo describe el corpus la técnica de natación de Pavlovich?",
}
pregunta = preguntas[caso]
entrada = {"pregunta": pregunta, "k": 18}
guardar(salida / f"{caso}-solicitud.json", entrada)
antes = puntos()
referencia = json.loads(Path("documentacion/evaluaciones/embeddings-20261112/entrada.json").read_text(encoding="utf-8-sig"))["puntos"]
assert antes == sorted(referencia, key=lambda p: str(p["id"])), "El corpus difiere de la referencia; no se llama a Gemini."
if caso == "sin-respaldo":
    assert not any(re.search(r"universidad|universitari|título académico", p["payload"]["text"], re.IGNORECASE) for p in antes)
if caso == "sin-respaldo-documental":
    assert not any(re.search(r"nataci|natatorio|piscina|nadar", p["payload"]["text"], re.IGNORECASE) for p in antes)
guardar(salida / f"{caso}-corpus-antes.json", {"fragmentos": len(antes), "sha256": huella(antes)})
for intento in range(30):
    try:
        if solicitar("http://localhost:8081/actuator/health", timeout=3).get("status") == "UP":
            break
    except Exception:
        pass
    time.sleep(2)
else:
    raise SystemExit("La API temporal no está disponible.")
if not (salida / "inicializacion.json").exists():
    guardar(salida / "inicializacion.json", solicitar("http://localhost:8081/inicializar", {}, timeout=30))
previos = {p.name for p in capturas.glob("*-instruccion.txt")}
inicio = time.monotonic()
estado = 200
try:
    respuesta = solicitar("http://localhost:8081/consultar", entrada, timeout=300)
except urllib.error.HTTPError as error:
    estado = error.code
    respuesta = json.loads(error.read().decode("utf-8"))
guardar(salida / f"{caso}-respuesta-api.json", respuesta)
contexto, llamadas = [], []
patron = re.compile(r"\[(C\d+)\] Documento: (.*?) \| ID documento: (.*?) \| Página: (\d+) \| Fragmento: (\d+)\n(.*?)\n---\n", re.DOTALL)
for archivo in sorted(capturas.glob("*-instruccion.txt")):
    if archivo.name in previos:
        continue
    instruccion = archivo.read_text(encoding="utf-8")
    generacion = instruccion.startswith("Respondé la pregunta usando exclusivamente el CONTEXTO.")
    llamadas.append({"tipo": "generacion" if generacion else "clasificacion", "instruccion": archivo.name, "respuesta": archivo.name.replace("-instruccion.txt", "-respuesta.txt")})
    if generacion:
        contexto.extend({"id": m[0], "nombre_fuente": m[1], "id_documento": m[2], "pagina": int(m[3]), "indice_fragmento": int(m[4]), "texto": m[5]} for m in patron.findall(instruccion))
guardar(salida / f"{caso}-contexto.json", contexto)
despues = puntos()
assert despues == antes, "El corpus cambió durante la consulta."
resumen = {
    "http": estado, "segundos": time.monotonic() - inicio,
    "modelo": "gemini-3.5-flash-lite", "thinking_level": "low", "modo": "HIBRIDA", "k": 18,
    "llamadas_modelo": llamadas, "cantidad_llamadas_modelo": len(llamadas),
    "pasajes_contexto": len(contexto), "perfiles_contexto": dict(Counter(p["id_documento"] for p in contexto)),
    "citas_api": len(respuesta.get("citas", [])),
    "devolucion_alternativa_pasajes": respuesta.get("respuesta", "").startswith("No se pudo generar una síntesis completamente respaldada."),
    "corpus_sin_cambios": True, "corpus_sha256": huella(despues),
}
guardar(salida / f"{caso}-ejecucion.json", resumen)
print(json.dumps(resumen, ensure_ascii=True))
print(respuesta.get("respuesta", "").encode("ascii", "backslashreplace").decode())
