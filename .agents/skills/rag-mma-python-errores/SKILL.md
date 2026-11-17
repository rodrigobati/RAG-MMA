---
name: rag-mma-python-errores
description: Diseñar o diagnosticar manejo de fallos y disponibilidad del servicio vectorial de RAG-MMA. Usar ante errores de carga o inferencia, saturación, tiempos de espera, respuestas defectuosas o cambios de comprobación de estado.
---

# Fallos y disponibilidad del servicio Python

Leer [AGENTS.md](../../../AGENTS.md). Revisar `servicio.py`, la comprobación de estado en Compose y los clientes Java `ClienteVectoresSemanticos` y `ClienteHttp`. Conectar el fallo observado con el punto donde se produce antes de modificar códigos o reintentos.

## Estado actual y categorías

El modelo se construye durante la importación y el endpoint no tiene manejo propio de excepciones de inferencia. Compose comprueba `http://localhost:9000/docs`. Esa comprobación HTTP no ejecuta una vectorización ni contrasta modelo, dimensión y colección; no describirla como una prueba completa de disponibilidad semántica.

Separar entradas inválidas, imposibilidad de cargar el modelo, errores de inferencia, recursos agotados, salida inconsistente y fallo de transporte. Para cada caso que forme parte de la tarea, definir qué se informa, cuándo puede reintentarse y qué capacidad queda disponible. No comunicar éxito con vectores vacíos o inventados ante un fallo de cálculo.

## Seguir la respuesta hasta Java

`ClienteHttp` convierte respuestas no exitosas del proveedor en `ExcepcionServicioExterno`; el manejador público de Java las traduce a un error de dependencia. Cambiar un estado de Python no garantiza que ese mismo estado llegue al frontend. Si el objetivo es comunicar un error de entrada o saturación de forma diferente, revisar ambas traducciones y sus pruebas.

Definir un cuerpo de error estable si el nuevo comportamiento lo requiere y comprobar sus consumidores. Mantener detalles técnicos útiles en registros, con mensajes apropiados para la respuesta. Revisar el volumen de texto o datos que se registra; para seguimiento operativo pueden bastar identificador de operación, cantidades, modelo, etapa y duración.

La inspección de un error tampoco debe fallar: el cliente vectorial Java accede a posiciones fijas del primer vector al registrar y la consulta documental hace otra inspección. Si se trabaja el manejo de salidas incompletas, cubrir esos accesos además de la validación Python.

## Estado, tiempos y recuperación

Si se incorpora una ruta de estado/modelo, definir si acredita proceso vivo, recurso cargado o inferencia funcional. Mantener las comprobaciones frecuentes proporcionadas a su costo y evitar que provoquen descargas o cálculos pesados repetidos. Coordinar cualquier cambio de ruta con Compose y el consumidor pertinente; no afirmar que ese contrato ya existe.

Revisar tiempos HTTP de Java y el tiempo de arranque del contenedor antes de diagnosticar un modelo lento como caído. Un timeout puede dejar una inferencia en ejecución. Agregar reintentos solamente con cantidad, presupuesto y condiciones definidas; repetir sin límite una solicitud fallida puede empeorar la saturación.

## Comprobar y comunicar

Reproducir fallos de forma controlada con sustitutos, sin agotar deliberadamente la memoria del equipo. Para arranque, HTTP o modelo reales, usar un entorno acotado y registrar sus efectos. Informar qué caso se observó y en qué nivel se verificó la recuperación. Las mejoras de contratos y disponibilidad pertenecen a IMP-09 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md) y siguen pendientes hasta su implementación y evidencia.
