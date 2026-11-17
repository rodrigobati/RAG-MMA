# Desarrollo asistido por IA en RAG-MMA

Primera versión incorporada el 29 de octubre de 2026. El objetivo es trabajar sobre cambios concretos de este proyecto con contexto pertinente, comprobaciones y evidencia. Las tareas funcionales del [plan](PLAN_DE_IMPLEMENTACION.md) conservan su estado pendiente.

## Qué significa cada elemento

| Elemento | Para qué sirve aquí | Implementación |
| --- | --- | --- |
| AGENTS.md | Instrucciones generales y mapa de la arquitectura actual. | [Guía del repositorio](../AGENTS.md). |
| Skill | Procedimiento reutilizable que el agente carga para una tarea específica. | Desarrollo, revisión, implementación/evaluación del RAG y especialidades Java, React/TypeScript, Python/FastAPI, datos y Docker/integración en `.agents/skills/`. |
| Hook | Programa que se ejecuta al ocurrir un evento. | Antes del commit de Git y, una vez confiados en Codex, al iniciar sesión, antes de ciertas herramientas y al finalizar un turno. |
| Guardrail | Límite o comprobación para reducir actuaciones incorrectas. | Reglas de alcance y evidencia, detección de algunos comandos destructivos y comprobación de archivos preparados para commit. |

Las reglas escritas orientan al agente. Los programas aplican controles concretos. La revisión humana sigue siendo necesaria para aceptar comportamiento, decisiones y resultados semánticos. Estos controles asisten al agente que desarrolla el proyecto; no agregan validación semántica o seguridad a la aplicación RAG en ejecución.

## Cómo trabajar un cambio

1. Definir necesidad, alcance y criterios de aceptación a partir del pedido. Para cambios funcionales de cierta entidad, usar la [plantilla](plantillas/HISTORIA_DE_USUARIO.md), con ID del plan cuando corresponda. [HU-IMP-03](historias/HU-IMP-03.md) es un ejemplo pendiente sobre defectos reales de interpretación. Los ajustes pequeños pueden documentarse directamente en el pedido y la entrega.
2. Consultar AGENTS.md y el estado Git; cargar solamente las clases, contratos, pruebas y referencias pertinentes. Registrar decisiones estables en documentación y conservar el contexto de la tarea en la historia, sin copiar conversaciones completas ni secretos.
3. Implementar un cambio acotado con la skill apropiada. Mantener los contratos e invariantes que no sean el objetivo de la corrección. No ejecutar todo el plan por haberlo leído.
4. Verificar el comportamiento afectado y revisar el diff. Relacionar criterios con pruebas ejecutadas y resultados observados. La persona responsable revisa el cambio y sus decisiones antes de integrarlo o publicarlo.
5. Actualizar documentación y estado de la historia. Identificar verificaciones pendientes y limitaciones del entorno; no declarar terminado un criterio sin evidencia.

## Skills disponibles

| Invocación | Cuándo usarla |
| --- | --- |
| `$rag-mma-desarrollar-cambio` | Implementar una funcionalidad, corrección o refactorización con sus comprobaciones. |
| `$rag-mma-revisar-cambio` | Revisar un diff, commit o estado de trabajo y comunicar defectos accionables. |
| `$rag-mma-evaluar-rag` | Preparar o ejecutar una evaluación reproducible, separando recuperación, filtros, respuesta y respaldo documental. |

Las definiciones están en [desarrollo](../.agents/skills/rag-mma-desarrollar-cambio/SKILL.md), [revisión](../.agents/skills/rag-mma-revisar-cambio/SKILL.md) y [evaluación](../.agents/skills/rag-mma-evaluar-rag/SKILL.md). No requieren paquetes externos ni una API adicional.

El 2 de noviembre de 2026 se incorporaron las siguientes skills técnicas para el backend Java. Usar las que correspondan al cambio; una corrección de DTO no necesita cargar todas las especialidades.

| Invocación y definición | Cuándo usarla |
| --- | --- |
| [`$rag-mma-java-arquitectura`](../.agents/skills/rag-mma-java-arquitectura/SKILL.md) | Ubicar responsabilidades, modificar límites entre capas, integrar proveedores o cambiar el ensamblado. |
| [`$rag-mma-java-diseno`](../.agents/skills/rag-mma-java-diseno/SKILL.md) | Diseñar o refactorizar clases y algoritmos con los criterios de la bibliografía incorporada. |
| [`$rag-mma-java-api`](../.agents/skills/rag-mma-java-api/SKILL.md) | Cambiar endpoints, DTO, validaciones, multipart y errores, comprobando sus consumidores. |
| [`$rag-mma-java-persistencia`](../.agents/skills/rag-mma-java-persistencia/SKILL.md) | Trabajar con entidades JPA, filtros, consultas, actualización de perfiles y límites transaccionales. |
| [`$rag-mma-java-pruebas`](../.agents/skills/rag-mma-java-pruebas/SKILL.md) | Crear regresiones, elegir el nivel de prueba y diagnosticar Maven, Mockito o cobertura. |

Ejemplos: para corregir un filtro, consultar persistencia y pruebas; para sustituir un proveedor, arquitectura y el adaptador afectado; para cambiar un campo público, API y sus consumidores. Las skills orientan el trabajo y remiten al código actual; crearlas no implementa los pendientes ni demuestra que una prueba Java se haya ejecutado.

También se incorporaron el 2 de noviembre de 2026 las especialidades del frontend, basadas en React 18, TypeScript 5, Vite 5 y Tailwind 3:

| Invocación y definición | Cuándo usarla |
| --- | --- |
| [$rag-mma-react-componentes](../.agents/skills/rag-mma-react-componentes/SKILL.md) | Distribuir responsabilidades visuales, definir props y componer componentes de formularios, respuestas y citas. |
| [$rag-mma-react-api](../.agents/skills/rag-mma-react-api/SKILL.md) | Modificar contratos TypeScript, peticiones JSON/multipart y errores, siguiendo sus DTO y consumidores. |
| [$rag-mma-react-estado](../.agents/skills/rag-mma-react-estado/SKILL.md) | Coordinar inicialización, carga, consulta, efectos, reinicios y peticiones que terminan fuera de orden. |
| [$rag-mma-react-accesibilidad](../.agents/skills/rag-mma-react-accesibilidad/SKILL.md) | Trabajar sobre controles, mensajes, teclado, foco, diseño adaptable y navegación a las fuentes. |
| [$rag-mma-react-rendimiento](../.agents/skills/rag-mma-react-rendimiento/SKILL.md) | Investigar lentitud o bundle y comprobar una optimización con medidas y validaciones del frontend. |

Ejemplos: para conectar cancelación, consultar estado y API; para cambiar la presentación de citas, componentes y accesibilidad; para investigar renderizados costosos, rendimiento. Las guías generales de Vercel disponibles en el entorno son complementarias y requieren seleccionar lo compatible con este frontend. Esta incorporación documenta el procedimiento: no conecta la cancelación, crea una suite de tests ni ejecuta una auditoría de accesibilidad o rendimiento.

### Python y FastAPI

El 2 de noviembre de 2026 se incorporaron las skills del servicio vectorial. Su responsabilidad actual es generar representaciones; Java conserva la coordinación de ingesta, recuperación y consultas.

| Invocación y definición | Cuándo usarla |
| --- | --- |
| [$rag-mma-python-api](../.agents/skills/rag-mma-python-api/SKILL.md) | Cambiar entrada, salida, validación FastAPI/Pydantic y compatibilidad con los DTO y cliente Java. |
| [$rag-mma-python-modelo](../.agents/skills/rag-mma-python-modelo/SKILL.md) | Modificar selección, configuración, carga o ciclo de vida del modelo, considerando los vectores almacenados. |
| [$rag-mma-python-procesamiento](../.agents/skills/rag-mma-python-procesamiento/SKILL.md) | Trabajar con lotes, textos extensos, orden, validación numérica, concurrencia y recursos de inferencia. |
| [$rag-mma-python-errores](../.agents/skills/rag-mma-python-errores/SKILL.md) | Diagnosticar fallos, respuestas inconsistentes, tiempos, registros y disponibilidad del servicio. |
| [$rag-mma-python-pruebas](../.agents/skills/rag-mma-python-pruebas/SKILL.md) | Diseñar regresiones y separar pruebas con modelo sustituto, modelo real e integración con Java. |

Ejemplos: para agregar límites de entrada, contratos y procesamiento; para diferir la carga del modelo, modelo y pruebas; para una respuesta defectuosa que llega a Java, errores y el consumidor afectado. Se contemplan Python 3.11 en Docker, los requisitos actuales y la carga del modelo durante la importación. Las validaciones ampliadas, el estado/modelo explícito y una suite Python siguen pendientes en IMP-07, IMP-09 e IMP-10; estas skills no los implementan.

### Implementación del RAG

El 2 de noviembre de 2026 se incorporaron las skills de implementación del recorrido documental y de consultas. Complementan la skill de evaluación y aplican los criterios de la bibliografía incorporada al código actual; no agregan otra plataforma o framework al sistema.

| Invocación y definición | Cuándo usarla |
| --- | --- |
| [$rag-mma-ingesta](../.agents/skills/rag-mma-ingesta/SKILL.md) | Modificar preparación de PDF, fragmentación, metadatos y coordinación de recargas o fallos parciales. |
| [$rag-mma-clasificacion-consultas](../.agents/skills/rag-mma-clasificacion-consultas/SKILL.md) | Cambiar clasificación, reglas y coordinación de las vías semántica, estructurada y combinada. |
| [$rag-mma-recuperacion-contexto](../.agents/skills/rag-mma-recuperacion-contexto/SKILL.md) | Trabajar sobre candidatos, filtros, cortes, contexto y experimentos de recuperación. |
| [$rag-mma-generacion-citas](../.agents/skills/rag-mma-generacion-citas/SKILL.md) | Modificar prompts, referencias y alternativas ante generación vacía, síntesis rechazada o evidencia insuficiente. |
| [$rag-mma-trazabilidad-rag](../.agents/skills/rag-mma-trazabilidad-rag/SKILL.md) | Conservar identidad y procedencia, o incorporar seguimiento por etapa y artefactos de ejecución. |

Ejemplos: para cambiar segmentación, ingesta y trazabilidad; para modificar selección de una consulta combinada, clasificación y recuperación; para ajustar el formato de respuesta, generación/citas y sus consumidores. La skill `$rag-mma-evaluar-rag` conserva la responsabilidad de diseñar o ejecutar comparaciones reproducibles. Crear estas guías no implementa recargas seguras, recuperación léxica, reordenamiento, presupuestos de contexto ni validación semántica, y no cierra los pendientes del plan.

### PostgreSQL y Qdrant

El 2 de noviembre de 2026 se incorporaron las skills para trabajar sobre los almacenes y su estado conjunto. Complementan la persistencia Java, la ingesta y la trazabilidad; se cargan según el objetivo, sin repetir automáticamente todo el contexto de esas especialidades.

| Invocación y definición | Cuándo usarla |
| --- | --- |
| [$rag-mma-datos-identidad](../.agents/skills/rag-mma-datos-identidad/SKILL.md) | Cambiar claves, campos persistidos y políticas de asociación o actualización entre perfiles y documentos. |
| [$rag-mma-datos-consultas](../.agents/skills/rag-mma-datos-consultas/SKILL.md) | Verificar conjuntos, nulos, fronteras, consultas relacionales y filtros de payload sobre datos conocidos. |
| [$rag-mma-datos-recargas](../.agents/skills/rag-mma-datos-recargas/SKILL.md) | Diseñar sustitución, publicación, idempotencia y coordinación de cargas concurrentes. |
| [$rag-mma-datos-recuperacion](../.agents/skills/rag-mma-datos-recuperacion/SKILL.md) | Diagnosticar diferencias, reparar estados parciales o preparar y comprobar respaldos/restauración. |
| [$rag-mma-datos-evolucion](../.agents/skills/rag-mma-datos-evolucion/SKILL.md) | Evolucionar esquema, migraciones, índices y colecciones conservando datos y compatibilidad. |

Ejemplos: para cambiar `doc_id`, identidad y los consumidores; para proteger una recarga, recargas e ingesta; para recuperar una etapa faltante, recuperación y la política de datos correspondiente. Se conserva la distinción entre ausencia legítima de metadatos, fallo parcial y corrupción. Esta incorporación no modifica bases, agrega migraciones, crea respaldos ni demuestra una restauración o una garantía de concurrencia.

### Docker e integración

El 2 de noviembre de 2026 se incorporaron las skills de la última área del listado acordado. Se basan en Compose, Dockerfiles, verificaciones y limitaciones efectivamente presentes en el repositorio.

| Invocación y definición | Cuándo usarla |
| --- | --- |
| [$rag-mma-docker-configuracion](../.agents/skills/rag-mma-docker-configuracion/SKILL.md) | Cambiar construcción, variables, redes, puertos y recorridos de acceso entre host, navegador y contenedores. |
| [$rag-mma-docker-diagnostico](../.agents/skills/rag-mma-docker-diagnostico/SKILL.md) | Localizar fallos de arranque o comunicación y distinguir disponibilidad de corrección funcional. |
| [$rag-mma-docker-volumenes](../.agents/skills/rag-mma-docker-volumenes/SKILL.md) | Identificar almacenamiento persistente, conservar datos y separar recursos de pruebas. |
| [$rag-mma-integracion-servicios](../.agents/skills/rag-mma-integracion-servicios/SKILL.md) | Diseñar o implementar pruebas reales de contratos y recorridos acotados entre componentes. |
| [$rag-mma-integracion-ci](../.agents/skills/rag-mma-integracion-ci/SKILL.md) | Incorporar o revisar automatización, selección de controles, códigos de salida e informes de CI. |

Ejemplos: para cambiar una URL, configuración y el consumidor; para un servicio no saludable, diagnóstico; para probar ingesta completa, integración y aislamiento de volúmenes. Las skills distinguen lo que verifica cada healthcheck, la compilación con pruebas omitidas y las limitaciones de `test-rag.ps1` y del validador sobre un checkout limpio. Esta incorporación no inicia contenedores, altera volúmenes, implementa una suite de integración ni agrega un pipeline CI.

Con estas incorporaciones quedan cubiertas las seis áreas acordadas mediante 30 skills técnicas, más las tres transversales de desarrollo, revisión y evaluación del RAG. La cobertura corresponde a procedimientos documentados; las implementaciones y validaciones pendientes conservan su estado en el plan.

### Disponibilidad de las skills

Para su descubrimiento automático, iniciar Codex en `RAG-MMA/` o una subcarpeta del repositorio. Un chat iniciado en la carpeta académica superior no descubre automáticamente las skills de este repositorio hijo; en ese chat se pueden leer por su ruta explícita. La ubicación y el formato siguen la [documentación oficial de skills](https://learn.chatgpt.com/docs/build-skills).

## Comprobaciones y hook de Git

Requisito de estos scripts: Node.js 22 o posterior y Git disponibles en PATH. Ejecutar desde la raíz del repositorio:

```powershell
node scripts/ia/validar-cambio.mjs
node scripts/ia/validar-cambio.mjs --staged
node scripts/ia/validar-cambio.mjs --completo
node scripts/ia/comprobaciones.test.mjs
node scripts/ia/instalar-hooks.mjs
```

- Sin opciones: revisar archivos modificados y nuevos no ignorados del árbol de trabajo frente a HEAD.
- `--staged`: leer el contenido del índice, que puede diferir del archivo abierto. Es el modo utilizado por [pre-commit](../.githooks/pre-commit).
- `--json`: emitir el informe rápido estructurado; se puede combinar con `--staged`, no con `--completo`.
- `--completo`: primero ejecutar el control rápido; después, según los archivos cambiados, `mvn verify` para Java, tipos/lint/build para frontend y pruebas de los controles para `scripts/ia/`. Usa el árbol de trabajo. No instala dependencias ni inicia Docker. Puede abarcar cambios previos del usuario: revisar el informe y el alcance.
- El instalador activa únicamente `core.hooksPath=.githooks` en la configuración local de este clon. Se niega a reemplazar otra ruta de hooks o un pre-commit existente. En un clon nuevo hay que volver a ejecutarlo. No agrega archivos al índice ni crea commits.

El control rápido comprueba diff de Git, JSON, sintaxis de JavaScript, enlaces locales sencillos y bloques de código de Markdown, codificación, nombres `.env` reales y cabeceras de claves privadas. No imprime el contenido de las claves. No es un detector completo de secretos, un compilador Java/TypeScript ni un validador de referencias académicas. Los enlaces web y los enlaces a bibliografía fuera del repositorio requieren revisión aparte.

Para Python, las comprobaciones de comportamiento y contratos se eligen según el cambio; todavía no hay una suite propia. Como mínimo, comprobar sintaxis sin cargar el modelo, por ejemplo desde el directorio del servicio: `python -c "import ast,pathlib; ast.parse(pathlib.Path('servicio.py').read_text(encoding='utf-8'))"`. Esa comprobación no demuestra que FastAPI o el modelo funcionen. No presentar `--completo` como una validación exhaustiva de todas las tecnologías.

El pre-commit local puede omitirse con opciones de Git; no reemplaza una validación en CI. La incorporación de CI pertenece a IMP-10 y sigue pendiente. Para desactivar esta configuración local, comprobar que su valor sigue siendo `.githooks` y ejecutar `git config --local --unset core.hooksPath`.

## Hooks de Codex y activación

La configuración versionable está en [hooks.json](../.codex/hooks.json); el programa está en [codex-hook.mjs](../scripts/ia/codex-hook.mjs). El lanzador encuentra el programa desde la raíz o una subcarpeta, incluso con espacios en la ruta. No modifica la política de permisos de Codex.

| Evento | Acción |
| --- | --- |
| `SessionStart` | Recordar el proyecto activo y dónde buscar instrucciones, skills y flujo. |
| `PreToolUse` | Revisar comandos directos habituales de Docker/Git y las rutas declaradas en parches `apply_patch`; devolver una denegación para los casos reconocidos. |
| `Stop` | Informar el resultado del control rápido sobre el árbol de trabajo. No ejecutar pruebas Java/frontend, bloquear el cierre ni forzar cambios sobre trabajo previo. |

La configuración requiere confianza del proyecto y revisión explícita de los hooks. En Codex CLI, abrir `/hooks`, inspeccionar las definiciones y confiar las que se quieran habilitar. Una definición nueva o modificada requiere otra revisión. Crear el archivo no los activa. Los hooks locales de comando corresponden a ejecución y orquestación locales; no se debe asumir que funcionen con orquestación en la nube. Consultar la [documentación oficial de hooks](https://learn.chatgpt.com/docs/hooks) para compatibilidad y confianza.

Después de activarlos, comprobar en la sesión real que se ejecutan los eventos. Las pruebas incluidas verifican el programa, sus entradas/salidas y el lanzador; no acreditan que este chat haya cargado y confiado los hooks automáticamente.

## Guardrails incorporados y sus límites

| Regla | Cómo se comprueba | Límite |
| --- | --- | --- |
| Conservar datos y cambios previos. | Instrucciones; hook de Codex reconoce eliminación de volúmenes, `git reset --hard`, `git clean` forzado y `git push` forzado. | Reconoce comandos directos; no interpreta completamente PowerShell/Bash, scripts indirectos, variables ni comandos codificados. |
| Mantener parches dentro de RAG-MMA y fuera de `.git`. | Hook inspecciona encabezados de archivos, movimientos y enlaces del sistema de archivos. | Solo los parches interceptados. Una escritura por shell u otra herramienta depende de permisos y revisión. |
| Evitar versionar configuración privada evidente. | Control rápido y pre-commit sobre archivos preparados. | No detecta todas las clases de credenciales; revisar contenido y diff. |
| Mantener formato y archivos básicos válidos. | Control rápido de JSON, JavaScript, Markdown y diff. | No prueba corrección funcional ni compatibilidad de contratos. |
| Respetar arquitectura, contratos e identidad documental. | AGENTS.md, skills, pruebas funcionales y revisión. | No hay un analizador automático que garantice estas propiedades. |
| Sostener afirmaciones con evidencia. | Skills e historia relacionan aceptación, ejecución y revisión humana. | No se puede detectar automáticamente toda métrica inventada o respuesta semánticamente incorrecta. |

Los hooks son una ayuda adicional, no una frontera de seguridad. Un fallo o timeout del hook puede dejar la llamada sin esa comprobación. Mantener los permisos del entorno, respaldos y revisión del cambio. Para una operación excepcional solicitada explícitamente, acordar y revisar el procedimiento concreto; no ocultarla detrás de un comando indirecto para evitar el control.
