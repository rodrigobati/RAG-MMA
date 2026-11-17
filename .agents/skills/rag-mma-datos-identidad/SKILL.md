---
name: rag-mma-datos-identidad
description: Diseñar o modificar identidad y representación documental entre PostgreSQL y Qdrant en RAG-MMA. Usar al cambiar claves, campos persistidos, asociaciones de perfiles y documentos o políticas de actualización de metadatos.
---

# Identidad y representación de los datos

Leer [AGENTS.md](../../../AGENTS.md). Revisar `Luchador`, `RepositorioLuchadores`, modelos de fragmentos, payload de `ClienteQdrant` y servicios que crean o actualizan esas representaciones.

## Identificar claves y responsables

| Representación | Identidad y alcance actuales |
| --- | --- |
| Perfil PostgreSQL | Tabla `fighters`, clave numérica JPA y `doc_id` declarado obligatorio y único en la entidad. |
| Documento | `idDocumento` compartido por perfil y fragmentos; no equivale al nombre de una persona o del PDF. |
| Punto Qdrant | UUID calculado con identidad documental, página e índice de fragmento. |
| Evidencia de consulta | Identificadores de cita y localizador; consultar la skill de trazabilidad si cambian. |

Comprobar las restricciones del esquema real cuando se trabaje contra una base existente. Las anotaciones y pruebas con repositorios simulados no acreditan por sí solas que una restricción esté aplicada a esos datos.

Definir qué representación es responsable de cada dato y qué coincidencias necesita el cambio. El vínculo entre ambos almacenes se coordina en la aplicación; no hay una clave foránea relacional que garantice coherencia con Qdrant.

## Cambiar campos o normalización

Seguir cada atributo desde extracción y normalización hasta persistencia, consultas y DTO. Distinguir atributo Java, columna SQL y clave de payload. Por ejemplo, `idDocumento`, `doc_id` e `id_documento` pertenecen a contratos distintos; conservar sus traducciones.

Si se normaliza una identidad, revisar valores existentes y consumidores antes de cambiar mayúsculas, espacios o reglas de generación. Una sugerencia de ID del frontend no es una migración de los documentos ya almacenados. El nombre de archivo puede cambiar y los nombres de personas no constituyen por sí solos una clave inequívoca.

Para metadatos, conservar la diferencia entre ausencia, cero y falso. `completarMetadatosCon` mantiene valores existentes y completa los faltantes; cambiar esa política requiere definir cómo distinguir una corrección, una actualización temporal y una fuente conflictiva. La confirmación de un nombre explícito tiene su propio recorrido.

El criterio de perfil puede impedir persistir metadatos mientras los fragmentos ya quedaron guardados. Antes de clasificar esa diferencia como corrupción, comprobar el resultado esperado y la causa. Los estados y revisiones explícitos todavía pertenecen a los pendientes del plan.

## Verificar el modelo de datos

Probar creación, identidad repetida, actualización, campos ausentes y correspondencia entre representaciones. Una modificación de claves necesita además un tratamiento definido para datos anteriores y sus citas. Consultar IMP-05 e IMP-12 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md).

Para entidades y repositorios, la [skill de persistencia Java](../rag-mma-java-persistencia/SKILL.md) describe los límites de JPA. Para comprobar integridad efectiva, usar datos conocidos en almacenes aislados y declarar qué restricciones o asociaciones se verificaron realmente.
