---
name: rag-mma-java-arquitectura
description: Diseñar o modificar límites entre capas, casos de uso, puertos, adaptadores e inyección de dependencias del backend Java de RAG-MMA. Usar al incorporar integraciones o redistribuir responsabilidades entre componentes.
---

# Arquitectura del backend Java

Leer [AGENTS.md](../../../AGENTS.md) y comprobar `backend/Java/pom.xml`. La base declarada es Java 17 con Spring Boot 3.3.2. Las rutas de código siguientes parten de `backend/Java/src/main/java/com/rag/`.

## Localizar la responsabilidad

Antes de editar, identificar el comportamiento pedido, quién lo decide, quién lo ejecuta y quién consume el resultado. Seguir el recorrido desde el punto de entrada hasta sus colaboradores y pruebas.

| Ubicación | Responsabilidad y referencias actuales |
| --- | --- |
| `dominio/` | Identidad, valores e invariantes; `Luchador`, `RecordCombates` y `CriterioPerfilLuchador`. |
| `aplicacion/` | Coordinación de ingesta, clasificación, consultas, extracción y evidencia. |
| `aplicacion/puerto/` | Contratos `GeneradorVectores`, `ModeloLenguaje` y `AlmacenDocumental`. |
| `aplicacion/modelo/` | Entradas y resultados internos de los casos de uso. |
| `infraestructura/` | Transporte, JSON y traducción de contratos de Qdrant, Ollama y vectores. |
| `presentacion/`, `dto/`, `error/` | Adaptación HTTP, contratos públicos y traducción de errores. |
| `repositorio/`, `configuracion/` | Persistencia JPA, propiedades y ensamblado de colaboradores. |

La implementación es un monolito en capas. Java coordina el RAG y Python genera vectores. `Luchador` tiene anotaciones JPA/Jackson; los servicios usan Spring y el repositorio extiende `JpaRepository`. El controlador también consulta perfiles mediante el repositorio. Considerar esos acoplamientos reales al decidir un cambio y explicar cualquier separación propuesta.

## Decidir el cambio

- Mantener las decisiones del caso de uso en aplicación y las reglas de coherencia en el dominio. El controlador adapta HTTP; el adaptador traduce al proveedor. Cuando una responsabilidad ya esté mezclada, extraer únicamente lo que permita resolver el pedido y probarlo.
- Para una nueva integración, comprobar primero si satisface un puerto existente. Sus DTO y detalles de transporte quedan en infraestructura. Un resultado de aplicación debe expresar lo que necesita el caso de uso, conservando datos de error y procedencia relevantes.
- Componer colaboradores mediante constructores; revisar los `@Bean` de `ConfiguracionAdaptadores` y las propiedades tipadas antes de crear otra instancia o fijar una URL. Evitar conexiones y llamadas externas durante la construcción de objetos que deban probarse aislados.
- Crear contratos nuevos cuando exista un límite o una variación que justifique su mantenimiento. Si se propone aislar JPA detrás de un puerto, describir qué dependencia concreta se elimina y qué prueba o cambio habilita.
- Al mover código, conservar efectos, orden relevante, identidad documental y errores observables. Una extracción estructural y una corrección funcional deben tener criterios y evidencia distinguibles.

## Ejemplo del proyecto

Para corregir filtros de victorias y derrotas, comenzar por `ServicioConsultasEstructuradas`, `RepositorioLuchadores` y sus pruebas. Revisar clasificación u orquestación si el nuevo comportamiento las afecta. Modificar controlador, DTO o frontend cuando cambie su contrato. Usar [HU-IMP-03](../../../documentacion/historias/HU-IMP-03.md) como especificación pendiente, sin asumir que el defecto ya se corrigió.

Si se extraen estrategias, conservar la diferencia entre filtro no interpretado y filtro interpretado sin coincidencias. Un conjunto vacío resuelto por PostgreSQL no debe convertirse en una búsqueda sin restricción en Qdrant.

## Comprobar el resultado

Probar el caso de uso con colaboradores sustituibles y el ensamblado de Spring cuando se modifiquen beans o propiedades. Para cambios de código Java, ejecutar `mvn verify` desde `backend/Java/`. Justificar la nueva ubicación por su responsabilidad y explicar contratos afectados, comprobaciones ejecutadas y pendientes. Actualizar el [mapa de arquitectura](../../../documentacion/ARQUITECTURA_Y_FUNCIONAMIENTO.md) si cambia la distribución real.
