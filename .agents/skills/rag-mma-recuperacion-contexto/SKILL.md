---
name: rag-mma-recuperacion-contexto
description: Modificar recuperación documental, filtros vectoriales y construcción del contexto de RAG-MMA. Usar al cambiar k, umbral, selección de candidatos, presupuestos de contexto o experimentar con nuevas técnicas de recuperación.
---

# Recuperación y contexto documental

Leer [AGENTS.md](../../../AGENTS.md) y los apartados pertinentes de [bibliografía aplicada](../../../documentacion/BIBLIOGRAFIA_APLICADA.md). Seguir `ServicioConsultaDocumental`, `AlmacenDocumental`, `ClienteQdrant`, `FragmentoRecuperado`, el modelo vectorial y la configuración efectiva.

## Base actual

La pregunta se vectoriza y Qdrant recibe vector, `limit`, payload y umbral. La colección inicial usa 384 dimensiones, distancia `Cosine` y umbral 0.2; comprobar valores y versión del servicio antes de cambiar un contrato del adaptador. Estos valores son configuraciones iniciales, no parámetros óptimos demostrados.

En consultas combinadas, los IDs seleccionados por PostgreSQL forman un filtro sobre `doc_id`. Un filtro sin coincidencias debe resolverse en el orquestador antes de invocar Qdrant; una lista vacía en el adaptador representa búsqueda sin restricción. Preservar el subconjunto autorizado por la pregunta al seleccionar o reordenar candidatos.

La búsqueda actual es vectorial. Combinar selección relacional y recuperación documental no implementa fusión BM25/vectorial, reordenamiento por otro modelo ni ciclos de recuperación iterativos.

## Seleccionar y construir contexto

`ServicioConsultaDocumental` recorre los resultados, omite pasajes vacíos, asigna identificadores `[C1]`, `[C2]` y reúne texto y procedencia para el prompt. Mantener la correspondencia exacta entre fragmentos incluidos, identificadores y objetos `Cita`. Si se cambia orden, deduplicación o recorte, reconstruir esa asociación coherentemente.

El máximo público de `k` es 15 y su valor predeterminado es 6. Qdrant recibe ese corte y el servicio usa como máximo `k` pasajes útiles; omitir resultados vacíos puede dejar menos. Distinguir cantidad solicitada, recuperada y utilizada. Una evaluación con un corte mayor requiere un recorrido o cambio de contrato explícito.

La cantidad de pasajes no define por sí sola un presupuesto de tokens. Si se incorpora un límite de contexto, reservar espacio para instrucción, pregunta y generación, y definir el tratamiento de pasajes recortados y sus citas. Las posiciones conservadas no deben aparentar que un texto alterado coincide literalmente con el pasaje original. Los presupuestos globales siguen pendientes en IMP-07.

## Experimentar con una alternativa

Usar casos observados y una base reproducible antes de elegir cambios de segmentación, umbral, modelo o recuperación. La bibliografía distingue fusión de rankings/puntuaciones, contextualización previa al índice y reordenamiento posterior. Definir candidatos iniciales y pasajes finales si se agrega otra etapa, manteniendo filtros y procedencia.

Conservar el original citado separado de cualquier contexto generado para indexar. Una representación vectorial de igual dimensión no acredita compatibilidad entre modelos. Coordinar cambios que requieran reingesta sin borrar la colección como ajuste rutinario.

## Evidencia

Probar filtros, cantidad/orden, pasajes vacíos y asociación con citas mediante los puertos. Ejecutar `mvn verify` para cambios Java. Para afirmar mejora de recuperación, usar preguntas con relevancias conocidas, configuración registrada y la [skill de evaluación](../rag-mma-evaluar-rag/SKILL.md). La puntuación de similitud no mide corrección ni reemplaza los juicios de relevancia.
