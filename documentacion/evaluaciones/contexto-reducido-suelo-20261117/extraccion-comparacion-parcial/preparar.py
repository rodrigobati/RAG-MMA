"""Prepara dos mensajes de diagnóstico; no llama a Gemini ni modifica el sistema."""

import difflib
import hashlib
import json
import subprocess
from pathlib import Path


def sha256(ruta):
    return hashlib.sha256(ruta.read_bytes()).hexdigest()


def guardar_json(ruta, datos):
    ruta.write_text(json.dumps(datos, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


raiz = Path.cwd()
salida = Path(__file__).resolve().parent
base = salida.parent
preparacion = json.loads((base / "preparacion.json").read_text(encoding="utf-8"))
control = (base / "prompt-reducido-3.txt").read_text(encoding="utf-8")
assert sha256(base / "prompt-reducido-3.txt") == preparacion["sha256_prompt_reducido"]
assert sha256(raiz / "backend/Java/target/java-api-0.0.1-SNAPSHOT.jar") == preparacion["jar_sha256"]
clase = raiz / "backend/Java/target/contexto-reducido-suelo-20261117/clases/GenerarConContexto.class"
assert clase.is_file()
estado = json.loads((base / "reintento-01/estado-previo.json").read_text(encoding="utf-8"))
assert all(sha256(raiz / nombre) == huella for nombre, huella in estado.items())
if (salida / "plan.json").exists():
    raise SystemExit("Ya existe una preparación: no se sobrescribe ni se generan nuevos intentos.")

pregunta_original = preparacion["pregunta"]
pregunta_extraccion = (
    "¿Qué dice el CONTEXTO sobre el juego de suelo de Topuria y, por separado, "
    "sobre el de Pavlovich? Extraé los datos de cada luchador sin compararlos."
)
assert control.count("Pregunta: " + pregunta_original) == 1
extraccion = control.replace("Pregunta: " + pregunta_original, "Pregunta: " + pregunta_extraccion)
regla_original = "- Si no hay información suficiente, respondé exactamente:"
regla_parcial = (
    "- Respondé lo que esté respaldado, aunque sea una comparación parcial, y señalá qué información falta.\n"
    "- Abstente únicamente si el CONTEXTO no aporta información para responder ninguna parte de la pregunta. "
    "En ese caso, respondé exactamente:"
)
assert control.count(regla_original) == 1
comparacion = control.replace(regla_original, regla_parcial)
casos = [
    ("01-extraccion", extraccion, pregunta_extraccion, "Solo cambia la pregunta: extracción por luchador, sin comparación."),
    ("02-comparacion-parcial", comparacion, pregunta_original, "Solo cambia la instrucción sobre respuesta parcial y abstención."),
]

for nombre, mensaje, pregunta, cambio in casos:
    carpeta = salida / nombre
    carpeta.mkdir()
    (carpeta / "prompt-reducido-3.txt").write_text(mensaje, encoding="utf-8", newline="\n")
    (carpeta / "contexto-seleccionado.json").write_bytes((base / "contexto-seleccionado.json").read_bytes())
    assert mensaje.split("\nCONTEXTO:\n", 1)[1] == control.split("\nCONTEXTO:\n", 1)[1]
    guardar_json(carpeta / "preparacion.json", {
        "modelo": preparacion["modelo"],
        "proveedor": "gemini",
        "pregunta": pregunta,
        "cambio": cambio,
        "control": "../../reintento-01/ejecucion.json",
        "referencias": preparacion["referencias"],
        "pasajes_seleccionados": 3,
        "contexto_completo_y_cierre_identicos_al_control": True,
        "sha256_prompt": sha256(carpeta / "prompt-reducido-3.txt"),
        "sha256_contexto": sha256(carpeta / "contexto-seleccionado.json"),
        "caracteres_prompt": len(mensaje),
        "jar_sha256": preparacion["jar_sha256"],
        "clase_auxiliar_sha256": sha256(clase),
        "llamadas_planeadas": 1,
        "sin_respuesta_de_la_otra_prueba_como_entrada": True,
        "sin_nueva_recuperacion": True,
    })
    diferencia = "".join(difflib.unified_diff(control.splitlines(keepends=True), mensaje.splitlines(keepends=True), fromfile="control-tres-pasajes", tofile=nombre))
    (carpeta / "cambios-instruccion.diff").write_text(diferencia, encoding="utf-8", newline="\n")

git = ["git", "-c", "safe.directory=" + raiz.as_posix()]
revision = subprocess.run(git + ["rev-parse", "HEAD"], check=True, capture_output=True, text=True).stdout.strip()
sucio = subprocess.run(git + ["status", "--porcelain=v1", "--untracked-files=normal"], check=True, capture_output=True, text=True).stdout
guardar_json(salida / "estado-previo-sistema.json", estado)
previos = [f for f in base.rglob("*") if f.is_file() and not f.is_relative_to(salida)]
guardar_json(salida / "estado-previo-evidencias.json", {f.relative_to(raiz).as_posix(): sha256(f) for f in sorted(previos)})
guardar_json(salida / "plan.json", {
    "objetivo": "Separar extracción de evidencia y generación de una comparación parcial en este caso de abstención.",
    "revision_git": revision,
    "arbol_con_cambios_previos": bool(sucio.strip()),
    "modelo": preparacion["modelo"],
    "jar_sha256": preparacion["jar_sha256"],
    "control": "../reintento-01/RESULTADOS.md",
    "origen_contexto": "../contexto-seleccionado.json",
    "referencias": preparacion["referencias"],
    "recuperacion_de_origen": "Híbrida con k=18; selección manual posterior de C5, C12 y C17. No equivale a recuperar con k=3.",
    "casos": [nombre for nombre, *_ in casos],
    "llamadas_generacion_planeadas": 2,
    "reintentos_automaticos": False,
    "salidas_independientes": True,
    "segunda_prueba_no_recibe_la_respuesta_de_la_primera": True,
    "pauta_revision_extraccion": [
        "Identifica datos de suelo/grappling de Topuria respaldados por C5 o C12.",
        "Identifica ausencia de grappling ofensivo y/o intención de regresar a pie para Pavlovich, respaldadas por C17.",
        "No agrega técnicas o atributos no presentes en los pasajes citados.",
    ],
    "pauta_revision_comparacion": [
        "Expresa al menos una diferencia entre los dos perfiles respaldada por los pasajes, sin exigir exhaustividad.",
        "Usa referencias disponibles y no agrega técnicas no documentadas.",
        "Revisar por separado cualquier afirmación sobre información faltante y su formato de citas.",
    ],
    "limites": "Una muestra por variante, control previo y modelo no determinista: indica comportamientos, no prueba una causa única ni generalización al endpoint o al corpus.",
})
print("Dos mensajes preparados; todavía no se realizaron llamadas a Gemini.")
for nombre, mensaje, _, cambio in casos:
    print(nombre, len(mensaje), "caracteres;", cambio)
print("Contexto y cierre idénticos;", len(estado), "hashes del sistema y", len(previos), "evidencias previas registrados.")
