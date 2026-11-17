# BM25 e híbrida con Gemini y k=18

Pruebas ejecutadas el 17 de noviembre de 2026, desde las 15:20:52, hora de Argentina (UTC−03:00).

## Resultado principal

**BM25 e híbrida describieron a los cinco luchadores en la pregunta de estilos. Ninguna redactó la comparación de suelo.** En ambas consultas de suelo, Gemini devolvió la abstención permitida por el prompt y el validador la rechazó por no incluir referencias; Java la sustituyó por 18 pasajes.

| Modalidad | Pregunta | Perfiles presentes en el contexto | Respuesta final | Tiempo HTTP |
| --- | --- | --- | --- | --- |
| BM25 (`LEXICA`) | Estilos | 5 de 5; 18 fragmentos | **5 de 5 luchadores descritos**, con 5 citas | 7,092 s |
| BM25 (`LEXICA`) | Suelo | Ambos solicitados y otros tres; 18 fragmentos | Abstención sustituida por pasajes; sin comparación | 4,806 s |
| Híbrida (`HIBRIDA`) | Estilos | 5 de 5; 18 fragmentos | **5 de 5 luchadores descritos**, con 11 citas | 20,969 s |
| Híbrida (`HIBRIDA`) | Suelo | Ambos solicitados y otros tres; 18 fragmentos | Abstención sustituida por pasajes; sin comparación | 6,138 s |

El recuento de 5/5 en estilos significa cinco personas efectivamente descritas en la respuesta final, con citas de sus propios perfiles. Se leyeron las cinco líneas de cada respuesta y sus fuentes. **No significa exactitud del 100 % de todos los detalles ni descripción exhaustiva de todas las disciplinas.** Se identificó una cita truncada en BM25, detallada más abajo.

Las cuatro solicitudes terminaron en HTTP 200, sin reintentos. Ese estado no se usa como criterio de calidad. Todas siguieron el recorrido `SEMANTICA`, con `degradada=false`; las modalidades de recuperación ejecutadas fueron las indicadas en la tabla.

## Preguntas y condiciones

Se enviaron exactamente las dos preguntas originales, con `k=18` explícito:

1. «¿Que estilos tiene cada luchador?»
2. «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?»

| Configuración | Valor |
| --- | --- |
| Modelo de lenguaje | Gemini `gemini-3.5-flash-lite` |
| Corpus | Cinco perfiles, 55 puntos en `docs_chunks` |
| Qdrant | 1.20.0 |
| Embeddings conservados | `sentence-transformers/all-MiniLM-L6-v2`, 384 dimensiones |
| Rama vectorial de la híbrida | Coseno, umbral 0,2, máximo 30 candidatos |
| Rama léxica de la híbrida | Máximo 30 candidatos |
| Fusión | RRF, constante 60; corte final en 18 |
| BM25 | Saturación `k=1.2`, normalización `b=0.75` |

El parámetro de saturación de BM25 no es el `k=18` de fragmentos finales. Los puntajes BM25 y RRF no se interpretan como porcentajes de respaldo.

Se usaron instancias temporales en los puertos 8081 (BM25) y 8082 (híbrida), con el mismo JAR de la referencia vectorial y el mismo registrador del puerto `ModeloLenguaje`. No se cambiaron prompt, validador, embeddings, documentos ni código de aplicación. El JAR conserva el SHA-256 `fd4196c0075562b65caf75459c28174c734255960fcc9e7399da2a93481b4056`.

La inicialización de cada instancia comprobó la colección y el índice BM25 existentes. No hubo reingesta ni cambios en el esquema del payload. BM25 no vectorizó las preguntas. La híbrida obtuvo 30 candidatos por rama, registró 16 duplicados para estilos y 19 para suelo y seleccionó 18 fragmentos en cada caso.

[Configuración y hashes](configuracion.json) · [Ejecuciones](ejecuciones.json) · [Recuentos y revisión humana](analisis.json) · [Integridad del corpus](comprobaciones.json)

## Estilos: cuántos luchadores se describieron

Los cinco esperados fueron Topuria, Pavlovich, Khabib, Tsarukyan y Volkanovski. En esta prueba ambos métodos generaron cinco líneas, cada una dedicada a un luchador. El validador conservó las cinco; el texto validado coincide con el entregado por la API.

| Luchador | Fragmentos en contexto BM25 | Citas en respuesta BM25 | Fragmentos en contexto híbrido | Citas en respuesta híbrida | ¿Descrito en ambas? |
| --- | --- | --- | --- | --- | --- |
| Topuria | 2 | 1 | 2 | 2 | Sí |
| Pavlovich | 4 | 1 | 4 | 3 | Sí |
| Khabib | 4 | 1 | 4 | 2 | Sí |
| Tsarukyan | 4 | 1 | 5 | 2 | Sí |
| Volkanovski | 4 | 1 | 3 | 2 | Sí |
| **Total** | **18** | **5** | **18** | **11** | **5 de 5** |

### Contenido de las respuestas y fuentes

Los identificadores C1–C18 se reinician en cada consulta; las referencias de BM25 no son intercambiables con las de híbrida.

| Luchador | BM25: descripción y cita | Híbrida: descripción y citas |
| --- | --- | --- |
| Topuria | Gestión del espacio reducido y striking de golpes tensos y directos, C11 | Rango corto/medio-corto, base de jiu-jitsu y striking explosivo, C10 y C12 |
| Pavlovich | Golpes explosivos, combinaciones cortas, presión inmediata y jab, C6 | Golpes explosivos, presión, potencia y agresividad ofensiva, C8, C14 y C17 |
| Khabib | Derribos, clinch y control superior, C7 | Los mismos componentes y estilo grappler-posicional, C4 y C5 |
| Tsarukyan | Variación de golpes en movimiento y entradas de derribo, C4 | Agarres, transiciones y combinación de sambo, wrestling y striking, C2 y C15 |
| Volkanovski | Control del espacio, decisiones precisas, golpes rectos y fintas, C1 | Control del espacio, desplazamientos calculados, presión selectiva y defensa versátil, C1 y C6 |

Las citas corresponden a los perfiles de los luchadores descritos. La híbrida explicita el jiu-jitsu de Topuria, mientras BM25 se centra en su striking. No se puntuó si cada respuesta enumeraba todas las disciplinas posibles.

**Límite concreto de respaldo en BM25:** la cita C4 de Tsarukyan termina con «ángulos poco pr». La respuesta completa la expresión como «ángulos poco previsibles». La descripción principal de golpes y derribos sí aparece en C4, pero ese detalle completo no puede verificarse literalmente en la cita asignada. El validador lo acepta porque comprueba referencias y formato, no respaldo semántico palabra por palabra. No se contabiliza esta observación como una afirmación falsa del corpus; se registra como una limitación de la evidencia citada.

### Comparación con los resultados anteriores

| Modalidad | Estilos con k=6, 6 de noviembre | Estilos con k=18 |
| --- | --- | --- |
| Vectorial | 3/5 descritos: Khabib, Volkanovski y Tsarukyan | El 16 de noviembre devolvió pasajes de cinco perfiles, sin síntesis aceptada |
| BM25 | 4/5 descritos; faltó Topuria | **5/5 descritos en esta corrida** |
| Híbrida | 3/5 descritos; faltaron Topuria y Pavlovich | **5/5 descritos en esta corrida** |

En BM25 la cita utilizada para describir a Topuria fue C11, por debajo del corte original de seis. En híbrida, las primeras fuentes utilizadas para Pavlovich y Topuria fueron C8 y C10. La ampliación del contexto permitió usar esas fuentes en las respuestas actuales. No se volvió a ejecutar k=6 ni vectorial en esta tanda; las referencias son corridas anteriores, en fechas distintas.

[Referencia anterior y sus respuestas](../repeticion-suelo-20261116/RESULTADOS.md)

## Suelo: perfiles presentes y evidencia pertinente

La pregunta pide comparar dos luchadores. En ambas modalidades hay pasajes de esos dos y de otros tres perfiles:

| Perfil | Fragmentos BM25 | Fragmentos híbrida |
| --- | --- | --- |
| Topuria | 2 | 3 |
| Pavlovich | 7 | 7 |
| Khabib | 5 | 6 |
| Tsarukyan | 2 | 1 |
| Volkanovski | 2 | 1 |
| **Total** | **18** | **18** |
| **Pertenecientes a otros perfiles** | **9** | **8** |

Un fragmento del perfil correcto puede tratar sobre otro aspecto. Se identificó esta evidencia pertinente al juego de suelo:

| Modalidad | Evidencia de Topuria | Evidencia de Pavlovich |
| --- | --- | --- |
| BM25 | C4, página 2, fragmento 3: transición de pie a suelo fluida y agresiva. C11, página 1, fragmento 1: grappling ofensivo y transiciones hacia control o finalizaciones. | C14, página 2, fragmento 1: declara que rara vez utiliza grappling ofensivo y prioriza la distancia donde su striking puede decidir. |
| Híbrida | C5, página 2, fragmento 3, y C12, página 1, fragmento 1: los mismos pasajes de transición y grappling ofensivo. | C17, página 2, fragmento 4: declara preferencia por regresar de pie y por el espacio donde domina su striking. |

Por lectura humana, estos pasajes permiten un contraste limitado sobre la intención ofensiva en suelo y la preferencia por combatir de pie. Esa lectura no fue la respuesta del modelo ni demuestra cobertura completa de la comparación. Los pasajes de Topuria sobre transición terminan a mitad de una oración; su continuación, página 2, fragmento 4, no entró en estas dos modalidades.

Tampoco entraron todos los pasajes de Pavlovich previamente identificados como pertinentes:

| Pasaje de Pavlovich | BM25 k=18 | Híbrida k=18 |
| --- | --- | --- |
| Página 2, fragmento 1: uso escaso de grappling ofensivo | Sí, C14 | No |
| Página 2, fragmento 3: limitaciones ante grappling, clinch y derribos | No | No |
| Página 2, fragmento 4: intención de regresar de pie | No | Sí, C17 |

### Qué generó Gemini y qué mostró Java

Las salidas originales de Gemini fueron idénticas en ambas modalidades:

> No hay información suficiente en los documentos proporcionados.

Se comprobó cada salida con el validador original del JAR, usando las referencias presentes en el contexto, sin realizar nuevas llamadas al modelo:

| Comprobación | BM25 | Híbrida |
| --- | --- | --- |
| Abstención literal permitida por el prompt | Sí | Sí |
| Referencias disponibles | 18 | 18 |
| Líneas de la salida original | 1 | 1 |
| Líneas aceptadas por el validador | 0 | 0 |
| `verificable` según el código | `false` | `false` |
| Respuesta pública | 18 pasajes, sin comparación | 18 pasajes, sin comparación |

La abstención no contiene citas y el validador descarta la única línea. El servicio documental la sustituye por el encabezado «No se pudo generar una síntesis completamente respaldada» y los extractos. **Ese comportamiento está confirmado para las dos consultas de suelo de esta tanda.**

No se determinó por qué Gemini decidió abstenerse. La presencia de evidencia parcial no demuestra que todo el contexto sea suficiente para cualquier comparación, ni permite atribuir la abstención a una causa concreta sin otros controles.

## Conclusiones y límites

- Se ejecutaron las cuatro consultas pendientes: BM25 e híbrida, estilos y suelo, todas con k=18 y Gemini. Hubo cuatro solicitudes a la aplicación y ocho llamadas al modelo: clasificación y generación por cada consulta. Las cuatro clasificaciones fueron `SEMANTICA`.
- **Estilos:** ambas modalidades alcanzaron cinco personas descritas con fuentes de su perfil. Es una mejora observada de cobertura frente a los antecedentes k=6, no una tasa general de exactitud. Las respuestas son breves y se conserva la observación de cita truncada en BM25.
- **Suelo:** ninguna entregó la comparación. Se recuperó información de ambos luchadores, pero el modelo se abstuvo y la aplicación volvió a reemplazar esa abstención por pasajes.
- El defecto entre la abstención permitida y el validador continúa sin corregir. Reconocer la abstención evitaría sustituirla por extractos; no bastaría por sí solo para producir la comparación.
- No se hicieron repeticiones para medir estabilidad ni una nueva corrida pareada de los controles k=6 o vectorial. Los tiempos son observaciones de estas solicitudes, no estimaciones generales de rendimiento. No se midieron costos ni se certificó exhaustividad de estilos.
- No se modificó código de aplicación, prompt ni validador. El corpus completo y el esquema del índice permanecieron iguales. Se retiraron las instancias temporales al terminar.

## Artefactos

| Caso | Solicitud | Contexto completo | Salida original de Gemini | Respuesta pública | Validación local |
| --- | --- | --- | --- | --- | --- |
| BM25, estilos | [JSON](bm25/estilos-solicitud.json) | [18 pasajes](bm25/estilos-contexto.json) | [Texto](bm25/capturas/02-respuesta.txt) | [JSON](bm25/estilos-respuesta-api.json) | [JSON](bm25/estilos-validacion.json) |
| BM25, suelo | [JSON](bm25/suelo-solicitud.json) | [18 pasajes](bm25/suelo-contexto.json) | [Texto](bm25/capturas/04-respuesta.txt) | [JSON](bm25/suelo-respuesta-api.json) | [JSON](bm25/suelo-validacion.json) |
| Híbrida, estilos | [JSON](hibrida/estilos-solicitud.json) | [18 pasajes](hibrida/estilos-contexto.json) | [Texto](hibrida/capturas/02-respuesta.txt) | [JSON](hibrida/estilos-respuesta-api.json) | [JSON](hibrida/estilos-validacion.json) |
| Híbrida, suelo | [JSON](hibrida/suelo-solicitud.json) | [18 pasajes](hibrida/suelo-contexto.json) | [Texto](hibrida/capturas/04-respuesta.txt) | [JSON](hibrida/suelo-respuesta-api.json) | [JSON](hibrida/suelo-validacion.json) |

Los prompts originales y las clasificaciones están en las carpetas `bm25/capturas/` e `hibrida/capturas/`. [Traza BM25](bm25/java-traza.txt) · [Traza híbrida](hibrida/java-traza.txt).

Las lecturas completas del índice y las clases compiladas se conservaron en `backend/Java/target/bm25-hibrida-k18-20261117/`, ignorado por Git. La huella canónica del corpus antes y después fue `e35a80a33cd350d65fccf1713407ea7eb4ebfbdb574db412be1521ccaea32316`.

Los auxiliares [levantar.ps1](levantar.ps1), [ejecutar.py](ejecutar.py), [RegistroRespuesta.java](RegistroRespuesta.java) y [RevisarValidacion.java](RevisarValidacion.java) documentan la ejecución y la captura. Las carpetas ya contienen evidencia: no sobrescribirlas al repetir una prueba.
