// One person on a real iPhone, on a cable. Same words as Client. Appium's helper app presses the buttons; `lab_iphone.exe`
// (nuviozinstaller, core/examples/lab_iphone.rs) signs, installs and starts it. See IPHONE.md.
import { execFileSync, spawn } from 'node:child_process'; import fs from 'node:fs'; import { Client, HOME, get, sleep, until, set } from './client.mjs'; import { clock } from './clock.mjs'; import { LANE, LANES, port } from './lane.mjs';
export const BRIDGE = `${HOME}/lab_iphone.exe`, bridge = (...a) => execFileSync(BRIDGE, a, { env: { ...process.env, LAB_CODE_FILE: `${HOME}/apple-code.txt` }, maxBuffer: 1e8 }).toString();
export const installed = () => Object.fromEntries(bridge('apps').trim().split('\n').map(l => l.trim().split('\t')).map(([id, v]) => [id.replace(/\.[A-Z0-9]{10}$/, ''), { id, v }]));
let wda = null, session = null;
async function call(method, path, body) { const r = await (await fetch(wda + path, { method, headers: { 'content-type': 'application/json' }, body: body && JSON.stringify(body), signal: AbortSignal.timeout(60000) })).json(); if (r.value?.error) throw new Error(`${r.value.error}: ${r.value.message}`.slice(0, 300)); return r; }
const HANDS_OFF = `${HOME}/iphone.hands-off`;
/** Starts the helper, or finds the one that is already running. */
export async function helper() { try { return await begin(); } catch (e) { if (!/FAILED/.test(e.message)) throw e; await sleep(3000); return begin(); } } // right after the cable goes in, the first try is refused
async function begin() {
  const file = `${HOME}/iphone.log`, address = () => { try { return fs.readFileSync(file, 'utf8').match(/READY (\S+)/)?.[1]; } catch { return null; } }, up = async u => { try { return !!u && (await get(u + '/status', 4000)).value?.ready !== false; } catch { return false; } };
  if (await up(address())) return wda = address();
  const id = installed()['com.nuvio.lab.helper']?.id; if (!id) throw new Error('the helper is not on the iPhone. See IPHONE.md'); fs.rmSync(file, { force: true });
  const fd = fs.openSync(file, 'w'); spawn(BRIDGE, ['run', id, `${HOME}/ddi`], { detached: true, windowsHide: true, stdio: ['ignore', fd, fd] }).unref();
  await until('the helper on the iPhone', () => { const t = fs.readFileSync(file, 'utf8'); if (/FAILED/.test(t)) return t; return address(); }, { t: 120000, every: 1000 });
  if (!address()) throw new Error(fs.readFileSync(file, 'utf8').slice(0, 400)); return wda = address();
}
/** Can the iPhone be used right now, and which build is on it? */
export async function ready() {
  if (fs.existsSync(HANDS_OFF)) return { why: `another app was in front in the middle of a test. Ask its owner, then delete ${HANDS_OFF}` };
  try { const app = installed()['com.nuvio.app.z.lab']; if (!app) return { why: 'the lab app is not on it (IPHONE.md)' }; await helper(); if ((await call('GET', '/wda/locked')).value) return { why: 'it is locked' }; const text = await call('GET', '/alert/text').then(r => r.value).catch(() => null);
    return typeof text === 'string' && text && !/Nuvio Z/.test(text) ? { why: 'a pop-up of its own is open, which only its owner may answer' } : { version: app.v }; }
  catch (e) { return { why: `it is not connected, or its helper does not start (${String(e.message).split('\n')[0].slice(0, 120)})` }; }
}
export class IPhone extends Client {
  constructor(n, name) { super(n, name); this.phone = true; this.ios = true; }
  /** The phone is somebody's own. Nothing is pressed or typed unless the lab app is in front; otherwise the lab lets go of the phone until a person has looked (delete HANDS_OFF). */
  async s(method, path, body) {
    if (/^\/(wda\/(tap|keys)|actions)$/.test(path)) { const front = (await call('GET', '/wda/activeAppInfo')).value?.bundleId; if (this.app && front !== this.app) { fs.writeFileSync(HANDS_OFF, new Date().toISOString()); throw new Error('the iPhone shows something else than the lab app (a notification was opened?). Nothing was pressed, and nothing more will be until its owner has looked'); } }
    return call(method, `/session/${session}${path}`, body); }
  async start({ fresh = true, saved } = {}) { if (fs.existsSync(HANDS_OFF)) throw new Error('hands off the iPhone until its owner has looked');
    fs.mkdirSync(this.dir, { recursive: true }); for (const l of new Set(Object.values(LANES))) if (l !== LANE) await get(`http://127.0.0.1:${port(18200, l)}/iphone?close=1`, 3000).catch(() => {});
    const d = await get(`http://127.0.0.1:${port(18200)}/iphone?n=${this.n}`); if (d.error) throw new Error(d.error); await helper();
    this.app = installed()['com.nuvio.app.z.lab']?.id; if (!this.app) throw new Error('no lab app on the iPhone. See IPHONE.md');
    if ((await call('GET', '/wda/locked')).value) throw new Error('the iPhone is locked'); await this.clear();
    await call('POST', '/session', { capabilities: { alwaysMatch: {} } }).then(r => { session = r.sessionId; }); await this.s('POST', '/wda/apps/terminate', { bundleId: this.app }); await sleep(600); if (fresh) { bridge('wipe', this.app); if (saved) saved(this); }
    session = (await call('POST', '/session', { capabilities: { alwaysMatch: { bundleId: this.app, shouldWaitForQuiescence: false, forceAppLaunch: true, shouldTerminateApp: true } } })).sessionId;
    fs.writeFileSync(`${HOME}/iphone.session.json`, JSON.stringify([wda, session, this.app])); await this.s('POST', '/appium/settings', { settings: { waitForIdleTimeout: 0, animationCoolOffTimeout: 0, snapshotMaxDepth: 60, defaultAlertAction: '' } });
    this.started = Date.now(); await until('the app', async () => (await this.texts()).length, { t: 60000, every: 1000 }); this.watch(1500); return this;
  }
  /** Another of our apps, opened as it is: nothing wiped, no fake servers (real.mjs). */
  async begin(app, file) {
    if (fs.existsSync(HANDS_OFF)) throw new Error('hands off the iPhone until its owner has looked'); fs.mkdirSync(this.dir, { recursive: true }); await helper(); this.app = installed()[app]?.id; if (!this.app) throw new Error(`${app} is not on the iPhone`);
    if ((await call('GET', '/wda/locked')).value) throw new Error('the iPhone is locked: only the maintainer can unlock it');
    session = (await call('POST', '/session', { capabilities: { alwaysMatch: { bundleId: this.app, shouldWaitForQuiescence: false, forceAppLaunch: false, shouldTerminateApp: false } } })).sessionId; fs.writeFileSync(file, JSON.stringify([wda, session, this.app])); await this.clear();
    await this.s('POST', '/appium/settings', { settings: { waitForIdleTimeout: 0, animationCoolOffTimeout: 0, snapshotMaxDepth: 60, defaultAlertAction: '' } }); this.started = Date.now(); await until('the app', async () => (await this.texts()).length, { t: 60000, every: 1000 }); return this;
  }
  async screen() { return (await this.s('GET', '/window/size')).value; }
  attach(file = `${HOME}/iphone.session.json`) { [wda, session, this.app] = JSON.parse(fs.readFileSync(file, 'utf8')); return this; }
  get log() { try { return bridge('log', this.app); } catch { return ''; } }
  async alive() { return !!this.started && (await this.s('POST', '/wda/apps/state', { bundleId: this.app })).value >= 2; }
  /** iOS's own pop-ups. Those about our app are allowed; anything else belongs to the phone's owner: never answered, never written down. */
  async popup() {
    const text = await call('GET', '/alert/text').then(r => r.value).catch(() => null); if (typeof text !== 'string' || !text) return false;
    if (/Nuvio Z/.test(text)) { this.note('allowed a pop-up about the app'); await this.s('POST', '/alert/accept', {}).catch(() => {}); return true; }
    this.foreign = Date.now(); return this.foreign;
  }
  /** Stops the run when a pop-up of the phone's own is in the way. */
  async clear() { this.foreign = 0; await this.popup(); if (this.foreign) throw new Error("a pop-up of the iPhone's own is in the way; only its owner may answer it"); }
  async tree() {
    const out = [], walk = n => { const r = n.rect || {}, role = (n.type || '').replace('XCUIElementType', ''); out.push({ w: 0, name: n.label || (role === 'StaticText' ? n.value : '') || '', desc: n.name || n.rawIdentifier || '', value: n.value, x: r.x, y: r.y, cw: r.width, ch: r.height, role: /Text(Field|View)/.test(role) ? 'text' : role === 'Button' ? 'push button' : role, st: (n.isVisible === '1' || n.isVisible === true ? 'showing' : '') + (/Text(Field|View)/.test(role) ? ',editable' : '') }); for (const c of n.children || []) walk(c); };
    walk((await this.s('GET', '/source?format=json')).value); return out;
  }
  async find(what, { nth = 0 } = {}) { return super.find(what, { nth }); }
  /** An iPhone has no such keys. Escape is the back button, Return is on the keyboard. */
  async key(k) { if (k === 'ESCAPE') await this.click(/^Back(Button)?$/, { t: 2500, scroll: false }).catch(() => {}); else if (k === 'ENTER') await this.s('POST', '/wda/keys', { value: ['\n'] }); else throw new Error(`the iPhone has no key "${k}"`); }
  async keyboard() { return (await this.tree()).some(n => n.role === 'Key' && n.st.includes('showing')); }
  /** With words: a button in the player, such as the party's. With two numbers: just that spot. */
  async press(x, y) {
    if (!(x instanceof RegExp)) return this.tap(x, y);
    this.pressing = true; try { return await this.pressWord(x, y); } finally { this.pressing = false; } // the watcher's pictures take so long that the buttons fade meanwhile
  }
  async pressWord(x, y) {
    let tries = 0; let n = await until(`${x} in ${this.name}'s player`, async () => { const f = await this.find(x); if (!f && y?.open && ++tries > 3) { const { width: W, height: H } = (await this.s('GET', '/window/size')).value; await this.s('POST', '/wda/dragfromtoforduration', { fromX: W * 0.8, fromY: H * 0.8, toX: W * 0.8, toY: H * 0.45, duration: 0.05 }); await sleep(500); } if (!f && !y?.open && !await this.has('Playback position')) { const { width: W, height: H } = (await this.s('GET', '/window/size')).value; await this.tap(Math.round(W * 0.72), Math.round(H * 0.36)); await sleep(350); } return f; }, { t: y?.t || 30000, every: 400 });
    if (y?.open) for (let i = 0; i < 6; i++) { const was = n.y; await sleep(500); n = (await this.find(x)) || n; if (n.y === was) break; } // the panel may still be gliding
    await this.tap(Math.round(n.x + n.cw / 2), Math.round(n.y + n.ch / 2)); this.note(`pressed "${n.name || n.desc}" in the player`); await sleep(900);
    // The buttons can fade just before the tap, which then only brings them back. An answer is given when its button is gone with the others up.
    for (let i = 0; !y?.hold && !y?.once && i < 3; i++) { await this.buttons('Pause', 'Play').catch(() => null); const still = await until('it', () => this.find(x), { t: 1500 }).catch(() => null); if (!still) break; await this.tap(Math.round(still.x + still.cw / 2), Math.round(still.y + still.ch / 2)); this.note('it did not take, again'); await sleep(900); }
    return n;
  }
  async tap(x, y) { await this.s('POST', '/wda/tap', { x, y }); }
  /** Moves a list by exactly this much: the finger rests before it lifts, so the list does not coast on past the row. */
  async slide(W, H, by) {
    by = Math.max(-H * 0.3, Math.min(H * 0.3, by)); const x = Math.round(W / 2), from = Math.round(H * 0.5 + by / 2), to = Math.round(H * 0.5 - by / 2);
    await this.s('POST', '/actions', { actions: [{ type: 'pointer', id: 'finger', parameters: { pointerType: 'touch' }, actions: [{ type: 'pointerMove', duration: 0, x, y: from }, { type: 'pointerDown', button: 0 }, { type: 'pointerMove', duration: 500, x, y: to }, { type: 'pause', duration: 400 }, { type: 'pointerUp', button: 0 }] }] }); await sleep(700);
  }
  async click(what, o = {}) {
    const pick = typeof what === 'function' ? async () => what((await this.tree()).filter(n => n.cw > 0 && n.st.includes('showing'))) : () => this.find(what, o), label = o.label || what, { width: W, height: H } = (await this.s('GET', '/window/size')).value; let n, tries = 0;
    await this.clear(); await until(`"${label}" on ${this.name}'s iPhone`, async () => { n = await pick(); if (n && o.row) { const m = n.y + n.ch / 2, off = m - H * 0.5; if (m > H * 0.87 || m < H * 0.17) { /* a row behind the tabs or the title: bring it to the middle, a tap would hit what is over it */ await this.slide(W, H, off); n = null; return null; } } if (!n) await this.popup(); if (n || o.scroll === false) return n; if (++tries === 2 && await this.keyboard()) await this.s('POST', '/wda/keys', { value: ['\n'] }); else if (tries > 2 && tries < 14) if (o.row) await this.slide(W, H, H * 0.3); else await this.s('POST', '/wda/dragfromtoforduration', { fromX: W / 2, fromY: H * 0.7, toX: W / 2, toY: H * 0.4, duration: 0.05 }); return n; }, { every: 500, ...o });
    if (typeof what === 'function') for (let i = 0; i < 6; i++) { const was = n.y; await sleep(600); n = (await pick()) || n; if (n.y === was) break; } // rows move while a page fills
    await this.press(Math.round(n.x + n.cw / 2), Math.round(n.y + n.ch / 2)); this.note(`tapped "${label}"`); await sleep(o.after ?? 800); return n;
  }
  async type(text, into, o = {}) { if (into) await this.click(into, { after: 700, ...o }); await this.s('POST', '/wda/keys', { value: [...text] }); await sleep(400); await this.s('POST', '/wda/keyboard/dismiss', {}).catch(() => {}); await sleep(400); }
  async page() { throw new Error('only Windows has a player page'); }
  async png() { return Buffer.from((await call('GET', '/screenshot')).value, 'base64'); }
  /** The player: from its buttons when they show (exact), otherwise from the clock in the test film's picture. Paused, the
   *  buttons stay up, so a picture without buttons that stands still is a player that is loading. */
  async player(late = 0) {
    let png = await this.png(); if (png.readUInt32BE(16) < png.readUInt32BE(20)) { this.last = null; return null; } // only the player lies on its side
    const base = { overlay: false, pill: '', problem: '', muted: true, title: '' }; let pos = clock(png), t = Date.now();
    if (pos !== null) {
      let was = this.last; if (!was || t - was.t > 4000 || t - was.t < 200) { was = { pos, t }; await sleep(300); png = await this.png(); pos = clock(png) ?? pos; t = Date.now(); }
      const playing = Math.abs(pos - was.pos) > 0.04; if (this.last && Math.abs(pos - this.last.pos) > 60) this.episode = ''; this.last = { pos, t }; return { ...base, playing, loading: !playing, pos, episode: this.episode || '' };
    }
    const asked = Date.now(), all = await this.tree(); if (Date.now() - asked > 3000) { if (late < 2) return this.player(late + 1); throw new Error('the iPhone was read too late to believe'); } // up to 25 s now and then, and the film has moved on
    const bar = all.find(n => n.name === 'Playback position'), words = [...new Set(all.map(n => n.name).filter(Boolean))].slice(1), has = w => words.includes(w);
    if (bar) { const ep = words.find(w => /^S\d+ ?E\d+/.test(w)); this.episode = ep || ''; this.last = null; return { ...base, playing: has('Pause'), loading: !has('Pause') && !has('Play'), pos: +bar.value / 1000, dur: this.length(words), episode: this.episode }; }
    // Paused for a while, the app lays "You're watching" over the picture. The place is read from the buttons, which a tap brings up.
    if (has("You're watching") && all[0]?.cw > all[0]?.ch) { const b = await this.buttons('Playback position').catch(() => null); if (b) return { ...base, playing: b.words.includes('Pause'), loading: false, pos: +b.value / 1000, dur: this.length(b.words), episode: this.episode || '' }; }
    if (all[0]?.cw < all[0]?.ch) return null; const problem = words.filter(w => /couldn.t|won.t|error|failed|try again|offline|no connection/i.test(w)).join(' ~ ');
    return { ...base, playing: false, loading: !problem, overlay: true, pos: 0, problem, pill: problem ? '' : words.join(' / ').slice(0, 200), episode: this.episode || '' };
  }
  length(words) { const m = words.map(w => w.match(/\/ (?:(\d+):)?(\d+):(\d+)$/)).find(Boolean); return m ? (+(m[1] || 0)) * 3600 + m[2] * 60 + +m[3] : 0; }
  /** Brings the player's buttons up and returns one of them. */
  buttons(...names) {
    return until(`the player's ${names[0]}`, async () => { const all = await this.tree(), n = all.find(n => names.includes(n.name) && n.cw > 0 && n.st.includes('showing')); /* fading out they are still listed, but a tap no longer reaches them */ if (!n && !all.some(n => n.name === 'Playback position')) { await this.press(Math.round(all[0].cw * 0.72), Math.round(all[0].ch * 0.36)); /* clear of the party's label at the top */ await sleep(350); } return n && { ...n, words: all.map(n => n.name) }; }, { t: 20000, every: 300 });
  }
  async send(cmd, v = 0) {
    this.note(`player: ${cmd} ${v || ''}`); this.pressing = true; try { return await this.command(cmd, v); } finally { this.pressing = false; }
  }
  async command(cmd, v) {
    if (cmd === 'back') return this.back(); const tap = n => this.press(Math.round(n.x + n.cw / 2), Math.round(n.y + n.ch / 2)); this.last = null;
    if (cmd === 'toggle') { // the buttons can fade just before the tap, which then only brings them back
      for (let i = 0; i < 3; i++) { const n = await this.buttons('Pause', 'Play'); await tap(n); await sleep(500); const now = await this.buttons('Pause', 'Play').catch(() => null); if (!now || now.name !== n.name) return; this.note(`${n.name} did not take, again`); }
      return;
    }
    if (cmd === 'playNextEpisode') return tap(await this.buttons('Next Episode'));
    if (cmd !== 'scrubFinish') throw new Error(`the iPhone cannot "${cmd}" yet`);
    for (let i = 0; i < 3; i++) { // the buttons can fade just before the tap, which then only brings them back
      const n = await this.buttons('Playback position'), dur = this.length(n.words) * 1000; if (!dur && i) break; /* the first press took: another source is opening, and the test looks at the place it ends up at */ if (!dur) throw new Error('the player shows no length'); const edge = n.cw * 0.015; await this.press(Math.round((n.x + edge + (n.cw - 2 * edge) * v / dur) * 100) / 100, Math.round(n.y + n.ch / 2));
      if (Math.abs(+n.value - v) < 60000 || await until('it', async () => { const p = await this.player(); return !p || p.loading || Math.abs(p.pos * 1000 - v) < 60000; }, { t: 3000 }).then(() => true, () => false)) break;
    }
  }
  async back() { for (let i = 0; i < 3; i++) { const n = await this.buttons('Close player'); await this.press(Math.round(n.x + n.cw / 2), Math.round(n.y + n.ch / 2)); if (await until('it', async () => !(await this.player()), { t: 4000 }).then(() => true, () => false)) break; /* the buttons can fade just before the tap */ } await until('the player to close', async () => !(await this.player()), { t: 10000 }); await sleep(600); }
  async net(up) { this.note(up ? 'lab reachable' : 'lab cut off'); return set({ [`${this.name}.internet`]: up ? 'on' : 'off' }); } // the lab's servers only; the phone's own Wi-Fi stays on
  async files() { return null; }
  async shot(file) { await this.clear(); fs.writeFileSync(file, await this.png()); }
  stop() { clearInterval(this.timer); const s = session; session = null; this.last = null; if (s) try { execFileSync('curl', ['-s', '-m', '15', '-X', 'POST', '-H', 'content-type: application/json', '-d', JSON.stringify({ bundleId: this.app }), `${wda}/session/${s}/wda/apps/terminate`], { stdio: 'pipe' }); } catch {} } // waits, so the next run does not meet this one
}
