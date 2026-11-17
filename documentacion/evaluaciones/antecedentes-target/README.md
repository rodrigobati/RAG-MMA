# Evidencias históricas conservadas para Git

Estas son copias de 74 archivos que estaban bajo `backend/Java/target/`, una carpeta ignorada por Git. Se exportaron al guardar el avance del proyecto para conservar los informes y sus datos asociados y resolver sus enlaces dentro del commit. **No se volvieron a ejecutar las pruebas.**

| Ejecución original | Evidencia |
| --- | --- |
| Cinco perfiles con Ollama, 5 de noviembre de 2026 | [Informe](prueba-cinco-perfiles-20261105-171826/RESULTADOS.md) |
| Réplica con Gemini, 6 de noviembre de 2026 | [Informe](prueba-cinco-perfiles-gemini-20261106-220201/RESULTADOS.md) |
| Diagnóstico de recuperación, 10 de noviembre de 2026 | [Informe](diagnostico-recuperacion-20261110/RESULTADOS.md) |
| Comprobación de k=18, 16 de noviembre de 2026 | [Resumen](comprobacion-k18-20261116/resumen.json) |

[MANIFIESTO.json](MANIFIESTO.json) registra la ruta original, la copia, su tamaño y el SHA-256. Las copias conservan los bytes de los originales, que no se eliminaron. Los espacios de los textos extraídos y de los parches son parte de la evidencia; los atributos de Git evitan recortarlos o convertir sus finales de línea.

Los scripts y configuraciones copiados documentan aquellas ejecuciones y pueden referirse a rutas o entornos originales. No ejecutarlos automáticamente desde esta carpeta. Los resultados actuales del ajuste `thinking_level=low` se conservan por separado en [la validación de implementación](../implementacion-thinking-low-20261117/RESULTADOS.md).
