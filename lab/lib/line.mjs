// A person's internet connection: ping, jitter, speed, gaps and failures. `line.check.mjs` tests it each time the servers start.
import { Transform } from 'node:stream';
/** A line with gaps: when something due at `t` can really arrive. */
const GAP = 4000; export const moving = (S, t) => { if (!S.gaps) return t; const into = t % (S.gaps * 1000); if (into >= GAP) return t; S.used.held++; return t - into + GAP; };
/** Does this new connection fail? Counted, so that a run can show that its bad line was used. */
export const fails = S => { S.used.connections++; const no = S.cut || Math.random() * 100 < S.loss; if (no) S.used.refused++; return no; };
/** Carries bytes the way a person's line would: half the ping each way, some jitter, never out of order, no faster than their speed.
 *  The speed is that of the whole line: everything they have open shares it, as at home. Until 2026-12-29 each connection had it to itself.
 *  One timer for the whole queue: until 2026-12-26 every piece had its own, timers do not keep their order, and films arrived scrambled. */
export function line(S) {
  let queued = 0, last = 0, timer = null, held = null, ended = null; const queue = [], room = S.speed ? 262144 : 1048576;
  const pump = me => {
    timer = null; if (me.destroyed) return;
    while (queue.length && queue[0].due <= Date.now()) { const { b } = queue.shift(); queued -= b.length; me.push(b); }
    if (held && queued <= room) { const cb = held; held = null; cb(); }
    if (queue.length) timer ||= setTimeout(pump, Math.max(1, Math.ceil(queue[0].due - Date.now())), me); else if (ended) ended();
  };
  return new Transform({ highWaterMark: 65536, transform(b, _, cb) {
    S.used.bytes += b.length; if (!S.ping && !S.jitter && !S.speed && !S.gaps && !queue.length) return cb(null, b);
    const now = Date.now(); S.free = Math.max(S.free || 0, now) + (S.speed ? b.length / (S.speed * 125) : 0); last = Math.max(last, moving(S, S.free + S.ping / 2 + Math.random() * S.jitter / 2));
    queue.push({ b, due: last }); queued += b.length; timer ||= setTimeout(pump, Math.max(1, Math.ceil(last - now)), this); if (queued > room) held = cb; else cb();
  }, flush(cb) { if (queue.length) ended = cb; else cb(); }, destroy(e, cb) { clearTimeout(timer); queue.length = 0; cb(e); } });
}
