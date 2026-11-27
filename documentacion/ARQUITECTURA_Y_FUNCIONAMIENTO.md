# Arquitectura y funcionamiento del sistema RAG de luchadores de MMA

Este repositorio implementa un sistema de generación aumentada por recuperación (RAG) especializado en perfiles técnicos y competitivos de luchadores de MMA. El sistema recibe documentos PDF, extrae su contenido y responde preguntas en castellano utilizando la información incorporada.

Una ingesta completa representa cada documento de dos maneras complementarias:

- Como fragmentos de texto asociados a vectores y almacenados en Qdrant. Esta representación permite recuperar pasajes relacionados con una pregunta y generar respuestas documentales con citas.
- Como un perfil estructurado almacenado en PostgreSQL. Esta representación permite resolver filtros, conteos y comparaciones sobre campos como nacionalidad, categoría de peso, estilo, récord, ranking o condición de campeón.

`idDocumento` es la identidad común de ambas representaciones. Relaciona el perfil guardado en PostgreSQL con todos los fragmentos del mismo luchador en Qdrant.

## Estado actual de la implementación

### Funcionalidades implementadas

- Carga de perfiles de luchadores en formato PDF desde la interfaz o la API.
- Extracción de texto página por página mediante PDFBox.
- División del texto en fragmentos solapados y procesamiento por lotes.
- Generación de vectores normalizados mediante un servicio Python con `sentence-transformers`.
- Persistencia y recuperación de fragmentos documentales en Qdrant.
- Conservación de la procedencia de cada fragmento: documento, archivo, página, índice y posiciones de caracteres.
- Extracción de metadatos estructurados mediante Ollama, OpenAI o Gemini.
- Normalización y validación de perfiles antes de guardarlos en PostgreSQL.
- Actualización de documentos existentes mediante `idDocumento`.
- Clasificación de preguntas para seleccionar una estrategia de consulta.
- Consultas documentales con modo vectorial, léxico BM25 o híbrido.
- Consultas estructuradas sobre los perfiles almacenados.
- Consultas estructuradas con análisis documental limitado a los luchadores coincidentes.
- Respuestas documentales con referencias como `[C1]`, `[C2]` y sus pasajes de origen.
- Interfaz web para inicializar Qdrant, cargar perfiles, consultar y examinar citas.
- Ejecución del conjunto completo mediante Docker Compose.

### Funcionalidades no implementadas

- La evaluación de calidad sobre el corpus de MMA sigue pendiente. La recuperación vectorial es el modo predeterminado.
- No existe una segunda etapa de reordenamiento de resultados mediante otro modelo.
- No se calcula automáticamente si una cita demuestra semánticamente cada afirmación de la respuesta.
- No se implementa el protocolo MCP. Las rutas que contienen `/mcp/` son endpoints REST convencionales.
- No hay autenticación ni autorización sobre los endpoints HTTP.

### Limitaciones actuales

- La recuperación documental utiliza únicamente similitud entre vectores. Una coincidencia léxica exacta no recibe un tratamiento separado.
- `ValidadorRespuestaDocumental` verifica que cada línea aceptada incluya identificadores de citas existentes, pero no evalúa la relación semántica entre la afirmación y el texto citado.
- La clasificación utiliza el modelo de lenguaje antes de ejecutar la estrategia elegida. Una consulta documental realiza una llamada para clasificar y otra para generar la respuesta.
- La ingesta y las consultas son sincrónicas. La petición HTTP permanece abierta mientras se procesa el PDF o se espera la respuesta del modelo.
- Qdrant y PostgreSQL no participan de una transacción común. Un error intermedio puede dejar actualizada solamente una de las representaciones.
- La extracción de metadatos está diseñada para no cancelar toda la ingesta si falla. En ese caso, los fragmentos pueden quedar disponibles en Qdrant sin que se cree o actualice el perfil estructurado.
- El sistema está especializado en perfiles de luchadores de MMA. Sus reglas, metadatos, filtros y ejemplos no están diseñados para documentos arbitrarios.

## Inicio rápido con Docker

### Requisitos

- Docker con el complemento Docker Compose.
- Al menos 8 GB de memoria disponible para los contenedores y el modelo local.
- Espacio en disco para las imágenes, los volúmenes y el modelo de Ollama.
- JDK 17 y Maven, solamente para ejecutar las pruebas Java fuera de Docker.

Desde la raíz del repositorio, construir e iniciar el conjunto completo:

```powershell
docker compose up -d --build
```

El primer arranque puede demorar. `ollama-init` descarga `llama3.1:8b-instruct-q4_K_M` antes de habilitar la API Java. Durante la construcción del servicio de vectores también se descarga el modelo configurado de `sentence-transformers`.

Los archivos `docker-compose.openai.yml` y `docker-compose.gemini.yml` seleccionan su proveedor en Java y excluyen Ollama y la descarga de su modelo del arranque. Los tres modos comparten los servicios de vectores y persistencia. Las guías de inicio rápido explican cómo cargar la clave localmente y cambiar de modo. [OpenAI](../README.md#usar-openai) · [Gemini](../README.md#usar-gemini)

Comprobar el estado de los contenedores:

```powershell
docker compose ps
```

Comprobar el proceso Java:

```powershell
curl.exe http://localhost:8080/actuator/health
```

Cuando el sistema termina de iniciar:

- Interfaz web: `http://localhost:5173`
- API Java: `http://localhost:8080`
- Qdrant: `http://localhost:6333`
- Servicio de vectores: `http://localhost:9000`
- Ollama: `http://localhost:11434`
- PostgreSQL: `localhost:5432`

Consultar registros:

```powershell
docker compose logs -f java-api
docker compose logs -f frontend
docker compose logs -f servicio-vectores
docker compose logs -f ollama
docker compose logs -f postgres
docker compose logs -f qdrant
```

Detener el sistema sin eliminar los datos:

```powershell
docker compose down
```

Los datos persistentes se conservan en los volúmenes `qdrant_storage`, `postgres_data` y `ollama_data`.

El siguiente comando también elimina esos volúmenes:

```powershell
docker compose down -v
```

Al utilizar `-v` se eliminan los fragmentos de Qdrant, los perfiles de PostgreSQL y el modelo descargado por Ollama. La siguiente ejecución deberá reconstruir ese estado.

## Uso básico

La interfaz inicializa la colección de Qdrant cuando se abre. También puede hacerse directamente mediante la API:

```powershell
curl.exe -X POST http://localhost:8080/inicializar
```

### Cargar un perfil

Desde la interfaz, seleccionar un PDF e indicar un `idDocumento`. Se recomienda utilizar un identificador estable, por ejemplo `ilia-topuria`.

La misma operación puede realizarse con `curl.exe`:

```powershell
curl.exe -X POST http://localhost:8080/subir-pdf `
  -F "archivo=@documentos-rag/topuria.pdf" `
  -F "idDocumento=ilia-topuria"
```

El backend exige que `idDocumento` no esté vacío y no supere 100 caracteres. El frontend propone un identificador a partir del nombre del archivo, pero la identidad final la decide quien realiza la carga.

### Hacer una pregunta

Desde la interfaz se escribe la pregunta y se elige `k`, la cantidad máxima de fragmentos que se incorporarán al contexto documental.

Ejemplo mediante la API:

```powershell
curl.exe -X POST http://localhost:8080/consultar `
  -H "Content-Type: application/json; charset=utf-8" `
  -d '{"pregunta":"¿Cuál es la principal fortaleza de Ilia Topuria y cómo la utiliza?","k":6}'
```

Una respuesta documental contiene el texto generado y las citas efectivamente aceptadas:

```json
{
  "respuesta": "- La principal fortaleza de Ilia Topuria es castigar errores mínimos del rival. [C1]",
  "citas": [
    {
      "id": "C1",
      "localizador": "ilia-topuria:p2:f1",
      "id_punto": "identificador-del-punto",
      "id_documento": "ilia-topuria",
      "nombre_fuente": "topuria.pdf",
      "pagina": 2,
      "indice_fragmento": 1,
      "caracter_inicio": 0,
      "caracter_fin": 600,
      "puntuacion": 0.59,
      "tipo_puntuacion": "SIMILITUD_COSENO",
      "texto": "Pasaje recuperado del documento"
    }
  ],
  "recuperacion": {"modo": "VECTORIAL", "degradada": false}
}
```

La puntuación expresa el orden de recuperación. Puede ser similitud coseno, otro puntaje vectorial, BM25 o RRF según el campo `tipo_puntuacion`. La página, el índice y las posiciones permiten rastrear el pasaje. Las respuestas puramente estructuradas omiten `recuperacion`.

## Arquitectura general

La aplicación principal es un backend Java organizado como un monolito modular. Su diseño está inspirado en arquitectura limpia y puertos y adaptadores: los casos de uso definen contratos propios para las dependencias externas, y la infraestructura proporciona implementaciones concretas.

La separación no es estricta. `Luchador` utiliza anotaciones de JPA y Jackson, los servicios de aplicación utilizan anotaciones de Spring y `RepositorioLuchadores` extiende directamente `JpaRepository`. Estas decisiones reducen código de integración, pero mantienen parte del núcleo vinculado al framework.

```text
Navegador
    |
    | HTTP
    v
React + Nginx
    |
    | /api
    v
API Java / Spring Boot
    |-- HTTP JSON --> Ollama local, OpenAI o Gemini
    |-- HTTP JSON --> Servicio Python de vectores
    |-- HTTP JSON --> Qdrant
    `-- JPA/JDBC ---> PostgreSQL
```

### Componentes en ejecución

| Componente | Responsabilidad | Comunicación | Puerto publicado |
| --- | --- | --- | ---: |
| React, TypeScript y Nginx | Interfaz de carga, consulta y visualización de citas; proxy de `/api` | HTTP | 5173 |
| API Java con Spring Boot | Coordina ingesta, consultas, dominio, persistencia y dependencias externas | HTTP y JDBC | 8080 |
| Servicio Python con FastAPI | Convierte textos en vectores normalizados | HTTP JSON | 9000 |
| Ollama | Clasifica preguntas, extrae metadatos y genera respuestas documentales | HTTP JSON | 11434 |
| OpenAI | Proveedor alternativo para las mismas tres operaciones del LLM | Responses API | HTTPS externo |
| Gemini | Proveedor alternativo para las mismas tres operaciones del LLM | Interactions API | HTTPS externo |
| Qdrant | Guarda y recupera fragmentos vectorizados con su procedencia | HTTP JSON | 6333 y 6334 |
| PostgreSQL | Guarda y consulta perfiles estructurados | JPA sobre JDBC | 5432 |

El servicio Python no decide qué fragmentos guardar, cómo consultar Qdrant ni cómo construir una respuesta. Solamente implementa la generación de vectores. La coordinación del RAG pertenece a la aplicación Java.

## Flujo de ingesta

La ingesta comienza en `ControladorRag` y produce información relacionada en Qdrant y PostgreSQL.

1. `ControladorRag` recibe el PDF mediante `POST /subir-pdf`, comprueba que no esté vacío, valida `idDocumento` y verifica el nombre o tipo de contenido.
2. El controlador crea un archivo temporal con `Files.createTempFile`, copia el contenido recibido y ejecuta `ServicioIngesta.ingerirPdf`.
3. Un bloque `finally` elimina el temporal tanto en caso de éxito como de error.
4. `ServicioIngesta` abre el archivo con PDFBox y utiliza `PDFTextStripper` para extraer el texto página por página.
5. Antes de incorporar la nueva versión, solicita a `AlmacenDocumental.eliminarPorIdDocumento` que elimine de Qdrant los fragmentos anteriores con la misma identidad.
6. Cada página se divide en fragmentos. De forma predeterminada, cada uno alcanza hasta 600 caracteres y comparte 50 caracteres con el siguiente.
7. `ParametrosIngesta` valida que lote y fragmento sean positivos y que el solapamiento sea menor que el tamaño del fragmento.
8. Los textos se agrupan de a 8 y se envían al puerto `GeneradorVectores`.
9. `ClienteVectoresSemanticos` adapta la petición al endpoint Python `POST /generar-vectores`.
10. El servicio Python ejecuta `SentenceTransformer.encode` con `normalize_embeddings=True` y devuelve un vector por texto.
11. `ServicioIngesta` asocia cada vector con un `FragmentoDocumental` y crea un `FragmentoVectorizado`.
12. `ClienteQdrant` guarda el lote con texto, documento, archivo, página, índice y posiciones de caracteres.
13. Cada punto recibe un UUID determinista construido a partir de `idDocumento`, página e índice de fragmento.
14. Una vez procesadas las páginas, `ServicioExtraccionMetadatos` envía el texto completo del documento a `ModeloLenguaje` y solicita un JSON con el perfil.
15. `ExtractorNombreLuchador` intenta obtener un nombre explícito del documento antes de confiar en el nombre generado.
16. `NormalizadorMetadatosLuchador` descarta o corrige valores no respaldados y utiliza las fábricas para construir categoría, guardia y estilos reconocidos.
17. `RecordCombates` normaliza las cantidades de victorias, derrotas, empates y formas de victoria.
18. `CriterioPerfilLuchador` exige nombre y al menos dos señales adicionales para aceptar el perfil.
19. `RepositorioLuchadores` guarda el perfil en PostgreSQL.

### Datos guardados en Qdrant

| Campo | Contenido |
| --- | --- |
| `doc_id` | `idDocumento` compartido con PostgreSQL |
| `source_name` | Nombre del PDF de origen |
| `page` | Página del PDF |
| `chunk_index` | Posición del fragmento dentro de la página |
| `char_start` | Posición inicial en el texto extraído de la página |
| `char_end` | Posición final en el texto extraído de la página |
| `text` | Texto original del fragmento |

### Recarga del mismo documento

Al reutilizar un `idDocumento`:

- Los fragmentos anteriores se eliminan de Qdrant y se incorporan los de la nueva carga.
- `ServicioExtraccionMetadatos` busca el perfil existente en PostgreSQL.
- Un nombre explícito presente en el documento puede confirmarse sobre la entidad existente.
- `Luchador.completarMetadatosCon` completa campos nulos o vacíos sin reemplazar valores válidos ya guardados.

Esta política evita degradar metadatos existentes por una extracción posterior incompleta. También implica que un valor no nulo no se reemplaza automáticamente aunque el nuevo documento declare otro valor.

La ingesta no es atómica entre las dos bases. La eliminación en Qdrant ocurre antes de completar el procesamiento, y los errores de extracción estructurada se registran sin cancelar los fragmentos ya guardados.

## Flujo de consulta

`POST /consultar` recibe un `SolicitudConsulta` con `pregunta` y un `k` opcional.

- `pregunta` no puede estar vacía ni superar 1000 caracteres.
- `k` debe encontrarse entre 1 y 18.
- Si se omite, `ControladorRag` utiliza 6.

`OrquestadorConsultas.procesarConsulta` solicita primero una clasificación a `ServicioClasificacionConsultas`. El clasificador pide a `ModeloLenguaje` uno de los valores internos `SEMANTICA`, `ESTRUCTURADA` o `ESTRUCTURADA_SEMANTICA`, interpreta el JSON y aplica reglas deterministas cuando detecta filtros o intenciones claras. Si la clasificación falla, continúa con una consulta semántica.

### Consulta semántica

Se utiliza cuando la respuesta necesita información contenida en el texto libre, como fortalezas, debilidades, estrategia o descripción técnica.

1. `ServicioConsultaDocumental` delega la selección en `ServicioRecuperacionDocumental`.
2. La recuperación vectorial genera el vector de la pregunta y aplica su umbral en Qdrant. El modo léxico consulta el índice BM25 del campo `text`. El modo híbrido recupera candidatos de ambas ramas y los combina en Java con RRF. En todos los modos se seleccionan hasta `k` pasajes útiles.
3. Cada fragmento útil recibe un identificador consecutivo como `[C1]`.
4. El contexto incluye el identificador, nombre de archivo, `idDocumento`, página, índice y texto.
5. `ServicioConsultaDocumental` construye una instrucción que limita la respuesta al contexto, pide una afirmación factual por línea y exige referencias al final de cada línea.
6. `ModeloLenguaje.generarRespuesta` realiza una única generación para la respuesta documental. Esta llamada es posterior a la llamada de clasificación.
7. Si la respuesta completa del modelo, después de `trim()`, coincide con el mensaje literal de información insuficiente, el servicio devuelve ese mensaje con citas vacías y conserva el modo de recuperación.
8. En los demás casos, `ValidadorRespuestaDocumental` procesa la respuesta localmente, línea por línea.

El validador acepta una línea solamente si contiene al menos una referencia y todos sus identificadores existen entre las citas disponibles. Elimina marcas de listas o encabezados, normaliza el texto y devuelve únicamente las citas utilizadas por las líneas aceptadas.

Las dos ramas de la recuperación híbrida reciben el mismo filtro antes de limitar candidatos. RRF suma las contribuciones según las posiciones desde uno y resuelve empates por ID de punto. El resultado interno conserva los dos rankings originales. Una rama vacía permite usar la evidencia de la otra. Si falla una llamada requerida, la API devuelve el error del proveedor.

La validación no compara el significado de la afirmación con el contenido citado. Una referencia válida demuestra procedencia, no garantiza por sí sola respaldo semántico.

Si no se recuperan fragmentos, la respuesta indica que no hay información suficiente y no se invoca al generador. Si hay fragmentos y el modelo devuelve el mensaje literal «No hay información suficiente en los documentos proporcionados.», se conserva ese mensaje con citas vacías; no se lo trata como una afirmación sin referencias ni se lo reemplaza por pasajes. Esto respeta la abstención explícita del modelo, pero no demuestra que falte información en el corpus. Para las demás respuestas, si la generación está vacía o no queda ninguna línea aceptada por sus referencias, el servicio no vuelve a invocar al modelo: responde con los pasajes recuperados más relacionados, limitados a 500 caracteres por cita. Los fallos de dependencias conservan su tratamiento de errores y no se convierten en abstenciones.

### Consulta estructurada

Se utiliza cuando la respuesta puede obtenerse de campos de PostgreSQL, por ejemplo:

- Cantidad total de luchadores.
- Luchadores de una nacionalidad o categoría.
- Campeones actuales.
- Luchadores con más de una cantidad de victorias.
- Récord, altura, alcance, ranking u otro campo conocido de un luchador.

`ServicioConsultasEstructuradas` normaliza la pregunta y aplica reglas, alias y expresiones regulares para reconocer:

- Años y comparaciones temporales.
- Comparaciones de victorias y derrotas.
- Título actual.
- Posición de ranking.
- Nacionalidades conocidas.
- Categorías y estilos reconocidos por sus fábricas.
- Solicitudes de conteo, listado o campo individual.

Después ejecuta operaciones de `RepositorioLuchadores` y formatea el resultado. La respuesta se obtiene de PostgreSQL y no contiene citas documentales. El modelo participa en la clasificación inicial, pero no genera el contenido de esta respuesta.

### Consulta estructurada con análisis documental

Se utiliza cuando la pregunta combina un filtro estructurado con una necesidad de análisis, por ejemplo: “Analizá las fortalezas de los luchadores georgianos”.

1. `ServicioConsultasEstructuradas.ejecutarConsultaEstructuradaConCoincidencias` obtiene los luchadores que cumplen el filtro.
2. `ResultadoConsultaEstructurada` devuelve el texto estructurado y sus `idDocumento`.
3. `ServicioConsultaDocumental` pasa esos identificadores a `AlmacenDocumental.buscar`.
4. `ClienteQdrant` añade un filtro por `doc_id`, por lo que la recuperación queda limitada a los documentos seleccionados.
5. `OrquestadorConsultas` combina los datos estructurados con el análisis documental y sus citas.

Si el filtro no puede interpretarse, el orquestador continúa con recuperación documental sin filtro. Si el filtro se interpreta pero no encuentra luchadores, devuelve el resultado estructurado y evita la consulta a Qdrant.

## Organización por capas

El backend se encuentra en `backend/Java/src/main/java/com/rag`. Los paquetes expresan responsabilidades, aunque todos forman parte de la misma aplicación Spring Boot.

### `dominio`

Contiene los conceptos y reglas propias del problema de luchadores:

- `Luchador`: entidad principal y representación persistente del perfil.
- `RecordCombates`: objeto de valor que valida y normaliza el récord.
- `CategoriaPeso`, `Guardia` y `EstiloPelea`: objetos de valor para tipos ya interpretados.
- `CriterioPerfilLuchador`: política que decide si la información alcanza para aceptar un perfil.

La aplicación utiliza estos tipos para expresar decisiones del negocio. El dominio no selecciona Ollama, Qdrant ni el servicio vectorial, aunque `Luchador` mantiene acoplamiento técnico con JPA, Jackson y Lombok.

Las reglas de identidad, récord o consistencia de un luchador deben modificarse aquí.

### `aplicacion`

Contiene los casos de uso y coordina dominio, repositorio y puertos:

| Clase | Responsabilidad |
| --- | --- |
| `ServicioIngesta` | Extraer, fragmentar, vectorizar y guardar el contenido documental; iniciar la extracción estructurada |
| `ServicioExtraccionMetadatos` | Pedir el JSON de metadatos, interpretarlo, completar un perfil existente y guardarlo |
| `ExtractorNombreLuchador` | Identificar un nombre explícito o construir una alternativa controlada |
| `NormalizadorMetadatosLuchador` | Validar respaldo textual, rangos y consistencia de los valores extraídos |
| `ServicioClasificacionConsultas` | Clasificar la pregunta y aplicar refinamientos deterministas |
| `OrquestadorConsultas` | Elegir la estrategia y combinar resultados cuando corresponde |
| `ServicioConsultaDocumental` | Ejecutar recuperación, construir contexto, pedir la respuesta y devolver citas |
| `ValidadorRespuestaDocumental` | Aceptar solamente líneas con referencias existentes y normalizar su formato |
| `ServicioConsultasEstructuradas` | Traducir preguntas reconocidas a consultas sobre PostgreSQL |

Una modificación del flujo de negocio debe comenzar en esta capa. Los servicios pueden depender del dominio, modelos de aplicación, puertos y, en la implementación actual, `RepositorioLuchadores`.

### `aplicacion.fabrica`

Las fábricas interpretan texto externo y construyen objetos de valor canónicos:

- `FabricaCategoriaPeso` reconoce categorías y alias en castellano e inglés.
- `FabricaGuardia` reconoce variantes de guardias.
- `FabricaEstilosPelea` reconoce uno o varios estilos y puede exigir respaldo en el documento.

Los alias o nuevas formas textuales se agregan en estas clases. El dominio recibe objetos ya construidos y no necesita conocer todas las variantes de escritura.

### `aplicacion.modelo`

Contiene datos internos utilizados por los casos de uso:

| Tipo | Uso |
| --- | --- |
| `TipoConsulta` | Decisiones internas del clasificador |
| `ClasificacionConsulta` | Tipo, razonamiento y confianza |
| `ParametrosIngesta` | Lote, tamaño de fragmento y solapamiento validados |
| `FragmentoDocumental` | Texto con identidad y ubicación antes de persistirlo |
| `FragmentoVectorizado` | Fragmento asociado a su vector |
| `FragmentoRecuperado` | Resultado de recuperación independiente del JSON de Qdrant |
| `RespuestaGenerada` | Contenido generado en el formato interno de aplicación |
| `ResultadoConsultaEstructurada` | Respuesta, documentos coincidentes y estado de interpretación |
| `ResultadoValidacionDocumental` | Respuesta aceptada, citas utilizadas y estado de verificación |

Estos modelos no son el contrato HTTP público. Se modifican cuando cambia la información que los casos de uso necesitan intercambiar.

### `aplicacion.puerto`

Define las capacidades externas requeridas por la aplicación:

- `ModeloLenguaje`: genera una respuesta a partir de una instrucción.
- `GeneradorVectores`: genera un vector o un lote de vectores.
- `AlmacenDocumental`: inicializa, guarda, elimina y recupera fragmentos.

Los servicios de aplicación dependen de estos contratos, no de los DTO de Ollama, FastAPI o Qdrant. Una nueva dependencia externa debe exponerse mediante un contrato orientado a la necesidad de la aplicación.

### `presentacion`

`ControladorRag` adapta HTTP a los casos de uso. Valida entradas sencillas, administra el archivo temporal y construye las respuestas públicas.

En la implementación actual también accede a `AlmacenDocumental` para inicializar Qdrant y a `RepositorioLuchadores` para los endpoints directos. Para nuevas operaciones conviene crear un caso de uso de aplicación y mantener el controlador limitado a la adaptación HTTP.

Los cambios de rutas, parámetros y códigos de entrada comienzan en esta capa.

### `dto`

Define el contrato público de consulta:

- `SolicitudConsulta`: pregunta y `k` con validaciones Jakarta.
- `RespuestaConsulta`: texto y lista inmutable de citas.
- `Cita`: identificadores, procedencia, puntuación y texto del fragmento.

Los DTO de protocolos externos no pertenecen aquí; permanecen dentro de `infraestructura`.

### `repositorio`

`RepositorioLuchadores` extiende `JpaRepository<Luchador, Long>` y declara consultas JPQL sobre PostgreSQL. Ofrece búsquedas por identidad, nombre, nacionalidad, categoría, estilo, título, récord, nacimiento, ranking, altura y debut.

`ServicioExtraccionMetadatos`, `ServicioConsultasEstructuradas` y algunos endpoints del controlador utilizan este repositorio. No existe actualmente un puerto relacional independiente de Spring Data.

Una nueva condición estructurada puede requerir un método en este repositorio y una regla de interpretación en `ServicioConsultasEstructuradas`.

### `infraestructura`

Implementa la comunicación con sistemas externos:

| Clase | Responsabilidad |
| --- | --- |
| `ClienteHttp` | Ejecutar peticiones JSON con OkHttp y convertir errores en `ExcepcionServicioExterno` |
| `ClienteQdrant` | Implementar `AlmacenDocumental` y traducir fragmentos al protocolo de Qdrant |
| `ClienteVectoresSemanticos` | Implementar `GeneradorVectores` y adaptar el servicio Python |
| `ClienteOllama` | Implementar `ModeloLenguaje` y adaptar `/api/generate` |
| `ClienteOpenAI` | Implementar `ModeloLenguaje` y adaptar `/v1/responses` |
| `ClienteGemini` | Implementar `ModeloLenguaje` y adaptar `/v1beta/interactions` |
| `ClienteHttpAutenticado` | Ejecutar las solicitudes de OpenAI y Gemini y traducir fallos sin volcar credenciales ni cuerpos |
| `SolicitudOllama`, `RespuestaOllama` | Representar el protocolo de Ollama |
| `SolicitudVectores`, `RespuestaVectores` | Representar el protocolo del servicio Python |

Los detalles de URL, JSON y errores de proveedores deben mantenerse aquí. Cambiar el protocolo de un proveedor implica modificar su adaptador, no el dominio.

### `configuracion`

Es el punto de composición de la aplicación:

- `ConfiguracionPropiedades` habilita `PropiedadesRag`.
- `PropiedadesRag` agrupa y valida la configuración externa.
- `ConfiguracionHttp` crea `OkHttpClient` y `ClienteHttp`.
- `ConfiguracionAdaptadores` conecta los puertos con Qdrant, el servicio vectorial y un proveedor de lenguaje seleccionado al arrancar.
- `ConfiguracionIngesta` crea `ParametrosIngesta`.
- `ConfiguracionDominio` publica `CriterioPerfilLuchador`.
- `ConfiguracionWeb` configura CORS.

Las decisiones de ensamblado y las propiedades externas se modifican aquí y en `application.yml`.

### `error`

Mantiene un contrato uniforme de fallos:

- `ErrorApi` representa la respuesta HTTP de error.
- `ExcepcionServicioExterno` identifica la dependencia que falló y, cuando existe, su estado HTTP.
- `ExcepcionRecursoNoEncontrado` representa recursos inexistentes.
- `ManejadorGlobalExcepciones` traduce validaciones, archivos grandes, fallos de base de datos, dependencias y errores inesperados.

La API utiliza principalmente 400 para entradas inválidas, 404 para recursos inexistentes, 413 para archivos demasiado grandes, 503 para dependencias o base de datos no disponibles y 500 para errores no controlados.

## Dominio de luchadores

### `Luchador`

Es la entidad principal y utiliza `idDocumento` como identidad documental única. Conserva:

- Identidad y datos personales.
- Nacionalidad y fecha de nacimiento.
- Categoría, guardia y estilos.
- Altura y alcance.
- Récord y desglose de victorias.
- Debut, ranking, título y notas.

Además de exponer datos, contiene operaciones de dominio como `actualizarRecord`, `actualizarCategoriaPeso`, `actualizarGuardia`, `actualizarEstilosPelea`, `confirmarNombre` y `completarMetadatosCon`.

### `RecordCombates`

Es un objeto de valor inmutable. Rechaza cantidades negativas y evita que la suma de victorias por nocaut, sumisión y decisión supere el total. `normalizado` puede calcular el total si todo el desglose está disponible o descartar un desglose inconsistente.

### Categoría, guardia y estilo

`CategoriaPeso`, `Guardia` y `EstiloPelea` son objetos de valor, no enumerados. Verifican que el nombre exista y conservan el valor canónico.

Las fábricas pertenecen a aplicación porque interpretan texto externo. Por ejemplo, reconocer “peso pluma” y construir `CategoriaPeso("Featherweight")` es una decisión de adaptación lingüística, no una regla interna del objeto de valor.

### `CriterioPerfilLuchador`

Acepta un perfil cuando tiene nombre y al menos dos de las siguientes señales:

- Nacionalidad.
- Categoría.
- Estilo.
- Guardia.
- Fecha de nacimiento.
- Altura o alcance.
- Algún resultado del récord.

Este criterio evita persistir como luchador una extracción que solo contiene un nombre aislado.

### Conservación de metadatos

Cuando ya existe un perfil, `completarMetadatosCon` conserva los valores actuales y utiliza la nueva extracción para llenar campos faltantes. El nombre puede confirmarse por separado si `ExtractorNombreLuchador` encuentra una forma explícita en el documento.

Esta política prioriza estabilidad frente a sustitución automática. Si se necesita una actualización autoritativa de campos no nulos, debe definirse una operación distinta con reglas explícitas.

## Puertos y adaptadores

| Puerto | Necesidad de la aplicación | Adaptador actual |
| --- | --- | --- |
| `ModeloLenguaje` | Generar contenido a partir de una instrucción | `ClienteOllama`, `ClienteOpenAI` o `ClienteGemini` |
| `GeneradorVectores` | Convertir uno o varios textos en vectores | `ClienteVectoresSemanticos` |
| `AlmacenDocumental` | Administrar y buscar fragmentos documentales | `ClienteQdrant` |

La aplicación define los puertos con modelos propios. Los adaptadores traducen esos modelos al protocolo de cada proveedor.

`RAG_PROVEEDOR_LLM` elige el adaptador para clasificación, generación documental y extracción de metadatos. OpenAI y Gemini usan el transporte OkHttp configurado por Java y envían solicitudes independientes con `store: false`. `ClienteGemini` fija la revisión `2026-05-20` de Interactions y agrega `generation_config.thinking_level=low` en las tres operaciones. Cada adaptador convierte el texto final en `RespuestaGenerada` y traduce los fallos del proveedor a `ExcepcionServicioExterno`.

Para reemplazar Qdrant se implementa otro `AlmacenDocumental`. Para cambiar el proveedor vectorial se implementa otro `GeneradorVectores`.

Este diseño evita que `ServicioIngesta`, `ServicioClasificacionConsultas` y `ServicioConsultaDocumental` dependan de solicitudes o respuestas específicas de un proveedor.

## API HTTP

### Operaciones principales

| Método | Ruta | Entrada | Responsabilidad | Respuesta general |
| --- | --- | --- | --- | --- |
| `GET` | `/informacion` | Sin entrada | Informar sistema, dominio y documento aceptado | Objeto JSON descriptivo |
| `POST` | `/inicializar` | Sin entrada | Crear o validar la colección de Qdrant | Texto `ok` |
| `POST` | `/ingerir-pdf` | `rutaArchivo`, `idDocumento` como parámetros | Ingerir una ruta visible para el proceso Java | Texto descriptivo |
| `POST` | `/subir-pdf` | Multipart `archivo`, `idDocumento` | Recibir e ingerir un PDF | Objeto JSON con estado e identidad |
| `POST` | `/consultar` | JSON `SolicitudConsulta` | Clasificar y resolver una pregunta | `RespuestaConsulta` con texto y citas |
| `GET` | `/actuator/health` | Sin entrada | Comprobar el estado básico del proceso Java | Estado de Actuator |

`/ingerir-pdf` solo puede abrir rutas existentes dentro del entorno donde se ejecuta Java. Para archivos del equipo anfitrión resulta más directo utilizar `/subir-pdf`.

### Acceso REST a perfiles estructurados

| Método | Ruta | Responsabilidad |
| --- | --- | --- |
| `GET` | `/mcp/luchadores` | Listar todos los perfiles |
| `GET` | `/mcp/luchadores/{idDocumento}` | Buscar por identidad documental |
| `GET` | `/mcp/luchadores/nacionalidad/{nacionalidad}` | Buscar por nacionalidad exacta |
| `GET` | `/mcp/luchadores/categoria-peso/{categoriaPeso}` | Buscar por categoría exacta |
| `GET` | `/mcp/luchadores/estilo/{estilo}` | Buscar por estilo exacto |
| `GET` | `/mcp/luchadores/campeones` | Listar perfiles con título actual |
| `GET` | `/mcp/luchadores/nacidos-despues/{anio}` | Buscar nacidos después del inicio del año indicado |
| `GET` | `/mcp/luchadores/buscar?nombre=...` | Buscar por coincidencia parcial de nombre |

Estas rutas son endpoints REST de Spring MVC. El prefijo `/mcp` no implica que el backend implemente el protocolo MCP.

Ejemplos:

```powershell
curl.exe http://localhost:8080/informacion
curl.exe http://localhost:8080/mcp/luchadores
curl.exe http://localhost:8080/mcp/luchadores/ilia-topuria
curl.exe http://localhost:8080/mcp/luchadores/nacionalidad/Georgia
curl.exe http://localhost:8080/mcp/luchadores/campeones
curl.exe "http://localhost:8080/mcp/luchadores/buscar?nombre=Topuria"
```

## Configuración

La API obtiene sus valores predeterminados de `backend/Java/src/main/resources/application.yml`. Docker Compose proporciona las direcciones internas necesarias para los contenedores.

| Variable | Valor predeterminado | Uso |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/rag_fighters` | Conexión JDBC |
| `SPRING_DATASOURCE_USERNAME` | `rag_user` | Usuario de PostgreSQL |
| `SPRING_DATASOURCE_PASSWORD` | `rag_password` | Contraseña de PostgreSQL |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | `update` | Administración del esquema por Hibernate |
| `QDRANT_HOST` | `http://localhost:6333` | URL de Qdrant |
| `QDRANT_COLECCION` | `docs_chunks` | Colección documental |
| `QDRANT_VERSION` | `v1.20.0` | Etiqueta de imagen para Compose |
| `RAG_MODO_RECUPERACION` | `VECTORIAL` | `VECTORIAL`, `LEXICA` o `HIBRIDA` |
| `RAG_LIMITE_VECTORIAL`, `RAG_LIMITE_LEXICO` | `30`, `30` | Candidatos por rama híbrida |
| `RAG_CONSTANTE_RRF` | `60` | Constante de la fusión |
| `RAG_BM25_SATURACION`, `RAG_BM25_NORMALIZACION` | `1.2`, `0.75` | Parámetros `k` y `b` de BM25 |
| `RAG_TIEMPO_QDRANT_SEGUNDOS` | `10` | Límite de consulta del servidor Qdrant |
| `QDRANT_DIMENSIONES` | `384` | Dimensión esperada de cada vector |
| `QDRANT_DISTANCIA` | `Cosine` | Función de distancia |
| `QDRANT_UMBRAL_PUNTUACION` | `0.2` | Puntuación mínima de recuperación |
| `MODEL_NAME` | `sentence-transformers/all-MiniLM-L6-v2` | Modelo del servicio vectorial |
| `URL_VECTORES` | `http://localhost:9000/generar-vectores` | Endpoint de vectores |
| `RAG_PROVEEDOR_LLM` | `ollama` | Selecciona `ollama`, `openai` o `gemini` |
| `OLLAMA_URL` | `http://localhost:11434/api/generate` | Endpoint de Ollama |
| `OLLAMA_MODEL` | `llama3.1:8b-instruct-q4_K_M` | Modelo de lenguaje local |
| `OPENAI_MODEL` | — | ID de modelo obligatorio en modo OpenAI |
| `OPENAI_API_KEY` | — | Credencial del backend obligatoria en modo OpenAI |
| `GEMINI_MODEL` | — | ID de modelo obligatorio en modo Gemini |
| `GEMINI_API_KEY` | — | Credencial del backend obligatoria en modo Gemini |
| `HTTP_TIEMPO_CONEXION` | `30s` | Tiempo máximo para conectar con dependencias HTTP |
| `HTTP_TIEMPO_LECTURA` | `120s` | Tiempo máximo para leer una respuesta externa |
| `HTTP_TIEMPO_ESCRITURA` | `30s` | Tiempo máximo para enviar una petición externa |
| `CORS_ORIGENES` | `http://localhost:5173` | Orígenes permitidos por Spring |
| `INGESTA_TAMANIO_LOTE` | `8` | Textos enviados por lote al vectorizador |
| `INGESTA_TAMANIO_FRAGMENTO` | `600` | Tamaño máximo de fragmento en caracteres |
| `INGESTA_SOLAPAMIENTO` | `50` | Caracteres compartidos entre fragmentos consecutivos |

Dentro de Docker, `docker-compose.yml` sustituye `localhost` por los nombres de servicio correspondientes. El frontend utiliza `/api`, que Nginx redirige a `java-api:8080`. Nginx permite hasta 300 segundos para enviar y recibir una respuesta del proxy; las llamadas salientes de Java mantienen el límite de lectura configurado, de 120 segundos de forma predeterminada.

### Cambio del modelo vectorial

`MODEL_NAME` debe utilizarse tanto durante la construcción de la imagen como durante la ejecución del servicio Python. `QDRANT_DIMENSIONES` debe coincidir con la dimensión real producida por ese modelo.

Al inicializar una colección existente, `ClienteQdrant` comprueba dimensión y función de distancia. Si no coinciden, falla sin borrar los datos.

En los modos léxico e híbrido, la inicialización prepara un índice de texto sobre el payload existente con análisis en español. La aplicación verifica el esquema del índice y comprueba si faltan campos de texto antes de habilitar la búsqueda BM25. El detalle de actualización y evaluación está en la [especificación de recuperación híbrida](especificaciones/HU-IMP-13-BM25-RECUPERACION-HIBRIDA.md).

Para adoptar otra dimensión se debe elegir una de estas alternativas:

- Migrar los vectores existentes.
- Utilizar otro valor de `QDRANT_COLECCION`.
- Eliminar deliberadamente el volumen anterior si sus datos ya no son necesarios.

Cambiar solamente `MODEL_NAME` sin adaptar colección y dimensiones produce una configuración incompatible.

## Pruebas y cobertura

Las pruebas automatizadas disponibles pertenecen al backend Java.

Desde `backend/Java`:

```powershell
mvn test
```

Para ejecutar las pruebas, generar el informe JaCoCo y verificar los umbrales:

```powershell
mvn verify
```

El informe HTML queda en:

```text
backend/Java/target/site/jacoco/index.html
```

Maven exige al menos 90 % de cobertura para:

- Instrucciones.
- Líneas.
- Ramas.
- Complejidad.
- Métodos.
- Clases.

Surefire incluye las clases cuyo nombre comienza con `Prueba`. Los archivos reproducen la estructura de paquetes de producción.

Las pruebas de aplicación reemplazan mediante Mockito dependencias externas como `ModeloLenguaje`, `GeneradorVectores`, `AlmacenDocumental` y `RepositorioLuchadores`. De este modo comprueban decisiones de orquestación, ingesta, clasificación y consulta sin requerir Ollama, Qdrant o PostgreSQL reales.

Las validaciones deterministas se prueban localmente. Por ejemplo, `PruebaValidadorRespuestaDocumental` utiliza una instancia real del validador, y `PruebaServicioConsultaDocumental` conserva el validador real mientras sustituye los tres puertos externos.

Las pruebas de infraestructura comprueban la traducción de solicitudes y respuestas de `ClienteHttp`, `ClienteQdrant`, `ClienteVectoresSemanticos`, `ClienteOllama`, `ClienteOpenAI` y `ClienteGemini`. También existen pruebas para el controlador, configuración, dominio, normalización, fábricas y modelos internos.

El Dockerfile de Java construye el artefacto con `-DskipTests`; la validación completa debe ejecutarse explícitamente con `mvn verify`.

## Guía para continuar desarrollando

| Necesidad | Punto principal | Archivos o componentes relacionados |
| --- | --- | --- |
| Cambiar la clasificación | `ServicioClasificacionConsultas` | `TipoConsulta`, `ClasificacionConsulta`, `OrquestadorConsultas` |
| Agregar una estrategia de consulta | `OrquestadorConsultas` | Clasificador, nuevo servicio y modelos de aplicación |
| Agregar un filtro estructurado | `ServicioConsultasEstructuradas` | `RepositorioLuchadores`, fábricas si hay alias |
| Agregar un atributo de `Luchador` | `Luchador` | Extracción, normalizador, repositorio, respuestas y pruebas |
| Cambiar las reglas del récord | `RecordCombates` | `Luchador`, normalizador y extracción |
| Cambiar tamaño, lote o solapamiento | `ServicioIngesta` y `ParametrosIngesta` | `PropiedadesRag`, `application.yml`, pruebas |
| Cambiar el modelo vectorial | `MODEL_NAME` y `QDRANT_DIMENSIONES` | Dockerfile Python, Docker Compose, Qdrant y migración de datos |
| Elegir un proveedor de lenguaje | `RAG_PROVEEDOR_LLM` | `ConfiguracionAdaptadores` y configuración de Compose |
| Reemplazar Qdrant | Nueva implementación de `AlmacenDocumental` | `ConfiguracionAdaptadores` y estrategia de migración |
| Reemplazar el generador vectorial | Nueva implementación de `GeneradorVectores` | DTO de infraestructura y `ConfiguracionAdaptadores` |
| Cambiar la generación de respuestas | `ServicioConsultaDocumental` | `ModeloLenguaje`, `RespuestaGenerada`, pruebas |
| Cambiar la validación de citas | `ValidadorRespuestaDocumental` | `ResultadoValidacionDocumental`, `Cita`, pruebas |
| Cambiar la extracción estructurada | `ServicioExtraccionMetadatos` | `NormalizadorMetadatosLuchador`, dominio y pruebas |
| Agregar categorías, estilos, guardias o alias | Fábrica correspondiente | Objeto de valor y normalizador |
| Modificar endpoints | `ControladorRag` | DTO públicos y `ManejadorGlobalExcepciones` |
| Modificar el tratamiento de errores | `ManejadorGlobalExcepciones` | `ErrorApi` y excepciones específicas |
| Cambiar tiempos, URLs o CORS | `application.yml` y `PropiedadesRag` | Configuración específica y Docker Compose |

Todo cambio de comportamiento debe acompañarse con una prueba en el paquete equivalente de `backend/Java/src/test/java/com/rag`.

## Estructura relevante del repositorio

```text
RAG-MMA/
|-- backend/
|   |-- Java/
|   |   |-- src/main/java/com/rag/
|   |   |   |-- aplicacion/
|   |   |   |-- configuracion/
|   |   |   |-- dominio/
|   |   |   |-- dto/
|   |   |   |-- error/
|   |   |   |-- infraestructura/
|   |   |   |-- presentacion/
|   |   |   `-- repositorio/
|   |   |-- src/main/resources/application.yml
|   |   |-- src/test/java/com/rag/
|   |   |-- Dockerfile
|   |   `-- pom.xml
|   `-- rag/servicios/servicio-vectores/
|       |-- servicio.py
|       |-- requirements.txt
|       `-- Dockerfile
|-- frontend/
|   |-- src/
|   |   |-- componentes/
|   |   |-- servicios/api.ts
|   |   `-- Aplicacion.tsx
|   |-- nginx.conf
|   |-- Dockerfile
|   `-- package.json
|-- documentos-rag/
|-- docker-compose.yml
|-- test-rag.ps1
`-- README.md
```

`documentos-rag` contiene perfiles disponibles para pruebas manuales. `test-rag.ps1` comprueba contenedores, API, colección, generación de vectores, modelo, consulta y frontend contra el sistema iniciado. La documentación técnica debe mantenerse alineada con el código y con la configuración efectiva de Docker Compose.
