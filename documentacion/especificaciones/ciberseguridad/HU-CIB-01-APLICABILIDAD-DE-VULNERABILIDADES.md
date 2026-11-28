# HU-CIB-01: evaluar la aplicabilidad documental de una vulnerabilidad

**Estado:** en diseño. Implementación y verificación funcional pendientes.

**Fecha:** 28 de noviembre de 2026. **Origen:** acuerdos de diseño POO con el usuario. **Dirección del proyecto:** [RAG de ciberseguridad](../../IDEAS_RAG_CIBERSEGURIDAD.md).

## Necesidad

Como persona que investiga una vulnerabilidad, quiero comprobar si un escenario coincide con sus condiciones documentadas, para orientar el análisis y las pruebas sin confundir información faltante con una incompatibilidad conocida.

## Comportamientos del objeto Vulnerabilidad

| Método planteado | Responsabilidad | Definición pendiente |
| --- | --- | --- |
| `evaluarAplicabilidad(contexto)` | Consultar al contexto por las condiciones documentadas y combinar sus respuestas. | Precisar el contenido y la representación del resultado y su justificación. |
| `seleccionarPruebasPara(contexto)` | Seleccionar pruebas asociadas pertinentes para el escenario. Puede devolver una colección vacía. | Acordar las reglas concretas de pertinencia de una prueba. |
| `asociarPrueba(prueba)` | Vincular una prueba, evitando asociaciones repetidas. | Definir cómo se reconoce una misma prueba. |
| `agregarDocumento(documento)` | Vincular una fuente, evitando asociaciones repetidas. | Definir cómo se reconoce un mismo documento. |

`Vulnerabilidad` conoce las condiciones que requiere. [Contexto](HU-CIB-02-COMPROBACIONES-DEL-CONTEXTO.md) responde si cada condición se cumple, no se cumple o se desconoce.

## Reglas acordadas de aplicabilidad

- `Vulnerabilidad` determina qué condiciones necesita comprobar y solo solicita al contexto las que establece como requisitos.
- Si no establece un requisito de configuración, esa comprobación se omite y no afecta la evaluación. La ausencia de un requisito particular no es un resultado desconocido del escenario.
- Si alguna condición requerida no se cumple, el resultado es `NO_APLICA`, aunque otras condiciones sean desconocidas.
- Si ninguna condición requerida se incumple, pero falta información necesaria, el resultado es `INDETERMINADA`.
- Si no hay condiciones documentadas para evaluar, el resultado es `INDETERMINADA`.
- Si se satisfacen las condiciones de aplicabilidad documentadas, el resultado es `APLICA`.
- `APLICA` expresa coincidencia documental. La reproducción efectiva de una vulnerabilidad requiere una prueba y sus evidencias.

## Criterios de aceptación

Estos criterios describen comprobaciones futuras del comportamiento acordado.

| ID | Dado, cuando y entonces |
| --- | --- |
| CA-01 | Dada al menos una condición requerida que el contexto informa como `NoCumple`, cuando se evalúa la aplicabilidad, entonces se obtiene `NO_APLICA`, incluso si otra condición es desconocida. |
| CA-02 | Dadas condiciones documentadas que el contexto informa todas como `Cumple`, cuando se evalúa la aplicabilidad, entonces se obtiene `APLICA` como resultado documental. |
| CA-03 | Dada una condición desconocida y ninguna condición requerida incumplida, cuando se evalúa la aplicabilidad, entonces se obtiene `INDETERMINADA`. |
| CA-04 | Dada una vulnerabilidad sin condiciones documentadas, cuando se evalúa la aplicabilidad, entonces se obtiene `INDETERMINADA`. |
| CA-05 | Dada una fuente o prueba ya asociada, cuando se intenta asociar nuevamente la misma, entonces la asociación no se duplica. El criterio de identidad debe definirse antes de implementar esta comprobación. |
| CA-06 | Dada una vulnerabilidad sin pruebas asociadas, cuando se solicitan pruebas para un contexto, entonces se obtiene una colección vacía. |
| CA-07 | Dada una vulnerabilidad sin requisito de configuración y con sus condiciones documentadas satisfechas, cuando se evalúa la aplicabilidad, entonces se omite la comprobación de configuración y se obtiene `APLICA`, aunque el contexto no conozca esa configuración. |
| CA-08 | Dada una vulnerabilidad que requiere una configuración y un contexto sin información para comprobarla, cuando se evalúa la aplicabilidad y ninguna otra condición requerida se incumple, entonces se obtiene `INDETERMINADA`. |

## Alcance técnico y decisiones pendientes

El diseño es de objetos y sus responsabilidades. Los nombres de métodos son contratos de diseño, todavía sin implementación.

- El estado necesario para los comportamientos incluye condiciones, pruebas asociadas y documentos fuente.
- Se bosquejaron identificador, nombre y descripción para reconocer la vulnerabilidad. Falta decidir si solo se representarán CVE conocidas o también vulnerabilidades sin CVE, y cómo se determinará su identidad.
- `Software` es el nombre acordado para referirse a sistemas operativos, aplicaciones o bibliotecas involucrados. Su clase todavía no está diseñada.
- Quedan por definir los objetos que representan condiciones, documentos y pruebas, y las reglas de selección de pruebas.
- La forma de justificar el resultado debe precisarse junto con su contrato de retorno.

## Verificación y revisión

La implementación futura deberá relacionar cada criterio con su prueba. No se ejecutaron pruebas funcionales de esta historia. La documentación de acuerdos no demuestra que el prototipo actual implemente estos objetos o comportamientos.

## Cierre

Especificación inicial del diseño conversado. La historia continúa en diseño hasta resolver sus decisiones pendientes; su implementación y verificación funcional quedan pendientes.
