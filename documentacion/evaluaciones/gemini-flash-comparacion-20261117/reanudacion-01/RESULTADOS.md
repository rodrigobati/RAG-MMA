# La comparación respondió con `thinking_level=low` en una ejecución temporal

**Actualización posterior:** el usuario autorizó incorporar el ajuste. Se aplicó al cliente Java, pasó `mvn verify` y se verificó la imagen actualizada sin auxiliares. La [validación de implementación](../../implementacion-thinking-low-20261117/RESULTADOS.md) registra el estado actual. El cuerpo siguiente conserva el diagnóstico previo a la aprobación.

El 17 de noviembre de 2026 se encontró una configuración candidata que produjo la comparación buscada: **el mismo Gemini 3.5 Flash-Lite, agregando `generation_config.thinking_level=low`**. Funcionó con los tres pasajes seleccionados y después mediante `/consultar`, con recuperación híbrida y k=18.

**El ajuste no está incorporado al sistema.** Se probó mediante auxiliares temporales con el JAR original. La API temporal ya se detuvo y eliminó; las fuentes y la configuración persistida permanecen intactas. Se preparó un [parche para revisión, sin aplicarlo](PROPUESTA_NO_APLICADA.patch).

## Resultado de la consulta completa

Pregunta original:

> ¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?

Respuesta de la API temporal, HTTP 200, en aproximadamente 9,205 segundos:

> - Topuria presenta una transición de pie a suelo fluida y agresiva, conectando golpes duros y tomando ángulos desde allí. [C5]
> - Pavlovich no utiliza el grappling de forma ofensiva y su intención técnica es siempre regresar a pie. [C17]

Se recuperaron **18 pasajes de cinco perfiles**. La respuesta final utilizó **dos citas de los dos luchadores preguntados** y no recurrió a la devolución alternativa de pasajes.

La revisión manual encontró respaldo para ambas afirmaciones: C5 describe la transición y los golpes de Topuria; C17 indica que Pavlovich no emplea grappling ofensivo y busca regresar a pie. C5 termina con una palabra cortada después de «ángulos p»: la respuesta no completa ese adjetivo. Se considera una comparación básica, no una descripción exhaustiva del juego de suelo.

El mensaje completo de generación —pregunta, instrucciones y 18 bloques— es **idéntico byte por byte** al de la [prueba híbrida anterior que se abstuvo](../../bm25-hibrida-k18-20261117/hibrida/capturas/04-instruccion.txt). No se agregaron datos de los luchadores ni se cambió la recuperación para obtener esta salida.

Evidencia: [solicitud](06-flujo-completo-low/suelo-solicitud.json), [contexto](06-flujo-completo-low/suelo-contexto.json), [respuesta pública](06-flujo-completo-low/suelo-respuesta-api.json), [ejecución](06-flujo-completo-low/suelo-ejecucion.json), [entrada de generación](06-flujo-completo-low/capturas/02-instruccion.txt), [solicitud enviada a Gemini](06-flujo-completo-low/capturas/02-solicitud-http.json) y [texto original recibido](06-flujo-completo-low/capturas/02-respuesta.txt).

## Comprobaciones realizadas

| Caso | Resultado observado |
| --- | --- |
| Mismos tres pasajes y mismo mensaje del control, agregando `low` | HTTP 200. Dos afirmaciones aceptadas por el validador y respaldadas por C5, C12 y C17. |
| Consulta original completa, híbrida, k=18 | HTTP 200. Comparación con dos afirmaciones y dos citas; sin devolución alternativa de pasajes. |
| Estudios universitarios de Topuria, ausentes del corpus | **Fallo funcional:** clasificación estructurada y respuesta sobre ranking, ajena a la pregunta. No pasó por generación documental. |
| Técnica de natación de Pavlovich, ausente del corpus | Clasificación semántica y abstención literal del generador. La API devolvió pasajes por su comportamiento existente ante abstenciones sin citas. |

La prueba aislada se conserva en [05-lite-thinking-low](05-lite-thinking-low/ejecucion.json). La solicitud difiere del [control con Flash-Lite](../../contexto-reducido-suelo-20261117/captura-http-comparacion-parcial/solicitud-http-cuerpo.json) únicamente al agregar `generation_config: {"thinking_level": "low"}`. La tercera línea del texto original, sobre información faltante, no llevaba citas y el validador la descartó; las dos afirmaciones descriptivas sí quedaron aceptadas. En la consulta completa solo se generaron las dos afirmaciones citadas.

La documentación oficial de [razonamiento de Gemini](https://aistudio.google.com/docs/thinking) declara `minimal` como valor predeterminado de Gemini 3.5 Flash-Lite y admite `low`. Esa es la base técnica de la opción ensayada. El proveedor siguió reportando cero tokens `thought` en la prueba aislada: **no se atribuye el resultado a un aumento demostrado de razonamiento interno**.

### Preguntas sin respaldo: resultados y límites

La [pregunta universitaria](06-flujo-completo-low/sin-respaldo-solicitud.json) produjo [esta respuesta errónea](06-flujo-completo-low/sin-respaldo-respuesta-api.json): «No hay una posicion de ranking registrada para Ilia Topuria.» El [clasificador](06-flujo-completo-low/capturas/03-respuesta.txt) eligió `ESTRUCTURADA` por tratarla como un dato factual exacto.

La lectura del código explica la respuesta de ranking una vez elegida esa vía: [ServicioConsultasEstructuradas.java](../../../../backend/Java/src/main/java/com/rag/aplicacion/ServicioConsultasEstructuradas.java), línea 333, busca `top` por subcadena, y el helper de la línea 537 usa `contains`. Por lo tanto, coincide dentro de `Topuria`. **Ese problema no se corrigió.** No se ejecutó este caso con la configuración previa, de modo que no se atribuye la decisión del clasificador exclusivamente al ajuste `low`.

Para comprobar específicamente la abstención documental se ejecutó además [la pregunta de natación](06-flujo-completo-low/sin-respaldo-documental-solicitud.json), verificando antes que el corpus no contiene ese tema. El [texto original del generador](06-flujo-completo-low/capturas/05-respuesta.txt) fue:

> No hay información suficiente en los documentos proporcionados.

No inventó una técnica de natación. Sin embargo, la [respuesta pública](06-flujo-completo-low/sin-respaldo-documental-respuesta-api.json) presenta 18 pasajes: el validador rechaza esa abstención sin citas y activa la alternativa existente. **Esto verifica la abstención del generador, pero no constituye una abstención limpia de la API.** Esa presentación sigue pendiente.

## Intentos con otros modelos y ruta de generación

En esta reanudación, Gemini 3.5 Flash y Gemini 3.6 Flash devolvieron HTTP 503 por alta demanda. La misma entrada con 3.6 mediante `generateContent` también devolvió HTTP 503; no se demostró una ventaja de esa ruta.

Se consultó [la lista de modelos con la clave existente](modelos-disponibles.json), HTTP 200. Gemini 2.5 Flash se preparó pero **no se llamó**: su [documentación](https://aistudio.google.com/docs/models/gemini-2.5-flash) anuncia una redirección a Flash-Lite a partir del 1 de diciembre de 2026. El descarte está registrado en [no-ejecutado.json](02-flash-2-5-mismo-contexto/no-ejecutado.json).

Total de esta reanudación: **nueve llamadas al modelo intentadas**, tres HTTP 503 y seis textos recibidos. Los seis corresponden a tres clasificaciones y tres generaciones documentales; la consulta administrativa de modelos no se cuenta como generación. No se calcularon porcentajes generales de calidad con esta muestra.

## Propuesta concreta pendiente de aprobación

El [parche preparado](PROPUESTA_NO_APLICADA.patch) modifica dos archivos:

- `ClienteGemini.java`: agrega `generation_config.thinking_level=low` al cuerpo de la solicitud.
- `PruebaClienteGemini.java`: comprueba que ese campo se envía en la solicitud HTTP.

`git apply --check` confirmó que el parche se puede aplicar al árbol actual. **No se aplicó, no se ejecutó Maven sobre él y no se cambió el modelo persistido.** Si se aprueba, corresponde aplicarlo, ejecutar `mvn verify` y comprobar el comportamiento sin el auxiliar que inyecta el parámetro. La opción afectaría a las llamadas de Gemini del cliente, incluida clasificación y extracción; no se probó una nueva ingesta.

La evidencia respalda este candidato para la comparación observada. No demuestra una causa interna única ni calidad general: se conservan tanto el resultado favorable como el fallo universitario y la limitación de presentación de abstenciones. La condición original de adoptar automáticamente otro modelo no se cumplió; no se adoptó ninguno.

## Conservación y verificaciones

Se utilizó el JAR `fd4196c0075562b65caf75459c28174c734255960fcc9e7399da2a93481b4056`. El corpus conserva 55 fragmentos y la huella `e35a80a33cd350d65fccf1713407ea7eb4ebfbdb574db412be1521ccaea32316` antes y después de cada consulta. No hubo reingesta ni cambios de vectores, perfiles, fuentes o configuración persistida.

[analisis.json](analisis.json) conserva resultados y revisión manual; [comprobaciones.json](comprobaciones.json), los 91 hashes del sistema sin cambios; y [plan.json](plan.json), las condiciones y la evolución del diagnóstico. El [auxiliar Java](RegistroRespuestaConAnalisis.java) se ejecutó únicamente en el contenedor temporal y conservó sus [capturas](06-flujo-completo-low/java-traza.txt). Los auxiliares compilaron para Java 17.

También se registraron las [incidencias auxiliares](incidencias-auxiliares.json): lectura de una respuesta de texto durante inicialización, codificación UTF-8 de logs y comprobación del retiro del contenedor. La primera ocurrió antes de enviar una consulta al modelo. No se presentaron esas incidencias como fallos ni repeticiones de la consulta RAG.

Los controles rápidos finalizaron correctamente sobre 464 archivos, después de corregir un enlace del informe. Se verificaron los 59 JSON, los 27 enlaces locales del informe, la sintaxis de los auxiliares Python, los finales LF y la ausencia de la clave API en los archivos. El parche pasó nuevamente `git apply --check` y permanece sin aplicar.
