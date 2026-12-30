// One person on an Android phone or emulator. Same words as Client, so a scenario does not know the difference.
import { execFileSync, spawn } from 'node:child_process'; import fs from 'node:fs'; import { Client, HOME, sleep, until, set } from './client.mjs'; import { port } from './lane.mjs';
export const ADB = `${process.env.LOCALAPPDATA}/Android/Sdk/platform-tools/adb.exe`.replaceAll('\\', '/'), APP = 'com.nuvio.app.z.lab', APK = `${HOME}/phone/nuvio-lab.apk`;
const EMULATOR = `${process.env.LOCALAPPDATA}/Android/Sdk/emulator/emulator.exe`;
/** Phones the lab may use, by model. Never somebody's daily phone just because it is connected. */
const ALLOWED = (process.env.LAB_PHONES || 'SM_G986B').split(',');
export function devices() {
  const all = execFileSync(ADB, ['devices', '-l']).toString().split('\n').map(l => l.match(/^(.+?)\s+device\s.*?model:(\S+)/)).filter(Boolean).map(([, id, model]) => ({ id, model, emulator: id.startsWith('emulator-') })).filter(d => d.emulator || ALLOWED.includes(d.model));
  // One phone can be listed three times: on the cable, over Wi-Fi, and over Wi-Fi once more as "adb-SERIAL-xxxx (2)._adb-tls-connect._tcp". The cable first.
  const serial = d => d.id.match(/^adb-([^-]+)-/)?.[1] || d.id; return all.sort((a, b) => /^adb-/.test(a.id) - /^adb-/.test(b.id)).filter((d, i, l) => l.findIndex(o => serial(o) === serial(d)) === i);
}
/** The real phone when it is there and unlocked, otherwise an emulator, started if need be. `which`: auto, phone or emulator. */
let had = false; // a run that began on the real phone does not go on on an emulator without a word
export async function device(which = 'auto', taken = []) {
  if (had && which === 'auto') { const d = devices().find(d => !d.emulator); if (!d) throw new Error('the phone is not connected'); }
  const free = () => devices().filter(d => !taken.includes(d.id)), locked = d => /mDreamingLockscreen=true|isKeyguardShowing=true/.test(execFileSync(ADB, ['-s', d.id, 'shell', 'dumpsys window']).toString());
  const real = which !== 'emulator' && free().find(d => !d.emulator); if (real && !locked(real)) { had = true; return real; } if (which === 'phone') throw new Error(real ? 'the phone is locked' : 'the phone is not connected');
  const cold = !free().some(d => d.emulator); if (cold) { console.log('starting an emulator'); spawn(EMULATOR, ['-avd', process.env.LAB_AVD || 'S25plus', '-no-snapshot-save', '-no-audio', '-memory', '3072', '-read-only'], { detached: true, stdio: 'ignore' }).unref(); }
  const e = await until('the emulator', () => { const d = free().find(d => d.emulator); return d && execFileSync(ADB, ['-s', d.id, 'shell', 'getprop sys.boot_completed']).toString().trim() === '1' && d; }, { t: 180000, every: 3000 });
  // For a minute or so after it starts it takes the whole PC, and then a Windows app next to it freezes twice as long as it would.
  if (cold) await until('the emulator to calm down', () => +execFileSync(ADB, ['-s', e.id, 'shell', 'cat /proc/loadavg']).toString().split(' ')[0] < 3, { t: 150000, every: 5000 }).catch(() => console.log('the emulator is still busy; freezes on Windows may be its doing'));
  execFileSync(ADB, ['-s', e.id, 'shell', 'echo "chrome --disable-fre --no-first-run --no-default-browser-check" > /data/local/tmp/chrome-command-line; am set-debug-app --persistent com.android.chrome; settings put global hide_error_dialogs 1; am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS']); return e; // "System UI isn't responding", from a slow start, lay over the app for good
}
const unxml = s => s.replace(/&#(\d+);/g, (_, n) => String.fromCodePoint(n)).replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&amp;/g, '&');
export class Phone extends Client {
  constructor(n, name, dev) { super(n, name); this.dev = dev; this.phone = true; this.app = APP; }
  adb(...a) { return execFileSync(ADB, ['-s', this.dev.id, ...a], { maxBuffer: 1e8, stdio: 'pipe' }); }
  sh(c) { return this.adb('shell', c).toString().replaceAll('\r', ''); } // some phones end their lines with \r\n
  async start({ fresh = true, saved } = {}) {
    if (!fs.existsSync(APK)) throw new Error('no phone build. Run: node lab.mjs build phone');
    fs.mkdirSync(this.dir, { recursive: true }); const stamp = String(fs.statSync(APK).mtimeMs), mark = `${HOME}/phone/on-${this.dev.id.replace(/\W/g, '_')}`;
    if (!this.sh('pm list packages --user 0').includes(this.app) || !fs.existsSync(mark) || fs.readFileSync(mark, 'utf8') !== stamp) { this.note(`installing on ${this.dev.model || this.dev.id}`); this.adb('install', '-r', '-d', '-g', APK); fs.writeFileSync(mark, stamp); }
    this.sh(`am force-stop ${this.app}`); if (fresh) this.sh(`pm clear --user 0 ${this.app}`); if (fresh && saved) saved(this); this.sh(`pm grant ${this.app} android.permission.POST_NOTIFICATIONS`);
    // The lab's servers, as seen from the phone, through this person's own line.
    for (const [i, p] of [port(18200), 18400, 18401].entries()) this.adb('reverse', `tcp:${p}`, `tcp:${port(18800) + this.n * 10 + i}`); // 18400 and 18401 are built into the app
    // Upright while the lab runs; its owner's own setting comes back in stop(), also after a run that was cut off.
    const kept = `${HOME}/phone/rotation-${this.dev.id.replace(/\W/g, '_')}`; if (!fs.existsSync(kept)) fs.writeFileSync(kept, this.sh('settings get system accelerometer_rotation; settings get system user_rotation').trim().split(/\s+/).join(' '));
    this.sh('cmd window user-rotation lock 0'); /* the S20+ turns the plain setting back on within seconds */ this.adb('logcat', '-c'); this.sh('input keyevent KEYCODE_WAKEUP'); this.sh(`monkey -p ${this.app} -c android.intent.category.LAUNCHER 1`); this.started = Date.now();
    await until('the app', async () => (await this.texts()).length, { t: 60000, every: 1000 }); this.watch(); return this;
  }
  attach() { return this; }
  get log() { return this.adb('logcat', '-d', '-v', 'time', '--uid', this.sh(`pm list packages -U --user 0 ${this.app}`).match(/uid:(\d+)/)[1]).toString(); }
  async alive() { return !!this.sh(`pidof ${this.app} || true`).trim(); }
  async tree() {
    const x = this.sh('uiautomator dump /sdcard/lab.xml >/dev/null 2>&1; cat /sdcard/lab.xml; rm -f /sdcard/lab.xml');
    return [...x.matchAll(/<node ([^>]*?)\/?>/g)].map(m => { const a = k => unxml(m[1].match(new RegExp(` ?${k}="([^"]*)"`))?.[1] || ''), b = a('bounds').match(/\d+/g)?.map(Number) || [0, 0, 0, 0], cls = a('class').split('.').pop();
      return { w: 0, name: a('text'), desc: a('content-desc'), x: b[0], y: b[1], cw: b[2] - b[0], ch: b[3] - b[1], role: cls === 'EditText' ? 'text' : cls === 'Button' ? 'push button' : cls, st: 'showing' + (cls === 'EditText' ? ',editable' : '') + (a('clickable') === 'true' ? ',clickable' : '') }; });
  }
  async find(what, { nth = 0 } = {}) { return super.find(what, { nth }); }
  async click(what, o = {}) {
    const pick = typeof what === 'function' ? async () => what((await this.tree()).filter(n => n.cw > 0 && n.st?.includes('showing'))) : () => this.find(what, o), label = o.label || what, [W, H] = this.sh('dumpsys window displays').match(/ cur=(\d+)x(\d+)/).slice(1).map(Number); // as it is held now
    let n, tries = 0; await until(`"${label}" on ${this.name}'s phone`, async () => { n = await pick(); if (!n && o.scroll !== false && ++tries > 2 && tries < 20) { /* slowly, or the list coasts on past what is looked for; and back up when it was not below */ const [from, to] = tries < 12 ? [0.7, 0.4] : [0.35, 0.7]; this.sh(`input swipe ${W / 2} ${H * from} ${W / 2} ${H * to} 900`); } return n; }, { t: 60000, every: 500, ...o });
    this.sh(`input tap ${Math.round(n.x + n.cw / 2)} ${Math.round(n.y + n.ch / 2)}`); this.note(`tapped "${label}"`); await sleep(o.after ?? 800); return n;
  }
  async type(text, into, o = {}) { if (into) await this.click(into, { after: 500, ...o }); this.sh('input keycombination 113 29'); const gone = text.match(/^\x08*/)[0].length; if (gone) this.sh(`input keyevent ${'67 '.repeat(gone)}`); this.sh(`input text '${text.slice(gone).replaceAll(' ', '%s')}'`); await sleep(400); if (/mInputShown=true/.test(this.sh('dumpsys input_method'))) { this.sh('input keyevent 4'); await sleep(500); } } // the keyboard covers half the page
  /** What a browser does with a link back to the app, for the lab app only. */
  answer(url) { this.sh(`am start -a android.intent.action.VIEW -d '${url}' -p ${this.app}`); }
  async key(k) { this.sh(`input keyevent ${{ ENTER: 66, ESCAPE: 4, SPACE: 62 }[k] || k}`); await sleep(400); }
  /** The player, from what the app tells Android about it. */
  async player() {
    const t = this.sh('dumpsys media_session; cat /proc/uptime'), up = +t.trim().split('\n').pop().split(' ')[0] * 1000, i = t.indexOf(`package=${this.app}`); if (i < 0) return null;
    const b = t.slice(i, i + 3000), s = b.match(/state=(?:\w+\()?(\d)\)?.*?position=(-?\d+).*?speed=([\d.]+), updated=(\d+)/) || b.match(/state=\w+\((\d)\), position=(-?\d+).*?speed=([\d.]+), updated=(\d+)/); if (!s || '01'.includes(s[1])) return null;
    const playing = s[1] === '3'; if (s[1] !== '6') this.stuck = 0; else await this.explain(); return { playing, loading: s[1] === '6', overlay: false, pos: (+s[2] + (playing ? Math.max(0, up - +s[4]) * +s[3] : 0)) / 1000, title: b.match(/description=(.*)/)?.[1] || '', episode: b.match(/description=(.*)/)?.[1] || '', pill: s[1] === '6' ? this.words || '' : '', problem: '', muted: true };
  }
  /** What the screen says about a spinner. Android's own report has no words, so read the page: after 8 seconds, then every 8. */
  async explain() {
    const now = Date.now(); if (!this.stuck) { this.stuck = now; this.words = ''; } if (now - this.stuck < 8000 || now - (this.read || 0) < 8000) return; this.read = now;
    this.words = (await this.texts().catch(() => [])).filter(t => /offline|waiting|connect|buffering|switching|trying|another source|slow/i.test(t)).join(' / ').slice(0, 200);
  }
  async page() { throw new Error('only Windows has a player page'); }
  async send(cmd, v = 0) {
    this.note(`player: ${cmd} ${v || ''}`); const press = k => this.sh(`cmd media_session dispatch ${k}`);
    if (cmd === 'toggle') {
      // Android gives the button of a headset to the player that last made a sound. One that began paused has made none yet, so there it is the button on the screen.
      if (!/Media button session is null/.test(this.sh('dumpsys media_session'))) return press('play-pause'); const [a, b] = this.sh('wm size').match(/(\d+)x(\d+)\s*$/).slice(1).map(Number);
      const n = await until('the play button', async () => { const f = (await this.tree()).find(n => /^play$/i.test(n.desc || n.name || '')); if (!f) { this.sh(`input tap ${Math.round(Math.max(a, b) * 0.4)} ${Math.round(Math.min(a, b) * 0.2)}`); await sleep(500); } return f; }, { t: 20000 }); return this.sh(`input tap ${n.x + (n.cw >> 1)} ${n.y + (n.ch >> 1)}`);
    } if (cmd === 'back') return this.back();
    // Android only hands over the screen when it stands still, so: pause, bring up the buttons, press, play on.
    this.held = false; const was = await this.still(); const want = { scrubFinish: 'Playback position', playNextEpisode: 'Next Episode' }[cmd]; if (!want) throw new Error(`the phone cannot "${cmd}" yet`);
    const n = await until('the player buttons', async () => { await this.still(); const f = await this.find(want); if (!f) { const [a, b] = this.sh('wm size').match(/(\d+)x(\d+)\s*$/).slice(1).map(Number); this.sh(`input tap ${Math.round(Math.max(a, b) / 2)} ${Math.round(Math.min(a, b) * 0.2)}`); await sleep(500); } return f; }, { t: 20000 });
    if (cmd === 'scrubFinish') { const total = (await this.texts()).map(t => t.match(/\/ (?:(\d+):)?(\d+):(\d+)$/)).find(Boolean), dur = ((+(total[1] || 0)) * 3600 + total[2] * 60 + +total[3]) * 1000, inset = n.cw * 0.0145; this.sh(`input tap ${Math.round(n.x + inset + (n.cw - 2 * inset) * v / dur)} ${Math.round(n.y + n.ch / 2)}`); await sleep(400); if (was) press('play'); }
    else this.sh(`input tap ${n.x + n.cw / 2} ${n.y + n.ch / 2}`);
  }
  /** Pauses, also a film that is loading: on a bad line it starts again in the middle of the reading. True when it had to. */
  async still() { const p = await this.player(); if (!p?.playing && !(p?.loading && !this.held)) { if (!p?.loading) this.held = false; return false; } this.held = !!p.loading; this.sh('cmd media_session dispatch pause'); await sleep(500); return true; }
  /** A button in the player by its words: the party's label, its panel, an invite. Android only hands over a screen that stands
   *  still, so the film waits meanwhile; `hold` leaves it waiting, for the next press. */
  async press(re, { hold = false, open = false, t = 30000 } = {}) { // `open`: it is in a panel that is open, which a tap beside it would close
    this.held = false; await this.still(); let tries = 0; const n = await until(`${re} in ${this.name}'s player`, async () => { await this.still(); const f = await this.find(re); if (!f && open && ++tries > 3) { const [a, b] = this.sh('wm size').match(/(\d+)x(\d+)\s*$/).slice(1).map(Number), W = Math.max(a, b), H = Math.min(a, b); this.sh(`input swipe ${Math.round(W * 0.82)} ${Math.round(H * 0.8)} ${Math.round(W * 0.82)} ${Math.round(H * 0.45)} 400`); await sleep(500); } if (!f && !open) { await this.wake(); await sleep(600); } return f; }, { t, every: 400 });
    this.sh(`input tap ${Math.round(n.x + n.cw / 2)} ${Math.round(n.y + n.ch / 2)}`); this.note(`pressed "${n.name || n.desc}" in the player`); await sleep(900); if (!hold) this.sh('cmd media_session dispatch play'); return n;
  }
  /** Brings the player's buttons up; with them up, or a panel open, it leaves the screen alone. */
  async wake() { if (await this.has('Playback position')) return; const [a, b] = this.sh('wm size').match(/(\d+)x(\d+)\s*$/).slice(1).map(Number); this.sh(`input tap ${Math.round(Math.max(a, b) / 2)} ${Math.round(Math.min(a, b) * 0.2)}`); }
  async back() { this.sh('input keyevent 4'); if (await until('it', async () => !(await this.player()), { t: 3500 }).then(() => false, () => true)) this.sh('input keyevent 4'); /* a second one too soon also leaves the title's page */ await until('the player to close', async () => !(await this.player()), { t: 10000 }); }
  async net(up) { this.note(up ? 'internet back' : 'internet cut'); await set({ [`${this.name}.internet`]: up ? 'on' : 'off' }); 
    if (this.dev.emulator && process.env.LAB_CUT === 'silent') { // everything the app sends disappears, as behind a router that has lost its own connection
      this.adb('root'); await sleep(2500); const uid = this.sh(`pm list packages -U ${this.app}`).match(/uid:(\d+)/)[1]; for (const t of ['iptables', 'ip6tables']) this.sh(`${t} -${up ? 'D' : 'I'} OUTPUT -m owner --uid-owner ${uid} ! -o lo -j DROP`); }
    else if (this.dev.emulator) { const on = up ? 'enable' : 'disable'; this.sh(`svc wifi ${on}; svc data ${on}`); } // older Androids cannot cut one app, and here nobody minds losing it all
    else this.sh(`cmd connectivity set-chain3-enabled ${!up}; cmd connectivity set-package-networking-enabled ${up} ${this.app}`); }
  async files() { return this.sh(`run-as ${this.app} find . -type f -size +1000k -exec stat -c '%s %n' {} + 2>/dev/null || true`).split('\n').map(l => l.match(/^(\d+) (.+)$/)).filter(m => m && /download/i.test(m[2])).map(m => ({ name: m[2].split('/').pop(), bytes: +m[1] })); }
  async shot(file) { fs.writeFileSync(file, this.adb('exec-out', 'screencap', '-p')); }
  stop() { clearInterval(this.timer); try { this.sh(`${this.dev.emulator ? 'svc wifi enable; svc data enable' : `cmd connectivity set-package-networking-enabled true ${this.app}; cmd connectivity set-chain3-enabled false`}; am force-stop ${this.app}`); const kept = `${HOME}/phone/rotation-${this.dev.id.replace(/\W/g, '_')}`; if (fs.existsSync(kept)) { const [a, u] = fs.readFileSync(kept, 'utf8').split(' '); this.sh(`settings put system user_rotation ${u}; settings put system accelerometer_rotation ${a}`); fs.rmSync(kept); } for (const p of [port(18200), 18400, 18401]) this.adb('reverse', '--remove', `tcp:${p}`); } catch {} }
}
