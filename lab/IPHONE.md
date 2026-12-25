# iPhone in the lab: the route, not built yet

Goal: `lib/iphone.mjs` with the same words as `Client` and `Phone`, so one run uses Windows, Android and iPhone together.

Checked 2026-12-25 by reading the code, not by running it:

- The library our installer already uses (`idevice` 0.1.68, `nuviozinstaller/Cargo.toml`) has `xctest` (starts a test runner on the phone), `wda` and `wda_bridge` (tap, type, swipe, screenshot, the screen as text, through a localhost address), `os_trace_relay` (logs) and `crashreportcopymobile`. They are features we do not switch on today. No Mac is needed to drive the phone.
- `nuviozinstaller/core` already signs and installs apps on this phone from this PC.

Seen on the maintainer's test iPhone the same day (cable, read only): iPhone 14 Pro, iOS 26.5, trusts this PC, **Developer Mode on**. Two of its three app places are taken (Nuvio Z stable and debug, both 0.5.4), so there is room for the helper **or** a lab build, not both. Either one of the two goes, or a paid Apple account signs. Appium's ready-made `WebDriverAgentRunner-Runner.zip` exists for real devices (v16.15.3). Nothing has been put on the phone.

Steps:

1. **WebDriverAgent**, Appium's helper app that presses the buttons. Take the prebuilt runner from its GitHub releases, or build it in one of our Mac workflows. Sign and install it with our own signer.
2. A small Rust program in `nuviozinstaller` (`lab-bridge`) that starts it with `xctest` and opens `wda_bridge`. `lib/iphone.mjs` then speaks plain HTTP to it.
3. **A lab build of the app**: `NUVIO_SUPABASE_URL` and `NUVIO_Z_BACKEND_URL` pointing at the lab and its own bundle id, built by the Mac workflow. An iPhone has no `adb reverse`, so the addresses are this PC's on the Wi-Fi, ports 18800+ (they listen on 127.0.0.1 now), and Windows will ask to let Node through the firewall.
4. The player: read the clock and the buttons from the screen. The test films show the time in the picture, so a screenshot settles any doubt.

What can get in the way: a free Apple ID allows three apps at a time (SideStore, Nuvio Z and these two make four); Developer Mode must be on; the phone must stay unlocked, and be on a data cable in this PC, not only a charger.
