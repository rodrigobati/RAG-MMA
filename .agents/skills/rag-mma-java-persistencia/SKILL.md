---
name: rag-mma-java-persistencia
description: Modificar entidades JPA, consultas de RepositorioLuchadores y límites transaccionales del backend Java de RAG-MMA. Usar ante cambios de datos, filtros, actualización de perfiles o coordinación de persistencia con Qdrant.
---

# Persistencia y consultas desde Java

Leer [AGENTS.md](../../../AGENTS.md) y seguir el cambio por `Luchador`, `RepositorioLuchadores` y el servicio que interpreta o actualiza los datos. Las rutas Java parten de `backend/Java/src/main/java/com/rag/`.

## Identidad y representación

`Luchador.id` es la clave JPA numérica. `idDocumento`, persistido como `doc_id`, vincula el perfil con Qdrant y tiene una restricción de unicidad. Conservar esa distinción en búsquedas, actualizaciones y pruebas.

Revisar los nombres de columnas y tipos de `dominio/Luchador.java`; la tabla actual es `fighters`. En JPQL se usan atributos de la entidad, que pueden diferir de columnas, accesores y objetos de valor. Por ejemplo, la categoría se conserva en un campo de texto y se expone también como `CategoriaPeso`.

Al agregar o cambiar un atributo, seguir extracción, normalización, reglas de dominio, persistencia y contrato público. Conservar diferencias entre ausencia, cero y falso. Revisar `completarMetadatosCon` y su política de actualización antes de sustituir datos existentes.

## Semántica de las consultas

- Mantener parámetros tipados en las consultas; separar la interpretación del texto de su ejecución. Comprobar operadores estrictos o inclusivos, nulos, rangos y alias con ejemplos de aceptación.
- Para límites por año, definir explícitamente qué fechas incluye cada expresión y probar el último día anterior, el primero del año y el primero posterior. Los límites actuales tienen defectos pendientes en IMP-03.
- Para preguntas con varios atributos numéricos, asociar cada operador y número a su campo. Una comparación extraída de la pregunta no debe reutilizarse indistintamente para victorias y derrotas.
- Preservar la diferencia entre filtro no interpretado y filtro interpretado sin resultados. El orquestador debe resolver este último caso antes de llamar a Qdrant, donde una lista vacía de IDs representa ausencia de restricción.

Usar [HU-IMP-03](../../../documentacion/historias/HU-IMP-03.md) y los criterios del pedido para cambios de filtros. Es una historia pendiente, no un resultado ya verificado.

## Transacciones y fallos parciales

Identificar las escrituras que deben confirmarse o revertirse juntas y el gestor transaccional que realmente las administra. Si se agrega `@Transactional`, comprobar su invocación mediante Spring, el alcance y las excepciones que provocan rollback. La [referencia de Spring 6.1](https://docs.spring.io/spring-framework/docs/6.1.x/javadoc-api/org/springframework/transaction/annotation/Transactional.html) establece que, sin reglas personalizadas, `RuntimeException` y `Error` provocan rollback; las excepciones comprobadas no lo hacen.

La ingesta actual escribe en Qdrant y luego intenta extraer y guardar metadatos; la extracción captura fallos. Una transacción JPA no revierte las llamadas HTTP a Qdrant. Analizar publicación, recuperación e idempotencia de ese recorrido cuando formen parte de la tarea; no declarar consistencia distribuida por agregar una anotación. Consultar IMP-01, IMP-02 e IMP-05 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md).

Antes de cambiar esquema, comprobar los datos existentes y cómo se aplicará la modificación. El proyecto usa `ddl-auto=update` y todavía no incorpora migraciones versionadas. No presentar una migración propuesta como ya disponible ni recrear bases para hacer pasar una comprobación.

## Evidencia

Las pruebas con Mockito verifican selección de métodos, argumentos y manejo de resultados. Para validar JPQL, restricciones, persistencia y rollback se necesita una prueba con persistencia real apropiada al comportamiento. Si requiere incorporar soporte de integración, hacerlo dentro del alcance acordado y distinguirlo de las suites existentes. Ejecutar `mvn verify` para cambios Java y declarar expresamente cualquier semántica de base de datos que quede sin comprobar.
