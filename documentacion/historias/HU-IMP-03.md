# HU-IMP-03: interpretar límites y comparaciones independientes

Estado: pendiente de implementación y validación. Relación: IMP-03 del [plan](../PLAN_DE_IMPLEMENTACION.md).

## Necesidad

Como persona que consulta perfiles, quiero que cada filtro temporal y numérico se aplique al atributo indicado para obtener los luchadores que realmente cumplen la pregunta.

## Criterios de aceptación

- «Nacidos antes de 1990» selecciona fechas anteriores al 1 de enero de 1990; excluye todo 1990.
- «Nacidos después de 1990» selecciona fechas desde el 1 de enero de 1991; excluye todo 1990. Esta interpretación por años deberá mantenerse explícita en la documentación de consultas.
- «Más de 20 victorias y menos de 5 derrotas» aplica `victorias > 20` y `derrotas < 5` de forma independiente; no reutiliza el primer número para ambos campos.
- Probar las fronteras exactas, las fechas y los atributos ausentes, y perfiles que cumplen solamente uno de los criterios.
- En consultas combinadas, un filtro interpretado sin coincidencias conserva el resultado vacío; no habilita una búsqueda documental sobre todos los luchadores.

## Alcance técnico

Revisar `ServicioConsultasEstructuradas`, `RepositorioLuchadores` y sus pruebas. Revisar clasificación y orquestación solamente en lo que afecte estos criterios. Conservar los alias y contratos HTTP vigentes. No agregar nuevos filtros como parte incidental de la corrección.

## Verificación y revisión

Crear regresiones que fallen con los defectos descritos en el plan y cubran casos límite. Ejecutar `mvn verify` en `backend/Java/`. Los mocks pueden comprobar argumentos; si se modifica una consulta JPA, comprobar también su semántica con persistencia real o declarar esa validación pendiente.

Revisar el diff y registrar aquí la evidencia al implementar. Esta historia describe el comportamiento esperado; no corrige el código ni demuestra que los casos ya pasen.
