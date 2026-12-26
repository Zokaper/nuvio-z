// Reads the clock that is part of the test films' picture ("A  00:01:15.417") from a screenshot: what the viewer really
// sees, also while the player shows no buttons. Fifteen equally wide characters, always in the same place.
import zlib from 'node:zlib';
const COLS = 10, ROWS = 14, AT = [3, 4, 6, 7, 9, 10, 12, 13, 14]; // where the digits are among the fifteen
/** The top `rows` lines of a PNG as brightness (8 bits a channel, not interlaced: what an iPhone gives). */
export function picture(png, share) {
  const W = png.readUInt32BE(16), H = png.readUInt32BE(20), n = { 2: 3, 6: 4 }[png[25]]; if (png[24] !== 8 || !n || png[28]) throw new Error('a kind of PNG the clock reader does not know');
  const parts = []; for (let i = 8; i < png.length;) { const l = png.readUInt32BE(i); if (png.toString('latin1', i + 4, i + 8) === 'IDAT') parts.push(png.subarray(i + 8, i + 8 + l)); i += l + 12; }
  const raw = zlib.inflateSync(Buffer.concat(parts)), row = W * n, rows = Math.ceil(H * share), out = Buffer.alloc(row * rows);
  for (let y = 0; y < rows; y++) { const f = raw[y * (row + 1)], s = y * (row + 1) + 1, o = y * row;
    for (let x = 0; x < row; x++) { const a = x >= n ? out[o + x - n] : 0, b = y ? out[o + x - row] : 0; let p = 0;
      if (f === 1) p = a; else if (f === 2) p = b; else if (f === 3) p = (a + b) >> 1; else if (f === 4) { const c = x >= n && y ? out[o + x - row - n] : 0, q = a + b - c, da = Math.abs(q - a), db = Math.abs(q - b), dc = Math.abs(q - c); p = da <= db && da <= dc ? a : db <= dc ? b : c; }
      out[o + x] = raw[s + x] + p; } }
  return { W, H, at: (x, y) => out[y * row + x * n + 1] };
}
/** Each digit as a small grid of brightness, 0 to 9. */
export function cells(png) {
  const p = picture(png, 0.56), k = p.H / 1178, x0 = p.W / 2 - 743 * k, w = 99.05 * k, y0 = 532 * k, h = 113 * k, all = [];
  if (p.W < p.H) return null;
  for (const c of AT) { const g = []; for (let r = 0; r < ROWS; r++) for (let q = 0; q < COLS; q++) { let sum = 0, m = 0; for (let y = y0 + r * h / ROWS; y < y0 + (r + 1) * h / ROWS; y += 2) for (let x = x0 + c * w + q * w / COLS; x < x0 + c * w + (q + 1) * w / COLS; x += 2) { sum += p.at(Math.round(x), Math.round(y)); m++; } g.push(sum / m); } all.push(g); }
  const top = Math.max(...all.flat()); return top < 60 ? null : all.map(g => g.map(v => Math.round(v / top * 9)));
}
const DIGITS = ['00389983000187348820059200295008700008801950005991293016989229316954922957830492299830049119820006900870000870059200394001884587100038997200', '00037920000159892000059549200003304920000000492000000049200000004920000000492000000049200000004920000000492000000049200003668976500499999970', '01599982000495359700014000691000000049200000004920000000591000000186000000078100000059300000049500000029600000028710000006987777600799999980', '02899972000254359700000000691000000049100000006800000113940000288970000014469710000000394000000008600000000960000000393003444697000599985100', '00001895000000599500000185950000058195000019509500005810950002940095000780009500393000950069666698635888889884011111951000000095000000009400', '02999999000296555500029200000002920000000292000000029543100002999984000022237920000000295000000009600000001950000000592002444695000499984000', '00026899100028965510007820000002930000000580000000067355510007998898200883002960086000069007700005900680000680049300186001884479200028998300', '09999999800555555870000000195000000049100000008700000002930000000680000000195000000059200000008700000003940000000681000000196000000049200000', '00589996000396336930069100196006800008600593003940018943871000289981000059679500039601694007810018700970000780088100187005974479300158998400', '00489982000396338800088000393019600009602950000770196000077007930148800289998870001454276000000019400000004920000004960002667971000488741000'].map(t => [...t].map(Number));
/** Seconds, or null when the clock is not there or something covers it. */
export function clock(png) {
  const all = cells(png); if (!all) return null; let text = '';
  for (const g of all) { const far = DIGITS.map(d => d.reduce((s, v, i) => s + (v - g[i]) ** 2, 0) / d.length), best = Math.min(...far); if (best > 4) return null; text += far.indexOf(best); }
  const [h, m, s, ms] = [text.slice(0, 2), text.slice(2, 4), text.slice(4, 6), text.slice(6)].map(Number); return m > 59 || s > 59 ? null : h * 3600 + m * 60 + s + ms / 1000;
}
