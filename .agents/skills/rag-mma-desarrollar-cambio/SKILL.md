---
name: rag-mma-desarrollar-cambio
description: Implementar funcionalidades, correcciones o refactorizaciones acotadas en RAG-MMA, siguiendo sus contratos y verificando el comportamiento afectado. Usar ante pedidos de cambios en el sistema.
---

# Desarrollar un cambio en RAG-MMA

Leer [AGENTS.md](../../../AGENTS.md) y el estado Git desde la raíz del repositorio. Identificar cambios previos antes de editar.

Traducir el pedido en comportamiento observable y criterios de aceptación. Para tareas que lo ameriten, usar la [plantilla de historia](../../../documentacion/plantillas/HISTORIA_DE_USUARIO.md) y vincular el ID del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md). Un ajuste pequeño no necesita una historia nueva ni una aprobación adicional.

Cargar solamente los componentes pertinentes y sus pruebas. Consultar los criterios de diseño al modificar responsabilidades; la bibliografía de RAG al cambiar indexación, recuperación o evaluación. No implementar otros pendientes como efecto lateral.

Antes de cambiar un contrato, seguir sus consumidores: controlador, DTO, modelos internos, adaptadores, cliente y tipos TypeScript. Conservar identidad documental, procedencia de citas y la diferencia entre filtro no interpretado y filtro sin coincidencias. Si el cambio busca corregir un defecto de estos flujos, especificar y probar el nuevo comportamiento.

Implementar la solución más simple que satisfaga el pedido. Mantener proveedores detrás de sus puertos; introducir patrones solamente si resuelven una variación concreta. Para defectos funcionales, agregar una regresión que habría fallado con el comportamiento anterior.

Ejecutar `node scripts/ia/validar-cambio.mjs` desde la raíz. Usar los comandos de validación de AGENTS.md según el área; `--completo` selecciona Java, frontend y controles de IA entre los archivos cambiados. Los cambios Python requieren comprobaciones específicas; consultar el [flujo](../../../documentacion/FLUJO_DE_TRABAJO_IA.md). No instalar dependencias ni iniciar servicios por una revisión documental.

Revisar el diff y entregar el resultado, comandos efectivamente ejecutados, fallos y limitaciones. Relacionar cada criterio con su evidencia. Las pruebas unitarias y la cobertura no demuestran calidad semántica del RAG. No marcar una historia terminada si falta su aceptación.
