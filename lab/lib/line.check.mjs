// Sends numbered bytes over every kind of bad line and checks that they arrive complete and in order. `node lib/line.check.mjs`
import { Readable } from 'node:stream'; import { line } from './line.mjs';
const kinds = { slow: { ping: 200, jitter: 200, speed: 12 }, shaky: { ping: 80, gaps: 20 }, lossy: { ping: 120 }, far: { ping: 350, jitter: 80 } }, total = 3e6;
const one = k => new Promise(ok => {
  const S = { ping: 0, jitter: 0, speed: 0, gaps: 0, ...k, used: { bytes: 0, held: 0 } }; let at = 0, got = 0, wrong = 0, last = -1, rest = Buffer.alloc(0);
  const feed = new Readable({ read() { if (at >= total) return void this.push(null); const n = Math.min(4 * (1000 + (Math.random() * 15000 | 0)), total - at), b = Buffer.alloc(n); for (let o = 0; o < n; o += 4) b.writeUInt32LE((at + o) / 4, o); at += n; setImmediate(() => this.push(b)); } });
  feed.pipe(line(S)).on('data', b => { got += b.length; b = Buffer.concat([rest, b]); const n = b.length & ~3; for (let o = 0; o < n; o += 4) { const v = b.readUInt32LE(o); if (v !== last + 1) wrong++; last = v; } rest = b.subarray(n); }).on('end', () => ok(!wrong && got === total));
});
const r = await Promise.all(Object.entries(kinds).map(async ([n, k]) => [n, (await Promise.all(Array.from({ length: 5 }, () => one(k)))).filter(x => !x).length])), bad = r.filter(([, n]) => n);
// Two downloads at once share the line: 3 MB in all at 40 megabits is 0.6 seconds, and 0.3 if each had the line to itself.
const S2 = { ping: 0, jitter: 0, speed: 40, gaps: 0, used: { bytes: 0, held: 0 } }, began = Date.now(), half = () => new Promise(ok => Readable.from(Array.from({ length: 150 }, () => Buffer.alloc(10000))).pipe(line(S2)).on('data', () => {}).on('end', ok));
await Promise.all([half(), half()]); if (Date.now() - began < 500) bad.push(['shared', 5]);
console.log(bad.length ? `THE BAD LINES DAMAGE WHAT THEY CARRY: ${bad.map(([n, k]) => `${n} ${k} of 5`).join(', ')}` : 'the bad lines carry everything in order'); process.exitCode = bad.length ? 1 : 0;
