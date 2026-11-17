# `thinking_level=low` incorporado y verificado

El 17 de noviembre de 2026 se aplicó el ajuste autorizado: `ClienteGemini` envía `generation_config.thinking_level=low`. El modelo persistido continúa siendo `gemini-3.5-flash-lite`.

## Cambio aplicado

- [ClienteGemini.java](../../../backend/Java/src/main/java/com/rag/infraestructura/gemini/ClienteGemini.java): agrega la configuración al cuerpo de las solicitudes de Gemini.
- [PruebaClienteGemini.java](../../../backend/Java/src/test/java/com/rag/infraestructura/gemini/PruebaClienteGemini.java): verifica el campo en la solicitud HTTP serializada.
- Se documentó el nivel fijo en README y arquitectura. El cliente aplica la opción a clasificación, generación documental y extracción de metadatos.

Se conservan los contratos públicos, las instrucciones de generación y la recuperación. La propuesta previa quedó aplicada; el archivo histórico llamado `PROPUESTA_NO_APLICADA.patch` conserva el estado de aquella propuesta, no el estado actual del código.

## Pruebas Java

`mvn -o verify` terminó con éxito: **204 pruebas reportadas, 202 ejecutadas, cero fallos, cero errores y dos omitidas**. Se aprobaron los seis umbrales JaCoCo de al menos 90 %. Los detalles de las omisiones y cobertura están en [verificacion-java.json](verificacion-java.json); la salida completa, en [maven-verify.txt](maven-verify.txt).

JAR generado: SHA-256 `7880c62fefbad9a90ce932b792221165228a81aea3661a5797b9cfd32ced775c`. El JAR anterior se conservó en `backend/Java/target/control-before-thinking-low-20261117/app.jar`.

## Verificación con la aplicación actualizada

Se empaquetó el JAR verificado usando el runtime Docker local existente, sin descargas. La imagen se inició con su entrada normal `java ... -jar app.jar`, **sin auxiliares, montajes o interceptores que agregaran el parámetro**. El hash del JAR dentro del contenedor coincidió con el producido por Maven. La evidencia está en [imagen-verificada.json](imagen-verificada.json).

Se utilizó recuperación híbrida con k=18 y el corpus existente. Ambas consultas terminaron en HTTP 200.

### Comparación original

Pregunta: «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?».

Respuesta de la aplicación, en aproximadamente 6,301 segundos:

> - Topuria cuenta con una transición de pie a suelo fluida y agresiva, conectando golpes duros y tomando ángulos desde esa posición. [C5]
> - Pavlovich no utiliza el grappling de manera ofensiva y su intención técnica es siempre regresar a pie para mantener la pelea donde su striking domina. [C17]

La API devolvió **dos citas de los dos perfiles preguntados**, sin activar la devolución alternativa de pasajes. Se comprobó que ambos textos citados coinciden con el corpus: C5 describe la transición de Topuria y C17 el grappling no ofensivo y el regreso a pie de Pavlovich. La respuesta es una comparación básica; no describe todas las técnicas de suelo.

Entradas y salida: [solicitud](suelo-solicitud.json), [respuesta pública con citas completas](suelo-respuesta-api.json) y [ejecuciones](ejecuciones-api.json).

### Pregunta sin respaldo documental

Pregunta: «¿Cómo describe el corpus la técnica de natación de Pavlovich?».

La API respondió, en aproximadamente 7,897 segundos:

> No se pudo generar una síntesis completamente respaldada. Estos son los pasajes recuperados más relacionados:

A continuación mostró 18 pasajes. Sus citas coinciden con los documentos y no aportan una técnica de natación. Este resultado conserva el comportamiento existente de devolución alternativa; **no es una abstención limpia de la API**. En esta ejecución no se capturó la salida cruda del LLM, por lo que no se atribuye una frase específica al generador a partir de la respuesta pública.

Evidencia: [solicitud](sin-respaldo-solicitud.json) y [respuesta pública](sin-respaldo-respuesta-api.json).

## Conservación y pendientes

El corpus mantuvo sus 55 fragmentos y la huella `e35a80a33cd350d65fccf1713407ea7eb4ebfbdb574db412be1521ccaea32316` [antes](corpus-antes.json) y [después](corpus-despues.json). [comprobaciones.json](comprobaciones.json) registra los cambios esperados y 89 archivos ajenos conservados dentro de la muestra previa.

La imagen local `rag-mma-java-api:latest` quedó actualizada. El contenedor temporal de verificación se detuvo; no se dejó un servidor de prueba escuchando ni se inició el frontend. La [traza](java-traza.txt) quedó guardada sin la clave API.

Los controles rápidos finalizaron correctamente sobre 481 archivos. Se verificaron 13 JSON, 14 enlaces locales y la sintaxis del ejecutor de la prueba. El log de Maven se convirtió de Windows-1252 a UTF-8, conservando sus bytes previos en `backend/Java/target/registro-thinking-low-20261117/`. También se comprobó que el cambio de código coincide con el parche aprobado y que la evidencia no contiene la clave API.

Siguen pendientes los dos problemas observados durante el diagnóstico: la pregunta universitaria desviada a ranking y la presentación de abstenciones como pasajes. No se modificaron esos recorridos ni se repitió el caso universitario. Tampoco se ejecutó una nueva ingesta o una prueba de interfaz. Esta validación respalda la comparación observada, no una garantía de calidad para todas las preguntas.
