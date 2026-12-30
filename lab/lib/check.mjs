// What stands in the way of a run, looked at before it begins instead of found out halfway: a phone that is locked, a pop-up, a PC
// that is busy with something forgotten. `stop` is what has to be put right first, `tell` what is worth knowing.
import { execFileSync } from 'node:child_process'; import fs from 'node:fs'; import { HOME } from './client.mjs'; import { ADB, devices } from './phone.mjs'; import { parts } from './pairs.mjs';
const ps = c => execFileSync('powershell', ['-NoProfile', '-Command', c], { stdio: 'pipe', maxBuffer: 1e7 }).toString().trim(), list = t => t ? [JSON.parse(t)].flat() : [];
/** The PC: how busy it is over five seconds and with what, its memory, its power, its disk. */
function pc(need) {
  const stop = [], tell = [], r = JSON.parse(ps(`$cores=[Environment]::ProcessorCount; $a=@{}; Get-Process | % { $a[$_.Id]=$_.CPU }; $t=Get-Date; Start-Sleep 5; $s=((Get-Date)-$t).TotalSeconds;
    $all=Get-Process | ? { $a.ContainsKey($_.Id) -and $_.CPU } | % { [pscustomobject]@{ id=$_.Id; name=$_.ProcessName; part=[math]::Round(100*($_.CPU-$a[$_.Id])/$s/$cores,1) } };
    $top=$all | Sort-Object part -Descending | Select-Object -First 5; $busy=($all | Measure-Object part -Sum).Sum;
    $o=Get-CimInstance Win32_OperatingSystem; $b=Get-CimInstance Win32_Battery | Select-Object -First 1;
    $java=Get-CimInstance Win32_Process -Filter "Name='java.exe'" | ? { $_.CommandLine -match 'GradleDaemon|KotlinCompileDaemon' } | % { [pscustomobject]@{ id=$_.ProcessId; gb=[math]::Round($_.WorkingSetSize/1GB,1) } };
    @{ top=@($top); busy=[double]$busy; free=[math]::Min($o.FreePhysicalMemory,$o.FreeVirtualMemory)/1MB; java=@($java); battery=$(if($b){$b.BatteryStatus}else{2}); disk=(Get-PSDrive C).Free/1GB; sleep=[string](powercfg /q SCHEME_CURRENT SUB_SLEEP STANDBYIDLE | Select-String 'AC Power') } | ConvertTo-Json -Depth 4 -Compress`));
  const top = r.top.filter(p => p.part >= 2), busy = r.busy, names = top.map(p => `${p.name} ${p.part}% (${p.id})`).join(', '), java = r.java.reduce((n, p) => n + p.gb, 0);
  if (busy >= 40) stop.push(`the PC is already ${Math.round(busy)}% busy, and the app would freeze because of it: ${names}`); else if (busy >= 15) tell.push(`the PC is ${Math.round(busy)}% busy already: ${names}`);
  const left = java >= 1 ? `. Build tools left running hold ${java.toFixed(1)} GB (${r.java.map(p => p.id).join(', ')}): a build, or left over from one` : '';
  if (r.free < need + 2) stop.push(`only ${r.free.toFixed(1)} GB of memory to spare, and this needs about ${need + 2}${left}`); else if (left) tell.push(left.slice(2));
  if (r.battery === 1) stop.push('the PC runs on its battery'); if (r.disk < 5) stop.push(`only ${r.disk.toFixed(1)} GB left on C:`);
  const nap = parseInt(r.sleep.split(':').pop(), 16); if (nap) tell.push(`the PC goes to sleep after ${Math.round(nap / 60)} minutes without anybody at it, if nothing keeps it awake`); return { stop, tell };
}
function android() {
  const stop = [], tell = []; for (const d of devices().filter(d => !d.emulator)) { const [off, plugged, power] = [0, 1, 2].map((_, i) => execFileSync(ADB, ['-s', d.id, 'shell', ['settings get system screen_off_timeout', 'settings get global stay_on_while_plugged_in', 'dumpsys battery'][i]]).toString()), charging = /powered: true/.test(power), level = +power.match(/level: (\d+)/)?.[1];
    if (+off < 1800000 && !(+plugged && charging)) stop.push(`the ${d.model} turns its screen off after ${Math.round(+off / 1000)} s, and then only a person can unlock it`);
    // Marked by hand for a test on 2026-12-29 and forgotten: the app then asks "You're on mobile data" before every film, and 33 runs failed on that.
    if (/^\s*([^\n]*);true\s*$/m.test(execFileSync(ADB, ['-s', d.id, 'shell', 'n=$(dumpsys wifi | grep -m1 "mWifiInfo SSID" | cut -d\'"\' -f2); cmd netpolicy list wifi-networks | grep -F "$n;"']).toString())) stop.push(`the Wi-Fi of the ${d.model} is marked as metered, so the app takes it for mobile data (cmd netpolicy set metered-network <name> undefined; the phone drops off wireless adb while it changes)`);
    if (!charging && level < 40) stop.push(`the ${d.model} is at ${level}% and not charging`); else if (!charging) tell.push(`the ${d.model} is not charging (${level}%)`); }
  return { stop, tell };
}
function iphone() {
  const f = `${HOME}/ios/expires.txt`, tell = [], stop = [];
  if (fs.existsSync(f)) { const days = Math.floor((new Date(fs.readFileSync(f, 'utf8').trim()) - Date.now()) / 86400000); if (days < 0) stop.push('the lab apps on the iPhone have run out: sign them again (IPHONE.md)'); else if (days < 3) tell.push(`the lab apps on the iPhone run out in ${days} day(s)`); } return { stop, tell };
}
/** `can`: what `available` said of each device. `people`: how many the largest test needs. */
export function check(on, can, people) {
  const has = d => on.some(o => parts(o).includes(d)), stop = on.filter(d => !can[d].build).map(d => `${d}: ${can[d].why}`), tell = [], apps = on.reduce((n, d) => n + Math.max(0, people - parts(d).filter(p => p !== 'windows').length), 0);
  // Not all of them have to run at the same moment: `together` lets what does not fit wait. So this asks for the largest one only.
  const need = 1.5 * Math.min(people, Math.max(apps, 0)); for (const f of [() => pc(need), ...(has('android') || has('phone') ? [android] : []), ...(has('iphone') ? [iphone] : [])]) try { const r = f(); stop.push(...r.stop); tell.push(...r.tell); } catch (e) { tell.push(`could not look at everything: ${String(e.message).split('\n')[0].slice(0, 160)}`); }
  return { stop, tell };
}
