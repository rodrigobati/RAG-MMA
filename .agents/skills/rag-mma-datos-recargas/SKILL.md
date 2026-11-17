---
name: rag-mma-datos-recargas
description: Diseñar o implementar sustitución de documentos, idempotencia y coordinación de cargas concurrentes entre PostgreSQL y Qdrant en RAG-MMA. Usar cuando el objetivo sea conservar una revisión válida y evitar estados mezclados.
---

# Recargas, publicación y concurrencia

Leer [AGENTS.md](../../../AGENTS.md), la [skill de ingesta](../rag-mma-ingesta/SKILL.md) y los pendientes IMP-01, IMP-02 e IMP-05 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md). El objetivo de esta skill es definir garantías sobre el estado persistido, conservando el alcance del pedido.

## Reconstruir la secuencia de escrituras

Actualmente se eliminan puntos por `doc_id`, se guardan lotes vectoriales y después se intenta actualizar el perfil. El adaptador Qdrant usa `wait=true` en las peticiones de escritura y eliminación; eso no convierte toda la secuencia ni la escritura PostgreSQL en una única transacción.

Los IDs de puntos son deterministas. Un upsert sobre un ID existente puede sustituir sus datos, conforme a la [referencia de Qdrant](https://api.qdrant.tech/api-reference/points/upsert-points). La estabilidad de IDs no acredita publicación atómica ni elimina puntos anteriores cuyos índices ya no aparecen en un documento más corto.

Identificar qué puede observar una consulta durante cada etapa y qué queda después de un fallo. Diferenciar repetición de la misma operación de una revisión nueva del documento o del modelo vectorial. Una actualización de metadatos que conserva valores previos también necesita una política explícita para representar la revisión deseada.

## Definir la garantía pedida

Especificar revisión consultable, condiciones de publicación, estado parcial y recuperación. Evaluar preparación de una revisión y publicación posterior cuando sea necesario proteger la anterior; el esquema actual no incorpora esa gestión. Si se introduce revisión, coordinar identidad de puntos, payload, datos relacionales y filtros de lectura para evitar que las versiones se sobrescriban o se mezclen.

Una transacción JPA solo abarca sus recursos administrados; no revierte HTTP hacia Qdrant. Diseñar la coordinación de efectos y recuperación que falte en vez de declarar atomicidad distribuida por una anotación.

Para concurrencia, definir la unidad de coordinación, normalmente el documento, y su alcance real. Un bloqueo local de proceso no coordina varias instancias. Si se elige bloqueo relacional, considerar también documentos nuevos que aún no tienen fila: los bloqueos de fila afectan a las filas obtenidas, como documenta [PostgreSQL 16](https://www.postgresql.org/docs/16/explicit-locking.html). Elegir el mecanismo mínimo que satisfaga el despliegue y las garantías solicitadas.

Definir quién puede publicar y cómo se reconoce una operación anterior o repetida. Los reintentos necesitan condiciones de idempotencia, cantidad y presupuesto; no repetir indiscriminadamente la eliminación de una representación válida.

## Comprobar con fallos controlados

Probar recarga idéntica, documento más corto, PDF vacío y error entre lotes, durante publicación o al guardar metadatos. Intercalar dos cargas del mismo documento y de documentos diferentes de forma controlada; comprobar qué versión queda consultable y que no se mezclan sus perfiles y pasajes.

Usar almacenes y corpus aislados para estas pruebas. Relacionar cada garantía con evidencia de coordinación y persistencia real; los mocks por sí solos no demuestran concurrencia distribuida. Mantener las migraciones y estados nuevos como propuestas hasta implementarlos y verificarlos. Ejecutar las comprobaciones de código correspondientes al cambio.
