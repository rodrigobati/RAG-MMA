---
name: rag-mma-java-api
description: Implementar o revisar endpoints Spring MVC, DTO, validaciones, cargas multipart y respuestas de error de RAG-MMA. Usar cuando cambie el contrato HTTP del backend Java o su correspondencia con el cliente TypeScript.
---

# API HTTP con Spring MVC

Leer [AGENTS.md](../../../AGENTS.md). Seguir el contrato desde `backend/Java/src/main/java/com/rag/presentacion/ControladorRag.java` hasta sus DTO, `error/ManejadorGlobalExcepciones.java` y los consumidores en `frontend/src/tipos/index.ts` y `frontend/src/servicios/api.ts`.

## Especificar el contrato

Identificar método, ruta, tipo de contenido, campos requeridos, valores predeterminados, nulabilidad, respuesta y errores observables. Comprobar consumidores existentes antes de cambiar nombres o formatos. El prefijo `/api` lo administra Nginx en Docker; las anotaciones del controlador no lo incluyen. Las rutas `/mcp/luchadores` son REST.

Mantener las decisiones de negocio y coordinación en los componentes que les corresponden. El controlador adapta la solicitud y la respuesta; si se modifica una ruta que actualmente accede directamente al repositorio, evaluar el alcance necesario antes de redistribuir todo el acceso relacional.

## Validación y serialización

- Para JSON, revisar conjuntamente el DTO, sus restricciones Jakarta y el parámetro `@Valid @RequestBody`. La [referencia de RequestBody para Spring 6.1](https://docs.spring.io/spring-framework/docs/6.1.19/javadoc-api/org/springframework/web/bind/annotation/RequestBody.html) explica la conversión y activación de validación. Comprobar también errores de deserialización y cuerpo ausente.
- En `/consultar`, distinguir `k` omitido de un valor inválido. El contrato actual admite pregunta de hasta 1000 caracteres, `k` entre 1 y 15 y valor predeterminado 6. Si el pedido cambia esos límites, coordinar DTO, controlador, tipos, interfaz y pruebas.
- Revisar `@JsonProperty` y los tipos públicos. Los campos de cita como `id_documento`, `nombre_fuente` e `indice_fragmento` tienen nombres externos distintos de los accesores Java. Las respuestas estructuradas pueden tener `citas: []`.
- Para perfiles, `Luchador` usa `@JsonAutoDetect` por campos. Una refactorización de accesores requiere comprobar el JSON realmente emitido.

## Multipart y archivos

Mantener las partes `archivo` e `idDocumento` de `/subir-pdf`, el uso de `FormData` en el cliente y la liberación del temporal en `finally`, tanto ante éxito como ante fallo. Revisar tipo, archivo vacío, identidad y límites de carga según la tarea.

Comparar los puntos de entrada: `/ingerir-pdf` recibe una ruta del servidor y tiene validaciones propias. No dar por universal una validación que solamente existe en la ruta multipart. Para límites de tamaño, revisar Spring y Nginx, además de los mensajes del cliente.

## Errores y pruebas

Conservar la estructura `ErrorApi` y comprobar estado HTTP, `codigo`, mensaje y ruta. Traducir solicitudes inválidas, recursos ausentes y fallos de dependencias mediante el manejador existente. Evitar convertir una caída del proveedor en éxito vacío o exponer detalles internos en un error inesperado.

Ampliar `PruebaControladorRag` para el contrato cambiado. Actualmente usa MockMvc con `standaloneSetup` y `ManejadorGlobalExcepciones`; cubrir campos omitidos, JSON inválido, fronteras, códigos de error y respuesta serializada. Esa configuración no comprueba por sí sola todo el ensamblado de Spring, Nginx ni los servicios reales.

Ejecutar `mvn verify` desde `backend/Java/` para cambios Java. Si se modifica frontend, ejecutar sus comandos de tipos, lint y build. Informar compatibilidad, ejemplos de solicitud/respuesta cuando aporten claridad y comprobaciones pendientes entre componentes.
