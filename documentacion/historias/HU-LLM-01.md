# HU-LLM-01 — Elegir entre Ollama y OpenAI

Implementada. Validación con una clave y un modelo reales de OpenAI pendiente.

## Necesidad

Como responsable de ejecutar RAG-MMA, quiero elegir al arrancar entre el modelo local de Ollama y un modelo de OpenAI mediante una clave de API, para poder cargar PDFs y consultar el mismo corpus con cualquiera de los dos proveedores.

## Criterios de aceptación

| ID | Escenario | Resultado esperado |
| --- | --- | --- |
| CA-01 | Arranque habitual | RAG-MMA usa Ollama por defecto y arranca sin una clave de OpenAI. |
| CA-02 | Arranque con OpenAI | El backend usa OpenAI para clasificar, generar y extraer metadatos. Docker arranca sin `ollama` ni `ollama-init`. Si falta la clave o el modelo, el backend detiene el arranque e indica qué configuración falta. |
| CA-03 | Clasificación de consultas | Con cada proveedor, las preguntas de prueba siguen los recorridos estructurado, documental y combinado esperados. En el recorrido combinado, un filtro interpretado sin coincidencias devuelve un resultado vacío. |
| CA-04 | Respuesta documental | La síntesis en español usa citas que apuntan a los pasajes recuperados. Si la síntesis no pasa la validación, se devuelven los pasajes. Si no hay evidencia, se informa que es insuficiente. |
| CA-05 | Carga de un PDF nuevo | Con cada proveedor, un PDF de prueba con datos suficientes queda indexado en Qdrant y su perfil queda guardado en PostgreSQL con el mismo `idDocumento`. |
| CA-06 | Falla del proveedor | Si falla la clasificación, se aplica la alternativa semántica existente. Si falla la generación por un error del proveedor, se usa el manejo de errores de dependencias. Si falla la extracción, se conserva la ingesta vectorial y el diagnóstico deja constancia de que faltan los metadatos. Los registros y mensajes de error excluyen la clave. |

## Alcance técnico

1. **Backend.** Agregar `ClienteOpenAI` detrás de `ModeloLenguaje` y elegir un proveedor por arranque mediante `RAG_PROVEEDOR_LLM`. Leer `OPENAI_API_KEY` y `OPENAI_MODEL` en el backend. Reutilizar los prompts, validadores, contratos HTTP y almacenamiento actuales. Queda por elegir el modelo según el acceso del proyecto de OpenAI.
2. **Adaptador.** Usar Responses API con `store: false`. Enviar la pregunta para clasificar, la pregunta y los pasajes recuperados para generar la síntesis, y el texto extraído del PDF para obtener metadatos. Convertir la respuesta a `RespuestaGenerada` y traducir los fallos al manejo de dependencias de RAG-MMA. [Documentación oficial de Responses API](https://developers.openai.com/api/docs/guides/migrate-to-responses)
3. **Docker y documentación.** Preparar un archivo de Compose para OpenAI, adaptar `test-rag.ps1` y documentar cómo alternar entre proveedores conservando los volúmenes.

## Configuración local de OpenAI

Usar una clave de un proyecto de OpenAI Platform con acceso al modelo elegido. La persona que ejecute RAG-MMA cargará la clave directamente en `.env.openai`, en la raíz del repositorio. Git ya ignora ese archivo mediante la regla `.env.*`. Los valores de abajo son marcadores de ejemplo. [Claves de API de OpenAI](https://developers.openai.com/api/docs/guides/api-keys)

```dotenv
OPENAI_API_KEY=CLAVE_DE_EJEMPLO
OPENAI_MODEL=ID_DEL_MODELO_HABILITADO
```

El archivo de Compose para OpenAI selecciona `RAG_PROVEEDOR_LLM=openai` y pasa `OPENAI_API_KEY` y `OPENAI_MODEL` únicamente a `java-api`. Java usa la clave para autenticar las solicitudes a OpenAI. Si falta alguna de esas dos variables en modo OpenAI, el mensaje de arranque identifica la variable por su nombre. [Variables de entorno de Docker Compose](https://docs.docker.com/compose/how-tos/environment-variables/variable-interpolation/)

Comando desde la raíz del repositorio.

```powershell
docker compose --env-file .env.openai -f docker-compose.yml -f docker-compose.openai.yml up -d --build
```

## Verificación y revisión

- **CA-01 y CA-02.** Probar el ensamblado de Spring, validar ambas configuraciones con `docker compose config --quiet` y comprobar los servicios activos en cada arranque. Cubrir clave y modelo ausentes con pruebas de configuración.
- **CA-03 y CA-04.** Usar el mismo corpus, índice y preguntas con ambos proveedores. Registrar el recorrido, el resultado y la procedencia de las citas. Cubrir también la síntesis inválida, la falta de evidencia y el filtro sin coincidencias.
- **CA-05.** Cargar el mismo PDF con un ID nuevo en cada modo en un entorno con datos de prueba aislados. Consultar Qdrant y PostgreSQL para comprobar los fragmentos y el perfil efectivamente guardados.
- **CA-06.** Simular fallos de autenticación, cuota, tiempo de espera y respuestas incompletas. Comprobar el diagnóstico y el resultado de cada etapa afectada.

Ejecutar `mvn verify` en `backend/Java/`. Las pruebas del adaptador usan una clave ficticia y respuestas simuladas. Usar la clave real para la comprobación con OpenAI y registrar el modelo habilitado que se usó.

### Evidencia de implementación

- `mvn verify` pasó con 194 pruebas correctas y dos pruebas de integración o evaluación omitidas. JaCoCo cumplió los umbrales. Las pruebas nuevas cubren el contrato simulado de OpenAI, la selección de un único proveedor y la configuración requerida.
- Las dos configuraciones pasaron `docker compose config --quiet`. Un proyecto Docker aislado arrancó en modo OpenAI con una clave ficticia y la API Java respondió `UP` sin iniciar `ollama` ni `ollama-init`.
- Con el mismo JAR y Ollama `llama3.1:8b-instruct-q4_K_M`, se cargó `topuria.pdf` en bases temporales. Se verificaron el perfil en PostgreSQL y 11 fragmentos en Qdrant. Respondieron la consulta estructurada, la documental con cuatro citas y la combinada con dos citas.

## Cierre

El adaptador, el arranque y las instrucciones están disponibles. Para cerrar la aceptación con OpenAI, configurar un modelo habilitado y comprobar una ingesta y las consultas con la API real.
