# iPhone in the lab

A real iPhone on a cable to this PC. No Mac is needed for any of it.

| Piece | What it does | State |
| --- | --- | --- |
| `lab_iphone.exe` | signs, installs, wipes and starts things on the phone, keeps what the lab app has stored and puts it back (`keep`, `put`); `syslog` shows what the phone thinks. Source: nuviozinstaller branch `claude/lab-iphone`, `core/examples/lab_iphone.rs`; copy the built exe to `%LOCALAPPDATA%\nuvio-lab` (rename the old one first, it may be running) | works |
| helper app | Appium's WebDriverAgent, presses the buttons and reads the screen. `wrap` turns their zip into `wda\helper.ipa` | works |
| lab app | a published iPhone Debug with the two server addresses swapped for this PC's (equally long, so no rebuild): `lab-app` makes `ios\lab.ipa`, id `com.nuvio.app.z.lab` | works, made from the unpublished build of `3b03ecb20` |
| `lib/iphone.mjs` | the same words as `Client`. The player is read from its buttons, and from the clock in the test film's picture while they are hidden (`lib/clock.mjs`) | works |
| Wi-Fi doors 84, 8401, 8402 | how the phone reaches the lab. Only what the app needs, only from the home network | answer |

This PC's address is inside `lab.ipa` (`http://3232261170:84` is 192.168.100.50 as a number). If the router gives the PC another one, make the ipa again.

## Every day

**Do Not Disturb on, for as long as the lab uses it.** The maintainer keeps it on (said 2026-12-28): do not ask, only say so when the phone is locked. The iPhone takes part only with `--dnd` behind the command. Notifications drop down over the buttons at the top, and a press then opens somebody's message (happened 2026-12-27). The lab presses only while its own app is in front; if another one is, it stops, writes `iphone.hands-off` in the lab's folder and leaves the phone alone until that file is deleted, after its owner has looked.

Phone on the cable and unlocked, with Auto-Lock on Never (Settings, Display & Brightness): it locks itself between runs otherwise, and only a person can unlock it. `node lab.mjs test <feature>` includes the iPhone by itself (conditions `iphone` and `windows-iphone`); by hand it is `set ana.on=iphone`, then `open 0 ana@lab.test`. The helper starts when it is needed.

**Apps signed with a free Apple ID stop after 7 days.** Installed 2026-12-25, so again before 2027-01-01: `install wda\helper.ipa`, `install ios\lab.ipa`. Then write the new last day into `%LOCALAPPDATA%\nuvio-lab\ios\expires.txt` (`2027-01-01`): the check before a run warns from three days before.

By hand, `install` wants `LAB_CODE_FILE` set to `%LOCALAPPDATA%\nuvio-lab\apple-code.txt`, where it looks for a code if Apple asks for one. It works while the phone is locked.

Code that is not published yet: `gh workflow run debug-release.yml --ref <branch> -f diagnostic_ios_only=true` builds only the iPhone app and publishes nothing. "Not acquired by Runner" means GitHub had no Mac: run it again.

A newer Debug on the phone: download its ipa as `ios\debug.ipa`, then `lab_iphone.exe lab-app ios\debug.ipa ios\lab.ipa com.nuvio.app.z.lab "Nuvio Z Lab" https://api.nuvio.tv http://3232261170:84 https://api.zokaper.cc http://3232261170:8401`, then `again ios\lab.ipa`: that signs it with the permission the phone already has and does not ask Apple anything. `install` is only for when that permission has run out.

Its builds have no Trakt key, so Trakt cannot be tried on the iPhone.

## From nothing

1. `iphone-signin.ps1`: the maintainer types the Apple ID. **Do not try a refused password again**, that locks the account. The tool says at which step Apple refused. "Before the password" means Apple does not take the signer itself, whatever it says about the login: look at `nab138/iloader`'s newest release before asking the maintainer to type anything (2026-12-28: it was isideload being too old).
2. `install wda\helper.ipa`, and the owner trusts it on the phone: Settings, General, VPN & Device Management.
3. A free account holds three apps on a phone. On this one: Nuvio Z Debug (real servers, before a release), the helper, the lab app. The normal Nuvio Z was removed for it, decided by the maintainer 2026-12-25.
4. `install ios\lab.ipa`. The first start asks for the local network: Allow.

After a failed install, `install %TEMP%\<ipa>_extracted\Payload\<name>.app` repeats it without asking Apple.

## When it does not work

| What you see | What it is |
| --- | --- |
| `ECONNREFUSED` in the middle of a run | `lab_iphone.exe` stopped. The next run starts it again |
| `RSD DTX handshake failed` (with `LAB_LOG=info`), `ConnectionRefused` or `unexpected response`, again and again | the phone's own test service is stuck, seen 2026-12-26 after a few hours of tests. Not confirmed yet: cable out and in, or else restart the phone (its owner must unlock it) |
| Tests press the wrong row | rows behind the tabs still count as visible; lists of settings use `{ row: true }`, which brings the row to the middle first |
| `FAILED UnexpectedResponse("unexpected response")` from `run` | the phone refused to open the helper. `syslog 15` meanwhile; "Needs Explicit User Trust" is step 2 |
| code 103, and `No matching profile found` in `syslog` | the helper's test bundle was signed as an app. The tool signs it a second time (`sign_again`) |
| "Couldn't reach the Nuvio server", nothing in `/seen`, `Local network prohibited` in `syslog` | iOS keeps that permission by the uuid in the program file, and every Xcode debug build has the same one, so Nuvio Z Debug's missing permission counted for the lab app. `lab-app` gives it its own (`own_uuid`). Restarting, reinstalling and the switch in Settings do not help |

Never use `install` for an account whose signing key is not on this PC (`check` says so): a new key can cancel the one the apps on the phone were signed with.

Test phone: iPhone 14 Pro, iOS 26.5, trusts this PC, Developer Mode on.
