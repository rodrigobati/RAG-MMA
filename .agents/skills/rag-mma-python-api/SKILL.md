---
name: rag-mma-python-api
description: Modificar contratos FastAPI y validaciones de entrada o salida del servicio vectorial de RAG-MMA. Usar al cambiar el endpoint de vectores, los modelos Pydantic o su compatibilidad con el cliente Java.
---

# Contratos del servicio vectorial

Leer [AGENTS.md](../../../AGENTS.md). El servicio está en `backend/rag/servicios/servicio-vectores/`; revisar `servicio.py`, `requirements.txt` y Dockerfile. La imagen usa Python 3.11 y los requisitos fijan FastAPI 0.115.6. Pydantic llega como dependencia transitiva: comprobar su versión efectiva antes de elegir validadores o configuración específicos de una versión.

## Seguir ambos extremos

La aplicación exportada es `aplicacion`. El contrato actual es `POST /generar-vectores`, con JSON `{"textos": ["..."]}` y respuesta `{"vectores": [[0.1, 0.2]]}`; ese vector abreviado ilustra la forma, no la dimensión configurada. `SolicitudVectores` y `RespuestaVectores` declaran listas, sin límites explícitos de cantidad o longitud.

Revisar `backend/Java/src/main/java/com/rag/infraestructura/ClienteVectoresSemanticos.java`, sus DTO en `infraestructura/vectores/dto/` y el puerto `GeneradorVectores`. Java consume lotes de fragmentos y también una lista de un texto para vectorizar una pregunta. Una salida debe conservar la asociación entre cada entrada y su vector.

## Especificar la validación pedida

Definir comportamiento para campo ausente, JSON inválido, lista vacía, elementos nulos, texto vacío o con espacios, tipos incorrectos y entradas que excedan los límites elegidos. Comprobar la coerción y las reglas efectivas de Pydantic; las anotaciones de tipos no definen por sí solas todos esos criterios.

La prueba Java `PruebaClienteVectoresSemanticos.admiteUnLoteVacio` acepta una respuesta vacía simulada. Antes de rechazar listas vacías en Python, revisar compatibilidad y acordar ese cambio de contrato; esa prueba no demuestra cómo responde el modelo real a la entrada vacía.

Conservar cantidad y orden de resultados. Para un cambio de validación vectorial, definir dimensión esperada y tratamiento de valores no finitos, vectores incompletos o resultados ausentes. Java compara cantidad durante la ingesta, pero el adaptador no hace una validación completa de la representación. Separar validación del servicio y defensa del consumidor según el alcance solicitado.

Mantener los nombres públicos `textos` y `vectores`, y las formas de lote y consulta individual. Si cambian, actualizar consumidor, DTO y pruebas relacionados. Python conserva la responsabilidad de vectorización; clasificación, recuperación y generación de respuestas siguen coordinadas por Java.

## Comprobar el contrato

Para cambios de código, probar solicitud, respuesta y errores con un sustituto controlado del modelo; comprobar Java si se modifica su contrato. La integración con modelo y HTTP reales requiere otra evidencia. El servicio todavía no tiene una suite Python propia: incorporar las pruebas necesarias cuando se implemente el comportamiento y registrar cómo ejecutarlas.

Consultar IMP-09 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md). Documentar límites y resultados realmente comprobados, sin presentar la escritura de una validación o esta skill como una implementación ya terminada.
