"""Servicio privado para generar respuestas con la sesión local de Codex/ChatGPT."""

import argparse
import hmac
import json
import os
import shutil
import subprocess
import tempfile
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path


def entorno_chatgpt():
    excluidas = {"OPENAI_BASE_URL", "OPENAI_API_BASE", "CODEX_BASE_URL", "CHATGPT_BASE_URL", "CODEX_ACCESS_TOKEN"}
    return {nombre: valor for nombre, valor in os.environ.items()
            if not nombre.upper().endswith("_API_KEY") and nombre.upper() not in excluidas}


class GeneradorCodex:
    def __init__(self, ejecutable, modelo="gpt-6.3-astra", tiempo_maximo=270):
        self.ejecutable = ejecutable
        self.modelo = modelo
        self.tiempo_maximo = tiempo_maximo

    def comprobar_sesion(self):
        resultado = subprocess.run([self.ejecutable, "login", "status"], capture_output=True,
                                   env=entorno_chatgpt(), timeout=20)
        texto = (resultado.stdout + resultado.stderr).decode("utf-8", errors="replace").lower()
        if resultado.returncode != 0 or "chatgpt" not in texto or "api key" in texto:
            raise RuntimeError("Iniciá sesión en Codex con ChatGPT antes de arrancar el RAG.")

    def generar(self, instruccion):
        # Un directorio vacío evita cargar instrucciones o archivos del repositorio.
        with tempfile.TemporaryDirectory(prefix="rag_codex_") as temporal:
            salida = Path(temporal) / "respuesta.txt"
            comando = [self.ejecutable, "--no-daemon", "-a", "never", "exec",
                       "--ignore-user-config", "--ephemeral", "--skip-git-repo-check",
                       "--sandbox", "read-only", "--model", self.modelo,
                       "-c", 'forced_login_method="chatgpt"', "-c", 'model_provider="openai"',
                       "-c", 'model_reasoning_effort="low"', "-c", 'web_search="disabled"',
                       "--color", "never", "--cd", temporal, "--output-last-message", str(salida)]
            for funcion in ["shell_tool", "multi_agent", "multi_agent_v2", "apps", "plugins", "hooks",
                            "browser_use", "computer_use", "image_generation", "goals", "fast_mode",
                            "ultrafast_mode", "unbounded_connection_retries"]:
                comando.extend(["--disable", funcion])
            comando.append("-")
            try:
                resultado = subprocess.run(comando, input=instruccion.encode("utf-8"),
                        stdout=subprocess.DEVNULL, stderr=subprocess.PIPE, env=entorno_chatgpt(),
                        timeout=self.tiempo_maximo, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
            except subprocess.TimeoutExpired:
                raise RuntimeError("Codex superó el tiempo de respuesta. No se reintentó la consulta.") from None
            if resultado.returncode != 0:
                raise RuntimeError("Codex no completó la respuesta. Revisá la sesión y la cuota de ChatGPT.")
            if not salida.is_file():
                raise RuntimeError("Codex no devolvió una respuesta.")
            texto = salida.read_text(encoding="utf-8")
            if not texto.strip():
                raise RuntimeError("Codex devolvió una respuesta vacía.")
            return texto


class ServidorCodex(ThreadingHTTPServer):
    def __init__(self, direccion, generador, token):
        if not token.strip():
            raise ValueError("Falta el token privado del servicio local.")
        self.generador = generador
        self.token = token
        self.en_generacion = threading.Lock()
        super().__init__(direccion, ManejadorCodex)


class ManejadorCodex(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def responder(self, estado, cuerpo):
        datos = json.dumps(cuerpo, ensure_ascii=False).encode("utf-8")
        self.send_response(estado)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(datos)))
        self.end_headers()
        self.wfile.write(datos)

    def do_GET(self):
        if self.path != "/salud":
            return self.responder(404, {"error": "Ruta inexistente"})
        self.responder(200, {"servicio": "rag-mma-codex", "estado": "ok", "modelo": self.server.generador.modelo})

    def do_POST(self):
        recibida = self.headers.get("Authorization", "").encode("utf-8")
        esperada = ("Bearer " + self.server.token).encode("utf-8")
        if not hmac.compare_digest(recibida, esperada):
            return self.responder(401, {"error": "Acceso no autorizado"})
        if self.path == "/detener":
            self.responder(200, {"estado": "deteniendo"})
            threading.Thread(target=self.server.shutdown, daemon=True).start()
            return
        if self.path != "/generar":
            return self.responder(404, {"error": "Ruta inexistente"})
        try:
            longitud = int(self.headers.get("Content-Length", "0"))
            if not 0 < longitud <= 1_000_000:
                raise ValueError()
            cuerpo = json.loads(self.rfile.read(longitud).decode("utf-8"))
            instruccion = cuerpo.get("instruccion")
            if not isinstance(instruccion, str) or not instruccion.strip():
                raise ValueError()
        except (ValueError, AttributeError):
            return self.responder(400, {"error": "Se requiere una instrucción de texto"})
        if not self.server.en_generacion.acquire(blocking=False):
            return self.responder(429, {"error": "Codex está procesando otra consulta"})
        try:
            self.responder(200, {"contenido": self.server.generador.generar(instruccion)})
        except RuntimeError as error:
            self.responder(502, {"error": str(error)})
        finally:
            self.server.en_generacion.release()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ruta-codex", default=os.environ.get("CODEX_RUTA") or shutil.which("codex"))
    parser.add_argument("--modelo", default="gpt-6.3-astra")
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--puerto", type=int, default=11435)
    parser.add_argument("--token-file", type=Path, required=True)
    parser.add_argument("--archivo-estado", type=Path)
    args = parser.parse_args()
    if not args.ruta_codex:
        parser.error("No se encontró Codex CLI. Configurá CODEX_RUTA o abrí una terminal de Codex.")
    generador = GeneradorCodex(args.ruta_codex, args.modelo)
    generador.comprobar_sesion()
    token = args.token_file.read_text(encoding="utf-8").strip()
    servidor = ServidorCodex((args.host, args.puerto), generador, token)
    if args.archivo_estado:
        args.archivo_estado.write_text(json.dumps({"pid": os.getpid(), "puerto": args.puerto,
                "modelo": args.modelo}), encoding="utf-8")
    print(f"Codex con ChatGPT disponible en el puerto {args.puerto}.", flush=True)
    try:
        servidor.serve_forever()
    finally:
        servidor.server_close()


if __name__ == "__main__":
    main()
