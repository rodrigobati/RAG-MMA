---
name: rag-mma-docker-volumenes
description: Gestionar conservación e identificación de volúmenes y aislamiento de entornos Docker de RAG-MMA. Usar al recrear servicios, separar pruebas, cambiar montajes o preparar una operación sobre datos y modelos persistentes.
---

# Volúmenes y aislamiento de entornos

Leer [AGENTS.md](../../../AGENTS.md) y la configuración Compose efectiva. Antes de modificar montajes o limpiar recursos, identificar contexto Docker, proyecto, servicios y volúmenes reales afectados.

## Datos que deben conservarse

| Volumen lógico actual | Destino y contenido |
| --- | --- |
| `qdrant_storage` | `/qdrant/storage`, índices y datos documentales de Qdrant. |
| `postgres_data` | `/var/lib/postgresql/data`, base relacional PostgreSQL. |
| `ollama_data` | `/root/.ollama`, modelos y datos de Ollama. |

Estos nombres del YAML no acreditan el nombre final de cada volumen en el motor. Verificar proyecto y montajes efectivos, especialmente si se usan archivos adicionales, otra copia del repositorio o recursos con nombre explícito.

El modelo vectorial Python se precarga en su imagen; ese servicio no tiene un volumen de modelo declarado. Distinguir persistencia, caché de construcción e información que solo vive en el contenedor. Un temporal de la carga HTTP tampoco constituye un archivo documental conservado para recuperar después.

## Conservar y aislar

Detener o recrear contenedores puede conservar los volúmenes nombrados. La opción `--volumes` de [docker compose down](https://docs.docker.com/reference/cli/docker/compose/down/) elimina los volúmenes nombrados declarados y los anónimos asociados; no utilizarla como comprobación o corrección rutinaria del entorno de trabajo. Tampoco usar una limpieza general del motor para resolver un fallo de este proyecto.

Para pruebas, elegir un [proyecto Compose separado](https://docs.docker.com/compose/how-tos/project-name/) y verificar sus volúmenes, redes y puertos. Un nombre de proyecto diferente no evita por sí solo conflictos de puertos publicados ni separa rutas montadas o recursos externos compartidos. Comprobar el conjunto efectivo antes de cargar o reemplazar documentos de prueba.

Si una prueba necesita limpiar sus recursos, conservar la identificación exacta de los que creó y aplicar la limpieza únicamente a ellos. No derivar autorización sobre volúmenes de trabajo a partir de que la tarea sea una prueba. Los guardrails locales reconocen algunos comandos destructivos, pero no sustituyen esta delimitación.

## Cambios de almacenamiento

Antes de mover un montaje, sustituir versión de base o reutilizar un volumen, revisar compatibilidad y qué datos existen. Definir copia y restauración según los requisitos de la tarea. La [skill de recuperación de datos](../rag-mma-datos-recuperacion/SKILL.md) trata consistencia y comprobación de ambos almacenes; conservar también modelos y configuración cuando sean necesarios.

Una copia de archivos de datos activos no demuestra respaldo coherente ni restauración exitosa. Usar el procedimiento apropiado para cada servicio y probar destinos aislados antes de reemplazar un entorno existente. Para una operación irreversible, el objetivo y los recursos deben estar comprendidos en la autorización del usuario.

## Verificar

Para un cambio de montaje, demostrar qué recurso usa el servicio y comprobar conservación tras la recreación requerida. Registrar origen, destino, alcance y resultado sin exponer credenciales. Si solo se escriben skills, verificar rutas y contenido sin crear, mover o eliminar volúmenes.
