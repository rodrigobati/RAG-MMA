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
- Extraer metadatos con Ollama y guardarlos en PostgreSQL.
- Resolver consultas documentales, estructuradas y estructuradas con análisis documental.
- Generar respuestas con referencias al documento de origen.
- Utilizar una interfaz web para cargar perfiles, consultar y revisar citas.

Limitaciones principales:

- La recuperación documental utiliza solamente vectores semánticos. La recuperación léxica mediante BM25 no está implementada.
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
    |-- HTTP --> Ollama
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

El servicio Python solamente genera vectores. La coordinación del RAG se realiza en Java.

## Inicio rápido

### Requisitos

- Docker con Docker Compose.
- Al menos 8 GB de memoria disponible.
- Espacio para imágenes, volúmenes y el modelo de Ollama.
- JDK 17 y Maven, solamente para ejecutar las pruebas Java fuera de Docker.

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

El script verifica los contenedores, la API, Qdrant, la generación de vectores, Ollama y la interfaz. No carga documentos ni reemplaza las pruebas completas de ingesta y consulta.

La interfaz queda disponible en:

```text
http://localhost:5173
```

Detener el sistema sin borrar los datos:

```powershell
docker compose down
```

`docker compose down -v` también elimina los volúmenes de Qdrant, PostgreSQL y Ollama.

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

`k` indica la cantidad máxima de fragmentos utilizados como contexto. Debe estar entre 1 y 15; si se omite, se utiliza 6.

## Cómo funciona

### Ingesta

1. `ControladorRag` recibe y valida el PDF.
2. `ServicioIngesta` extrae el texto con PDFBox y lo divide en fragmentos solapados.
3. `GeneradorVectores` convierte los fragmentos en vectores mediante el servicio Python.
4. `AlmacenDocumental` guarda texto, vector y procedencia en Qdrant.
5. `ServicioExtraccionMetadatos` solicita a Ollama un perfil estructurado.
6. El perfil se normaliza, valida y guarda en PostgreSQL.

Al reutilizar un `idDocumento`, los fragmentos anteriores se reemplazan y los metadatos existentes se completan sin sustituir automáticamente valores válidos.

### Consulta

`OrquestadorConsultas` clasifica la pregunta y elige una estrategia:

- **Consulta semántica:** vectoriza la pregunta, recupera fragmentos de Qdrant y solicita una respuesta respaldada por referencias como `[C1]`.
- **Consulta estructurada:** interpreta filtros o comparaciones y consulta directamente PostgreSQL.
- **Consulta estructurada con análisis documental:** selecciona luchadores en PostgreSQL y limita la recuperación de Qdrant a sus documentos.

`ValidadorRespuestaDocumental` conserva únicamente líneas con referencias existentes. Si no obtiene una síntesis verificable, devuelve los pasajes recuperados en lugar de volver a generar la respuesta.

## API principal

| Método | Ruta | Uso |
| --- | --- | --- |
| `GET` | `/informacion` | Información general del sistema |
| `POST` | `/inicializar` | Crear o validar la colección de Qdrant |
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
