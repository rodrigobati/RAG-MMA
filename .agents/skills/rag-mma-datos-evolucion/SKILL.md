---
name: rag-mma-datos-evolucion
description: Diseñar o implementar evolución de esquema, índices y colecciones de RAG-MMA preservando datos existentes. Usar al introducir migraciones, cambiar representación vectorial, revisar índices o preparar una actualización de los almacenes.
---

# Evolución de esquema e índices

Leer [AGENTS.md](../../../AGENTS.md), entidades, consultas, `ClienteQdrant`, propiedades y Compose. PostgreSQL usa la imagen 16 y Hibernate se configura inicialmente con `ddl-auto=update`; no hay un sistema de migraciones versionadas. Qdrant usa una etiqueta `latest`: comprobar la versión desplegada antes de aplicar procedimientos o API de documentación actual.

## Definir compatibilidad y transición

Identificar cambio de esquema o representación, datos existentes, lectores/escritores afectados y posibilidad de volver al estado anterior. Para un atributo, seguir extracción, normalización, entidad, consultas y contratos públicos. Separar un renombrado de código del cambio de columna, clave de payload o significado persistido.

Si se incorpora una herramienta de migración, elegirla y configurarla dentro del alcance del pedido. Definir cómo reconocer la base inicial sin recrearla y cómo aplicar cambios a un entorno vacío y otro con datos previos. Incluir llenado de datos y restricciones nuevas solo después de comprobar qué valores reales las satisfacen.

Una anotación JPA o un arranque sin errores no acredita la transformación de todos los datos. Mantener verificaciones de estructura y contenido, y un procedimiento de recuperación apropiado al cambio. IMP-12 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md) sigue pendiente.

## Colecciones y modelos

La inicialización actual de `ClienteQdrant` crea la colección o, ante el conflicto esperado, consulta dimensión y distancia existentes. Si son incompatibles, informa el problema. Mantener esa detección; no borrar automáticamente la colección para hacer coincidir configuración.

Igual dimensión y distancia no garantizan que vectores de modelos diferentes sean compatibles. Para cambiar modelo, revisión o representación, definir nueva colección o estrategia de transición, reingesta, lectura activa y validación. Si se plantea usar revisiones o alias, diseñar su contrato y recuperación: el cliente actual no implementa esa publicación.

Conservar payload y procedencia al reconstruir índices. Una representación enriquecida para búsqueda no reemplaza el texto original como evidencia. Coordinar cambios de esquema documental con las skills de identidad e ingesta cuando correspondan.

## Elegir índices por el acceso real

Identificar consulta, volumen, selectividad y costo antes de agregar un índice. En PostgreSQL, contrastar plan y datos conocidos; no suponer que cualquier índice acelera búsquedas con funciones o comodines. Considerar costo de escritura, construcción y bloqueos dentro del procedimiento de cambio.

En Qdrant, el índice vectorial y los índices de payload cumplen funciones distintas. El filtro actual utiliza `doc_id`; evaluar su tipo y uso con la [documentación de indexación](https://qdrant.tech/documentation/manage-data/indexing/) y la versión efectiva antes de incorporar un índice. Los índices consumen recursos y pueden afectar la preparación de los datos; registrar la decisión y medir el resultado cuando se afirme una mejora.

## Evidencia de cierre

Probar instalación desde cero, transición con datos anteriores, consultas antes/después y recuperación de una aplicación interrumpida cuando el cambio pueda quedar parcial. Ejecutar verificaciones del código modificado y comprobar los efectos en almacenes aislados. Informar migraciones e índices realmente aplicados, entornos comprobados y pendientes. Crear esta skill no instala herramientas ni migra ninguna base.
