# Reintento con tres pasajes: Gemini respondió y volvió a abstenerse

El 17 de noviembre de 2026 se realizó **un único reintento autorizado** de la generación que había terminado con HTTP 503. Se conservaron el mensaje completo, los tres pasajes y el modelo. No se modificó el sistema.

## Resultado

Gemini devolvió **HTTP 200** y esta respuesta, guardada antes de validar sus citas:

> No hay información suficiente en los documentos proporcionados.

La generación se completó, pero no produjo la comparación solicitada. **Reducir de 18 a tres pasajes seleccionados manualmente no resolvió la abstención en esta ejecución.**

Evidencia: [respuesta original del modelo](respuesta-reducido-3.txt), [estado HTTP](http.json), [ejecución](ejecucion.json) y [validación](validacion.json).

| Ejecución | Contexto | Resultado |
| --- | --- | --- |
| Control híbrido anterior | 18 pasajes recuperados | Abstención literal guardada. |
| Primer intento de contexto reducido | Tres pasajes seleccionados manualmente | HTTP 503; sin texto generado. |
| Este reintento | Los mismos tres pasajes | HTTP 200; misma abstención literal que el control. |

El control de 18 pasajes proviene de la [evaluación anterior](../../bm25-hibrida-k18-20261117/RESULTADOS.md). No se volvió a ejecutar. El [primer intento HTTP 503](../ejecucion.json) permanece intacto.

## Condiciones de la prueba

- Pregunta: «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?».
- Proveedor: Gemini. Modelo: `gemini-3.5-flash-lite`.
- Inicio: `2026-11-17T16:07:05 -03:00`.
- Una llamada de generación mediante el adaptador Java original y el mismo auxiliar compilado del primer intento.
- Mensaje de 2.845 caracteres, idéntico byte por byte al enviado en el intento HTTP 503. No se cambiaron instrucciones ni se renumeraron citas.
- C5: Topuria, página 2, fragmento 3. C12: Topuria, página 1, fragmento 1. C17: Pavlovich, página 2, fragmento 4.
- Duración del tramo medido por el auxiliar: aproximadamente 1,348 segundos. Incluye generación, captura de la respuesta y validación local.

Entradas: [mensaje completo](prompt-reducido-3.txt), [pasajes y procedencia](contexto-seleccionado.json) y [preparación](preparacion.json). Se utilizó el mismo JAR cuyo SHA-256 es `fd4196c0075562b65caf75459c28174c734255960fcc9e7399da2a93481b4056`.

No se ejecutaron clasificación, búsqueda, ingesta ni consultas a las bases. Tampoco se llamó a `/consultar`: esta fue una generación aislada, no una nueva evaluación del recorrido público completo. Seleccionar manualmente C5, C12 y C17 de la recuperación anterior no equivale a buscar con k=3.

## Análisis del contenido disponible

La lectura manual permite identificar una diferencia básica respaldada por los pasajes: C12 describe el grappling ofensivo de Topuria y sus transiciones hacia posiciones de control o intentos de finalización; C17 indica que Pavlovich no utiliza grappling ofensivo y busca regresar a pie. C5 agrega una transición de pie a suelo fluida y agresiva para Topuria.

Esa es una valoración del contenido documental, **no una respuesta generada por Gemini**. Los fragmentos no ofrecen una comparación exhaustiva de técnicas, posiciones o defensas en el suelo. Conservan palabras cortadas y material sobre otros aspectos de los perfiles.

El modelo no aprovechó esa diferencia para dar una respuesta parcial. Su salida contiene únicamente la abstención y no explica por qué la eligió. Esta prueba no demuestra que la causa sea el número de pasajes, la redacción de las instrucciones, los cortes de los fragmentos o el modelo. Tampoco demuestra que reducir el contexto nunca pueda ayudar: se evaluó una sola generación completada con esta selección.

## Validación de citas

El validador original recibió la respuesta y los identificadores disponibles C5, C12 y C17. Devolvió:

- `abstencion_literal: true`.
- `verificable_segun_codigo: false`.
- Texto aceptado vacío y ninguna cita aceptada.

La abstención no lleva referencias y el validador exige al menos una por línea. El mensaje de generación, en cambio, permite expresamente esa abstención sin citas. Esta incompatibilidad se volvió a observar, pero el rechazo del validador ocurre después de la generación y no explica por qué Gemini se abstuvo. El control del validador es de formato y referencias; no comprueba respaldo semántico.

Como no se invocó el endpoint público, no se generó una nueva respuesta de la API ni se ejecutó su devolución alternativa de pasajes.

## Conservación y verificaciones

[comprobaciones.json](comprobaciones.json) confirma que el mensaje, el contexto y el modelo coinciden con los del intento HTTP 503; que la nueva respuesta coincide con la abstención del control híbrido; y que los 91 archivos registrados antes de ejecutar, correspondientes a fuentes, configuración, dependencias declaradas y JAR, conservaron sus hashes. El detalle previo está en [estado-previo.json](estado-previo.json).

Se añadieron los archivos de este reintento y se enlazó su resultado desde el informe del primer intento. No se modificaron el código de producción, la configuración, los documentos del corpus ni el auxiliar de generación. No se repitieron las suites del backend y frontend porque no hubo cambios en su implementación.

La comprobación pendiente es explicar y corregir la abstención ante este contenido. Este reintento solo permite concluir que el servicio atendió la llamada y que la reducción manual del contexto no alcanzó para obtener la comparación. No se ejecutaron otras variantes.
