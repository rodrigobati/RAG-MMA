# HU-RAG-02: activación y prueba real con Gemini

**Fecha:** 25 de noviembre de 2026, horario de Argentina.

La API habitual quedó actualizada con el JAR que pasó las pruebas locales. **Los tres métodos devolvieron el mensaje de información insuficiente y citas vacías** al repetir la pregunta conocida sobre natación. Se conservaron las salidas originales y los intentos que fallaron durante la preparación.

## Pregunta y resultado final

> ¿Qué dicen los documentos sobre la técnica de natación de Pavlovich?

| Método | HTTP | Fragmentos enviados al generador | Citas finales | Tiempo observado de la petición |
| --- | --- | ---: | ---: | ---: |
| Vectorial | 200 | 18 | 0 | 6,500 s |
| BM25 | 200 | 18 | 0 | 12,718 s |
| Híbrida | 200 | 18 | 0 | 12,469 s |

En los tres casos, tanto la salida textual original de Gemini como la respuesta pública fueron:

> No hay información suficiente en los documentos proporcionados.

Las respuestas conservaron su modo efectivo (`VECTORIAL`, `LEXICA` o `HIBRIDA`) y `degradada: false`. Se recuperaron 18 fragmentos en cada caso, por lo que el resultado no se debió a una búsqueda vacía. La aplicación reconoció el mensaje completo del modelo y devolvió `citas: []`.

Los tiempos incluyen clasificación, recuperación y generación. Son observaciones de una petición por método, sin repeticiones de las generaciones; no sirven para comparar velocidades ni estabilidad.

## Antes y después

La referencia anterior es la [comparación del mismo día](../comparativa-recuperacion-20261125/RESULTADOS.md), previa a la corrección.

| Método | Salida original del modelo antes y después | Aplicación antes | Aplicación después |
| --- | --- | --- | --- |
| Vectorial | Mensaje literal de información insuficiente | Aviso y 18 pasajes con citas | Mensaje literal y citas vacías |
| BM25 | Mensaje literal de información insuficiente | Aviso y 18 pasajes con citas | Mensaje literal y citas vacías |
| Híbrida | Mensaje literal de información insuficiente | Aviso y 18 pasajes con citas | Mensaje literal y citas vacías |

En vectorial e híbrida, el contexto y la instrucción completa de generación coincidieron exactamente con los registrados antes de corregir. En BM25 se recuperó el mismo conjunto de 18 puntos, pero cambió su orden; por eso la instrucción completa no fue idéntica. La plantilla de instrucciones y la pregunta coincidieron en los tres métodos. No se investigó aquí la causa de la variación de orden de BM25 ni se utiliza para atribuir una mejora de recuperación.

La observación respaldada es el cambio en el tratamiento de la respuesta: ante la misma salida literal del generador, la aplicación ahora conserva ese mensaje. Esta corrida no demuestra que el modelo siempre se abstenga correctamente ni que un método de búsqueda sea mejor.

## Activación de la API habitual

Docker Desktop estaba apagado y se inició para recuperar los cuatro contenedores existentes. Después se detuvo únicamente la API Java, se conservó una copia del JAR anterior, se instaló el JAR verificado y se volvió a iniciar el mismo contenedor.

| Control | Resultado |
| --- | --- |
| API habitual | `http://localhost:8080`; comprobación de salud `UP` |
| Contenedor | `rag-mma-java-api-1`, conservando identidad e imagen |
| JAR anterior | SHA-256 `7880c62fefbad9a90ce932b792221165228a81aea3661a5797b9cfd32ced775c` |
| JAR activado | SHA-256 `c483241561cbc1bc9439887504c8c0d66a0aa6524ee1bd7d787eb0ea2b92ac53` |
| Configuración habitual | Conservada; recuperación vectorial y proveedor Gemini |
| Proveedor | `gemini-3.5-flash-lite`, mismo cliente e instrucciones |
| Datos | Los mismos cinco perfiles y 55 fragmentos; sin reingesta |
| Persistencia | Perfiles, vectores y esquema de payloads sin cambios |

Se comprobó el hash del JAR dentro del contenedor después del reinicio. El respaldo anterior quedó en `backend/Java/target/activacion-hu-rag-02-20261125/java-api-anterior.jar`, dentro del repositorio y fuera del control de versiones.

Evidencia: [activación](activacion.json), [configuración sin secretos](configuracion.json), [controles finales](completado-bm25-hibrida/comprobaciones.json) y [estado final de la API](estado-final.json), que confirma salud Docker `healthy`, modo vectorial y el JAR nuevo.

## Cómo se probaron los tres métodos

Las consultas se realizaron en instancias diagnósticas temporales del mismo JAR activado, la misma imagen y la misma configuración de la API habitual. Solo se seleccionó el modo correspondiente y se añadió el registrador de instrucciones y respuestas del puerto del modelo, que devuelve el mismo objeto sin modificar su contenido.

Esto permitió conservar la respuesta original de Gemini y la salida pública, sin dejar la API habitual configurada en BM25 o híbrida. Las instancias usaron el puerto local 8081 y se retiraron al terminar. La API habitual quedó en 8080 con recuperación vectorial. No se recorrió la interfaz del navegador en esta prueba.

## Incidencia de preparación y conteo completo

En los primeros intentos de BM25 e híbrida se omitió `POST /inicializar`. El índice persistente ya existía, pero cada instancia de `ClienteQdrant` necesita preparar su estado local antes de buscar por BM25. Esas dos peticiones devolvieron HTTP 503 con el mensaje:

> El índice BM25 no está preparado. Ejecute POST /inicializar

Se habían realizado sus clasificaciones con Gemini, pero no se recuperaron fragmentos ni se ejecutó generación. Se corrigió el ejecutor para inicializar cada instancia y comprobar la conservación del corpus antes de consultar. Luego se completaron únicamente BM25 e híbrida, con una nueva petición por método; vectorial no se repitió.

El conteo total fue **cinco peticiones públicas**: tres completas y dos detenidas por preparación. Hubo **ocho llamadas al modelo: cinco clasificaciones y tres generaciones**. Cada generación se ejecutó una sola vez. Los dos HTTP 503 iniciales corresponden a la preparación local de la prueba, no a una medición de calidad de recuperación o generación.

Los primeros tres intentos se conservan en las carpetas `vectorial/`, `bm25/` e `hibrida/`. Los dos casos completados están en `completado-bm25-hibrida/`. Véanse la [incidencia](incidencia-preparacion.json) y la [revisión de los registros](revision-local.json).

## Respuestas originales y resultados finales

| Método | Salida original del generador | Respuesta pública | Contexto y registro |
| --- | --- | --- | --- |
| Vectorial | [Texto](vectorial/capturas/02-respuesta.txt) | [JSON](vectorial/natacion-respuesta-api.json) | [Fragmentos](vectorial/natacion-contexto.json), [resultado](vectorial/resultado.json) |
| BM25 | [Texto](completado-bm25-hibrida/bm25/capturas/02-respuesta.txt) | [JSON](completado-bm25-hibrida/bm25/natacion-respuesta-api.json) | [Fragmentos](completado-bm25-hibrida/bm25/natacion-contexto.json), [resultado](completado-bm25-hibrida/bm25/resultado.json) |
| Híbrida | [Texto](completado-bm25-hibrida/hibrida/capturas/02-respuesta.txt) | [JSON](completado-bm25-hibrida/hibrida/natacion-respuesta-api.json) | [Fragmentos](completado-bm25-hibrida/hibrida/natacion-contexto.json), [resultado](completado-bm25-hibrida/hibrida/resultado.json) |

Se verificaron las 54 apariciones de fragmentos en los tres contextos contra el corpus conservado, la igualdad del mensaje del generador y de la API, las citas vacías y la conservación de los parámetros. Los controles finales también comprobaron que el corpus, los perfiles y el esquema no cambiaron, que la API habitual usa el JAR nuevo y que las cinco instancias temporales creadas entre ambas etapas fueron retiradas. Los registros se comprobaron para evitar guardar secretos.

## Nota breve para la defensa

«Encontré que el modelo reconocía la falta de información, pero la aplicación reemplazaba ese mensaje por pasajes con citas. Corregí ese tratamiento y repetí el caso con las tres búsquedas. En las tres, la aplicación conservó el mensaje y dejó las citas vacías».

Esta es una comprobación de un caso conocido después de una corrección. No constituye una evaluación general de abstención, veracidad o calidad del RAG. La implementación y las pruebas locales están vinculadas en [HU-RAG-02](../../especificaciones/HU-RAG-02-RESPUESTA-SIN-INFORMACION.md).
