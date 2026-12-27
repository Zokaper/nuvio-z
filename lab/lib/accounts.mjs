// A stand-in for the official Nuvio account server: any e-mail signs in, one profile each, and sync that remembers.
// It signs with its own ES256 key, so our real z-session function accepts the tokens and Social runs for real.
import http from 'node:http'; import crypto from 'node:crypto'; import fs from 'node:fs'; import { base } from './sources.mjs'; import { domain } from './lane.mjs'; import { isTrakt, trakt } from './trakt.mjs';
// One key for all lanes: our backend asks the first lane for it, whoever is signing in.
const KEY = `${process.env.LAB_HOME}/key.pem`; if (!fs.existsSync(KEY)) fs.writeFileSync(KEY, crypto.generateKeyPairSync('ec', { namedCurve: 'P-256' }).privateKey.export({ type: 'pkcs8', format: 'pem' }));
const privateKey = crypto.createPrivateKey(fs.readFileSync(KEY)), publicKey = crypto.createPublicKey(privateKey);
const jwk = { ...publicKey.export({ format: 'jwk' }), kid: 'lab', alg: 'ES256', use: 'sig' };
const b64 = o => Buffer.from(typeof o === 'string' ? o : JSON.stringify(o)).toString('base64url');
export const uuid = s => { const h = crypto.createHash('sha256').update(s).digest('hex'); return `${h.slice(0, 8)}-${h.slice(8, 12)}-4${h.slice(13, 16)}-8${h.slice(17, 20)}-${h.slice(20, 32)}`; };
export const F = { mode: 'ok', delay: 0, ttl: 3600 }; // faults: mode ok | 500 | hang | 401
export const unknown = {}, calls = [];
const users = new Map();
export const person = email => {
  if (!users.has(email)) {
    const name = email.split('@')[0];
    users.set(email, { email, id: uuid('user:' + email), profile: uuid('profile:' + email), name: name[0].toUpperCase() + name.slice(1), ...empty(), others: {}, more: [], locks: {} });
  }
  return users.get(email);
};
const empty = () => ({ progress: new Map(), watched: new Map(), library: new Map(), events: { progress: [], watched: [], library: [] }, blobs: {} });
/** What one profile of an account has. The first profile's is on the account itself; every other one has its own. */
const of = (u, i) => !i || +i === 1 ? u : u.others[i] ??= empty();
/** What this person did on some other device before the test begins: rows as the app itself would have pushed them. */
export const did = (email, { progress = [], watched = [], library = [] }) => { const u = person(email); sync(u, 'progress', r => r.progress_key, progress); sync(u, 'watched', watchedKey, watched); sync(u, 'library', r => `${r.content_type}:${r.content_id}`, library); };
export const forget = email => users.delete(email);
/** Puts an account aside, so that the person is new for a moment, and back again with everything that was on it. */
const away = new Map();
export const aside = (email, on) => { if (on) { away.set(email, users.get(email)); users.delete(email); } else if (away.has(email)) { const u = away.get(email); u ? users.set(email, u) : users.delete(email); away.delete(email); } };
const token = u => {
  const now = Math.floor(Date.now() / 1000), head = b64({ alg: 'ES256', typ: 'JWT', kid: 'lab' });
  const body = b64({ sub: u.id, email: u.email, aud: 'authenticated', role: 'authenticated', iss: 'lab', iat: now, exp: now + F.ttl, session_id: uuid('s' + now) });
  return `${head}.${body}.${crypto.sign('sha256', Buffer.from(`${head}.${body}`), { key: privateKey, dsaEncoding: 'ieee-p1363' }).toString('base64url')}`;
};
const userOf = u => ({ id: u.id, aud: 'authenticated', role: 'authenticated', email: u.email, email_confirmed_at: '2026-01-01T00:00:00Z', confirmed_at: '2026-01-01T00:00:00Z', last_sign_in_at: new Date().toISOString(), app_metadata: { provider: 'email', providers: ['email'] }, user_metadata: {}, identities: [], created_at: '2026-01-01T00:00:00Z', updated_at: '2026-01-01T00:00:00Z' });
const session = u => ({ access_token: token(u), token_type: 'bearer', expires_in: F.ttl, expires_at: Math.floor(Date.now() / 1000) + F.ttl, refresh_token: 'r.' + Buffer.from(u.email).toString('base64url') + '.' + crypto.randomBytes(4).toString('hex'), user: userOf(u) });
const who = q => { try { const p = JSON.parse(Buffer.from((q.headers.authorization || '').split('.')[1], 'base64url')); return p.email ? person(p.email) : null; } catch { return null; } };
const profileRow = u => ({ id: u.profile, user_id: u.id, profile_index: 1, name: u.name, avatar_color_hex: '#F45392', avatar_id: null, avatar_url: null, uses_primary_addons: false, uses_primary_plugins: false, pin_enabled: false, created_at: '2026-01-01T00:00:00Z', updated_at: '2026-01-01T00:00:00Z' });
const rows = u => [{ ...profileRow(u), ...u.first, pin_enabled: !!u.locks[1] }, ...u.more.map(x => ({ ...profileRow(u), id: uuid(`profile:${u.email}:${x.profile_index}`), ...x, pin_enabled: !!u.locks[x.profile_index] }))];
/** Every profile with what is in it, for a scenario to look at. */
export const profiles = email => { const u = person(email); return rows(u).map(r => { const d = of(u, r.profile_index); return { index: r.profile_index, name: r.name, pin: r.pin_enabled, progress: [...d.progress.values()], watched: [...d.watched.values()], library: [...d.library.values()], settings: Object.fromEntries(Object.entries(d.blobs).filter(([k]) => k.startsWith('profile_settings_blob')).map(([k, v]) => [k.split(':')[1], v.p_settings_json])) }; }); };
const ADDONS = [{ url: 'https://v3-cinemeta.strem.io/manifest.json', name: 'Cinemeta' }, { url: `${base}/manifest.json`, name: 'Lab' }];

// Rows keep the names the app pushed; a delta is an event with an ever-growing id, as on the real server.
// It begins at the time of day: an app whose data was kept remembers the last one it saw, also when this server started again since.
let event = Date.now();
function sync(u, kind, keyOf, rows, op = 'upsert') { for (const row of rows) { const k = keyOf(row); op === 'delete' ? u[kind].delete(k) : u[kind].set(k, row); u.events[kind].push({ event_id: ++event, operation: op, ...(op === 'delete' ? {} : row), ...(kind === 'progress' ? { progress_key: k } : {}) }); } }
const watchedKey = r => [r.content_id, r.season ?? '', r.episode ?? ''].join(':');
function rpc(account, name, a) {
  if (name === 'sync_pull_profiles') return rows(account);
  if (name === 'sync_push_profiles') { const l = a.p_profiles ?? [], strip = ({ profile_index, name, avatar_color_hex, avatar_id, avatar_url, uses_primary_addons, uses_primary_plugins }) => ({ profile_index, name, avatar_color_hex, avatar_id, avatar_url, uses_primary_addons, uses_primary_plugins }); account.first = l.filter(x => x.profile_index === 1).map(strip)[0] ?? account.first; account.more = l.filter(x => x.profile_index !== 1).map(strip); return null; }
  if (name === 'sync_delete_profile_data') { account.more = account.more.filter(x => x.profile_index !== a.p_profile_id); delete account.others[a.p_profile_id]; delete account.locks[a.p_profile_id]; return null; }
  if (name === 'sync_pull_profile_locks') return rows(account).map(r => ({ profile_index: r.profile_index, pin_enabled: r.pin_enabled, pin_locked_until: null }));
  if (name === 'set_profile_pin') { account.locks[a.p_profile_id] = String(a.p_pin); return null; }
  if (/^clear_profile_pin/.test(name)) { delete account.locks[a.p_profile_id]; return null; }
  if (name === 'verify_profile_pin') { const right = account.locks[a.p_profile_id] === String(a.p_pin); return [{ unlocked: right, retry_after_seconds: 0, message: right ? null : 'Incorrect PIN' }]; }
  const u = of(account, a.p_profile_id);
  const kind = /watch_progress/.test(name) ? 'progress' : /watched_items/.test(name) ? 'watched' : /library/.test(name) ? 'library' : null;
  if (kind) {
    const keyOf = kind === 'progress' ? r => r.progress_key : kind === 'watched' ? watchedKey : r => `${r.content_type}:${r.content_id}`;
    if (/_delta_cursor$/.test(name)) return u.events[kind].at(-1)?.event_id ?? 0;
    if (/_delta$/.test(name)) return u.events[kind].filter(e => e.event_id > (a.p_since_event_id ?? 0)).slice(0, a.p_limit ?? 500);
    if (/^sync_push/.test(name)) { sync(u, kind, keyOf, a.p_entries ?? a.p_items ?? []); return null; }
    if (/^sync_delete/.test(name)) { sync(u, kind, x => typeof x === 'string' ? x : keyOf(x), a.p_keys ?? a.p_items ?? [], 'delete'); return null; }
    if (/^sync_pull/.test(name)) return [...u[kind].values()];
  }
  const m = /^sync_(push|pull)_(profile_settings_blob|home_catalog_settings|collections|calendar_series|media_servers|provider_credentials)$/.exec(name);
  if (m) { const k = m[2] + ':' + (a.p_platform ?? ''); if (m[1] === 'push') { u.blobs[k] = a; return null; } // what the app gets back is known for the settings only; the rest it keeps itself
    return m[2] === 'profile_settings_blob' && u.blobs[k] ? [{ profile_id: a.p_profile_id, settings_json: u.blobs[k].p_settings_json, updated_at: new Date().toISOString() }] : []; }
  if (/^sync_push_addons$|register_current_device/.test(name)) return null;
  if (/catalog$|^get_my_member/.test(name)) return [];
  unknown[name] = (unknown[name] || 0) + 1; return null;
}
export const accounts = http.createServer((q, r) => {
  // Our backend asks the first lane about everybody. A fault in this lane is for this lane's people only.
  const guest = !!who(q) && !who(q).email.endsWith('@' + domain), jwks = q.url.includes('/jwks.json');
  let raw = ''; q.on('data', d => raw += d).on('end', () => setTimeout(() => {
    const url = new URL(q.url, 'http://x'), p = url.pathname; let a = {}; try { a = JSON.parse(raw); } catch {}
    const send = (o, c = 200) => { r.writeHead(c, { 'content-type': 'application/json' }); r.end(JSON.stringify(o)); };
    calls.push(`${q.method} ${p}`); if (calls.length > 2000) calls.shift();
    if (p.endsWith('/jwks.json')) return send({ keys: [jwk] });
    if (F.mode === 'hang' && !guest) return; if (F.mode === '500' && !guest) return send({ message: 'lab: broken on purpose' }, 500);
    if (p === '/auth/v1/token') {
      const email = url.searchParams.get('grant_type') === 'refresh_token' ? Buffer.from((a.refresh_token || '').split('.')[1] || '', 'base64url').toString() : a.email;
      return email && !/^wrong/.test(a.password) ? send(session(person(email))) : send({ code: 400, error_code: 'invalid_credentials', msg: 'Invalid login credentials' }, 400);
    }
    if (isTrakt(p)) return trakt(q, p, a, send);
    const u = who(q); if (!u || (F.mode === '401' && !guest)) return send({ message: 'JWT expired' }, 401);
    if (p === '/auth/v1/user') return send(userOf(u));
    if (p === '/auth/v1/logout') { r.writeHead(204); return r.end(); }
    if (p === '/rest/v1/profiles') { const id = (url.searchParams.get('id') || '').replace('eq.', ''); return send(rows(u).filter(r => !id || r.id === id)); }
    if (p === '/rest/v1/addons') return send(ADDONS.map((x, i) => ({ ...x, enabled: true, sort_order: i, profile_id: 1 })));
    if (p.startsWith('/rest/v1/rpc/')) return send(rpc(u, p.slice(13), a));
    unknown[p] = (unknown[p] || 0) + 1; send(p.startsWith('/rest/') ? [] : {}, p.startsWith('/rest/') ? 200 : 404);
  }, guest || jwks ? 0 : F.delay));
});
