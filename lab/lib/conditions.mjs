// The conditions a feature is tried in. Each is a set of knobs (lib/knobs.mjs), so a new one is one line.
// `solo: false` = only makes sense with two people; `times` = repeats, for bugs that come and go.
export const conditions = {
  normal:            { about: 'everything works', knobs: {}, times: 3 },
  'slow-line':       { about: 'a slow, wobbly line', knobs: { 'ana.ping': 200, 'ana.jitter': 200, 'ana.speed': 12 } },
  'lossy-line':      { about: 'one in ten connections fails', knobs: { 'ana.ping': 120, 'ana.loss': 10 } },
  'far-friend':      { about: 'the friend is on the other side of the world', knobs: { 'ben.ping': 350, 'ben.jitter': 80 }, solo: false },
  'both-bad':        { about: 'both have a bad line', knobs: { 'ana.ping': 250, 'ana.jitter': 150, 'ben.ping': 400, 'ben.jitter': 200 }, solo: false },
  'best-source-dead': { about: 'the first source is dead', knobs: { 'a.mode': 'refuse' } },
  'best-source-slow': { about: 'the first source is far too slow', knobs: { 'a.speed': 1 } },
  'slow-addon':      { about: 'the add-on needs 9 seconds to answer', knobs: { 'addon.delay': 9000 } },
  'slow-server':     { about: 'our server and the account server are slow', knobs: { 'backend.delay': 1200, 'account.delay': 1200 } },
  'server-down':     { about: 'our own server is down', knobs: { 'backend.mode': '500' }, social: false },
  'short-sign-in':   { about: 'the sign-in runs out every 90 seconds', knobs: { 'account.token': 90 } },
  android:           { about: 'on an Android phone', knobs: { 'ana.on': 'android' }, android: true },
  'windows-android': { about: 'one on Windows, the friend on an Android phone', knobs: { 'ben.on': 'android' }, solo: false, android: true },
  iphone:            { about: 'on an iPhone', knobs: { 'ana.on': 'iphone' }, iphone: true },
  'windows-iphone':  { about: 'one on Windows, the friend on an iPhone', knobs: { 'ben.on': 'iphone' }, solo: false, iphone: true },
  streamlined:       { about: 'Streamlined instead of Instant', knobs: { playback: 'Streamlined' } },
};
/** quick: about a normal pass and the two likeliest troubles. full: everything. */
export const quick = ['normal', 'slow-line', 'far-friend', 'best-source-dead'];
