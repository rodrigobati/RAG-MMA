# Pruebas BM25 e híbrida con k=18: ejecutadas

Actualizado el 17 de noviembre de 2026.

**Estado: las cuatro consultas fueron ejecutadas el 17 de noviembre de 2026**, después de que el usuario indicó continuar. El archivo conserva su nombre para mantener el enlace de continuación.

**Resultado:** BM25 e híbrida describieron a los cinco luchadores en estilos. Ambas se abstuvieron en suelo y la aplicación devolvió pasajes. [Informe, capturas y análisis](bm25-hibrida-k18-20261117/RESULTADOS.md).

## Estado actual

La API y la interfaz admiten `k` entre 1 y 18; el valor predeterminado sigue siendo 6. Las cuatro solicitudes enviaron **`k=18` explícitamente**.

La modalidad vectorial se probó con k=18 el 16 de noviembre. BM25 e híbrida se probaron con k=18 el 17 de noviembre; no se repitieron vectorial ni k=6 en esa tanda. Se conservaron sus antecedentes para la comparación.

## Cuatro consultas registradas

Conservar las preguntas originales:

1. «¿Que estilos tiene cada luchador?»
2. «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?»

| Modalidad configurada | Pregunta | k | Estado |
| --- | --- | --- | --- |
| `LEXICA` — BM25 | Estilos de cada luchador | 18 | Ejecutada: 5/5 descritos |
| `LEXICA` — BM25 | Comparación de suelo | 18 | Ejecutada: abstención y pasajes; sin comparación |
| `HIBRIDA` — vectorial + BM25, con RRF | Estilos de cada luchador | 18 | Ejecutada: 5/5 descritos |
| `HIBRIDA` — vectorial + BM25, con RRF | Comparación de suelo | 18 | Ejecutada: abstención y pasajes; sin comparación |

## Condiciones conservadas para comparar

- Usar Gemini como modelo de lenguaje: referencia `gemini-3.5-flash-lite`.
- Conservar los embeddings actuales: Python con `sentence-transformers/all-MiniLM-L6-v2`, 384 dimensiones.
- Usar el mismo corpus: cinco perfiles, 55 fragmentos en `docs_chunks`. Comprobar su integridad antes y después, sin reingesta.
- Conservar el prompt, el validador y el resto del recorrido. Cambiar únicamente la modalidad respecto de la referencia vectorial con k=18.
- Mantener registrados los parámetros: BM25 `k=1.2`, `b=0.75`; híbrida con 30 candidatos por rama y constante RRF 60. El `k=18` de la solicitud es el corte final, distinto del parámetro de saturación de BM25.
- Comprobar disponibilidad de los servicios y preparación del índice BM25 al retomar; no asumir que siguen iniciados.

La configuración y la huella del corpus de referencia están en [configuracion.json](repeticion-suelo-20261116/configuracion.json).

## Criterios de registro y análisis

Los siguientes criterios se aplicaron a la tanda del 17 de noviembre. Las salidas originales de Gemini, contextos, respuestas públicas, trazas y recuentos quedaron en la [carpeta de resultados](bm25-hibrida-k18-20261117/RESULTADOS.md).

Conservar por consulta: solicitud, configuración efectiva, prompt, salida original de Gemini **antes del validador**, respuesta pública, citas, traza, duración y errores o reintentos.

Para **estilos**:

- Contar los perfiles representados en los pasajes y detallar cuántos fragmentos aporta cada uno.
- Leer la respuesta final y contar cuántos de los cinco luchadores quedaron efectivamente descritos, indicando cuáles faltan.
- Distinguir una respuesta redactada de la devolución alternativa de extractos. Cinco perfiles entre las fuentes no equivalen a cinco respuestas correctas.

Para **suelo**:

- Comprobar que exista evidencia pertinente al juego de suelo de Topuria y de Pavlovich; no basta con que aparezcan sus nombres o perfiles.
- Contar pasajes de cada luchador solicitado y de los otros perfiles.
- Evaluar si la respuesta compara a ambos usando esa evidencia, se abstiene o termina mostrando extractos.

Comparar los resultados con los antecedentes k=6 y vectorial k=18. Guardar el análisis en Markdown y conservar las respuestas originales.

## Referencia vectorial del 16 de noviembre

- **Estilos, vectorial k=18:** se devolvieron 18 pasajes de cinco perfiles: Tsarukyan 6, Khabib 5, Volkanovski 4, Topuria 2 y Pavlovich 1. No hubo una síntesis aceptada con los estilos de cada luchador.
- **Suelo, vectorial k=18:** entraron cinco pasajes de Topuria, seis de Pavlovich y siete de otros perfiles. Había evidencia pertinente de ambos, pero no se entregó la comparación.
- En la repetición instrumentada de suelo, Gemini respondió «No hay información suficiente en los documentos proporcionados». El validador rechazó esa abstención por no tener citas, aunque el prompt la permite, y Java la sustituyó por pasajes. Esa causa no está comprobada para estilos, cuya generación original no se capturó.
- No se corrigió el validador. Separar este defecto de los resultados de recuperación al analizar las modalidades pendientes.

El detalle, las respuestas y los recuentos están en [RESULTADOS.md](repeticion-suelo-20261116/RESULTADOS.md) y [analisis-conjunto.json](repeticion-suelo-20261116/analisis-conjunto.json).

Los auxiliares de la repetición anterior están configurados para suelo y modalidad vectorial. Para futuras repeticiones, preparar una carpeta nueva y adaptar sus parámetros; no ejecutar esos auxiliares sin revisar su configuración ni sobrescribir las capturas anteriores. La tanda BM25 e híbrida quedó en `bm25-hibrida-k18-20261117/`.

## Qué permanece pendiente en el sistema

- La comparación de suelo sigue sin una respuesta redactada en las corridas disponibles con k=18. Falta determinar por qué Gemini se abstiene pese a recibir evidencia parcial pertinente.
- Sigue sin corregirse la contradicción entre la abstención permitida por el prompt y el rechazo del validador por falta de citas. Las pruebas no modificaron ese código.
- Las cuatro consultas BM25 e híbridas de este archivo **ya no están pendientes**. Los nuevos resultados no autorizan cambios adicionales de modelo, ingesta, recuperación, prompt o validador.
