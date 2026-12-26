// Everything the clients talk to, in one process:
//   18200 sources + /ctl   18400 accounts   18401 our backend (real, local)   18700+n one "internet connection" per client
import http from 'node:http'; import net from 'node:net'; import fs from 'node:fs';
import os from 'node:os'; import { Transform } from 'node:stream'; import { lab, ctl, log, asked, expire, HOST, base } from './sources.mjs'; import { nets, NAMES, unused, Z, knobs, presets, pinned, set, reset, list } from './knobs.mjs'; import { createHash } from 'node:crypto'; import { port as at } from './lane.mjs'; import { accounts, F, person, did, profiles, forget, unknown, calls } from './accounts.mjs'; import { TR, traktDid, resetTrakt } from './trakt.mjs';
const HOME = process.env.LAB_HOME, SB = JSON.parse(fs.readFileSync(`${HOME}/supabase.json`)), KEY = SB.PUBLISHABLE_KEY || SB.ANON_KEY;
const back = new URL(SB.API_URL), zSockets = new Set();
process.on('uncaughtException', e => log('ERR', e.stack));

const swap = (h, path) => { const o = { ...h, host: back.host }; if (o.apikey) o.apikey = KEY; if (/^Bearer sb_publishable/i.test(o.authorization || '')) o.authorization = `Bearer ${KEY}`; return [o, path.replace(/apikey=[^&]+/, 'apikey=' + KEY)]; };
const zdoor = http.createServer((q, r) => setTimeout(() => {
  if (Z.mode === 'hang') return; if (Z.mode === '500') { r.writeHead(500); return r.end('{}'); }
  const [headers, path] = swap(q.headers, q.url);
  const x = http.request({ host: back.hostname, port: back.port, path, method: q.method, headers }, y => { r.writeHead(y.statusCode, y.headers); y.pipe(r); });
  x.on('error', () => { r.writeHead(502); r.end(); }); q.pipe(x);
}, Z.delay));
zdoor.on('upgrade', (q, c, h) => {
  if (Z.mode !== 'ok') return c.destroy();
  const [headers, path] = swap(q.headers, q.url), s = net.connect(+back.port, back.hostname, () => {
    s.write(`GET ${path} HTTP/1.1\r\n` + Object.entries(headers).map(([k, v]) => `${k}: ${v}`).join('\r\n') + '\r\n\r\n'); if (h.length) s.write(h); s.pipe(c); c.pipe(s); });
  zSockets.add(c); for (const [a, b] of [[s, c], [c, s]]) { a.on('close', () => { b.destroy(); zSockets.delete(c); }); a.on('error', () => a.destroy()); }
});

/** A line with gaps: when something due at `t` can really arrive. */
const GAP = 4000, moving = (S, t) => { if (!S.gaps) return t; const into = t % (S.gaps * 1000); if (into >= GAP) return t; S.used.held++; return t - into + GAP; };
/** Does this new connection fail? Counted, so that a run can show that its bad line was used. */
const fails = S => { S.used.connections++; const no = S.cut || Math.random() * 100 < S.loss; if (no) S.used.refused++; return no; };
/** Carries bytes the way a person's line would: half the ping each way, some jitter, never out of order, no faster than their speed. */
function line(S) {
  let free = 0, queued = 0;
  return new Transform({ highWaterMark: 65536, transform(b, _, cb) {
    S.used.bytes += b.length; if (!S.ping && !S.jitter && !S.speed && !S.gaps && !queued) return cb(null, b);
    const now = Date.now(), wire = S.speed ? b.length / (S.speed * 125) : 0; free = Math.max(free, now) + wire; const due = Math.max(this.last || 0, moving(S, free + S.ping / 2 + Math.random() * S.jitter / 2)); this.last = due; queued += b.length;
    let held = queued > 262144; setTimeout(() => { queued -= b.length; if (!this.destroyed) this.push(b); if (held) cb(); }, due - now); if (!held) cb();
  }, flush(cb) { setTimeout(cb, Math.max(0, (this.last || 0) - Date.now()) + 5); } });
}
function connection(n) { // one "internet connection" per client
  const S = nets[n], unlucky = () => fails(S), near = h => h === HOST ? '127.0.0.1' : h;
  const track = s => { S.open.add(s); s.on('close', () => S.open.delete(s)); s.on('error', () => s.destroy()); };
  const srv = http.createServer((q, r) => {
    track(q.socket); if (unlucky()) return q.socket.destroy();
    const u = new URL(q.url, 'http://x'), x = http.request({ host: near(u.hostname), port: u.port || 80, path: u.pathname + u.search, method: q.method, headers: q.headers }, y => { r.writeHead(y.statusCode, y.headers); y.pipe(line(S)).pipe(r); r.on('close', () => y.destroy()); y.on('error', () => r.destroy()); });
    x.on('error', () => { if (!r.headersSent) r.writeHead(502); r.destroy(); }); q.pipe(line(S)).pipe(x);
  });
  const tunnel = (q, c, h, port, host, hello) => { track(c); if (unlucky()) return c.destroy(); const s = net.connect(port, near(host), () => { hello(s); if (h.length) s.write(h); c.pipe(line(S)).pipe(s); s.pipe(line(S)).pipe(c); }); track(s); s.on('close', () => setTimeout(() => c.destroy(), S.ping + S.jitter)); c.on('close', () => s.destroy()); };
  srv.on('connect', (q, c, h) => { const i = q.url.lastIndexOf(':'); tunnel(q, c, h, +q.url.slice(i + 1), q.url.slice(0, i), () => c.write('HTTP/1.1 200 OK\r\n\r\n')); });
  srv.on('upgrade', (q, c, h) => { const u = new URL(q.url, 'http://x'); tunnel(q, c, h, +(u.port || 80), u.hostname, s => s.write(`GET ${u.pathname + u.search} HTTP/1.1\r\n` + Object.entries(q.headers).map(([k, v]) => `${k}: ${v}`).join('\r\n') + '\r\n\r\n')); });
  srv.requestTimeout = 0; srv.listen(at(18700) + n, '127.0.0.1');
}
for (const n of Object.keys(nets)) {
  connection(+n); // and one door to each of the three servers on that same line: for a phone on the cable, and for what goes round the proxy on Windows
  for (const [i, port] of [18200, 18400, 18401].entries()) net.createServer(c => { const S = nets[n]; S.open.add(c); c.on('close', () => S.open.delete(c)); c.on('error', () => c.destroy()); if (fails(S)) return c.destroy();
    const s = net.connect(at(port), '127.0.0.1'); s.on('error', () => c.destroy()); c.pipe(line(S)).pipe(s); s.pipe(line(S)).pipe(c); c.on('close', () => s.destroy()); s.on('close', () => setTimeout(() => c.destroy(), S.ping + S.jitter)); }).listen(at(18800) + n * 10 + i, '127.0.0.1');
}

// An iPhone cannot reach this PC through its cable, so it comes over the Wi-Fi: three doors, on the line of whoever holds
// it. Only what the app itself needs goes through, never the knobs; and addresses inside answers become this PC's.
export const wifi = () => Object.entries(os.networkInterfaces()).filter(([n]) => /wi-?fi|wlan|ethernet/i.test(n) && !/vEthernet/i.test(n)).flatMap(([, l]) => l).find(x => x.family === 'IPv4' && /^(192\.168|10|172\.(1[6-9]|2\d|3[01]))\./.test(x.address))?.address;
// The app on it knows only these three numbers, so they belong to one lane at a time: the one that said /iphone?n= last.
let iphone = 0; const doors = [], nearby = s => /^(::ffff:)?(192\.168|10|172\.(1[6-9]|2\d|3[01]))\./.test(s.remoteAddress || '');
for (const [door, port] of [[84, 18400], [8401, 18401], [8402, 18200]]) {
  const srv = http.createServer((q, r) => {
    const S = nets[iphone], path = q.url.split('?')[0]; S.open.add(q.socket); q.socket.on('close', () => S.open.delete(q.socket));
    if (!nearby(q.socket) || fails(S)) return q.socket.destroy();
    if (port === 18200 && !/^\/(manifest\.json|stream\/|subtitles\/|subs\/|play\/|dl\/|f\/)/.test(path)) { r.writeHead(404); return r.end(); }
    const here = t => t.replaceAll(base, `http://${wifi()}:8402`);
    const x = http.request({ host: '127.0.0.1', port: at(port), path: q.url, method: q.method, headers: { ...q.headers, 'accept-encoding': 'identity' } }, y => {
      const h = { ...y.headers }; if (h.location) h.location = here(h.location);
      if (/json/.test(h['content-type'] || '')) { const b = []; y.on('data', d => b.push(d)).on('end', () => { const t = Buffer.from(here(Buffer.concat(b).toString())); delete h['transfer-encoding']; h['content-length'] = t.length; S.used.bytes += t.length; const now = Date.now(); setTimeout(() => { r.writeHead(y.statusCode, h); r.end(t); }, moving(S, now + (S.speed ? t.length / (S.speed * 125) : 0) + S.ping / 2 + Math.random() * S.jitter / 2) - now); }); }
      else { r.writeHead(y.statusCode, h); y.pipe(line(S)).pipe(r); r.on('close', () => y.destroy()); } y.on('error', () => r.destroy());
    }); x.on('error', () => r.destroy()); q.pipe(line(S)).pipe(x);
  });
  srv.on('upgrade', (q, c, h) => { const S = nets[iphone]; S.open.add(c); c.on('close', () => S.open.delete(c)); c.on('error', () => c.destroy()); if (!nearby(c) || port !== 18401 || fails(S)) return c.destroy();
    const s = net.connect(at(port), '127.0.0.1', () => { s.write(`GET ${q.url} HTTP/1.1\r\n` + Object.entries(q.headers).map(([k, v]) => `${k}: ${v}`).join('\r\n') + '\r\n\r\n'); if (h.length) s.write(h); c.pipe(line(S)).pipe(s); s.pipe(line(S)).pipe(c); }); s.on('error', () => c.destroy()); c.on('close', () => s.destroy()); s.on('close', () => setTimeout(() => c.destroy(), S.ping + S.jitter)); });
  srv.requestTimeout = 0; doors.push({ srv, door });
}
const openDoors = () => Promise.all(doors.map(({ srv, door }) => srv.listening || new Promise((ok, no) => { srv.once('error', e => no(new Error(`iPhone door ${door}: ${e.message}`))); srv.listen(door, '0.0.0.0', () => ok(true)); })));
const closeDoors = () => Promise.all(doors.map(({ srv }) => new Promise(ok => { if (!srv.listening) return ok(); srv.close(ok); srv.closeAllConnections(); })));

const CODE = createHash('sha1').update(['server', 'sources', 'accounts', 'knobs', 'lane', 'trakt'].map(f => fs.readFileSync(new URL(`./${f}.mjs`, import.meta.url), 'utf8').replaceAll('\r', '')).join()).digest('hex');
const main = http.createServer((q, r) => {
  const u = new URL(q.url, 'http://x'), o = Object.fromEntries(u.searchParams), send = x => { r.writeHead(200, { 'content-type': 'application/json' }); r.end(JSON.stringify(x)); };
  if (u.pathname === '/ctl') return ctl(u, r);
  if (u.pathname === '/') { r.writeHead(200, { 'content-type': 'text/html; charset=utf-8' }); return r.end(fs.readFileSync(new URL('./panel.html', import.meta.url))); }
  if (['/set', '/pin', '/knobs'].includes(u.pathname)) try {
    if (u.pathname === '/pin') { for (const k of Object.keys(pinned)) delete pinned[k]; for (const S of Object.values(nets)) S.used = unused(); }
    if (o.reset) reset(); else for (const [k, v] of Object.entries(o)) for (const [a, b] of presets[k] ? Object.entries(presets[k]) : [[k, v]]) { set(a, b); if (u.pathname === '/pin') pinned[a] = knobs[a].value; }
    if (Object.keys(o).length) log(u.pathname.slice(1).toUpperCase(), decodeURIComponent(u.search)); return send({ knobs: list(), presets });
  } catch (e) { return send({ error: e.message }); }
  if (u.pathname === '/do') { if (o.action === 'expire') expire(); else if (o.action === 'drop-backend') for (const s of zSockets) s.destroy(); else return send({ error: 'expire or drop-backend' }); log('DO', o.action); return send({}); }
  if (u.pathname === '/net') { const S = nets[o.n]; if ('cut' in o) { S.cut = o.cut === '1'; if (S.cut) for (const s of S.open) s.destroy(); } log('NET', u.search); return send({ cut: S.cut, open: S.open.size }); }
  if (u.pathname === '/accounts') { if (o.mode) F.mode = o.mode; if (o.delay) F.delay = +o.delay; if (o.ttl) F.ttl = +o.ttl; log('ACCOUNTS', u.search); return send(F); }
  if (u.pathname === '/backend') { if (o.mode) Z.mode = o.mode; if (o.delay) Z.delay = +o.delay; if (o.drop) for (const s of zSockets) s.destroy(); log('BACKEND', u.search); return send({ ...Z, sockets: zSockets.size }); }
  if (u.pathname === '/person') { if (o.forget) { forget(o.email); resetTrakt(); } if (o.did) did(o.email, JSON.parse(o.did)); const p = person(o.email); return send({ id: p.id, profile: p.profile, name: p.name, progress: [...p.progress.values()], watched: [...p.watched.values()], library: [...p.library.values()], profiles: profiles(o.email) }); }
  if (u.pathname === '/iphone') { const done = () => send({ n: iphone, wifi: wifi() }); if (o.close) return closeDoors().then(done); if (!o.n) return done(); iphone = +o.n; return openDoors().then(done, e => send({ error: e.message })); }
  if (u.pathname === '/trakt') { if (o.did) traktDid(JSON.parse(o.did)); return send(TR); }
  if (u.pathname === '/lines') return send(Object.fromEntries(NAMES.map((w, n) => [w, nets[n].used])));
  if (u.pathname === '/about') return send({ pid: process.pid, code: CODE });
  if (u.pathname === '/seen') return send({ unknown, calls: calls.slice(-50), files: asked.slice(-50) });
  lab(q, r, u);
});
reset(); main.requestTimeout = 0; main.listen(at(18200), '127.0.0.1'); accounts.listen(at(18400), '0.0.0.0'); zdoor.listen(at(18401), '127.0.0.1', () => log('up'));
