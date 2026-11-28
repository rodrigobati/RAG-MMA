# AGENTS.md — RAG-MMA

## Proyecto y alcance

Este es el repositorio [rodrigobati/RAG-MMA](https://github.com/rodrigobati/RAG-MMA), correspondiente al Trabajo Final de Carrera de la UNRN.

La carpeta activa de desarrollo es este repositorio. Todas las rutas siguientes son relativas a su raíz. Las carpetas vecinas `Implementacion/`, `rag-front-end/` e `Implementacion-verificar/` no forman parte de esta implementación; no modificarlas ni sincronizarlas por defecto.

## Dirección principal actual

Desde el 28 de noviembre de 2026, la dirección principal acordada es **desarrollar un asistente de ciberseguridad de uso general apoyado por el RAG existente**, explorando esta evolución en la rama `rag-ciberseguridad`. La base de MMA quedó conservada en `rag-mma`.

- El RAG debe aportar conocimiento recuperado de documentación sobre vulnerabilidades y procedimientos de prueba. Las referencias iniciales son **OWASP WSTG, CVE y NVD**, junto con los avisos de los fabricantes.
- Contemplar consultas, análisis, planificación y ejecución de pruebas de penetración mediante herramientas en un entorno de laboratorio autorizado, interpretación de resultados y elaboración de informes con evidencias. Estas son posibilidades de desarrollo, no capacidades ya implementadas.
- El RAG aportaría la documentación; el modelo coordinaría el análisis y las herramientas ejecutarían las pruebas. La ejecución requeriría incorporar las integraciones correspondientes.
- Definir el proyecto con utilidad general para personas o equipos de informática y ciberseguridad, independientemente del contexto laboral particular del usuario. Mantener una visión amplia y comenzar con un caso pequeño y manejable, con propuestas y explicaciones sencillas y concretas.

Consultar las [ideas y referencias para el RAG de ciberseguridad](documentacion/IDEAS_RAG_CIBERSEGURIDAD.md) para conservar este enfoque al continuar el trabajo.

## Estado actual de la implementación

El código todavía implementa un RAG adaptativo sobre perfiles técnicos y competitivos de luchadores de MMA: ingiere PDF, conserva fragmentos documentales y perfiles estructurados, y responde en español. La arquitectura, los contratos y los comandos descritos más abajo corresponden a esa base existente. Distinguir ese estado de la dirección de ciberseguridad acordada.

La descripción de arquitectura se revisó contra el código el 27 de octubre de 2026. Mantenerla actualizada con decisiones estables; usar los archivos actuales para comprobar versiones y configuración.

El sistema es un prototipo en evolución. La arquitectura descrita representa el estado actual, no una implementación terminada ni un diseño que deba conservarse sin cambios. Los pendientes técnicos del prototipo de MMA se resumen más abajo y se desarrollan en el [Plan de implementación](documentacion/PLAN_DE_IMPLEMENTACION.md); consultar ese plan según el alcance del pedido, sin tomarlo como un plan ya definido para ciberseguridad.

## Forma de trabajar

- Responder en español, de forma clara y breve. Ajustar la profundidad del análisis a la tarea.
- Antes de ejecutar cada nuevo pedido, explicar en español sencillo y breve qué se entendió, qué se propone hacer y qué resultado se entregará. Consultar al usuario si esa interpretación es correcta y esperar su confirmación antes de comenzar. La confirmación habilita solamente el alcance acordado; consultar nuevamente si cambia la tarea o el resultado a entregar, sin repetir consultas por pasos ya incluidos en el acuerdo. Distinguir hacer pruebas y obtener resultados de preparar documentos o diapositivas: no sustituir una tarea por la otra sin confirmación.
- Antes de proponer o ejecutar cada acción, explicar por el chat qué se hará, para qué sirve y cómo contribuye al objetivo solicitado. Dar esta explicación antes de pedir autorización, en lenguaje claro y sin asumir que el usuario conoce el motivo de un comando, una prueba o un cambio.
- Antes de proponer una nueva funcionalidad o comportamiento de un objeto, preguntar qué problema concreto se espera resolver y qué resultado se necesita. Acordar esa necesidad con el usuario antes de incorporarlo al diseño. No agregar métodos para completar el modelo ni interpretar una pregunta exploratoria como un pedido de ampliación.
- Solo modificar archivos, configuración, datos o servicios cuando el usuario lo pida explícitamente. En cualquier otro caso, limitarse a analizar y comunicar los hallazgos.
- No realizar tareas adicionales ni ampliar el alcance de lo solicitado sin autorización explícita del usuario. Proponer cualquier trabajo adicional por el chat y esperar su autorización antes de ejecutarlo.
- No realizar modificaciones sin permiso explícito del usuario. Una autorización se limita a la acción solicitada y no se extiende a otras acciones o cambios.
- Realizar cambios acotados al objetivo y conservar los cambios previos del usuario. No incluir renombrados, reformateos o limpieza de otras carpetas sin relación con el pedido.
- Conservar los nombres en español y el estilo de cada archivo. Los contratos externos y los nombres persistidos pueden estar en otro idioma: no traducirlos incidentalmente.
- Revisar el estado Git desde esta raíz. No modificar la configuración global de Git para trabajar en el proyecto.
- Al terminar, explicar qué se cambió, qué se verificó y qué quedó sin comprobar. Distinguir pruebas ejecutadas, lectura de código e hipótesis.
- Las indicaciones explícitas del usuario tienen prioridad sobre esta guía.

## Archivos para orientarse

| Ruta | Responsabilidad |
| --- | --- |
| `documentacion/IDEAS_RAG_CIBERSEGURIDAD.md` | Dirección actual de ciberseguridad, referencias OWASP WSTG y CVE/NVD, y posibilidades de análisis y pruebas en laboratorio. |
| `README.md` | Arranque, uso y limitaciones del sistema completo. |
| `documentacion/ARQUITECTURA_Y_FUNCIONAMIENTO.md` | Explicación detallada de componentes, clases, flujos y puntos de extensión. |
| `documentacion/PLAN_DE_IMPLEMENTACION.md` | Problemas observados, evolución propuesta, prioridades, componentes afectados y criterios de aceptación. Consultarlo al trabajar en esas áreas. |
| `documentacion/CRITERIOS_DE_DISENO.md` | Principios de Head First Design Patterns, 2.ª edición, contrastados con el código y vinculados con las tareas de implementación. |
| `documentacion/BIBLIOGRAFIA_APLICADA.md` | Fuentes de RAG verificadas: Kimothi, Bruch/Gai/Ingber y Anthropic; apartados consultados, límites y aplicación a los pendientes. |
| `backend/Java/` | Aplicación Spring Boot, dominio, casos de uso, adaptadores y pruebas. |
| `backend/rag/servicios/servicio-vectores/` | Servicio Python que genera vectores. |
| `frontend/` | Interfaz React, contratos TypeScript, cliente HTTP y configuración de Nginx. |
| `docker-compose.yml` | Servicios, dependencias de arranque, imágenes, variables, puertos y volúmenes. |
| `test-rag.ps1` | Comprobación básica del conjunto de servicios. |
| `documentos-rag/` | Corpus PDF de perfiles; incluye archivos con nombres completos y muestras como `merab.pdf` y `topuria.pdf`. |
| `documentacion/`, `presentacion/` | Documentación académica y exportaciones de la memoria y la presentación. |
| `.gitattributes`, `.gitignore` | Finales de línea, binarios y exclusión de dependencias, compilados y configuración local. |

## Desarrollo asistido por IA

Consultar el [flujo de trabajo](documentacion/FLUJO_DE_TRABAJO_IA.md) para gestionar contexto, historias, revisión y activación de hooks. Skills locales: [desarrollar](.agents/skills/rag-mma-desarrollar-cambio/SKILL.md), [revisar](.agents/skills/rag-mma-revisar-cambio/SKILL.md) y [evaluar el RAG](.agents/skills/rag-mma-evaluar-rag/SKILL.md). Cargar la pertinente a la tarea. Su descubrimiento automático requiere iniciar Codex dentro de este repositorio.

Para Java, consultar según el cambio las skills de [arquitectura](.agents/skills/rag-mma-java-arquitectura/SKILL.md), [diseño](.agents/skills/rag-mma-java-diseno/SKILL.md), [API HTTP](.agents/skills/rag-mma-java-api/SKILL.md), [persistencia](.agents/skills/rag-mma-java-persistencia/SKILL.md) y [pruebas](.agents/skills/rag-mma-java-pruebas/SKILL.md). Cargar solamente las necesarias; el flujo enlazado explica su alcance y uso.

Para React/TypeScript, consultar según la tarea [componentes](.agents/skills/rag-mma-react-componentes/SKILL.md), [contratos y API](.agents/skills/rag-mma-react-api/SKILL.md), [estado y efectos](.agents/skills/rag-mma-react-estado/SKILL.md), [accesibilidad](.agents/skills/rag-mma-react-accesibilidad/SKILL.md) o [rendimiento](.agents/skills/rag-mma-react-rendimiento/SKILL.md). Están ajustadas a React 18, Vite y Tailwind 3.

Para Python/FastAPI, usar el [índice de skills del servicio vectorial](documentacion/FLUJO_DE_TRABAJO_IA.md#python-y-fastapi) según la tarea: contratos, modelo, procesamiento, errores o pruebas.

Para implementar el RAG, usar su [índice de skills](documentacion/FLUJO_DE_TRABAJO_IA.md#implementación-del-rag): ingesta, clasificación, recuperación/contexto, generación/citas y trazabilidad. Complementan la skill de evaluación existente.

Para PostgreSQL/Qdrant, consultar el [índice de datos](documentacion/FLUJO_DE_TRABAJO_IA.md#postgresql-y-qdrant): identidad, consultas, recargas, recuperación y evolución de esquema/índices. Complementa la persistencia Java.

Para Docker/integración, usar su [índice de skills](documentacion/FLUJO_DE_TRABAJO_IA.md#docker-e-integración): configuración, diagnóstico, volúmenes, integración de servicios y CI.

Para cambios funcionales relevantes, vincular criterios de aceptación con pruebas y evidencia; usar la [plantilla de historia](documentacion/plantillas/HISTORIA_DE_USUARIO.md) cuando aporte trazabilidad. No imponer documentación adicional a un ajuste pequeño. El pedido del usuario puede aportar la especificación suficiente.

Ejecutar `node scripts/ia/validar-cambio.mjs` para controles rápidos; `--completo` agrega comprobaciones por área sin instalar dependencias ni iniciar servicios. `.githooks/pre-commit` revisa el contenido preparado en Git. `.codex/hooks.json` prepara controles de contexto, comandos y parches, pero requiere confianza explícita en Codex. Estos guardrails no garantizan arquitectura ni calidad semántica: conservar las pruebas y la revisión humana. No omitir fallos ni declarar verificaciones no ejecutadas.

Leer solamente lo necesario para la tarea. Cuando documentación y código discrepen, identificar la diferencia y actualizar la documentación afectada por el cambio. No inferir comportamiento actual a partir de bitácoras de otras copias.

## Arquitectura y responsabilidades

El backend es un monolito en capas, inspirado en arquitectura limpia y puertos y adaptadores. Java coordina todo el RAG. Python solamente genera vectores.

```text
Navegador -> React / TypeScript / Tailwind
         -> Nginx: /api/* -> java-api:8080/*
         -> Spring Boot
              -> Ollama local, OpenAI o Gemini: clasificación, extracción y generación
              -> FastAPI / sentence-transformers: vectores
              -> Qdrant: fragmentos y procedencia
              -> PostgreSQL mediante JPA: perfiles estructurados
```

Versiones declaradas al revisar: Java 17 y Spring Boot 3.3.2; React 18, TypeScript 5, Vite 5 y Tailwind 3; Python 3.11 en Docker; PostgreSQL 16. Consultar `pom.xml`, `package.json`, `requirements.txt` y los Dockerfile antes de modificar dependencias.

El paquete Java base es `com.rag`, en `backend/Java/src/main/java/`. La entrada es `AplicacionRag`.

| Paquete | Responsabilidad y componentes principales |
| --- | --- |
| `dominio` | `Luchador`, `RecordCombates`, `CategoriaPeso`, `Guardia`, `EstiloPelea` y `CriterioPerfilLuchador`. |
| `aplicacion` | Ingesta, clasificación, orquestación, consultas, extracción y normalización de metadatos, extracción de nombres y validación de citas. |
| `aplicacion.puerto` | `GeneradorVectores`, `ModeloLenguaje` y `AlmacenDocumental`: contratos para las dependencias externas del RAG. |
| `aplicacion.modelo` | Fragmentos, resultados, parámetros de ingesta, clasificación y respuesta generada; no son DTO de proveedores. |
| `aplicacion.fabrica` | Categorías, guardias y estilos reconocidos y sus alias. |
| `presentacion` | `ControladorRag`: endpoints, validación de solicitudes y adaptación HTTP. También accede al repositorio para las rutas REST de perfiles. |
| `dto` | Contratos públicos `SolicitudConsulta`, `RespuestaConsulta` y `Cita`. |
| `repositorio` | `RepositorioLuchadores`, basado en Spring Data JPA y consultas parametrizadas. |
| `infraestructura` | Transporte HTTP con OkHttp/Jackson, adaptadores de Qdrant y vectores, y clientes para Ollama, OpenAI y Gemini. |
| `configuracion` | `PropiedadesRag`, validación de configuración y ensamblado de adaptadores, HTTP, CORS, dominio e ingesta. |
| `error` | `ErrorApi`, excepciones específicas y `ManejadorGlobalExcepciones`. |

Mantener las nuevas integraciones detrás de los puertos existentes cuando corresponda. No trasladar JSON de Qdrant u Ollama a los modelos internos de los casos de uso. La separación actual no es estricta: `Luchador` tiene anotaciones JPA/Jackson, los servicios usan Spring y el repositorio extiende `JpaRepository`. No describirla como completamente independiente de frameworks ni refactorizarla fuera del alcance solicitado.

## Criterios de diseño basados en el libro

Usar *Head First Design Patterns*, 2.ª edición, de Eric Freeman y Elisabeth Robson, como referencia de diseño orientado a objetos. Los capítulos y páginas del PDF aportado, la aplicación concreta y los límites de esa interpretación están en [Criterios de diseño](documentacion/CRITERIOS_DE_DISENO.md).

- Encapsular los aspectos que cambian: segmentación, interpretación de consultas y proveedores. Mantener un único recorrido de segmentación utilizado por la ingesta y las pruebas (IMP-06).
- Separar responsabilidades por sus motivos de cambio: leer PDF, segmentar, coordinar persistencia, interpretar filtros, ejecutarlos y presentar resultados. Una clase con varias tareas no se corrige solamente repartiéndola por paquetes.
- Depender de contratos y componer colaboradores. Aprovechar `GeneradorVectores`, `ModeloLenguaje` y `AlmacenDocumental`; evaluar un límite relacional propio cuando permita aislar un cambio real. No crear una interfaz por cada clase.
- Aplicar Strategy a comportamientos intercambiables cuando la variación lo justifique. El `switch` actual del orquestador no obliga por sí solo a refactorizarlo. Si se extraen estrategias, conservar los filtros y las alternativas del flujo combinado (IMP-03 e IMP-06).
- Mantener la adaptación de proveedores en infraestructura y el ensamblado en configuración. Las fábricas de alias existentes no son automáticamente Factory Method o Abstract Factory por llamarse `Fabrica`.
- Para los estados de ingesta, empezar por transiciones y resultados explícitos (IMP-02). Un enum de estados no equivale al patrón State; usar clases de estado solamente si el comportamiento lo requiere.
- Antes de introducir un patrón, identificar el problema, la variación esperada, una alternativa simple y las pruebas del contrato. Extender donde existe una necesidad concreta; corregir defectos sigue requiriendo modificar código.

El libro guía la colaboración entre objetos. La consistencia entre las dos bases, la recuperación tras fallos y la evaluación semántica del RAG necesitan soluciones propias: ningún patrón garantiza por sí solo esos resultados.

## Bibliografía para implementar y evaluar el RAG

Consultar [Bibliografía aplicada](documentacion/BIBLIOGRAFIA_APLICADA.md) al trabajar en indexación, recuperación, evaluación u operación: Kimothi para organizar y evaluar los pipelines; Bruch, Gai e Ingber para comparar fusión léxica/vectorial; Anthropic para estudiar contextualización y reordenamiento.

Conservar una base reproducible sobre el corpus de MMA en español. Separar calidad de recuperación, respaldo de afirmaciones y pertinencia de la respuesta. Comparar las técnicas como experimentos, sin trasladar porcentajes, parámetros, modelos preferidos o valores de `k` de otras fuentes. Distinguir fusión léxica/vectorial de la combinación PostgreSQL/Qdrant. El contexto generado para indexar no reemplaza el pasaje original como evidencia. Los ejemplos de frameworks de los libros no obligan a cambiar la tecnología del proyecto. Estas referencias orientan las tareas pendientes y no demuestran que ya estén implementadas.

## Ingesta e identidad de los datos

1. `ControladorRag` recibe la carga multipart, valida archivo e identidad y crea un temporal. El bloque `finally` lo elimina tanto ante éxito como ante error; conservar ese manejo.
2. `ServicioIngesta` abre el PDF con PDFBox, elimina de Qdrant los fragmentos anteriores del mismo `idDocumento` y extrae texto página por página.
3. Divide el texto por caracteres con solapamiento. Los valores configurados inicialmente son 600 caracteres, 50 de solapamiento y lotes de 8. `ParametrosIngesta` exige lote y tamaño positivos y `0 <= solapamiento < tamanioFragmento`.
4. `GeneradorVectores` solicita vectores al servicio Python; debe existir un vector por fragmento. `FragmentoVectorizado` hace copias defensivas del arreglo.
5. `AlmacenDocumental` guarda los fragmentos mediante `ClienteQdrant`, con procedencia e identificadores estables.
6. `ServicioExtraccionMetadatos` envía el texto completo al proveedor de lenguaje configurado. `ExtractorNombreLuchador` prioriza un nombre explícito del documento, y `NormalizadorMetadatosLuchador` contrasta campos con la fuente antes de persistir.
7. Las fábricas resuelven alias y el dominio comprueba coherencia. `CriterioPerfilLuchador` exige un nombre y al menos dos señales del perfil para guardar los metadatos. Este criterio no es un rechazo global previo de la ingesta vectorial.
8. Si existe un perfil con ese `idDocumento`, `completarMetadatosCon` completa valores ausentes. Los valores existentes, incluidos cero y falso, se conservan; un nombre explícito de la fuente puede confirmarse por separado.

Invariantes que deben conservarse:

- `idDocumento` enlaza Qdrant y PostgreSQL. Es distinto de la clave numérica JPA `Luchador.id`.
- Cada punto de Qdrant usa un UUID determinista calculado con `idDocumento`, página e índice de fragmento. Una recarga reemplaza los fragmentos anteriores del documento.
- Conservar archivo de origen, página, índice y posiciones de caracteres para rastrear las citas.
- PostgreSQL conserva la tabla `fighters` y columnas como `doc_id`, `name` y `weight_class`, aunque los nombres Java estén en español. No renombrar columnas como consecuencia incidental de una refactorización.
- Qdrant utiliza las claves de payload `doc_id`, `source_name`, `page`, `chunk_index`, `char_start`, `char_end` y `text`. No confundirlas con los nombres del JSON público de citas.
- `RecordCombates` rechaza negativos y normaliza el desglose de victorias. La falta de información se representa con valores nulos; no convertirla indiscriminadamente en cero o falso.

La ingesta no es atómica: primero modifica Qdrant y después intenta guardar metadatos. La extracción captura errores para no cancelar toda la operación. Una respuesta de carga exitosa no prueba por sí sola que PostgreSQL y Qdrant estén completos y sincronizados.

## Consultas y evidencia documental

`OrquestadorConsultas` delega la clasificación en `ServicioClasificacionConsultas`. El clasificador consulta al LLM, interpreta su respuesta y aplica reglas deterministas de refinamiento. Ante un fallo de clasificación puede elegir la vía semántica.

Aquí, «adaptativo» se refiere a elegir entre los tres recorridos siguientes. No implica los ciclos de recuperación gobernados por un modelo juez que Kimothi describe como recuperación adaptativa.

| Tipo | Ejecución |
| --- | --- |
| `SEMANTICA` | `ServicioRecuperacionDocumental` selecciona pasajes de Qdrant. `ServicioConsultaDocumental` arma las citas y pide una respuesta mediante `ModeloLenguaje`. |
| `ESTRUCTURADA` | `ServicioConsultasEstructuradas` interpreta patrones, alias y comparaciones y consulta el repositorio. Incluye filtros, conteos, listados y datos individuales reconocidos por el código. No ejecuta SQL arbitrario generado por el LLM. |
| `ESTRUCTURADA_SEMANTICA` | Primero obtiene coincidencias en PostgreSQL y luego limita Qdrant a sus `idDocumento`. Combina datos estructurados y análisis documental. |

Preservar la diferencia entre un filtro que no pudo interpretarse y uno interpretado sin coincidencias. En el primer caso existe una alternativa semántica sin filtro; en el segundo se devuelve el resultado vacío y no se busca evidencia de otros luchadores. Una lista vacía en `ClienteQdrant.buscar` representa búsqueda sin restricción: el orquestador debe resolver previamente el caso sin coincidencias.

`ServicioConsultaDocumental` reconoce la respuesta completa «No hay información suficiente en los documentos proporcionados.» después de `trim()` y la devuelve con citas vacías, conservando el modo de recuperación. Para las demás respuestas, `ValidadorRespuestaDocumental` comprueba referencias por línea: descarta líneas sin referencias o con un identificador desconocido, y conserva las citas utilizadas. Si no queda una síntesis aceptable o la generación está vacía, el servicio devuelve pasajes recuperados. Si no hay fragmentos útiles, devuelve el mensaje de información insuficiente sin invocar al generador. Mantener pruebas de estas alternativas al cambiar prompts o respuestas; los errores de dependencias no son abstenciones.

La validación comprueba la existencia de referencias. La puntuación ordena pasajes según `tipo_puntuacion`. Las consultas estructuradas pueden devolver `citas: []`.

## Contratos HTTP y frontend

| Método y ruta del backend | Entrada o función |
| --- | --- |
| `GET /informacion` | Información del sistema y dominio. |
| `POST /inicializar` | Prepara la colección de Qdrant y el índice si el modo usa BM25. |
| `POST /subir-pdf` | Multipart con `archivo` e `idDocumento`. |
| `POST /ingerir-pdf` | Parámetros `rutaArchivo` e `idDocumento`; la ruta debe existir para el proceso Java. |
| `POST /consultar` | Recibe `pregunta` y `k`. Devuelve `respuesta`, `citas` y, para consultas documentales, `recuperacion`. |
| `GET /mcp/luchadores` y subrutas | Perfiles, búsqueda por identidad o nombre y filtros; comprobar las anotaciones de `ControladorRag` para cada ruta. |
| `GET /actuator/health` | Estado básico de Spring Boot. |

La pregunta es obligatoria y admite hasta 1000 caracteres. `k` debe estar entre 1 y 18 y vale 6 si se omite. El endpoint multipart exige un `idDocumento` no vacío de hasta 100 caracteres. No asumir que estas validaciones se aplican idénticamente a todos los puntos de entrada: `/ingerir-pdf` tiene su propio recorrido.

Mantener sincronizados los DTO Java, `frontend/src/tipos/index.ts` y `frontend/src/servicios/api.ts`. `Cita` incluye procedencia, `puntuacion`, `tipo_puntuacion` y `texto`.

`ManejadorGlobalExcepciones` devuelve `ErrorApi`: `marcaTiempo`, `estado`, `error`, `codigo`, `mensaje` y `ruta`. Distingue solicitudes inválidas (400), perfiles inexistentes (404), cargas demasiado grandes (413), fallos de dependencias o base de datos (503) y errores inesperados (500). Conservar la traducción a mensajes del cliente.

El frontend usa estado local y hooks de React:

- `Aplicacion.tsx` inicializa la colección y habilita carga y consulta cuando termina. Tras una carga, remonta la interfaz de consulta para actualizar su estado.
- `CargaPdf` valida el tipo de archivo y la identidad, propone un ID a partir del nombre y envía `FormData`. No fijar manualmente el `Content-Type` multipart.
- `InterfazConsulta` valida pregunta y `k`, y gestiona espera, error y resultado.
- `PanelRespuesta` enlaza las referencias a `ListaCitas`, que muestra texto y procedencia. Conservar estados accesibles y navegación a las fuentes.
- El cliente HTTP admite un `AbortSignal` opcional, pero `InterfazConsulta` no lo utiliza actualmente. No describir la cancelación como una capacidad ya implementada en la interfaz.

En desarrollo, `VITE_API_BASE_URL` tiene como alternativa `http://localhost:8080`; `vite.config.ts` no configura un proxy `/api`. Docker construye el frontend con `/api` y Nginx elimina ese prefijo al reenviar a `java-api:8080`. El prefijo no forma parte de las anotaciones del controlador Java.

## Configuración y despliegue local

- La configuración Java está en `backend/Java/src/main/resources/application.yml` y `PropiedadesRag`. Utilizar las propiedades y variables existentes para URLs, tiempos, CORS e ingesta.
- Qdrant usa inicialmente colección `docs_chunks`, 384 dimensiones, distancia `Cosine` y umbral 0.2. La inicialización comprueba dimensiones y distancia si la colección ya existe.
- `MODEL_NAME` selecciona el modelo vectorial; inicialmente es `sentence-transformers/all-MiniLM-L6-v2`. El Dockerfile Python usa PyTorch para CPU y precarga el modelo. El servicio expone `POST /generar-vectores`, recibe `textos`, devuelve `vectores` y normaliza las representaciones.
- Cambiar de modelo exige revisar dimensiones y reingesta. Dos modelos con igual dimensión no producen necesariamente vectores compatibles. No borrar colecciones automáticamente para resolver incompatibilidades.
- Ollama es el proveedor predeterminado y usa `llama3.1:8b-instruct-q4_K_M`. Si cambia el modelo, mantener consistentes la configuración Java, `OLLAMA_MODEL` y el comando de descarga de `ollama-init`.
- `RAG_PROVEEDOR_LLM=openai` usa Responses API para las tres operaciones del LLM. `docker-compose.openai.yml` selecciona ese proveedor, pasa `OPENAI_API_KEY` y `OPENAI_MODEL` solo a Java y excluye Ollama y su inicializador del arranque. La configuración y verificación se detallan en [HU-LLM-01](documentacion/historias/HU-LLM-01.md).
- `RAG_PROVEEDOR_LLM=gemini` usa Interactions API para las mismas operaciones. `docker-compose.gemini.yml` pasa `GEMINI_API_KEY` y `GEMINI_MODEL` solo a Java y arranca sin Ollama. Consultar el [inicio rápido con Gemini](README.md#usar-gemini).
- Compose publica frontend 5173, Java 8080, vectores 9000, Qdrant 6333/6334 y PostgreSQL 5432. En el modo local, publica Ollama 11434 y espera a que termine `ollama-init`. Los adaptadores generan respuestas sin streaming.
- El frontend se sirve con Nginx. Su límite de cuerpo de 25 MB no configura por sí mismo los límites multipart de Spring; revisar ambos si se cambia el tamaño admitido de las cargas.
- PostgreSQL usa `ddl-auto=update` en la configuración actual; no hay un sistema de migraciones versionadas en el repositorio. Contemplar los datos existentes al cambiar el modelo persistente.
- Los volúmenes `qdrant_storage`, `postgres_data` y `ollama_data` conservan índices, perfiles y modelos. No ejecutar `docker compose down -v` ni limpiar volúmenes como validación rutinaria.

## Dónde implementar cambios

| Cambio | Archivos o componentes a revisar |
| --- | --- |
| Estrategia o clasificación | `ServicioClasificacionConsultas`, `TipoConsulta`, `OrquestadorConsultas` y sus pruebas. |
| Filtro o comparación estructurada | `ServicioConsultasEstructuradas`, `RepositorioLuchadores`, fábricas de alias y clasificación si corresponde. |
| Atributo de un perfil | `Luchador`, extracción, normalizador, criterio de perfil, persistencia y contratos afectados. |
| Fragmentación o trazabilidad | `ServicioIngesta`, `ParametrosIngesta`, modelos de fragmentos, `ClienteQdrant` y `Cita`. |
| Generación o citas | `ServicioConsultaDocumental`, `ValidadorRespuestaDocumental`, modelos de resultado y presentación de citas en React. |
| Proveedor externo | Implementación del puerto correspondiente, DTO del proveedor y `ConfiguracionAdaptadores`. |
| Endpoint o error | `ControladorRag`, DTO públicos, `ManejadorGlobalExcepciones`, cliente y tipos TypeScript. |
| Ejecución o configuración | `application.yml`, `PropiedadesRag`, configuración Spring, Compose, Dockerfile y documentación relacionada. |

## Trabajo de implementación pendiente

Las prioridades siguientes son una propuesta inicial basada en lectura de código, revisable con el usuario. Las tareas siguen pendientes: documentarlas no significa que estén implementadas ni verificadas en ejecución. Abordar el objetivo de cada pedido; no ejecutar todo el plan automáticamente. Las reglas de conservación de esta guía protegen comportamientos ajenos a la tarea, no obligan a mantener los defectos que la tarea busque resolver.

Los motivos comprobados, componentes afectados y criterios de cierre están en el [plan detallado](documentacion/PLAN_DE_IMPLEMENTACION.md). Este índice evita cargar todos sus detalles en cada tarea.

| Prioridad / ID | Trabajo pendiente |
| --- | --- |
| P1 / IMP-01 | Recarga segura y concurrencia por documento. |
| P1 / IMP-02 | Resultado explícito y recuperación de ingestas parciales. |
| P1 / IMP-03 | Corregir filtros temporales y consultas con varios criterios. |
| P1 / IMP-04 | Evaluación reproducible del sistema completo. |
| P2 / IMP-05 | Política de actualización y procedencia de metadatos. |
| P2 / IMP-06 | Separar responsabilidades en los casos de uso. |
| P2 / IMP-07 | Presupuestos de contexto, recursos y tiempos. |
| P2 / IMP-08 | Completar el ciclo de documentos y unificar entradas. |
| P2 / IMP-09 | Contratos y disponibilidad del servicio vectorial. |
| P2 / IMP-10 | Pruebas de integración y automatización verificable. |
| P2 / IMP-11 | Trazas y mediciones por etapa. |
| P2 / IMP-12 | Migraciones y versiones reproducibles. |
| P3 / IMP-13 | Experimentos de recuperación, segmentación y citas. |
| P3 / IMP-14 | Preparar acceso externo si entra en alcance. |

Orden sugerido: proteger datos y hacer visibles los resultados parciales; corregir la interpretación estructurada; establecer la evaluación; después mejorar organización, operación y recuperación. El plan detallado indica dependencias y cómo dar cada tarea por terminada. Evitar convertir la separación en capas en una reescritura global: extraer contratos donde permitan probar y evolucionar un comportamiento concreto, manteniendo el monolito mientras sea suficiente.

## Comandos y validación

Ejecutar desde el directorio indicado; no utilizar los manifiestos o lockfiles de la carpeta académica superior.

| Directorio | Comando | Uso |
| --- | --- | --- |
| `backend/Java/` | `mvn test` | Pruebas Java. |
| `backend/Java/` | `mvn verify` | Pruebas, informe JaCoCo y umbrales de cobertura. |
| `backend/Java/` | `mvn spring-boot:run` | Backend local; necesita sus servicios externos. |
| `frontend/` | `npm ci` | Instalar desde `package-lock.json` cuando sea necesario. |
| `frontend/` | `npm run typecheck` | Tipos TypeScript; el build de Vite no sustituye este paso. |
| `frontend/` | `npm run lint` | ESLint. |
| `frontend/` | `npm run build` | Construir la aplicación. |
| `frontend/` | `npm run dev` | Desarrollo con Vite. |
| Raíz | `docker compose config --quiet` | Validar Compose sin iniciar servicios. |
| Raíz | `docker compose up -d --build` | Construir e iniciar; puede descargar imágenes y modelos. |
| Raíz | `docker compose ps` | Consultar el estado. |
| Raíz | `.\test-rag.ps1` | Comprobación básica con los servicios iniciados. |
| Raíz | `docker compose down` | Detener conservando los volúmenes. |

Las pruebas Java están en `backend/Java/src/test/java/com/rag/`, con JUnit 5 y Mockito. Surefire incluye `Prueba*.java`; conservar ese patrón. Hay pruebas unitarias de dominio, aplicación y adaptadores, pruebas del controlador con MockMvc y una prueba del contexto/configuración que excluye la persistencia real. No requieren instancias reales de los servicios externos.

Mockito está configurado con `mock-maker-subclass` en `backend/Java/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker`. No asumir soporte para simular clases finales o records; usar instancias reales de los modelos y validadores cuando corresponda.

Para cambios de comportamiento Java, ajustar o agregar pruebas relevantes y ejecutar `mvn verify`. JaCoCo exige al menos 90 % en instrucciones, líneas, ramas, complejidad, métodos y clases, y genera `backend/Java/target/site/jacoco/index.html`. No bajar umbrales para hacer pasar un cambio. El Dockerfile Java usa `-DskipTests`: construir la imagen no sustituye las pruebas.

Para cambios del frontend, ejecutar tipos, lint y build. No hay un script `npm test`, una suite Python propia ni una suite completa de extremo a extremo configurados. Si se necesita validación adicional, elegirla según el comportamiento cambiado y explicar su alcance.

`test-rag.ps1` comprueba servicios, inicializa Qdrant, genera un vector y realiza una consulta. Captura errores e imprime mensajes sin garantizar un código de salida fallido; revisar su salida. No carga el corpus ni demuestra la calidad de las respuestas.

Para cambios exclusivamente documentales, comprobar rutas, comandos, consistencia y formato. No instalar dependencias ni levantar servicios solamente para verificar Markdown. Seguir `.gitattributes`: Markdown y código con LF; PowerShell con CRLF.

## Límites y documentación del trabajo

- El modo documental es vectorial por defecto. BM25 y la fusión RRF están implementados. Su evaluación sobre el corpus y el reordenamiento quedan pendientes.
- `/mcp/luchadores` son rutas REST; no implementan Model Context Protocol.
- No hay OCR en el flujo de PDFBox: no prometer extracción de PDF escaneados sin texto.
- Ingesta y consulta son sincrónicas. No hay trabajos en segundo plano ni streaming de respuestas en el flujo actual.
- La API no implementa autenticación ni autorización. Describir sus capacidades conforme al prototipo existente.
- La clasificación, la normalización y las citas reducen ciertos errores, pero no prueban ausencia de alucinaciones ni corrección semántica de cada afirmación.
- No atribuir al sistema capacidades para cualquier dominio: modelos de datos, reglas, filtros y ejemplos están especializados en MMA.
- Mantener coherentes `README.md`, `documentacion/ARQUITECTURA_Y_FUNCIONAMIENTO.md`, documentación académica y código cuando cambien flujos, contratos o limitaciones.
- No inventar métricas, bibliografía, tiempos ni experimentos. Diferenciar implementación, observación respaldada y trabajo futuro. Los valores predeterminados no constituyen configuraciones óptimas demostradas.
- No regenerar ni reemplazar memorias, presentaciones o corpus por encontrar archivos de nombres similares. Identificar el documento correcto dentro del alcance de la tarea.
