# Comparación del juego de suelo: 26 de noviembre de 2026

Se ejecutaron las tres consultas acordadas, una por método, con la misma pregunta y un límite de 18 fragmentos. Las tres terminaron con HTTP 200. Vectorial y BM25 devolvieron una comparación con citas; híbrida devolvió el mensaje de información insuficiente.

## Pregunta y resultados observados

> ¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?

| Método | HTTP | Tiempo de la petición | Fragmentos de contexto | Citas públicas | Salida pública |
| --- | --- | ---: | ---: | ---: | --- |
| Vectorial | 200 | 5,891 s | 18 | 4 | Comparación en tres líneas |
| BM25 | 200 | 9,985 s | 18 | 3 | Comparación en dos líneas |
| Híbrida | 200 | 2,031 s | 18 | 0 | Información insuficiente |

Son tiempos de una petición completa por método, incluyendo clasificación, recuperación y generación. No son promedios ni una comparación de velocidad. La respuesta híbrida no realizó la misma tarea de redacción que las otras dos.

## Respuestas públicas exactas

Se copia el campo `respuesta` sin reformularlo. Los identificadores `C` corresponden al contexto de cada consulta; no son intercambiables entre métodos.

### Vectorial

```text
- Topuria cuenta con un grappling ofensivo altamente especializado y una transición de pie a suelo fluida y agresiva. [C10][C17]
- Topuria conecta golpes duros que obligan al rival a defenderse alto para desde allí tomar ángulos y realizar derribos con control inmediato. [C10][C16]
- Pavlovich no utiliza el grappling de forma ofensiva y su intención técnica es siempre regresar a pie para mantener la pelea en su área de striking. [C18]
```

[Texto público original](vectorial/respuesta-publica.txt), [JSON público](vectorial/suelo-respuesta-api.json) y [salida original de Gemini antes del formato de la aplicación](vectorial/capturas/02-respuesta.txt).

### BM25

```text
- Ilia Topuria cuenta con un grappling ofensivo altamente especializado que incluye transiciones fluidas y agresivas de pie a suelo para buscar control o finalización. [C4][C11]
- Sergei Pavlovich rara vez utiliza grappling ofensivo y prioriza mantener las peleas en distancia para decidir mediante su striking. [C15]
```

[Texto público original](bm25/respuesta-publica.txt), [JSON público](bm25/suelo-respuesta-api.json) y [salida original de Gemini antes del formato de la aplicación](bm25/capturas/02-respuesta.txt).

### Híbrida

```text
No hay información suficiente en los documentos proporcionados.
```

[Texto público original](hibrida/respuesta-publica.txt), [JSON público](hibrida/suelo-respuesta-api.json) y [salida original de Gemini](hibrida/capturas/02-respuesta.txt).

## Revisión del respaldo de las citas

Esta es una revisión textual del asistente contra los pasajes efectivamente citados. No se usó un modelo juez adicional. La revisión humana queda pendiente; no se presenta como una métrica general de veracidad ni como verificación deportiva externa.

| Respuesta y línea | Citas asignadas | Respaldo observado en esos fragmentos |
| --- | --- | --- |
| Vectorial, línea 1 | C10 y C17 | C17 describe grappling ofensivo especializado; C10 describe una transición de pie a suelo fluida y agresiva. |
| Vectorial, línea 2 | C10 y C16 | C10 describe golpes que fuerzan defensa alta; C16 contiene la continuación sobre ángulos para derribos con control inmediato. La respuesta cita ambos fragmentos. |
| Vectorial, línea 3 | C18 | El pasaje describe ausencia de grappling ofensivo e intención de regresar de pie para mantener el striking. |
| BM25, línea 1 | C4 y C11 | C4 describe la transición fluida y agresiva; C11 describe grappling ofensivo especializado y transiciones hacia control o finalización. |
| BM25, línea 2 | C15 | El pasaje dice que Pavlovich rara vez utiliza grappling ofensivo y prioriza la distancia donde su striking puede decidir. |

Las cinco líneas cuentan con respaldo textual en sus citas asignadas según esta revisión. En particular, el detalle de los derribos de la respuesta vectorial está acompañado por C16, que contiene la continuación del fragmento C10 cortado en «ángulos p».

La revisión evalúa fidelidad al corpus: «no utiliza» y «rara vez utiliza» son las expresiones de los respectivos pasajes citados de Pavlovich. No se convierten aquí en una afirmación verificada sobre toda su carrera real.

Los controles con el validador original aceptaron las tres líneas vectoriales y las dos de BM25. Su salida coincidió con la API pública. Esa validación comprueba referencias y formato; el contraste textual de esta tabla es una comprobación distinta.

Evidencia detallada: [revisión por línea y procedencia](revision-local.json), [validación vectorial](vectorial/validacion-formato.json) y [validación BM25](bm25/validacion-formato.json).

## Qué ocurrió en híbrida

El modelo devolvió el mensaje literal de información insuficiente, y la aplicación lo conservó con citas vacías y recuperación `HIBRIDA`, `degradada: false`. Así se comporta la corrección de HU-RAG-02.

El contexto híbrido contenía, entre otros, estos pasajes:

| Referencia | Procedencia | Contenido pertinente |
| --- | --- | --- |
| C12 | Topuria, página 1, fragmento 1 | Grappling ofensivo altamente especializado y transiciones hacia control o finalización. |
| C5 | Topuria, página 2, fragmento 3 | Transición de pie a suelo fluida y agresiva. |
| C17 | Pavlovich, página 2, fragmento 4 | Intención de regresar de pie y mantener el combate donde domina su striking. |

**Observación del asistente:** esos pasajes permiten el contraste básico previsto entre el uso ofensivo del grappling de Topuria y la preferencia de Pavlovich por combatir de pie. La respuesta híbrida no aprovechó esa información para ofrecer la comparación. No se determinó la causa de la abstención; esta ejecución no permite atribuirla por sí sola al recuperador, al orden del contexto o a una configuración concreta del modelo.

La corrección del mensaje de información insuficiente conserva lo que declara el modelo. No garantiza que esa declaración sea adecuada para toda pregunta. Aquí debe separarse el tratamiento del mensaje de la capacidad de redactar una comparación con los pasajes disponibles.

[Contexto híbrido completo](hibrida/suelo-contexto.json) y [registro de ejecución](hibrida/resultado.json).

## Contextos recuperados y condiciones conservadas

| Método | Fragmentos de Topuria | De Pavlovich | De otros perfiles | Total |
| --- | ---: | ---: | ---: | ---: |
| Vectorial | 5 | 6 | 7 | 18 |
| BM25 | 2 | 7 | 9 | 18 |
| Híbrida | 3 | 7 | 8 | 18 |

Estos conteos describen procedencia, no relevancia temática. Tener más fragmentos de un luchador no significa responder mejor sobre su juego de suelo.

Se conservó la API con HU-RAG-02, JAR `c483241561cbc1bc9439887504c8c0d66a0aa6524ee1bd7d787eb0ea2b92ac53`, proveedor `gemini-3.5-flash-lite`, las mismas instrucciones y parámetros comunes y el mismo corpus de cinco perfiles con 55 fragmentos. Huella del corpus con sus vectores: `e35a80a33cd350d65fccf1713407ea7eb4ebfbdb574db412be1521ccaea32316`. La configuración registra el estado Git y los hashes de las fuentes, junto con los límites de candidatos y la constante RRF.

Las tres consultas recorrieron la vía `SEMANTICA`, sin filtro relacional por luchador. Dentro de ese recorrido documental se seleccionó cada recuperador. La plantilla de generación fue idéntica; cambió el contexto que cada método proporcionó.

Se usó una instancia diagnóstica temporal por método, con el mismo JAR, imagen y entorno de la API habitual, agregando el registrador de entrada y salida del modelo. Cada instancia se inicializó antes de consultar. La API habitual conservó el modo vectorial. Docker Desktop estaba apagado y se inició para realizar las pruebas. No hubo ingesta, cambios de datos, ajustes de prompts ni modificaciones del sistema durante esta corrida.

Evidencia: [configuración](configuracion.json), [criterios definidos antes de consultar](criterios.json), [autorización](autorizacion.json) y [resultados completos](resultados.json).

## Verificaciones y límites

Se registraron **tres peticiones públicas y seis llamadas a Gemini: tres clasificaciones y tres generaciones**, todas con respuesta. No hubo errores HTTP ni reintentos. Se conservaron instrucciones, respuestas originales, citas, tiempos y trazas.

Se comprobaron las 54 apariciones de fragmentos en los contextos y las siete citas públicas contra el corpus y su procedencia. El corpus, los perfiles relacionales, el esquema de payloads, el JAR, las fuentes revisadas y la configuración habitual conservaron sus valores. Las tres instancias temporales se retiraron y la API habitual quedó saludable. Los registros se revisaron para evitar guardar secretos: [comprobaciones](comprobaciones.json).

Es una pregunta ya utilizada en diagnósticos, con una ejecución por método. No se calcularon precisión, recall ni una tasa general de respuestas correctas. No se midieron estabilidad, costo monetario ni calidad en otras preguntas, y no se probó el frontend en el navegador. Las pruebas Java no se repitieron porque el código del sistema no se modificó en esta tarea.

La [corrida anterior](../comparativa-recuperacion-20261125/RESULTADOS.md) conservaba errores de Gemini en suelo/vectorial y suelo/BM25. Esta nueva corrida aporta sus respuestas completas. No se atribuye esa diferencia a una mejora demostrada del modelo ni a HU-RAG-02: la corrección se limita al tratamiento de la abstención.

## Nota para usar en la defensa

«Probé la misma pregunta con tres métodos. Vectorial y BM25 ofrecieron comparaciones con citas cuyo respaldo pude revisar en los fragmentos. Híbrida devolvió información insuficiente, aunque había pasajes para un contraste básico. El caso muestra por qué hay que revisar por separado lo que se recupera y lo que responde el modelo».

Esta corrida deja dos ejemplos de comparación y un caso pendiente de analizar en la generación. No permite elegir un método ganador para el sistema completo.
