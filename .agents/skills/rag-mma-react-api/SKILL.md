---
name: rag-mma-react-api
description: Modificar el cliente HTTP y los contratos TypeScript del frontend de RAG-MMA. Usar al cambiar peticiones, respuestas, errores, carga multipart o correspondencia entre DTO Java y consumidores React.
---

# Contratos TypeScript y cliente HTTP

Leer [AGENTS.md](../../../AGENTS.md). Comenzar por `frontend/src/servicios/api.ts` y `frontend/src/tipos/index.ts`; seguir sus consumidores y los DTO/controladores de `backend/Java/src/main/java/com/rag/`.

## Mantener el contrato entre componentes

Antes de editar, identificar ruta, método, tipo de contenido, entrada, salida, campos opcionales o nulos, valores predeterminados y errores. Conservar los nombres públicos: por ejemplo, `id_documento`, `nombre_fuente` y `caracter_inicio` se serializan con nombres que difieren de los accesores Java. Comprobar el JSON real antes de resolver una diferencia mediante una conversión de tipos.

El cliente usa `fetch` centralizado. `interpretarRespuestaJson<T>` comprueba el estado HTTP y convierte el resultado mediante una aserción de tipos. Esa aserción no valida la estructura recibida en ejecución, según la [documentación de TypeScript](https://www.typescriptlang.org/docs/handbook/2/everyday-types.html#type-assertions). Si el cambio exige validación del contenido, implementarla en el límite apropiado y probar su comportamiento; no dar por existente un validador o generador de contratos.

Mantener `strict` y las comprobaciones del proyecto. Tratar errores capturados como `unknown`, comprobar su forma antes de acceder a sus campos y conservar la distinción entre propiedades ausentes, `null`, cero y falso.

## Peticiones actuales

- `/inicializar` es un POST y devuelve texto; no convertirlo indiscriminadamente a JSON.
- `/subir-pdf` recibe `FormData` con `archivo` e `idDocumento`. Dejar que el navegador construya el encabezado multipart y su separación de partes. Revisar `CargaPdf` si cambia la entrada o respuesta.
- `/consultar` recibe JSON con `pregunta` y `k` opcional. El contrato actual admite pregunta de hasta 1000 caracteres y `k` entre 1 y 15, con valor predeterminado 6 en Java. Mantener alineados formulario, tipos y servidor cuando esos límites cambien.
- `consultar` admite un `AbortSignal`, pero `InterfazConsulta` actualmente no se lo proporciona. Una mejora del cliente no demuestra por sí sola que la interfaz permita cancelar.

En desarrollo, la URL base proviene de `VITE_API_BASE_URL` o `http://localhost:8080`; `vite.config.ts` no configura un proxy `/api`. El Dockerfile construye con `/api` y Nginx elimina ese prefijo al reenviar a Java. Revisar ambas formas de ejecución al cambiar URLs; la base se incorpora a la construcción del frontend de Docker mediante su argumento y variable de build.

## Errores y comprobaciones

Conservar `ErrorSolicitudApi`, el formato de `ErrorApi` y una alternativa comprensible cuando el servidor o un proxy no devuelvan JSON. Distinguir error HTTP, fallo de transporte y contenido inesperado. El cliente actual envuelve los errores de `fetch` como `ERROR_RED`; si se incorpora cancelación, revisar esa conversión para no comunicar un aborto intencional como caída del servidor.

Para el cambio afectado, comprobar peticiones válidas, límites, errores, respuesta sin citas y formatos esperados. Las respuestas simuladas permiten verificar el cliente; una prueba contra Java acredita además su correspondencia real. Ejecutar tipos, lint y build cuando cambie frontend y las comprobaciones Java pertinentes si también cambia el backend. Informar cuál de esos niveles se ejecutó.
