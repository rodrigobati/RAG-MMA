# Diagnóstico de recuperación — 10 de noviembre de 2026

## Pregunta y alcance

«¿Qué diferencias hay entre el juego de suelo de Topuria y el de Pavlovich?»

Se consultaron directamente Qdrant y el servicio vectorial. Se reprodujo la fusión RRF conforme a `ServicioRecuperacionDocumental`. No se ejecutaron el clasificador, la generación con Gemini ni el backend completo. No se modificaron código de aplicación, configuración persistente ni documentos del índice.

Para ejecutar la comprobación se inició el servicio vectorial con la imagen existente y `HF_HUB_OFFLINE=1`. Qdrant ya estaba iniciado por la comprobación del índice. Ambos servicios quedaron en ejecución.

## Configuración

- Qdrant 1.20.0, colección `docs_chunks`, 55 puntos de cinco perfiles.
- Modelo vectorial: `sentence-transformers/all-MiniLM-L6-v2`, 384 dimensiones.
- Consulta global sin filtro documental, `k=6`, umbral vectorial 0,2.
- BM25: `k=1.2`, `b=0.75`.
- Híbrida: 30 candidatos vectoriales y 30 léxicos; RRF con constante 60 y desempate por ID de punto.
- Las consultas con límite 55 se usaron únicamente para inspeccionar posiciones posteriores al corte. La fusión conserva los límites de 30 de la configuración original.

## Resultados ejecutados

Las tres modalidades seleccionaron exactamente los mismos seis puntos, en el mismo orden, que las citas de la prueba del 6 de noviembre. La comparación está en [comparacion-prueba-anterior.json](comparacion-prueba-anterior.json).

Posiciones de los pasajes de Pavlovich sobre grappling, todos en la página 2:

| Fragmento | Contenido pertinente | Vectorial | Coseno | BM25 | Híbrida |
| --- | --- | ---: | ---: | ---: | ---: |
| 1 | Uso escaso de grappling ofensivo; preferencia por pelear de pie. | 37 | 0,324447 | 14 | 24 |
| 3 | Limitaciones ante grappling, clinch persistente y defensa prolongada de derribos. | 36 | 0,328807 | 22 | 29 |
| 4 | Intención de regresar a pie y vulnerabilidad ante grapplers. | 18 | 0,395833 | 20 | 17 |

Ninguno entra en los seis seleccionados. Los tres superan el umbral vectorial de 0,2.

En la híbrida, los fragmentos 1 y 3 quedan fuera de los 30 candidatos vectoriales y aportan únicamente desde BM25. El fragmento 4 aparece en ambas ramas, pero su puntuación fusionada lo deja en la posición 17.

La búsqueda vectorial tampoco selecciona evidencia de Topuria: su primer fragmento aparece en la posición 10. En BM25, los tres primeros resultados pertenecen a Khabib, Khabib y Volkanovski. En la híbrida, tres de los seis seleccionados pertenecen a Khabib, dos a Pavlovich y uno a Topuria.

Los puntos, payloads y vectores leídos antes y después de las consultas son idénticos. Se conservaron ambas lecturas para comprobarlo.

## Interpretación y límites

Para esta pregunta, la selección por puntuación global no reúne la evidencia pertinente de ambos luchadores. La información está disponible, pero queda por debajo del corte. La fusión RRF también la deja fuera. Bajar el umbral vectorial manteniendo `k=6` no incorporaría estos pasajes, porque ya superan el umbral y tienen más de seis resultados por delante.

El código consulta la pregunta completa sobre la colección global y corta por puntuación. Este recorrido no divide la comparación por luchador y tema ni exige evidencia pertinente de cada uno. Es un punto concreto para diseñar y evaluar una alternativa; esta comprobación no demuestra que una estrategia distinta vaya a mejorar todos los casos.

No se investigaron mediante ablaciones las contribuciones exactas de palabras, representación vectorial o segmentación a cada puntuación. Tampoco se volvió a evaluar la generación ni se comprobó la causa del rechazo de la síntesis anterior.

## Artefactos

- [Script de reproducción](verificar.ps1).
- [Configuración, revisión Git y hashes de los PDF](configuracion.json). El árbol de trabajo contiene cambios previos: la revisión Git no representa por sí sola todo el estado local.
- [Resumen completo](resumen.json).
- [Posiciones y puntuaciones de los pasajes pertinentes](fragmentos-relevantes.json).
- [Ranking vectorial](ranking-vectorial.json), [ranking BM25](ranking-lexica.json) y [fusión RRF](hibrida-rrf.json).
- Solicitudes y respuestas originales para límites 6, 30 y 55, y vector de consulta, en esta carpeta.
- [Índice antes](indice-antes.json) e [índice después](indice-despues.json).
