---
name: rag-mma-integracion-ci
description: Diseñar o implementar automatización de verificaciones y CI de RAG-MMA. Usar al incorporar un pipeline, seleccionar controles por área, conservar informes o asegurar códigos de salida y comprobaciones reproducibles.
---

# Automatización verificable y CI

Leer [AGENTS.md](../../../AGENTS.md), los manifiestos, `scripts/ia/` y las pruebas del área afectada. El repositorio no tiene un pipeline CI versionado. Crear esta skill no agrega uno ni modifica reglas de integración de ramas.

## Seleccionar comprobaciones existentes

| Área | Comprobación disponible y alcance |
| --- | --- |
| Java | `mvn verify` desde `backend/Java/`; pruebas y cobertura JaCoCo con los seis umbrales del 90 %. |
| Frontend | `npm ci` cuando se requieran dependencias y después tipos, lint y build desde `frontend/`; no existe `npm test`. |
| Python | No hay suite propia; elegir e incorporar las pruebas pertinentes si el pedido las incluye. |
| Controles de IA | `node --test scripts/ia/comprobaciones.test.mjs`; prueba los controles, no el comportamiento del RAG. |
| Compose | `docker compose config --quiet`; valida configuración, sin demostrar construcción ni integración funcional. |

Usar manifiestos y lockfile de cada componente. Las referencias del proyecto son Java 17, Node 22 en Docker y Python 3.11; comprobar compatibilidad de las herramientas elegidas y fijar versiones apropiadas para reproducibilidad. El Dockerfile Java omite pruebas y el build del frontend no sustituye tipos/lint.

## Definir qué cambio se verifica

El validador rápido revisa archivos modificados o nuevos frente a HEAD, o contenido preparado con `--staged`. En un checkout limpio puede no revisar ningún archivo. Para CI, definir base y alcance del diff o una comprobación explícita del conjunto necesario; no interpretar un resultado correcto sobre cero archivos como validación integral del repositorio.

`--completo` selecciona Java, frontend y controles de IA entre esos cambios; todavía no selecciona Python ni ejecuta integración real. Si se amplía, mantener esa distinción en salida y documentación. Los hooks locales de Git o Codex no son una comprobación CI ni se activan automáticamente por clonar el repositorio.

## Diseñar el pipeline pedido

Separar controles rápidos, pruebas de componentes, construcción e integración cuando sus requisitos difieran. Paralelizar tareas independientes y hacer explícitas las dependencias. Para servicios/modelos reales, definir recursos, datos aislados, descargas y tiempos; las pruebas rápidas con sustitutos no necesitan iniciar todo el conjunto.

Si se usa GitHub Actions, revisar la [sintaxis oficial](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax) para eventos, permisos, directorios y condiciones. Usar rutas relativas al repositorio, variables de ejecución estructuradas y permisos acordes al trabajo. Elegir versiones de acciones verificadas al implementarlo, sin trasladar etiquetas supuestas desde un ejemplo antiguo.

Los pasos deben fallar ante errores reales. Revisar captura de excepciones, código de salida y condiciones que puedan ocultar fallos; `test-rag.ps1` requiere atención antes de usarlo como puerta de aceptación. Conservar informes de pruebas y cobertura y logs pertinentes aun si falla la ejecución, distinguiendo esa conservación del éxito del trabajo.

## Comprobar y entregar

Verificar sintaxis y rutas, ejecutar localmente los comandos que el entorno permita y registrar pendientes del ejecutor remoto. Una validación YAML no demuestra que los jobs hayan corrido. Para incorporar CI, comprobar también un caso fallido controlado y su señal de error cuando sea posible.

Mantener los umbrales y criterios acordados. Un pedido de automatizar verificaciones no autoriza por sí solo publicar imágenes o desplegar servicios: esos efectos necesitan formar parte del objetivo. Documentar qué pipeline se creó, qué se ejecutó y qué sigue pendiente en IMP-10 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md).
