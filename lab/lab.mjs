#!/usr/bin/env node
// The Nuvio Z lab. `node lab.mjs` lists what it can do; README.md explains it.
import fs from 'node:fs'; import os from 'node:os'; import path from 'node:path'; import { spawn, execFileSync } from 'node:child_process'; import { pathToFileURL } from 'node:url';
import { Client, HOME, pin, set, get, knob, lines, all as knobList } from './lib/client.mjs'; import { Phone, APK, device } from './lib/phone.mjs'; import { IPhone, ready } from './lib/iphone.mjs'; import { conditions, badLines, aim, fits } from './lib/conditions.mjs'; import { up, build, buildPhone, built, stale, stalePhone } from './lib/setup.mjs'; import { DEVICE } from './lib/lane.mjs'; import { began } from './lib/steps.mjs'; import { parts, isPair, known, hands, laneOf } from './lib/pairs.mjs'; import { check } from './lib/check.mjs';
// Leaving right after a request trips a bug in Node on Windows and loses the exit code.
const leave = async code => { await new Promise(r => setTimeout(r, 300)); process.exit(code); };
const { LAB_ALLOW_STALE } = process.env;
// A slip in the lab itself must not end a run of hours without a word: it is written down, and the test it happened in counts as failed.
const slips = [], slip = e => { const t = String(e?.stack || e); slips.push(t); console.log(`  THE LAB SLIPPED: ${t}`); try { fs.appendFileSync(`${process.env.LAB_DIR || HOME}/slips.txt`, `${new Date().toISOString()} ${t}\n\n`); } catch {} };
if (process.argv.includes('--help')) process.argv.length = 2; // it began a run of everything
if (['test', 'run'].includes(process.argv[2])) { process.on('unhandledRejection', slip); process.on('uncaughtException', slip); }
const [cmd, ...rest] = process.argv.slice(2), here = import.meta.dirname, flag = (n, d) => { const i = rest.indexOf('--' + n); return i < 0 ? d : rest.splice(i, 2)[1]; };
const all = async () => { const r = []; for (const f of fs.readdirSync(`${here}/scenarios`).filter(f => f.endsWith('.mjs')).sort()) r.push(...(await import(pathToFileURL(`${here}/scenarios/${f}`))).default); return r; };
const allScenarios = all, names = ['ana', 'ben', 'cyd', 'dia'], esc = s => String(s).replace(/[&<>]/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;' })[m]);

// How busy the PC is, twice a second. A freeze while it had nothing left to give says nothing about the app: it is told, not counted.
const load = []; if (process.env.LAB_DIR || process.argv[2] === 'run') { let was = os.cpus(); setInterval(() => { const now = os.cpus(); let idle = 0, sum = 0; now.forEach((c, i) => { for (const k in c.times) { const d = c.times[k] - was[i].times[k]; sum += d; if (k === 'idle') idle += d; } }); was = now; if (sum > 0) load.push([Date.now(), 1 - idle / sum]); if (load.length > 4000) load.splice(0, 1000); }, 500).unref(); }
const busy = (from, to) => Math.max(0, ...load.filter(([t]) => t >= from - 500 && t <= to + 700).map(x => x[1])) >= 0.85;
/** What must never happen, whatever the scenario was doing. */
function alarms(c, log) {
  const out = [];
  for (const m of log.matchAll(/^.*(Exception in thread|FATAL|Uncaught|OutOfMemoryError|EXCEPTION_ACCESS_VIOLATION|player page threw).*$/gm)) out.push('log: ' + m[0].slice(0, 220));
  let since = 0; const end = Date.now();
  for (const [i, e] of c.seen.entries()) { const stop = c.seen[i + 1]?.t ?? end; if (/spinner|loading screen/.test(e.k) && !/pill|problem/.test(e.k)) { since ||= e.t; if (stop - since > 45000) { out.push(`a spinner with no explanation for ${Math.round((stop - since) / 1000)}s`); since = Infinity; } } else since = 0; }
  // Starting takes the app a few seconds of standing still, each time it is started; from then on every freeze counts.
  const slow = [...log.matchAll(/^(\S+) (\S+) .*ui thread stalled (\d+)ms/gm)].filter(m => { const t = new Date(`${m[1]}T${m[2]}`).getTime(); return !c.starts.some(s => t >= s && t < s + 15000); }).map(m => [new Date(`${m[1]}T${m[2]}`).getTime(), +m[3]]).filter(x => x[1] > 2000), own = slow.filter(([t, ms]) => !busy(t - ms, t)).map(x => x[1]); if (own.length) out.push(`froze for over 2s, ${own.length} time(s), worst ${Math.max(...own)}ms`); c.excused = slow.length - own.length;
  return [...new Set(out)];
}
/** Whoever is meant by `open 1` and `do 1`, on the device that `set ben.on=...` or `--on` says. */
const person = async n => { const on = await knob(`${names[n]}.on`); return on === 'windows' ? new Client(n, names[n]) : on === 'iphone' ? new IPhone(n, names[n]) : new Phone(n, names[n], await device(on === 'android' ? 'auto' : on)); };
/** Who holds the device under test. With two people it is the friend, and Ana stays on Windows: both sides get tried. */
const cast = (s, on) => on === 'windows' ? {} : isPair(on) ? { 'ana.on': parts(on)[0], 'ben.on': parts(on)[1] } : { [s.people > 1 && s.star !== 'ana' ? 'ben.on' : 'ana.on']: on };
/** Why this scenario cannot run on this device, if it cannot. */
const unfit = (s, on) => !isPair(on) && s.on && !s.on.includes(/^(phone|emulator)$/.test(on) ? 'android' : on) ? `this test is only for ${and(s.on)}` : on === 'windows' ? null : isPair(on) ? (!(s.people > 1) ? 'needs two people' : parts(on)[0] !== 'windows' && s.host === 'windows' ? 'the lab can only host this on Windows' : parts(on).map(p => unfit(s, p)).find(Boolean) || null) : s.windows ? 'only exists on Windows' : s.without?.includes(on === 'iphone' ? 'iphone' : 'android') ? `the lab cannot do this on ${on === 'iphone' ? 'an iPhone' : 'Android'}` : null;
const parse = t => Object.fromEntries((t || '').split(/,(?=[a-z.-]+(?:=|,|$))/).filter(Boolean).map(p => { const i = p.indexOf('='); return i < 0 ? [p, 1] : [p.slice(0, i), p.slice(i + 1)]; }));
/** The build a client ran, so that later runs can tell a test that is moody from one that was repaired. */
const codeOf = c => { try { return c.ios ? fs.readFileSync(`${HOME}/ios/installed.json`, 'utf8') : c.phone ? JSON.parse(fs.readFileSync(`${HOME}/phone/from.json`)).commit : JSON.parse(fs.readFileSync(`${HOME}/build/from.json`)).commit; } catch { return null; } };
/** Tests that passed and also failed with one and the same build on this device, in the last ten days: once proves little there. The lab's own slips do not count. */
function moody(on) {
  const seen = {}, out = new Set(), since = new Date(Date.now() - 10 * 86400000).toISOString().slice(0, 10);
  for (const run of fs.readdirSync(`${HOME}/runs`).filter(n => n >= since)) { const at = `${HOME}/runs/${run}/${on}`; if (!fs.existsSync(at)) continue;
    for (const n of fs.readdirSync(at)) try { const r = JSON.parse(fs.readFileSync(`${at}/${n}/result.json`)); if (!r.code || /old build/.test(r.turned) || /^fetch failed|not connected|is locked|hands off|not open yet/.test(r.error || '') || r.alarms.some(a => /^the lab/.test(a))) continue;
      const k = (seen[`${r.name}|${r.code}`] ||= new Set()); k.add(!r.error && !r.alarms.length); if (k.size > 1) out.add(r.name); } catch {} }
  return out;
}
async function once(s, dir, seed, turned = '', build = 'build', held = {}) {
  fs.mkdirSync(dir, { recursive: true }); const clients = [], steps = [], t0 = Date.now(); let error = null; slips.length = 0; for (const k of Object.keys(began)) delete began[k];
  const ctx = { seed, client: async (o = {}) => { const n = clients.length, on = await knob(`${names[n]}.on`), c = on === 'windows' ? new Client(n, names[n]) : on === 'iphone' ? new IPhone(n, names[n]) : new Phone(n, names[n], null); clients.push(c); if (c.phone && !c.ios) c.dev = await device(on === 'android' ? 'auto' : on, clients.map(x => x.dev?.id));
      // `enter` and `watching` open the app, because they know who it is for. A test that signs in by itself says `signs: true`.
      if (s.signs) await c.start({ build, ...o }); else { c.later = { build, ...o }; c.tree = async () => { throw Object.assign(new Error('the app is not open yet: `enter` or `watching` comes first, or the test needs `signs: true`'), { final: true }); }; } return c; },
    step: m => { steps.push([Date.now(), m]); console.log(`  ${((Date.now() - t0) / 1000).toFixed(0).padStart(4)}s ${m}`); }, check: (ok, m) => { steps.push([Date.now(), (ok ? 'ok: ' : 'WRONG: ') + m]); console.log(`       ${ok ? 'ok' : 'WRONG'}: ${m}`); if (!ok) throw new Error(m); } };
  try { await s.run(ctx); } catch (e) { error = e.message; console.log(`  FAILED: ${e.message}`); }
  const result = { name: s.name, about: s.about, code: codeOf(clients[0]), seed, turned, ok: !error, error, seconds: Math.round((Date.now() - t0) / 1000), alarms: [], dir };
  // A bad line that nothing went over proves nothing, and must not count as a pass.
  result.used = await lines().catch(() => ({})); for (const who of new Set(Object.keys(held).map(k => k.match(/^(\w+)\.(ping|jitter|speed|loss|gaps)$/)?.[1]).filter(Boolean))) { const all = result.used[who], was = began[who], u = all && Object.fromEntries(Object.entries(all).map(([k, v]) => [k, v - (was?.[k] || 0)])); if (!u || u.bytes < 5000) result.alarms.push(`the lab: nothing went over ${who}'s bad line, so this run proves nothing`); else steps.push([Date.now(), `${who}'s line carried ${(u.bytes / 1e6).toFixed(1)} MB in ${u.connections} connections, ${u.refused} of them failed, ${u.held} pieces held up`]); }
  for (const c of clients) {
    if (!(await c.alive().catch(() => false))) result.alarms.push(`${c.name}: the app is gone or not answering`);
    try { await c.shot(`${dir}/${c.name}.png`); } catch {}
    let log = ''; try { log = c.log; } catch (e) { result.alarms.push(`the lab: no log from ${c.name}: ${String(e.message).split('\n')[0].slice(0, 150)}`); } fs.writeFileSync(`${dir}/${c.name}.log`, log); result.alarms.push(...alarms(c, log).map(a => `${c.name}: ${a}`)); if (c.excused) { result.excused = (result.excused || 0) + c.excused; steps.push([Date.now(), `${c.name} froze for over 2s ${c.excused} time(s) while the PC was at its limit: not counted`]); }
    if (error) try { fs.writeFileSync(`${dir}/${c.name}.screen.txt`, (await c.texts()).join('\n')); } catch {}
    try { c.stop(); } catch (e) { slip(e); }
  }
  result.alarms.push(...slips.splice(0).map(t => `the lab slipped: ${t.split('\n')[0].slice(0, 200)}`));
  result.lines = [...steps.map(([t, m]) => [t, '', m]), ...clients.flatMap(c => c.seen.map(e => [e.t, c.name, e.k + (e.pos != null ? ` at ${e.pos.toFixed(1)}s` : '')]))].sort((a, b) => a[0] - b[0]).map(([t, who, m]) => [new Date(t).toTimeString().slice(0, 8), who, m]);
  result.clients = clients.map(c => c.name); fs.writeFileSync(`${dir}/result.json`, JSON.stringify(result, null, 1)); return result;
}
function report(dir, rs, head = '') {
  const bad = r => !r.ok || r.alarms.length;
  fs.writeFileSync(`${dir}/report.html`, `<!doctype html><meta charset=utf8><title>Nuvio Z lab</title><style>body{font:15px/1.5 system-ui;background:#111;color:#ddd;max-width:1100px;margin:30px auto;padding:0 20px}summary{cursor:pointer;padding:10px;background:#1c1c1c;margin-top:6px;border-radius:6px}.bad{border-left:5px solid #e55}.good{border-left:5px solid #4b8}img{max-width:49%;margin:4px 0}td{padding:1px 10px 1px 0;vertical-align:top}.w{color:#f88}small{color:#888}</style><h1>${rs.filter(r => !bad(r)).length} of ${rs.length} passed</h1>${head}` +
    rs.map(r => `<details ${bad(r) ? 'open' : ''}><summary class=${bad(r) ? 'bad' : 'good'}><b>${esc(r.name)}</b> ${r.device ? `<b>${esc(r.device)}</b> ` : ''}${esc(r.about)} <small>${r.seconds}s, seed ${r.seed} ${esc(r.turned)}</small></summary>${r.error ? `<p class=w>${esc(r.error)}</p>` : ''}${r.alarms.map(a => `<p class=w>${esc(a)}</p>`).join('')}${r.clients.map(c => `<img src="${path.relative(dir, r.dir).replaceAll('\\', '/')}/${c}.png">`).join('')}<table>${r.lines.map(l => `<tr class=${/WRONG/.test(l[2]) ? 'w' : ''}><td>${l[0]}<td>${l[1]}<td>${esc(l[2])}`).join('')}</table></details>`).join(''));
}
const bad = r => !r.ok || r.alarms.length > 0, stamp = () => new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-'), and = l => l.length > 1 ? `${l.slice(0, -1).join(', ')} and ${l.at(-1)}` : l[0] || 'nothing', label = { windows: 'Windows', android: 'Android', phone: 'Android phone', emulator: 'Android emulator', iphone: 'iPhone' }; const nameIt = d => { if (isPair(d)) label[d] = `${label[parts(d)[0]]} hosts ${label[parts(d)[1]]}`; };
/** Can this device be used now? Its build when it can, and why not when it cannot. */
async function available(on) {
  if (isPair(on)) { const l = await Promise.all(parts(on).map(available)), no = l.findIndex(x => !x.build); return no < 0 ? { build: l.map(x => x.build).join('; '), emulator: l.some(x => x.emulator) } : { why: `${label[parts(on)[no]]}: ${l[no].why}` }; }
  if (on === 'windows') { const old = stale(); return old && !LAB_ALLOW_STALE ? { why: old } : { build: built() }; }
  if (on === 'iphone') { const i = await ready(), f = `${HOME}/ios/installed.json`, c = fs.existsSync(f) ? JSON.parse(fs.readFileSync(f)).commit : null; return i.version ? { build: `Debug ${i.version}${c ? `, ${c}` : ''}${c && stalePhone(c) ? ', OLDER THAN THE CODE' : ''}` } : { why: i.why }; }
  if (!fs.existsSync(APK)) return { why: 'there is no Android build. Run: node lab.mjs build phone' };
  const c = JSON.parse(fs.readFileSync(`${HOME}/phone/from.json`)).commit; if (stalePhone(c) && !LAB_ALLOW_STALE) return { why: `the code has changed since the Android build (${c}). Run: node lab.mjs build phone` };
  try { const d = await device(on === 'android' ? 'auto' : on); return { build: `${c} on ${d.emulator ? 'an emulator' : d.model}`, emulator: d.emulator }; } catch (e) { return { why: e.message }; }
}
/** Memory that Windows can still hand out, in GB: the smaller of what is free and what it may still promise. */
const spare = () => { try { return +execFileSync('powershell', ['-NoProfile', '-Command', '$o=Get-CimInstance Win32_OperatingSystem; [math]::Min($o.FreePhysicalMemory,$o.FreeVirtualMemory)'], { stdio: 'pipe' }).toString().trim() / 1048576; } catch { return 99; } };
/** The same command once per device, each in a lane of its own, all at the same time. Returns what each of them wrote down. */
async function together(devices, dir, people, can) {
  const go = devices.filter(d => can[d].build); for (const d of devices) console.log(can[d].build ? `${label[d]}: ${can[d].build}` : `${label[d]} IS LEFT OUT: ${can[d].why}`);
  if (go.length) await up(go.map(laneOf));
  // A Windows app takes up to 1.5 GB; with less than 4 GB to spare Windows starts closing things. What does not fit waits for another to finish.
  const need = d => 1.5 * (d === 'windows' ? people : isPair(d) ? parts(d).filter(p => p === 'windows').length + (people > 2 ? 1 : 0) : people - 1) + (can[d].emulator ? 1 : 0), busy = new Map(); let gb = spare() - 4;
  const taken = d => [...busy.keys()].some(b => hands(b).some(h => hands(d).includes(h))), room = d => !busy.size || (!taken(d) && gb >= need(d));
  const start = d => new Promise(ok => {
    const args = process.argv.slice(2), i = args.indexOf('--on'); if (i > 0) args.splice(i, 2); fs.mkdirSync(`${dir}/${d}`, { recursive: true });
    const c = spawn(process.execPath, [`${here}/lab.mjs`, ...args], { env: { ...process.env, LAB_LANE: String(laneOf(d)), LAB_DEVICE: d, LAB_DIR: `${dir}/${d}` }, stdio: ['ignore', 'pipe', 'pipe'] }), tag = `${d.padEnd(8)}| `; let rest = '';
    const out = b => { const l = (rest + b).split('\n'); rest = l.pop(); for (const x of l) if (x.trim()) console.log(tag + x); }; c.stdout.on('data', out); c.stderr.on('data', out); c.on('exit', code => { if (rest.trim()) console.log(tag + rest); can[d].code = code; busy.delete(d); gb += need(d); ok(); });
  });
  const waiting = [...go], told = new Set(); while (waiting.length || busy.size) { // whatever fits now starts; the rest waits for a phone or for memory
    const i = waiting.findIndex(room); if (i >= 0) { const [d] = waiting.splice(i, 1); gb -= need(d); busy.set(d, start(d)); continue; }
    for (const d of waiting) if (!told.has(d)) { told.add(d); console.log(`${label[d]} waits: ${taken(d) ? 'its phone is in use' : 'not enough memory for all at once'}`); } await Promise.race(busy.values()); }
  for (const d of go) try { Object.assign(can[d], JSON.parse(fs.readFileSync(`${dir}/${d}/done.json`))); } catch { can[d].why = 'its run broke off, see above'; }
  return can;
}
/** One row per scenario and condition, one column per device. */
const row = r => r.condition && r.condition !== 'normal' ? `${r.name}, ${r.condition}` : r.name;
function grid(can) {
  const rows = [...new Set(Object.values(can).flatMap(c => [...(c.rs || []).filter(r => r.build !== 'base').map(row), ...(c.skipped || []).map(k => k.name)]))].sort((a, b) => a.split(', ')[0].localeCompare(b.split(', ')[0])), cols = Object.keys(can);
  const cell = (n, d) => { if (!can[d].rs) return 'NOT TESTED'; const l = can[d].rs.filter(r => row(r) === n && r.build !== 'base'); return l.length ? `${l.some(bad) ? 'FAIL' : 'pass'} ${l.filter(r => !bad(r)).length}/${l.length}` : can[d].skipped?.some(k => k.name === n.split(', ')[0]) ? 'not possible' : '-'; };
  return [['', ...cols.map(d => label[d])], ...rows.map(n => [n, ...cols.map(d => cell(n, d))])];
}
const show = g => g.map(r => r.map((c, i) => c.padEnd(i ? Math.max(18, g[0][i].length + 2) : 40)).join('')).join('\n'), table = g => `<table>${g.map(r => `<tr>${r.map(c => `<td class=${/FAIL|NOT TESTED/.test(c) ? 'w' : ''}>${esc(c)}`).join('')}`).join('')}</table>`;
const done = x => { if (process.env.LAB_DIR) fs.writeFileSync(`${process.env.LAB_DIR}/done.json`, JSON.stringify(x)); };
const chosen = (list, want, area) => { for (const w of want) if (/=/.test(w) || !(w === 'all' || list.some(s => s.name.startsWith(w) || (area && s.area === w)))) { console.log(/=/.test(w) ? `"${w}" stands alone: knobs go in one --set, with commas between them` : `nothing here is called "${w}"`); return null; } return list.filter(s => want.some(w => w === 'all' ? !s.manual : (area && s.area === w) || s.name.startsWith(w))); };
/** Which conditions were tried and which bad connections were not, per device. */
const conditionsTold = (kind, on, can) => kind !== 'test' ? ['Tried on a good connection only, unless --set says otherwise: `test` is what tries the bad ones.'] : on.flatMap(d => [`${label[d]}: tried on ${can[d].tried?.join(', ') || 'nothing'}`, ...(can[d].missing?.length ? [`${label[d]}: NOT TRIED on ${can[d].missing.join(', ')}`] : []), ...(can[d].out?.length ? [`${label[d]}: left out by hand: ${can[d].out.join(', ')}`] : []), ...(can[d].lost ? [`${label[d]}: ${can[d].lost}`] : []), ...(can[d].excused ? [`${label[d]}: ${can[d].excused} freezes of over 2 s were not counted, because the PC was at its limit`] : [])]);
/** Everything a person may have to put right, said before anything starts. False: do not start. */
async function clear(devices, people, can) {
  // The lab cannot see whether Do Not Disturb is on, and without it a press can open somebody's message (2026-12-27). So a person says it, each time.
  for (const d of devices) can[d] = parts(d).includes('iphone') && !rest.includes('--dnd') ? { why: 'ask whether Do Not Disturb is on on the iPhone, and add --dnd when it is' } : await available(d); const { stop, tell } = check(devices, can, people), anyway = rest.includes('--anyway');
  for (const t of stop) console.log(`${anyway ? 'IN THE WAY' : 'FIRST'}: ${t}`); for (const t of tell) console.log(`note: ${t}`); if (!stop.length) console.log('nothing stands in the way'); return !stop.length || anyway;
}
/** What each device found, then one verdict for all of them. */
async function many(devices, kind, want) {
  const can0 = {}; if (!await clear(devices, Math.max(...chosen(await allScenarios(), want, true).map(s => s.people || 1)), can0)) { console.log('\nNOT STARTED. Put this right, name fewer devices with --on, or add --anyway to go on without what is missing.'); return 4; }
  const dir = `${HOME}/runs/${stamp()}-${want.join('-').slice(0, 60)}`; fs.mkdirSync(dir, { recursive: true }); const t0 = Date.now(), people = Math.max(...chosen(await allScenarios(), want, true).map(s => s.people || 1)), can = await together(devices, dir, people, can0), all = Object.entries(can).flatMap(([d, c]) => (c.rs || []).map(r => ({ ...r, device: label[d] }))), g = grid(can);
  const out = devices.filter(d => !can[d].rs), broke = devices.filter(d => can[d].rs?.length && (kind === 'test' ? can[d].fresh : can[d].rs.some(bad))), empty = devices.filter(d => can[d].rs && !can[d].rs.length), fine = devices.filter(d => ![...out, ...broke, ...empty].includes(d));
  // GOOD is only for what was tried on bad connections too. `run` never does that by itself.
  const lineless = fine.filter(d => kind !== 'test' || can[d].missing?.length), good = fine.filter(d => !lineless.includes(d));
  const head = broke.length ? `NOT GOOD on ${and(broke.map(d => label[d]))}` : good.length ? `GOOD on ${and(good.map(d => label[d]))}` : fine.length ? `NOT FINISHED: no fault on ${and(fine.map(d => label[d]))}, but not tried on every bad connection` : 'NOTHING WAS TESTED';
  const text = [head, ...(broke.length && fine.length ? [`${lineless.length ? 'No fault' : 'Good'} on ${and(fine.map(d => label[d]))}.`] : []), ...conditionsTold(kind, devices.filter(d => can[d].rs), can), ...out.map(d => `NOT TESTED on ${label[d]}: ${can[d].why}`), ...empty.map(d => `NOT TESTED on ${label[d]}: nothing here can run there`), `${all.length} runs in ${Math.round((Date.now() - t0) / 60000)} min.`, ...devices.filter(d => can[d].rs).map(d => `${label[d]}: ${can[d].build}`), ...Object.entries(can).flatMap(([d, c]) => (c.notes || []).map(n => `- ${label[d]}: ${n}`))];
  report(dir, all, `<h2>${esc(head)}</h2>${table(g)}${text.slice(1).map(t => `<p>${esc(t)}</p>`).join('')}`); fs.writeFileSync(`${dir}/verdict.txt`, `${text.join('\n')}\n\n${show(g)}`);
  console.log(`\n${show(g)}\n\n${text.join('\n')}\n\n${path.resolve(dir, 'report.html')}`); return broke.length || !fine.length ? 1 : out.length || lineless.length ? 3 : 0;
}
/** A phone can drop off in the middle of a long run. Waits up to 20 minutes for it to come back; without it nothing more is tried, instead of a hundred failures that say nothing. */
async function gone(on) {
  if (on === 'windows') return null; const t0 = Date.now(); let why = null;
  for (;;) { const a = await available(on); if (a.build) { if (why) console.log('it is back'); return null; } if (!why) console.log(`WAITING FOR ${label[on] || on}: ${a.why}`); why = a.why; if (Date.now() - t0 > 1200000) return why; await new Promise(r => setTimeout(r, 15000)); }
}
/** Is this feature good on this device? Its scenarios on a good line and on every bad one; with --full in every condition, and then
 *  one pass over everything else to see that nothing broke. */
async function test(want) {
  const full = rest.includes('--full'), only = flag('in'), out = (flag('skip') || '').split(',').filter(Boolean), seed = +flag('seed', Date.now() % 100000), times = (t => t && +t)(flag('times')), goOn = flag('go-on'), on = DEVICE, list = await all(), named = chosen(list, want, true), mine = named.filter(s => !out.includes(s.name)), dir = process.env.LAB_DIR;
  // Once each. Three times for what is known to go wrong only now and then: `moody: true` in the test, or seen in earlier runs of one build.
  const quick = rest.includes('--quick'), sometimes = quick ? new Set() : moody(on), often = s => times ?? (!quick && (s.moody || sometimes.has(s.name)) ? 3 : 1); { const l = mine.filter(s => often(s) > 1 && !times).map(s => s.name); if (l.length) console.log(`three times each, because they fail only now and then: ${l.join(', ')}`); }
  const which = only ? only.split(',') : full ? Object.keys(conditions) : rest.includes('--quick') ? ['normal'] : ['normal', ...badLines], plan = [], skipped = mine.filter(s => unfit(s, on)).map(s => ({ name: s.name, why: unfit(s, on) }));
  for (const n of which) { const c = conditions[n]; if (!c) throw new Error(`no condition "${n}": ${Object.keys(conditions).join(', ')}`);
    for (const s of mine) if (!unfit(s, on) && fits(n, s)) for (let i = 0; i < often(s); i++) plan.push([s, n, c, seed + i]); }
  if (full && !only) for (const s of list.filter(s => !named.includes(s) && !s.manual && !unfit(s, on))) plan.push([s, 'normal', conditions.normal, seed, true]);
  const tried = which.filter(n => plan.some(p => p[1] === n && !p[4])), missing = badLines.filter(n => !which.includes(n) && mine.some(s => !unfit(s, on) && fits(n, s)));
  // --go-on <runs folder,...>: what was settled there stays, the rest is tried (again). Settled: passed, or three tries whose failures all have a reason of the app's own.
  const before = (goOn || '').split(',').filter(Boolean).reverse().map(d => `${HOME}/runs/${d}/${on}`).filter(d => fs.existsSync(d)).map(from => { const m = {}; for (const n of fs.readdirSync(from)) { const f = `${from}/${n}/result.json`; if (!fs.existsSync(f)) continue; const r = JSON.parse(fs.readFileSync(f)); if (/old build/.test(r.turned)) continue; r.condition = r.turned; (m[`${r.name}, ${r.condition}`] ||= []).push(r); } return m; });
  const settled = p => before.map(m => m[`${p[0].name}, ${p[1]}`]).find(l => { const wrong = l?.filter(bad); return l && (!wrong.length || (l.length === 3 && wrong.every(r => r.error && !/^fetch failed|not connected|is locked/.test(r.error)))); });
  const rs = [], base = on === 'windows' && !rest.includes('--no-old') && fs.existsSync(`${HOME}/base/Nuvio Z Debug`), findings = [], undone = []; let lost = null, lostAt = ''; console.log(`${plan.length} runs`);
  const go = async ([s, n, c, sd, other], which, fresh) => { await pin({ ...cast(s, on), ...aim(c.knobs, s), ...(fresh ? { start: 'fresh' } : {}) }); console.log(`\n${s.name}, ${n}: ${c.about}${which ? ' (the old build)' : ''}`); const r = await once(s, `${dir}/${rs.length + 1}-${s.name}-${n}${which ? '-old' : ''}`, sd, `${n}${which ? ', old build' : ''}`, which || 'build', aim(c.knobs, s)); Object.assign(r, { condition: n, other, build: which }); return r; };
  for (const p of plan) {
    // Already known to fail here; and what always fails on a good line says nothing new on a bad one.
    const known = findings.find(f => f.name === p[0].name && (f.condition === p[1] || (f.condition === 'normal' && f.n === 3))); if (known) { if (known.condition !== p[1]) (known.untried ||= new Set()).add(p[1]); continue; }
    const old = settled(p); if (!old && !lost && (lost = await gone(on))) lostAt = new Date().toTimeString().slice(0, 5); if (!old && lost) { undone.push(p); continue; } if (old) { rs.push(...old); const w = old.filter(bad); if (w.length) findings.push({ name: p[0].name, condition: p[1], why: [w[0].error, ...w[0].alarms].filter(Boolean).join('; '), n: w.length, before: null, other: p[4] }); continue; }
    const r = await go(p); rs.push(r); if (!bad(r)) continue;
    let n = 1; for (let i = 0; i < 2; i++) { if (lost ||= await gone(on)) { lostAt ||= new Date().toTimeString().slice(0, 5); break; } const again = await go(p, undefined, i === 1); rs.push(again); n += bad(again) ? 1 : 0; } // same seed: always, or only sometimes? The last one signs in anew, so that a stored start cannot be the reason.
    let before = null; if (base) { before = 0; for (let i = 0; i < (n === 3 ? 1 : 3) && !before; i++) before = bad(await go(p, 'base')) ? 1 : 0; } // a phone has one build only, so there is nothing to compare with
    findings.push({ name: r.name, condition: r.condition, why: [r.error, ...r.alarms].filter(Boolean).join('; '), n, before, other: r.other });
  }
  await pin({}); const fresh = findings.filter(f => !f.before).length, excused = rs.reduce((n, r) => n + (r.excused || 0), 0);
  for (const [, n] of undone) if (badLines.includes(n) && !missing.includes(n)) missing.push(n); done({ rs, skipped, fresh, tried, missing, excused, lost: lost && `gone since ${lostAt} (${lost}), so ${undone.length} tests were not done`, out: named.filter(s => out.includes(s.name)).map(s => s.name), notes: findings.map(f => `${f.name}, ${f.condition}: failed ${f.n} of 3${f.before === null ? '' : f.before ? ', and the old build fails too' : ', and the old build does not'}${f.other ? ' (not part of this feature)' : ''}${f.untried ? ` (so not tried on: ${[...f.untried].join(', ')})` : ''}. ${f.why}`) }); return fresh ? 1 : 0;
}
/** The named scenarios, as often and with the knobs asked for. */
async function run(pick) {
  const times = +flag('times', 1), seed0 = +flag('seed', Date.now() % 100000), fixed = parse(flag('set', '')), sweep = flag('sweep'), dir = process.env.LAB_DIR || `${HOME}/runs/${stamp()}`, rs = [], on = DEVICE || 'windows', skipped = pick.filter(s => unfit(s, on)).map(s => ({ name: s.name, why: unfit(s, on) }));
  for (const k of skipped) console.log(`${k.name} is left out: ${k.why}`); fs.mkdirSync(dir, { recursive: true });
  const [sk, sv] = sweep ? [sweep.slice(0, sweep.indexOf('=')), sweep.slice(sweep.indexOf('=') + 1).split(',')] : [null, [null]];
  for (const v of sv) { const p = Object.fromEntries(Object.entries(sk ? { ...fixed, [sk]: v } : fixed).flatMap(([k, v]) => v === 1 && conditions[k] ? Object.entries(conditions[k].knobs) : [[k, v]])), turned = Object.entries(p).map(([k, v]) => v === 1 ? k : `${k}=${v}`).join(' ');
    for (let i = 0; i < times; i++) for (const s of pick) { if (unfit(s, on)) continue; const held = aim(p, s); await pin({ ...cast(s, on), ...held }); console.log(`\n${s.name} (${i + 1}/${times}) ${turned}`); rs.push(await once(s, `${dir}/${rs.length + 1}-${s.name}`, seed0 + i, turned, rest.includes('--old') ? 'base' : 'build', held)); report(dir, rs); } }
  await pin({}); done({ rs, skipped, notes: rs.filter(bad).map(r => `${r.name} ${r.turned}: ${[r.error, ...r.alarms].filter(Boolean).join('; ')}`) });
  console.log('\n' + rs.map(r => `${bad(r) ? 'FAIL' : 'pass'}  ${r.name}  ${r.turned}  ${r.seconds}s  ${r.error || ''} ${r.alarms.join('; ')}`).join('\n') + (process.env.LAB_DIR ? '' : `\n\n${path.resolve(dir, 'report.html')}`)); return rs.every(r => !bad(r)) ? 0 : 1;
}
const devices = (t, d) => { const l = (t || d).split(','), odd = l.filter(x => !known(x)); if (odd.length) { console.log(`no device "${odd}": windows, android (phone, emulator), iphone, or two with a plus, host first: android+iphone`); return null; } l.forEach(nameIt); return l; };
if (cmd === 'up') { await up(); await leave(0);
} else if (cmd === 'check') { const l = devices(flag('on'), 'windows,android,iphone'); await leave(l && await clear(l, 2, {}) ? 0 : 4);
} else if (cmd === 'build') { rest[0] === 'phone' ? buildPhone() : build(rest[0]); await leave(0);
} else if (cmd === 'test') { // on every device unless --on names some
  const on = devices(flag('on'), 'windows,android,iphone'), want = rest.filter((r, i) => !r.startsWith('--') && !['--in', '--seed', '--skip', '--times', '--go-on'].includes(rest[i - 1])), list = await all();
  if (!on || !want.length || !chosen(list, want, true)) { console.log('Nothing tests this yet? Write scenarios/<feature>.mjs first (README.md shows how), then run this again.'); await leave(2); }
  await leave(process.env.LAB_DIR ? await test(want) : await many(on, 'test', want));
} else if (cmd === 'run') { // here, or with --on on several devices at once
  const on = flag('on'), l = on && devices(on), want = rest.filter((r, i) => !r.startsWith('--') && !['--times', '--seed', '--set', '--sweep'].includes(rest[i - 1])), pick = chosen(await all(), want.length ? want : ['all'], true);
  if (!pick || (on && !l)) await leave(2); if (!on && !process.env.LAB_DIR) await up();
  await leave(on ? await many(l, 'run', want.length ? want : ['all']) : await run(pick));
} else if (cmd === 'set') { await set(parse(rest.join(','))); await leave(0);
} else if (cmd === 'knobs') { for (const k of await knobList()) console.log(`  ${k.name.padEnd(20)} ${String(k.value).padEnd(28)} ${k.about}${k.options ? ` (${k.options.join(', ')})` : ''}`); await leave(0);
} else if (cmd === 'open') { flag('on'); await up(); if (DEVICE && !isPair(DEVICE)) await set({ [`${names[+(rest[0] || 0)]}.on`]: DEVICE }); const c = await person(+(rest[0] || 0)); await c.start({ fresh: rest[1] !== 'keep' }); if (rest[1] && rest[1] !== 'keep') { const { enter, mode } = await import('./lib/steps.mjs'); await enter(c, rest[1]); const how = await knob('playback'); if (how !== 'Classic') await mode(c, how); /* a new account starts in Classic */ } await leave(0);
} else if (cmd === 'do') { // do <client> <method> [args...] : e.g. do 0 click "Get started"
  const c = (await person(+rest[0])).attach(), v = await c[rest[1]](...rest.slice(2).map(a => /^\/.*\/$/.test(a) ? new RegExp(a.slice(1, -1)) : a)); if (v !== undefined) console.log(typeof v === 'string' ? v : JSON.stringify(v)); await leave(0);
} else if (cmd === 'close') { for (const [i, n] of names.entries()) try { (await person(i)).attach().stop(); } catch {} await leave(0);
} else { console.log('up      build   build phone   check [--on windows,android,iphone]      check: what stands in the way of a run\n--dnd: Do Not Disturb is on on the iPhone (ask first)   --anyway: go on without the devices that are missing\ntest <feature|area|all> [--on windows,android,iphone]      on a good line and on every bad one, all devices at once; android+iphone = Android hosts, iPhone joins\n     --quick good line only   --full every condition and everything else   --in slow-line,far-friend   --skip <test,test>   --times 3   --no-old   --go-on <runs folder>\nrun [names|area|all] [--on windows,android,iphone] [--times 20] [--seed 7] [--set ben.ping=300,far-friend] [--sweep ben.ping=0,150,600]\nknobs   set ben.ping=300 a.mode=freeze   open <n> [email]   do <n> <method> ...   close\n'); for (const s of await all().catch(e => (console.log(e.message), []))) console.log(`  ${s.name.padEnd(26)} ${s.about}`); }
