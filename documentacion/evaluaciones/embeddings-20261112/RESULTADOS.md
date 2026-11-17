# Comparación de embeddings — 12 de noviembre de 2026

Se ejecutó la comparación solicitada entre el modelo actual y el candidato
multilingüe. **El candidato no corrige la comparación de suelo con `k=6`.**
Para estilos aparecen pasajes de un perfil adicional, pero sigue faltando uno.
Estos resultados no justifican reemplazar todavía el modelo del sistema.

## Alcance

- Fuente: copia de los 55 puntos de cinco perfiles conservada en el diagnóstico
  del 10 de noviembre. Se comprobaron los hashes de los cinco PDF contra ese
  diagnóstico.
- Se utilizaron los mismos textos, páginas, posiciones e identificadores,
  sin volver a segmentar los documentos.
- Se recalcularon embeddings tanto de los fragmentos como de las preguntas para
  cada modelo, con normalización, lotes de 8 y CPU.
- Recuperación vectorial por coseno exacto en memoria, sin filtro, `k=6` y umbral
  de 0,2. Se conservó también el ranking completo para distinguir umbral y corte.
- No se consultó ni modificó Qdrant o PostgreSQL. No se ejecutaron el
  clasificador, la generación, el validador de citas ni BM25/RRF.
- La imagen vectorial local se utilizó en un contenedor temporal, eliminado al
  terminar. Los pesos del candidato quedaron en una caché separada bajo
  `backend/Java/target/cache-comparacion-embeddings/`.

Las solicitudes originales, sin corregir su redacción, fueron:

1. «¿Que estilos tiene cada luchador?»
2. «¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?»

## Modelos y configuración ejecutada

| Modelo | Revisión | Dimensión | Límite de entrada observado |
| --- | --- | ---: | ---: |
| `sentence-transformers/all-MiniLM-L6-v2` | `1110a243fdf4706b3f48f1d95db1a4f5529b4d41` | 384 | 256 tokens |
| `sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2` | `e8f8c211226b894fcb81acc59f3b34ba3efd5f42` | 384 | 128 tokens |

Se conservaron los límites predeterminados de cada modelo. La comparación evalúa
esas configuraciones concretas; no permite atribuir sus diferencias únicamente
al idioma.

Bibliotecas: Python 3.11.18, Sentence Transformers 3.3.1, Transformers 4.48.1,
PyTorch 2.5.1+cpu y NumPy 2.4.6; cuatro hilos de PyTorch. El identificador completo
de la imagen está en [configuracion.json](configuracion.json).

Referencias de los modelos: [ficha del actual](https://huggingface.co/sentence-transformers/all-MiniLM-L6-v2),
[ficha del candidato](https://huggingface.co/sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2)
y [documentación de modelos multilingües](https://sbert.net/docs/sentence_transformer/pretrained_models.html#multilingual-models).
Las fichas justifican considerar el candidato, no anticipan el resultado en MMA.

## Resultados de recuperación

### Pregunta sobre estilos

| Modelo | Perfiles presentes entre los seis fragmentos | Perfil/es ausente/s |
| --- | --- | --- |
| Actual | Khabib, Volkanovski y Tsarukyan: 3 de 5 | Topuria y Pavlovich |
| Multilingüe | Topuria, Pavlovich, Volkanovski y Tsarukyan: 4 de 5 | Khabib |

La lectura de los pasajes seleccionados encontró descripciones de estilo:
con el actual, Khabib `p1:f2`, Volkanovski `p1:f2` y Tsarukyan `p2:f4`;
con el candidato, Topuria `p1:f2`, Pavlovich `p1:f2`, Volkanovski `p1:f3`
y Tsarukyan `p1:f3`/`p3:f1`.

Los conteos indican perfiles representados en el contexto recuperado. **No son
cantidades de perfiles descritos correctamente por una respuesta generada: no se
ejecutó generación.** Con el candidato, tres de los seis fragmentos siguen siendo
de Tsarukyan y falta Khabib.

### Comparación de suelo

Se siguieron los tres pasajes pertinentes de Pavlovich identificados en el
diagnóstico anterior, antes de esta comparación. No constituyen un etiquetado
exhaustivo de todos los pasajes relevantes del corpus.

| Pavlovich, página 2 | Posición con el actual | Posición con el multilingüe |
| --- | ---: | ---: |
| Fragmento 1: uso escaso de grappling ofensivo | 37 | 12 |
| Fragmento 3: dificultades ante grappling, clinch y derribos | 36 | 44 |
| Fragmento 4: intención de regresar a pie | 18 | 26 |

Ninguno entra entre los seis primeros con ninguno de los dos modelos. Todos
superan el umbral de 0,2 en sus respectivos rankings. El resultado no se explica
por un rechazo de esos pasajes debido al umbral.

Con el actual, el contexto tiene cuatro fragmentos de Pavlovich, uno de Khabib y
uno de Tsarukyan, sin Topuria. El candidato selecciona tres de Topuria y tres de
Pavlovich **sin haber impuesto un reparto por luchador**. Esta presencia de ambos
documentos no resuelve la pertinencia temática: los tres pasajes seleccionados
de Pavlovich (`p1:f1`, `p1:f2`, `p1:f3`) describen principalmente striking,
trayectoria y estilo de pie. Topuria `p2:f3` sí incluye su transición de pie a
suelo. El contexto sigue sin reunir la evidencia identificada de Pavlovich para
comparar ese aspecto.

### Truncamiento

| Modelo | Fragmentos que exceden su límite | Preguntas que exceden su límite |
| --- | ---: | ---: |
| Actual | 0 de 55 | 0 de 2 |
| Multilingüe | 33 de 55 | 0 de 2 |

Se contaron tokens con el tokenizador de cada modelo, incluidos los especiales.
Se mantuvieron los textos originales completos en los artefactos; el
truncamiento ocurre al vectorizarlos. El máximo observado fue de 205 tokens con
el tokenizador actual y 148 con el multilingüe.

El aviso de longitud del registro de la primera ejecución se produjo al contar
tokens **sin** truncamiento. La vectorización posterior aplicó el truncamiento
habitual de Sentence Transformers y terminó correctamente.

## Comprobaciones ejecutadas

- Los 55 identificadores son únicos.
- Los cinco PDF coinciden con los hashes del diagnóstico previo.
- Los vectores producidos tienen 384 componentes, valores finitos y norma 1
  dentro de una tolerancia de `1e-5`.
- Al recalcular la base actual se reprodujeron los seis puntos y su orden de
  la consulta de suelo del diagnóstico anterior.
- La diferencia máxima absoluta entre los vectores actuales recalculados y los
  guardados fue `1.5087425708770752e-07`, menor que la tolerancia de `1e-4`.
- La entrada de la comparación y el archivo del índice de origen permanecieron
  iguales. Los archivos de código/configuración usados como referencia
  conservaron sus hashes.
- Se comprobó la sintaxis del script y su ejecución terminó con código 0.
- Después de normalizar la entrada a LF y exportar los vectores en JSON para
  los controles del repositorio, se volvió a ejecutar el script final. Los
  rankings y el truncamiento de ambos modelos se repitieron. La primera corrida
  se conserva en un ZIP independiente.

No se ejecutaron Maven, comprobaciones del frontend ni llamadas a proveedores de
lenguaje: no hubo cambios de aplicación ni evaluación de generación.

## Conclusión y siguiente decisión

Con estos fragmentos y estas dos preguntas, **cambiar únicamente al candidato
multilingüe propuesto no alcanza para corregir la recuperación**. La consulta de
estilos pasa de representar tres a cuatro perfiles; la de suelo sigue sin
recuperar los pasajes pertinentes identificados de Pavlovich dentro de `k=6`.
El límite de 128 tokens introduce además truncamiento en 33 fragmentos.

Se conserva el modelo y la configuración del sistema. Antes de adoptar otro
modelo conviene resolver su compatibilidad con la longitud de los fragmentos.
Esta corrida no demuestra superioridad general de ninguno de los dos modelos,
ni descarta otros modelos multilingües. No se ajustaron parámetros sobre estos
resultados ni se implementó HU-RAG-01.

## Artefactos y reproducción

- [comparar.py](comparar.py): ejecutor aislado.
- [entrada.json](entrada.json): puntos y vectores originales, preguntas, hashes
  de PDF, código y origen, revisión Git y estado local.
- [configuracion.json](configuracion.json): revisiones de modelos, bibliotecas,
  criterio de lectura, parámetros y hashes de entrada/ejecutor.
- [actual.json](actual.json) y [multilingue.json](multilingue.json): rankings
  completos, seleccionados, longitudes, truncamiento y tiempos de esta corrida.
- [vectores-actual.json](vectores-actual.json) y
  [vectores-multilingue.json](vectores-multilingue.json): matriz de vectores,
  con los 55 puntos ordenados por ID y luego las dos preguntas en orden de entrada.
- [ejecucion.log](ejecucion.log): salida de la ejecución.
- [comprobaciones.json](comprobaciones.json): cierre de las comprobaciones.
- [corrida-inicial.zip](corrida-inicial.zip): primera ejecución con sus entradas,
  ejecutor, configuración, resultados, vectores y log originales.

El ZIP y el log son anexos locales ignorados por Git. Los JSON y el ejecutor
conservan la entrada y el resultado de la ejecución final.

Para repetir, copiar `comparar.py` y `entrada.json` a una carpeta de salida nueva,
montarla como `/salida` y montar una caché separada como `/cache` en la imagen
registrada. El comando dentro del contenedor es:

```text
python -u /salida/comparar.py --salida /salida --cache /cache
```

El modelo actual debe estar disponible en la caché de la imagen; el candidato
requiere sus pesos guardados o acceso a Hugging Face. No se necesitan servicios
Qdrant, PostgreSQL, Java o de generación.
