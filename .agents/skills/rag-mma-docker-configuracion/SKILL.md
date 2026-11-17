---
name: rag-mma-docker-configuracion
description: Modificar Compose, Dockerfiles, variables, redes o rutas de ejecución de RAG-MMA. Usar ante cambios de construcción, configuración entre contenedores y host, imágenes o publicación de puertos del entorno local.
---

# Configuración y construcción con Docker

Leer [AGENTS.md](../../../AGENTS.md), `docker-compose.yml`, los Dockerfiles y sus `.dockerignore`. Trabajar desde este repositorio y comprobar contexto de Docker, archivos Compose y variables pertinentes antes de aplicar cambios.

## Ubicar configuración y direcciones

El conjunto incluye Qdrant, servicio vectorial, Ollama, `ollama-init`, PostgreSQL, Java y frontend en `rag-network`. Dentro de los contenedores, las dependencias se referencian por nombre de servicio; desde el host se usan los puertos publicados. `localhost` en un contenedor no identifica automáticamente al otro servicio.

El frontend Docker se construye con `VITE_API_BASE_URL=/api`. Nginx elimina ese prefijo al reenviar a `java-api:8080`; el navegador no resuelve los nombres internos de Compose. En desarrollo con Vite, el cliente usa su variable o la alternativa `http://localhost:8080`, sin proxy `/api` configurado en Vite. Seguir esos recorridos antes de cambiar una URL.

Distinguir argumentos de build, variables de ejecución y propiedades Spring. El modelo vectorial se selecciona durante build y ejecución; el modelo Ollama debe coincidir entre descarga de `ollama-init`, configuración de Java y variable correspondiente. No suponer que una variable disponible en el host sobrescribe una asignación literal del Compose.

El repositorio permite versionar `.env.example`, pero no contiene esa plantilla actualmente. Si el pedido incorpora una, documentar valores necesarios sin copiar configuración privada real. La configuración resuelta puede contener valores sensibles; preferir validaciones sin volcarla completa al informe.

## Construcción y versiones

Los Dockerfiles usan Java 17, Python 3.11 y Node 22 para sus respectivas etapas; el frontend final se sirve con Nginx. Java compila omitiendo pruebas. Python instala PyTorch para CPU y precarga el modelo; una construcción puede descargar pesos y dependencias. El frontend construye con Vite, sin ejecutar sus comandos separados de tipos y lint.

Revisar etiquetas efectivas: Qdrant y Ollama usan `latest`. Si se necesita una entrega reproducible, definir versiones o referencias de imagen y su actualización dentro del alcance solicitado. Una reconstrucción con otra imagen puede cambiar compatibilidad y datos persistentes; no presentarla como un cambio puramente de archivos.

## Validar según el cambio

Desde la raíz, `docker compose config --quiet` valida la configuración sin iniciar el conjunto, según la [referencia oficial](https://docs.docker.com/reference/cli/docker/compose/config/). Con varios archivos o variables, comprobar la composición efectiva y los contextos de build correspondientes.

Para cambios de imagen o ejecución, construir e iniciar únicamente lo necesario para demostrar el comportamiento autorizado y registrar descargas y servicios afectados. Para cambios exclusivamente de skills o Markdown, comprobar documentación sin iniciar servicios. Informar por separado validación de configuración, construcción y comprobación funcional; ninguna sustituye las pruebas de las otras capas.
