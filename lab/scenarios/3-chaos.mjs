import { sleep, until, set, act, knob, person } from '../lib/client.mjs'; import { clean, watching } from '../lib/steps.mjs'; import { mail } from '../lib/lane.mjs';
const rng = a => () => { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
export default [
  { area: 'playback', name: 'chaos', moody: true, about: 'Random faults and random presses from a seed, then peace: it must be playing again where the viewer left it.', async run(x) {
    await clean([mail('ana')]); const c = await x.client(), r = rng(x.seed), pick = l => l[Math.floor(r() * l.length)]; await watching(c, mail('ana')); x.step(`seed ${x.seed}`); let want = null, paused = false;
    const acts = [
      async () => { const l = pick([['a'], ['b'], ['c'], ['d'], ['a', 'b', 'c', 'd']]), m = pick(['freeze', 'refuse', '403', '503', 'hangbody', 'html']), to = v => set(Object.fromEntries(l.map(k => [`${k}.mode`, v]))); x.step(`source ${l}: ${m}`); await to(m); await sleep(4000 + r() * 9000); await to('ok'); },
      async () => { x.step('all links expire'); await act('expire'); }, async () => { await c.net(false); await sleep(3000 + r() * 12000); await c.net(true); },
      async () => { want = Math.round(60 + r() * 2200); await c.send('scrubFinish', want * 1000); }, async () => { want = Math.round(60 + r() * 2200); await c.send('scrubFinish', want * 1000); },
      async () => { paused = !paused; await c.send('toggle'); }, async () => { x.step('slow line'); await set({ 'ana.speed': 2 }); await sleep(8000); await set({ 'ana.speed': 'pinned' }); } ];
    const end = Date.now() + await knob('chaos.minutes') * 60000, calm = await knob('chaos.pause') * 1000; while (Date.now() < end) { if (!(await c.player().catch(() => 1))) break; await pick(acts)(); await sleep(1500 + r() * calm); }
    await set({ 'a.mode': 'ok', 'b.mode': 'ok', 'c.mode': 'ok', 'd.mode': 'ok', 'ana.speed': 'pinned', 'ana.internet': 'on' }); x.step('peace'); await sleep(8000); let p = await c.player(); x.check(p, 'the player is still open'); if (!p.playing) await c.send('toggle');
    p = await until('it to play again', async () => { const q = await c.player(); if (q?.problem) throw new Error(q.problem); return q?.playing && !q.loading && q; }, { t: 60000 }); const a = p.pos; await sleep(6000); p = await c.player(); x.check(p.pos > a + 3, `moving again at ${p.pos.toFixed(1)}s`);
    const w = (await person(mail('ana'))).watched; x.check(!w.length, `nothing wrongly marked as watched (${w.length})`); } },
];
