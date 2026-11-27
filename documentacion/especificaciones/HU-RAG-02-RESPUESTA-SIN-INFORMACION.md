# HU-RAG-02: conservar la respuesta de información insuficiente

**Estado:** implementada y activada en la API habitual. Verificaciones locales aprobadas y caso real de información insuficiente comprobado con Gemini en los tres métodos.

**Fecha:** 25 de noviembre de 2026. **Proyecto:** RAG-MMA. **Relación con el plan:** IMP-04, tratamiento y evaluación de respuestas sin información suficiente.

## 1. Qué se quiere corregir

**Como** persona que consulta documentos, **quiero** recibir el mensaje de falta de información cuando el modelo lo devuelve explícitamente, **para** distinguir esa situación de una respuesta con datos o de una lista de pasajes relacionados.

En términos sencillos: si el modelo responde «No hay información suficiente en los documentos proporcionados.», la aplicación debe mostrar ese mensaje y dejar las citas vacías. No debe reemplazarlo por fragmentos de MMA que no responden la pregunta.

Esta historia define el cambio y registra su implementación. Los resultados experimentales anteriores se conservan como evidencia del comportamiento previo.

## 2. Problema comprobado

En la [comparación del 25 de noviembre](../evaluaciones/comparativa-recuperacion-20261125/RESULTADOS.md), la pregunta «¿Qué dicen los documentos sobre la técnica de natación de Pavlovich?» produjo el mismo resultado en los tres modos:

| Etapa | Resultado observado |
| --- | --- |
| Generación | El modelo devolvió exactamente el mensaje de información insuficiente. |
| Validación de referencias | La línea se descartó por no contener una cita como `[C1]`. |
| Respuesta pública | La aplicación sustituyó el mensaje por un aviso y 18 pasajes con 18 citas. |

Salidas originales: [vectorial](../evaluaciones/comparativa-recuperacion-20261125/vectorial/capturas/04-respuesta.txt), [BM25](../evaluaciones/comparativa-recuperacion-20261125/bm25/capturas/04-respuesta.txt) e [híbrida](../evaluaciones/comparativa-recuperacion-20261125/hibrida/capturas/04-respuesta.txt). Ejemplo de [validación rechazada](../evaluaciones/comparativa-recuperacion-20261125/vectorial/natacion-validacion.json) y [respuesta pública](../evaluaciones/comparativa-recuperacion-20261125/vectorial/natacion-respuesta-api.json).

Antes de esta corrección, [ServicioConsultaDocumental](../../backend/Java/src/main/java/com/rag/aplicacion/ServicioConsultaDocumental.java) permitía el mensaje literal en su prompt, pero luego lo enviaba al validador de afirmaciones con citas. Al no quedar líneas aceptadas, devolvía pasajes. [ValidadorRespuestaDocumental](../../backend/Java/src/main/java/com/rag/aplicacion/ValidadorRespuestaDocumental.java) aplicaba su regla general de referencias. La corrección reconoce ese mensaje en el servicio antes de llegar al validador, cuya lógica se conserva.

El modelo también devolvió ese mensaje en suelo/híbrida, aun habiendo pasajes pertinentes. Por eso esta corrección **conserva una respuesta explícita del modelo; no demuestra que el corpus carezca realmente de información** ni resuelve las abstenciones equivocadas. «Abstención» significa aquí que el modelo declara que no puede responder con la información disponible.

## 3. Comportamiento esperado

### Reconocer el mensaje completo

El mensaje reconocido será exactamente:

> No hay información suficiente en los documentos proporcionados.

Se comparará el texto completo después del recorte de espacios y saltos de línea iniciales y finales que ya realiza el servicio mediante `trim()`. Se conservarán mayúsculas, acentos, puntuación y espacios interiores del mensaje definido.

No se reconocerá por contener la frase dentro de un texto más largo. Tampoco se admitirán automáticamente paráfrasis, comillas envolventes, prefijos, viñetas o referencias agregadas. Esas salidas seguirán el recorrido ordinario de validación. Esto evita que una respuesta con datos adicionales eluda el control de citas por incluir la frase.

### Resolver la respuesta antes de validar afirmaciones

El servicio documental distinguirá estos casos:

| Situación | Resultado esperado |
| --- | --- |
| No se recuperaron fragmentos útiles | Conservar el mensaje de información insuficiente, citas vacías y ninguna llamada de generación, como ahora. |
| Hay fragmentos y el modelo devuelve únicamente el mensaje reconocido | Devolver el mensaje canónico y `citas: []`; no presentar los pasajes recuperados. |
| Hay fragmentos y el modelo devuelve datos con referencias | Aplicar la validación actual; devolver las líneas aceptadas y solo las citas utilizadas. |
| La generación está vacía o no queda ninguna línea aceptada por sus referencias | Conservar la alternativa actual de aviso y pasajes recuperados con su procedencia. |
| Falla una dependencia | Conservar el tratamiento de errores existente; no convertir el fallo en información insuficiente ni agregar reintentos. |

El reconocimiento debe ocurrir en [ServicioConsultaDocumental](../../backend/Java/src/main/java/com/rag/aplicacion/ServicioConsultaDocumental.java), antes de validar las afirmaciones. No se marcará una abstención como una afirmación «verificable». El validador conservará su responsabilidad de comprobar referencias de líneas factuales; la existencia de una referencia sigue sin demostrar respaldo semántico.

La política se aplicará por igual a `VECTORIAL`, `LEXICA` e `HIBRIDA`, a través del puerto común `ModeloLenguaje`. No requerirá llamadas adicionales al modelo ni nuevas búsquedas.

### Contrato público

Para una consulta documental con recuperación vectorial, el resultado esperado es HTTP 200 con el contrato existente:

```json
{
  "respuesta": "No hay información suficiente en los documentos proporcionados.",
  "citas": [],
  "recuperacion": {
    "modo": "VECTORIAL",
    "degradada": false
  }
}
```

Se conservará el modo realmente utilizado: `LEXICA` o `HIBRIDA` cuando corresponda. La abstención no convierte una recuperación exitosa en una recuperación degradada. No se agregarán campos ni se cambiará el DTO [RespuestaConsulta](../../backend/Java/src/main/java/com/rag/dto/RespuestaConsulta.java).

Las citas vacías significan que la respuesta no cita fragmentos; no significan que no se haya realizado una búsqueda. El frontend ya admite citas vacías y conserva la información de recuperación en [PanelRespuesta](../../frontend/src/componentes/PanelRespuesta.tsx).

El mismo servicio puede utilizarse con un alcance documental restringido. Se conservarán sus filtros. En el recorrido combinado, el orquestador seguirá reuniendo los datos estructurados con la respuesta documental: esta historia no cambia esa composición ni descarta datos relacionales válidos.

## 4. Criterios de aceptación y comprobaciones

Los criterios CA-01 a CA-09 se comprobaron localmente, con dependencias sustituidas y el servicio y validador reales, sin Docker, Gemini ni bases persistentes. La sección 6 relaciona cada criterio con las pruebas ejecutadas. Esta tabla conserva el contrato de comportamiento exigido.

| ID | Dado / cuando / entonces | Comprobación prevista |
| --- | --- | --- |
| CA-01 | Dados fragmentos recuperados, cuando el modelo devuelve el mensaje literal, entonces se devuelve ese mismo mensaje, con citas vacías y sin el aviso de pasajes. | Regresión en `PruebaServicioConsultaDocumental`; una llamada de generación. Debe fallar con el comportamiento anterior. |
| CA-02 | Dado el mensaje con espacios o saltos de línea solo al inicio o al final, entonces se reconoce y se devuelve el mensaje canónico. | Casos de entrada con el recorte permitido. |
| CA-03 | Dada cualquiera de las tres modalidades, entonces el mensaje conserva el resultado anterior y el modo efectivo en `recuperacion`, sin marcarlo degradado. | Casos locales para `VECTORIAL`, `LEXICA` e `HIBRIDA`; comprobación de respuesta y metadatos. |
| CA-04 | Dada una respuesta que contiene la frase y datos adicionales, entonces no se toma como abstención completa; sus líneas pasan por la validación ordinaria. | Un caso con una línea factual citada que se conserva y otro sin referencias válidas que termina en pasajes. |
| CA-05 | Dadas afirmaciones sin citas, con referencias desconocidas o una mezcla de líneas válidas e inválidas, entonces se conservan las reglas actuales de descarte y las citas realmente utilizadas. | Mantener las pruebas del servicio y de `PruebaValidadorRespuestaDocumental`; incluir una respuesta factual sin citas como caso de alternativa. |
| CA-06 | Dada una generación vacía, entonces se siguen mostrando pasajes; dada una recuperación vacía, entonces se devuelve información insuficiente sin llamar al modelo. | Mantener las regresiones de ambos casos, incluido el límite de longitud de los pasajes. |
| CA-07 | Dado un error del proveedor, entonces se propaga como error de dependencia y no como abstención. | Caso local del servicio con excepción y comprobación HTTP 503 con MockMvc para `/consultar`. |
| CA-08 | Dada una respuesta documental de información insuficiente, entonces el contrato HTTP contiene el mensaje, un arreglo `citas` vacío y los metadatos de recuperación. | MockMvc en `PruebaControladorRag`; comprueba serialización, sin sustituir la regresión funcional del servicio. |
| CA-09 | Dado un alcance documental restringido, entonces la corrección conserva los documentos permitidos y no inicia una búsqueda global adicional. | Regresión del servicio con `AlcanceDocumental.soloDocumentos`. |

No es necesario convertir cada fila en una clase nueva. Se extenderán las suites existentes y se mantendrán las comprobaciones pertinentes.

### Ajustes de las pruebas existentes

En [PruebaServicioConsultaDocumental](../../backend/Java/src/test/java/com/rag/aplicacion/PruebaServicioConsultaDocumental.java) se ajustaron dos casos:

- La entrada literal que antes se usaba en `devuelvePasajesSiLaGeneracionNoProduceAfirmacionesVerificables` se convirtió en la regresión `conservaLaAbstencionDelModeloAunqueExistanFragmentos`, con citas vacías. Se conservó el primer nombre para un caso distinto de respuesta factual sin citas que sí termina en pasajes.
- `limitaLaLongitudDeLosPasajesDeRespaldo` ahora utiliza una generación vacía para activar la alternativa. Conserva las aserciones sobre el límite de 500 caracteres y el truncamiento.

Las reglas generales de [PruebaValidadorRespuestaDocumental](../../backend/Java/src/test/java/com/rag/aplicacion/PruebaValidadorRespuestaDocumental.java) siguen vigentes. Se agregó un caso de líneas vacías entre afirmaciones citadas, que comprueba que se conservan solo el texto útil y sus referencias. No se flexibilizó el validador para aceptar datos sin referencias.

## 5. Alcance técnico de la implementación

El cambio se concentra en el servicio documental y sus pruebas. Se agregó la comparación del texto completo con el mensaje canónico antes de validar afirmaciones. La misma constante se reutiliza en el prompt, conservando su redacción. No cambian los DTO, la lógica del validador ni los adaptadores de los proveedores.

La secuencia ejecutada fue:

1. Ajustar la regresión y ejecutarla con el código anterior: una prueba, un fallo esperado por recibir pasajes en lugar del mensaje literal.
2. Incorporar el reconocimiento del mensaje completo antes de la validación de afirmaciones.
3. Actualizar las entradas de las pruebas de alternativas y agregar los casos de límites, modalidades, filtros y contrato HTTP.
4. Ejecutar la verificación completa de Maven y conservar los umbrales de cobertura del repositorio. La primera ejecución pasó las pruebas, pero no el mínimo global de complejidad; el caso de líneas vacías del validador cubrió una rama pendiente pertinente al tratamiento de respuestas. La ejecución final pasó todos los controles.
5. Actualizar README, arquitectura e instrucciones del repositorio con el comportamiento implementado y registrar la evidencia de cierre.

Quedan fuera de esta corrección los cambios de recuperación, corpus, segmentación, `k`, modelos, prompts como experimento, interfaz, clasificación, composición SQL/documental y solución de los HTTP 503 de Gemini. Tampoco incluye reintentos ni una comprobación semántica automática de suficiencia o de todas las afirmaciones.

Las ejecuciones históricas se conservan como resultados del comportamiento anterior. La repetición real posterior con Gemini y su comparación están registradas en la sección 7. Las pruebas locales demuestran la corrección de esta política, pero no la capacidad del modelo de abstenerse correctamente ante cualquier pregunta.

## 6. Verificación y cierre local

La implementación y la verificación se realizaron el 25 de noviembre de 2026. La evidencia está guardada en [VERIFICACION.json](../evaluaciones/abstencion-local-20261125/VERIFICACION.json), incluidos el fallo previo, los conteos de pruebas, los resultados de cobertura, los comandos y los hashes de las fuentes verificadas.

| Criterio | Pruebas que lo comprueban | Resultado |
| --- | --- | --- |
| CA-01 | `conservaLaAbstencionDelModeloAunqueExistanFragmentos` | Falló antes de corregir; pasó después. |
| CA-02 | `reconoceLaAbstencionConEspaciosExteriores` | Pasaron los tres casos. |
| CA-03 | `conservaLaAbstencionYElModoDeRecuperacion` | Pasaron vectorial, léxica e híbrida. |
| CA-04 | `validaLosDatosCitadosCuandoLaAbstencionEsSoloUnaParteDelTexto`, `noAceptaDatosSinReferenciasValidasPorAcompanarLaAbstencion` y `noTrataComoAbstencionLiteralLasVariantesNoAdmitidas` | Pasaron los casos de texto adicional, referencias inválidas y variantes no admitidas. |
| CA-05 | `devuelvePasajesSiLaGeneracionNoProduceAfirmacionesVerificables`, `devuelvePasajesCuandoLaRespuestaUsaUnaCitaNoRecuperada` y la suite del validador | Pasaron; las reglas de referencias se conservan. |
| CA-06 | `devuelvePasajesAnteUnaRespuestaEnBlanco`, `noInvocaElModeloCuandoNoHayFragmentosUtiles` y `limitaLaLongitudDeLosPasajesDeRespaldo` | Pasaron. |
| CA-07 | `propagaElErrorDelModeloSinConvertirloEnAbstencionNiReintentar` y `mantieneElErrorDeGeminiEnLaConsultaSinPresentarloComoAbstencion` | Pasaron la propagación y el contrato HTTP 503. |
| CA-08 | `serializaLaAbstencionConCitasVaciasYElModoEfectivo` | Pasaron los tres modos con MockMvc. |
| CA-09 | `conservaLaAbstencionSinAmpliarElAlcanceDocumental` | Pasó; se conserva el filtro sin búsqueda global adicional. |

**Resultado completo:** Maven registró 225 casos: 223 aprobados, cero fallos, cero errores y dos omitidos. Las suites afectadas registraron 27 casos del servicio documental, ocho del validador y 24 del controlador, todos aprobados. JaCoCo pasó los mínimos globales del 90 % en los seis contadores configurados. El servicio documental quedó con 78/78 líneas y 16/16 ramas cubiertas. Son medidas de cobertura de código, no de calidad del RAG.

Los dos casos omitidos son la evaluación real de recuperación, que requiere `RAG_EVALUACION_ARCHIVO`, y la integración de BM25/Qdrant, que requiere `QDRANT_URL_PRUEBA`. Sus condiciones no estaban configuradas y no se activaron servicios para ejecutarlos.

Los comandos se ejecutaron desde `backend/Java/`, con dependencias de la caché local:

```text
mvn -o -B -ntp -f pom-verificacion-hu-rag-02.xml -Dtest=PruebaServicioConsultaDocumental#conservaLaAbstencionDelModeloAunqueExistanFragmentos test
mvn -o -B -ntp -f pom-verificacion-hu-rag-02.xml verify
```

El POM temporal era una copia del original con una sola diferencia: `build.directory` apuntaba a `target/verificacion-hu-rag-02`. Así se ejecutaron el ciclo completo y sus controles de cobertura sin reemplazar el JAR del servicio habitual. El POM original y ese JAR conservaron sus hashes. La copia temporal se retiró de la raíz de Java; los logs, los informes de Surefire/JaCoCo, el JAR verificado y una copia del POM ejecutado quedaron en ese directorio de salida local, ignorado por Git.

La corrección del código queda cerrada con los criterios CA-01 a CA-09 comprobados localmente. La activación y la verificación real posterior se registran por separado en la sección 7. No se atribuye a las pruebas locales una mejora medida de recuperación ni una garantía de abstención correcta del modelo.

La separación entre procedencia de las citas, pertinencia de la respuesta y abstención sigue los [criterios de evaluación del proyecto](../BIBLIOGRAFIA_APLICADA.md#criterios-de-evaluación-que-se-incorporan-al-plan). Esta historia no declara completada la evaluación general de IMP-04.

## 7. Activación y comprobación real posterior

El 25 de noviembre de 2026 se activó el JAR verificado en la API habitual, que volvió a responder con salud `UP`. Se conservó su configuración, su contenedor y una copia del JAR anterior. Se comprobaron los hashes del archivo local y del JAR montado dentro del contenedor.

Se repitió la pregunta conocida sobre la técnica de natación de Pavlovich con vectorial, BM25 e híbrida, en instancias diagnósticas del mismo JAR y configuración. Las tres generaciones devolvieron el mensaje literal de información insuficiente y las tres respuestas públicas lo conservaron con `citas: []`, el modo correspondiente y `degradada: false`. Cada contexto contenía 18 fragmentos.

Hubo dos intentos iniciales detenidos antes de generar porque faltó inicializar el estado local de BM25 en las instancias de prueba. Se conservaron y luego se completaron esos dos casos con la preparación corregida. En total hubo cinco peticiones públicas, cinco clasificaciones y tres generaciones reales; cada generación se ejecutó una sola vez.

La API habitual quedó con recuperación vectorial. Se conservaron el corpus, los perfiles y el esquema; las instancias diagnósticas se retiraron. Los [resultados y el antes/después](../evaluaciones/abstencion-real-20261125/RESULTADOS.md) incluyen las respuestas originales, los controles, los tiempos observados y la incidencia de preparación. La [revisión local de esos artefactos](../evaluaciones/abstencion-real-20261125/revision-local.json) deja constancia de los conteos y de las 54 apariciones de fragmentos comprobadas.

Este resultado verifica la corrección en el caso documentado; no completa la evaluación general de IMP-04 ni demuestra calidad de abstención para otras preguntas. No se ejecutó una prueba del frontend en el navegador.
