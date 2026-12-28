import fs from 'node:fs'; import { HOME, get, sleep, until, set, act, knob, person, lines } from '../lib/client.mjs'; import { clean, enter, openShow, mode, leave } from '../lib/steps.mjs'; import { mail, port } from '../lib/lane.mjs';
const ANA = mail('ana'), SIZE = fs.statSync(`${HOME}/media/B.mkv`).size, near = (a, b, d) => Math.abs(a - b) <= d;
/** What the file server was asked for since `t`. */
const asked = async t => (await get(`http://127.0.0.1:${port(18200)}/seen`)).files.filter(f => f.at >= t);
/** The first episode is being downloaded: 1.3 GB at `download.speed`, so there is time to break something. */
async function begin(x, speed, more = {}) {
  await clean([ANA]); await set({ ...more, 'sources.order': 'bcd', 'b.speed': speed ?? await knob('download.speed') }); const c = await x.client(); const how = await knob('playback'); await enter(c, ANA, how); await openShow(c, await knob('show'));
  const t = Date.now(); await c.click(n => n.find(b => /^Download( with preset)?$/.test(b.name || b.desc || '') && b.x > 0), { label: 'Download on the first episode' }); if (how === 'Classic') await c.click(/^Lab 1080p/, { t: 20000 }); // there the viewer picks the file
  await until('the download to begin', async () => (await c.files())?.some(f => f.bytes > 1e6) ?? (await asked(t)).length > 1, { t: 45000 }); x.step('downloading'); return { c, t };
}
/** Done, as the viewer sees it on the Downloads page, and byte for byte where the lab can look. As long as the film keeps coming it may take its time: how fast is up to the line. */
async function finished(x, c, still = 90000) {
  let had = 0, moved = Date.now();
  if (c.ios || c.phone) { if (!await c.has('Downloads')) await leave(c); await sleep(900); if (!await c.has('Downloads')) { await c.click('Library'); await sleep(1000); } } else if (await c.has('Back')) await c.click('Back'); await c.click('Downloads');
  await until('the download to be done', async () => { const w = await c.texts(), n = (await lines())[c.name].bytes; if (n > had + 1e6) { had = n; moved = Date.now(); } else if (Date.now() - moved > still) throw Object.assign(new Error(`the download stands still: nothing came for ${still / 1000}s`), { final: true }); if (w.includes('Needs you')) throw Object.assign(new Error(`it asks the viewer: ${w.slice(w.indexOf('Needs you'), w.indexOf('Needs you') + 9).join(', ')}`), { final: true }); return w.includes('On this device') && !w.some(s => /^(Downloading|Queued|Waiting|Paused|Finding a source)/.test(s)); }, { t: 900000, every: 1500 });
  const f = await c.files(); if (f) x.check(f.length === 1 && f[0].bytes === SIZE, `one file, complete (${f.map(f => `${f.name} ${f.bytes}`).join(', ') || 'none'} of ${SIZE})`); else x.check(true, 'shown as downloaded');
}
export default [
  { area: 'downloads', name: 'download-size-off', about: 'The add-on states a size that is a little off, and both fit the size level: it downloads without asking.', async run(x) { const { c } = await begin(x, 0, { 'sources.sizes': 'rounded' }); await finished(x, c); } },
  { area: 'downloads', name: 'download-button', about: 'The button on the episode says what is true: Download, then Downloading, then Downloaded, also after leaving the page and coming back.', async run(x) {
    const { c } = await begin(x, 0), says = async () => (await c.tree()).filter(n => n.cw > 0 && /showing/.test(n.st)).map(n => n.name || n.desc || '').filter(s => /^(Download( with preset)?|Downloading|Downloaded|Queued|Resume)$/.test(s));
    let now = []; await until('the button to say Downloaded', async () => { now = await says(); return now.includes('Downloaded'); }, { t: 600000, every: 1500 }).catch(e => { throw new Error(`${e.message}; it says ${[...new Set(now)].join(', ') || 'nothing'}`); });
    await sleep(3000); now = await says(); x.check(now.includes('Downloaded') && !now.includes('Downloading'), `says ${[...new Set(now)].join(', ')}`); x.check(!now.includes('Download with preset'), 'the others say Download');
    await leave(c); await sleep(1500); await openShow(c, await knob('show')); await sleep(2000); now = await says(); for (let i = 0; c.phone && !now.length && i < 8; i++) { if (c.ios) { const { width: W, height: H } = (await c.s('GET', '/window/size')).value; await c.slide(W, H, H * 0.3); } else c.sh('input swipe 500 1800 500 1100 600'); await sleep(900); now = await says(); } x.check(now.includes('Downloaded') && !now.includes('Downloading'), `after coming back too: ${[...new Set(now)].join(', ')}`); } },
  { area: 'downloads', name: 'download-offline', without: ['iphone'], about: 'Download an episode, lose the internet, and watch it from the file.', async run(x) {
    const { c } = await begin(x, 0); await finished(x, c); await c.net(false); x.step('offline'); await sleep(3000); const t = Date.now(); await c.click('Play'); const p = await c.playing({ t: 40000 }); x.check(near(p.pos, 5, 15), `plays without internet (${p.pos.toFixed(1)}s)`);
    await c.send('scrubFinish', 1500000); const q = await c.at(1500, { within: 12 }); x.check(!(await asked(t)).length, `skips too, all from the file (${q.pos.toFixed(1)}s)`); } },
  { area: 'downloads', name: 'download-cut', without: ['iphone'], about: 'The internet goes away for 40 seconds halfway: the download goes on from there by itself.', async run(x) {
    const { c, t } = await begin(x); await sleep(8000); await c.net(false); const f = await c.files(); x.step(`cut at ${Math.round((f?.[0]?.bytes || 0) / 1e6)} MB`); await sleep(await knob('outage.seconds') * 1000); await c.net(true); const back = Date.now();
    await finished(x, c); const r = (await asked(back)).map(a => +(a.range.match(/\d+/)?.[0] || 0)); x.check(r.some(n => n > 1e6), `went on instead of starting over (from ${r.map(n => `${Math.round(n / 1e6)} MB`).join(', ')})`); } },
  { area: 'downloads', name: 'download-dead-link', about: 'Every link dies halfway: it gets a new one and goes on.', async run(x) {
    const { c } = await begin(x); await sleep(8000); await act('expire'); const t = Date.now(); x.step('all links expired'); await finished(x, c); const r = (await asked(t)).map(a => +(a.range.match(/\d+/)?.[0] || 0)); x.check(r.some(n => n > 1e6), `went on instead of starting over (from ${r.map(n => `${Math.round(n / 1e6)} MB`).join(', ')})`); } },
  { area: 'downloads', name: 'download-reopen', about: 'The app is closed halfway and opened again: the download is still there and gets done.', async run(x) {
    const { c } = await begin(x); await sleep(8000); c.stop(); x.step('app closed'); await sleep(3000); await c.start({ fresh: false }); x.step('opened again'); await c.see('Library', { t: 60000 }); await sleep(4000); await finished(x, c); } },
];
