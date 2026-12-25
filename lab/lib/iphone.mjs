// One person on a real iPhone, on a cable. Same words as Client. Appium's helper app presses the buttons; `lab_iphone.exe`
// (nuviozinstaller, core/examples/lab_iphone.rs) signs, installs and starts it. See IPHONE.md.
import { execFileSync, spawn } from 'node:child_process'; import fs from 'node:fs'; import { Client, HOME, get, sleep, until, set } from './client.mjs';
export const BRIDGE = `${HOME}/lab_iphone.exe`, bridge = (...a) => execFileSync(BRIDGE, a, { env: { ...process.env, LAB_CODE_FILE: `${HOME}/apple-code.txt` }, maxBuffer: 1e8 }).toString();
export const installed = () => Object.fromEntries(bridge('apps').trim().split('\n').map(l => l.trim().split('\t')).map(([id, v]) => [id.replace(/\.[A-Z0-9]{10}$/, ''), { id, v }]));
let wda = null, session = null;
async function call(method, path, body) { const r = await (await fetch(wda + path, { method, headers: { 'content-type': 'application/json' }, body: body && JSON.stringify(body), signal: AbortSignal.timeout(60000) })).json(); if (r.value?.error) throw new Error(`${r.value.error}: ${r.value.message}`.slice(0, 300)); return r; }
/** Starts the helper, or finds the one that is already running. */
export async function helper() {
  const file = `${HOME}/iphone.log`, address = () => { try { return fs.readFileSync(file, 'utf8').match(/READY (\S+)/)?.[1]; } catch { return null; } }, up = async u => { try { return !!u && (await get(u + '/status', 4000)).value?.ready !== false; } catch { return false; } };
  if (await up(address())) return wda = address();
  const id = installed()['com.nuvio.lab.helper']?.id; if (!id) throw new Error('the helper is not on the iPhone. See IPHONE.md'); fs.rmSync(file, { force: true });
  const fd = fs.openSync(file, 'w'); spawn(BRIDGE, ['run', id, `${HOME}/ddi`], { detached: true, windowsHide: true, stdio: ['ignore', fd, fd] }).unref();
  await until('the helper on the iPhone', () => { const t = fs.readFileSync(file, 'utf8'); if (/FAILED/.test(t)) return t; return address(); }, { t: 120000, every: 1000 });
  if (!address()) throw new Error(fs.readFileSync(file, 'utf8').slice(0, 400)); return wda = address();
}
export class IPhone extends Client {
  constructor(n, name) { super(n, name); this.phone = true; this.ios = true; }
  s(method, path, body) { return call(method, `/session/${session}${path}`, body); }
  async start({ fresh = true } = {}) {
    fs.mkdirSync(this.dir, { recursive: true }); await get(`http://127.0.0.1:18200/iphone?n=${this.n}`); await helper();
    this.app = installed()['com.nuvio.app.z.lab']?.id; if (!this.app) throw new Error('no lab app on the iPhone. See IPHONE.md');
    if ((await call('GET', '/wda/locked')).value) throw new Error('the iPhone is locked');
    session = (await call('POST', '/session', { capabilities: { alwaysMatch: { bundleId: this.app, shouldWaitForQuiescence: false, forceAppLaunch: true, shouldTerminateApp: true } } })).sessionId;
    fs.writeFileSync(`${HOME}/iphone.session.json`, JSON.stringify([wda, session, this.app])); await this.s('POST', '/appium/settings', { settings: { waitForIdleTimeout: 0, animationCoolOffTimeout: 0, snapshotMaxDepth: 60, defaultAlertAction: 'accept' } });
    this.started = Date.now(); await until('the app', async () => (await this.texts()).length, { t: 60000, every: 1000 }); this.watch(); return this;
  }
  attach() { [wda, session, this.app] = JSON.parse(fs.readFileSync(`${HOME}/iphone.session.json`, 'utf8')); return this; }
  get log() { return ''; }
  async alive() { return (await this.s('POST', '/wda/apps/state', { bundleId: this.app })).value >= 2; }
  async tree() {
    const out = [], walk = n => { const r = n.rect || {}, role = (n.type || '').replace('XCUIElementType', ''); out.push({ w: 0, name: n.label || (role === 'StaticText' ? n.value : '') || '', desc: n.name || n.rawIdentifier || '', value: n.value, x: r.x, y: r.y, cw: r.width, ch: r.height, role: /Text(Field|View)/.test(role) ? 'text' : role === 'Button' ? 'push button' : role, st: (n.isVisible === '1' || n.isVisible === true ? 'showing' : '') + (/Text(Field|View)/.test(role) ? ',editable' : '') }); for (const c of n.children || []) walk(c); };
    walk((await this.s('GET', '/source?format=json')).value); return out;
  }
  async find(what, { nth = 0 } = {}) { return super.find(what, { nth }); }
  async press(x, y) { await this.s('POST', '/wda/tap', { x, y }); }
  async click(what, o = {}) {
    const pick = typeof what === 'function' ? async () => what((await this.tree()).filter(n => n.cw > 0 && n.st.includes('showing'))) : () => this.find(what, o), label = o.label || what, { width: W, height: H } = (await this.s('GET', '/window/size')).value; let n, tries = 0;
    await until(`"${label}" on ${this.name}'s iPhone`, async () => { n = await pick(); if (!n && o.scroll !== false && ++tries > 2 && tries < 14) await this.s('POST', '/wda/dragfromtoforduration', { fromX: W / 2, fromY: H * 0.7, toX: W / 2, toY: H * 0.4, duration: 0.05 }); return n; }, { every: 500, ...o });
    await this.press(Math.round(n.x + n.cw / 2), Math.round(n.y + n.ch / 2)); this.note(`tapped "${label}"`); await sleep(o.after ?? 800); return n;
  }
  async type(text, into, o = {}) { if (into) await this.click(into, { after: 700, ...o }); await this.s('POST', '/wda/keys', { value: [...text] }); await sleep(400); await this.s('POST', '/wda/keyboard/dismiss', {}).catch(() => {}); await sleep(400); }
  async page() { throw new Error('only Windows has a player page'); }
  async player() { return null; } // filled in below once the player's screen is known
  async net(up) { this.note(up ? 'lab reachable' : 'lab cut off'); return set({ [`${this.name}.internet`]: up ? 'on' : 'off' }); } // the lab's servers only; the phone's own Wi-Fi stays on
  async shot(file) { fs.writeFileSync(file, Buffer.from((await call('GET', '/screenshot')).value, 'base64')); }
  stop() { clearInterval(this.timer); const s = session; if (s) fetch(`${wda}/session/${s}`, { method: 'DELETE' }).catch(() => {}); session = null; }
}
