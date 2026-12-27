import { sleep, until, set, act, knob, person, get, sources } from '../lib/client.mjs'; import { clean, enter, watching, openShow, mode, play, before, carryOn } from '../lib/steps.mjs'; import { mail, port } from '../lib/lane.mjs'; import { execFileSync } from 'node:child_process';
const ANA = mail('ana'), near = (a, b, d) => Math.abs(a - b) <= d;
const start = async (x, o) => { await clean([ANA]); const c = await x.client(); await watching(c, ANA, o); await c.send('scrubFinish', 600000); await sleep(4000); x.step('playing at 10:00'); return c; };
export default [
  { area: 'playback', name: 'dead-link-skip', without: ['best-source-dead', 'best-source-slow'], about: 'Every link dies while paused; play and skip must carry on from the same second.', async run(x) {
    const c = await start(x); await c.send('toggle'); await sleep(1500); const was = (await c.player())?.pos ?? 606; await act('expire'); x.step('all links expired'); await sleep(await knob('pause.seconds') * 1000);
    await c.send('toggle'); let p = await c.at(603, { t: 45000 }); x.check(p.pos > was - 3 && p.pos < was + 10, `still at the same place (paused at ${was.toFixed(1)}s, now ${p.pos.toFixed(1)}s)`);
    await c.send('scrubFinish', 1500000); p = await c.at(1500, { within: 12 }); x.check(true, `the skip landed (${p.pos.toFixed(1)}s)`); } },
  { area: 'playback', name: 'paused-stays-paused', without: ['best-source-dead', 'best-source-slow'], about: 'Paused, the links die and later the source itself, and the viewer skips: the film waits at the new place, still paused, until they press play.', async run(x) {
    const c = await start(x); await c.send('toggle'); await sleep(2000); x.check((await c.player())?.playing === false, 'paused');
    const waits = async (sec, what, from) => { // the new source has to be there first, or standing still proves nothing
      const t = Date.now(); await c.send('scrubFinish', sec * 1000); await until(what, async () => (await get(`http://127.0.0.1:${port(18200)}/seen`)).files.some(f => f.at >= t && f.src === from && f.mode === 'ok'), { t: 90000 }); await sleep(12000);
      const p = await until('the player to be ready', async () => { const p = await c.player(); return p && !p.loading && !p.overlay && p; }, { t: 45000 }), ran = c.seen.filter(s => s.t >= t && /^playing/.test(s.k)); x.check(!p.playing && !ran.length, `${what}: still paused${ran.length ? ` (it played from ${ran[0].pos}s)` : ''}`); x.check(near(p.pos, sec, 12), `and at the new place (${p.pos.toFixed(1)}s)`); };
    await act('expire'); await waits(1200, 'a new link', 'a'); await set({ 'a.mode': 'refuse' }); await act('expire'); await waits(1800, 'another source', 'b');
    await c.send('toggle'); const p = await c.at(1800, { within: 25 }); x.check(true, `plays on from there (${p.pos.toFixed(1)}s)`); } },
  { area: 'playback', name: 'no-picture', without: ['best-source-dead', 'best-source-slow'], about: 'The best source has sound but a picture no player can decode: another one plays, instead of a black screen.', async run(x) {
    await clean([ANA]); const c = await x.client(); await enter(c, ANA, await knob('playback')); await openShow(c, await knob('show')); await set({ 'a.mode': 'no-picture' }); await play(c);
    const files = async () => (await get(`http://127.0.0.1:${port(18200)}/seen`)).files; await until('the film without a picture to be asked for', async () => (await files()).some(f => f.mode === 'no-picture'), { t: 40000 }); x.step('it is being opened');
    await until('another source to play', async () => { const p = await c.player(), { open } = await sources('look=1'); return p?.playing && !p.loading && !p.overlay && !p.problem && open.some(s => s !== 'a') && !open.includes('a'); }, { t: 60000 }); const p = await c.playing(); x.check(true, `another source plays (${p.pos.toFixed(1)}s)`); } },
  { area: 'playback', name: 'source-goes-silent', without: ['best-source-dead', 'best-source-slow'], about: 'The source stops sending in the middle; another must take over at the same place.', async run(x) {
    const c = await start(x); await set({ 'a.mode': 'freeze' }); x.step('source A silent'); await c.send('scrubFinish', 1200000);
    const p = await c.at(1200, { t: 90000 }); x.check(true, `carried on at ${p.pos.toFixed(1)}s`); } },
  { area: 'playback', name: 'nothing-works', without: ['best-source-dead', 'best-source-slow'], about: 'No source works; the viewer is told, and Try again works once they are back.', async run(x) {
    await clean([ANA]); const c = await x.client(); await enter(c, ANA, await knob('playback')); await openShow(c, await knob('show')); await set({ 'a.mode': 'refuse', 'b.mode': 'refuse', 'c.mode': 'refuse', 'd.mode': 'refuse' }); await play(c);
    const said = () => c.texts().then(t => t.find(s => /won.t play|will not play|none of|couldn.t play|didn.t play|Try again/i.test(s))); const m = await until('a message that nothing will play', async () => (await said()) || (await c.player())?.problem, { t: 90000 }); x.step(`told: ${m}`);
    await set({ 'a.mode': 'ok', 'b.mode': 'ok', 'c.mode': 'ok', 'd.mode': 'ok' }); // The message stands in the app or in the player, and the player may still be closing: press the one that is there.
    await until('Try again pressed', async () => { if (await c.has(/^Try again/i)) { await c.click(/^Try again/i); return true; } return c.page(`(b=>b?(b.click(),true):false)([...document.querySelectorAll('button')].find(b=>/try again/i.test(b.textContent)&&b.offsetParent))`).catch(() => false); }, { t: 15000 });
    const p = await c.playing({ t: 60000 }); x.check(p.pos >= 0, 'Try again plays'); } },
  { area: 'playback', name: 'internet-drops', without: ['iphone'], /* the lab cannot take an iPhone's own internet away, only its servers */ about: 'No internet for 40 seconds; it waits and carries on at the same place.', async run(x) {
    const c = await start(x); await c.net(false); await c.send('scrubFinish', 900000); const gone = Date.now();
    const told = await until('the viewer to be told that there is no internet', async () => { const p = await c.player().catch(() => null); return /you.re offline/i.test(`${p?.pill || ''} ${(await c.texts()).join(' ')}`); }, { t: 35000, every: 1500 }).catch(() => false);
    x.check(told, `says that the internet is gone (${Math.round((Date.now() - gone) / 1000)}s)`);
    await sleep(Math.max(0, await knob('outage.seconds') * 1000 - (Date.now() - gone)));
    x.check(/you.re offline/i.test(`${(await c.player().catch(() => null))?.pill || ''} ${(await c.texts()).join(' ')}`), 'still says so at the end'); if (c.phone) await c.shot(`${c.dir}/offline.png`); await c.net(true);
    const p = await c.at(900); x.check(true, `carried on at ${p.pos.toFixed(1)}s`); await sleep(6000);
    const w = (await person(ANA)).watched; x.check(!w.length, `nothing marked watched${w.length ? `, but ${JSON.stringify(w).slice(0, 120)}` : ''}`); } },
  { area: 'playback', name: 'come-back-later', moody: true, about: 'Watch, close the app, open it again: same episode, same place, and saved to the account.', async run(x) {
    const show = await knob('show'), c = await start(x), left = 600 + ((await c.player())?.pos > 600 ? (await c.player()).pos - 600 : 5), t0 = Date.now(); await c.back(); const by = (Date.now() - t0) / 1000; /* closing takes the iPhone a while, and the film plays on */ await sleep(3000); const saved = (await person(ANA)).progress; x.check(saved.some(r => r.position / 1000 > left - 15 && r.position / 1000 < left + by + 5), `the account has the place (${saved.map(r => Math.round(r.position / 1000)).join()})`);
    c.stop(); await sleep(2500); x.step('app closed and opened again'); await c.start({ fresh: false }); await c.see('Continue Watching', { t: 60000 }); await sleep(4000); await c.click(t => t.find(n => (n.name === show || n.desc === show) && n.cw > 150 && (c.phone || /focusable/.test(n.st))), { t: 60000, label: 'The Mentalist in Continue Watching' });
    const p = await c.playing({ t: 60000 }); x.check(p.pos > left - 15 && p.pos < left + by + 15, `resumed at ${p.pos.toFixed(1)}s`); } },
  { area: 'playback', name: 'other-device', about: 'Half an episode watched on another device: Continue Watching has it, and plays on from that minute.', async run(x) {
    const show = await knob('show'); await clean([ANA]); await before(ANA, { at: [[show, 1, 3, 20]], seen: [[show, 1, 1], [show, 1, 2]] }); const c = await x.client(); await enter(c, ANA, await knob('playback'));
    await carryOn(c, show); const p = await c.playing({ t: 60000 }); x.check(near(p.pos, 1200, 25), `plays on at ${p.pos.toFixed(1)}s`); x.check(/E3\b/.test(p.episode) || c.phone, `episode 3 (${p.episode || 'the phone does not say'})`);
    await sleep(3000); await c.back(); await sleep(4000); const a = await person(ANA); x.check(a.watched.length === 2 && a.progress.length === 1 && a.progress[0].episode === 3, `the account still has 2 seen and 1 begun (${a.watched.length}, ${a.progress.map(r => `S${r.season}E${r.episode}`)})`); } },
  { area: 'playback', name: 'next-episode', about: 'The end of an episode leads to the next one, and only the finished one is marked watched.', async run(x) {
    const c = await start(x); await c.send('scrubFinish', 2560000); x.step('20 seconds before the end'); const p = await until('episode 2', async () => { const p = await c.player(); if (p?.pos > 2570) await c.send('playNextEpisode'); return p && /E2\b/.test(p.episode) && p.playing && p.pos > 0 && p; }, { t: 90000, every: 2000 });
    await sleep(6000); const w = (await person(ANA)).watched; x.check(w.some(r => r.episode === 1) && !w.some(r => r.episode === 2), `watched: ${w.map(r => `S${r.season}E${r.episode}`).join() || 'nothing'}`); } },
  { area: 'playback', windows: true, name: 'external-player', about: 'Open in external player really opens VLC.', async run(x) {
    const c = await start(x); const pids = () => [...execFileSync('tasklist', ['/FI', 'IMAGENAME eq vlc.exe', '/NH']).toString().matchAll(/vlc\.exe\s+(\d+)/g)].map(m => m[1]), before = pids();
    await c.page(`document.querySelector('[title="Open in external player"],[aria-label="Open in external player"]').click();1`); x.step('pressed the button');
    const v = await until('VLC to open', () => pids().length > before.length, { t: 20000 }); x.check(v, 'VLC opened'); try { execFileSync('taskkill', ['/PID', pids().filter(p => !before.includes(p))[0], '/F'], { stdio: 'pipe' }); } catch {} } },
  { area: 'playback', windows: true, name: 'external-player-dead-link', without: ['best-source-dead'], about: 'The link is dead when it goes to VLC: the viewer must be told, not left with nothing.', async run(x) {
    const c = await start(x); await act('expire'); await c.page(`document.querySelector('[title="Open in external player"],[aria-label="Open in external player"]').click();1`); x.step('pressed the button with a dead link');
    await c.see(/open external player/i, { t: 25000, every: 200 }); x.check(true, 'told that it did not open'); } },
];
