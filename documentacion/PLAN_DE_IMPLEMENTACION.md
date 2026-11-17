# Plan de implementación de RAG-MMA

Estado: propuesta inicial de trabajo pendiente, revisada el 27 de octubre de 2026 sobre el código de `main` en `ae59f5a`. Se debe actualizar al implementar cada parte.

Este documento complementa [AGENTS.md](../AGENTS.md) y [Arquitectura y funcionamiento](ARQUITECTURA_Y_FUNCIONAMIENTO.md). La arquitectura actual es la base del trabajo. Este plan identifica qué falta resolver, por qué y con qué evidencia se podrá cerrar cada punto.

El 28 de octubre de 2026 se incorporaron los principios del libro aportado, con referencias verificadas y aplicación al código, en [Criterios de diseño](CRITERIOS_DE_DISENO.md). Sus criterios orientan la evolución de los objetos y responsabilidades; no cambian el estado pendiente de las tareas ni sustituyen las soluciones de integridad y evaluación.

La misma revisión incorpora a Kimothi, Bruch/Gai/Ingber y Anthropic en [Bibliografía aplicada](BIBLIOGRAFIA_APLICADA.md), con los apartados consultados y su aplicación a indexación, evaluación, operación y experimentos de recuperación. Los resultados publicados por esas fuentes no se presentan como resultados obtenidos por RAG-MMA.

Los hallazgos provienen de lectura de código y configuración. No se ejecutaron experimentos, pruebas de carga ni simulaciones de fallos para elaborar este plan. Los defectos de interpretación se explican a partir de sus condiciones actuales; los escenarios de pérdida de datos y concurrencia deben reproducirse con pruebas al abordarlos. Las mejoras propuestas no son capacidades existentes.

El [flujo de desarrollo asistido por IA](FLUJO_DE_TRABAJO_IA.md), incorporado el 29 de octubre de 2026, agrega skills, hooks, controles y una plantilla para vincular cambios con aceptación y evidencia. [HU-IMP-03](historias/HU-IMP-03.md) ejemplifica esa trazabilidad. Incorporar estas herramientas no cierra las tareas funcionales, la evaluación experimental ni el pipeline de CI pendientes.

## Dirección de la evolución

Conservar inicialmente la aplicación Java como monolito y el servicio Python con su responsabilidad de generar vectores. La evolución busca:

- Casos de uso que devuelvan resultados explícitos y comprobables, incluidos los fallos parciales.
- Documentos y representaciones con identidad, revisión y estado conocidos.
- Un único recorrido de segmentación probado y una separación clara entre interpretar una pregunta, consultar datos y presentar la respuesta.
- Contratos de aplicación que permitan probar el comportamiento sin PDFBox, HTTP o persistencia reales cuando corresponda, junto con pruebas de integración para esos límites.
- Evaluación repetible del RAG antes de escoger nuevas técnicas de recuperación o atribuirles mejoras.

No se propone distribuir la coordinación en nuevos microservicios ni agregar una cola como requisito inicial. Si las mediciones justifican procesamiento asíncrono, se diseñarán primero sus estados, límites de concurrencia y recuperación.

## Prioridades y orden

- **P1:** integridad de documentos, resultados veraces, corrección de consultas y evidencia de funcionamiento.
- **P2:** evolución de responsabilidades, experiencia de uso, integración, observabilidad y reproducibilidad.
- **P3:** experimentos comparativos y capacidades condicionadas por el uso futuro.

Comenzar por IMP-01 e IMP-02, y por las regresiones de IMP-03. Preparar IMP-04 en paralelo con ese trabajo para disponer de un punto de comparación. IMP-05 depende de acordar la identidad y las revisiones del documento. IMP-06 se puede realizar por partes al modificar cada flujo. IMP-13 requiere la base de evaluación; IMP-14 depende de que se solicite acceso externo.

Cada tarea tiene que terminar con comportamiento comprobado y documentación actualizada. No marcarla como resuelta solamente por agregar clases, alcanzar cobertura o construir una imagen.

## Aplicación del libro al trabajo pendiente

| Tareas | Principio o patrón pertinente | Decisión para la implementación |
| --- | --- | --- |
| IMP-01, IMP-02, IMP-05 e IMP-08 | Responsabilidades explícitas y distinción entre estado y estrategia; caps. 9 y 10. | Definir primero resultados y transiciones de ingesta. Un modelo de estados sencillo puede ser suficiente; State no aporta por sí solo consistencia entre bases. |
| IMP-03 e IMP-06 | Encapsular variación, responsabilidad única y composición; caps. 1, 9 y 13. | Separar interpretación tipada, ejecución y presentación. Evaluar Strategy cuando haya comportamientos intercambiables; mantener los casos sin coincidencias y corregir por separado los defectos de filtros. |
| IMP-06 e IMP-13 | Composición y extensión localizada; caps. 1 y 3. | Extraer un único recorrido de segmentación. Incorporar un contrato intercambiable si las alternativas de segmentación que se evaluarán realmente lo necesitan. |
| IMP-06, IMP-09 e IMP-10 | Inversión de dependencias y adaptación de interfaces; caps. 4 y 7. | Mantener proveedores detrás de los puertos existentes y verificar sus contratos. Evaluar un límite relacional propio al ampliar los casos de uso de perfiles. |
| IMP-03 e IMP-05 | Centralizar creación y alias sin confundir las fábricas simples con Factory Method o Abstract Factory; cap. 4. | Reutilizar definiciones de categorías, guardias y estilos donde corresponda, conservando pruebas de ambigüedad y correspondencia con la fuente. |
| IMP-07 e IMP-11 | Composición de responsabilidades adicionales; cap. 3. | Evaluar medición reutilizable sobre los contratos existentes. Un Decorator es una alternativa, no un requisito; los reintentos de escrituras necesitan un análisis adicional de idempotencia. |
| Todas | Simplicidad y patrones justificados por el problema; cap. 13. | Implementar por cambios comprobables, sin una reescritura general ni una clase/interfaz adicional por obligación. |

Para dar por cerrado un cambio de diseño, comprobar que la variación relevante puede implementarse sin propagar detalles del proveedor o duplicar reglas, y que se mantienen los resultados válidos, la trazabilidad y los errores observables. La corrección y la calidad del sistema se demuestran con las pruebas y evaluaciones de cada tarea, no con el nombre del patrón utilizado.

## Aplicación de la bibliografía de RAG

| Tareas | Fuente | Criterio incorporado |
| --- | --- | --- |
| IMP-01, IMP-02 e IMP-06 | Kimothi, caps. 2 y 6. | Separar etapas de indexación y generación con contratos y resultados claros; no asumir que el libro resuelve la publicación consistente entre las dos bases. |
| IMP-03 e IMP-04 | Kimothi, caps. 5 y 6. | Evaluar selección del recorrido y filtros con preguntas y conjuntos esperados; distinguir calidad de contexto, respaldo de afirmaciones y pertinencia de la respuesta. |
| IMP-04 e IMP-13 | Bruch, Gai e Ingber; apéndice de Anthropic. | Comparar técnicas con corpus y preguntas controlados, cortes declarados y relevancias conocidas; no importar parámetros o porcentajes de otras evaluaciones. |
| IMP-06 e IMP-13 | Kimothi, caps. 3 y 6. | Separar el algoritmo de segmentación y permitir la variación que se quiera evaluar; los valores iniciales no son óptimos demostrados. |
| IMP-07, IMP-11 e IMP-12 | Kimothi, caps. 7 y 9. | Conservar configuración y mediciones por etapa; relacionar cambios de calidad y tiempos con versiones de datos, modelos y entorno. |
| IMP-13 | Bruch, Gai e Ingber. | Comparar recuperación vectorial, léxica y fusión, con normalización y parámetros explícitos. El modelo MiniLM compartido es una referencia experimental, no prueba de generalización. |
| IMP-13 | Anthropic. | Evaluar contextualización y reordenamiento como cambios distintos; conservar el pasaje original como evidencia y medir el costo de enriquecimiento y consulta. |

Las referencias completas, las páginas verificadas y el protocolo propuesto están en [Bibliografía aplicada](BIBLIOGRAFIA_APLICADA.md). Los ejemplos de frameworks y plataformas no obligan a incorporar nuevas dependencias o reemplazar el backend Java.

## IMP-01 — P1: recarga segura y concurrencia

**Observado.** `ServicioIngesta.ingerirPdf` llama a `eliminarPorIdDocumento` antes de completar extracción, vectorización y guardado por lotes. Una excepción en un lote posterior deja eliminado el contenido anterior y puede conservar solamente parte del nuevo. Un PDF sin texto también alcanza la eliminación. Los UUID estables evitan ciertos duplicados, pero no coordinan dos recargas simultáneas de la misma identidad.

**Implementación pendiente.** Separar preparación y publicación de una revisión documental. Preparar y validar el contenido antes de sustituir la representación consultable; definir una versión activa y un mecanismo de publicación o compensación. Resolver la exclusión o serialización de operaciones del mismo documento y la limpieza de revisiones incompletas. La solución debe abarcar Qdrant y PostgreSQL sin suponer una transacción distribuida que hoy no existe.

**Componentes.** `ServicioIngesta`, `AlmacenDocumental`, `ClienteQdrant`, modelos de fragmentos y persistencia de identidad/revisión. Coordinar con IMP-02 e IMP-12.

**Criterios de aceptación.** Un error de PDFBox, vectorización o escritura no deja la última revisión válida inutilizable. Un PDF vacío no borra silenciosamente lo anterior. Repetir una carga no duplica fragmentos ni mezcla revisiones. Dos cargas concurrentes del mismo documento producen un resultado definido, reproducible y consultable. Las pruebas inyectan fallos entre lotes y durante la publicación.

## IMP-02 — P1: estados de ingesta y recuperación

**Observado.** `ServicioExtraccionMetadatos.extraerYGuardarMetadatosLuchador` devuelve `void`, registra excepciones y no las comunica al caso de uso. También puede omitir el guardado por criterio de perfil. El controlador construye una respuesta de éxito si el resto de la ingesta terminó, y React la presenta como carga completada.

**Implementación pendiente.** Introducir un resultado de ingesta tipado que distinga las representaciones actualizadas, advertencias, revisión y causa de fallo. Definir estados como preparado, completo, parcial y fallido según el diseño finalmente elegido, junto con una forma de consultar el estado. Permitir recuperar solamente la etapa que falta cuando sea posible y sin volver a destruir una representación válida.

**Componentes.** Servicios de ingesta y extracción, `ControladorRag`, DTO de carga, `frontend/src/tipos/index.ts`, `frontend/src/servicios/api.ts` y `CargaPdf`. Si la recuperación posterior necesita el PDF o texto original, definir su conservación: actualmente el temporal se elimina al finalizar la petición.

**Criterios de aceptación.** Un fallo de extracción y un perfil rechazado no aparecen como éxito completo. API e interfaz distinguen los estados. El resultado permite identificar qué se guardó y qué falta. La recuperación no duplica datos ni exige que siga existiendo el temporal. Cubrir fallos de Ollama, rechazo del perfil y fallo de PostgreSQL.

## IMP-03 — P1: corrección de la interpretación estructurada

**Observado.** `ServicioConsultasEstructuradas` reúne reconocimiento de nombres, filtros, comparaciones, ejecución y generación de texto. Hay casos concretos por revisar:

- Para «nacidos antes de 1990» utiliza `< 1990-12-31`, por lo que admite nacimientos de ese mismo año. Para «después de 1990» usa `> 1990-01-01`, con un problema análogo. La prueba actual simula precisamente esas fechas; no demuestra que los límites respondan al significado de la pregunta.
- Para «más de 15 victorias y menos de 3 derrotas» extrae el primer número y construye una sola comparación, reutilizada en ambos campos. No mantiene el operador y valor propios de cada condición.
- `buscarLuchadorMencionado` admite un token del nombre y elige una coincidencia. La respuesta individual se resuelve antes de los filtros generales; falta una política explícita para varias personas, apellidos compartidos y preguntas que combinan nombre con otros criterios.
- Algunas consultas cargan todos los perfiles y combinan resultados en memoria. La cobertura actual no prueba que las consultas JPA produzcan los conjuntos esperados en PostgreSQL.

**Implementación pendiente.** Empezar con regresiones para los casos anteriores. Separar interpretación, un plan de consulta tipado y ejecución. Representar cada condición con campo, operador y valor; preservar su combinación. Resolver entidades de forma explícita y mantener el estado «no interpretada» separado de «interpretada sin resultados». Llevar al repositorio los filtros que convenga ejecutar en la base.

**Componentes.** `ServicioConsultasEstructuradas`, `ServicioClasificacionConsultas`, `ResultadoConsultaEstructurada`, fábricas, `RepositorioLuchadores` y `OrquestadorConsultas`.

**Criterios de aceptación.** Con la interpretación propuesta por año completo, «antes de 1990» excluye todo 1990, «después de 1990» comienza en 1991 y «en 1990» incluye sus extremos. Distinguir esa regla de preguntas con fechas explícitas. Probar condiciones numéricas diferentes en la misma pregunta, varios nombres y ausencia de coincidencias. Verificar resultados contra datos conocidos, no solamente los argumentos usados para configurar mocks. Una consulta combinada no recupera otros documentos cuando el subconjunto válido está vacío.

## IMP-04 — P1: evaluación reproducible y respaldo de las respuestas

**Observado.** Las pruebas automatizadas comprueban numerosas decisiones con dependencias sustituidas. No hay un conjunto etiquetado que mida el funcionamiento completo del clasificador, filtros, recuperación y generación. `ValidadorRespuestaDocumental` verifica identificadores, pero no que el pasaje implique la afirmación.

**Implementación pendiente.** Preparar un conjunto de preguntas sobre una revisión identificable del corpus. Incluir preguntas documentales, estructuradas, combinadas, ambiguas, sin respuesta y con instrucciones dentro del contenido. Registrar respuestas esperadas, filtros o conjuntos válidos y pasajes pertinentes. Separar una batería determinista de regresiones de las evaluaciones que utilizan realmente los modelos.

**Componentes.** Un conjunto de evaluación y un ejecutor por agregar, los tres caminos del orquestador, trazabilidad de citas y documentación de resultados.

**Criterios de aceptación.** Poder repetir una corrida y conservar corpus/revisión, preguntas, modelos, parámetros, fragmentos, estrategia, respuesta y tiempos. Evaluar por separado clasificación, exactitud estructurada, recuperación de evidencia, respaldo de afirmaciones y abstención. Definir criterios de evaluación antes de comparar alternativas; no inventar umbrales de calidad ni presentar similitud como veracidad. Las conclusiones académicas deben poder rastrearse a corridas y observaciones concretas. Las pruebas con servicios simulados no sustituyen esa evidencia.

**Bibliografía aplicada.** BIB-RAG-01, cap. 5: separar pertinencia del contexto, respaldo de afirmaciones y pertinencia de respuesta; declarar las relevancias y cortes para métricas de recuperación. Si se usa un juez LLM, conservar su configuración y contrastar una muestra con revisión humana; la autoevaluación del generador no es evidencia independiente. BIB-RAG-02 y BIB-RAG-03 orientan comparaciones con variables controladas, no métricas ya obtenidas en MMA. Reservar conjuntos distintos para ajuste y evaluación, y conservar también las respuestas sin evidencia o sin coincidencias.

## IMP-05 — P2: actualización de metadatos y procedencia

**Observado.** `Luchador.completarMetadatosCon` conserva los campos existentes y completa solamente los ausentes; el nombre explícito puede confirmarse aparte. Eso protege valores anteriores ante una extracción incompleta, pero también puede conservar un récord, ranking o título anterior cuando llega un documento actualizado. El perfil no registra evidencia por campo ni una política de resolución de discrepancias.

**Implementación pendiente.** Distinguir completar información, actualizar una revisión y corregir datos. Definir qué campos son históricos o variables, cómo se representa su fecha de referencia y qué fuente respalda cada cambio. Conservar valores nulos como desconocidos y evitar que un dato sin respaldo sobrescriba uno conocido. Coordinar la política con las revisiones de IMP-01.

**Componentes.** `Luchador`, `ServicioExtraccionMetadatos`, `NormalizadorMetadatosLuchador`, `CriterioPerfilLuchador`, repositorio y esquema relacional.

**Criterios de aceptación.** Probar una fuente incompleta, otra más reciente con cambios explícitos y dos fuentes contradictorias. El resultado distingue conservación, actualización y conflicto según una política documentada. Cada dato modificado conserva su procedencia. Los perfiles existentes siguen siendo interpretables tras la migración.

## IMP-06 — P2: responsabilidades y límites de los casos de uso

**Observado.** `ServicioIngesta` combina PDFBox, segmentación, lotes, persistencia vectorial y extracción. Su método `fragmentar`, probado directamente, no es el bucle usado para crear los fragmentos con procedencia en la ingesta. La consulta estructurada y su presentación están en una misma clase. El controlador expone directamente operaciones del repositorio y el dominio incorpora JPA/Jackson.

**Implementación pendiente.** Extraer primero un único componente de segmentación utilizado por la ingesta y sus pruebas. Separar lectura documental, coordinación de ingesta y resultado. En consultas, separar interpretación, ejecución y presentación conforme a IMP-03. Introducir casos de uso de perfiles entre controlador y persistencia al ampliar ese recorrido. Evaluar un puerto relacional y separación entidad/dominio cuando resuelvan una necesidad concreta de pruebas o evolución, no como requisito de pureza arquitectónica.

**Componentes.** `ServicioIngesta`, modelos de fragmentos, `ServicioConsultasEstructuradas`, `ControladorRag`, `RepositorioLuchadores` y dominio. Los nuevos componentes y nombres se definirán al implementar: todavía no existen.

**Criterio de diseño.** Aplicar los capítulos 1 y 9 a las responsabilidades y variaciones observadas, los capítulos 4 y 7 a los límites con proveedores y el capítulo 13 a su costo. La dirección propuesta es composición de colaboradores, un único segmentador y separación entre interpretación, ejecución y presentación. Strategy, State o un puerto relacional se incorporan donde resuelvan una necesidad concreta; no se exige reemplazar el `switch`, separar cada entidad o crear una interfaz por clase de manera automática. El detalle y las páginas están en [Criterios de diseño](CRITERIOS_DE_DISENO.md).

**Criterios de aceptación.** Una sola implementación determina texto y posiciones de los fragmentos. Se pueden probar por separado las decisiones del caso de uso y los detalles de los adaptadores. Los contratos públicos permanecen compatibles salvo un cambio solicitado. Cada extracción de responsabilidad conserva las regresiones relevantes, sin exigir una reescritura total del monolito.

## IMP-07 — P2: contexto, recursos y tiempos de las operaciones

**Observado.** La extracción de metadatos construye una instrucción con el documento completo. El contexto documental se limita por cantidad de fragmentos, sin un presupuesto explícito para el conjunto de la instrucción. El servicio Python acepta una lista de textos sin topes propios. Existen tiempos de conexión, lectura y escritura HTTP, pero la cadena completa puede incluir varias llamadas y no tiene un presupuesto total propio.

**Implementación pendiente.** Definir límites configurables de entrada, páginas/texto procesado, lotes y contexto. Elegir cómo extraer metadatos de textos extensos sin truncar silenciosamente la evidencia. Definir tiempos máximos por etapa y operación, concurrencia compatible con el modelo local y respuesta ante saturación. Antes de agregar reintentos, identificar cuáles operaciones son idempotentes. Evaluar procesamiento asíncrono solamente si los tiempos y el uso lo justifican, con estados persistentes y recuperación.

**Componentes.** Propiedades, ingesta, extracción, consulta documental, `ClienteHttp`, servicio Python, Nginx y frontend.

**Criterios de aceptación.** Entradas que exceden límites reciben un resultado claro antes de producir pérdidas de datos. Un servicio lento o caído tiene un tiempo de fallo definido y no dispara reintentos de escrituras sin control. La extracción de un documento extenso informa la cobertura conseguida. Medir recursos y tiempos antes de sostener mejoras de rendimiento.

## IMP-08 — P2: entradas y gestión de documentos en la interfaz

**Observado.** `/subir-pdf` y `/ingerir-pdf` aplican validaciones distintas. La segunda ruta recibe una ruta del servidor. Nginx tiene su límite de carga, sin una configuración multipart explícita equivalente en `application.yml`. La interfaz ofrece carga y consulta; no permite gestionar revisiones o estados de documentos. La función de consulta admite una señal de aborto, pero el componente no la usa, y `solicitarApi` transforma cualquier excepción de `fetch` en un error de red.

**Implementación pendiente.** Unificar las reglas de identidad y documento en un límite reutilizable, alinear los tamaños admitidos y definir si la ingesta por ruta seguirá siendo una función local restringida. Incorporar una vista de documentos, estado y revisión cuando existan IMP-01 e IMP-02. Diseñar reingesta y eliminación coherentes sobre las dos representaciones. Conectar cancelación de espera en React, distinguir aborto de fallo de red y evitar respuestas obsoletas tras cambiar de operación.

**Componentes.** `ControladorRag`, parámetros/DTO, configuración multipart, Nginx, `Aplicacion.tsx`, `CargaPdf`, `InterfazConsulta`, tipos y cliente HTTP. La vista de gestión y las operaciones de ciclo de vida son nuevas funcionalidades propuestas; las rutas REST actuales de perfiles no equivalen a ese catálogo documental.

**Criterios de aceptación.** Una misma identidad inválida se rechaza por ambos puntos de entrada. Los límites de carga son coherentes y se explican al usuario. Una carga parcial se reconoce y se puede recuperar. Cancelar la espera no se muestra como desconexión y no se anuncia que el backend dejó de trabajar si no existe cancelación real del servidor. Eliminar o reemplazar un documento tiene un resultado explícito para ambas bases.

## IMP-09 — P2: contrato y disponibilidad de vectores

**Observado.** Python declara `textos: list[str]` sin límites específicos. Java compara la cantidad de vectores con la de fragmentos, pero no valida de forma completa dimensión y valores recibidos en el límite del adaptador. Algunos mensajes de registro acceden a posiciones fijas del primer vector. La comprobación de estado del contenedor consulta `/docs` y no entrega información explícita sobre modelo y dimensión.

**Implementación pendiente.** Validar textos vacíos, longitud y cantidad; comprobar cantidad, dimensión y valores numéricos de los vectores recibidos; devolver errores del contrato en forma controlada. Diseñar una consulta de estado/modelo que sirva para comprobar compatibilidad con la colección. Agregar pruebas Python del contrato sin descargar y cargar el modelo real en cada prueba.

**Componentes.** `servicio.py`, requisitos y construcción Python si fuera necesario, `ClienteVectoresSemanticos`, DTO de vectores, propiedades y comprobaciones de estado en Compose.

**Criterios de aceptación.** Entradas vacías, lotes excesivos, respuesta incompleta, dimensiones inesperadas y vectores inválidos producen resultados definidos. Los registros no generan errores al inspeccionar respuestas defectuosas. La configuración de modelo y colección se puede contrastar antes de publicar nuevos fragmentos.

## IMP-10 — P2: integración y automatización de las verificaciones

**Observado.** Hay pruebas Java y un umbral de cobertura exigente, pero no una suite que compruebe PostgreSQL y Qdrant reales, ni pruebas propias de Python o de extremo a extremo en React. No hay una configuración de CI versionada. `test-rag.ps1` captura errores y continúa, y no verifica una ingesta completa sobre datos conocidos.

**Implementación pendiente.** Mantener pruebas unitarias rápidas y agregar pruebas de integración aisladas de los adaptadores y del recorrido ingesta-consulta. Comprobar JPQL, serialización, compatibilidad de vectores, sustitución de documentos y fallos parciales. Crear automatización para Java, tipos/lint/build del frontend y las pruebas Python que se incorporen. Hacer que la comprobación básica acumule fallos y devuelva un código adecuado; no depender solamente de colores o mensajes.

**Componentes.** `backend/Java/src/test/`, nuevas pruebas Python y de interfaz, `test-rag.ps1`, manifiestos y una configuración de CI por agregar.

**Criterios de aceptación.** Las verificaciones fallan de manera inequívoca ante un contrato roto. Los datos de prueba están aislados de los volúmenes de trabajo y se pueden recrear. Una prueba con corpus mínimo comprueba identidad, perfil estructurado, fragmentos y fuentes de la respuesta. Los informes distinguen pruebas simuladas, integración y evaluaciones con modelos reales. No bajar el 90 % de JaCoCo para resolver cambios.

## IMP-11 — P2: trazabilidad y medición por etapa

**Observado.** La ejecución imprime preguntas, clasificaciones, fragmentos y respuestas principalmente con `System.out` y `System.err`. No hay un resultado de ejecución persistido o exportable que reúna tiempos, revisiones y decisiones del flujo. El estado de Spring y los contenedores no comprueba por sí solo la corrección de un recorrido completo del RAG.

**Implementación pendiente.** Adoptar registros con identificador de operación y niveles; medir extracción, segmentación, vectores, escritura, clasificación, recuperación y generación. Registrar modelos/configuración y revisión documental junto a la decisión de estrategia y resultados. Separar diagnóstico detallado de la salida normal, y habilitar exportación útil para IMP-04. Añadir comprobaciones de dependencias acordes a su responsabilidad sin convertir cada consulta de estado en una generación costosa.

**Componentes.** Servicios de aplicación, `ClienteHttp`, adaptación de errores, configuración de registros y ejecutor de evaluación.

**Criterios de aceptación.** Un fallo se puede rastrear desde la petición hasta la dependencia y etapa correspondientes. Los tiempos corresponden a una corrida identificable y se pueden comparar con su configuración. No se confunde disponibilidad con calidad de respuesta ni una impresión a consola con un experimento conservado.

## IMP-12 — P2: migraciones y versiones reproducibles

**Observado.** PostgreSQL se configura con `ddl-auto=update` sin migraciones versionadas. Qdrant y Ollama utilizan imágenes `latest`. Los fragmentos identifican su procedencia textual, pero su payload no registra modelo vectorial, revisión del documento ni configuración de segmentación. La compatibilidad de dimensión/distancia no distingue modelos semánticos diferentes de igual dimensión.

**Implementación pendiente.** Introducir migraciones de esquema y una base para los datos ya existentes. Identificar revisiones y versiones de procesamiento y definir cómo se consultan datos anteriores. Registrar modelo, dimensión y segmentación asociados a una colección o revisión. Fijar versiones de ejecución para entregas y evaluaciones, y documentar un recorrido de actualización, copia y restauración que preserve los datos.

**Componentes.** Persistencia de perfiles y revisiones, `ClienteQdrant`, propiedades, Compose, construcción y documentación operativa. Coordinar con IMP-01 e IMP-05 antes de cambiar claves y payloads.

**Criterios de aceptación.** Un entorno vacío y otro con datos previos pueden actualizarse con resultado conocido. Un cambio de modelo incompatible se detecta sin borrar información automáticamente. Una evaluación identifica las versiones usadas. Probar la restauración: la existencia de una copia de archivos o de un comando documentado no demuestra su recuperación.

## IMP-13 — P3: mejoras de recuperación y generación medidas

**Observado.** Hay segmentación por caracteres y página, recuperación vectorial, BM25 y fusión híbrida RRF. La generación verifica referencias por identificador. Quedan pendientes la evaluación del corpus, el reordenamiento con otro modelo y la verificación semántica de afirmaciones.

**Especificación de BM25 y recuperación híbrida.** [HU-IMP-13](especificaciones/HU-IMP-13-BM25-RECUPERACION-HIBRIDA.md) documenta las historias, los contratos implementados y cómo evaluar las modalidades. La búsqueda vectorial sigue siendo la opción predeterminada mientras se prepara la comparación sobre el corpus de MMA.

**Borrador de planificación de búsquedas.** [HU-RAG-01](especificaciones/HU-RAG-01-PLANIFICACION-DE-BUSQUEDAS.md) propone un prototipo para preparar búsquedas por perfil y tema y ejecutarlas con los recuperadores existentes. Está pendiente de revisión; la selección final del contexto y la adopción dependen de una evaluación. No describe una funcionalidad implementada.

**Implementación pendiente.** Con la base de IMP-04, comparar variantes de segmentación, tamaño y solapamiento; recuperación léxica/vectorial, reordenamiento, diversidad de documentos y construcción del contexto cuando respondan a fallos observados. Evaluar cambios de prompts o una comprobación adicional del respaldo de afirmaciones. Incorporar una alternativa solamente si aporta valor comprobable respecto de calidad, tiempo y recursos. Mantener separadas la mezcla PostgreSQL/Qdrant y la recuperación híbrida léxica/vectorial.

**Componentes.** Segmentación extraída en IMP-06, recuperación y modelos internos, adaptadores nuevos si resultan necesarios, generación y evaluación.

**Criterios de aceptación.** Cada comparación conserva la configuración, corpus y preguntas usados, sus resultados y costos observados. La alternativa conserva la trazabilidad y los filtros estructurados. No llamar «mejora» a una variación sin evidencia ni afirmar que agregar un segundo modelo garantiza respuestas correctas.

**Bibliografía aplicada y secuencia.** Comenzar por la base de IMP-04. Con BIB-RAG-01, evaluar segmentación y representación según contenido y consultas. Con BIB-RAG-02, comparar cada vía sola y las fusiones, declarando normalización, parámetros, candidatos y separación de datos de ajuste; el umbral coseno actual no se hereda como umbral de fusión. Con BIB-RAG-03, evaluar contextualización y reordenamiento por separado, guardar el enriquecimiento aparte del original y comprobar que las citas sigan apuntando a evidencia documental. Distinguir candidatos iniciales de fragmentos finales; no cambiar el límite público de `k` para imitar un experimento externo sin diseñar ese cambio. Los resultados publicados en otras colecciones se conservan como antecedentes, no como conclusiones del trabajo.

## IMP-14 — P3 condicional: acceso fuera del entorno local

**Observado.** La API no implementa autenticación/autorización y acepta una ruta del servidor en `/ingerir-pdf`. La configuración actual publica los puertos de los servicios para el entorno de desarrollo.

**Implementación pendiente si se solicita publicación o uso compartido.** Definir quién puede consultar, cargar, reemplazar o eliminar documentos; restringir o deshabilitar la ingesta por ruta según el entorno; revisar qué servicios se publican y cómo se configura el acceso. No asumir múltiples usuarios o aislamiento entre corpus sin diseñarlos.

**Componentes.** Límite HTTP, despliegue, configuración de acceso y operaciones de ciclo de vida.

**Criterios de aceptación.** Las operaciones están limitadas a los actores y documentos definidos por ese uso. La ingesta no puede seleccionar archivos fuera del ámbito habilitado. Las capacidades de una publicación se describen según las comprobaciones realizadas. Esta tarea no bloquea por sí sola el desarrollo local actual.

## Historias de usuario complementarias

- [HU-LLM-01 · Elegir entre Ollama y OpenAI](historias/HU-LLM-01.md). Implementada para clasificación, generación con citas y extracción de metadatos. Pendiente la validación con la API real. Incluye la [configuración local de OpenAI](historias/HU-LLM-01.md#configuración-local-de-openai).

## Mantenimiento del plan

Al implementar una tarea, registrar su estado, el cambio concreto y la verificación realizada. Actualizar también la arquitectura si cambia un flujo, sus responsabilidades o sus límites. Una tarea puede dividirse cuando tenga entregas independientes; conservar el vínculo con su problema y criterio de aceptación. Los nombres de componentes futuros son propuestas, no archivos que ya deban existir.
