// Every setting of the lab, in one list. Add a line here and it exists everywhere: `lab set`, `run --set`, `run --sweep`,
// x.set() in a scenario, and the page at http://127.0.0.1:18200/. A knob either turns something (`turn`) or is just read by scenarios.
import { SRC, G, dropSource } from './sources.mjs'; import { F } from './accounts.mjs'; import { TR } from './trakt.mjs';
export const NAMES = ['ana', 'ben', 'cyd', 'dia'];
export const nets = {}, Z = { mode: 'ok', delay: 0, jitter: 0 }, knobs = {}, pinned = {};
const SOURCE_MODES = ['ok', 'freeze', 'refuse', 'hang', 'hangbody', '403', '404', '500', '503', 'html', 'empty', 'garbage', 'loop', 'no-picture', 'notice'];
const add = (name, def, about, turn, options) => { knobs[name] = { name, def, value: def, about, turn, options, number: typeof def === 'number' }; };

/** What really went over a person's line since the run began: proof that a bad line was used at all. */
export const unused = () => ({ bytes: 0, connections: 0, refused: 0, held: 0 });
for (const [n, who] of NAMES.entries()) {
  const S = nets[n] = { ping: 0, jitter: 0, speed: 0, loss: 0, gaps: 0, cut: false, open: new Set(), used: unused() }, net = k => v => { S[k] = v; };
  add(`${who}.ping`, 0, `${who}'s round trip to everything, in ms`, net('ping'));
  add(`${who}.jitter`, 0, 'how much that varies, in ms', net('jitter'));
  add(`${who}.speed`, 0, 'their line in megabits per second (0 = no limit)', net('speed'));
  add(`${who}.loss`, 0, 'percent of new connections that fail', net('loss'));
  add(`${who}.gaps`, 0, 'every this many seconds their line stands still for 4 of them, as on a train (0 = never)', net('gaps'));
  add(`${who}.on`, 'windows', `what ${who} uses (android = the real phone if it is there and unlocked, else an emulator; iphone = the one on the cable)`, null, ['windows', 'android', 'phone', 'emulator', 'iphone']);
  add(`${who}.internet`, 'on', 'off cuts everything at once', v => { S.cut = v === 'off'; if (S.cut) for (const s of S.open) s.destroy(); }, ['on', 'off']);
}
for (const k of ['a', 'b', 'c', 'd']) {
  const s = SRC[k];
  add(`${k}.mode`, 'ok', `what source ${k.toUpperCase()} (${s.res}, ${s.gb} GB) does`, v => { s.mode = v; if (v !== 'ok') dropSource(k); }, SOURCE_MODES);
  add(`${k}.speed`, 0, 'megabits per second (0 = no limit)', v => { s.bps = v * 125000; });
  add(`${k}.delay`, 0, 'ms before it answers', v => { s.delay = v; });
}
add('sources.order', 'abcd', 'which sources the add-on lists, best first (y has chapters, x is another cut, m has Japanese and English sound and five subtitles, r is a real episode with people talking and no subtitles)', v => { G.order = [...v]; });
add('sources.subtitles', 'good,late,early,drift,wrong', 'subtitle files it offers', v => { G.subs = v; });
add('sources.film', '', 'what the sources of a film call themselves, for an add-on that answers with another film: Avengers.Infinity.War.2018, or without a year', v => { G.film = v; });
add('sources.sizes', 'true', 'the size it states for each file: the real one, or rounded to 0.1 GB, which is up to 3% off', v => { G.sizes = v; }, ['true', 'rounded']);
add('addon.mode', 'ok', 'the add-on itself', v => { G.addon = v; }, ['ok', 'hang', 'empty', '500']);
add('addon.delay', 300, 'ms before it answers', v => { G.addonDelay = v; });
add('backend.mode', 'ok', 'our own server: Social and Watch Together', v => { Z.mode = v; }, ['ok', '500', 'hang']);
add('backend.delay', 0, 'ms added to each request', v => { Z.delay = v; });
add('account.mode', 'ok', 'the Nuvio account server', v => { F.mode = v; }, ['ok', '500', 'hang', '401']);
add('account.delay', 0, 'ms added to each request', v => { F.delay = v; });
add('account.token', 3600, 'seconds a sign-in stays valid before it must be renewed', v => { F.ttl = v; });
add('sources.subtitle-mode', 'ok', 'what its subtitle files do when they are asked for', v => { G.subMode = v; }, ['ok', '404', '500', 'hang']);
add('trakt.mode', 'ok', 'Trakt', v => { TR.mode = v; }, ['ok', '500', 'hang', '401']);
// Read by scenarios.
add('playback', 'Instant', 'playback mode the clients use', null, ['Instant', 'Streamlined', 'Classic']);
add('start', 'saved', 'saved: tests begin signed in, from what the app had stored; fresh: every test signs in by itself', null, ['saved', 'fresh']);
add('show', 'The Mentalist', 'series they open');
add('party.apart', 2, 'seconds two people may be apart in a party');
add('party.minutes', 0.5, 'how long a party is watched for drifting');
add('chaos.minutes', 2, 'how long the random faults last');
add('chaos.pause', 5, 'longest quiet spell between two of them, in seconds');
add('pause.seconds', 8, 'how long the viewer is away before pressing play again');
add('outage.seconds', 40, 'how long the internet or the server stays away');
add('download.speed', 300, 'megabits per second for the download tests, so that there is a halfway');
add('window', '1180x760', 'size of a client\'s window');

export const presets = {
  phone: { 'ana.on': 'android' }, mixed: { 'ben.on': 'android' },
  'far-friend': { 'ben.ping': 350, 'ben.jitter': 80 }, 'hotel-wifi': { 'ana.ping': 120, 'ana.jitter': 150, 'ana.speed': 6, 'ana.loss': 5 }, 'train': { 'ana.ping': 200, 'ana.jitter': 400, 'ana.speed': 3, 'ana.loss': 20 },
  'slow-server': { 'backend.delay': 1500 }, 'tired-addon': { 'addon.delay': 9000 }, 'short-tokens': { 'account.token': 90 }, 'best-source-dead': { 'a.mode': 'refuse' }, 'best-source-slow': { 'a.speed': 1 },
};
export function set(name, value) {
  const k = knobs[name]; if (!k) { const near = Object.keys(knobs).filter(x => x.includes(name.split('.').pop())); throw new Error(`no knob "${name}"` + (near.length ? `; did you mean ${near.slice(0, 6).join(', ')}?` : '')); }
  if (value === 'pinned') value = pinned[name] ?? k.def; // back to what this run holds
  const v = k.number ? Number(value) : String(value); if (k.number && !Number.isFinite(v)) throw new Error(`${name} needs a number`); if (k.options && !k.options.includes(v)) throw new Error(`${name} is one of ${k.options.join(', ')}`);
  k.value = v; k.turn?.(v);
}
/** Everything back to normal, except what was pinned with --set: that holds for the whole run, whatever the scenarios do. */
export function reset() { for (const k of Object.values(knobs)) set(k.name, pinned[k.name] ?? k.def); }
export const list = () => Object.values(knobs).map(({ turn, ...k }) => ({ ...k, pinned: k.name in pinned }));
