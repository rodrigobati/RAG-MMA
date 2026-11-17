---
name: rag-mma-trazabilidad-rag
description: Modificar procedencia documental y seguimiento de operaciones del RAG-MMA. Usar al cambiar identificadores, localizadores, posiciones de citas, registros por etapa o evidencia de una corrida reproducible.
---

# Procedencia y seguimiento del RAG

Leer [AGENTS.md](../../../AGENTS.md). Seguir la procedencia por `FragmentoDocumental`, `FragmentoVectorizado`, `ClienteQdrant`, `FragmentoRecuperado`, `Cita` y su presentación React. Para diagnóstico de operaciones, revisar además servicios de aplicación y `ClienteHttp`.

## Distinguir identificadores

| Dato | Significado actual |
| --- | --- |
| `Luchador.id` | Clave numérica JPA del perfil. |
| `idDocumento` / `doc_id` | Identidad compartida entre perfil y fragmentos del documento. |
| ID de punto Qdrant | UUID determinista de documento, página e índice de fragmento. |
| `localizador` | Referencia formada como documento, página y fragmento. |
| `[C1]`, `[C2]` | Referencias asignadas al contexto de una consulta concreta. |

Un UUID estable no hace inmutable el contenido entre recargas. El payload actual no identifica una revisión documental completa ni registra toda la configuración de vectorización. Si se necesita reconstruir una respuesta histórica, diseñar la revisión y conservación correspondientes; esos datos no deben inventarse a partir del identificador.

## Mantener la cadena documental

Conservar los campos `doc_id`, `source_name`, `page`, `chunk_index`, `char_start`, `char_end` y `text` en el adaptador, y su correspondencia con los nombres públicos del DTO. Comprobar valores ausentes y las alternativas existentes para nombre de fuente y posiciones.

Los offsets se calculan mediante posiciones de `String` de Java sobre el texto extraído de cada página; el fragmento guardado se recorta con `trim`. No describirlos como coordenadas del PDF o bytes del archivo. Si cambian extracción, normalización o recorte, especificar qué texto referencian y probar su correspondencia con espacios, saltos de línea y varias páginas.

Conservar la identidad del punto y el pasaje al cambiar orden o seleccionar citas. La presentación puede abreviar un pasaje, pero la evidencia completa y su procedencia no deben confundirse con texto añadido por un modelo. Una referencia de contexto solo tiene sentido junto con las citas de esa respuesta.

## Registrar operaciones sin inventar capacidades

El diagnóstico actual usa principalmente impresiones a consola; todavía no hay un artefacto de ejecución que reúna correlación, tiempos y revisiones. IMP-11 e IMP-12 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md) describen esa evolución pendiente.

Si el pedido incorpora trazas, definir identidad de operación, etapa, decisión de estrategia, cantidades, dependencia, duración y fallo observados. Para una corrida reproducible, registrar las versiones y configuraciones realmente conocidas, los documentos, preguntas y resultados pertinentes. Distinguir campos propuestos de los que la implementación ya puede producir.

Evitar que los registros provoquen otro fallo al inspeccionar vectores o respuestas incompletas. Mantener el detalle proporcionado al diagnóstico y controlar la inclusión de textos completos; conservar la evidencia necesaria en el artefacto definido para la tarea. Una impresión de longitud o una captura de consola no sustituye un experimento conservado.

## Comprobar

Probar generación y propagación de identificadores, traducción de payload, posiciones y enlaces públicos afectados. Para seguimiento nuevo, comprobar correlación también ante errores y medir etapas reales sin duplicar efectos. Ejecutar las verificaciones por área según el código modificado. La [skill de evaluación](../rag-mma-evaluar-rag/SKILL.md) define cómo usar los artefactos para una comparación; crear trazas no acredita por sí solo calidad de recuperación o de respuesta.
