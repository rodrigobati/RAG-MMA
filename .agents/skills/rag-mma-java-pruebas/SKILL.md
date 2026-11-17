---
name: rag-mma-java-pruebas
description: Crear, revisar o diagnosticar pruebas del backend Java de RAG-MMA con JUnit 5, Mockito, MockMvc y JaCoCo. Usar para regresiones funcionales, fallos de Maven, cobertura o elección entre pruebas unitarias y de integración.
---

# Pruebas del backend Java

Leer [AGENTS.md](../../../AGENTS.md), `backend/Java/pom.xml` y las pruebas cercanas al comportamiento. Surefire incluye `Prueba*.java`; los archivos están en `backend/Java/src/test/java/com/rag/`. Los comandos siguientes se ejecutan desde `backend/Java/`.

## Elegir la comprobación

Relacionar cada criterio de aceptación con un resultado observable y elegir el nivel que pueda demostrarlo:

| Cambio | Evidencia apropiada |
| --- | --- |
| Invariantes, valores, normalización | Objetos reales, entradas de frontera, nulos y resultados inválidos. |
| Coordinación de casos de uso | Colaboradores simulados; comprobar resultados, filtros y efectos relevantes. |
| Contrato HTTP | MockMvc, validación, serialización y manejador de excepciones. |
| Formato de un proveedor | Prueba del adaptador con solicitudes/respuestas representativas y fallos del contrato; distinguirla de una conexión real. |
| Beans y propiedades | Contexto de Spring o prueba de configuración con las dependencias necesarias. |
| JPQL, restricciones, commit/rollback | Persistencia real y condiciones de integración explícitas. |

Usar pruebas de regresión que fallen por el defecto anterior y pasen por la corrección. Evitar comprobar detalles privados o invocaciones sin relación con el criterio. Para una tarea exclusivamente documental o de skills, verificar formato y rutas sin ejecutar Maven.

## Convenciones y limitaciones actuales

- Usar JUnit 5 y la integración Mockito existente. El archivo `src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker` selecciona `mock-maker-subclass`: utilizar instancias reales para records, valores y validadores; no cambiar el motor de mocks para eludir un problema de diseño de una prueba.
- `PruebaControladorRag` monta MockMvc con `standaloneSetup` y registra `ManejadorGlobalExcepciones`. Probar allí el contrato HTTP afectado; una anotación o un bean nuevo puede necesitar otra comprobación del contexto.
- La prueba de configuración excluye persistencia real. Ni esa prueba ni los repositorios simulados demuestran ejecución de JPQL o compatibilidad con PostgreSQL.
- Las suites actuales no constituyen una evaluación semántica del RAG. La existencia de una cita y el porcentaje de cobertura no prueban que una afirmación esté respaldada por el pasaje.

Para consultas combinadas, cubrir clasificación, IDs permitidos y ausencia de coincidencias; para ingesta, identidad, procedencia y fallos parciales dentro del alcance; para filtros, probar límites y atributos independientes. Evitar servicios externos, descargas de modelos y datos persistentes reales en pruebas que pueden ser unitarias.

## Ejecutar y diagnosticar

Durante el trabajo se puede acotar una ejecución, por ejemplo:

```text
mvn "-Dtest=PruebaServicioConsultasEstructuradas" test
```

Después de un cambio de comportamiento Java, ejecutar:

```text
mvn verify
```

El objetivo `test` acotado no sustituye el cierre con `verify`. JaCoCo exige 90 % en instrucciones, líneas, ramas, complejidad, métodos y clases; el informe está en `target/site/jacoco/index.html`. Ante un fallo, identificar primero si corresponde al entorno, compilación, aserciones o cobertura. Leer la causa y el informe antes de ampliar pruebas o cambiar código. Mantener umbrales, aserciones y pruebas relevantes.

El Dockerfile compila con pruebas omitidas; un build de imagen no acredita esta verificación. Informar el comando realmente ejecutado, su resultado y los límites. Si no se ejecutó una prueba o falta infraestructura de integración, dejarlo explícito.
