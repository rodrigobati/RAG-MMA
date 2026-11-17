# Diagnóstico con tres pasajes: generación no completada

**Actualización posterior:** se realizó un [reintento autorizado](reintento-01/RESULTADOS.md) con el mismo mensaje y modelo. Gemini devolvió HTTP 200 y volvió a abstenerse. Los apartados siguientes conservan el registro del primer intento, que terminó con HTTP 503.

Fecha: 17 de noviembre de 2026. En esta primera ejecución se realizó **un intento**, autorizado por el usuario, sin cambios en el sistema.

## Resultado observado

Gemini respondió **HTTP 503**. El adaptador Java informó:

> Gemini respondió con estado HTTP 503

No se obtuvo texto del modelo. No hubo una nueva abstención ni una comparación generada que pudiera pasar por el validador. **Este intento no permite determinar si reducir el contexto evita la abstención.** No se realizaron reintentos automáticos.

Evidencia: [estado HTTP](http.json) y [registro de ejecución](ejecucion.json). El intento comenzó a las `15:51:55 -03:00` con `gemini-3.5-flash-lite`. El campo `llamadas_generacion: 1` cuenta el intento de generación; no significa que haya terminado correctamente.

## Qué se intentó comprobar

En la [prueba híbrida anterior con k=18](../bm25-hibrida-k18-20261117/RESULTADOS.md), Gemini había respondido:

> No hay información suficiente en los documentos proporcionados.

Se preparó una generación aislada para esta misma pregunta:

> ¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?

La única variación del mensaje fue retirar 15 de los 18 bloques documentales. Se conservaron tres pasajes que ya habían sido recuperados, con sus textos, procedencia e identificadores originales:

| Cita | Documento | Página / fragmento | Contenido pertinente del pasaje |
| --- | --- | --- | --- |
| C5 | `topuria.pdf` | 2 / 3 | Describe una transición de pie a suelo fluida y agresiva. |
| C12 | `topuria.pdf` | 1 / 1 | Describe grappling ofensivo y transiciones hacia control o intentos de finalización. |
| C17 | `Sergei Pavlovich – Perfil técnico y competitivo.pdf` | 2 / 4 | Indica que no usa grappling ofensivo y busca regresar a pie. |

Estos resúmenes describen los documentos del corpus. Los textos completos y su procedencia están en [contexto-seleccionado.json](contexto-seleccionado.json). Se conservaron también sus cortes de palabras y el contenido ajeno a la comparación que aparece dentro de cada fragmento.

**Esta selección manual no equivale a ejecutar la recuperación con k=3.** Las citas seleccionadas ocupaban los lugares 5, 12 y 17 de la recuperación híbrida anterior. No se implementó una selección automática.

## Condiciones conservadas

- Mismo modelo y adaptador original `ClienteGemini` del JAR utilizado en las pruebas anteriores.
- Mismas instrucciones, pregunta y cierre del mensaje. No se agregaron indicaciones para favorecer una respuesta.
- Textos documentales e identificadores C5, C12 y C17 sin modificaciones ni renumeración.
- Una llamada directa de generación, sin iniciar Spring y sin nueva clasificación, recuperación, consulta a bases o ingesta.

El mensaje pasó de 13.557 a 2.845 caracteres; los textos documentales, de 10.102 a 1.800. Son cantidades de caracteres, no mediciones de tokens. La preparación y los hashes están en [preparacion.json](preparacion.json).

| Condición | Control guardado | Intento actual |
| --- | --- | --- |
| Pasajes documentales | 18 | 3 seleccionados manualmente |
| Modelo | `gemini-3.5-flash-lite` | `gemini-3.5-flash-lite` |
| Texto generado disponible | Abstención literal | Ninguno: error HTTP 503 |
| Validación de formato y referencias | Rechazó la abstención sin citas | No ejecutada: no había respuesta |
| Comparación sobre el juego de suelo | No generada | No evaluable |

El control proviene de una ejecución anterior; no se volvió a enviar el contexto de 18 pasajes. Incluso si un futuro intento con tres pasajes respondiera, una sola comparación contra ese control guardado no demostraría por sí sola una causa: cambiarían la composición y longitud del contexto y podrían variar las salidas del modelo.

## Verificaciones y límites

[comprobaciones.json](comprobaciones.json) registra que:

- El mensaje y la respuesta del control son copias exactas de los archivos anteriores.
- Las instrucciones y la pregunta coinciden; el mensaje reducido se obtiene exclusivamente al retirar los otros 15 bloques.
- Los tres bloques conservados coinciden exactamente con los originales.
- Los hashes del JAR y de las clases fuente de consulta documental, recuperación, validación y Gemini coinciden con los registrados antes de la prueba.
- No existen una respuesta nueva del modelo ni un resultado nuevo del validador.

El auxiliar [GenerarConContexto.java](GenerarConContexto.java) compiló para Java 17 y se ejecutó en un contenedor descartable con el JAR original. Solo se añadieron los archivos de este experimento y su compilado auxiliar en `backend/Java/target/`; no se modificaron las fuentes ni la configuración del sistema. El auxiliar conserva el fallo y evita sobrescribir una ejecución existente.

Los controles rápidos del repositorio finalizaron correctamente sobre 286 archivos. Se verificaron los cinco JSON, los once enlaces locales de este informe y los finales de línea LF de los archivos del experimento.

No se repitieron las suites del backend y frontend porque no se modificó su implementación. Tampoco se obtuvo evidencia nueva sobre la corrección semántica de una respuesta: el error ocurrió antes de disponer de texto para analizar.

Al terminar esta primera ejecución quedó pendiente completar la generación en otro intento autorizado. El HTTP 503 no explica la abstención de las pruebas anteriores ni permite concluir que el contexto reducido funcione o falle. El resultado posterior se registra por separado en [reintento-01/RESULTADOS.md](reintento-01/RESULTADOS.md).

## Archivos de entrada y control

- [Mensaje original de 18 pasajes](prompt-original-18.txt).
- [Mensaje reducido de tres pasajes](prompt-reducido-3.txt).
- [Abstención original guardada](respuesta-original-18.txt).
- [Validación del control anterior](../bm25-hibrida-k18-20261117/hibrida/suelo-validacion.json).
