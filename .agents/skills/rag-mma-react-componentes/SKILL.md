---
name: rag-mma-react-componentes
description: Crear o refactorizar componentes React y sus props TypeScript en RAG-MMA. Usar al distribuir responsabilidades de presentación, componer la interfaz o modificar la representación de respuestas y citas.
---

# Componentes y composición de React

Leer [AGENTS.md](../../../AGENTS.md) y comprobar `frontend/package.json` y su lockfile. El frontend declara React 18, TypeScript 5, Vite 5 y Tailwind 3. Las rutas siguientes parten de `frontend/src/`.

## Localizar el cambio

| Componente o módulo | Responsabilidad actual |
| --- | --- |
| `Aplicacion.tsx` | Inicialización, habilitación de carga/consulta y actualización tras una carga. |
| `componentes/CargaPdf.tsx` | Selección de PDF, identidad documental y envío de la carga. |
| `componentes/InterfazConsulta.tsx` | Formulario de pregunta y `k`, petición, espera, error y resultado. |
| `componentes/PanelRespuesta.tsx` | Texto de la respuesta y referencias a las citas presentes. |
| `componentes/ListaCitas.tsx` | Pasajes citados y su procedencia, o explicación de la ausencia de citas. |
| `servicios/api.ts`, `tipos/index.ts` | Transporte HTTP y contratos compartidos; revisar sus consumidores. |

Identificar quién posee los datos y quién debe reaccionar al cambio. Mantener decisiones del RAG y adaptación de proveedores en el backend; la interfaz presenta los contratos que recibe.

## Diseñar el componente

Definir props con tipos explícitos y callbacks que expresen acciones del usuario. Conservar los nombres y el estilo en español del proyecto. Reutilizar tipos públicos desde `tipos/index.ts`; mantener los detalles de presentación cerca del componente que los utiliza.

Extraer componentes cuando permitan aislar una responsabilidad, reutilizar un comportamiento o comprender mejor la pantalla. Usar composición o `children` cuando exista una región variable concreta. Los componentes actuales con una prop `deshabilitada` no requieren por sí solos un sistema de variantes o una biblioteca de componentes.

Mantener cálculos de presentación puros, sin llamadas HTTP durante el render. Usar estado local para interacciones locales y elevarlo solamente cuando varios consumidores necesiten compartirlo. Para efectos y coordinación de peticiones, seguir el comportamiento actual y cargar la skill de estado si ese es el objetivo del cambio.

## Identidad y evidencia

Elegir claves de lista estables según la identidad disponible. Cambiar una `key` puede reiniciar estado: `Aplicacion` incrementa `claveActualizacion` tras la carga y remonta la sección de consulta. Conservar ese efecto o especificar la alternativa requerida al refactorizar. Consultar [identidad y reinicio de estado en React 18](https://18.react.dev/learn/preserving-and-resetting-state).

`PanelRespuesta` enlaza referencias reconocidas con los IDs de `ListaCitas`. Mantener esa correspondencia, la procedencia y los valores ausentes. Una respuesta con `citas: []` puede ser válida. El texto del modelo se representa como texto en React; no introducir interpretación de HTML generado como parte incidental de una mejora visual.

Las guías generales de React/Next.js y composición disponibles en el entorno pueden complementar la tarea. Seleccionar las reglas compatibles con React 18 y una aplicación Vite; comprobar soporte antes de usar una API de otra versión o framework.

## Verificar

Para cambios de código, ejecutar tipos, lint y build desde `frontend/`, según AGENTS.md. Comprobar el flujo afectado en los estados pertinentes y declarar si esa revisión fue manual o automatizada. El proyecto no tiene una suite de componentes configurada; no presentar estos tres comandos como pruebas de interacción. Para cambios exclusivamente de skills, verificar documentación y metadatos.
