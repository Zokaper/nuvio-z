// The fake add-on "Lab" and its misbehaving file server. Control: /ctl?src=a&mode=freeze (see README).
import net from 'node:net'; import http from 'node:http'; import fs from 'node:fs'; import { port } from './lane.mjs';
export const log = (...a) => console.log(new Date().toTimeString().slice(0, 8), ...a);
const HOME = process.env.LAB_HOME;
const M = n => { const p = `${HOME}/media/${n}`; return { p, size: fs.statSync(p).size }; };
export const G = { sizes: 'true', cut: false, block: false, slowReal: 0, addon: 'ok', addonDelay: 300, order: ['a', 'b', 'c', 'd'], subs: 'good,late,early,drift,wrong', subMode: 'ok' };
// shape: q = ?token&expires, p = token in the path, r = fixed address that redirects to a path one
const mk = (id, media, shape, res, group, gb) => ({ id, media, shape, res, group, gb, mode: 'ok', bps: 0, trunc: 0, gen: 1, delay: 0 });
export const SRC = { a: mk('a', 'A.mkv', 'p', '1080p', 'AAA', 2.0), b: mk('b', 'B.mkv', 'p', '1080p', 'BBB', 1.3), c: mk('c', 'B.mkv', 'q', '720p', 'CCC', 1.1), d: mk('d', 'B.mkv', 'r', '720p', 'DDD', 1.0), y: mk('y', 'CH.mkv', 'p', '1080p', 'YYY', 2.2), x: mk('x', 'CUT.mkv', 'p', '1080p', 'XXX', 1.3), m: mk('m', 'MULTI.mkv', 'p', '1080p', 'MMM', 1.35), r: mk('r', 'R.mkv', 'p', '1080p', 'RRR', 2.7) };
const open = new Map(); // socket -> src id
const all = new Set();
const track = s => { if (all.has(s)) return; all.add(s); s.on('close', () => all.delete(s)); s.on('error', () => s.destroy()); };
// A name, not 127.0.0.1: the app takes a bare local address for a server in the house, which needs no internet, and then
// never waits for a lost connection. Public DNS answers this name with 127.0.0.1, so a phone on the cable finds it too.
export const HOST = 'lab.127.0.0.1.nip.io', base = `http://${HOST}:${port(18200)}`;
const urlOf = (s, v) => s.shape === 'q' ? `${base}/f/${s.id}/${v}/${s.group}.mkv?token=k${s.gen}&expires=99${s.gen}`
  : s.shape === 'p' ? `${base}/dl/${s.id}/k${s.gen}/${v}/${s.group}.mkv` : `${base}/play/${s.id}/${v}/${s.group}.mkv`;
const json = (r, o, c = 200) => { r.writeHead(c, { 'content-type': 'application/json', 'access-control-allow-origin': '*' }); r.end(JSON.stringify(o)); };

/** For `no-picture`: where a film names the format of its picture, so that it can be sent out under a name nobody knows. The sound stays good. */
const names = {}; const nameOf = m => names[m.p] ??= (() => { const b = Buffer.alloc(4 << 20), f = fs.openSync(m.p, 'r'); fs.readSync(f, b, 0, b.length, 0); fs.closeSync(f); const at = b.indexOf('V_MPEG'); let n = at; while (/[A-Z0-9_/]/.test(String.fromCharCode(b[n]))) n++; return { at, with: Buffer.from('V_NOSUCHFORMAT'.padEnd(n - at, 'X').slice(0, n - at)) }; })();

/** For `notice`: the clip an add-on sends when it has no film, "Failed to download" and the like. The film goes out saying it is 30 seconds long. */
const lengths = {}; const lengthOf = m => lengths[m.p] ??= (() => { const b = Buffer.alloc(65536), f = fs.openSync(m.p, 'r'); fs.readSync(f, b, 0, b.length, 0); fs.closeSync(f); const at = b.indexOf(Buffer.from([0x44, 0x89, 0x88])), w = Buffer.alloc(8); if (at < 0) throw new Error(`no length in ${m.p}`); w.writeDoubleBE(30000); return { at: at + 3, with: w }; })();
const PATCHES = { 'no-picture': nameOf, notice: lengthOf };

export const asked = [];
function serveFile(q, r, s) {
  const m = M(s.media), mode = s.mode;
  const range = /bytes=(\d+)-(\d*)/.exec(q.headers.range || '');
  asked.push({ at: Date.now(), src: s.id, mode, range: q.headers.range || '' }); if (asked.length > 5000) asked.shift();
  log('file', s.id, 'g' + s.gen, mode, q.headers.range || 'no-range', (q.headers['user-agent'] || '').slice(0, 24));
  if (mode === 'refuse') return q.socket.destroy();
  if (mode === 'hang') return;
  if (/^\d{3}$/.test(mode)) { r.writeHead(Number(mode), { 'content-type': 'text/plain' }); return r.end('no'); }
  if (mode === 'html') { r.writeHead(200, { 'content-type': 'text/html' }); return r.end('<html><body>Your account was used from another IP</body></html>'); }
  if (mode === 'empty') { r.writeHead(200, { 'content-type': 'video/x-matroska', 'content-length': 0 }); return r.end(); }
  if (mode === 'loop') { r.writeHead(302, { location: q.url }); return r.end(); }
  if (mode === 'garbage') { r.writeHead(200, { 'content-type': 'video/x-matroska', 'content-length': 5e6 }); return r.end(Buffer.alloc(5e6, 0x5a)); }
  const start = range && mode !== 'norange' ? Number(range[1]) : 0;
  if (start >= m.size) { r.writeHead(416, { 'content-range': `bytes */${m.size}` }); return r.end(); }
  const end = range && range[2] && mode !== 'norange' ? Math.min(Number(range[2]), m.size - 1) : m.size - 1;
  const h = { 'content-type': 'video/x-matroska', 'content-length': end - start + 1 };
  if (mode !== 'norange') { h['accept-ranges'] = 'bytes'; if (range) h['content-range'] = `bytes ${start}-${end}/${m.size}`; }
  r.writeHead(range && mode !== 'norange' ? 206 : 200, h);
  if (q.method === 'HEAD') return r.end();
  if (mode === 'hangbody') { r.write(Buffer.alloc(0)); r.flushHeaders(); return; }
  open.set(q.socket, s.id); q.socket.on('close', () => open.delete(q.socket));
  const f = fs.openSync(m.p, 'r'); let pos = start, sent = 0, dead = false;
  r.on('close', () => { if (!dead) { dead = true; fs.closeSync(f); } });
  const step = () => {
    if (dead) return;
    if (s.mode === 'freeze') return void setTimeout(step, 250);
    if (s.trunc && sent >= s.trunc) { log('truncated', s.id, 'after', sent); return q.socket.destroy(); }
    const bps = s.bps, n = Math.min(bps ? Math.max(4096, bps / 10 | 0) : 262144, end - pos + 1);
    if (n <= 0) return r.end();
    const b = Buffer.allocUnsafe(n); fs.readSync(f, b, 0, n, pos); if (PATCHES[mode]) { const o = PATCHES[mode](m), from = Math.max(pos, o.at), to = Math.min(pos + n, o.at + o.with.length); if (from < to) o.with.copy(b, from - pos, from - o.at, to - o.at); } pos += n; sent += n;
    const ok = r.write(b); if (bps) setTimeout(step, 100); else if (ok) setImmediate(step); else r.once('drain', step);
  };
  step();
}

export function lab(q, r, u) {
  const p = decodeURIComponent(u.pathname);
  let m;
  if ((m = /^\/(f|dl|play)\/(\w)\//.exec(p))) {
    const s = SRC[m[2]]; if (!s) return json(r, {}, 404);
    if (m[1] === 'play') { r.writeHead(302, { location: `${base}/dl/${s.id}/k${s.gen}/${p.split('/')[3]}/${s.group}.mkv` }); return r.end(); }
    const g = m[1] === 'f' ? Number((u.searchParams.get('token') || 'k0').slice(1)) : Number(p.split('/')[3].slice(1));
    if (g !== s.gen) { log('EXPIRED link', s.id, 'g' + g); r.writeHead(403); return r.end('expired'); }
    return s.delay ? setTimeout(() => serveFile(q, r, s), s.delay) : serveFile(q, r, s);
  }
  if ((m = /^\/subs\/(\w+)\.srt/.exec(p))) {
    log('subtitle', m[1], G.subMode);
    if (G.subMode === 'hang') return; if (G.subMode !== 'ok') { r.writeHead(Number(G.subMode)); return r.end(); }
    r.writeHead(200, { 'content-type': 'application/x-subrip' }); return r.end(fs.readFileSync(`${HOME}/media/ext_${m[1]}.srt`));
  }
  if (p.endsWith('manifest.json')) return json(r, { id: 'org.nztest.lab', version: '1.0.0', name: 'Lab', description: 'Test lab', resources: ['stream', 'subtitles'], types: ['movie', 'series'], idPrefixes: ['tt'], catalogs: [] });
  if ((m = /^\/stream\/(\w+)\/(.+)\.json/.exec(p))) {
    const v = m[2], [id, se, ep] = v.split(':'); log('addon asked', v, G.addon);
    if (G.addon === 'hang') return; if (/^\d{3}$/.test(G.addon)) return json(r, {}, Number(G.addon));
    const tag = se ? `S${se.padStart(2, '0')}E${ep.padStart(2, '0')}` : G.film ? 'BluRay' : id === 'tt4154796' ? '2019' : '2010';
    const T = { tt1196946: 'The.Mentalist', tt1375666: 'Inception', tt4154796: 'Avengers.Endgame', tt0903747: 'Breaking.Bad' }[id] || 'Unknown.Title', named = !se && G.film || T;
    const streams = G.addon === 'empty' ? [] : G.order.map(k => SRC[k]).map(s => ({
      name: `Lab ${s.res}`, title: `${named}.${tag}.${s.res}.WEB-DL.H264-${s.group}\n💾 ${s.gb} GB`, url: urlOf(s, v),
      behaviorHints: { filename: `${named}.${tag}.${s.res}.WEB-DL.H264-${s.group}.mkv`, videoSize: G.sizes === 'true' ? M(s.media).size : Math.round(s.gb * 1e9), bingeGroup: `lab-${s.group}` } }));
    return setTimeout(() => json(r, { streams }), G.addonDelay);
  }
  if (/^\/subtitles\//.test(p)) return json(r, { subtitles: G.subs.split(',').filter(Boolean).map(n => ({ id: n, lang: /^(ara|spa)_/.test(n) ? n.slice(0, 3) : 'eng', url: `${base}/subs/${n}.srt` })) });
  json(r, {}, 404);
}

export const dropSource = id => { for (const [k, x] of open) if (id === '*' || x === id) k.destroy(); };
export const expire = () => { for (const s of Object.values(SRC)) s.gen++; dropSource('*'); };
export function ctl(u, r) {
  const o = Object.fromEntries(u.searchParams), s = o.src ? (o.src === '*' ? Object.values(SRC) : [...o.src].map(k => SRC[k])) : [];
  for (const x of s) {
    if (o.mode) x.mode = o.mode; if (o.bps) x.bps = +o.bps; if (o.trunc) x.trunc = +o.trunc; if (o.delay) x.delay = +o.delay; if (o.shape) x.shape = o.shape; if (o.media) x.media = o.media;
    if (o.expire) { x.gen++; } if (o.expire || o.drop) for (const [k, id] of open) if (id === x.id) k.destroy();
  }
  for (const k of ['addon', 'subs', 'subMode']) if (k in o) G[k] = o[k];
  if (o.addonDelay) G.addonDelay = +o.addonDelay; if (o.order) G.order = [...o.order]; if ('slowReal' in o) G.slowReal = +o.slowReal;
  if ('block' in o) G.block = o.block === '1';
  
  if (o.reset) { for (const x of Object.values(SRC)) Object.assign(x, { mode: 'ok', bps: 0, trunc: 0, delay: 0, shape: { a: 'p', b: 'p', c: 'q', d: 'r', x: 'p', y: 'p', m: 'p', r: 'p' }[x.id] }); Object.assign(G, { cut: false, block: false, addon: 'ok', addonDelay: 300, order: ['a', 'b', 'c', 'd'], subMode: 'ok', subs: 'good,late,early,drift,wrong' }); SRC.a.shape = SRC.b.shape = 'p'; }
  log('CTL', u.search); json(r, { G, SRC: Object.values(SRC).map(x => `${x.id}:${x.shape}:${x.mode}:g${x.gen}:bps${x.bps}:tr${x.trunc}`), open: [...open.values()] });
}

