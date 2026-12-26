import { sleep, until, person, set, act, knob } from '../lib/client.mjs'; import { clean, befriend, enter, watching, gap, together, sql, live } from '../lib/steps.mjs'; import { mail } from '../lib/lane.mjs';
const ANA = mail('ana'), BEN = mail('ben');
async function two(x, { friends = true } = {}) { await clean([ANA, BEN]); if (friends) await befriend(ANA, BEN); const a = await x.client(), b = await x.client(); return [a, b]; }
/** Ana watches with joining open to friends, Ben joins from the Social tab, and both play. */
let apart = 2;
async function party(x) {
  apart = await knob('party.apart');
  const [a, b] = await two(x); sql(`update public.social_profiles set default_join_policy='direct' where profile_id='${(await person(ANA)).profile}'`);
  await Promise.all([watching(a, ANA), enter(b, BEN)]); x.step('Ana is playing'); await b.click('Social');
  await b.see(live(b, 'Ana'), { t: 20000 }); if (!b.phone) await b.click(live(b, 'Ana'), { after: 1500 }); if (b.phone) await b.click(/^(Join|Ask to join)$/, { t: 10000, after: 1500 }); await b.click(/^(Join now|Join|Ask to join)$/, { t: 10000 }); x.step('Ben joins');
  await b.playing({ t: 90000 }); await until('both at the same place', async () => (await together(a, b)) < apart, { t: 40000 }); x.check(true, 'playing together'); return [a, b];
}
export default [
  { area: 'social', people: 2, name: 'friend-sees-me', about: 'Ana presses play; Ben sees it live, and it goes away when she stops.', async run(x) {
    const [a, b] = await two(x); await Promise.all([watching(a, ANA), enter(b, BEN)]); await b.click('Social'); const t = Date.now(); await b.see(live(b, 'Ana'), { t: 20000 }); x.check(true, `Ben sees Ana (${((Date.now() - t) / 1000).toFixed(1)}s)`);
    await a.back(); const u = Date.now(); await until('it to go away', async () => !(await b.has(live(b, 'Ana'))), { t: 60000 }); x.check(true, `gone ${((Date.now() - u) / 1000).toFixed(1)}s after she stopped`); } },
  { area: 'social', people: 2, name: 'party-in-step', about: 'Watch Together: play, pause and skips reach the friend.', async run(x) {
    const [a, b] = await party(x); const still = async () => { const [p, q] = await Promise.all([a.player(), b.player()]); return !p.playing && !q.playing && Math.abs(p.pos - q.pos) < 1; };
    await a.send('toggle'); await until('both to pause', still, { t: 10000 }); await sleep(3000); x.check(await still(), 'pause arrives and stays');
    await a.send('toggle'); await until('both to play again', async () => (await together(a, b)) < apart, { t: 20000 }); x.check(true, 'play arrives'); await sleep(2000);
    await a.send('scrubFinish', 1500000); await until('Ben to follow the skip', async () => (await b.player()).pos > 1495 && (await together(a, b)) < apart, { t: 30000 }); x.check(true, 'skip arrives');
    for (let i = 0; i < await knob('party.minutes') * 12; i++) { await sleep(5000); const g = await until('both playing', async () => { const g = await together(a, b); return g < Infinity && { g }; }, { t: 8000 }).then(r => r.g); x.check(g < apart, `apart by ${g.toFixed(2)}s`); } } },
  { area: 'social', people: 2, name: 'party-friend-drops', about: 'Ben loses his internet in a party, and gets back in step.', async run(x) {
    const [a, b] = await party(x); await b.net(false); await sleep(await knob('outage.seconds') * 1000); x.check((await a.player()).playing !== undefined, 'Ana is still in the player'); await b.net(true);
    await until('both playing in step again', async () => { const [p, q] = await Promise.all([a.player(), b.player()]); return p?.playing && q?.playing && !q.loading && Math.abs(p.pos - q.pos) < apart; }, { t: 90000 }); x.check(true, 'back in step'); } },
  { area: 'social', people: 2, name: 'party-server-blip', about: 'Our backend drops every live connection in the middle of a party.', async run(x) {
    const [a, b] = await party(x); await set({ 'backend.mode': '500' }); await act('drop-backend'); x.step('backend down'); await sleep(15000); x.check((await a.player())?.playing && (await b.player())?.playing, 'both keep playing'); await set({ 'backend.mode': 'ok' });
    await sleep(15000); await a.send('scrubFinish', 1800000); await until('Ben to follow a skip again', async () => (await b.player()).pos > 1795 && (await together(a, b)) < apart, { t: 60000 }); x.check(true, 'connected again'); } },
];
