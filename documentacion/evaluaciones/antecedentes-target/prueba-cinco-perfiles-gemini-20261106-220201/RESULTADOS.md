# Réplica de las pruebas con Gemini y cinco perfiles

La corrida del 6 de noviembre de 2026 usó `gemini-3.5-flash-lite`, `k=6` y una copia temporal de los cinco perfiles y los 55 fragmentos de la colección activa. Se copiaron los puntos con sus vectores y su payload, y se restauraron los perfiles de PostgreSQL en la base temporal. Se usaron las mismas solicitudes y los mismos parámetros de recuperación de la corrida con Ollama. La réplica se ejecutó con el JAR que incorpora Gemini y la corrida anterior usó la imagen registrada en su informe.

[Configuración](configuracion.json) · [Resultados con Ollama](../prueba-cinco-perfiles-20261105-171826/RESULTADOS.md)

## Preguntas

1. «¿Que estilos tiene cada luchador?» [Solicitud](estilos-solicitud.json)
2. «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?» [Solicitud](suelo-solicitud.json)

## Resultados

Se evaluó si la primera respuesta describía a cada uno de los cinco luchadores con citas de su perfil y si la segunda comparaba el juego de suelo de los dos luchadores con pasajes pertinentes. Las dos preguntas siguieron la ruta semántica en los tres modos. La API informó el modo solicitado y `degradada=false` en cada respuesta HTTP 200.

| Modo | Estilos | Juego de suelo |
| --- | --- | --- |
| Vectorial | Describió a Khabib, Volkanovski y Tsarukyan. **3 de 5**, con 5 citas. [Respuesta](estilos-VECTORIAL-intento1.json) | Devolvió seis pasajes de respaldo. Cuatro eran del perfil de Pavlovich y ninguno del perfil de Topuria. [Respuesta](suelo-VECTORIAL-intento1.json) |
| BM25 | Describió a Volkanovski, Pavlovich, Khabib y Tsarukyan con citas de sus respectivos perfiles. **4 de 5**, con 6 citas. Faltó Topuria. [Respuesta](estilos-LEXICA-intento2.json) | Devolvió seis pasajes de respaldo. Había uno de cada luchador consultado. El de Topuria incluía su transición de pie a suelo y el de Pavlovich trataba sobre su striking. [Respuesta](suelo-LEXICA-intento1.json) |
| Híbrido | Describió a Volkanovski, Tsarukyan y Khabib. **3 de 5**, con 6 citas. [Respuesta](estilos-HIBRIDA-intento1.json) | Devolvió seis pasajes de respaldo. Había uno de Topuria y dos de Pavlovich. Los de Pavlovich se centraban en el striking. [Respuesta](suelo-HIBRIDA-intento1.json) |

BM25 pasó de describir 2 de 5 perfiles en la corrida con Ollama a 4 de 5 en la corrida con Gemini. Vectorial e híbrido describieron 3 de 5 en ambas corridas. Para la pregunta de suelo, las trazas muestran que el validador rechazó las tres síntesis de Gemini y el sistema devolvió los pasajes recuperados.

Los seis casos terminaron con HTTP 200. La primera solicitud de estilos en BM25 recibió un HTTP 503 de Gemini. El reintento devolvió la respuesta de la tabla. [Primer intento](estilos-LEXICA-intento1.json) · [Estados, tiempos e intentos](ejecuciones.json)

Los resultados corresponden a dos preguntas sobre esta colección. Las trazas están disponibles para [vectorial](VECTORIAL-traza.txt), [BM25](LEXICA-traza.txt) e [híbrido](HIBRIDA-traza.txt).
