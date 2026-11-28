# Ideas para el RAG de ciberseguridad

**Fecha:** 28 de noviembre de 2026. **Estado:** ideas para explorar en la rama `rag-ciberseguridad`.

Aprovechar el RAG existente como base de conocimiento de un asistente de ciberseguridad de uso general. Sus posibilidades incluyen consultar vulnerabilidades, orientar análisis, planificar y ejecutar pruebas mediante herramientas en un laboratorio e interpretar los resultados con sus evidencias.

## Referencias para conservar

- **[OWASP Web Security Testing Guide](https://owasp.org/projects/web-security-testing-guide):** referencia sobre procedimientos de pruebas de seguridad de aplicaciones web. Podría aportar documentación para que el RAG fundamente la selección y explicación de pruebas.
- **[CVE Program](https://www.cve.org/):** identificadores y registros de vulnerabilidades conocidas, para vincular las consultas con los avisos y documentos correspondientes.
- **[NVD y su API de vulnerabilidades](https://nvd.nist.gov/developers/vulnerabilities):** posible fuente para un catálogo con registros CVE, descripciones, métricas y referencias. Complementarlo con avisos y documentación de los fabricantes.

## Posibilidades a explorar

- Explicar vulnerabilidades, sus condiciones y las correcciones documentadas, con citas a las fuentes.
- Recuperar documentación sobre vulnerabilidades y procedimientos de prueba pertinentes para una aplicación de laboratorio.
- Utilizar el modelo para proponer y coordinar pruebas de penetración dentro del entorno de prueba autorizado, mediante herramientas integradas.
- Interpretar los resultados, distinguir lo observado de lo descrito por las fuentes y elaborar un informe con evidencias.
- Revisar configuraciones, generar casos de prueba y comprobar correcciones.

El RAG aportaría el conocimiento recuperado; el modelo coordinaría el análisis y las herramientas ejecutarían las pruebas. La ejecución requeriría incorporar esas integraciones.

## Criterio para avanzar

Mantener una visión amplia de las funciones posibles y comenzar con un caso pequeño y manejable. Definir el alcance por el problema y la documentación disponible, con utilidad general para personas o equipos de informática y ciberseguridad.
