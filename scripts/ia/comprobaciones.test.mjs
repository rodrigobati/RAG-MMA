import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import test from 'node:test';
import { comandosDePruebas, contieneRuta, ejecutarGit, problemaArchivo, raizProyecto, verificarCambio } from './comprobaciones.mjs';
import { activarHooks } from './instalar-hooks.mjs';
import { problemaComando, problemaParche } from './politicas.mjs';

function escribir(raiz, nombre, contenido) {
  const destino = path.join(raiz, nombre);
  fs.mkdirSync(path.dirname(destino), { recursive: true });
  fs.writeFileSync(destino, contenido);
}

function repositorioTemporal(t) {
  const raiz = fs.mkdtempSync(path.join(os.tmpdir(), 'rag-mma-ia-'));
  t.after(() => {
    // Eliminar únicamente la carpeta exacta devuelta por mkdtemp, dentro del temporal del sistema.
    assert.equal(path.dirname(raiz), path.resolve(os.tmpdir()));
    assert.ok(path.basename(raiz).startsWith('rag-mma-ia-'));
    fs.rmSync(raiz, { recursive: true, force: true });
  });
  ejecutarGit(raiz, ['init', '--quiet']);
  ejecutarGit(raiz, ['config', '--local', 'user.name', 'Pruebas RAG-MMA']);
  ejecutarGit(raiz, ['config', '--local', 'user.email', 'pruebas@example.invalid']);
  escribir(raiz, 'inicio.txt', 'Base de pruebas aislada.\n');
  ejecutarGit(raiz, ['add', 'inicio.txt']);
  ejecutarGit(raiz, ['-c', 'core.hooksPath=.git/sin-hooks', '-c', 'commit.gpgsign=false', 'commit', '--quiet', '-m', 'Base temporal']);
  return raiz;
}

function copiarControles(raiz) {
  fs.cpSync(path.join(raizProyecto, 'scripts/ia'), path.join(raiz, 'scripts/ia'), { recursive: true });
  fs.cpSync(path.join(raizProyecto, '.githooks'), path.join(raiz, '.githooks'), { recursive: true });
}

function hook(raiz, entrada, cwd = raiz) {
  return spawnSync(process.execPath, [path.join(raiz, 'scripts/ia/codex-hook.mjs')], {
    cwd, input: typeof entrada === 'string' ? entrada : JSON.stringify(entrada), encoding: 'utf8', windowsHide: true,
  });
}

test('reconoce comandos destructivos directos, opciones globales y cadenas', () => {
  for (const comando of [
    'docker compose down -v', 'docker compose -f "otra carpeta/compose.yml" down --volumes',
    'docker --context local compose down -v', 'docker-compose down --volumes=true',
    '& "C:\\Program Files\\Docker\\docker.exe" compose down -v',
    'docker volume rm datos', 'docker volume prune', 'docker system prune --volumes',
    'git reset --hard HEAD', 'git -C "otra carpeta" reset --hard', 'git -c a=b reset --hard',
    'git clean -fd', 'git clean --force', 'git push --force-with-lease',
    'git status && git reset --hard', 'git status; git clean -fd',
  ]) assert.ok(problemaComando(comando), comando);
});

test('permite tareas normales y texto citado que describe comandos', () => {
  for (const comando of [
    'docker compose down', 'docker compose config --quiet', 'git status --short',
    'git clean -n', 'git push origin main', 'mvn verify', 'npm run typecheck',
    'Write-Host "git reset --hard; docker compose down -v"',
    'echo "docker volume rm datos"', 'git grep -- --hard reset',
    'docker run imagen compose down -v /datos',
  ]) assert.equal(problemaComando(comando), null, comando);
});

test('limita parches, movimientos y metadatos, permitiendo subcarpetas', t => {
  const raiz = repositorioTemporal(t);
  const sub = path.join(raiz, 'backend');
  fs.mkdirSync(sub);
  assert.equal(problemaParche('*** Add File: archivo.md', sub, raiz), null);
  for (const nombre of ['../otra-copia/archivo.md', path.join(path.dirname(raiz), 'externo.md'), '.git/config']) {
    assert.ok(problemaParche(`*** Add File: ${nombre}`, raiz, raiz), nombre);
  }
  assert.ok(problemaParche('*** Update File: valido.md\n*** Move to: ../externo.md', raiz, raiz));
  assert.equal(contieneRuta(raiz, `${raiz}-otra`), false);
});

test('un enlace del sistema no permite sacar un parche del repositorio', t => {
  const raiz = repositorioTemporal(t);
  const enlace = path.join(raiz, 'enlace');
  fs.symlinkSync(os.tmpdir(), enlace, process.platform === 'win32' ? 'junction' : 'dir');
  assert.ok(problemaParche('*** Add File: enlace/fuera.md', raiz, raiz));
});

test('reconoce configuración privada y permite plantillas', () => {
  assert.ok(problemaArchivo('backend/.env', 'TOKEN=ejemplo'));
  assert.ok(problemaArchivo('.env.production', 'TOKEN=ejemplo'));
  assert.equal(problemaArchivo('.env.example', 'TOKEN='), null);
  assert.equal(problemaArchivo('.env.template', 'TOKEN='), null);
  const cabecera = ['-----BEGIN ', 'PRIVATE KEY-----'].join('');
  assert.ok(problemaArchivo('secreto.pem', cabecera));
});

test('el control staged lee el índice y el rápido lee el árbol de trabajo', t => {
  const raiz = repositorioTemporal(t);
  escribir(raiz, 'config.json', '{"valido": true}\n');
  ejecutarGit(raiz, ['add', 'config.json']);
  escribir(raiz, 'config.json', '{invalido');
  assert.equal(verificarCambio({ raiz, staged: true }).correcto, true);
  assert.equal(verificarCambio({ raiz }).correcto, false);
  ejecutarGit(raiz, ['add', 'config.json']);
  escribir(raiz, 'config.json', '{}\n');
  assert.equal(verificarCambio({ raiz, staged: true }).correcto, false);
  assert.equal(verificarCambio({ raiz }).correcto, true);
});

test('detecta sintaxis, enlaces y bloques rotos sin revelar contenido sensible', t => {
  const raiz = repositorioTemporal(t);
  escribir(raiz, 'datos.json', '{"token":"valor-confidencial",}');
  escribir(raiz, 'script.mjs', 'export const = ;');
  escribir(raiz, 'guia.md', '[Falta](ausente.md)\n\n```js\nconst a = 1;\n');
  const informe = verificarCambio({ raiz });
  assert.equal(informe.correcto, false);
  for (const patron of ['JSON inválido', 'sintaxis JavaScript', 'enlace local inexistente', 'sin cerrar']) {
    assert.ok(informe.errores.some(error => error.includes(patron)), patron);
  }
  assert.ok(!JSON.stringify(informe).includes('valor-confidencial'));
});

test('enlaces a archivos y directorios preparados se verifican contra el índice', t => {
  const raiz = repositorioTemporal(t);
  escribir(raiz, 'docs/archivo.md', '# Documento\n');
  escribir(raiz, 'guia.md', '[Archivo](docs/archivo.md) y [Carpeta](docs/)\n');
  ejecutarGit(raiz, ['add', 'docs', 'guia.md']);
  assert.equal(verificarCambio({ raiz, staged: true }).correcto, true);
  ejecutarGit(raiz, ['rm', '--cached', 'docs/archivo.md']);
  assert.equal(verificarCambio({ raiz, staged: true }).correcto, false);
});

test('selecciona pruebas según las áreas cambiadas sin iniciar servicios', () => {
  assert.deepEqual(comandosDePruebas(['documentacion/guia.md']), []);
  assert.deepEqual(comandosDePruebas(['backend/Java/src/A.java']).map(c => c.argumentos), [['verify']]);
  assert.deepEqual(comandosDePruebas(['frontend/src/a.tsx']).map(c => c.argumentos), [['run', 'typecheck'], ['run', 'lint'], ['run', 'build']]);
  assert.equal(comandosDePruebas(['scripts/ia/politicas.mjs']).length, 1);
});

test('instalación local idempotente y protección de hooks existentes', t => {
  const raiz = repositorioTemporal(t);
  copiarControles(raiz);
  escribir(raiz, '.git/hooks/pre-commit', '#!/bin/sh\nexit 0\n');
  assert.throws(() => activarHooks(raiz), /Ya existe un pre-commit/);
  fs.unlinkSync(path.join(raiz, '.git/hooks/pre-commit'));
  ejecutarGit(raiz, ['config', '--local', 'core.hooksPath', 'hooks-anteriores']);
  assert.throws(() => activarHooks(raiz), /Ya existe otro core.hooksPath/);
  ejecutarGit(raiz, ['config', '--local', '--unset', 'core.hooksPath']);
  activarHooks(raiz);
  activarHooks(raiz);
  assert.equal(ejecutarGit(raiz, ['config', '--local', '--get', 'core.hooksPath']).trim(), '.githooks');
});

test('un commit real en un repositorio temporal falla o pasa según el índice', t => {
  const raiz = repositorioTemporal(t);
  copiarControles(raiz);
  activarHooks(raiz);
  escribir(raiz, 'config.json', '{invalido');
  ejecutarGit(raiz, ['add', 'config.json']);
  escribir(raiz, 'config.json', '{}\n');
  const commit = () => ejecutarGit(raiz, ['-c', 'commit.gpgsign=false', 'commit', '--quiet', '-m', 'Validación temporal']);
  assert.throws(commit, /JSON inválido/);
  ejecutarGit(raiz, ['add', 'config.json']);
  assert.doesNotThrow(commit);
});

test('protocolo de hooks: contexto, denegación, permiso implícito e informe no bloqueante', t => {
  const raiz = repositorioTemporal(t);
  copiarControles(raiz);
  const inicio = hook(raiz, { hook_event_name: 'SessionStart' });
  assert.equal(inicio.status, 0, inicio.stderr);
  assert.ok(JSON.parse(inicio.stdout).hookSpecificOutput.additionalContext.includes('RAG-MMA'));
  const negar = hook(raiz, { hook_event_name: 'PreToolUse', tool_name: 'Bash', tool_input: { command: 'docker compose down -v' } });
  assert.equal(JSON.parse(negar.stdout).hookSpecificOutput.permissionDecision, 'deny');
  const permitir = hook(raiz, { hook_event_name: 'PreToolUse', tool_name: 'Bash', tool_input: { command: 'git status' } });
  assert.deepEqual(JSON.parse(permitir.stdout), {});
  const parche = hook(raiz, { cwd: raiz, hook_event_name: 'PreToolUse', tool_name: 'apply_patch', tool_input: { command: '*** Add File: ../fuera.md' } });
  assert.equal(JSON.parse(parche.stdout).hookSpecificOutput.permissionDecision, 'deny');
  const fin = hook(raiz, { hook_event_name: 'Stop' });
  assert.equal(fin.status, 0, fin.stderr);
  assert.equal(JSON.parse(fin.stdout).decision, undefined);
  assert.ok(JSON.parse(fin.stdout).systemMessage);
  assert.notEqual(hook(raiz, '{invalido').status, 0);
});

test('el comando configurado encuentra el hook desde una ruta con espacios y una subcarpeta', t => {
  const raiz = repositorioTemporal(t);
  copiarControles(raiz);
  const configuracion = JSON.parse(fs.readFileSync(path.join(raizProyecto, '.codex/hooks.json'), 'utf8'));
  const comando = configuracion.hooks.SessionStart[0].hooks[0].command;
  const cwd = path.join(raiz, 'subcarpeta con espacios', 'anidada');
  fs.mkdirSync(cwd, { recursive: true });
  const resultado = spawnSync(process.platform === 'win32' ? 'powershell.exe' : '/bin/sh',
    process.platform === 'win32' ? ['-NoProfile', '-NonInteractive', '-Command', comando] : ['-c', comando],
    { cwd, input: JSON.stringify({ hook_event_name: 'SessionStart', cwd }), encoding: 'utf8', windowsHide: true });
  assert.equal(resultado.status, 0, resultado.stderr);
  assert.ok(JSON.parse(resultado.stdout).hookSpecificOutput.additionalContext);
});
