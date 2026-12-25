#!/usr/bin/env node
// The Nuvio Z lab. `node lab.mjs` lists what it can do; README.md explains it.
import fs from 'node:fs'; import path from 'node:path'; import { pathToFileURL } from 'node:url';
import { Client, HOME, pin, set, get, knob, all as knobList } from './lib/client.mjs'; import { Phone, APK, device } from './lib/phone.mjs'; import { IPhone, ready } from './lib/iphone.mjs'; import { conditions, quick } from './lib/conditions.mjs'; import { up, build, buildPhone, built, stale } from './lib/setup.mjs';
// Leaving right after a request trips a bug in Node on Windows and loses the exit code.
const leave = async code => { await new Promise(r => setTimeout(r, 300)); process.exit(code); };
const { LAB_ALLOW_STALE } = process.env;
const [cmd, ...rest] = process.argv.slice(2), here = import.meta.dirname, flag = (n, d) => { const i = rest.indexOf('--' + n); return i < 0 ? d : rest.splice(i, 2)[1]; };
const all = async () => { const r = []; for (const f of fs.readdirSync(`${here}/scenarios`).filter(f => f.endsWith('.mjs')).sort()) r.push(...(await import(pathToFileURL(`${here}/scenarios/${f}`))).default); return r; };
const names = ['ana', 'ben', 'cyd', 'dia'], esc = s => String(s).replace(/[&<>]/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;' })[m]);

/** What must never happen, whatever the scenario was doing. */
function alarms(c, log) {
  const out = [];
  for (const m of log.matchAll(/^.*(Exception in thread|FATAL|Uncaught|OutOfMemoryError|EXCEPTION_ACCESS_VIOLATION|player page threw).*$/gm)) out.push('log: ' + m[0].slice(0, 220));
  let since = 0; const end = Date.now();
  for (const [i, e] of c.seen.entries()) { const stop = c.seen[i + 1]?.t ?? end; if (/spinner|loading screen/.test(e.k) && !/pill|problem/.test(e.k)) { since ||= e.t; if (stop - since > 45000) { out.push(`a spinner with no explanation for ${Math.round((stop - since) / 1000)}s`); since = Infinity; } } else since = 0; }
  const slow = [...log.matchAll(/ui thread stalled (\d+)ms/g)].map(m => +m[1]).filter(x => x > 2000).slice(2); if (slow.length) out.push(`froze for over 2s, ${slow.length} time(s), worst ${Math.max(...slow)}ms`);
  return [...new Set(out)];
}
/** Whoever is meant by `open 1` and `do 1`: on Windows, or on the iPhone when `set ben.on=iphone` says so. */
const person = async n => await knob(`${names[n]}.on`) === 'iphone' ? new IPhone(n, names[n]) : new Client(n, names[n]);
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
    rs.map(r => `<details ${bad(r) ? 'open' : ''}><summary class=${bad(r) ? 'bad' : 'good'}><b>${esc(r.name)}</b> ${esc(r.about)} <small>${r.seconds}s, seed ${r.seed} ${esc(r.turned)}</small></summary>${r.error ? `<p class=w>${esc(r.error)}</p>` : ''}${r.alarms.map(a => `<p class=w>${esc(a)}</p>`).join('')}${r.clients.map(c => `<img src="${path.basename(r.dir)}/${c}.png">`).join('')}<table>${r.lines.map(l => `<tr class=${/WRONG/.test(l[2]) ? 'w' : ''}><td>${l[0]}<td>${l[1]}<td>${esc(l[2])}`).join('')}</table></details>`).join(''));
}
/** Which devices really ran. The iPhone runs a published Debug build, not the code in this folder, so its number is named. */
function tried(rs, iphone) {
  const on = k => rs.some(r => conditions[r.condition]?.[k]), yes = ['Windows'], no = [];
  (on('android') ? yes : no).push('Android'); on('iphone') ? yes.push(`iPhone (Debug ${iphone.version})`) : no.push('iPhone'); no.push('TV', 'Mac');
  const and = l => l.length > 1 ? `${l.slice(0, -1).join(', ')} and ${l.at(-1)}` : l[0]; return `Tried on ${and(yes)}. ${and(no)} were not tested.`;
}
/** Is this feature good? Its scenarios in every condition that fits, then one pass over everything else to see that nothing broke. */
async function test() {
  const full = !rest.includes('--quick'), only = flag('in'), seed = +flag('seed', Date.now() % 100000), list = await all(), want = rest.filter(r => !r.startsWith('--')), hit = s => want.some(w => w === 'all' || s.area === w || s.name.startsWith(w));
  const mine = list.filter(hit); if (!mine.length) { console.log(`Nothing tests "${want.join(' ')}" yet. Write scenarios/<feature>.mjs first (README.md shows how), then run this again.`); return 2; }
  await up(); const old = stale(); if (old && !LAB_ALLOW_STALE) { console.log(`NOT TESTED: ${old}`); return 2; }
  const names = only ? only.split(',') : full ? Object.keys(conditions) : quick, plan = [], phones = fs.existsSync(APK); if (!phones) console.log('no phone build, so Android is left out (node lab.mjs build phone)');
  const iphone = await ready(); if (!iphone.version) console.log(`the iPhone is left out: ${iphone.why}`);
  for (const n of names) { const c = conditions[n]; if (!c) throw new Error(`no condition "${n}": ${Object.keys(conditions).join(', ')}`);
    for (const s of mine) if (!(c.android && (s.windows || !phones)) && !(c.iphone && (s.windows || !iphone.version)) && !(c.solo === false && !(s.people > 1)) && !(c.social === false && s.area === 'social') && !s.without?.includes(n)) for (let i = 0; i < (full ? c.times || 1 : 1); i++) plan.push([s, n, c, seed + i]); }
  if (full && !only) for (const s of list.filter(s => !hit(s) && !s.manual)) plan.push([s, 'normal', conditions.normal, seed, true]);
  const dir = `${HOME}/runs/${new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-')}-${want.join('-')}`, rs = [], bad = r => !r.ok || r.alarms.length, t0 = Date.now(), base = fs.existsSync(`${HOME}/base/Nuvio Z Debug`);
  console.log(`${plan.length} runs of ${built()}`);
  const go = async ([s, n, c, sd, other], which) => { await pin(c.knobs); console.log(`\n${s.name}, ${n}: ${c.about}${which ? ' (the old build)' : ''}`); const r = await once(s, `${dir}/${rs.length + 1}-${s.name}-${n}${which ? '-old' : ''}`, sd, `${n}${which ? ', old build' : ''}`, which || 'build'); r.condition = n; r.other = other; return r; };
  const findings = [];
  for (const p of plan) {
    if (findings.some(f => f.name === p[0].name && f.condition === p[1])) continue; // already known to fail here
    const r = await go(p); rs.push(r); report(dir, rs); if (!bad(r)) continue;
    let n = 1; for (let i = 0; i < 2; i++) { const again = await go(p); rs.push(again); n += bad(again) ? 1 : 0; } // same seed: always, or only sometimes?
    let before = null; if (base && !conditions[p[1]]?.android && !conditions[p[1]]?.iphone) { // a phone has one build only, so there is nothing to compare with
      before = 0; for (let i = 0; i < (n === 3 ? 1 : 3) && !before; i++) { const o = await go(p, 'base'); fs.writeFileSync(`${o.dir}/old.json`, JSON.stringify(o)); before = bad(o) ? 1 : 0; } }
    findings.push({ name: r.name, condition: r.condition, why: [r.error, ...r.alarms].filter(Boolean).join('; '), n, before, other: r.other }); report(dir, rs);
  }
  await pin({});
  const fresh = findings.filter(f => !f.before), verdict = !findings.length ? 'GOOD: nothing failed' : !fresh.length ? 'GOOD, but it has bugs the old build has too' : 'NOT GOOD';
  const text = [verdict, `${rs.length} runs in ${Math.round((Date.now() - t0) / 60000)} min, ${built()}`, ...findings.map(f => `- ${f.name}, ${f.condition}: failed ${f.n} of 3${f.before === null ? '' : f.before ? ', and the old build fails too' : ', and the old build does not'}${f.other ? ' (not part of this feature)' : ''}. ${f.why}`), tried(rs, iphone)];
  report(dir, rs, `<h2>${esc(verdict)}</h2>${text.slice(1).map(t => `<p>${esc(t)}</p>`).join('')}`); fs.writeFileSync(`${dir}/verdict.txt`, text.join('\n')); console.log('\n' + text.join('\n') + `\n\n${path.resolve(dir, 'report.html')}`); return fresh.length ? 1 : 0;
}
if (cmd === 'up') { await up(); await leave(0);
} else if (cmd === 'build') { rest[0] === 'phone' ? buildPhone() : build(rest[0]); await leave(0);
} else if (cmd === 'test') { await leave(await test());
} else if (cmd === 'run') {
  const times = +flag('times', 1), seed0 = +flag('seed', Date.now() % 100000), setTo = flag('set', ''), sweep = flag('sweep'), list = await all(), pick = rest.length && rest[0] !== 'all' ? list.filter(s => rest.some(r => s.name.startsWith(r))) : list.filter(s => !s.manual);
  if (!pick.length) { console.log('no such scenario'); await leave(2); }
  const dir = `${HOME}/runs/${new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-')}`, rs = [];
  const fixed = parse(setTo), [sk, sv] = sweep ? [sweep.slice(0, sweep.indexOf('=')), sweep.slice(sweep.indexOf('=') + 1).split(',')] : [null, [null]];
  for (const v of sv) { const p = sk ? { ...fixed, [sk]: v } : fixed; await pin(p); const turned = Object.entries(p).map(([k, v]) => v === 1 ? k : `${k}=${v}`).join(' ');
    for (let i = 0; i < times; i++) for (const s of pick) { console.log(`\n${s.name} (${i + 1}/${times}) ${turned}`); rs.push(await once(s, `${dir}/${rs.length + 1}-${s.name}`, seed0 + i, turned)); report(dir, rs); } }
  await pin({});
  console.log('\n' + rs.map(r => `${r.ok && !r.alarms.length ? 'pass' : 'FAIL'}  ${r.name}  ${r.turned}  ${r.seconds}s  ${r.error || ''} ${r.alarms.join('; ')}`).join('\n') + `\n\n${path.resolve(dir, 'report.html')}`); await leave(rs.every(r => r.ok && !r.alarms.length) ? 0 : 1);
} else if (cmd === 'set') { await set(parse(rest.join(','))); await leave(0);
} else if (cmd === 'knobs') { for (const k of await knobList()) console.log(`  ${k.name.padEnd(20)} ${String(k.value).padEnd(28)} ${k.about}${k.options ? ` (${k.options.join(', ')})` : ''}`); await leave(0);
} else if (cmd === 'open') { const c = await person(+(rest[0] || 0)); await c.start({ fresh: rest[1] !== 'keep' }); if (rest[1] && rest[1] !== 'keep') { const { enter, mode } = await import('./lib/steps.mjs'); await enter(c, rest[1]); const how = await knob('playback'); if (how !== 'Classic') await mode(c, how); /* a new account starts in Classic */ } await leave(0);
} else if (cmd === 'do') { // do <client> <method> [args...] : e.g. do 0 click "Get started"
  const c = (await person(+rest[0])).attach(), v = await c[rest[1]](...rest.slice(2).map(a => /^\/.*\/$/.test(a) ? new RegExp(a.slice(1, -1)) : a)); if (v !== undefined) console.log(typeof v === 'string' ? v : JSON.stringify(v)); await leave(0);
} else if (cmd === 'close') { for (const n of names) try { new Client(0, n).attach().stop(); } catch {} await leave(0);
} else { console.log('up      build   test <feature|area|all> [--quick] [--in normal,far-friend]\nrun [names|all] [--times 20] [--seed 7] [--set ben.ping=300,far-friend] [--sweep ben.ping=0,150,600]\nknobs   set ben.ping=300 a.mode=freeze   open <n> [email]   do <n> <method> ...   close\n'); for (const s of await all().catch(e => (console.log(e.message), []))) console.log(`  ${s.name.padEnd(26)} ${s.about}`); }
