---
name: rag-mma-react-estado
description: Modificar estado, hooks, efectos y ciclo de peticiones de la interfaz React de RAG-MMA. Usar para inicialización, reinicio tras cargas, cancelación, respuestas fuera de orden o coordinación de estados de espera, error y resultado.
---

# Estado, efectos y operaciones asíncronas

Leer [AGENTS.md](../../../AGENTS.md) y seguir `frontend/src/Aplicacion.tsx`, `componentes/CargaPdf.tsx`, `componentes/InterfazConsulta.tsx` y el cliente de API según el flujo afectado.

## Modelar las transiciones pedidas

Describir primero qué sucede antes, durante y después de la acción, incluido el fallo. En el código actual:

- La inicialización usa `cargando`, `lista` y `error`; habilita carga y consulta solamente al terminar correctamente, y permite reintentar.
- La carga conserva archivo e identidad, muestra espera y mensajes, y limpia los campos al recibir éxito.
- La consulta conserva pregunta y `k`, limpia respuesta/error antes de enviar y muestra el resultado o fallo.
- Tras una carga exitosa, `Aplicacion` cambia una clave y remonta la sección de consulta, descartando su estado anterior.

Conservar esas transiciones salvo que el pedido cambie su comportamiento. Si los estados permiten combinaciones imposibles para el nuevo flujo, evaluar un tipo discriminado o reducer proporcional a la complejidad. Un ajuste local no requiere introducir un gestor global de estado.

## Efectos e identidad

Mantener las acciones de enviar/cargar en sus eventos. Reservar efectos para sincronización con sistemas externos y declarar sus dependencias reales. Los valores que puedan derivarse de props o estado no necesitan otra fuente de estado sincronizada. Usar actualizaciones funcionales cuando el valor nuevo dependa del anterior.

`main.tsx` monta la aplicación con `StrictMode`. React 18 repite determinadas comprobaciones de render y efectos en desarrollo; revisar inicialización y limpieza antes de atribuir una petición repetida a producción. Conservar las comprobaciones y resolver su causa en el flujo correspondiente. Referencias: [efectos](https://18.react.dev/reference/react/useEffect) y [StrictMode](https://18.react.dev/reference/react/StrictMode).

Considerar el desmontaje y remontaje provocado por `claveActualizacion`: una petición que sigue en curso puede pertenecer a una instancia anterior de la interfaz. Al cambiar esa coordinación, definir qué resultado sigue siendo pertinente y qué estado debe conservarse.

## Peticiones y cancelación

Evitar que una respuesta anterior sobrescriba la de una solicitud vigente. Según el caso, usar identidad de operación, limpieza que descarte resultados obsoletos o cancelación del transporte. Comprobar que `catch` y `finally` de una operación anterior tampoco cambien el mensaje o la espera de otra nueva.

El soporte de `AbortSignal` existe únicamente en la función `consultar`; todavía no está conectado en el componente y el cliente traduce errores de transporte a `ERROR_RED`. Para implementar cancelación, seguir señal, error, limpieza y estado visual de extremo a extremo. Abortar la petición del navegador no acredita que Java u Ollama hayan detenido su procesamiento.

Si se reintenta una operación que escribe datos, revisar los efectos en el servidor: una limpieza del efecto o una petición abortada no revierte una ingesta. Mantener el alcance definido y consultar el contrato del backend cuando sea necesario.

## Verificación

Para el comportamiento modificado, comprobar éxito, fallo, reintento, activación repetida, desmontaje y respuestas fuera de orden cuando correspondan. Usar esperas controladas si se necesita reproducir una carrera; no atribuirla al sistema sin evidencia. Ejecutar tipos, lint y build para cambios de código. No hay suite de interacción configurada: distinguir casos ejecutados manualmente, automatización incorporada dentro de la tarea y comprobaciones pendientes.
