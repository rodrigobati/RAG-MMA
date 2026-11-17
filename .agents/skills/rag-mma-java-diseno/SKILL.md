---
name: rag-mma-java-diseno
description: Diseñar o refactorizar clases, modelos y algoritmos Java de RAG-MMA aplicando encapsulación, composición y los criterios del libro incorporado. Usar al separar motivos de cambio o evaluar un patrón de diseño concreto.
---

# Diseño y refactorización de Java

Leer [AGENTS.md](../../../AGENTS.md) y los apartados pertinentes de [Criterios de diseño](../../../documentacion/CRITERIOS_DE_DISENO.md). Ese documento conserva la referencia y las páginas verificadas de *Head First Design Patterns*, segunda edición. Comprobar la versión Java en `backend/Java/pom.xml` antes de usar APIs del lenguaje.

## Identificar el problema

Localizar el motivo de cambio: interpretar una pregunta, segmentar texto, adaptar un proveedor, coordinar persistencia o presentar un resultado. Describir qué comportamiento se conserva y cuál se quiere corregir. Leer las pruebas que ejercitan el recorrido real, además de los métodos auxiliares.

En RAG-MMA, `ServicioIngesta` contiene un método `fragmentar` y un recorrido de segmentación dentro de la ingesta. Si se trabaja esa separación, hacer que producción y pruebas utilicen la misma implementación y conservar procedencia, posiciones y solapamiento. Mover un método o agregar una interfaz no demuestra por sí solo esa unificación.

## Elegir una solución

- Separar responsabilidades por sus motivos de cambio, manteniendo colaboradores con contratos comprensibles. Favorecer composición cuando permita cambiar un comportamiento sin duplicar el flujo completo.
- Para una variación concreta, comparar la solución directa con un contrato intercambiable. Evaluar Strategy para algoritmos alternativos; un `switch` con tres recorridos estables puede seguir siendo suficiente.
- Considerar Adapter al traducir contratos de proveedores; Facade al ofrecer un caso de uso claro; Decorator si una responsabilidad adicional reutilizable necesita conservar la interfaz. Explicitar el problema que resuelve el patrón elegido.
- Para el ciclo de ingesta, empezar por resultados y transiciones observables. Evaluar State cuando los comportamientos por estado lo justifiquen. Ningún patrón aporta automáticamente atomicidad entre PostgreSQL y Qdrant.
- Conservar las fábricas de alias según su responsabilidad actual. Su nombre no demuestra que implementen Factory Method o Abstract Factory.

## Modelos y mutabilidad

Revisar constructores, builders, normalización y métodos de actualización que puedan crear o modificar el objeto. Conservar nulos como ausencia de información cuando ese sea el contrato; cero y falso son datos válidos. Para un defecto de invariantes, comprobar todas las entradas afectadas en lugar de validar únicamente el camino nuevo.

Elegir records para valores con semántica apropiada, considerando sus componentes mutables. `FragmentoVectorizado` copia el arreglo recibido y también el devuelto por su accesor; conservar esa protección cuando se modifique el modelo. `Luchador` es una entidad JPA con serialización por campos: revisar persistencia y JSON antes de cambiar accesores, anotaciones, igualdad o representación.

## Ejecutar y verificar

Hacer extracciones pequeñas sobre el comportamiento solicitado y revisar sus consumidores. Para corregir un defecto, agregar una regresión observable; para una refactorización, conservar los resultados y las alternativas relevantes. Usar instancias reales para valores y validadores, conforme a la configuración de Mockito del proyecto.

Ejecutar `mvn verify` desde `backend/Java/` cuando cambie código. Informar qué responsabilidad quedó aislada, cómo se usa en producción y qué evidencia respalda la conservación o corrección del comportamiento. Las prioridades IMP-03 e IMP-06 del [plan](../../../documentacion/PLAN_DE_IMPLEMENTACION.md) orientan tareas pendientes; cargarlas no autoriza implementar todo el plan.
