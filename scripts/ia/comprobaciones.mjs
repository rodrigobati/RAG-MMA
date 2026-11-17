import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

export const raizProyecto = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');

export function ejecutarGit(raiz, argumentos, opciones = {}) {
  const resultado = spawnSync('git', ['-c', `safe.directory=${raiz.replaceAll('\\', '/')}`, ...argumentos], {
    cwd: raiz, encoding: 'utf8', windowsHide: true, maxBuffer: 16 * 1024 * 1024, ...opciones,
  });
  if (resultado.error || resultado.status !== 0) {
    throw new Error(resultado.error?.message || resultado.stderr.trim() || `Git terminó con ${resultado.status}`);
  }
  return resultado.stdout;
}

export function contieneRuta(raiz, destino) {
  const relativa = path.relative(path.resolve(raiz), path.resolve(destino));
  return relativa === '' || (!relativa.startsWith(`..${path.sep}`) && relativa !== '..' && !path.isAbsolute(relativa));
}

export function problemaArchivo(nombre, contenido) {
  const base = path.posix.basename(nombre.replaceAll('\\', '/'));
  if ((base === '.env' || base.startsWith('.env.')) && !['.env.example', '.env.template'].includes(base)) {
    return 'No versionar configuración .env real; usar una plantilla sin credenciales.';
  }
  if (/-----BEGIN (?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY-----/.test(contenido)) {
    return 'Se detectó una cabecera de clave privada. Revisar el archivo antes de versionarlo.';
  }
  return null;
}

function archivosCambiados(raiz, staged) {
  const grupos = staged
    ? [ejecutarGit(raiz, ['diff', '--cached', '--name-only', '--diff-filter=ACMR', '-z'])]
    : [ejecutarGit(raiz, ['diff', 'HEAD', '--name-only', '--diff-filter=ACMR', '-z']),
      ejecutarGit(raiz, ['ls-files', '--others', '--exclude-standard', '-z'])];
  return [...new Set(grupos.flatMap(grupo => grupo.split('\0').filter(Boolean)))].sort();
}

function leerArchivo(raiz, nombre, staged) {
  return staged ? ejecutarGit(raiz, ['show', `:${nombre}`]) : fs.readFileSync(path.join(raiz, nombre), 'utf8');
}

function verificarMarkdown(raiz, nombre, contenido, staged, errores) {
  let cerco = null;
  for (const [indice, linea] of contenido.split(/\r?\n/).entries()) {
    if (/[\t ]+$/.test(linea)) errores.push(`${nombre}:${indice + 1}: espacios al final de línea.`);
    const coincidencia = /^ {0,3}(`{3,}|~{3,})/.exec(linea);
    if (coincidencia) {
      const marca = coincidencia[1];
      if (!cerco) cerco = marca;
      else if (marca[0] === cerco[0] && marca.length >= cerco.length) cerco = null;
      continue;
    }
    if (cerco) continue;
    for (const enlace of linea.matchAll(/\]\(([^)]+)\)/g)) {
      const destino = enlace[1].replace(/^<|>$/g, '').split('#')[0];
      if (!destino || /^(?:[a-z][a-z0-9+.-]*:|#)/i.test(destino)) continue;
      let resuelta;
      try { resuelta = path.resolve(raiz, path.dirname(nombre), decodeURIComponent(destino)); }
      catch { errores.push(`${nombre}:${indice + 1}: URL local inválida.`); continue; }
      if (!contieneRuta(raiz, resuelta)) continue; // Puede ser una fuente local fuera del repo; requiere revisión humana.
      const relativa = path.relative(raiz, resuelta).replaceAll('\\', '/');
      let existe = fs.existsSync(resuelta);
      if (staged) {
        try { ejecutarGit(raiz, ['cat-file', '-e', `:${relativa}`]); existe = true; }
        catch {
          // El índice conserva archivos, no entradas para directorios.
          existe = ejecutarGit(raiz, ['ls-files', '--cached', '-z', '--', `${relativa}/`]).length > 0;
        }
      }
      if (!existe) errores.push(`${nombre}:${indice + 1}: enlace local inexistente: ${destino}`);
    }
  }
  if (cerco) errores.push(`${nombre}: bloque de código Markdown sin cerrar.`);
}

export function verificarCambio({ raiz = raizProyecto, staged = false } = {}) {
  const errores = [];
  const archivos = archivosCambiados(raiz, staged);
  const comprobaciones = ['diff de Git', 'archivos sensibles', 'JSON', 'sintaxis JavaScript', 'Markdown'];
  const diff = spawnSync('git', ['-c', `safe.directory=${raiz.replaceAll('\\', '/')}`, 'diff',
    ...(staged ? ['--cached'] : ['HEAD']), '--check'], { cwd: raiz, encoding: 'utf8', windowsHide: true });
  if (diff.error || diff.status !== 0) errores.push(diff.error?.message || diff.stdout.trim() || diff.stderr.trim());

  for (const nombre of archivos) {
    const destino = path.resolve(raiz, nombre);
    if (!contieneRuta(raiz, destino)) { errores.push(`${nombre}: ruta fuera del repositorio.`); continue; }
    if (!staged && (!fs.existsSync(destino) || !fs.statSync(destino).isFile())) continue;
    const extension = path.extname(nombre).toLowerCase();
    if (['.pdf', '.png', '.jpg', '.jpeg', '.gif', '.webp', '.ico', '.odt', '.docx', '.zip'].includes(extension)) continue;
    let contenido;
    try { contenido = leerArchivo(raiz, nombre, staged); }
    catch (error) { errores.push(`${nombre}: ${error.message}`); continue; }
    const problema = problemaArchivo(nombre, contenido);
    if (problema) errores.push(`${nombre}: ${problema}`);
    if (contenido.includes('\uFFFD')) errores.push(`${nombre}: carácter de reemplazo Unicode; revisar codificación.`);
    if (extension === '.json') {
      try { JSON.parse(contenido); }
      catch { errores.push(`${nombre}: JSON inválido; revisar su sintaxis.`); }
    }
    if (['.mjs', '.js', '.cjs'].includes(extension)) {
      const resultado = spawnSync(process.execPath, ['--check', '--input-type', extension === '.cjs' ? 'commonjs' : 'module'], {
        input: contenido, encoding: 'utf8', windowsHide: true,
      });
      if (resultado.status !== 0 || resultado.error) errores.push(`${nombre}: sintaxis JavaScript inválida.`);
    }
    if (extension === '.md') verificarMarkdown(raiz, nombre, contenido, staged, errores);
  }
  return { correcto: errores.length === 0, modo: staged ? 'staged' : 'trabajo', archivos, comprobaciones, errores };
}

export function comandosDePruebas(archivos, raiz = raizProyecto) {
  const comandos = [];
  if (archivos.some(nombre => nombre.startsWith('backend/Java/'))) {
    comandos.push({ nombre: 'Java: pruebas y cobertura', ejecutable: 'mvn', argumentos: ['verify'], cwd: path.join(raiz, 'backend/Java') });
  }
  if (archivos.some(nombre => nombre.startsWith('frontend/'))) {
    for (const tarea of ['typecheck', 'lint', 'build']) comandos.push({ nombre: `Frontend: ${tarea}`, ejecutable: 'npm', argumentos: ['run', tarea], cwd: path.join(raiz, 'frontend') });
  }
  if (archivos.some(nombre => nombre.startsWith('scripts/ia/'))) {
    comandos.push({ nombre: 'Controles de IA: pruebas', ejecutable: process.execPath, argumentos: ['--test', 'scripts/ia/comprobaciones.test.mjs'], cwd: raiz });
  }
  return comandos;
}

export function ejecutarComprobaciones(comandos) {
  for (const comando of comandos) {
    console.log(`\n${comando.nombre}`);
    // Windows necesita cmd.exe para los lanzadores .cmd de Maven y npm. La lista de comandos es interna y fija.
    const necesitaCmd = process.platform === 'win32' && ['mvn', 'npm'].includes(comando.ejecutable);
    const resultado = spawnSync(necesitaCmd ? 'cmd.exe' : comando.ejecutable,
      necesitaCmd ? ['/d', '/s', '/c', `${comando.ejecutable}.cmd ${comando.argumentos.join(' ')}`] : comando.argumentos,
      { cwd: comando.cwd, stdio: 'inherit', windowsHide: true });
    if (resultado.error || resultado.status !== 0) return { correcto: false, fallo: comando.nombre, detalle: resultado.error?.message || `Código ${resultado.status}` };
  }
  return { correcto: true };
}
