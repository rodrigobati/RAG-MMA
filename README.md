# Sistema RAG de luchadores de MMA

Este proyecto implementa un sistema de generación aumentada por recuperación (RAG) especializado en perfiles técnicos y competitivos de luchadores de MMA. Recibe documentos PDF y responde preguntas en castellano utilizando la información incorporada.

Una ingesta completa conserva cada perfil de dos maneras:

- Como fragmentos vectorizados en Qdrant, utilizados para recuperar pasajes y generar respuestas documentales con citas.
- Como un perfil estructurado en PostgreSQL, utilizado para filtros, conteos y comparaciones sobre nacionalidad, categoría, estilo, récord, ranking o título.

`idDocumento` relaciona ambas representaciones.

La explicación completa de capas, clases, decisiones y flujos internos se encuentra en [Arquitectura y funcionamiento](documentacion/ARQUITECTURA_Y_FUNCIONAMIENTO.md).

## Estado actual

El sistema permite:

- Cargar perfiles en formato PDF.
- Extraer y fragmentar el texto página por página.
- Generar vectores semánticos con `sentence-transformers`.
- Guardar y recuperar fragmentos mediante Qdrant.
- Extraer metadatos con el proveedor de lenguaje seleccionado y guardarlos en PostgreSQL.
- Resolver consultas documentales, estructuradas y estructuradas con análisis documental.
- Generar respuestas con referencias al documento de origen.
- Utilizar una interfaz web para cargar perfiles, consultar y revisar citas.

Limitaciones principales:

- La búsqueda vectorial es la opción predeterminada. Los modos BM25 e híbrido están disponibles para evaluación en el corpus.
- La validación comprueba que los identificadores de cita existan, pero no demuestra automáticamente que cada cita respalde semánticamente la afirmación.
- La ingesta y las consultas son sincrónicas y pueden demorar.
- Si falla la extracción de metadatos, los fragmentos pueden quedar actualizados en Qdrant sin que se actualice PostgreSQL.
- Qdrant y PostgreSQL no participan de una única transacción.
- El sistema está diseñado para perfiles de luchadores de MMA, no para documentos arbitrarios.

## Arquitectura

La aplicación principal es un backend Java organizado como un monolito en capas e inspirado en la arquitectura limpia y en puertos y adaptadores.

```text
Navegador
    |
    v
React + Nginx
    |
    v
API Java / Spring Boot
    |-- HTTP --> Ollama local, OpenAI o Gemini
    |-- HTTP --> Servicio Python de vectores
    |-- HTTP --> Qdrant
    `-- JPA ---> PostgreSQL
```

| Componente | Responsabilidad | Puerto |
| --- | --- | ---: |
| React y Nginx | Interfaz web y proxy de `/api` | 5173 |
| API Java | Coordinación de ingesta, consultas y persistencia | 8080 |
| Servicio Python | Generación de vectores normalizados | 9000 |
| Qdrant | Almacenamiento y recuperación de fragmentos | 6333 y 6334 |
| PostgreSQL | Persistencia de perfiles estructurados | 5432 |
| Ollama | Clasificación, extracción y generación de respuestas | 11434 |
| OpenAI | Alternativa remota para clasificación, extracción y generación | HTTPS externo |
| Gemini | Alternativa remota para clasificación, extracción y generación | HTTPS externo |

El servicio Python solamente genera vectores. La coordinación del RAG se realiza en Java.

## Inicio rápido

### Requisitos

- Docker con Docker Compose.
- Al menos 8 GB de memoria disponible.
- Espacio para imágenes, volúmenes y el modelo de Ollama.
- JDK 17 y Maven, solamente para ejecutar las pruebas Java fuera de Docker.

### Usar Ollama

Desde la raíz del repositorio:

```powershell
docker compose up -d --build
```

El primer arranque descarga `llama3.1:8b-instruct-q4_K_M` y puede demorar.

Comprobar el estado:

```powershell
docker compose ps
curl.exe http://localhost:8080/actuator/health
```

Con los servicios iniciados, ejecutar la comprobación básica incluida en el repositorio:

```powershell
.\test-rag.ps1
```

El script comprueba los contenedores, la API, Qdrant, la generación de vectores, la configuración del proveedor y la interfaz. La comprobación de una ingesta completa requiere cargar y consultar un PDF.

La interfaz queda disponible en:

```text
http://localhost:5173
```

Detener el sistema sin borrar los datos:

```powershell
docker compose down
```

`docker compose down -v` también elimina los volúmenes de Qdrant, PostgreSQL y Ollama.

### Usar OpenAI

Este modo requiere Docker Compose 2.24.4 o posterior y un proyecto de OpenAI con acceso al modelo elegido. En la raíz del repositorio, creá el archivo local `.env.openai`, ignorado por Git, y reemplazá estos valores de ejemplo.

```dotenv
OPENAI_API_KEY=CLAVE_DE_EJEMPLO
OPENAI_MODEL=ID_DEL_MODELO_HABILITADO
```

Si el modo Ollama está activo, detenelo con `docker compose down` para conservar los volúmenes y liberar los puertos. Arrancá OpenAI con el archivo de Compose adicional y, cuando los servicios estén disponibles, ejecutá la comprobación básica.

```powershell
docker compose --env-file .env.openai -f docker-compose.yml -f docker-compose.openai.yml up -d --build
.\test-rag.ps1 -Proveedor openai
```

Java recibe la clave en ejecución. Este modo envía a OpenAI las preguntas, los pasajes recuperados que se usan para responder y el texto de los PDFs que se cargan para extraer metadatos. Consultá el alcance y la verificación en [HU-LLM-01](documentacion/historias/HU-LLM-01.md).

Para detener este modo y conservar los volúmenes, usá el mismo conjunto de archivos de Compose con `down`. Para volver a Ollama, ejecutá luego el comando habitual de arranque.

```powershell
docker compose --env-file .env.openai -f docker-compose.yml -f docker-compose.openai.yml down
```

### Usar Gemini

Desde la raíz del repositorio, configurá `.env.gemini` con tu clave de Google AI Studio y el ID de un modelo habilitado. Git ignora este archivo. El siguiente ejemplo usa Gemini 3.5 Flash-Lite, disponible en el nivel gratuito de Gemini para generación de texto. [Precios de la API de Gemini](https://ai.google.dev/gemini-api/docs/pricing)

```dotenv
GEMINI_API_KEY=CLAVE_DE_EJEMPLO
GEMINI_MODEL=gemini-3.5-flash-lite
```

Detené el modo activo con su comando de Compose `down` para conservar los volúmenes y liberar los puertos. Con Docker Compose 2.24.4 o posterior, iniciá Gemini y, cuando los servicios estén disponibles, ejecutá la comprobación básica.

```powershell
docker compose --env-file .env.gemini -f docker-compose.yml -f docker-compose.gemini.yml up -d --build
.\test-rag.ps1 -Proveedor gemini
```

Java recibe la clave en ejecución y usa la API de Gemini para clasificar preguntas, responder con pasajes recuperados y extraer metadatos del texto de los PDFs. El envío de esos datos queda sujeto al plan de API del proyecto de Google. [Condiciones de la API de Gemini](https://ai.google.dev/gemini-api/terms)

`ClienteGemini` envía `generation_config.thinking_level=low` en las tres operaciones. El nivel está fijado en el cliente Java. [Opciones de razonamiento de Gemini](https://aistudio.google.com/docs/thinking)

Para detener el modo Gemini y conservar los volúmenes, usá el mismo conjunto de archivos de Compose con `down`.

```powershell
docker compose --env-file .env.gemini -f docker-compose.yml -f docker-compose.gemini.yml down
```

## Uso básico

La interfaz inicializa la colección de Qdrant al abrirse. También puede inicializarse directamente:

```powershell
curl.exe -X POST http://localhost:8080/inicializar
```

Subir un perfil:

```powershell
curl.exe -X POST http://localhost:8080/subir-pdf `
  -F "archivo=@documentos-rag/topuria.pdf" `
  -F "idDocumento=ilia-topuria"
```

Hacer una pregunta:

```powershell
curl.exe -X POST http://localhost:8080/consultar `
  -H "Content-Type: application/json; charset=utf-8" `
  -d '{"pregunta":"¿Cuál es la principal fortaleza de Ilia Topuria y cómo la utiliza?","k":6}'
```

`k` indica la cantidad máxima de fragmentos utilizados como contexto. Admite de 1 a 18 y su valor predeterminado es 6.

### Activar BM25 o búsqueda híbrida

Compose usa Qdrant `v1.20.0` por defecto. En un entorno ya preparado con esa versión, desde la raíz del repositorio:

```powershell
$env:RAG_MODO_RECUPERACION = 'HIBRIDA'
docker compose up -d --build --wait java-api frontend
curl.exe --fail-with-body -X POST http://localhost:8080/inicializar
```

Para usar exclusivamente BM25, elegí `LEXICA`. Para volver al modo predeterminado, elegí `VECTORIAL` y recreá Java. En ambos modos con BM25, la inicialización crea o valida el índice de texto sobre los fragmentos existentes. Los puntos con el campo `text` completo conservan sus vectores e identificadores.

Si ya hay un volumen de Qdrant, identificá primero la versión en `GET /` de Qdrant y probá copia y restauración en otro entorno. Para una actualización que atraviese varias versiones menores, usá `QDRANT_VERSION` para recorrer las versiones intermedias indicadas por el proveedor. [Guía de actualización de Qdrant](https://qdrant.tech/documentation/upgrades/).

La respuesta documental incluye `recuperacion.modo` y las citas incluyen `tipo_puntuacion`. Los modos con BM25 requieren inicializar después de cada reinicio de Java. Consultá la configuración y la ejecución del evaluador en la [especificación de BM25 y recuperación híbrida](documentacion/especificaciones/HU-IMP-13-BM25-RECUPERACION-HIBRIDA.md).

## Cómo funciona

### Ingesta

1. `ControladorRag` recibe y valida el PDF.
2. `ServicioIngesta` extrae el texto con PDFBox y lo divide en fragmentos solapados.
3. `GeneradorVectores` convierte los fragmentos en vectores mediante el servicio Python.
4. `AlmacenDocumental` guarda texto, vector y procedencia en Qdrant.
5. `ServicioExtraccionMetadatos` solicita al proveedor de lenguaje configurado un perfil estructurado.
6. El perfil se normaliza, valida y guarda en PostgreSQL.

Al reutilizar un `idDocumento`, los fragmentos anteriores se reemplazan y los metadatos existentes se completan sin sustituir automáticamente valores válidos.

### Consulta

`OrquestadorConsultas` clasifica la pregunta y elige una estrategia:

- **Consulta documental:** recupera fragmentos de Qdrant con el modo configurado y solicita una respuesta respaldada por referencias como `[C1]`.
- **Consulta estructurada:** interpreta filtros o comparaciones y consulta directamente PostgreSQL.
- **Consulta estructurada con análisis documental:** selecciona luchadores en PostgreSQL y limita la recuperación de Qdrant a sus documentos.

Si el modelo devuelve exactamente «No hay información suficiente en los documentos proporcionados.», el servicio conserva ese mensaje y devuelve citas vacías. Para las demás respuestas, `ValidadorRespuestaDocumental` conserva únicamente líneas con referencias existentes. Si la generación está vacía o no queda ninguna línea aceptada, el servicio devuelve los pasajes recuperados en lugar de volver a generar la respuesta. La validación de referencias no comprueba por sí sola el respaldo semántico de las afirmaciones.

La corrección del tratamiento de información insuficiente y sus pruebas locales están registradas en [HU-RAG-02](documentacion/especificaciones/HU-RAG-02-RESPUESTA-SIN-INFORMACION.md).

## API principal

| Método | Ruta | Uso |
| --- | --- | --- |
| `GET` | `/informacion` | Información general del sistema |
| `POST` | `/inicializar` | Preparar la colección de Qdrant y su índice BM25 cuando corresponde |
| `POST` | `/ingerir-pdf` | Ingerir una ruta accesible por el proceso Java |
| `POST` | `/subir-pdf` | Recibir e ingerir un PDF multipart |
| `POST` | `/consultar` | Resolver una pregunta |
| `GET` | `/actuator/health` | Estado básico de la API |

Las rutas bajo `/mcp/luchadores` permiten consultar perfiles estructurados mediante REST. El nombre de la ruta no representa una implementación del protocolo MCP.

## Pruebas

Desde `backend/Java`:

```powershell
mvn test
mvn verify
```

`mvn verify` genera el informe JaCoCo en `backend/Java/target/site/jacoco/index.html` y exige al menos 90 % de cobertura en instrucciones, líneas, ramas, complejidad, métodos y clases.

## Estructura principal

```text
RAG-MMA/
|-- backend/
|   |-- Java/                         API y casos de uso
|   `-- rag/servicios/servicio-vectores/
|-- frontend/                         React, TypeScript y Nginx
|-- documentacion/                    Documentación técnica ampliada
|-- documentos-rag/                   Perfiles para pruebas manuales
|-- docker-compose.yml
|-- test-rag.ps1
`-- README.md
```

Para comprender las capas, las responsabilidades de cada clase, los contratos externos, la configuración y los puntos de extensión, consultar [Arquitectura y funcionamiento](documentacion/ARQUITECTURA_Y_FUNCIONAMIENTO.md).
