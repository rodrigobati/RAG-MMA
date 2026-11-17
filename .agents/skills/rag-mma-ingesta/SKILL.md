---
name: rag-mma-ingesta
description: Modificar ingesta de PDF, fragmentación y extracción de metadatos de RAG-MMA. Usar ante cambios del recorrido documental, procedencia de fragmentos, recargas o resultados parciales entre Qdrant y PostgreSQL.
---

# Ingesta y preparación del corpus

Leer [AGENTS.md](../../../AGENTS.md) y los apartados pertinentes de [bibliografía aplicada](../../../documentacion/BIBLIOGRAFIA_APLICADA.md). Seguir `ServicioIngesta`, `ParametrosIngesta`, `ServicioExtraccionMetadatos`, sus normalizadores y las implementaciones de los puertos afectados. Las clases están en `backend/Java/src/main/java/com/rag/`.

## Recorrido y efectos actuales

El controlador prepara la entrada y, para multipart, libera el archivo temporal al terminar. `ServicioIngesta` abre el PDF con PDFBox, elimina los fragmentos anteriores de ese `idDocumento`, extrae texto por página, forma lotes, solicita vectores y escribe Qdrant. Después solicita extracción de metadatos y persistencia del perfil en PostgreSQL.

La eliminación ocurre antes de completar la nueva publicación y la extracción de metadatos captura sus errores. Identificar los efectos y el resultado de cada etapa antes de cambiar el flujo. Una recarga puede dejar información parcial; el éxito HTTP actual no acredita sincronización completa de ambos almacenes. Los estados explícitos, recuperación y coordinación por documento siguen pendientes en IMP-01 e IMP-02 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md).

## Fragmentación y evidencia

Revisar los valores configurados, inicialmente 600 caracteres, 50 de solapamiento y lotes de ocho. Mantener progreso del recorrido, fronteras y configuración válida. La implementación contiene un método `fragmentar` y otro bucle dentro de la ingesta; si se modifica el algoritmo, comprobar el recorrido utilizado por producción y evitar que pruebas y ejecución validen implementaciones diferentes.

Conservar identidad documental, fuente, página, índice, posiciones y texto. Los índices se forman por página y las posiciones se calculan sobre el texto extraído antes del `trim` del pasaje. Una normalización o segmentación nueva requiere revisar esa correspondencia y las citas. PDFBox no incorpora OCR en este flujo: un PDF sin texto extraíble necesita un resultado definido, no una promesa de extracción de sus imágenes.

Si se experimenta con contexto añadido al fragmento, separar representación para indexación y pasaje original citado, como propone el apartado de recuperación contextual de la bibliografía. Probar la cobertura y el costo antes de afirmar una mejora.

## Metadatos y consistencia

Seguir extracción, nombre explícito, normalización, fábricas y criterio de perfil. La validación de metadatos no es un rechazo global previo de los fragmentos. Conservar ausencia, cero y falso como situaciones distintas y revisar la política de completar únicamente datos faltantes antes de actualizar un perfil existente.

Para una recarga segura o un cambio de modelo, especificar identidad/revisión, publicación y recuperación necesarias. Una transacción JPA no revierte las llamadas HTTP a Qdrant. Mantener los datos existentes durante comprobaciones; usar recursos aislados cuando una prueba necesite reemplazar documentos.

## Comprobar

Cubrir páginas vacías, texto en fronteras, solapamiento, procedencia, cantidad de vectores y fallos de las etapas modificadas. Las pruebas con colaboradores simulados comprueban coordinación; persistencia, recargas y consistencia real necesitan integración específica. Ejecutar `mvn verify` si cambia Java y distinguir esta evidencia de una evaluación del RAG con corpus y modelos reales.
