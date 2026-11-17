import fs from 'node:fs';
import { raizProyecto, verificarCambio } from './comprobaciones.mjs';
import { problemaComando, problemaParche } from './politicas.mjs';

try {
  const entrada = JSON.parse(fs.readFileSync(0, 'utf8'));
  const evento = entrada.hook_event_name;
  let salida = {};
  if (evento === 'SessionStart') {
    salida = { hookSpecificOutput: { hookEventName: evento, additionalContext:
      'Proyecto activo: RAG-MMA. Consultar AGENTS.md y documentacion/FLUJO_DE_TRABAJO_IA.md. Hay skills locales para desarrollar, revisar y evaluar el RAG. Cargar solo el contexto pertinente. Los controles rápidos no sustituyen pruebas del comportamiento ni revisión humana.' } };
  } else if (evento === 'PreToolUse') {
    const parametros = entrada.tool_input || {};
    const comando = parametros.command ?? parametros.cmd ?? parametros.input ?? parametros.patch;
    if (typeof comando === 'string') {
      const motivo = entrada.tool_name === 'Bash'
        ? problemaComando(comando)
        : ['apply_patch', 'Edit', 'Write'].includes(entrada.tool_name)
          ? problemaParche(comando, entrada.cwd || raizProyecto, raizProyecto) : null;
      if (motivo) salida = { hookSpecificOutput: { hookEventName: evento, permissionDecision: 'deny', permissionDecisionReason: motivo } };
    }
  } else if (evento === 'Stop') {
    const resultado = verificarCambio();
    // Informar sin forzar otro turno: puede haber trabajo previo del usuario fuera del alcance del agente.
    salida = { systemMessage: resultado.correcto
      ? `RAG-MMA: controles rápidos correctos sobre ${resultado.archivos.length} archivos. No se ejecutaron pruebas Java/frontend desde este hook.`
      : `RAG-MMA: revisar controles rápidos sin ampliar el alcance de la tarea: ${resultado.errores.slice(0, 5).join(' | ')}` };
  }
  process.stdout.write(`${JSON.stringify(salida)}\n`);
} catch (error) {
  console.error(`No se pudo ejecutar el hook de RAG-MMA: ${error.message}`);
  process.exitCode = 1;
}
