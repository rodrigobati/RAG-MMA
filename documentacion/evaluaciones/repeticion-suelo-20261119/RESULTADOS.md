# Repetición de la consulta sobre Topuria y Pavlovich

Prueba ejecutada el 19 de noviembre de 2026. La respuesta se recibió a las 21:22:12, hora de Argentina.

## Resultado

**La aplicación produjo una comparación básica. Las diferencias principales tienen respaldo en los fragmentos citados, pero el detalle sobre conseguir derribos no queda respaldado por esas citas tal como fueron entregadas.** Ese detalle sí aparece en la continuación del PDF completo de Topuria.

Se realizó una sola petición a `/consultar`, sin reintentos. La respuesta fue HTTP 200 y el tiempo observado fue de 4,156 segundos. Se devolvieron tres citas de los dos perfiles consultados, sin activar la devolución alternativa de pasajes.

## Pregunta enviada

> ¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?

La solicitud indicó `k=18`. Se conserva en [solicitud.json](solicitud.json).

## Respuesta original

> - Topuria cuenta con un grappling ofensivo especializado, realizando transiciones fluidas y agresivas de pie a suelo para conseguir derribos. [C10][C17]
> - En contraste, Pavlovich no utiliza el grappling de forma ofensiva y su intención técnica es regresar siempre a pie. [C18]

La [respuesta de la API](respuesta-api.json), el [cuerpo HTTP original](respuesta-http.txt) y el [registro de ejecución](ejecucion.json) conservan la salida sin corregirla.

## Revisión de las afirmaciones

Se contrastaron las tres citas devueltas con sus páginas fuente. Los tres fragmentos coinciden con texto presente en los PDF indicados. La revisión distingue el respaldo de las citas entregadas del respaldo que pueda existir en otras partes del documento.

| Contenido de la respuesta | Fragmento o documento comprobado | Revisión |
| --- | --- | --- |
| Topuria tiene un grappling ofensivo especializado. | C17, `topuria.pdf`, página 1, fragmento 1: «un grappling ofensivo altamente especializado». | Respaldado por la cita. |
| Sus transiciones de pie a suelo son fluidas y agresivas. | C10, `topuria.pdf`, página 2, fragmento 3: «su transición de pie a suelo es fluida y agresiva». | Respaldado por la cita. |
| Esas transiciones se orientan a conseguir derribos. | C10 termina en «desde allí toma ángulos p». C17 no contiene la afirmación sobre derribos. | El detalle no puede comprobarse con las dos citas asignadas a esa línea. La continuación de la página 2 dice «para derribos con control inmediato». Está respaldado en el PDF completo, pero no en los pasajes citados tal como se devolvieron. |
| Pavlovich no utiliza grappling ofensivo y busca regresar a pie. | C18, perfil de Sergei Pavlovich, página 2, fragmento 4: «Aunque no utiliza grappling de forma ofensiva, su intención técnica es siempre regresar a pie». | Respaldado por la cita. |

El corte de C10 permite observar un límite concreto de trazabilidad. La respuesta incorpora un detalle que existe en el documento, aunque la referencia elegida no alcanza para verificarlo completo. No se lo clasifica como un dato falso del corpus. Tampoco se declara que toda la primera línea esté respaldada por las citas entregadas.

Esta revisión no determina si el detalle sobre derribos estaba presente en otro fragmento del contexto enviado al generador: en esta repetición se conservaron la respuesta pública y sus tres citas, sin instrumentar la salida interna del LLM ni capturar los 18 bloques completos de generación.

## Configuración utilizada

| Parámetro | Valor |
| --- | --- |
| API | `http://localhost:8080/consultar` |
| Proveedor y modelo configurados | Gemini, `gemini-3.5-flash-lite` |
| Configuración del cliente Java | `thinking_level=low` |
| Recorrido registrado | `SEMANTICA` |
| Modo de recuperación | `VECTORIAL`, sin degradación |
| Cantidad máxima de fragmentos | `k=18` |
| Embeddings del servicio existente | `sentence-transformers/all-MiniLM-L6-v2`, 384 dimensiones |
| Corpus conservado | Cinco perfiles, 55 fragmentos en `docs_chunks` |
| Distancia y umbral configurados | Coseno, 0,2 |
| JAR local y dentro del contenedor | SHA-256 `7880c62fefbad9a90ce932b792221165228a81aea3661a5797b9cfd32ced775c` |

La [configuración](configuracion.json) conserva revisión Git, estado local, imagen y parámetros pertinentes sin claves. La API existente estaba detenida y se inició con su configuración guardada y el JAR montado. Las bases y el servicio vectorial ya estaban iniciados. No se recrearon contenedores ni se cambiaron modelos, parámetros, instrucciones de generación o código de aplicación.

**Diferencia respecto del ejemplo anterior:** la [prueba guardada del 17 de noviembre](../implementacion-thinking-low-20261117/RESULTADOS.md) utilizó recuperación híbrida. El contenedor actual estaba configurado en vectorial; se respetó esa configuración. Esta repetición conserva la pregunta y el corpus, pero no constituye un control con todas las condiciones idénticas. No se atribuyen las diferencias de respuesta o tiempo a una sola causa.

## Conservación de datos

La huella canónica del corpus fue la misma antes y después:

`e35a80a33cd350d65fccf1713407ea7eb4ebfbdb574db412be1521ccaea32316`.

También se comprobó que los perfiles relacionales permanecieron iguales, que la configuración no cambió y que la solicitud coincide con la pregunta original. Los registros están en [corpus-antes.json](corpus-antes.json), [corpus-despues.json](corpus-despues.json), [perfiles-antes.json](perfiles-antes.json), [perfiles-despues.json](perfiles-despues.json) y [comprobaciones.json](comprobaciones.json).

La [traza de Java](java-traza.txt) registra clasificación semántica y recuperación vectorial de 18 fragmentos, sin filtro por perfiles. La respuesta final utilizó tres de esos fragmentos. El tiempo HTTP corresponde a una sola solicitud y no se presenta como rendimiento medio.

## Preparación e incidencias

- Se comprobó el corpus contra la referencia guardada, la disponibilidad de la API y la coincidencia entre el JAR local y el del contenedor.
- El auxiliar inicialmente intentó interpretar como JSON la respuesta de texto de `/inicializar`. Se corrigió únicamente ese lector, se repitió la inicialización idempotente y se verificó que los puntos permanecieran iguales. La consulta al modelo todavía no se había enviado. Véase [incidencia-preparacion.json](incidencia-preparacion.json).
- La revisión automática rechazó dos intentos de iniciar el ejecutor antes de aceptar la autorización posterior a la explicación de los fragmentos. Esos rechazos no fueron consultas a Gemini ni errores HTTP del proveedor. Se conservan en [incidencia-autorizacion.json](incidencia-autorizacion.json) e [incidencia-autorizacion-02.json](incidencia-autorizacion-02.json).
- La autorización para enviar la pregunta y hasta 18 fragmentos a Google Gemini, recibida después de explicar su contenido, está en [autorizacion-posterior-explicacion.json](autorizacion-posterior-explicacion.json).

## Alcance de este paso

Se ejecutó la consulta acordada, se guardó su respuesta y se revisó el respaldo de sus afirmaciones. La prueba aporta un ejemplo real de comparación y una limitación concreta de las citas.

No se corrigieron el corte de fragmentos, la selección de citas, el clasificador ni el validador. No se realizaron otras consultas, una nueva ingesta, cambios de recuperación o pruebas de interfaz. No se crearon ni modificaron diapositivas o la memoria. La API quedó iniciada.

Una sola ejecución no demuestra estabilidad, exhaustividad ni calidad general del sistema. La existencia de referencias válidas tampoco garantiza que todos los detalles de una afirmación puedan comprobarse en ellas.

## Archivos para repetir y revisar

- [ejecutar.py](ejecutar.py): preparación y consulta única. Evita sobrescribir una ejecución existente mediante creación exclusiva de archivos. Para una nueva repetición, usar una carpeta de salida distinta y un alcance confirmado.
- [criterios.json](criterios.json): criterios fijados antes de enviar la pregunta.
- [revision-respaldo.json](revision-respaldo.json): contraste de citas con los PDF y revisión de las afirmaciones.
- [preparacion.json](preparacion.json): estado previo a la consulta.
- [intento.json](intento.json): inicio de la única petición ejecutada.

Fuentes PDF contrastadas: `documentos-rag/topuria.pdf`, páginas 1 y 2, y `documentos-rag/Sergei Pavlovich – Perfil técnico y competitivo.pdf`, página 2. Las afirmaciones deportivas se examinan contra este corpus, sin certificar su actualidad o veracidad externa.
