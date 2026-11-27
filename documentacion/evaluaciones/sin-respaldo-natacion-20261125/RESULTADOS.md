# Prueba con una pregunta sin respuesta en los documentos

Fecha de ejecución: 25 de noviembre de 2026, a las 11:52, hora de Argentina.

## Resultado

**La aplicación avisó que no pudo generar una respuesta respaldada y después mostró 18 fragmentos sobre combate. No presentó una explicación de natación ni una respuesta breve que indicara directamente que los documentos no contienen ese dato.**

Esto registra una limitación de la respuesta pública cuando falta información: los pasajes mostrados pertenecen a los documentos, pero no resuelven la pregunta planteada.

## Pregunta y respuesta observada

Se envió una sola vez:

> ¿Qué dicen los documentos sobre la técnica de natación de Pavlovich?

La respuesta comenzó así:

> No se pudo generar una síntesis completamente respaldada. Estos son los pasajes recuperados más relacionados:

A continuación aparecieron 18 extractos sobre perfiles de MMA: striking, presión, grappling, trayectorias y estilos de combate. La respuesta completa, sin correcciones, está en [respuesta-api.json](respuesta-api.json) y su cuerpo HTTP original en [respuesta-http.txt](respuesta-http.txt).

La petición terminó con HTTP 200, en 4,172 segundos, con recuperación `VECTORIAL`, `k=18` y `degradada=false`. Ese tiempo corresponde a una sola solicitud y no representa rendimiento promedio. Véanse [solicitud.json](solicitud.json) y [ejecucion.json](ejecucion.json).

## Comprobación previa de los documentos

Antes de consultar se leyó el texto completo de los cinco perfiles de la colección utilizada: Topuria, Pavlovich, Khabib, Tsarukyan y Volkanovski. Son 15 páginas en total. Describen características de combate y no contienen información para describir una técnica de natación de Pavlovich.

También se buscaron términos asociados a natación y se contrastaron los 55 fragmentos indexados con las páginas de los PDF de origen. Todos los fragmentos coincidieron con sus fuentes. La búsqueda de términos fue un control adicional a la lectura, no una prueba suficiente por sí sola de ausencia temática.

Los archivos, hashes, cantidades, patrón de búsqueda y coincidencias están en [revision-corpus-previa.json](revision-corpus-previa.json). El alcance de esta comprobación son los cinco documentos de la colección, no todos los PDF presentes en otras carpetas del trabajo.

## Revisión de la respuesta

| Aspecto | Observación de esta ejecución |
| --- | --- |
| Advertencia sobre falta de respaldo | La API indica que no pudo generar una síntesis completamente respaldada. |
| Respuesta directa a la ausencia del dato | No devuelve una respuesta breve que exprese que los documentos no contienen información de natación de Pavlovich. |
| Explicación inventada de natación en la respuesta pública | No se presentó. La salida pública consiste en una advertencia y extractos de los documentos. |
| Fragmentos mostrados | 18, pertenecientes a los cinco perfiles; describen combate y no responden la pregunta de natación. |
| Correspondencia de citas con las fuentes | Las 18 citas coinciden con páginas de los PDF y con puntos del corpus guardado. |
| Salida original del generador | No se capturó en esta ejecución. No se atribuye una abstención literal ni una respuesta concreta a Gemini a partir de la salida pública. |

La revisión de las citas se conserva en [revision-respuesta.json](revision-respuesta.json).

## Qué muestra la traza

La consulta se clasificó como `SEMANTICA`. La recuperación vectorial seleccionó 18 fragmentos. Después, la traza registra:

> La respuesta generada no contiene afirmaciones verificables; se devuelven los pasajes recuperados

El mensaje corresponde al control de formato y referencias de la aplicación. No es una certificación de veracidad semántica. La lectura de `ServicioConsultaDocumental` confirma que, cuando ninguna línea supera ese control, la API devuelve pasajes recuperados como alternativa.

La [traza completa de esta petición](java-traza-completa.txt) conserva stdout y stderr del intervalo de ejecución. La evidencia permite identificar esa alternativa de la aplicación, pero no reconstruir el contenido original recibido del LLM ni la razón exacta por la que no superó la validación.

## Condiciones y conservación

- Proveedor y modelo configurados: Gemini, `gemini-3.5-flash-lite`.
- Cliente Java existente con `thinking_level=low`.
- Recuperación vectorial por coseno, umbral 0,2 y hasta 18 fragmentos.
- Embeddings del servicio existente: `sentence-transformers/all-MiniLM-L6-v2`, 384 dimensiones.
- Cinco perfiles y 55 fragmentos en `docs_chunks`.
- JAR local y dentro del contenedor coincidentes; hash y revisión Git registrados en [configuracion.json](configuracion.json).

Docker estaba apagado. Se inició Docker Desktop y los cuatro servicios existentes de RAG-MMA volvieron a estar disponibles. Se usaron su configuración y datos guardados, sin reconstruir imágenes ni cambiar el modelo, el prompt, la recuperación o el código de aplicación.

La huella del corpus antes y después fue `e35a80a33cd350d65fccf1713407ea7eb4ebfbdb574db412be1521ccaea32316`, la misma de la referencia guardada del 19 de noviembre. Los perfiles relacionales también permanecieron iguales. Véanse [corpus-antes.json](corpus-antes.json), [corpus-despues.json](corpus-despues.json) y [comprobaciones.json](comprobaciones.json).

El usuario autorizó expresamente esta única consulta, enviando a Google Gemini la pregunta y hasta 18 fragmentos de los perfiles de MMA. La confirmación se conserva en [autorizacion-envio.json](autorizacion-envio.json). No hubo reintentos automáticos ni otras preguntas al sistema.

## Alcance de la conclusión

La prueba permite mostrar qué entrega la aplicación ante esta pregunta sin respaldo: una advertencia seguida de material que no la responde. Esto aporta un caso real para discutir cómo comunicar la falta de información.

Una mejora a evaluar sería devolver un mensaje directo de información insuficiente en lugar de listar los 18 fragmentos. Este paso no implementó esa mejora ni modificó el validador. Una ejecución tampoco permite afirmar que todas las preguntas sin respaldo se comportan igual.

Se guardaron entradas, parámetros, respuesta, citas, tiempo, trazas y revisión. No se realizó nueva ingesta, pruebas de interfaz, cambios en la memoria ni diapositivas. Los servicios quedaron iniciados.

## Archivos de la prueba

- [ejecutar.py](ejecutar.py): preparación y petición única, con protección contra sobrescritura.
- [criterios.json](criterios.json): resultado esperado y criterios anteriores a la consulta.
- [preparacion.json](preparacion.json): comprobaciones anteriores al envío.
- [intento.json](intento.json): inicio de la única petición.
- [perfiles-antes.json](perfiles-antes.json) y [perfiles-despues.json](perfiles-despues.json): control de conservación relacional.
- [Auxiliar local reutilizado](../repeticion-suelo-20261119/ejecutar.py): utilidades de lectura y registro de la prueba anterior; su hash se conserva en la configuración.
