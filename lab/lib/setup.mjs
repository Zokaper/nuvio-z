// Gets the lab ready: private backend, our session function, the fake servers, the agent and the app build.
import { spawn, execFileSync } from 'node:child_process'; import fs from 'node:fs'; import path from 'node:path'; import { HOME, get, sleep, until } from './client.mjs';
const here = path.resolve(import.meta.dirname, '..'), trees = path.resolve(here, '../..'), root = process.env.LAB_ROOT || (path.basename(trees) === '.claude-worktrees' ? path.dirname(trees) : trees);
export const BACKEND = process.env.LAB_BACKEND || path.join(root, 'nuvio-z-backend'), DESKTOP = process.env.LAB_DESKTOP || [path.join(trees, 'sync-desktop'), path.join(root, 'nuviozdesktop')].find(fs.existsSync);
const run = (f, a, o = {}) => execFileSync(f, a, { stdio: 'pipe', maxBuffer: 1e8, ...o }).toString(), git = (...a) => run('git', ['-C', DESKTOP, ...a]).trim();
const ok = async f => { try { return !!(await f()); } catch { return false; } }, back = (f, a, log, o = {}) => { const fd = fs.openSync(`${HOME}/${log}`, 'w'); spawn(f, a, { detached: true, windowsHide: true, stdio: ['ignore', fd, fd], ...o }).unref(); };
const jdk = () => process.env.LAB_JDK || fs.readdirSync(`${process.env.USERPROFILE}/.gradle/jdks`).filter(d => /jetbrains.*25/.test(d)).map(d => `${process.env.USERPROFILE}/.gradle/jdks/${d}`).find(d => fs.existsSync(`${d}/bin/javac.exe`));
function agent() {
  const src = `${here}/agent/src/lab`, files = fs.readdirSync(src).map(f => `${src}/${f}`), jar = `${HOME}/agent.jar`; if (fs.existsSync(jar) && files.every(f => fs.statSync(f).mtimeMs < fs.statSync(jar).mtimeMs)) return;
  console.log('compiling the agent'); fs.rmSync(`${HOME}/classes`, { recursive: true, force: true }); run(`${jdk()}/bin/javac.exe`, ['-d', `${HOME}/classes`, ...files]); run(`${jdk()}/bin/jar.exe`, ['cfm', jar, `${here}/agent/MANIFEST.MF`, '-C', `${HOME}/classes`, '.']);
}
export async function up() {
  for (const f of ['A.mkv', 'B.mkv', 'CH.mkv', 'CUT.mkv']) if (!fs.existsSync(`${HOME}/media/${f}`)) throw new Error(`missing test film ${HOME}/media/${f}`);
  agent(); // Whole constants of the build, and what they become: the two servers, and the start-with-Windows key so no test touches the real one.
  fs.writeFileSync(`${HOME}/swaps.txt`, [['https://api.nuvio.tv', 'http://127.0.0.1:18400'], ['https://api.zokaper.cc', 'http://127.0.0.1:18401'], ['Software\\Microsoft\\Windows\\CurrentVersion\\Run', 'Software\\NuvioLab\\Run']].map(l => l.join('\t')).join('\n'));
  fs.writeFileSync(`${HOME}/functions.env`, 'NUVIO_OFFICIAL_URL=http://host.docker.internal:18400\nNUVIO_OFFICIAL_ANON_KEY=lab\n');
  if (!await ok(() => run('docker', ['info']))) { console.log('starting Docker'); back('C:/Program Files/Docker/Docker/Docker Desktop.exe', [], 'docker.log'); await until('Docker', () => ok(() => run('docker', ['info'])), { t: 180000, every: 3000 }); }
  if (!await ok(() => run('docker', ['exec', 'supabase_db_nuvio-z-backend', 'pg_isready']))) { console.log('starting the private backend'); run('supabase', ['start'], { cwd: BACKEND, shell: true }); }
  // The local keys only; the door in server.mjs uses them.
  if (!fs.existsSync(`${HOME}/supabase.json`)) { const t = run('supabase', ['status', '-o', 'json'], { cwd: BACKEND, shell: true }); fs.writeFileSync(`${HOME}/supabase.json`, t.slice(t.indexOf('{'))); }
  const session = async () => (await fetch('http://127.0.0.1:54321/functions/v1/z-session', { method: 'OPTIONS' })).status < 500;
  if (!await ok(session)) { console.log('starting our session function'); back('supabase', ['functions', 'serve', '--no-verify-jwt', '--env-file', `"${HOME}/functions.env"`], 'functions.log', { cwd: BACKEND, shell: true }); await until('the session function', () => ok(session), { t: 90000, every: 1500 }); }
  if (!await ok(() => get('http://127.0.0.1:18200/seen'))) { console.log('starting the fake servers'); back(process.execPath, [`${here}/lib/server.mjs`], 'server.log', { env: { ...process.env, LAB_HOME: HOME } }); await until('the fake servers', () => ok(() => get('http://127.0.0.1:18200/seen')), { t: 15000 }); }
  console.log('the lab is up: http://127.0.0.1:18200/');
}
/** Builds the desktop app as it is now in DESKTOP and keeps the build that was there as the old one, to compare with. */
export function build(keep) {
  const at = { commit: git('rev-parse', '--short', 'HEAD'), branch: git('rev-parse', '--abbrev-ref', 'HEAD'), changes: changes(), when: new Date().toString().slice(0, 21) }; console.log(`building ${DESKTOP} (${at.commit})`);
  execFileSync(path.join(DESKTOP, 'gradlew.bat'), [':composeApp:createReleaseDistributable', '--max-workers=6', '-Dorg.gradle.jvmargs=-Xmx3584M', '-Pkotlin.daemon.jvmargs=-Xmx6144M', '--console=plain', '-q'], { cwd: DESKTOP, shell: true, stdio: 'inherit', env: { ...process.env, JAVA_HOME: jdk() } });
  const made = path.join(DESKTOP, 'composeApp/build/compose/binaries/main-release/app/Nuvio Z Debug'); if (!fs.existsSync(made)) throw new Error('the build made no app');
  if (keep !== '--keep-old' && fs.existsSync(`${HOME}/build`)) { fs.rmSync(`${HOME}/base`, { recursive: true, force: true }); fs.renameSync(`${HOME}/build`, `${HOME}/base`); }
  fs.rmSync(`${HOME}/build`, { recursive: true, force: true }); fs.cpSync(made, `${HOME}/build/Nuvio Z Debug`, { recursive: true }); fs.writeFileSync(`${HOME}/build/from.json`, JSON.stringify(at)); console.log(`ready: ${built()}`);
}
const changes = () => run('git', ['-C', DESKTOP, 'diff', 'HEAD', '--', 'composeApp/src', 'native']).trim(), from = () => { try { return JSON.parse(fs.readFileSync(`${HOME}/build/from.json`)); } catch { return null; } };
export const built = () => { const f = from(); return f ? `the build of ${f.branch} ${f.commit}${f.changes ? ' plus unsaved changes' : ''}, ${f.when}` : 'a build of unknown origin'; };
/** Testing yesterday's build and calling today's code good is the easiest mistake to make here. */
export function stale() { const f = from(); if (!f) return 'the lab does not know which code its build is from. Run: node lab.mjs build'; const c = git('rev-parse', '--short', 'HEAD'), code = f.commit === c || !run('git', ['-C', DESKTOP, 'diff', '--name-only', f.commit, 'HEAD', '--', 'composeApp/src', 'native']).trim(); return code && f.changes === changes() ? null : `the code has changed since the build (${f.commit}, now ${c}). Run: node lab.mjs build`; }
