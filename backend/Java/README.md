# API Java del sistema RAG

La aplicación Spring Boot se organiza en paquetes con responsabilidades explícitas:

- `dominio`: entidad central `Luchador`, sin contratos propios de proveedores externos.
- `aplicacion`: casos de uso, modelos internos y puertos orientados a comportamiento.
- `presentacion`: controladores y adaptación de solicitudes HTTP.
- `infraestructura`: adaptadores concretos para Qdrant, Ollama y el servicio de vectores.
- `repositorio`: acceso a la persistencia relacional mediante JPA.
- `configuracion`: propiedades tipadas, ensamblado HTTP, parámetros de ingesta y política CORS de Spring.
- `error`: excepciones y tratamiento uniforme de errores.
- `dto`: modelos de entrada y salida del límite público.

La aplicación depende de los puertos `ModeloLenguaje`, `GeneradorVectores` y `AlmacenDocumental`. `ClienteOllama`, `ClienteVectoresSemanticos` y `ClienteQdrant` son los adaptadores concretos que traducen los contratos externos a modelos independientes de los proveedores.

La clase principal es `com.rag.AplicacionRag` y la configuración se encuentra en `src/main/resources/application.yml`.

`PropiedadesRag` agrupa las opciones de Qdrant, Ollama, el servicio de vectores, los tiempos HTTP, la ingesta y los orígenes web permitidos. Las variables de entorno declaradas en `application.yml` permiten cambiar esos valores sin recompilar la aplicación.

Para ejecutar desde esta carpeta:

```powershell
mvn spring-boot:run
```
