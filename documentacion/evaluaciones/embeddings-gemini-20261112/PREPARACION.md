# Embeddings de Gemini — preparación del 12 de noviembre de 2026

El usuario indicó usar Gemini y dejar de ejecutar modelos locales por ahora.
La evaluación de este directorio usa únicamente la API de Google para generar
embeddings; el ranking se calcula con operaciones numéricas convencionales.

## Verificado

- La credencial ya configurada permite consultar la lista de modelos de Gemini.
- Está disponible `gemini-embedding-001`, versión `001`, con límite de entrada
  informado por la API de 2048 tokens.
- Se probó realmente `batchEmbedContents` con dos textos sintéticos, sin usar
  fragmentos ni preguntas del corpus del usuario.
- Gemini devolvió dos vectores de 768 dimensiones. Se comprobó normalización L2.
- Se probó `countTokens`: las frases sintéticas ocuparon 9 y 7 tokens.
- Se enviaron tareas `RETRIEVAL_DOCUMENT` y `RETRIEVAL_QUERY`.

La primera petición sintética recibió HTTP 400 porque el endpoint batch real
rechazó el campo `autoTruncate`, aunque aparece en la documentación general de
embeddings. Se corrigió el ejecutor: ahora verifica la longitud de cada texto
mediante `countTokens` y se detiene si alguno excede el límite del modelo.
La petición sintética corregida terminó correctamente.

Evidencia: [prueba-sintetica.json](prueba-sintetica.json).
Ejecutor preparado: [evaluar.py](evaluar.py).

Referencias: [guía oficial de embeddings](https://ai.google.dev/gemini-api/docs/embeddings),
[referencia de embeddings](https://ai.google.dev/api/embeddings) y
[conteo de tokens](https://ai.google.dev/api/tokens).

## Ejecución autorizada y completada

El usuario autorizó expresamente el envío y la prueba ya se ejecutó. Los
[resultados de Gemini](RESULTADOS.md) sustituyen el estado pendiente de esta
preparación. No volver a pedir autorización para ese mismo envío ya autorizado.

Se usó [la copia de los 55 fragmentos](../embeddings-20261112/entrada.json)
de los cinco perfiles conservados, con sus dos preguntas originales. Solo se
enviaron los textos y las tareas de recuperación a Google, mediante la API
autenticada. Los vectores locales anteriores, las claves, el estado Git y los
metadatos de la entrada no se incluyeron en los cuerpos enviados.

La revisión automática inicialmente rechazó la ejecución por requerir permiso
expreso para ese corpus. El usuario lo concedió y el bloqueo quedó resuelto.
La prueba sintética fue anterior y está separada de los resultados con el corpus.

El comando ejecutado desde la raíz del repositorio fue:

    python -u documentacion/evaluaciones/embeddings-gemini-20261112/evaluar.py --entrada documentacion/evaluaciones/embeddings-20261112/entrada.json --salida documentacion/evaluaciones/embeddings-gemini-20261112 --env .env.gemini

El ejecutor lee la clave en memoria; no la imprime, no la guarda en artefactos
y no la incluye en la URL. La envía exclusivamente como cabecera de autenticación
a Google. Conserva solicitudes sin credenciales, respuestas, vectores, longitudes
y rankings. No utiliza Qdrant, PostgreSQL, un LLM generador ni modelos locales.

## Estado de la aplicación

Esta preparación no modificó la selección de proveedores de la aplicación ni
recargó su colección. En el código vigente, seleccionar Gemini como LLM todavía
no selecciona embeddings de Gemini: el generador vectorial está conectado al
servicio Python. La integración Java de embeddings remotos aún no se implementó.
No presentar la aplicación completa como migrada por haber probado esta API.
