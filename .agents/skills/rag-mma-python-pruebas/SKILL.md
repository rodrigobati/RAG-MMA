---
name: rag-mma-python-pruebas
description: Crear o revisar pruebas del servicio vectorial Python de RAG-MMA separando contrato, inferencia e integración con Java. Usar para regresiones, elección de dobles del modelo o validación del servicio sin descargas innecesarias.
---

# Pruebas del servicio vectorial

Leer [AGENTS.md](../../../AGENTS.md), `servicio.py`, requisitos y Dockerfile en `backend/rag/servicios/servicio-vectores/`. La imagen usa Python 3.11. Comprobar el intérprete y las dependencias efectivas al registrar una ejecución; una comprobación en otro Python no acredita compatibilidad completa con la imagen.

## Infraestructura disponible

No hay una suite Python propia, configuración de pytest ni dependencias de pruebas declaradas. `PruebaClienteVectoresSemanticos` es una prueba Java con el cliente HTTP simulado; no ejecuta FastAPI ni el modelo. El comando `node scripts/ia/validar-cambio.mjs --completo` todavía no selecciona pruebas Python.

Para cambios únicamente documentales o de skills, comprobar formato, rutas y metadatos sin importar el servicio ni instalar sus dependencias. Para una comprobación mínima de sintaxis del archivo, desde el directorio del servicio:

```text
python -c "import ast,pathlib; ast.parse(pathlib.Path('servicio.py').read_text(encoding='utf-8'))"
```

Esto no carga el modelo, compila dependencias ni prueba solicitudes HTTP. `servicio.py` construye el modelo al importarse: no usar una importación como comprobación inocua de sintaxis.

## Elegir el nivel de evidencia

| Nivel | Qué puede demostrar |
| --- | --- |
| Validación y procesamiento con modelo sustituto | Entradas aceptadas/rechazadas, cantidad, orden, parámetros enviados y errores definidos. |
| API FastAPI con modelo sustituido | Ruta, método, JSON, esquema y estados HTTP reales de la aplicación bajo prueba. |
| Modelo real aislado | Dimensión, valores, normalización, truncamiento y comportamiento de la configuración utilizada. |
| Integración Java/Python | Serialización, transporte y manejo de resultados o fallos entre ambos componentes. |

Al incorporar pruebas, elegir herramientas compatibles y documentar las dependencias de desarrollo necesarias. La [guía de pruebas de FastAPI](https://fastapi.tiangolo.com/tutorial/testing/) utiliza `TestClient` y requiere HTTPX. Comprobar las versiones junto con FastAPI/Starlette; no copiar comandos de otra configuración ni declarar pytest disponible antes de incorporarlo.

## Aislar el modelo

Con la estructura actual, sustituir el constructor del modelo antes de la primera importación del módulo si se necesita evitar su carga real. Cambiar solamente `modelo` después de importar ya deja pasar los efectos de inicialización. Si el pedido incluye separar carga y aplicación, se puede diseñar una fábrica o dependencia sustituible; `dependency_overrides` requiere una dependencia que la aplicación realmente utilice.

Usar resultados deterministas y con la forma esperada, incluida la conversión `.tolist()` cuando se ejerza ese recorrido. Probar varios textos distinguibles para detectar cambios de orden; cubrir listas vacías según contrato, entradas inválidas, límites y fallo de inferencia. Para una validación nueva, agregar salidas incompletas, dimensiones incorrectas y números no finitos pertinentes.

Reservar las pruebas con pesos reales para una ejecución identificada, con modelo/revisión, entorno y posibles descargas conocidos. Comparar propiedades numéricas con tolerancias justificadas; no usar igualdad exacta de todos los componentes como requisito universal. La calidad de recuperación en MMA necesita además la evaluación del RAG.

Registrar comando, casos, resultado y límites. Si también cambia Java, ejecutar su verificación. Diferenciar pruebas escritas, realmente ejecutadas y pendientes; incorporar esta skill no crea la suite ni cierra IMP-09 o IMP-10 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md).
