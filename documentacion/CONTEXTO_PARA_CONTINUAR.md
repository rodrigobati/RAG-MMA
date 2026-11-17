# Contexto para continuar RAG-MMA

Actualizado el 17 de noviembre de 2026, después de incorporar y verificar `thinking_level=low` en el cliente de Gemini. Este es el estado de continuación; los apartados históricos conservan antecedentes y no definen tareas autorizadas.

## Punto exacto de continuación

**Último acuerdo:** el usuario aceptó que la comparación Topuria–Pavlovich funcionó en la prueba con el código actualizado y dijo: «estamos bien por ahora», para continuar en otro chat. Pidió guardar este contexto. No queda una prueba en ejecución ni una autorización para implementar otros pendientes.

**Cambio ya incorporado:** [ClienteGemini.java](../backend/Java/src/main/java/com/rag/infraestructura/gemini/ClienteGemini.java) agrega `generation_config.thinking_level=low`. Se actualizó su prueba de contrato, README y arquitectura. La opción se envía en las tres operaciones del cliente: clasificación, generación documental y extracción. No se cambió el modelo persistido: sigue siendo `gemini-3.5-flash-lite`. No volver a tratar este ajuste como una propuesta sin aplicar.

La [validación final de implementación](evaluaciones/implementacion-thinking-low-20261117/RESULTADOS.md) es la referencia principal. La propuesta histórica llamada `PROPUESTA_NO_APLICADA.patch` ya fue incorporada después de la autorización; su nombre conserva el estado de cuando se preparó.

El objetivo sigue siendo un RAG simple, con Gemini como LLM y respaldo documental. **HU-RAG-01 sigue en borrador: no se aprobó ni implementó el planificador de búsquedas.** No reactivar automáticamente esa propuesta ni migrar los embeddings.

Lectura mínima al retomar: [AGENTS.md](../AGENTS.md), este archivo y la validación final enlazada. Leer el resto de la bibliografía o las especificaciones según el trabajo que el usuario elija.

## Últimas pruebas ejecutadas: 17 de noviembre

Se probó la imagen del backend con el JAR actualizado y su arranque normal, **sin auxiliares, montajes ni interceptores que agregaran `low`**. Se usaron recuperación HIBRIDA y k=18.

| Pregunta enviada | Respuesta observada |
| --- | --- |
| ¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich? | HTTP 200; dos afirmaciones con dos citas de los perfiles preguntados, sin devolución alternativa de pasajes. |
| ¿Cómo describe el corpus la técnica de natación de Pavlovich? | HTTP 200; la API devolvió 18 pasajes por el manejo existente de respuestas no verificables. No es una abstención limpia de la API. |

Respuesta de la comparación:

> - Topuria cuenta con una transición de pie a suelo fluida y agresiva, conectando golpes duros y tomando ángulos desde esa posición. [C5]
> - Pavlovich no utiliza el grappling de manera ofensiva y su intención técnica es siempre regresar a pie para mantener la pelea donde su striking domina. [C17]

Se revisó el respaldo de ambas citas y su coincidencia con el corpus. Es una comparación básica; no demuestra calidad general para todas las consultas o valores de k. En la última ejecución no se capturó la salida cruda del LLM para natación: no deducir una abstención literal solo a partir de la respuesta pública.

Antes, en el [diagnóstico temporal](evaluaciones/gemini-flash-comparacion-20261117/reanudacion-01/RESULTADOS.md), el generador sí había devuelto la abstención literal para natación con `low`. También se observó un fallo con la pregunta «¿Qué estudios universitarios completó Ilia Topuria y qué universidad expidió su título?»: se clasificó como ESTRUCTURADA y la API respondió «No hay una posicion de ranking registrada para Ilia Topuria.» Esa respuesta es incorrecta para la pregunta y no se debe ocultar al resumir las pruebas.

Comprobaciones finales:

- `mvn -o verify`: 204 pruebas reportadas, 202 ejecutadas, cero fallos y errores, dos omitidas; seis umbrales JaCoCo de al menos 90 % aprobados. Las omitidas requieren `RAG_EVALUACION_ARCHIVO` y `QDRANT_URL_PRUEBA`, ausentes en esa ejecución.
- Imagen local `rag-mma-java-api:latest` actualizada y verificada con el JAR nuevo. SHA-256 del JAR: `7880c62fefbad9a90ce932b792221165228a81aea3661a5797b9cfd32ced775c`.
- Los 55 fragmentos y vectores conservaron la huella `e35a80a33cd350d65fccf1713407ea7eb4ebfbdb574db412be1521ccaea32316` antes y después de las consultas.
- La API temporal de validación se detuvo y eliminó; no se inició el frontend. No asumir que una API normal o la interfaz están atendiendo solicitudes.
- No se hizo una nueva ingesta ni una prueba de interfaz. No se repitieron las pruebas del frontend para este cambio Java.

Las claves están en archivos locales excluidos de Git; no copiarlas al contexto. El uso satisfactorio del 17 de noviembre no garantiza disponibilidad futura del proveedor.

## Pendientes actuales: requieren acordar el próximo trabajo

1. **Clasificación y respuesta de ranking ajena a la pregunta.** La consulta universitaria tomó el recorrido estructurado. En `ServicioConsultasEstructuradas`, la búsqueda de `top` mediante `contains` coincide dentro de `Topuria`, lo que explica la respuesta de ranking una vez elegida esa vía. No se corrigió. No se ejecutó esa misma pregunta con el ajuste anterior, por lo que no se atribuye la clasificación exclusivamente a `low`.
2. **Presentación de abstenciones.** El prompt permite «No hay información suficiente en los documentos proporcionados.» sin citas, pero `ValidadorRespuestaDocumental` exige referencias por línea. La abstención se rechaza y la API muestra pasajes. Ese manejo no se modificó.

Si el usuario pide continuar, presentar estos pendientes y acordar cuál abordar antes de modificar código. No ampliar automáticamente la tarea a ambos problemas, al planificador o a embeddings. No repetir pruebas ya aprobadas sin explicar qué cambio o duda concreta exige hacerlo.

## Pruebas BM25 e híbrida: ya ejecutadas

Las cuatro pruebas pendientes de k=18 se hicieron el 17 de noviembre, **antes de incorporar `low`**. [Resultados](evaluaciones/bm25-hibrida-k18-20261117/RESULTADOS.md). Estilos describió los cinco perfiles en ambos modos; la comparación de suelo se abstuvo en ambos. Contar perfiles descritos no implica que todas las afirmaciones o estilos sean correctos o exhaustivos.

El archivo [PENDIENTES_BM25_E_HIBRIDA_K18.md](evaluaciones/PENDIENTES_BM25_E_HIBRIDA_K18.md) conserva el nombre histórico, pero su contenido ya las marca ejecutadas. No repetirlas por interpretar su nombre como una tarea abierta. Después de incorporar `low` se verificó la comparación con HIBRIDA/k=18; no se repitieron estilos ni la comparación BM25 con el ajuste nuevo.

Los intentos con otros modelos Flash tuvieron errores de disponibilidad. La captura HTTP confirmó que el contexto se enviaba completo y la abstención ya venía del proveedor. El ajuste `low` se eligió a partir de la [opción documentada por Google](https://aistudio.google.com/docs/thinking) y de las pruebas conservadas; no se demostró una causa interna única. Incluso con `low`, el proveedor reportó cero tokens `thought` en la prueba aislada: no afirmar que se midió un aumento de razonamiento interno.

## Embeddings: antecedentes del 12 de noviembre

La aplicación **sigue usando el servicio Python** con `sentence-transformers/all-MiniLM-L6-v2`. Pedir Gemini como LLM no significó sustituir ese generador vectorial. No hay un adaptador de embeddings de Gemini integrado ni una reingesta con ese proveedor.

Los [experimentos locales](evaluaciones/embeddings-20261112/RESULTADOS.md) y la [prueba de gemini-embedding-001](evaluaciones/embeddings-gemini-20261112/RESULTADOS.md), con 768 dimensiones, son antecedentes aislados. El envío de los 55 fragmentos y dos preguntas a Google ya había sido autorizado y ejecutado. No volver a pedir permiso para aquel mismo envío si el usuario solicita repetirlo, ni interpretar esa autorización como permiso para migrar las bases o implementar ahora otro adaptador.

La propuesta de conectar embeddings de Gemini como siguiente paso pertenecía al resumen del 12 de noviembre y **ya no es la continuación acordada**.

El proyecto activo es C:/Users/pelud/Documents/UNRN/Trabajo Final de Carrera/RAG-MMA. Las otras copias son auxiliares. Consultar Git desde este repositorio. La rama de continuación es `codex/avance-rag-simple-2026-11-17`; usar `git log -1` para identificar el commit que guarda el avance. `ae59f5acf02974d673742028ef9a1c729600f6c0` es la revisión base histórica, anterior a estos cambios. Comprobar rama y estado antes de editar y conservar cualquier cambio posterior del usuario. Los archivos de entorno con claves, dependencias y compilados siguen excluidos del versionado.

## Preferencias y autorización

- Responder en español. El usuario necesita explicaciones concretas de qué habría que programar y prefiere propuestas acotadas. Una propuesta general mezcló demasiados pendientes y se redujo al prototipo descrito en HU-RAG-01.
- Explicar antes de cada acción qué se hará y para qué. Al informar pruebas, decir qué pregunta se envió, qué respuesta llegó, qué citas la respaldan y qué cambio se propone, con su fundamento. Evitar limitarse a «funcionó», códigos HTTP o enlaces a informes.
- Solo modificar archivos, configuración, datos o servicios cuando el usuario lo pida. Este resumen no autoriza implementar el borrador, reingerir documentos ni cambiar embeddings.
- Separar hechos medidos, interpretación bibliográfica y decisiones propias. Las fuentes fundamentan evaluar una alternativa, no garantizan mejoras en MMA.
- No presentar citas existentes, HTTP 200, similitud ni cobertura de tests como pruebas de calidad semántica.
- No reincorporar afirmaciones experimentales retiradas: consultar afirmaciones-experimentales-pendientes.md en la carpeta académica superior.

## Estado del sistema y operación

Java/Spring Boot coordina ingesta, clasificación, recuperación y generación. Python genera embeddings; Qdrant conserva fragmentos, PostgreSQL perfiles y React/Nginx presenta el resultado.

- Modos implementados: VECTORIAL, LEXICA/BM25 e HIBRIDA/RRF. El predeterminado sigue siendo VECTORIAL.
- `k` admite de 1 a 18 y vale 6 si se omite. No cambiar el valor predeterminado a 18 por el resultado de esta prueba. Algunas skills conservan referencias antiguas al máximo 15: prevalecen el código y AGENTS.md actuales.
- Configuración evaluada: Qdrant 1.20.0, colección docs_chunks, 384 dimensiones, distancia coseno, umbral 0,2; sentence-transformers/all-MiniLM-L6-v2; fragmentos de 600 caracteres y solapamiento de 50, por página.
- Proveedores implementados: Ollama, OpenAI y Gemini, detrás de ModeloLenguaje. La réplica de Gemini usó gemini-3.5-flash-lite.
- Las configuraciones locales .env.gemini y .env.openai contienen claves y están excluidas de Git. No mostrarlas ni copiarlas a documentación.
- Gemini usa Interactions API, revisión `2026-05-20`, `store: false` y `generation_config.thinking_level=low`. Esta última opción ya está en el código, no en un auxiliar temporal ni en una variable nueva de `.env.gemini`.
- Un intento anterior con OpenAI y el nombre configurado gpt-6-luna devolvió un error de saldo/cuota. Esa configuración no demuestra disponibilidad ni habilitación actual del modelo. Las pruebas posteriores conservadas se hicieron con Gemini.

Último estado observado el 17 de noviembre: PostgreSQL, Qdrant y el servicio vectorial estaban levantados; las APIs temporales de las pruebas se retiraron y no se inició el frontend. No asumir que ese estado sigue vigente al abrir otro chat ni iniciar servicios solamente para leer este resumen.

Hubo fallos de DNS de Docker en ejecuciones anteriores. Para la última validación se empaquetó el JAR verificado en el runtime local y se actualizó `rag-mma-java-api:latest`; el hash dentro del contenedor coincidió con el nuevo JAR. El JAR previo quedó en `backend/Java/target/control-before-thinking-low-20261117/app.jar`. No usar ese respaldo como la versión actual ni borrar volúmenes o `target` como validación rutinaria: allí siguen existiendo evidencias históricas ignoradas por Git.

## Antecedentes: preguntas y pruebas originales

Solicitudes exactas repetidas con Gemini, ambas con k=6:

1. «¿Que estilos tiene cada luchador?»
2. «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?»

No sustituirlas por otras consultas de comprobación sobre Topuria. k es el corte final de fragmentos, no la dimensión del vector.

Corpus evaluado: 55 fragmentos, 11 por perfil.

| Perfil | doc_id |
| --- | --- |
| Topuria | topuria-prueba |
| Pavlovich | sergei-pavlovich-perfil-tecnico-y-competitivo |
| Khabib | khabib-nurmagomedov-perfil-tecnico-y-competitivo |
| Tsarukyan | arman-tsarukyan-perfil-tecnico-y-competitivo |
| Volkanovski | alexander-volkanovski-perfil-tecnico-y-competitivo |

Artefactos:

- [Ollama, 5 de noviembre](evaluaciones/antecedentes-target/prueba-cinco-perfiles-20261105-171826/RESULTADOS.md).
- [Réplica Gemini, 6 de noviembre](evaluaciones/antecedentes-target/prueba-cinco-perfiles-gemini-20261106-220201/RESULTADOS.md), con configuración, solicitudes, respuestas e intentos. Se usaron copias temporales de los datos conservando vectores y payload.
- [Diagnóstico, 10 de noviembre](evaluaciones/antecedentes-target/diagnostico-recuperacion-20261110/RESULTADOS.md), con script de reproducción, rankings, consultas y lecturas del índice.

Los enlaces anteriores apuntan a copias versionadas en `documentacion/evaluaciones/antecedentes-target/`, con un manifiesto de hashes. Los originales siguen en `target`; otros artefactos ignorados todavía requieren conservación antes de una limpieza. El resumen no reemplaza las respuestas ni configuraciones originales.

En las pruebas del 6 de noviembre con k=6, estilos describió 3/5 perfiles en vectorial, 4/5 en BM25 y 3/5 en híbrida. En suelo, el validador rechazó las tres síntesis y devolvió pasajes. Estilos/BM25 tuvo un primer HTTP 503 de Gemini; el reintento terminó en HTTP 200. Son antecedentes de dos preguntas, no métricas generales ni el resultado actual de HIBRIDA/k=18 con `low`.

## Diagnóstico comprobado

Se contrastaron los 55 puntos con los PDF mediante PDFBox, reproduciendo saltos de línea y fin de página de Linux. Los 55 textos y posiciones coincidieron; los vectores tenían 384 componentes válidos y el índice BM25 cubría los 55 puntos.

Pavlovich tiene evidencia pertinente en página 2: fragmento 1, uso escaso de grappling ofensivo; fragmento 3, limitaciones ante grappling/clinch/derribos; fragmento 4, intención de regresar a pie. Para la pregunta de suelo:

| Fragmento | Vectorial | BM25 | Híbrida |
| --- | ---: | ---: | ---: |
| p2:f1 | 37 | 14 | 24 |
| p2:f3 | 36 | 22 | 29 |
| p2:f4 | 18 | 20 | 17 |

Ninguno entra con k=6. Los tres superan el umbral coseno de 0,2: bajarlo manteniendo seis resultados no los incorporaría. El primer fragmento de Topuria está en posición 10 en vectorial.

La repetición produjo los mismos seis puntos y orden que las citas guardadas de Gemini en los tres modos. Se consultaron Qdrant y vectores y se reprodujo RRF conforme al código Java; no fue una nueva ejecución completa de clasificación/generación. Los puntos, textos y vectores permanecieron iguales antes/después.

Un recorte del ranking vectorial guardado a solo Topuria y Pavlovich dejó esos pasajes en posiciones 17, 16 y 11. Fue una inspección del ranking, no una consulta filtrada nueva a Qdrant. El filtro por nombres y un reparto fijo 3+3 no son una solución demostrada.

El recorrido semántico busca con la pregunta completa y no asegura cobertura por entidad y tema. En los antecedentes con k=6 se comprobó ausencia de pasajes pertinentes. **No se conoce el texto original rechazado en las tres síntesis del 6 de noviembre:** no atribuirles una causa exacta. Las capturas posteriores del 16 y 17 de noviembre sí conservaron abstenciones literales; el último cambio produjo la comparación básica con HIBRIDA/k=18.

En una comprobación local del 11 de noviembre, ValidadorRespuestaDocumental aceptó una afirmación contradictoria con una cita existente y rechazó una abstención sin citas. Confirma que valida referencias y líneas, no respaldo semántico. No se modificó el validador.

## Propuesta pendiente de revisión

[HU-RAG-01](especificaciones/HU-RAG-01-PLANIFICACION-DE-BUSQUEDAS.md) define un prototipo, no una funcionalidad existente:

1. PlanificadorConsulta: usar ModeloLenguaje para proponer intención, nombres, tema y tareas; la aplicación valida y resuelve IDs contra el catálogo.
2. Recuperación: ejecutar pregunta original y subpreguntas por perfil/tema, reutilizar filtros y modalidades, reunir candidatos y conservar procedencia y puntuaciones por búsqueda.

Puede evaluarse antes de activarlo en la API. No incluye una reforma de arquitectura, embeddings, ingesta, segmentación, grafo ni validación semántica general. Un reranker es opcional por evaluar.

Decisiones abiertas:

- DR-01: selección final del contexto; no hay cuota por persona fijada.
- DR-02: límites de subpreguntas, candidatos y duración.
- DR-03: manejo de planes ambiguos, no resueltos o fallidos antes de integrar en /consultar.
- DR-04: activación y criterios de mejora, regresión y costo, acordados antes de evaluar el conjunto final.

El experimento distingue base actual, filtro por entidades, búsquedas planificadas y, opcionalmente, reranking. Mantener presupuestos comparables y medir recuperación y generación por separado. Etiquetar preguntas y pasajes; el documento correcto puede no contener evidencia pertinente al tema.

La [alternativa archivada el 4 de noviembre](alternativas/comparacion-por-perfil/README.md) fijaba dos perfiles, reparto de pasajes y síntesis con citas por perfil. El usuario pidió retirarla. Sigue conservada y **no debe reaplicarse automáticamente**.

## Bibliografía y skills

La [bibliografía aplicada](BIBLIOGRAFIA_APLICADA.md) incorporó el 12 de noviembre:

| ID | Artículo de 2025 | Aporte al borrador |
| --- | --- | --- |
| BIB-RAG-04 | Ammann, Golde y Akbik, Question Decomposition for Retrieval-Augmented Generation, ACL Student Research Workshop. | Consulta original y subpreguntas; comparación separada de descomposición y reordenamiento. |
| BIB-RAG-05 | Xie et al., Do RAG Systems Cover What Matters?, NAACL. | Cobertura de aspectos centrales en contexto y respuesta. |
| BIB-RAG-06 | Joren et al., Sufficient Context, ICLR. | Suficiencia del contexto y fallos de generación por separado. |
| BIB-RAG-07 | Zhu et al., Mitigating Lost-in-Retrieval Problems, ACL. | Conservar entidades explícitas al descomponer; no obliga a incorporar un grafo. |

El registro contiene autores completos, enlaces, apartados consultados y límites. No convertir porcentajes publicados en resultados del trabajo de MMA.

Hay skills locales clean-architecture, 121-java-object-oriented-design, java-coding-standards y springboot-patterns, registradas en skills-lock.json, además de las especialidades RAG-MMA. Orientan diseño y revisión; no validan empíricamente la recuperación. La valoración arquitectónica orientativa mencionada en el chat no es una métrica de calidad del RAG ni justifica ampliar la tarea.

## Informe académico actualizado

El informe del usuario es [Trabajo Final de Carrera.docx](<../../Trabajo Final de Carrera.docx>), en la carpeta académica superior, titulado «Retos y limitaciones en la implementación de arquitecturas de Generación Aumentada por Recuperación». Los PDF con nombres similares son exportaciones anteriores; no se actualizaron.

Se agregaron únicamente cuatro entradas a «8. Referencias»:

- [15] Ammann, Golde y Akbik.
- [16] Xie y colaboradores.
- [17] Joren y colaboradores.
- [18] Zhu y colaboradores.

No se añadieron citas nuevas dentro del cuerpo ni se redactaron resultados o apartados teóricos. El informe no fue actualizado por completo para describir las capacidades recientes del código.

Se inspeccionaron las 15 páginas renderizadas y después se actualizó el original. Solo cambiaron word/document.xml y sus relaciones de hipervínculos; se comprobó que el contenido anterior se conservaba.

- [Copia anterior](../../tmp/bibliografia-planificacion-2026-11-12/original.docx).
- [Verificación](../../tmp/bibliografia-planificacion-2026-11-12/verificacion.json).
- QA en ../../tmp/bibliografia-planificacion-2026-11-12/render/.
- SHA-256 final: 04c6359cbfdb3829cdfd19b49231a6e7beb8a11c1a483cb1529605069f519cdd.

**El usuario autorizó expresamente usar LibreOffice instalado para esta verificación del informe.** Windows no incluía LibreOffice empaquetado y la skill de documentos lo restringía. Se usó C:/Program Files/LibreOffice/program/soffice.exe con el renderer de la skill y Python administrado. El helper informó un fallo al limpiar el perfil temporal después de producir PDF y 15 PNG: los archivos sí se verificaron y se normalizaron los nombres de las imágenes.

## Antecedentes: comprobaciones del 11 y 12 de noviembre

El 11 de noviembre, sobre el árbol local:

- mvn -o verify: 204 casos informados, 202 ejecutados sin fallos ni errores, 2 pruebas optativas omitidas; seis umbrales de cobertura del 90 % aprobados. Las variables de las corridas optativas con servicios se deshabilitaron en ese proceso.
- Frontend: npm run typecheck, npm run lint y npm run build aprobados.
- docker compose -f docker-compose.yml -f docker-compose.gemini.yml config --quiet aprobado. Valida configuración, no disponibilidad ni calidad.

Logs bajo backend/Java/target/analisis-sistema-20261111-*.log. No presentarlos como pruebas realizadas otra vez en el siguiente chat ni como evaluación real del planificador.

Para los cambios de Markdown se ejecutan controles documentales, sin iniciar servicios ni instalar dependencias. En aquel tramo del 12 de noviembre se modificó documentación y el informe, sin implementar la alternativa de recuperación. El cambio Java del 17 de noviembre y sus verificaciones se describen al principio de este archivo.

**Al retomar:** el usuario dejó este caso como satisfactorio por ahora. Leer el estado actual del principio y acordar el próximo trabajo; no ejecutar otra prueba, cambiar embeddings o implementar pendientes solo por abrir este contexto. La planificación HU-RAG-01 sigue sin aprobarse ni implementarse.
