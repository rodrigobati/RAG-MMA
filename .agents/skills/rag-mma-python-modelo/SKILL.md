---
name: rag-mma-python-modelo
description: Cambiar configuración, carga o ciclo de vida del modelo SentenceTransformer de RAG-MMA. Usar al modificar MODEL_NAME, reproducibilidad, dispositivo, disponibilidad inicial o compatibilidad de las representaciones almacenadas.
---

# Modelo vectorial y ciclo de vida

Leer [AGENTS.md](../../../AGENTS.md). Seguir `servicio.py`, `requirements.txt`, Dockerfile y la definición `servicio-vectores` de `docker-compose.yml`. La versión declarada de Sentence Transformers es 3.3.1 y la de Transformers es 4.48.1. Docker instala PyTorch 2.5.1 desde el índice para CPU, fuera de `requirements.txt`.

## Configuración actual

`MODEL_NAME` selecciona inicialmente `sentence-transformers/all-MiniLM-L6-v2`. Docker lo utiliza como argumento de build, lo establece como variable y precarga el modelo durante la construcción. Compose también proporciona la variable al contenedor. Una selección distinta en ejecución puede requerir recursos que no estaban en la imagen: comprobar descarga, caché y disponibilidad antes de prometer arranque sin red.

`servicio.py` construye `SentenceTransformer(nombre_modelo)` al importar el módulo, antes de atender peticiones. Los requests usan ese objeto compartido y llaman a `encode` con `normalize_embeddings=True`. Importar el módulo para una prueba también puede inicializar o descargar el modelo si no se sustituye previamente.

Si el pedido requiere separar carga y aplicación, evaluar una fábrica o el mecanismo [lifespan de FastAPI](https://fastapi.tiangolo.com/advanced/events/) para administrar recursos compartidos de arranque y cierre. Esa capacidad todavía no está implementada en el servicio. Conservar el objeto exportado o coordinar el comando de Uvicorn si cambia la entrada.

## Cambiar una representación

Registrar modelo, revisión cuando esté disponible, configuración de vectorización y dimensión observada. La [ficha del modelo inicial](https://huggingface.co/sentence-transformers/all-MiniLM-L6-v2) describe vectores de 384 componentes; el proyecto configura inicialmente esa dimensión en Qdrant. Verificar el modelo realmente utilizado antes de asumir compatibilidad por el nombre o la configuración de Java.

Conservar compatibilidad entre vectores de documentos y preguntas. Dos modelos de igual dimensión pueden representar espacios distintos. Antes de sustituir modelo, revisión o normalización, analizar colección, identificadores de representación y reingesta necesaria; no borrar colecciones ni mezclar índices como solución automática.

Comprobar la configuración de Java en `application.yml` y `PropiedadesRag`, y la inicialización de Qdrant. Si se introduce información de modelo o revisión en una ruta nueva, definir el contrato y sus consumidores; `/docs` no es actualmente una consulta de compatibilidad vectorial.

## Evidencia y límites

Para una modificación de carga, probar selección de configuración, creación del modelo, fallo de arranque y reutilización sin construir uno por petición. Separar pruebas con sustituto del modelo de las que usan pesos reales. Considerar memoria por proceso antes de multiplicar workers.

Cambiar de modelo exige comparación sobre el corpus y preguntas de MMA en español si se pretende afirmar una mejora. Consultar la [bibliografía aplicada](../../../documentacion/BIBLIOGRAFIA_APLICADA.md) y la evaluación pendiente del plan. Registrar resultados observados; una dimensión compatible o una construcción Docker exitosa no acredita calidad semántica.
