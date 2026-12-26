// Gets the lab ready: private backend, our session function, the fake servers, the agent and the app build.
import { spawn, execFileSync } from 'node:child_process'; import { createHash } from 'node:crypto'; import fs from 'node:fs'; import os from 'node:os'; import path from 'node:path'; import { HOME, get, sleep, until } from './client.mjs'; import { LANE, port } from './lane.mjs';
const here = path.resolve(import.meta.dirname, '..'), trees = path.resolve(here, '../..'), root = process.env.LAB_ROOT || (path.basename(trees) === '.claude-worktrees' ? path.dirname(trees) : trees);
export const BACKEND = process.env.LAB_BACKEND || path.join(root, 'nuvio-z-backend'), DESKTOP = process.env.LAB_DESKTOP || [path.join(trees, 'sync-desktop'), path.join(root, 'nuviozdesktop')].find(fs.existsSync);
const run = (f, a, o = {}) => execFileSync(f, a, { stdio: 'pipe', maxBuffer: 1e8, ...o }).toString(), git = (...a) => run('git', ['-C', DESKTOP, ...a]).trim();
const ok = async f => { try { return !!(await f()); } catch { return false; } }, back = (f, a, log, o = {}) => { const fd = fs.openSync(`${HOME}/${log}`, 'w'); spawn(f, a, { detached: true, windowsHide: true, stdio: ['ignore', fd, fd], ...o }).unref(); };
const jdk = () => process.env.LAB_JDK || fs.readdirSync(`${process.env.USERPROFILE}/.gradle/jdks`).filter(d => /jetbrains.*25/.test(d)).map(d => `${process.env.USERPROFILE}/.gradle/jdks/${d}`).find(d => fs.existsSync(`${d}/bin/javac.exe`));
function agent() {
  const src = `${here}/agent/src/lab`, files = fs.readdirSync(src).map(f => `${src}/${f}`), jar = `${HOME}/agent.jar`, now = createHash('sha1').update(files.map(f => fs.readFileSync(f, 'utf8').replaceAll('\r', '')).join()).digest('hex'), was = `${HOME}/agent.sha1`;
  if (fs.existsSync(jar) && fs.existsSync(was) && fs.readFileSync(was, 'utf8') === now) return;
  console.log('compiling the agent'); fs.rmSync(`${HOME}/classes`, { recursive: true, force: true }); run(`${jdk()}/bin/javac.exe`, ['-d', `${HOME}/classes`, ...files]); run(`${jdk()}/bin/jar.exe`, ['cfm', jar, `${here}/agent/MANIFEST.MF`, '-C', `${HOME}/classes`, '.']); fs.writeFileSync(was, now);
}
export async function up(lanes = [LANE]) {
  for (const f of ['A.mkv', 'B.mkv', 'CH.mkv', 'CUT.mkv']) if (!fs.existsSync(`${HOME}/media/${f}`)) throw new Error(`missing test film ${HOME}/media/${f}`);
  agent(); // Whole constants of the build, and what they become: the two servers, and the start-with-Windows key so no test touches the real one.
  fs.writeFileSync(`${HOME}/swaps.txt`, [['https://api.nuvio.tv', 'http://127.0.0.1:18400'], ['https://api.zokaper.cc', 'http://127.0.0.1:18401'], ['https://api.trakt.tv', 'http://127.0.0.1:18400'], ['Software\\Microsoft\\Windows\\CurrentVersion\\Run', 'Software\\NuvioLab\\Run']].map(l => l.join('\t')).join('\n'));
  fs.writeFileSync(`${HOME}/functions.env`, 'NUVIO_OFFICIAL_URL=http://host.docker.internal:18400\nNUVIO_OFFICIAL_ANON_KEY=lab\n');
  if (!await ok(() => run('docker', ['info']))) { console.log('starting Docker'); back('C:/Program Files/Docker/Docker/Docker Desktop.exe', [], 'docker.log'); await until('Docker', () => ok(() => run('docker', ['info'])), { t: 180000, every: 3000 }); }
  if (!await ok(() => run('docker', ['exec', 'supabase_db_nuvio-z-backend', 'pg_isready']))) { console.log('starting the private backend'); run('supabase', ['start'], { cwd: BACKEND, shell: true }); }
  // The local keys only; the door in server.mjs uses them.
  if (!fs.existsSync(`${HOME}/supabase.json`)) { const t = run('supabase', ['status', '-o', 'json'], { cwd: BACKEND, shell: true }); fs.writeFileSync(`${HOME}/supabase.json`, t.slice(t.indexOf('{'))); }
  const session = async () => (await fetch('http://127.0.0.1:54321/functions/v1/z-session', { method: 'OPTIONS' })).status < 500;
  if (!await ok(session)) { console.log('starting our session function'); back('supabase', ['functions', 'serve', '--no-verify-jwt', '--env-file', `"${HOME}/functions.env"`], 'functions.log', { cwd: BACKEND, shell: true }); await until('the session function', () => ok(session), { t: 90000, every: 1500 }); }
  for (const lane of new Set([0, ...lanes])) await servers(lane); // the first lane always: our backend checks sign-ins there
  console.log(`the lab is up: ${[...new Set(lanes)].map(l => `http://127.0.0.1:${port(18200, l)}/`).join(' ')}`);
}
/** The fake servers of one lane, started again when their code has changed since. */
async function servers(lane) {
  const at = `http://127.0.0.1:${port(18200, lane)}`, about = () => get(at + '/about', 3000).catch(() => null), code = createHash('sha1').update(['server', 'line', 'sources', 'accounts', 'knobs', 'lane', 'trakt'].map(f => fs.readFileSync(`${here}/lib/${f}.mjs`, 'utf8').replaceAll('\r', '')).join()).digest('hex');
  if ((await about())?.code === code) return;
  console.log(run(process.execPath, [`${here}/lib/line.check.mjs`]).toString().trim()); // stops here when a line damages what it carries
  run('powershell', ['-NoProfile', '-Command', `Get-NetTCPConnection -LocalPort ${port(18200, lane)} -State Listen -ErrorAction SilentlyContinue | % { Get-CimInstance Win32_Process -Filter "ProcessId=$($_.OwningProcess)" } | ? { $_.CommandLine -match 'lab.lib.server\.mjs' } | % { Stop-Process -Id $_.ProcessId -Force }; exit 0`]); await sleep(500);
  console.log(`starting the fake servers${lane ? ` of lane ${lane}` : ''}`); const env = { ...process.env, LAB_HOME: HOME, LAB_LANE: String(lane) }; delete env.LAB_DEVICE;
  back(process.execPath, [`${here}/lib/server.mjs`], `server${lane || ''}.log`, { env }); await until('the fake servers', async () => (await about())?.code === code, { t: 15000 });
}
/** As much memory as there is to spare: with less than 14 GB free the full size makes Windows run out, and the build is stopped. */
const memory = () => { const small = os.freemem() < 14 * 2 ** 30; if (small) console.log('little memory free: a smaller, slower build'); return small ? ['--max-workers=2', '-Dorg.gradle.jvmargs=-Xmx2304M', '-Pkotlin.daemon.jvmargs=-Xmx4096M'] : ['--max-workers=6', '-Dorg.gradle.jvmargs=-Xmx3584M', '-Pkotlin.daemon.jvmargs=-Xmx6144M']; };
/** The Kotlin compiler outlives its build by two hours with 6 GB, and then the tests have no memory. Only one started since `t0`, whose own build is gone. */
function closeCompiler(t0) {
  run('powershell', ['-NoProfile', '-Command', `$t=[DateTimeOffset]::FromUnixTimeMilliseconds(${t0}).LocalDateTime; Get-CimInstance Win32_Process -Filter "Name='java.exe'" | ? { $_.CommandLine -match 'KotlinCompileDaemon' -and $_.CreationDate -ge $t -and -not (Get-Process -Id $_.ParentProcessId -ErrorAction SilentlyContinue) } | % { Stop-Process -Id $_.ProcessId -Force }; exit 0`]);
}
/** The phone app from the last commit of MOBILE: same code, but it talks to the lab and installs next to the real one. */
export function buildPhone() {
  const t0 = Date.now();
  const main = process.env.LAB_MOBILE || path.resolve(here, '..'), tree = path.join(path.dirname(main), 'lab-mobile'), g = (...a) => run('git', ['-C', main, ...a]).trim(), commit = g('rev-parse', 'HEAD'), TRAKT = 'composeApp/src/commonMain/kotlin/com/nuvio/app/features/trakt';
  if (!fs.existsSync(tree)) g('worktree', 'add', '--detach', tree, commit); else { run('git', ['-C', tree, 'checkout', '-q', '--', 'androidApp/build.gradle.kts', TRAKT]); run('git', ['-C', tree, 'checkout', '-q', '--detach', commit]); }
  fs.writeFileSync(path.join(tree, 'local.properties'), [`sdk.dir=${process.env.LOCALAPPDATA.replaceAll('\\', '/')}/Android/Sdk`, 'NUVIO_SUPABASE_URL=http://127.0.0.1:18400', 'NUVIO_SUPABASE_ANON_KEY=lab', 'NUVIO_Z_BACKEND_URL=http://127.0.0.1:18401', 'NUVIO_Z_SUPABASE_PUBLISHABLE_KEY=lab', 'TRAKT_CLIENT_ID=lab', 'TRAKT_CLIENT_SECRET=lab', 'TRAKT_REDIRECT_URI=nuvio://auth/trakt'].join('\n'));
  const f = path.join(tree, 'androidApp/build.gradle.kts'), t = fs.readFileSync(f, 'utf8'); if (!t.includes('"com.nuvio.app.z.debug"')) throw new Error('the app id moved in androidApp/build.gradle.kts'); fs.writeFileSync(f, t.replace('applicationId.set("com.nuvio.app.z.debug")', 'applicationId.set("com.nuvio.app.z.lab")'));
  // Trakt's address is written in the source, so it is changed there: this build must never reach the real one.
  let n = 0; for (const f of fs.readdirSync(path.join(tree, TRAKT), { recursive: true }).filter(f => f.endsWith('.kt'))) { const at = path.join(tree, TRAKT, f), t = fs.readFileSync(at, 'utf8'); const u = t.replaceAll('https://api.trakt.tv', 'http://127.0.0.1:18400').replaceAll('https://trakt.tv/oauth/authorize', 'http://127.0.0.1:18400/oauth/authorize'); if (u !== t) { fs.writeFileSync(at, u); n++; } } if (!n) throw new Error('the Trakt address moved');
  execFileSync('.\\gradlew.bat', [':androidApp:assembleFullDebug', ...memory(), '--no-daemon', '--console=plain', '-q'], { cwd: tree, shell: true, stdio: 'inherit', env: { ...process.env, JAVA_HOME: 'C:/Program Files/Android/Android Studio/jbr', ANDROID_HOME: `${process.env.LOCALAPPDATA}/Android/Sdk` } }); closeCompiler(t0);
  const out = path.join(tree, 'androidApp/build/outputs/apk/full/debug'), apk = fs.readdirSync(out).find(f => f.endsWith('.apk')); fs.mkdirSync(`${HOME}/phone`, { recursive: true }); fs.copyFileSync(path.join(out, apk), `${HOME}/phone/nuvio-lab.apk`); fs.writeFileSync(`${HOME}/phone/from.json`, JSON.stringify({ commit: commit.slice(0, 9) })); console.log(`phone build ready: ${commit.slice(0, 9)}`);
}
/** Builds the desktop app as it is now in DESKTOP and keeps the build that was there as the old one, to compare with. */
export function build(keep) {
  const t0 = Date.now();
  const at = { commit: git('rev-parse', '--short', 'HEAD'), branch: git('rev-parse', '--abbrev-ref', 'HEAD'), changes: changes(), when: new Date().toString().slice(0, 21) }; console.log(`building ${DESKTOP} (${at.commit})`);
  // Without a key the app hides Trakt. This one is made up and only our stand-in accepts it; the file goes back as it was.
  const keys = path.join(DESKTOP, 'local.properties'), was = fs.readFileSync(keys); if (!/^TRAKT_CLIENT_ID=./m.test(was)) fs.appendFileSync(keys, '\nTRAKT_CLIENT_ID=lab\nTRAKT_CLIENT_SECRET=lab\n');
  try { execFileSync('.\\gradlew.bat', [':composeApp:createReleaseDistributable', ...memory(), '--no-daemon', '--console=plain', '-q'], { cwd: DESKTOP, shell: true, stdio: 'inherit', env: { ...process.env, JAVA_HOME: jdk(), NUVIO_DESKTOP_DEBUG_CHANNEL: 'true' } }); } finally { fs.writeFileSync(keys, was); closeCompiler(t0); }
  const made = path.join(DESKTOP, 'composeApp/build/compose/binaries/main-release/app/Nuvio Z Debug'); if (!fs.existsSync(made)) throw new Error('the build made no app');
  if (keep !== '--keep-old' && fs.existsSync(`${HOME}/build`)) { fs.rmSync(`${HOME}/base`, { recursive: true, force: true }); fs.renameSync(`${HOME}/build`, `${HOME}/base`); }
  fs.rmSync(`${HOME}/build`, { recursive: true, force: true }); fs.cpSync(made, `${HOME}/build/Nuvio Z Debug`, { recursive: true }); fs.writeFileSync(`${HOME}/build/from.json`, JSON.stringify(at)); console.log(`ready: ${built()}`);
}
const changes = () => run('git', ['-C', DESKTOP, 'diff', 'HEAD', '--', 'composeApp/src', 'native']).trim(), from = () => { try { return JSON.parse(fs.readFileSync(`${HOME}/build/from.json`)); } catch { return null; } };
export const built = () => { const f = from(); return f ? `the build of ${f.branch} ${f.commit}${f.changes ? ' plus unsaved changes' : ''}, ${f.when}` : 'a build of unknown origin'; };
/** Testing yesterday's build and calling today's code good is the easiest mistake to make here. */
export function stale() { const f = from(); if (!f) return 'the lab does not know which code its build is from. Run: node lab.mjs build'; const c = git('rev-parse', '--short', 'HEAD'), code = f.commit === c || !run('git', ['-C', DESKTOP, 'diff', '--name-only', f.commit, 'HEAD', '--', 'composeApp/src', 'native']).trim(); return code && f.changes === changes() ? null : `the code has changed since the build (${f.commit}, now ${c}). Run: node lab.mjs build`; }
/** Has the phones' code changed since this commit? */
export function stalePhone(commit) { const main = process.env.LAB_MOBILE || path.resolve(here, '..'); try { return !!run('git', ['-C', main, 'diff', '--name-only', commit, '--', 'composeApp/src', 'androidApp/src', 'iosApp']).trim(); } catch { return true; } }
