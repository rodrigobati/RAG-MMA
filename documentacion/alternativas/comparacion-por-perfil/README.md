# Comparación por perfil archivada

El 4 de noviembre de 2026 el usuario pidió conservar esta solución por separado y volver a la recuperación anterior al parche de comparación. Esta alternativa queda disponible para su análisis y eventual reevaluación.

La implementación principal conserva BM25, los vectores y RRF. La comparación archivada agrega identificación de dos perfiles, recuperación separada con reparto de pasajes y una síntesis con una cita de cada perfil.

El archivo [comparacion-por-perfil.patch](comparacion-por-perfil.patch) contiene los cambios de código, pruebas y documentación necesarios para recuperar la alternativa sobre la base restaurada. El [manifiesto](manifiesto.json) identifica once archivos y sus huellas SHA-256 con finales de línea LF antes y después de aplicar el parche. La base incluye la implementación local de BM25 que sigue pendiente de confirmarse en Git.

## Decisiones de la alternativa

- Reconocer una intención comparativa mediante expresiones de la pregunta y resolver dos nombres o alias inequívocos contra el catálogo relacional.
- Distribuir `k` entre los perfiles con `(k + 1) / 2` y `k / 2`. Cada búsqueda utiliza el modo documental configurado y el filtro por documento.
- Pedir a Ollama una oración y dos identificadores mediante un esquema JSON. Los valores permitidos de cada referencia corresponden al perfil respectivo.
- Validar las referencias antes de construir la respuesta pública y conservar la presentación de pasajes cuando la síntesis falla.

El reparto, la detección por expresiones y la restricción a dos perfiles fueron decisiones locales tomadas para el caso observado. Su adopción requiere una justificación metodológica y una evaluación más amplia. Los antecedentes de comparación entre documentos describen el problema general. La documentación de Ollama respalda el contrato de salida estructurada. El respaldo semántico de cada detalle de una afirmación necesita evaluación adicional.

Las referencias consultadas están en [bibliografía aplicada](../../BIBLIOGRAFIA_APLICADA.md), [HotpotQA](https://aclanthology.org/D18-1259/) y [salidas estructuradas de Ollama](https://docs.ollama.com/capabilities/structured-outputs).

## Evidencia conservada

En la sesión del 3 de noviembre se probó la pregunta «¿que tienen en comun pavlovich y topuria?» con seis y quince pasajes. La corrida con quince devolvió una coincidencia de striking con citas de los dos perfiles. En la corrida con seis apareció el calificativo «potencia extrema» para ambos, mientras que esa expresión solo estaba en la cita de Pavlovich.

Esas observaciones pertenecen a un caso de prueba. Las modificaciones de recuperación, prompt y formato se probaron juntas. La evaluación pendiente debe medir su efecto por separado, con preguntas etiquetadas, controles y criterios definidos antes de medir.

## Retomar la alternativa

La reincorporación requiere un pedido explícito del usuario. Desde la raíz del repositorio, el primer control es comprobar la compatibilidad del parche con el código vigente.

```powershell
git apply --check documentacion/alternativas/comparacion-por-perfil/comparacion-por-perfil.patch
```

Después de revisar y autorizar su reincorporación, el parche puede aplicarse sobre una copia de trabajo preparada para esa evaluación.

```powershell
git apply documentacion/alternativas/comparacion-por-perfil/comparacion-por-perfil.patch
cd backend/Java
mvn verify
```

Al archivar se comprobó la aplicación del parche en una copia aislada. Los once archivos resultantes coincidieron con los textos de la alternativa conservada. Los hashes del manifiesto permiten repetir esa comprobación.
