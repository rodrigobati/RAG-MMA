---
name: rag-mma-clasificacion-consultas
description: Modificar clasificación, enrutamiento y coordinación de consultas semánticas, estructuradas o combinadas de RAG-MMA. Usar al cambiar prompts de clasificación, reglas de refinamiento o alternativas del orquestador.
---

# Clasificación y coordinación de consultas

Leer [AGENTS.md](../../../AGENTS.md). Revisar `ServicioClasificacionConsultas`, `TipoConsulta`, `ClasificacionConsulta`, `OrquestadorConsultas` y los consumidores afectados en `backend/Java/src/main/java/com/rag/`.

## Fijar la intención esperada

Definir preguntas representativas, recorrido esperado y datos necesarios antes de cambiar reglas. Incluir preguntas ambiguas y sin respuesta. El sistema selecciona tres recorridos:

| Tipo | Comportamiento actual |
| --- | --- |
| `SEMANTICA` | Recuperación documental y generación mediante `ServicioConsultaDocumental`. |
| `ESTRUCTURADA` | Interpretación y consultas parametrizadas de perfiles; puede devolver respuesta con `citas: []`. |
| `ESTRUCTURADA_SEMANTICA` | Selección de perfiles en PostgreSQL y recuperación limitada a esos documentos. |

Java coordina estas decisiones. El modelo de lenguaje no genera SQL arbitrario en el recorrido actual. «Adaptativo» describe esta selección de vías; la [bibliografía aplicada](../../../documentacion/BIBLIOGRAFIA_APLICADA.md) distingue este comportamiento de ciclos de recuperación con un modelo juez.

## Seguir clasificación y refinamiento

El clasificador solicita una respuesta al modelo, interpreta JSON o aplica alternativas de interpretación, y después refina con reglas sobre la pregunta. Un fallo exterior del proceso lleva a una clasificación semántica predeterminada. Revisar esos caminos por separado; cambiar solamente el prompt no garantiza cambiar la decisión final.

Si se modifican palabras o alias, probar acentos, expresiones equivalentes, criterios numéricos y combinaciones con intención analítica. Revisar la relación con las fábricas y el intérprete estructurado antes de duplicar vocabularios. El valor `confianza` proviene del modelo y de constantes/reglas locales; no constituye una probabilidad calibrada de acierto.

## Preservar las alternativas del orquestador

`ResultadoConsultaEstructurada` informa respuesta, IDs e `interpretada`. En la vía combinada:

- Si el filtro no se interpreta, existe una alternativa documental sin restricción.
- Si se interpreta y no encuentra perfiles, se devuelve ese resultado sin llamar a recuperación vectorial.
- Si encuentra perfiles, sus `idDocumento` restringen Qdrant y se conserva la combinación de datos estructurados y análisis documental.

El cliente Qdrant interpreta una lista vacía como ausencia de filtro. Mantener la decisión de terminar antes de llamarlo cuando no hay coincidencias. La falta de perfiles tampoco equivale a un fallo de base de datos: conservar la propagación y traducción de errores correspondientes.

Si el pedido cambia estas alternativas o incorpora otro recorrido, especificar y probar su política. Evaluar estrategias intercambiables cuando ayuden a resolver la variación; conservar un `switch` es válido mientras satisfaga la necesidad. Consultar los [criterios de diseño](../../../documentacion/CRITERIOS_DE_DISENO.md) al redistribuir responsabilidades.

## Verificar

Actualizar las pruebas del clasificador y `PruebaOrquestadorConsultas` para la decisión y los efectos esperados, incluidos fallos de clasificación y conjuntos vacíos. Para defectos del intérprete temporal o numérico, seguir además IMP-03 y sus pruebas. Ejecutar `mvn verify` si cambia Java. Un modelo simulado demuestra coordinación; las tasas reales de clasificación requieren preguntas etiquetadas y la skill de evaluación existente.
