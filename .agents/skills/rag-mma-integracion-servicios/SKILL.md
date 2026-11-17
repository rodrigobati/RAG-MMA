---
name: rag-mma-integracion-servicios
description: Diseñar o implementar pruebas reales de contratos entre componentes de RAG-MMA. Usar para comprobar Java con PostgreSQL, Qdrant, vectores u Ollama, el proxy del frontend o un recorrido acotado de ingesta y consulta.
---

# Integración entre componentes

Leer [AGENTS.md](../../../AGENTS.md), los contratos afectados y las pruebas existentes. Definir qué frontera debe comprobarse y qué resultado observar. Elegir la integración mínima que pueda detectar el defecto o validar el cambio.

## Fronteras del sistema

| Frontera | Comprobaciones pertinentes |
| --- | --- |
| React/Nginx y Java | Rutas, prefijo `/api`, formatos, multipart, errores y límites de entrada. |
| Java y PostgreSQL | JPQL, restricciones, persistencia y efectos transaccionales sobre datos conocidos. |
| Java y servicio vectorial | Cantidad, orden, dimensión, valores y tratamiento de respuestas o fallos. |
| Java y Qdrant | Colección, payload, IDs, escritura, filtros y recuperación del documento esperado. |
| Java y Ollama | Modelo configurado, contrato de generación sin streaming y fallos de transporte/proveedor. |

Las pruebas Java actuales usan simulaciones para los proveedores; la prueba de configuración excluye persistencia real. No presentar esas suites como evidencia de integración completa. Python y React tampoco tienen una suite propia de sus respectivos componentes actualmente.

## Preparar una prueba aislada

Identificar versiones, recursos, datos, puertos y tiempos necesarios. Usar bases, colecciones y proyecto de pruebas separados de los de trabajo; comprobar también montajes y nombres explícitos. La disponibilidad de un contenedor no acredita el contrato que se quiere probar.

Para un recorrido de ingesta/consulta, usar un PDF mínimo con texto conocido y señales suficientes para el criterio de perfil. Registrar identidad, fragmentos y datos esperados. Comprobar la asociación entre perfil y pasajes, fuentes devueltas, consulta estructurada y ausencia de coincidencias según el alcance. No depender de archivos temporales de otra petición ni de un corpus cuyo estado se desconoce.

Separar pruebas con modelo sustituido de las que usan pesos y servicios reales. En estas últimas, controlar configuración y comparar propiedades apropiadas al contrato; una coincidencia textual exacta de toda la generación no constituye un requisito universal. La calidad semántica sobre MMA sigue necesitando la evaluación reproducible del RAG.

## Fallos y resultado inequívoco

Definir esperas acotadas, errores esperados y condiciones de terminación. Inyectar fallos en el recurso aislado correspondiente y comprobar traducción, estado persistido y recuperación requeridos. Conservar logs y resultados aunque falle una etapa, sin convertir ese fallo en éxito del conjunto.

`test-rag.ps1` consulta estado, inicializa Qdrant, genera un vector y realiza una consulta sin exigir corpus cargado. No comprueba una ingesta completa y sus bloques de captura pueden imprimir fallos sin devolver estado fallido. Si se utiliza para automatización, corregir y probar ese comportamiento dentro de la tarea; leerlo o ejecutarlo sin evaluar resultados no basta.

## Evidencia y limpieza

Registrar comando, entorno, entradas, aserciones, resultados y limitaciones. Ejecutar las comprobaciones unitarias por área cuando cambie código y relacionarlas con la nueva integración. Liberar solo recursos propios de la prueba identificados previamente; conservar artefactos necesarios para explicar un fallo. IMP-10 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md) sigue pendiente hasta implementar y ejecutar estas comprobaciones.
