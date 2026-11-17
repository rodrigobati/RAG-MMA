# HU-IMP-13: recuperación híbrida con BM25 y vectores

**Estado al 3 de noviembre de 2026.** Implementación disponible con tres modos. La comparación de calidad sobre el corpus de MMA y la decisión de adopción quedan pendientes.

Fecha: 2 de noviembre de 2026. Proyecto: RAG-MMA. Base de código revisada: `ae59f5a`, junto con la documentación local del árbol de trabajo.

El diagnóstico y las historias conservan el diseño previo a la implementación. La [sección de cierre](#8-condiciones-de-cierre) registra las comprobaciones y los pendientes. El alcance abarca BM25 y la recuperación híbrida.

## 1. Historia de usuario principal

**Como** persona que consulta perfiles técnicos y competitivos de luchadores de MMA, **quiero** recuperar pasajes combinando coincidencias léxicas relevantes y similitud semántica, **para** disponer de evidencia pertinente tanto cuando pregunto por términos concretos como cuando expreso una idea con otras palabras.

### Problema e hipótesis

El recorrido documental actual consulta únicamente vectores. Se propone evaluar si BM25 aporta candidatos pertinentes para nombres, siglas y términos técnicos que complementen los recuperados semánticamente. La rama vectorial conserva su papel para paráfrasis y relaciones conceptuales.

Ejemplos de necesidades que deben representarse en las pruebas: localizar una mención a una técnica concreta; relacionar «evitar que lo lleven al suelo» con un pasaje sobre defensa de derribos; analizar una técnica dentro del subconjunto de luchadores seleccionado por un filtro.

Estos ejemplos son hipótesis y futuros casos de evaluación. No demuestran que la implementación actual falle en esas preguntas ni que la combinación mejore siempre el resultado. La coincidencia de nombres solo puede aportar señal léxica si esos términos están en el campo indexado; el nombre del luchador no aparece necesariamente en todos sus fragmentos.

### Resultado esperado

Disponer de modos vectorial, léxico BM25 e híbrido comparables sobre el mismo corpus; mantener identidad, filtros y citas; registrar qué se ejecutó y con qué puntuaciones; y decidir con evidencia si corresponde adoptar el modo híbrido como predeterminado.

### Fuera del primer alcance

- OCR, rediseño completo del dominio y modificación de todos los filtros SQL.
- Otro modelo vectorial, nuevos tamaños de fragmentación o reescritura de los prompts como cambios simultáneos al experimento principal.
- Reordenamiento con un segundo modelo, expansión generativa de preguntas y enriquecimiento de pasajes con texto de un LLM.
- Un servicio adicional de recuperación, una plataforma RAG nueva o una interfaz de administración de índices.
- Garantías generales de ausencia de alucinaciones o de superioridad de BM25, RRF o cualquier combinación.

## 2. Diagnóstico del sistema actual

Los hallazgos siguientes provienen de lectura de código, configuración y pruebas existentes. No se iniciaron servicios ni se ejecutaron pruebas funcionales o experimentos para elaborar esta especificación.

| Área y evidencia | Estado observado | Consecuencia para la mejora |
| --- | --- | --- |
| [ServicioIngesta](../../backend/Java/src/main/java/com/rag/aplicacion/ServicioIngesta.java) y [ParametrosIngesta](../../backend/Java/src/main/java/com/rag/aplicacion/modelo/ParametrosIngesta.java) | Extracción por página con PDFBox; fragmentación inicialmente de 600 caracteres, solapamiento de 50 y lotes de ocho. El texto del payload se conserva después de `trim`. | Usar exactamente los mismos fragmentos para ambas ramas. Mantener esta configuración durante la comparación principal. |
| [ClienteQdrant](../../backend/Java/src/main/java/com/rag/infraestructura/ClienteQdrant.java) | Guarda texto y procedencia con un vector denso por punto; usa UUID determinista de documento, página e índice. | El campo `text` permite estudiar un índice léxico sin crear otra copia lógica de los pasajes. No equivale a tener BM25 ya habilitado. |
| Inicialización en `ClienteQdrant` | Crea o comprueba dimensión y distancia; no configura ni valida un índice BM25. | Ampliar preparación y comprobación de capacidades. Un conflicto de creación de colección no basta para considerar preparado el índice léxico. |
| [AlmacenDocumental](../../backend/Java/src/main/java/com/rag/aplicacion/puerto/AlmacenDocumental.java) | La lectura recibe solo vector, cantidad e IDs; no recibe la pregunta textual ni expresa modalidad. | Evolucionar el contrato interno para hacer posible la búsqueda léxica sin filtrar JSON del proveedor a los casos de uso. |
| Búsqueda en `ClienteQdrant` | Usa `/points/search`, corte `k`, payload y umbral vectorial 0.2 inicialmente. | Una búsqueda BM25 necesita su contrato de consulta correspondiente. Su puntaje y el de fusión no comparten la escala del coseno. |
| [ServicioConsultaDocumental](../../backend/Java/src/main/java/com/rag/aplicacion/ServicioConsultaDocumental.java) | Vectoriza, recupera, forma contexto y citas, genera y aplica validación de referencias. | Separar la selección de fragmentos de la construcción de evidencia y generación para poder comparar recuperadores. |
| [OrquestadorConsultas](../../backend/Java/src/main/java/com/rag/aplicacion/OrquestadorConsultas.java) y [ResultadoConsultaEstructurada](../../backend/Java/src/main/java/com/rag/aplicacion/modelo/ResultadoConsultaEstructurada.java) | Distingue filtro no interpretado, filtro interpretado vacío y subconjunto con coincidencias. | Conservar las tres situaciones y aplicar el mismo subconjunto a ambas ramas antes de sus cortes. |
| [ServicioConsultasEstructuradas](../../backend/Java/src/main/java/com/rag/aplicacion/ServicioConsultasEstructuradas.java) y [RepositorioLuchadores](../../backend/Java/src/main/java/com/rag/repositorio/RepositorioLuchadores.java) | Resuelven filtros y consultas de perfiles. Hay defectos temporales y de comparación documentados en IMP-03. | BM25 no sustituye esos filtros ni corrige sus defectos. Evaluar recuperación y resolución estructurada separadamente. |
| [Servicio Python](../../backend/rag/servicios/servicio-vectores/servicio.py) | Genera vectores normalizados con Sentence Transformers; la dimensión configurada inicialmente es 384. | Mantenerlo para la rama densa. El modo léxico propuesto no requiere pedirle vectores ni agregarle un modelo BM25. |
| [Cita](../../backend/Java/src/main/java/com/rag/dto/Cita.java), [FragmentoRecuperado](../../backend/Java/src/main/java/com/rag/aplicacion/modelo/FragmentoRecuperado.java) y [tipos TypeScript](../../frontend/src/tipos/index.ts) | Hay una sola `puntuacion` numérica, sin tipo ni detalle de origen. | Definir qué significa cada puntaje y conservar los originales para diagnóstico, sin inventar valores para una rama ausente. |
| [ListaCitas](../../frontend/src/componentes/ListaCitas.tsx) y [PanelRespuesta](../../frontend/src/componentes/PanelRespuesta.tsx) | La lista multiplica el puntaje por cien y lo limita visualmente; el panel enlaza referencias a las fuentes. | Mantener navegación y procedencia; cambiar la representación de puntajes antes de exponer BM25 o RRF. |
| [ValidadorRespuestaDocumental](../../backend/Java/src/main/java/com/rag/aplicacion/ValidadorRespuestaDocumental.java) | Comprueba existencia de referencias por línea; no determina respaldo semántico. | Conservar sus alternativas y evaluar calidad de evidencia aparte del ranking. |
| [PropiedadesRag](../../backend/Java/src/main/java/com/rag/configuracion/PropiedadesRag.java), [application.yml](../../backend/Java/src/main/resources/application.yml) y [Compose](../../docker-compose.yml) | Existen propiedades de colección, dimensión, distancia y umbral. Qdrant usa `latest`. | Agregar configuración tipada y fijar una versión/referencia comprobada para la implementación y evaluación. |
| [Pruebas Java](../../backend/Java/src/test/java/com/rag/) y [comprobación del conjunto](../../test-rag.ps1) | Hay pruebas con proveedores simulados; el script no carga corpus y puede continuar tras errores. No hay evaluación reproducible de recuperación implementada. | Incorporar pruebas reales del contrato BM25 y un conjunto etiquetado; no usar compilación, mocks o colores de consola como evidencia experimental. |

### Riesgos que ya existen

La ingesta elimina fragmentos anteriores antes de completar la nueva carga y la extracción puede omitir o fallar al guardar metadatos. Una ausencia de perfil relacional no convierte automáticamente en inválidos los pasajes. Los offsets se calculan sobre el texto extraído por página antes del `trim` del fragmento. Estas condiciones deben conservarse visibles en el diagnóstico; añadir BM25 no las resuelve.

## 3. Decisiones técnicas propuestas

Las decisiones de esta sección son una propuesta para implementar y revisar, no una descripción de capacidades presentes.

### DT-01. BM25 en Qdrant sobre el texto existente

Se propone indexar `payload.text` con BM25 nativo y mantener los vectores actuales. Qdrant documenta puntuación BM25 sobre un índice de texto con `scoring` habilitado y consultas de texto; un filtro booleano de palabras no equivale a ese ranking. Referencias: [búsqueda de texto](https://qdrant.tech/documentation/search/text-search/full-text-search/), [creación de índice](https://api.qdrant.tech/api-reference/indexes/create-field-index) y [consulta de puntos](https://api.qdrant.tech/api-reference/search/query-points).

La implementación fija `v1.20.0` como imagen predeterminada. La prueba del binario oficial de esa versión comprobó el índice y las consultas HTTP en una instancia local aislada. [Notas de Qdrant 1.20.0](https://github.com/qdrant/qdrant/releases/tag/v1.20.0).

Si esa capacidad no resulta utilizable en la versión elegida, revisar DT-01 antes de continuar. BM25 mediante vectores dispersos u otro índice requiere especificar vectorización, estadísticos y ciclo de actualización propios; no introducirlo silenciosamente como sustitución. La propuesta inicial evita otro servicio y otra escritura de pasajes coordinada por la aplicación.

No hace falta regenerar embeddings por añadir un índice de texto sobre pasajes completos ya existentes. Verificar primero integridad del payload, compatibilidad y preparación del índice; la migración de una imagen o una colección sigue requiriendo su procedimiento y comprobaciones.

### DT-02. Coordinación y fusión explícitas en Java

Extraer de `ServicioConsultaDocumental` un servicio de recuperación que devuelva candidatos finales y metadatos de ejecución. Mantener la generación y validación de respuesta después de esa selección. Evolucionar la lectura de `AlmacenDocumental` para proporcionar pregunta textual y vector cuando correspondan, o para exponer ambas operaciones de forma explícita. Las estructuras internas deben expresar intención, no el JSON REST de Qdrant.

El servicio podrá seleccionar `VECTORIAL`, `LEXICA` o `HIBRIDA`. En la primera entrega, el modo se configura en el backend y por corrida de evaluación; no es necesario agregar un selector público ni otro endpoint. La ruta `/consultar` conserva `pregunta` y `k`.

El modo de recuperación documental es independiente de `TipoConsulta`: las preguntas `ESTRUCTURADA` conservan su vía relacional; las documentales y la parte documental de las combinadas usan el modo configurado. No crear un cuarto tipo de intención llamado BM25.

La fusión inicial se propone en Java para conservar los rankings, scores originales, reglas de ausencia y desempate bajo pruebas unitarias. Qdrant también ofrece fusión en su API, pero trasladarla al servidor sería otra decisión: sus convenciones y valores predeterminados no se consideran equivalentes sin comprobarlos. Referencia: [consultas híbridas y RRF](https://qdrant.tech/documentation/search/hybrid-queries/).

El siguiente recorrido propuesto representa solamente `HIBRIDA`, después de resolver un alcance no vacío. Los otros modos utilizan su única rama; `SIN_COINCIDENCIAS` termina antes de este recorrido.

```mermaid
flowchart LR
    Q["Pregunta y alcance documental"] --> P["Vector de pregunta: Python actual"]
    P --> D["Qdrant: candidatos densos con el alcance"]
    Q --> L["Qdrant: BM25 sobre text con el mismo alcance"]
    D --> F["Java: deduplicar y fusionar rankings"]
    L --> F
    F --> K["Seleccionar hasta kFinal pasajes útiles"]
    K --> C["Construir contexto y citas"]
    C --> G["Generar y validar referencias"]
```

### DT-03. Filtros explícitos y candidatos independientes del contexto

Representar el alcance documental sin ambigüedad: `SIN_RESTRICCION`, `SOLO_DOCUMENTOS` con IDs no vacíos y `SIN_COINCIDENCIAS`. El último caso termina sin consultar proveedores. Adaptar las listas del contrato actual a ese significado de forma explícita.

Las dos ramas reciben el mismo alcance y colección/revisión activa antes de ordenar y limitar candidatos. Filtrar únicamente después de recuperar candidatos globales puede perder resultados del subconjunto solicitado y no cumple esta especificación.

Separar `limiteVectorial`, `limiteLexico` y `kFinal`. Solo `kFinal` corresponde al `k` público, entre 1 y 15. La clasificación y los filtros estructurados no deben ampliarse ante un error o resultado vacío de una rama.

### DT-04. Análisis léxico en español sin alterar la fuente

Configurar de forma versionada tokenización, minúsculas, tratamiento de tildes, stemming y stopwords, usando el mismo análisis para texto y pregunta. Propuesta inicial de ensayo: tokenización por palabras, minúsculas, plegado de tildes y análisis español; conservar tokens cortos relevantes como «KO» y comprobar siglas como «UFC» y «BJJ».

La configuración concreta debe preservar los nombres y términos técnicos del conjunto de prueba. Comparar variantes si el stemming o las stopwords perjudican esas consultas; no prometer coincidencias por errores tipográficos o sinónimos que el análisis no implemente. Qdrant describe estas opciones y un ejemplo de español en su [documentación de procesamiento de texto](https://qdrant.tech/documentation/search/text-search/full-text-search/#text-processing).

El campo original y la procedencia permanecen intactos. Una consulta sin términos léxicos útiles produce una lista léxica vacía válida. No añadir nombres o contexto generado al pasaje citado como parte incidental de esta entrega.

### DT-05. Puntajes, umbrales y fusión

El umbral vectorial inicial 0.2 se conserva únicamente en esa rama durante la comparación principal. No aplicarlo a BM25 ni al score fusionado. Tampoco descartar un candidato exclusivamente léxico por no superar el umbral denso.

Para el primer fusionador local se propone RRF con posiciones desde 1:

```text
rrf(fragmento) = suma de 1 / (cRrf + posicionEnRama)
```

Una rama que no contiene el fragmento aporta cero a la suma; su puntuación original se conserva como ausente, no como una medición de cero. Deduplicar por identidad de punto dentro de la colección activa. Un pasaje presente en ambas ramas aparece una sola vez, con ambas procedencias. Para los mismos candidatos y parámetros, el desempate debe ser estable por ID de punto.

Ejemplo de prueba, sin ejecución real: con `cRrf=60`, si A ocupa posiciones 1 y 2, B solo la posición 2 vectorial y C solo la posición 1 léxica, los resultados deben ser A, C, B. Este ejemplo comprueba el algoritmo local y no importa el valor predeterminado ni la indexación de posiciones del fusionador de Qdrant.

La elección de RRF es una base de ensayo, no una conclusión de superioridad. La [bibliografía aplicada](../BIBLIOGRAFIA_APLICADA.md) exige evaluar las alternativas con escalas y parámetros explícitos; una combinación ponderada necesita normalización y tratamiento declarado de ausencias. No sumar directamente BM25 y coseno.

## 4. Configuración y contratos propuestos

### Configuración inicial de ensayo

| Parámetro conceptual | Propuesta inicial | Validación o cuidado |
| --- | --- | --- |
| Modo documental | `VECTORIAL` durante migración; los tres modos disponibles para pruebas. | Activar `HIBRIDA` solo después de preparación y verificación. |
| Candidatos por rama híbrida | 30 vectoriales y 30 léxicos. | Enteros positivos, al menos el máximo `k` admitido; acotar trabajo total. |
| Contexto final | `k` actual, predeterminado 6, máximo 15. | No confundirlo con candidatos o constantes de ranking. |
| Constante RRF local | `cRrf=60`, posiciones desde 1 y contribuciones iguales. | Parámetro explícito y registrado; no es el `k` público. |
| Saturación BM25 | 1.2 como valor de ensayo. | Qdrant denomina este parámetro `k`; mapearlo sin confundirlo con RRF o corte final. |
| Normalización de longitud BM25 | 0.75 como valor de ensayo. | Registrar el valor efectivo y no declararlo óptimo. |
| Umbral denso | El actual, inicialmente 0.2. | Solo se aplica a la rama vectorial. |
| Degradación por error de una rama | Deshabilitada inicialmente. | No confundir rama vacía con rama fallida. |
| Presupuesto de tiempo y recursos | Debe fijarse antes de la corrida según el entorno. | No hay mediciones ni SLA nuevos que permitan declarar aquí un valor validado. |

Los números de ensayo no son métricas obtenidas ni recomendaciones universales. Los parámetros deben enlazarse mediante propiedades tipadas y quedar en el artefacto de evaluación. Validar también combinaciones imposibles y capacidades del índice antes de aceptar consultas híbridas. Los detalles de parámetros BM25 se verifican contra la versión elegida, según la [referencia del proveedor](https://qdrant.tech/documentation/search/text-search/full-text-search/#configuring-bm25-parameters).

### Resultado interno de recuperación

El resultado debe permitir identificar modo solicitado/aplicado, candidatos finales, puntuación y posición por rama cuando existan, score final y su tipo, cantidades recuperadas/utilizadas, alcance, configuración y tiempos conocidos. Puede resolverse mediante modelos nuevos o evolución de los existentes; los nombres de clases propuestos no obligan a crear una interfaz por cada clase.

Un ID, payload o score inválido no debe convertirse silenciosamente en una cita con valores inventados. Separar errores de contrato del proveedor de un resultado válido vacío.

### API y presentación

La respuesta conserva `respuesta`, `citas` y la procedencia existente. Cada cita incorpora `tipo_puntuacion`. El campo `puntuacion` contiene el puntaje que ordena el resultado. El tipo es `SIMILITUD_COSENO`, `BM25` o `RRF`. Si se configura una distancia distinta de coseno, el tipo de los resultados densos es `VECTORIAL`. Las respuestas documentales incluyen `recuperacion.modo` y `recuperacion.degradada`.

Esto cambia el significado de `puntuacion` en modos nuevos. No se presenta como compatibilidad semántica garantizada para cualquier consumidor existente. Actualizar DTO, tipos, cliente, interfaz, documentación y pruebas de forma coordinada; conservar modo vectorial y su significado anterior durante la transición. El frontend debe admitir respuestas antiguas sin el nuevo campo como legado vectorial.

En BM25/RRF, la interfaz mostrará un valor de ranking con su nombre, o lo omitirá si no aporta claridad al usuario. No lo multiplicará por cien ni lo llamará confianza, precisión o certeza. La similitud vectorial tampoco es una probabilidad de veracidad.

Los metadatos deben distinguir modalidad y degradación. Las respuestas puramente estructuradas pueden omitir `recuperacion` o marcarla como no aplicable mediante el contrato elegido; no fingir una recuperación documental ni inventar citas para ellas.

## 5. Historias de usuario de implementación

El orden y las prioridades corresponden a esta mejora. Los criterios describen el alcance funcional y experimental.

### HU-BM25-01 — Preparar una base y comprobar la capacidad del almacén

**Como** responsable de implementar y evaluar el sistema, **quiero** una base identificable y una versión de Qdrant con contratos comprobados, **para** construir la mejora sobre capacidades reales y comparar resultados reproducibles.

**Prioridad:** P1. **Dependencias:** ninguna dentro de esta especificación.

**Criterios de aceptación:**

- Dado el corpus seleccionado, se registran documentos, hashes o revisión equivalente, fragmentación, modelo vectorial, colección, configuración y código base.
- Se guarda el ranking vectorial de las preguntas etiquetadas con corte y filtros conocidos, antes de ajustar la alternativa híbrida.
- Si se cambia la versión del motor para disponer de BM25, se vuelve a establecer la base vectorial en esa misma versión y corpus. Las tres modalidades se comparan con el mismo motor; el efecto de la actualización no se atribuye a la fusión.
- En una instancia aislada con imagen fijada, se demuestra creación del índice de texto con scoring, búsqueda BM25, filtro por `doc_id` y actualización/eliminación de los puntos de prueba.
- La evidencia identifica la versión del servidor y no utiliza `latest` como sustituto de esa identidad. Si la capacidad falta, la decisión DT-01 se revisa y el modo híbrido no se anuncia disponible.
- La comprobación utiliza el contrato real HTTP, con sus respuestas y errores; `/docs`, salud del contenedor o mocks no se consideran prueba suficiente.

**Alcance técnico:** preparación de integración, configuración y pruebas del adaptador; selección de corpus/preguntas. Sin cambio del modelo generativo ni de segmentación.

### HU-BM25-02 — Indexar y recuperar coincidencias léxicas

**Como** persona que consulta el corpus, **quiero** localizar pasajes por términos relevantes de mi pregunta, **para** acceder a evidencia literal que complemente la búsqueda por significado.

**Prioridad:** P1. **Dependencia:** HU-BM25-01.

**Criterios de aceptación:**

- Al preparar una colección con texto existente, el índice se construye y valida sin borrar puntos, cambiar IDs o inventar pasajes. La operación repetida reconoce la configuración compatible.
- Con un pasaje de prueba que contiene un término distintivo, la consulta BM25 devuelve ese punto con score y procedencia; una consulta sin coincidencias devuelve una lista vacía válida.
- Nombres con tildes y sin ellas, siglas cortas y términos técnicos de la prueba tienen resultados definidos por el análisis configurado y conservan el texto original al citar.
- Una consulta formada solo por términos eliminados no provoca un error ni resultados fabricados.
- La configuración incompatible o un payload requerido ausente produce un diagnóstico definido. No se considera preparado el índice únicamente porque la colección ya existía.

**Alcance técnico:** inicialización/consulta léxica de `ClienteQdrant`, configuración tipada y modelos internos. El servicio Python continúa generando solo vectores densos.

### HU-BM25-03 — Aplicar el modo documental y preservar filtros

**Como** persona que hace una pregunta documental o combinada, **quiero** que el modo configurado respete el conjunto de luchadores solicitado, **para** que las coincidencias léxicas no amplíen indebidamente mi consulta.

**Prioridad:** P1. **Dependencia:** HU-BM25-02.

**Criterios de aceptación:**

- En `VECTORIAL` se conserva la vía actual y sus alternativas; en `LEXICA` no se invoca el generador de embeddings para recuperar pasajes.
- En `HIBRIDA`, ambas ramas reciben el mismo alcance documental antes de sus cortes. Un pasaje muy relevante de otro documento no entra al contexto de una consulta restringida.
- Dado un filtro interpretado sin coincidencias, no se ejecutan búsquedas léxica ni vectorial. Dado un filtro no interpretado, se conserva la alternativa actual y se identifica esa decisión.
- Las consultas `ESTRUCTURADA` siguen resolviéndose mediante el recorrido relacional y no llaman a BM25 por habilitar el modo híbrido.
- Un fallo de PostgreSQL no se transforma en alcance global. Los defectos de interpretación conocidos se cubren mediante sus regresiones o se declaran pendientes, sin atribuir su corrección a BM25.

**Alcance técnico:** contrato de lectura/alcance, servicio de recuperación, orquestador y pruebas; coordinación con [HU-IMP-03](../historias/HU-IMP-03.md).

### HU-BM25-04 — Combinar candidatos sin perder evidencia

**Como** persona que consulta perfiles, **quiero** recibir un contexto formado con las aportaciones de ambas búsquedas, **para** aprovechar su complementariedad sin repeticiones ni pérdida de fuentes.

**Prioridad:** P1. **Dependencia:** HU-BM25-03.

**Criterios de aceptación:**

- Se distinguen límites de candidatos y `kFinal`; la cantidad de fragmentos utilizados no excede el `k` público ni el presupuesto configurado.
- El mismo ID de punto aparece una sola vez, conservando sus scores/posiciones de origen. El ejemplo RRF de DT-05 y los empates tienen resultados deterministas para los mismos candidatos.
- Un candidato exclusivo de BM25 puede formar parte del resultado aun cuando no haya superado el umbral denso. El umbral 0.2 no se aplica al score BM25 o RRF.
- Si una rama devuelve una lista vacía válida, la combinación utiliza la otra; si ambas están vacías, se conserva la respuesta de información insuficiente.
- La selección no incorpora pasajes vacíos; los candidatos con datos inválidos siguen la política explícita de error de contrato. Asigna `[C1]`, `[C2]` solamente después del orden final, conservando la correspondencia con `Cita`.
- El fusionador no suma directamente escalas heterogéneas. Una combinación ponderada experimental declara normalización y ausencias separadamente de RRF.

**Alcance técnico:** fusionador y servicio de recuperación en aplicación, modelos de resultados y construcción del contexto. No requiere cambiar el prompt como parte del ensayo principal.

### HU-BM25-05 — Entender puntajes y modo utilizado en las fuentes

**Como** persona que consulta las fuentes de una respuesta, **quiero** reconocer el tipo de puntuación y la modalidad aplicada, **para** interpretar el orden sin confundirlo con certeza de la respuesta.

**Prioridad:** P1 antes de habilitar la nueva modalidad para usuarios. **Dependencia:** HU-BM25-04.

**Criterios de aceptación:**

- Las citas conservan ID de punto/documento, nombre de fuente, página, índice, posiciones disponibles y texto; los enlaces de la respuesta llegan a las fuentes correctas después de fusionar y deduplicar.
- DTO y TypeScript representan el tipo de score y la modalidad/degradación mediante el contrato acordado. Se comprueba serialización y consumo coordinados.
- Una respuesta con BM25 o RRF no se presenta como porcentaje limitado a 100. Los valores se identifican como ranking o se omiten visualmente.
- La interfaz contempla respuestas vectoriales anteriores sin metadatos nuevos y respuestas estructuradas sin citas. La compatibilidad de consumidores externos se evalúa antes de cambiar el modo predeterminado.
- La existencia de referencias no se comunica como prueba semántica nueva; se conservan las alternativas de pasajes recuperados cuando la generación es vacía o rechazada por el validador.

**Alcance técnico:** `Cita`, `RespuestaConsulta`, resultados internos, tipos/cliente React y componentes de respuesta/fuentes. Mantener validaciones de entrada actuales.

### HU-BM25-06 — Preparar datos existentes y mantener el ciclo documental

**Como** responsable del corpus, **quiero** preparar los documentos existentes y mantener coherentes las representaciones al actualizarlos, **para** que la modalidad nueva no consulte texto desactualizado o perdido durante su incorporación.

**Prioridad:** P1. **Dependencias:** HU-BM25-01 y HU-BM25-02; coordinar con IMP-01, IMP-02 e IMP-12.

**Criterios de aceptación:**

- Antes de tocar el entorno de trabajo se identifica copia/recuperación, versión del servidor, colección, volumen y cantidad/identidad de puntos; la preparación se prueba en un destino aislado.
- Los puntos con texto completo pueden indexarse sin reextraer PDF ni regenerar vectores por ese solo motivo. Si hay datos incompletos o cambio incompatible de versión, se define otra migración y su comprobación.
- Antes de medir, se comprueba cobertura y preparación del índice; no se compara una modalidad durante su construcción o recuperación con otra ya preparada.
- La carga normal de un punto deja disponibles su texto léxico y vector en el mismo conjunto consultable. Repetir una carga no introduce una segunda identidad por cada rama.
- Al reemplazar exitosamente un documento por otro más corto, los fragmentos retirados no aparecen por ninguna rama. Al eliminar puntos en el recorrido previsto por la tarea, dejan de recuperarse en ambas.
- Los estadísticos de BM25 se calculan sobre el corpus de la colección/shards elegidos. Registrar topología y estado de preparación; filtrar IDs no se presenta como recalcular automáticamente IDF solo sobre ese subconjunto.
- No mezclar revisiones guardadas para recuperación con el corpus activo sin analizar su efecto en estadísticos y lectura. Para el primer experimento se conserva una revisión congelada y se excluyen cargas concurrentes.
- Los fallos de ingesta parcial siguen identificados como riesgo previo. Una habilitación con actualizaciones concurrentes requiere resolver o controlar explícitamente IMP-01/IMP-02; esta historia no declara atomicidad distribuida ni carga segura por añadir el índice.

**Alcance técnico:** preparación/indexación, procedimiento de transición, pruebas de carga/recarga y comprobación de datos. No ejecutar limpiezas de volúmenes como validación.

### HU-BM25-07 — Informar fallos y conservar trazabilidad

**Como** responsable del funcionamiento del RAG, **quiero** distinguir una rama vacía de una fallida y reconstruir qué resultados se utilizaron, **para** diagnosticar consultas sin ocultar cambios de comportamiento.

**Prioridad:** P1. **Dependencias:** HU-BM25-03 a HU-BM25-05.

**Criterios de aceptación:**

- Cada consulta identifica modo solicitado/aplicado, alcance, configuración, cantidades por rama, duplicados y resultados finales, junto con tiempos y errores realmente observados.
- En la política estricta inicial, un fallo de una rama requerida se comunica como error del proveedor; no se convierte en evidencia insuficiente ni en una recuperación híbrida exitosa.
- Si posteriormente se habilita una política parcial, una sola rama disponible se identifica como modalidad aplicada y degradación explícita en resultado, interfaz y artefactos. La política debe estar configurada y probada; no se activa silenciosamente.
- Un resultado válido vacío no se etiqueta como fallo o degradación por sí solo. Si ambos accesos a Qdrant fallan, no se supone independencia por tratarse de dos ramas.
- Se acota el trabajo y los tiempos de la operación. Un timeout no se describe como cancelación confirmada del cálculo remoto; no se agregan reintentos ilimitados.
- Payload, ID o puntuación defectuosos producen un resultado definido sin provocar otro error en registros ni inventar valores. Los textos completos se conservan solo en los artefactos pertinentes, no por obligación en cada log operativo.

**Alcance técnico:** resultado de recuperación, errores/adaptadores, registros y evidencia de ejecución; relación con IMP-07 e IMP-11.

### HU-BM25-08 — Comparar alternativas y decidir su adopción

**Como** responsable de evaluar el trabajo, **quiero** comparar búsqueda vectorial, BM25 e híbrida bajo condiciones equivalentes, **para** aceptar o descartar la mejora a partir de evidencia del corpus de MMA.

**Prioridad:** P1 para cerrar la mejora como evaluada. **Dependencias:** historias anteriores y base de evaluación de IMP-04.

**Criterios de aceptación:**

- Se versionan corpus, preguntas, relevancias y criterios; se separan casos de ajuste de los destinados a reportar la comparación final.
- Las tres modalidades usan los mismos pasajes, IDs, alcance, preguntas y `kFinal`. Se conservan modelo y segmentación, además de cantidades internas y parámetros efectivos.
- Se mide recuperación a nivel de fragmento con Recall@k y una medida de orden apropiada, como MRR@k; nDCG@k requiere juicios de relevancia y escala declarados. Los casos sin pasajes relevantes tienen tratamiento explícito y se evalúan también para abstención.
- Se registran rankings y scores por rama/fusión, contexto utilizado, respuesta cuando se evalúe generación, tiempos, fallos y configuración. Las consultas degradadas se identifican y no se mezclan como híbridas completas.
- La comparación de rankings puede realizarse sin generación para aislar recuperación. Una corrida completa evalúa además clasificación, respaldo de afirmaciones y suficiencia; no atribuye sus errores automáticamente al ranking.
- La variante RRF y cualquier combinación ponderada usan parámetros seleccionados con ajuste, sin escogerlos después de mirar los resultados finales. No se trasladan porcentajes publicados por otras fuentes como resultados del proyecto.
- Antes de adoptar el modo híbrido por defecto se fijan criterios de no regresión y presupuesto de recursos. Propuesta para revisar: Recall@6 y MRR@6 globales no inferiores a la base, sin violaciones de filtros/procedencia y con análisis por tipo de pregunta; cualquier tolerancia debe quedar definida antes de la corrida.
- Si no hay beneficio o faltan datos, se conserva el modo vectorial predeterminado y se informa el resultado o lo pendiente. Implementación disponible, evaluación ejecutada y adopción recomendada son estados diferentes.

**Alcance técnico:** ejecutor/datos de evaluación y artefactos; consulta de la [skill de evaluación](../../.agents/skills/rag-mma-evaluar-rag/SKILL.md). No requiere implementar CI completo para poder ejecutar la primera comparación local.

## 6. Matriz mínima de pruebas y evidencia

| Caso | Resultado comprobable | Nivel requerido |
| --- | --- | --- |
| Vectorial con la configuración actual | Conserva selección, límites y alternativas esperadas. | Regresión Java; integración para confirmar el proveedor. |
| Léxica con término distintivo | Recupera el punto del pasaje sin solicitar el embedding de la pregunta. | Unidad de coordinación e integración BM25 real. |
| BM25 sin coincidencia o sin tokens útiles | Lista vacía válida; no excepción ni puntos inventados. | Unidad e integración con analizador efectivo. |
| Candidato léxico fuera del corte/umbral denso | Puede contribuir a la fusión sin aplicarle el umbral del coseno. | Prueba determinista del servicio y fixture de integración. |
| Filtro de un subconjunto | Ambas ramas y el resultado final excluyen otros documentos. | Integración con datos conocidos. |
| Filtro interpretado sin perfiles | Cero llamadas de recuperación. | Prueba del orquestador y regresión combinada. |
| Duplicado, empate y candidato exclusivo | Una identidad por punto, scores de origen conservados y orden definido. | Pruebas unitarias del fusionador. |
| Nuevo score en cita | JSON tipado y UI sin porcentaje/certidumbre en BM25/RRF; fuentes navegables. | Serialización Java y comprobación de interfaz. |
| Índice existente y configuración incompatible | Preparación idempotente o fallo explícito; no eliminación automática. | Integración de inicialización y migración. |
| Recarga exitosa más corta | No aparecen puntos retirados en ninguna rama. | Integración de ingesta y lectura. |
| Timeout, proveedor caído o salida inválida | Error o degradación configurada explícita; nunca falso éxito vacío. | Fallos controlados, sin usar volúmenes de trabajo. |
| Comparación sobre corpus congelado | Métricas reproducibles, juicios y rankings conservados por modalidad. | Evaluación experimental; no la sustituyen mocks. |

Los fixtures deben incluir menciones literales, paráfrasis, siglas, tildes, nombres ambiguos, varias condiciones estructuradas y preguntas sin respuesta. Un fixture sintético acredita el contrato que se diseña; no se publica como resultado del corpus real.

### Definiciones para la primera comparación

- La unidad de relevancia es el fragmento identificado dentro de la revisión/colección evaluada y del alcance correcto. Declarar el criterio de anotación; un punto no etiquetado no se asume automáticamente irrelevante sin revisar la cobertura de esos juicios.
- Para preguntas con al menos un fragmento relevante, `Recall@k` es la cantidad de relevantes recuperados en los primeros `k` dividida por los relevantes conocidos de esa pregunta. Informar el promedio y la cantidad de preguntas incluidas.
- En ese conjunto, `MRR@k` promedia el inverso de la posición del primer relevante, contando cero si no aparece ninguno hasta `k`. Una pregunta sin relevantes conocidos se informa en otro grupo, no recibe una división por cero ni se elimina del informe sin explicación.
- Las preguntas sin evidencia se usan para comprobar recuperación indebida, abstención y suficiencia. Si se agrega nDCG o evaluación de generación, registrar escala, fórmula y criterios antes de comparar.
- Desglosar resultados por coincidencia literal, paráfrasis y consulta combinada, además del conjunto total. Conservar denominadores, preguntas fallidas y modalidad degradada para que el promedio no oculte regresiones o exclusiones.

### Ejecutar la comparación

Prepará una colección aislada con los PDF del corpus y congelá las cargas. Inicializá la API en modo `LEXICA` o `HIBRIDA` para construir el índice. Esperá a que Qdrant informe la colección en estado `green`. Conservá la lista de PDF y sus hashes junto con el manifiesto de la corrida.

Escribí un manifiesto por fase. Usá `AJUSTE` para elegir parámetros y reservá preguntas distintas en `EVALUACION` para el resultado final. Etiquetá los IDs de puntos pertinentes a partir de los pasajes reales. Usá `relevantes: []` solo para casos revisados sin evidencia en el alcance. Los tipos disponibles son `LITERAL`, `PARAFRASIS` y `COMBINADA`. Para una consulta combinada, registrá el alcance esperado tras aplicar el filtro relacional.

Ejemplo de formato. Reemplazá las revisiones y el ID de punto por valores de la colección que vas a medir.

```json
{
  "revisionCodigo": "revision-verificada",
  "revisionCorpus": "manifiesto-de-pdf",
  "modeloVectorial": "sentence-transformers/all-MiniLM-L6-v2",
  "fragmentacion": "600 caracteres, solapamiento 50, por página",
  "fase": "EVALUACION",
  "ajustes": {
    "coleccion": "docs_chunks_evaluacion",
    "dimensiones": 384,
    "k": 6,
    "limiteVectorial": 30,
    "limiteLexico": 30,
    "constanteRrf": 60,
    "umbralDenso": 0.2,
    "saturacionBm25": 1.2,
    "normalizacionBm25": 0.75,
    "tiempoQdrantSegundos": 10
  },
  "preguntas": [{
    "id": "literal-01",
    "tipo": "LITERAL",
    "texto": "¿Qué técnica de derribo menciona el perfil?",
    "alcance": {"tipo": "SOLO_DOCUMENTOS", "ids": ["ilia-topuria"]},
    "relevantes": ["00000000-0000-0000-0000-000000000001"]
  }]
}
```

Desde `backend/Java`, con Qdrant y el servicio vectorial de la evaluación accesibles:

```powershell
$env:RAG_EVALUACION_ARCHIVO = 'C:\ruta\manifiesto.json'
$env:QDRANT_HOST = 'http://localhost:6333'
$env:URL_VECTORES = 'http://localhost:9000/generar-vectores'
mvn '-Dtest=PruebaEvaluacionRecuperacion' test
```

El informe `target/evaluacion-recuperacion-*.json` guarda la versión, el esquema del índice, una huella del contenido antes y después, los rankings, el contexto seleccionado, los tiempos y las métricas por modalidad y tipo de pregunta. Los fallos cuentan como cero para Recall@k y MRR@k en preguntas positivas y se identifican por separado. Los casos sin evidencia tienen su propio recuento. La corrida mide recuperación con el mismo servicio Java que usa la API. La clasificación, la ejecución del filtro SQL y el respaldo semántico de la respuesta se comprueban en una evaluación de extremo a extremo.

Para reproducir la integración con un Qdrant 1.20.0 aislado en localhost, configurá `QDRANT_URL_PRUEBA` con su URL y ejecutá `mvn '-Dtest=PruebaIntegracionBm25Qdrant' test` desde `backend/Java`. La prueba crea y retira su propia colección sintética.

## 7. Orden de implementación y dependencias

1. HU-BM25-01: fijar base, datos, capacidades y versión comprobada. Mantener la modalidad actual.
2. HU-BM25-02 y preparación de HU-BM25-06: índice y consulta léxica aislados, sin introducir otro modelo ni otra segmentación.
3. HU-BM25-03 y HU-BM25-04: contrato de alcance, selección de modalidad y fusión probada.
4. HU-BM25-05 y HU-BM25-07: contrato de puntajes, interfaz, errores y trazabilidad antes de habilitar el nuevo modo a usuarios.
5. Completar HU-BM25-06 en el entorno previsto y HU-BM25-08: verificar el ciclo y comparar alternativas. Adoptar el modo predeterminado solo si se satisface el criterio acordado.

IMP-03 conserva la corrección de filtros y se coordina cuando las preguntas de evaluación la necesiten. IMP-01/IMP-02 condicionan garantías de actualización concurrente; el primer ensayo aislado puede avanzar con corpus congelado. IMP-04, IMP-11 e IMP-12 aportan evaluación, evidencias y versiones de alcance acotado. No se exige implementar todos los pendientes generales para comenzar el prototipo.

## 8. Condiciones de cierre

- [x] Capacidad BM25 y configuración verificadas con Qdrant 1.20.0 en localhost.
- [x] Índice y modalidades implementados. La integración verificó filtros y procedencia.
- [x] Fusión, ramas vacías y fallos cubiertos por pruebas.
- [x] DTO, consumidor y representación de puntajes actualizados y comprobados.
- [x] Indexación de puntos previos, repetición de la inicialización y recarga más corta verificadas en una colección sintética aislada.
- [x] `mvn verify` aprobado con los seis umbrales del 90 %. La corrida con las pruebas optativas completó 178 pruebas.
- [x] Tipos, lint, build y renderizado HTML de puntajes y enlaces de cita comprobados en React.
- [x] Integración HTTP real y ejecutor de evaluación comprobados con datos sintéticos.
- [ ] Comparación conservada y conclusión de adopción o rechazo explícita, sin métricas inventadas.
- [x] Documentación de arquitectura, configuración y uso actualizada.

La verificación usó el binario oficial de Qdrant para Windows, una colección temporal y vectores controlados. `docker compose config --quiet` pasó. Quedan por comprobar la migración de un volumen existente, el recorrido completo con Ollama y PostgreSQL, y la comparación con pasajes del corpus real. El modo predeterminado sigue siendo `VECTORIAL`.

## 9. Decisiones a fijar al comenzar la implementación

| Decisión | Propuesta o condición |
| --- | --- |
| Imagen y capacidades Qdrant | Compose fija `v1.20.0` por defecto. El contrato HTTP se probó con el binario de esa versión. |
| Colección y preparación | Preferir reutilizar pasajes completos con índice validado; elegir transición aislada/colección alternativa si cambia compatibilidad o lo exige la recuperación. |
| Analizador y parámetros | Ensayar DT-04 y valores de la sección 4 con los términos del corpus; registrar cualquier ajuste. |
| Contrato público de scores | Aprobar la evolución coordinada de tipo de puntaje y modalidad antes de habilitar puntajes nuevos para el consumidor. |
| Política de error parcial | Estricta inicialmente; cualquier modo degradado requiere su contrato, configuración y evidencia. |
| Datos y presupuesto | Identificar preguntas/relevancias y fijar recursos/tolerancias antes de medir. No hay umbral de latencia validado en esta revisión. |

## 10. Referencias y límites de la revisión

- [Plan de implementación](../PLAN_DE_IMPLEMENTACION.md): IMP-03, IMP-04, IMP-07 e IMP-11 a IMP-13, con dependencias acotadas de IMP-01/IMP-02.
- [Bibliografía aplicada](../BIBLIOGRAFIA_APLICADA.md): Kimothi para separar recuperación/generación/evaluación; Bruch, Gai e Ingber para contrastar fusión; Anthropic para distinguir contextualización y reordenamiento del cambio actual. Los resultados externos no se presentan como propios.
- [Criterios de diseño](../CRITERIOS_DE_DISENO.md): separar la variación de recuperación mediante composición y contratos cuando aporten una necesidad concreta, conservando el monolito y sus límites reales.
- Qdrant, [BM25 sobre índice de texto](https://qdrant.tech/documentation/search/text-search/full-text-search/), [crear índice de payload](https://api.qdrant.tech/api-reference/indexes/create-field-index), [consulta de puntos](https://api.qdrant.tech/api-reference/search/query-points) y [fusión de consultas](https://qdrant.tech/documentation/search/hybrid-queries/), consultados el 2 de noviembre de 2026. La documentación describe capacidades del proveedor; no acredita su disponibilidad en el despliegue local.

Se revisaron recorridos de ingesta y consulta, puertos/modelos, cliente Qdrant y configuración, filtros y dominio implicados, servicio vectorial Python, DTO/errores, consumidor React y representación de citas, construcción/Compose y las pruebas relevantes. No se extrajo nuevamente todo el corpus ni se midieron fallos, relevancia, latencia o consumo. Las hipótesis de mejora permanecen pendientes de esas comprobaciones.
