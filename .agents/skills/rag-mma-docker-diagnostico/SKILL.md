---
name: rag-mma-docker-diagnostico
description: Diagnosticar arranque, disponibilidad y fallos entre servicios Docker de RAG-MMA. Usar ante contenedores detenidos o no saludables, dependencia inaccesible, inicialización incompleta o diferencias entre acceso directo y proxy.
---

# Arranque y diagnóstico de servicios

Leer [AGENTS.md](../../../AGENTS.md), Compose y el componente que falla. Establecer síntoma, momento y alcance antes de reiniciar servicios. Comenzar por estado, logs acotados y configuración pertinente; conservar la evidencia del fallo.

## Seguir el orden real

Java espera salud de PostgreSQL, vectores y Ollama, y finalización exitosa de `ollama-init`; para Qdrant solo exige `service_started`. El frontend espera salud de Java. Las [condiciones de Compose](https://docs.docker.com/compose/how-tos/startup-order/) distinguen contenedor iniciado, comprobación de salud satisfecha y tarea terminada correctamente.

`ollama-init` descarga el modelo y termina; su salida exitosa no tiene el mismo significado que mantener un servidor en ejecución. Una espera prolongada puede corresponder a descarga, carga del modelo o disponibilidad de una dependencia: localizar la etapa antes de aumentar timeouts.

## Interpretar las comprobaciones existentes

| Servicio | Qué comprueba actualmente Compose |
| --- | --- |
| Vectores | HTTP sobre `/docs`; no ejecuta vectorización ni contrasta dimensión/modelo. |
| Ollama | `ollama list`; revisar además el modelo solicitado cuando ese sea el problema. |
| PostgreSQL | `pg_isready` para la base y usuario configurados; no demuestra semántica de las consultas JPA. |
| Java | `/actuator/health`; comprobar qué indicadores están configurados. |
| Frontend | Acceso HTTP a la raíz; no recorre un formulario ni acredita acceso a toda la API. |

Un contenedor saludable no demuestra que el recorrido completo funcione. Tampoco atribuir a un servicio caído una falta legítima de documentos o de coincidencias.

## Aislar el punto de fallo

Usar `docker compose ps` y logs del servicio y dependencia pertinentes. Acotar cantidad y período de logs cuando sea posible. Comprobar desde el contexto que falla: navegador, host o contenedor. Revisar dirección, puerto, red, ruta y respuesta antes de cambiar código.

Si el frontend carga pero falla `/api`, seguir Nginx y Java; si Java falla, distinguir configuración, PostgreSQL, HTTP vectorial, Qdrant y Ollama. Si cambia un modelo, contrastar selección, descarga y dimensión con la colección. Mantener la diferencia entre error de contrato, timeout y respuesta vacía válida.

Un reinicio no corrige automáticamente datos incompatibles, una imagen distinta o una variable incorporada durante build. Elegir la intervención a partir de la causa y repetir la comprobación que falló. Conservar volúmenes; para reparación de datos, usar la skill específica de recuperación y el alcance del pedido.

## Evidencia de cierre

Registrar comandos realmente ejecutados, estados, respuestas relevantes, causa comprobada y limitaciones. `test-rag.ps1` inicializa la colección y hace llamadas reales: no es una inspección sin efectos y puede continuar después de errores. Revisar su salida si se utiliza. Declarar si se verificó solo disponibilidad o también una operación funcional; la calidad semántica requiere otra evaluación.
