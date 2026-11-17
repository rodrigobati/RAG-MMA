# HU-RAG-01: planificación y ejecución de búsquedas documentales

**Estado:** borrador para revisión. No aprobado para implementar ni implementado.

**Fecha:** 11 de noviembre de 2026. **Relación con el plan:** IMP-13; evaluación de IMP-04.

## 1. Necesidad y alcance

**Como** persona que compara perfiles de luchadores, **quiero** que la recuperación busque evidencia sobre el aspecto consultado de cada luchador mencionado, **para** que el contexto pueda contener la información necesaria para compararlos.

Se propone un prototipo evaluable con dos cambios: un planificador que prepare búsquedas y una ampliación de la recuperación que las ejecute y reúna candidatos. No se presupone que esto mejore las respuestas: la adopción depende del experimento.

La primera evaluación se limita a comparaciones cualitativas con perfiles identificables y tema explícito. La representación admite varios perfiles; no debe codificar nombres particulares ni depender de que siempre sean exactamente dos. Las preguntas fuera de este alcance conservan el recorrido actual y forman parte de los controles de regresión.

**No forma parte de esta historia:** cambiar ingesta, segmentación, embeddings, esquema de datos, proveedores, frontend o contratos HTTP; corregir todos los filtros estructurados; implementar un agente iterativo, un grafo o una validación semántica general. Un reranker es una variante opcional por evaluar, no una dependencia inicial. No se reincorpora el [parche archivado de comparación por perfil](../alternativas/comparacion-por-perfil/README.md).

## 2. Problema comprobado e hipótesis

Para «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?», con `k=6`, los pasajes pertinentes de Pavlovich de página 2, fragmentos 1, 3 y 4, quedaron fuera del contexto en las tres modalidades:

| Fragmento | Vectorial | BM25 | Híbrida RRF |
| --- | ---: | ---: | ---: |
| Página 2, fragmento 1 | 37 | 14 | 24 |
| Página 2, fragmento 3 | 36 | 22 | 29 |
| Página 2, fragmento 4 | 18 | 20 | 17 |

El índice conservaba 55 fragmentos de cinco perfiles y los textos y posiciones coincidían con los PDF. La repetición recuperó los mismos seis puntos, en el mismo orden, que la prueba guardada con Gemini. Los tres pasajes superaban el umbral vectorial de 0,2. El primer resultado de Topuria en la búsqueda vectorial estaba en la posición 10.

Evidencia local: [diagnóstico del 10 de noviembre](../evaluaciones/antecedentes-target/diagnostico-recuperacion-20261110/RESULTADOS.md) y [réplica con Gemini](../evaluaciones/antecedentes-target/prueba-cinco-perfiles-gemini-20261106-220201/RESULTADOS.md). Son artefactos locales bajo `target`, no archivos versionados ni resultados de esta propuesta; deben preservarse o exportarse antes de una limpieza de compilados.

Una inspección posterior del ranking guardado, conservando solo Topuria y Pavlovich, dejó esos pasajes en posiciones 17, 16 y 11 respectivamente. Fue un recorte del ranking existente, no una nueva consulta filtrada a Qdrant. Por tanto, filtrar por identidad o repartir automáticamente tres pasajes por luchador no constituye una solución demostrada.

**Hipótesis a contrastar:** conservar la pregunta original y añadir búsquedas enfocadas por perfil y tema puede reunir evidencia que una sola búsqueda omite. Sigue pendiente decidir cómo seleccionar el contexto final. Tampoco se ha demostrado que el contexto incompleto sea la única causa del rechazo de la síntesis anterior.

## 3. Comportamiento propuesto

### 3.1. Preparar un plan validado

Un nuevo `PlanificadorConsulta`, nombre propuesto, utiliza el puerto existente `ModeloLenguaje` para proponer intención, nombres mencionados, tema y subpreguntas. La aplicación interpreta y valida ese resultado antes de ejecutar búsquedas.

Los nombres se resuelven contra el catálogo de perfiles existente. El modelo no decide qué `idDocumento` existe: los identificadores del plan válido se asignan desde el catálogo. Se admiten nombres o apellidos inequívocos con normalización de mayúsculas y acentos. Los alias no registrados o ambiguos no se aceptan por adivinación.

Ejemplo ilustrativo de **plan interno ya validado**, no del JSON que se confía directamente al proveedor:

```json
{
  "preguntaOriginal": "¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?",
  "intencion": "COMPARACION_CUALITATIVA",
  "tema": "juego de suelo",
  "busquedas": [
    {
      "id": "B1",
      "idDocumento": "topuria-prueba",
      "consulta": "¿Qué describe el perfil de Ilia Topuria sobre su juego de suelo?"
    },
    {
      "id": "B2",
      "idDocumento": "sergei-pavlovich-perfil-tecnico-y-competitivo",
      "consulta": "¿Qué describe el perfil de Sergei Pavlovich sobre su juego de suelo?"
    }
  ]
}
```

El planificador distingue `APLICABLE`, `NO_APLICA`, `NO_RESUELTO` y `ERROR`. Son estados internos propuestos, no nuevos estados HTTP. Un nombre desconocido, una ambigüedad, una salida inválida del modelo y una pregunta fuera de alcance no son situaciones equivalentes.

Si no aplica, se conserva el recorrido actual. Si no se resuelve o falla, el prototipo registra la causa y no ejecuta un plan parcial como si fuera una comparación completa. La alternativa pública ante esos estados se decide antes de activar el cambio en la API; no se presupone una nueva búsqueda global.

### 3.2. Ejecutar las búsquedas y reunir candidatos

La recuperación mantiene una ejecución de la pregunta original y agrega las búsquedas del plan. Cada subpregunta conserva explícitos perfil y tema; no debe añadir hechos, filtros o técnicas que el usuario no solicitó.

En el experimento filtrado, la consulta original se restringe a la unión de los documentos resueltos y cada subpregunta a su documento. Si ya existe un alcance válido impuesto por el recorrido combinado, se intersecta con él. Ninguna búsqueda amplía ese alcance. Un resultado `SIN_COINCIDENCIAS` termina sin consultar todo el corpus.

Cada ejecución reutiliza la modalidad elegida: vectorial, BM25 o híbrida. La fusión RRF existente corresponde a las ramas vectorial/léxica de una búsqueda; no se interpreta automáticamente como una fusión validada entre subpreguntas.

Se reúnen candidatos por `idPunto`, conservando texto original, documento, página, fragmento y posiciones. Un punto recuperado por varias búsquedas aparece una sola vez en el conjunto, pero mantiene sus posiciones y puntuaciones por búsqueda y modalidad. No se comparan directamente coseno, BM25 y RRF ni se usa el mayor puntaje entre consultas como selector sin evaluación.

Los límites de subpreguntas, candidatos y duración deben fijarse antes de ejecutar el experimento. `k=6` sigue siendo el corte final del caso de referencia; no significa seis resultados adicionales para cada perfil en el contexto del generador.

### 3.3. Separar candidatos y contexto final

La primera entrega del prototipo produce planes, candidatos y trazas para evaluación. No habilita automáticamente el recorrido experimental en la API ni envía todo el conjunto ampliado a Gemini.

La selección final es una decisión abierta de esta revisión. Deben compararse una selección con las capacidades actuales y, si se acuerda, una variante con reordenamiento. No se fija un reparto `3+3`, no se confunde presencia de ambos perfiles con pertinencia temática y no se cambia simultáneamente el prompt de generación para atribuir una mejora a la recuperación.

Para evaluar generación, primero debe existir un selector declarado y reproducible que respete el presupuesto final. Se reutilizan la pregunta original, el proveedor, el prompt y la construcción de citas actuales. Esto no convierte la validación de referencias existente en una validación de respaldo semántico.

## 4. Componentes y contratos internos

| Componente | Cambio propuesto |
| --- | --- |
| `PlanificadorConsulta` y un modelo `PlanConsulta`, nuevos | Proponer y validar búsquedas; expresar estados, entidades resueltas, tema y tareas. Su forma definitiva se revisa antes de programar. |
| [OrquestadorConsultas](../../backend/Java/src/main/java/com/rag/aplicacion/OrquestadorConsultas.java) | Punto futuro de integración tras la evaluación; conserva el clasificador y la vía estructurada. El prototipo puede invocarse desde el evaluador sin activarse en producción. |
| [ServicioRecuperacionDocumental](../../backend/Java/src/main/java/com/rag/aplicacion/ServicioRecuperacionDocumental.java) | Ejecutar tareas acotadas mediante el recuperador existente; devolver candidatos y trazas separados de la selección final. |
| [AlcanceDocumental](../../backend/Java/src/main/java/com/rag/aplicacion/modelo/AlcanceDocumental.java) y [AlmacenDocumental](../../backend/Java/src/main/java/com/rag/aplicacion/puerto/AlmacenDocumental.java) | Reutilizar alcance y filtros ya disponibles. No introducir JSON de Qdrant en el plan. |
| [ServicioConsultaDocumental](../../backend/Java/src/main/java/com/rag/aplicacion/ServicioConsultaDocumental.java) | Integración posterior del contexto seleccionado, conservando las citas y la pregunta original. |
| [Evaluador de recuperación](../../backend/Java/src/test/java/com/rag/evaluacion/PruebaEvaluacionRecuperacion.java) | Incorporar comparación entre variantes y evaluación del plan, además de la recuperación. Los criterios nuevos no se consideran ya implementados. |

La planificación y la política de búsqueda pertenecen a aplicación. Qdrant ejecuta filtros y búsquedas; sus adaptadores conservan transporte y formatos externos. No se necesita una jerarquía de clases ni una interfaz por cada objeto para realizar el experimento.

## 5. Criterios de aceptación del prototipo

Estos criterios definen trabajo futuro. Ninguno se declara cumplido por escribir esta especificación.

| ID | Dado / cuando / entonces | Comprobación prevista |
| --- | --- | --- |
| CA-01 | Dada la comparación de referencia y un catálogo conocido, al planificar se obtienen tareas que mantienen ambos perfiles y el tema solicitado. | Prueba del plan con proveedor sustituido y evaluación con el modelo real; no exigir coincidencia literal de la redacción. |
| CA-02 | Dado un nombre desconocido o ambiguo, o una salida inválida del modelo, no se aceptan IDs inventados ni se ejecuta una comparación incompleta como válida. | Casos de resolución, interpretación y estados internos. |
| CA-03 | Dado un plan válido, se ejecutan la consulta original y las tareas, en la modalidad elegida y con los filtros definidos. | Pruebas del caso de uso y de las tres modalidades; BM25 no solicita embeddings. |
| CA-04 | Dado un alcance previo restringido o vacío, ninguna tarea incorpora documentos ajenos; el vacío no se transforma en alcance global. | Regresiones de alcance e intersección de identidades. |
| CA-05 | Dado un punto encontrado varias veces, el conjunto lo conserva una vez, con todas sus apariciones y procedencia intacta. | Pruebas de deduplicación y trazabilidad; detectar contenido inconsistente para el mismo punto durante una corrida. |
| CA-06 | Dada una pregunta fuera de alcance, la ejecución ordinaria conserva el recorrido actual. | Controles individuales, estructurados, listados y combinados. Esto no exige corregir en esta historia sus defectos previos. |
| CA-07 | Dados un fallo de dependencia o un límite excedido, la corrida informa la tarea y causa; no presenta una ejecución parcial como completa. | Pruebas de error y del límite acordado antes de correr. |
| CA-08 | Dada una corrida, se pueden reconstruir plan, consultas, configuración, candidatos, selección si existe, tiempos y errores. | Inspección de artefactos, con revisión de código/corpus y sin claves API. |

## 6. Evaluación y condición para adoptar el cambio

El conjunto debe etiquetarse antes del ajuste: entidades esperadas, aspectos necesarios y pasajes que respaldan cada aspecto. Incluir la pregunta de suelo, otras comparaciones, paráfrasis, cambios en el orden de los nombres, tres perfiles y controles sin respuesta o con entidades ambiguas. Reservar preguntas distintas para ajuste y evaluación final.

| Variante | Qué cambia respecto de la anterior |
| --- | --- |
| A: base | Recorrido actual con la pregunta completa, sin planificación. |
| B: filtro | Misma pregunta, restringida a los perfiles resueltos. Permite medir el filtro sin atribuir su efecto a la descomposición. |
| C: búsquedas planificadas | B más las subpreguntas por perfil y tema; conservar la consulta original y documentar la política de selección usada. |
| D: opcional | C más un reranker identificado. Solo se ejecuta si se acuerda evaluar ese componente. |

Comparar candidatos y contexto final por separado. Mantener corpus, fragmentación, embeddings, proveedor de generación, prompt, `k` y presupuesto de contexto comparables. Registrar el presupuesto inicial de candidatos; si C recupera más, incluir un control con más candidatos para la pregunta original para distinguir ese efecto del de las subpreguntas. En modalidad híbrida, mantener registrados sus límites y constante RRF.

Medir cobertura de las entidades y aspectos necesarios, recuperación de pasajes etiquetados, ruido, tiempo y llamadas adicionales. La cobertura exige contenido pertinente, no la mera presencia de un documento. Si se evalúa generación, revisar cobertura de la respuesta, respaldo de sus afirmaciones y abstención; guardar también la salida original y el motivo de rechazo para separar fallos de recuperación y generación.

Para el caso de referencia se exige que el contexto final contenga evidencia etiquetada suficiente sobre el tema para ambos perfiles. Antes de medir el conjunto final deben acordarse los criterios globales de mejora, regresión y costo aceptables; esta historia no inventa un porcentaje universal ni garantiza ausencia de errores. Si el prototipo no mejora la base, se conserva el resultado negativo y no se promueve como solución.

## 7. Decisiones para revisar antes de implementar

| ID | Decisión pendiente | Propuesta para la revisión |
| --- | --- | --- |
| DR-01 | Selección final de candidatos | Evaluar una política reproducible; decidir si corresponde probar reranking. No fijar cuotas por persona. |
| DR-02 | Presupuesto de ejecución | Acordar máximos de subpreguntas, candidatos y tiempo, y la política ante un exceso. |
| DR-03 | Estados sin plan válido | Definir cómo se comunica `NO_RESUELTO` o `ERROR` antes de integrar el prototipo en `/consultar`. Evitar ampliar silenciosamente el alcance. |
| DR-04 | Activación y criterios de adopción | Mantener el recorrido ordinario hasta cerrar selector, evaluación y límites. Acordar los criterios antes de observar resultados finales. |

## 8. Fundamento bibliográfico y límites de aplicación

Las fuentes fundamentan alternativas y evaluación; no prueban resultados sobre el corpus MMA en español.

Las referencias completas, los apartados consultados y sus límites están registrados como **BIB-RAG-04 a BIB-RAG-07** en la [bibliografía aplicada](../BIBLIOGRAFIA_APLICADA.md).

- **Ammann, Golde y Akbik (2025), [Question Decomposition for Retrieval-Augmented Generation](https://aclanthology.org/2025.acl-srw.32/), ACL Student Research Workshop.** Secciones 3 y 4.2: consulta original más subpreguntas, reunión de candidatos y comparación de descomposición/reordenamiento por separado. La sección de limitaciones advierte sobre ruido, latencia, sensibilidad al idioma/modelo y dependencia del reranker. Fundamenta C y la comparación opcional D; no una cuota fija por luchador.
- **Xie et al. (2025), [Do RAG Systems Cover What Matters? Evaluating and Optimizing Responses with Sub-Question Coverage](https://aclanthology.org/2025.naacl-long.301/), NAACL.** Secciones 3 y 5: evaluar cobertura de aspectos centrales en contexto y respuesta, y recuperar para subpreguntas. Su evaluación automática tiene límites frente al juicio humano. Aplicación propuesta: etiquetar qué evidencia hace falta de cada perfil y tema.
- **Joren et al. (2025), [Sufficient Context: A New Lens on Retrieval Augmented Generation Systems](https://research.google/pubs/sufficient-context-a-new-lens-on-retrieval-augmented-generation-systems-2/), ICLR; [texto completo](https://arxiv.org/html/2411.06037v3).** Secciones 3 y 4: distinguir contexto suficiente de contenido relacionado y analizar errores del generador con ambos tipos de contexto. Fundamenta medir suficiencia y generación separadamente, sin asumir que mejorar recuperación resuelve todos los fallos.
- **Zhu et al. (2025), [Mitigating Lost-in-Retrieval Problems in Retrieval Augmented Multi-Hop Question Answering](https://aclanthology.org/2025.acl-long.1089/), ACL.** Sección 1: pérdida de entidades en subpreguntas y degradación de recuperación. Fundamenta mantener entidades explícitas y validar la planificación. No obliga a adoptar su grafo ni su flujo progresivo.

Las decisiones de ubicación de responsabilidades siguen los [criterios de diseño del proyecto](../CRITERIOS_DE_DISENO.md). Clean Architecture y OOP orientan límites y composición; no sustituyen la evidencia experimental. La revisión conserva la separación entre esta propuesta y las capacidades descritas en la [arquitectura vigente](../ARQUITECTURA_Y_FUNCIONAMIENTO.md).

## 9. Verificación y cierre

Esta entrega es exclusivamente documental. Comprobar enlaces locales, formato y consistencia con los contratos actuales; no iniciar servicios ni ejecutar llamadas a modelos para validar Markdown.

Antes de cerrar una implementación posterior: ejecutar `mvn verify`, conservar la evaluación real y relacionar CA-01 a CA-08 con sus resultados. Las pruebas simuladas no demuestran mejora de recuperación. La selección, los presupuestos y la activación siguen pendientes de revisión; no hay resultados del prototipo ni se cambia el comportamiento del sistema con este documento.
