# Análisis de estilos y comparación de suelo con Gemini

## Alcance y resultado de las dos preguntas

**Con k=18 aparecen pasajes de los cinco perfiles, pero la aplicación no entregó cinco descripciones redactadas ni la comparación solicitada.** El aumento del número de fuentes representadas no debe presentarse como cinco respuestas correctas.

Este informe reúne tres antecedentes distintos:

- Las respuestas con Gemini y k=6 del 6 de noviembre, en vectorial, BM25 e híbrida.
- Las dos respuestas vectoriales con k=18 del 16 de noviembre, a las 21:48 aproximadamente.
- La repetición instrumentada de la pregunta de suelo del 16 de noviembre, a las 22:03, que capturó la abstención del modelo.

La ampliación del análisis usa las respuestas originales ya guardadas. **No se ejecutaron nuevas consultas para obtener los recuentos siguientes.** Se conservaron copias exactas de las respuestas comparadas y sus hashes en [análisis conjunto](analisis-conjunto.json).

Se distinguen dos recuentos: perfiles representados en las fuentes, según `id_documento`, y luchadores efectivamente descritos en una respuesta redactada. Una mención a un rival dentro de otro perfil no cuenta como una fuente propia de ese rival.

## Pregunta 1: «¿Que estilos tiene cada luchador?»

Se esperaban descripciones de cinco luchadores: Topuria, Pavlovich, Khabib, Tsarukyan y Volkanovski.

### Respuestas redactadas con k=6

| Modalidad, 6 de noviembre | Luchadores descritos en la respuesta | Resultado |
| --- | --- | --- |
| Vectorial | Khabib, Volkanovski y Tsarukyan | **3 de 5**. Faltaron Topuria y Pavlovich. |
| BM25 | Volkanovski, Pavlovich, Khabib y Tsarukyan | **4 de 5**. Faltó Topuria. |
| Híbrida | Volkanovski, Tsarukyan y Khabib | **3 de 5**. Faltaron Topuria y Pavlovich. |

En vectorial había siete afirmaciones, pero correspondían a tres luchadores: tres sobre Khabib, una sobre Volkanovski y tres sobre Tsarukyan. La respuesta conservó cinco citas; `k=6` es un máximo de fragmentos, no una cantidad de luchadores ni una obligación de citar todos los fragmentos.

[Vectorial k=6](comparacion/estilos-vectorial-k6.json) · [BM25 k=6](comparacion/estilos-lexica-k6.json) · [Híbrida k=6](comparacion/estilos-hibrida-k6.json)

### Qué cambió con k=18

La corrida vectorial devolvió **18 pasajes de los cinco perfiles**. Su distribución y la información de estilo disponible fueron las siguientes:

| Luchador | Citas en la síntesis vectorial k=6 | Pasajes devueltos con k=18 | Información disponible con k=18, leída por el analista |
| --- | --- | --- | --- |
| Khabib | 1 | 5: C1, C5, C7, C8 y C11 | Estilo grappler-posicional, derribos, clinch y control superior; explícito en C1 y C8. |
| Volkanovski | 1 | 4: C2, C12, C16 y C18 | Estilo equilibrado y estratégico que integra wrestling, boxeo y grappling; explícito en C2. |
| Tsarukyan | 3 | 6: C3, C4, C6, C9, C14 y C17 | Estilo mixto, sambo/wrestling y transiciones entre striking y grappling; explícito en C3, C14 y C17. |
| Topuria | 0 | 2: C10 y C13 | Base de jiu-jitsu con incorporación de striking explosivo; explícito en C10. |
| Pavlovich | 0 | 1: C15 | Preferencia por volver de pie y llevar la pelea a su striking; declara falta de grappling ofensivo. Es una descripción limitada. |
| **Total** | **5 citas, 3 perfiles** | **18 pasajes, 5 perfiles** | **La cobertura documental creció; no hubo una síntesis aceptada de los cinco.** |

Los identificadores C1–C18 de esta tabla pertenecen a la pregunta de estilos; se reinician para cada consulta y no deben confundirse con los de suelo.

**Qué recibió el usuario:** un encabezado de fallo de síntesis y 18 extractos, no una lista redactada con el estilo de cada luchador. Esos extractos los construye Java mediante `respuestaConPasajesRecuperados`; no son la respuesta original de Gemini.

Por lo tanto, el recuento de fuentes pasó de tres perfiles en las citas de la respuesta vectorial anterior a cinco en los pasajes actuales. **No corresponde transformar ese dato en «el sistema respondió correctamente sobre 5 de 5».** Para la corrida con k=18 no hay una síntesis aceptada que permita informar ese mismo resultado.

Además, 11 de los 18 pasajes se concentran en Tsarukyan y Khabib, mientras que Pavlovich aporta solo uno. Esto muestra una distribución desigual, pero no demuestra que esa distribución haya causado el rechazo.

La salida original de Gemini para estilos no se capturó en la corrida de las 21:48. Se conoce la devolución de pasajes y el rechazo registrado en la traza; **no está probado que Gemini también se haya abstenido en esa pregunta**. La abstención capturada más abajo pertenece a suelo.

[Respuesta completa de estilos con k=18](comparacion/estilos-vectorial-k18.json). No se ejecutaron BM25 ni híbrida con k=18; sus resultados anteriores no se extrapolan.

## Pregunta 2: comparación del juego de suelo

Esta pregunta solicita información de **dos luchadores**, no de los cinco del corpus.

| Perfil de los pasajes devueltos | Vectorial k=6, 6 de noviembre | Vectorial k=18, 16 de noviembre y repetición |
| --- | --- | --- |
| Topuria | 0 | 5 |
| Pavlovich | 4 | 6 |
| Khabib | 1 | 5 |
| Tsarukyan | 1 | 1 |
| Volkanovski | 0 | 1 |
| **Total** | **6 pasajes, 3 perfiles** | **18 pasajes, 5 perfiles** |

En vectorial k=6 solo aparecía uno de los dos perfiles solicitados: Pavlovich. Sus cuatro pasajes trataban de striking, presión y limitaciones generales; no incluían los pasajes sobre suelo identificados posteriormente. Con k=18 aparecen ambos perfiles y evidencia concreta sobre el tema: transiciones ofensivas de Topuria y preferencia de Pavlovich por regresar de pie. De los 18 pasajes, 11 pertenecen a los dos perfiles consultados y siete a otros.

En los antecedentes BM25 e híbrido con k=6 sí aparecían ambos perfiles, pero los pasajes de Pavlovich seguían centrados en striking. Por eso **encontrar los nombres o los perfiles correctos no equivale a encontrar evidencia pertinente al tema**. Las tres modalidades terminaron mostrando pasajes, sin una comparación redactada.

Con k=18 la respuesta final tampoco fue satisfactoria. La repetición instrumentada permite explicar el paso desde la generación hasta la devolución de pasajes, como se detalla a continuación.

[Suelo vectorial k=6](comparacion/suelo-vectorial-k6.json) · [BM25 k=6](comparacion/suelo-lexica-k6.json) · [Híbrida k=6](comparacion/suelo-hibrida-k6.json) · [Vectorial k=18 previo](comparacion/suelo-vectorial-k18.json)

## Resultado de la repetición instrumentada de suelo

**Se reprodujo el problema: la aplicación devolvió pasajes, sin redactar la comparación.** Esta vez se capturó la salida de Gemini antes de validarla y se identificó por qué terminó convertida en una lista de pasajes.

Gemini respondió exactamente:

> No hay información suficiente en los documentos proporcionados.

Esa abstención está permitida expresamente por el prompt. El validador la rechazó porque no contiene referencias como `[C1]`. El servicio documental sustituyó entonces la abstención por los 18 pasajes recuperados.

Esto explica la devolución de pasajes **en esta repetición**. Todavía no explica por qué Gemini decidió abstenerse, ni permite atribuir la misma causa a las corridas anteriores, que no conservaron el texto original generado.

## Pregunta y configuración

**Pregunta:** «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?»

| Parámetro | Valor comprobado |
| --- | --- |
| Fecha local de inicio | 16 de noviembre de 2026, 22:03:30, Argentina (UTC−03:00) |
| Proveedor y modelo | Gemini, `gemini-3.5-flash-lite` |
| Modalidad | `VECTORIAL` |
| Fragmentos solicitados | `k=18` |
| Colección | `docs_chunks`, 55 puntos de cinco perfiles |
| Embeddings | `sentence-transformers/all-MiniLM-L6-v2`, 384 dimensiones |
| Distancia y umbral | Coseno, 0,2 |
| Solicitudes de consulta realizadas | Una, sin reintentos |
| Resultado HTTP | 200 |
| Duración medida por el script | 24,731 segundos; incluye la lectura posterior del índice |

Se usó el mismo JAR de la comprobación anterior con k=18: SHA-256 `fd4196c0075562b65caf75459c28174c734255960fcc9e7399da2a93481b4056`.

La prueba se ejecutó por HTTP en una instancia temporal del backend, en el puerto 8081. Se agregó un registrador alrededor del puerto `ModeloLenguaje` para conservar instrucciones y respuestas sin modificar sus contenidos. La instancia habitual del puerto 8080 permaneció separada. No se cambiaron recuperación, prompt, cliente Gemini ni validador.

[Solicitud](solicitud.json) · [Configuración y hashes del código](configuracion.json) · [Estado y duración](ejecucion.json)

## Qué ocurrió en cada etapa

1. **Clasificación:** Gemini eligió `SEMANTICA`. El orquestador utilizó el recorrido documental, sin filtros de PostgreSQL.
2. **Recuperación:** Qdrant devolvió 18 fragmentos. Sus identificadores y orden coinciden con los de la comprobación anterior con k=18.
3. **Contexto:** los 18 fragmentos se incluyeron en la instrucción de generación, identificados desde `[C1]` hasta `[C18]`.
4. **Generación:** Gemini devolvió únicamente la abstención transcrita al comienzo de este informe.
5. **Validación:** el validador no encontró referencias, descartó la única línea y devolvió `verificable=false`.
6. **Respuesta pública:** `ServicioConsultaDocumental` reemplazó el resultado por el encabezado «No se pudo generar una síntesis completamente respaldada» y los 18 pasajes. El HTTP 200 no representa una comparación satisfactoria.

La única consulta a la aplicación produjo dos llamadas al modelo: clasificación y generación. Ambas salidas quedaron registradas.

[Clasificación original](01-respuesta.txt) · [Prompt completo de generación](02-instruccion.txt) · [Respuesta original de Gemini](02-respuesta.txt) · [Respuesta pública de la API](respuesta-api.json) · [Traza Java](java-traza.txt)

## Evidencia que recibió Gemini

El contexto contenía seis fragmentos del perfil de Pavlovich, cinco de Topuria y siete de otros perfiles. Pertenecer al perfil correcto no implica que todos sus fragmentos sean pertinentes al juego de suelo.

Estos pasajes permiten identificar información concreta sobre el tema:

| Referencia | Procedencia | Información presente |
| --- | --- | --- |
| C10 | Topuria, página 2, fragmento 3 | Su transición de pie a suelo se describe como fluida y agresiva. El pasaje termina a mitad de una oración. |
| C16 | Topuria, página 2, fragmento 4 | Continúa la descripción de los ángulos para derribos y el control inmediato. |
| C17 | Topuria, página 1, fragmento 1 | Describe grappling ofensivo y transiciones hacia posiciones de control o intentos de finalización. |
| C18 | Pavlovich, página 2, fragmento 4 | Declara que no utiliza grappling de forma ofensiva y que busca regresar de pie al espacio donde domina su striking. |

**Lectura humana de esos pasajes:** existe respaldo para un contraste limitado entre las transiciones ofensivas de Topuria hacia el suelo y la preferencia de Pavlovich por volver de pie. Esta lectura no fue la respuesta de Gemini ni demuestra que el contexto cubra todos los aspectos posibles de la comparación.

Ampliar el corte incorporó información que no estaba entre los seis primeros resultados de la búsqueda vectorial original. Sin embargo, no reunió todos los pasajes pertinentes conocidos: Pavlovich, página 2, fragmentos 1 y 3, sigue fuera de los 18. No se aisló el efecto de los siete pasajes de otros perfiles ni el de los cortes de texto.

## Confirmación del rechazo

Además de leer la traza, se ejecutó el **validador original del mismo JAR** sobre la respuesta capturada y las 18 citas disponibles. Fue una comprobación local en Java, sin nuevas llamadas a Gemini ni a las bases.

| Comprobación | Resultado |
| --- | --- |
| El texto coincide con la abstención permitida por el prompt | Sí |
| Citas disponibles | 18 |
| `verificable` devuelto por el validador | `false` |
| Texto conservado por el validador | Vacío |
| Citas conservadas por el validador | 0 |

La causa mecánica está en [ValidadorRespuestaDocumental](../../../backend/Java/src/main/java/com/rag/aplicacion/ValidadorRespuestaDocumental.java): una línea sin referencias se descarta y, si no queda ninguna, el resultado se considera no verificable. [ServicioConsultaDocumental](../../../backend/Java/src/main/java/com/rag/aplicacion/ServicioConsultaDocumental.java) permite la abstención en el prompt, pero no la reconoce antes de aplicar esa regla.

El resultado del validador describe una condición de formato; no demuestra que la abstención de Gemini sea falsa ni que la síntesis haya sido evaluada semánticamente.

[Resultado de la comprobación](validacion.json) · [Código de la comprobación local](ValidarCaptura.java)

## Comparación de las corridas de suelo

| Corrida | Qué se observó |
| --- | --- |
| 6 de noviembre, vectorial, k=6 | Se devolvieron pasajes. No había fragmentos de Topuria ni los pasajes de Pavlovich sobre suelo identificados posteriormente. No se conservó la generación original. |
| 16 de noviembre, comprobación previa, k=18 | Entraron pasajes pertinentes de ambos perfiles, pero se devolvieron pasajes. No se conservó la generación original. |
| Esta repetición, k=18 | Se reprodujeron los mismos 18 puntos y orden. Se capturó una abstención permitida por el prompt y se confirmó su rechazo por falta de referencias. |

Las dos primeras filas corresponden a artefactos anteriores, no a nuevas ejecuciones realizadas para este informe. La repetición instrumentada no incluyó la pregunta sobre estilos; el análisis de estilos de este documento utiliza sus respuestas guardadas, descritas al comienzo.

[Antecedente k=6](../antecedentes-target/prueba-cinco-perfiles-gemini-20261106-220201/RESULTADOS.md) · [Comprobación anterior k=18](../antecedentes-target/comprobacion-k18-20261116/resumen.json)

## Conclusión y límite del diagnóstico

El aumento a k=18 incorporó pasajes de los cinco perfiles para estilos y evidencia pertinente de los dos luchadores para suelo. **Ninguna de las dos preguntas obtuvo una respuesta redactada satisfactoria en la comprobación con k=18.** Para estilos, antes había una respuesta parcial de 3/5 en vectorial y ahora hay una devolución de extractos de cinco perfiles; eso no acredita una mejora de la respuesta final.

En la repetición de suelo se comprobaron dos hechos diferentes: Gemini se abstuvo y la aplicación convirtió esa abstención en pasajes por una contradicción entre el prompt y la validación. Esa causa no se generaliza a estilos porque falta su salida original.

El diagnóstico justifica una corrección acotada: reconocer la abstención explícitamente permitida antes de exigir citas a las afirmaciones. Esa corrección evitaría sustituirla por pasajes; por sí sola no lograría que Gemini redacte la comparación. No se implementó esa corrección en esta tarea.

Queda sin determinar la causa de la abstención del modelo en suelo. Su prompt y salida original ahora están disponibles para analizarla. Las respuestas k=6 y k=18 se obtuvieron en fechas distintas y no se repitió k=6 en esta ampliación: no se atribuyen todas las diferencias exclusivamente al cambio de k. Estos casos tampoco permiten afirmar una tasa de calidad ni una mejora general del sistema.

## Integridad y artefactos

Los 55 puntos, incluidos textos, metadatos y vectores, coincidieron con el corpus guardado de referencia y permanecieron idénticos antes y después de la consulta. SHA-256 canónico en ambos casos: `e35a80a33cd350d65fccf1713407ea7eb4ebfbdb574db412be1521ccaea32316`.

[Comprobación del corpus](corpus.json) · [Script de la consulta](repetir.py) · [Registrador temporal](RegistroRespuesta.java)

No se modificó código de aplicación ni se reingirieron documentos. Los auxiliares de diagnóstico y sus capturas se conservan junto con este informe; las clases compiladas y las lecturas completas del índice están en `backend/Java/target/repeticion-suelo-20261116/`, ignorado por Git. Se retiró la instancia temporal al terminar; los servicios habituales se conservaron.
