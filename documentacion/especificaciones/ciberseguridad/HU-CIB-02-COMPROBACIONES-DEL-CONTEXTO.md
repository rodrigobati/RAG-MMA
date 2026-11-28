# HU-CIB-02: verificar condiciones de un escenario mediante Contexto

**Estado:** en diseño. Presencia, versión y configuración tienen reglas iniciales; el estado mínimo de `Contexto` se presenta como propuesta. Implementación y verificación funcional pendientes.

**Fecha:** 28 de noviembre de 2026. **Origen:** acuerdos de diseño POO con el usuario. **Relación:** colaboración con [Vulnerabilidad](HU-CIB-01-APLICABILIDAD-DE-VULNERABILIDADES.md).

## Necesidad

Como persona que evalúa una vulnerabilidad en un escenario, quiero comprobar la presencia de Software, su versión y su configuración, para saber qué condiciones documentadas se cumplen y cuáles siguen sin información suficiente.

## Comportamientos del objeto Contexto

| Método planteado | Qué resuelve |
| --- | --- |
| `verificar(condicion)` | Responder sobre una condición individual con la información conocida del escenario. |
| `verificarPresencia(software)` | Comprobar si el Software está presente. |
| `verificarVersion(software, requisitoVersion)` | Comprobar si la versión conocida satisface un requisito exacto o un rango. |
| `verificarConfiguracion(software, requisitoConfiguracion)` | Comparar una configuración conocida con un requisito establecido por la vulnerabilidad. |

El orden acordado es **presencia, versión y configuración**, comprobando solo los requisitos establecidos por la vulnerabilidad. Omitir una comprobación no requerida no produce `Desconocido`. Las tres comprobaciones concretan el comportamiento general `verificar(condicion)`; falta definir cómo se representarán y delegarán las distintas condiciones.

Cada comprobación devuelve uno de estos resultados:

- `Cumple`: hay información suficiente para afirmar que se cumple la condición.
- `NoCumple`: hay información suficiente para afirmar que no se cumple.
- `Desconocido`: falta información para decidir.

`Contexto` responde sobre condiciones individuales. `Vulnerabilidad` combina las respuestas y decide la aplicabilidad documental.

## Presencia de Software

- Presencia conocida: `Cumple`.
- Ausencia conocida: `NoCumple`.
- Sin información suficiente: `Desconocido`.
- Que un Software no figure entre los datos disponibles no basta para afirmar que está ausente.
- Un mismo Software no puede figurar simultáneamente como presente y ausente dentro del mismo contexto.

El estado que requiere esta comprobación es la presencia o ausencia conocida de cada Software. La representación de ese estado todavía debe diseñarse.

## Versión de Software

El contexto consulta la versión conocida. Si se desconoce, devuelve `Desconocido`. Si se conoce, comprueba el requisito y devuelve `Cumple` o `NoCumple`.

Se acordó admitir **versiones exactas y rangos**. Cada rango debe indicar si incluye o excluye sus límites. El contexto necesita conocer la versión de cada Software presente, cuando esa información esté disponible.

## Configuración de Software

La comprobación se realiza cuando la vulnerabilidad establece un requisito de configuración:

- Si el valor conocido satisface el requisito, devuelve `Cumple`.
- Si el valor conocido no satisface el requisito, devuelve `NoCumple`.
- Si existe el requisito, pero faltan datos del escenario, devuelve `Desconocido`.
- Si la vulnerabilidad no establece ese requisito, se omite la comprobación y no afecta la evaluación.

Por ejemplo, ante el requisito «módulo habilitado», un módulo conocido como habilitado cumple, uno conocido como deshabilitado no cumple y un estado desconocido devuelve `Desconocido`.

`Cumple` expresa coincidencia con la condición requerida por la vulnerabilidad, no una valoración de que la configuración sea segura. Falta precisar los tipos de requisitos de configuración que se admitirán y su representación.

## Criterios de aceptación

Estos son casos de diseño para futuras pruebas, no resultados ejecutados. Las versiones de ejemplo no corresponden a una CVE real.

| ID | Dado, cuando y entonces |
| --- | --- |
| CA-01 | Dada la presencia conocida de un Software, cuando se verifica su presencia, entonces se obtiene `Cumple`. |
| CA-02 | Dada su ausencia conocida, cuando se verifica su presencia, entonces se obtiene `NoCumple`. |
| CA-03 | Dada información insuficiente sobre su presencia, cuando se consulta, entonces se obtiene `Desconocido`; no se infiere ausencia de la falta de registro. |
| CA-04 | Dado un mismo Software, el contexto debe mantener la consistencia entre presencia y ausencia. El mecanismo para rechazar o resolver información contradictoria está pendiente. |
| CA-05 | Dada una versión conocida `2.4.1`, cuando se exige exactamente `2.4.1`, entonces se obtiene `Cumple`. |
| CA-06 | Dada una versión conocida `2.4.2`, cuando se exige exactamente `2.4.1`, entonces se obtiene `NoCumple`. |
| CA-07 | Dado el rango desde `2.4.0` incluida hasta `2.4.3` excluida, las versiones `2.4.0` y `2.4.1` cumplen, y `2.4.3` no cumple. |
| CA-08 | Dada una versión desconocida, cuando se verifica un requisito exacto o un rango, entonces se obtiene `Desconocido`. |
| CA-09 | Dado el requisito «módulo habilitado» y un contexto que conoce el módulo como habilitado, cuando se verifica la configuración, entonces se obtiene `Cumple`. |
| CA-10 | Dado ese requisito y un módulo conocido como deshabilitado, cuando se verifica la configuración, entonces se obtiene `NoCumple`. |
| CA-11 | Dado ese requisito y un estado del módulo desconocido, cuando se verifica la configuración, entonces se obtiene `Desconocido`. |
| CA-12 | Dada una vulnerabilidad sin requisito de configuración, cuando se evalúan sus condiciones, entonces se omite esa comprobación; la falta de datos de configuración no agrega un resultado `Desconocido`. |

## Estado mínimo propuesto

Los atributos se derivan de las comprobaciones definidas:

| Atributo conceptual | Qué información conserva | Comportamiento que lo necesita |
| --- | --- | --- |
| `presenciasConocidas` | La presencia o ausencia conocida de cada Software. | `verificarPresencia(software)` |
| `versionesConocidas` | La versión conocida de cada Software, cuando esté disponible. | `verificarVersion(software, requisitoVersion)` |
| `configuracionesConocidas` | Los valores de configuración conocidos de cada Software. | `verificarConfiguracion(software, requisitoConfiguracion)` |

Si se solicita una comprobación y falta el dato necesario, su resultado es `Desconocido`. Los requisitos los establece `Vulnerabilidad`; estos atributos representan lo que se conoce del escenario. La estructura concreta y la posible agrupación de estos datos por Software quedan por acordar.

## Alcance técnico y decisiones pendientes

- El nombre acordado es `Software`, en lugar de producto, para sistemas operativos, aplicaciones o bibliotecas.
- Falta diseñar la identidad de Software y cómo distinguir dos referencias al mismo Software.
- Falta definir cómo se conoce o incorpora la información del escenario y cómo se mantiene su consistencia. No se acordó un mecanismo de detección automática.
- Falta precisar cómo se interpretarán y compararán las versiones concretas, y la representación de requisitos exactos y rangos.
- El orden de las comprobaciones está acordado; queda por precisar cómo continúa el recorrido ante ausencia o información desconocida.
- Falta precisar los tipos y la representación de los requisitos de configuración, y acordar la estructura definitiva de los atributos propuestos para `Contexto`.

## Verificación y revisión

La implementación futura deberá relacionar cada criterio con su prueba. No se ejecutaron pruebas funcionales de esta historia ni se comprobó el comportamiento con un entorno de laboratorio.

## Cierre

Especificación del diseño conversado. Las tres comprobaciones cuentan con reglas y casos iniciales; la representación del estado y las demás decisiones abiertas requieren continuar el diseño antes de completar la historia.
