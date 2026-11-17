# Bibliografía aplicada a la implementación del RAG

Actualización del 12 de noviembre de 2026; revisión inicial del 28 de octubre de 2026. Complementa [AGENTS.md](../AGENTS.md), [Criterios de diseño](CRITERIOS_DE_DISENO.md) y el [Plan de implementación](PLAN_DE_IMPLEMENTACION.md).

Este documento reúne las tres fuentes locales de la revisión inicial (BIB-RAG-01 a BIB-RAG-03) y cuatro artículos consultados en línea para fundamentar la planificación de búsquedas (BIB-RAG-04 a BIB-RAG-07). Para las fuentes locales se verificaron portadas, datos bibliográficos y los apartados indicados; las figuras del apéndice de Anthropic se inspeccionaron visualmente. Para los artículos se verificaron referencias, métodos y límites pertinentes. No se afirma una lectura exhaustiva de cada obra ni la reproducción de sus experimentos.

Los PDF locales de BIB-RAG-01 a BIB-RAG-03 están en `Documentacion/` de la carpeta académica superior, fuera de este repositorio. Las ubicaciones siguientes sirven para encontrarlos en ese espacio; no son archivos distribuidos con RAG-MMA. Sus páginas de referencia son posiciones del PDF, comenzando en 1. Se incluyen capítulos o secciones para evitar confundirlas con la numeración impresa. BIB-RAG-04 a BIB-RAG-07 enlazan fuentes en línea; esta actualización no incorpora copias locales de esos artículos.

Los diagnósticos de implementación de BIB-RAG-01 a BIB-RAG-03 conservan el contexto de la revisión inicial. Para el estado vigente, incluida la implementación de BM25 y RRF, consultar [Arquitectura y funcionamiento](ARQUITECTURA_Y_FUNCIONAMIENTO.md). La aplicación de los cuatro artículos nuevos es una propuesta pendiente de evaluación en [HU-RAG-01](especificaciones/HU-RAG-01-PLANIFICACION-DE-BUSQUEDAS.md).

## BIB-RAG-01: diseño y evaluación de pipelines

**Referencia.** Abhinav Kimothi. *A Simple Guide to Retrieval Augmented Generation*. Manning Publications, 2025. ISBN 9781633435858.

**Ejemplar verificado.** `Documentacion/Abhinav Kimothi - A Simple Guide to Retrieval Augmented Generation (2025, Manning Publications) - libgen.li.pdf`, 258 páginas. Portada, ficha e índice en PDF 1-10.

| Apartado consultado | Páginas del PDF | Aporte pertinente |
| --- | --- | --- |
| Cap. 2, indexación, generación y evaluación; §§2.3-2.5. | 44-47 | Distinguir preparación del conocimiento, recuperación/construcción de contexto/generación y evaluación de sus resultados. |
| Cap. 3, selección de segmentación y embeddings; §§3.2.4 y 3.3.4. | 64-65 y 72-73 | Elegir según contenido, preguntas y uso; comparar resultados y costo. No hay un tamaño o modelo óptimo universal para este proyecto. |
| Cap. 5, aspectos de evaluación, métricas y límites; §§5.1, 5.2.2 y 5.5. | 108, 118-120 y 135-136 | Separar recuperación, pertinencia de la respuesta y respaldo en el contexto; usar datos pertinentes al caso y revisar los juicios automáticos. |
| Cap. 6, enrutamiento, recuperación y modularidad. | 153-155 y 159 | Hacer intercambiables los componentes cuando sea útil y evaluar la selección del recorrido. La modularidad no exige microservicios. |
| Cap. 7, prácticas operativas; §7.2. | 181-182 | Considerar latencia, recursos y errores del dominio, además de la calidad de una demostración aislada. |
| Cap. 9, evaluación y mantenimiento; §§9.2.5 y 9.2.7. | 238-239 y 242 | Medir componentes, conservar una base de comparación y observar degradación al cambiar documentos o consultas. |

### Aplicación a RAG-MMA

1. **Indexación:** separar lectura PDF, segmentación, representación y publicación de datos. `ServicioIngesta` ya coordina esas etapas, pero su mezcla de responsabilidades y sus resultados parciales requieren IMP-01, IMP-02 e IMP-06.
2. **Consulta:** distinguir selección de estrategia, recuperación, preparación del contexto y respuesta. Aplicar esta separación sin confundir el clasificador con el algoritmo de recuperación ni tratar una respuesta SQL como una respuesta documental con citas.
3. **Segmentación y representación:** tratar los 600 caracteres, el solapamiento de 50 y el modelo actual como configuración inicial. Evaluar alternativas con preguntas reales en español y perfiles de MMA, manteniendo constantes las otras variables de la comparación.
4. **Evaluación:** preparar preguntas, documentos/revisiones, evidencia y respuestas esperadas. Medir recuperación y generación por separado y después el resultado completo. La cobertura Java y la disponibilidad HTTP no sustituyen esta evaluación.
5. **Operación:** conservar modelo, configuración, corpus, estrategia y tiempos por etapa para explicar una corrida. Medir antes de afirmar mejoras de latencia, capacidad o calidad.

**Límites.** Los ejemplos de bibliotecas, plataformas y modelos corresponden a la edición de 2025. No son una instrucción de incorporar LangChain, RAGAs, servicios de nube o un modelo concreto, ni una clasificación vigente de proveedores. Una referencia al RAG modular no prescribe trasladar la coordinación fuera de Java. Los criterios de negocio y la integridad entre Qdrant y PostgreSQL siguen necesitando diseño y pruebas propios.

Además, el §6.4.4 del libro (PDF 154-155) describe recuperación adaptativa con decisiones sobre ciclos de recuperación y generación, y menciona FLARE y Self-RAG. El uso actual de «adaptativo» en RAG-MMA refiere al enrutamiento entre tres estrategias; no demuestra que estén implementados esos ciclos o técnicas. Conservar esta distinción al redactar la memoria y describir capacidades.

**Pendientes relacionados.** IMP-01 a IMP-04, IMP-06, IMP-07, IMP-09 a IMP-13.

## BIB-RAG-02: fusión de recuperación léxica y semántica

**Referencia.** Sebastian Bruch, Siyu Gai y Amir Ingber. *An Analysis of Fusion Functions for Hybrid Retrieval*. arXiv:2210.11934v2, 4 de mayo de 2023. [Identificador del artículo](https://arxiv.org/abs/2210.11934v2).

**Ejemplar verificado.** `Documentacion/fuentes/Bruch-Gai-Ingber-Hybrid-Retrieval.pdf`, 36 páginas. Se consultaron introducción, configuración experimental, formulación de la combinación y conclusiones: PDF 1-3, 5-6 y 25.

### Qué aporta la fuente

El trabajo compara la combinación convexa de puntuaciones léxicas y semánticas con Reciprocal Rank Fusion (RRF). Analiza normalización, ajuste de parámetros y comportamiento en distintos conjuntos. Sus conclusiones favorecen la combinación de puntuaciones normalizadas en los experimentos reportados y muestran sensibilidad de RRF a sus parámetros. Esto no establece un ganador universal para otro corpus.

La configuración experimental incluye BM25 y, para una parte de los experimentos, `all-MiniLM-L6-v2`, con 384 dimensiones y similitud coseno. Ese encoder coincide con el predeterminado de RAG-MMA; la coincidencia facilita una comparación de referencia, pero no demuestra que sus resultados se reproduzcan con los perfiles de MMA y sus preguntas. Los conjuntos y cortes de evaluación del artículo tampoco son los del proyecto.

### Aplicación a RAG-MMA

- Añadir recuperación léxica sería trabajo nuevo: el flujo documental actual solo consulta vectores. La selección previa de perfiles en PostgreSQL no implementa BM25 ni fusión de rankings.
- Si se aborda IMP-13, comparar búsqueda vectorial sola, léxica sola y fusión sobre la misma revisión del corpus y preguntas etiquetadas. Usar candidatos de ambas vías con la misma identidad de fragmento y reglas compatibles de revisión activa y subconjunto permitido.
- Comparar combinación de puntuaciones normalizadas y RRF, identificando escalas, parámetros y comportamiento de candidatos presentes solamente en una lista. No importar un peso recomendado por el artículo como valor validado para MMA ni describir RRF como libre de parámetros.
- Ajustar parámetros con un conjunto separado del usado para reportar los resultados finales. Registrar las preguntas, relevancias, normalización y cantidades de candidatos.
- Separar la cantidad de candidatos recuperados del `k` de fragmentos que se entrega al contexto. El artículo utiliza cortes grandes; no se trasladan automáticamente al contrato actual de `k` entre 1 y 15.
- Conservar puntuaciones de origen y método de fusión para diagnóstico. El umbral 0.2 de similitud coseno de Qdrant no es automáticamente un umbral válido para una puntuación fusionada.

**Comprobación.** Las dos vías respetan el mismo filtro de documentos. La combinación elimina duplicados sin perder procedencia. Las métricas se calculan con relevancias conocidas y resultados identificables. El cambio conserva las alternativas sin evidencia y permite comparar calidad, tiempo y recursos con la base actual.

**Pendientes relacionados.** IMP-04 para evaluación; IMP-06 para límites de recuperación; IMP-11 para trazas; IMP-12 para versiones; IMP-13 para el experimento. Se coordina con IMP-03 al preservar el subconjunto estructurado.

## BIB-RAG-03: recuperación contextual y resultados experimentales

**Referencia.** Anthropic. *Contextual Retrieval Appendix II: Full breakdown of experiment results*, asociado a *Introducing Contextual Retrieval*, publicado el 19 de septiembre de 2024. La atribución, fecha y relación con el apéndice se verificaron en la [publicación original](https://www.anthropic.com/research/contextual-retrieval), que enlaza el [apéndice oficial](https://assets.anthropic.com/m/1632cded0a125333/original/Contextual-Retrieval-Appendix-2.pdf).

**Ejemplar local.** `Documentacion/fuentes/Anthropic-Contextual-Retrieval-Appendix-2.pdf`, 12 páginas.

| Parte verificada | Páginas del PDF | Qué permite interpretar |
| --- | --- | --- |
| Alcance del desglose. | 1 | Comparaciones por corpus, proveedor de embeddings, uso de BM25, contextualización y reordenamiento. |
| Resultados de recuperación. | 2-4 | Figuras identificadas como `1 minus recall` con cortes 20, 10 y 5. Es el complemento del recall, con menor valor preferible; no es una medida de exactitud de la respuesta generada. |
| Calidad del ranking. | 5 | Resultados de NDCG. No confundir su escala y dirección con las figuras anteriores. |
| Ejemplos de evaluación. | 6-12 | Pregunta, respuesta de referencia, pasaje esperado y contexto; sirven de ejemplo para construir casos propios con evidencia. |

La publicación original describe añadir contexto específico al fragmento antes de indexarlo, tanto para embeddings como para BM25. Es una etapa distinta de recuperar y reordenar candidatos. El apéndice permite revisar el desglose experimental, pero no reemplaza la explicación metodológica de la publicación.

### Aplicación a RAG-MMA

- Investigar si la segmentación por caracteres y páginas deja fragmentos sin la identidad del luchador, la sección o el referente de una afirmación. Usar casos observados para decidir si contextualizar es pertinente.
- Mantener el texto original, página y posiciones como evidencia. Si se experimenta con una representación enriquecida, guardar por separado ese contexto, su procedencia y versión; no citar texto generado por un LLM como si estuviera literalmente en el PDF.
- Comparar por separado el efecto de contextualización, recuperación léxica y reordenamiento. Una prueba que los cambia simultáneamente no permite atribuir la diferencia a una sola técnica.
- Validar el contexto añadido antes de incorporarlo al índice y medir su costo de preparación. El contexto generado también puede introducir afirmaciones sin respaldo.
- En reordenamiento, distinguir candidatos iniciales y fragmentos finales; conservar el filtro estructurado y los localizadores tras cambiar el orden. Registrar su tiempo adicional y el presupuesto de contexto.
- Usar el contrato vigente para los experimentos accesibles por la API. Reproducir un corte de 20 requiere un recorrido de evaluación o un cambio de contrato explícito: el máximo actual es 15.

**Límites.** Los porcentajes de las figuras corresponden a los modelos, preguntas y corpus de esa publicación. No se convierten en resultados, metas garantizadas ni evidencia experimental del trabajo de MMA. No se obliga a utilizar Claude ni los proveedores del apéndice. Aun una recuperación mejor medida no prueba el respaldo de todas las afirmaciones generadas.

**Pendientes relacionados.** IMP-04, IMP-06, IMP-07, IMP-11, IMP-12 e IMP-13. La conservación de evidencia y revisiones depende además de IMP-01 e IMP-02.

## BIB-RAG-04: descomposición de preguntas y recuperación

**Referencia.** Paul J. L. Ammann, Jonas Golde y Alan Akbik (2025). *Question Decomposition for Retrieval-Augmented Generation*. ACL 2025, volumen 4: Student Research Workshop, pp. 497–507. [Registro y referencia oficial](https://aclanthology.org/2025.acl-srw.32/), [DOI: 10.18653/v1/2025.acl-srw.32](https://doi.org/10.18653/v1/2025.acl-srw.32), [PDF](https://aclanthology.org/2025.acl-srw.32.pdf).

**Apartados consultados.** Sección 3: pregunta original más subpreguntas y reunión de candidatos; sección 4.2: comparación de variantes; sección 5: resultados y eficiencia; Limitations. Referencia comprobada en línea el 12 de noviembre de 2026.

**Aporte.** Evalúa recuperación simple, descomposición, reordenamiento y combinación sobre MultiHop-RAG y HotpotQA, permitiendo distinguir sus contribuciones.

**Aplicación propuesta.** Fundamentar la comparación de búsquedas originales y planificadas de HU-RAG-01; conservar consulta original, deduplicar y medir selección final y costo por separado.

**Límites.** Descomponer puede añadir ruido y perjudicar consultas precisas. El resultado depende del idioma, modelo, dominio y reranker. Sus mejoras no son resultados de RAG-MMA ni justifican cuotas fijas de pasajes por luchador.

**Pendientes relacionados.** IMP-04 e IMP-13; HU-RAG-01.

## BIB-RAG-05: cobertura de los aspectos de una pregunta

**Referencia.** Kaige Xie, Philippe Laban, Prafulla Kumar Choubey, Caiming Xiong y Chien-Sheng Wu (2025). *Do RAG Systems Cover What Matters? Evaluating and Optimizing Responses with Sub-Question Coverage*. NAACL 2025, volumen 1: Long Papers, pp. 5836–5849. [Registro y referencia oficial](https://aclanthology.org/2025.naacl-long.301/), [DOI: 10.18653/v1/2025.naacl-long.301](https://doi.org/10.18653/v1/2025.naacl-long.301), [PDF](https://aclanthology.org/2025.naacl-long.301.pdf).

**Apartados consultados.** Sección 3: cobertura de subpreguntas; sección 5: aplicaciones a recuperación y generación; sección 7: limitaciones. Referencia comprobada en línea el 12 de noviembre de 2026.

**Aporte.** Estudia preguntas abiertas y distingue aspectos centrales, de contexto y de seguimiento. Evalúa cobertura tanto en pasajes como en respuestas.

**Aplicación propuesta.** Etiquetar las necesidades centrales de cada comparación y comprobar evidencia pertinente por perfil y tema. La presencia de dos documentos no acredita cobertura.

**Límites.** La descomposición y la evaluación automáticas pueden fallar o diferir del juicio humano. Sus porcentajes y ponderaciones no se trasladan al corpus MMA sin validación.

**Pendientes relacionados.** IMP-04 e IMP-13; HU-RAG-01.

## BIB-RAG-06: suficiencia del contexto y errores de generación

**Referencia.** Hailey Joren, Jianyi Zhang, Chun-Sung Ferng, Da-Cheng Juan, Ankur Taly y Cyrus Rashtchian (2025). *Sufficient Context: A New Lens on Retrieval Augmented Generation Systems*. ICLR 2025. [Registro de Google Research](https://research.google/pubs/sufficient-context-a-new-lens-on-retrieval-augmented-generation-systems-2/), [arXiv:2411.06037v3](https://arxiv.org/abs/2411.06037v3), [texto completo](https://arxiv.org/html/2411.06037v3).

**Versión y apartados consultados.** Versión 3 del 23 de abril de 2025; secciones 3 y 4 sobre definición de contexto suficiente y análisis de respuestas. Publicación y autores comprobados en línea el 12 de noviembre de 2026.

**Aporte.** Distingue contenido relacionado de información suficiente y analiza errores con ambos tipos de contexto. La generación puede fallar incluso con evidencia suficiente.

**Aplicación propuesta.** Separar suficiencia del contexto, calidad de generación y rechazo del validador. Conservar la salida original y su evaluación para estudiar cada etapa.

**Límites.** Su clasificación automática no es infalible; sus resultados no prueban cómo se comporta el modelo configurado en RAG-MMA. Mejorar la recuperación no garantiza corregir todos los errores.

**Pendientes relacionados.** IMP-04, IMP-11 e IMP-13; HU-RAG-01.

## BIB-RAG-07: conservación de entidades en las subpreguntas

**Referencia.** Rongzhi Zhu, Xiangyu Liu, Zequn Sun, Yiwei Wang y Wei Hu (2025). *Mitigating Lost-in-Retrieval Problems in Retrieval Augmented Multi-Hop Question Answering*. ACL 2025, volumen 1: Long Papers, pp. 22362–22375. [Registro y referencia oficial](https://aclanthology.org/2025.acl-long.1089/), [DOI: 10.18653/v1/2025.acl-long.1089](https://doi.org/10.18653/v1/2025.acl-long.1089), [PDF](https://aclanthology.org/2025.acl-long.1089.pdf).

**Apartado consultado.** Sección 1: análisis de pérdida de entidades durante la descomposición y descripción de ChainRAG. Referencia comprobada en línea el 12 de noviembre de 2026.

**Aporte.** Identifica errores de recuperación cuando una subpregunta omite la entidad concreta. Propone recuperación progresiva y reescritura apoyadas en un grafo de oraciones.

**Aplicación propuesta.** Mantener explícitos luchador y tema en las tareas de búsqueda, resolver identidades contra el catálogo y evaluar los errores del planificador.

**Límites.** No demuestra que RAG-MMA necesite su grafo o su implementación completa. Es un riesgo de la descomposición, no una prueba de que ese mecanismo cause el fallo actual, cuyo recorrido todavía no descompone preguntas.

**Pendientes relacionados.** IMP-04 e IMP-13; HU-RAG-01.

## Criterios de evaluación que se incorporan al plan

Estas decisiones se proponen para el proyecto a partir de las fuentes anteriores; todavía no hay una corrida que las cumpla.

| Dimensión | Evidencia necesaria | Cuidado de interpretación |
| --- | --- | --- |
| Selección del recorrido y filtros. | Tipo de pregunta y conjunto/perfil esperado, incluidos casos no interpretados o vacíos. | Una buena respuesta ocasional no valida el enrutamiento ni todos los filtros. |
| Recuperación. | Preguntas y fragmentos pertinentes identificados; precisión/recall con corte declarado. | Recall necesita una referencia de relevancias. La similitud de Qdrant no sustituye esa referencia. |
| Orden de resultados. | Relevancias y criterio de ranking, como NDCG si se dispone de juicios apropiados. | Registrar corte, escala y construcción del ranking ideal; no comparar métricas con definiciones distintas como si fueran iguales. |
| Pertinencia del contexto. | Relación de los pasajes con lo que pregunta el usuario. | Un pasaje del mismo luchador puede ser irrelevante para la pregunta. |
| Respaldo de afirmaciones. | Afirmaciones identificadas y evidencia en los pasajes recuperados. | La existencia de `[C1]` no implica respaldo semántico; fidelidad al contexto tampoco garantiza verdad externa de una fuente errónea. |
| Pertinencia y suficiencia de la respuesta. | Respuesta esperada o pauta de revisión, incluidas preguntas sin información suficiente. | Una respuesta fiel a un pasaje puede omitir parte de la pregunta. Evaluar abstención y cobertura por separado. |
| Operación. | Tiempo por etapa, recursos, estado y configuración de una corrida. | No atribuir una mejora al algoritmo si cambió también el modelo, corpus o entorno. |

El conjunto de evaluación debe incluir consultas documentales, estructuradas y combinadas, nombres ambiguos, condiciones múltiples, preguntas sin respuesta y fallos de dependencias. Congelar una base y reservar casos distintos para ajuste y evaluación. Versionar las preguntas, documentos y criterios cuando cambien.

Si se usa un LLM como juez, registrar modelo, configuración, instrucciones y ejemplos de su valoración; contrastar una muestra con revisión humana. No tratar la autoevaluación del mismo generador como una prueba independiente ni atribuir a una herramienta una métrica semántica infalible. Kimothi discute estos límites en el capítulo 5, PDF 135-136.

## Secuencia propuesta para los experimentos de IMP-13

1. **Base actual:** fijar corpus, consultas, modelo, segmentación, umbral y `k`; conservar estrategias, fragmentos, respuestas y tiempos.
2. **Segmentación y representación:** comparar una variable por vez y preservar procedencia y revisión. Una nueva representación exige reindexación identificable.
3. **Vía léxica y fusión:** comparar cada vía sola y las fusiones, con los mismos filtros y candidatos identificados; ajustar fuera del conjunto final de evaluación.
4. **Reordenamiento:** evaluar su aporte con recuperación inicial controlada, presupuesto final constante y costo medido.
5. **Contextualización:** separar texto original de representación enriquecida, controlar su calidad y comparar sobre las mismas preguntas.
6. **Decisión:** incorporar únicamente las alternativas justificadas por los resultados y los recursos disponibles, conservando pruebas de regresión y una explicación de las limitaciones.

No se fija un umbral universal de aceptación ni un proveedor obligatorio. Las fuentes justifican las preguntas y el método de comparación; los resultados del proyecto deben producirse y conservarse mediante su propia evaluación.

## Relación con los otros documentos

- [Criterios de diseño](CRITERIOS_DE_DISENO.md) conserva la referencia a *Head First Design Patterns* para responsabilidades, contratos y composición de objetos.
- Este documento aporta bibliografía específica para organizar, medir y experimentar con el RAG. No transforma los ejemplos de un libro o artículo en requisitos completos del sistema.
- [Plan de implementación](PLAN_DE_IMPLEMENTACION.md) mantiene las prioridades y los criterios de cierre; la bibliografía no marca tareas como terminadas.
- [Arquitectura y funcionamiento](ARQUITECTURA_Y_FUNCIONAMIENTO.md) describe lo que existe. Mantener separadas de esa descripción las técnicas propuestas que todavía no estén implementadas.
