# Criterios de diseño aplicados a RAG-MMA

Incorporados el 28 de octubre de 2026 a partir del libro aportado por el usuario y del código de este repositorio. Complementan [AGENTS.md](../AGENTS.md) y el [Plan de implementación](PLAN_DE_IMPLEMENTACION.md). Son criterios para los cambios pendientes; este documento no incorpora las refactorizaciones al código.

La [Bibliografía aplicada al RAG](BIBLIOGRAFIA_APLICADA.md) agrega las fuentes de Kimothi, Bruch/Gai/Ingber y Anthropic para pipelines, evaluación, fusión y recuperación contextual. Las referencias de este documento siguen correspondiendo a *Head First Design Patterns*: los aportes de las otras obras se distinguen en la sección complementaria final.

## Fuente y alcance de la lectura

Referencia: Eric Freeman y Elisabeth Robson, *Head First Design Patterns*, segunda edición, O'Reilly Media, ISBN 978-1-492-07800-5. La ficha del ejemplar indica segunda edición de diciembre de 2020 y copyright de 2021. La portada y la ficha editorial se verificaron en las páginas 2, 4 y 5 del PDF aportado.

El archivo local se llama `Head-First-Design-Patterns_-Building-Extensible-and-Maintainable-Object-Oriented-Software-2nd-Editio.pdf` y está en la carpeta académica superior, fuera del repositorio. No se copia al proyecto. La copia tiene 972 páginas y fue generada desde un formato electrónico; las páginas indicadas aquí son posiciones del PDF, comenzando en 1, no números de la edición impresa. Se incluyen capítulo y apartado para localizar el contenido en otro ejemplar.

Se leyeron los apartados relevantes para las decisiones descritas y se revisaron visualmente las páginas con principios incluidos como imágenes. El libro trata diseño orientado a objetos y patrones; no es una especificación de arquitectura limpia, persistencia distribuida o evaluación de RAG. Las aplicaciones a RAG-MMA que siguen son decisiones propuestas para este código, no recomendaciones textuales de los autores sobre este sistema.

## Principios verificados y aplicación

| Principio o intención | Referencia del ejemplar | Aplicación propuesta en RAG-MMA |
| --- | --- | --- |
| Separar lo que cambia de lo estable. | Cap. 1, *Zeroing in on the problem* y *Separating what changes from what stays the same*; PDF 65-67. | Aislar reglas de segmentación y de interpretación, sin mezclarlas con PDFBox, transporte o formato de respuestas. |
| Programar contra un contrato y favorecer composición. | Cap. 1, *Designing the Duck Behaviors* y *HAS-A can be better than IS-A*; PDF 68-71 y 83-86. | Los casos de uso reciben colaboradores por sus contratos; la variación de un proveedor o algoritmo no requiere una jerarquía de servicios. |
| Reducir el acoplamiento entre objetos. | Cap. 2, *The Power of Loose Coupling*; PDF 135-136. | Separar consumidores y proveedores por obligaciones claras. No añadir notificaciones Observer si todavía no hay consumidores independientes que las necesiten. |
| Abrir puntos de extensión donde hay variación justificada. | Cap. 3, *The Open-Closed Principle*; PDF 180-182. | Una implementación alternativa debe poder incorporarse por el contrato correspondiente. No intentar cerrar todo a modificaciones: el propio capítulo advierte del costo de abstracciones innecesarias. |
| Invertir dependencias hacia abstracciones. | Cap. 4, *The Dependency Inversion Principle*; PDF 256-260 y 263-264. | Mantener los contratos del RAG en aplicación y los detalles de proveedor en infraestructura. Evaluar de forma incremental el acceso relacional directo cuando se amplíen los casos de uso de perfiles. |
| Distinguir adaptación, simplificación y conocimiento de colaboradores. | Cap. 7, *Adapter Pattern defined*, *Facade Pattern defined* y *The Principle of Least Knowledge*; PDF 418-420 y 441-446. | Los clientes externos traducen contratos; un caso de uso puede simplificar un recorrido al controlador. Esa simplificación debe informar fallos y resultados parciales, no ocultarlos. |
| Agrupar una responsabilidad y su motivo de cambio. | Cap. 9, *The Single Responsibility Principle*; PDF 538-540. | Separar interpretación, ejecución y presentación de consultas; usar un único componente de segmentación. No confundir responsabilidad única con tener un solo método. |
| Distinguir selección de algoritmo de cambios de estado. | Cap. 10, *The State Pattern defined* y comparación con Strategy; PDF 631-634. | Las vías de consulta y el ciclo de vida de una ingesta tienen intenciones distintas. Definir primero los contratos y las transiciones antes de decidir sus clases. |
| Introducir patrones por necesidad y valorar su costo. | Cap. 13, *Thinking in Patterns* y *Your Mind on Patterns*; PDF 847-854. | Preferir la solución mínima que resuelva la variación observada; no usar la cantidad de patrones como medida de calidad de arquitectura. |

## 1. Segmentación y coordinación de ingesta

**Estado observado.** `ServicioIngesta` usa PDFBox, contiene un método `fragmentar` y además un bucle propio que genera fragmentos con su procedencia. También coordina lotes, escritura en Qdrant y extracción de metadatos. La prueba directa del primer método no garantiza que el segundo recorrido se comporte igual.

**Aplicación de los principios.** Separar el algoritmo que produce fragmentos del trabajo de leer el PDF y coordinar su publicación. Debe existir una única implementación utilizada tanto por la ingesta como por sus pruebas. Sus entradas y salidas deben conservar página, texto, índice y posiciones de caracteres.

Si posteriormente se comparan segmentación por caracteres y por unidades textuales, un contrato de segmentación puede permitir intercambiar algoritmos mediante composición, siguiendo la intención de Strategy del capítulo 1. Un componente concreto es suficiente mientras solo exista una política estable y no haga falta sustituirla. No crear una cadena de clases abstractas o aplicar Template Method solamente porque hay varios pasos en la ingesta.

**Comprobación.** Cambiar la política de segmentación no modifica el adaptador de Qdrant ni obliga a duplicar extracción PDF. Las pruebas ejercitan el componente llamado por el caso de uso real y comprueban procedencia, solapamiento y límites.

**Vínculo con el plan.** IMP-06 para responsabilidades; IMP-01 e IMP-02 para publicación y resultados; IMP-13 para experimentar con algoritmos.

## 2. Interpretación, estrategias y ejecución de consultas

**Estado observado.** `OrquestadorConsultas` clasifica y selecciona tres caminos con un `switch`. `ServicioConsultasEstructuradas` interpreta texto, reconoce personas, construye filtros, consulta el repositorio y genera la presentación textual. El recorrido combinado además decide si puede utilizar búsqueda sin filtro o si debe terminar sin coincidencias.

**Aplicación de los principios.** Separar primero la interpretación de una pregunta en un resultado tipado y la ejecución de ese resultado. Distinguir selección de estrategia, condiciones sobre perfiles y presentación. Encapsular variaciones reales evita que cada nuevo filtro tenga que alterar reconocimiento, ejecución y texto en un mismo bloque.

Una interfaz de estrategia para las consultas es una alternativa cuando se necesite ampliar o sustituir los comportamientos de manera independiente. No es una corrección obligatoria del `switch` existente: con tres recorridos estables, una selección explícita puede seguir siendo la solución más simple. Una estrategia combinada tendría que componer la selección estructurada y la consulta documental, sin duplicar sus algoritmos ni perder los casos sin coincidencias.

El principio abierto/cerrado orienta las extensiones donde resultan útiles; no impide modificar el algoritmo defectuoso de fechas o la comparación numérica compartida. Nombrar una clase como Strategy no corrige esos resultados por sí solo.

**Comprobación.** Se pueden probar por separado la interpretación, la resolución del subconjunto y la recuperación. Una sustitución de estrategia conserva el contrato y las reglas de evidencia. Un subconjunto vacío interpretado nunca se convierte accidentalmente en una consulta sobre todo el corpus.

**Vínculo con el plan.** IMP-03, IMP-04 e IMP-06.

## 3. Contratos y adaptadores de proveedores

**Estado observado.** Ya existen `ModeloLenguaje`, `GeneradorVectores` y `AlmacenDocumental`. `ClienteOllama`, `ClienteVectoresSemanticos` y `ClienteQdrant` implementan esos contratos y traducen solicitudes o respuestas. `ConfiguracionAdaptadores` realiza el ensamblado. El acceso relacional sigue dependiendo de `RepositorioLuchadores`, que extiende `JpaRepository`.

**Aplicación de los principios.** Conservar la separación entre contrato de aplicación y formato del proveedor. La adaptación de Ollama, Python o Qdrant debe quedar en su cliente, no en el caso de uso que los consume. Construir e inyectar esos colaboradores en configuración. Evitar que un cambio de JSON, transporte o biblioteca se propague a las reglas de consulta.

Cuando el trabajo sobre perfiles lo justifique, evaluar un contrato de persistencia definido por las operaciones del caso de uso y un adaptador JPA. Separar también la entidad persistente del modelo de dominio solo si existe una necesidad concreta que compense ese costo. El libro sustenta la dirección de dependencias y el desacoplamiento; no exige por sí mismo esa distribución exacta de paquetes ni eliminar todas las anotaciones de frameworks.

Un caso de uso de consulta o gestión de perfiles puede proporcionar una interfaz sencilla al controlador, siguiendo la intención de Facade. Su resultado debe seguir distinguiendo éxito, ausencia de datos y fallo parcial. No añadir métodos que reenvíen llamadas sin aportar un límite útil, ni prohibir el acceso normal a datos de un DTO por una lectura mecánica del principio de menor conocimiento.

**Comprobación.** Cambiar un proveedor modifica su adaptador y ensamblado, con pruebas de contrato, sin alterar la semántica del caso de uso. Las pruebas del caso de uso pueden sustituir la dependencia pertinente. La integración real se comprueba además con la suite de IMP-10.

**Vínculo con el plan.** IMP-06, IMP-09 e IMP-10.

## 4. Creación de objetos y fábricas de alias

**Estado observado.** `FabricaCategoriaPeso`, `FabricaEstilosPelea` y `FabricaGuardia` reconocen nombres/alias y construyen conceptos del dominio. Su nombre no prueba que implementen Factory Method o Abstract Factory.

**Referencia específica.** En el capítulo 4, *Building a simple pizza factory* y *The Simple Factory defined*, PDF 225-228, se distingue la centralización de creación de los patrones de fábrica. La fábrica simple se presenta como un recurso de programación, no como un patrón GoF equivalente a Factory Method.

**Aplicación.** Centralizar definiciones canónicas y alias donde puedan reutilizarse en normalización y consultas; evitar listas incompatibles repartidas en varios servicios. Mantener estas fábricas sencillas mientras no exista una familia de productos o variación de creación que justifique otro diseño. No agregar herencia o familias de interfaces para justificar retrospectivamente un nombre de clase.

**Comprobación.** Un alias nuevo tiene resultados coherentes al ingresar perfiles e interpretar preguntas, y no produce coincidencias cruzadas entre categorías. Documentar como propuesta cualquier unificación pendiente: actualmente hay reglas léxicas en varios componentes.

**Vínculo con el plan.** IMP-03, IMP-05 e IMP-06.

## 5. Estados y resultados de la ingesta

**Estado observado.** Los servicios no exponen un modelo explícito del ciclo de la ingesta. La extracción puede fallar o rechazar un perfil y el controlador responder como si la carga hubiera terminado completamente.

**Aplicación.** Definir estados, transiciones permitidas y resultados observables para preparar, publicar, fallar y recuperar una revisión, según el diseño de IMP-01 e IMP-02. Inicialmente un tipo de estado y una tabla de transiciones pueden ser suficientes. Considerar el patrón State cuando cada estado concentre comportamiento diferente y la dispersión de condicionales lo justifique.

El capítulo 10 distingue State de Strategy por la intención: el primero cambia el comportamiento según el estado interno; el segundo encapsula algoritmos intercambiables. Un enum llamado `EstadoIngesta` sería una propuesta de modelo, no evidencia de que ya se implementó el patrón State. Ninguna de estas alternativas proporciona durabilidad, atomicidad entre bases o recuperación de procesos por sí sola.

**Comprobación.** Se rechazan transiciones inválidas; los fallos dejan un resultado identificable y recuperable; las operaciones consultables utilizan una revisión válida. Las pruebas cubren tanto las transiciones como los efectos en persistencia.

**Vínculo con el plan.** IMP-01, IMP-02, IMP-05 e IMP-08.

## 6. Medición y responsabilidades transversales

**Estado observado.** Varias clases de aplicación y clientes realizan impresiones a consola junto con su trabajo principal. IMP-11 propone mediciones y trazabilidad por operación y etapa.

**Referencia específica.** El capítulo 3, *The Decorator Pattern defined*, PDF 188-189, describe la adición de responsabilidades a un objeto mediante composición, conservando la interfaz esperada por sus consumidores.

**Aplicación.** Un envoltorio que mida una implementación de `ModeloLenguaje` o `GeneradorVectores` puede ser una aplicación de Decorator si permite reutilizar esa medición de manera independiente. Compararlo con registros directos o instrumentación ya disponible antes de incorporarlo. No distribuir la política de métricas o diagnóstico entre múltiples implementaciones del mismo proveedor.

No usar el mismo argumento para añadir automáticamente reintentos alrededor de escrituras: su seguridad depende de la idempotencia y del estado de la operación, aspectos de IMP-01 e IMP-07. Tampoco introducir Observer, eventos distribuidos o una cola solo para imprimir progreso de una carga.

**Comprobación.** Agregar o quitar medición no modifica resultados, excepciones ni filtros. Cada intento y etapa se contabiliza sin duplicación; la operación conserva su identidad.

**Vínculo con el plan.** IMP-07 e IMP-11.

## Criterio para aceptar una decisión de diseño

Antes de incorporar una abstracción o patrón, dejar claro:

1. Qué problema o variación comprobada del código se quiere resolver.
2. Qué contrato, comportamiento y responsabilidad permanecerán estables.
3. Por qué la solución simple actual resulta insuficiente y qué costo introduce la alternativa.
4. Si se trata de corregir un resultado o de reorganizar conservando el comportamiento válido; las regresiones deben reflejar esa diferencia.
5. Cómo las pruebas comprueban la variación, las reglas de negocio y los efectos sobre los datos, sin limitarse a comprobar que existen nuevas clases.

Los capítulos 3, 4 y 13 advierten del costo de aplicar principios de forma mecánica. No exigir una interfaz por clase, eliminar todos los condicionales, contar patrones o copiar los diagramas del libro para considerarlo incorporado. Los cambios útiles hacen más claras las responsabilidades y permiten modificar el comportamiento previsto con efectos controlados.

La consistencia entre Qdrant y PostgreSQL, la calidad de la recuperación y el respaldo semántico de respuestas continúan siendo problemas específicos del proyecto. Este libro aporta herramientas de diseño de objetos para organizar sus soluciones; no constituye evidencia de que esos problemas estén resueltos ni de que una modificación mejore la calidad del RAG.

## Bibliografía complementaria y decisiones conjuntas

| Decisión de diseño | Aporte complementario | Aplicación al proyecto |
| --- | --- | --- |
| Separar lectura, segmentación, indexación y consulta. | Kimothi distingue pipelines de indexación y generación, y sus etapas evaluables. | Extraer responsabilidades reales en IMP-06, manteniendo la coordinación Java y resultados explícitos de ingesta. La modularidad se puede implementar dentro del monolito. |
| Permitir variaciones en recuperación sin filtrar detalles de proveedores. | Bruch, Gai e Ingber comparan fusión de puntuaciones y rankings; Kimothi presenta componentes intercambiables. | Un contrato útil debe conservar candidatos, filtros, puntuaciones, método y procedencia. No basta una interfaz que oculte los datos necesarios para evaluar cada alternativa. |
| Separar contenido original y representación preparada para buscar. | El apéndice de Anthropic distingue pasaje esperado y contexto, y presenta variantes de contextualización. | Preservar evidencia original y versionar el enriquecimiento; una representación generada no se convierte en texto del PDF por estar indexada. |
| Probar algo más que la forma de las clases. | Kimothi distingue pertinencia del contexto, respaldo de respuesta y pertinencia respecto de la pregunta. | Las pruebas del diseño deben comprobar contratos y decisiones; IMP-04 debe medir además los resultados del RAG con casos etiquetados. |
| Justificar el costo de nuevas abstracciones. | Las fuentes comparativas requieren distinguir qué técnica cambia y qué se mide. | Introducir límites que faciliten experimentar una variación concreta. Mantener una base y evitar cambiar simultáneamente arquitectura, modelo y corpus para después atribuir toda diferencia a un patrón. |

Los apartados y páginas de esas fuentes, las limitaciones y la correspondencia con IMP-04 e IMP-13 están en [Bibliografía aplicada](BIBLIOGRAFIA_APLICADA.md). Incorporar estas referencias no modifica las prioridades de integridad de datos ni demuestra mejoras de calidad o rendimiento.
