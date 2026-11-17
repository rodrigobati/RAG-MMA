# Prueba de Gemini Flash: no se pudo validar el cambio de modelo

**Actualización posterior:** en la [reanudación](reanudacion-01/RESULTADOS.md) la comparación respondió en una API temporal usando el mismo Flash-Lite con `thinking_level=low`. Después de la autorización se [incorporó y verificó el ajuste en Java](../implementacion-thinking-low-20261117/RESULTADOS.md). Siguen registrados dos problemas pendientes de clasificación y presentación de abstenciones. Los apartados siguientes conservan el registro de la ejecución inicial con otros modelos Flash.

El 17 de noviembre de 2026, en esta ejecución inicial, se intentó verificar el cambio de Gemini Flash-Lite a Gemini Flash, manteniendo exactamente la pregunta, las instrucciones y los tres pasajes del control. **No se recibió ninguna generación de Flash que pudiera evaluarse. La configuración del sistema no se cambió.**

## Resultados observados

| Intento | Modelo | Resultado capturado | Duración del tramo medido |
| --- | --- | --- | --- |
| [1](01-mismo-contexto/ejecucion.json) | `gemini-3.5-flash` | HTTP 503: alta demanda, `service_unavailable` | 0,711 s |
| [2](01-mismo-contexto-reintento-01/ejecucion.json) | `gemini-3.5-flash` | HTTP 503: alta demanda, `service_unavailable` | 0,609 s |
| [3](01-mismo-contexto-flash-3-8/ejecucion.json) | `gemini-3.8-flash` | Error de transporte; sin respuesta HTTP capturada | 120,288 s |
| [4](01-mismo-contexto-flash-3-8-reintento-01/ejecucion.json) | `gemini-3.8-flash` | Error de transporte; sin respuesta HTTP capturada | 120,315 s |

Los dos HTTP 503 incluyen una explicación de alta demanda y la cabecera `Retry-After: 30`. El segundo intento respetó ese intervalo. Se conservaron el [primer cuerpo de error](01-mismo-contexto/respuesta-http-cuerpo.txt), sus [cabeceras](01-mismo-contexto/respuesta-http.json) y el [segundo cuerpo de error](01-mismo-contexto-reintento-01/respuesta-http-cuerpo.txt).

Tras la indisponibilidad de la versión 3.5 se continuó la prueba dentro de Gemini Flash con la versión estable 3.8. Google documenta ese identificador y su uso mediante Interactions API en la [ficha del modelo](https://aistudio.google.com/docs/models/gemini-3.8-flash) y su [guía de uso](https://aistudio.google.com/docs/whats-new-gemini-3.8). Esta consulta documental solo respalda la elección de una versión compatible; no demuestra su calidad para este RAG.

El primer intento con 3.8 no se completó dentro de aproximadamente 120 segundos. Se hizo un único reintento final tras una pausa de 30 segundos, con el mismo resultado. El cliente tiene un límite de lectura de 120 segundos y oculta la causa `IOException` original; la duración es compatible con ese límite, pero no permite diagnosticar con mayor precisión el fallo de transporte. No se registró un código HTTP para esos dos intentos.

Hubo cuatro llamadas intentadas y **cero respuestas de generación recibidas**. Los errores de servicio o transporte no se contaron como abstenciones del modelo ni como respuestas incorrectas a la pregunta.

## Entrada y controles conservados

El control es la [captura anterior con Flash-Lite](../contexto-reducido-suelo-20261117/captura-http-comparacion-parcial/RESULTADOS.md). La pregunta sigue siendo:

> ¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?

Los cuatro intentos conservaron el mensaje de comparación parcial de 3.029 caracteres y los textos originales C5, C12 y C17. La comparación de los cuerpos JSON de las solicitudes con el control confirmó que **solo difiere el campo `model`**: `input` y `store` se mantienen idénticos.

Ejemplos de evidencia completa: [solicitud de 3.5](01-mismo-contexto/solicitud-http-cuerpo.json), [solicitud de 3.8](01-mismo-contexto-flash-3-8/solicitud-http-cuerpo.json), [mensaje](01-mismo-contexto/prompt-reducido-3.txt) y [pasajes con procedencia](01-mismo-contexto/contexto-seleccionado.json). Cada carpeta conserva su preparación, solicitud, inicio y resultado de ejecución; los cuerpos de respuesta solo existen para los HTTP 503 recibidos.

Se reutilizaron el adaptador Java y el auxiliar de captura originales. El JAR conserva el SHA-256 `fd4196c0075562b65caf75459c28174c734255960fcc9e7399da2a93481b4056`. No se modificaron parámetros de generación, límites de espera, instrucciones, recuperación o corpus.

## Decisión y comprobaciones pendientes

El [plan](plan.json) condicionaba la consulta completa y la pregunta sin respuesta a obtener primero una comparación respaldada. **Esa condición no se cumplió porque no se recibió una generación.** Por lo tanto:

- No se ejecutaron las dos comprobaciones posteriores.
- No se evaluaron respaldo de afirmaciones, formato de citas ni calidad de Flash frente a Flash-Lite.
- No se cambió `GEMINI_MODEL` persistido: sigue siendo `gemini-3.5-flash-lite`. Los modelos candidatos se seleccionaron únicamente mediante variables del contenedor de prueba.
- El problema original de abstención sigue pendiente. Esta ejecución no demuestra que cambiar de modelo lo resuelva ni que la hipótesis sea incorrecta.

Para la futura pregunta sin respuesta se revisó la referencia local del corpus: sus 55 fragmentos no contienen menciones de universidad o título académico. Esa revisión no se presentó como una consulta ejecutada al sistema.

## Alcance y evidencia

[analisis.json](analisis.json) detalla cada intento y las etapas no ejecutadas. [comprobaciones.json](comprobaciones.json) registra la coincidencia de entradas, el modelo persistido y la conservación de los hashes de 91 archivos del sistema, cuyas huellas previas están en [estado-previo-sistema.json](estado-previo-sistema.json).

Solo se añadieron archivos de este experimento. No se modificaron código, configuración ni datos del sistema, ni se iniciaron APIs completas, recuperación, clasificación, ingesta o consultas a las bases. Las claves no aparecen en los archivos guardados. No se repitieron las suites del backend y frontend porque no cambió su implementación.

Los controles rápidos finalizaron correctamente sobre 373 archivos. Se verificaron los 30 JSON, los 16 enlaces locales del informe, los finales de línea LF y la ausencia de la clave API en los archivos del experimento.
