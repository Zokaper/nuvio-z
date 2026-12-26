// A stand-in for Trakt, one user per lane. Remembers what the app told it, and what a scenario says was watched elsewhere.
// It answers behind the account server's door, which is where the lab's builds go for https://api.trakt.tv.
export const TR = { mode: 'ok', polls: 0, calls: [], shows: [], movies: [], playback: [], watchlist: [], touched: new Date().toISOString() };
export const resetTrakt = () => Object.assign(TR, { polls: 0, state: '', calls: [], shows: [], movies: [], playback: [], watchlist: [], touched: new Date().toISOString() });
export const isTrakt = p => /^\/(oauth|sync|scrobble|users|shows|movies|search|lists|calendars|recommendations)(\/|$)/.test(p);
/** What was done on another device: { playback: [...], shows: [...] } in Trakt's own shapes. */
export const traktDid = o => { Object.assign(TR, o); TR.touched = new Date().toISOString(); };
export function trakt(q, p, a, send) {
  if (TR.mode === 'hang') return; if (/^\d+$/.test(TR.mode)) return send({}, +TR.mode);
  const token = { access_token: 'lab-trakt', refresh_token: 'lab-refresh', token_type: 'bearer', expires_in: 7776000, created_at: Math.floor(Date.now() / 1000), scope: 'public' };
  if (p === '/oauth/authorize') { TR.state = new URL(q.url, 'http://x').searchParams.get('state') || ''; return send({ lab: 'The person said yes. The lab hands the answer to the app itself.' }); } // phones ask in the browser
  if (p === '/oauth/device/code') { TR.polls = 0; return send({ device_code: 'labdevice', user_code: 'LAB12345', verification_url: 'https://trakt.tv/activate', expires_in: 600, interval: 1 }); }
  if (p === '/oauth/device/token') return ++TR.polls < 3 ? send({}, 400) : send(token); // the viewer types the code on Trakt's page meanwhile
  if (p === '/oauth/token') return send(token); if (p === '/oauth/revoke') return send({});
  if ((q.headers.authorization || '') !== 'Bearer lab-trakt' && !/^\/(shows|movies|search|lists)/.test(p)) return send({}, 401);
  if (q.method !== 'GET') { TR.calls.push({ at: Date.now(), path: p, body: a }); if (TR.calls.length > 500) TR.calls.shift(); }
  if (p === '/users/settings') return send({ user: { username: 'labtrakt', ids: { slug: 'labtrakt' } }, account: {} });
  if (p === '/sync/last_activities') { const t = TR.touched, g = { watched_at: t, paused_at: t, hidden_at: t, dropped_at: t, rated_at: t, updated_at: t }; return send({ all: t, movies: g, episodes: g, shows: g, watchlist: g, lists: g }); }
  if (p.startsWith('/scrobble/')) { const act = p.split('/')[2]; return send({ id: Date.now(), action: act === 'stop' && a.progress >= 80 ? 'scrobble' : act === 'start' ? 'start' : 'pause', progress: a.progress, ...a }, 201); }
  if (p === '/sync/watched/shows') return send(TR.shows); if (p === '/sync/watched/movies') return send(TR.movies);
  if (p.startsWith('/sync/playback/')) { if (q.method === 'DELETE') return send({}, 204); const film = p.endsWith('movies'); return send(TR.playback.filter(x => film ? x.movie : x.episode)); }
  if (/watchlist/.test(p) && q.method === 'GET') return send(TR.watchlist.filter(x => /movies/.test(p) ? x.movie : x.show));
  if (q.method === 'POST') return send({ added: { movies: 1, episodes: 1, shows: 1 }, deleted: { movies: 1, episodes: 1, shows: 1 }, existing: {}, not_found: { movies: [], shows: [], episodes: [], seasons: [] } }, 201);
  return send([]);
}
