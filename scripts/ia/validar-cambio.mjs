import { comandosDePruebas, ejecutarComprobaciones, verificarCambio } from './comprobaciones.mjs';

const opciones = process.argv.slice(2);
const conocidas = new Set(['--staged', '--completo', '--json']);
if (opciones.some(opcion => !conocidas.has(opcion)) || (opciones.includes('--completo') && (opciones.includes('--staged') || opciones.includes('--json')))) {
  console.error('Uso: node scripts/ia/validar-cambio.mjs [--staged | --completo] [--json]');
  console.error('Las comprobaciones completas usan el árbol de trabajo; no se presentan como pruebas del índice de Git.');
  console.error('--json se utiliza únicamente con comprobaciones rápidas.');
  process.exitCode = 2;
} else {
  try {
    const resultado = verificarCambio({ staged: opciones.includes('--staged') });
    if (opciones.includes('--json')) console.log(JSON.stringify(resultado));
    else {
      console.log(`Comprobaciones rápidas (${resultado.modo}): ${resultado.archivos.length} archivos.`);
      for (const error of resultado.errores) console.error(error);
      console.log(resultado.correcto ? 'Comprobaciones rápidas correctas.' : 'Se encontraron problemas.');
    }
    if (!resultado.correcto) process.exitCode = 1;
    else if (opciones.includes('--completo')) {
      const comandos = comandosDePruebas(resultado.archivos);
      const pruebas = ejecutarComprobaciones(comandos);
      if (!pruebas.correcto) { console.error(`${pruebas.fallo}: ${pruebas.detalle}`); process.exitCode = 1; }
      else console.log(`Comprobaciones adicionales ejecutadas: ${comandos.length}. Esto no evalúa la calidad semántica del RAG.`);
    }
  } catch (error) { console.error(`No se pudo validar: ${error.message}`); process.exitCode = 1; }
}
