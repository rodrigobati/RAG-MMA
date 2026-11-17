# Prueba de embeddings de Gemini — 12 de noviembre de 2026

**Se ejecutó la prueba autorizada con los 55 fragmentos y las dos preguntas
originales mediante la API de Google. No se ejecutaron modelos locales.**

Gemini recuperó en primer lugar el pasaje de Pavlovich sobre su escaso uso de
grappling ofensivo, que en la base anterior ocupaba la posición 37. La consulta
de estilos sigue representando solo tres de los cinco perfiles. Esto muestra
un cambio útil en ese pasaje concreto; no demuestra que las respuestas finales
estén resueltas.

## Configuración y alcance

- Modelo remoto: `gemini-embedding-001`, versión `001` informada por Google.
- Vectores de 768 dimensiones, normalizados mediante L2 después de recibirlos.
- Documentos: tarea `RETRIEVAL_DOCUMENT`; preguntas: `RETRIEVAL_QUERY`.
- Mismos 55 fragmentos originales, sin cambiar segmentación, texto ni procedencia.
- Ocho peticiones `batchEmbedContents` para 57 textos, en lotes de hasta 8.
- Conteo previo con `countTokens` para cada texto: máximo de 155 tokens entre
  los fragmentos y 8/18 tokens para las preguntas. Todos quedan dentro del
  límite de entrada de 2048 informado por Google; no fue necesario recortar textos.
- Ranking por coseno exacto en memoria, sin filtro, `k=6` y umbral de 0,2.
- No se ejecutaron Qdrant, PostgreSQL, clasificación, generación ni validación
  de respuestas. No se modificó la aplicación ni se recargaron sus colecciones.
- Los resultados anteriores se consultaron como referencia guardada, sin
  volver a ejecutar los modelos locales.

La autorización expresa del usuario para enviar los fragmentos y preguntas a
Google se obtuvo en el chat antes de esta ejecución. Se enviaron sus textos y
las tareas de recuperación, sin claves en las URLs o artefactos, ni vectores
anteriores, estado Git o datos de configuración local en los cuerpos.

Las preguntas fueron exactamente:

1. «¿Que estilos tiene cada luchador?»
2. «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?»

## Pregunta de suelo

Se siguieron los tres pasajes pertinentes de Pavlovich identificados en el
diagnóstico del 10 de noviembre, antes de esta prueba:

| Pavlovich, página 2 | Posición en la base anterior | Posición con Gemini |
| --- | ---: | ---: |
| Fragmento 1: uso escaso de grappling ofensivo | 37 | 1 |
| Fragmento 3: dificultades ante grappling, clinch y derribos | 36 | 48 |
| Fragmento 4: intención de regresar a pie | 18 | 25 |

Gemini incorpora uno de esos tres pasajes entre los primeros seis. Los otros
dos siguen fuera. No se dispone de un etiquetado exhaustivo de relevancias que
permita convertir este conteo en recall general.

Los seis fragmentos seleccionados fueron, en orden:

1. Pavlovich `p2:f1`: menciona que rara vez utiliza grappling ofensivo y prioriza
   mantener la pelea de pie.
2. Pavlovich `p2:f2`: limitaciones generales de su estilo explosivo.
3. Topuria `p1:f2`: base de jiu-jitsu y evolución de su estilo.
4. Topuria `p2:f1`: incluye una referencia a su transición de control a amenaza
   en grappling, que continúa en `p2:f2`.
5. Pavlovich `p1:f2`: trayectoria, boxeo y striking.
6. Topuria `p2:f2`: continuación de la referencia anterior y limitaciones de
   distancia, volumen y precisión.

La selección contiene pasajes de ambos perfiles, incluidos algunos pertinentes
al tema, pero también pasajes generales. El reparto de tres y tres es un
resultado del ranking: no se impuso una cuota por luchador.

## Pregunta de estilos

Los seis fragmentos pertenecen a Tsarukyan (cuatro), Pavlovich (uno) y Khabib
(uno). Faltan Topuria y Volkanovski. La lectura de los pasajes sí identifica
descripciones de estilo de los tres perfiles presentes, como Tsarukyan `p1:f4`
y `p2:f4`, Pavlovich `p1:f3` y Khabib `p1:f2`.

El conteo es **3 de 5 perfiles presentes en el contexto**, no tres respuestas
correctas ni una evaluación de generación. En la base guardada también estaban
presentes tres perfiles, con otra distribución.

## Comprobaciones ejecutadas

- Coincidencia exacta de los 57 textos enviados con la entrada original.
- Correspondencia entre los 55 documentos, sus IDs y la tarea documental, y
  entre las dos preguntas y la tarea de consulta.
- Recepción de 57 vectores de 768 componentes, finitos y normalizados.
- Recálculo independiente de rankings y del corte a seis con los vectores
  guardados, sin repetir llamadas de pago.
- Conservación del archivo de entrada, índice de origen y código/configuración
  de la aplicación mediante hashes.
- Coincidencia del ejecutor con el hash registrado en la corrida.
- Comprobación de que la clave no aparece en los artefactos.

No se ejecutaron Maven ni controles del frontend: no hubo cambios de aplicación.
El control documental del repositorio se conserva en
[control-rapido.json](control-rapido.json).

## Continuación

Se mantiene la elección del usuario de usar Gemini por ahora. Esta prueba
ya usa sus embeddings, pero **la aplicación Java todavía no está conectada
a ellos**: su puerto `GeneradorVectores` sigue ensamblado con el servicio Python.

El próximo cambio de aplicación sería implementar el adaptador de embeddings
de Gemini detrás de ese puerto y seleccionarlo en la configuración de Gemini.
Los vectores nuevos deben ir a una colección separada de 768 dimensiones:
no son compatibles con los vectores anteriores de 384 ni deben mezclarse con
ellos. Después corresponde verificar las respuestas con el generador Gemini
ya existente.

No se implementaron planificadores de consultas ni se cambió HU-RAG-01.

## Artefactos

- [evaluar.py](evaluar.py): ejecutor utilizado.
- [configuracion.json](configuracion.json): parámetros y hashes de entrada y código.
- [modelo-api.json](modelo-api.json): metadatos devueltos por Google.
- [longitudes.json](longitudes.json): conteos de tokens de los 57 textos.
- `lote-01` a `lote-08`: solicitudes y respuestas originales en JSON, sin credenciales.
- [vectores.json](vectores.json): vectores normalizados con orden explícito de IDs.
- [resultados.json](resultados.json): rankings completos, seleccionados y tiempos.
- [comprobaciones.json](comprobaciones.json): verificación posterior.
- [Entrada original](../embeddings-20261112/entrada.json).
- [Antecedentes de preparación](PREPARACION.md) y
  [prueba sintética](prueba-sintetica.json).

Las tareas diferenciadas de documentos/consultas y la normalización de los
vectores reducidos siguen la
[documentación oficial de embeddings de Google](https://ai.google.dev/gemini-api/docs/embeddings).
Los resultados anteriores son de esta ejecución, no cifras trasladadas de
esa documentación ni una prueba de calidad general del sistema.
