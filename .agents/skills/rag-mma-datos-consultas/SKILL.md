---
name: rag-mma-datos-consultas
description: Verificar o cambiar semántica de consultas PostgreSQL y filtros de payload Qdrant en RAG-MMA. Usar al comprobar conjuntos de perfiles, nulos, límites, asociación por doc_id o rendimiento de acceso a los datos.
---

# Consultas y filtros sobre los almacenes

Leer [AGENTS.md](../../../AGENTS.md). Seguir el criterio desde `ServicioConsultasEstructuradas` y `RepositorioLuchadores` hasta el filtro construido por `ClienteQdrant`, según el recorrido afectado. Delimitar qué perfiles y documentos deberían pertenecer al resultado.

## Semántica relacional

Construir datos conocidos con casos que cumplen todos los criterios, solo algunos o ninguno. Incluir valores ausentes y fronteras exactas. Las consultas JPQL se expresan con atributos de entidad; el esquema usa columnas como `birth_date`, `total_wins` y `title_holder`.

Definir operadores inclusivos o estrictos y combinación de condiciones antes de escribir la consulta. `BETWEEN` incluye extremos y las comparaciones ordinarias con `NULL` producen valor desconocido, según [PostgreSQL 16](https://www.postgresql.org/docs/16/functions-comparison.html). No tratar automáticamente un título desconocido como falso o un récord incompleto como cero para simplificar el filtro.

Revisar rangos de año, condiciones numéricas independientes y campos agregados que admiten nulos. Usar [HU-IMP-03](../../../documentacion/historias/HU-IMP-03.md) para los defectos temporales y numéricos ya documentados. Esa historia sigue pendiente; reproducir los resultados contra datos conocidos al implementarla.

Mantener consultas parametrizadas. En búsquedas parciales con `LIKE`, explicitar si los caracteres de patrón forman parte del contrato o deben interpretarse literalmente. Comprobar alias y normalización del dominio en vez de asumir que nombres canónicos, texto del usuario y valores persistidos son iguales.

## Selección en Qdrant

El filtro combinado usa `doc_id` y una coincidencia sobre los IDs seleccionados en PostgreSQL. Conservar valores, tipos y semántica exacta de esa asociación. Un resultado relacional vacío debe terminar en el orquestador: enviar una lista vacía al adaptador actual deja la búsqueda sin restricción.

Distinguir consulta estructurada no interpretada, consulta válida vacía y error del almacén. No convertir un fallo de datos o un filtro incorrecto en una búsqueda más amplia que pueda responder sobre otros luchadores.

Verificar el filtro junto con dimensión/distancia, umbral y corte si el cambio involucra recuperación. La [skill de recuperación y contexto](../rag-mma-recuperacion-contexto/SKILL.md) trata selección y presentación del contexto; esta skill comprueba los conjuntos y condiciones sobre los datos.

## Rendimiento y evidencia

Separar exactitud del resultado y costo de obtenerlo. Identificar carga de todos los perfiles, intersecciones en memoria y consultas repetidas antes de agregar índices. Para un problema medido, conservar tamaño de datos, consulta, plan y tiempos comparables. [EXPLAIN de PostgreSQL 16](https://www.postgresql.org/docs/16/sql-explain.html) distingue estimaciones de ejecución real: `ANALYZE` ejecuta la sentencia, por lo que su alcance y efectos deben ser conocidos.

Los mocks permiten comprobar argumentos y coordinación, pero no ejecutan JPQL ni filtros reales. Para acreditar esos contratos, usar PostgreSQL/Qdrant aislados y resultados esperados identificables. Ejecutar `mvn verify` cuando cambie código Java e indicar qué comprobaciones de los almacenes quedaron pendientes.
