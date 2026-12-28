#!/usr/bin/env node
// The published Debug app on the real servers, with the debug account: real sources, real debrid, real sync. For a tester who uses it
// like a person (REAL.md). Nothing here is faked and nothing can be broken on purpose; that is what lab.mjs is for.
import fs from 'node:fs'; import path from 'node:path'; import { spawn, execFileSync } from 'node:child_process';
import { Client, HOME, get, sleep, until } from './lib/client.mjs'; import { Phone, devices } from './lib/phone.mjs'; import { IPhone, bridge, installed, helper } from './lib/iphone.mjs';
const AT = `${HOME}/real`, DEBUG = 'com.nuvio.app.z.debug', [on, cmd, ...rest] = process.argv.slice(2), run = (f, a, o = {}) => execFileSync(f, a, { stdio: 'pipe', maxBuffer: 1e8, ...o }).toString();
const leave = async code => { await sleep(300); process.exit(code); };
/** Never pressed by a tester: what ends the session, replaces the build, or cannot be taken back on a real account. */
const NEVER = /^(update|update now|install|sign out|log out|delete account|delete profile|remove friend|unfriend|block|reset sign-in data)$/i, OTHERS = /@?\b(zokaper|big z)\b/i;
const no = m => Object.assign(new Error(m), { final: true }); // final: no use in looking again
const guard = n => { for (const w of [n?.name, n?.desc]) if (NEVER.test((w || '').trim())) throw no(`"${w}" is off limits on the real account`); else if (OTHERS.test(w || '')) throw no(`"${w}" is a real person: leave them alone`); return n; };
const guarded = C => class extends C {
  /** Looked at before it is pressed. */
  async click(what, o = {}) { const pick = typeof what === 'function' ? what : null; if (!pick) guard({ name: what instanceof RegExp ? '' : what }); return super.click(pick ? l => guard(pick(l)) : what, { t: 15000, scroll: false, ...o }); }
  async find(what, o) { const n = await super.find(what, o); return this.looking ? n : guard(n); }
  async has(what, o) { this.looking = true; try { return !!(await this.find(what, o)); } finally { this.looking = false; } }
  /** A spot, as a part of the screen: tap 0.5 0.9 is the middle, near the bottom. Off limits when something forbidden is there. */
  async tap01(fx, fy) { const [W, H, X = 0, Y = 0] = await this.size(), x = X + W * +fx, y = Y + H * +fy; const under = (await this.tree().catch(() => [])).filter(n => n.cw > 0 && n.st?.includes('showing') && x >= n.x && x <= n.x + n.cw && y >= n.y && y <= n.y + n.ch && n.cw * n.ch < W * H * 0.2); under.forEach(guard); await this.at01(Math.round(x), Math.round(y)); this.note(`tapped at ${fx} ${fy}`); await sleep(800); }
};
class RealWindows extends guarded(Client) {
  constructor() { super(0, 'windows'); this.dir = `${AT}/windows`; this.api = 'http://127.0.0.1:18590'; }
  async start() {
    const exe = `${AT}/app/Nuvio Z Debug/Nuvio Z Debug.exe`; if (!fs.existsSync(exe)) throw new Error('no app yet: node real.mjs windows get'); for (const d of ['Roaming', 'Local', 'prefs']) fs.mkdirSync(`${this.dir}/${d}`, { recursive: true });
    if (await this.alive()) return this; // its own folder, so the maintainer's installed app and its account are never touched; only the start-with-Windows key is pointed elsewhere
    fs.writeFileSync(`${this.dir}/swaps.txt`, 'Software\\Microsoft\\Windows\\CurrentVersion\\Run\tSoftware\\NuvioLab\\Run');
    const env = { ...process.env, APPDATA: path.resolve(this.dir, 'Roaming'), LOCALAPPDATA: path.resolve(this.dir, 'Local'), NUVIO_LAB_PORT: '18590', NUVIO_LAB_PREFS: `${this.dir}/prefs`, NUVIO_LAB_SWAPS: `${this.dir}/swaps.txt`, WEBVIEW2_USER_DATA_FOLDER: path.resolve(this.dir, 'WebView2'), WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS: '--remote-debugging-port=18690 --remote-allow-origins=*',
      JAVA_TOOL_OPTIONS: `-javaagent:${HOME}/agent.jar -Djava.util.prefs.PreferencesFactory=lab.FilePreferencesFactory` };
    this.proc = spawn(exe, [], { env, cwd: this.dir, detached: true, stdio: 'ignore' }); this.proc.unref(); fs.writeFileSync(`${this.dir}/pid`, String(this.proc.pid));
    await until('the window', async () => (await this.agent('/windows')).length, { t: 60000 }); await sleep(500); await this.agent('/place?x=60&y=60&cw=1280&ch=800'); return this;
  }
  /** Asking about the player also silences it: it plays through the maintainer's speakers, and its mute button lasts until it closes. */
  async player() { const p = await super.player(); if (p) { p.muted = await this.page(`(()=>{if(state.volumeLevel!==0)send('volumeChangeTemporary',0);return true})()`).catch(() => false); } return p; }
  async size() { const w = (await this.agent('/windows'))[0]; return [w.cw, w.ch, w.x, w.y]; }
  async at01(x, y) { await this.agent(`/click?b=1&w=0&x=${x}&y=${y}`); }
  async scroll(way = 'down') { const [W, H, X, Y] = await this.size(); await this.agent(`/wheel?w=0&x=${Math.round(X + W * 0.6)}&y=${Math.round(Y + H * 0.6)}&n=${way === 'up' ? -5 : 5}`); await sleep(500); }
  // The player is a web page of its own, on another port than the lab's.
  async ask(expr) {
    const l = (await get('http://127.0.0.1:18690/json', 3000).catch(() => [])).filter(t => /controls\.html/.test(t.url)); if (!l.length) return null;
    return new Promise((ok, no) => { const w = new WebSocket(l[0].webSocketDebuggerUrl), to = setTimeout(() => { w.close(); no(new Error('player page did not answer')); }, 4000);
      w.onopen = () => w.send(JSON.stringify({ id: 1, method: 'Runtime.evaluate', params: { expression: expr, returnByValue: true } })); w.onerror = () => { clearTimeout(to); no(new Error('player page gone')); };
      w.onmessage = e => { clearTimeout(to); w.close(); const r = JSON.parse(e.data).result; !r ? no(new Error('player page is changing')) : r.exceptionDetails ? no(new Error(r.exceptionDetails.exception?.description)) : ok(r.result?.value ?? true); }; });
  }
  /** The player's own words and buttons, and one of them pressed. */
  async inPlayer() { return this.page(`JSON.stringify([...document.querySelectorAll('button,[role=button],[role=option],[role=menuitem],[role=tab],input,li,[onclick]')].filter(e=>e.getClientRects().length).map(e=>(e.getAttribute('aria-label')||e.title||e.innerText||e.id||'').trim().replace(/\\s+/g,' ').slice(0,90)).filter(Boolean))`); }
  async press(what) { guard({ name: String(what) }); const is = what instanceof RegExp ? `(s=>${what}.test(s))` : `(s=>s===${JSON.stringify(what)})`; const r = await this.page(`(()=>{const f=${is},e=[...document.querySelectorAll('button,[role=button],[role=option],[role=menuitem],[role=tab],li,[onclick]')].find(e=>e.getClientRects().length&&f((e.getAttribute('aria-label')||e.title||e.innerText||e.id||'').trim().replace(/\\s+/g,' ')));if(!e)return'';e.click();return'pressed'})()`); if (r !== 'pressed') throw new Error(`no "${what}" in the player`); await sleep(700); return r; }
}
class RealAndroid extends guarded(Phone) {
  constructor() { const d = devices().find(d => !d.emulator); if (!d) throw new Error('the S20+ is not connected'); super(0, 'android', d); this.app = DEBUG; this.dir = `${AT}/android`; }
  async start() { if (/mDreamingLockscreen=true|isKeyguardShowing=true/.test(this.sh('dumpsys window'))) throw new Error('the phone is locked: only the maintainer can unlock it'); this.sh(`input keyevent KEYCODE_WAKEUP; monkey -p ${this.app} -c android.intent.category.LAUNCHER 1`); await until('the app', async () => (await this.texts()).length, { t: 60000, every: 1000 }); return this; }
  async size() { return this.sh('dumpsys window displays').match(/ cur=(\d+)x(\d+)/).slice(1).map(Number); }
  /** The app's own small menus are windows without its name ("PopupWindow:..."); then the app that has the focus counts. */
  front() { const w = this.sh('dumpsys window'), at = re => w.match(re)?.[0] || '', focus = at(/mCurrentFocus=.*/); if (!focus.includes(this.app) && !(focus.includes('PopupWindow:') && at(/mFocusedApp=.*/).includes(this.app))) throw new Error('another app is in front: nothing was pressed. `open` brings Nuvio Z Debug back'); }
  async click(...a) { this.front(); return super.click(...a); }
  async at01(x, y) { this.front(); this.sh(`input tap ${x} ${y}`); }
  async scroll(way = 'down') { this.front(); const [W, H] = await this.size(), [a, b] = way === 'up' ? [0.35, 0.7] : [0.7, 0.35]; this.sh(`input swipe ${W >> 1} ${Math.round(H * a)} ${W >> 1} ${Math.round(H * b)} 700`); await sleep(700); }
  async net(up) { this.note(up ? 'internet back' : 'internet cut'); this.sh(`cmd connectivity set-chain3-enabled ${!up}; cmd connectivity set-package-networking-enabled ${up} ${this.app}${up ? " || true" : ""}`); }
  stop() { this.sh(`cmd connectivity set-package-networking-enabled true ${this.app}; cmd connectivity set-chain3-enabled false; am force-stop ${this.app}`); }
}
class RealIPhone extends guarded(IPhone) {
  constructor() { super(0, 'iphone'); this.dir = `${AT}/iphone`; }
  async start() { return this.begin(DEBUG, `${AT}/iphone.session.json`); }
  attach() { return super.attach(`${AT}/iphone.session.json`); }
  async size() { const s = await this.screen(); return [s.width, s.height]; }
  async at01(x, y) { await this.tap(x, y); }
  async scroll(way = 'down') { const [W, H] = await this.size(); await this.slide(W, H, H * (way === 'up' ? -0.3 : 0.3)); }
  async net() { throw new Error('the internet of the iPhone cannot be cut from here'); }
}
const make = () => on === 'windows' ? new RealWindows() : on === 'android' ? new RealAndroid() : on === 'iphone' ? new RealIPhone() : null;
/** The newest published Debug build, onto the device. An app that is there keeps its sign-in. */
async function fetchBuild() {
  const repo = on === 'windows' ? 'Zokaper/nuviozdesktop' : 'Zokaper/nuvio-z', what = { windows: '*Windows-x64*.msi', android: '*.apk', iphone: '*.ipa' }[on], tag = JSON.parse(run('gh', ['release', 'list', '-R', repo, '-L', '20', '--json', 'tagName'])).map(r => r.tagName).filter(t => t.startsWith('debug-v')).sort((a, b) => +b.split('.').pop() - +a.split('.').pop())[0], given = rest[0], to = `${AT}/get/${on}-${tag}`; // `get <file>`: a build GitHub has made but not published yet, for want of a Mac
  if (!given && !fs.existsSync(to)) { console.log(`downloading ${tag}`); fs.mkdirSync(`${to}.part`, { recursive: true }); run('gh', ['release', 'download', tag, '-R', repo, '-p', what, '-D', `${to}.part`, '--clobber']); fs.renameSync(`${to}.part`, to); }
  const file = given ? path.resolve(given) : path.resolve(to, fs.readdirSync(to)[0]), label = given ? path.basename(file) : tag;
  if (on === 'windows') { if (await make().alive()) throw new Error('close it first'); fs.rmSync(`${AT}/app`, { recursive: true, force: true }); run('powershell', ['-NoProfile', '-Command', `exit (Start-Process msiexec -ArgumentList '/a','"${file}"','/qn','TARGETDIR="${path.resolve(AT, 'app')}"' -Wait -PassThru).ExitCode`]); }
  else if (on === 'android') make().adb('install', '-r', file); else console.log(bridge(installed()[DEBUG] ? 'again' : 'install', file));
  fs.writeFileSync(`${AT}/${on}.txt`, label); console.log(`${on}: ${label}`);
}
if (!['windows', 'android', 'iphone'].includes(on) || !cmd) { console.log('node real.mjs <windows|android|iphone> get | open | close | texts | click "Library" | type "words" "~Search" (~ : part of the words is enough) | tap 0.5 0.9 | scroll down|up | shot C:/full/path.png | player | send toggle | inPlayer | press "Subtitles" | key ESCAPE | errors      REAL.md explains it'); await leave(on ? 1 : 0); }
fs.mkdirSync(AT, { recursive: true });
try {
  if (cmd === 'get') await fetchBuild();
  else if (cmd === 'open') { if (on === 'iphone' && !rest.includes('--dnd')) throw new Error('is Do Not Disturb on? Ask the maintainer, then: open --dnd'); await make().start(); console.log('open'); }
  else {
    const c = make().attach(), name = { tap: 'tap01' }[cmd] || cmd;
    if (cmd === 'close') c.stop();
    else if (cmd === 'errors') console.log(c.log.split('\n').filter(l => /\b(error|exception|fatal|failed)\b/i.test(l) && !/token|apikey|authorization/i.test(l)).slice(-(+rest[0] || 25)).map(l => l.slice(0, 300)).join('\n'));
    else { if (!['texts', 'click', 'type', 'tap01', 'scroll', 'shot', 'player', 'send', 'inPlayer', 'press', 'key', 'net', 'back'].includes(name)) throw new Error(`no command "${cmd}"`); if (cmd === 'texts') c.looking = true; const v = await c[name](...rest.map(a => a === 'true' ? true : a === 'false' ? false : /^~./.test(a) ? new RegExp(a.slice(1).replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'i') : a)); if (v !== undefined && !['click', 'press'].includes(cmd)) console.log(typeof v === 'string' ? v : JSON.stringify(v)); }
  }
  await leave(0);
} catch (e) { console.log(`NO: ${e.message}`); await leave(1); }
