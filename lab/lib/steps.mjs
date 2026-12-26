// Things a person does, used by the scenarios.
import { execFileSync } from 'node:child_process'; import { sleep, until, person, normal, knob } from './client.mjs'; import { LANE } from './lane.mjs';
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
export async function enter(c, email) {
  await c.signIn(email); let skipped = false, home = 0; // a new account is always welcomed, sometimes only once Home has been there for a while
  await until('Home', async () => { const t = await c.texts(); if (t.includes('Skip for now')) { await c.click('Skip for now'); skipped = true; return false; } const there = (c.phone || t.includes('View Details')) && t.includes('Library') && (c.phone ? t.includes('Home') : true); if (!there) return false; home ||= Date.now(); return skipped || Date.now() - home > 12000; }, { t: 75000, every: 700 });
}
/** Search for a series and open its page. Films with the same name come first in the results, so look under the series heading. */
export async function openShow(c, title) {
  await c.click('Search'); await c.type(title, c.phone ? /^Search movies/ : t => t.find(x => x.role === 'text' && /editable/.test(x.st)), { label: 'the search field' });
  await sleep(2500);
  const open = () => c.click(t => { const h = t.find(x => /^Popular • Series$/.test(x.name || '')); return h && t.find(x => (x.name === title || x.desc === title) && x.ch > 100 && x.y > h.y); }, { label: `the series ${title}` });
  // Results keep sliding in; a press that hit nothing is pressed again, as anybody would.
  await open(); if (!await c.see(/^(Play|Resume)/, { t: 8000 }).catch(() => null)) await open();
  await c.see(/^(Play|Resume)/, { t: 20000 }); await sleep(800);
}
/** Instant, Streamlined or Classic, chosen in Settings as a person would. */
export async function mode(c, name) { await c.click(c.ios ? 'Profile' : 'Settings'); await c.click(c.phone ? 'Playback' : /^Playback,/); await c.click(/^Playback mode/); await c.click(new RegExp(`^${name}`)); await c.click('Home'); }
/** A client signed in, in the given playback mode, playing the first episode of a show. */
export async function watching(c, email, { how, show } = {}) {
  how ??= await knob('playback'); show ??= await knob('show');
  await enter(c, email); if (how !== 'Classic') await mode(c, how); await openShow(c, show); await c.click(/^(Play|Resume)/); return c.playing();
}
/** The place on both screens, read at the same moment. */
export const gap = async (a, b) => { const [p, q] = await Promise.all([a.player(), b.player()]); return p && q ? Math.abs(p.pos - q.pos) : Infinity; };
/** Both really playing, and how far apart; two paused players are always in step and prove nothing. Infinity when one is not playing. */
export const together = async (a, b) => { const [p, q] = await Promise.all([a.player(), b.player()]); return p?.playing && q?.playing && !p.loading && !q.loading ? Math.abs(p.pos - q.pos) : Infinity; };
/** The words on a friend's live card: one label on Windows, separate lines on a phone. */
export const live = (c, name) => c.phone ? `${name} is watching` : new RegExp(`^LIVE, ${name[0]}, ${name} is`);
