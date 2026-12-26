#!/usr/bin/env node
// The Nuvio Z lab. `node lab.mjs` lists what it can do; README.md explains it.
import fs from 'node:fs'; import path from 'node:path'; import { spawn, execFileSync } from 'node:child_process'; import { pathToFileURL } from 'node:url';
import { Client, HOME, pin, set, get, knob, all as knobList } from './lib/client.mjs'; import { Phone, APK, device } from './lib/phone.mjs'; import { IPhone, ready } from './lib/iphone.mjs'; import { conditions, quick } from './lib/conditions.mjs'; import { up, build, buildPhone, built, stale, stalePhone } from './lib/setup.mjs'; import { DEVICE, LANES } from './lib/lane.mjs';
// Leaving right after a request trips a bug in Node on Windows and loses the exit code.
const leave = async code => { await new Promise(r => setTimeout(r, 300)); process.exit(code); };
const { LAB_ALLOW_STALE } = process.env;
const [cmd, ...rest] = process.argv.slice(2), here = import.meta.dirname, flag = (n, d) => { const i = rest.indexOf('--' + n); return i < 0 ? d : rest.splice(i, 2)[1]; };
const all = async () => { const r = []; for (const f of fs.readdirSync(`${here}/scenarios`).filter(f => f.endsWith('.mjs')).sort()) r.push(...(await import(pathToFileURL(`${here}/scenarios/${f}`))).default); return r; };
const allScenarios = all, names = ['ana', 'ben', 'cyd', 'dia'], esc = s => String(s).replace(/[&<>]/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;' })[m]);

/** What must never happen, whatever the scenario was doing. */
function alarms(c, log) {
  const out = [];
  for (const m of log.matchAll(/^.*(Exception in thread|FATAL|Uncaught|OutOfMemoryError|EXCEPTION_ACCESS_VIOLATION|player page threw).*$/gm)) out.push('log: ' + m[0].slice(0, 220));
  let since = 0; const end = Date.now();
  for (const [i, e] of c.seen.entries()) { const stop = c.seen[i + 1]?.t ?? end; if (/spinner|loading screen/.test(e.k) && !/pill|problem/.test(e.k)) { since ||= e.t; if (stop - since > 45000) { out.push(`a spinner with no explanation for ${Math.round((stop - since) / 1000)}s`); since = Infinity; } } else since = 0; }
  // Starting takes the app a few seconds of standing still, each time it is started; from then on every freeze counts.
  const slow = [...log.matchAll(/^(\S+) (\S+) .*ui thread stalled (\d+)ms/gm)].filter(m => { const t = new Date(`${m[1]}T${m[2]}`).getTime(); return !c.starts.some(s => t >= s && t < s + 15000); }).map(m => +m[3]).filter(x => x > 2000); if (slow.length) out.push(`froze for over 2s, ${slow.length} time(s), worst ${Math.max(...slow)}ms`);
  return [...new Set(out)];
}
/** Whoever is meant by `open 1` and `do 1`, on the device that `set ben.on=...` or `--on` says. */
const person = async n => { const on = await knob(`${names[n]}.on`); return on === 'windows' ? new Client(n, names[n]) : on === 'iphone' ? new IPhone(n, names[n]) : new Phone(n, names[n], await device(on === 'android' ? 'auto' : on)); };
/** Who holds the device under test. With two people it is the friend, and Ana stays on Windows: both sides get tried. */
const cast = (s, on) => on === 'windows' ? {} : { [s.people > 1 && s.star !== 'ana' ? 'ben.on' : 'ana.on']: on };
/** Why this scenario cannot run on this device, if it cannot. */
const unfit = (s, on) => on === 'windows' ? null : s.windows ? 'only exists on Windows' : s.without?.includes(on === 'iphone' ? 'iphone' : 'android') ? `the lab cannot do this on ${on === 'iphone' ? 'an iPhone' : 'Android'}` : null;
const parse = t => Object.fromEntries((t || '').split(/,(?=[a-z.-]+(?:=|,|$))/).filter(Boolean).map(p => { const i = p.indexOf('='); return i < 0 ? [p, 1] : [p.slice(0, i), p.slice(i + 1)]; }));
async function once(s, dir, seed, turned = '', build = 'build') {
  fs.mkdirSync(dir, { recursive: true }); const clients = [], steps = [], t0 = Date.now(); let error = null;
  const ctx = { seed, client: async (o = {}) => { const n = clients.length, on = await knob(`${names[n]}.on`), c = on === 'windows' ? new Client(n, names[n]) : on === 'iphone' ? new IPhone(n, names[n]) : new Phone(n, names[n], null); clients.push(c); if (c.phone && !c.ios) c.dev = await device(on === 'android' ? 'auto' : on, clients.map(x => x.dev?.id)); await c.start({ build, ...o }); return c; },
    step: m => { steps.push([Date.now(), m]); console.log(`  ${((Date.now() - t0) / 1000).toFixed(0).padStart(4)}s ${m}`); }, check: (ok, m) => { steps.push([Date.now(), (ok ? 'ok: ' : 'WRONG: ') + m]); console.log(`       ${ok ? 'ok' : 'WRONG'}: ${m}`); if (!ok) throw new Error(m); } };
  try { await s.run(ctx); } catch (e) { error = e.message; console.log(`  FAILED: ${e.message}`); }
  const result = { name: s.name, about: s.about, seed, turned, ok: !error, error, seconds: Math.round((Date.now() - t0) / 1000), alarms: [], dir };
  for (const c of clients) {
    if (!(await c.alive())) result.alarms.push(`${c.name}: the app is gone or not answering`);
    try { await c.shot(`${dir}/${c.name}.png`); } catch {}
    const log = c.log; fs.writeFileSync(`${dir}/${c.name}.log`, log); result.alarms.push(...alarms(c, log).map(a => `${c.name}: ${a}`));
    if (error) try { fs.writeFileSync(`${dir}/${c.name}.screen.txt`, (await c.texts()).join('\n')); } catch {}
    c.stop();
  }
  result.lines = [...steps.map(([t, m]) => [t, '', m]), ...clients.flatMap(c => c.seen.map(e => [e.t, c.name, e.k + (e.pos != null ? ` at ${e.pos.toFixed(1)}s` : '')]))].sort((a, b) => a[0] - b[0]).map(([t, who, m]) => [new Date(t).toTimeString().slice(0, 8), who, m]);
  result.clients = clients.map(c => c.name); fs.writeFileSync(`${dir}/result.json`, JSON.stringify(result, null, 1)); return result;
}
function report(dir, rs, head = '') {
  const bad = r => !r.ok || r.alarms.length;
  fs.writeFileSync(`${dir}/report.html`, `<!doctype html><meta charset=utf8><title>Nuvio Z lab</title><style>body{font:15px/1.5 system-ui;background:#111;color:#ddd;max-width:1100px;margin:30px auto;padding:0 20px}summary{cursor:pointer;padding:10px;background:#1c1c1c;margin-top:6px;border-radius:6px}.bad{border-left:5px solid #e55}.good{border-left:5px solid #4b8}img{max-width:49%;margin:4px 0}td{padding:1px 10px 1px 0;vertical-align:top}.w{color:#f88}small{color:#888}</style><h1>${rs.filter(r => !bad(r)).length} of ${rs.length} passed</h1>${head}` +
    rs.map(r => `<details ${bad(r) ? 'open' : ''}><summary class=${bad(r) ? 'bad' : 'good'}><b>${esc(r.name)}</b> ${r.device ? `<b>${esc(r.device)}</b> ` : ''}${esc(r.about)} <small>${r.seconds}s, seed ${r.seed} ${esc(r.turned)}</small></summary>${r.error ? `<p class=w>${esc(r.error)}</p>` : ''}${r.alarms.map(a => `<p class=w>${esc(a)}</p>`).join('')}${r.clients.map(c => `<img src="${path.relative(dir, r.dir).replaceAll('\\', '/')}/${c}.png">`).join('')}<table>${r.lines.map(l => `<tr class=${/WRONG/.test(l[2]) ? 'w' : ''}><td>${l[0]}<td>${l[1]}<td>${esc(l[2])}`).join('')}</table></details>`).join(''));
}
const bad = r => !r.ok || r.alarms.length > 0, stamp = () => new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-'), and = l => l.length > 1 ? `${l.slice(0, -1).join(', ')} and ${l.at(-1)}` : l[0] || 'nothing', label = { windows: 'Windows', android: 'Android', phone: 'Android phone', emulator: 'Android emulator', iphone: 'iPhone' };
/** Can this device be used now? Its build when it can, and why not when it cannot. */
async function available(on) {
  if (on === 'windows') { const old = stale(); return old && !LAB_ALLOW_STALE ? { why: old } : { build: built() }; }
  if (on === 'iphone') { const i = await ready(), f = `${HOME}/ios/installed.json`, c = fs.existsSync(f) ? JSON.parse(fs.readFileSync(f)).commit : null; return i.version ? { build: `Debug ${i.version}${c ? `, ${c}` : ''}${c && stalePhone(c) ? ', OLDER THAN THE CODE' : ''}` } : { why: i.why }; }
  if (!fs.existsSync(APK)) return { why: 'there is no Android build. Run: node lab.mjs build phone' };
  const c = JSON.parse(fs.readFileSync(`${HOME}/phone/from.json`)).commit; if (stalePhone(c) && !LAB_ALLOW_STALE) return { why: `the code has changed since the Android build (${c}). Run: node lab.mjs build phone` };
  try { const d = await device(on === 'android' ? 'auto' : on); return { build: `${c} on ${d.emulator ? 'an emulator' : d.model}`, emulator: d.emulator }; } catch (e) { return { why: e.message }; }
}
/** Memory that Windows can still hand out, in GB: the smaller of what is free and what it may still promise. */
const spare = () => { try { return +execFileSync('powershell', ['-NoProfile', '-Command', '$o=Get-CimInstance Win32_OperatingSystem; [math]::Min($o.FreePhysicalMemory,$o.FreeVirtualMemory)'], { stdio: 'pipe' }).toString().trim() / 1048576; } catch { return 99; } };
/** The same command once per device, each in a lane of its own, all at the same time. Returns what each of them wrote down. */
async function together(devices, dir, people) {
  const can = {}; for (const d of devices) can[d] = await available(d);
  const go = devices.filter(d => can[d].build); for (const d of devices) console.log(can[d].build ? `${label[d]}: ${can[d].build}` : `${label[d]} IS LEFT OUT: ${can[d].why}`);
  if (go.length) await up(go.map(d => LANES[d]));
  // A Windows app takes up to 1.5 GB; with less than 4 GB to spare Windows starts closing things. What does not fit waits for another to finish.
  const need = d => 1.5 * (d === 'windows' ? people : people - 1) + (can[d].emulator ? 1 : 0), busy = new Map(); let gb = spare() - 4;
  const room = async d => { for (let told = false; busy.size && gb < need(d); told = true) { if (!told) console.log(`${label[d]} waits: not enough memory for all at once`); await Promise.race(busy.values()); } gb -= need(d); };
  const start = d => new Promise(ok => {
    const args = process.argv.slice(2), i = args.indexOf('--on'); if (i > 0) args.splice(i, 2); fs.mkdirSync(`${dir}/${d}`, { recursive: true });
    const c = spawn(process.execPath, [`${here}/lab.mjs`, ...args], { env: { ...process.env, LAB_LANE: String(LANES[d]), LAB_DEVICE: d, LAB_DIR: `${dir}/${d}` }, stdio: ['ignore', 'pipe', 'pipe'] }), tag = `${d.padEnd(8)}| `; let rest = '';
    const out = b => { const l = (rest + b).split('\n'); rest = l.pop(); for (const x of l) if (x.trim()) console.log(tag + x); }; c.stdout.on('data', out); c.stderr.on('data', out); c.on('exit', code => { if (rest.trim()) console.log(tag + rest); can[d].code = code; busy.delete(d); gb += need(d); ok(); });
  });
  for (const d of go) { await room(d); busy.set(d, start(d)); } await Promise.all(busy.values());
  for (const d of go) try { Object.assign(can[d], JSON.parse(fs.readFileSync(`${dir}/${d}/done.json`))); } catch { can[d].why = 'its run broke off, see above'; }
  return can;
}
/** One row per scenario, one column per device. */
function grid(can) {
  const rows = [...new Set(Object.values(can).flatMap(c => [...(c.rs || []).map(r => r.name), ...(c.skipped || []).map(k => k.name)]))], cols = Object.keys(can);
  const cell = (n, d) => { if (!can[d].rs) return 'NOT TESTED'; const l = can[d].rs.filter(r => r.name === n && r.build !== 'base'); return l.length ? `${l.some(bad) ? 'FAIL' : 'pass'} ${l.filter(r => !bad(r)).length}/${l.length}` : can[d].skipped?.some(k => k.name === n) ? 'not possible' : '-'; };
  return [['', ...cols.map(d => label[d])], ...rows.map(n => [n, ...cols.map(d => cell(n, d))])];
}
const show = g => g.map(r => r.map((c, i) => c.padEnd(i ? 18 : 28)).join('')).join('\n'), table = g => `<table>${g.map(r => `<tr>${r.map(c => `<td class=${/FAIL|NOT TESTED/.test(c) ? 'w' : ''}>${esc(c)}`).join('')}`).join('')}</table>`;
const done = x => { if (process.env.LAB_DIR) fs.writeFileSync(`${process.env.LAB_DIR}/done.json`, JSON.stringify(x)); };
const chosen = (list, want, area) => { for (const w of want) if (/=/.test(w) || !(w === 'all' || list.some(s => s.name.startsWith(w) || (area && s.area === w)))) { console.log(/=/.test(w) ? `"${w}" stands alone: knobs go in one --set, with commas between them` : `nothing here is called "${w}"`); return null; } return list.filter(s => want.some(w => w === 'all' ? !s.manual : (area && s.area === w) || s.name.startsWith(w))); };
/** What each device found, then one verdict for all of them. */
async function many(devices, kind, want) {
  const dir = `${HOME}/runs/${stamp()}-${want.join('-').slice(0, 60)}`; fs.mkdirSync(dir, { recursive: true }); const t0 = Date.now(), people = Math.max(...chosen(await allScenarios(), want, true).map(s => s.people || 1)), can = await together(devices, dir, people), all = Object.entries(can).flatMap(([d, c]) => (c.rs || []).map(r => ({ ...r, device: label[d] }))), g = grid(can);
  const out = devices.filter(d => !can[d].rs), broke = devices.filter(d => can[d].rs?.length && (kind === 'test' ? can[d].fresh : can[d].rs.some(bad))), empty = devices.filter(d => can[d].rs && !can[d].rs.length), fine = devices.filter(d => ![...out, ...broke, ...empty].includes(d));
  const head = broke.length ? `NOT GOOD on ${and(broke.map(d => label[d]))}` : fine.length ? `GOOD on ${and(fine.map(d => label[d]))}` : 'NOTHING WAS TESTED';
  const text = [head, ...(broke.length && fine.length ? [`Good on ${and(fine.map(d => label[d]))}.`] : []), ...out.map(d => `NOT TESTED on ${label[d]}: ${can[d].why}`), ...empty.map(d => `NOT TESTED on ${label[d]}: nothing here can run there`), `${all.length} runs in ${Math.round((Date.now() - t0) / 60000)} min.`, ...devices.filter(d => can[d].rs).map(d => `${label[d]}: ${can[d].build}`), ...Object.entries(can).flatMap(([d, c]) => (c.notes || []).map(n => `- ${label[d]}: ${n}`))];
  report(dir, all, `<h2>${esc(head)}</h2>${table(g)}${text.slice(1).map(t => `<p>${esc(t)}</p>`).join('')}`); fs.writeFileSync(`${dir}/verdict.txt`, `${text.join('\n')}\n\n${show(g)}`);
  console.log(`\n${show(g)}\n\n${text.join('\n')}\n\n${path.resolve(dir, 'report.html')}`); return broke.length || !fine.length ? 1 : out.length ? 3 : 0;
}
/** Is this feature good on this device? Its scenarios in every condition that fits, then one pass over everything else to see that nothing broke. */
async function test(want) {
  const full = !rest.includes('--quick'), only = flag('in'), seed = +flag('seed', Date.now() % 100000), on = DEVICE, list = await all(), mine = chosen(list, want, true), dir = process.env.LAB_DIR;
  const which = only ? only.split(',') : full ? Object.keys(conditions) : quick, plan = [], skipped = mine.filter(s => unfit(s, on)).map(s => ({ name: s.name, why: unfit(s, on) }));
  for (const n of which) { const c = conditions[n]; if (!c) throw new Error(`no condition "${n}": ${Object.keys(conditions).join(', ')}`);
    for (const s of mine) if (!unfit(s, on) && (on === 'windows' || only || c.phones) && !(c.solo === false && !(s.people > 1)) && !(c.social === false && s.area === 'social') && !s.without?.includes(n)) for (let i = 0; i < (full && on === 'windows' ? c.times || 1 : 1); i++) plan.push([s, n, c, seed + i]); }
  if (full && !only) for (const s of list.filter(s => !mine.includes(s) && !s.manual && !unfit(s, on))) plan.push([s, 'normal', conditions.normal, seed, true]);
  const rs = [], base = on === 'windows' && fs.existsSync(`${HOME}/base/Nuvio Z Debug`), findings = []; console.log(`${plan.length} runs`);
  const go = async ([s, n, c, sd, other], which) => { await pin({ ...cast(s, on), ...c.knobs }); console.log(`\n${s.name}, ${n}: ${c.about}${which ? ' (the old build)' : ''}`); const r = await once(s, `${dir}/${rs.length + 1}-${s.name}-${n}${which ? '-old' : ''}`, sd, `${n}${which ? ', old build' : ''}`, which || 'build'); Object.assign(r, { condition: n, other, build: which }); return r; };
  for (const p of plan) {
    if (findings.some(f => f.name === p[0].name && f.condition === p[1])) continue; // already known to fail here
    const r = await go(p); rs.push(r); if (!bad(r)) continue;
    let n = 1; for (let i = 0; i < 2; i++) { const again = await go(p); rs.push(again); n += bad(again) ? 1 : 0; } // same seed: always, or only sometimes?
    let before = null; if (base) { before = 0; for (let i = 0; i < (n === 3 ? 1 : 3) && !before; i++) before = bad(await go(p, 'base')) ? 1 : 0; } // a phone has one build only, so there is nothing to compare with
    findings.push({ name: r.name, condition: r.condition, why: [r.error, ...r.alarms].filter(Boolean).join('; '), n, before, other: r.other });
  }
  await pin({}); const fresh = findings.filter(f => !f.before).length;
  done({ rs, skipped, fresh, notes: findings.map(f => `${f.name}, ${f.condition}: failed ${f.n} of 3${f.before === null ? '' : f.before ? ', and the old build fails too' : ', and the old build does not'}${f.other ? ' (not part of this feature)' : ''}. ${f.why}`) }); return fresh ? 1 : 0;
}
/** The named scenarios, as often and with the knobs asked for. */
async function run(pick) {
  const times = +flag('times', 1), seed0 = +flag('seed', Date.now() % 100000), fixed = parse(flag('set', '')), sweep = flag('sweep'), dir = process.env.LAB_DIR || `${HOME}/runs/${stamp()}`, rs = [], on = DEVICE || 'windows', skipped = pick.filter(s => unfit(s, on)).map(s => ({ name: s.name, why: unfit(s, on) }));
  for (const k of skipped) console.log(`${k.name} is left out: ${k.why}`); fs.mkdirSync(dir, { recursive: true });
  const [sk, sv] = sweep ? [sweep.slice(0, sweep.indexOf('=')), sweep.slice(sweep.indexOf('=') + 1).split(',')] : [null, [null]];
  for (const v of sv) { const p = sk ? { ...fixed, [sk]: v } : fixed, turned = Object.entries(p).map(([k, v]) => v === 1 ? k : `${k}=${v}`).join(' ');
    for (let i = 0; i < times; i++) for (const s of pick) { if (unfit(s, on)) continue; await pin({ ...cast(s, on), ...p }); console.log(`\n${s.name} (${i + 1}/${times}) ${turned}`); rs.push(await once(s, `${dir}/${rs.length + 1}-${s.name}`, seed0 + i, turned)); report(dir, rs); } }
  await pin({}); done({ rs, skipped, notes: rs.filter(bad).map(r => `${r.name} ${r.turned}: ${[r.error, ...r.alarms].filter(Boolean).join('; ')}`) });
  console.log('\n' + rs.map(r => `${bad(r) ? 'FAIL' : 'pass'}  ${r.name}  ${r.turned}  ${r.seconds}s  ${r.error || ''} ${r.alarms.join('; ')}`).join('\n') + (process.env.LAB_DIR ? '' : `\n\n${path.resolve(dir, 'report.html')}`)); return rs.every(r => !bad(r)) ? 0 : 1;
}
const devices = (t, d) => { const l = (t || d).split(','), odd = l.filter(x => !(x in LANES)); if (odd.length) { console.log(`no device "${odd}": ${Object.keys(LANES).join(', ')}`); return null; } return l; };
if (cmd === 'up') { await up(); await leave(0);
} else if (cmd === 'build') { rest[0] === 'phone' ? buildPhone() : build(rest[0]); await leave(0);
} else if (cmd === 'test') { // on every device unless --on names some
  const on = devices(flag('on'), 'windows,android,iphone'), want = rest.filter((r, i) => !r.startsWith('--') && !['--in', '--seed'].includes(rest[i - 1])), list = await all();
  if (!on || !want.length || !chosen(list, want, true)) { console.log('Nothing tests this yet? Write scenarios/<feature>.mjs first (README.md shows how), then run this again.'); await leave(2); }
  await leave(process.env.LAB_DIR ? await test(want) : await many(on, 'test', want));
} else if (cmd === 'run') { // here, or with --on on several devices at once
  const on = flag('on'), l = on && devices(on), want = rest.filter((r, i) => !r.startsWith('--') && !['--times', '--seed', '--set', '--sweep'].includes(rest[i - 1])), pick = chosen(await all(), want.length ? want : ['all'], true);
  if (!pick || (on && !l)) await leave(2); if (!on && !process.env.LAB_DIR) await up();
  await leave(on ? await many(l, 'run', want.length ? want : ['all']) : await run(pick));
} else if (cmd === 'set') { await set(parse(rest.join(','))); await leave(0);
} else if (cmd === 'knobs') { for (const k of await knobList()) console.log(`  ${k.name.padEnd(20)} ${String(k.value).padEnd(28)} ${k.about}${k.options ? ` (${k.options.join(', ')})` : ''}`); await leave(0);
} else if (cmd === 'open') { flag('on'); await up(); if (DEVICE) await set({ [`${names[+(rest[0] || 0)]}.on`]: DEVICE }); const c = await person(+(rest[0] || 0)); await c.start({ fresh: rest[1] !== 'keep' }); if (rest[1] && rest[1] !== 'keep') { const { enter, mode } = await import('./lib/steps.mjs'); await enter(c, rest[1]); const how = await knob('playback'); if (how !== 'Classic') await mode(c, how); /* a new account starts in Classic */ } await leave(0);
} else if (cmd === 'do') { // do <client> <method> [args...] : e.g. do 0 click "Get started"
  const c = (await person(+rest[0])).attach(), v = await c[rest[1]](...rest.slice(2).map(a => /^\/.*\/$/.test(a) ? new RegExp(a.slice(1, -1)) : a)); if (v !== undefined) console.log(typeof v === 'string' ? v : JSON.stringify(v)); await leave(0);
} else if (cmd === 'close') { for (const [i, n] of names.entries()) try { (await person(i)).attach().stop(); } catch {} await leave(0);
} else { console.log('up      build   build phone\ntest <feature|area|all> [--on windows,android,iphone] [--quick] [--in normal,far-friend]      all devices at once, unless --on names some\nrun [names|area|all] [--on windows,android,iphone] [--times 20] [--seed 7] [--set ben.ping=300,far-friend] [--sweep ben.ping=0,150,600]\nknobs   set ben.ping=300 a.mode=freeze   open <n> [email]   do <n> <method> ...   close\n'); for (const s of await all().catch(e => (console.log(e.message), []))) console.log(`  ${s.name.padEnd(26)} ${s.about}`); }
