import json
import os
import subprocess
import threading
import unittest
import urllib.error
import urllib.request
from pathlib import Path
from unittest.mock import patch

from codex_local import GeneradorCodex, ServidorCodex, entorno_chatgpt


class PruebaGenerador(unittest.TestCase):
    def test_utiliza_chatgpt_sin_claves_y_entrega_el_contexto_sin_modificarlo(self):
        def ejecutar(comando, **opciones):
            self.assertEqual(b"Pregunta nueva\nCONTEXTO: evidencia [C1]", opciones["input"])
            self.assertIn('forced_login_method="chatgpt"', comando)
            self.assertIn("--ignore-user-config", comando)
            self.assertIn("--ephemeral", comando)
            self.assertIn("read-only", comando)
            self.assertNotIn("OPENAI_API_KEY", opciones["env"])
            self.assertNotIn("GEMINI_API_KEY", opciones["env"])
            salida = Path(comando[comando.index("--output-last-message") + 1])
            self.assertEqual([], list(salida.parent.iterdir()))
            salida.write_text("Respuesta respaldada. [C1]", encoding="utf-8")
            return subprocess.CompletedProcess(comando, 0)

        with patch.dict(os.environ, {"OPENAI_API_KEY": "ficticia", "GEMINI_API_KEY": "ficticia"}), \
                patch("codex_local.subprocess.run", side_effect=ejecutar) as proceso:
            texto = GeneradorCodex("codex").generar("Pregunta nueva\nCONTEXTO: evidencia [C1]")
        self.assertEqual("Respuesta respaldada. [C1]", texto)
        self.assertEqual(1, proceso.call_count)

    def test_rechaza_login_con_clave_api(self):
        result = subprocess.CompletedProcess([], 0, b"Logged in using an API key", b"")
        with patch("codex_local.subprocess.run", return_value=result):
            with self.assertRaisesRegex(RuntimeError, "ChatGPT"):
                GeneradorCodex("codex").comprobar_sesion()

    def test_acepta_sesion_chatgpt(self):
        result = subprocess.CompletedProcess([], 0, b"Logged in using ChatGPT", b"")
        with patch("codex_local.subprocess.run", return_value=result):
            GeneradorCodex("codex").comprobar_sesion()

    def test_propaga_fallo_sin_reintento(self):
        with patch("codex_local.subprocess.run", return_value=subprocess.CompletedProcess([], 1)) as proceso:
            with self.assertRaisesRegex(RuntimeError, "sesión y la cuota"):
                GeneradorCodex("codex").generar("consulta")
        self.assertEqual(1, proceso.call_count)

    def test_timeout_no_se_reintenta(self):
        with patch("codex_local.subprocess.run", side_effect=subprocess.TimeoutExpired("codex", 1)) as proceso:
            with self.assertRaisesRegex(RuntimeError, "No se reintentó"):
                GeneradorCodex("codex").generar("consulta")
        self.assertEqual(1, proceso.call_count)

    def test_rechaza_la_ausencia_de_respuesta(self):
        with patch("codex_local.subprocess.run", return_value=subprocess.CompletedProcess([], 0)):
            with self.assertRaisesRegex(RuntimeError, "no devolvió"):
                GeneradorCodex("codex").generar("consulta")

    def test_rechaza_la_respuesta_vacia(self):
        def ejecutar(comando, **opciones):
            Path(comando[comando.index("--output-last-message") + 1]).write_text(" ", encoding="utf-8")
            return subprocess.CompletedProcess(comando, 0)
        with patch("codex_local.subprocess.run", side_effect=ejecutar):
            with self.assertRaisesRegex(RuntimeError, "vacía"):
                GeneradorCodex("codex").generar("consulta")

    def test_elimina_proveedores_alternativos_y_tokens_de_automatizacion(self):
        with patch.dict(os.environ, {"OPENAI_BASE_URL": "http://invalido", "CODEX_ACCESS_TOKEN": "ficticio"}):
            self.assertNotIn("OPENAI_BASE_URL", entorno_chatgpt())
            self.assertNotIn("CODEX_ACCESS_TOKEN", entorno_chatgpt())


class GeneradorDePrueba:
    modelo = "modelo-de-prueba"

    def __init__(self):
        self.llamadas = []

    def generar(self, instruccion):
        self.llamadas.append(instruccion)
        if instruccion == "fallar":
            raise RuntimeError("Codex no completó la respuesta")
        return "Evidencia con tilde: mitigación. [C1]"


class PruebaHttp(unittest.TestCase):
    def setUp(self):
        self.generador = GeneradorDePrueba()
        self.servidor = ServidorCodex(("127.0.0.1", 0), self.generador, "token-ficticio")
        self.hilo = threading.Thread(target=self.servidor.serve_forever, daemon=True)
        self.hilo.start()
        self.url = "http://127.0.0.1:" + str(self.servidor.server_port)

    def tearDown(self):
        self.servidor.shutdown()
        self.servidor.server_close()
        self.hilo.join()

    def solicitar(self, path="/generar", body=None, token="token-ficticio", method="POST"):
        datos = json.dumps(body).encode() if body is not None else None
        request = urllib.request.Request(self.url + path, data=datos, method=method,
                headers={"Content-Type": "application/json", "Authorization": "Bearer " + token})
        try:
            with urllib.request.urlopen(request) as response:
                return response.status, json.loads(response.read())
        except urllib.error.HTTPError as error:
            try:
                return error.code, json.loads(error.read())
            finally:
                error.close()

    def test_no_genera_sin_autenticacion(self):
        self.assertEqual(401, self.solicitar(body={"instruccion": "nueva"}, token="incorrecto")[0])
        self.assertEqual([], self.generador.llamadas)

    def test_acepta_preguntas_y_contextos_nuevos(self):
        for pregunta in ["Una consulta distinta", "Otra vulnerabilidad y otro contexto"]:
            status, body = self.solicitar(body={"instruccion": pregunta})
            self.assertEqual(200, status)
            self.assertEqual("Evidencia con tilde: mitigación. [C1]", body["contenido"])
        self.assertEqual(2, len(self.generador.llamadas))

    def test_rechaza_entradas_sin_texto(self):
        for body in [{}, {"instruccion": ""}, {"instruccion": 1}, []]:
            self.assertEqual(400, self.solicitar(body=body)[0])
        self.assertEqual([], self.generador.llamadas)

    def test_los_fallos_no_se_presentan_como_respuestas(self):
        self.assertEqual(502, self.solicitar(body={"instruccion": "fallar"})[0])

    def test_consulta_simultanea_se_rechaza_sin_gasto_adicional(self):
        self.servidor.en_generacion.acquire()
        try:
            self.assertEqual(429, self.solicitar(body={"instruccion": "otra"})[0])
            self.assertEqual([], self.generador.llamadas)
        finally:
            self.servidor.en_generacion.release()

    def test_salud_y_rutas_inexistentes(self):
        self.assertEqual(200, self.solicitar("/salud", method="GET")[0])
        self.assertEqual(404, self.solicitar("/otra", method="GET")[0])
        self.assertEqual(404, self.solicitar("/otra", body={"instruccion": "x"})[0])

    def test_requiere_token_para_iniciar(self):
        with self.assertRaises(ValueError):
            ServidorCodex(("127.0.0.1", 0), self.generador, " ")

    def test_detiene_el_servidor_sin_ejecutar_codex(self):
        self.assertEqual(200, self.solicitar("/detener")[0])
        self.hilo.join(timeout=2)
        self.assertFalse(self.hilo.is_alive())
        self.assertEqual([], self.generador.llamadas)


if __name__ == "__main__":
    unittest.main()
