import fs from 'node:fs';
import path from 'node:path';
import { contieneRuta } from './comprobaciones.mjs';

// Reconoce comandos directos, comillas y separadores habituales. No interpreta un lenguaje de shell completo.
export function segmentarComando(texto) {
  const segmentos = [];
  let tokens = [], token = '', comilla = null;
  const terminarToken = () => { if (token) { tokens.push(token); token = ''; } };
  const terminarSegmento = () => { terminarToken(); if (tokens.length) segmentos.push(tokens); tokens = []; };
  for (let i = 0; i < texto.length; i++) {
    const caracter = texto[i];
    if (comilla) {
      if (caracter === comilla) comilla = null;
      else token += caracter;
    } else if (caracter === '"' || caracter === "'") comilla = caracter;
    else if (';|&\r\n'.includes(caracter)) terminarSegmento();
    else if (/\s/.test(caracter)) terminarToken();
    else token += caracter;
  }
  terminarSegmento();
  return segmentos;
}

function sinOpcionesGlobales(argumentos, conValor) {
  let indice = 0;
  while (indice < argumentos.length && argumentos[indice].startsWith('-')) {
    const opcion = argumentos[indice++];
    if (conValor.includes(opcion)) indice++;
  }
  return argumentos.slice(indice);
}

export function problemaComando(comando) {
  for (const tokens of segmentarComando(comando)) {
    const programa = tokens[0].replaceAll('\\', '/').split('/').at(-1).toLowerCase().replace(/\.exe$/, '');
    let argumentos = tokens.slice(1).map(token => token.toLowerCase());
    if (programa === 'git') argumentos = sinOpcionesGlobales(argumentos, ['-c', '--git-dir', '--work-tree', '--namespace', '--config-env']);
    if (programa === 'docker') argumentos = sinOpcionesGlobales(argumentos, ['--context', '-c', '--host', '-h', '--config', '--log-level', '-l', '--tlscacert', '--tlscert', '--tlskey']);
    if (programa === 'docker-compose' || (programa === 'docker' && argumentos[0] === 'compose')) {
      const compose = sinOpcionesGlobales(programa === 'docker' ? argumentos.slice(1) : argumentos,
        ['-f', '--file', '-p', '--project-name', '--profile', '--project-directory', '--env-file', '--parallel']);
      if (compose[0] === 'down' && compose.some(token => token === '-v' || /^--volumes(?:=true)?$/.test(token))) {
        return 'La eliminación de volúmenes requiere un procedimiento explícito de respaldo y revisión humana; no es una comprobación rutinaria.';
      }
    }
    const volumenes = argumentos.some(token => token === '-v' || /^--volumes(?:=true)?$/.test(token));
    if (programa === 'docker' && ((argumentos[0] === 'volume' && ['rm', 'prune'].includes(argumentos[1]))
      || (argumentos[0] === 'system' && argumentos[1] === 'prune' && volumenes))) return 'Se detectó una eliminación de volúmenes persistentes.';
    if (programa === 'git' && argumentos[0] === 'reset' && argumentos.includes('--hard')) return 'Se detectó git reset --hard; puede descartar cambios previos.';
    if (programa === 'git' && argumentos[0] === 'clean' && argumentos.some(token => token === '--force' || /^-[a-z]*f[a-z]*$/.test(token))) return 'Se detectó git clean forzado; puede borrar archivos del usuario.';
    if (programa === 'git' && argumentos[0] === 'push' && argumentos.some(token => token === '-f' || token.startsWith('--force'))) return 'Se detectó una publicación forzada. Requiere una revisión de alcance específica.';
  }
  return null;
}

export function problemaParche(parche, cwd, raiz) {
  const raizReal = fs.realpathSync(raiz);
  for (const coincidencia of parche.matchAll(/^\*\*\* (?:Add File|Update File|Delete File|Move to): (.+)$/gm)) {
    const nombre = coincidencia[1].trim();
    let destino = path.resolve(cwd, nombre);
    if (!contieneRuta(raiz, destino)) return 'El parche modifica un archivo fuera de RAG-MMA. Revisar el proyecto y alcance de la tarea.';
    let ancestro = destino;
    while (!fs.existsSync(ancestro)) {
      const padre = path.dirname(ancestro);
      if (padre === ancestro) break;
      ancestro = padre;
    }
    if (fs.existsSync(ancestro)) destino = path.resolve(fs.realpathSync(ancestro), path.relative(ancestro, destino));
    if (!contieneRuta(raizReal, destino)) return 'El destino del parche atraviesa un enlace fuera del proyecto.';
    const relativa = path.relative(raizReal, destino).replaceAll('\\', '/');
    if (relativa === '.git' || relativa.startsWith('.git/')) return 'No modificar metadatos internos de Git mediante parches.';
  }
  return null;
}
