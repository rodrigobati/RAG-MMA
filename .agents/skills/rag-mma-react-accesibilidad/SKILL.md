---
name: rag-mma-react-accesibilidad
description: Crear o revisar la interfaz accesible de RAG-MMA con React y Tailwind 3. Usar para formularios, navegación por teclado, mensajes dinámicos, presentación de citas o cambios de diseño adaptable.
---

# Interfaz accesible y presentación de evidencia

Leer [AGENTS.md](../../../AGENTS.md). Revisar los componentes afectados en `frontend/src/componentes/`, sus estados y `Aplicacion.tsx`. Mantener la terminología del dominio y el estilo visual existente salvo que el pedido los cambie.

## Formularios e interacción

Usar controles HTML adecuados con etiquetas visibles asociadas mediante `htmlFor` e `id`. Conectar instrucciones y mensajes pertinentes al control; conservar nombres comprensibles para pregunta, cantidad de fragmentos, archivo e identidad documental. Un placeholder no reemplaza la etiqueta. Consultar la [guía de etiquetas de W3C WAI](https://www.w3.org/WAI/tutorials/forms/labels/).

Comprobar recorrido con teclado, activación de botones, foco visible y disponibilidad de las acciones. Un botón dentro de un formulario debe tener el tipo apropiado. Mantener los estados `disabled` y sus motivos comprensibles durante inicialización, carga y consulta; el color por sí solo no explica la situación.

## Mensajes y resultados

Revisar los usos actuales de `role="status"`, `role="alert"` y `aria-live="polite"` antes de agregar anuncios. Comunicar cambios relevantes sin duplicar el mismo anuncio en contenedores superpuestos. Un error debe identificar qué ocurrió y cómo continuar cuando exista una acción posible. Referencia: [notificaciones de formularios de W3C WAI](https://www.w3.org/WAI/tutorials/forms/notifications/).

Mantener encabezados, lectura y foco coherentes al aparecer una respuesta o un error. Si se cambia el foco programáticamente, justificar el destino por la acción y comprobar que la persona pueda continuar usando el formulario y las fuentes. Distinguir iconos decorativos de controles cuyo icono necesita un nombre accesible.

`PanelRespuesta` enlaza `[C1]` y otras referencias reconocidas con IDs de `ListaCitas`. Conservar enlaces y destinos existentes; si se modifica esa navegación, comprobar también teclado y foco en el navegador. No declarar accesibilidad resuelta únicamente porque el atributo `href` tenga un valor.

## Evidencia y diseño adaptable

Conservar texto, nombre de fuente, página y localizador disponibles, contemplando valores ausentes y texto extenso. Una respuesta sin citas puede ser estructurada o indicar falta de evidencia; representarla según el contrato sin inventar un tipo de consulta que la API no informa.

La puntuación de Qdrant expresa similitud. `ListaCitas` actualmente la presenta multiplicada por cien y limitada al rango visible: esa representación no acredita probabilidad de veracidad. Si se cambia su etiqueta o explicación, evitar atribuirle certeza o verificación semántica.

Comprobar anchuras pequeñas, zoom, lectura de pasajes y nombres largos, contraste y foco. El proyecto usa Tailwind 3 con rutas `content` en `tailwind.config.js`. Usar variantes con clases completas detectables; al construir nombres parciales se pueden perder estilos en el build, como explica la [configuración de contenido de Tailwind 3](https://v3.tailwindcss.com/docs/content-configuration#dynamic-class-names).

## Evidencia de la revisión

Ejecutar tipos, lint y build si cambia código. Para la interacción, registrar los recorridos realmente probados y los medios utilizados, como teclado, navegador o tecnología de asistencia. Una revisión del JSX o una herramienta automática cubren solo parte de la accesibilidad; declarar sus límites. Crear esta skill no equivale a auditar la interfaz ni a certificar cumplimiento.
