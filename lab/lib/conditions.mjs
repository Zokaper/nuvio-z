// The conditions a feature is tried in. Each is a set of knobs (lib/knobs.mjs), so a new one is one line.
// `me` is whoever holds the device under test, `friend` the other one: with two people a phone is the friend's, and its line is the bad one.
// `line: true` = a bad connection. `test` always tries those, on every device, unless `--quick` says not to.
// The others are for `--full`. `solo: false` = only makes sense with two people. `films: false` = not for downloads: a whole film would take 15 minutes.
export const conditions = {
  normal:            { about: 'everything works', knobs: {} },
  'slow-line':       { about: 'a slow, wobbly line', knobs: { 'me.ping': 200, 'me.jitter': 200, 'me.speed': 12 }, line: true, films: false },
  'shaky-line':      { about: 'the line stands still for 4 of every 20 seconds', knobs: { 'me.ping': 80, 'me.gaps': 20 }, line: true },
  'lossy-line':      { about: 'one in ten connections fails', knobs: { 'me.ping': 120, 'me.loss': 10 }, line: true },
  'far-friend':      { about: 'the other one is on the other side of the world', knobs: { 'friend.ping': 350, 'friend.jitter': 80 }, line: true, solo: false },
  'both-bad':        { about: 'both have a bad line', knobs: { 'me.ping': 250, 'me.jitter': 150, 'friend.ping': 400, 'friend.jitter': 200 }, solo: false },
  'best-source-dead': { about: 'the first source is dead', knobs: { 'a.mode': 'refuse' } },
  'best-source-slow': { about: 'the first source is far too slow', knobs: { 'a.speed': 1 } },
  'slow-addon':      { about: 'the add-on needs 9 seconds to answer', knobs: { 'addon.delay': 9000 } },
  'slow-server':     { about: 'our server and the account server are slow', knobs: { 'backend.delay': 1200, 'account.delay': 1200 } },
  'server-down':     { about: 'our own server is down', knobs: { 'backend.mode': '500' }, social: false },
  'short-sign-in':   { about: 'the sign-in runs out every 90 seconds', knobs: { 'account.token': 90 } },
  streamlined:       { about: 'Streamlined instead of Instant', knobs: { playback: 'Streamlined' } },
};
/** The bad connections. A verdict without all of these that fit never says GOOD. */
export const badLines = Object.keys(conditions).filter(n => conditions[n].line);
/** With one word for the person: `me.ping` becomes `ben.ping` when Ben holds the device under test. */
export const aim = (knobs, s) => { const me = s.star || (s.people > 1 ? 'ben' : 'ana'), friend = me === 'ana' ? 'ben' : 'ana'; return Object.fromEntries(Object.entries(knobs).map(([k, v]) => [k.replace(/^me\./, `${me}.`).replace(/^friend\./, `${friend}.`), v])); };
/** Whether a condition makes sense for a test. */
export const fits = (n, s) => { const c = conditions[n]; return !(c.solo === false && !(s.people > 1)) && !(c.social === false && s.area === 'social') && !(c.films === false && s.area === 'downloads') && !s.without?.includes(n); };
