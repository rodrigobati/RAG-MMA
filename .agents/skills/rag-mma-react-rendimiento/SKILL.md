---
name: rag-mma-react-rendimiento
description: Diagnosticar y mejorar rendimiento del frontend React y Vite de RAG-MMA con evidencia. Usar ante lentitud de interacción, renderizados costosos, tamaño del bundle o revisión de una optimización propuesta.
---

# Rendimiento y verificación del frontend

Leer [AGENTS.md](../../../AGENTS.md), `frontend/package.json`, el lockfile y las configuraciones de Vite, TypeScript y ESLint. Trabajar con la versión instalada o declarada y comprobar compatibilidad antes de tomar una regla de guías generales de React/Next.js.

## Localizar el costo

Definir una interacción reproducible, los datos usados, el entorno y una medida inicial. Distinguir costo de render, tamaño y descarga de recursos, transporte HTTP y espera de procesamiento en Java/Ollama/Qdrant. Un indicador de carga visible durante generación no demuestra lentitud de React.

Medir con herramientas del navegador o React según el problema. Para comparar tiempos de usuario, usar condiciones equivalentes y distinguir desarrollo de producción: el frontend monta `StrictMode` y sus comprobaciones adicionales pueden alterar lo observado en desarrollo. Conservar trazas o registros suficientes para sustentar la comparación; si solo hubo lectura de código, presentar la mejora como hipótesis.

## Elegir una mejora proporcionada

Revisar primero actualizaciones encadenadas innecesarias, estado duplicado, cálculos repetidos sobre datos grandes y límites entre componentes. Aplicar memoización cuando el costo medido y la estabilidad de dependencias la justifiquen. La [referencia de useMemo de React 18](https://18.react.dev/reference/react/useMemo) lo plantea como optimización; corregir primero la lógica si el componente depende de la caché para funcionar correctamente.

En este proyecto, `PanelRespuesta` recorre las referencias del texto y `ListaCitas` representa los pasajes recibidos. Evaluar su costo con respuestas y cantidades de citas representativas antes de agregar memoización o virtualización. Conservar IDs, navegación a las fuentes y lectura accesible si se cambia cómo se renderizan.

Para el bundle, revisar imports, dependencias y la salida real de Vite. `lucide-react` ya se importa mediante iconos nombrados y tiene una exclusión en `optimizeDeps`; esa configuración de desarrollo no demuestra por sí sola un problema o mejora del bundle de producción. Considerar carga diferida solo cuando exista una parte pesada que pueda demorarse y un estado de espera apropiado.

Mantener las dependencias entre operaciones: consultar requiere inicialización y una búsqueda combinada tiene coordinación en el servidor. Paralelizar únicamente trabajo independiente. Una optimización de frontend no debe duplicar escrituras, omitir validaciones ni cambiar la selección de evidencia del backend.

## Comprobaciones disponibles

Desde `frontend/`, para cambios de código:

```text
npm run typecheck
npm run lint
npm run build
```

El build de Vite no sustituye la comprobación TypeScript. El proyecto no declara `npm test` ni una suite de componentes o extremo a extremo. Revisar manualmente la interacción afectada o incorporar automatización si forma parte de la tarea; describir su alcance sin presentar comandos de compilación como pruebas funcionales.

Para comprobar un build se puede usar `npm run preview` cuando corresponda, revisando su conexión a la API. Esa ejecución no reproduce automáticamente el proxy de Nginx en Docker. No instalar dependencias ni iniciar servicios para validar únicamente archivos de skills o documentación.

Entregar la medida antes/después, condiciones y comportamiento conservado cuando haya experimento. Si falta acceso a una medición o un servicio, señalar lo pendiente sin inventar porcentajes, ahorros ni latencias.
