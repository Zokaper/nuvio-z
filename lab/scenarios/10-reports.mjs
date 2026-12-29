// "Report a problem". The checks that matter read what really arrived in the database, not what the app says it sent.
import { sleep, until, set } from '../lib/client.mjs'; import { clean, enter, openShow, sql } from '../lib/steps.mjs'; import { mail } from '../lib/lane.mjs';
const ANA = mail('ana'), ready = () => { if (sql("select to_regclass('public.problem_reports') is not null") !== 't') throw new Error('the private backend has no problem_reports yet: apply its migration'); };
const count = () => +sql('select count(*) from public.problem_reports'), last = () => JSON.parse(sql('select row_to_json(r) from public.problem_reports r order by received_at desc limit 1'));
const open = async c => { if (c.phone) { await c.click('Settings'); await c.click('Report a problem'); } else await c.agent('/key?k=B&m=192'); await c.see('What happened?', { t: 15000 }); };
const write = async (c, text) => { if (c.phone) await c.type(text, 'What were you doing, and what went wrong?'); else await c.type(text); await sleep(500); await c.click('Send'); };
// Every shape of private thing the lab's own accounts and sources have, whatever field it might turn up in.
const leaks = r => { const all = JSON.stringify({ ...r, screenshot: null, view_key: null, id: null, install_id: null }); return [[ANA, 'the email'], [ANA.split('@')[0], 'the name in the email'], ['abcd1234efgh5678', 'the typed key'], ['sam.jones', 'a typed address'], ['hunter2', 'a typed password']].filter(([s]) => all.toLowerCase().includes(s.toLowerCase())).map(([, n]) => n).concat(/eyJ[\w-]{12}/.test(all) ? ['a session'] : [], /https?:\/\/[^\s"\\/]+\/[^\s"\\…]/.test(all) ? ['a whole link'] : []); };
export default [
  { area: 'reports', name: 'report-send', without: ['iphone'], about: 'A report from inside the app arrives once, with the log, and with nothing private in it, also when the person typed a key.', async run(x) {
    ready(); await clean([ANA]); const n = count(), c = await x.client(); await enter(c, ANA, 'Instant'); await openShow(c, 'The Mentalist'); await sleep(2000); if (c.phone) await c.back?.().catch(() => {}); await open(c);
    await write(c, 'It froze. abcd1234efgh5678 sam.jones@example.com password=hunter2'); await c.see('Report sent', { t: 30000 }); x.check(count() === n + 1, 'one report arrived'); const r = last();
    x.check(/It froze/.test(r.body), 'with what was written'); x.check(r.log.length > 2000, `with the log (${r.log.length} characters)`); x.check(!!r.device && !!r.app, `from ${r.app} on ${r.device}`); if (!c.phone) x.check(/^\/9j\//.test(r.screenshot || ''), `with a picture (${((r.screenshot || '').length / 1366).toFixed(0)} KB)`);
    const bad = leaks(r); x.check(!bad.length, bad.length ? `private things arrived: ${bad.join(', ')}` : 'nothing private arrived'); } },
  { area: 'reports', name: 'report-later', without: ['iphone'], about: 'Our server is down when Send is pressed: the report is kept and arrives by itself, once.', async run(x) {
    ready(); await clean([ANA]); const n = count(), c = await x.client(); await enter(c, ANA, 'Instant'); await set({ 'backend.mode': '500' }); await open(c); await write(c, 'Sent while the server was down'); await c.see('Report saved', { t: 40000 }); x.check(count() === n, 'nothing arrived yet'); await c.click('Done');
    await set({ 'backend.mode': 'ok' }); const t = Date.now(); await until('the report', async () => count() > n, { t: 200000, every: 3000 }); x.check(true, `arrived by itself after ${((Date.now() - t) / 1000).toFixed(0)}s`); await sleep(5000); x.check(count() === n + 1, 'once'); } },
];
