// Things a person does, used by the scenarios.
import { execFileSync } from 'node:child_process'; import { sleep, until, person, normal, knob, set, lines } from './client.mjs'; import { LANE } from './lane.mjs'; import { place, has, keep, putBack } from './saved.mjs';
export const sql = q => execFileSync('docker', ['exec', '-i', 'supabase_db_nuvio-z-backend', 'psql', '-U', 'postgres', '-d', 'postgres', '-qAt', '-v', 'ON_ERROR_STOP=1'], { input: q }).toString().trim();
/** Everything working, nobody friends with anybody. */
export async function clean(emails) {
  await normal();
  const ps = await Promise.all(emails.map(e => person(e + '&forget=1'))); const ids = ps.map(p => `'${p.profile}'`).join();
  sql(`update public.nuvio_capabilities set social_enabled=true, watch_party_enabled=true; delete from public.watch_parties where id in (select party_id from public.watch_party_members where profile_id in (${ids})); delete from public.z_identities where profile_id in (${ids});`);
}
/** Accounts known to Social, all friends with each other. */
export async function befriend(...emails) {
  const ps = await Promise.all(emails.map(person));
  sql(ps.map(p => `insert into public.z_identities(profile_id,nuvio_user_id,display_name) values ('${p.profile}','${p.id}','${p.name}') on conflict do nothing; insert into public.social_profiles(profile_id,handle) values ('${p.profile}','${p.name.toLowerCase()}${LANE || ''}') on conflict do nothing; insert into public.profile_preferences(profile_id,social_features_enabled) values ('${p.profile}',true) on conflict(profile_id) do update set social_features_enabled=true;`).join('\n')
    + ps.flatMap((a, i) => ps.slice(i + 1).map(b => { const [l, h] = [a.profile, b.profile].sort(); return `insert into public.friendships(profile_low_id,profile_high_id) values ('${l}','${h}') on conflict do nothing;`; })).join('\n'));
}
/** Where a person already is when the test begins, as if they had used another device. Times in minutes, newest first in `at`.
 *  before(ANA, { at: [['The Mentalist', 1, 3, 20]], seen: [['The Mentalist', 1, 1], ['The Mentalist', 1, 2]], saved: ['Inception'] }) */
const TITLES = { 'The Mentalist': ['tt1196946', 'series'], 'Breaking Bad': ['tt0903747', 'series'], Inception: ['tt1375666', 'movie'] };
export async function before(email, { at = [], seen = [], saved = [], length = 43 }) {
  const now = Date.now(), id = t => { if (!TITLES[t]) throw new Error(`add "${t}" to TITLES in steps.mjs`); return { content_id: TITLES[t][0], content_type: TITLES[t][1] }; };
  await person(`${email}&did=${encodeURIComponent(JSON.stringify({
    progress: at.map(([t, season, episode, min], i) => { const c = id(t), film = c.content_type === 'movie'; return { ...c, video_id: film ? c.content_id : `${c.content_id}:${season}:${episode}`, ...(film ? {} : { season, episode }), position: min * 60000, duration: length * 60000, last_watched: now - (i + 1) * 3600000, progress_key: film ? c.content_id : `${c.content_id}_s${season}e${episode}` }; }),
    watched: seen.map(([t, season, episode], i) => ({ ...id(t), title: t, season, episode, watched_at: now - (seen.length - i + at.length + 1) * 3600000 })),
    library: saved.map(t => ({ ...id(t), name: t, poster_shape: 'POSTER', genres: [], added_at: now - 86400000 })) }))}`);
}
/** Opens a title from Continue Watching on Home. */
export async function carryOn(c, title) { await c.see('Continue Watching', { t: 60000 }); await sleep(2500); await c.click(t => t.find(n => (n.name === title || n.desc === title) && n.cw > 150 && (c.phone || /focusable/.test(n.st))), { t: 60000, label: `${title} in Continue Watching` }); }
const LINE = ['ping', 'jitter', 'speed', 'loss', 'gaps'], line = (c, v) => set(Object.fromEntries(LINE.map(k => [`${c.name}.${k}`, v])));
/** Signed in and at Home, in this playback mode, on a good line: a bad one starts at Home, so that every test reaches what it is about.
 *  Signing in on a bad line is for the tests that sign in by themselves (wrong-password, setup-wizard). */
export async function enter(c, email, how = 'Classic') { await line(c, 0); try { return await arrive(c, email, how); } finally { began[c.name] = (await lines().catch(() => ({})))[c.name]; await line(c, 'pinned'); } }
/** What had gone over each person's line when it turned bad: only what comes after that says anything about the bad line. */
export const began = {};
/** From what the app had stored when it can be done, otherwise by signing in as a new person does. */
async function arrive(c, email, how) {
  const by = async () => { await welcome(c, email); if (how !== 'Classic') await mode(c, how); }, o = c.later; if (!o) return by(); // the app is open already
  delete c.later; delete c.tree;
  // A sign-in that runs out soon has to be a new one.
  const p = await knob('start') === 'saved' && await knob('account.token') === 3600 ? place(c, email, how, o) : null; if (!p) { await c.start(o); return by(); }
  if (!has(c, p)) { // once per build: as a new person, and what `before` put on the account waits meanwhile
    c.note(`signing in once, to begin from there after this (${how})`); await person(`${email}&aside=1`);
    try { await c.start(o); await by(); await sleep(4000); c.stop(); await sleep(1500); keep(c, p); } finally { await person(`${email}&aside=0`); }
  }
  await c.start({ ...o, saved: c => putBack(c, p) }); c.email = email; c.note('begins signed in');
  await until('Home', async () => { const t = await c.texts(); return t.includes('Library') && (c.phone ? t.includes('Home') : t.includes('View Details')); }, { t: 60000, every: 500 });
  await sleep(2500); // while Home fills, for about a second, a press is lost now and then (2 of 8 on Windows, 2026-12-27)
}
async function welcome(c, email) {
  await c.signIn(email); let skipped = false, home = 0; // a new account is always welcomed, sometimes only once Home has been there for a while
  await until('Home', async () => { const t = await c.texts(); const no = ['Skip for now', 'Not now', 'Close setup'].find(w => t.includes(w)); /* a new account, or an old one on a new device */ if (no) { await c.click(no); skipped = true; return false; } const there = (c.phone || t.includes('View Details')) && t.includes('Library') && (c.phone ? t.includes('Home') : true); if (!there) return false; home ||= Date.now(); return skipped || Date.now() - home > 12000; }, { t: 75000, every: 700 });
  await sleep(1500); // the sheet takes a second to go, and swallows what is pressed behind it until then
}
/** Search for a series and open its page. Films with the same name come first in the results, so look under the series heading. */
export async function openShow(c, title) {
  if (c.phone && !c.ios && await c.has('Update available')) await c.click('Close'); // the bar pushes the results down under the tabs
  await c.click('Search'); if (c.phone && await c.has('Clear search')) await c.click('Clear search'); await c.type(title, c.phone ? /^Search movies/ : t => t.find(x => x.role === 'text' && /editable/.test(x.st)), { label: 'the search field' });
  await sleep(2500);
  const open = () => c.click(t => { const h = t.find(x => /^Popular • Series$/.test(x.name || '')); return h && t.find(x => (x.name === title || x.desc === title) && x.ch > 100 && x.y > h.y); }, { label: `the series ${title}` });
  // Results keep sliding in; a press that hit nothing is pressed again, as anybody would.
  await open(); if (!await c.see(/^(Play|Resume)/, { t: 8000 }).catch(() => null)) await open();
  await c.see(/^(Play|Resume)/, { t: 20000 }); await sleep(800);
}
/** Instant, Streamlined or Classic, chosen in Settings as a person would. */
export async function mode(c, name) { await c.click(c.ios ? 'Profile' : 'Settings'); await sleep(1200); const flat = await c.has('Skipping and controls'); /* Settings since 2027-01: one short list */ if (!flat) await c.click(c.phone ? 'Playback' : /^Playback,/); await c.click(/^Playback mode/); await c.click(new RegExp(`^${name}`)); await (c.ios || flat ? home(c) : c.click('Home')); } // on the iPhone a page of the settings lies over the tabs
/** A client signed in, in the given playback mode, playing the first episode of a show. */
/** Play or Resume; Streamlined then asks for a quality, and gets the first one. */
export async function play(c) {
  await c.click(/^(Play|Resume)/); if (await knob('playback') !== 'Streamlined') return;
  await c.see(/^Choose playback quality/, { t: 30000 }); await sleep(1200); await c.click(t => t.find(n => n.cw > 20 && /\((Max|Mid|Min)\)|^\d+p · .*GB|^BEST AVAILABLE/.test(`${n.name || ''} ${n.desc || ''}`)), { label: 'the first quality' });
}
export async function watching(c, email, { how, show } = {}) {
  how ??= await knob('playback'); show ??= await knob('show');
  await enter(c, email, how); await openShow(c, show); await play(c); return c.playing();
}
/** The place on both screens, read at the same moment. */
export const gap = async (a, b) => { const [p, q] = await Promise.all([a.player(), b.player()]); return p && q ? Math.abs(p.pos - q.pos) : Infinity; };
/** Both really playing, and how far apart; two paused players are always in step and prove nothing. Infinity when one is not playing. */
export const together = async (a, b) => { const [p, q] = await Promise.all([a.player(), b.player()]); return p?.playing && q?.playing && !p.loading && !q.loading ? Math.abs(p.pos - q.pos) : Infinity; };
/** The words on a friend's live card: one label on Windows, separate lines on a phone. */
export const live = (c, name) => c.phone ? `${name} is watching` : new RegExp(`^LIVE, ${name[0]}, ${name} is`);
/** Opens a page of Settings: page(c, 'Account'). Windows sorts them under headings, the phones have one list. */
const UNDER = { Account: /^Profile & social/, Social: /^Profile & social/, Integrations: /^Content & services/, 'Switch Profile': /^Profile & social/, 'Run Initial Setup again': /^Setup & about/ };
export async function page(c, ...names) {
  await c.click(c.ios ? 'Profile' : 'Settings'); await sleep(800); if (!c.phone && UNDER[names[0]]) await c.click(UNDER[names[0]]);
  // The iPhone's tab opens on the page it was left on; pressing the tab again goes one page up.
  for (let i = 0; c.ios && i < 6 && !(await c.tree()).some(n => /^Switch Profile/.test(n.name || '')); i++) { await c.click('Profile', { scroll: false }); await sleep(900); }
  // Android's too, with an arrow on the page to go up.
  for (let i = 0; c.phone && !c.ios && i < 6 && await c.has('Back'); i++) { await c.click('Back', { scroll: false }); await sleep(900); }
  for (const n of names) { await c.click(new RegExp(`^${n}(,|$)`), { row: true }); await sleep(700); }
}
/** Back to where the tabs are, from any page. */
export async function home(c) { for (let i = 0; i < 6; i++) { if (await c.has('Library') && await c.has('Home')) break; const b = await c.find(/^(Back|BackButton)$/); if (b) await c.click(/^(Back|BackButton)$/, { t: 3000 }).catch(() => {}); else await c.key('ESCAPE'); await sleep(700); } await c.click('Home'); await sleep(800); }
/** Leaves a title's page for the page before it. */
export async function leave(c) { if (c.ios) return c.click(/^(BackButton|Search|Library|Home)$/, { scroll: false }); if (c.phone) return c.key('ESCAPE'); return c.click('Back'); }
/** A button of a title's page that sits behind the three dots. */
export async function more(c, word) { if (!await c.has(word)) { await c.click('More actions'); await sleep(700); } await c.click(word); await sleep(1200); }
/** Search for a film and open its page. */
export async function openFilm(c, title) {
  if (c.phone && !c.ios && await c.has('Update available')) await c.click('Close'); // the bar pushes the results down under the tabs
  await c.click('Search'); if (c.phone && await c.has('Clear search')) await c.click('Clear search'); await c.type(title, c.phone ? /^Search movies/ : t => t.find(x => x.role === 'text' && /editable/.test(x.st)), { label: 'the search field' }); await sleep(2500);
  const open = () => c.click(t => { const h = t.find(x => /^Popular • Movies$/.test(x.name || '')); return h && t.find(x => (x.name === title || x.desc === title) && x.ch > 100 && x.y > h.y); }, { label: `the film ${title}` });
  await open(); if (!await c.see(/^(Play|Resume)/, { t: 8000 }).catch(() => null)) await open(); await c.see(/^(Play|Resume)/, { t: 20000 }); await sleep(800);
}
