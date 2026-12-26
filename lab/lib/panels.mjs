// The lists that open inside the player: Subtitles, Audio, Sources, Episodes. The same three words on every device.
// choose(c, 'Subtitles', /^Arabic/, /Arabic/) taps those rows one after the other; lit(c, 'Audio') says which rows are the chosen ones.
import { sleep, until } from './client.mjs'; import { picture } from './clock.mjs';
const WIN = { Subtitles: ['Subs', 'subtitleModal'], Audio: ['Audio', 'audioModal'], Sources: ['Sources', 'sourceModal'], Episodes: ['Episodes', 'episodesModal'], Speed: ['1x', 'speedModal'] };
const rowsJs = id => `(()=>{const m=document.getElementById('${id}');if(!m||m.hidden)return null;return [...m.querySelectorAll('button')].filter(b=>b.offsetParent).map((b,i)=>{const r=b.getBoundingClientRect(),c=(getComputedStyle(b).backgroundColor.match(/[\\d.]+/g)||[]).map(Number);return{i,name:b.innerText.replace(/\\s*\\n\\s*/g,', ').trim()||b.title||b.getAttribute('aria-label')||'',lit:(c.length<4||c[3]>.5)&&c[0]>200&&c[1]>200||b.getAttribute('aria-selected')==='true'||b.getAttribute('aria-pressed')==='true'}})})()`;
const mid = n => [Math.round(n.x + n.cw / 2), Math.round(n.y + n.ch / 2)];
async function open(c, panel) {
  if (!c.phone) { const [word, id] = WIN[panel]; await c.page(`(b=>{b.click();return 1})([...document.querySelectorAll('button')].find(b=>b.offsetParent&&(b.innerText.trim()==='${word}'||b.title==='${word}'||b.getAttribute('aria-label')==='${word}')))`); return until(`the ${panel} list`, () => c.page(rowsJs(id)), { t: 10000 }); }
  if (!c.ios) { c.was = (await c.player())?.playing; if (c.was) { c.sh('cmd media_session dispatch pause'); await sleep(700); } }
  const n = await controls(c, panel); await tap(c, n); await sleep(1300);
}
async function controls(c, name) {
  if (c.ios) return c.buttons(name);
  return until(`the player's ${name}`, async () => { const f = await c.find(name); if (!f) { const [a, b] = c.sh('wm size').match(/(\d+)x(\d+)\s*$/).slice(1).map(Number); c.sh(`input tap ${Math.round(Math.max(a, b) / 2)} ${Math.round(Math.min(a, b) * 0.2)}`); await sleep(500); } return f; }, { t: 20000 });
}
const tap = async (c, n) => c.ios ? c.press(...mid(n)) : c.sh(`input tap ${mid(n).join(' ')}`);
/** The rows of the open list, top to bottom, with `lit` for the white ones. */
export async function rows(c, panel) {
  if (!c.phone) return c.page(rowsJs(WIN[panel][1]));
  const all = (await c.tree()).filter(n => n.cw > 60 && n.st.includes('showing')), png = c.ios ? await c.png() : c.adb('exec-out', 'screencap', '-p'), p = picture(png, 1), k = c.ios ? p.W / (all[0].cw || 1) : 1;
  const words = n => c.ios ? n.name : [n.name, n.desc, ...all.filter(m => m !== n && m.x >= n.x && m.y >= n.y && m.x + m.cw <= n.x + n.cw && m.y + m.ch <= n.y + n.ch).map(m => m.name || m.desc)].filter(Boolean).join(', ');
  const at = (x, y) => x > 0 && y > 0 && x < p.W && y < p.H ? p.at(Math.round(x), Math.round(y)) : 0;
  return all.filter(n => (c.ios ? n.role === 'push button' : /clickable/.test(n.st)) && n.ch < p.H / k * 0.5).map(n => ({ ...n, name: words(n), lit: at((n.x + 9) * k, (n.y + n.ch / 2) * k) > 200 })).filter(n => n.name);
}
/** A phone shows only the first rows of a long list: drag the last one up. */
async function scroll(c, l, back) { if (back) { const [x, y] = mid(l[0]), to = y + l[0].ch * 3; if (c.ios) await c.s('POST', '/wda/dragfromtoforduration', { fromX: x, fromY: y, toX: x, toY: to, duration: 0.05 }); else c.sh(`input swipe ${x} ${y} ${x} ${Math.round(to)} 400`); return sleep(900); }
  const n = l.filter(r => /^Lab|^\d|Episode|S\d/.test(r.name)).at(-1) || l.at(-1), [x, y] = mid(n), to = Math.max(20, y - n.ch * 1.5); if (c.ios) await c.s('POST', '/wda/dragfromtoforduration', { fromX: x, fromY: y, toX: x, toY: to, duration: 0.05 }); else c.sh(`input swipe ${x} ${y} ${x} ${Math.round(to)} 400`); await sleep(900); }
async function close(c, panel) {
  if (!c.phone) { await c.page('closePlayerModal();1').catch(() => {}); return sleep(400); }
  if (c.ios) { const x = (await c.tree()).find(n => n.name === 'Close' && n.role === 'push button' && n.cw > 0); if (x) await tap(c, x); else if (await panelOpen(c, panel)) { const w = (await c.tree())[0]; await c.press(Math.round(w.cw * 0.93), Math.round(w.ch * 0.42)); } return sleep(700); }
  if (await panelOpen(c, panel)) c.sh('input keyevent 4'); await sleep(700); if (c.was) c.sh('cmd media_session dispatch play'); await sleep(500);
}
const panelOpen = async (c, panel) => { const t = await c.texts(); return { Subtitles: /^Languages$/, Audio: /^Audio Tracks$/, Sources: /^Refresh streams$/, Episodes: /^(Episodes|Season \d+)$/ }[panel] ? t.some(w => ({ Subtitles: /^Languages$/, Audio: /^Audio Tracks$/, Sources: /^Refresh streams$/, Episodes: /^(Episodes|Season \d+)$/ })[panel].test(w)) && !t.includes('Playback position,') : false; };
/** Opens a list, taps rows in turn, closes it. A list that closes by itself after a choice is fine. */
export async function choose(c, panel, ...what) {
  await open(c, panel); for (const w of what) {
    let k = 0; const n = await until(`${w} in ${panel}`, async () => { const l = await rows(c, panel), hit = l?.find(r => w.test(r.name)); if (!hit && c.phone && ++k > 1 && l?.length) await scroll(c, l, k > 6 || String(w).includes('None')); return hit; }, { t: 25000, every: 700 });
    if (c.phone) await tap(c, n); else await c.page(`[...document.getElementById('${WIN[panel][1]}').querySelectorAll('button')].filter(b=>b.offsetParent)[${n.i}].click();1`);
    c.note(`${panel}: ${n.name.slice(0, 60)}`); await sleep(900); }
  await close(c, panel);
}
/** The names of the chosen rows. `via` is tapped first (a language, for subtitles). */
export async function lit(c, panel, via) {
  await open(c, panel); if (via) { const n = (await rows(c, panel))?.find(r => via.test(r.name)); if (n) { if (c.phone) await tap(c, n); else await c.page(`[...document.getElementById('${WIN[panel][1]}').querySelectorAll('button')].filter(b=>b.offsetParent)[${n.i}].click();1`); await sleep(900); } }
  let all = await rows(c, panel) || []; for (let i = 0; i < 4 && !all.some(r => r.lit); i++) { await sleep(700); all = await rows(c, panel) || []; } const l = all.filter(r => r.lit).map(r => r.name); if (!l.length) c.note(`${panel}: no row is lit: ${all.map(r => r.name.slice(0, 24)).join(' | ')}`); await close(c, panel); return l;
}
/** What the list offers, without choosing anything. */
export async function offered(c, panel) { await open(c, panel); await sleep(500); const l = (await rows(c, panel) || []).map(r => r.name); await close(c, panel); return l; }
