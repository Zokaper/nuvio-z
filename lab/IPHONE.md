# iPhone in the lab

A real iPhone on a cable to this PC. No Mac is needed for any of it.

| Piece | What it does | State |
| --- | --- | --- |
| `lab_iphone.exe` | signs, installs and starts things on the phone. Source: nuviozinstaller branch `claude/lab-iphone`, `core/examples/lab_iphone.rs`; copy the built exe to `%LOCALAPPDATA%\nuvio-lab` | builds; `apps`, `check`, `wrap` and `lab-app` tried |
| helper app | Appium's WebDriverAgent, presses the buttons and reads the screen. `wrap` turns their zip into `wda\helper.ipa` | installed, trusted and answering (2026-12-25) |
| lab app | a published iPhone Debug with the two server addresses swapped for this PC's (equally long, so no rebuild): `lab-app` makes `ios\lab.ipa`, id `com.nuvio.app.z.lab` | installed from debug 129, opens to its sign-in screen (2026-12-25) |
| `lib/iphone.mjs` | the same words as `Client` | opens the app, types and taps on the sign-in page; the player part is empty. `set ana.on=iphone`, then `open 0 ana@lab.test` |
| Wi-Fi doors 84, 8401, 8402 | how the phone reaches the lab. Only what the app needs, only from the home network | answer |

This PC's address is inside `lab.ipa` (`http://3232261170:84` is 192.168.100.50 as a number). If the router gives the PC another one, make the ipa again.

## Order

1. `iphone-signin.ps1`: the maintainer types the Apple ID. Done 2026-12-25, signed in and remembered. **Do not try a refused password again**, that locks the account. Apple may answer 503 right after several sign-ins: wait some minutes, then try once.
2. `lab_iphone.exe install wda\helper.ipa`. With a free Apple ID the owner may have to trust it on the phone: Settings, General, VPN & Device Management.
3. `lab_iphone.exe run <helper id> ddi` must print `READY <address>`. It mounts Apple's developer image first (works). `FAILED UnexpectedResponse("unexpected response")` after that means the phone refused to open the helper: run `lab_iphone.exe syslog 15` meanwhile and look for the helper's id. "Needs Explicit User Trust" is step 2. Code 103 with "No matching profile found" means the test bundle was signed as an app; the tool now signs it a second time (`sign_tests_as_code`).
4. Free a place: **uninstall the normal Nuvio Z** (`com.nuvio.app.z.*`). Decided by the maintainer 2026-12-25: the phone keeps Debug (real servers, before a release) and the lab app (private servers). Then `install ios\lab.ipa`. **Done 2026-12-25.** A free account holds three apps, so all places are taken: Debug, helper, lab app. After a failed install, `install %TEMP%\lab.ipa_extracted\Payload\Nuvio-Z.app` repeats it without asking Apple. The first start asks for the local network: Allow, or the lab cannot be reached. **If the app says "Couldn't reach the Nuvio server" and no call arrives** (`/seen`), look for `Local network prohibited` in `syslog`. On 2026-12-25 iOS kept refusing although its switch was on; switching it off and on and installing again did not help. Next to try: restart the phone (known iOS fault, developer.apple.com/forums/thread/766133), then `run` again.
5. **Next.** `Client` words on the phone: sign in, tabs, player. See how `lib/phone.mjs` was done. Blank accounts: the app's data stays between runs, so sign out or reinstall.
6. `iphone` as a value of the `ben.on` knob, a condition in `lib/conditions.mjs`, and the verdict text.

Never use `install` for an account whose signing key is not on this PC (`check` says so): a new key can cancel the one the apps on the phone were signed with.

Test phone: iPhone 14 Pro, iOS 26.5, trusts this PC, Developer Mode on.
