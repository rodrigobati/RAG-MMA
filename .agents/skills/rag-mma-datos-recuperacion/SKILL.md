---
name: rag-mma-datos-recuperacion
description: Diagnosticar y reparar estados parciales o preparar respaldo y restauración de PostgreSQL y Qdrant en RAG-MMA. Usar ante diferencias entre perfiles y fragmentos, fallos de ingesta o recuperación de datos persistentes.
---

# Diagnóstico y recuperación de datos

Leer [AGENTS.md](../../../AGENTS.md), configuración y servicios de ingesta/extracción. Identificar base, colección, documento, volúmenes y entorno afectados antes de operar. El proyecto no incorpora todavía un procedimiento versionado de respaldo/restauración ni un registro completo de estados de ingesta.

## Diagnosticar antes de reparar

Reunir identidad documental, existencia y estado del perfil, fragmentos y procedencia, configuración vectorial y fallo observado. Un resultado de búsqueda con corte `k` no es un inventario completo de los puntos de un documento. Para reconciliar, usar una enumeración o conteo adecuado y declarar si la evidencia está incompleta.

Clasificar la diferencia: vectorización parcial, metadatos rechazados por criterio de perfil, fallo de extracción, fallo PostgreSQL, revisión incompatible o datos anteriores conservados. La ausencia de perfil no convierte automáticamente en inválidos los fragmentos: la implementación permite omitir metadatos después de guardarlos.

La entrada multipart elimina su temporal al terminar. No planificar una recuperación que dependa de ese archivo sin comprobar otra fuente conservada. Identificar el corpus o texto correcto y su versión; archivos con nombres similares no garantizan el mismo contenido.

Definir el estado esperado y la reparación mínima dentro del pedido. Recuperar una etapa faltante cuando sea posible, conservando la representación válida. Preparar y revisar el destino de una restauración; no sobrescribir datos ajenos al alcance ni usar vaciado de volúmenes como diagnóstico.

## Preparar respaldos coherentes

Para PostgreSQL, [pg_dump de la versión 16](https://www.postgresql.org/docs/16/app-pgdump.html) ofrece una copia lógica consistente de una base; comprobar versión de herramientas, formato y objetos necesarios para la recuperación. Esa consistencia relacional no incluye Qdrant.

Para Qdrant, elegir un mecanismo soportado por la versión y topología efectivas; consultar la [documentación de snapshots](https://qdrant.tech/documentation/operations/snapshots/). Registrar colección, alcance y compatibilidad de restauración, incluyendo configuración adicional que el mecanismo elegido no conserve.

Definir cómo se relacionan temporalmente ambas copias: coordinación de escrituras, revisiones o reconstrucción posterior según la garantía requerida. Conservar junto a los artefactos la configuración, versiones, corpus pertinente e instrucciones de restauración necesarias. Copiar un directorio de datos activo no demuestra una copia coherente del sistema completo.

## Probar la recuperación

Restaurar primero en destinos aislados e identificar qué se recreó o se reutilizó. Comprobar claves y restricciones, perfiles esperados, puntos, payload, dimensión/distancia y correspondencia documental. Incluir una consulta estructurada y una recuperación documental conocidas cuando sea necesario verificar el recorrido.

Registrar resultados y desviaciones antes de sustituir un entorno de trabajo. Tener archivos de copia o un comando escrito no demuestra restauración exitosa. Distinguir integridad restaurada de calidad semántica de las respuestas; esta última necesita evaluación.

Documentar qué quedó recuperado, qué falta y cómo repetir el procedimiento. IMP-02 e IMP-12 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md) conservan los pendientes de estados y restauración hasta contar con su implementación y evidencia.
