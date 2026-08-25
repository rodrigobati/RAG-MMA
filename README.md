# Sistema RAG de luchadores de MMA/UFC

Este proyecto implementa un sistema de generación aumentada por recuperación (RAG) especializado en perfiles de luchadores de MMA y UFC. Su objetivo es recibir documentos PDF con información de luchadores y responder preguntas en español usando únicamente los datos incorporados al sistema.

Cada PDF se conserva de dos maneras complementarias:

- Como fragmentos documentales vectorizados en Qdrant, para encontrar pasajes relacionados por significado y generar respuestas respaldadas por citas.
- Como un perfil estructurado en PostgreSQL, para resolver filtros, conteos y comparaciones sobre datos concretos, como nacionalidad, categoría de peso, estilo de pelea, récord o condición de campeón.

La recuperación documental actual utiliza vectores semánticos. La búsqueda BM25 todavía no forma parte del flujo implementado.

## Qué hace el sistema

El sistema permite:

- Inicializar la colección vectorial de Qdrant.
- Ingerir un PDF desde una ruta accesible para la API.
- Subir un PDF mediante una petición multipart.
- Extraer el texto página por página.
- Dividir el texto en fragmentos solapados.
- Generar vectores semánticos para los fragmentos.
- Guardar los vectores, el texto y sus datos de procedencia en Qdrant.
- Extraer del documento un perfil estructurado del luchador.
- Normalizar y validar ese perfil antes de guardarlo en PostgreSQL.
- Clasificar preguntas para elegir la estrategia de consulta apropiada.
- Responder preguntas documentales con evidencia y citas.
- Resolver consultas estructuradas sobre los luchadores almacenados.
- Usar primero filtros estructurados y después analizar solamente los documentos coincidentes cuando una pregunta necesita ambas operaciones.

El sistema no usa información general del modelo como fuente válida para las respuestas documentales. `ServicioConsultaDocumental` le indica al modelo que responda únicamente con el contexto recuperado y valida las referencias que aparecen en la respuesta.

## Componentes en ejecución

| Componente | Responsabilidad | Puerto |
| --- | --- | ---: |
| Interfaz web con React, TypeScript y Nginx | Permite inicializar, subir perfiles y consultar el sistema desde el navegador | 5173 |
| API Java con Spring Boot | Expone la API y coordina la ingesta, persistencia y resolución de consultas | 8080 |
| Servicio de vectores con FastAPI | Genera vectores normalizados con `sentence-transformers/all-MiniLM-L6-v2` | 9000 |
| PostgreSQL | Conserva los perfiles estructurados de los luchadores | 5432 |
| Qdrant | Conserva y recupera los fragmentos documentales vectorizados | 6333 y 6334 |
| Ollama | Ejecuta localmente `llama3.1:8b-instruct-q4_K_M` | 11434 |

La interfaz web, el backend y todos los servicios auxiliares pertenecen a este mismo repositorio. `docker-compose.yml` inicia el conjunto completo. Nginx publica el frontend y redirige las peticiones `/api` hacia `java-api` dentro de la red de Docker.

## Flujo de ingesta

La ingesta comienza en `ControladorRag` y termina con información relacionada en Qdrant y PostgreSQL.

1. `ControladorRag` recibe una ruta o un archivo PDF y valida el `idDocumento`.
2. `ServicioIngesta` abre el PDF con PDFBox y extrae el texto de cada página.
3. Antes de guardar una nueva versión, `ServicioIngesta` solicita a `AlmacenDocumental` que elimine los fragmentos anteriores que tengan el mismo `idDocumento`.
4. `ServicioIngesta` divide cada página en fragmentos de tamaño configurable y conserva un solapamiento entre fragmentos consecutivos.
5. Los fragmentos se agrupan en lotes y se envían mediante el puerto `GeneradorVectores`.
6. `ClienteVectoresSemanticos` adapta la petición al servicio Python, que genera un vector normalizado por texto.
7. `ServicioIngesta` reúne cada vector y sus datos documentales en un `FragmentoVectorizado`. `ClienteQdrant`, implementación actual de `AlmacenDocumental`, lo traduce al formato de Qdrant y obtiene un identificador determinista a partir de `idDocumento`, página e índice del fragmento.
8. `ServicioExtraccionMetadatos` envía el texto completo a `ModeloLenguaje` para obtener una representación estructurada del luchador.
9. `NormalizadorMetadatosLuchador`, las fábricas de tipos y `CriterioPerfilLuchador` normalizan los valores, comprueban su respaldo en el documento y verifican que el resultado sea un perfil válido.
10. `RepositorioLuchadores` crea o actualiza el luchador en PostgreSQL usando `idDocumento` como identidad documental.

La carga útil de cada fragmento en Qdrant contiene:

| Campo | Contenido |
| --- | --- |
| `doc_id` | Identificador estable del documento y del luchador |
| `source_name` | Nombre del archivo de origen |
| `page` | Página del PDF |
| `chunk_index` | Posición del fragmento dentro del documento |
| `char_start` | Posición inicial del fragmento en el texto de la página |
| `char_end` | Posición final del fragmento |
| `text` | Texto original recuperable |

## Flujo de consulta

Todas las preguntas enviadas a `POST /consultar` pasan por `OrquestadorConsultas`.

1. `SolicitudConsulta` valida que la pregunta no esté vacía, que no supere 1000 caracteres y que `k`, si está presente, esté entre 1 y 15. Cuando se omite `k`, se recuperan hasta 6 fragmentos.
2. `ServicioClasificacionConsultas` clasifica la intención. Para ello consulta al modelo de lenguaje, interpreta su respuesta y aplica correcciones deterministas cuando reconoce señales claras en la pregunta.
3. `OrquestadorConsultas` ejecuta una de las siguientes estrategias.

### Consulta semántica

Se utiliza para preguntas cuyo contenido debe buscarse en el texto libre de los perfiles, por ejemplo fortalezas, debilidades o descripciones técnicas.

1. `ServicioConsultaDocumental` solicita el vector de la pregunta a `GeneradorVectores`.
2. `ServicioConsultaDocumental` solicita a `AlmacenDocumental` hasta `k` fragmentos. `ClienteQdrant` ejecuta la búsqueda y convierte la respuesta externa en objetos `FragmentoRecuperado`.
3. El servicio construye un contexto donde cada fragmento recibe un identificador como `[C1]`.
4. `ModeloLenguaje` genera una respuesta en español limitada a ese contexto.
5. El servicio conserva solamente las citas realmente mencionadas. Si el modelo responde con contenido pero omite las referencias, adjunta los fragmentos recuperados como fuentes disponibles.

### Consulta estructurada

Se utiliza cuando la respuesta puede obtenerse directamente de PostgreSQL, por ejemplo “¿cuántos campeones hay?”, “luchadores georgianos” o “peleadores con más de 20 victorias?”.

`ServicioConsultasEstructuradas` interpreta filtros, comparaciones, conteos y campos individuales; consulta `RepositorioLuchadores` y construye la respuesta sin invocar la recuperación documental. Por este motivo, una respuesta puramente estructurada no contiene citas documentales.

### Consulta estructurada con análisis documental

Se utiliza cuando una pregunta primero necesita seleccionar luchadores mediante datos estructurados y luego analizar sus documentos. Por ejemplo, se puede filtrar por categoría de peso y después preguntar por las fortalezas técnicas de los luchadores encontrados.

1. `ServicioConsultasEstructuradas` obtiene los luchadores coincidentes y sus `idDocumento`.
2. `ServicioConsultaDocumental` envía esos identificadores como filtro a Qdrant.
3. La recuperación vectorial queda limitada a los documentos seleccionados.
4. `OrquestadorConsultas` combina el resultado estructurado con el análisis documental y sus citas.

Si la parte estructurada no puede interpretarse, el orquestador permite continuar con una consulta semántica sin filtro. Si la consulta se interpreta pero no encuentra luchadores, devuelve el resultado estructurado sin realizar una búsqueda documental innecesaria.

## Organización del backend

El backend se encuentra en `backend/Java/src/main/java/com/rag`. Los paquetes separan reglas de negocio, casos de uso, entrada HTTP, comunicación externa y configuración. `AplicacionRag` es el punto de arranque de Spring Boot.

```text
com.rag
|-- aplicacion
|   |-- fabrica
|   |-- modelo
|   `-- puerto
|-- configuracion
|-- dominio
|-- dto
|-- error
|-- infraestructura
|   |-- ollama
|   `-- vectores
|-- presentacion
`-- repositorio
```

### Capa de dominio

El paquete `com.rag.dominio` contiene los conceptos y reglas centrales del problema. No contiene decisiones sobre prompts, HTTP ni selección de una base de datos externa.

| Clase | Responsabilidad |
| --- | --- |
| `Luchador` | Entidad principal. Representa la identidad documental, datos personales, atributos físicos, categoría, guardia, estilos, récord, debut, título, ranking y notas. También permite actualizar sus objetos de valor y su récord manteniendo una interfaz de dominio en español. |
| `RecordCombates` | Objeto de valor del récord. Rechaza cantidades negativas, impide que el desglose de victorias supere el total, normaliza valores y calcula totales. |
| `CategoriaPeso` | Objeto de valor inmutable para una categoría de peso ya validada. |
| `Guardia` | Objeto de valor inmutable para la guardia de pelea. |
| `EstiloPelea` | Objeto de valor inmutable para un estilo de pelea. |
| `CriterioPerfilLuchador` | Especifica cuándo una extracción tiene información suficiente para considerarse un perfil de luchador. Exige un nombre y una cantidad mínima de señales propias de MMA. |

Los tipos `CategoriaPeso`, `Guardia` y `EstiloPelea` no son enumerados. Las instancias canónicas se construyen desde fábricas de la capa de aplicación, lo que permite reconocer alias sin trasladar detalles de interpretación textual al dominio.

### Capa de aplicación

El paquete `com.rag.aplicacion` implementa los casos de uso y coordina el dominio con los puertos y adaptadores disponibles.

| Clase | Responsabilidad |
| --- | --- |
| `ServicioIngesta` | Ejecuta la ingesta del PDF: extracción por página, fragmentación, procesamiento por lotes, generación de vectores, persistencia documental y extracción de metadatos. |
| `ServicioExtraccionMetadatos` | Construye la instrucción de extracción, interpreta el JSON producido por el modelo, aplica una alternativa para el nombre cuando es necesario y guarda un perfil válido. |
| `NormalizadorMetadatosLuchador` | Canoniza valores y descarta información que no esté respaldada o sea inconsistente con el documento. También normaliza rangos, fechas, título, ranking, récord y notas. |
| `ServicioClasificacionConsultas` | Determina qué estrategia necesita una pregunta. Combina clasificación mediante el modelo con reglas deterministas de refinamiento y recuperación ante respuestas inválidas. |
| `OrquestadorConsultas` | Es el punto de entrada del caso de uso de consulta. Ejecuta la estrategia clasificada y combina resultados cuando corresponde. |
| `ServicioConsultasEstructuradas` | Interpreta consultas en lenguaje natural sobre campos conocidos y las traduce a operaciones sobre `RepositorioLuchadores`. |
| `ServicioConsultaDocumental` | Genera el vector de consulta, recupera fragmentos, arma el contexto, solicita una respuesta fundada al modelo y selecciona las citas válidas. |

#### Fábricas

El paquete `com.rag.aplicacion.fabrica` concentra la creación de objetos de valor a partir de texto externo.

| Clase | Responsabilidad |
| --- | --- |
| `FabricaCategoriaPeso` | Reconoce nombres y alias de categorías y devuelve la representación canónica correspondiente. |
| `FabricaGuardia` | Reconoce variantes textuales de guardias y construye un objeto `Guardia`. |
| `FabricaEstilosPelea` | Reconoce estilos, comprueba su presencia en el documento y construye el conjunto de objetos `EstiloPelea`. |

#### Puertos

El paquete `com.rag.aplicacion.puerto` define contratos que la aplicación necesita sin exponer el protocolo de un proveedor concreto.

| Interfaz | Responsabilidad | Implementación actual |
| --- | --- | --- |
| `GeneradorVectores` | Generar un vector o un lote de vectores a partir de texto | `ClienteVectoresSemanticos` |
| `ModeloLenguaje` | Generar una respuesta textual a partir de una instrucción | `ClienteOllama` |
| `AlmacenDocumental` | Inicializar, guardar, eliminar y recuperar fragmentos documentales sin exponer el proveedor ni su formato | `ClienteQdrant` |

#### Modelos de aplicación

El paquete `com.rag.aplicacion.modelo` transporta resultados y parámetros entre casos de uso.

| Tipo | Responsabilidad |
| --- | --- |
| `TipoConsulta` | Enumera `SEMANTICA`, `ESTRUCTURADA` y `ESTRUCTURADA_SEMANTICA`, nombres internos de las tres decisiones del clasificador. |
| `ClasificacionConsulta` | Contiene el tipo elegido, el razonamiento y la confianza de la clasificación. |
| `ParametrosIngesta` | Agrupa y valida tamaño de lote, tamaño de fragmento y solapamiento. |
| `RespuestaGenerada` | Representa la respuesta del modelo sin depender del formato de Ollama. |
| `ResultadoConsultaEstructurada` | Devuelve texto, documentos coincidentes e indicación de si la pregunta pudo interpretarse. |
| `FragmentoDocumental` | Conserva el texto y su ubicación dentro del documento antes de asociarlo con un vector. |
| `FragmentoVectorizado` | Agrupa un fragmento documental con el vector que debe almacenarse. |
| `FragmentoRecuperado` | Representa un resultado de recuperación y sus datos de procedencia sin depender del JSON de Qdrant. |

### Capa de presentación

El paquete `com.rag.presentacion` contiene la entrada HTTP.

`ControladorRag` define los endpoints, valida datos sencillos de entrada, administra el archivo temporal de una subida y delega los casos de uso. También expone consultas directas de los perfiles estructurados bajo `/mcp/luchadores`.

Las reglas de negocio no deben agregarse al controlador. Una nueva operación HTTP se declara aquí, pero su comportamiento debe delegarse a la capa de aplicación o al repositorio que corresponda.

### DTO de la API

El paquete `com.rag.dto` define el contrato público de consulta.

| Tipo | Responsabilidad |
| --- | --- |
| `SolicitudConsulta` | Recibe `pregunta` y el límite opcional `k`, con sus restricciones de validación. |
| `RespuestaConsulta` | Devuelve el texto de la respuesta y una lista inmutable de citas. |
| `Cita` | Identifica la fuente, documento, página, fragmento, posiciones, puntuación y texto que respaldan una respuesta. |

Estos DTO pertenecen a la API. Los DTO específicos de Ollama y del servicio de vectores se mantienen dentro de infraestructura porque representan protocolos externos, no conceptos del dominio ni contratos públicos del sistema.

### Capa de repositorio

El paquete `com.rag.repositorio` contiene `RepositorioLuchadores`, una interfaz de Spring Data JPA para persistir y consultar `Luchador`.

Además de las operaciones básicas, ofrece búsquedas por:

- `idDocumento` y nombre parcial.
- Nacionalidad, categoría de peso y estilo de pelea.
- Presencia o ausencia de título.
- Fechas de nacimiento y debut en UFC.
- Victorias, derrotas y cantidad total de combates.
- Ranking y altura.

Cuando una consulta estructurada necesita una condición que todavía no existe, la operación de acceso a datos se incorpora aquí y la interpretación de la pregunta se modifica en `ServicioConsultasEstructuradas`.

### Capa de infraestructura

El paquete `com.rag.infraestructura` contiene los adaptadores para servicios externos.

| Clase | Responsabilidad |
| --- | --- |
| `ClienteHttp` | Centraliza peticiones JSON con OkHttp, serialización con Jackson y traducción de fallos externos a `ExcepcionServicioExterno`. |
| `ClienteQdrant` | Implementa `AlmacenDocumental`, traduce los modelos de aplicación al protocolo de Qdrant y convierte sus resultados en `FragmentoRecuperado`. |
| `ClienteVectoresSemanticos` | Implementa `GeneradorVectores` y adapta las peticiones y respuestas del servicio Python. |
| `ClienteOllama` | Implementa `ModeloLenguaje` y adapta la generación de Ollama al modelo interno `RespuestaGenerada`. |
| `SolicitudOllama` y `RespuestaOllama` | Representan exclusivamente el protocolo HTTP de Ollama. |
| `SolicitudVectores` y `RespuestaVectores` | Representan exclusivamente el protocolo HTTP del servicio de vectores. |

El servicio Python se encuentra en `backend/rag/servicios/servicio-vectores/servicio.py`. Expone `POST /generar-vectores`, recibe una lista `textos` y devuelve una lista `vectores`. El modelo actual produce vectores de 384 dimensiones y los normaliza antes de devolverlos.

La imagen instala PyTorch desde el índice oficial para CPU porque el entorno no requiere CUDA. Las dependencias Python están fijadas en `backend/rag/servicios/servicio-vectores/requirements.txt` y la versión de PyTorch se fija en el Dockerfile. Esto reduce el riesgo de incorporar versiones incompatibles o bibliotecas de GPU innecesarias durante una reconstrucción.

### Capa de configuración

El paquete `com.rag.configuracion` es el lugar donde se ensamblan dependencias y se traducen propiedades externas a objetos configurados.

| Clase | Responsabilidad |
| --- | --- |
| `ConfiguracionPropiedades` | Habilita la carga de las propiedades tipadas del sistema. |
| `PropiedadesRag` | Agrupa y valida la configuración de Qdrant, vectores, Ollama, HTTP, CORS e ingesta. |
| `ConfiguracionHttp` | Construye `OkHttpClient` con los tiempos configurados y crea `ClienteHttp`. |
| `ConfiguracionAdaptadores` | Construye los clientes de Qdrant, vectores y Ollama, y los conecta con sus propiedades. |
| `ConfiguracionIngesta` | Convierte propiedades externas en el objeto validado `ParametrosIngesta`. |
| `ConfiguracionDominio` | Publica `CriterioPerfilLuchador` como dependencia administrada por Spring. |
| `ConfiguracionWeb` | Configura los orígenes permitidos por CORS. |

`application.yml` contiene los valores predeterminados. `docker-compose.yml` los reemplaza con direcciones válidas dentro de la red de contenedores.

### Manejo de errores

El paquete `com.rag.error` mantiene una respuesta uniforme para los fallos de la API.

| Clase | Responsabilidad |
| --- | --- |
| `ErrorApi` | Contrato de error con marca de tiempo, estado HTTP, descripción, código interno, mensaje y ruta. |
| `ExcepcionServicioExterno` | Identifica fallos al comunicarse con Qdrant, Ollama o el servicio de vectores. |
| `ExcepcionRecursoNoEncontrado` | Representa la ausencia de un recurso solicitado. |
| `ManejadorGlobalExcepciones` | Traduce validaciones, recursos ausentes, archivos grandes, dependencias, base de datos y errores inesperados a respuestas HTTP coherentes. |

Las respuestas principales son 400 para solicitudes inválidas, 404 para recursos inexistentes, 413 para archivos demasiado grandes, 503 para dependencias o base de datos no disponibles y 500 para errores no controlados.

## Dónde realizar cada cambio

| Necesidad | Punto principal de modificación | Archivos relacionados |
| --- | --- | --- |
| Cambiar cómo se decide el tipo de pregunta | `ServicioClasificacionConsultas` | `TipoConsulta`, `ClasificacionConsulta`, `OrquestadorConsultas` |
| Agregar una nueva estrategia de consulta | `OrquestadorConsultas` | Clasificador, modelo de tipo y nuevo servicio de aplicación |
| Incorporar un filtro o comparación estructurada | `ServicioConsultasEstructuradas` | `RepositorioLuchadores` si hace falta una nueva consulta de datos |
| Agregar un atributo del luchador | `Luchador` | Migración o esquema JPA, extracción, normalizador, repositorio, respuestas y pruebas |
| Cambiar las reglas del récord | `RecordCombates` | `Luchador`, normalizador y extracción |
| Cambiar qué se considera un perfil válido | `CriterioPerfilLuchador` | `ServicioExtraccionMetadatos` |
| Agregar categorías, guardias, estilos o alias reconocidos | Fábrica correspondiente | Objeto de valor y `NormalizadorMetadatosLuchador` |
| Cambiar el prompt o el JSON de extracción | `ServicioExtraccionMetadatos` | `NormalizadorMetadatosLuchador` y DTO externo si cambia el proveedor |
| Cambiar las comprobaciones de respaldo documental | `NormalizadorMetadatosLuchador` | Fábricas y objetos de dominio |
| Cambiar fragmentación, solapamiento o lotes | `ServicioIngesta` | `ParametrosIngesta`, `PropiedadesRag` y `application.yml` |
| Cambiar el modelo de vectores | Variables `MODEL_NAME` y `QDRANT_DIMENSIONES` | `docker-compose.yml`, configuración de Qdrant y migración de la colección existente |
| Sustituir el proveedor de vectores | Nueva implementación de `GeneradorVectores` | DTO de infraestructura y `ConfiguracionAdaptadores` |
| Sustituir Qdrant por otro almacén documental | Nueva implementación de `AlmacenDocumental` | `ConfiguracionAdaptadores`; los casos de uso no deberían cambiar |
| Cambiar colección, carga útil, umbral o protocolo de búsqueda vectorial | `ClienteQdrant` | `PropiedadesRag` y `application.yml` |
| Cambiar el contexto, prompt de respuesta o política de citas | `ServicioConsultaDocumental` | `Cita` y `RespuestaConsulta` |
| Sustituir Ollama por otro proveedor | Nueva implementación de `ModeloLenguaje` | DTO del proveedor y `ConfiguracionAdaptadores` |
| Cambiar endpoint o formato público | `ControladorRag` | DTO de entrada/salida y `ManejadorGlobalExcepciones` |
| Cambiar URL, tiempos HTTP, CORS o parámetros de ingesta | `application.yml` y `PropiedadesRag` | Clase de configuración específica y `docker-compose.yml` |
| Cambiar traducción de errores a HTTP | `ManejadorGlobalExcepciones` | `ErrorApi` y excepciones específicas |

Todo cambio de comportamiento debe acompañarse con una prueba en el paquete equivalente de `backend/Java/src/test/java/com/rag`. Las pruebas usan el prefijo `Prueba`, requerido por la configuración de Maven Surefire.

## API HTTP

### Endpoints principales

| Método | Ruta | Uso |
| --- | --- | --- |
| `GET` | `/informacion` | Informa el nombre del sistema, el dominio y el tipo de documento aceptado |
| `POST` | `/inicializar` | Asegura la existencia de la colección configurada en Qdrant |
| `POST` | `/ingerir-pdf` | Ingiere un PDF cuya ruta sea accesible desde el proceso Java |
| `POST` | `/subir-pdf` | Recibe e ingiere un PDF multipart |
| `POST` | `/consultar` | Resuelve una pregunta y devuelve respuesta con citas cuando corresponda |
| `GET` | `/actuator/health` | Informa el estado básico de la API |

### Endpoints de luchadores estructurados

| Método | Ruta | Uso |
| --- | --- | --- |
| `GET` | `/mcp/luchadores` | Lista todos los luchadores |
| `GET` | `/mcp/luchadores/{idDocumento}` | Busca un luchador por identificador documental |
| `GET` | `/mcp/luchadores/nacionalidad/{nacionalidad}` | Filtra por nacionalidad |
| `GET` | `/mcp/luchadores/categoria-peso/{categoriaPeso}` | Filtra por categoría de peso |
| `GET` | `/mcp/luchadores/estilo/{estilo}` | Filtra por estilo de pelea |
| `GET` | `/mcp/luchadores/campeones` | Lista los luchadores con título |
| `GET` | `/mcp/luchadores/nacidos-despues/{anio}` | Filtra por año de nacimiento |
| `GET` | `/mcp/luchadores/buscar?nombre=...` | Busca por coincidencia parcial de nombre |

### Ejemplos

Inicializar Qdrant:

```powershell
curl.exe -X POST http://localhost:8080/inicializar
```

Ingerir una ruta disponible dentro del contenedor de la API:

```powershell
curl.exe -X POST "http://localhost:8080/ingerir-pdf?rutaArchivo=/ruta/al/perfil.pdf&idDocumento=ilia-topuria"
```

Para usar `/ingerir-pdf` con Docker, el archivo debe existir dentro del contenedor o estar montado como volumen. Para un archivo del equipo anfitrión normalmente conviene usar `/subir-pdf`:

```powershell
curl.exe -X POST http://localhost:8080/subir-pdf `
  -F "archivo=@perfil.pdf" `
  -F "idDocumento=ilia-topuria"
```

Hacer una consulta:

```powershell
curl.exe -X POST http://localhost:8080/consultar `
  -H "Content-Type: application/json" `
  -d '{"pregunta":"¿Cuáles son las fortalezas técnicas de Ilia Topuria?","k":5}'
```

Ejemplo simplificado de respuesta documental:

```json
{
  "respuesta": "El luchador combina presión y boxeo preciso [C1].",
  "citas": [
    {
      "id": "C1",
      "localizador": "ilia-topuria:p2:f3",
      "id_documento": "ilia-topuria",
      "nombre_fuente": "perfil.pdf",
      "pagina": 2,
      "indice_fragmento": 3,
      "caracter_inicio": 1200,
      "caracter_fin": 1800,
      "puntuacion": 0.73,
      "texto": "..."
    }
  ]
}
```

Consultar datos estructurados:

```powershell
curl.exe http://localhost:8080/mcp/luchadores
curl.exe http://localhost:8080/mcp/luchadores/ilia-topuria
curl.exe http://localhost:8080/mcp/luchadores/nacionalidad/Georgia
curl.exe http://localhost:8080/mcp/luchadores/campeones
curl.exe "http://localhost:8080/mcp/luchadores/buscar?nombre=Topuria"
```

## Configuración

Los valores predeterminados de la API se encuentran en `backend/Java/src/main/resources/application.yml` y pueden reemplazarse mediante variables de entorno. El servicio Python obtiene el modelo vectorial desde `MODEL_NAME`.

| Variable | Valor predeterminado | Uso |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/rag_fighters` | Conexión a PostgreSQL |
| `SPRING_DATASOURCE_USERNAME` | `rag_user` | Usuario de PostgreSQL |
| `SPRING_DATASOURCE_PASSWORD` | `rag_password` | Contraseña de PostgreSQL |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | `update` | Administración del esquema JPA |
| `QDRANT_HOST` | `http://localhost:6333` | URL de Qdrant |
| `QDRANT_COLECCION` | `docs_chunks` | Colección vectorial |
| `QDRANT_DIMENSIONES` | `384` | Dimensiones de los vectores |
| `QDRANT_DISTANCIA` | `Cosine` | Función de distancia |
| `QDRANT_UMBRAL_PUNTUACION` | `0.2` | Puntaje mínimo de recuperación |
| `MODEL_NAME` | `sentence-transformers/all-MiniLM-L6-v2` | Modelo utilizado para generar vectores |
| `URL_VECTORES` | `http://localhost:9000/generar-vectores` | Endpoint del generador de vectores |
| `OLLAMA_URL` | `http://localhost:11434/api/generate` | Endpoint del modelo de lenguaje |
| `OLLAMA_MODEL` | `llama3.1:8b-instruct-q4_K_M` | Modelo utilizado por Ollama |
| `HTTP_TIEMPO_CONEXION` | `30s` | Tiempo máximo de conexión |
| `HTTP_TIEMPO_LECTURA` | `120s` | Tiempo máximo de lectura |
| `HTTP_TIEMPO_ESCRITURA` | `30s` | Tiempo máximo de escritura |
| `CORS_ORIGENES` | `http://localhost:5173` | Orígenes permitidos, separados según el formato de Spring |
| `INGESTA_TAMANIO_LOTE` | `8` | Fragmentos enviados juntos al servicio vectorial |
| `INGESTA_TAMANIO_FRAGMENTO` | `600` | Tamaño objetivo del fragmento en caracteres |
| `INGESTA_SOLAPAMIENTO` | `50` | Caracteres compartidos entre fragmentos consecutivos |

El solapamiento debe ser menor que el tamaño del fragmento. Si se cambia el modelo de vectores, `MODEL_NAME` debe pasarse tanto a la construcción de la imagen como al contenedor y `QDRANT_DIMENSIONES` debe coincidir con la dimensión real producida por el modelo. `docker-compose.yml` utiliza el mismo `MODEL_NAME` en ambos lugares.

Durante la inicialización, la API comprueba las dimensiones y la función de distancia de una colección existente. Si no coinciden con la configuración actual, el proceso falla con un mensaje explícito y conserva los datos. Para adoptar otra dimensión se debe migrar la colección, configurar otro valor de `QDRANT_COLECCION` o eliminar deliberadamente el volumen anterior si sus datos ya no son necesarios.

## Inicio rápido con Docker

### Requisitos

- Docker con el complemento Docker Compose.
- Al menos 8 GB de memoria disponible.
- Espacio para las imágenes, las bases y el modelo de Ollama.

Desde la raíz de `RAG-MMA-UFC`:

```powershell
docker compose up -d --build
```

En el primer arranque, `ollama-init` descarga el modelo configurado. La API espera a que el servicio de vectores, PostgreSQL y Ollama estén saludables y a que esa descarga termine.

Comprobar el estado:

```powershell
docker compose ps
curl.exe http://localhost:8080/actuator/health
```

La interfaz queda disponible en `http://localhost:5173` y la API continúa accesible directamente en `http://localhost:8080`.

Consultar registros:

```powershell
docker compose logs -f java-api
docker compose logs -f frontend
docker compose logs -f servicio-vectores
docker compose logs -f ollama
docker compose logs -f postgres
docker compose logs -f qdrant
```

Detener el sistema sin borrar datos:

```powershell
docker compose down
```

`docker compose down -v` también elimina los volúmenes `qdrant_storage`, `postgres_data` y `ollama_data`. Esto borra los documentos vectorizados, los perfiles estructurados y el modelo descargado.

## Desarrollo local

Para ejecutar componentes fuera de Docker se necesitan Qdrant, PostgreSQL y Ollama accesibles en las direcciones de `application.yml`.

### Servicio de vectores

Desde la raíz del repositorio:

```powershell
cd backend/rag/servicios/servicio-vectores
$env:MODEL_NAME = "sentence-transformers/all-MiniLM-L6-v2"
pip install --index-url https://download.pytorch.org/whl/cpu torch==2.5.1
pip install -r requirements.txt
uvicorn servicio:aplicacion --host 0.0.0.0 --port 9000
```

### API Java

Desde la raíz del repositorio:

```powershell
cd backend/Java
mvn spring-boot:run
```

### Interfaz web

Para ejecutar la interfaz en modo de desarrollo, desde la raíz del repositorio:

```powershell
cd frontend
npm ci
npm run dev
```

En modo de desarrollo usa `http://localhost:8080` como API predeterminada. Se puede reemplazar mediante `VITE_API_BASE_URL`.

## Pruebas y cobertura

Desde `RAG-MMA-UFC/backend/Java`:

```powershell
mvn test
```

Para ejecutar las pruebas, generar el informe JaCoCo y comprobar los umbrales:

```powershell
mvn verify
```

La construcción exige al menos 90 % de cobertura para instrucciones, líneas, ramas, complejidad, métodos y clases. El informe HTML se genera en:

```text
backend/Java/target/site/jacoco/index.html
```

Las pruebas están organizadas en el mismo paquete que la unidad probada:

- `aplicacion`: ingesta, clasificación, orquestación, consultas, extracción, normalización y fábricas.
- `dominio`: entidades, objetos de valor y reglas.
- `infraestructura`: clientes HTTP, Qdrant, vectores y Ollama.
- `configuracion`: ensamblado y validación de propiedades.
- `presentacion`: contrato y comportamiento del controlador.

## Estructura de archivos relevante

```text
RAG-MMA-UFC/
|-- backend/
|   |-- Java/
|   |   |-- src/main/java/com/rag/
|   |   |-- src/main/resources/application.yml
|   |   |-- src/test/java/com/rag/
|   |   |-- Dockerfile
|   |   `-- pom.xml
|   `-- rag/servicios/servicio-vectores/
|       |-- requirements.txt
|       |-- servicio.py
|       `-- Dockerfile
|-- frontend/
|   |-- src/
|   |-- Dockerfile
|   |-- nginx.conf
|   `-- package.json
|-- documentacion/
|-- documentos-rag/
|-- presentacion/
|-- bitacoras/
|-- docker-compose.yml
|-- test-rag.ps1
`-- README.md
```
