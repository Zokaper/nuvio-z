// A person who is signed in already. Getting there (sign in, the welcome page, Settings, Instant) took a third of every test, so
// it is done once per build and person, and what the app had stored by then is put back at the start of each test after that.
// The account itself is not part of it: `clean` and `before` decide what is on it, as always.
import { execFileSync } from 'node:child_process'; import { createHash } from 'node:crypto'; import fs from 'node:fs'; import path from 'node:path'; import { HOME } from './client.mjs'; import { ADB, APK, APP } from './phone.mjs'; import { bridge } from './iphone.mjs';
const hash = s => createHash('sha1').update(s).digest('hex').slice(0, 10), DATA = ['Roaming', 'Local', 'prefs'], FAR = '/data/local/tmp/nuvio-lab';
/** Which build this is. Another build never gets what this one stored; null: this one cannot be kept. */
const made = (c, build) => { try { return c.ios ? String(fs.statSync(`${HOME}/ios/lab.ipa`).mtimeMs) : c.phone ? String(fs.statSync(APK).mtimeMs) : fs.readFileSync(`${HOME}/${build}/from.json`, 'utf8'); } catch { return null; } };
/** Where it is kept, or null where the lab cannot do this: the public version. */
export function place(c, email, how, { build = 'build' } = {}) {
  const from = build === 'public' ? null : made(c, build); if (!from) return null; const own = `${path.basename(c.dir)}-${build}-${how}`;
  if (c.ios) return { own: `${HOME}/saved/iphone-${own}`, at: `${HOME}/saved/iphone-${own}-${hash(from + email)}.zip` }; // in a party the same person can be on Windows in this lane, and keeps their own
  return c.phone ? { own: `${FAR}-${own}`, at: `${FAR}-${own}-${hash(from + email)}.tar` } : { own: `${HOME}/saved/${own}`, at: `${HOME}/saved/${own}-${hash(from + email)}` };
}
export const has = (c, p) => c.ios ? fs.existsSync(p.at) : c.phone ? c.sh(`ls ${p.at} 2>/dev/null || true`).trim() === p.at : fs.existsSync(`${p.at}/done`);
/** Keeps what the app has stored. Only while it is stopped. What the build before it kept goes away. */
export function keep(c, p) {
  if (c.phone && !c.ios) {
    c.sh(`rm -f ${p.own}-*`); const said = c.sh(`run-as ${APP} sh -c 'cd /data/data/${APP} && tar -cf - databases files no_backup shared_prefs' > ${p.at}.part && mv ${p.at}.part ${p.at}; echo end $?`); if (!/end 0/.test(said)) throw new Error(`could not keep the app's data: ${said.slice(0, 200)}`);
    return;
  }
  fs.mkdirSync(`${HOME}/saved`, { recursive: true }); for (const f of fs.readdirSync(`${HOME}/saved`)) if (f.startsWith(`${path.basename(p.own)}-`)) fs.rmSync(`${HOME}/saved/${f}`, { recursive: true, force: true });
  if (c.ios) { c.note(bridge('keep', c.app, p.at).trim()); return; }
  // Without its logs: the next test would be blamed for what stands in them.
  for (const d of DATA) if (fs.existsSync(`${c.dir}/${d}`)) fs.cpSync(`${c.dir}/${d}`, `${p.at}/${d}`, { recursive: true, filter: f => path.basename(f) !== 'logs' });
  fs.writeFileSync(`${p.at}/done`, '');
}
/** Puts it back into an app that is blank and not running. */
export function putBack(c, p) {
  if (c.ios) { bridge('put', c.app, p.at); return; }
  if (!c.phone) { for (const d of DATA) if (fs.existsSync(`${p.at}/${d}`)) fs.cpSync(`${p.at}/${d}`, `${c.dir}/${d}`, { recursive: true }); return; }
  const said = c.sh(`run-as ${APP} sh -c 'cd /data/data/${APP} && tar -xf -' < ${p.at}; echo end $?`); if (!/end 0/.test(said)) throw new Error(`could not put the app's data back: ${said.slice(0, 200)}`);
}
