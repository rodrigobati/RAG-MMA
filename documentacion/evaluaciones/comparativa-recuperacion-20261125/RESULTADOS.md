# Comparación de recuperación: resultados del 25 de noviembre de 2026

Se ejecutaron las mismas dos preguntas con búsqueda vectorial, BM25 e híbrida: **seis consultas, una por combinación, sin reintentos**. Se conservaron las respuestas, los fragmentos, las citas, los tiempos y los errores. Este registro sirve como material para preparar la defensa.

Los resultados principales son:

- Los métodos seleccionaron fragmentos diferentes. En la pregunta sobre suelo, el vectorial recuperó una continuación sobre los derribos de Topuria que BM25 e híbrida dejaron afuera.
- En las tres consultas sobre natación, Gemini respondió que no había información suficiente. La aplicación descartó esa respuesta y mostró 18 pasajes de MMA con citas. El problema observado está en el tratamiento de esa respuesta dentro de la aplicación.
- Dos consultas sobre suelo terminaron con errores HTTP 503 de Gemini. La tercera, con búsqueda híbrida, devolvió pasajes sin redactar la comparación. Esta corrida no permite elegir un método ganador por calidad de respuesta.

## Preguntas y resultados de las seis consultas

**Suelo:** «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?»

**Natación:** «¿Qué dicen los documentos sobre la técnica de natación de Pavlovich?»

| Pregunta | Búsqueda | HTTP | Tiempo observado (s) | Salida textual de Gemini al generar | Respuesta final de la aplicación |
| --- | --- | --- | ---: | --- | --- |
| Suelo | Vectorial | 503 | 15,094 | Sin respuesta: error del servicio | Error de dependencia; sin comparación ni citas |
| Suelo | BM25 | 503 | 4,250 | Sin respuesta: error del servicio | Error de dependencia; sin comparación ni citas |
| Suelo | Híbrida | 200 | 2,875 | Información insuficiente | Aviso y 18 pasajes con 18 citas |
| Natación | Vectorial | 200 | 2,781 | Información insuficiente | Aviso y 18 pasajes con 18 citas |
| Natación | BM25 | 200 | 20,734 | Información insuficiente | Aviso y 18 pasajes con 18 citas |
| Natación | Híbrida | 200 | 8,609 | Información insuficiente | Aviso y 18 pasajes con 18 citas |

En las cuatro generaciones que devolvieron texto, la salida original fue exactamente:

> No hay información suficiente en los documentos proporcionados.

Los tiempos corresponden a una petición completa a `/consultar`, incluyendo clasificación, recuperación y generación o error. Son observaciones individuales; no son promedios ni tiempos exclusivos de búsqueda. Los errores y el orden fijo de ejecución impiden utilizarlos para afirmar qué método es más rápido.

Evidencia: [ejecuciones completas](ejecuciones.json) y [revisión local](revision-local.json).

## Qué encontró cada método sobre el juego de suelo

Cada búsqueda entregó 18 fragmentos al generador. La distribución fue:

| Búsqueda | Fragmentos de Topuria | Fragmentos de Pavlovich | De otros perfiles | Total |
| --- | ---: | ---: | ---: | ---: |
| Vectorial | 5 | 6 | 7 | 18 |
| BM25 | 2 | 7 | 9 | 18 |
| Híbrida | 3 | 7 | 8 | 18 |

Contar fragmentos por luchador describe el contexto seleccionado. No mide cuántos responden a la pregunta: un fragmento de Topuria puede tratar solamente su boxeo y uno de otro perfil puede mencionarlo.

Se comprobaron cinco pasajes concretos del corpus. Los identificadores `C` son propios de cada consulta y pueden apuntar a fragmentos distintos entre columnas.

| Evidencia en el documento | Ubicación | Vectorial | BM25 | Híbrida |
| --- | --- | --- | --- | --- |
| Topuria: grappling ofensivo y transiciones hacia control o finalización | Topuria, página 1, fragmento 1 | C17 | C11 | C12 |
| Topuria: transición de pie a suelo; el fragmento termina en «ángulos p» | Topuria, página 2, fragmento 3 | C10 | C4 | C5 |
| Continuación: «ángulos para derribos con control inmediato» | Topuria, página 2, fragmento 4 | C16 | Ausente | Ausente |
| Pavlovich: usa poco grappling ofensivo y prioriza la distancia de striking | Pavlovich, página 2, fragmento 1 | Ausente | C15 | Ausente |
| Pavlovich: intención de regresar de pie y mantener su striking | Pavlovich, página 2, fragmento 4 | C18 | Ausente | C17 |

La búsqueda vectorial recuperó tanto el fragmento cortado de Topuria como su continuación. BM25 e híbrida recuperaron el fragmento cortado, pero no la continuación. BM25 encontró otro pasaje sobre el poco uso del grappling ofensivo de Pavlovich; vectorial e híbrida encontraron el que describe su intención de regresar de pie.

**Interpretación limitada a este caso:** los tres contextos contienen información para una comparación básica. Vectorial conserva un detalle adicional de la secuencia de derribo de Topuria. La generación vectorial y BM25 no se puede evaluar porque falló Gemini. En híbrida, el modelo se abstuvo a pesar de disponer de esos pasajes; esta prueba no establece por qué lo hizo ni demuestra que falte respaldo en el PDF completo.

Esta revisión de cinco ejemplos no constituye un etiquetado exhaustivo de relevancia. No se calcularon precisión, recall ni una puntuación global de calidad.

Contextos completos: [vectorial](vectorial/suelo-contexto.json), [BM25](bm25/suelo-contexto.json) e [híbrida](hibrida/suelo-contexto.json). La correspondencia de cada ejemplo con su punto documental está en [revision-local.json](revision-local.json).

## Qué ocurrió con la pregunta sin respaldo

El corpus activo contiene cinco perfiles de MMA, con 15 páginas y 55 fragmentos. La revisión documental previa no encontró información sobre una técnica de natación de Pavlovich. En esta corrida se comprobaron otra vez los hashes de los cinco PDF, la correspondencia de los 55 fragmentos con sus páginas y la ausencia de los términos de natación registrados en [la revisión local](revision-local.json). La búsqueda de términos complementa la revisión del contenido; por sí sola no demuestra ausencia de cualquier paráfrasis posible.

| Búsqueda | Fragmentos de Pavlovich | De otros perfiles | Salida original del generador | Salida final |
| --- | ---: | ---: | --- | --- |
| Vectorial | 7 | 11 | Información insuficiente | 18 pasajes de MMA |
| BM25 | 9 | 9 | Información insuficiente | 18 pasajes de MMA |
| Híbrida | 9 | 9 | Información insuficiente | 18 pasajes de MMA |

Los fragmentos encontrados hablan de MMA. Que algunos pertenezcan a Pavlovich no los convierte en evidencia sobre natación.

Se observó el mismo recorrido en los tres métodos:

1. El prompt permite responder con el mensaje literal de información insuficiente.
2. Gemini devuelve ese mensaje, sin inventar una técnica de natación.
3. El validador de citas descarta la línea porque no tiene una referencia como `[C1]`.
4. La aplicación utiliza su alternativa de mostrar pasajes y devuelve los 18 fragmentos con citas.

La comprobación local con el validador original produjo `verificable_segun_codigo: false`, texto aceptado vacío y ninguna referencia aceptada en las tres consultas. La respuesta pública comienza con:

> No se pudo generar una síntesis completamente respaldada. Estos son los pasajes recuperados más relacionados:

Por lo tanto, se conserva la procedencia de los pasajes, pero la respuesta final no informa claramente que los documentos carecen del dato solicitado. **Tener citas no equivale a responder la pregunta.** El problema quedó documentado; no se modificó la aplicación en esta tarea.

Ejemplo completo con búsqueda vectorial: [salida original de Gemini](vectorial/capturas/04-respuesta.txt), [validación](vectorial/natacion-validacion.json) y [respuesta pública](vectorial/natacion-respuesta-api.json). El mismo resultado está registrado en las carpetas de BM25 e híbrida.

## Errores del servicio, separados de la calidad de búsqueda

En suelo/vectorial fallaron con HTTP 503 la clasificación y la generación. Tras el primer fallo, el sistema utilizó su alternativa de clasificación semántica y realizó la búsqueda; luego la generación volvió a fallar. En suelo/BM25, la clasificación respondió y la generación falló con HTTP 503.

Así, **dos de las seis consultas públicas fallaron**, con tres llamadas fallidas al proveedor en total: una de clasificación y dos de generación. No se reenviaron las preguntas. Los fragmentos de esas consultas quedaron capturados antes de la generación, lo que permite revisar la recuperación, aunque no evaluar una respuesta redactada inexistente.

Las seis consultas recorrieron la vía `SEMANTICA`, sin filtro relacional por luchador. En cinco la clasificación respondió normalmente; en suelo/vectorial se llegó a esa vía por el mecanismo de alternativa ante el fallo. `SEMANTICA` nombra el recorrido documental del sistema: dentro de él se compararon los recuperadores vectorial, léxico e híbrido.

Trazas: [vectorial](vectorial/java-traza.txt), [BM25](bm25/java-traza.txt) e [híbrida](hibrida/java-traza.txt). El error público fue `DEPENDENCIA_NO_DISPONIBLE`, con el mensaje «Gemini respondió con estado HTTP 503».

## Condiciones conservadas y alcance

| Control | Valor o comprobación |
| --- | --- |
| Fecha y horario de consultas | 25/11/2026, aproximadamente 12:47-12:48, Argentina |
| Preguntas | Las dos indicadas arriba, idénticas en los tres modos |
| Límite final | `k=18`; 18 fragmentos efectivamente capturados por consulta |
| Corpus | Los mismos cinco perfiles y 55 puntos con sus vectores; sin reingesta |
| Modelo de lenguaje | `gemini-3.5-flash-lite`; mismo cliente, con `thinking_level=low` según el código conservado |
| Modelo vectorial | `sentence-transformers/all-MiniLM-L6-v2`, 384 dimensiones |
| Vectorial | Coseno, umbral 0,2 |
| BM25 | Saturación 1,2; normalización por longitud 0,75 |
| Híbrida | Fusión RRF, constante 60; límites de candidatos de 30 por vía; selección final de 18 |
| Aplicación | Mismo JAR e imagen de ejecución; instrumentación idéntica en los tres modos |
| Variable cambiada | `RAG_MODO_RECUPERACION`: `VECTORIAL`, `LEXICA` o `HIBRIDA` |
| Prompts | Mismas instrucciones de clasificación; misma plantilla de generación por pregunta, con los contextos propios de cada búsqueda |
| Orden | Vectorial suelo/natación; BM25 suelo/natación; híbrida suelo/natación |

La configuración identifica la revisión Git `6645ce0a4643d7887ac653ee972a3d780b4b0945`, los cambios previos presentes, el hash del JAR y los hashes de los archivos fuente relevantes. No se presenta la revisión Git como una certificación de árbol limpio. Huella del corpus, incluidos payloads y vectores: `e35a80a33cd350d65fccf1713407ea7eb4ebfbdb574db412be1521ccaea32316`.

Se utilizó una instancia temporal por método, conservando el servicio habitual. El registro diagnóstico copió la instrucción y el texto devuelto por el puerto del modelo, y devolvió el mismo objeto a la aplicación. Se capturaron 12 instrucciones de llamadas al modelo: seis clasificaciones y seis generaciones; hubo nueve respuestas textuales y tres fallos. No se capturaron el cuerpo HTTP completo del proveedor, tokens ni costo monetario.

Antes de enviar las consultas hubo un fallo de espera de arranque. Se corrigió únicamente la espera del ejecutor y se conservaron sus registros. En ese intento previo no se había enviado ninguna consulta al modelo: [incidencia](incidencia-arranque.json).

Condiciones y autorización: [configuración](configuracion.json), [criterios previos](criterios.json) y [alcance confirmado](autorizacion.json).

## Material breve para usar después en la presentación

**Qué se probó:** «Comparé dos preguntas con tres formas de buscar: por significado, por palabras y combinando ambas. Mantuve los documentos, el modelo y el límite de fragmentos, y registré las seis consultas».

**Qué se aprendió sobre la búsqueda:** «Cambiar el método cambió los pasajes seleccionados. En este ejemplo, la búsqueda vectorial recuperó la continuación de una explicación sobre los derribos de Topuria que los otros dos métodos no incluyeron».

**Qué problema apareció:** «Cuando pregunté por algo que los documentos no explican, Gemini lo reconoció. Pero la aplicación reemplazó ese mensaje por pasajes con citas. La evaluación permitió ubicar el problema después de la generación».

**Qué límite debe aclararse:** «Son dos casos de diagnóstico y hubo errores del proveedor. Estos resultados permiten identificar diferencias y problemas concretos; todavía no permiten afirmar que un método sea mejor en general».

No presentar esta corrida como una demostración de comparación deportiva correctamente redactada, de abstención correcta del sistema completo, de superioridad general de la búsqueda vectorial ni de mejora de tiempos. Las pruebas individuales de otras fechas se conservan por separado y no se mezclan con esta tabla.

## Dónde están las respuestas completas

| Caso y método | Respuesta pública sin corregir | Registro de ejecución | Validación local de la salida original |
| --- | --- | --- | --- |
| Suelo/vectorial | [JSON](vectorial/suelo-respuesta-api.json) | [Registro](vectorial/suelo-ejecucion.json) | No disponible: generación fallida |
| Suelo/BM25 | [JSON](bm25/suelo-respuesta-api.json) | [Registro](bm25/suelo-ejecucion.json) | No disponible: generación fallida |
| Suelo/híbrida | [JSON](hibrida/suelo-respuesta-api.json) | [Registro](hibrida/suelo-ejecucion.json) | [Resultado](hibrida/suelo-validacion.json) |
| Natación/vectorial | [JSON](vectorial/natacion-respuesta-api.json) | [Registro](vectorial/natacion-ejecucion.json) | [Resultado](vectorial/natacion-validacion.json) |
| Natación/BM25 | [JSON](bm25/natacion-respuesta-api.json) | [Registro](bm25/natacion-ejecucion.json) | [Resultado](bm25/natacion-validacion.json) |
| Natación/híbrida | [JSON](hibrida/natacion-respuesta-api.json) | [Registro](hibrida/natacion-ejecucion.json) | [Resultado](hibrida/natacion-validacion.json) |

Cada carpeta conserva además solicitudes, respuesta HTTP original, contextos completos y capturas numeradas de instrucciones y respuestas del modelo. Cada registro de ejecución identifica las capturas de clasificación y generación que le corresponden.

## Verificaciones y trabajo que sigue pendiente

El ejecutor comprobó que el corpus, los perfiles relacionales, el esquema de payloads, la configuración de la API habitual, el JAR y las fuentes revisadas no cambiaron. Las tres instancias temporales se retiraron y los registros se comprobaron para evitar guardar secretos: [comprobaciones de cierre](comprobaciones.json).

La revisión posterior contrastó los 55 fragmentos con los cinco PDF, las 108 apariciones de fragmentos en los seis contextos con el corpus y las 72 citas públicas con sus textos e identificadores. Estos conteos comprueban procedencia, no corrección semántica de una síntesis. También verificó igualdad de instrucciones y parámetros comunes: [revisión local](revision-local.json). Se puede repetir esa revisión sin servicios ni llamadas a Gemini ejecutando [analizar.py](analizar.py) con Python y `pypdf`.

Los controles rápidos del repositorio (`node scripts/ia/validar-cambio.mjs`) y `git diff --check` pasaron. También se comprobó la lectura de los 67 JSON de la corrida, la sintaxis de los ejecutores Python y los 36 enlaces locales de este informe. Son verificaciones de los registros y del formato; no sustituyen las consultas reales descritas arriba. No se ejecutaron pruebas Java ni del frontend, porque no se modificó el código de la aplicación.

Quedan pendientes la corrección del tratamiento de la respuesta de información insuficiente, nuevas ejecuciones de los casos afectados por HTTP 503 y una evaluación con más preguntas y repeticiones. No se hicieron esas tareas ni se crearon diapositivas. Tampoco se evaluaron aquí consultas estructuradas, combinadas, otros valores de `k`, estabilidad ni costos.
