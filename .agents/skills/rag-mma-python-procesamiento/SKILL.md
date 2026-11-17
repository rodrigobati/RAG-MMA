---
name: rag-mma-python-procesamiento
description: Modificar lotes, límites, concurrencia o validación numérica de la vectorización en RAG-MMA. Usar ante consumo excesivo de recursos, textos extensos, resultados desalineados o propuestas de optimización de inferencia.
---

# Procesamiento y recursos de vectorización

Leer [AGENTS.md](../../../AGENTS.md), el servicio Python y los consumidores de `GeneradorVectores`. Delimitar el criterio pedido antes de cambiar tamaños o concurrencia; los límites del servicio y los presupuestos generales siguen pendientes en IMP-07 e IMP-09 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md).

## Distinguir los tamaños

Java fragmenta documentos y envía lotes, inicialmente de ocho fragmentos según configuración. Python recibe toda la lista y llama a `modelo.encode` sin especificar `batch_size`. El lote HTTP y el lote interno del modelo son decisiones distintas. La [implementación de SentenceTransformer 3.3.1](https://github.com/huggingface/sentence-transformers/blob/v3.3.1/sentence_transformers/SentenceTransformer.py) expone `batch_size` para la inferencia y conserva el orden de salida; comprobar ese contrato al modificar el procesamiento.

Definir por separado cantidad de textos, longitud por elemento, volumen total por solicitud y trabajo concurrente. Elegir límites a partir del modelo y los recursos del entorno; ocho textos en el cliente no impiden que otro consumidor envíe una solicitud excesiva.

Para textos largos, comprobar tokenizador y límite efectivo del modelo. La [ficha de all-MiniLM-L6-v2](https://huggingface.co/sentence-transformers/all-MiniLM-L6-v2) documenta truncamiento predeterminado tras 256 word pieces. Los caracteres de la fragmentación Java no equivalen a esos tokens: acordar cómo rechazar, informar o procesar un exceso, conservando procedencia y sin atribuir cobertura a texto no representado.

## Preservar los resultados

Mantener un vector por texto y su posición original, incluso al dividir trabajo o ejecutar lotes internos. Para validar una representación, comprobar dimensión esperada y números finitos antes de devolver o almacenar resultados. La normalización se solicita actualmente al modelo; si se verifica su norma, usar una tolerancia numérica justificada y definir el tratamiento de salidas inválidas.

Comprobar lotes vacíos según el contrato y evitar concatenaciones que conviertan un vector individual en una lista plana. La conversión actual usa `.tolist()` y el DTO de salida declara una lista de listas. Una matriz con forma incorrecta no se corrige agregando ceros o descartando resultados silenciosamente.

## Concurrencia y medición

El endpoint actual es una función `def` con inferencia síncrona. FastAPI ejecuta estas operaciones mediante un pool de hilos, según su [documentación de concurrencia](https://fastapi.tiangolo.com/async/#path-operation-functions). Cambiar la firma a `async def` no vuelve asíncrono el cálculo del modelo. Evaluar CPU, memoria, solicitudes simultáneas y comportamiento del objeto compartido antes de aumentar paralelismo o workers.

Medir tiempo, tamaño del trabajo y recursos en condiciones equivalentes antes/después. Distinguir carga inicial, inferencia y transporte; conservar evidencia y fallos. Un timeout del cliente Java no demuestra que el cálculo Python se haya detenido. Si se agregan límites o control de saturación, definir su respuesta y comprobar al consumidor sin extender el pedido a una cola o arquitectura nueva por defecto.

Probar fronteras de lote, cantidades y orden con un modelo sustituto; verificar rendimiento y propiedades numéricas reales en una corrida separada. Las mediciones con un sustituto no acreditan tiempos, memoria ni calidad del modelo real.
