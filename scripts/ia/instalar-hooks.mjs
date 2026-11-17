import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { ejecutarGit, raizProyecto } from './comprobaciones.mjs';

export function activarHooks(raiz = raizProyecto) {
  const configuracion = ejecutarGit(raiz, ['config', '--list', '--null']);
  const registro = configuracion.split('\0').findLast(valor => valor.split('\n')[0].toLowerCase() === 'core.hookspath');
  const actual = registro ? registro.slice(registro.indexOf('\n') + 1) : '';
  if (actual && path.resolve(raiz, actual) !== path.join(raiz, '.githooks')) {
    throw new Error('Ya existe otro core.hooksPath. Integrar los controles manualmente; no se reemplazó.');
  }
  const directorioDefault = ejecutarGit(raiz, ['rev-parse', '--git-path', 'hooks']).trim();
  const previo = path.resolve(raiz, directorioDefault, 'pre-commit');
  if (!actual && fs.existsSync(previo)) throw new Error('Ya existe un pre-commit local; no se reemplazó.');
  const nuevo = path.join(raiz, '.githooks/pre-commit');
  if (!fs.existsSync(nuevo)) throw new Error('Falta .githooks/pre-commit.');
  if (process.platform !== 'win32') fs.chmodSync(nuevo, 0o755);
  ejecutarGit(raiz, ['config', '--local', 'core.hooksPath', '.githooks']);
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    activarHooks();
    console.log('Activado pre-commit únicamente en este repositorio. No se modificó configuración global ni se agregaron archivos al índice.');
  } catch (error) { console.error(error.message); process.exitCode = 1; }
}
