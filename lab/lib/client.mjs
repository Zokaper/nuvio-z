// One running copy of the desktop app, driven from inside through agent.jar and, for the player, through its web page.
import { spawn, execFileSync } from 'node:child_process'; import fs from 'node:fs'; import path from 'node:path'; import { LANE, port } from './lane.mjs';
export const HOME = (process.env.LAB_HOME || path.join(process.env.LOCALAPPDATA, 'nuvio-lab')).replaceAll('\\', '/');
export const sleep = ms => new Promise(r => setTimeout(r, ms));
export const get = async (u, t = 20000) => { const r = await fetch(u, { signal: AbortSignal.timeout(t) }); return r.json(); };
const S = `http://127.0.0.1:${port(18200)}`;
export const sources = q => get(`${S}/ctl?${q}`), backend = q => get(`${S}/backend?${q}`), accounts = q => get(`${S}/accounts?${q}`), person = e => get(`${S}/person?email=${e}`);
const query = o => Object.entries(o).map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`).join('&');
// Now and then a connection to the lab's own server is closed just as it is used again. That is no reason to fail a test.
const tell = async (u, tries = 3) => { let r; try { r = await get(S + u); } catch (e) { if (tries > 1 && e.message === 'fetch failed') { await sleep(400); return tell(u, tries - 1); } throw e; } if (r.error) throw new Error(r.error); return r; };
/** Turn knobs: set({ 'ben.ping': 400 }). pin() does it for a whole run. knob() reads one. act() expires links or drops the backend's connections. */
export const set = o => tell('/set?' + query(o)), pin = o => tell('/pin?' + query(o)), normal = () => tell('/knobs?reset=1'), act = a => tell('/do?action=' + a);
/** What went over each person's line since the run began. */
export const lines = () => tell('/lines');
/** Our stand-in for Trakt: what it was told, and trakt({ playback: [...] }) for what another device did. */
export const trakt = o => tell('/trakt' + (o ? `?did=${encodeURIComponent(JSON.stringify(o))}` : ''));
export const all = async () => (await tell('/knobs')).knobs, knob = async n => { const k = (await all()).find(k => k.name === n); if (!k) throw new Error(`no knob "${n}"`); return k.value; };
export async function until(what, f, { t = 30000, every = 250 } = {}) {
  const end = Date.now() + t; let last;
  for (;;) { try { const v = await f(); if (v) return v; last = v; } catch (e) { if (e.final) throw e; last = e.message; } if (Date.now() > end) throw new Error(`gave up after ${t / 1000}s waiting for: ${what}` + (typeof last === 'string' ? ` (${last})` : '')); await sleep(every); }
}
const PLAYER = `(()=>{const p=state.partyStatus||{};const err=(state.playbackErrorMessage||(state.playbackErrorActions||[]).length)?[state.playbackErrorTitle,state.playbackErrorMessage].join(' ~ '):'';return{playing:!!state.isPlaying,loading:!!state.isLoading,overlay:!!state.showOpeningOverlay,pos:state.positionMs/1000,dur:state.durationMs/1000,title:state.title,episode:state.episodeText||state.subtitle||'',pill:p.visible?[p.text,p.detail,p.actionLabel].filter(Boolean).join(' / '):'',problem:err,chapters:(state.chapters||[]).length,muted:!!state.isMuted}})()`;

export class Client {
  constructor(n, name) { this.n = n; this.name = name; this.api = `http://127.0.0.1:${port(18500) + n}`; this.dir = `${HOME}/clients/${LANE ? `lane${LANE}-` : ''}${name}`; this.notes = []; this.seen = []; this.starts = []; }
  note(m) { this.notes.push(`${new Date().toTimeString().slice(0, 8)} ${m}`); console.log(`    [${this.name}] ${m}`); }
  /** `saved`: puts back what the app had stored, once it is blank (lib/saved.mjs). */
  async start({ fresh = true, build = this.build || 'build', saved } = {}) {
    this.build = build;
    // Only the lab's own copies: whatever an earlier run left on this client's port.
    execFileSync('powershell', ['-NoProfile', '-Command', `Get-NetTCPConnection -LocalPort ${port(18500) + this.n} -State Listen -ErrorAction SilentlyContinue | % { Get-Process -Id $_.OwningProcess } | ? Path -like '*\\nuvio-lab\\*' | Stop-Process -Force; exit 0`], { stdio: 'pipe' });
    if (fresh) for (let i = 0; ; i++) try { fs.rmSync(this.dir, { recursive: true, force: true }); break; } catch (e) { if (i > 20) throw e; await sleep(500); }
    for (const d of ['Roaming', 'Local', 'prefs']) fs.mkdirSync(`${this.dir}/${d}`, { recursive: true }); if (fresh && saved) saved(this);
    const proxy = port(18700) + this.n, door = i => `http://127.0.0.1:${port(18800) + this.n * 10 + i}`;
    // The account server and our backend through this person's own doors: Java never sends a local address to a proxy, and part of
    // the app ignores proxies, so until 2026-12-26 a slow or cut line did not touch them on Windows.
    fs.writeFileSync(`${this.dir}/swaps.txt`, fs.readFileSync(`${HOME}/swaps.txt`, 'utf8').replace('http://127.0.0.1:18400', door(1)).replace('http://127.0.0.1:18401', door(2)));
    const env = { ...process.env, APPDATA: path.resolve(this.dir, 'Roaming'), LOCALAPPDATA: path.resolve(this.dir, 'Local'), NUVIO_LAB_PORT: String(port(18500) + this.n), NUVIO_LAB_PREFS: `${this.dir}/prefs`, NUVIO_LAB_SWAPS: `${this.dir}/swaps.txt`,
      WEBVIEW2_USER_DATA_FOLDER: path.resolve(this.dir, 'WebView2'), WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS: `--remote-debugging-port=${port(18600) + this.n} --remote-allow-origins=*`, http_proxy: `http://127.0.0.1:${proxy}`, https_proxy: `http://127.0.0.1:${proxy}`,
      JAVA_TOOL_OPTIONS: `-javaagent:${HOME}/agent.jar -Djava.util.prefs.PreferencesFactory=lab.FilePreferencesFactory -Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=${proxy} -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=${proxy} -Dhttp.nonProxyHosts=none` };
    const exe = ['public', 'release'].includes(build) ? `${HOME}/${build}/Nuvio Z/Nuvio Z.exe` : `${HOME}/${build}/Nuvio Z Debug/Nuvio Z Debug.exe`; // the public one: its installer unpacked, see README
    this.proc = spawn(exe, [], { env, cwd: this.dir, detached: true, stdio: 'ignore' }); this.proc.unref(); this.starts.push(Date.now()); fs.writeFileSync(`${this.dir}/pid`, String(this.proc.pid)); this.started = Date.now();
    await until('the window', async () => (await get(`${this.api}/windows`)).length, { t: 60000 });
    await sleep(500); const [W, H] = (await knob('window')).split('x').map(Number), x = (this.n % 2) * 620 + LANE * 60, y = Math.floor(this.n / 2) * 380 + LANE * 60;
    await this.agent(`/place?x=${x}&y=${y}&cw=${W}&ch=${H}`); this.watch(); return this;
  }
  /** From the public version to ours, as its updater would: same person, same files. The two only keep them under different names.
   *  With LAB_UPDATE_TO=release: to the real installer of a release, unpacked in `release` like the one in `public`. */
  async update() { this.stop(); await sleep(3000); if (process.env.LAB_UPDATE_TO === 'release') return this.start({ fresh: false, build: 'release' }); fs.renameSync(`${this.dir}/Roaming/Nuvio Z`, `${this.dir}/Roaming/Nuvio Z Debug`); return this.start({ fresh: false, build: 'build' }); }
  attach() { this.proc = { pid: +fs.readFileSync(`${this.dir}/pid`, 'utf8') }; return this; }
  agent(q, t) { return get(this.api + q, t); }
  get log() { const d = `${this.dir}/Roaming/${['public', 'release'].includes(this.build) ? 'Nuvio Z' : 'Nuvio Z Debug'}/logs`; if (!fs.existsSync(d)) return ''; return fs.readdirSync(d).filter(f => f.endsWith('.log')).sort().map(f => fs.readFileSync(`${d}/${f}`, 'utf8')).join('\n'); }
  async alive() { try { await this.agent('/health', 8000); return true; } catch { return false; } }
  // ---- the app's screens
  // Pages behind the open one stay in the tree, "showing" but not "visible". What is really on screen comes first.
  async tree() { const t = await this.agent('/tree'), on = n => /visible/.test(n.st || ''); return [...t.filter(on), ...t.filter(n => !on(n))]; }
  async texts() { return [...new Set((await this.tree()).filter(n => n.st?.includes('showing')).flatMap(n => [n.name, n.desc]).filter(Boolean))]; }
  async find(what, { role, nth = 0 } = {}) {
    const hit = n => n.cw > 0 && n.st?.includes('showing') && (!role || n.role === role), t = (await this.tree()).filter(hit), is = s => what instanceof RegExp ? what.test(s || '') : s === what;
    return t.filter(n => is(n.name) || is(n.desc))[nth];
  }
  async has(what, o) { return !!(await this.find(what, o)); }
  see(what, o = {}) { return until(`"${what}" on ${this.name}'s screen`, () => this.find(what, o), o); }
  /** Click something by its words, or by a function that picks it out of the tree. Scrolls to it when it is below the fold. */
  async click(what, o = {}) {
    const pick = typeof what === 'function' ? async () => what((await this.tree()).filter(n => n.cw > 0 && n.st?.includes('showing'))) : () => this.find(what, o), label = o.label || what;
    let n = await until(`"${label}" on ${this.name}'s screen`, pick, o); const mid = () => `w=${n.w}&x=${Math.round(n.x + n.cw / 2)}&y=${Math.round(n.y + n.ch / 2)}`;
    const win = (await this.agent('/windows'))[n.w];
    for (let i = 0; i < 25 && n.y + n.ch / 2 > win.y + win.ch - 30; i++) { await this.agent(`/wheel?w=${n.w}&x=${Math.round(Math.min(win.x + win.cw - 40, Math.max(win.x + 120, n.x + n.cw / 2)))}&y=${win.y + Math.round(win.ch * 0.6)}&n=2`); await sleep(350); n = (await pick()) || n; }
    // Point first and look again: the side bar unfolds under the pointer, and pages slide in.
    await this.agent('/hover?' + mid()); await sleep(350);
    for (let i = 0; i < 20; i++) { const was = `${n.x},${n.y}`; n = (await pick()) || n; if (`${n.x},${n.y}` === was) break; await this.agent('/hover?' + mid()); await sleep(300); } // rows move while a page fills
    await this.agent(`/click?b=${o.button || 1}&` + mid()); this.note(`clicked "${label}"`); if (n.x < 90) await this.agent(`/hover?w=${n.w}&x=${win.x + win.cw - 60}&y=${win.y + win.ch - 60}`); await sleep(o.after ?? 600); return n;
  }
  async type(text, into, o = {}) { if (into) { await this.click(into, { after: 300, ...o }); await this.agent('/key?k=A&m=128'); } await this.agent(`/type?text=${encodeURIComponent(text)}`, 60000); await sleep(300); }
  async key(k) { await this.agent(`/key?k=${k}`); await sleep(400); }
  // ---- the player's page
  async page(expr, again = true) {
    // Between two episodes the page is rebuilt, and then there is no answer in the reply. Once more, a moment later.
    try { return await this.ask(expr); } catch (e) { if (!again || !(/changing/.test(e.message) || (expr === PLAYER && /did not answer|gone/.test(e.message)))) throw e; await sleep(400); return this.page(expr, false); }
  }
  async ask(expr) {
    const l = (await get(`http://127.0.0.1:${port(18600) + this.n}/json`, 3000).catch(() => [])).filter(t => /controls\.html/.test(t.url)); if (!l.length) return null;
    return new Promise((ok, no) => { const w = new WebSocket(l[0].webSocketDebuggerUrl), to = setTimeout(() => { w.close(); no(new Error('player page did not answer')); }, 4000);
      w.onopen = () => w.send(JSON.stringify({ id: 1, method: 'Runtime.evaluate', params: { expression: expr, returnByValue: true } }));
      w.onmessage = e => { clearTimeout(to); w.close(); const r = JSON.parse(e.data).result; !r ? no(new Error('player page is changing')) : r.exceptionDetails ? no(new Error(r.exceptionDetails.exception?.description)) : ok(r.result?.value ?? true); }; w.onerror = () => { clearTimeout(to); no(new Error('player page gone')); }; });
  }
  player() { return this.page(PLAYER); }
  send(cmd, v = 0) { this.note(`player: ${cmd} ${v || ''}`); return this.page(`send('${cmd}',${v});1`); }
  playing(o = {}) { return until(`${this.name} to be playing`, async () => { const p = await this.player(); return p && p.playing && !p.loading && p.pos > 0 && p; }, { t: 60000, ...o }); }
  /** Playing, and at this place: a moment after a press the player still reports the old one. Then checks that it really moves. */
  async at(sec, { within = 15, t = 60000 } = {}) {
    const ok = async () => { const p = await this.player(); return p && p.playing && !p.loading && p.pos >= sec - 3 && p.pos <= sec + within && p; };
    const p = await until(`${this.name} to be playing at ${sec}s`, ok, { t }); await sleep(2000); let q = await this.player(); for (let i = 0; this.phone && i < 4 && !(q?.pos > p.pos); i++) { await sleep(1500); q = await this.player(); } /* a phone's place is read from its picture, and that reading can miss */ if (!q || q.pos <= p.pos) throw new Error(`stuck at ${p.pos.toFixed(1)}s`); return q;
  }
  async back() { await this.send('back'); await until('the player to close', async () => !(await this.player()), { t: 10000 }); await sleep(800); }
  // Records every change the viewer would notice.
  watch(every = 300) {
    let last = '', pos = 0, at = 0;
    this.timer = setInterval(async () => {
      if (this.busy || this.pressing) return; this.busy = true;
      try { const p = await this.player().catch(() => undefined); if (p === undefined) return; const now = Date.now();
        const k = p ? [p.playing ? 'playing' : 'paused', p.loading && 'spinner', p.overlay && 'loading screen', p.pill && `pill: ${p.pill}`, p.problem && `problem: ${p.problem}`].filter(Boolean).join(', ') : 'no player';
        if (p && !p.muted) this.page(`state.isMuted||send('toggleMute',0);1`).catch(() => {});
        if (p && k === last && Math.abs(p.pos - pos) > Math.max(4, (now - at) / 400)) this.seen.push({ t: now, k: `jump ${pos.toFixed(1)} to ${p.pos.toFixed(1)}`, pos: p.pos });
        if (k !== last) { this.seen.push({ t: now, k, pos: p?.pos ?? null }); last = k; } if (p) { pos = p.pos; at = now; } } finally { this.busy = false; }
    }, every);
  }
  async net(up) { this.note(up ? 'internet back' : 'internet cut'); return set({ [`${this.name}.internet`]: up ? 'on' : 'off' }); }
  /** Downloaded files and those still growing: [{ name, bytes }]. Null where the lab cannot look. */
  async files() { const d = `${this.dir}/Roaming/Nuvio Z Debug/downloads`; return fs.existsSync(d) ? fs.readdirSync(d, { recursive: true, withFileTypes: true }).filter(f => f.isFile() && !/\.(json|srt|jpg|png)$/i.test(f.name)).map(f => ({ name: f.name, bytes: fs.statSync(path.join(f.parentPath, f.name)).size })) : []; }
  async shot(file) {
    const w = (await this.agent('/windows'))[0]; if (!w) return;
    execFileSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', new URL('./shot.ps1', import.meta.url).pathname.slice(1).replaceAll('%20', ' '), '-Root', this.dir.replaceAll('/', '\\'), '-Exe', String(this.proc.pid), '-Out', path.resolve(file)], { stdio: 'pipe' });
  }
  async signIn(email) { await this.see('Sign In', { role: 'push button', t: 60000 }); await this.type(email, 'Email'); await this.type('password1', 'Password'); await this.click('Sign In', { role: 'push button' }); this.email = email; }
  stop() {
    clearInterval(this.timer);
    try { execFileSync('taskkill', ['/PID', String(this.proc.pid), '/T', '/F'], { stdio: 'pipe' }); } catch {}
  }
}
