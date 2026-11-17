# Captura HTTP: el contexto se envía completo y Gemini devuelve la abstención

El 17 de noviembre de 2026 se realizó **una generación autorizada** con el mensaje de la última prueba de comparación parcial. Se capturaron el cuerpo de la solicitud, las cabeceras con credenciales ocultas y el cuerpo completo de la respuesta.

**Resultado:** la solicitud contiene la pregunta y los tres pasajes íntegros. Gemini respondió HTTP 200 y `status: completed`, pero su único texto fue:

> No hay información suficiente en los documentos proporcionados.

El adaptador Java devolvió exactamente ese texto. **En esta ejecución no se observó pérdida de contexto al enviar el mensaje ni pérdida de una comparación al interpretar la respuesta. La abstención ya venía en el cuerpo recibido del proveedor.**

## Solicitud efectivamente preparada para el intercambio HTTP

El interceptor de red registró el cuerpo antes de enviarlo por el cliente original:

| Campo | Observación |
| --- | --- |
| Método y destino | `POST https://generativelanguage.googleapis.com/v1beta/interactions` |
| Modelo | `gemini-3.5-flash-lite` |
| Revisión API | `2026-05-20` |
| Campos JSON | `model`, `input`, `store` |
| `input` | Cadena de 3.029 caracteres, idéntica al mensaje local y al de la prueba anterior |
| Pregunta | «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?» |
| Pasajes | C5, C12 y C17; los tres textos completos coinciden con las entradas guardadas |
| `store` | `false` |
| Cuerpo JSON | 3.202 bytes; coincide con la longitud y el hash capturados |

Evidencia: [cuerpo JSON enviado](solicitud-http-cuerpo.json), [cabeceras y metadatos](solicitud-http.json), [mensaje local](prompt-reducido-3.txt) y [pasajes con procedencia](contexto-seleccionado.json).

No se sustituyeron la pregunta, las instrucciones, las citas ni el contexto. Se mantuvo la aclaración que permite una comparación parcial. La única variación respecto de la [prueba anterior](../extraccion-comparacion-parcial/02-comparacion-parcial/ejecucion.json) fue la instrumentación de captura.

## Respuesta completa del proveedor y lectura de Java

El [cuerpo completo recibido](respuesta-http-cuerpo.txt) es JSON válido. Los [metadatos HTTP](respuesta-http.json) registran HTTP 200, protocolo HTTP/2 y compresión gzip. El archivo conserva los 770 bytes del cuerpo descomprimido; su hash coincide con la captura y no fue necesario ocultar una credencial dentro de ese cuerpo.

El JSON indica:

- `status: completed` y modelo `gemini-3.5-flash-lite`.
- Dos pasos: `thought` y `model_output`.
- El paso `thought` contiene una firma, sin texto explicativo.
- Un único bloque `model_output`, con un único contenido de tipo `text`: la abstención.
- Uso informado por el proveedor: 766 tokens de entrada, 10 de salida y 776 totales. Son valores reportados por la API, no estimaciones locales.

Se recorrieron todos los campos `text` del JSON: solo existe el de la abstención. La [salida del adaptador](respuesta-adaptador.txt) coincide exactamente con él. No había una comparación adicional en otro bloque textual que el cliente hubiera omitido.

El validador se ejecutó después y volvió a rechazar la abstención sin citas: `verificable_segun_codigo: false`, texto aceptado vacío y ninguna referencia aceptada. Su [resultado](validacion.json) no explica la abstención, que ya estaba presente antes de validar.

## Qué se pudo determinar

Esta captura localiza el comportamiento observado en la respuesta del proveedor: el mensaje enviado incluye la evidencia y el texto recibido ya es la abstención. En esta llamada no se encontró un fallo de transporte del contexto ni de extracción del texto de respuesta.

**No se determinó por qué Gemini eligió abstenerse.** El cuerpo recibido no ofrece esa explicación. La captura no demuestra qué regla de las instrucciones, interpretación del contenido o comportamiento del modelo provoca la decisión, ni permite elegir todavía una corrección. No se realizaron otras variantes ni reintentos.

## Ejecución y conservación

La [ejecución](ejecucion.json) comenzó a las `16:33:35 -03:00`: una llamada de generación y un intercambio HTTP observado, sin reintentos. El tramo medido duró aproximadamente 1,045 segundos e incluye captura y validación local.

Se usaron el JAR original y el adaptador `ClienteGemini` sin modificaciones. El auxiliar [CapturarIntercambioGemini.java](CapturarIntercambioGemini.java), compilado para Java 17, copia el cuerpo repetible de la solicitud para registrarlo y repone los mismos bytes originales de la respuesta para que OkHttp y el adaptador la procesen normalmente. Descomprime una copia para conservar el JSON legible y oculta cabeceras de autenticación o cookies. La clave API no aparece en los archivos guardados.

La [preparación](preparacion.json) conserva la revisión Git, modelo y hashes del mensaje, JAR y auxiliar. El JAR mantiene el SHA-256 `fd4196c0075562b65caf75459c28174c734255960fcc9e7399da2a93481b4056`.

[analisis-http.json](analisis-http.json) registra las comparaciones exactas de solicitud, contexto y respuesta. [comprobaciones.json](comprobaciones.json) confirma que se conservaron los hashes de 91 archivos del sistema y 43 evidencias anteriores. Solo se añadieron archivos de este diagnóstico y su compilado auxiliar en `backend/Java/target/`.

No se modificaron código de producción, configuración ni corpus. No se ejecutaron nueva recuperación, clasificación, ingesta o consulta a las bases, ni se llamó a `/consultar`. No se repitieron las suites del backend y frontend porque no cambió su implementación.

Los controles rápidos del repositorio finalizaron correctamente sobre 336 archivos. Se verificaron los 12 archivos JSON, el JSON del cuerpo de respuesta, los 14 enlaces locales de este informe, los finales de línea LF y la ausencia de la clave API en todos los archivos del diagnóstico.
