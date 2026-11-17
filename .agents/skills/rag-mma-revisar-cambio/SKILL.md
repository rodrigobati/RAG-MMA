---
name: rag-mma-revisar-cambio
description: Revisar un diff, commit o cambio de RAG-MMA para encontrar errores funcionales, regresiones y problemas de contratos o datos. Usar cuando se solicite revisión de código o verificación de un cambio.
---

# Revisar un cambio en RAG-MMA

Leer [AGENTS.md](../../../AGENTS.md). Delimitar el diff solicitado y distinguir modificaciones previas del trabajo a revisar. Si no se indica un commit o rama, revisar el estado de trabajo y aclarar ese alcance.

Relacionar la implementación con el pedido o historia y sus criterios. Leer consumidores y pruebas de los componentes cambiados; no limitarse a las líneas del diff. Priorizar fallos reproducibles, pérdida de datos, filtros incorrectos, contratos incompatibles y regresiones de citas o alternativas de consulta.

Según el área, comprobar:

- Ingesta: identidad, recarga, concurrencia, fallos parciales y trazabilidad entre Qdrant y PostgreSQL.
- Consultas: límites temporales, asociación de cada número con su atributo, alias, nulos y diferencia entre ausencia de filtro y ausencia de resultados.
- Contratos: DTO Java y TypeScript, estados HTTP, payloads de proveedores y dimensiones vectoriales.
- Evidencia: referencias existentes frente a respaldo semántico real; simulaciones frente a servicios y persistencia reales.

Ejecutar controles pertinentes si el entorno lo permite. El control rápido es `node scripts/ia/validar-cambio.mjs`; la validación por área está en AGENTS.md. No afirmar que una prueba pasó por leerla ni levantar servicios para revisar documentos.

Presentar hallazgos accionables con prioridad, archivo y línea, condición que activa el fallo e impacto. Distinguir defectos introducidos, problemas previos relevantes e incertidumbres. Evitar observaciones de estilo sin consecuencia concreta. Si no hay hallazgos, indicarlo y mencionar límites de verificación. Una solicitud de revisión no autoriza por sí sola reescribir la implementación.
