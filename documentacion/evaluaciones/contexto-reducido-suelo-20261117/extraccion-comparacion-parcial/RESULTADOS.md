# Diagnóstico: extracción y comparación parcial

El 17 de noviembre de 2026 se ejecutaron las dos pruebas autorizadas con Gemini y los mismos tres pasajes. **Ambas devolvieron HTTP 200 y la abstención literal.** No se obtuvo una extracción de datos ni una comparación parcial.

## Resultados ejecutados

| Prueba | Variación respecto del control con tres pasajes | HTTP | Texto del modelo | Tramo medido |
| --- | --- | --- | --- | --- |
| 01: extracción | Solo la pregunta: solicitar datos de cada luchador, sin compararlos | 200 | Abstención literal | 3,919 s |
| 02: comparación parcial | Solo la instrucción sobre respuesta parcial y abstención; pregunta original conservada | 200 | Abstención literal | 4,180 s |

La respuesta original de ambas fue:

> No hay información suficiente en los documentos proporcionados.

Se realizó una llamada por prueba: **dos generaciones completadas, sin reintentos ni juez LLM adicional**. El auxiliar mide desde antes de llamar al cliente hasta después de capturar el texto y validar sus referencias; los tiempos incluyen esas operaciones locales.

Entradas y salidas de extracción: [mensaje](01-extraccion/prompt-reducido-3.txt), [diferencia con el control](01-extraccion/cambios-instruccion.diff), [respuesta original](01-extraccion/respuesta-reducido-3.txt), [HTTP](01-extraccion/http.json), [ejecución](01-extraccion/ejecucion.json) y [validación](01-extraccion/validacion.json).

Entradas y salidas de comparación parcial: [mensaje](02-comparacion-parcial/prompt-reducido-3.txt), [diferencia con el control](02-comparacion-parcial/cambios-instruccion.diff), [respuesta original](02-comparacion-parcial/respuesta-reducido-3.txt), [HTTP](02-comparacion-parcial/http.json), [ejecución](02-comparacion-parcial/ejecucion.json) y [validación](02-comparacion-parcial/validacion.json).

## Qué se cambió para diagnosticar

El [plan previo](plan.json) quedó guardado antes de hacer las llamadas. La referencia fue la [ejecución anterior con tres pasajes](../reintento-01/RESULTADOS.md), que había terminado en HTTP 200 y abstención. Ese control no se volvió a ejecutar.

En la primera prueba se conservó la instrucción original y se reemplazó únicamente la pregunta por:

> ¿Qué dice el CONTEXTO sobre el juego de suelo de Topuria y, por separado, sobre el de Pavlovich? Extraé los datos de cada luchador sin compararlos.

En la segunda se conservó la pregunta original de comparación y se sustituyó la condición de abstención por estas instrucciones:

> Respondé lo que esté respaldado, aunque sea una comparación parcial, y señalá qué información falta.

> Abstente únicamente si el CONTEXTO no aporta información para responder ninguna parte de la pregunta. En ese caso, respondé exactamente:

A continuación se mantuvo la misma frase literal de abstención. Las demás instrucciones, incluidas las de usar únicamente el contexto y citar cada línea factual, conservaron su texto.

Las llamadas fueron independientes: **la segunda no recibió la respuesta de la primera**. No se agregaron al mensaje los datos que se esperaba encontrar, ni ejemplos de una comparación correcta.

## Evidencia documental y revisión del contenido

Antes de ejecutar se fijó una pauta de revisión en el plan. Se esperaba comprobar si el modelo identificaba estos datos disponibles en los textos:

| Pasaje conservado | Contenido pertinente identificado por lectura del documento |
| --- | --- |
| C5: Topuria, página 2, fragmento 3 | Describe una transición de pie a suelo fluida y agresiva. |
| C12: Topuria, página 1, fragmento 1 | Describe grappling ofensivo y transiciones hacia control o intentos de finalización. |
| C17: Pavlovich, página 2, fragmento 4 | Indica que no utiliza grappling ofensivo y busca regresar a pie. |

Se conservaron los textos completos, las palabras cortadas, la procedencia y los identificadores originales. Los pasajes están en [contexto-seleccionado.json](01-extraccion/contexto-seleccionado.json); la copia de la segunda prueba es idéntica.

La lectura documental permite formular una diferencia limitada entre los perfiles. No equivale a disponer de una descripción exhaustiva de posiciones, técnicas o defensas de suelo, ni a verificar externamente la exactitud de los documentos.

La revisión manual de las dos salidas encontró únicamente la abstención: ninguna afirmación descriptiva extraída, ninguna comparación y ninguna cita. Por lo tanto, no hay afirmaciones generadas que puedan contrastarse semánticamente con esos pasajes. El detalle se conserva en [analisis.json](analisis.json).

## Qué permite concluir

- La abstención se reprodujo también con una solicitud de extracción: el comportamiento observado no se limita a la pregunta de comparación.
- Permitir expresamente una respuesta parcial no bastó en la segunda ejecución.
- Las llamadas actuales fueron atendidas con HTTP 200; no se repitió el HTTP 503 del primer intento histórico.
- La abstención ya estaba presente en el texto devuelto por el cliente antes de validar referencias. En estas ejecuciones, el validador no descartó una comparación que el modelo hubiera generado.

El validador original rechazó ambas abstenciones porque no llevan referencias: `verificable_segun_codigo: false`, texto aceptado vacío y ninguna cita aceptada. Esto vuelve a mostrar la incompatibilidad entre permitir una abstención sin citas en el mensaje y exigir referencias por línea en el validador. Ese rechazo posterior no explica la elección de abstenerse.

**No se determinó una causa única.** Hay una muestra por variante y un control anterior, sin un control contemporáneo repetido. No se puede atribuir el resultado exclusivamente al modelo, a una regla del mensaje, a los cortes de los fragmentos o a la integración. Tampoco se demostró una corrección aplicable a otras preguntas o al sistema completo.

La evidencia disponible guarda el mensaje local, el estado HTTP y el texto interpretado por el adaptador; no el cuerpo JSON completo de las solicitudes y respuestas HTTP. La lectura de `ClienteGemini` y `ClienteHttpAutenticado` muestra que serializan el mensaje como `input` y extraen texto de la respuesta completada, pero esa lectura no sustituye una captura de lo efectivamente enviado y recibido. Esa auditoría queda pendiente; no se instrumentó ni se hizo una tercera llamada.

## Condiciones conservadas y alcance

- Modelo: `gemini-3.5-flash-lite`; mismo adaptador Java y mismo auxiliar compilado que en el control.
- Mismo JAR: SHA-256 `fd4196c0075562b65caf75459c28174c734255960fcc9e7399da2a93481b4056`. La revisión Git y el estado con cambios previos están registrados en el plan.
- Mismos bloques C5, C12 y C17 y mismo cierre del mensaje. No se renumeraron ni reescribieron.
- Selección manual procedente de la recuperación híbrida anterior con k=18; no equivale a ejecutar una búsqueda con k=3.
- Sin nueva clasificación, recuperación, ingesta o consulta a las bases; no se invocó `/consultar`.
- Sin cambios en el código de producción, configuración, corpus o auxiliar de generación. Solo se añadieron los archivos de este diagnóstico.

[comprobaciones.json](comprobaciones.json) registra la conservación de 91 hashes del sistema y de 20 archivos de evidencia anteriores, además de la coincidencia de contextos, mensajes con su preparación, modelo y auxiliar. Se guardaron las huellas previas del [sistema](estado-previo-sistema.json) y de las [evidencias](estado-previo-evidencias.json).

El script [preparar.py](preparar.py) permite revisar cómo se construyeron los dos mensajes; no realiza llamadas a Gemini y evita sobrescribir una preparación existente. Para ejecutar se reutilizó [GenerarConContexto.java](../GenerarConContexto.java) en dos contenedores descartables con el JAR original. No se repitieron las suites del backend y frontend porque no hubo cambios en su implementación.

Los controles rápidos del repositorio finalizaron correctamente sobre 319 archivos. Se verificaron los 15 JSON, los 21 enlaces locales de este informe, la sintaxis del preparador y los finales de línea LF del diagnóstico.
