"""Una generación de diagnóstico con la misma entrada; no modifica la aplicación."""

import hashlib
import json
import re
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path


def guardar(ruta, datos):
    ruta.write_text(json.dumps(datos, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


class SinRedireccion(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


salida = Path(__file__).resolve().parent
base = salida / "03-flash-3-6-mismo-contexto"
carpeta = salida / "04-generate-content-flash-3-6"
carpeta.mkdir()
modelo = "gemini-3.6-flash"
mensaje = (base / "prompt-reducido-3.txt").read_text(encoding="utf-8")
for nombre in ["prompt-reducido-3.txt", "contexto-seleccionado.json"]:
    (carpeta / nombre).write_bytes((base / nombre).read_bytes())
entorno = Path(".env.gemini").read_text(encoding="utf-8-sig")
coincidencia = re.search(r"^\s*(?:export\s+)?GEMINI_API_KEY\s*=\s*(.*?)\s*$", entorno, re.MULTILINE)
assert coincidencia
clave = coincidencia.group(1).strip().strip('"').strip("'")
assert clave and clave not in mensaje
url = f"https://generativelanguage.googleapis.com/v1beta/models/{modelo}:generateContent"
cuerpo = {"contents": [{"role": "user", "parts": [{"text": mensaje}]}]}
datos = json.dumps(cuerpo, ensure_ascii=False).encode("utf-8")
(carpeta / "solicitud-http-cuerpo.json").write_bytes(datos)
guardar(carpeta / "preparacion.json", {
    "modelo": modelo,
    "protocolo": "generateContent",
    "control": "../03-flash-3-6-mismo-contexto/ejecucion.json",
    "variacion": "Protocolo Gemini: endpoint y formato de solicitud/respuesta; se conservan modelo, pregunta, instrucciones y pasajes. No usa el adaptador de producción.",
    "documentacion": "https://aistudio.google.com/api-reference/generate-content",
    "sha256_mensaje": hashlib.sha256((carpeta / "prompt-reducido-3.txt").read_bytes()).hexdigest(),
    "limite_espera_segundos": 120,
    "llamadas_planeadas": 1,
})
guardar(carpeta / "solicitud-http.json", {
    "metodo": "POST", "url": url,
    "cabeceras": {"x-goog-api-key": "[OCULTA]", "Content-Type": "application/json; charset=utf-8"},
})
ejecucion = {"fecha": datetime.now(timezone.utc).isoformat(), "modelo": modelo, "llamadas_generacion": 1}
guardar(carpeta / "inicio.json", ejecucion)
solicitud = urllib.request.Request(url, data=datos, headers={"x-goog-api-key": clave, "Content-Type": "application/json; charset=utf-8"})
inicio = time.monotonic()
try:
    try:
        respuesta = urllib.request.build_opener(SinRedireccion).open(solicitud, timeout=120)
    except urllib.error.HTTPError as error:
        respuesta = error
    with respuesta:
        texto = respuesta.read().decode("utf-8").replace(clave, "[OCULTA]")
        cabeceras = {nombre: ("[OCULTA]" if nombre.lower() in ["set-cookie", "authorization", "x-goog-api-key"] else valor.replace(clave, "[OCULTA]")) for nombre, valor in respuesta.headers.items()}
        guardar(carpeta / "respuesta-http.json", {"estado": respuesta.code, "cabeceras": cabeceras})
        (carpeta / "respuesta-http-cuerpo.txt").write_text(texto, encoding="utf-8", newline="\n")
        contenido = json.loads(texto)
        candidatos = contenido.get("candidates", [])
        partes = candidatos[0].get("content", {}).get("parts", []) if candidatos else []
        salida_textual = "".join(p["text"] for p in partes if isinstance(p.get("text"), str) and not p.get("thought", False))
        if salida_textual:
            (carpeta / "respuesta-modelo.txt").write_text(salida_textual, encoding="utf-8", newline="\n")
        ejecucion.update({"http": respuesta.code, "generacion_recibida": bool(salida_textual), "finishReason": candidatos[0].get("finishReason") if candidatos else None})
except Exception as error:
    ejecucion.update({"generacion_recibida": False, "tipo_error": type(error).__name__, "mensaje": str(error).replace(clave, "[OCULTA]")})
ejecucion["segundos"] = time.monotonic() - inicio
guardar(carpeta / "ejecucion.json", ejecucion)
print(json.dumps(ejecucion, ensure_ascii=True))
if (carpeta / "respuesta-modelo.txt").exists():
    print((carpeta / "respuesta-modelo.txt").read_text(encoding="utf-8").encode("ascii", "backslashreplace").decode())
