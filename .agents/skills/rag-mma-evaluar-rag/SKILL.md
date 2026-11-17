---
name: rag-mma-evaluar-rag
description: Diseñar o ejecutar evaluaciones reproducibles de recuperación, consultas estructuradas y respuestas de RAG-MMA. Usar para comparar configuraciones del RAG, preparar casos etiquetados o comprobar afirmaciones experimentales.
---

# Evaluar RAG-MMA

Leer [AGENTS.md](../../../AGENTS.md), IMP-04 e IMP-13 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md) y los apartados pertinentes de [bibliografía aplicada](../../../documentacion/BIBLIOGRAFIA_APLICADA.md). Esta skill guía el trabajo; no presupone que exista un evaluador automatizado ni una base experimental ya ejecutada.

Definir primero qué decisión se quiere tomar y contra qué configuración base se comparará. Registrar revisión de código, corpus y sus identificadores o hashes, preguntas, respuestas esperadas o evidencias, modelos y versiones, segmentación, filtros, `k`, umbral y configuración de generación. Mantener separados los casos usados para ajustar y para evaluar.

Incluir preguntas semánticas, estructuradas y combinadas; preguntas sin respaldo, filtros sin coincidencias y casos límite. Etiquetar por separado estrategia esperada, perfiles esperados y pasajes pertinentes. No convertir respuestas del propio modelo en verdad de referencia sin revisión.

Elegir medidas según la etapa: corrección de clasificación y filtros; recuperación de documentos o pasajes relevantes; exactitud de la respuesta; respaldo de afirmaciones y citas; abstención; tiempos y fallos. Explicar unidad, denominador y tratamiento de errores. La similitud vectorial y la existencia de `[C1]` no miden por sí solas veracidad.

Antes de ejecutar, comprobar servicios, corpus y costo de la corrida. Una petición de diseñar la evaluación no requiere iniciar servicios o descargar modelos. Las corridas con ingesta modifican datos: elegir un entorno aislado, conservar la base existente y registrar sus efectos.

Guardar entradas, configuración, respuestas sin corregir, citas, tiempos y errores con un identificador de corrida, sin secretos. Comparar variantes cambiando una decisión por vez cuando sea posible. Toda valoración semántica automática necesita criterios explícitos y una muestra revisada por una persona.

Informar resultados solamente con respaldo de los artefactos obtenidos. Separar observaciones de hipótesis y resultados de fuentes externas. Si falta ejecución o evidencia, dejar el experimento pendiente; no incorporar métricas estimadas a la memoria.
