Last updated: 2027-01-02

## The player on a TV (2027-01-02, branch `claude/simpler-setup`, not pushed)

Chosen by the maintainer from `Nuvio Z/mockups-tv-player-d1`: drawing A (one line of words under a real timeline) with B's episode pictures. Only on a TV.

- **Controls** (`TvPlayer.kt`, `TvPlayerPanels.kt`, `TvPlayerState.kt`, `PlayerRemoteKeys.kt`): they come up on the timeline. Left and Right move the line 10 s, faster when held, and the film jumps once after letting go. Down goes to the words; Subtitles, Audio, Chapters and More open as lists at the right. Nothing of this uses focus: `TvPlayerState` says what a key acts on.
- **Prompts** (skip, next episode, still watching) take OK while the controls are hidden.
- **Matching the film's frame rate** (`TvFrameRate.kt`, `TvFrameRateSwitch.kt`), off by default, in Settings > This TV. An mkv does not say its rate, so it is measured from the times in the file, and the film starts once the TV has switched.
- **Wrong colours after the TV was switched off during an HDR film** (`TvWakeHold.kt`): the box came back to the film for a third of a second before Home opened over it, and went on sending HDR under normal menus (seen in its log). A film now waits 2.5 s after waking.
- **Tried on the Xiaomi box:** controls, seeking, episodes, subtitle lists and languages, audio. **Tests:** player and TV, 876 pass.
- **Second round on the box (2027-01-02):** More and its lists, Skip Recap, Stream info, Sources, sound settings, subtitle look, picking an episode, Next Episode and its card all work.
  Fixed on the way: the controls stood under the older pages; "Size, colour and timing" opened the whole subtitle page and "Sound settings" the track list; Sources started on the refresh button;
  the card named the episode after the one that was loading; a new episode started with "Next Episode" selected.
- **A source that changes while it opens** (`PlaybackReopenSession.onBrokenBeforeStart`, all Android): a link can answer with a stand-in clip (720p mp4, 120 s) and then with the film. ExoPlayer read a broken file and the app
  fell to libmpv, which on this box means no HDR, a dark picture and sound that drops out. The source is now opened once more first. Unit tests only: **the clip did not come again on the box.**
- **Open, not the player's:** the box's Wi-Fi reconnects about once a minute (`IpReachabilityMonitor ... LOST_PROVISIONING`, the router does not answer ARP). `NetworkQualityPlatform.android.kt` names a network by its handle,
  so each reconnect forgets the measured speed, and the same episode was opened in 4K HDR once and in 1080p once. Estimates saved for the next start cannot match either.
- **Frame rate matching on the box (2027-01-02), nobody looking at the TV:** S1 E8 in 4K HDR was measured as 23.976; the box went from 59.94 to 23.976 before the film started, kept it through a pause and a seek,
  and went back to 59.94 and SDR on leaving. SurfaceFlinger showed every picture for exactly one refresh (four samples of about 5 s, one more after the seek). One episode only. Still to see on the TV: how long it is black, and how movement looks.
- **Third round (2027-01-02, box, TV busy).** Work: still watching (asked after two auto-played episodes, stopped by itself; its Play and Exit not pressed), auto-play next, the error screen with the video servers refused
  (Try again, Choose another source), Watch Together on the real servers with the box as host and as guest against a Windows copy.
  Fixed on the way: an add-on's stand-in clip played as the next episode (never came again on the box; the lab's `notice-clip` passes on a phone); the error screen started on the TorBox link;
  a profile without a handle was told "try again in a moment" for ever; "End for everyone" stood below the panel's edge (not looked at since); a guest was offered Next Episode (not looked at since);
  a source that failed before it opened wiped the episode's length, so Home said "Next Up" (`keepingKnownDuration`, unit test only).
- **Phone player after the shared changes:** 16 lab tests of the player pass on the **emulator** at 12655ee50, good connection only (`chapters` needs its setting off to begin with: it presses a switch). No real phone: the S20+ was off. The lab learned the new setup and Settings for `enter`, `mode` and `chapters` only;
  its `setup-wizard`, `page(...)` and account tests still expect the old pages.
- **On Dad's app since 2027-01-02 13:12:** `claude/tv-build` 4eb3fa079, GitHub run 53280297533, still 1.1.0-z2 build 135, not published. It opens and kept its profile; nothing was played in it.
- **With the maintainer at the TV (2027-01-02, 14:00 to 14:32, test app).** Frame rate matching: about a second of black, fine. Found there and fixed:
  - **The app stood on "Who's watching?" and took no key** (real app, one profile). At start the same profile was opened twice, the second request equalled the finished first one, and its effect never ran
    (`PendingProfileSwitch.kt`). All platforms share this code; **desktop does not have the fix yet.** Seen once, in the log; not made to happen again, unit tests only.
  - **Switching the TV off did not pause**: the film ran on for 18 s, and the Xiaomi's decoder never gave a picture again, so the app changed the source and ended in libmpv. Standby now pauses and gives the decoder back
    (`TvWakeHold.kt`); afterwards the film stands paused where it was, same source. Tried three times by the maintainer.
  - **An error from a player that is closing** was taken for the next source's (`isFromClosing`, all Android). Unit test only.
  - **After waking the TV stayed at 60 Hz**: the box numbers its screen modes anew. It is matched again (seen in the log).
  - **Choppy at 23.976 Hz**: 22 of 126 steps between pictures were double, because ExoPlayer gave two pictures one turn. `PicturePacer.kt` keeps them apart. Afterwards 360 of 360 steps were even in the same scene and the maintainer
    found it great, **but the log says the pacer had nothing to move in that run**, so on the box it is not yet seen at work (it logs "kept N of 240 pictures in step", tag `TvFrameRate`). Unit tests cover the bad case.
  - Killing the app during an HDR film (an install does) leaves the box sending HDR under the menus until the next film ends or the TV is switched off and on. Leave the film first.
  - The box opens its home app on waking, and that opens the real app: when testing in the test app, bring it back by hand.
- **Not checked yet:** the "No internet" notice on a TV. The new texts are English only.
- **Not changed, for the maintainer to decide:** on the TV's Home a live friend's card opens the show and not "Ask to join"; the host's panel says who becomes host above "End party", which ends it for everyone.

## Branch `claude/tv-build`: a release build for a TV, not published (2027-01-01)

`claude/simpler-setup` plus `release/1.1.0-z1` (without part-by-part subtitle sync, as decided), as **1.1.0-z2, build 135, serial 136**.
The higher serial is on purpose: 1.1.0-z1 has no TV code, and a TV that took that update could no longer be used with its remote.
**The next published release has to contain the TV code and carry build 136, serial 137 or higher.** The iPhone jobs are off on this branch only; do not merge that.

## The title page on a TV, drawn again (2027-01-02, branch `claude/simpler-setup`)

The maintainer found the first one cheap. Direction A of `Nuvio Z/mockups-tv-title-page-d2` was chosen: the picture fills the screen, and a menu of words
leads to Episodes (seasons at the left, a list with stories at the right), More like this and Trailers. Cast, comments, studios, downloads and facts are
"Cast and details", the first line of More, as asked. Nothing on the first screen scrolls. The page's dark is taken from its picture (`TvTitleLook.kt`, `tvTint`).
What the next section says about the title page's look is history; its notes on Back, sources and what is left out still hold.

## Film, series and Search pages for a TV (2027-01-01, branch `claude/simpler-setup`, not pushed)

Asked for by the maintainer after scored design rounds. Mock-ups and every score: `Nuvio Z/mockups-tv-title-page-d1` (12.5 of 15) and `mockups-tv-search-d1` (11.5 three rounds in a row; stopped there).

- **Title page** (`TvTitlePage.kt`, `TvTitleContent.kt`) and **Search** (`TvSearchPage.kt`, `TvSearchRows.kt`), only on a TV. Cast stands low, as asked. A user's own order of sections is kept, with episodes first.
- **Back never reached pages that keep their own selection**: Compose drops a release whose press it has not seen. Fixed in `RemoteNavigation.android.kt` and `TvFocus.kt`, so Back on Home climbs to the start again too.
- **Never pass a local function as `::name` into something remembered**: two such references are equal, so the old one with its old values stays. Typing "inc" left "c".
- **Waiting looks like waiting**: Home was black and Search empty while `catalog.nuvio.tv` did not answer (it was down that evening). Both show placeholders, and after 5 s a line that says so.
- **Left out on a TV:** the filter for kinds of trailers, the seasons-as-posters view, the trailer that plays behind the title, the page's background styles, the download menu of a season (hold OK on its tab instead), a search row per add-on list.
- **Tried on the Xiaomi box with remote keys:** both pages, panels, episode options, seasons, Back from everywhere, playing and coming back, the TV's own keyboard, nothing found. **Tests:** TV, search and details.
- **Not checked:** similar titles, collections, studios and comments (no TMDB or Trakt key in local builds), ratings and rewatch marks, downloads started from here, speaking into the remote, phones after the two seams, the full suites.

## The first start on a TV (2027-01-01, branch `claude/simpler-setup`)

Asked for by the maintainer: a new person has to manage alone. Walked from a wiped install in the TV emulator, remote keys only.

- **First screen** (`TvAuthScreen.kt`): a QR code and a short code to sign in or make an account on a phone (nuvio.tv/link offers both). Typing and going on without an account are still there.
- **First profile** (`FirstProfileScreen.kt`, phones and desktop too): a new account gets a name field and the pictures instead of an empty "Who's watching?". Only when the account itself says it has no profiles.
- **Shared TorBox on a TV** (`SetupSourcesMode.SharedCode`): a code that whoever shares it approves, instead of typing their key.
- **Home without a source** has a "Set up a source" button, on phones too. An add-on or row moved by remote stays in view.
- **Without an account** a new profile now starts with Nuvio's film lists and OpenSubtitles (`AddonRepository.startGuestProfile`), as the server does for accounts. Before, Home and Search were empty even with a working source.
- **A film page without any source** says "Set up a source" and opens Settings there, instead of a grey "Playback unavailable"; an episode does the same (`NothingSetUp.kt`).
- **A remote starts on Play**, also above a long description. Back on a phone's screen no longer opens the keyboard in Settings.
- **Updates by remote:** Up from the top of Home or of the menu reaches the update bar; tried up to Android's own "Install unknown apps" page, not through a real install.
- **Updates were not found any more, on every device:** the app read only the 20 newest GitHub releases, and since 0.6.2-z5 there are 22 debug builds. It now goes back page by page (`AppUpdater.kt`).
  **Installed versions keep the fault**: they see a release only until 20 debug builds follow it. The desktop repository has the same code and is not fixed yet.
- **The TV keyboard's tick** leads on from the field (Search, TorBox key, source address): `RemoteInput.finishTyping`, in `NuvioInputField`. The key field is a password field for the keyboard.
- **Recent Searches** moved from "About and updates" to "This TV / phone / computer".
- **Tests:** the full suite passes.
- **Phone emulator:** first start, setup, Settings and Back looked at, fine.
- **Not checked:** approving a sign-in or a shared TorBox code with a real account, the first profile page on desktop and iPhone.

## New Settings, Advanced Setup removed (2027-01-01, branch `claude/simpler-setup`, not pushed)

Details, tools and what is left: `Nuvio Z/HANDOFF-new-settings.md` (the folder above this repository).

- **Wide screens and TV (layout A, chosen by the maintainer):** the menu on the left, the page's real settings beside it, changing as you move down the menu (`ZSettingsWide.kt`).
  The setup wizard's pictures are gone except for subtitles and posters, on phones too.
- **With a remote, the menu or the page has the selection and says so** (`ZPaneState`), instead of `RemoteNavigation.android.kt` guessing from positions. `Modifier.zPageStart()` marks a start that is not the first control.
- **Walked on the Xiaomi box with remote keys:** every menu page, Advanced settings and a page in it, search, Sources and its steps, Back and Left, the side menu, What's New, moving Home rows, film page parts and add-ons.
- **Tests:** settings, setup, What's New and TV, 219 passed, before the last change (add-ons page starts on the first add-on).
- **Open, small:** an add-on moved up leaves the selection just above the visible list.
- **Not checked:** any phone, desktop, iOS, MDBList reordering, Trakt and Simkl rows (no keys in local builds), the full suites.

## First setup is seven pages (2027-01-01, branch `claude/simpler-setup`, not pushed)

Approved by the maintainer after a mock-up (`Nuvio Z/PLAN-simpler-setup.md`, `PLAN-simpler-setup-mockup.html`): **Sources, Playback mode, Downloads, Language, Social, Colour, Done.** No Welcome page; the X on page 1 skips.

- **Sources asks who pays for TorBox** (my account / someone shares theirs / I have none / another source) and builds our own AIOStreams add-on. **Not debrid integration, and one shared key for two or three people must stay easy:** both decided by the maintainer.
  An add-on that only has catalogs is no longer called ready. The page says TorBox's free plan does not work with apps.
- **New profiles start on** Instant, Assisted, original voices, and subtitles only for foreign lines. Changing the language later also changes it in our add-on's settings (`changeLanguages`).
- **Left the first setup, still in Settings and Advanced Setup:** card shape and size, menu style, the player, notifications, strict HDR, download fallback, the mobile-data limit, codec notes. On a TV, subtitle size is no longer asked in first setup.
- **The button to Advanced Setup is gone from Done. Advanced Setup itself stays** until the new Settings has a place for everything in it.
- **The highlight no longer wanders on a TV** (`RemoteNavigation.android.kt`): it is not drawn until a new page lies still, Back returns to the row that was opened, also under a full-screen page, Left lands on the open section, and a film's page no longer slides when it opens.
- **Checked:** setup tests; phone emulator as guest and new profile (before the last layout fixes); the Xiaomi box with remote keys: all pages, Settings, Advanced Setup, What's New, a film's page.
- **Not checked:** approving a real TorBox code, a real key, `changeLanguages` against the live server, saving a handle while signed in, a phone since the last fixes, desktop, the full suites.
- **Next, in this order:** the new Settings (names and grouping are in the plan; **Social privacy must not be simplified**), then removing Advanced Setup, a Home card instead of the new-device pop-up, and asking for notifications at the first follow.
- The box has two test profiles of ours, `setuptest` and `setuptest2`.

## Setup on the TV (2027-01-01, branch `claude/tv-remote`, not pushed)

All setup pages now work and fit on a TV. Tried in the TV emulator (1080p) with remote keys only; the real box did not answer adb that day.

- **Device Setup for TV:** "First time on this TV" once per profile, Settings says "Set up this TV". A TV is asked for subtitle size (`SetupStep.DeviceSubtitles`), and for quality and HDR when the profile lets the app pick.
  Navigation style, touch, phone alerts and card look are left out there. Subtitle size was left out of Device Setup on purpose before; a TV is the exception, and **the maintainer has not confirmed it**.
- **A TV's subtitle size stays on the TV** (`DeviceOwnedSettings.kt`): it never uploads its own, it sends back the one it received, so phones are unaffected.
- **ExoPlayer subtitles are 1.7 times bigger on a TV** (`exoSubtitleSizeSp`): `TvScale` had made "Medium" 2.7 % of the height, a phone shows 4.6 %.
- **Sources on a TV:** TorBox by QR code or a six-digit code at tor.box/link, no key to type (`TorBoxLink.kt`, `core/ui/QrCode.kt`). Typing the key is still there.
  Both QR codes read off the screen gave the right link. **Not tried: approving one with a real account.**
- **Where the remote starts:** `nuvioRemoteStart()` marks it. Setup pages and What's New start on Next, the pop-up on "Set up". "Shake to report" is hidden on a TV.
- **Walked:** guest and new profile, Initial Setup twice (Classic, 11 pages; Instant with automatic downloads and Social, 14), Device Setup, the Advanced Setup hub and its 21-screen tour. 179 focused host tests pass.
- **Real box (Xiaomi, 2027-01-01 13:06):** the benchmark build is installed; the "First time on this TV" pop-up and Device Setup pass with the remote keys. Initial and Advanced Setup were only run on the emulator.
- **Not checked:** phones and desktop since the change (shared code, guarded by `isTelevision`), the full suites.
- **Normal setup:** built since, see the section above.

## The TV version is this app, with its own Home and menu (2027-01-01, branch `claude/tv-remote`, not pushed)

The maintainer tried the app on the real Xiaomi TV Box S 3rd Gen: smooth, but the layout, the highlight and the order of selection felt wrong on a TV. They left the choice between this app and
a NuvioTV fork to the agent, and may still overrule it. **Chosen: this app.** It played the 4K film in one press where NuvioTV played an add-on's error clip, and a fork would need the modes, Social and the settings built again.

- **New on a TV only** (`features/tv/`): a Home with the selected title on top and one shelf of cards under it, and a menu on the left. Each keeps its own selection. `TvScale.kt` makes everything about a fifth smaller on a TV.
- **Every other page** (`RemoteNavigation.android.kt`): something is always selected, the highlight has the element's shape and glides, Up and Down go row by row and land on the open tab or season,
  Back returns to what was opened. `nuvioRemoteModal()` is now on the Social pages drawn over the tab; the arrows used to stay behind them.
- **Blu-ray VC-1 on Amlogic boxes** ran in software at 7 pictures a second, now 24 in hardware. See V16 in `VANILLA-BUGS.md`.
- **Scrolling Home on the box, same arrows, both apps compiled from their profile:** late frames 6-9 % here, 5-7 % in NuvioTV 1.2.0; memory about 240 against 225-245 MB; cold start 0.45 s against 1.2-1.9 s (NuvioTV's start was measured before it was compiled).
  **Straight after an install nothing is compiled and about 19 % is late,** until Android does it overnight, or `adb shell cmd package compile -m speed-profile -f <package>`. `baseline-prof.txt` now names the TV code; before that it was 9-12 %.
- **Checked on the box at 1080p with remote keys:** profiles, Home, a film's and a series' page, View All, Search, Library, Social and a friend's page, Settings and a page in it, the long-press menu, the exit question,
  the player with its subtitle panel, a 1080p VC-1 episode and a 37 GB 2160p film. 1,385 host tests of the touched areas pass, 8 skipped.
- **Not checked:** HDR and Dolby Vision (the capture card does not offer HDR, it needs a TV), surround sound, PIN dialogs, the audio panel, sign-in and setup since the change, "See all" for friends, phones and tablets
  (the highlight and the VC-1 code are shared with them), the full suites.
- **Open, small:** the highlight on the player's time bar covers the year above it. Cast shows initials in local builds only (no TMDB key).

## The Android app with a TV remote (2026-12-31, branch `claude/tv-remote`, not pushed)

The maintainer wants this app on a TV instead of the Tizen port. Everything below is from the emulator; the section above is from the real box.

- **How it works:** `core/ui/RemoteNavigation.android.kt` draws a ring on the selected element of any screen, dialog or menu, and picks the nearest element when Compose finds none. Pages need no work.
  Something drawn over a page in the same window needs `nuvioRemoteModal()`, or the arrows reach what is behind it. Player keys: `PlayerRemoteKeys.kt`. The TV home entry and banner are in the full flavour's manifest.
- **Tried in the TV emulator (Android 16, 1080p, 2 GB), remote keys only:** sign-in with a code, guest, adding a profile, all 16 setup steps, Home, Search, Social, Settings and its pages, installing an add-on,
  a film's page, the source list, and the player with its subtitle and source panels.
- **Not tried:** a real box, 4K and HDR, a series' episode list, Library, PIN dialogs, the audio panel, the ring on a phone with a keyboard. No unit tests; the full suites were not run.
- **Home, optimised build against NuvioTV 1.2.0 (same emulator and arrows, both warm):** late frames 22-28 % against 7-15 %, half of the frames under 30-36 ms against 25-27 ms, memory about the same (230-250 MB).
  Starts in 0.7-1.0 s against 1.1-1.6 s. Not the same Home: ours was a guest with Cinemeta, NuvioTV was signed in. The emulator says nothing about the box's own speed.
- **Open, small:** Setup talks about "this phone" and touch.
- **Open, probably on phones too:** Back pressed in the moment the player opens is lost (seen twice; the debug build stood still for 1.6 s there). Likely `dispatchNavigationBack`, which does nothing
  until the player has registered its handler. Not proven, not changed.
- **Seen once or twice, unexplained:** Continue Watching opened the source list although the profile is on Instant; the last time it was right after leaving a loading film with Back.

## The release without part-by-part subtitle sync (2026-12-30)

- **Decided by the maintainer:** part-by-part sync (`AutoSyncStepAligner`) stays out of 1.1.0-z1 / 0.1.45-beta-z1 and lives on this branch only. Before it can ship, the app has to check a video's own subtitles against the voices.
- **What's New:** subtitle sync is no longer a page of the tour or in the summary, only a line under the features. The syncing itself is unchanged and on by default.
- **Branches:** `claude/1.1.0-final` and desktop `claude/0.1.45-final` are the release line (Debug 143 / 158); `release/1.1.0-z1` and `release/0.1.45-beta-z1` were cut again from them with the version bump last.
  The previous cuts are kept in the local `refs/backup/release-*-2026-12-30`. Next: CI green, `release-1.1.0.sh check`, then `go` only on the maintainer's word.

## Subtitles made for another cut are synced part by part (2026-12-30)

Reported by the maintainer from Debug 141 on the S25+: The Mentalist S3E5, an add-on subtitle for the HDTV version on a WEB-DL, "Couldn't sync subtitles".
That file is off by a different amount after every ad break (+0.2 s to -4.6 s). `AutoSyncTimelineRetimer` wants one shift for the whole film and refused it by a hair (margin 0.015, 0.02 needed);
matching to the sound also looks for one shift and cannot do it either.

- **`AutoSyncStepAligner`** (Z file) runs after the retimer gave up, against the video's own full subtitles: every line may have its own shift, and changing it costs. That file scores 0.37 and
  679 of its 842 lines land within 250 ms of one of the video's; before, it was refused. 230 subtitle files of 14 videos: another film's never scored above 0.073, the limit is 0.2.
  A subtitle that splits its lines very differently scores low and goes on to the sound as before. **Without subtitles in the video this case still fails.**
- **CORRECTION, same day: on that very episode the video's own English subtitles are wrong**, so "synced" there means just as wrong. Measured with speech recognition on the sound at eleven places: the built-in lines come
  1 s before the voice at the start, 3 s from about 3:45, 5 s at 15:00, 7 s at 25:00, 9 s at the end. The picked HDTV file is 1 s early at the start and 4 to 5 s after that, so `AutoSyncStepAligner` makes its second half worse.
  Nothing in the app checks the video's own subtitles against the sound; upstream's `AutoSyncTimelineRetimer` trusts them too. **Do not put `AutoSyncStepAligner` in the release before that is decided with the maintainer.**
- **Add-on subtitles:** with Full, one marked "forced" (id, label, file name) is no longer taken, and SDH only when there is no other; with SDH the reverse (`AddonSubtitlePick.kt`). The file's own tracks already did this.
- **Bug reports from Android** now hold what the sync did (`SyncLog` went to logcat only; Windows and iPhone were right already).
- **Tried:** unit tests, and the real subtitle files of that episode. **Not tried yet:** the app itself on a device.
- **Branches:** `claude/1.1.0-final` (Debug 142) and desktop `claude/0.1.45-final` (Debug 157) are the release without the Search fix (`bc4e8b297` / `fd52972d0`), plus this. `release/1.1.0-z1` and `release/0.1.45-beta-z1`
  do not have it yet: once the maintainer is happy with 142, re-cut both with the version bump last, wait for CI, run `release-1.1.0.sh check`. `go` only on their word.

## Bad connections with the release code, before this fix (2026-12-30)

- **S20+, `308a26954`:** seven tests on a slow, a shaky and a lossy line, 21 in all, every one passed in the end. The lab says "NOT GOOD" for `come-back-later` on the lossy line, 1 of 3. Neither failure was the app:
  the phone's own 14:30 alarm lay over the player, and then the lab tapped a film in Discover instead of the search field. `trakt-down` passed on a good line.
- **Windows, `7999f4bb5`:** 109 runs, also "NOT GOOD", no new app bug found: the failures were a test that expected the wrong thing, the lab's own typing, or happen in the old version too.

## The lab run before 1.1.0-z1, and a slow check for internet (2026-12-30)

On a good line: Windows 77 of 77 (release code). Android: 70 of 71, of which 63 on the S20+ and 7 on an emulator only
(`addon-down`, `no-false-offline`, `start-server-down`, `start-server-silent`, `tracker-cards`, `trakt-watching`, `trakt-other-device`; the last two with the fix below in it).
**Open:** `trakt-down` on Android (the slow emulator pressed Back once too often; repeat it on the S20+), and the bad lines.

- **Fixed on the work branches of both apps, not in `release/1.1.0-z1` or `release/0.1.45-beta-z1` as of this note:** behind a router without internet, Search on Android stood
  on placeholders for over 45 s. The time limit of `probeReachable` does not stop the HTTP call on Android and desktop, so each address could take a minute.
  `probePublicInternet` now uses `reachesInternetNow`, which does end in time: "Connection issue" after 16 s, 3 of 3. `no-false-offline` still passes.
- **Lab:** `on:` in a test is honoured now (it was ignored). `LAB_CUT=silent` makes the emulator's traffic vanish instead of switching its Wi-Fi off. A run that loses its phone waits for it
  instead of going on on an emulator. The check before a run stops when the phone's Wi-Fi is marked as metered: 36 runs failed on that. `no-false-offline` leaves the Wi-Fi alone
  over wireless adb, because nobody can switch it on again from here.
- `node lab.mjs build phone` builds the last **commit**, not what is on disk.

## Subtitle sync in this release (2026-12-30)

- **Part-by-part sync is out of this release** (maintainer's decision). It was in Debug 142 / 157 only. It lines a subtitle up with the video's own ones, and on the reported episode (The Mentalist S3E5)
  those are themselves 1 s early at the start and 9 s near the end, so it said "synced" on wrong timing. `AutoSyncStepAligner` stays on nuvio-z `claude/upstream-sync-2026-12` for after the release;
  first the app has to check a video's own subtitles against the voices.
- **Kept:** with Full, an add-on subtitle marked "forced" (id, label, file name) is not taken, and SDH only when there is no other; with SDH the reverse (`AddonSubtitlePick.kt`). Bug reports from Android hold what the sync did (`SyncLog`).
- **What's New:** "Automatic subtitle sync" is no longer a page of the tour nor in the summary, only a line under the features. The syncing itself is unchanged and still on by default.

## The player says what subtitle sync is doing (2026-12-29)

Debug 141 / 156. Works in both apps, almost all of it in Z files:
`SubtitleSyncNotice.kt` (the rules, no clock, unit tested) and `PlayerSubtitleSyncNotice.kt` (the runtime).

- **Notice in the player:** after 2 s "Syncing subtitles…", after 5 more only a small turning icon in the corner (for a minute at most), then "Subtitles synced" or "Switched to
  subtitles that fit" for 3 s, or "Couldn't sync subtitles" with "Choose another" for 6 s. Done within 2 s, or already right: nothing is said.
- **"Couldn't" comes sooner:** 45 s after the last sample, instead of after 5 minutes. It keeps looking, and says so if it works after all.
- **"Wait for subtitle sync before playing"** (Off / Up to 15 s / Up to 30 s, Off by default, kept beside the two sync settings): the film stands at its first picture
  behind the loading screen, with "Play now". Never in Watch Together, for P2P or for files on the device. A film without subtitles waits about half a second. The time runs from when the film could start.
- **The "New settings available" pop-up is gone.** A card on top of What's New (the tour's last page, or the plain list) opens the same review, and only while there is something to review.
  "First time on this device" stays. Setup revision is 12 (Subtitle sync is a page of its own); a `ChangelogAction` now names the revision it reviews.
- **Found on the way, both fixed:** subtitles carried over to the next episode were never synced at all (both apps). On Windows, play or pause asked for while the player was still opening was lost.
- **Tried:** lab `subtitles-before-start` in the real Windows app. **Not tried:** a phone (compiled, unit tests, drawn by `SubtitleSyncRenderHarness`).

## Subtitles are matched to the sound by default (2026-12-29)

"Sync subtitles to audio" (upstream, off by default) is now on. It only starts when matching to the video's own subtitles fails or it has none.
Measured with `RealAudioSyncHarness` (desktop tests, opt-in) on 14 real files of 12 titles and 230 subtitle files, against each video's own subtitles:

| | As upstream had it | Now |
| --- | --- | --- |
| Out of step, right afterwards | 41 of 94 | 66 |
| Out of step, better afterwards | 18 | 28 |
| Out of step, left so | 35 | 0 |
| Right already, made worse | 0 of 58 | 0 |
| Subtitles of another film, moved | 0 of 42 | 0 |

The typical error of those 94 went from 2.9 s to 0.2 s, the worst afterwards is 0.6 s, and a match takes about 10 s.

- **What was wrong:** Windows, iPhone and mpv only hear samples, never what plays. Three samples of 30 s, cut to 8 s on big files, is less than the
  careful check needs (150 s), and under 60 s nothing can match at all. Now up to six whole samples; it stops at the first sure match, usually after three.
- **Never make samples shorter to save data.** With 20 s ones 7 of 58 good files got worse.
- **Data:** at most 300 MB for a title, usually under 100. A file too big for three samples is left alone (Windows, iPhone). On mobile data it reads nothing ahead unless the user
  turned the setting on themselves (`AudioSyncSettings.chosenByUser`), and then at most 150 MB.
- **The film comes first:** it starts at 15 s of buffer, stops below 5 s, and waits for twice as much after each time it had to stop.
- **Tried for real** (Debug 140 / 155, The Mentalist S1E3 from TorBox, a version without subtitles inside): Windows found the subtitle made for that very
  version in 28 s with 13 MB; one that drifts by up to 94 s was then right within 0.2 s, a second after picking it. The S20+ took 26 s and 24 MB and was right
  within 0.3 s. The film never paused. In the lab on a 25 Mbit/s line it took under 2 minutes; at 12 Mbit/s for an 8 Mbit/s film it gives up and leaves the line to the film.
- **Not tried:** iPhone (it compiles), and mobile data on a real phone (unit test only). Do not mark the Wi-Fi as metered over wireless adb: the phone
  drops the connection and turns wireless debugging off.
- **Lab:** `subtitles-by-ear` and `subtitles-of-another-film`. The lab's slow lines gave every connection the full speed; everything a person has open
  now shares it, so results about two downloads at once on a slow line from before 2026-12-29 prove nothing.

## Social says why it cannot connect (2026-12-29)

A tester's network probably blocked `api.zokaper.cc` and all anybody saw was "Could not connect to Social". `ConnectionFailure.kt` now tells an address that
cannot be found, no answer in time, a failed secure connection, a refused one and a server error apart; the screen names the reason and the address, the log
gets the reason and the error's class names, never its message (that can carry a key). **No second address on purpose** (maintainer, 2026-12-29): the point of
`api.zokaper.cc` is that it is ours.

## Debug builds use a private Mac first (2026-12-29)

GitHub is short of Apple Silicon Macs: in December 105 of 171 jobs were cancelled after 15 minutes without one. `debug-release.yml` now builds the iPhone app
on a friend's M5 MacBook Pro first, and on GitHub's Mac only when that one does not pick up the build in 4 minutes or the build fails there.

- The Mac belongs to the private repository `Zokaper/nuvioz-mac-builds`. It must stay private, and the Mac must never be attached to a public
  repository: a stranger's pull request could run code on it. `scripts/build-on-private-mac.sh` (same file in both repositories) copies the app keys
  there without the Android signing entries, starts the build and fetches the result. Secret: `MAC_BUILDS_TOKEN`, expires 2027-12-28.
- Those builds keep their work and recompile only what changed. If a Debug build behaves oddly, run the private workflow once with `fresh=true`.
- Measured there: iPhone Debug 3 min (GitHub 25), desktop Debug 4 min (17), iPhone Release from scratch 16 min (148 on GitHub's Intel Mac).
  `android-release.yml` starts there as well since 2026-12-29, from scratch, with GitHub's Mac as the fallback. That path has not run yet.
- **Android and Windows** keep their work too, in GitHub's cache (`debug-*-work-*`, `debug-*-downloads-*`), and the Android tests run beside the APK instead of
  before it. `fresh` on the workflow ignores it. A cache belongs to its branch: the first Debug build on a new branch is a slow one, unless `main` has a cache.

## Report a problem (2026-12-29, merged, first in Debug 138)

Asked for by the maintainer; plan and rules in `Nuvio Z/PLAN-report-a-problem.md`. Code: `features/report/` in every source set. How it hangs together:
- `ProblemReports` is the whole feature: form state, building a report, storing it, sending it. `ReportSurface` draws every page. Each platform only puts
  it on top: Android a full-screen dialog, iPhone its own see-through view controller, computer its own window (the video is a native picture).
- `RecentLog` hears every Kermit line and writes it cleaned (`ReportCleaner`), 2 x 250 KB plus the end of the session before. **A new kind of secret
  in the log needs a line in `ReportCleanerTest` first**, and in `clean.ts` of the receiver if apps already out can write it.
- `privateValues()` is the second pass: names and keys on this device that have no shape a pattern could know.
- Android: crashes in Kotlin are noted by our handler, native ones and "not answering" are asked of the system (`ApplicationExitInfo`, Android 11+).
  iPhone: only Kotlin crashes. A crash in Swift or C is not noticed there.

Seen working 2026-12-29, all against the lab's private servers: Windows (`report-send`, `report-later`, `report-player` over a playing video) and an
Android emulator (`report-send`, `report-later`, shake, keyboard, sideways, crash and ordinary close). The iPhone app compiles; **nothing has been tried on an
iPhone yet**, nor on a real Android phone, nor on a Mac (no picture there, on purpose). The lab was only run on a good line. `:composeApp:testAndroidHostTest`
and `desktopTest` were run for this feature only, not in full.
**Live since 2026-12-29:** the receiver, its table and the private repository `Zokaper/nuvio-z-reports`. A report from the S20+ (Debug 139) arrived with nothing
private in its log, and reports become issues there. The GitHub token (`REPORTS_GITHUB_TOKEN`) expires around 2027-01-28; without it reports are stored and
filed later. Not tried on a real phone: shaking it.

## What's New as a tour (2026-12-29, merged, first in Debug 138)

An update with two or more entries that carry `"tour"` in `changelog.json` opens as a tour: one feature per page with a moving picture and a line on how
to use it, a chapter bar that fills like a seek bar and waits when the video does, and a last page with everything else. Smaller updates keep the
ordinary screen. Settings -> What's New keeps the list and has a "Show the tour" button.

- **Data:** `"tour": {"scene": ..., "how": ...}`. Older builds ignore it, an unknown scene drops the page and never the entry, and an entry for another
  platform is not a page here: it stays in the list with its tag. `check-changelog.py` knows the scenes.
- **Scenes are code** (`WhatsNewTourScenes.kt`), each a function of one clock, so the harness can draw any moment. A new kind of page needs a new scene;
  the pictures are `files/whatsnew/tour-*.webp` (about 680 KB together).
- **Seen:** Done counts, and so does closing it on desktop. On a phone, back goes to the page before and does nothing on the first page after an update.
- **Event 9 is in `changelog.json` as a draft** from `RELEASE-unhappy-paths.md`. A `qa` marker on it makes the release check refuse it until the
  maintainer has written the final text and the versions are certain. The `how` lines were written by the agent.
- **S20+ (2026-12-29, the published Debug 139 over 132):** opens by itself after the update; swipe, Next, the back key, back on the first page (nothing),
  Done, a restart (stays away) and "Show the tour" in Settings all work. **On the iPhone it compiles but nobody has looked at it.**

## The right title, or none (2026-12-29, for the next release)

Report: two months before "Avengers: Doomsday" came out, playing it opened "Infinity War", under its own honest name. Two causes:
- **A film's year was never checked.** `ContentIdentityGuard` only applies it to films, and the route only looked it up for episodes. It also read the
  first number of a name, so switching it on alone would have refused "Blade Runner 2049", "1917" and "Wonder Woman 1984".
- **When every source was wrong, the best wrong one played** (`byContentIdentity`, `withoutOtherTitles` gave the whole list back).

Now, in Instant, Streamlined, the next episode and a source replaced mid-film:
- `ReleaseTitleIdentity.otherFilms`: another film of the series is known **by its title alone**, no date needed (shares a word, lacks one, has one of its
  own). Only the film's exact year in the name clears a translated title: "Infinity War" and "Endgame" are one year apart, which the first
  version let through and the lab test `other-film` caught. A title with only something added plays only when nothing better was found.
- Nothing left: "No matching source", with Show sources. Episodes are only refused on search accidents: episode names may be in another language.
- `UpcomingRelease`: more than 7 days before a film's date (2 for an episode) it says "This isn't out yet". Anything out already is never held up, nor
  is something half watched, and **five properly named sources outweigh the date** (`looksReleased`), because dates can be wrong for a country.
- Never for a source picked by hand, Classic, or a Watch Together guest. **Downloads do not have this check yet**: their targets carry no film title or year.
- Known gap: a translated title without a year, when it is the only thing found, is refused too; Show sources is the way out.

**Instant could give up on a good title** (older, found by the lab's `other-film` on Android, 2 of 5 second presses). Its effect read "sources are ready" live
but the list from the frame before, so with sources that were already known it saw ready + empty and opened the bare source list. `sourcesSettled` in
`StreamDestination.kt` is now worked out together with the list, for Instant, Streamlined and Watch Together guests, and each asks `refuseUntrusted` before it picks.

**TorBox on the error screen** (asked for by the maintainer): when a TorBox source would not play, the screen repeats what `status.torbox.app` reports
and links to it (`TorboxStatus`). The app never says by itself that TorBox is down. It waits 4 s at most and keeps the line's place meanwhile.

**iPhone:** chapters, HDR and bit depth: `PlayerMediaPropertyCache.swift` lists their properties now. **Chapters seen on the
lab iPhone** (Debug 136, lab test `chapters`); HDR and bit depth not yet. "Show Chapters" is off unless switched on (upstream's default, Playback settings).

## iPhones cannot sign in or renew with an older signer (2026-12-28)

Since 2026-12-26 Apple refuses every sign-in that does not name its app and give a serial number, in every sideloading
tool. The signer is now pinned to `5c7e7cab` (isideload 1.0.2), which Apple takes again; the story is in nuviozinstaller's
`STATUS.md`. **Every iPhone needs one renewal by hand, with a code from Apple, after this update.** An iPhone on the released app
(signer `c3595229`) can neither renew nor update itself, so it stops opening up to 7 days after its last renewal and needs
Repair from installer 3.1.0-alpha.2, again every 7 days until the app itself is released. Debug builds with signer `c8909c9` can still update with
the profiles they hold (`sign_with_installed`, never run on an iPhone).
Proven 2026-12-28 from the PC: a whole sign-in with a code, signing and installing Debug 132 on the iPhone 14 Pro, and Repair with the
installer 3.1.0-alpha.2, published the same day. Not yet: renewing from inside the app (Debug 133 is the first build with the new signer and is on that iPhone).

## Self-renewal without LocalDevVPN (2026-12-28, for the next release)

The maintainer decided it: the next release ships renewal that works for people who never had LocalDevVPN, through the App Store's WireGuard app and
the small server inside Nuvio Z (nuviozinstaller `core/src/loopback.rs`). First in Debug 134.
- Set-up cover: a new first step, "Connect this iPhone to itself" (`ConnectionSetup`): get WireGuard, "Add to WireGuard" (share sheet), turn `NuvioZ`
  on; it says Connected by itself, and only then asks for the Apple Account. The same page opens from the VPN row in Settings › Keep Nuvio Z working.
- `SigningTunnel` is which VPN this iPhone uses: what the person chose (`nzs.tunnel`), else LocalDevVPN if it is installed and no WireGuard file was
  made, else WireGuard. Every text, the daily-refresh pictures and the update banner name that one. Nothing changes for LocalDevVPN users.
- The installer's steps for it are on nuviozinstaller `claude/wireguard-renewal`, unpublished: publish them with this release, not before.
- **Proven on the iPhone 14 Pro (Debug 134, 2026-12-28/29):** connecting through WireGuard (its own counters: 110 KB in, 126 KB out), renewing by hand
  with Apple's new sign-in, and twice from Shortcuts with Nuvio Z closed, once from NuvioZ off: it turned on, renewed in seconds, turned off again.
  Debug 134 updated itself to 135 from its own banner over WireGuard in about a minute. In 135 the VPN row says Connected with NuvioZ on and Off with
  LocalDevVPN on, and the daily-refresh row names the VPN to change.
  Not tried: a run by the clock on a locked phone, and a first install guided by the new installer.
- Somebody who changes to WireGuard still has LocalDevVPN in their automation; from Debug 135 the daily-refresh row says so (`automationTunnel`).
- `lab` note: the iPhone's Shortcuts and WireGuard can be driven through the helper; two "Refresh Nuvio Z" actions are Nuvio Z Debug and the lab app.
- Debug 134 is on the iPhone 14 Pro and shows the new page. It said "Connected" with WireGuard chosen because LocalDevVPN was on: both answer at the
  same address. From Debug 135 only a connection that leaves from WireGuard's own address counts (`reachableThrough`, signer `37323d78`).
- WireGuard is not in the App Store of China; such people still need Repair every 7 days.
- `SelfSigningRenderHarness` draws the set-up cover without an iPhone.

## Real-use testing (2026-12-28)

`lab/real.mjs` drives the published Debug app on the real servers with the debug account; `lab/REAL.md` is the guide for the testers, one per device.
First round 2026-12-28, on mobile Debug 132 and desktop 150: S20+, Windows and iPhone 14 Pro. Found and fixed:
- **An iPhone whose own calendar is not Gregorian** (the lab iPhone's is Hijri) wrote "today" as `1448-07-19`, so everything that asks "is it out
  yet" was wrong, and the calendar stood under the wrong month names. All iOS dates go through `core/time/GregorianDates.ios.kt` now. Android was fine.
- **A source picked by hand that is only the add-on's notice clip** ("[StremThru] Failed to Download", 30 s) played as the film and stopped. Now the
  error screen comes, and its next source starts from the viewer's place (`isPlayingNoticeClip`, lab test `notice-clip`). The check also never ran for
  episodes without a length of their own (all of Cinemeta's), in the automatic modes either.
- A tap on the seek bar did nothing in the old layout.

Noted, not changed: Windows: the Play button's label is cut off while "..." is open; the audio list opens at the top; subtitle languages are not in
alphabetical order; an empty month has no grid; nothing hints at star ratings. iPhone: Back after "next episode" goes to episode 1's sources;
"Resume from 1:10" looks like a button; no way to rate; the empty Library speaks of a Save button that is not there; a started film stays "Plan to
Watch"; the audio panel covers the controls; in landscape the Sources header leaves room for one source; Social shows a letter instead of the avatar.
Still to try: one person on two devices, Watch Together on the real servers, star ratings, library filters, chapters.

## Release build of the iPhone app (2026-12-28): runs on the iPhone 14 Pro

As the lab app (`ca29626f3`), 29 playback, track, title and starting tests: 26 passed at once. `source-goes-silent` passed on two later runs (the PC
was busy the first time). `notice-clip` needs the fix that came after this build. `subtitles-broken` fails only because a release build writes no log and
the message is gone before a phone hands its screen over: pictures show "Couldn't load these subtitles. Try others." Speed is not compared yet, and
the lab app on that iPhone is still this release build.

`linkReleaseFrameworkIosArm64` ran out of memory in the compiler's `DevirtualizationAnalysis`, on GitHub's 14G Intel Mac: at 12G after 40 minutes
(run 52265725602), at 13G with the compacting collector after 3 h 34 (52312291537), and 20G swapped until the machine stopped answering (52274821883).
**That analysis is switched off for release builds now** (`composeApp/build.gradle.kts`, 12G heap): run 52312297096 built the ipa (97 MB) in 2 h 28.
In Kotlin 2.4.10 the later phases take the safe answer without it; the app gets larger and could be slower. Compare the two on an iPhone before the release.

## The five faults noted earlier (2026-12-28, Debug 131)

Checked against the code of the day and in the lab. The new tests failed on the Windows build before and pass on Windows and the S20+ now; the iPhone is below.

- **A paused film stays paused when its source is replaced** (`paused-stays-paused`). Every new source started by itself, also a silently renewed link.
  `sourceReplacedForVideoId` says that the app, not the viewer, changed the source; `FailoverResume` carries the pause to a player opened anew.
  A source picked by hand still starts, and in a party the party decides.
  **On the iPhone it stood at 0:00 on a slow line** (Debug 131, 3 of 3 on 2026-12-28; never on a good or shaky one). Paused and still opening was reported as
  "not loading", so the resume seek went out before mpv could take it, and it is sent once. `isPlayerLoading` includes `isOpeningFile` now. Android
  and Windows give the place with the file itself. Not in a published build yet. The iPhone keeps the place since `4d2ecbc35` (3 of 3 on the slow line, 2026-12-28).
- **"None of these sources would play" although the next source only needed a fresh link** (`paused-stays-paused` on the iPhone's slow line, 3 of 3 on
  2026-12-28, shared code). The player that was closing cleared the shared source search the next player had just started. `PlayerScreenTurns`: only the
  last player to come on screen clears it. **iPhone, `5924b4b83`: 6 of 6 on the slow line and 6 of 6 on a good one** (before: 5 of 13 failed). `P2pStreamingEngine.shutdown()` stands in the same place and could do the same
  to a torrent the next player opens; never seen, not changed.
- **"Starting playback" for ever after a source died** (iPhone, lossy line, once in 15 runs of `5924b4b83`; never seen before). The next player went away
  after 0.9 s without reporting an error, and the stream route noted a retry that nothing carried out: the effect that opens players watches the
  source, and that had not changed. It is opened again now (`launchedAutoPlayStream` in `StreamDestination.kt`). **Not seen working on a device**, and **why
  that player went away is not known.** A guess: it was pushed while the native stack was still popping the one before it.
- One lossy run ended in "None of these sources would play" with reason: the last source stalled for 35 s.
- **A paused film went on from 0:00** (iPhone, lossy line, 2 of 3 runs of `9e1a79837`, 2026-12-28; shared code). Its new link opened and never delivered; after 35 s
  the startup clock gave up on it (`giveUpOnSource`), and that way said neither the place nor the pause. Both ways to the next source go through
  `handOverToLaunchChain` now. **Seen working on the iPhone** (`ca29626f3`): the next source opened at 19:57, paused. The same build passed on the slow line (2 of 2), and `source-goes-silent` on the lossy one (2 of 2).
- **A paused film under a spinner without end** (iPhone, lossy line, 2 of 4 runs of `991bee8e3`, 2026-12-28; shared code). The new link lost its connection on the way
  to 20:00. mpv then stands at the very end and, paused, never says that it has ended; `PrematureEndOfStreamGuard` held that back for good. After 8 s
  (`STRANDED_MS`) it is a failure now. Read from the log (place 1200372, buffer 2579988 of 2580021), covered by unit tests. **Seen working on the iPhone** (`ca29626f3`): 20 s, then the next source, in place and paused.
- `paused-stays-paused` still **fails on the lossy line** (0 of 3 on `ca29626f3`; slow line 2 of 2, `source-goes-silent` slow 2 of 2). Twice the best source was lost early, so
  the last one had already had its fresh link when the test made the links run out again: known and left, point 29 below. Once the lab lost touch with the phone
  ("fetch failed"); the phone has no crash report and no memory event from then (its Analytics Data, looked at the same day).
- **Sound without a picture counts as a source that does not play** (`no-picture`). `PlayerPictureCheck.kt` asks mpv whether it dropped the picture by itself:
  `vid` is `no` while `options/vid` is not. No timer. ⚠ On Android mpv then opens an empty window, and `video-out-params` gives that window's size.
  ExoPlayer leaves out formats it does not know without a word, so in Auto such a file goes to libmpv first. New names for the iPhone's property cache: `vid`, `options/vid`, `track-list`.
- **The download button** is read out as "Download", and as "Queued" while it waits (`download-button`). That it stays on "Downloading" was not seen again.
- S20+ on the code of 131: all three and `source-goes-silent` passed on good, slow, shaky and lossy lines (15 of 15; downloads are not run on the slow
  one). iPhone 131: `no-picture` and `source-goes-silent` passed on a good and a slow line; the rest is open, the phone's test service got stuck.
  On `3d83ed805` those two and `download-button` passed on all lines tried (2026-12-28). Windows, desktop 149: all four passed, 15 of 15.
- Desktop only: Start with Windows, and the freeze at the start. See desktop `STATUS.md`.
- Known and left: on Android the play button of a headset does nothing right after a paused film got a new source; the one on the screen works. Android gives
  the button to the player that last made a sound.
- Found by reading, not fixed: on the iPhone chapters and the HDR and bit depth details cannot appear, because `PlayerMediaPropertyCache.swift` does not list their properties.

## The list of the big run, worked through (night of 2026-12-26 to 27, unreleased)

All 33 points of `Nuvio Z/DIAGNOSTIC-2026-12-26.md` are fixed in code, one commit each (shared ones also on desktop). That file has, per point, what was
tried and on which device. 7, 16, 17 and 18 were decided by the maintainer in the morning of 2026-12-27 and built the same day.

- Lab: Windows and S20+ passed everything they could try. The iPhone (build `7e4ebb4b9`) passed 1 to 6, 9, 11 (by the log), 12 to 14, 16, 25 to 27, 32, 33.
  Not run there: 8, 15, 19 to 24, 28, 30, 31, and 18 without internet. Two repairs had to be done twice, both found on the iPhone: 5 and 26.
- **Left as it is, 29:** links that expire twice within 90 s end in "None of these sources would play" on the iPhone. One fresh link per source until it has played
  (`credentialRefreshDecision`); without that limit it could ask for ever.
- **The lab keeps its hands off the iPhone** unless its own app is in front, and stops for good when it is not (`iphone.hands-off`, `lab/IPHONE.md`). It had pressed a notification.
- **The lab is quicker since the evening of 2026-12-27.** Tests begin signed in, from what the app had stored after one sign-in per build (`lab/lib/saved.mjs`;
  Windows, Android and, since the evening of 2026-12-27, the iPhone). `node lab.mjs check` looks for what stands in the way, and a run does not start without it (`--anyway`, `--dnd`).
  Tests run once; three times only when they are known to be moody. See `lab/README.md`.
- A server in the house counts as a source whose connection can be lost (`isOnAnotherMachine`); the "is there internet" question stays with `needsInternet`.
- Ideas that came out of it, to keep:
  - **A broken connection is no answer.** `askAgainIfBroken` (`core/network/BrokenConnection.kt`) asks up to four times within a few seconds;
    a refusal by the other side is still final. Use it for any single request the viewer waits on, never for one that may not arrive twice.
  - What an account or a tracker has not heard is kept and sent again without waiting for a pull (`UnsentChangesRetry`, `TrackerUnheard`).
  - A false end of file belongs to the file it came from; a new link does not wash it clean (`PrematureEndOfStreamGuard`).
  - iPhone downloads go on in pieces, but only after a link died halfway (`IosPieceTransfer`). One whole-file task is what keeps moving while locked.
- Behaviour that changed on purpose: a friend in a party is moved to another file by itself when the host's exact one is there and will not play;
  sign-in accepts short passwords and lets the server judge; picked add-on subtitles are fetched once more to check them; the wizard shows
  "Step 3" and adds the total once no answer can change it.
- Found on the way, not in the list, fixed: an add-on whose manifest failed to load at the start stayed dead (`loadMissingManifests`), and a pause
  in the first seconds cost the source after 15 s (start watchdog).
- **"No internet" has one rule** (18): `OfflineNotice` (`core/network/OfflineNotice.kt`). It takes 12 to 15 s of failed attempts, any answer from the internet
  stops it, and it starts over when the app comes back. The maintainer counts a false one as worse than a late one: do not show the words from anywhere else.
  `NetworkCondition.NoInternet` alone is one failed attempt.
- **Trackers are offered per key** (7): `TrackingOffer.kt`. Adding a key to a build is all it takes to bring a card back.
- Also not in the list, fixed: an outage with the cable in made a download start over from zero (`checkAfterFailure`), seen on Windows in `download-cut`.
- 28, 30, 31 and 33 were seen once in three before; the cause of 30 and 31 is **not proven**, both now say more in the log.

## The big run over the whole app (2026-12-26)

All of the lab's tests ran on Windows, the S20+ and the iPhone. Every fault found is in `Nuvio Z/DIAGNOSTIC-2026-12-26.md` (workspace root),
ranked, with the test that shows it and, since 2026-12-27, what became of it (section above). The same list says what works and what was not tested.

- New in the lab: tests for Library, search, sound, subtitles, accounts, profiles, the wizard, starting, updating from the public version and Trakt;
  the table is in `lab/README.md`. Android's Trakt sign-in goes through the browser and stays inside the lab since `b05146972`; before that, three runs opened
  trakt.tv's error page on the S20+ (no account involved).
- The iPhone's test service got stuck at the end of the day. See the last table in `lab/IPHONE.md`.

## The lab (2026-12-25)

`lab/` runs real copies of the app against private servers and presses their buttons (`lab/README.md`). Windows, Android and, since
today, an iPhone on a cable (`lab/IPHONE.md`). The tool for the phone is on nuviozinstaller `claude/lab-iphone`, local only.

- **`node lab.mjs run <tests> --on windows,android,iphone` runs the same tests on all three at the same time** (2026-12-26), each device with
  its own fake servers and knobs (`lab/lib/lane.mjs`), and ends in one table. First run: `nothing-works` and `internet-drops` passed on Windows and
  the Android emulator side by side. The iPhone in this setup has not run yet.
- The iPhone takes part in `node lab.mjs test <feature>` by itself. It runs a published Debug build (129 now), not the code in the folder.
- Its lab app and helper stop on 2027-01-01 (free Apple ID) and are installed again without the owner.
- A phone-only failure used to be excused as "the old build has it too"; it counts now.
- `lab_iphone.exe log <lab app id>` fetches the lab app's own log (`KotlinLogProbe`), and iPhone runs use it.
- **Found on its first day: on iPhone, "None of these sources would play" never appeared** (Debug 129, `nothing-works`; Android passes).
  When every source failed at once, the viewer was put back on the show's page with no word. `currentRoute` lags on iOS, so the effect that
  opens the error screen did not wake, and the return effect took it for the user leaving. That effect now answers the player's request first
  (`answerManualSourceRequest` in `StreamDestination.kt`). Shared file, same change on desktop `5fec44540`.
  **Works on the iPhone, 2026-12-26:** `nothing-works` 4 of 4, and `dead-link-skip` and `source-goes-silent` once each. Android passed on 2026-12-25.
- **Found 2026-12-26 on Windows, fixed in both apps: a skip while the internet is gone finished the episode.** It said "You're offline", then
  jumped to the end about 20 s later, marked the episode watched and never came back. `PrematureEndOfStreamGuard` had two holes: mpv lets go of a false end for one
  report, still at the duration, and that passed for the viewer's place; and a skip pending for more than 30 s was no longer judged. Desktop
  `ca9262268`. Windows: `internet-drops` 3 of 3, nothing marked watched. Android emulator, same day: 2 of 2 full passes; the
  S20+ was not connected. The S20+ passed later that day; the iPhone cannot run it.
- **What the lab said about lost or slow lines on Windows before 2026-12-26 proves little.** Its sources had a local address, which the app
  takes for a server in the house, and the account server and our backend went round the fake line. Sources are now `lab.127.0.0.1.nip.io`
  (`HOST` in `lab/lib/sources.mjs`) and each person has their own door to the servers. The Watch Together checks now need both videos to be playing.
- Fixed 2026-12-26 in both apps: a source that failed was still labelled "Playing" in the Sources list. Seen right on Windows; that panel is shared.
- **The lab tests downloads since 2026-12-26** (`lab/scenarios/4-downloads.mjs`): offline, internet cut, links expiring, app closed, and an
  add-on that states a size a little off. Two faults found and fixed in both apps:
  - A download whose ordinary add-on link expired partway failed for good, and Retry used the same dead link. The add-on is asked again for the
    same file (after 1, 5 and 15 s) and the partial file is kept: `SourceRealizer.askAddonAgain`, `DownloadItem.sourceLinkExpired`.
  - An add-on stating a size more than 2% off stopped the download with "Bigger than your size level", even when the largest stated size fits.
  Windows passes all five. The S20+ passes all five too. **On the iPhone a download whose link
  expires starts over from zero** (number 5 in the diagnostic).
- The lab leaves pop-ups of the iPhone's own alone and stops; only its owner may answer them. Until 2026-12-26 it accepted every pop-up.
- `internet-drops` is left out on iPhone: the lab can only stop its own servers there, not the phone's internet. Offline on iPhone is untested.

## Upstream sync (2026-12-24, unreleased)

Branch `claude/upstream-sync-2026-12` in both repositories, on top of `claude/unhappy-paths-2`; the maintainer wants them released
together. Mobile is on `1.1.0-beta.10`, desktop on `0.1.45-beta`. **`Docs/UPSTREAM-SYNC-2026-12-24.md` has what arrives, what was left
out, and the test results.** Version numbers do not change until the release.

- Nothing has run on a device yet. Test hardest: Trakt (rebuilt), styled subtitles, automatic subtitle timing. The iPhone app compiles since
  `dcdb66289`, without the iPhone Duo layout (needs Xcode 27).
- `PlayerControlsState` has a nested `z` field for our values. Upstream's own fields are close to the JVM's limit of 255 arguments per
  method; the merged class went over it, compiled, and failed as soon as a player opened. Put new fields in `PlayerControlsZState`.
- New rows go on our settings pages through `PlaybackExtraSettingsRows.kt`, with an entry in `SettingsSearch.kt`.
- CI gives the Kotlin compiler 6 GB. The merged app no longer compiles in 3.

## iPhone self-renewal repair (2026-12-24, unreleased)

Branch `claude/signing-fix`, from `claude/unhappy-paths-2`; merge it into the release branch. It pins the signer to
`Zokaper/nuviozinstaller` `claude/signing-fix` (isideload 0.6.4). **That repository's `STATUS.md` has the cause and the
evidence.** A friend's iPhone could not renew and was told the account was wrong after a sign-in Apple accepted.

- The app names three more failures: another account installed this copy, this copy needs Repair, Apple refuses sign-ins.
- An update still installs when Apple refuses the sign-in: it is signed with what the iPhone already holds. Such a copy
  keeps its old expiry, so `settleUpdate` compares the version as well.
- Server addresses and client info for Apple's sign-in come from the installer repository's `signing.json` on `main`.
- **LocalDevVPN is off the App Store** since about 2026-12-09. Phones that have it are fine; a new iPhone cannot set up
  self-renewal until there is another way in: WireGuard, see "Self-renewal without LocalDevVPN" at the top.
- Nothing here has run on an iPhone yet.
- Debug **126** has it without the upstream sync. Merged into `claude/upstream-sync-2026-12`; debug **127** is the first with both.
- Debug **128** adds two shared fixes found by running the desktop app (2026-12-25): Undo after an automatic switch no longer runs out
  behind the loading screen, and the different-cut check really looks at the new file; "Downloaded" on a show's page plays when
  tapped (it was never connected). Unit tests pass; not tried on a phone. The desktop-only fixes are in `nuviozdesktop/STATUS.md`.
- After 128 / desktop 147: a Trakt refresh during a profile change could empty the Trakt snapshot (upstream code, `VANILLA-BUGS` V13). Fixed, first in 129.
- Debug **129** (2026-12-25), found by breaking sources on purpose on Windows and shared with this app:
  - **Any link that dies after playing is renewed**, whatever its address looks like, and again later in the same episode once a minute has
    played well (`credentialRefreshDecision`, `LinkRenewalBudget`). It used to be renewed once per episode, and only if the address looked
    signed, which most add-ons' do not. So does a link handed out more than 10 minutes ago (`PlaybackLinkAges`): a backup is often old.
    An add-on that answers with the same address has it reopened.
  - **A skip on a dead link is not the end of the episode** (`PrematureEndOfStreamGuard`, `PlayerSeekLog`; libmpv and iPhone). mpv reports
    the last second when it cannot fetch the place asked for, and the episode was marked watched. Every seek must go through the controller,
    or a real drag to the end would be taken for this.
  - The error no longer flashes when the next source is about to take over.
- Debug **130** (2026-12-25), more of the same, on Windows and a Galaxy S20+:
  - **A long pause soon after the start lost the source.** The renewal allowance could be spent on the start itself and only came back after
    a minute of playing. A link known to be old is now renewed whatever the allowance says, and every link's age is known once it plays.
  - **The offer to switch vanished after 20 s and never came back**, leaving a spinner for good. It stays while the video is stopped.
  - **The phone player showed nothing while waiting** with the controls hidden. It shows the spinner after half a second.
  - The time bar read "ended" while a link was renewed (`reopenedDurationMs`).
  - **A link that died in the last tenth of a video counted as the ending** (libmpv: Windows and iPhone). Such a stop is now opened once more
    at the same place; stopping there again is the real end, because some files claim to be longer than they are (`StreamTailCuts`).
  - **Instant asked "Nothing is cached" with cached sources one quality lower**, and the next episode did not start (`selectWithLowerRows`,
    `unattended`). A quality the viewer tapped is still asked about.
  - **A removal from Continue Watching could come back** if the store was reopened while it was being saved (`loadFromDisk`).
  - Developer row "Use WireGuard instead of LocalDevVPN" (iPhone, debug): hands over a set-up file and renews through a server inside Nuvio Z
    (`Zokaper/nuviozinstaller` `claude/wireguard-renewal`). **Never run on an iPhone.** Replaced by real screens in Debug 134.
  - **"Try again" opened the same dead links**, so it could not help when all of them had died at once, for example
    after the IP address changed. It asks for fresh ones now (`PlaybackLinkAges.noteExpired`).
  - **Watch data is saved one at a time, and never while a profile is loading** (`persist` in both repositories). Two saves at once could end
    with the older one on disk; the last save of a profile just left could be skipped; a late one could have stored an empty list.

## Unhappy paths, restarted (2026-12-23, unreleased)

Plan: `Nuvio Z/PLAN-unhappy-paths-2.md`. Branch `claude/unhappy-paths-2` here (from `main`, 0.6.2-z5) and in
nuviozdesktop (from `Dev`, 0.1.31-alpha-z4). The November `claude/unhappy-paths` and the Rhodes server branches
are parked; do not merge them. Stage 0 is in:

- A source that dies mid-episode hands its position to the next one (`FailoverResume`).
- `PlatformLink`: Android, iOS and desktop report going offline as it happens.
- **Recovery stays on the episode being watched.** The launch chain only covers the episode the player was
  opened with; it used to replay that one after a binge had moved on. Backups ranked for the next episode
  no longer serve the current one, and a renewed link must be the same file (`PlayerCredentialRefresh`).
  This matches the Mentalist report, but there is no device trace, so it is unconfirmed.
- The player no longer re-downloads the whole social state on every 20 s heartbeat. Join requests are pushed;
  a poll every 5 minutes stays as a safety net.

Mobile: `testAndroidHostTest` 3,890 tests, 0 failures, and `:androidApp:compileFullDebugKotlin` passes. iOS is not
built here.

**Checked on an S20+ (Android 13, Exynos 990), Instant, by cutting only the app's internet mid-play:**

- Lost connection used to end in a black screen for good. ExoPlayer reported the failure, the Auto engine fell back
  to libmpv, and libmpv's `END_FILE reason=error` was only logged. Connection failures no longer change engine and
  libmpv failures are reported. Now playing again about 10 s after the connection returns.
- Died at 3:06, the next source opened at 3:03. The first version of this failed the same test (0:49 to 0:06),
  because the relaunch does not go through the route's retry effect; `FailoverResume` now holds the position itself.
- Opened E2, moved to E3 in the player, killed every E3 source: stayed on E3.
- Still wrong: three sources are spent in 7 s when only the connection is down, and the final screen says
  "Source error / Go back". Both are later stages of the plan.

After those fixes only the focused tests were rerun, not the full suite.

**Second round, same day (debug 120 / desktop 141):**

- **A lost connection is waited out** (`PlayerConnectionHold`). Before an error, a dead start or a six-second stall is
  blamed on a source, the app asks whether anything is reachable. If not it says "You're offline", waits, and reopens
  the same source at the same spot. Debrid link preparation waits too. Home servers and downloads are exempt.
- **Wrong shows** (`ReleaseTitleIdentity`): on the real Baki list 133 of 253 results are removed and all 133 are other
  shows. Next episodes had no identity check at all; now they have the same one.
- **Backups below the chosen quality.** A row with one release had no backup. The rows under it now follow, never above.
- **Dolby Vision-only web files** are left out of automatic picks on Android devices with no Dolby Vision decoder. They
  play in green and purple there. A manual pick still can. macOS and Linux use mpv's older renderer and may have the same
  fault; not checked.
- `PrematureEndOfStreamGuard` is shared, so a dropped stream no longer counts as a finished episode on phones.
- Sign-in names the problem: wrong email or password, unconfirmed email, too many tries, server trouble, offline.

Checked on the S20+ by cutting only the app's internet: libmpv held at 11:31 and continued from there; ExoPlayer failed
outright, held at 1:09 and continued from there; same source both times. Baki S1E1 opened the 2018 show, with two 1080p
backups behind its only 4K release. VisionQuest S1E1 went from green and purple to correct colours, still 4K. Not checked
on a device: a backup actually taking over, the shared end-of-stream guard, sign-in wording, and all of iOS.

`testAndroidHostTest`: 3,922 tests, 0 failures. iOS code (`MPVPlayerBridge.reopenPlayback`) is not compiled locally.

**The Mentalist picture corruption: found and fixed (debug 121).** Reported on an S25+, reproduced on the S20+. Every season 1
episode's first source is a Blu-ray VC-1 file. Samsung's software VC-1 decoder, the same one on both phones, breaks two to
four frames each time the stream repeats its sequence header, about once a second. The file is clean. `SamsungVc1CodecAdapter`
leaves exact repeats out.

- Decoder alone, no app: 121 of 1,187 frames wrong with the repeats, 0 of 708 without; 0 of 775 across a seek (33 with).
- In the app, S1E1, same source: 0 of 703 recorded frames wrong once the controls had faded.
- Not checked on the S25+. Season 2's first source is H.264, so a fault there would be a different one.

**Faster starts and lighter playback on Android (debug 122).** Measured on the S20+, The Mentalist S1E1, Instant. Debug builds
run code far slower than release ones, so the CPU figures are larger than a release would show.

- **The phones built the desktop player's menus.** `RenderPlayerRuntimeUi` runs on every position report and rebuilt the source,
  episode and subtitle lists for the desktop controls page, which phones never read. Main thread during playback: 94% busy
  before, 23% after; whole app 170% to 94%. Desktop still rebuilds them each time and could remember them instead.
- **Redirects are remembered** (`RedirectMemoryDataSource`). Each open and each seek went back through the addon's link, 0.5 to
  1.7 s a time. Files over 32 MB only; a refusal asks the original link again at once.
- **Instant no longer repeats a speed test it does not need** (`NetworkStrengthProbe.isAlreadyDecided`): unmetered, under a day
  old, and 1.5 times what the most expensive option needs. It asks the sources first, except on slow lines. Streamlined shows the figure, so it still measures.
- `ReleaseTags.hasReleaseToken` no longer compiles a pattern per call.
- Addon's answer to first picture, 121 against 122 in the same routine: repeat starts 6.1 to 6.5 s against 4.5 to 5.1 s; first start
  after opening the app 8.2 s against 6.7 s. The addon's own answer adds 1 to 5.6 s and is not ours.
- **Preparing a backup while the first source opens was not done.** Debrid links are bound to the address that first fetches
  them, so a second request from another network stack can spoil a good source ("Wrong IP", see the probe's note in
  `PlayerScreenRuntimeEffects`). It needs its own design.

**"Will not play" screen and stall switching (debug 123, desktop 143).** The maintainer chose option B (centred) and approved the
"This source keeps stopping" messages.

- `PlaybackProblemScreen` replaces the engine's raw message in the player, and appears over the source list once every automatic
  source has failed. "Use the next source" searches again and keeps the place (`PlayerReplacementSource`).
- `SourceStallWatch` and `PlayerStallSwitch`: Instant switches from a source it picked, with Undo; everything else asks. Never a
  higher quality; a different cut is put back. Off in parties. Setting synced under `z_features.playback_recovery`.
- Classic runs the startup clock on hand-picked sources and offers another. It never switches by itself.
- A replacement must be ready to play and no bigger than what was playing, whatever its resolution.

**Checked on the S20+** through a relay on the PC that slowed or refused only the video servers, Instant, opened on S1E3 and moved to
S1E4 in the player:
- Every source refused: stayed on S1E4, tried three, showed the screen. "Use the next source" carried on from the same 19:50.
- Slowed to a crawl: 14 s after the picture stopped it switched at the same spot (21:21) and offered Undo.
- Not checked: pressing Undo, Streamlined and Classic, the screen over the source list, iOS, and all of it in the desktop app.

**Open: a paused episode that comes back as another one.** The maintainer paused The Mentalist, came back about an hour later, and after
the buffer ran out got the same hour-plus episode every time, whichever had been playing. It was on the second source (pcroland).
- Not the links: 24 of them, over 90 minutes old, still served the right file.
- Debug 118, paused 66 minutes and locked, simply carried on. With its source refused it stayed on the episode but restarted from 0:00,
  because the libmpv fallback has no start position. The new build no longer changes engine for a lost connection.
- **Likely, not proven:** every episode's list also holds "S01-S07 COMPLETE" (589 GB) from the same release group, which would open one
  fixed file for any episode. It is not cached, so it was not opened. Which code would have picked it is not known. New code
  cannot: a renewed link must be the same file, and replacements may not be bigger.

**Next episode with nothing left (debug 124, desktop 144, 2026-12-24).** When a next episode's own backups are all spent, the screen
says none of them would play and how many were tried (`EpisodeSourceChain.triedWhenSpent`). "Use the next source" is still first, and now skips the ones that just failed.
"Try again" now restarts the startup clock (`startupRetries`): it had stopped for good after giving up, so a source that stayed
silent would have loaded forever. Focused tests only; not tried on a device.

## Failures found by reading the code (debug 125, desktop 145, 2026-12-24)

- **The resume pop-up offered an episode already finished.** The route noted the episode the player was opened with, and nothing noted
  the ones a binge moved on to. `BindProblemEffects` does now. Closed in an episode's first seconds, it uses the saved next-up card.
- **Continue Watching lost the show for a while on launch.** Home only saved its next-up cards while on screen, so after finishing an
  episode and closing from the player the saved card was out of date. Home dropped it, then waited for the whole account sync and the
  show's details. `HomeNextUpCacheRefresh` saves the right card when an episode finishes.
- **The new card arrived off the left edge.** A keyed row holds on to the card it was showing. `KeepRowAtStart` keeps a row that is
  resting at its start there; one the viewer has moved is left alone.
- **Progress and watched marks made offline were never sent.** Each was sent once and a failure only logged. They go out after the
  next sync now. Library changes were already kept, but waited for the next library edit. Nuvio Sync only: not Trakt or the others.
- **Removals made offline came back.** Now remembered (`PendingRemovals`, in the stored payloads) and sent; until then the server's
  older copy is ignored. Watching the same thing later on another device wins.
- **A full device** looked like a network fault: five tries, then the partial file was deleted and it started over. It stops at once,
  keeps the file and shows the existing "free up space" message. iPhone now reports its free space; it never had.
- **A debrid account that is refused** (401, 402, 403) is named, instead of "could not open this link" or "this link expired". Only for
  accounts connected in Nuvio Z. An addon that holds the account, like AIOStreams, still looks like dead sources.
- **Android subtitles** (ExoPlayer) are tried twice, then a message. libmpv, iOS and desktop still fail quietly.
- **Headphones or a speaker disconnecting** pauses, on Android and iPhone. Both systems leave that to the app.

The offline faults were reproduced first against a server that can be cut off (`UnsentWatchChangesTest`), and the row in
`KeepRowAtStartTest`. Affected mobile suites: 1,686 tests, 0 failures. **Not tried on a device.** Pausing on disconnect has no test.

## Data-loss fixes (2026-12-23, unreleased)

Branch `claude/data-loss-fixes` in both Kotlin repositories, from `main` (0.6.2-z5) and `Dev` (0.1.31-alpha-z4).
Found while surveying upstream; the survey is `Nuvio Z/PLAN-upstream-sync-2026-12.md`. Merged into `claude/unhappy-paths-2` 2026-12-23, no version bump.

- **Creating a profile could replace the primary one** (both). After a failed read the list in memory is empty, so
  slot 1 looked free. Creation now reads the account first and shows an error when it cannot.
- **A resumed download could be corrupted** (Android, desktop). A 206 was appended without checking where its range
  starts. A misplaced range is now dropped and the file fetched again from zero. iOS already checked.
- **Updating or uninstalling on Windows emptied the install folder** (desktop). jpackage's MSI records the folder and
  deletes all of it when that version is removed, other people's files included. The build strips that step
  (`native/windows/installer/prepare-msi.ps1`), and `upgrade.dll` erases the records of versions already installed before
  they are removed. If it cannot, the update stops and the old version stays.
  **Uninstalling an old version directly still empties its folder**: update first. Say so in the release notes.

Verified on CI: desktop run `51411993657` (full suite, plus real installs on a Windows runner beside other files. It
first confirms that published z3 does delete them, then that the new MSI does not when blocked, updating in place,
updating to another folder and uninstalling). Mobile run `51415295277` (host suite, plus `ProfileCreationTest` on the full
distribution: the default run compiles playstore, where it skips itself). Not tried on a phone or by hand.

## Critical hotfix: desktop released, mobile linker retry

| Family | Default branch | Published stable | Current candidate |
| --- | --- | --- | --- |
| Desktop | `Dev` | **0.1.31-alpha-z3+136** | None |
| Mobile | `main` | 0.6.2-z2+131 | **0.6.2-z4**, build 132, serial 133 |

Desktop published through the normal workflow on 2026-11-10, run `42822953761`, tag
`0.1.31-alpha-z3+136` at `b74a34d03`. Windows MSI, both Mac DMGs and checksums are public,
non-prerelease and Latest. Rehearsal `42816383501` passed the complete artifact family.
Several Apple Silicon capacity timeouts delayed publication; the requested manual exception
was never used and is no longer needed. No new physical acceptance was reported.

Mobile **has not published**. Candidate z3 / build 131 / serial 132 is retired without a
public tag or feed promotion. First rehearsal `42816385126`: Android runner shutdown during
R8; iOS exceeded 120 minutes in compilation. CI correction `c79ac84fb` applies real hosted
runner caps: the Gradle 9.4.1 probe measured the old environment-only setup at 12288 MiB
Gradle / 8G Kotlin daemon, versus the intended 3072 MiB / 2G with user properties.
Second rehearsal `42835933579`: signed Android APKs passed, iOS failed after 43 minutes with
`OutOfMemoryError: Java heap space` in `linkReleaseFrameworkIosArm64` at Native 4G.

The new candidate rebalances the same Gradle/Native heap allowance from 3G/4G to 2G/5G,
caps the launcher at 512M, and uses one worker. The application fixes are unchanged. Its
fresh version/build and 2026-11-11 date keep the final-bump rule and monotonic counters intact.
Changelog event 7 is mirrored in both repositories; desktop's actual ship date remains 2026-11-10.
Next: full mobile rehearsal, then coordinated Android + unsigned iOS publication and feeds.
Never publish the waiting Android APKs independently.

Validation of the application fixes: local Android 587 tests / 72 suites, desktop 578 / 73,
zero failures/errors/skips; all nine pure groups passed. Automatic CI passed on both app
release commits, including the separate iOS build check. The iOS issue is specific to the
optimized release link. These automated results do not establish a device retest.

Scope remains reopen-from-tray and social/Watch Together recovery. S0 stall monitoring,
S1 failover position, OS link monitoring and automatic player fallback stay excluded.
`claude/unhappy-paths` remains deferred; TV/web, Installer and backend are unchanged.

## Critical bugfix release preparation (2026-11-10)

The maintainer requested a stable bugfix-only update across Android, iOS, Windows and macOS,
explicitly excluding the new player reliability/fallback work. No new device testing was reported.
Release branches: `release/critical-recovery-2026-11-10` in isolated `critical-mobile` and
`critical-desktop` worktrees. Keep existing named bases (mobile 0.6.2-beta, desktop 0.1.31-alpha)
for this urgent scoped hotfix; the broader upstream sync remains separate. Local stored-ref drift:
mobile 1235 ahead / 178 behind, desktop 1361 / 187; no upstream code is included.

The desktop log from 2026-11-09 establishes a fatal Coil `setSafe` exception in
`AppEnvironment(App.kt:84)`. Hidden tray startup can access/clear the singleton cache before
any window exists, creating Coil's default loader; the first window's factory setup then throws.
Shared `core/ui/AppImageLoader.kt` preserves the original configuration; desktop registers it
before `startHidden`, and the composition uses the same setup. The shared helper arrives by
merge from `shared/critical-image-loader`; platform seams are edited independently.

Desktop also takes the existing mobile realtime recovery commits (scoped cherry-picks with
provenance, following the documented W1 convergence exception), retains protocol/hold state
across reconnects, and refreshes its party on waking. Both families confirm a proven reconnect.
Excluded: S0 stall monitor/trace, S1 failover-position handling, PlatformLink/OS link monitoring,
automatic source switching and all later unhappy-paths work. TV/web and Installer are outside
these Kotlin fixes; no backend change.

Candidate versions: mobile `0.6.2-z3`, build 131, serial 132; desktop
`0.1.31-alpha-z3`, code 50, serial 136. Changelog event 7 is identical in both repositories.
Local validation passed: Android focused tests 587 / 72 suites; desktop focused tests
578 / 73 suites, both with zero failures/errors/skips, plus Android application and desktop
compilation. The desktop regression reproduces the default-loader exception and verifies
registration before hidden cache access followed by ten repeated opens. All nine mobile pure
suite groups passed (284/265/188/17/29/221/81/3/17). Native bridge built successfully using
Adoptium JDK 21; desktop tests use that bridge, skipping its repeat build under the headerless
JBR. Initial mobile SDK lookup was fixed with ANDROID_HOME. Complete platform dry-runs must
pass before publication. Hardware acceptance
is still pending; automated checks do not establish a new device pass.

Last updated: 2026-10-29

## RELEASED 2026-10-29: Mobile 0.6.2-z2+131 and Desktop 0.1.31-alpha-z2+135

- Mobile publish run `40939122944` from `5c1a66b61` (dry run `40900685577`, same commit), GitHub
  Latest: four APKs, unsigned IPA (build 130), checksums, installer scripts. Feeds updated by the
  run: `c250d1473` (ios-installer `nuvio.json`) and `d07409c83` (SideStore `source.json`,
  0.6.2-z2 / 130).
- Desktop `0.1.31-alpha-z2+135`: publish run `40937715006`, tag at `58dac1b84`; details in
  `nuviozdesktop/STATUS.md`.
- Mobile Debug 118 was never published (Debug release runs `40899233166` failed, `40899390114`
  cancelled), despite the note below saying it was dispatched.

## Watch Together hotfix release authorized (2026-10-29)

Maintainer explicitly requested bundling the current EOF / outage repairs with all Debug 137/117
source/episode recovery fixes and publishing both families. Upstream sync is explicitly waived
for this release: keep tested mobile 0.6.2-beta and desktop 0.1.31-alpha bases; newer upstream
0.6.5-beta / 0.1.33-alpha remain deferred. Candidate mobile **0.6.2-z2**, build **130**, serial
**131**; desktop **0.1.31-alpha-z2**, code **49**, serial **135**. What's New seq 6 has three short
fix entries, byte-identical in both repos. The maintainer authorized publication on the automated
validation already completed; no new physical two-client acceptance is claimed.

Desktop focused tests **500 / 52 suites** and Android **496 / 52 suites** plus app compilation
pass, zero failures/errors/skips. Native mpv video fixture reproduces held EOF under keep-open;
phone/desktop Social outage renders inspected. Release merges bring only default-branch docs /
feed updates in addition to this tested code. Dry-run of the complete stable platform families
must pass before publication. Debug 138 / 118 builds were dispatched before the release bump.
No backend change. New release worktrees: `.codex-worktrees/wt-release-desktop` and
`.codex-worktrees/wt-release-mobile`, branch `release/wt-recovery-2026-10-29` in each repo.


## Watch Together EOF / connection outage investigation (2026-10-29)

Two distinct release clients reported repeated guest EOF on entry and a Z RPC timeout followed
by app-wide loading failures. The latter recovered without an app repair; speedtest.net also
failed to resolve, supporting an external reachability/DNS fault. Exact historical triggers
remain unproven without logs/file details. Full trace: `Docs/WATCH-TOGETHER-EOF-OUTAGE-2026-10-29.md`.

Shared merge `92a3a1428` (desktop `a7d3e3d8a`, shared `0eaafcb9d`) defers guest native starts
to duration-checked party synchronization, without changing host resume positions. The two
divergent player seams and new runtime regressions are ported surgically. Social capability
timeouts now show a retryable connection error; stale activation retries every 30 seconds,
without requiring an account/connectivity event or a successful official-backend probe.
No party mutation of the official server configuration/login or global proxy was found; addon
HTTP remains independent. No backend/schema/configuration change or stable release.

Desktop focused suite **500 tests / 52 suites**, zero failures/errors/skips, Gradle exit 0;
real Social connection-error phone/desktop renders inspected. Actual Windows mpv DLL reproduction
passes: a 2 s synthetic Y4M video with `start=5` reaches EOF, deferred parked load stays open
(`scripts/test-watchparty-native-start.py` in desktop). Android focused tests **496 / 52 suites**, zero failures/errors/skips, plus
`:androidApp:compileFullDebugKotlin` pass (`build/wt-eof-social-mobile-final.log`, Gradle exit 0).
The empty temporary local.properties build input was removed.
Desktop Debug **138**, source `b7aae3229`, is dispatched through the existing workflow:
https://github.com/Zokaper/NuvioZDesktop/actions/runs/40898170480 . No physical two-client
acceptance is claimed. Retest a mid-episode join with both peers updated, then local source
switch/shorter-cut recovery; verify Social reconnects after a temporary outage without reopening it.

## Watch Together guest source recovery (2026-10-28)

Desktop and mobile work branches: `codex/watch-together-guest-sources`; mobile checkout is
`Nuvio Z/.codex-worktrees/wt-guest-mobile`. This is a focused post-release repair, not a new phase.
Maintainer observation: real desktop guests manually picked a playable source but remained Resolving
source with a persistent no-match/short-version banner; a host may also have held while picking.

Fixes: party fingerprints prefer actual filenames over AIO parsed titles; explicit guest picks
remain local, complete realization and report ready/alternate even for a different cut. The choice
is fenced by party/content/source authority and follows local URL preparation. Automatic matching
still requires evidence. Manual escape stops the stream route's automatic matcher. In-place handoffs
complete realization with the current episode/source launch. Readiness/timing use current-source
snapshots. A timing mismatch gives one transient player notice rather than a permanent status line.
Guests outside the player (including matching/loading) do not enter the host's buffering hold.

Shared Z-owned files merge through `5fb6f8ea1`; the player seams were ported as patches because the
platform files differ. Mobile's currentStreamFilename/currentStreamInfoHash and Infuse back path
are preserved. The credential-refresh seam has a different field order and was resolved by hand.

Read-only Z backend evidence: retained Punisher sessions on 2026-10-25 contain S1E6/S1E7, not the
remembered episode 8. In the 14:50-18:30 UTC window, all 68 readiness calls plus source selection
and content-change calls returned 200; a single membership 403 occurred just after termination.
Member addon IDs differ, but matching already supports cross-origin releases. Server logs omit
guest catalogues/request bodies, so they cannot prove the original matching failure. A regression
fixture reproduces the actual-filename/parsed-title bug. No backend mutation or deployment.

Final desktop verification passed **464** tests (47 suites, zero failures/errors/skips, Gradle exit 0).
Final Android verification passed **475** tests (48 suites, zero failures/errors/skips, Gradle exit 0)
and `:androidApp:compileFullDebugKotlin`; log `build/wt-guest-mobile-episode-final-tests.log` in the
isolated mobile tree. Both global changelogs validate; the temporary empty local.properties was removed.
The awaited-episode repair makes Choose source open the party's new episode, not the still-playing previous one;
the canonical video ID survives local metadata aliases, and manual episode choices survive both
panels, link preparation and P2P consent. Shared follow-up `4dfea378a` carries this logic and the
new ModalHosts intent flag; divergent SourceActions/RuntimeUi seams are ported by patch.
Desktop 136's packaging run `40606695079` was cancelled before publication; its tag stays put.
Corrected candidates are desktop **137** and mobile **117**. No two-client/device acceptance or
stable release is claimed; iOS WT remains deferred.

Debug delivery through the existing workflows, with immutable tags pinned to build SHAs:
- Desktop `debug-v0.1.31-alpha-z1.137`, source `b4fc3944a`, run
  [40608684225](https://github.com/Zokaper/NuvioZDesktop/actions/runs/40608684225).
  **Published successfully:** [Debug 137](https://github.com/Zokaper/NuvioZDesktop/releases/tag/debug-v0.1.31-alpha-z1.137),
  Windows MSI and macOS arm64 DMG; nonempty assets and SHA-256 digests checked (desktop STATUS has values).
- Mobile `debug-v0.6.2-z1.117`, source `16fea2eb5`, run
  [40608701290](https://github.com/Zokaper/nuvio-z/actions/runs/40608701290).
  Android package job passed; iOS archive/publication are still running. Follow the run before
  claiming Mobile 117 published. The separate full CI jobs are not included in the focused counts above.

Installed retest: join an already-playing host with the differently branded addon; explicitly pick
another quality and confirm Playing/Ready with no retained source warning; advance an episode with
no automatic match and confirm the picker offers the new episode, including P2P confirmation; check
that a picker guest does not enter the host's mid-playback buffering hold. A material duration
difference should give one brief notice. Backend code/schema/configuration were not changed.


**TV/Web checkpoint (2026-10-27):** `nuviozweb` remains on `claude/phase-10-trunk`,
vanilla 1.2.9. Debug 18's configured signed WGT is installed on the Q60B. Ordinary vertical
hero previews use an 800 ms minimum while modern Tizen Home's existing background-input
deferral is active, keeping vanilla's scheduler/cancellation/metadata logic. Horizontal,
immediate and other-runtime paths retain their timing; imagery, colors and fades are unchanged.
509 tests, lint and configured WGT/IPK packaging pass. The first installed 38-key run has a
104.9 ms maximum sampled frame gap; a prior warm old-scheduling run reached 335.3 ms. These are
individual observations, not a universal smoothness claim. Final warm/different-title checks,
publication and normal relaunch live in `nuviozweb/STATUS.md` and
`docs/TV-HOME-ARTWORK-DEBUG18-2026-10-27.md` there. Preview latency is about 350 ms longer on
ordinary vertical input on this set; individual settled uploads remain costly. TV2, V9 and
the new `homeScreen.js` import/decorator seam are recorded below; no Kotlin code changed.
Debug 17's bounded Home appends remain. Source-loading stutter stays acceptable for now;
debug 16's scoped agent playback checks do not establish natural autoplay threshold acceptance.

**TV/Web checkpoint (2026-10-27):** `nuviozweb` remains on `claude/phase-10-trunk`,
vanilla 1.2.9. Debug 18's configured signed WGT is installed on the Q60B. Ordinary vertical
hero previews use an 800 ms minimum while modern Tizen Home's existing background-input
deferral is active, keeping vanilla's scheduler/cancellation/metadata logic. Horizontal,
immediate and other-runtime paths retain their timing; imagery, colors and fades are unchanged.
509 tests, lint and configured WGT/IPK packaging pass. The first installed 38-key run has a
104.9 ms maximum sampled frame gap; a prior warm old-scheduling run reached 335.3 ms. These are
individual observations, not a universal smoothness claim. Final warm/different-title checks,
publication and normal relaunch live in `nuviozweb/STATUS.md` and
`docs/TV-HOME-ARTWORK-DEBUG18-2026-10-27.md` there. Preview latency is about 350 ms longer on
ordinary vertical input on this set; individual settled uploads remain costly. TV2, V9 and
the new `homeScreen.js` import/decorator seam are recorded below; no Kotlin code changed.
Debug 17's bounded Home appends remain. Source-loading stutter stays acceptable for now;
debug 16's scoped agent playback checks do not establish natural autoplay threshold acceptance.

| Repository | Active branch | Released debug | Current work |
| --- | --- | --- | --- |
| Desktop | `Dev` | 137 | WT hotfix 0.1.31-alpha-z2 / serial 135 release rehearsal |
| Mobile | `main` | 117 | WT hotfix 0.6.2-z2 / build 130 / serial 131 release rehearsal |

## TV debug 16: coalesced native startup track refreshes (2026-10-27)

`nuviozweb` `claude/phase-10-trunk`: native metadata/track bursts share a refresh after paint only
while Tizen AVPlay's strict startup audio gate is closed before the first frame, with no track
dialog open. Reentrant native refreshes leave the selection stack. Original preference matching,
cache invalidation, support checks, gates and deadlines remain; manual/other-engine refresh stays
synchronous. Mount/source/native-request fences and cleanup/error/retry checks retire stale work.
All implementation is in Z-owned files; no upstream patch seam, UI or Kotlin change.

493 tests and focused Samsung/subtitle-language/browser checks pass. Q60B coordination-only
comparison: 35 requests become 16 refreshes, maximum 445 ms versus the debug 15 maximum 2,045 ms.
The configured signed debug 16 is installed: first built-app inspection reaches preferred English
audio/subtitles with loading and gate cleared; maximum refresh 796 ms. Startup gaps remain, so
this is not maintainer smoothness acceptance. Final trace, manual audio/Next Episode checks and
publication belong to `nuviozweb/STATUS.md` and `docs/TV-STARTUP-DEBUG16-2026-10-27.md` there.

Built-app replay trace: loadedmetadata 56.3 ms versus 3,928.3 ms in the prior trace; largest task
1,075 ms versus 4,651 ms. Manual audio switch/restore passes without remembering the selection.
Instant Next Episode reaches episode 2 with preferred audio/subtitles and loading/gate cleared;
clock advances beyond 125 seconds, no spinner in 1,226 settled samples. Remaining startup pauses
are documented; these individual traces do not establish maintainer physical smoothness.

Code `dda418c1` is committed/pushed. Run `40552909171` succeeded: debug 16 WGT + IPK are published.
Configured signed WGT is installed; app relaunched normally and inspector forwarding removed.
CI packages use the optional unconfigured fallback, separate from the configured local TV build.

## TV debug 15: measured responsiveness and roomier Classic (2026-10-27)

`nuviozweb` `claude/phase-10-trunk`: connection status is a native-read-free snapshot, invalidated
on network changes; each estimate lookup samples identity once, with paint/cancellation ownership
and actual-network completion checks retained. Q60B status reads fall from 13.5-34.4 ms to
0.03-0.10 ms; repeated Streamlined renders from 51-128 ms to 6-9 ms. Six quality markup scenarios
remain identical. A startup trace then exposed repeated player-language alias sorting: 1,377 sorts
for three rebuilds of the same track choices. The two inference sites now reuse the same ordered
immutable vocabulary through a Z helper; matching rules and subtitle-language parity are retained.

The maintainer chose the **roomier second Classic preview**: smaller complete cards, wider list,
flat visible focus ring and matching virtual-row spacing. Q60B runtime navigation reaches row 321
of 322 with a 20-card DOM window; the sampled roomier D-pad handler maximum is 13.7 ms.
TMDB enhancement defaults on only when absent/null, preserving saved/synced opt-outs and modern
Home's separate default. Two upstream seams are recorded in `Docs/PATCH-SURFACE.md`: the TMDB
store default and the existing player language helper's ordered-alias calls. No Kotlin code changed.

480 tests and focused Samsung/subtitle-language/browser checks pass. Overall loading smoothness,
automatic countdown/failover and other TV families are not accepted by this work. Final configured
signed-build inspection, packages and debug publication are recorded in `nuviozweb/STATUS.md` and
`docs/TV-PLAYBACK-DEBUG15-2026-10-27.md` there.

Final configured signed WGT installed/inspected: Instant advances to episode 2 with an advancing
clock and settled loading. Final roomier list reaches row 240/241 with a 20-card window and 3 px
focus ring. The 11-audio/84-subtitle rebuild performs zero repeated alias sorts; startup callback
pauses still occur. Browser 1080p/720p layout checks pass. TV relaunched normally, inspector removed.
Code `aa09976e` is pushed; debug publication run `40545507323` succeeded and debug 15 WGT + IPK
are published. CI optional unconfigured fallback remains separate from the configured local WGT.

## Maintainer's focused debug 14 retest passed (2026-10-27)

On the Q60B, the maintainer repeated Instant playback of a series episode followed by manual
Next Episode and confirmed: "it worked, next episode loaded just fine." This passes the requested
picture/motion and spinner-dismissal retest and closes the reported persistent-throbber issue
for this path. Loading smoothness, automatic countdown/failover and other TV families remain
outside this focused result.

## TV debug 13 maintainer test and Debug 14 follow-up (2026-10-27)

The maintainer tested the Q60B: Classic playback, loading Back, Details and audio menus work.
Classic's oversized source list is explicitly deferred to UI polish. Instant still stutters
between loading stages; Streamlined freezes before its panel. Instant Next Episode enters the
player with a throbber; manual reopen resumes at 53 seconds. Automatic countdown/failover and
other television families are not accepted by this report.

Debug 14 is installed on the Q60B from `nuviozweb`: cooperative catalogue parsing/ranking with unchanged
options/order, shared native timeline samples (250 ms, invalidated by play/prepare/seek/completion),
and retiring the player's loading state with its first-frame handoff after its own gates pass.
Q60B comparison on 322 sources: a 2127 ms synchronous calculation becomes 178 short turns, longest
37.4 ms; total elapsed increases to 2869 ms. A transient frame/loading mismatch was observed, but
the persistent throbber has not been conclusively reproduced. 468 tests pass. Installation and
publication status belong to `nuviozweb/STATUS.md`. No Kotlin code changed. One new upstream seam
in the TV controller delegates sampling to Z; recorded in `Docs/PATCH-SURFACE.md`.

Final signed-build inspection: Instant switches episode 1 to episode 2, whose playback clock
advances past 36 seconds with loading false and no presented-frame spinner in 430 samples.
This does not establish the physical picture or the maintainer's smoothness acceptance; native
startup still produces multi-second main-thread gaps. The TV app is relaunched normally, settings
unchanged. Code `eefeb669` is pushed; debug 14 publication run `40507637986` succeeded (WGT + IPK).

## TV loading performance and motion (2026-10-27)

`nuviozweb` `claude/phase-10-trunk`, debug 13: the maintainer's first debug 12 test reported loading
stutter and later clarified that overall performance is good; smooth transitions are the priority.
Q60B timings found repeated quality calculation for 126 sources at 539-675 ms per call. The installed
production build reuses unchanged results in 0.055-0.080 ms (initial calculation still 779 ms in
that sample). Loading nodes persist across stage/fact changes and player handoff, with Kotlin's
staggered entrance and a 300 ms fade only after the player's presented-frame flag. Inspector checks
reach real Instant video and verify node continuity/motion; this is not maintainer smoothness
acceptance or full mode/failover/next-episode QA. 459 tests, browser lifecycle/render checks, lint,
formatting, configured build and both packages pass. No Kotlin code or upstream-owned seam changed.
Initial calculation and native startup stalls remain; broader UI transitions, TMDB defaults and
the later Details/audio review are still queued. See `nuviozweb/STATUS.md` and its linked measured
report for publication and limits.

## TV playback completion chunk (2026-10-26)

`nuviozweb` `claude/phase-10-trunk`: debug 11 implements Instant, measured connection/re-test
(N1-N3), coordinated next-episode transitions (P12), post-attach source probes and duration
plausibility (P16). All three modes are selectable; imported Instant now becomes active without
rewriting it. PC checks: 457 tests, real measured transfer/video/failover and remote navigation,
countdown cancellation and next-episode first-frame coverage. Canonical TV cells and patch surface
updated. No Kotlin code changed. The maintainer reports no new TV testing and explicitly asks for
spaced, combined hardware chunks; this work and debug 10's restyle remain TV-pending. See
`nuviozweb/STATUS.md` for the package, precise limits and next test chunk.

## TV first-launch setup (2026-10-25)

`nuviozweb` `claude/phase-10-trunk`: Stage 2 step 3.3 implements the standalone per-profile,
device-local mode selector and explicit one-time Mobile/Desktop import of compatible playback/language
preferences. Instant is visible but unavailable; imported Instant remains stored and uses Streamlined
until enabled. Existing TV settings, picture/hardware values and other families are preserved.
Browser automation covers actual stores, remote keys, import exclusion, safe-area fit, Back and
once-only completion. P8 and PATCH-SURFACE updated; no Kotlin code changed. Debug 9 and the physical
checkpoint are detailed in `nuviozweb/STATUS.md`.

## TV playback source-screen continuation (2026-10-25)

`nuviozweb` `claude/phase-10-trunk`: Stage 2 step 3.2 wires Streamlined's quality sheet,
persistent loading host, capped fallback chain, progress watchdog and bounded in-player source list.
394 tests pass; browser checks include an actual dead URL falling back to a working video in 20.1 s.
Canonical TV cells and PATCH-SURFACE now match this step. No Kotlin code changed. TV verification,
debug publication, remaining P12/P16 work and next step 3.3 are detailed in `nuviozweb/STATUS.md`.

## Social V2 shipped (2026-10-24)

Published on the maintainer's word, from the release branches above (both now contained in `main` / `Dev`):
- **Mobile `0.6.2-z1+130`** (GitHub Latest, 22:41 UTC): four Android APKs, the unsigned iOS IPA, checksums and
  the setup scripts. The release bot then committed the direct-install entry (`056ac8668`) and the sideload
  `source.json` (`01e7e7f15`) to `main`, so iPhone users are offered the update.
- **Desktop `0.1.31-alpha-z1+134`** (GitHub Latest, 20:58 UTC): Windows MSI and both unsigned macOS DMGs, with
  checksums. The release needed one fix found at the verifier, `ced373783` (ship `nuvio_engine.dll` in the
  Windows app-resources, drop the dead TorrServer copy); recorded in `nuvio-z/Docs/PATCH-SURFACE.md`.
- Both release pages carry the text generated from What's New; the maintainer may swap in their own wording.
- The promo still's harness is on desktop branch `claude/social-v2-promo-d5` (pushed; not for `Dev`).

Social V2 is closed. The next work is **Phase 10, the TV / web port** (`Nuvio Z/PLAN-phase-10-tv-web-port.md`,
repo `nuviozweb`).

## Social V2 stable release (2026-10-24): mobile 0.6.2-z1 / desktop 0.1.31-alpha-z1

Maintainer go-ahead after the 134/115 retest and a confirmed update over 132/113 (no device pop-up).
What's New seq 5 gained Friend profiles + Choose who sees what you watch (features), Set up each device
(improvement) and the second-device setup fix (maintainer's picks; mobile `4ea33c4b9`, desktop `aca1efc5c`).
Release branches: mobile `release/0.6.2-z1` = `claude/social-v2` + `main` (installer split; docs conflicts kept
the Social V2 side hunk by hunk, `.gitignore` keeps both blocks), desktop `release/0.1.31-alpha-z1` =
`claude/social-v2-design` + `Dev` (two docs commits, clean). The bump is the last commit: mobile 0.6.2-z1 build
129 serial 130, desktop 0.1.31-alpha-z1 code 48 serial 134, ship date 2026-10-24 on all three platforms of seq 5
(a later publish date must be folded INTO the bump commits - see `Docs/RELEASES.md`). Then push to `main` / `Dev`,
dry-run both, publish only on the maintainer's word. The maintainer writes the GitHub release notes.

## Finishing setup cancelled its own upload (2026-10-24, debug 134 / 115)

Maintainer's first Device Setup round on 133/114 (new profile made on desktop, then opened on the phone):
"New settings available" followed a whole Initial Setup, and the phone ran **Initial Setup** instead of
Device Setup's Welcome back. One cause, from the desktop Debug log at 18:07:32:
`pushCurrentProfileToRemote() - FAILED ... CancellationException: rememberCoroutineScope left the composition`.
`SetupWizardScreen.complete()` writes the revision (which drops a gating run's gate at the next frame and
disposes the wizard), then pushed on the wizard's own scope and deferred `onFinished` until the push
settled (Codex `f89098227`, 2026-09-30). The push was cancelled and `onFinished` never ran, so the debug
offer was never marked answered; the server kept a mid-setup desktop blob (revision 0), so the phone's
`CrossFamilySettingsImport` found nothing importable; and Home's full pull re-applied that blob over the
wizard's last steps on desktop.
**Fix (shared, byte-identical):** the push runs on a process-lifetime `setupUploadScope`, launched before
`onFinished`, which now runs at once. Desktop `2e5951249`, mobile cherry-pick `f6639d151`.
Verified: desktop setup + sync tests **272/272** (`build/setup-complete-fix.log`); mobile
`:androidApp:compileFullDebugKotlin` + setup/sync host tests **226/226** (`build/setup-complete-fix-mobile.log`).
No UI regression test: the gate teardown needs the real repositories.
Also clarified to the maintainer: Initial Setup *ends with* the device steps (no separate Device Setup
after it); "This computer" is skipped when the machine already answered it.
**Retest needs a brand-new profile**: the 133 test profile now has a mobile blob, so it can never arrive
from desktop again. Untested so far: update over 132/113, "Not now", per-device quality (items 1, 4, 5).
Published: desktop 134 (run 40107250703). Mobile 115 (run 40107962513).
**Maintainer retest on 134/115: all passed** (new desktop profile -> no offer after Initial Setup; phone
opened Device Setup on Welcome back). The phone's later "New settings available" is the debug-only re-offer
(a Device run does not answer it). Welcome back reworded at the maintainer's pick (option B + names Device
Setup, no repeated subtitle): desktop `75baa9f1e`, mobile `428b00fab`; debug 135 (run 40112172449) / 116
(run 40112230473; an earlier 116 run was cancelled because it lacked the copy commit).

## Device Setup redesign (2026-10-24, debug 133 / 114)

Maintainer request after debug 132/113: Device Setup becomes a setup type of its own - a **fixed** set of
steps per platform family, once per profile per device, offered by a "First time on this device" pop-up
(*Set up (recommended)* / *Not now*). Plan and as-built notes: `Nuvio Z/PLAN-device-setup.md`; ledger W13.
- **Steps** (each an Advanced Setup panel narrowed by `deviceSetupControls`, no page of its own - the
  maintainer's "routes, not pages" rule): mobile picture (+ metered cap in Instant), downloads (mobile data,
  at once), navigation, player touch, notifications (episode alerts + the phone's Social alerts); desktop
  picture, navigation, notifications (pop-ups), **This computer** (close, Start with Windows, Discord,
  interface size). Machine-wide questions only while the machine revision (now **11**, both platforms) is owed.
- **Order:** What's New -> device pop-up -> (next launch) "New settings available". Initial Setup ends with
  the device steps; an arrival is still a gating Device run opening on Welcome back. Settings -> Setup &
  About -> *Set up this device / computer* runs it on demand; leaving it early counts as "Not now".
- **Per device:** once set up for a profile, pulls skip its navigation, quality/HDR/metered cap, player touch
  and episode alerts (`core/sync/DeviceOwnedSettings.kt`); pushes continue and seed new devices.
- **Seeding:** first launch marks an installation that predates this (revision 1-10, or none with cached
  profiles) as legacy - every profile counts as set up. A fresh install writes revision 0.
- The download step's old "alerts on this phone" row is gone (the notifications step covers it).
Commits: desktop shared `12a0f27ca` + desktop-only `d5f9b1309`; mobile cherry-pick `f0257b590` + mobile-only
(phone alerts area, Settings row, strings, docs). All 15 shared files byte-identical (CRLF-stripped).
Verified: desktop setup / sync / storage / What's New tests + renders **328** with 2 failures fixed and
rerun green (116/116 for the two model suites + sync filter); mobile host tests (setup, sync, storage,
social, What's New) **457/457**; `:androidApp:compileFullDebugKotlin` exit 0. Renders inspected: the
pop-up (420/1280), desktop Notifications and This computer, phone Notifications and Instant picture.
**Not device-tested.** Phone checklist: fresh install (Initial Setup ends with device steps, no pop-up);
update over 113 (no pop-up, nothing re-asked); second profile (pop-up; no machine questions); "Not now";
Settings row; change quality on one device and confirm another device of the same family keeps its own.
A low-memory reap killed one test run mid-way (no failure); leftover daemons were stopped before rerunning.

Published: desktop [133](https://github.com/Zokaper/NuvioZDesktop/releases/tag/debug-v0.1.26-alpha-z2.133) (run 40099445746, tag at `18b057faf`; MSI + arm64 DMG) and mobile [114](https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.5.4-z3.114) (run 40099447644; APK + unsigned IPA + checksums + SideStore feed). Every job succeeded.

## Debug 132/113 feedback: banner, Discord in New settings, debug re-offer (2026-10-24)

Maintainer results on desktop 132 / mobile 113: items 1-10 of the test list passed, including iOS
Watch Together host loss. Changes from the feedback, in both repos (shared files byte-identical):
- **Friend profile banner**: lighter shade (phones 0.2 at the top, desktop 0.4 for the tab bar), and
  the backdrop now dissolves into the page under the name. The banner is clipped: the artwork
  placeholder's glow drew past its bounds and showed as a green haze under the name.
- **Discord Rich Presence** (inherited from upstream NuvioDesktop PR #369 in August) is now in
  Advanced Setup's desktop area, renamed **Startup & tray -> This computer**. That area is already in
  `advancedSetupAreasChangedIn(11)`, so "New settings available -> Yes" offers it.
- **Debug builds re-offer "New settings available"** once per profile per debug build
  (`SetupProfileFlags.debugSettingsOfferAnswered`). Yes reviews this release's areas; a finished
  Initial Setup counts as answered. Stable builds are unchanged.
Verified: desktop setup + What's New tests and the profile / This computer renders **248/248**
(`nuviozdesktop/build/device-discord-tests.log`); mobile `:androidApp:compileFullDebugKotlin` exit 0.
Not yet in a debug build. **Next:** `Nuvio Z/PLAN-device-setup.md` (Device Setup as a fixed,
per-profile-per-device setup type behind a pop-up; agreed, not started). Discord join is parked there.

## Friend profile and audience privacy continuation (2026-10-24)

Resumed desktop `078bffea5` after the previous session stopped. Both branches now carry the full
profile page, month history, three audience settings with separately remembered lists, and the
HTTPS banner dialog, reachable from Social settings. Saves show failures and prevent duplicate
submission; audience mutations serialize and cannot publish across profile changes; cached state
restores audiences; failed history loads have Retry. Narrow desktop Now cards preserve their titles.
Mobile: strings `d41da3433`, original port `d06bb8e03`, wiring/recovery `352e64257`, card layout
`6b6826b54`. Desktop counterparts `c9d340ff4`, `44a74ca04`; new render/recovery coverage `137408500`.
All eight changed shared production files and the Social V2 strings block match across repos.
Final local verification passes: desktop Social tests + real page renders **184/184** (22 suites,
zero failures/errors/skips, Gradle exit 0; `build/profile-audience-final.log`), Android Social host
tests **179/179** and `assembleFullDebug` (Gradle exit 0; `build/profile-audience-mobile-final.log`),
and nine pure groups **1,088/1,088**. Renders inspected at 320/411 px phones and 1140/1920 desktop,
including both phone tabs and audience pages. Desktop debug **132** is published (MSI + arm64 DMG, nonempty with SHA-256 digests verified);
mobile **113** is published (APK + unsigned IPA + checksums + debug feed, all nonempty with
SHA-256 digests verified).
Hot Reload semantic smoke passed: the gear exposes all three audience rows and the banner; the
Watching Now page opens its four choices, the friend picker selects and cancels without saving,
the banner opens/cancels, and the profile loads real month history/together stats and switches to
You two at phone width, with no UI exception. MCP screenshots were black; visual QA used the
production render harness PNGs. The temporary source app was closed after verification.
No new installed-device testing is claimed. Backend `8164eaf` / migration
`202610240001` was already deployed by the previous session (551/551 pgTAP); this continuation
makes no backend changes. S13/S14 record the new scope in `Docs/Z-FEATURES.md`.

Debug workflows: [desktop 132](https://github.com/Zokaper/NuvioZDesktop/actions/runs/40050520980)
at `847da5a26` (pre-created exact tag), [mobile 113](https://github.com/Zokaper/nuvio-z/actions/runs/40050524988)
at `2527ace71`. Both workflows and every package/publication job succeeded.
Desktop release: https://github.com/Zokaper/NuvioZDesktop/releases/tag/debug-v0.1.26-alpha-z2.132
Mobile release: https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.5.4-z3.113
The full Android CI run `40049174316` is green. Full Linux desktop CI `40049154239` is still running
(after 27 minutes installing Linux media dependencies); its clean Windows MSI job is green.
The local counts above are focused Social checks, not a claim that the full desktop suite was rerun.

## Regional My language switched subtitles off (2026-10-23, debug 112 / 131)

The maintainer's first check on 111: Attack on Titan S1E1 (Japanese audio, one `eng` "[ASS]" track,
on by default) played with **no subtitles**. Reproduced over adb with a live logcat (logd had pruned
the first run): `subtitle_pick chosen=none applied=true pref=en-sa/null`. Profile 2 ("debug") had
`my_language` **"en-sa"**, which the settings label shows as plain English. Upstream's subtitle matcher
keeps a region whole except pt-BR / es-419 / Chinese, so "en-sa" matched no English track.
Origin of "en-sa" is **unknown**: it was already in the legacy `preferred_audio_language_2` and the
migration copied it. Not the phone's locale (en-GB), not the laptop (Java en-US; desktop has profile 1
only, `en`); no picker can store it. Suspected but unproven: profile settings sync from a device with a
Saudi region (iOS reports `en-SA` in AppleLanguages).
**Fix (Z seam, no upstream file):** `pickerLanguage` in `TitleLanguagePlan.kt` drops the region from every
language the plan hands the pickers and the legacy fields, keeping pt / es / zh variants. Mobile
`8e37b9d70` + `250c0eac8`, desktop `df988fb7e` + `8fa059fd0` (cherry-picks). Verified on the phone with a
local APK: same episode, `pref=en`, `chosen=track:0 applied=true`. Tests: mobile language + player +
playback + settings + downloads host 1234 (0 failed, 6 skipped); desktop same packages 1247 with 3
failures, all in the known-flaky `DesktopDownloadQueueE2ETest` (no language code in it; rerun alone
pending at the time of writing). Debug **112** / **131** dispatched (`dc1844738` / `a57f62a9f`), carrying
this and the What's New event.
Side note: the mobile-data quality prompt ("asked once per network") came up again on the second run
after the reinstall; not investigated.

## Social V2: final check (2026-10-23)

The maintainer's retest on local MSI 129 + the 14:34 APK: dropped-host wording, new host at 1x and
invite delivery off the Social tab **pass** (the last "probably"). Debug **111** (mobile) and **130**
(desktop; 121-129 were local only) were dispatched from `01affc905` / `471123c24` for a final pass on CI
builds, which have the TMDB key. Still never retested: friend-watching notify default, the upgrade
path from stable (language migration + New settings offer), Android push delivery, and iOS Watch
Together after this week's fixes.
**Scope settled:** generic Inbox dismissal / Mark all read are dropped (opening the Inbox already marks
everything read); Start a party / Recommend from a friend's profile is not needed for this release.
**Not a bug, no fix wanted:** after quitting the desktop mid-playback a friend's Watching Now card
can linger until the server's 90 s heartbeat cutoff (the process ends before its clear is sent).
**What's New: done.** The maintainer approved the draft with its stale claims fixed (recommendations
have their own page, closed-app notifications are Android/Windows only, no "picks get it right"). It is
`changelog.json` seq 5, byte-identical in both repos (mobile `485314733`, desktop `2db631116`), hero
`social-v2-hero.jpg`, `review_settings` on Language, ships `unreleased`: mobile `0.6.2-z1` serial 130,
desktop `0.1.31-alpha-z1` serial 134. Validate/compare clean; whatsnew tests mobile 40/40, desktop 41/41.
Not in debug 111/130 (dispatched before it).
**Remaining before stable:** the final check on 111/130, then the version/serial bump to those values
(release dates set by the release commits), merge to `main`, publish on the maintainer's word.

## Social V2 What's New: one hero picture (2026-10-23)

The maintainer's call: **one hero picture per update**, with the details in a trailer for the Discord
announcement. Every entry is text, with the New features / Improvements / Bug fixes headings back
(fixes fold behind their count), and **no version line under the date** (the dialog subtitle has it).
Events in `changelog.json` take an optional `"image"` (bare file name in `files/whatsnew/`). Hero =
Social / Recommended / tray pop-ups cut by two diagonal slashes, from `promo/WhatsNewArtHarness`
(PNGs in `Nuvio Z/promo/renders/whatsnew/`). Entry wording: benefit-first, the maintainer writes the
final text. **Approved and on both repos:** the hero is the top of the dialog (edge to edge, fading into
it, title centred under it); New features heading amber; entries at full strength. Shipped asset
`files/whatsnew/social-v2-hero.jpg`; `check-changelog.py` knows `review_settings` and checks pictures
exist. Mobile `e7e931782`, desktop `bb93aba5a`..`5e1f9299b`; What's New files identical across repos;
whatsnew tests mobile 40/40, desktop 41/41; `:androidApp` compiles. **Next:** the maintainer's final
text -> the real Social V2 event in `changelog.json` (both repos, byte-identical) with
`"image": "social-v2-hero.jpg"` and `review_settings` on Language.

## Watch Together lobby / rejoin / leftover-party fixes (2026-10-22 to 10-23)

From the maintainer's desktop-host + phone-guest runs (phone logcat + server reads).
**2026-10-22** (desktop `cf5a74edd`, mobile `def329b08`, backend `048547c` deployed): a guest's
corrective seek waits for its player to be ready (rejoin lands in sync, confirmed by the maintainer);
the lobby calls `enterLobby` (it never had a caller); the host's stall watch skips lobby guests
(`partyMembersWatching`); a fresh start leaves any party the server still lists; server removes
members silent for 2 min and the reaper is scheduled every minute.
**2026-10-23:** the maintainer retested debug 123: the backed-out phone read **Playing** on the host and
**Ready** on itself. The phone log showed the lobby report succeeding at 00:06:42.6. The player was
still in its exit transition, and its `registerPlayback` effect (keyed on `positionMs`) re-registered on
the next tick. `LobbyEntered` had moved the phase off ActivePlayer, so that tick counted as a new
attach and published "player" over the lobby report. The server held "player" from then on.
Fix: `lobbyLocationWaitsForPlayer` — while the party's own player is attached, the lobby's report waits and
is sent from `Unregister` when that player detaches. The lobby is now a `DisposableEffect`
(`leaveLobby` on dispose, so a cancelled back gesture sends nothing). A lobby over unrelated
playback still reports at once.
**Language, same run:** the joining phone played a Russian dub of The Prestige (Russian default track,
English "Original" 9th). Cause: **local builds have no `TMDB_API_KEY`** (CI secrets only), so every TMDB
call 401'd and the title's origin was unknown. The old rule was "unknown origin -> file default track".
The maintainer chose **unknown origin -> my language, then the fallback** (`resolveTitleLanguagePlan`); the
group is still decided by what plays. Z-FEATURES C25 and `PLAN-language-and-whats-new.md` updated.
Evidence: mobile host tests (watchparty, core.language, player) 843/843, APK installed on the phone;
desktop same packages 784/784, local MSI **125** (124 superseded, never installed). Mobile `8331de024`,
`ee0203c17`; desktop `077542740`, `f93de7775`, `1d716972c`. Maintainer retest on 125: lobby status,
language fallback and reopen-with-no-party **pass**.
**Then (same day):**
- **Swipe-away left the phone Away on the host.** Samsung keeps a swiped app's process cached, so it kept
  heartbeating the party, and the reopen ran in the same process (the once-per-process check never fired).
  `MainActivity` now sends `appClosed` on a finishing, non-rotation destroy: leave, and a host hands over.
  A fresh `onCreate` sends `appOpened`: leave anything held, and re-run the server leftover check.
  Mobile `e570f68f6`, desktop `f0a4af8b9` (shared part only; desktop has no Android hooks).
- **Pop-up click raises the desktop window** over another app: always-on-top blip + `SetForegroundWindow`
  (JNA, `DesktopWindowForeground`). Desktop `7c1c3dd67`.
- **Friends starting to watch notify by default** (maintainer's call). App `SocialFriendPrefs` default on
  (mobile `8f6b0d354`, desktop `7a52d34d4`). Backend `202610230001_friend_watching_default_on`
  (`8d125fd`) **deployed 2026-10-23 on the maintainer's OK**; verified live (column default true,
  trigger walks friendships). The local pgTAP suite passes 516/516.
- **Retest on 126:** swipe-away (from the player), reopen, and pop-up raise (outside the player) pass;
  dead host hands over. Three follow-ups, built:
  - **Lobby swipe-away was left only at the next launch.** With no service, Samsung killed the process
    ("remove task") before any app code ran. `WatchPartyTaskRemovalService` now runs while a live party
    is held: not foreground, and `onTaskRemoved` -> `appClosed(onDone)`. Mobile `ee40f5aab`.
  - **A guest showed "Reconnecting…" while the host was dead.** New `HostOffline` status row
    ("<host> lost connection · waiting for them"). Mobile `3d0cf840d`, desktop `967275320`.
  - **A pop-up click during playback didn't raise the window.** It now raises it without navigating.
    Desktop `b10cac316`.
  - **Decided 2026-10-23: host handover stays at 60 s.** The server shows a silent host Offline at 20 s but
    hands the role over at 60 s (`party_transfer_stale_host`). The maintainer chose to keep 60 s; do not re-propose 20 s.
  Evidence: mobile watch party + player 810/810 (APK installed 2026-10-23, debug `0.5.4-z3.110`);
  desktop watch party + tray + social + player 969/969, local MSI **127**.
  **Retest on 127 + that APK** (maintainer, 2026-10-23): lobby swipe-away and pop-up during playback
  **pass**. **Dropped host FAILS:** the phone still said "Reconnecting", never "<host> lost connection".
  Server side is fine: party `5e1a17a4`, host `d339` last seen 08:26:52Z, the phone became host before
  08:28:24Z, and `party_heartbeat` marks a host silent for 20 s `connected=false` in the guest's snapshot.
  **Reproduced with the phone on USB (party `f149124c`, 13:38-13:40 local).** The maintainer saw the
  player line say "<host> lost connection" (HostOffline worked) while the open panel's chip said
  "Reconnecting…", and after the handover the player line said "Reconnecting to the party…". Log
  timeline: last realtime message from the host 13:38:50.99; snapshot `host:disconnected` 13:39:07.1,
  status `HostOffline` 13:39:08.0; `health-stale receiveAgeMs=20462` -> realtime `Live->Degraded`
  13:39:11.45 (chip Reconnecting 3 s later); phone made host 13:39:49.0, status `Reconnecting` 13:39:49.9
  and it stayed. Socket heartbeats were acked (~150 ms) and every poll succeeded throughout.
  **Cause (proven):** the transport's health monitor calls realtime Degraded after 20 s with no message
  from another member, so in a party where nobody else is connected, silence reads as the viewer's own
  connection. **Fix:** `partyHasNobodyToHearFrom` keeps Degraded/unverified from reading as reconnecting
  in the panel chip (`partyConnectionChip`) and the status line (`partyRealtimeReadsReconnecting`);
  Connecting still says Reconnecting, a failed poll still says Offline. The lobby was not changed (it
  says "Following the party every few seconds", which is true). Mobile `726a35cc7`, desktop `6748b8122`.
  Evidence: mobile watch party + player host tests 811 (0 failed, 6 skipped), APK installed on the phone
  2026-10-23 13:55 (still named `0.5.4-z3.110`); desktop watch party + player 752/752, local MSI **128**.
  **Found in the same log, then fixed (maintainer: "fix both"):**
  - **The guest's drift nudge outlived the host.** Its last drift correction (13:38:50.99, driftMs=-5046)
    set speed 0.9. Corrections run only when a tick arrives, so nothing undid it, and the phone played at
    0.9x for the whole minute. On handover the generation key changed (authority epoch); the old
    generation's dispose cleared `partyNominalSpeedDuringCorrection` and left the engine at 0.9, so the new
    host published `speed=0.9` as the party's speed. Fix: a watchdog in the guest loop puts the nominal rate
    back once no tick has come for `WatchPartyTickStaleMs` (`partyOrphanedNudgeSpeed`, log line
    `drift nudge orphaned`), and the generation dispose restores the rate before forgetting it.
  - **Invite missed until the Social tab was opened.** The phone was in the foreground. The invite row was
    created 13:37:16.8 (server), inside the phone's socket outage (heartbeat timeout 13:37:10.6,
    reconnected 13:37:18.3), so its broadcast was lost. The channel re-subscribed, and nothing re-fetched:
    the keep-alive fetches by hand only when the channel is *not* subscribed at its 60 s tick. (Earlier, at
    13:36:44, the rejoin after unfreezing was refused with `Token has expired 4212 seconds ago`; it
    recovered on its own.) Fix: `SocialChannelLiveness` in the keeper fetches by hand whenever the socket
    and the channel are back after either was down (log `social channel back: refreshing by hand`).
  Mobile `9190ff1de` (speed), `cef424a99` (social); desktop `82b16e0ad`, `8facc70f3`. Evidence: mobile
  watch party + player + social host tests 978 (0 failed, 6 skipped), APK installed on the phone 14:34;
  desktop watch party + player + social + tray 972/972, local MSI **129** (128 superseded).
  **Retest on 129 + that APK:** the dropped-host wording above; the new host's speed reads 1x after the
  handover (and the phone log has `drift nudge orphaned` about 4 s after the kill if a nudge was running);
  an invite reaches the phone without opening the Social tab.
- Subtitles on The Prestige were not a bug: the phone's "Titles in my language" is Forced and the file
  has no forced track.
Evidence: mobile social + watch party host tests 607/607 (APK installed); desktop watch party + tray +
language 485/485 and social 197/197; local MSI **126**. Swipe-away and pop-up raise
**pass** (126, then the follow-ups on 127); dead-host wording still fails. **Not yet retested:** notify default (deployed).

## Social V2 QA pass (2026-10-22)

The maintainer tested desktop debug 117 + mobile 108 (checklist steps 1-9 pass; Watch Together
desktop<->phone retest pending on the new builds) and asked for these changes, all built:

- **Pickers:** Recommend and Watch Together invite share `SocialPickerFrame` - header and button
  fixed, friend list capped (~7 rows) and scrolling, dialog 48dp off the window edges.
- **Recommended to you** left the Inbox: a thumbs-up header button (count, dot while any are new)
  opens its own page in the big-card style (maintainer's pick). The Inbox badge and mark-read skip
  recommendations; pop-ups and Android pushes (routed by `kind`) open the page. The server's
  fallback push body still says "Open it in your Inbox" - changing it needs a backend deploy.
- **Language:** Advanced Setup's three Language panels have a preview (two moments of a scene;
  one alternating still on phones) and radio-list bodies. The first-run wizard's Language step is
  now those three panels as steps (`LanguageOwnTitles`, `LanguageOtherTitles`; old diagram removed).
- **Reviews:** What's New "Review new settings" and the "New settings available" offer open
  Advanced Setup on `advancedSetupAreasChangedSince(...)`, each area whole, closing after the last.
  The wizard Upgrade run is no longer opened by either.
- **Windows startup:** the first-close prompt offers "Start Nuvio Z with Windows (Recommended)",
  ticked; new THIS PC -> Startup & tray area in Advanced Setup (part of revision 11's review);
  close action / Start with Windows moved from Social settings to Settings -> Advanced -> Startup
  (`PlatformSettingsExtensions`, one line in upstream-owned `AdvancedSettingsPage.kt`).
- **Sample stills:** Breaking Bad season 1 instead of the finale; Narcos (English show with Spanish)
  and Squid Game for the language moments.

**Round 2 (debug 119 desktop / 110 mobile):** lobby shows outstanding invites as dashed INVITED
tiles; Language page 1 asks three questions; Startup & tray registers on every desktop (macOS has
the tray; Start with Windows hidden off Windows - round 1 had dropped the close setting on macOS).
**Fixed in desktop debug 120 (root cause found):** since debug 117 every desktop player sat on its
opening overlay over playing video with nothing clickable. The 0.1.31-alpha merge left two load-time
errors in the controls page, so controls.js never sent `controlsReady`: upstream party.js and
controls.js both declared top-level `partyPanel` (SyntaxError; ours is now `watchPartyPanel`), and
upstream `applyTheme` calls `setColors` on Z's opening-indicator stub. Found by loading controls.html
in headless Edge; new tests in `NativePlayerControlsPageTest`. The round-2 overlay guard and
`PlayerPage` logging stay. Mobile unaffected (no player page).
"Review new settings" is untestable until the release's What's New event exists.

Evidence: desktop focused packages (social, setup, settings, What's New, tray, watch party)
919/919; mobile Android compile + the same packages 828/828. Full suites not rerun.
Desktop `ddc31c078`, `ca7f07e53`, debug prep `2efeaa5a7`; mobile cherry-picks `4ff9e5f7b`,
`4683dcf2c`, push routing + debug prep on top. Next: maintainer retest, then What's New copy and
renders (maintainer writes the notes), then stable; TV port after that.

## Upstream sync complete (2026-10-21)

Both named bases are merged: mobile **0.6.2-beta** and desktop **0.1.31-alpha**,
zero commits behind those tags. Mobile language/What's New and Advanced Setup Language are complete.
Maintainer confirms keeping Z Watch Together for its Social integration; upstream Party UI stays
gated and exposing both is not planned (2026-10-21).
Final desktop CI [39609270820](https://github.com/Zokaper/NuvioZDesktop/actions/runs/39609270820)
at `cd4bf21ed` passes: **3,871 passed, 0 failed, 3 existing headless GUI skips** (3,874 total),
plus clean Windows MSI and global changelog jobs. Native Linux compilation/frame-copy checks pass.
Evidence: desktop `build/upstream-linux-final-green.log`; full test execution finished in 16m52s.
Phone-scale, render-thread, portable path-fixture and native-buffer/JVM-lifetime fixes are verified;
all production UI render and real download-fault tests remain enabled. Earlier CI blockers are resolved.

Mobile Android full compilation/host tests **3,828/3,828**, pure checks **1,090/1,090**,
Android/iOS framework/Xcode/Swift lifecycle CI and debug **108** publication pass at `e5d618e81`.
Desktop pure checks **1,080/1,080** and local full suite (3,873 passed, one ignored) pass.
Desktop debug **117** at `b758afaf8` is published (39602019489): Windows x64 MSI and macOS arm64
DMG, with Mac architecture/dependency/mounted-launch checks and GitHub SHA-256 digests.
Subsequent desktop changes are tests/CI/docs only; debug 116 remains an unpublished tag.
TV/web is unchanged and passes **184/184** Node checks. This sync performs no backend deployment.

Social V2 is implemented, including its earlier deployed backend, but **not stable-released**.
Maintainer confirms no new installed-device testing: retain existing acceptance limits, especially
iOS Watch Together Home/lock/return/rejoin. Final maintainer notes/artwork, the actual Social V2
global changelog event with `review_settings`, trunk merges and final version/serial bumps remain
before explicitly requested stable publication. The current changelogs match (four existing events).
Full scope, optional gaps and acceptance checklist: `Docs/SOCIAL-V2-RELEASE-INVENTORY.md`.
Sync decisions and earlier diagnostic history: `Docs/UPSTREAM-SYNC-2026-10-20.md`.
Earlier in-progress entries below are historical and do not override this checkpoint.

## Historical checkpoint: upstream integration (2026-10-20)

Both named tags are merged into the active Social V2 branches: mobile **0.6.2-beta**
(`1cfae0fe7`, merge `8dff1c90a`) and desktop **0.1.31-alpha** (`e808a584e`, merge
`74415dd0b`). Decisions/new inherited capabilities: `Docs/UPSTREAM-SYNC-2026-10-20.md`.
Regenerated patch surface: `Docs/PATCH-SURFACE-2026-10-20.md` (363 mobile / 282 desktop;
zero behind the named tags). Shared changes moved by cherry-pick; no backend deployment.

Post-sync mobile Android full compilation and **3,828 host tests** pass, zero
failures/errors/skips; all nine mobile pure groups pass **1,090** checks. New inherited
autosync/server stores are account-scoped and autosync memory resets on account wipe.
Swift media-cache/executor/lifecycle regression passes in iOS CI; full iOS compile is running.
Desktop compiles and its full suite is running, including the real download fault harness.
The old Linux native frame-copy construction blocker is fixed by installing runtime plugins;
the following Linux bridge build exposed missing mpv/WebKit/GTK development packages, now
added to CI. Windows CI/debug MSI is needed to prove new C++ (local cached DLL is older).

Language/What's New mobile port and Advanced Setup Language are complete. Pre-sync evidence:
Android full compile + 575 focused host checks; desktop 111 focused checks and inspected
360/420/1280 dp Language panels; standalone language/setup/What's New 183 checks.
Maintainer reports **no additional installed-build testing**. Keep hardware acceptance pending.
Keep Z Watch Together; duplicate official Party UI stays gated (maintainer confirmed 2026-10-21).
Keep mobile-only shuffle. iOS PiP, Android AutoSync/buffer/cache, media servers and stream
information arrive by inheritance. Final maintainer notes, artwork and release event remain open.
Earlier dated checkpoints below describe the work before this integration and are superseded.

## Mobile language/What's New port and Advanced Setup (2026-10-20)

Maintainer changed the order: finish the mobile port before resuming upstream sync.
The first upstream attempt was aborted so the port could land first. Named upstream tags
were then merged; the integration section above supersedes the earlier pending entries.
Mobile now carries the four shared desktop changes (language plan, storage/player/settings/wizard,
approved What's New cards and centered offer). Mobile shuffle sync and phone alerts are preserved;
desktop actuals/render harnesses were excluded. Advanced Setup adds a Language category with three
short pages, using the same settings sections and no image preview. The pure model decides controls.
Focused pure language/setup/What's New checks pass **183/183**. Pre-sync Android compile and
focused host selection passed **575/575**; desktop Language/Advanced Setup passed **111/111**.
The full pure runner passed its first 284-test group, then failed on pre-existing group-2 dependencies
(`DownloadItem`/`DownloadStatus` and `downloadSizeFigure` omitted from that compile); not a port result.
iOS compiler/installed builds and final maintainer notes/artwork remain pending.

## Upstream sync started (2026-10-20)

Targets: mobile `upstream/0.6.2-beta` (263 upstream commits), desktop
`upstream/0.1.31-alpha` (434). Preserve active Social V2 branches and existing
release/debug metadata. Maintainer reports **no additional installed-build testing**
since the language/What's New handoff. Previous acceptance limits remain open.

## Social V2 release inventory and artwork choices (2026-10-20)

[Working release inventory](Docs/SOCIAL-V2-RELEASE-INVENTORY.md) audits mobile against released
0.5.4-z3+129 and desktop against 0.1.26-alpha-z2+133 (latest stable tags checked through GitHub).
It lists F01-F11, smaller fixes, platform limits, render candidates, existing harnesses and open
work. It excludes the already-released iPhone installer/self-renewal and earlier performance work.
Current code overrides superseded plan sketches: iOS alerts are in-app/tab badge; generic Inbox
Dismiss/Mark all read and friend-profile Start party/Recommend are not wired. Maintainer copy,
artwork choices, mobile language port, Advanced Setup Language and release gates remain pending.
Social ledger S12 corrected to the implemented Unread/Read grouping. Documentation-only audit.

## Language settings rebuild + What's New rework (historical desktop checkpoint, superseded above)

**Handoff: `Nuvio Z/HANDOFF-language-and-whats-new.md`** (plan: `Nuvio Z/PLAN-language-and-whats-new.md`).
Folded into the Social V2 release. All code is on desktop `claude/social-v2-design`; **mobile
`claude/social-v2` has none of it yet** (port by cherry-pick, see the handoff, step 3). Replaces the four
language pickers + "Use Forced Subtitles" with a per-title model (my language / other languages, subtitles
Off / Forced / Full / SDH), wizard revision 11, a "New settings available" pop-up after What's New
(Upgrade runs no longer gate), What's New picture cards + platform tags (no "other devices" section).


**2026-10-20 design correction:** maintainer prefers the initial What's New mocks. Desktop now
puts illustrated features and improvements together as cards, smaller changes as text below,
with no category headings, and neutral folded fixes. Platform tags and Review settings stay.
The production render harness uses the original sample illustrations; release copy/art still
waits for the maintainer. Desktop's final focused selection passed **580/580**, zero failures,
errors or skips; full/viewport renders and live scrolling/fold/actions/420x900 resize verified.
Temporary preview source/artwork removed; mobile port and Advanced Setup panel still pending.
Desktop `STATUS.md` records the earlier native-player timing flake and exact verification scope.

**Offer follow-up (2026-10-20):** desktop pop-up now centers at a maximum of 460 dp; 131 focused
checks and live Yes/No/X/narrow-window checks pass. New PNGs are in timestamped folders under
`composeApp/build/language-settings-render/`. Desktop initial/upgrade Language page is implemented
(revision 11); Advanced Setup Language and the mobile port remain pending. The actual bundled
changelog has no Social V2 event or `review_settings` entry yet: release copy/artwork is still owed.
The prior branch CI failed in Linux native `frame_copy_test` before Kotlin tests; desktop STATUS
links the run and records the exact failure. This CI blocker is still open.

## Round after 106/114: invite count, Social pop-ups, subtitles, next-episode loading, silent sign-out (2026-10-19, unreleased)

Maintainer, on 106/114: the invite picker's button read `Invite %d`; clicking a Social pop-up with a details page
open switched the tab underneath and the page stayed on top until closed.

- **`social_party_invite_send`**: Compose resources only substitute positional args, so `%d` is printed literally.
  Now `%1$d` in both repos. The upstream `entity_browse_title_count*` strings (every locale) have the same bare `%d` -
  vanilla, left alone; candidate for `VANILLA-BUGS.md`.
- **Social pop-up navigation**: `SocialNavigation.pending` now calls `popToTabsRoot()` before `activateTab(Social)`
  (skipped under native navigation and while a `PlayerRoute` is on top). Desktop had no `popToTabsRoot`: it came
  with mobile's `6c424bf23` (Downloads toast fix) that never reached desktop, now cherry-picked there as well.
- Desktop navigation tests 12/12 fresh; mobile `compileFullDebugKotlin` green. Not yet in a Debug build.

Three feedback-board bugs, same round, every commit made on desktop and cherry-picked to mobile:

- **Wrong subtitles on entering the player** (none / another language / "Forced"). Not root-caused. Maintainer's
  settings: audio en, subtitles en, **Use Forced Subtitles on** (forced-only mode: a forced English track or
  nothing, by design), Prefer built-in on, Instant. Proven *not* the cause: per-show track memory (none stored on
  this machine). Hypothesis: mpv's own pick (its defaults: forced track matching audio, else the file's
  default-flagged track, else none - exactly the three symptoms) survives because the picker did not override it;
  `SubtitleAutoPickScenarioTest` (mobile host) shows the picker *does* override it with well-tagged tracks, so the
  real trigger is in real files' tags or timing. **Next step: read `subtitle_pick` (PlaybackStartup) lines** from
  a Debug build after a wrong pick - each records the track list (lang, forced, default, `:on`) and the decision.
  Fixed on the way: the per-show restore matched mpv's positional track id before language (next episode's
  release could restore another language) and ignored a remembered *non*-forced choice (restored the forced one).
- **Next episode loading screen**: band / copy-error / stall watchdog read `args.sourceFacts` and
  `args.playbackAttempt`, the launch's, forever; now `activeSourceFacts` / `activePlaybackAttempt`, set by every
  source switch. Backdrop was the episode's w500 still; now the show's backdrop, as on a first launch.
- **Silent sign-out**: a lost login (no stored session at launch, refused refresh) ran on cached profiles looking
  signed in. AppGate now raises a 10 s toast with Sign in, and Account shows Sign In instead of Sign Out while
  signed out. Sign in uses a new `SignInNavigation` request answered by AppGate (clears profiles in memory only);
  Sign Out was the old way there and wipes account data. The Oct 18 realtime `InvalidJWTToken` give-ups were a
  pre-109 build; none since.
- Verified: desktop player+playback 660/660, mobile player+playback host 717/717 (fresh), both compile. **Not
  verified on a device:** the toast, the Account button, and a next-episode loading screen.

## Push dropped until Social loaded; duplicate invite notices; invite picker (2026-10-19, Debug mobile 106 / desktop 114)

Maintainer, after the first Android push on a phone: it came only after opening the app and the Social tab; and an
invite showed as the pop-up **and** the old bottom prompt.

- **Push** (mobile only, `ebe9dda17`): every Social activation starts with no capabilities, and `SocialPush` read
  that as signed out, removing the remembered profile, so `onMessage` dropped each push as "not for this profile"
  until Social finished loading (a late session: until the Social tab ran `recoverIfStale`). Production showed it:
  pushes sent 11:04 / 12:25 / 12:26:05 (`sent:1`), the phone re-registered at 12:26:23. Now a pure
  `socialPushStep` forgets only on a real sign-out, Social off, or another profile (`SocialPushStepTest` 6/6).
- **Old prompt removed** (both repos, mobile `b8376d6a1`, desktop `e38b2876e`): the V1 `NuvioFloatingPrompt` for
  Social notices in `MainAppContent`; the pop-ups / phone banners own them.
- **Invite picker** (maintainer picked C, "don't change the current invite button"): `PartyInvitePicker` (shared,
  desktop `ba6ed5828` -> mobile `76cc990c0`) - search past 8 friends, watching now first (`partyInviteWatching`), check
  circles up to the free slots, "Invite N friends"; Sent keeps its cross, Declined its cooldown. Opened by the unchanged
  lobby Invite tile / "Invite a friend" row (dialog on wide, sheet on phones; the lobby now tracks Sending / Sent /
  Declined like the player), the phone player's "+ Invite friends" (mobile `d0f4a16ab`, a dialog) and the desktop
  player's "+ Invite friends" (HTML picker over the video in `controls.js`, desktop `7842905a9`; keys stay inside it).
  The dialog's list takes what the window leaves, so a landscape phone keeps the button (`shipped-picker-*` renders in
  `PartyInviteListHarness`). Tests: desktop 922/922 (Social, Watch Together, player), mobile host 950 (6 skipped),
  Android compiles. **Not seen on a device.**

## Social strings to resources (2026-10-19, Debug mobile 105 / desktop 113)

The Stage 1 string-resources sweep, held until the Recommended placement was picked.

- **Block**: `values/strings.xml` gains one appended block, `<!-- Nuvio Z: Social V2 strings (2026-10-19). -->`
  (141 strings, 5 plurals), **identical in both repos** - written by one script, so phone-only keys sit unused on
  desktop and the tray keys sit unused on mobile. Edit the block in both repos together.
- **Shared Kotlin** (desktop `fdff0b7bb` -> mobile): everything the Social screens draw directly - tab, Friends view,
  Inbox, join sheet, friend profile, invite dialog, recommendations (shelf, details line, picker, toasts), Home
  shelves, Watch Together dock, Social settings. Coroutine feedback uses `getString`. `socialRich` now takes a
  template (`%1$s recommends %2$s`) and emphasises its arguments, so translations can reorder them;
  `dockPresentation` became `@Composable`.
- **Per repo**: `DesktopSocialSettingsSections` (Pop-ups, In the background), `PhoneSocialAlertsSection` (Notifications).
- **Left as code, deliberately**: pure label builders that unit tests assert word for word, some compared by value
  (`socialStatusLabel() == "WATCH PARTY"`): `socialPeopleLabel`, relative times and activity buckets, status / sentence /
  meta, pop-up lines, join step notices, affordance labels, friend-request error mapping, `socialTogetherDuration`, the
  facts line, `phoneSocialAlertsDescription` actuals. Moving them means passing resolved strings in; a later pass.
- Renders unchanged (Inbox emphasis, plurals "1 party" / "3 parties"). Tests: desktop 319/319 (Social, Settings, Home,
  Tray), mobile host 277/277, Android compiles; iOS on CI.

## Inbox: Unread / Read (2026-10-19, Debug mobile 104 / desktop 112)

Maintainer on desktop 111: an invite that had just arrived ("Just now") sat under **Earlier**. "New" was a snapshot of what was
unread when the page opened, so anything arriving while it was open (or before its state caught up after a pop-up click) fell
into the other group. Now `splitInboxUnreadRead` snapshots what was already **read** at open; the groups are **Unread** and
**Read** (maintainer: "it should be about read/unread"), and the read marks are keyed on the unread ids, so a message arriving
while the page is open is marked read as well. `SocialInboxGroupingTest`. Shared, desktop `963cb345e` -> mobile.

## Recommended to you: Inbox, plus an opt-in Home shelf (2026-10-19, Debug mobile 103 / desktop 111)

Maintainer picked placement **D (the Inbox)** "then an option to display it on home as well as a shelf".

- **Inbox** (shared `SocialScreen.kt`): the A+ shelf leads the Inbox on every layout. A `recommendation` event is no
  longer also an Inbox card under it (the D render showed both); `recommendation_started` still is. The empty line
  shows only when the shelf is empty too.
- **Home**: Social settings -> Home -> **Show recommendations on Home**, **off by default** (the maintainer had called
  Home busy). `SocialFeaturePreferencesRepository.showRecommendedOnHome` (nullable stored, like the Friends switch),
  synced per profile by `SocialHomeSync` under `show_recommended_on_home`; each key is exported only once moved and a
  missing key leaves the device's value alone (older builds export the Friends key alone). `homeRecommendedSection`
  draws the A+ tiles at Home tile width under the Friends shelf, read from the live state so it does not depend on the
  Friends switch; long-press removes after the same confirm (`RecommendedDismissDialog`). `HomeScreen` is per repo
  (diverged), edited identically in both.
- **Deleted**: `RecommendedPlacement` / `LocalRecommendedPlacement`, the feed shelf, `SocialRecommendedRail`,
  `SocialRecommendedPage`, `SocialOverlay.ForYou` and the header's For you pill (`SocialCountPill` stays; Inbox uses it).
- Tests: `SocialHomeSyncTest` (defaults, export, restart, partial and full sync); `SocialRenderHarness.renderRecommendedToYou`
  (`build/social-render/recommended-{inbox,home}-{desktop,phone}.png`) replaces the placement renders; the Home
  contrast test now includes recommendation tiles.
- **Next: the string-resources sweep** (Social files are still hardcoded English; ~130 strings across `SocialScreen`,
  `SocialRecommendations`, `SocialSettingsPage` and smaller files; each repo's `strings.xml` by hand).

## Circle glyphs, Recommended-by colour, Start with Windows, placement candidates (2026-10-19, Debug mobile 102 / desktop 110)

Maintainer, on 100/108: avatar initials and the Inbox count sat low in their circles; the details page's
"Recommended to you by ..." headline was invisible (the black-text bug again); Start with Windows: build it;
update the ledger; do the Stage 1 cleanup; "Recommended to you" in the Social tab feels shoehorned - where should it go?

- **Circle glyphs** (shared, desktop `c78a468e4` -> mobile `71e323c53`): `SocialCircleGlyph` gives the glyph a line
  exactly its own size, centred (`LineHeightStyle` Center/Trim.Both). A bare `fontSize` kept the inherited line height,
  so an 18-20dp avatar's initial drew 1-2dp low. `SocialCircleGlyphHarness` measures the ink box: +2.13dp -> +0.13dp.
- **Recommended-by line**: `SocialRecommendedByContent` provides `onBackground` itself; the details page hosts it outside
  any Surface. The harness had provided the colour, which is why the render never showed it.
- **Placement candidates** (`RecommendedPlacement`, default `Feed` = what 100/108 ship): Rail (top of the Friends rail /
  phone Friends view), ForYou (a "For you N" pill beside Inbox opening its own page), Inbox (shelf at the top of the
  Inbox). Rendered by `SocialRenderHarness.renderRecommendedPlacements` (`build/social-render/placement-*`). **Pick
  pending**; delete the losers after. On phones the For you pill truncates the handle.
- **V1 cards removed** (Stage 1 cleanup): `SocialWatchingNowCard` and its compact body / join button / surface /
  artwork / label helpers, `socialGridItems`, `FriendActivityRow` + poster - nothing drew them in either repo. Sizes the
  feed metrics compute with, `watchingNowPeopleLabel` (a mobile test uses it) and `WatchingNowEmptyLine` stay.
  **String resources: not done** - wait for the placement pick, then sweep (each repo's `strings.xml` by hand).
- **Start with Windows** (desktop only, `0f2cec0ee`): Social settings -> In the background. The channel's own value
  under `HKCU\Software\Microsoft\Windows\CurrentVersion\Run` (named after the launcher), `reg.exe`, installed builds
  only, repointed at startup if the install moved. `--background` starts with no window; the player / WebView2 warm-up
  waits for the first show (`DesktopTrayController.startHidden`); `DesktopBackgroundStart` restores the session and
  activates Social for the **last profile used** (never a PIN profile; wider than the gate's remember-last rule,
  because the maintainer's install has the picker on). A background launch while Nuvio runs exits quietly.
  Measured from source, signed in, Social live: **93 MB working set / 248 MB private** after 3 minutes, no WebView2.
  Uninstalling leaves the Run value behind (Windows skips a missing program).
- **Ledger** (`Docs/Z-FEATURES.md` revision 20): S12-S17 for the rest of Social V2, S11 updated, S1/S2/S5 iOS `yes`
  on the maintainer's iPhone test. Watch Together iOS cells stay `defer` until an iPhone party is reported.
- Production check 2026-10-19: Android push is deployed and live (`social_push_tokens`, `social-push` function v5,
  both vault secrets). `friend_watching` is never pushed (migration comment); an older line here implied otherwise.

Tests: desktop 662/662 (Social, tray, Watch Together, ZSession, details), mobile host 604/604, Android compiles.
**Not seen on hardware:** Start with Windows across a real sign-in; the glyph and colour fixes on a device.

## Social channel died after an hour idle (2026-10-18, Debug mobile 101 / desktop 109)

Maintainer: two pop-ups never came while Nuvio sat minimized; restoring the window brought both at once. The
desktop debug log (`nuvio-debug-20261018-170416-*`): pop-ups fine 17:05-17:46, then from 19:02
`realtime:social:<id>` refused with `InvalidJWTToken: Token has expired`, giving up and retrying until 21:23;
the 21:39 foreground sync refreshed and both friend requests popped. Cause: the Z client never auto-refreshes
(`alwaysAutoRefresh = false`, by design), `ZSessionBridge.ensureSession` renews only when someone calls it, an
idle app calls nothing, and even a renewal never reached the socket (`setAuth()` ran only when a channel opened).

- `ZSessionBridge.exchange` now calls `realtime.setAuth(accessToken)` after every install (Social and Watch
  Together channels both get renewed tokens).
- `SocialRepository.keepRealtime`: every 60s while the Social channel is open (inside the bridge's 2-minute
  renewal window) `ensureSession`; if the channel is not `SUBSCRIBED`, `refresh(false)` by hand - a dead socket
  now delays a pop-up by about a minute.

Tests: desktop 293/293 (Social, ZSession, Watch Together), mobile host 109/109. **Not yet seen over an idle hour.**

## Recommendations (2026-10-18, Debug mobile 100 / desktop 108)

Design in `Nuvio Z/PLAN-social-v2.md` ("Recommendations, settled 2026-10-18"); picks from `SocialRecommendHarness`:
picker B (face grid) on phones / A (list) on desktop, shelf A+, details line M1.

- **Shared** (`SocialRecommendations.kt`, desktop `9ea9f0a33` -> mobile): `SocialRecommendSheet`,
  `SocialRecommendedShelf` (Social tab, between Watching now and Recently watched; long-press removes),
  `SocialRecommendedByLine`, `recommendedToYou` grouping (`RecommendedToYouTest`), `LocalSocialRecommendAction` +
  `socialRecommendAction()` so each repo's `MetaDetailsScreen` / `DesktopDetailHero` adds Recommend to the three-dot
  row with no new parameters. Inbox kind `recommendation_started`; pop-up kind `Recommendation` with its own switch
  (desktop tray, phone Notifications). `SocialTitleArt` carries `releaseInfo` + `seasonCount` for the tile's facts.
- **Backend** (`nuvio-z-backend` `0d8ad73`, `202610180003_recommendations.sql`, pgTAP 499/499): Sent dedupe +
  `social_recommendation_sent_to`, recommendations exempt from the 60-day purge until dismissed and returned apart
  from the inbox's 100 (`social_get_state_v2` = deployed definition, inbox subquery only), and the started trigger
  (dismisses the card, tells the sender, never past share-Watching-Now or a hide, never pushed).
  **Deployed 2026-10-18** on the maintainer's go-ahead (live `social_get_state_v2` matched the copied definition by md5
  first; post-push smoke test on a real profile returned its inbox, friends and notices).

Tests: desktop 154/154 (Social, tray, details), mobile host 132/132; shipped shelf + line rendered at 320/411/1280.
The picker and the details wiring are not seen on a device yet.

## Android push (Stage 4), phone notification switches, iOS tab badge (2026-10-18, Debug mobile 99)

Maintainer: iOS Social has been tested on a device and works (the ledger's iOS `defer` cells lag).

- **Backend** (`nuvio-z-backend` `39ccb93`, `202610180002_social_push.sql`, function `social-push`; pgTAP
  485/485 locally). `social_push_tokens` + `social_register_push_token` / `unregister` (owner-checked, a
  token moves to whoever registered it last). Triggers on friend requests, party invites, join requests
  (insert, or renewed as pending) and inbox events (friend accepted, recommendation, friend watching) call
  `social_push()` -> `pg_net` -> the Edge Function, with a shared secret; it never raises. Vault secrets
  `social_push_url` / `social_push_secret` and function secret `SOCIAL_PUSH_SECRET` switch it on; without
  them it is silent. Keys match the banner ledger (`notice:<kind>:<id>`, `inbox:<id>`).
- **Android** (`SocialPush.android.kt`): registers the FCM token for the active Social profile while
  Notifications is on; drops pushes for another profile, a switched-off kind, or while Nuvio is in front;
  marks the banner seen; draws the notification with the title's art; tap -> friend requests or Inbox.
  Firebase from `androidApp/google-services.json` (gitignored; the maintainer's copy is on this machine)
  or `NUVIO_GOOGLE_SERVICES_JSON` (repo secret, set 2026-10-18), turned into the plugin's res values per
  variant in `androidApp/build.gradle.kts` - no Google Services plugin, so a build without it still works.
- **Phone switches** (`PhoneSocialAlerts`, per device): Settings -> Social -> Notifications, master + friend
  requests / parties / friends watching; gates banners, the in-player card and push.
- **iOS badge** (`NativeSocialBadge` -> `NativeTabIconStore.socialBadge`, `.badge` on both TabView
  variants). Compiled only by the Debug release workflow.
- Shared commit `26287270d` (push-token calls, `SocialPopupLedger.markSeen`) cherry-picked to desktop.

Tests: mobile host 300/300 (Social, settings, party, Watch Together), Android `compileFullDebugKotlin` ok,
res values checked per build type. **Not yet seen on a phone.**

## Join sheet art, phone in-player card, desktop pop-up queue (2026-10-18, Debug mobile 98 / desktop 107)

Maintainer's second round of 2026-10-18. Renders first (`SocialJoinSheetHarness`, desktop desktopTest; contact
sheets in `Nuvio Z/render-review/2026-10-18-social/`), picks: join sheet **B**, in-player card **A**.

- **Join sheet** (shared, desktop `5ca0259d6` -> mobile): backdrop full-bleed with who / title / episode on it,
  state chip and progress on its edges, Join + Details side by side. `SocialSheet(edgeToEdge = true)` at both
  doors (Social tab, Home Friends shelf); `SocialJoinSheetContent` takes `wide`.
- **Phone in-player card** (mobile only, `MobilePartyOverlays`): the compact `SocialPopupCard` itself, fed by
  the shared `SocialNotification.toSocialPopup()` / `SocialInboxEvent.toSocialPopup()` (extracted from
  `socialPopupCandidates`, unchanged; shared commit `3eca36981`). Buttons inside the card on a short surface
  (card's new `trailing` slot), under it otherwise. No Dismiss button: swipe up (`onDismissSocialCard`: a
  notice is marked read, a friend-watching card is cleared). The card's line now reads like the banners
  ("wants to be friends", "invited you to watch") rather than the old in-player sentences.
- **Desktop pop-ups** (desktop only): `SocialPopupQueue` (pure, `SocialPopupQueueTest` 4) - three on screen,
  the rest wait (a fourth used to push the oldest off, already marked seen); hover holds all and gives time back
  (min 3s); cards slide/fade in from the edge and out, the window follows the stack's measured height.
  **Not seen on a screen yet**: hover hold and the animation are untested outside unit tests.

Tests: desktop 164/164 (Social + tray), mobile host 162/162 (Social, party overlays, Watch Together).

## First 3-device round on 96/105; fixes in Debug mobile 97 / desktop 106 (2026-10-18)

Maintainer tested iOS + Android + desktop together. Five reports, five fixes:

- **Started-watching stopped arriving** (server). The trigger allowed one `friend_watching` per friend pair
  per 30 minutes, whatever was started: production showed `11cee346` start Obsession minutes after an Oak
  Street event and nothing written. **Deployed** `202610180001_friend_watching_rules.sql` (approved): the half
  hour now holds back only the same `content_id`. Backend `33506df` on `claude/social-v2-backend`, pgTAP 472/472.
- **Host told "X is watching" when X joined their party** (same migration): members of one live party
  (`left_at is null`, party not ended) never get each other's event; friends outside the party still do.
- **Guest backed out to the lobby: no way back, status "Ready"**. `PartyReadyTone.Lobby` / "In lobby" when
  the party is playing and the member's `client_location` is lobby (below resolving, so a member on the way in
  still reads Resolving source); `PartyLobbyModel.canRejoin` gives guests **Rejoin** on both action bars,
  calling the lobby's own `onStart` (retained launch, authoritative position). Desktop `controls.js/.css`
  know the `lobby` tone; mobile's panel shows unknown tones muted already. Render: `lobby-render/rejoin-*`.
- **Friends shelf info button** now drawn like `ContinueWatchingDetailsButton` (`SocialInfoDot`).
- **Watching Now reordered itself**: the server sorts by latest heartbeat. `stableWatchingNowOrder` keeps
  cards already on screen in place; new sessions lead.

Shared commit desktop `9877928e0` -> mobile `2725be123`; desktop-only `5af72db84`. Desktop 619/619 and
mobile host 630/630 (Social + Watch Together filters).

**Next (maintainer, 2026-10-18):** the Watching Now join sheet should put more emphasis on the title's art
(render candidates first); desktop pop-ups should hold while hovered and slide in/out.

## Social V2 rebuilt on the z3 trunks (2026-10-18, Debug mobile 96 / desktop 105)

Debug 92-95 came from the installer/self-signing line and carry no Social work, so the update channel was
offering builds without Social V2. `main` (0.5.4-z3, Installer 3, self-signing) is merged into
`claude/social-v2` (`117f9945d`) and desktop `Dev` into `claude/social-v2-design`; no product change beyond the
merge. The maintainer is re-testing Social from scratch on 96 / 105. Conflict calls: `AppUpdater` keeps
`newestChannelReleaseIndex` and passes the release body (self-signing markers); `SettingsPage` ends
Navigation, About, Downloads, KeepNuvioWorking (`ZSettingsHubTest` updated to the last four). Host tests for
settings + updater: 19/19.

## Social pop-ups shared; phone in-app banners (2026-10-17, Debug mobile 91 / desktop 104)

Maintainer: "we should have in-app notifications for mobile, esp iOS which can't have system notifications.
Have the banner mirror the ones on desktop, but smaller." Android system notifications (FCM, Stage 4) are
still not built; the server prerequisites (`FCM_SERVICE_ACCOUNT` secret, both `google-services.json`) are in hand.

- **Shared** (desktop `718f670a1`, cherry-picked here): `SocialPopups.kt` - `SocialPopupKind`, `SocialPopup`,
  `socialPopupCandidates` (pending actionable notices + unread friend-watching from friends with Notify on) and
  `SocialPopupLedger` (once per profile per device; first sight of a profile is history; loading / offline
  states ignored; older than the platform's freshness is marked seen silently). `SocialPopupCard.kt` - the
  desktop card moved to commonMain, plus `compact = true` (72dp, title and meta on one line, no NUVIO mark).
  `SocialStorage.load/savePopupSeen` keeps the ledger; desktop's actual reads the pop-up window's old
  `nuvio_social_popups` / `seen_<profile>` keys, so nothing re-pops after updating. `SocialPopupLedgerTest` (5).
- **Desktop** (`a6551e9d2`): `DesktopSocialPopups` uses the shared pieces (6h freshness, tray switches,
  fullscreen hold unchanged). Render harness `renderSocialPopupCards` draws both sizes.
- **Phone** (mobile only, `SocialBanners.kt` + `MainAppContent`): `SocialBannerHost` at TopCenter, z 21,
  under the status bar; up to 2, 6s each; tap = `SocialNavigation.open` (switches to Social and opens the
  place), swipe up = dismiss. Fed through `collectAsStateWithLifecycle`, so nothing is spent while the app is
  backgrounded; 30-minute freshness on return. On `PlayerRoute` it shows nothing but still marks seen (the
  player's own card covers it, including mobile 90's friend-watching card).
- **Not done:** no per-kind switches on the phone (desktop has them in the tray settings); iOS compile is only
  exercised by the Debug release workflow; nothing seen on a device yet.
- Z-FEATURES gains **S11 Social pop-ups**. The rest of Social V2 (inbox, per-friend switches, tray, invite
  outcomes) still has no ledger rows.

## Updater picked the wrong debug build (2026-10-17, Debug mobile 89 / desktop 101)

Maintainer on desktop Debug 99: Check for updates never found 100. GitHub's releases list is not in version
order - it returned debug 99, 98, 97 and only then 100 - and `getLatestChannelUpdate` took the first
eligible release, so 99 was offered to a 99 install and judged not newer. Both `AppUpdater.kt` copies now
take `newestChannelReleaseIndex` (highest by `VersionUtils.compareTags`: serial when both tags carry one,
version otherwise; ties keep GitHub's order). Tests in both `DebugChannelVersionTest`. **Installs on desktop
99/100 and mobile 88 or earlier still have the old picker**: they may need one manual install from the
release page before the updater is trustworthy again.

**Desktop 102: social pop-ups during playback.** A friend-started-watching event reached the maintainer's
desktop profile at 13:24:39 while a video was playing (13:22:53-13:25:32 in the debug log) and never
showed: with Nuvio in front, `DesktopSocialPopups` draws the card in-app, under the mpv surface and the
WebView2 controls. While the native surface is promoted (`PlayerEngine.desktop.kt` reports it), the cards
now use the pop-up window anchored to the top-right of Nuvio's window, and a click there only dismisses.
"In front" also accepts `window.isActive`, since focus inside the player's native children may read as
unfocused. Each pop now logs `(SocialPopups) popped <kinds> over the player | in the window | on the
desktop`, or `held` when another app is fullscreen. Not yet seen on screen.

**Desktop 103 supersedes that: pop-ups are always the corner window, like Steam** (maintainer's call). The
in-app copy and the over-the-player anchor are gone; a friend-started-watching card at 16:02:50 had popped
"in the window" and gone unnoticed. Nuvio in front now only decides that its own fullscreen never holds a
pop-up back; a click while a video is on screen still only dismisses. Log line: `(SocialPopups) popped
<kinds> (nuvio in front=…, video on screen=…)`.

**Mobile 90: friend-started-watching in the player.** Mobile had no surface for it but the Inbox. The
in-player social card (`MobilePartyOverlays`) now also says "Friend is watching Andor · S1 E2" for 7s,
buttonless, for unread events from friends with Notify on created since the player opened (less 60s
skew), each once, and only when no actionable card is showing (`inPlayerFriendWatchingEvent`, mobile
`PlayerScreenRuntimeUi` only). Still no pop-ups anywhere on mobile outside the player.

Desktop CI's "Desktop tests" job has been red on every push since 2026-10-16 at
`:composeMediaPlayer:buildNativeLinux` (`frame_copy_test`), before any Kotlin test runs; the MSI job and
the debug releases are green. Not investigated.

## Social V2: invite outcomes, request outcomes, activity names, phone join pill (2026-10-16/17, Debug mobile 88 / desktop 100)

Maintainer's report after Debug 87/99, four items. Shared commit `dc0ec4774` (desktop) cherry-picked as
`aca7376c4` (mobile); per-repo player commits on top.

- **Activity showed episode names and stills.** Production proof: Outer Banks S5 E7 stored with title
  "Bal des Sauvages" - `toEpisodeWatchedItem` puts the episode name and still in `WatchedItem`, and
  `SocialWatchedActivity` published them as-is. Fixed at both ends: rows display `displayTitle()` (the show's
  name from `SocialTitleArtStore` metadata, blank while pending) and `artwork()` uses the show backdrop only;
  new events publish the show name/poster from `MetaDetailsRepository.peek` with the episode name as
  `episode_title`. Existing rows are not backfilled (the display fix covers them). "N episodes · last SxEy"
  is now "Latest SxEy · N watched".
- **Join pill on phones** was a bare 44dp avatar (text appeared on hover only): `WatchTogetherDock` is always
  the full pill now (maintainer's pick), width capped by the window.
- **A declined join request said nothing while watching**: the dock is hidden over the player and the
  player mirrored only pending/accepted. The panel now shows declined/expired/stopped/failed with Ask again
  and ✕ (desktop `controls.*`, mobile `MobileWatchTogetherPanel`), and the status pill says it
  (`PartyStatusOutgoingOutcome`, rule 14).
- **"Invited ✓" forever** -> Sent with ✕ to cancel; an ignored invite stays Sent; Declined blocks re-invite for
  **5 minutes** (maintainer's pick), enforced by the server. Pure rule `partyInviteButton` in
  `WatchTogetherBridge.kt`. Backend `nuvio-z-backend` `da52135` (`202610160001_party_invite_outcomes.sql`:
  `party_invite_cooldown()`, cooldown in `party_invite_friend` - rebuilt from production's definition,
  `party_cancel_invite`, `sent_party_invites` in `social_get_state_v2`). pgTAP 467/467 locally.
  **DEPLOYED 2026-10-17** on the maintainer's approval (production `party_invite_friend` re-checked identical by
  md5 first; post-push: functions, grants, cooldown and state key verified). Published as Desktop debug 100 /
  mobile Debug 88. An older backend makes the client fall back to a local "Sent" with no ✕.
- **Verified:** desktop social + watch together + controls + status + tray 234/234 (JBR 25); mobile host
  204/204; Android compiles. Not seen on a device yet.
- **Android push (Stage 4) unblocked:** Firebase project `nuvio-z` exists; `FCM_SERVICE_ACCOUNT` is set as a
  Supabase secret on `pzbpghmmordvzcfbayoh`. The maintainer's `google-services.json` (both
  `com.nuvio.app.z` and `.debug`) is not committed - the repo is public; CI should get it from a secret.

## Social V2 backend DEPLOYED; single-instance desktop; shelf time chip (2026-10-16, Debug mobile 87 / desktop 99)

- **Backend deployed to `pzbpghmmordvzcfbayoh`** on the maintainer's go-ahead: `202610050001_social_v2.sql` from
  `nuvio-z-backend` `claude/social-v2-backend` (`d740ecf`, still unmerged there). Pre-push checks: it was the only pending
  migration; production `social_get_state_v2` was identical to the repo's last definition (`202609170001`), the only
  pre-existing function it replaces; every column and helper the new triggers use exists. Post-push: both tables, all
  four triggers, the five RPCs, the `authenticated` grant and the migration row are live. The V2-only client controls
  (Sent, stored inbox, recommendations, per-friend Hide / Notify) now appear on existing builds.
- **Why Debug 98 never popped "friend started watching":** the inbox event is written by the `watch_presence` trigger
  in that migration, which was not deployed. It also only fires for friends the viewer has switched **Notify** on for
  (default off). Not yet re-tested end to end.
- **Desktop single instance** (`features/tray/DesktopSingleInstance.kt`, called first thing in `main`): an installed
  build (`jpackage.app-path` set) takes an OS file lock `instance.lock` in its channel's data folder and listens on a
  loopback port written to `instance.port` with a random token. A later launch grants it the foreground
  (`AllowSetForegroundWindow`, new in `WindowsForeign`), hands over its `nuvio://` / `stremio://` args, and exits; the
  running copy shows and raises its window (from the tray too). Dev runs and the player smoke run are exempt; release,
  Debug and vanilla stay independent. If the holder never answers within 10 s the new launch exits; if the lock frees
  meanwhile it takes over. Found from two Debug 98 processes in the maintainer's logs. Tests: `DesktopSingleInstanceTest`
  (6) and `WindowsForeignTest` (3), tray + social 177/177 on JBR 25. Not yet tried on the installed MSI.
- **Home friends shelf:** the activity tile's "3h ago" now sits on `SocialGlassChip` (both repos, shared file).

## Social V2: settings page, desktop tray + pop-ups, Downloads settings (2026-10-16, Debug mobile 86 / desktop 98)

All on the Social V2 branches (mobile `claude/social-v2`, desktop `claude/social-v2-design`), unmerged. Shared commits
were made on one branch and cherry-picked to the other; the per-repo `ZProfileSyncContributors.kt` was resolved by hand.
Decisions and renders: `Nuvio Z/PLAN-social-v2.md`, "Scope added 2026-10-16" (picks: gear beside Inbox, desktop side
panel, pop-up B with no buttons, close prompt B).

- **Social settings page** (`SocialSettingsSections`, shared): one page for Settings -> Social and a new gear in the
  Social tab. You / Privacy (join policy as chips, who you hide from) / platform sections / Home / Turn off Social.
  Platform sections are a registration (`SocialSettingsExtensions`), not an `expect`. The rail's "Privacy and
  sharing" link is gone.
- **Show friends on Home:** stored with the social feature preferences, synced per profile via the Z contributor
  `z_features.social_home` (`SocialHomeSync`); Home empties its social state when off.
- **Inbox and Social settings** share `SocialPageShell`: right-hand panel at >= 1040dp (desktop, big tablets in
  landscape), full page below.
- **`SocialNavigation`** (shared): a held request for a place in the Social tab; desktop pop-ups use it, Android push
  can reuse it.
- **`AppGateResume`** (shared, off unless enabled): desktop enables it so a window re-created from the tray resumes
  Main instead of re-running the gate.
- **Desktop tray** (`features/tray/`): first close asks once (Hide default) and becomes the "Closing the window"
  setting; hiding removes the window and its composition, keeps the process, session and Social alive; image cache
  cleared, heap collected, working set trimmed via `java.lang.foreign` (K32EmptyWorkingSet), re-trimmed every 10 min.
  New JVM flags: `G1PeriodicGCInterval=60000`, `Min/MaxHeapFreeRatio=10/30`, `--enable-native-access=ALL-UNNAMED`.
- **Desktop pop-ups:** friend requests, party invites, join requests, friend started watching (per-friend Notify,
  needs the backend). Backdrop card, click opens the place. Own always-on-top non-focusable window bottom-right, or
  drawn inside Nuvio when it is focused; suppressed over fullscreen apps unless allowed (`SHQueryUserNotificationState`).
  Each event pops once (seen keys per profile in `nuvio_social_popups`).
- **Settings -> Downloads** rebuilt from the shared Settings rows and made an inline `SettingsPage.Downloads`
  (it was a separate route that dropped the desktop sidebar).
- **Verified:** desktop Social + party + gate tests 611/611, settings tests 22/22; mobile host 598/598; Android
  compiles; render harness `SocialSettingsTrayHarness` (`build/social-settings-tray/`) and the Downloads harness.
- **Not verified / not built:** the tray and pop-ups have not been exercised on a real desktop yet (Debug 98 is the
  first chance); the hidden-memory figure with these flags is projected (~220 MB after use), not measured on the MSI.
  Start with Windows is not built (it ships only if its measured cost is minimal). In-player pop-up placement is the
  in-app top-right card, not player-specific. Backend still not deployed.

## Social V2 is the next release; branches caught up with the z2 trunks (2026-10-16)

The maintainer set the scope: **the next release is Social V2, and none of Reaction Mode.** Reaction Mode stays on desktop
`claude/reaction-mode` (Debug 92-96 came from there, published from the desktop PC). It is experimental and not for a
public release. Do not merge it into a Social V2 branch or a trunk, and do not work on it unless asked.

- **Trunks merged into the Social V2 branches** (merge commits, no rebase):
  - mobile `claude/social-v2` <- `origin/main`, which brings 0.5.4-z2 and iOS Setup 2.1.1. Only docs conflicted:
    `STATUS.md` and `Docs/PATCH-SURFACE.md`. Both sides were kept.
  - desktop `claude/social-v2-design` <- `origin/Dev`, which brings 0.1.26-alpha-z2 and the perf pass. It merged cleanly.
  - Both trunks were checked first and carry no Reaction Mode commit.
- **Debug counters:** both files keep the trunk value: mobile `DEBUG_BUILD=84`, desktop `91`. The next published
  Social V2 debug builds are **mobile 85** and **desktop 97**, because desktop 92-96 are Reaction Mode tags. Check
  `gh release list` before bumping (see the debug-counter note).
- **Backend:** `nuvio-z-backend` `claude/social-v2-backend` (`d740ecf`) is now pushed to origin. Until today it was
  local-only. It is still **not deployed**: production has no `social_friend_prefs` or `social_inbox_events`
  (checked 2026-10-16).
- **Verified on the merges:** desktop Social + watchparty tests 586/586 and mobile host tests 576/576, both on fresh
  results; Android `:androidApp:compileFullDebugKotlin` passes. iOS will be checked by the next debug build.
- **Next for Social V2:** see "Still not built" and "Other open work" in the entry below, plus the plan's stage list
  in `Nuvio Z/PLAN-social-v2.md`.

## Social V2 - Stages 1-3 landed on branches, unmerged, backend not deployed (2026-10-05)

The Social redesign is planned and its decisions are recorded in `Nuvio Z/PLAN-social-v2.md` (workspace root). That file holds the
decision ledger and the stage list. Stage 0 settled the look from rendered candidates the maintainer picked:

- Watching Now: backdrop cards. Tapping one opens a join sheet; long-press or the info dot opens details.
- Recently watched: 16:9 still rows. No mini portrait posters.
- Home: one "Friends" shelf.
- Inbox: a page of cards.
- Profile: a sheet.
- Your avatar, name and @handle sit top-left.

**Branches:**

| Repo | Branch | Base | Contents |
| --- | --- | --- | --- |
| NuvioZDesktop | `claude/social-v2-design` | `docs/post-release-0.1.26-alpha-z1` | The Stage 0 design harness `SocialV2DesignHarness.kt` (test-only); Stage 1 `7f78f5069` (UI); `cf291d8ad` (nav badge). |
| nuvio-z | `claude/social-v2` | `docs/post-release-0.5.4-z1` | `518601079`: the same two commits, carried by cherry-pick without the desktop-only harness. The shared files are identical (`diff --strip-trailing-cr`). |

**Stage 1 uses existing RPCs only.** There is no backend change and no deploy.

**Verified:**
- Desktop `compileKotlinDesktop` passes.
- Desktop Social and watchparty tests pass, 567/567 on fresh results.
- `SocialRenderHarness` renders the V2 tab, Friends, Inbox, join sheet and profile at phone sizes, and the dashboard at desktop sizes.
- Android `:androidApp:compileFullDebugKotlin` exits 0.
- Mobile `:composeApp:testAndroidHostTest` (Social and watchparty) passes, 563/563 on fresh results.
- **Not yet:** physical device checks, iOS build.

**Stage 2 (backend) and Stage 3 (client), same day:**

- **Backend:** `nuvio-z-backend` branch `claude/social-v2-backend`, base `claude/ios-watch-together-hardening`.
  - Commit `d740ecf` adds `202610050001_social_v2.sql` with:
    - per-friend hide / notify (`social_friend_prefs`)
    - the stored inbox (`social_inbox_events`: friend accepted, friend started watching, recommendation)
    - `social_recommend_title`, `social_mark_inbox_read`, `social_dismiss_inbox`, `social_get_together_stats`
    - `social_get_state_v2`, which now filters hidden activity and adds `sent_requests`, `friend_prefs` and `inbox`
  - `notifications` keeps only the three kinds the released clients' closed enum can decode.
  - **Local pgTAP 446/446** (43 new). **NOT deployed.** Before deploying, re-read production `social_get_state_v2` with
    `pg_get_functiondef`.
  - Local runs need the ports moved: Windows reserved 54268-54367 (see the memory note).
- **Client:**
  - Desktop `ed255e113` and the mobile cherry-pick add:
    - the Sent list with Cancel
    - the profile together line, the Watched together strip, and the Hide / Notify switches
    - stored events in the Inbox (Recommendation has Open and its note)
    - the nav badge, which also counts unread stored events
  - The new payload keys are nullable, so a client on today's backend hides these controls.
  - Tests: desktop 567/567, mobile host 563/563, Android compiles.
- **Still not built:**
  - an entry point to *send* a recommendation, which needs the divergent per-repo `MetaDetailsScreen`
  - Android push (Stage 4, needs a Firebase project)
  - the iOS local fallback (Stage 5)
  - the "Show friends on Home" toggle

**Debug builds (published 2026-10-05):**

- **Mobile Debug 80:** `debug-v0.5.4-z1.80`, from `claude/social-v2`.
  - The first run, 37363488845, failed on iOS: `putIfAbsent` is JVM-only.
  - The fix was carried to both repos. Re-run 37365418202 published at 20:19Z.
- **Desktop debug 86:** `debug-v0.1.26-alpha-z1.86`, from `claude/social-v2-design`. Run 37378822161 published at 22:04Z.
  - Two earlier runs were lost to a GitHub Actions outage: a macOS `hdiutil` step hung, and jobs were "not acquired by
    Runner". Neither was a code problem.
- The backend is not deployed, so the V2-only controls stay hidden in these builds.
- Desktop CI fails on `composeMediaPlayer:buildNativeLinux`. That failure predates this work; it is also red on `Dev` since 2026-10-03.

**Physical QA follow-up (2026-10-06)** - see "Physical QA round" in `Nuvio Z/PLAN-social-v2.md`:
- Fixes on both branches (desktop `a930efbe6`, mobile `16ca8567e`):
  - Activity stills hydrate real backdrops locally (`SocialTitleArt`). Production activity carries no backdrop at all.
  - Finished party invites and join requests read as history and leave the inbox after a day.
  - The extra header gap under the desktop top bar is gone.
- **Recently watched redesign, built** (desktop `e7caa3a8d`, mobile `5290b48d5`). The maintainer picked direction F
  after six rendered rounds (A to F) in `SocialActivityRedesignHarness`.
  - Layout: a per-friend timeline, Today / Yesterday / This week / Last week / Earlier, one card per friend.
  - Each card's art is a sideways-fanned deck of 16:9 stills.
  - Bucket labels sit inside the grid, so short buckets share a line.
  - Watching Now cards are 16:9.
  - A one-title card opens the title; several titles open the friend's profile.
  - Pure `friendActivityTimeline` has tests.
- Tests: desktop Social + Watch Together 583/583; mobile host 575/575; Android compiles. iOS is checked by the debug build.
- Debug builds 81 (mobile) and 87 (desktop) carry all of this.
- **QA of 87** led to two fixes (desktop `43be2bd59`, mobile `8d0a7052a`), shipped in debug builds 82 / 88:
  - The deck was too subtle. Older stills now sit 22dp further right per step, tilted 4 degrees up.
  - On desktop hover the deck spins out and draws above its neighbours.
  - "S2 E6 · 225 episodes" now reads "225 episodes · last S2 E6".
  - Tests: desktop 585/585; mobile host 576/576.
- **QA of 88:** the hover spin-out was removed ("doesn't fit the app"). Desktop `d087101dc`, mobile `97e7a66d9`.
  - The deck is now a centred stack: older stills sit centred above the front one, each 9dp higher and 8% narrower.
  - It was picked from three rendered styles: diagonal, centred stack, centred tilted fan.
  - Shipped in debug builds 83 (mobile) and 89 (desktop). Tests: desktop 586/586; mobile host 576/576.
- Do not run `--tests "com.nuvio.app.promo.*"` alongside the Social tests. Those harnesses render video reels; the run
  died after 20 minutes with no results.

**Other open work:**
- The iOS native SwiftUI tab bar has no unread badge yet; it needs a Swift bridge.
- The "Show friends on Home" toggle is planned for Stage 3.
- Strings are still hardcoded English.
- The old `SocialCards.kt` / `FriendActivityRow.kt` composables are now unused by the screens. `SocialFeedMetricsTest` still references their constants. Remove them together.
## RELEASED: Mobile 0.5.4-z3 + Installer 3 for Windows and universal Mac (2026-10-18)

| Scope | Active branch / state |
| --- | --- |
| Mobile + installer | `main`; mobile 0.5.4-z3+129 / build 128 and Installer 3.0.0-alpha.0 published |
| Desktop | `Dev`; seq 4 changelog mirrored; desktop remains 0.1.26-alpha-z2+133 |
| Next release | Mobile `claude/social-v2` / desktop `claude/social-v2-design`; upstream sync required |

Mobile `0.5.4-z3+129` (no leading `v`), build 128, is live from main `97734d496`, publish run
`39121198530` (all jobs passed). Original Release signer build-only run `39117185788` also passed.
Four signed APKs + unsigned self-signing IPA + checksums + SideStore source are published. GitHub's latest
stable tag and main's installer config both name z3. IPA SHA-256:
`7847d496a2e4b1e6ad051e1efbf926130adc46f65c65bfcc99eab51ad4fd2c44`.

Installer **3.0.0-alpha.0** publish run `39126092595` PASSED from main `f57cf98c8`: Windows x64 and universal
Mac (Intel + Apple Silicon, macOS 11+, ad-hoc signed, not notarized). Both the versioned
`ios-setup-v3.0.0-alpha.0` release and rolling `ios-setup-vlatest` now carry the new packages. The old rolling
Mac zip was replaced, per the maintainer's request; historical setup releases remain available.
The rolling release title now identifies Installer 3, rather than the retired 2.1.1 wizard.

**Post-publication checks:** downloaded both rolling zips and matched their SHA-256 to the published
manifest and both releases' asset digests. Windows zip:
`2784c7dcdf52820b9ed60a83f79bc3424e1eb7028e91fcb7acc8a1d544eb0e7b`; Mac zip:
`1ec2e947f08470c69e0161a593513a758639486fcc190668d2dee8aa33274562`.
The Mac zip independently contains both CPU slices, executable permissions, signature resources,
minimum macOS 11, version 3.0.0-alpha.0 and launch instructions. CI verified its signature and native startup.
All five mobile binaries match the release checksum manifests and GitHub digests. The live raw installer
config and SideStore feed both match the published IPA. GitHub's latest stable release remains mobile z3.
Final installer downloads are also in `Nuvio Z/release-artifacts/installer3-published/`.

**Release accepted and announced (2026-10-18).** The maintainer confirmed installation succeeded on a
friend's phone, manually tested that the renewal automation runs, and announced the update. The new iOS
install flow is released. The maintainer's 94 → 95 in-app update, reopen and data retention also passed.
The automation smoke test does not establish day-8 expiry behavior; waiting for that proof was explicitly
waived. Mac-to-phone installation remains physically unverified. Upstream sync is explicitly deferred
for this release only and is required for Social V2.
Social V2 and Reaction Mode were not merged. Desktop received only the global changelog mirror (seq 4).

Post-release automation correction on `claude/self-signing`, promoted to main with this handoff: stable tags actually have no `v`,
but the signing-change comparison used prefix `v`. The helper now accepts a stable channel (numeric and
legacy v-prefixed tags), excluding Debug and installer tags; 3 focused channel regression checks pass.
The first self-signing stable release already has its correct marker; this fixes comparisons for future
releases and changes no app binary. The stable workflow runs those regression checks. The release-note
intro now points at the new installer while retaining SideStore compatibility. These follow-ups were kept
off main until installer publication completed.

## Historical release preparation: Debug 95 accepted; host packages verified (superseded above)

| Scope | Active branch / state |
| --- | --- |
| Mobile + Installer 3 | Merged to `main`; final bump to 0.5.4-z3 / build 128 / serial 129 and quiet publication next; stable 0.5.4-z2+128 remains live |
| Desktop changelog | `Dev` at `3005df79f`; event seq 4 including Mac mirrored and validated; no desktop product release |
| Social V2 | Remains separate on mobile `claude/social-v2` / desktop `claude/social-v2-design` |

- **Debug 95 published manually from the original CI artifacts** of run `39115794013`, source
  `fb7bff5e8e19d85dc5da383c527639214a74b9ff`. Both builds and Android host tests passed. The publish job
  failed with HTTP 403 even after creating the exact tag and retrying; its token had `Contents: write`.
  The signed-in maintainer's CLI account could publish. GitHub's workflow-scope restrictions on release
  targets are relevant, but pre-creating the tag did not fix this run: do not report the root cause as proven.
  Never rerun its create-release job now that the release exists. Feed and checksum-pinned installer config
  updates are verified on main. GitHub's published IPA/APK SHA-256 digests match the local artifacts.
  IPA SHA-256: `6fc0582e2261b3135c8e5f2c7e6ac70ffad6c8d4068edc394d4ff0101dbf348e`.
- **Phone QA PASSED (maintainer):** 94 → 95 update, successful reopen and retained data all confirmed.
  Earlier checks reported by the maintainer to Claude: direct install from GitHub, renewal and Repair work;
  a second renewal no longer asks for Apple's code.
- **Mac parity requested by maintainer:** new reusable `ios-installer-macos.yml` builds a universal
  Intel + Apple Silicon Tauri app, checks both slices and ad-hoc signature, smoke-checks startup, and zips
  it with launch instructions. macOS 11 minimum. No notarization. Manual installer releases and automated
  crate promotions now require Mac success as well as Windows; publication replaces the old rolling Mac zip.
  **Mac CI PASSED in `39120282546`** at `b83b047bf`: 23 core/QR tests, optimized builds for both CPUs,
  universal binary check, strict ad-hoc signature verification, native startup smoke check, zip upload.
  The earlier runs failed only on the `lipo` argument order; that is fixed. The downloaded zip was independently
  checked for Intel + ARM64 Mach-O slices, macOS 11 minimum, executable permissions and signature resources.
  Mac-to-phone installation has not been physically tested.
  Windows driver steps remain skipped on Mac. The sign-in drawing
  now says Mac on Mac; reports say Computer. Local JavaScript syntax, workflow YAML and Mac JSON parse checks pass.
- **Stable build-only run `39117185788`** was still compiling iOS at this handoff update; Android passed.
- **Upstream exception explicitly approved:** keep this installer release on the planned 0.5.4-z3 base;
  perform the upstream sync for Social V2 before that release. Upstream now has `0.6.1-beta`; fetched
  `upstream/cmp-rewrite` drift: 940 ahead / 246 behind, 359 patch files / 98 conflict files.
  The one-release exception is also recorded in `Docs/UPSTREAM.md`.
- **Quiet test packages:** Windows job of `39119802046` PASSED (core tests, release exe, zip); that run's Mac job
  used the old verification command and failed, so use the successful Mac artifact from `39120282546` instead.
  Both downloaded under `Nuvio Z/release-artifacts/installer3-quiet-test/`. Windows zip SHA-256:
  `ed8b8da7fc6c86c3555f01f7b320a333a4eecdd5ecf039fffa1b57e93dfa77d2`; Mac zip SHA-256:
  `a5bb1b039d5d45c8e6531e2cd1ac8842554903fc3ff32a18a349fc1941c2afdf`.
  No rolling installer links changed. README now describes direct install, renew, update and Repair.
- **Maintainer's publication sequence (from the resumed Claude conversation):** publish the actual mobile
  release and new installer quietly, then let the friend test a fresh phone/PC install, then announce if it works.
  No announcement has been authorized for the agent to send. The maintainer explicitly waived waiting for
  day-8 expiry/renewal proof; that long-duration behavior remains unverified, not a release gate.
- **Next:** final bump on main to 0.5.4-z3 / build 128 / serial 129, then the coordinated mobile workflow in
  `mode=publish` (its own successful Android + iOS builds gate publication). Publish Installer 3 from main
  only after the new stable IPA is live and the stable installer config points at it. Both host packages
  are already CI-verified. The original stable build-only run remains monitored; if it fails, investigate
  and use the final publish build as the definitive exact-version compiler check.
  The older sections below describe earlier states; Release self-signing is now enabled and the auto test
  push trigger has been removed. Shared desktop updater signature work remains for the later shared-code merge.

## Self-signing: release path (2026-10-18, branch `claude/self-signing`)

Maintainer's release decisions are in `Nuvio Z/PLAN-nuvio-z-self-signing.md` ("Release decisions"). Built today:

- **Update banner on iOS** (`be9025bde`): the shared updater runs in self-signing builds. Update = download, sign
  and install on the phone (`AppUpdaterPlatform.ios.kt` → `nzs_install_update`), banner stages Downloading /
  Getting the update ready / Installing. It refuses up front when LocalDevVPN is off ("Connect LocalDevVPN, then tap
  Retry", the maintainer's choice over toggling it) or no Apple Account is saved. `installDownloadedUpdate` is now
  `suspend` with a stage callback (Android ignores it). **Merge debt:** NuvioZDesktop's desktop actual needs the
  new signature; this repo's `desktopMain` actual was already stale and isn't built.
- **Release markers:** debug-release.yml writes `<!-- nuvio-ios:self-signing -->` (signer linked) and
  `<!-- nuvio-ios:signing-changed -->` (signer source or the isideload/idevice lock entries changed since the
  channel's last self-signing release) via `scripts/ios-release-markers.sh`. A self-signing copy only takes marked
  releases; signing-changed shows "Important: install before <date>". Stable releases don't write markers yet
  (self-signing is still refused for Release by build-ios-ipa.sh).
- **Fixed:** the on-open renewal never ran on a normal launch: the launch cover's `selfSigningSetupNeeded()` filled
  `SelfSigningSpike.platform` before `installSelfSigningSpike()` checked it. Own flag now.
- **Installer Repair** (`123817725`): a trusted iPhone that already has this Nuvio Z gets "Sign in to repair",
  install-over (data kept, connection file + key placed again), then "Nuvio Z is fixed". Renders in
  `Nuvio Z/render-review/ios-installer-repair-d1/`.
- **Auto-release + watch** (`09a9d02cd`): `ios-installer-auto.yml` (daily crate check with a 3-day cooldown, Sonnet
  review per `iosInstaller/scripts/agent/review-crates.md`, deterministic gate, Windows + iPhone builds,
  fast-forward main, `ios-installer-release.yml` publishes to `ios-setup-v*` + rolling `ios-setup-vlatest`) and
  the every-3-days upstream watch (`watch-upstream.md`). Auth: `CLAUDE_CODE_OAUTH_TOKEN` (set). Codex fallback
  declined for now (its Action needs an API key). Schedules run only from main; a push to this branch runs a dry
  run. **Before merging:** drop the `push:` trigger, and decide the rolling macOS zip (Installer 3 is Windows-only).
- **Release IPAs share Documents with the installer** (`6a557879a`), see below.
- Test zip `release-artifacts/Nuvio-Z-self-signing-test-2026-10-18b.zip` (new installer + app from `6cfa32404`);
  it predates today's app and installer changes.

## Self-signing: everything for the one-sitting test built (2026-10-17, branch `claude/self-signing`)

Handoff: `Nuvio Z/HANDOFF-ios-installer-self-signing.md`. All twelve items are built. **Nothing is released**; the
test is one zip + one checklist (`Nuvio Z/release-artifacts/Nuvio-Z-self-signing-test-2026-10-17e.zip`, IPA from
diagnostic Debug release run `39068786094`).

- **Daily refresh offered first (maintainer request):** at launch a full-screen "Keep Nuvio Z working" covers the
  whole app, before any sign-in (`selfSigningSetup()` in `iosApp/iosApp/SelfSigning.swift` → Kotlin
  `SelfSigningSetupViewController` → `SelfSigningSetupScreen`): 1. save the Apple Account with a renewal, 2. the daily
  refresh shortcut + automation, drawn step by step. "Later" = until the next launch. Done is per device
  (NSUserDefaults `nzs.automation.done`), set by "Done, it's set up" or by the Shortcuts action renewing on two
  different days. The installer's last phone steps are now "Open Nuvio Z and renew it once" and "Set up the daily
  refresh", each drawn like the other steps.

- **Stage 3, silent Apple software (`core/src/drivers.rs`), verified on this PC reset to pre-wizard** (with the
  maintainer's OK: iTunes 12.13.11 uninstalled, Apple Devices removed, `appleusb.inf` + `netaapl64.inf` deleted,
  `C:\ProgramData\Apple` moved to `C:\ProgramData\Apple-nuvioz-backup-2026-10-17`, installer/assistant state moved
  to `%LOCALAPPDATA%\NuvioZ-reset-backup-2026-10-17`). Findings: usbmuxd on Windows now comes from the **Apple
  Devices** Store app (`AppleMobileDeviceLauncher`, a package *startup task*), not iTunes. `winget install
  9NP83LWLPZ9K --source msstore` installs it in ~30 s with no admin and no window; afterwards nothing listens on 27015
  until the next sign-in, WindowsApps refuses a direct start, and `Invoke-CommandInDesktopPackage …
  AppleMobileDeviceLauncher.exe` starts it with no window. The installer went from welcome to "Plug in your iPhone" by
  itself in ~30 s. Fallback: the Store page + Try again. Not verified: the Apple USB driver arriving when an iPhone is
  first plugged into such a PC (no phone here).

- **Installer** (`iosInstaller/`): installing Nuvio Z itself is the normal path (`core/src/nuvio.rs`), SideStore a
  fallback link on the welcome screen. An IPA next to the exe wins; otherwise the hosted
  `distribution/ios-installer/nuvio.json` (Zokaper/nuvio-z release downloads only, pinned SHA-256; both entries null
  for now). After installing it places the pairing file, **this computer's signing key** (`NuvioZSigningKey.plist`,
  so the phone signs updates with the same certificate instead of making one that revokes it) and, for a local test
  IPA, `NuvioZ-Update-test.ipa` for the on-phone update test. Ctrl+Shift+D = Debug build behind an "experimental"
  warning (Ctrl+Shift+I is gone). Real QR codes (`ui/qr.js`, generated and decode-checked by
  `core/tests/qr_codes.rs`). Help sheet: Copy report, Reset sign-in data. Apple -22410 "could not be completed. Try
  again" is `TryAgain` (the friend's "-224211" was this). Anisette identity and private key live in the system
  keychain (`core/src/storage.rs`), migrating the old `signing` folder on first read; files on the iPhone.
- **Signer** (`ffi/`): `nzs_refresh(…, interactive)` (unattended runs end with `codeNeeded` instead of waiting),
  `nzs_install_update` (unpack, strip an old `.TEAMID`, refuse an IPA that would install as another app, sign, install
  over itself via lockdown then the tunnel), certificate chooser / progress / key import / signing state / reset /
  `nzs_vpn_reachable` / version.
- **Nuvio Z Debug** (`NUVIO_IOS_SELF_SIGNING`): Apple Account in the Keychain (this device only, after first unlock),
  saved only with "Remember" ticked; renew on open when under 3 days are left (toast if LocalDevVPN is down or Apple
  wants a code); "Refresh Nuvio Z" App Intent + `AppShortcutsProvider` and a BGTaskScheduler task
  (`iosApp/iosApp/SelfSigning.swift`, compiled only with the Swift condition `NUVIO_SELF_SIGNING` that
  `scripts/build-ios-ipa.sh` sets, which also adds the task identifier + `fetch` mode to the staged Info.plist and fails
  the build without App Intent metadata); "Keep Nuvio Z working" (Settings › Advanced › Diagnostics) with days left,
  Renew now, the daily-refresh guide (drawn steps), certificate chooser, update test and **Copy test report**.
- **Daily refresh is one automation, drawn in the installer (2026-10-18, maintainer's call):** Time of Day › Daily ›
  Run Immediately › New Blank Automation with Set VPN (LocalDevVPN, Connect), Refresh Nuvio Z, Set VPN (Disconnect).
  No separate shortcut and no iCloud link: a shared shortcut names the App Intent by the sharer's bundle id, which on
  a sideloaded copy ends with their own team id, so one link can't serve everyone (believed, not yet verified with a
  real link). The steps are the installer's last two screens, because the person is in the Shortcuts app while
  doing them; Nuvio Z's launch screen points at the computer and keeps the drawn steps as a fold-out.
- **Reverted**: this branch's `UIFileSharingEnabled` in `iosApp/iosApp/Info.plist`. Debug gets it from
  build-ios-ipa.sh. **Decided 2026-10-18 (maintainer):** a self-signing Release IPA gets `UIFileSharingEnabled`
  only (house_arrest can place the pairing file and key; a trusted PC can already do more than read that folder),
  never `LSSupportsOpeningDocumentsInPlace`, so the folder stays out of the Files app and can't be emptied by
  accident. build-ios-ipa.sh enforces it; Release without self-signing exposes neither. Moving the files into the
  Keychain after first launch was offered and skipped for now. The script still refuses `NUVIO_IOS_SELF_SIGNING`
  for Release until self-signing leaves Debug.
- **Verified here:** core tests 21/21 (incl. QR decode and the Credential Manager migration); shared Kotlin compiles
  (`:androidApp:compileFullDebugKotlin`); installer release exe built and driven live over WebView2 DevTools with an
  isolated `LOCALAPPDATA`: the event self-test reached the window, the test IPA was detected as Debug, Copy report and
  Reset sign-in data worked; installer screens rendered (`Nuvio Z/render-review/ios-installer-direct-d1/`).
  CI: see the run list below. **Not verified:** anything on a phone.
- **Merge debt:** `iosApp/iosApp/iOSApp.swift` (one `init()` line) and `SelfSigning.swift` belong in
  `Docs/PATCH-SURFACE.md`; `commonMain` `SelfSigningSpike.kt` / `KeepNuvioWorkingScreen.kt` /
  `AdvancedSettingsPage.kt` reach NuvioZDesktop by merge (inert there). `claude/ios-installer` is now behind: the
  installer work of this round lives only on `claude/self-signing`, because the direct path needs the signer.
- CI note: the "CI" workflow's Android host tests fail on `main` too (docs-only `eb028fd7a`), so that red is not from
  this branch.

## Self-signing: renew in-app (2026-10-17, branch `claude/self-signing`)

- **First real phone result (a friend's iPhone, installer zip "c"):** the installer's test path (Ctrl+Shift+I)
  signed in with 2FA, signed and installed Nuvio Z Debug straight from the PC (no SideStore) and placed its pairing
  file. Earlier failures on that run were installer bugs, all fixed on `claude/ios-installer` and merged here:
  no Tauri capability, so `event.listen` was refused and the 2FA prompt never reached the window (`92242268d`);
  the certificate-limit copy wrongly sent free accounts to developer.apple.com (now an in-installer chooser,
  `daebe168a`, `f7a353769`); remember-me via the system keychain (`4f1d676ae`).
- **Refresh design, confirmed against SideStore's `RefreshAppOperation`:** no re-sign and no reinstall. Sign in,
  download a fresh team provisioning profile per bundle id, install them through `misagent` over LocalDevVPN
  (`selfsign::refresh`). Re-sign + reinstall is only for updates or a new certificate (not built).
- **In the app:** Advanced settings › Diagnostics › "Self-signing: renew this app" (debug, signer-linked builds
  only) shows the embedded profile's expiry, the newest installed profiles on the phone
  (`nzs_installed_profiles`), and renews with an Apple Account, 2FA answered in the dialog by polling
  `nzs_pending_two_factor`. After a renew the *embedded* date does not move; the installed one should.
- **Not verified:** a renew on a phone; whether iOS keeps launching the app past the embedded profile's expiry on
  the strength of the newer installed profile (needs the 7 days to pass, or a second check on day 8).
- **Still to build:** Apple password in the iOS Keychain; Shortcuts App Intent + one-tap shortcut link; refresh on
  open and BGTaskScheduler; updates (re-sign + reinstall); the certificate chooser on the phone; installer
  installing Nuvio Z directly as the normal path.

## Self-signing spike, step 2 (2026-10-17, branch `claude/self-signing`, cut from `claude/ios-installer`)

Phase 2 of the iOS installer: Nuvio Z signs, refreshes and updates itself without SideStore. Plan:
`Nuvio Z/PLAN-nuvio-z-self-signing.md`. Kept off `claude/social-v2` on purpose; this line is meant to ship before it.

- **What step 2 proves:** Nuvio Z can reach the phone's own services from inside the app through LocalDevVPN
  (`10.7.0.1`) with the pairing file the installer placed. `iosInstaller/core/src/ondevice.rs` tries both routes
  SideStore's minimuxer uses: **lockdown** (62078) and the iOS 17.4+ **remote-pairing tunnel** (49152 → TLS-PSK →
  userspace TCP → RSD → installation_proxy), the latter copied from idevice 0.1.68's own `tunnel_create_rppairing`.
  idevice features `rsd` and `tunnel_tcp_stack` added.
- **Library:** `iosInstaller/ffi` (`nuvioz-signer`, staticlib) exposes `nzs_probe(documents, address)` → JSON and
  `nzs_string_free`; header `ffi/include/nuvioz_signer.h`.
- **App wiring (off by default):** `NUVIO_IOS_SELF_SIGNING=true` makes Gradle link the library through cinterop
  (`nativeInterop/cinterop/nuviozsigner.def`) and compile `src/iosSelfSigning/kotlin` instead of the stub in
  `src/iosNoSelfSigning/kotlin`. The iOS app fills the common hook `core/debug/SelfSigningSpike.probe` at startup
  (`MainViewController.kt`); a **debug-only** row in Advanced settings › Diagnostics runs it and prints one line per
  route. Android and desktop are untouched (same nullable-hook pattern as `SelfTestHooks`).
- **Pairing into Nuvio Z:** `pairing::place_for_nuvio` writes `NuvioZPairing.plist` into Nuvio Z's Documents
  (`cargo run -p nuvioz-installer-core --example place_nuvio_pairing -- --debug`). Needs
  **`UIFileSharingEnabled`**, now on in `iosApp/iosApp/Info.plist` (side effect: Nuvio Z's Documents show in Finder /
  Apple Devices file sharing).
- **CI:** Debug release builds the library and sets the switch on branches that have `iosInstaller/ffi`;
  `ios-installer-core-ios.yml` also builds the static library and link-checks it against the iOS SDK.
  The spike IPA is built with Debug release's **`diagnostic_ios_only`** (no release, no feed change), because this
  branch is cut from `main` and lacks Social V2: publishing it as Debug 92 would downgrade the Debug channel.
- **Merge debt if it ships:** `commonMain` gained `SelfSigningSpike.kt` and an `AdvancedSettingsPage` row (shared
  with NuvioZDesktop by merge); `Info.plist` and `composeApp/build.gradle.kts` belong in `Docs/PATCH-SURFACE.md`.
- **Verified so far:** the Rust side builds on Windows (core 9/9 tests); see the CI runs for the iOS link and the
  IPA. **Not verified:** anything on a phone (needs SideStore back on it and a working Apple Account).

## iOS Installer 3 (Tauri + isideload): Stage 0 done (2026-10-17, branch `claude/ios-installer`)

Plan: `Nuvio Z/PLAN-ios-setup-one-sitting.md` (maintainer-approved 2026-10-17). Goal: an iOS install nobody has to
be talked through. The Kotlin `iosSetup/` assistant stays shipped and untouched until the new one reaches parity.

- **Decisions:** rewrite as **Tauri 2** in `iosInstaller/` (Rust workspace: `core` with no UI dependency, `app` the
  shell; `ui/` plain HTML/CSS/ES modules, no npm, no bundler, builds with `cargo` alone). **iloader's job moves inside
  via `isideload` (MIT)**, which supersedes the 2.0 rule "Apple credentials never enter our app": the password goes
  only to Apple through the anisette server and is never stored or logged. Windows and macOS both.
- **Stage 0 verified on Windows:** Tauri 2 + `isideload =0.4.6` + `idevice =0.1.68` build into one 4.8 MB release
  exe (static CRT); the window appears 64-201 ms after launch (the Java assistant: up to ~15 s). The page calls Rust
  over IPC (`probe_device` runs on load; PrintWindow capture shows the live result). `cargo run --release -p
  nuvioz-installer-core --example probe`: usbmuxd reachable (no phone attached), and isideload reached
  `mac-ani.jkcoxson.com` `/v3/client_info` (iloader 2.3.9's default anisette server).
- **Not measured yet:** binary size with the sign-in + signing path reachable (only `init` and the anisette check are
  linked now); macOS build.
- **Upstream facts this rests on (2026-10-17):** Apple's -80045 sign-in rejection since ~2026-10-12 is fixed in iloader
  2.3.8/2.3.9 (new anisette servers; SMS 2FA still broken) but **not** in SideStore stable 0.7.0-alpha; SideStore
  issues #1652/#1658/#1665 are open with no maintainer reply, and the reported workaround is Nightly + a Windows
  iTunes Client Info override. iloader 2.3.8 also places **three** pairing files for SideStore
  (`ALTPairingFile.mobiledevicepairing`, `PairingFile_RemoteRP.plist`, `PairingFile_Lockdown.plist`); our helper
  places only the first, which explains a Nightly install asking for a pairing file.
- **Stage 1 (screen design), third draft, awaiting maintainer review.** Draft 1 (two-column wizard with whole-phone
  drawings) read as "a Windows XP install wizard"; draft 2 followed the maintainer's sketch (centered title, three
  numbered close-ups left to right, one big action) but on a bright gradient, which read as cheap. **Draft 3** keeps the
  sketch's layout in an Apple-style treatment: near-black page with one violet accent glow (light variant on
  `#f5f5f7`), Inter (`ui/fonts/`, OFL; SF Pro cannot be bundled on Windows), Lucide symbols (`ui/icons.js`, ISC,
  inlined), and iOS drawn at Apple's point sizes in the system appearance (270 pt alerts, 44 pt rows, 29 pt icon
  tiles), each close-up in its own rounded panel, scaled by `zoom` to fit. `ui/art.js` builds the panels, `ui/steps.js`
  holds 16 screens (11 steps, welcome, done, Windows-prompt-hidden, Apple -80045, the "I see something else" sheet),
  `ui/app.js` renders one (`?step=`/`?theme=`; buttons and arrow keys walk the screens, nothing wired to the phone).
  `iosInstaller/scripts/render-screens.sh` renders them with headless Edge; drafts are kept side by side in
  `Nuvio Z/render-review/ios-installer-stage1{,-d2,-d3}/`. Window minimum 940x640. QR codes are placeholders.
- **Stage 1 approved 2026-10-17** ("good enough to move on"; real iOS screenshots declined for now).
- **First end-to-end slice built (`95195620f`), not yet run against a phone or an Apple Account** (reordered ahead of
  the rest of Stage 2 because isideload working from inside our app this week is the riskiest unknown):
  - `core/src/device.rs`: probe now reports installed apps (SideStore by bundle prefix **or** display name, so a
    Nightly copy counts), Developer Mode, and pairing state (`present` only when all three files exist, `partial` for
    an older single-file placement); `reveal_developer_mode`.
  - `core/src/pairing.rs`: the helper's recipe (lockdown record + rppairing on 17.4+ + Wi-Fi debugging), written under
    **all three** SideStore names with read-back, old main file kept as `.previous`. The rppairing identity cache
    stays at the iOS Setup 2.x path so phones set up with the old assistant keep one host identity.
  - `core/src/account.rs`: isideload sign-in (anisette `mac-ani.jkcoxson.com`, FsStorage under
    `%LOCALAPPDATA%\Nuvio Z iOS Installer\signing`), machine name "Nuvio Z Installer". At the certificate limit it
    revokes **only certificates named "Nuvio Z Installer"**, never another tool's (that would stop its apps opening).
    Apple errors classified (-80045 refused, wrong password, locked, wrong code, 503, certificate limit, network) with
    text fallbacks; the codes are best effort.
  - `core/src/sidestore.rs`: download (iloader 2.3.9's URLs; stable by default, Ctrl+Shift+N toggles Nightly for
    testing), `install_app` with signing progress, then pairing placement.
  - App: `sign_in` / `answer_two_factor` (Apple's prompt arrives as a `two-factor` event; 5-minute wait),
    `install_sidestore` (`install-progress` events), `place_pairing`, `reveal_developer_mode`, `probe_device`.
    `ui/steps.js` is now `buildSteps(ctx)`; steps with `watch` advance by themselves (2.5 s probe), buttons carry
    actions. The driver step only reports whether Apple's service is present (silent install is Stage 3).
  - Verified: `cargo test -p nuvioz-installer-core` 7/7 (error classification, pairing state, app classification,
    rppairing version gate); release exe 7.3 MB with the sign-in/signing path linked; previews still render; the live
    app starts. **Not verified:** sign-in, 2FA, signing, install, pairing on a real phone.
- **Phase 2 investigation (Nuvio Z signs and updates itself, no SideStore): feasible on paper, plan in**
  `Nuvio Z/PLAN-nuvio-z-self-signing.md`. SideStore does this on-device with idevice 0.1.68 (prebuilt iOS
  XCFramework) over LocalDevVPN at `10.7.0.1`; Nuvio Z has one extension, no App Groups/push; the iOS app already
  links a native XCFramework via cinterop. CI `ios-installer-core-ios.yml` run `39049995828`: the core (isideload +
  idevice) **builds for aarch64-apple-ios and the simulator**. Next spike steps need the phone and a working account.
- **First phone test (2026-10-17):** two sign-in failures were `mac-ani.jkcoxson.com` answering 502 (intermittent);
  fixed by the anisette fallback (`f4208cc05`). The maintainer's Apple Account then had its own problems, so the
  test moves to a friend with the zip in `Nuvio Z/release-artifacts/` (not yet run).
- **Next:** the maintainer's phone test of the slice, then the rest of Stage 2 (hosted config with a pinned SideStore
  SHA-256, downloader, persistence, diagnostics) and Stage 3 (silent drivers).


## iOS Setup 2.1.1: Re-sign SideStore (2026-10-13, same branch)

The maintainer noticed the assistant had no way back for a SideStore that has itself expired (it can't open, so it
can't refresh anything, and auto-refresh can't rescue it). Only "Repair SideStore pairing" existed, which replaces the
pairing file and nothing else.

- **New "Re-sign SideStore" page** (`SetupSession.openResign`, transient; Settings and the finished page's primary
  button). The assistant still never signs anything: Apple sign-in stays in iloader, which has no separate re-sign,
  so the page reinstalls SideStore through iloader **over the expired copy with the same Apple Account** (SideStore's
  bundle id carries the team id, so another account installs a second copy; the copy says so). Four parts: live
  phone status, iloader (downloaded if missing; the launcher block is now shared with the setup step), the pairing
  file (live status, auto-placed if absent, a Replace button), then trust/Refresh All on the phone. Offers auto-refresh
  if not yet set up. Own troubleshooting (`resignTips`).
- `tick()` now keeps polling a finished setup while the re-sign page is open, so the phone and iloader are live there.
- **Not verified:** whether reinstalling over the old copy keeps SideStore's sign-in, sources and app list. It
  normally does for a same-bundle-id install; the tips cover an empty SideStore. The maintainer's phone test settles it.
- `:iosSetup:test` **119 / 119** locally (2 new session tests). Renders 21-23 (phone ready, no phone, iloader download
  failed) and the finished page with the new button were reviewed. iosSetup 2.1.1.
- **RELEASED 2026-10-13 as prerelease `ios-setup-v2.1.1-beta.1`** (commit `873094c88`, run `38451253392`, all jobs
  green); `ios-setup-vlatest` carries it. SHA-256: Windows `edcc1e9ca97c6b0e6f5b5067a88f8f4bd54b481b0d43b9e0930f608ad27f9acb`
  (67,819,092 bytes), macOS `5b74d1f48dadf5242af612418d17abe01ef9cd5951b7c8d9f8660c718dbfcd46` (74,790,660 bytes).
  2.1.0-beta.1 retitled "(Superseded)"; GitHub "latest" is still the app (`0.5.4-z2+128`).

## iOS Setup 2.1: daily auto-refresh (2026-10-13, branch `claude/ios-setup-auto-refresh`)

The maintainer asked for a way to stop iOS users forgetting the 7-day SideStore refresh. Researched first: nothing
legitimate removes the free-account 7-day limit (cert "signing services" are leaked enterprise certs or resold
paid-dev UDID slots; AltStore PAL is EU/JP/BR-only and needs notarization). What works is automating the refresh:
SideStore ships an App Intent **Refresh All Apps** (`RefreshAllAppsIntent`, iOS 17+; same title on the legacy SiriKit
intent), runnable from a Shortcuts automation while LocalDevVPN is connected.

- **New 13th requirement `AUTO_REFRESH`** (phase "Auto-refresh", manual-only). Four parts on the iPhone: the shortcut
  (Set VPN → Connect LocalDevVPN, Wait 5 s, SideStore Refresh All Apps with Show When Run off), a daily Time of Day
  automation (Run Immediately), a second automation 15 min later that disconnects LocalDevVPN (iOS allows one VPN at a
  time and users report Shortcuts rarely runs anything after Refresh All Apps), and one test run. Never blocked by
  the phone, so it can be confirmed with no cable; dropped like the other human answers if SideStore is deleted.
- **Reachable from Settings.** The top-right "Advanced settings" text button is now a gear icon + "Settings"
  (`material-icons-core:1.7.3`, the only new dependency); the dialog opens with a "Daily auto-refresh" card that jumps
  straight to the step (`SetupSession.openAutoRefresh`, transient, over any setup state). A setup finished before 2.1
  lands on the completed page, which now offers the same step first until it is confirmed.
- **Shortcut link is hosted:** `distribution/sidestore/ios-setup-autorefresh.json` on `main` (shipped copy
  `iosSetup/src/main/resources/autorefresh.json`). Only `https://www.icloud.com/shortcuts/<32 hex>` validates. It is
  **`null` today**, so the step shows build-it-yourself steps; once the maintainer builds the shortcut on the iPhone
  and shares it, put the iCloud link in the hosted file on `main` and every 2.1 install shows a QR instead, no release
  needed. The page shows "Loading the shortcut…" until the lookup resolves, never one variant then the other.
- **Caveat seen in SideStore's source:** the intent asks to continue in the foreground if a refresh passes ~27 s.
  At 3 AM on a locked phone that may not finish; the troubleshooting copy says to open SideStore. Unverified on a
  phone - this is the first thing the maintainer's test will show.
- **Verification:** `:iosSetup:test` **117 / 117** locally (JDK 21; 104 before + 13 new: `AutoRefreshConfigTest`,
  requirement/session cases; one v1 phase test narrowed because v1 has no auto-refresh page). `BoardRenderHarness`
  renders 15-20 (build-it-yourself, QR, loading, completed page offering it, opened from Settings, confirmed) were
  reviewed. **Not verified:** the Settings dialog itself (dialogs are not in the harness), and the whole flow on a
  real iPhone.
- **RELEASED 2026-10-13 as prerelease `ios-setup-v2.1.0-beta.1`** (commit `2ab9b4798`, run `38440381421`, all three jobs
  green); `ios-setup-vlatest` now carries 2.1.0, so the README links serve it. SHA-256: Windows
  `6c4ad25d57536b67e6dc2138f39860733203973a629a75476c245a375fcaf7ab` (67,806,849 bytes), macOS
  `37ae27795b7c92fae229d82abfe3516c70355b6fdd928466e108070aa56677ea` (74,778,391 bytes). 2.0.0-beta.1 retitled
  "(Superseded)". GitHub "latest" is still the app (`0.5.4-z2+128`); no SideStore feed was touched.
- **Next:** the maintainer tests the step on their iPhone. If the overnight run works, build the shortcut as the step
  describes, share it (Shortcuts → share → Copy iCloud Link) and put that link in
  `distribution/sidestore/ios-setup-autorefresh.json` on `main`.

## RELEASED 2026-10-11: Mobile 0.5.4-z2+128 and Desktop 0.1.26-alpha-z2+133

- Mobile `0.5.4-z2+128` (build 127): publish run `38164776757` from `64fec8f48` (dry run `38158517197`). Four APKs,
  unsigned IPA, SideStore `source.json` updated (`f044a7d45`). GitHub "latest".
- Desktop `0.1.26-alpha-z2+133`: publish run `38152244590` from `5379ea27a` (dry run `38150926446`). MSI + arm64 and
  x86_64 DMGs (macOS unsigned). Desktop `Dev` later gained `7a51a0e4e` (seq-3 changelog mirror for this release).
- Both carry the uncached auto-pick fix and the restored What's New row. Social V2 debug users (80-83) were moved
  to Debug 84 by the mobile candidate; Social's next debug build must use 85 or higher.

## Mobile 0.5.4-z2 (serial 128) - shared fixes from the desktop perf pass (branch `claude/mobile-z2-shared`)

The maintainer asked for a mobile release alongside desktop 0.1.26-alpha-z2 (shipped 2026-10-11). Five desktop
commits were cherry-picked with `-x` (shared Kotlin only; their desktopMain/desktopTest parts do not exist here and
were left out). The hidden-Home commit and its revert were skipped as a pair.

- `PlaybackSourceSelector.kt` - a source whose facts say "not cached" (`isDebridReady == false`, e.g. an
  `[TB⏳]` link from an aggregator the extractor does not recognise) is never auto-played. Mobile had this bug in
  0.5.4-z1: Streamlined/Instant could fall back to a "being prepared" video (found on desktop Debug 90, Lioness S1E1).
- What's New row restored under Settings > Setup & about (lost in the 0.4.13 `App.kt` split; the two hops are now
  required parameters so a sync that drops them fails to compile).
- Settings search index built only when a query is typed; settings-sync observer started off the UI thread;
  `rememberHomeListState()` seam (mobile keeps the stock saveable `LazyListState` - no behaviour change on a
  phone). Not measured on a phone, so not claimed in the changelog.

Changelog: mobile-only event `seq 3` (two fixes); debug note for build 84 (80-83 were taken by `claude/social-v2` debug builds on 2026-10-05/06). Remaining shared-file differences from
desktop (`AppGate.kt` loading-indicator colour, `MainAppContent.kt`, `HomeScreen.kt`) predate this carry.

**Debug 84 (`debug-v0.5.4-z1.84`, run `38153578053`) passed the maintainer's phone check on 2026-10-11.**
**Release checklist:** Debug 84 on a phone (Lioness S1E1 auto-play in Streamlined/Instant goes to a cached source
or asks; What's New row opens; Settings and Home behave), then merge to `main`, bump `MARKETING_VERSION=0.5.4-z2`,
`CURRENT_PROJECT_VERSION=127`, `RELEASE_SERIAL=128` with the seq-3 ship dates as the last commit, mirror
`changelog.json` byte-for-byte to desktop `Dev`, dry-run (~100 min for iOS), then publish on the maintainer's word.

## Desktop 0.1.26-alpha-z2 - Home-scrolling perf pass (desktop only; mobile ships nothing)

Desktop branch `claude/perf-home-smooth`; full handoff in `NuvioZDesktop/STATUS.md`. Smoother Home scrolling
(frames on time 60% -> 87% on the maintainer's signed-in touchpad runs), a lazy Settings search index, a fix for a
reported crash while rapidly resizing the window, and the Windows app bundling JetBrains Runtime 25. This branch
(`claude/perf-home-smooth-docs`) carries the desktop seam notes into `Docs/PATCH-SURFACE.md` (merging the
superseded `codex/perf-stutter-documentation`) and the desktop-only changelog event `seq 2`, byte-identical to
desktop's, which the desktop release checks against `main`. The four shared commonMain files the pass touches
(`SettingsScreen.kt`, `AppGate.kt`, `ProfileSettingsSync.kt`, `HomeScreen.kt` + new `HomeListState.kt`) are **not**
merged here; bringing them to mobile is a separate merge with its own phone check.

## iOS Setup v2 (released as a prerelease 2026-10-05; branch `claude/ios-setup-v2`)

Branched from `ios-setup-v1.1.2-beta.1`. **Released 2026-10-05 as prerelease `ios-setup-v2.0.0-beta.1`** (commit `f9f87bb39`, CI run
`37301527239`), not merged to `main`. 1.1.2 is retitled "(Superseded)".

- **Release links.** Versioned: `https://github.com/Zokaper/nuvio-z/releases/tag/ios-setup-v2.0.0-beta.1`. Rolling (never changes; the one
  to share): `https://github.com/Zokaper/nuvio-z/releases/download/ios-setup-vlatest/Nuvio-Z-iOS-Setup-Windows-x64.zip` and
  `.../Nuvio-Z-iOS-Setup-macOS.zip` (plus `SHA256SUMS.txt`). SHA-256: Windows `c06fae7e0de916a1a888ff5bd545fe331adfc44875aad3d985ad540731c9a1eb`,
  macOS `dbc3bd7a3a42ebe53a153d0636ac5c043d5004c43a15c47157897337573661b4`.
- **How to release next time.** Actions -> "Build iOS Setup GUI" -> Run workflow on the branch with `publish_tag` set (e.g.
  `ios-setup-v2.0.1-beta.1`). It builds both ZIPs, verifies them (integrity + bundled device helper), writes `SHA256SUMS.txt`, creates the
  versioned prerelease and re-uploads the same unversioned assets to `ios-setup-vlatest` (`--clobber`). Both are prereleases with
  `ios-setup-v*` tags, so GitHub's repo-wide "latest" stays the app (checked: still `0.5.4-z1+127`) and `update-store-source.yml`
  (only `v*` / `debug-v*`) ignores them. Retitle the previous versioned release "(Superseded)" by hand. Plan: `~/.claude/plans/pasted-content-id-0401-nuvio-z-playful-wall.md`.
Decisions (maintainer): staged hybrid (Rust helper for USB probes and pairing; iloader kept for Apple sign-in and the
SideStore install), Apple credentials never enter our app, portable ZIPs, **iloader is downloaded at a pinned version with
a verified SHA-256 and never bundled**.

**What it is now.** The 14-page wizard is replaced by a live checklist of 12 requirements beside one focus card
(`Board.kt`). `Requirements.evaluate` derives progress from what the computer can see; `SetupSession.tick` (every ~3 s)
checks the computer once, fetches iloader once, probes the phone, places a missing pairing file once, reveals the
Developer Mode switch once, drops stale human answers, and completes. Without the helper (or in manual mode) every phone
step falls back to the user's confirmation.

- **Stage 0 gate (passed):** `iosSetup/SPIKE-RESULTS.md`. Real iPhone, iOS 26.5, Windows: USB, trust, Developer Mode,
  LocalDevVPN, SideStore, Nuvio Z/Debug and pairing-file presence are all detectable. Not detectable (stay
  confirmations): developer-profile trust (`trust_app_signer` deliberately not used: it is the user's decision),
  SideStore notification permission, SideStore sign-in/first refresh, source added, LocalDevVPN connected. The notification step
  exists because SideStore fails to refresh with "Repository could not save notification" when the permission was denied
  (SideStore issue #1421, seen on a friend's iOS 27 phone; the maintainer's fix is to allow notifications).
- **Helper** `iosSetup/helper` (Rust, `idevice =0.1.68` exact pin, `ring`, static CRT on Windows, 1.9 MB release). Commands:
  `status` (one JSON line, protocol 1, no device name or full UDID), `place-pairing [--scratch]`, `reveal-developer-mode`,
  `write-probe`, `--version`. `place-pairing` builds iloader 2.3.5's file (lockdown record + rppairing on iOS 17.4+ +
  Wi-Fi debugging); on a real phone the scratch result had the **same 14 keys** as the file iloader placed and read back
  identical. Real placement keeps the old file as `ALTPairingFile.mobiledevicepairing.previous`. It caches the rppairing
  identity under `%LOCALAPPDATA%\Nuvio Z iOS Setup\pairing\` (a secret; per user).
- **Bootstrap:** `Prereqs.kt` + `prereqs.json` (mirrored in `distribution/sidestore/ios-setup-prereqs.json`, test-enforced)
  pin iloader v2.3.5 by SHA-256 (hosted override only if schema-valid and on a host allow-list). `Downloader.kt` is
  resumable, retries, verifies size and hash and deletes bad bytes. `IloaderBootstrap.kt` installs the NSIS build silently into
  `%LOCALAPPDATA%\NuvioZSetup\tools` (no admin, works with spaces in the path) or extracts the macOS `.app.tar.gz`, and
  uninstalls only what it installed (also removes the Start Menu shortcut). Apple's driver installer is verified by Authenticode
  publisher and size (its URL rotates). Live Windows round trip passed: 6,040,468 bytes, install, find, uninstall, no leftovers.
  The v1 code path no longer uses the unpinned `releases/latest`.
- **QR (main path for adding the source):** `sidestore://source?url=…`, verified on the physical iPhone (scan -> SideStore asks to
  add the source). It is never an https/web link (that opens Safari showing raw JSON); `SourceLinkTest` forbids it. A collapsed
  manual option (copy URL) is the fallback. A second QR (`sidestore://install?url=<newest IPA>`) is a shortcut that installs the
  IPA directly **without** adding the source, so SideStore has no feed to offer updates from; the Nuvio Z step recommends
  Browse -> Nuvio Z instead. The https landing page / Pages workflow was removed: it was unverified and unnecessary.
- **Packaging/CI:** `-PwithHelper` (cargo build) or `-PhelperBinary=<path>` stages the helper as an app resource;
  `ios-setup-build.yml` builds it (Windows; macOS universal via lipo, re-signed ad hoc) and fails if it is not in the app image.
  JDK note: Android Studio's JBR has no `jpackage`; use Temurin 21 for `createDistributable`.
- **Verification:** `:iosSetup:test` **104 / 104** (29 v1 + 75 new), clean `--rerun-tasks`. `BoardRenderHarness` writes 16 PNGs of
  every state to `iosSetup/build/render/` (reviewed). The packaged app was launched against the real phone with an isolated
  `LOCALAPPDATA`: it found the existing iloader (no download), and the log shows DEVICE, TRUST, LOOPBACK_APP, SIDESTORE, PAIRING and
  DEVELOPER_MODE `SATISFIED` automatically with the focus on the first human-only step.
- **Not yet verified:** a physical **Mac** (helper over `/var/run/usbmuxd`, macOS iloader extraction, Gatekeeper) and the CI macOS
  universal build; an **untrusted/locked/no-pair-record** phone (failure shapes are mapped but unobserved; Debug phone only);
  **real pairing placement then a SideStore refresh** (only the scratch path was exercised on the physical phone, deliberately
  leaving the working pairing file alone); the **Apple driver installer** path end to end (needs a clean PC); a clean install
  from the ZIP on a PC with no Rust/JDK.
- **Debt:** v1's `SetupController`, `SetupStep`, `SetupState` and `StepGuidance` remain only because the migration and the reused
  troubleshooting copy depend on them (and 29 tests pin them); remove once nothing needs the v1 shape. The repo README on `main`
  still pins `ios-setup-v1.1.2-beta.1`; bump it when a v2 release ships.

## Nuvio Z iOS Setup GUI 1.1 UX refinement (2026-09-23)

**The portable SideStore/iloader assistant now reads and behaves like a guided consumer setup flow,
without changing its working setup operations or turning it into an MSI-style installer.**

- Replaced the small manual-step checkbox with an explicit success statement and a full-width
  **I've completed this step** action. The footer explains that confirmation is required, then
  changes to **Continue** only after the named result is confirmed. Confirmations remain persisted.
- Added a typed guidance model for all 14 steps: purpose, expected success, contextual failure cases
  and recovery actions. `StepGuidanceTest` pins complete mapping, exact manual confirmations and the
  required device/iloader/pairing/trust/Developer Mode/LocalDevVPN/source/install failure coverage.
- The first live pass tried a permanent right-side reference panel, but it repeated the written
  instructions and read like a poster. It was removed after maintainer review; the content now gets
  the width and attention, while contextual help stays collapsed until requested.
- Made manual source entry the first-class path with a prominent URL and copy button. The locally
  generated deep-link QR remains available behind a small optional disclosure, with manual paste
  called out as the reliable fallback.
- Reworked the progress rail to distinguish completed, current, waiting-for-confirmation and future
  steps, show `Step n of 14`, and remind the user that progress saves automatically. Resume copy now
  explains that starting over clears wizard progress but does not undo phone changes.
- Defined the complete dark color scheme explicitly (`onPrimary`, `onSurface`, variants and callout
  text), and gave every status, callout, panel and button explicit high-contrast foregrounds. This
  removes the inherited black-on-navy combinations in the prior UI.
- Stable remains the default. Developer Channel and the USB-detection override remain under
  **Advanced settings** with stronger warnings; Debug still requires deliberate confirmation and
  explains separate data plus the three-slot impact.
- Version advanced from 1.0.3 to 1.1.0. The output remains a self-contained portable app image.

Verification on Windows: `:iosSetup:test` **23 / 23** and `:iosSetup:createDistributable` successful
with Temurin JDK 21. The packaged `Nuvio Z iOS Setup.exe` launched and exposed a responsive native
window. Automated screenshot inspection was attempted twice, but the computer-use connector returned
an empty native-app inventory even while Windows reported the window responsive; visual capture is
therefore still a manual/CI artifact review item. Physical end-to-end iPhone setup and macOS runtime
remain acceptance-test work.

Dedicated packaging run `35887695630` passed on Windows and macOS from commit `fb769eabc`.
The verified prerelease payloads are:

- `Nuvio-Z-iOS-Setup-Windows-x64.zip` — 64,887,527 bytes — SHA-256
  `B4CD369546FAC567957EC7CBDB5D29A585462205013C59267EA95A5ABD3373B2`
- `Nuvio-Z-iOS-Setup-macOS.zip` — 70,927,536 bytes — SHA-256
  `4420231AC647E02A354C3C7339BD1E87D10A3A0E57C6A092D1045494919BC230`

Both ZIP central directories were read successfully after download. They contain self-contained app
images, not MSI/PKG installers. The intended publication is installer-only prerelease
`ios-setup-v1.1.0-beta.1`; the SideStore feed workflow excludes `ios-setup-v*` tags.

### Live-test refinements for 1.1.1

The first live 1.1 test found two usability problems before the release was accepted:

1. **Computer check could sit for roughly a minute, then block on poor Wi-Fi.** Apple service,
   registry, `winget` and network probes ran sequentially, and one five-second GitHub `HEAD` failure
   was treated as proof that the computer was offline. The independent probes now run concurrently;
   the optional `winget` fallback is capped at 12 seconds; two network endpoints are checked with
   explicit four-second bounds; and an inconclusive result is a yellow warning that still permits
   Continue. Actual downloads retain their bounded request and actionable retry error. Two tests
   pin weak-connectivity continuation and the unsupported-OS block.
2. **The first visual pass was too dense.** Fourteen sidebar rows, a status pill, a success card and
   a visual-panel success treatment repeated the same state. The rail now shows five calm phases plus
   one current-step label; the page uses a small step breadcrumb; and the duplicate success card and
   poster-like right panel are gone. The instructions sit in one centered readable-width column.
   Numbered actions, exact completion gates and collapsed contextual troubleshooting remain intact.
3. **The old Finish action unexpectedly returned to Welcome.** The final instructions now explain
   in plain language that a refresh renews Apple's seven-day permission while an update installs a
   newer app without removing data. They provide separate exact flows for each, explain that routine
   refreshes do not need the computer or USB, and reserve pairing repair for explicit pairing errors.
   **Complete setup** now opens a dedicated persisted completion page; only the deliberate **Return
   to start** action clears wizard progress. Three new controller tests pin completion, persistence,
   early-finish rejection and reset behavior. The complete setup suite is **23 / 23**.

The corrected portable package is version 1.1.1. Cross-platform packaging run `35905528893` passed
on Windows and macOS from code commit `629261efa`. Both ZIP central directories were read
successfully. The recommended prerelease is `ios-setup-v1.1.1-beta.1`; the earlier
`ios-setup-v1.1.0-beta.1` is marked superseded. Final payloads:

- `Nuvio-Z-iOS-Setup-Windows-x64.zip` — 64,863,389 bytes — SHA-256
  `335690A1F7535BF39270E7BC51FB732C1E34B82157114B0BA1F71F76170A61A8`
- `Nuvio-Z-iOS-Setup-macOS.zip` — 70,903,211 bytes — SHA-256
  `A6C114AEFF4F9F5500760D024220CF8010B0E7CA777108F56AA9E546F19D1746`

### 1.1.2: macOS iPhone detection and refresh-as-recovery copy (2026-09-28)

Branch `claude/ios-setup-1.1.2`, based on the `ios-setup-v1.1.1-beta.1` tag.

1. **Macs never detected the iPhone**, even with Finder showing it. The only probe was
   `system_profiler SPUSBDataType`, which is empty on Apple silicon under current macOS (USB moved to
   `SPUSBHostDataType`), and the communication check was hardcoded to `true`. Detection now queries
   macOS's own usbmuxd (`/var/run/usbmuxd`, plist `ListDevices`, USB entries only; `Usbmuxd.kt`),
   the service iloader itself uses, then falls back to `ioreg -p IOUSB` and
   `system_profiler SPUSBHostDataType SPUSBDataType`. Each probe is logged as `mac_device_probes`.
   Mac transport readiness is now a real socket check. `run()` drains child output while it runs so
   a large report cannot stall until timeout. Connect-page status rows wait for the first probe.
2. **Mac users saw Windows-only troubleshooting.** `guidanceFor` takes `isMac`; Mac Connect help
   covers cable/hub, the Apple-silicon "Allow accessory" prompt, Finder, reset-trust and restarting
   the Mac, and Mac copy never mentions Windows, iTunes or Apple Mobile Device Service (pinned by
   `macGuidanceNeverSendsUsersToWindowsTools`). The Mac Connect page offers **Open Finder**.
3. **The Finish and completion pages read as a chore** ("Every 5–6 days: refresh your apps").
   Maintainer direction: solution, not prevention. The pages now explain briefly why (signed with
   your own Apple Account; Apple limits free-account signatures to 7 days), note that installing an
   update re-signs the app, and give a fix-when-it-breaks path: Refresh All in SideStore (which also
   renews SideStore), or reinstall SideStore with iloader if SideStore itself has lapsed. SideStore
   has no pre-expiry notification (upstream #517/#829 closed without one), so the copy points at
   the days-left counter in My Apps instead of promising a warning. The step is titled
   **You're all set**.

`:iosSetup:test` **29 / 29** (usbmuxd framing, parsing, a fake-socket round trip, USB-report
matching, Mac guidance, refresh framing). Finish, completion and Mac Connect pages render-checked
with a throwaway `ImageComposeScene` harness. Not yet run on a physical Mac.

## Stable release shipped - Mobile 0.5.4-z1+127 / Desktop 0.1.26-alpha-z1+132 (2026-10-04)

The first stable Nuvio Z release is live on both repositories, published by the release workflows in `publish` mode (dispatched
from `main` / `Dev`; the first dispatch on `ae94852e5` / `5fcac0bbf` was refused by the bump-last guard, so the 2026-10-04 ship date was
folded into the bump commits and the branches were force-pushed with lease before the second dispatch).

- **Mobile** `0.5.4-z1`, build 126, serial 127, tag `0.5.4-z1+127`, release commit `8ea9d8341b66d3c3598557097f76481b71b3c93d`. Four signed
  Android APKs plus the unsigned iOS IPA for SideStore (TestFlight upload skipped; SideStore is the iOS path).
- **Desktop** `0.1.26-alpha-z1`, code 46, serial 132, tag `0.1.26-alpha-z1+132`, release commit `88afd59a22b4f8e9201e859ab96380b2bec7fffe`.
  Windows x64 MSI plus macOS arm64 and Intel DMGs (unsigned, not notarized). No Linux packages were shipped.
- **Mobile `main` advanced after the release commit** through the workflow's automated stable `source.json` update, `55214a4e5`
  (`chore(store): update source.json for 0.5.4-z1 [skip ci]`). It is not part of the release commit or the tag; do not rewrite it.
  Desktop `Dev` carries no such follow-up.
- **Post-release docs** (docs only; no product code, release metadata, tag, artifact or feed touched): the product READMEs, both
  `Docs/DEVELOPMENT.md` guides, the README screenshots with `CREDITS.md`, desktop `AGENTS.md` pointers and the SideStore iOS-minimum
  correction landed on top of the release. Every install, release and setup link was checked against the live endpoints. The iOS Setup
  wizard stays on its own `ios-setup-v*` line (README pins `ios-setup-v1.1.2-beta.1`; bump it when a new setup release ships).
- The non-blocking debt list in the entry below is unchanged by the release.

## 2026-10-07 — Desktop performance comparison, canonical seam notes only

Mobile documentation branch `codex/perf-stutter-documentation` records the two desktop seams
in `Docs/PATCH-SURFACE.md`, based on post-release docs `4ea7481cc`. No mobile code changed.
Desktop work stays on `claude/perf-stutter-1` in workspace `.claude-worktrees/perf-stutter`.
Same-runtime, signed-in before/after recordings on battery at 60 Hz completed: targeted poster
scaling and eager Settings index work disappear. Maintainer confirms Settings opens like other
tabs, Home slightly smoother but still very stuttery, and general tab switching still stutters.
Desktop `Docs/PERFORMANCE-STUTTER-2026-10.md` contains the data and limitations. Full desktop
split suite passes: 1,898/1,072/457/49 = 3,476, zero failures/errors/skips/duplicates. Settings fix has not been
carried to mobile. Nothing pushed, merged or published in this continuation.

Next desktop step is prepared separately on `codex/perf-stutter-2`: `c401e1bfc` carries only
Phase 1's off-UI-thread settings-sync startup (`f50962f88`) on top of the measured two-fix
branch. Desktop jar builds and 108 focused sync/auth tests pass. Paired signed-in 60 Hz recordings
both exit normally and observer/MDBList initialization leaves the UI thread. Maintainer did not
notice a visible startup improvement. Hidden-Home step `codex/perf-stutter-3` is now prepared in
desktop `.claude-worktrees/perf-stutter-2` (startup branch frozen at `c7e7bfb10`): `6f27e2eec`
adds the activity/lifecycle gate alone. In the real-host seeded virtual-time harness, hidden Home
stays composed while Library subscriptions fall 21 -> 7 and hero changes/snapshot applies fall
10/182 -> 0/0 per minute; visible control stays unchanged. Jar and 4 focused cases pass. Test copy
`perf-observe-data/apps/after-3-hidden-home` is ready; physical comparison remains pending while
the maintainer is away. Full cumulative regression passes **3,481** (1,903/1,072/457/49), zero
failures/errors/skips/duplicates, all parts and supervisor exit 0; desktop fresh evidence is
`build/perf-home-split-20261007`, recorded product-equivalent HEAD `c5ff5b056`. Canonical seam is
recorded in PATCH-SURFACE; observation tools and later-fix preparation are committed separately.
Class warming and row changes remain separate. See desktop STATUS/report for evidence and limits.

## Final release gate - Stage 1 prepared, QA gates cleared (2026-10-03)

**Release candidate** (frozen product code; every later commit is docs, debug counters, the What's New reorder, the QA-marker removal and
the release bump): mobile Debug 79 = `12806ec9f70bf26684950d2cc7e642899489638c` (product `1c2893ae7`), desktop Debug 85 =
`fa1e9c718921df7ead431445415d28a2cf7acbee` (product `6a93fb605`). Stable releases and the stable `source.json` (blob `e1025b03...`) were
untouched until this entry; backend `pzbpghmmordvzcfbayoh` has all 36 migrations applied, including `202610030001` (join an existing
party) and `202610030002` (`profile_preferences`).

**Final physical QA (maintainer, 2026-10-03, Debug 85 / 79)** - PASSED: Watch Together leave -> Ask to join -> accept on Android and iPhone;
join into a *playing* party on iPhone (after the navigation fix); no second party after the server fix; sync / Away / Back; **screen lock
during an active party raises Away and unlock/return recovers with sync restored (iPhone)**; shared Social on/off across platform families;
Home hero scroll/backdrop; iOS Downloads; Classic playback; general Downloads and playback. **Auth smoke on iPhone Debug 79 and Windows
Debug 85**: wrong-password rejection, correct sign-in, sign-out, account/profile switching and restart persistence all correct. Android auth
smoke was not run. Earlier recorded evidence still valid: automated auth suites (71 mobile / 76 desktop, real-coordinator and MockEngine
regressions), the Phase 9 downloads QA, and the 2026-09-28 Android Downloads pass.

**QA gates cleared (five `qa` markers removed from `changelog.json`, both repos):** Watch Together (lock, Away, return); Away instead of
"buffering"; Downloads library offline (Downloads Overhaul); Downloads on a locked iPhone; Sign-in Reliability.

**P1s resolved this pass:** Home hero backdrop jump; exhausted Instant chain leaving a loading session up (covered by regression tests only -
no deterministic physical repro, none claimed); Watch Together split-brain (migration `202610030001`); Social on/off split per platform family
(migration `202610030002`, W8); iPhone dropped onto the source list when joining a playing party (Debug 85 / 79 fix).

**Remaining non-blocking debt (post-release, none touched by the release):**
- Instant fallback does not cross resolution rows (a spent 4K row ends the attempt although other rows exist).
- A pending seek target is persisted as watch progress (a stalled scrub resumes at a position never reached).
- A guest whose player exits after `Ready` leaves its readiness stuck at `resolving` (`PartySourceRealizer.abandoned` is inert once Ready).
- iOS can hold an ended party across a background (dead socket, nativeCode 53).
- iOS Watch Together can take a few seconds to converge initially, then settles without intervention.
- Stale Watching Now entries and unreaped parties (`party_reap_stale` is deployed but nothing runs it; pg_cron absent) - see the Debug 85 / 79 entry.
- Composition-level hiding for Social off is covered through pure decisions only; `SocialOffGateTest` runs on the desktop host.
- iOS has no free-space preflight (-1); the iOS downloads folder migration was waived, not tested.
- Linux CI native `frame_copy_test.c:36` failure (before Kotlin, pre-existing); load-flaky desktop tests listed in memory.
- Performance work (`claude/perf-phase-1`, `-2`) is unmerged and deferred.

**Stable metadata to be applied by the release bump commit:** desktop `0.1.26-alpha-z1`, code 46, serial 132, tag `0.1.26-alpha-z1+132`
(MSI ProductVersion `2.0.132`); mobile `0.5.4-z1`, build 126, serial 127 (already reserved - not incremented), tag `0.5.4-z1+127`. Desktop
ships three installers: Windows x64 MSI, macOS arm64 DMG and macOS Intel DMG. The iOS Setup wizard is a separate release line.

## Debug 85 (desktop) / 79 (mobile): the iPhone source-list rejoin, root cause found and fixed (2026-10-03)

**Supersedes the "OPEN - P1 until a log explains it" paragraph of the Debug 84 / 78 entry below.** The Debug 78 iOS export carried the first Kotlin
log (`kotlin-*.log`, `KotlinLogProbe`) and it named the path. Awaiting a device retest; see the fix status at the end.

**Evidence (iPhone, party `a0eb0c4e` hosted by Android, host playing, 19:08):**

    19:08:53.202 handoff: attempt=1 candidate=[TB] ComeTorz 2160p          route navigates to the player
    19:08:53.389 realization Resolving->Ready by=player-launch              player composed, mediaLoaded=false
    19:08:53.458 loading session close reason=leave_to_details              256 ms after the hand-off
    19:08:53.673 give up to source list: path=back_from_quality_sheet ... realization=Ready
    19:08:53.698 peer status buffering engine=libmpv/NoSource               the player was still alive

The Swift session log has **no touch** between the Ask to join (19:08:42.979) and 19:09:03.647, so the leave was automatic. Realization was healthy
(`party source matched ... tier=ExactRelease`, Matching -> Resolving -> Ready in ~3 s). The earlier Desktop-host reading (iPhone stuck at `resolving`,
never `ready`) is this: the player was launched and the stream route then walked away from it. `SharedSocialPreference reconcile ... outcome=Migrated`
is also in this log (the shared Social migration ran on-device).

**Cause.** The stream route's return effect (`StreamDestination`, keyed on `autoPlayStream` and `navController.currentRoute`) read "this route is
current again and playback was handed off, with no failover signalled" as "the user came back" and ran `leaveToDetails()`. On iOS `NuvioNavigator`
hands `navigate` to the native stack (`onExternalNavigate`) and does **not** add the route to its own back stack, so for the length of the native
push `currentRoute` still names the stream route while the player is already composed and running. The only guard was `currentRoute != route`. Why a
playing host widens the window (constant party-state updates during the push) is a hypothesis; the paused-host joins did not reproduce.

**Fix.** The player's existence is said, not deduced: `StreamsRepository.beginPlayerLaunch(launchId)` at each of the three hand-off sites,
`notePlayerEntered` / `endPlayerLaunch` from a `DisposableEffect` at the top of `PlayerDestination` (ends only on disposal, however the player is left),
and the return effect defers while `hasOutstandingPlayerLaunch()` and is re-keyed on `playerLaunchRevision` so the player's disposal re-runs it. A launch
whose player never composed stops counting after 10 s (`PLAYER_LAUNCH_GRACE_MS`) so a failed navigation cannot hide a real return. A failover signal is
not consumed while the player is outstanding. `leaveToDetails(reason)` and the return effect log their reason. `PlayerLaunchOutstandingTest` (10).
Shared code: both families.

**Validation on the heads.** Desktop `6a93fb605163e8e19df61a766307179260763554`: split rest/playback/downloads/e2e = 1888/1072/457/49 = **3466**, 0 failures/
errors/skips, 0 duplicates. Mobile `1c2893ae748280b03045f21240de61273aa4fdf3`: host **3511**, 0 failures/errors, 6 policy skips; `:androidApp:compileFullDebugKotlin`
passes. Later commits are docs and the debug counters only.

**Published (prereleases, stable untouched).** Mobile `debug-v0.4.13-z1.79` -> `12806ec9f70bf26684950d2cc7e642899489638c`, run 37139629933: Android `androidApp-full-debug.apk`
(`com.nuvio.app.z.debug`, `0.4.13-z1.79`, versionCode 125079, sha256 `695eaf81...cf0`... verified `695eaf81f9d2d0580887c7bbbde2aed3511fdfb6428c6d73d25182403c6de0bb`); iOS
`Nuvio-Z-iOS-0.4.13-z1-79-debug-unsigned.ipa` (CFBundleVersion 79, CRC ok, 93097969 bytes, sha256 `e4c562793fd1705253693390d7b1ffaf10bb9fb96149854b2529aa3d9d361cf0`, matches
`SHA256SUMS-Debug.txt` and the debug feed; the new return-effect strings are in the binary). Desktop `debug-v0.1.23-alpha-z6.85` -> `fa1e9c718921df7ead431445415d28a2cf7acbee`, run
37139632181: `Nuvio-Z-Debug-Windows-x64-0.1.23-alpha-z6.85.msi` (ProductName `Nuvio Z Debug`, ProductVersion `1.45.85`, sha256
`6762fd9ad8161bf2116f6c20b2275054326210dc288649463fc5b983b82bb41f`, re-hashed locally) and the macOS arm64 DMG (sha256 `fa0f3e5f3cdfb82bd3ae22918d47b620ce35dc98bc9d05bc817002f1fd72536a`).

**Post-release follow-up (P2, found 2026-10-03, deliberately NOT in this release): stale Watching Now and unreaped parties.** A friend's Watching Now entry (Main Debug,
Lioness, paused) stayed on screen after its device stopped heartbeating; a manual refresh cleared it. The server already hides presence older than 90 s
(`social_get_state_v2`), but a stale presence is the *absence* of a write, so no realtime invalidation fires and the client list never expires - each item carries
`heartbeat_at` and the client never checks it. Separately, `party_reap_stale()` is deployed but **nothing runs it**: pg_cron is not installed on `pzbpghmmordvzcfbayoh`
(migration `202609030002` only schedules it when the extension exists) and no deployed function calls it, so party cleanup is lazy (a member's `party_get_active`),
and Watching Now's `party_member_count` counts open member rows without checking freshness. Proposed: (1) client drops Watching Now items older than 90 s and
re-polls periodically while Social/Home is visible; (2) call a throttled `party_reap_stale` from `social_get_state_v2`, and count only fresh members in the party
grouping. Not implemented; the data was clean at the time (0 stale member rows, 0 open rows in ended parties).

**Retest on Debug 85 / 79:** leave -> Ask to join -> accept with the party **playing**, on iPhone, several times, and once with the host paused. Success is the
iPhone landing in the player and catching up. If it still fails, the new `kotlin-*.log` will now show `return effect deferred` / `return inferred` and
`leave to details: reason=...` with the route stack.

## P1 fix pass on Debug 83 / 77 -> Debug 84 (desktop) / 78 (mobile) (2026-10-03)

Found in physical QA on the Debug 83 / 77 pair. Branch `claude/rc-p1-hero-loading-fix` in both repositories, cut from
`codex/rc-p1-desktop-final` (7a7444e64) and `codex/rc-p1-final-qa` (7c547280c). Only the items below changed; frozen release
notes, README prose, QA flags, stable metadata, ship dates and performance work are untouched.

**Fixed**

| # | Defect | Fix |
| --- | --- | --- |
| 1 | Home hero backdrop jumped ~0.3 x hero height (180-200 px on phones) on the first scroll: `heroScrollOffsetPx` read `firstVisibleItemIndex > 0` as "hero gone", but since Phase 9 item 0 is the zero-height offline banner. | Offset now read from the `home_hero` item in `layoutInfo.visibleItemsInfo` (`HOME_HERO_ITEM_KEY`). Parallax constants unchanged. 6 tests. Shared, so both families. |
| 2 | An exhausted Instant chain (one-candidate chain + `NeverStarted`) left a loading session up 25.8 s and routed as a user Back. | `resolveAutoChainFatal` closes the handed-off session and signals the stream route's source-list exit (path `chain_exhausted_from_player`); the player's own overlay opener is held off while the request is pending. Every `PlaybackLoadingController` open/close logs token and reason. 4 tests. |
| 3 | Watch Together split-brain: approving an Ask-to-join against a host already in a lobby-created party built a second party and evicted the host (host role went to the next member). | Backend migration `202610030001` (DEPLOYED to `pzbpghmmordvzcfbayoh`): `party_promote_presence_internal` returns the host's own live party; stale membership still retired; live guest -> `party_membership_conflict`; full party refused; an active member's readiness is not rewound. Approval path gets the guest guard. pgTAP `join_existing_party.sql` (38) fails 30/38 without it. |
| 4 | Social on/off was two preferences (one per platform family blob): a profile OFF on a phone stayed ON on the desktop, still showing Social, Watch Together controls and publishing presence. | One canonical value per profile in the Z backend (`profile_preferences`, migration `202610030002`, DEPLOYED), read/written by every platform; family blobs no longer export/import/observe it. One-time set-if-absent migration: one answer is used, agreeing answers stand, **disagreeing answers become ON**. Offline changes stay pending and outrank the backend. `publishPresence` refuses when off. See Z-FEATURES W8. |

**Diagnostics added (not a fix)** - the iOS source-list report below. `giveUpToSourceList` and `resolveAutoChainFatal` log path, party and
realization state. iOS Debug builds now write every Kotlin log line to `Documents/nuvio_diagnostics/kotlin-<epoch>.log`
(`KotlinLogProbe`, iosMain only: **first compiled by the Debug 78 iOS CI build**, not by any local suite).

**Source SHAs.** Desktop `4774df864d655f3b11b986d42531fbc5babea345`, mobile `6c2594032668ab86e0687a7d2deb637557454c42`; later commits are
docs and the debug counters only. Backend repo `nuvio-z-backend` branch `claude/ios-watch-together-hardening`: `90b8230` and `8a4dbe7`.

**Published (prereleases, stable untouched).** Mobile `debug-v0.4.13-z1.78` -> `00d1b84e4856afaae3415941931914feca2a93ee`, run 37133566992 (all four jobs
pass, including the first compile of `KotlinLogProbe` in the iOS build - its queue label is in the IPA binary): Android `androidApp-full-debug.apk` (`com.nuvio.app.z.debug`,
versionName `0.4.13-z1.78`, versionCode 125078, sha256 `e383091d...138e`); iOS `Nuvio-Z-iOS-0.4.13-z1-78-debug-unsigned.ipa` (CFBundleVersion 78, bundle id `com.nuvio.app.z.debug`,
CRC ok, 93088692 bytes, sha256 `1e1cadddf131de7415d29c49646aebe99df85cd61b6832777a9c7f053ce29b2c`, matches `SHA256SUMS-Debug.txt` and the debug feed entry). Desktop
`debug-v0.1.23-alpha-z6.84` -> `a5574471fb0a1bec414ee1a61398b8428063c3ab`, run 37133569390: `Nuvio-Z-Debug-Windows-x64-0.1.23-alpha-z6.84.msi` (ProductName `Nuvio Z Debug`, ProductVersion
`1.45.84`, 256676056 bytes, sha256 `4728038d...f31b`, re-hashed locally) and the macOS arm64 DMG (sha256 `0e954eea...b656`). Stable `source.json` is unchanged from the Debug 77 base.

**Validation on those heads.** Desktop split `rest/playback/downloads/e2e` = 1878/1072/457/49 = **3456**, 0 failures/errors/skips, 0
duplicates. Mobile host **3501**, 0 failures/errors, 6 policy skips; `:androidApp:compileFullDebugKotlin` passes. Backend `supabase db
reset` + `supabase test db`: **18 files / 403** pass. The desktop `rest` part took 1129 s of the fixed 1200 s task timeout (an earlier run timed out
while Docker/pgTAP shared the machine - not a test failure; its XML was unusable and the part was re-run clean).

**OPEN - P1 until a log explains it: iPhone rejoin into an actively PLAYING party.** After an accepted Ask-to-join the iPhone is dropped on the normal
source list; into a PAUSED party it joins correctly. Evidence (desktop host log + backend, 2026-10-03 17:11-17:15): realization completed in
~8 s every time and the iPhone published player `resolving` but never `ready` in the two playing joins (source match empty -> media never loaded);
Android joined the playing party fine; the only code branching on host status at start is `shouldStartParkedForParty` (guest opens playing vs parked);
before the first join the iPhone still held an ended party (37ba2080). `JoinIntoPlayingPartyOrderingTest` (6) pins that no transport event can re-arm
the launch, drop a held realization or produce a fallback answer - so the cause is on the player/route side. **Next step:** reproduce on Debug 78 and read
`kotlin-*.log` from the Files export.

**Post-release follow-ups (P2, not changed here):** Instant fallback does not cross resolution rows (a spent 4K row ends the attempt although other
rows exist); a pending seek target is persisted as watch progress (a stalled scrub resumed at a position never reached); a guest whose player exits after
`Ready` leaves its readiness stuck at `resolving` (`PartySourceRealizer.abandoned` is inert once Ready); iOS can hold an ended party across a
background (dead socket, nativeCode 53); composition-level hiding for Social off is covered through its pure decisions only (no UI test), and
`SocialOffGateTest` runs on the desktop host (the Android host has no preference storage).

## Final RC P1 corrections — READY FOR FINAL DEVICE QA (2026-10-03)

| Repository | Active correction branch | Exact combined QA base |
| --- | --- | --- |
| Mobile | `codex/rc-p1-final-qa` | `9aea28b5c1de7fad288e9de2ef7d601bedb68cdf` (Debug 76) |
| Desktop | `codex/rc-p1-desktop-final` | `53e67e6027c2d2a69b556734a4796f3a19033537` (Debug 82) |

Isolated worktrees: `.codex-worktrees/rc-p1-mobile` and `.codex-worktrees/rc-p1-desktop-verified`.
Validated product heads: mobile `427c3e0e78e6f8f5e250bf40375083bf30b9f3a6`, desktop
`23b908ca9caab5a6311a8e885f952e5cbcf8d965`. Subsequent changes are docs and Debug counters only.
All three P1 corrections and both narrow P2 tooling fixes are implemented. Mobile
host: **3470**, zero failures/errors, six policy skips; exactly those six pass separately
under full distribution. Desktop: **1849 + 1062 + 457 + 49 = 3417**, zero failures,
errors, skips or duplicate cases. Social: **16 real-repository regressions x 5 repetitions
per repository**, all pass, including ordinary and A -> B -> A switches, stale errors,
thrown session failure and twenty overlapping switching rounds per repetition.
What's New/storage: mobile **47**, desktop **48**, all pass. Changelog CLI **23** and
SideStore **6** Python tests pass; CLI also passes with the exact CPython 3.12.3 parser.
Android full Debug and unsigned full release/R8 packaging pass; Mobile CI 37118806274 passes.

Scraper stress: **11 independent JVMs, 11000 rounds, 352000 executions**, zero failures,
timeouts or missing-VM diagnostics (one Gradle JVM plus ten standalone JVMs). Only
native create/close is serialized. The ten-runtime host barrier proves evaluation
and async host work remains concurrent. The exact native lost-update interleaving
is inferred; the unsynchronized JNI lifecycle source and cached-VM failure are proved.
Desktop hosted CI 37119440403 retains the pre-existing Linux frame_copy_test.c:36 failure
before Kotlin; Windows MSI and global changelog jobs pass. No unrelated native fix is taken.

Global catalogs are byte-identical between repositories and unchanged from 76/82;
global event #1, mobile serial 127, all five physical-QA flags and all unreleased ship
dates remain intact. Maintainer confirms no physical QA has passed. Performance work,
stable versions, stable publication and stable feeds are untouched.
Evidence: `.rc-investigation/rc-p1-20261003` in the workspace parent.


## Published final QA candidates

| Platform | Branch | Immutable tagged build SHA | Version / build | Workflow |
| --- | --- | --- | --- | --- |
| Mobile | `codex/rc-p1-final-qa` | `2f168c9b0010cd9c0e5bd98cf0981629962241c6` | `0.4.13-z1.77`; Android `125077`, iOS `77` | [37120475431](https://github.com/Zokaper/nuvio-z/actions/runs/37120475431) |
| Desktop | `codex/rc-p1-desktop-final` | `3031513b2f71c524f2c9dfb6162b7f1bd9a8fc73` | `0.1.23-alpha-z6.83`; Debug `83`, MSI `1.45.83` (base code `45`) | [37120482755](https://github.com/Zokaper/NuvioZDesktop/actions/runs/37120482755) |

Tags: `debug-v0.4.13-z1.77` and `debug-v0.1.23-alpha-z6.83`. Both workflows passed.
Tag SHAs are exact; subsequent branch handoff commits change documentation only.

- [androidApp-full-debug.apk](https://github.com/Zokaper/nuvio-z/releases/download/debug-v0.4.13-z1.77/androidApp-full-debug.apk) — 156262833 bytes; SHA-256 `bf141ad3969d9810ccd1965ced942ebd60563514de61a4046b9b13235c8bb90f`.
- [Nuvio-Z-iOS-0.4.13-z1-77-debug-unsigned.ipa](https://github.com/Zokaper/nuvio-z/releases/download/debug-v0.4.13-z1.77/Nuvio-Z-iOS-0.4.13-z1-77-debug-unsigned.ipa) — 93055666 bytes; SHA-256 `7946592695022306745ed7e3f4f97ea5ad6d763a7b5803d0e3e312f88948678e`.
- [Nuvio-Z-Debug-macOS-arm64-0.1.23-alpha-z6.83.dmg](https://github.com/Zokaper/NuvioZDesktop/releases/download/debug-v0.1.23-alpha-z6.83/Nuvio-Z-Debug-macOS-arm64-0.1.23-alpha-z6.83.dmg) — 251873009 bytes; SHA-256 `01a6c15aa0ad450708b3a6c1a1ed656d92cd5b4932f067c5d2291469b863a8bd`.
- [Nuvio-Z-Debug-Windows-x64-0.1.23-alpha-z6.83.msi](https://github.com/Zokaper/NuvioZDesktop/releases/download/debug-v0.1.23-alpha-z6.83/Nuvio-Z-Debug-Windows-x64-0.1.23-alpha-z6.83.msi) — 256631000 bytes; SHA-256 `a11ec4ceaf01017d9a128b416d5317dbc3b1d44a6dd8646aa51dc592d685ebef`.

All four downloaded packages match GitHub asset size/digest. Mobile hashes also match
SHA256SUMS-Debug.txt. APK identity/code/version and existing Debug signing certificate pass.
IPA CRC, unsigned app, bundle `com.nuvio.app.z.debug`, version/build `0.4.13-z1.77`/`77`,
minimum iOS 16.1 and Files sharing/open-in-place settings pass. MSI identity is
`Nuvio Z Debug` / `1.45.83`. macOS arm64 DMG mounting, Debug bundle, architecture and
pinned native runtime checks pass in its workflow.

Official Debug SideStore feed points to the new IPA, size **93055666**, SHA-256
`7946592695022306745ed7e3f4f97ea5ad6d763a7b5803d0e3e312f88948678e`.
Stable source blob remains `e1025b0386bbd8a16ade476fbc271a681c2ff542`, identical to Debug 76
and the pre-build snapshot. Stable and helper feeds were not modified.

Separate [iOS gate 37120559532](https://github.com/Zokaper/nuvio-z/actions/runs/37120559532)
passes Swift lifecycle regressions, device and simulator frameworks and unsigned Xcode on
the exact Debug 77 build SHA. Earlier gate 37118806451 was canceled by the counter push's
branch concurrency policy; this final full gate supersedes it.

Classification: **READY FOR FINAL DEVICE QA**. No physical acceptance has passed;
all five QA flags, mobile serial 127 and unreleased ship dates remain unchanged.
No stable publication or performance integration. Use the additional P1 tests and
the complete unchanged broader matrix in mobile `Docs/RC-P1-FINAL-QA.md`.

## Global What's New - release-event changelog (2026-10-02, branch `claude/whatsnew-global`)

Owner: Claude, in isolated worktrees; Codex's frozen RC untouched. Branch `claude/whatsnew-global` in
both repos, cut from the frozen RC docs heads (mobile `85a29d374`, desktop `bc0434882`), so it merges
into `claude/ios-watch-together-hardening` as new commits only. No performance, auth, playback, Social,
Watch Together, Downloads or stable-release change. The planned desktop transition release was dropped
by the maintainer: `z6` users hold only `last_seen_version`, which the new code migrates by itself.

- `changelog.json` is a list of **release events** (global `seq`, optional `summary`, per-platform
  `ships` with version / serial / date), byte-identical in both repos. Debug notes moved to a per-repo
  `changelog-debug.json`. Rules (eligibility, seen state, migration, fresh install) live in
  `WhatsNewSelection.kt` and are summarised in `Docs/Z-FEATURES.md` C21 and `AGENTS.md`.
- Fresh installs no longer open on What's New: Settings -> What's New shows **New** until opened.
- The next release is **seq 1**: desktop `0.1.26-alpha-z1` serial **132**, Android/iOS `0.5.4-z1`
  serial **127**, all `unreleased`, with the curated notes. Five entries carry `qa` markers (iPhone
  lock/Away, auth smoke, iOS downloads); `check-changelog.py check` refuses to release until they are
  removed after the matching physical pass.
- Tooling: `check-changelog.py validate | check | notes | compare`, same `--family/--serial` interface
  as before; `scripts/test_check_changelog.py` (20 tests); CI job "Global changelog" compares with the
  other repo's same-named branch; release workflows compare with the other trunk, ship dates aside, and
  pass `--version`.
- Verified: mobile full host **3,454 / 0 failures / 0 errors / 6 policy skips** on `1b86b6f76`; focused
  What's New + store registry + settings hub 59/59.

Remaining: physical preview on debug 76 (Android/iOS) and desktop 82; mirror each family's ship date
into the other repo after its release; integrate by merging this branch into the RC in both repos.

## Frozen RC — READY FOR DEVICE QA (2026-10-02)

Codex is the sole implementation owner. No new production changes were needed in this
continuation: final auth/session-authority corrections were already committed and fully
validated by the previous session. This pass inspected clean RC trees, retained all history,
reran the full suites and built fresh DEBUG packages. Performance refs/worktrees untouched;
no reset, stash, clean, rebase, stable version bump, stable release or stable feed change.

| Repository | Candidate build branch | Frozen source SHA | Immutable debug tag |
| --- | --- | --- | --- |
| Mobile | claude/ios-watch-together-hardening | f172bfb6d0cc6a31f33a675de96dc81d480b3945 | debug-v0.4.13-z1.75 |
| Desktop | claude/ios-watch-together-hardening | 0707ccc20e73d8298ddc0b271c56d8366b9c39ad | debug-v0.1.23-alpha-z6.81 |

The tags resolve to these exact commits. Later working-branch handoff commits are docs only;
use these tagged sources for acceptance. Frozen heads differ from previous fully tested
product heads only in docs and debug counters. No performance integration or new optimization.

Fresh mobile: full host **3440**, 0 failures/errors, 6 policy skips; the 6 service cases pass
separately under full distribution (no skips). Auth **71**, WT/player **764** (same six skips),
profile/setup **185**, updater **53** pass. Android DEBUG and unsigned release/R8 pass;
source CI 36992987000 passes. Swift lifecycle regression job passes. Explicit iOS device +
simulator frameworks and unsigned Xcode validation **36993697720** all pass on the frozen SHA.
Fresh desktop: complete disjoint rest/playback/downloads/e2e **1814/1062/457/49 = 3382**,
0 failures/errors/skips/duplicates. Focused WT/player **709**, profile/setup **233**, updater
**75** pass; Windows compile/package passes. No assertion was weakened and no load-flake
rerun was needed. Initial sandbox-cache-denied launch is retained but is not test evidence.

DEBUG package workflows **36992999303** (mobile) / **36993003442** (desktop) both succeed.
All four downloaded packages independently match published GitHub size/SHA-256; APK/IPA
also match checksum manifest. Android: **0.4.13-z1.75 / versionCode 125075**; iOS:
**0.4.13-z1.75 / build 75**, unsigned SideStore IPA. Both identify as com.nuvio.app.z.debug /
Nuvio Z Debug. Windows: **1.45.81**, Nuvio Z Debug MSI; macOS arm64 Debug DMG also verified.
IPA CRC/plist/Files export checks pass. Canonical debug SideStore feed matches build 75,
size 92978864 and SHA-256 4eb43d6acd46179b666beb01b957cd59e2522539c504e996fcc5478563254b69.
Stable source.json blob is independently unchanged. Artifacts and the exact QA matrix:
mobile branch **Docs/RC-DEVICE-QA.md**. Local proof: ../.rc-investigation/release-mode-20261002/.

Remaining risk: Linux CI **36992999077** fails native frame_copy_test.c:36 (player != NULL)
before Kotlin tests, reproducing the retained failure. Native/CI paths unchanged; runtime
factory availability is still an unproven hypothesis. Do not count that job as Kotlin success.
Windows full matrix and Windows/macOS package gates above are separate successful evidence.

Maintainer confirmed **no additional recent physical testing** on 2026-10-02. Recent missed
acceptance: iPhone quiet foreground; Home/Away and lock/Away pause; catch-up/return readiness;
overlapping holds; auth/email/session replacement and profile gate; active Downloads + Classic
entry/exit/subtitles/lock/relaunch/offline playback. These block stable release until accepted.
No newer diagnostic export beyond ios-reconn-logs/3; diagnostics retained without speculative
transport edits. Fixed recovery defects already covered: heartbeat carryover and competing
SDK/adapter rejoin. Native receive code 53 alone does not establish the initiating root cause.

CURRENT iOS Downloads is implemented with background URLSession, a 30-item submission window,
task adoption/integrity and device-wide library storage. Prior device evidence includes ~42
valid completed episodes while locked; later notification/store deadlock is fixed in this RC.
Current-head hardware acceptance remains mandatory. No nonfunctional exposed stub is known;
a reproduced current failure blocks release instead of being silently shipped.
Known iOS limitation: free-space preflight returns unknown (-1); mobile-data policy is
enforced per native request. Low-space failure/integrity needs device QA; no new feature work.

Classification: **READY FOR DEVICE QA**. Physical acceptance
is not claimed. Stable publishing still requires explicit acceptance and release instruction.

## Release-mode preparation (historical) — 2026-10-02

Owner: Codex, sole RC implementation owner. Active branch in both repositories:
`claude/ios-watch-together-hardening`. Performance work is deferred and untouched.
Previous session ended with clean trees and one local documentation commit each.
Auth correctness is complete on product heads mobile 439835c8e / desktop dea699978;
no new production defect has been established in this continuation.
Coordinated build-only mobile run 36897072101 has now succeeded, including unsigned IPA;
publication, TestFlight and stable source update were skipped.

Preparing regular DEBUG 75 mobile and DEBUG 81 desktop from combined candidate heads.
Only debug counters change; stable version files and feeds remain untouched.
Full relevant suites will be rerun on these candidate heads; inherited exact-product matrix
is retained below. Candidate build source SHAs and verified artifacts will be recorded after
completion. Do not use the older 74/80 pair to accept the corrected auth candidate.

Current iOS Downloads is implemented, not a known nonfunctional exposed stub: retained
background URLSession, 30-item submission window, task adoption, response integrity and
device-wide library storage. Prior physical evidence: ~42 episodes completed while locked (Phase 9).
The later diagnosed main/store notification deadlock is fixed in this RC, with Swift regression
coverage. Current-head hardware transfer, pause/resume, lock/relaunch and offline playback
remain mandatory acceptance; a current reproducible failure blocks release.

No new diagnostic export exists beyond ios-reconn-logs/3. Recovery defects already reproduced
and fixed: outstanding heartbeat carryover and SDK/adapter competing rejoin. Latest physical
capture retains one channel and recovered successfully. Lock/Away pause and return-readiness
acceptance remain release-blocking pending logged current-head hardware retest. Spontaneous
quiet-foreground reconnect still needs acceptance; native numeric socket code 53 alone does
not establish a network root cause. Diagnostics stay enabled; no speculative reconnect edit.

Classification is pending debug package gates, then READY FOR DEVICE QA only. No stable
release is authorized; physical acceptance and the known Linux native fixture failure remain
explicitly tracked. See Docs/RC-DEVICE-QA.md for the execution matrix.

## RC auth correction validation — 2026-10-01

Owner: Codex; both active branches: `claude/ios-watch-together-hardening`.
Frozen product heads: mobile `439835c8ec4913e654cceafdfa6aaa56e2c679fb`,
desktop `dea69997826a2a57b805b65cb85ed7a18f623aec`.

Mobile: full host 3440, zero failures/errors, six Play Store policy skips; auth 71,
WT/player 764 (same six skips), profile/setup 185, updater 53. All six service cases pass
under full distribution. Android debug and unsigned release/R8 pass. Explicit iOS device
and simulator frameworks, Swift lifecycle regressions and Xcode app pass (36897067682).
Coordinated build-only Android ABI artifacts pass with independently matched hashes;
unsigned release IPA remains running (36897072101), TestFlight skipped.

Desktop: complete disjoint rest/playback/downloads/e2e matrix 1814/1062/457/49 = 3382,
zero failures/errors/skips and zero duplicates. First rest run had one unchanged scraper
concurrency 60s timeout; four isolated unchanged probes and the entire rest rerun pass.
No scraper source, deadline or assertions changed. Focused auth 76, WT/player 709,
profile/setup 233, updater 75 pass. Local Windows compile/MSI and build-only Windows plus
macOS arm64/x86_64 family pass (36897075909); all three installer hashes independently
match its manifest. Linux CI 36897043064 remains red at native frame_copy_test.c:36,
player construction, before Kotlin tests; unchanged native/CI paths. Missing playbin/appsink
runtime factories are a hypothesis, not proven. Never count that job as Kotlin success.

Unmodified Gemini heads were rejected. Codex corrected the six reproduced production races
and the AppGate/profile, token-consumer, SDK error-parser, automatic refresh/storage and
clear-status reentry boundaries directly on the RC. Production review now passes the ten-item
checklist through actual coordinator and pinned-SDK/MockEngine regressions. Credential-response
provenance precedes import; case-insensitive primary-email matching is an additional check.
Remote validation uses raw captured-token HTTP without SDK Auth error-parser side effects.
Storage restore, refresh, import, clearing and publication check current authority.

Gemini refs and Claude performance work remain untouched. The mistaken prompt caused no
performance edits, commits or builds: only empty refs/worktree were created and removed.
Both RC worktrees were verified clean of accidental performance modifications. No stable,
feed or debug-counter change. Exact integration history and defects: canonical
`Docs/AUTH-CORRECTED-REVIEW.md` (desktop: `../nuvio-z/Docs/AUTH-CORRECTED-REVIEW.md`).

Physical iPhone WT acceptance remains OPEN: Home/Away pause; return waits for guest readiness
and resumes smoothly; lock/Away pause; unlock/return recovery; quiet foreground without
spontaneous reconnect. Auth smoke remains OPEN on desktop+iOS, Android where practical:
wrong then correct password; logout then email login; authenticated restart; anonymous to
email; browser/code login. RC is NOT accepted. Next regular debug pair waits for all build
gates; publish only existing prerelease/debug channels, never stable. Preserve main's newer
SideStore/feed state on eventual promotion. Historical entries below are not current status.

## Corrected Gemini auth review — integration rejected (2026-10-01)

Active mobile/desktop RC remains `claude/ios-watch-together-hardening`. Exact Gemini heads
`ce987581e0a8cced00af82f6d7b7ea67dcd21555` / `16577dba5bf8941d2986e1e98e9692948cd99ede`
were independently reviewed and are NOT approved/merged. `Docs/AUTH-CORRECTED-REVIEW.md`
records all ten acceptance items and required corrections. Exact production-source harness
reproduces validation publishing A after completed sign-out, delayed sign-out wiping B,
delayed RefreshFailure clearing B, stale login error after successful newer attempt,
unsanitized exception diagnostics and stale validation refreshing current SDK session B.
AppGate now consumes the reducer but selects captured profiles before identity cache reload;
its authenticated path can use the previous identity's profile list. Both auth blobs match.

Actual head reducer suite: 23/23 passed. Six adverse production-source assertions reproduced
with controlled SDK/storage/resource/logger neighbours and real coroutines/atomicfu; not a
real server/device/full Gradle pass. Evidence: `../.rc-investigation/auth-corrected-audit/`.
No production fixes, auth merge, performance merge, counter bump, CI dispatch or publication.
The conditional merged-head matrix and next regular debug pair remain pending a clean review.
Existing debug 74/80 and main's SideStore feeds remain unchanged. Case-insensitive primary
email comparison matches normal Supabase password lookup, but proves account identity only,
not the originating request/session; same-email old session provenance remains untested.

Older desktop auth CI 36829662346 re-read: Windows MSI succeeds; Linux native frame-copy
construction fails before Kotlin tests. Runtime factory availability is the leading hypothesis,
not proven; diagnose playbin/appsink and rerun without skipping. No new native regression claim.
All five iPhone Home/return/lock/unlock/quiet-foreground WT acceptance checks and desktop+iOS
(Android where practical) wrong→correct password/logout→login/restart/anonymous→email/browser
or code auth smoke remain open. RC is not accepted; no stable publication.

# Nuvio Z Status

Last updated: 2026-10-18

## RC convergence audit / auth integration gate (2026-10-01)

Release owner: Codex; mobile and desktop RC remain `claude/ios-watch-together-hardening`.
Audited heads: mobile `e77954662e8d9cefffcc38ecd5da0d2c45cecead`, desktop
`9085e881b936be7dd2c5bd15fd2eccf7937fc975`; source-identical to Debug 74 / 80 except docs.
GitHub release targets, successful debug/iOS builds, asset digest metadata and canonical
main debug feed 74 rechecked. Stable publication and physical iPhone lock/Away/return
acceptance remain blocked. No behavior, backend deployment, debug counter or performance change.

Canonical audit, provisional auth findings, exact validation matrix and promotion sequence:
`Docs/RC-CONVERGENCE-AUDIT.md`. Gemini origin auth tips `e81280ffb` / `02524bb2e` are
NOT approved/merged: actual branch-machine reproduction confirms stale validation can
reauthenticate after sign-out or reject a newer account, and in-flight auth adopts any
session identity. Also review operation failure epochs, publication/storage ordering and
full-identity logging. Final rebased SHAs/test evidence requested; Gemini branches untouched.

Desktop current CI fails before Kotlin tests at the pre-existing Linux native frame-copy
fixture; Windows MSI passes. Full split-suite evidence is owed on the final auth merge
(416 focused tests on 80 are not the full suite). Explicit iOS dispatch is required after
auth integration because commonMain auth paths are outside its push filter. Mobile pure
runner group 1 passes 284 tests, group 2 reproduces its known standalone compile gap.
Feature S10's stale readiness/member-write claims and agent named-base pointers corrected.
Mobile source base is 0.5.4-beta, desktop 0.1.26-alpha; debug version labels remain unchanged
until the final stable metadata commit. Reserved next stable serials: mobile 127, desktop 132.

## Home/lock Away acceptance and return readiness (2026-10-01)

Active mobile/desktop branch: `claude/ios-watch-together-hardening`. Maintainer's diagnostic IPA
`8658c6576` + desktop host containing durable Away policy physically passes foreground recovery
without the prior rejoin churn. Home pauses correctly; lock shows Away but fails to pause;
return resumes the host before the iPhone catches up. Lock remains an acceptance blocker.
Source export: `../ios-reconn-logs/3/nuvio_diagnostics/watchparty-1790831734048.log`.
Away RPCs succeed in 184/186 ms and returns in 335/281 ms. Socket recovery retains channel
instance one, with no adapter replacement/rejoin competition. Background socket loss is still
observed; the maintainer accepts the recovered behavior. No new reconnect changes in this pass.

The tested desktop MSI was the previous build-only stable artifact. Its workflow did not enable
debug tools, and `AppData/Roaming/Nuvio Z/logs` is absent. Exact Home/lock member inputs cannot be
reconstructed from the iPhone transport-only export. Do not claim a measured lock root cause.
The existing eligibility policy accepts every nonterminal readiness state, including disconnected,
with an active durable lease; left/failed remain excluded. Two independently reproducible reactor
hazards are addressed: consuming a skipped pause edge without retry, and one automatic hold
resuming through another. Fresh policy diagnostics record connected/ready/away_since, roster,
eligibility output, host intent and return readiness for the next physical comparison.

Return now withdraws stale playback readiness at the lifecycle edge, keeps it withdrawn across
socket recovery/catch-up, then reports a fresh ready engine. Host recovery reuses startup/seek
positive peer readiness, the 400 ms stall-recovery settle and the existing 12 s ceiling. No new
fixed delay or source re-resolution. Shared fix mobile `211ed26a3`, desktop merge `889209050` via `5a0384cdc`.
Final mobile host suite: **3,395 tests / 0 failures / 0 errors / 6 skipped**, including the
9 new common regressions and 4 adapter recovery cases. Existing real-SDK reconnect cases pass.
Desktop Kotlin compile and focused suite: **416 tests / 0 failures / 0 errors / 0 skips**.
Regular debug **74** (Android/iOS) published from `d2bb3f542`, run `36822400793` succeeded:
https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.4.13-z1.74 . Regular desktop debug **80**
published from `5b75a12e7`, run `36822781351` succeeded:
https://github.com/Zokaper/NuvioZDesktop/releases/tag/debug-v0.1.23-alpha-z6.80 . All four packages
were downloaded and their SHA-256 digests verified against GitHub; APK/IPA also match the release
checksum manifest. The canonical SideStore debug feed on main matches IPA build 74, size and hash.
IPA identity is `com.nuvio.app.z.debug` / `Nuvio Z Debug`; MSI identity is `Nuvio Z Debug` / `1.45.80`.
Desktop debug channel enables file logs by default. macOS packaging/launch smoke passed in CI.
Verification: `../.rc-investigation/wt-ios/away-release-verification.json`; logs/XML:
`../.rc-investigation/wt-ios/away-recovery-*`.
Retest Home and lock with Pause for Away ON/OFF, including a return during another guest's
buffer hold. Confirm the host resumes only after `away return release ... reason=all-ready`.
If lock still fails, compare the desktop `away policy` input/output lines; do not reassign the
blocker to iOS detection without evidence. No stable versions, serials or backend changes.

## iOS return retest: recovery churn and old desktop host (2026-09-30, 23:06–23:12 Arabia)

Active branch: `claude/ios-watch-together-hardening`. Maintainer tested the corrected diagnostic
IPA (`8aedfd9f5`, run `36766427491`, success); replacement checksum/manifest verified locally.
Export: `../ios-reconn-logs/2/nuvio_diagnostics/watchparty-1790798761121.log`. Maintainer says the
two banners appeared after returning. The first foreground interval is healthy; two native socket
receive failures (numeric code 53, not attributed to a specific network cause) follow inactivity.
Each recovery then races SDK rejoin against adapter channel replacement: duplicate subscription
transitions, `phx_close`, timeouts and nine channel instances. A healthy third socket closes exactly
15 seconds after opening, without sending a heartbeat, after the prior socket lost a pending one.
Pinned SDK outstanding-heartbeat carryover reproduced in a real-SDK regression (healthy second
socket incorrectly closed, third opened). Mobile now re-sends that heartbeat on the new socket;
only a real server reply clears it. Genuine unanswered heartbeat timeouts remain enabled.

Adapter now retains both channel objects/collectors/protocol while SDK reconnects and rejoins;
only connected-socket join recovery has a 30-second deadline before adapter replacement. Offline
time belongs to SDK recovery. Restores broadcast callbacks after SDK callback resets and re-tracks
presence on recovery; Live still requires both planes, connected socket and validated traffic.
Queued iOS return publication now has the same revision guard as Away: the trace captured a false
RPC completing after a newer background event during a brief active/inactive flap.

Installed desktop is **debug 79** (`1.45.79`, source `71c8386d4`), which predates host Away fix
`371e71dcf`. Laptop host log confirms stale peer Away held playback after successful iPhone durable
return clear (110–174 ms); maintainer disabled waiting before peer recovery. Use a host containing
the fix for acceptance. Already-built Windows MSI from desktop source `d020c0c609` downloaded to
`../.rc-investigation/wt-ios/desktop-away-host/`; it is a **stable-channel build-only artifact**, not
an update to installed Debug. Windows job passed; overall CI failed in Linux native frame-copy
test (`player != NULL`) before Kotlin tests. Prior local Away tests/compile remain 51/51 passing.
No desktop code, backend, debug counter or feed changes in this follow-up.

Authoritative final `:composeApp:testAndroidHostTest --rerun`: **3,384 tests / 0 failures /
0 errors / 6 skipped**, including **424/424** focused WT/diagnostic cases. Real-SDK regressions
confirm one join per plane per socket, healthy replacement survival, genuine unanswered-heartbeat
timeout, and restored durable state messages after callback reset. Lifecycle tests cover queued
obsolete return and latest return after an in-flight Away. XML/logs:
`../.rc-investigation/wt-ios/resume-recovery-full-results/` and `resume-recovery-full.log`;
original red SDK regression: `heartbeat-recovery-red.{log,xml}`.
Source fix pushed as `8658c6576`. Authorized **diagnostic-only iOS IPA run `36776265055`**
is queued/in progress on that exact source:
https://github.com/Zokaper/nuvio-z/actions/runs/36776265055 . Android/release/feed publication
is disabled and base debug 73 retained. Native compilation/artifact verification are pending;
do not claim this source is iOS-compiled or an IPA is downloadable until the run succeeds.
After success, verify SHA-named IPA/checksum/manifest, then test five quiet foreground minutes,
repeated Home/return and lock/unlock with Pause for Away ON/OFF on a host containing `371e71dcf`.
Desktop investigation handoff pushed as `292601c44`. Physical acceptance and stable RC publication
remain open. All coherent source/docs are committed; no code merge to desktop in this follow-up.

## iOS diagnostic IPA reconnect retest (2026-09-30, 22:08–22:10 Arabia time)

Active branch: `claude/ios-watch-together-hardening`. Maintainer tested diagnostic source
`628737989`: Reconnecting appears almost immediately and briefly transitions during retries.
New `../ios-reconn-logs/nuvio_diagnostics/watchparty-1790795293156.log` identifies a probe
regression: all 23 socket creations fail within 0–2 ms, before any websocket opens. API polling
works; nine auth observations remain authenticated. First failure precedes party binding;
inactive/background events occur only after departure. Eight of nine subscriptions time out;
the last is cancelled on departure. No evidence here clears the original debug-72 intermittent drop.

The custom diagnostic factory bypasses Supabase 3.4.1's automatic Ktor WebSockets/converter
installation while relying on its Ktor factory. Production setup and a real localhost websocket
heartbeat regression now share one helper, with client-local factory injection. Restored the same
SDK WebSockets plugin/JSON converter explicitly for diagnostics; standard setup stays SDK-owned.
The diagnostic regression reproduced the exact missing-plugin exception, then both socket paths
passed a real heartbeat/reply exchange. Focused WT + diagnostics **416/416 pass**, no failures,
errors or skips. Privacy-safe error classification now names missing WebSockets. XML/logs are in
`../.rc-investigation/wt-ios/socket-green-results/` and `socket-regression-{red,green}.*`.
Fix committed/pushed: `8aedfd9f5`. Replacement **diagnostic-only IPA run `36766427491`**
succeeded on that source: https://github.com/Zokaper/nuvio-z/actions/runs/36766427491 .
Android is skipped and release/feed publication is disabled; base debug 73 retained.
Native compilation and standard source CI `36766426697` passed. SHA-named IPA checksum/manifest
verified; maintainer's second test on it is recorded above. IPA SHA-256:
`d292d612e1ed5758f1a8b4dc1d2fa7d72e9e093bde15b7f260bfa8264c62189a`.
See `Docs/IOS-WATCH-TOGETHER-RC.md`. Debug/stable counters and feeds remain unchanged; original
foreground reconnect and physical Away acceptance remain open. No desktop/backend changes.

## Final iOS Watch Together RC blockers (2026-09-30) — Away source fixes, reconnect cause open

Active mobile/desktop branch remains `claude/ios-watch-together-hardening`. Maintainer physically
tested mobile debug 72 + desktop 78: Android guest and other requested RC behavior pass; only iOS
Home/Away/pause and spontaneous foreground reconnect remain blockers. No new build publication.

Away cause confirmed against the **deployed Z trigger**: `party_member_broadcast_update` omits
`away_since`, so a lost iOS peer packet leaves observers on the five-second durable poll. The
separate host hold bug ignores durable Away. Mobile `7846909dc` adds a lease-bounded durable union,
fresh peer roster, and durable-return clearing of older peer Away. Only these five shared files
are merged into desktop (`371e71dcf`, via isolated `rc-wt-away-shared` / `c3822e4b0`).
Backend migration `202609300001_broadcast_party_away.sql` adds Away to the existing notification
predicate; local fresh-reset pgTAP **347/347 pass**. Applied to Z project `pzbpghmmordvzcfbayoh`
after a schema backup and a dry-run confirming only this migration was pending. Read-only live
trigger verification confirms Away in the predicate; migration history is up to date.

Mobile recovery now retains protocol evidence across reconnects of the same party/profile while
invalidating it on departure/generation changes; health still requires both channels and fresh
proof. iOS publishes before suspension at WillResignActive. The supplied latest Files export
`ios-recparty-logs/nuvio_diagnostics/session-20260930-161855.log` contains Swift lifecycle/view
snapshots but **no Kotlin WT/socket/auth trace**. Exact spontaneous reconnect trigger remains
unproved. Normal generation/sequence updates do not recreate desired channels; pinned SDK
`setAuth()` updates tokens in place. Added persistent privacy-safe `watchparty-*.log` in the same
Files folder for socket/heartbeat, plane status, auth, lifecycle, health stale and recreation events.

Final focused WT + native-error diagnostic tests: **413/413**, zero failures/errors/skips.
Authoritative full `:composeApp:testAndroidHostTest --rerun`: **3,373 tests / 0 failures /
0 errors / 6 skipped**. Desktop compiles and focused presence tests **51/51 pass**. XML and logs:
`../.rc-investigation/wt-ios/`. Source branches are pushed. iOS framework/Xcode compiler check
`36731939532` **passed** (Swift lifecycle regressions, Kotlin device framework and unsigned Xcode app). Source
commits: mobile `7846909dc` + `ac121af02`; desktop `371e71dcf`; backend `9d6376c`.
Maintainer explicitly authorized GitHub pushes/releases after automatic approval review rejected
the public-source push. Proceed with pushes and build-only compiler CI; preserve the original
gate against a new published build before both causes are understood. Scoped migration deployed.
Details/retest: `Docs/IOS-WATCH-TOGETHER-RC.md`.
Keep publication held until the foreground drop is captured and explained; do not claim both
blockers cleared or reopen initial small drift/source matching/player controls/Downloads/setup.
Maintainer cannot use Xcode and explicitly allowed a **diagnostic-only iOS IPA** exception to
the no-new-build gate. Added opt-in `diagnostic_ios_only` dispatch mode to the existing debug
workflow: same full iOS builder, SHA-named IPA/checksum/manifest Actions artifact; Android and
release/feed publisher jobs skipped. Existing default release path retained; actionlint passes.
No debug counter, stable version, release tag or feed change. Diagnostic run `36735100392`, source
`628737989`, **passed**; Android and release/feed publisher jobs are confirmed skipped.
Artifact: https://github.com/Zokaper/nuvio-z/actions/runs/36735100392/artifacts/11108185929 .
IPA SHA-256 `8ad38557125d442e2da628e787b064a5d3455d95d34971308dbca6925ee9fe4c`;
archive CRC, debug bundle/version, Files keys and compiled WT probe markers verified. The IPA
retains base debug 73 and must be sideloaded explicitly; it is not a claimed reconnect fix or
an updater release. Standard source CI `36735101305` also passed.
Next: sideload the diagnostic IPA, foreground a party for five minutes and export the latest
`watchparty-*.log` after a banner, with its time, to identify the initiating event. Final durable
Away policy acceptance needs a desktop build containing `371e71dcf`; existing debug 78 lacks it.

## Debug 72 physical retest / remaining Classic toast (2026-09-30)

Maintainer tested 72: ten enter/exit/reopen cycles worked, playback eventually started,
and Live Activity became vague on lock. Subtitle switching and other playback modes
were not tested. The remaining message is a **brief toast**, not an episode panel.

Reproduced against 72 in a real Compose Classic source-tap test with StreamDestination
retained behind navigation: exact selected PlayerLaunch is correct, but after the grace
period the old route emits "No safe automatic source matched. Choose a source manually."
The source route's dead-end backstop treated post-handoff `HandOff` as stalled automatic
selection. It did not check current-route ownership, `playbackHandedOff`, or manual startup.
This corrects the prior attribution of the maintainer's paraphrased message to next-episode
EOF. The EOF guard fixed a separate unsafe path; it was not the reproduced toast's cause.

The backstop now delegates to a playback policy that requires the current route to still
own selection, no completed handoff, and no manual startup. These facts also cancel the
grace timer, and live ownership is checked again after its delay. Genuine automatic dead
ends retain their fallback. Regression went red on 72 with the exact toast, then green
after the ownership guard. Full Android host **3,358 total / 0 failures / 0 errors /
6 skipped**; CI `36705535208` and iOS framework/Xcode `36705535297` pass. No native
lifecycle change.

**Mobile debug 73 dispatched**, run `36706038578`, source
`dac42f329a691c56cf33584275747ab1801ad810`; APK build passed, IPA still building at handoff.
Maintainer also authorized desktop same-fix merge/build: scoped shared branch
`rc-toast-shared` (`c1d448df7`) merged into desktop `71c8386d4`, local focused tests
36/36 and Windows MSI compile pass. Desktop **debug 79 dispatched**, run `36708599493`.
Its full local split suite is still running (`../.rc-investigation/desktop79/`); Linux CI
repeats a pre-existing native `frame_copy_test` player-creation failure before Kotlin tests.

Maintainer disconnecting requested dispatch now; both dispatched. On return verify release
completion/assets/checksums and canonical mobile SideStore feed, collect desktop split
suite totals, and physically repeat the slow Classic first-source opening on iOS/Android/
desktop: the automatic-source toast must never appear after a manual pick. Subtitle and
other-mode checks from 72 remain untested.

## Final RC blocker — Classic iOS freeze investigation (2026-09-30)

Recent debug 71 diagnostics prove a downloads lock inversion, **not mpv**: matching release
binary UUID symbolicates main to `DownloadsRepository.ensureLoaded`/`DownloadStore.lock`;
transfer thread 61 holds that lock while Live Activity notification delivery waits for its
`.main` observer. Swift now observes on the posting thread and asynchronously dispatches UI.
This explains freezing after title reopen/restored downloads and interrupted background
Live Activity updates. See `Docs/IOS-CLASSIC-RC.md` for offsets, trace, evidence limits and retest.

Classic's manual source survives tap → launch → player with no automatic failure chain.
The reported "was found" wording belongs to the **next episode** picker. Its EOF effect
ignored the existing settled snapshot guard and could advance opening/failed/stale playback;
it now calls `hasCompletedCurrentEpisode`. iOS EOF is gated on a loaded file/no error and
loadfile refusal is actionable. No physical playback event trace was supplied, so the
original source's precise EOF response remains unverified.

The subtitle queue patch is retained in intent and hardened: one `MPVSerialExecutor` owns
all native work and destruction, closes without waiting on main, drops stale work/publications,
and retains the old context/controller/layer through off-main shutdown. Regression harness:
production notification observer plus 50 simulated blocked-subtitle exit/recreation cycles.
Verification: full Android host suite **3,353 total / 0 failures / 0 errors / 6 skipped**;
production Swift observer and 50 executor lifecycle cycles pass (run `36696305232`).
Final review also keeps FILE_LOADED error clearing in native event order so it cannot erase
a following END_FILE error. Final iOS Kotlin framework + Xcode compile **pass** (`36698242903`), and CI **pass**
(`36698242875`) on `d30111e3d`.
Authorized Android + iOS **debug 72 published** (`debug-v0.4.13-z1.72`, workflow
`36698673742`, source `d30111e3dcd4c6424543decfff93fec14fe85ab6`). Downloaded APK
(156,157,864 bytes) and unsigned IPA (92,813,179 bytes) match published SHA-256 checksums;
IPA bundle `com.nuvio.app.z.debug`, version `0.4.13-z1.72`, build `72`. Canonical main
SideStore debug feed points to 72. No stable promotion or desktop changes. Physical RC
clearance remains pending; follow `Docs/IOS-CLASSIC-RC.md` with active downloads.

## Release Candidate Integration & Verification — Final Debug Set 71 / 78 (2026-09-30)

**Final Heads & Commits:**
- Mobile head: `6c424bf23` (`claude/ios-watch-together-hardening`)
- Desktop head: `f89098227` (`claude/ios-watch-together-hardening`)

**Integrated Fixes:**

1. **Watch Together source selection: `invalid_source_media` (22023) blocker**
   - **Root Cause:** `sanitize_source_descriptor_v2` caps each media list (`dynamic_range`, `audio_codecs`, `languages`) at 16 entries. A multi-audio release with >16 languages produced a descriptor that violated the backend contract.
   - **Fix:** In `PartyStreamSource.kt`, media lists are sorted and bounded to `PartySourceMediaListLimit` (16 entries). `contractViolation()` validates the media contract on the client side before the RPC. Refused calls are classified via `PartyRpcFailure` to present friendly messages instead of raw SQLSTATE/Postgres errors. A rejected source is un-staged (`discardStagedHostSource`) to avoid falsely showing "Source picked" in the lobby. Backend contract remains strict and untouched.

2. **Mobile player single-tap controls latency**
   - **Root Cause:** Shared Compose `detectTapGestures` waited for the double-tap timeout before firing `onTap`. It also installed double-tap arbitration even when touch gestures were disabled.
   - **Fix:** Toggles controls on tap release without double-tap delay. Double-tap seek restores controls to their pre-tap state. Disabling touch gestures removes double-tap arbitration entirely. Covers both new and legacy controls across Android and iOS.

3. **iOS subtitle UI stall**
   - **Root Cause:** Synchronous mpv track selection and subtitle loading executed on the main UI queue.
   - **Fix:** Subtitle track loading and track switching moved off the main thread onto the serial MPV event queue in `MPVPlayerBridge.swift`.

4. **Watching Now lifecycle presence**
   - **Root Cause:** Mobile app backgrounding kept publishing playback presence or lagged behind engine lifecycle pauses.
   - **Fix:** Mobile backgrounding publishes `SocialPlaybackState.paused` immediately while preserving title/episode/session metadata (`effectiveSocialPlaybackState`). Foregrounding resumes `playing` state when playback continues. Desktop window focus handling remains untouched.

5. **Cross-family setup race**
   - **Root Cause:** Setup completion could return while the first settings blob push was still in flight, causing another device opened immediately afterward to see a missing blob and drop into full initial setup. Import also treated a single missing lookup as definitive absence.
   - **Fix:** Setup completion awaits the initial upload for up to 8s (`withTimeoutOrNull`). Arriving family blob lookup retries for up to 3.25s (with backoff: 250ms, 500ms, 1000ms, 1500ms) and distinguishes transport failure from confirmed absence (`awaitArrivingFamilyBlob`). Ported to desktop to ensure byte-identical cross-family sync behavior.

6. **Downloads toast navigation**
   - **Root Cause:** "Go to Downloads" action failed to surface the Downloads view in front of Details when launched from toast notices.
   - **Fix:** `NuvioNavigator` reveals the tab root before selecting Downloads, bringing Downloads in front of the active Details screen. Applied across single-download and size-estimation toast variants.

**Test Counts & Verification:**
- Backend pgTAP: 343 / 343 assertions passing (unchanged contract).
- Mobile host suite (`:composeApp:testAndroidHostTest --rerun`): **3,346 tests, 0 failures, 6 skipped** (clean results directory).
- Mobile focused tests: `PlayerSurfaceGesturesTest` (5/5), `PlayerTrackSelectionTest` (21/21), `SocialEffectivePlaybackStateTest` (1/1), `CrossFamilySettingsImportMergeTest` (12/12), `DownloadFlowNoticesTest` (1/1), `PlayerExitNavigationTest` (7/7), `PartyRpcFailureTest` (2/2), `PartyStreamSourceTest` (6/6).
- Mobile local compilation: `:androidApp:assembleFullDebug` BUILD SUCCESSFUL (`androidApp-full-debug.apk`).
- Desktop split suite (`scripts/run-desktop-tests-split.sh`): **3,315 tests, 0 failures, 0 duplicates** (rest 1,769 / playback 1,040 / downloads 457 / e2e 49).
- Desktop focused tests: `CrossFamilySettingsImportMergeTest` (12/12), `PartyRpcFailureTest` (2/2), `PartyStreamSourceTest` (6/6).
- Desktop local compilation & packaging: `:composeApp:packageReleaseMsi` BUILD SUCCESSFUL (`Nuvio-Z-Debug-Windows-x64-0.1.23-alpha-z6.78.msi`).

**Published Debug Releases:**
- **Mobile Debug Build 71:**
  - Tag: `debug-v0.4.13-z1.71`
  - Workflow Run ID: `36683009123` (Conclusion: `success`)
  - Built Commit SHA: `6c424bf230fb0c717078890afea0b3a064106186`
  - Published Assets: `androidApp-full-debug.apk`, `Nuvio-Z-iOS-0.4.13-z1-71-debug-unsigned.ipa`, `SHA256SUMS-Debug.txt`, `source-debug.json`
- **Desktop Debug Build 78:**
  - Tag: `debug-v0.1.23-alpha-z6.78`
  - Workflow Run ID: `36683020633` (Conclusion: `success`)
  - Built Commit SHA: `f89098227af66a3d5437833c433501af9a8ac453`
  - Published Assets: `Nuvio-Z-Debug-Windows-x64-0.1.23-alpha-z6.78.msi`, `Nuvio-Z-Debug-macOS-arm64-0.1.23-alpha-z6.78.dmg`

**Remaining Physical QA Checklist (Not device-verified from CI):**
1. **Watch Together:**
   - Desktop host creates party; Android + iOS join.
   - Host picks multi-audio AIOStreams source with >16 languages that previously failed.
   - Start must succeed; guests resolve stream; play/pause/seek sync.
   - Confirm no raw RPC errors appear; verify rejected sources do not falsely report "Source picked".
2. **Mobile Controls Latency:**
   - On Android and iOS, single tap immediately toggles controls visibility on release.
   - Double tap (±10s) seeks cleanly without controls flashing.
   - Verify feel with both new and legacy controls.
3. **iOS Subtitle Selection:**
   - Repeatedly change subtitle tracks during playback; verify UI remains fluid and unblocked.
4. **Watching Now Presence:**
   - Play media on iOS; background the application.
   - Profile presence must show paused (not playing).
   - Return to foreground; playback resumes and status returns to playing.
5. **Cross-Family Setup:**
   - Complete initial setup on a fresh desktop profile.
   - Immediately switch/open that profile on mobile.
   - Confirm it imports settings and presents Welcome Back / Device Setup rather than full initial wizard.
6. **Downloads Navigation:**
   - Start download from Android Details page; tap "Go to Downloads" on toast notice.
   - Confirm Downloads tab displays in front of Details.



**Blocker from physical QA (debug mobile 70 / desktop 77).** Host picks a source; the lobby shows a raw
`invalid_source_media` / `22023` from `party_select_source_v2`. Desktop debug log
(`nuvio-debug-20260930-010224-*`) confirms four rejections at Start; the source came from an AIOStreams addon.

**Root cause.** `sanitize_source_descriptor_v2` caps each media list (`dynamic_range`, `audio_codecs`,
`languages`) at 16 entries. `toPartySourceDescriptor()` bounded nothing but token shape, so a multi-audio
release whose structured `parsedFile.languages` names more than 16 languages produced a descriptor the
backend refuses. Every other field is normalized through `safeMediaToken()` (which drops what the backend's
regex would reject), including `audioChannels` (an `Int`, at most `"8"`), so it is not the cause.
**Caveat:** the debug log does not record the descriptor, so the exact stream was not captured; the
over-long list is the only client-reachable way to hit this error, and the regression fixture reproduces it
through the real `SourceFactsExtractor`. `selectSource` now logs the offending field
(`source descriptor violates the media contract field=...`) if it ever recurs.

**Fix (client layer; backend contract unchanged and not weakened, nothing deployed).**
`PartyStreamSource.kt` sorts and cuts each list to `PartySourceMediaListLimit` (16); matching reads only
resolution/quality/codec/size, so V2 match semantics are unchanged. `contractViolation()` restates the backend
media contract and is checked before the RPC. A refused Postgrest call is classified (`PartyRpcFailure`) and
shows fixed wording instead of SQLSTATE/URL/RPC text. A source the server rejects is un-staged
(`discardStagedHostSource`), so the lobby stops saying "Source picked". Transient failures keep the pick.
New pgTAP: `party_source_media_contract.sql` (real payload accepted, 16 ok / 17 rejected).

**Verification.** pgTAP 343 / 343 (fresh `supabase db reset`). Mobile host suite from a deleted results
directory: 3,339 tests, 0 failures. Desktop split suite (`scripts/run-desktop-tests-split.sh`): 3,313 tests, 0 failures (rest 1,767 / playback 1,040 / downloads 457 / e2e 49).
Mobile commit `86f36b268`, cherry-picked to desktop `f455b9453` (histories have diverged; only this commit crosses).
**Physical retest.** Desktop creates party, Android + iOS join, host picks the same AIOStreams multi-audio
release that failed: Start must publish and guests must begin resolving. Then force a refusal (or pick a
source with no identity) and confirm the lobby shows the fixed sentence, no "Source picked", and the
pick is cleared. Not device-verified yet.

## iOS / Watch Together hardening — finalized, debug 70 / desktop 77 (2026-09-30)

**Final verification.** Mobile head `a798b06fd` (adds an mpv main-queue snapshot timing log; every
iOS lobby removal now needs a one-shot leave authorization, `792eb61ef`): `testAndroidHostTest` from a
deleted results directory **3,348 tests, 0 failures, 0 errors**; `:androidApp:compileFullDebugKotlin`
green. iOS build run `36613204896` and CI run `36613918499` were green on the earlier head. Desktop
head `21d1adea9`: split suite **3,309 tests, 0 failures** (rest 1,767 / playback 1,036 /
downloads 457 / e2e 49); the route-exit guard files are byte-identical with mobile
(`diff --strip-trailing-cr`). Backend pgTAP 336/336; the corrected Social RPC is deployed.
**Debug builds.** Debug release `36631852581` **success** (Android APK + iOS unsigned IPA) from `0a9bab78f`
-> **`debug-v0.4.13-z1.70`**; CI `36631831915` and iOS build `36631831805` success on the same head.
Desktop debug release `36631857017` **success** from `2ae049e14` -> **`debug-v0.1.23-alpha-z6.77`**.
Desktop push CI `36631845606`: Windows MSI success; the "Desktop tests" job fails in
`composeMediaPlayer:buildNativeLinux` (CTest `frame_copy_test.c:36: player != NULL`, Linux runner) and has
failed on every recent desktop branch head - not this pass; the local split suite is the authority.

### Earlier notes (2026-09-29)

Branch `claude/ios-watch-together-hardening` was cut from the final pushed setup/settings
heads (mobile `97e186792`, desktop `b8e39bab7`). The maintainer reports only the physical
failures in the hardening prompt have been exercised since the prior ledger; none of these fixes
is yet device-verified. No setup/settings redesign, Phase 10, stable promotion or main/Dev merge.

Code now routes iOS lobby native removal through the Z departure guard, hides the lobby's
native back affordance, exposes paused loaded iOS video dimensions, reconciles readiness on
foreground and stale server states, and moves Away publication to a process-owned UIKit observer.
The Z backend migration `202609290001_party_away_lease.sql` adds a bounded ten-minute Away
lease, foreground clearing, and ordinary Social friend-request domain errors; local pgTAP is
green (332 tests). The Swift/mpv event bridge now caches snapshots and rebuilds tracks only on
track changes. Shared UI adds an active-party Return action and friendly Social errors.

Verification and desktop parity are still underway. The standalone pure-suite script's first
group passed 279 tests, then its existing Downloads group failed to compile because its stub
set omits `DownloadItem`/`DownloadStatus`; host and split suites are the authoritative checks.
The audio session remains `.playback`/`.moviePlayback` with `.mixWithOthers`: there is no
established evidence that this option prevents Now Playing ownership, so lock-screen controls
remain a physical QA item. WT command-path T0–T4 and correlated seek timestamps are instrumented;
lead constants have not been guessed from the old RTT data.

## Setup + settings QA follow-ups after debug 68 / desktop 75 - ON BRANCH, UNMERGED (2026-09-29)

Three physical findings, same `claude/setup-settings-architecture` branches. iOS / Watch Together
hardening still not started.

1. **Desktop hover trailer never plays - platform, not the specimen.** On Windows
   `AppFeaturePolicy.trailerPlaybackMode` is `EXTERNAL` (upstream `5941af60d`), the Windows
   `HeroTrailerPlayerSurface` is `= Unit`, and `:composeMediaPlayer` is not built on Windows. So no hover
   trailer plays anywhere in the Windows app; Settings already hid the switches, Advanced Setup did
   not. Maintainer's decision: hide them. New fact `AdvancedSetupFacts.inAppTrailers` (= policy is
   `IN_APP`) gates `HoverTrailer` / `HoverTrailerSound`, and the hint under the rail no longer promises
   a trailer there. Real Windows hover trailers (a trailer surface on the native player) are a
   separate feature, not started. Also noted: in setup the meta route
   (`resolveHomePosterHoverTrailerPlaybackSource` -> `MetaDetailsRepository.fetch`) has no addon and
   then needs TMDB, so it would have failed there even with a surface.
2. **Android player specimen showed show artwork.** `episodeStillUrl` built
   `episodes.metahub.space/{id}/{s}/{e}.jpg`, a shape Cinemeta never emits (it uses `/{s}/{e}/w780.jpg`);
   the host only 301s to `image.tmdb.org`, and `EpisodeFrame` swapped to the show backdrop on error
   and a `remember`ed flag held it there. Now every specimen episode is pinned to its file on TMDB's
   keyless image CDN (paths read from the metahub redirects today, each checked `image/jpeg`), the
   player stages all use Sherlock S1 E1 (a genuine frame; S1 E2's still is a promo shot), and
   `EpisodeFrame` paints a dim video-frame gradient underneath with **no** second URL. Episode *list*
   rows keep the app's own backdrop fallback, as the real details page does.
3. **TMDB enrichment dead in debug 68.** Verified on the published APK with `dexdump`:
   `TmdbConfig.API_KEY` has **length 0**. Neither `local.properties` nor
   `NUVIO_LOCAL_PROPERTIES_BASE64` / `NUVIO_DESKTOP_LOCAL_PROPERTIES_BASE64` has ever carried
   `TMDB_API_KEY`, and no other secret did, so `effectiveApiKey()` fell back to `""`. The repository
   logic (enabled by default, personal key optional, fallback to the bundled key) was already right.
   Fix: the publishing jobs (`debug-release`, `android-release`; desktop `desktop-debug-release`,
   `desktop-release`) read a dedicated **`TMDB_API_KEY` repository secret** and set
   `NUVIO_REQUIRE_TMDB_API_KEY=true`; `generateRuntimeConfigs` then fails on a blank or malformed key
   without echoing it. `ci.yml`, `ios-build.yml` and local builds leave the flag off and still compile
   without secrets. Stale comment in `SetupSampleTitle.kt` claiming a personal key is required fixed.
   The maintainer added the `TMDB_API_KEY` secret to both repositories on 2026-09-29.

**Commits** - mobile `764719138` (setup: pinned stills, trailer gate, tests), `73602d14f` (build guard
+ workflows). Desktop: `59fcb3176` (cherry-pick of `764719138`; shared setup files byte-identical,
checked with `diff --strip-trailing-cr`), `c6efe14c2` (desktop guard + workflows).

**Verification.** Guard exercised with real Gradle runs in both repos: flag on + blank key fails with the
message, flag on + dummy key passes, flag off passes. Mobile `testAndroidHostTest` for
`features.setup.*` + `features.tmdb.*` from a deleted results directory: **192 tests, 0 failed**
(incl. new `SetupSampleTitleTest` and `hoverTrailerSwitchesOnlyWhereATrailerCanPlay`).
Desktop `desktopTest` for the same packages from a deleted results directory: **228 tests, 0 failed**.

**Debug builds.** Debug release `36607036088` **success** (Android + iOS) -> **`debug-v0.4.13-z1.69`**;
Desktop debug release `36607040700` **success** (Windows + macOS) -> **`debug-v0.1.23-alpha-z6.76`**.
Both published artifacts were checked: the bundled `TmdbConfig.API_KEY` is 32 characters (APK via
`dexdump`, MSI via `msiexec /a` + `javap`) and TMDB answers `200` with it. The value was never printed.

**Still needs a device / network:** TMDB enrichment on a build that carries the key (details cast,
logos, episode stills, More like this with no personal key on a fresh profile); the Advanced Setup
player previews on physical Android showing the Sherlock frame on first open and in aeroplane mode
(the painted frame, not title art); the Windows Hover panel showing only the preview switch.

## Setup + settings physical-QA polish - ON BRANCH, UNMERGED (2026-09-29)

**Newest work**, on the same `claude/setup-settings-architecture` branches (both repos, pushed, not
merged to `main` / `Dev`; no release, feed or version change; iOS / Watch Together hardening not
started). The maintainer tested Advanced Setup on desktop and mobile (debug 66/67 and desktop 74);
every finding is addressed below. Canonical rows: `Docs/Z-FEATURES.md` W12, W13, W14 and the
"Physical-QA polish" note under the wizard section; patch surface: `Docs/PATCH-SURFACE.md`
(2026-09-29 note, last paragraph).

**Findings and what changed**
- **B - Device Setup too sparse on cross-family arrival.** New arrival steps `DeviceNavigation`
  (Android style + glow / iOS 26 Liquid Glass / desktop sidebar-top bar + style) and `DevicePlayer`
  (mobile: new/legacy controls, gestures, hold-to-speed + speed), before the Streamlined/Instant
  quality/HDR step; device-global questions still only when `deviceStale`. Controls come from
  `deviceSetupControls()` (same as the Advanced Setup panels); previews are Advanced Setup's
  interactive ones. Also in an arriving Upgrade. Pure tests: desktop->Android Classic and picking
  modes, desktop->iOS with/without Liquid Glass, mobile->desktop, device current vs stale, restore,
  walk forward/back.
- **C - Player preview cropped / generic.** Now the real `PlayerControlsShell` (new or legacy),
  `PauseMetadataOverlay`, `PlaybackLoadingScreen`, `ParentalGuideOverlay` (looped while on) over a
  Sherlock episode frame, on a scale-to-fit `PreviewStage` (landscape phone 800x370 / desktop
  1280x720) - no crop at 360 dp.
- **D - Touch passive.** Interactive stage: tap (centre hides), double-tap seek (accumulating 10 s,
  real `PlayerGestureOverlay` feedback), hold-to-speed while held, vertical swipe brightness/volume;
  a readout line says what happened, including "gestures are off" cases. No second player engine.
- **E - Subtitle fidelity.** New import-free `features/player/SubtitleRenderGeometry.kt` holds the
  ExoPlayer, Android-libmpv and iOS/desktop-mpv mappings; the Android/iOS/desktop engines delegate to
  it (values unchanged, pinned by tests) and the preview draws from it for this device's renderer
  (Android `Auto` = ExoPlayer: fixed sp; mpv: frame-relative, 720-line scaled px). Finding: the two
  engines differ a lot (18 = ~5% of a landscape phone's height on ExoPlayer, ~7.5% on mpv), which is
  why the old 0.62 approximation could not be right for both.
- **F - Home specimen.** A miniature of the real Home (`HomeHeroSection`, `HomeContinueWatchingSection`,
  `HomeCatalogRowSection`, the nav bar) with hero on/off, CW visibility/style/thumbnails, catalog
  type labels ("Popular - Series").
- **G - Navigation not interactive.** The frame swallowed every touch; interactive previews now pass
  input. Android uses the real `NavigationBarPreview` (tabs, adaptive collapse on scroll); desktop
  uses the real `DesktopHoverSidebar` / `DesktopNavigationBar` over a scrolling page (profile entry
  inert); iOS tab bar selects.
- **H - Hover fake.** Desktop Hover panel wraps the sample cards in the real `HomePosterHoverPreview`
  (no action row), which reads the switches; a line states the resulting behaviour.
- **I/J - Detail page.** Real `DetailActionButtons` + `DetailMetaInfo`; baseline rating = the IMDb
  rating the catalog addon supplies (what a fresh install shows); with MDBList active, the real
  multi-source `DetailRatingsRow`; without it, that row dimmed and labelled "With MDBList". Sections
  labelled Cast / Trailers (this title's, trailer cards) / More like this (other titles), stacked or
  tabbed; Episodes panel with watched/unwatched, blur, rating visibility, Shuffle when Random Episode
  is on. Page scrolls instead of cropping.
- **K - Source list.** Five varied real `StreamCard`s (remux/DV/BluRay/WEB-DL/HDTV, three addons,
  sizes), scrollable, ~80% on phones, Cinematic backdrop. Limitation: sample addons have no logo URL,
  so the addon column shows names only.
- **L - Social latency.** `OptimisticSetting` (pure, tested): switches move at once, write in the
  background, revert + toast only on refusal of the latest write. `SocialRepository.setPrivacy` now
  reflects accepted values in `me`. Ordered shutdown kept; Advanced Setup now also asks Settings'
  leave-party confirmation.
- **M - Enhanced metadata.** Off: addon backdrop, title text, names line, empty labelled slots; on:
  logo, cast, trailers, More like this with accent markers. MDBList stays separate.
- **N - Set up in Settings ejects.** `ZNestedSettingsPage` hosts MDBList / Trakt & Simkl / TMDB pages
  over the hub (same `LazyListScope` builders and repositories as Settings); Back returns to the same
  panel and tour position. Other pages still fall back to real Settings navigation.
- **O** full-tour card; **P** tour keeps its frame, only header/body animate (Initial Setup's
  transition), preview crossfades only when its kind changes; **Q** Done copy is the maintainer's text.
- **R - "Downl..." in the desktop top bar.** Upstream sized every tab for a 64 dp label; the icon box
  is the full icon size, so a label had 62 dp. The track is now sized from the measured widest label
  (`DesktopNavigationTrackWidth.kt`, pure-tested; one-line seam in `DesktopNavigationBar.kt`); verified
  in the render with Social on.

**Commits** - mobile: `a900d143d` device steps, `3034636c8` optimistic writes, `6addd4c26` subtitle
geometry, `f34b7695d` top-bar width, `aae8fd0d2` pure script, `cea2028c6` previews/flow,
`2c6b3f025` render-review fixes, then the routing test, docs and debug-build commits. Desktop: the
same commits cherry-picked (`66b553a00` .. `c89d879bb`, `4ea021ea0`), `5526b606b` desktop pieces
(no Random Episode binding, `NativePlayerController` delegation, harness), then its test/docs/debug
commits. Shared setup files are byte-identical across the repos (checked with `diff
--strip-trailing-cr`); per-repo: `AdvancedSetupRepoBindings.kt`, `SetupHomeStill.kt`, strings.xml.

**Verification.** Mobile: `:androidApp:compileFullDebugKotlin` pass; full
`:composeApp:testAndroidHostTest --rerun-tasks` from a deleted results directory **3,327 tests, 0
failures, 0 errors, 6 skipped** (383 suites) on the final code; pure group 3 (setup, optimistic,
subtitle geometry, top-bar width) **172 / 172**. Desktop: `:composeApp:compileKotlinDesktop` pass;
`AdvancedSetupRenderHarness` (196 PNGs incl. every Android panel at 360x740, reviewed - the review
fixed the rail squeeze, detail/metadata crop, desktop hero size, source-list density and the top-bar
rule) and the new `SetupWizardClickTest.setUpInSettingsOpensThePageWithoutLeavingThePanel` pass.
Desktop split suite (`scripts/run-desktop-tests-split.sh`, code head `5526b606b` + the click test):
**3,301 / 3,301**, 0 failed / skipped / duplicates (rest 1,763; playback 1,032; downloads 457; E2E
49). (Claude Code stopped the wrapper shell once for low memory; the script itself ran to the end and
its summary is the source of these numbers.)

**CI and debug builds.** Mobile push CI `36588314296` **success**; iOS build `36588314061`
**success** (device + simulator frameworks, unsigned app); Debug release `36588351045` **success**
(Android + iOS) -> **`debug-v0.4.13-z1.68`**. Desktop push CI `36588328017`: Windows MSI **success**,
Linux job red only at the pre-existing vendored `frame_copy_test` (`player != NULL`); Desktop debug
release `36588356606` **success** -> **`debug-v0.1.23-alpha-z6.75`**. Builds 67 / 74 untouched; no
stable, feed or updater promotion.

**Still needs a device** (render harness cannot show these): every interactive preview by touch on a
phone (Touch gestures, nav bar scroll-collapse, tab rows), hover previews and trailer sound on
desktop, the nested Settings page's OAuth round trips returning to the panel (Trakt/Simkl browser
flow), Social switches against the server (including a refused write and leaving a live party),
Device Setup arrivals (desktop->Android Classic and Streamlined, desktop->iPhone on iOS 26 and older,
phone->desktop), the subtitle preview against the real player on Android (ExoPlayer and libmpv),
iOS and desktop, the desktop player preview against the native controls page (desktop draws its
chrome natively), and the top bar at narrow/normal/4K with Social on/off and a longer locale.

## Setup + Settings architecture pass - COMPLETE ON BRANCH, UNMERGED (2026-09-29)

**Newest work.** Branch `claude/setup-settings-architecture` in both Kotlin repositories, cut from
`claude/pre-release-ux-convergence` (mobile `34fc1c598`, desktop `3ae61b62f`, both untouched) and
pushed. Not merged to `main` / `Dev`; no release, RC, tag, version/serial bump or feed change; no
Phase 10 work; the iOS / Watch Together hardening pass not started. Approved plan:
`../PLAN-setup-settings-architecture.md`; resume/handoff: `../HANDOFF-setup-settings-architecture.md`.

**What it delivers (all 12 plan stages).** Stage 1 sync correctness (B1-B4, legacy player layout,
addon logo, Random Episode and home hero newly synced) - `Z-FEATURES` **C23**. Stage 2 semantic
sign-out through `LocalStoreRegistry` (mobile and desktop) - **C24**. Stages 3-5 Device Setup and the
cross-family import (Welcome back, Review setup, transport-failure retry, per-profile arrival flag,
the device alerts row), Done's Advanced Setup, the wizard back handler, What's New waiting for a
gating wizard - **W13**, **W14**. Stages 6-8 **Advanced Setup** (`features/setup/AdvancedSetup*.kt`):
hub with live summaries, 14 categories / 26 panels from the pure `AdvancedSetupModel`, full tour,
session ticks, live previews (wizard specimens reused; real `NavigationBarPreview`, `NuvioPosterCard`
and `StreamCard`; new drawn specimens for player chrome, skip timeline, subtitles, friend activity,
metadata, iOS tab bar, desktop navigation), desktop two-pane frame via `SetupDesktopSplitFrame`,
"New" badge flag, `AppGateController.requestAdvancedSetup()` - **W12**. Stage 9 the **Settings hub**
(`ZSettingsRoot.kt`): Watching / Look & feel / Content & services / Profile & social / Setup & about /
Advanced, Navigation and About pages, Trakt & Simkl under Integrations, Custom Poster URL advanced,
Liquid Glass row restored, search re-indexed, desktop decoder rows fixed - **C22**. Stage 10 the What's
New **action card** ("Try Advanced Setup") and this pass's changelog entries - **C4**. Stage 11 desktop
carry, desktop pieces, render harness. Stage 12 docs (`Z-FEATURES` W1/W4 revisions fixed, W12-W14,
C22-C24, C4; `PATCH-SURFACE` 2026-09-29 note; `UPSTREAM` blob-split decision; `VANILLA-BUGS` V4).

**Mobile commits** (after the stage 1-4 commits listed in the handoff): `c664be9c3` Advanced Setup;
`b9c412b12` Settings hub; `79dd99ca8` What's New action card + notes; `dacef82fe` keep the shared
files byte-identical with desktop (`AdvancedSetupRepoBindings.kt` is the one per-repo file);
`e418de18a` render-review fixes; then this docs commit.

**Verification (mobile, code head `e418de18a`).** `:androidApp:compileFullDebugKotlin` **pass**.
Full `:composeApp:testAndroidHostTest --rerun-tasks` from a deleted results directory: **3,296 tests,
0 failures, 0 errors, 6 skipped** across 380 suites (new: `ZSettingsHubTest` 8, `ChangelogFileTest`
+2, `WhatsNewSelectionTest` +2). Pure suites (`scripts/run-pure-suites.sh`, run through an ignored LF
copy without `set -e`): group 1 **279**, group 3 **141**, 4 **17**, 5 **29**, 6 **191**, 7 **63**,
8 **3**, 9 **17**, all OK; group 2 fails to compile standalone at `DownloadFlowRules.kt` (the
documented pre-existing failure, unchanged). Desktop numbers are in `NuvioZDesktop/STATUS.md`.

**CI and debug builds.** The first iOS compile failed on a JVM-only `MutableList.replaceAll` in
`ZSettingsSearch.kt` (fixed in `9d379ff52`; nothing was published by the failed run). On the fix,
push CI `36557959509` **success** and Debug release `36557959964` **success** (Android + iOS) →
`debug-v0.4.13-z1.66`. 66's in-app debug note named only this pass, although it is the **first debug
build on the upstream sync** (vanilla 0.5.4-beta + the UX convergence); the note is compiled in, so
**debug build 67** (same code, corrected note; a device from 65 sees both lines) was dispatched as
run `36561195605` - check its result before testing. Desktop: see `NuvioZDesktop/STATUS.md`.

**Deviations from the plan, all deliberate.** (1) Desktop received the shared commits by
`git cherry-pick` from `mobile/claude/setup-settings-architecture`, not `git merge` - a full merge pulls
a large unrelated mobile baseline (tried and aborted in stage 4); the shared files are byte-identical
afterwards (`diff --strip-trailing-cr`). (2) Advanced Setup opens through a process-wide
`AdvancedSetupLauncher` request collected by the overlay gate, so the Settings row needs no lambda
threaded through upstream's shell; `AppGateController.requestAdvancedSetup()` delegates to it.
(3) "Set up in Settings" links (MDBList, Tracking) close the hub and open the real page through
`ZSettingsNavigation`, collected in `MainAppContent` (one upstream-file collector). (4) The Navigation
page uses a Z segmented row rather than upstream's `SettingsChipRow`, which desktop does not have.
(5) Random Episode's Advanced Setup row lives in the per-repository `AdvancedSetupRepoBindings.kt`
(empty on desktop). (6) The search test is a Robolectric host test on mobile and an
`ImageComposeScene` test on desktop.

**Physical QA still required - none of this has been seen on a device.** The plan's §21 matrix, all
14 rows: fresh account → Initial Setup → Done → Advanced Setup → tour; upgrade in place → no wizard,
What's New card opens the hub, "New" badge clears; second same-family phone → Device Setup (mobile
data + alerts only); phone profile first on desktop → import → Welcome back (+ quality/HDR for
Streamlined/Instant); desktop profile first on a phone → Welcome back → device step; Review setup
shows imported answers; two profiles on one install; delete / reinstall; Run Initial Setup again ✕
writes nothing; newly synced settings reach a second device; sign out → other account (no leaked TMDB
key / AIOStreams creds; language and zoom kept); every Settings root row, moved page and search result
lands where it says, Liquid Glass on iOS 26+; offline first desktop launch of a phone profile; and
the second launch after each. Also: the Advanced Setup previews on a real phone (the render harness
cannot run on Android), the iOS 26 tab bar drawing against the real bar, and What's New's card on a
real upgrade (none has been published).

**Debt left, not fixed here** (plan §22): true cross-family shared settings (the import is the
interim); library layout/sort, season view, recent-searches toggle, P2P toggles and per-title tracks
still unsynced; the two mismatched subtitle-style editors (player vs Settings); offline launch opening
Download *settings* (`MainAppContent.kt`); the iOS Downloads "Storage" row hidden by an `!isIos`
block; Trakt/Simkl tokens not syncing between Kotlin clients; codec/audio preference not imported
cross-family (a one-line allowlist flip if wanted); whether release builds carry Trakt/Simkl
credentials (the Tracking category auto-hides without them). `ZSettingsHubTest` lives in the desktop
tree too, where the Android host suite cannot build; `ZSettingsHubDesktopTest` is its desktop twin.

## Upstream UX convergence, part 2 - ON BRANCH, UNMERGED (2026-09-29)

**The base of the setup + settings branch above.** Branch `claude/pre-release-ux-convergence` in both Kotlin repositories,
cut from the completed sync heads (mobile `88c5e010c`, desktop `b4c83e95a`, both untouched) and
pushed. Not merged to `main` / `Dev`; no release, RC, tag, version/serial or feed change; no wizard,
settings-reorganization or Phase 10 work; `iosSetup/` untouched. The durable record, including every
area audited and why anything was kept Z, is **`Docs/UPSTREAM-SYNC-0.5.4.md`, "Part 2"**. The rule
that drove it is now in `Docs/UPSTREAM.md` ("Resolving a conflict") and `AGENTS.md` rule 7.

**What changed for users.** Mobile: upstream's floating jelly navigation bar (adaptive / expanded /
compact / classic, glow on Android 13+, live preview in Settings -> Layout -> Navigation Bar) with
Social and Z's tabs; tablets get upstream's compact floating bar at the top. Desktop: upstream's
jelly top bar, now carrying Downloads and Social, with the sidebar still selectable; narrow windows
use the top bar. Both: subtitle choice carried to the next episode (never the old URL), mobile's Home
hero brought to desktop Z's (upstream-fixed) version, shimmer on the source list's loading labels,
TMDB enrichment on for any profile with no stored choice. Desktop also takes upstream's current
dialogs / sheets / menus (mobile already had them) and `752962638` (custom posters kept on return).
Z's playback loading surface, Downloads, updater, Social / Watch Together, both player-control
layouts and shuffle (mobile, off by default) are unchanged.

**PiP + Watch Together (desktop, code audit only):** PiP reparents the one native surface into its
window (`NativePlayerController.reparentSurface`) - no second engine, controller or party session.
The PiP window has no controls of its own; native control events still go through the runtime's
`onAction` (party-gated) before any local fallback, so PiP cannot bypass party transport or host-only
restrictions, and remote play/pause/seek drives the same controller. Engine teardown (leaving,
source or episode change) runs `DesktopPlayerPictureInPicture.release()`, so PiP never outlives its
engine. Presence already treats PiP as Watching (`PartyPresenceTest`). No new PiP test: the action
handler is private and PiP needs a real window. **Not physically verified.**

**Verification.** Mobile Android host suite **3,224 total / 3,218 passed / 6 skipped / 0 failed** (373
suites, results deleted, `--rerun`) on code head `fd344d707`; the only later code change, the review
fix `8ffcb8d74`, compiled in `assembleFullDebug` (pass) and in push CI `36487916987` (success, host
suite + debug APK). iOS build `36486408856` (device + simulator frameworks, unsigned app) succeeded
on `fd344d707`. Pure group 1 passes 279; group 2 keeps its documented standalone Downloads failure.
Desktop split suite **3,206 / 3,206**, 0 skipped / failed / duplicates (rest 1,673, playback 1,027,
Downloads 457, E2E 49) on final code head `7bf01c009`; desktop CI `36487928657` builds the Windows MSI
and is red only at the pre-existing vendored Linux `frame_copy_test` (`player != NULL`).
Release R8 was not re-run in this pass.

**Review finding fixed:** upstream memoized the tab actions on the lambda's identity; with Z's inline
lambda that could hold stale callbacks, so Z's per-composition call was restored (`8ffcb8d74`).

**Debt, not fixed:** `TabletFloatingTopBar` / `TabletTopPillItem` in `AppShellComponents.kt` are now
unused in both repos (desktop upstream still carries them); `StreamsScreen.kt` keeps a local
`ProviderFilterRow` beside upstream's shared one; mobile's jelly files sit in `commonMain` while
mobile upstream keeps them in `androidMain` (see the PATCH-SURFACE note).

**Physical QA still required (none of this was seen on a device):** the mobile bar in each style
with and without Social, RTL, a 320 dp phone and a tablet; the desktop top bar vs sidebar at narrow,
normal and 4K widths, including the profile popup; Home hero cycling and return on both; subtitles
across a binge (addon subtitle, embedded, off); TMDB on a fresh profile and on a profile that had
turned it off; desktop PiP as host and as guest (enter, exit, remote pause/seek while in PiP, episode
change while in PiP, leave the party while in PiP); the restyled desktop dialogs and sheets. Plus
everything already listed under the part-1 section below.

## Pre-release upstream convergence - COMPLETE ON INTEGRATION BRANCH (2026-09-28)

Branches `claude/pre-release-upstream-sync` in both Kotlin repositories are pushed and remain
unmerged. Mobile now carries vanilla `0.5.4-beta`; desktop carries vanilla `0.1.26-alpha`. The
durable conflict and decision record is `Docs/UPSTREAM-SYNC-0.5.4.md`. No stable release, feed
promotion, final RC, merge to `main` / desktop `Dev`, or Phase 10 work was performed.

**Final code heads before this documentation reconciliation:** mobile `671237076`; desktop
`9a095d8cd`. Mobile preserved Phase 9 Downloads, the standalone Downloads route, Z updater and
identity, Z Social / Watch Together (including its entry in the new player toolbar), party-owned
transport, and the iOS release-hardening fixes. Desktop preserved the same Z subsystems plus its
organized storage/migration, offline playback and Java 17 redirected-download timeout fix.

**Social/session recovery:** selectively integrated in both repos. Upstream was re-inspected at the
new exact tags and still contains both vanilla defects. V2 (an ordinary expired access token can be
classified as a dead account) and V3 (desktop installs share supabase-kt's JVM session storage) are
therefore retained as `drop-at-next-sync` patches. The recovery path waits for/refreshes the official
session, retries stale Social activation, and desktop moves the legacy shared login once into the
install data root. The full desktop run includes 3 rejection, 3 access/expiry, 6 install-scoped
storage, 1 bridge, 10 renewal and 5 Social recovery tests, all passing.

**Verification on those exact code heads:**
- Mobile Android host: **3,187 total / 3,181 passed / 6 skipped / 0 failed** across 367 suites.
  `assembleFullDebug`, release Kotlin compilation and release R8 all pass. A combined release
  assemble stops only at `validateSigningFullRelease`, because this machine has no release keystore.
- Mobile iOS CI run `36460723843`: **success** - device framework, simulator framework and unsigned
  Xcode app. Push CI `36459921568`: **success**, both on `671237076`.
- Desktop documented four-way split: **3,184 / 3,184**, 0 failed, 0 skipped and 0 duplicates - rest
  1,651; playback 1,027; Downloads 457; E2E 49. Windows MSI CI is green on `9a095d8cd`.
- Desktop CI run `36460011350` is red only before Kotlin tests at the pre-existing vendored Linux
  `frame_copy_test` assertion `player != NULL`; the Windows MSI job in that run succeeds.
- Pure harness: group 1 passes (**279 mobile, 278 desktop**). Group 2 still has the documented
  standalone-harness source-list failure (`DownloadItem`, `DownloadStatus`, `downloadSizeFigure`),
  followed by class-not-found fallout. The product Gradle suites above compile and run those tests.

**Focused convergence review:** no bad conflict resolution or release correctness defect remained.
No conflict markers, resurrected upstream scheduler/updater/navigation implementation, duplicate
old/new API, Watch Together transport bypass, identity/version/feed change, or lost player-toolbar
entry was found. The shared audit classified all 235 raw file differences: 146 are the expected
mobile-upstream 0.5.2 -> 0.5.4 gap, 59 pre-existed this convergence, 24 come from desktop's own
upstream delta, 3 are declared never-copy files, and 3 inspected seams are intentional (mobile's
lazy Android Downloads host scope and two fixtures adjusted for the new short-placeholder rule).
The Social/auth files are byte-identical; `ZSessionBridge` differs only by Native `atomicfu` versus
JVM `@Volatile`. No shared Z change is missing.

**Still required before a final RC:** physical QA remains the debug-65 Watch Together checklist in
the next section (iOS Social/lifecycle/sync/readiness/lock-screen/foreground/host-lock and the Android
Phase 6 party debt). The final-RC build must additionally smoke-test the synced player on Android,
iOS and desktop: new and legacy controls, the Watch Together toolbar entry, source/episode changes,
credits/post-credits skipping, subtitles, custom posters/shuffle where present, Phase 9 Downloads
and offline playback. Exercise Social after sleep/token expiry, and on desktop verify that release,
debug and vanilla installs do not steal one another's login. Then perform the version/serial bump as
the final tracked release commit and follow the release gate; none of that was done here.

## Mobile release hardening - Watch Together / iOS readiness (opened 2026-09-28)

**This is the current mobile state. Phase 9 below is DONE and is history.** A narrow pass to clear the
remaining mobile stable-release blockers. Feature-frozen: no Social / Watch Together UX, no Downloads, no TV,
no Phase 10. Branch `claude/mobile-release-hardening` (from `ca842ae19`), pushed, **not merged to `main`**.
No stable release, tag or feed promotion has been made.

### Blocker ledger

| # | Blocker | State |
| --- | --- | --- |
| 1 | iOS lock-screen / Now Playing party routing | **FIXED** (code + tests). Physical: OPEN |
| 2 | iOS `engineReadiness` | **FIXED** (code + tests). Physical: OPEN |
| 3 | iOS Social + Watch Together hardware QA | **OPEN**. Checklist below, on debug 65 |
| 4 | Android Phase 6 Watch Together QA debt | **OPEN**. Checklist below, on debug 65 |

Nothing moves to PHYSICAL PASS / PASS until the maintainer reports the device result.

### What changed

**Blocker 1: where the bypass was.** Two places in upstream's iOS player moved mpv without asking the runtime.
- `NowPlayingController.swift`: every `MPRemoteCommandCenter` handler (play, pause, toggle, skip +/-10 s,
  scrub) called `playPlayback` / `pausePlayback` / `seekByMs` / `seekToMs` directly.
- `MPVPlayerBridge.swift` `enterForeground`: it resumed mpv **unconditionally** on every return from the
  background. That played a film paused before the lock and, in a party, a stale position under a party that
  might be paused. This is vanilla behaviour, and the same bypass class.

**The fix reuses Android's seam rather than adding a second one.** `PlayerRemoteCommands` (a public Kotlin
interface that Swift calls) is implemented by `PlayerRemoteCommandRouter` over the existing
`PlayerExternalTransport`:
- Play and pause become `externalSetPlaybackState`, the path Android's media session uses. In a party,
  `submitPartyPlayPause` decides: permission, barrier, command execution. The engine moves only when no party
  owns the transport.
- Seeks and skips become a finished scrub (`handlePlayerControlsScrubFinished`, then `submitPartySeek`).
  Skips are relative to mpv's position read fresh, not to the 250 ms poll.
- Toggle decides from mpv's `pause` flag. "Is playing" is false during a rebuffer, so a pause pressed then was
  sent as a play, which in a party is a force start.
- The foreground return asks the runtime (`externalRestorePlaybackIntent`), which restores its **live**
  `shouldPlay`. It never resumes through a barrier hold, and it **never resumes a party guest**: the guest
  stays paused, and the away return or the next tick's drift correction (seek, then resume) puts it back. The
  host, being the party clock, keeps its own intent.
- A surface with no runtime (the trailer popup) keeps working: unanswered seeks and restores fall back to the
  engine.

Swift: `MPVPlayerRemoteCommands.swift` (new Z file) holds the `remote*` methods, and `NowPlayingController.swift`
calls them. This adds `NowPlayingController.swift` to the patch surface (`Docs/PATCH-SURFACE.md`, 2026-09-28
note).

**Blocker 2: a bridge gap, not an engine limit.** iOS runs libmpv, which already exposes everything Android's
libmpv reports. `mpvEngineReadiness` moved unchanged from `androidMain` to `commonMain`
(`MpvEngineReadiness.kt`). The Swift bridge now exposes `paused-for-cache`, `cache-buffering-state` (-1 when
unavailable, never read as 0 = empty), `seeking`, `core-idle` and `pause` from its existing refresh.
`PlayerEngine.ios.kt` reports `engineName = "libmpv"` and the real readiness, so `partyStarvedFor` no longer
falls back to the buffered-ahead guess on iOS. What each state means:
- **No source:** nothing loaded yet, a file being replaced, or the player torn down.
- **Buffering:** `paused-for-cache`, or a cache still filling, even while the party holds the member paused.
- **Unknown:** a seek is in flight, so the buffered-ahead fallback answers.
- **Ready:** everything else.

**Commits:** `3fbe02c92` (both fixes), `a30403eed` and `e482e3c04` (review fixes), `c38988d4b` (docs),
`1e198524f` (debug build 65). Android behaviour is unchanged: it does not use the router, and the moved
function is byte-identical.

### Verification

- **Android host:** **2,632 / 2,632** on `e482e3c04` (results deleted, `--rerun`), which is 2,616 plus 16 new
  tests: `PlayerRemoteCommandRouterTest` 7 and `IosEngineReadinessTest` 9. `:androidApp:compileFullDebugKotlin`
  green. What's New tests 21 / 21 after the changelog edit. `check-changelog.py` passes for mobile 127
  (25 entries).
- **iOS build (CI, macOS):** green on `3fbe02c92` (run `36402862053`) and `a30403eed` (run `36405558246`), which
  is all the Swift and iosMain code. `e482e3c04` onward touch only `commonMain`, docs and resources, which are
  compiled again by the debug release below.
- **Push CI:** green on `3fbe02c92` (`36402861986`) and `e482e3c04` (`36406297387`).
- **Pure suites:** group 1 OK (279). Group 2 still fails to compile on Downloads files, which is pre-existing
  and known, and `set -e` stops the script there. No file from this pass is in any pure group.
- **No iOS test can run here** (Windows). The routing and readiness logic live in `commonMain` so the host
  suite covers them; the Swift glue is covered only by the iOS compile and the physical pass.

### Debug build 65 (the physical QA build)

`debug-v0.4.13-z1.65`, a GitHub prerelease built from **`1e198524f`** by Debug release run **`36407706713`**. All four jobs
succeeded, and the iOS app was compiled again from the final code, so this covers `e482e3c04`. Assets:
`androidApp-full-debug.apk` (sha256 `b0d98e91...47c7f2`), `Nuvio-Z-iOS-0.4.13-z1-65-debug-unsigned.ipa` (sha256
`1852fd06...0e470`), `SHA256SUMS-Debug.txt` and `source-debug.json`. The SideStore debug feed on `main` was updated by
the workflow (`3a406ba27`). **No stable build.**

### /code-review gate (two passes, high then medium)

| Finding | Class | Outcome |
| --- | --- | --- |
| Foreground restore used the composed (stale) `playWhenReady`, and moved the engine in a party | Correctness | Fixed `a30403eed`: the runtime's live intent, barrier-aware |
| Party guest resumed at a stale position on the foreground return | Correctness | Fixed `e482e3c04`: a guest stays paused, and the party resumes it |
| Trailer popup: lock-screen seeks silently dropped (default callbacks) | Correctness (regression) | Fixed: engine fallback when no runtime answers |
| Toggle during a rebuffer sent play (party force start) | Correctness | Fixed: mpv `pause` flag |
| Skips computed from the 250 ms poll | Correctness | Fixed: fresh read. Two skips inside one mpv seek can still collapse (non-blocking) |
| Patch-surface widening not declared | Correctness (process) | Fixed: Z-owned Swift extension, commit message, PATCH-SURFACE note |
| Skip precision "undoes upstream's exact skip" | No action | False positive: mpv's default `hr-seek` makes the absolute seeks this now uses precise |
| Headset toggle during a barrier hold sends play | Non-blocking debt | Same as the in-app play button during a hold; holds are sub-second to seconds |
| External seek during an on-screen drag ends the drag | Non-blocking debt | Same on Android |
| Android computes `cache-buffering-state` inline; `paused` unused by the mapping; readiness test mirrors the adapter | Nit / debt | Not changed (Android untouched by design) |

**Release blockers found by the review: none.**

### Physical QA - debug build 65

Install `debug-v0.4.13-z1.65` (APK on the release; iOS through the SideStore debug feed). Parties need two
devices. Use desktop as the trusted reference peer where a second phone is not available. Record PASS / FAIL
and, for any FAIL, the time and which device.

**iOS (blockers 1-3)**
1. **Social shell.** The Social tab loads; your identity and avatar are correct; the Watch Together entry
   opens; switching tabs and back does not misroute.
2. **Lifecycle.** iPhone hosts and a guest joins, then the reverse. The lobby shows the right title and source,
   with no stale media from a previous party. Leave from both sides. Rejoin.
3. **Sync.** The host plays, pauses and seeks (forward, back, by scrub), and the guest follows each within a
   second or two. No 3-second or stale-source regression. No seek-then-rebuffer loop.
4. **Readiness.** The party holds through the initial load. Starve the iPhone (a heavy source, or Wi-Fi off for
   about 5 s): the party should hold or show it waiting, not run on while the iPhone is frozen. On recovery it
   returns to normal sync.
5. **Lock screen, iPhone as host.** Play, pause and seek from the lock screen and Control Center: the guest
   follows each. Headphone button toggle: same.
6. **Lock screen, iPhone as guest, host-only control.** Lock-screen pause and seek do **not** move the iPhone's
   player (refused), and it stays with the party. With collaborative control on, they move everyone.
7. **Lock and unlock.** Pause, lock, unlock: the film stays paused (it used to start again). In a playing
   party, the guest locks for about 30 s and unlocks: it does not play from where it stopped, it jumps to the
   party's position and plays. Watch whether the other members see it as **Away** while locked. iOS reports
   Away only from Compose, so this is the one to watch.
8. **Host lock.** The host locks for about 30 s and unlocks: guests see the party paused or waiting (not "host
   buffering"), and it resumes cleanly.

**Android (blocker 4, Phase 6 debt)**, S25 plus a second Android phone, or S25 plus desktop:
1. Host and guest join; play / pause / seek both ways.
2. Rebuffer recovery (Wi-Fi off for about 5 s on the guest).
3. Lock and unlock, Away shown and cleared, notification pause.
4. Leave and rejoin; no stale lobby media; title and logo correct.
5. Source realization: a guest picks a different compatible source and still syncs.
6. The Phase 6 extras if convenient: an Android-to-Android party; doze after 10+ minutes; an incoming call;
   a Wi-Fi-to-cellular handover.

## Phase 9 — Downloads Redesign: DONE (opened 2026-09-24, closed 2026-09-28)

**Plan:** `Nuvio Z/PLAN-phase-9-downloads-redesign.md` (the maintainer-approved product model and
the staged build sequence). Branches: `nuvio-z` `claude/phase-9-downloads`, `NuvioZDesktop`
`claude/phase-9-downloads`. Shared commits reach desktop by **cherry-pick** of the mobile commit
(a branch merge drags in mobile history desktop never merged - the Phase 8 convergence applied a
diff), plus desktop-only actuals.

### Phase 9 final physical QA - DONE (2026-09-28)

**This is the current state of Phase 9. Everything below it is history.** The maintainer reported the last physical
checks and closed the phase. No stable release, stable tag, feed promotion or merge to `main` / `Dev` has been
made, and **Phase 10 has not started** (maintainer instruction: do not start it yet).

**Reported by the maintainer on 2026-09-28:**
- **Desktop folder migration: PASS, physical.**
- **Desktop redirected download longer than 60 s: PASS, physical.** No retry at the 60-second boundary, and the
  transfer finished normally. This confirms the 60-second fix on a device.
- **iOS folder migration: not tested, waived.** The maintainer confirmed that downloads work on the latest iOS
  debug build but did not run the migration over an existing flat library, and chose to close the phase without
  it. That is a maintainer waiver, not a pass. Android migration was also not run. So **neither mobile platform
  has physically exercised the migration**, and the plan's "desktop once, plus one mobile platform" is met on
  desktop only. The migration mechanics differ from desktop only in the rename call (iOS `moveItemAtPath`,
  Android `renameTo`) and are covered by the host suite. Watch for this in the first stable's reports: a user
  upgrading over an existing flat library is the first real run.

**Distribution decision (maintainer, 2026-09-28): SideStore is the official iOS distribution path for Nuvio Z.**
TestFlight and an Apple Developer account are **no longer release requirements**. The unsigned SideStore IPA that
`android-release.yml`'s `publish` already ships next to the Android APKs *is* the matching iOS build, so the
policy and the workflow now agree. `Docs/RELEASES.md` and `ROADMAP.md` are updated to match. The TestFlight path
stays in the workflow, parked (`ios_testflight: if: false`), for a possible later App Store route.

**Final QA matrix changes** (the matrix below is updated in place): Folder migration is Desktop **Physical**,
iOS **Waived (not tested)**, Android **Not tested**. Transfer > 60 s through a redirect is Desktop **Physical**.

**What still stands between Phase 9 and a stable release** (none of it is Phase 9 work):
- **Mobile:** the iOS `NowPlayingController` party transport, iOS `engineReadiness`, the iOS Social/Watch
  Together hardware pass, and the Phase 6 Android Watch Together QA debt. These are the remaining global mobile
  blockers, to be cleared or waived by the maintainer. The Apple account is no longer one of them.
- **Both:** an explicit maintainer GO, then the release procedure in `ROADMAP.md` Phase 9 ("Release-gate pass").
  The desktop-title layout fix (mobile `42906a61d`, desktop `4ce5c9af7`) is pushed but not in debug 64 / 73.

### Phase 9 release-gate pass - DONE, RELEASE GATE PENDING (2026-09-28)

*Superseded by "Phase 9 final physical QA" above; kept as the record.* No stable release, stable tag, feed
promotion or TestFlight upload has been made, and no Phase 10 work has started.

**Final commits** (both branches clean, pushed, and **not merged** to `main` / `Dev`):
- **Mobile** `claude/phase-9-downloads` at **`43d9a325f`** (debug build 64). Last code commit `6ab634f46`. After it:
  STATUS, the changelog copy fix `f39f6133f`, the docs `0ae694190`, and the debug counter with debug changelog
  lines `43d9a325f`.
- **Desktop** `claude/phase-9-downloads` at **`71f483d27`** (debug build 73). Last product-code commit
  `f7526b5f2`. After it: `e55de6982` (STATUS), `89e54c9cb` (test-only race fixes), `aba35cb48` (the same
  changelog copy fix), `589ca0a58` (the split runner), and `71f483d27` (debug counter and debug lines).
  The earlier "owed on `f7526b5f2`" and "HEAD `e55de6982`" were the same code; that is resolved.

**After the gate pass (2026-09-28, found while making the promo screenshots):** one shared layout fix,
mobile `42906a61d`, cherry-picked to desktop as `4ce5c9af7` - `DownloadsWideLayout` now pads its column by
`screenTop` + status-bar inset + platform extra, as `NuvioScreen` does, so desktop's Downloads title no
longer sits ~10dp above every other tab's. Only the desktop two-pane view reaches that layout. Verified by
`:androidApp:compileFullDebugKotlin` and a desktop render; **not in debug build 64 / 73, not pushed**.
Desktop also carries test-only promo commits `b8cba74ef` and `50751ce63` (`ScreenshotRenderHarness`).

**Architecture (final).** One device-wide download engine (`DownloadStore`, `DownloadScheduler`, `SourceRealizer`,
`TransferHost`) under three platform hosts: Android in-process with a user-initiated job and a `dataSync`
fallback; desktop in-process, one `HttpClient` per attempt; iOS a system-owned background `URLSession` with a
handover window of 30 and **no "Downloads at once" setting**. Download Mode (Automatic / Assisted / Manual) is a
profile policy independent of Playback Mode. Finished files sit in `Title/Season XX/`, and the store stays
authoritative. Rows: Z-FEATURES D16-D24, W11 and C21 (now revision 15).

**Automated verification on the final code:**
- **Mobile.** On `6ab634f46`: Android host **2,616 / 2,616** (results deleted, `--rerun`) and
  `:androidApp:compileFullDebugKotlin`; iOS build run `36360424724` success; CI success on `6ab634f46` and
  `b8727a6ea`. The later changes are resource and docs only. After the changelog edit, the What's New host tests
  passed **21 / 21** (`ChangelogFileTest`, `WhatsNewSelectionTest`, `ReleaseNotesMarkdownTest`). Push CI on the
  final head runs the full host suite, the `AndroidUpdateChannelTest` release-channel guard and
  `assembleFullDebug`. Debug release run `36385902184` builds the APK and the iOS IPA from `43d9a325f`.
- **Desktop: `desktopTest` 2,799 / 2,799 on `589ca0a58`**, the complete suite. It ran in four disjoint parts
  with `scripts/run-desktop-tests-split.sh`: rest 1,291 (16 m 13 s), playback 1,002, downloads 457, E2E 49
  (9 m 8 s). There were 0 duplicates, every part reached `BUILD SUCCESSFUL`, and results were deleted before
  each part, with `--rerun`. The first complete run, on `e55de6982`, had **1 failure in 2,799**:
  `AssistedChoiceFlowTest.realSizesOverTheSizeRuleBecomeTheOverLimitDecision`. It was a test race, not the
  product. Two more of the same kind turned up when the class ran alone; all three are fixed in `89e54c9cb`,
  and the class then passed 15 / 15 alone. Details are in the desktop STATUS. `71f483d27` adds only the debug
  counter and debug changelog lines. Desktop CI (`36361360751`) is red only on the pre-existing Linux
  `frame_copy_test`; its Windows MSI job is green.
- `check-changelog.py`: mobile 127 (24 entries) and desktop 132 (12) pass.
- **Shared-code convergence:** no Phase 9 download, What's New, wizard or changelog file differs between the
  repos. Phase 9 touched only three files that differ, all known to be divergent: `strings.xml`,
  `MainAppContent.kt` and `MetaDetailsScreen.kt`. All 302 Phase 9 strings match, and the Phase 9 hunks of
  `MainAppContent.kt` are identical. Desktop's hero wires the same title-level `SelectedSeasons(emptySet())`
  flow and the same season-delete confirmation. There is no accidental drift.

**Physical QA matrix** (Physical = seen on a device; Automated = tests or renders only):

| | Android | iOS | Desktop |
| --- | --- | --- | --- |
| Automatic / Assisted / Manual | Physical | Physical (used through Phase 9) | Physical (used through Phase 9) |
| Assisted background discovery | Physical | Physical (`.56`) | Automated |
| Choose now | Physical | Physical tap (`.56`); the later visibility fix is automated | Automated |
| Ready / finished notification | Physical | Automated (never reported) | N/A |
| Pause / Resume | Physical (Pause all, Resume) | Physical (57: paused through the lock, resumed from its partial) | Automated (E2E) |
| Background / locked | Physical (screen off) | Physical (`.46`/`.47`, 57, the 42 episodes locked) | N/A |
| 30-task handover | N/A | Physical (the 42-episode run) | N/A |
| Notice past 30 | N/A | Automated (not rendered, not seen) | N/A |
| Network policy | Physical (Wi-Fi / mobile data) | Automated | Automated (never metered) |
| Progress (season, summary) | Physical | Automated | Physical (24-episode S6) |
| Live Activity | N/A | Automated (the Phase 9 lines were not reported) | N/A |
| Queue / concurrency | Physical | N/A (iOS decides) | Physical (24 episodes, 0 retries) |
| Delete / cancel, incl. discovery | Physical | Automated | Automated |
| Downloads UI / library | Physical (queue screen); the library redesign is render-only | Automated (render) | Physical (approved) |
| Title-level Download | Automated | Automated | Physical (wide hero) |
| Offline playback | Automated | Physical in Phase 8 (`.42`); the Phase 9 policy is automated | Physical |
| Offline autoplay | Automated | Automated | Physical |
| Profile / setup wizard | Renders approved; not reported on a device | Physical (`.56`) | Renders approved; not reported on a device |
| **Folder migration** | Not tested (automated only) | **Waived by the maintainer, not tested** (downloads on the latest debug work) | **Physical: PASS** |
| **Transfer > 60 s through a redirect** | N/A | N/A | **Physical: PASS** (no retry at 60 s, normal finish) |

**Remaining Phase 9 items (physical only)** - *closed 2026-09-28: 1 passed on desktop and was waived on mobile,
2 passed. See "Phase 9 final physical QA" above.*
1. **Folder migration smoke.** Launch over an existing flat library, then check that the files move into
   `Title/Season XX/`, the library lists them, and Play, autoplay and delete work, with nothing lost. Do it on
   desktop once, plus one mobile platform. The mechanics differ only in the actual's rename call (Android
   `renameTo`, iOS `moveItemAtPath`, desktop `Files.move`), so either Android or iOS is enough for mobile. The
   iOS debug build shows `nuvio_downloads` in Files; Android's folder is app-private
   (`adb shell run-as com.nuvio.app.z.debug ls -R files/downloads`). Debug 64 / 73 are the first builds that
   carry it.
2. **Desktop 60-second redirect fix.** One transfer that keeps receiving for **more than 60 s** through a debrid
   redirect, with no "Retrying shortly" at the minute, no timeout while bytes arrive, and a normal finish.

**Not Phase 9 work:** 10a / 10b are completed, rejected experiments. Subtitles (plan stage 11, a stretch) were
not built and are deferred. TV is Phase 10.

**Global stable-release blockers outside Phase 9:**
- ~~**Mobile:** no Apple Developer account and no TestFlight.~~ **Settled 2026-09-28: SideStore is the official
  iOS path, so this is no longer a blocker.** The original note: ⚠ The workflow and the written policy disagree.
  `android-release.yml` has `ios_testflight: if: false` ("parked in favor of SideStore"), and its `publish` ships
  Android plus an **unsigned SideStore IPA**. `Docs/RELEASES.md` and the ROADMAP still say Android waits for the
  matching iOS/TestFlight build. **Maintainer decision:** does the SideStore IPA count as the matching iOS build?
  Until that is decided, the written policy holds.
- **Mobile, also:** the iOS `NowPlayingController` party transport, iOS `engineReadiness`, the iOS Social/Watch
  Together hardware pass, and the Phase 6 Android Watch Together QA debt.
- **Desktop:** none outside Phase 9. It needs the merge to `Dev`, the bump and a `dry-run`. macOS ships unsigned.

**Non-blocking debt:**
- The Android host can stay up on mobile data while the rest of the queue waits for Wi-Fi (battery only).
- Startup makes about 2 filesystem checks per downloaded item.
- Desktop per-attempt `HttpClient`s are released only by GC on Java 17.
- Another profile's batch is judged with the on-screen profile's download policy.
- The full `desktopTest` now has to run split (scripts added).
- In `AssistedDiscovery`, the batch reads ready a moment before its candidates are handed over. A "Choose
  quality" tap inside that window shows "Finding sources N of N" briefly, then the choice.
- Older debt: deleting a profile leaves its downloads; the desktop live-status hook is a no-op; iOS force-quit
  restarts the window from zero; a queue beyond 30 needs the app reopened (by design); desktop CI
  `frame_copy_test`.

**Proposed stable identities** (read from the code; not applied):
- **Mobile:** `0.4.13-z1`, build **126**. `CURRENT_PROJECT_VERSION` is still `125`, which `0.5.0-beta+126`
  already shipped under `com.nuvio.app.z`, so the release bump must raise it. Serial `127` is already set. Tag
  `0.4.13-z1+127`. Android `com.nuvio.app.z`; iOS `com.nuvio.app.z` + `.DownloadsWidgetExtension`. Published as a
  stable GitHub release on `Zokaper/nuvio-z`, plus the SideStore `source.json`.
- **Desktop:** `0.1.23-alpha-z7`, `VERSION_CODE` 46, serial **132**, MSI ProductVersion `2.0.132` (upgrade UUID
  unchanged). Tag `0.1.23-alpha-z7+132`. Published as a stable GitHub release on `Zokaper/NuvioZDesktop`, through
  the in-app updater.
- Both bumps are release steps: each is the final commit on `main` / `Dev` before promotion, so they were
  deliberately **not** made here. The step-by-step procedure is in `ROADMAP.md` Phase 9, "Release-gate pass".

**Changelog copy (both repos, identical):**
- "Your downloads as a library" no longer says the page is "marked Downloaded", because the chip was removed.
- "Downloads now continue with the screen off" is iOS-only. Its text is about iPhone, and Android users were
  shown it.
- The stable copy was otherwise read as a user would read it: no build numbers, experiment names or engineering
  terms, and every claim has test or device evidence.
- Mobile has no "sorted into folders" line on purpose: mobile users cannot see that folder (Android's is
  app-private; Files sharing is on only in the iOS debug build).

**Debug builds for device QA** (maintainer request, dispatched and not watched): mobile **debug 64** (run
`36385902184`) and desktop **debug 73** (run `36385963112`). They are the first builds with the organized
folders, the chip removal and the five `/code-review` fixes.

### Phase 9 closeout - final /code-review gate (2026-09-28)

**Scope.** `/code-review` at *high*, read-only, then every finding re-checked against the code before any
change. Mobile: `git diff a8c52ccff..67a9595d4`. The base `a8c52ccff` is `main` at the Phase 8
closeout, the parent of the first Phase 9 commit `c4ba61523`. Production code in commonMain,
androidMain and iosMain, the Swift app, release workflows and scripts, and the changelog. Desktop:
`ca11c0cb7..c34152da5` (`Dev` after Stage 0's two merges), reviewed for what differs from mobile:
`desktopMain`, the build and workflows, and the shared-code drift. **The drift check came back
clean**: no Phase 9 download file under `commonMain` differs between the repos. Only the known
divergent `strings.xml`, `MetaDetailsScreen.kt` and `MainAppContent.kt` differ, and in the last one
only pre-existing social and back-handling code does.

**Result: 0 release blockers, 5 correctness fixes, 4 non-blocking debt items, 1 nit (fixed as a doc
correction).**

| # | Finding | Class | Outcome |
| --- | --- | --- | --- |
| 1 | `enqueueFromStream` took the owner, and the "existing copy" it replaces, from the profile **on screen**. Automatic and Choose-now queue from background work (`queueBatch`), so after a profile switch B's finished episode was deleted and A's download was filed under B | Correctness | **Fixed**: an `ownerProfileId` parameter; `queueBatch` passes `batch.ownerProfileId`; the replace lookup matches that owner. E2E `a download queued for another profile never replaces this profile's copy` |
| 2 | Desktop inherited the mobile-data rule (default Wi-Fi only) with no setting shown, and Windows reports any cost-flagged connection (a hotspot, metered Wi-Fi or Ethernet) as metered, so every download waited for Wi-Fi forever. **Regression vs `z6`** | Correctness | **Fixed**: `DownloadScheduler.isMeteredNetwork` is never true on desktop. The engine rule itself stays tested, since the E2E sets metered explicitly. E2E `desktop never holds a download for a metered connection` |
| 3 | `onDiscoveryFinished` looked the batch up in the on-screen profile's view, so a profile switch during background Assisted discovery dropped the result. An early Choose-now quality was never applied, and A was asked again | Correctness | **Fixed**: a device-wide lookup, as `batchExists` already does. Another profile's batch is still decided and queued, but nothing is announced on screen. Test `AssistedChoiceFlowTest.anEarlyChoiceIsAppliedForItsOwnerAfterAProfileSwitch` |
| 4 | Android: when the host was started for discovery (metered allowed), or by a "Download now anyway" item, it keeps running on mobile data while the rest of the queue waits for Wi-Fi. That costs battery; it transfers nothing wrong | Non-blocking debt | **Not changed.** Ending the host would also end the only thing that resumes those items when Wi-Fi returns (the in-process connectivity callback). A correct fix reschedules an unmetered host from the background, which Android 14 restricts, and that reopens the physically validated Android host (the brief says no without failing evidence). Post-Phase 9 |
| 5 | Offline autoplay crossed to the next season whenever nothing later in the current one was downloaded, so the last undownloaded episodes of a season were skipped silently, against "stops at a gap" | Correctness | **Fixed**: `offlineEpisodeRun(lastEpisodeOf)`. The player passes each season's last episode from the offline metadata snapshot (every episode of a downloaded season), and the boundary is crossed only from it. Unknown keeps the old rule. Test in `LocalPlaybackPolicyTest` |
| 6 | After `PlayLocal`, a blank URI read-back (the file deleted or moved a moment before) fell through to the network source list, **even offline** | Correctness | **Fixed**: `LocalPlaybackPolicy.whenLocalFileVanished`. Offline shows the missing-file message; online opens the sources as before. In both repos' `MainAppContent`. Test in `LocalPlaybackPolicyTest` |
| 7 | The organizer's load-time pass runs on every cold start under the store lock: a canonical path lookup and an exists check per completed item, possibly on the main thread | Non-blocking debt | Cost only: about 2 syscalls per item (a few ms for hundreds of items), and no wrong behaviour. A one-time "migrated" marker or an off-lock pass is the follow-up |
| 8 | Desktop `closeQuietly` calls `HttpClient.shutdownNow` reflectively, which does not exist on the shipped Java 17, so a per-attempt client is only released by GC. Two comments disagree about the runtime | Non-blocking debt | A client's selector thread and sockets outlive its attempt until GC; nothing is held forever. Follow-up: an explicit close path on 17, and one comment |
| 9 | iOS downloader comments still said the window is 12 | Nit | **Fixed** (comment only, both repos): 30, the 42-episode evidence, the late-position link-expiry trade-off, and a pointer to the do-not-shrink note |

**Also recorded (found while verifying #3; debt, not fixed):** `onDiscoveryFinished` / `applyEarlyChoice`
evaluate the batch with `policyProvider()`, the on-screen profile's download policy. Its size level
and fallback rules apply to another profile's batch in the same edge case as #3. Not a data-loss or
wrong-owner problem; fixing it means carrying a policy snapshot per batch.

**Checked and dismissed:**
- An interrupted file move heals on load.
- Pause all / Resume all from the notification load the store first.
- The iOS resolve-ahead persists its own result.
- The size telemetry and debug diagnostics are debug-only.
- The changelog guard has mobile 127 and desktop 132.
- Organized paths are confined to the downloads folder, with `..`, empty and absolute segments refused.

Commits: mobile `6ab634f46`, desktop `f7526b5f2`. The new tests would fail without their fixes: the
owner test sees its copy replaced, and the profile-switch test never sees the season queued. The
desktop-metered test is weaker: on this PC the old code also answered "not metered", so it pins the
rule rather than reproducing the bug. `AssistedChoiceFlowTest.whenTheSourcesAreInTheEarlyChoice...`
failed once in the Part 1 full run (2,746 / 2,747). It checked the notice log in the instant between
the items appearing and `announceMany` posting. Test race only; the assertion now waits for the
notice.

Tests after the fixes: mobile downloads + player + whatsnew 684 / 684 + app compile; desktop targeted
169 / 169. Final heads (mobile `6ab634f46`, desktop `f7526b5f2`):
- **Mobile:** full host suite **2,616 / 2,616** (results deleted, `--rerun`) +
  `:androidApp:compileFullDebugKotlin`. **iOS build success** (run `36360424724`) and CI success on
  `6ab634f46`.
- **Desktop:** the targeted 169 / 169 includes the whole `DesktopDownloadQueueE2ETest` (49) and
  `AssistedChoiceFlowTest`. ⚠ **The full non-E2E run was stopped by Claude Code under system memory
  pressure** after 2,748 passes and **0 failures**, before it finished; its orphaned Gradle worker was
  stopped. Owed: one complete `desktopTest` pass on `f7526b5f2` (split run, a quiet machine). Desktop CI
  stays red only on the pre-existing Linux `frame_copy_test`.

### Phase 9 closeout - organized download folders + the Downloaded chip removed (2026-09-28)

Maintainer request at closeout. Commits: mobile `67a9595d4`, desktop `c34152da5` (shared half + desktop
actual + E2E).

**1. The "Downloaded" chip over the logo on a downloaded show's page is removed.** The On this device block
already says it. Presentation only: layout, Resume, tabs and offline behaviour are unchanged. Re-rendered
(`DownloadsScreenRenderHarness`, `show-*` at phone, large-phone and four desktop widths) and read.

**2. Finished files are organized on disk: implemented, not deferred.** The engine turned out to allow it
without touching transfers. `fileName` stays the identity of the `.part` file and the flat destination,
every completed-file lookup goes through the persisted `localFileUri`, and nothing scans the folder. The
step is added after completion, not inside the transfer.

- **Layout** (`DownloadFileLayout`, pure): `Modern Family/Season 01/S01E01 - Pilot.mkv`; season 0 goes to
  `Specials/S00E02 - ...`; a film goes to `Dune - Part Two (2024)/Dune - Part Two.mkv` (the year comes
  from the offline title metadata when known). Names are sanitized for every platform: `: ` becomes
  ` - `, `/ \ |` become `-`, `"` becomes `'`, `* ? < >` are dropped, and control characters, leading
  dots, trailing dots/spaces, Windows device names and surrogate-safe truncation are handled (title 80,
  episode title 60, which keeps a Windows path under 260). Unicode is kept. Collisions are
  deterministic and case-insensitive. A title folder belongs to one `parentMetaId`: another title of
  the same name gets `(Year)`, then ` [tag]` (a 6-hex FNV of the id). A taken file name gets ` (2)`,
  ` (3)`..., for example the same episode on two profiles. **Names are presentation only**, and
  nothing derives identity from a path.
- **Moving** (`DownloadFileOrganizer`): only `Completed` items whose file sits flat in the downloads
  folder are moved, so a running, queued, paused or failed item, every `.part` file and every iOS
  background task are untouched. The new URI is **persisted first** (one immediate write for the
  batch). Then each file is **renamed** (Android `renameTo`, iOS `moveItemAtPath`, desktop
  `Files.move` without `REPLACE_EXISTING`): never a copy, never an overwrite. A failed rename writes
  the old URI back. A crash between the write and the rename leaves the store pointing at a path that
  does not exist yet; the existing `<downloads>/<fileName>` fallback in `resolveLocalFileUri` finds the
  unmoved file on load, and the load-time run moves it again. It runs at completion
  (`DownloadScheduler.onTransferCompleted`, under the store lock) and at every store load
  (`DownloadsRepository.ensureLoaded`), which **is** the migration. Being idempotent, an organized file
  is never picked again. It needs no network and no re-download.
- **Platform surface** (`expect` + Android / iOS / desktop actuals): `relativePathOf`,
  `existsInDownloads`, `fileUriFor`, `moveCompletedFile`. Each refuses a path with an empty, `.` or
  `..` segment, or one that resolves outside the downloads folder. `removeFile` then deletes only the
  layout folders it left empty (`File.delete` / an empty-contents check; never recursive).
  `resolveLocalFileUri` also finds an organized file after the data folder moved (the iOS container
  path changes across installs).
- **Deletion, offline, storage:** unchanged in kind. Deletes go through the persisted path per item.
  Offline play, autoplay and "file missing" read `resolveLocalFileUri` / `findPlayableDownload` as
  before. Storage figures are item bytes.
- **Race note:** between the URI write and the rename (sub-millisecond, under the lock), a reader of
  the raw URI could see a path that is not there yet. Every production reader resolves through
  `resolveLocalFileUri`, which finds the flat file in that instant. The E2E helper
  `assertContentOnDisk` now reads the same way.

**Tests.** `DownloadFileLayoutTest` 12 covers episode, film and year, specials, no episode title,
unsafe characters and device names, Unicode and cut, same-name titles and films, shared folder,
numbered copies, determinism and year parsing. `DownloadFileOrganizerTest` 10 covers flat-library
migration, persist-before-move, a failed move keeping the old path (then succeeding next run),
idempotence, the interrupted move, active and unfinished downloads untouched, a missing file left
alone, single-item completion, two profiles, and a row changed meanwhile. The desktop E2E adds 2 on
real files through the real repository: a finished episode filed with nothing left flat, and the
migration case. That one covers a flat library migrating on load with a paused download's `.part`
left in place, a restart reloading the same paths, the next episode playable at its new path, a
missing file still reading as missing, and episode and title deletes removing only what they
emptied.

Results: mobile focused 53 / 53 + `:androidApp:compileFullDebugKotlin`; desktop targeted 72 / 72 (E2E
47 / 47, new common tests, render harness, request test). Full suites on `67a9595d4` / `c34152da5`: mobile host 2,608 / 2,608 (the 6 `androidFullHostTest` tests run only when the build graph selects the full distribution); desktop 2,746 / 2,747 + E2E 47 / 47 (the one failure is a test race, fixed with the review below). iOS build on `67a9595d4`: **success** (run `36357393226`), CI success.

**Not physically seen yet.** The first launch of a build with this moves an existing library. Worth watching
once on each platform: the library still plays offline, and the folder reads as `Show/Season 01/...`.

### Phase 9 closeout verification (2026-09-27)

**Feature-frozen.** From here on, only regressions, release blockers, correctness bugs and doc
corrections change code. The gate table is in `ROADMAP.md` Phase 9 §L, "Closeout state".

**Repo state checked first.** Both `claude/phase-9-downloads` branches were clean and level with
`origin` (mobile `6de571d28`, desktop `c55486a6e`). They are not merged to trunk, and neither merge
conflicts: mobile `main` is ahead only by 15 `source-debug.json` feed commits, and desktop `Dev`
(`ca11c0cb7`) is an ancestor of the branch.

**Published QA builds, checked on GitHub:** mobile `debug-v0.4.13-z1.63` is a prerelease on tag
commit `7aeddc1a7` (run `36348950109` success), with the APK, the unsigned IPA, SHA256SUMS and
`source-debug.json`. Desktop `debug-v0.1.23-alpha-z6.72` is a prerelease on `c55486a6e` (run
`36348951840` success), with the MSI and the arm64 DMG. Stable lines are untouched: mobile's last is
`0.5.0-beta+126`, desktop's `0.1.23-alpha-z6+131`.

**Release identity, as the next stable would take it:** mobile `Version.xcconfig` reads
`0.4.13-z1`, build `125`, and `ReleaseSerial.xcconfig` reads `127`. ⚠ `CURRENT_PROJECT_VERSION` is
still **125, the same as `0.5.0-beta`**, so the release bump must raise it (Android `versionCode` /
iOS `CFBundleVersion`). The serial is already 127, the next free one. Desktop reads
`0.1.23-alpha-z6` / serial 131; its release bump goes to `0.1.23-alpha-z7` / **132**, which the
changelog already carries. Both bumps are release steps and were not made here.

**Physical evidence reported by the maintainer at closeout** (recorded in Z-FEATURES D16-D24 and
ROADMAP §L):
- **iOS, final 30-window model:** Modern Family S2 + S3, about 42 episodes, queued, phone
  locked. On return **every episode had completed**, and the files were checked valid. This is the
  strongest evidence yet for the system-owned model. It does **not** prove a queue beyond 30,
  force-quit mid-queue, or the `.48` checklist as a formal pass.
- **Android:** Automatic / Assisted / Manual flows, background discovery and the ready
  notification, atomic Pause all, Resume, partials surviving retries, a stable season denominator
  (the notification too), mobile data vs Wi-Fi, deleting active work and discovery, the
  dead-connection fix, logical FIFO without idle slots, later items running during an earlier
  item's backoff.
- **Desktop:** downloaded content plays offline, autoplay reaches the next episode, the wide
  title-level Download works, and the current UI was approved. **The 60-second redirect fix has not
  been re-run on desktop 72.** The desktop debug log on this PC
  (`nuvio-debug-20260927-223322-p51872-1fb8.log`) is the pre-fix diagnosis run: it started at 22:33
  local, before 72 was published at 23:54. A **desktop 72 run** since then
  (`nuvio-debug-20260928-002707-p29536-13a8.log`, Java 17.0.20.1) downloaded Modern Family S6: 24
  episodes, **24 completions, 0 failures, 0 retries**. The longest transfer was only 30 s, though (fast
  link), and the cut only ever hit transfers past 60 s. So this run is clean, but it **does not
  confirm the fix**. That needs one transfer running longer than 60 s.

**Doc/changelog corrections made at closeout (no behaviour change):**
- `Docs/Z-FEATURES.md` **revision 14**: the owed Phase 9 rows (D17-D24, W11, C21). D16 is moved to
  the final iOS model and its 42-episode evidence. D1/D3/D4 (presets) are superseded and moved to
  §11, and the D6 note on the desktop sidebar is settled.
- `changelog.json` (both repos, identical): the unreleased stable entries described Phase 9 as it
  stood before the last three passes. Now: Assisted described as "you choose the quality"; the
  size levels named; **Your downloads as a library** and **Seasons find their sources in the
  background** (mobile 127 and desktop 132); **Long queues keep going on a locked iPhone** (mobile,
  iOS); **Downloads no longer restart every minute** (desktop 132). That last one is user-facing:
  stable `z6` still sets `HttpRequest.timeout(60 s)`, so shipped desktop users hit the redirect cut.
  `check-changelog.py` passes for mobile 127 (24 entries) and desktop 132 (11).
- `IosBackgroundTransferReconciler.SUBMISSION_WINDOW`: the comment now says outright that lowering
  the window cannot limit concurrency, why 10a/10b were rejected, and the 42-episode evidence.
  Comment only.
- `ROADMAP.md`: "Guided" -> "Assisted", the Phase 9 heading state, and the §L closeout table.

**Verification (closeout HEAD, results deleted first):**
- Android host `:composeApp:testAndroidHostTest` **2,592 / 2,592** (`--rerun`) +
  `:androidApp:compileFullDebugKotlin` pass.
- Desktop `desktopTest`: **2,770 / 2,770** on desktop `f982d176b` (the closeout commit), in two runs: everything except the
  download E2E class, 2,725 / 2,725 in 19 m 40 s (`-I` a session-only init script excluding the class), then
  `DesktopDownloadQueueE2ETest` alone, 45 / 45 in 9 m 2 s. Results were deleted before each run, with `--rerun`.
  ⚠ **Run as one task, the suite now exceeds `desktopTest`'s fixed 20-minute `timeout` on this machine.**
  It hit the cap twice at about 20 m 30 s, still making progress, with no hang. It needs a split run or a
  higher cap (non-blocking release-engineering debt).
- CI on the branch heads: mobile `CI` and `iOS build` green on `7aeddc1a7` (the IPA of debug 63 is
  the iOS compile check for the last code change). **Desktop `CI` is red on every push since
  2026-09-03, `Dev` included**: its `Desktop tests` job dies in the vendored native
  `frame_copy_test` (`buildNativeLinux`) on Linux before `desktopTest` runs, and its Windows MSI job
  passes. This is pre-existing (recorded at the Phase 6 closeout), is not run by the release
  workflow, and is non-blocking debt. The local `desktopTest` stands in for it.

**Still open before stable (outside Phase 9's code):** no Apple Developer account and no
TestFlight, so by policy there is no mobile stable (Android may not ship alone). Also open:
`NowPlayingController` party transport, iOS `engineReadiness`, the iOS Social/Watch Together
hardware pass, and the Phase 6 Android Watch Together debt. For desktop stable: a device re-run of
the 60-second fix on 72, then the trunk merge, the version bump and a `dry-run`.

**What the maintainer reported at the opening (the standing question):**
- iOS `.48`: checklist not formally run; "Choose source manually" downloads; downloads functional.
- **Android: screen off -> rows read "Waiting for connection" on return; no notification at all.**
- **Desktop: a friend on the live release, offline on a plane, pressed play on a downloaded
  Modern Family episode -> error dialog -> OK -> the app closed.** Worked later online. That
  "dialog, then exit" is Compose Desktop's default window exception handler: an uncaught
  exception, not a file fault. **Not yet reproduced** - see the offline harness below.

**Stage 0 (done):** desktop `Dev` got Phase 7 and the Phase 8 convergence as two separate
`--no-ff` merges after verifying Phase 7 on its own (`desktopTest` 2,427/2,427 on `9a1489645`).
`Dev` = `ca11c0cb7`, tree identical to the tested convergence (2,512/2,512). Pushed.

**Checkpoint 1 (`c4ba61523`; desktop `7ab4d6edc` + actual):**
- Android: downloads ask for `POST_NOTIFICATIONS` at the first request; the user-initiated
  job's schedule result is checked, with a `dataSync` foreground-worker fallback; a
  `ConnectivityManager` callback re-checks connectivity on every change; foreground and host
  start resume System-paused items (`resumeSystemPausedDownloads` had no production caller).
  One summary notification (the host's own id) + a per-title/season "finished" notification.
  Debug builds log to `Download/NuvioZ-diagnostics/`.
- Offline play, all platforms: `LocalPlaybackPolicy` (offline never reaches for the network),
  missing-file message, offline title page -> Downloads view, offline autoplay through
  downloaded episodes (stops at a gap), damaged-local-file message, offline Home banner.
- Verification: pure 872/872, Android host 2,392/2,392, desktop 2,533/2,533. **No device yet.**
- Published for QA: mobile `debug-v0.4.13-z1.49` (run `36045406001`), desktop debug 62
  (run `36047294182`).

**Stage 5 policy core (`8207ceba9`):** `DownloadPolicy` / `DownloadSizeLevels` /
`DownloadEntryRouter` (pure), `DownloadSourceSelector`, `DownloadPolicyRepository` with its own
`download_policy` sync payload and preset migration. Not wired into any flow yet. Size-level
numbers are **provisional** until calibrated and reviewed. Pure 883/883, host 2,425/2,425.
Also fixed: `SocialFeaturePreferencesStorage` was never initialized on Android.

**Offline reproduction harness (desktop):** the shipped runtime is Java 17, so the resolver SPI
is unavailable; `-Djdk.net.hosts.file=<file listing only localhost>` makes one JVM offline.
`offline-repro.ps1` runs an installed build against a *copy* of its data (`APPDATA` redirected),
with `-Dnuvio.debugTools=true` so the release build writes its debug log. A synthetic Completed
Modern Family S01E01 (libmpv-encoded) can be injected. Startup offline was verified clean; the
play-path clicks need the maintainer. Tools are in the session scratchpad; they move into
`NuvioZDesktop/scripts/` with the next desktop commit.

**Stage 4, first slice - device settings (`bf0aa7697`; desktop cherry-pick):** `DownloadDeviceSettings`
(device-local, stored with the download state, never synced): mobile data Wi-Fi only (default) /
Ask / Always; downloads at once 1-4 (default 2, Android + desktop; iOS keeps window 12). Items the
network may not carry read **"Waiting for Wi-Fi"** with a **Download now anyway** row action.
The platform request carries the effective permission, so iOS `allowsCellularAccess` and the
Android job constraint agree with the queue (before this, rule Always would still have been
refused by both). Wi-Fi return: Android's network callback; elsewhere a recheck loop runs only
while something waits for Wi-Fi. iOS background behaviour is unchanged.
Known gaps, by plan: **Ask** behaves like Wi-Fi only until the Ask prompt (stage 6); no settings
UI yet (stage 8); on desktop the setting is profile-scoped until the device-wide store (rest of
stage 4). This session resumed an interrupted one: the partial diff was intact; added on top were
the platform-request fix, the iOS Live Activity mapping, the recheck loop, the row action and the
desktop E2E cases. Pure 883/883, Android host 2,430/2,430, common + Android compile pass;
desktop `desktopTest` 2,573/2,573 (with policy core cherry-picked + a desktop `DownloadPolicyStorage` actual).

**Physical `.49` (maintainer, 2026-09-24, Android on mobile data / hotspot, not Wi-Fi):** screen off,
back later -> the row read "Waiting to retry... retrying in 5, 4, 3...". **Android background
downloading is NOT physically passed.** This is an unresolved observation from a metered
environment, not a clean Wi-Fi baseline. Code has changed since (`.49` scheduled the background
job with an UNMETERED constraint for every item, since nothing could allow mobile data - so on
mobile data the host job could never run; that is a *hypothesis* for this run, not a confirmed
cause). Re-test the final stage 4 build, ideally on Wi-Fi. Desktop debug 62: no result yet.

**Stage 4 - engine simplification (`514b2faae`; desktop `bf282a4c2` + `f12dbcee5`):**
`DownloadsRepository` (2,766 lines) keeps the public API; the engine moved out, code verbatim
where it could be:
- `DownloadStore` - persistence, **one device-wide store**, `ownerProfileId` on items and batches,
  per-profile views (`uiState`, `batches`) that follow the active profile reactively. A profile
  switch changes the view only (it used to reload the queue). The Android notification, the iOS
  Live Activity, the Android host's idle wait and "Pause all" use every profile's items
  (`deviceItems`). Migration: owner-less payloads -> primary profile (1); desktop's
  `downloads_<profile>` payloads merge into `downloads_device`, tagged, and are **left on disk**.
- `DownloadScheduler` - slots, connectivity + Wi-Fi gates, retry/watchdog timers, reclaim sweep,
  transfer callbacks and the generation fence.
- `SourceRealizer` - re-minting, size verification, freshness. `failureOutcome` is pure and
  tested (a known-uncached source fails at once - the NothingCached rule).
- `SystemOwnedTransfers` - the iOS background-session model (inventory, claims, snapshot,
  ordered submission, resolve-ahead) **moved unchanged**, reached only via
  `TransferHost.SystemOwned(window = 12)`.
- `TransferHost` replaces seven platform members (five were no-ops off iOS). Android
  `InProcess(recoversSystemPauses = true)`, desktop `InProcess(false)`, iOS `SystemOwned`.
- Queue moves: To top / To bottom queue-wide; Up / Down swap with the **visible** neighbour.
- Android host: network requirement is queue-wide (`DownloadHostPlanner`), not the first
  transfer's - addresses the `.49` hypothesis, **unverified on a device**.
- Diagnostics (all platforms): failure / retry / connection-wait lines now carry
  `net=<type> metered=<bool>` and on Android `foreground=` / `hosting=`; new events
  `engine_start`, `store_loaded`, `store_migrated`, `store_corrupt`, `profile_view`, `wifi_wait`,
  `inventory_plan`, `load_placeholder_requeued`, host queue summaries. Nothing was removed.
- JVM loops: the 416 and 206/200 decisions are shared pure functions. **No `jvmCommon` source
  set:** the loops differ in HTTP stack (OkHttp vs `java.net.http`) and stall mechanics, and a
  merge would rewrite the Android path whose screen-off behaviour is still unresolved.
- **Not done in stage 4, deliberately:** `DownloadPresentation` (the shared user-facing state
  mapping). It lands with the stage 7 screen/notification redesign that consumes it.
- Known gap: deleting a profile leaves its downloads in the device store (not shown anywhere).

Verification: pure 883/883; Android host 2,452/2,452 (`--rerun-tasks`, +22 tests); common +
Android compile pass; CI + iOS quick check green on `514b2faae`; desktop `desktopTest`
2,597/2,597 (`--rerun-tasks`, JBR SDK; +2 E2E: per-profile views over one engine, per-profile
payload migration). Debug build **50** ([`debug-v0.4.13-z1.50`](https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.4.13-z1.50), prerelease, Debug release run `36065558816`, IPA + APK, commit `94fa7fdbf`) is published for the physical re-test:
iPhone locked-queue regression (must match `.46`), Android screen-off **on Wi-Fi**, desktop.
None of those are verified until the maintainer reports them.

**Stage 6 - flows UI (`7a99073aa` + render fix `c6b501ecb`; desktop cherry-picked, see
`NuvioZDesktop/STATUS.md`):** `DownloadFlowController` is the only way into a download - title
button, episode rows, seasons, long-press sheets, "Change" (toast and queue-row menu), "Choose
manually" on attention cards. By Download Mode:
- **Automatic**: starts at once; a whole show asks for seasons first (All / Unwatched / None, "Only
  unwatched episodes"; opens on Unwatched for a started show, All otherwise). Toast "Downloading ·
  1080p · 2.1 GB" with **Change** -> the Assisted sheet for that item.
- **Assisted**: one row per resolution (best match each, preferred pre-selected; season rows show
  "about 24 GB for 22 episodes" and "not for N episodes" -> those become Use-nearest entries while
  the rest proceed). "Choose manually" at the bottom for a single item.
- **Manual**: single -> the download source list (tap enqueues with **Undo**, never plays, goes
  back); several -> new **Choose sources** screen (Pick per episode, "Let Nuvio pick the rest" =
  the Assisted sheet over what is left).
- `DownloadBatchCoordinator` replaces `PresetDownloadCoordinator`. Entries carry their reason
  (`OVER_LIMIT`, `RESOLUTION_MISSING`, `NOTHING_CACHED`, `NO_SOURCES`, `MANUAL_PICK`).
  **NothingCached rule held:** discovery now runs the local debrid cache check, and the selector
  reads the service's answer before the addon's text (before this, an unmarked but cached torrent
  would have been NothingCached for lack of a marker). NothingCached/NoSources offer **Check again**
  and never the manual list; known-uncached rows in the download source list are disabled and
  labelled "Not cached on your debrid service".
- Free-space warning before a batch starts (Download what fits / Cancel); mobile-data rule **Ask**
  now asks once per app session; delete confirms (title-page season delete, manage sheet, queue rows).
- Retired: `PresetDownloadDialog`, `PlaybackModeDownloadRouter` (+ tests), the stream list's preset
  sheet, the dead `onDownloadManually` plumbing. The Playback Mode card's download line now names the
  derived Download Mode. The review card only stops offering impossible actions; its redesign is stage 7.
- Presets still exist in Settings -> Downloads until stage 8 replaces that screen.
- **Size levels are still provisional** (calibration + maintainer review owed).

Verification: pure **900/900**; Android host **2,468/2,468** (results deleted, `--rerun`: +33 new,
-17 retired router/copy tests); `:androidApp:compileFullDebugKotlin` passes; desktop `desktopTest`
2,620/2,620 and pure 890/890. Render review: 11 surfaces x 4 widths, PNGs read; three defects fixed.
**Nothing physical** - no debug build cut for stage 6 alone; the next one carries stages 6+7.

**Stage 7 - Downloads screen + attention (`301137be4`, render fix `b6e23a9a6`; desktop cherry-picked):**
- **`DownloadPresenter`** (`DownloadPresentation.kt`) is the one vocabulary: Finding a source / Queued /
  Downloading / Waiting (connection, Wi-Fi, retrying shortly, starting, resuming) / Paused / Needs you /
  Downloaded. Plain line only; attempts, provider, last error, retry countdown and engine state are the
  **detail on tap**. The screen, the **Android summary notification** (waiting reason + "N need you") and the
  **iOS Live Activity** state all read it (`plainText` / `plainTextOf` share one string mapping). The widget's
  state names are unchanged; a system pause still shows as paused there. The `.49` "Waiting to retry...
  retrying in 5, 4, 3" line is now "Retrying shortly" with the countdown in the detail - a wording change,
  **not** a fix for whatever made Android retry (still unresolved physically).
- **Needs you = exactly four kinds.** `DownloadItem.failureKind` (STORAGE / NOT_CACHED) is set where a download
  fails, so nothing parses localized error text. `AttentionGrouping`: one card per title/season and reason;
  actions Allow (with size) / Use nearest / Check again / Retry / Free up space / Choose sources + Let Nuvio pick /
  Remove, per-episode "Choose" only where a pick can help (never for nothing-cached, no-sources or storage).
- Screen: storage bar (all profiles + free space), Needs you, "Free up X of watched episodes" (suggested,
  confirmed, never automatic), queue with a **season as one expandable row** (combined progress, "Season 2 · 4
  left · 2 done", pause/resume all, move up/down past the neighbour row, cancel remaining keeps completed), detail
  sheet (Pause/Resume, Change, Download next, Delete), On this device. Remove/cancel/delete all confirm.
- **Deliberately not done:** `DownloadBatchEntryState` was not shrunk to Deciding/NeedsDecision/Enqueued (it is
  persisted; the presenter maps the old states instead). The title page's download controls still use
  `DownloadPresence`, not the presenter.
- **Found by CI:** stage 6 used JVM-only `toSortedMap`, so the iOS link failed from `7a99073aa` until
  the fix `709531113`. Android/desktop never saw it.

Verification: pure **900/900**; Android host **2,491/2,491** (results deleted, `--rerun`; +17 presentation
tests, +6 summary/flow); `:androidApp:compileFullDebugKotlin` passes; desktop `desktopTest` **2,638/2,638**
(+ `DownloadsScreenRenderHarness`). iOS build (dispatched: it only runs on pushes touching iOS paths, which is how the stage 6 break got through) **passed** on `709531113`, run `36081660584`.
Render review: stage 6 (11 surfaces) + stage 7 (screen + detail) x 4 widths, PNGs read, five defects fixed.

**Stage 7 render review (maintainer, 2026-09-25):** the functionality and information model are **approved**; the
visual design was **not** ("a debug/admin dashboard, not a media app": identical rounded rectangles, 1,900px desktop
rows with actions at the far end, Needs you painted pink, a busy season mega-card, "Unwatched" twice in the season
chooser, six floating "Pick" labels, no artwork in the fixtures). Decisions carried with it: **no physical-QA build
and no stage 8 until the revised renders are approved**; the size levels stay provisional; the next physical-QA build
must carry lightweight debug catalogue/source-size logging (no URLs, no headers) so the levels can be calibrated.

**Stage 7 composition pass (`de8038613`; desktop `8fc71cb03` + harness `cb51188ce`):** presentation only - no state,
engine or presenter change. Made on desktop (where the render harness lives) and cherry-picked here; `strings.xml`
auto-merged.
- Artwork everywhere (`DownloadsArtwork.kt`: poster / still, the title's initial when there is none). The Downloads
  screen caps at 880dp and Choose sources at 720dp, centred (`Modifier.downloadsContentWidth`), header included.
- **Needs you** = one panel: poster, title, the problem in one line with the colour on its icon only, up to 3
  episodes (+N more; "Choose" kept within 440dp of its episode), one filled primary pill + tonal alternatives.
  **Remove is a corner close control** (still confirms). "Season 3 · 2 episodes"; a single episode drops the count.
- Queue rows are flat. A season shows **its own totals** ("1.7 GB of 3.7 GB · 45%", previously the lead episode's
  bytes against the season's bar), chevron by the title, and a dense inset episode list (E3 · title · state).
  **"Download now anyway" lives inside the Wi-Fi-waiting episode's text column.** Row controls tinted (they
  rendered dim outside a Surface).
- Watched cleanup moved under the storage bar as a quiet outlined line. "On this device" rows flat, "3 episodes"
  instead of "3 downloaded episode(s)".
- **Season chooser - one selection model:** Unwatched / All episodes (shown only once the show is started) + a
  checklist with per-season counts; a fully watched season cannot be ticked under Unwatched; Select all / Clear.
  The All / Unwatched / None presets and the "Only unwatched episodes" switch are gone. Rules:
  `DownloadFlowRules.isSelectable / selectionForMode / selectAll / offersUnwatchedMode` (+3 tests).
- **Choose sources:** poster header with progress, one list with three visibly different states (tick / spinner /
  open ring + chevron); the whole row is the pick target. **Resolution sheet:** poster heading, radio + 2dp accent
  border, size on the right with "about X each" for seasons, cautions behind a warning icon.
- Render harnesses: generated poster/still art per title (`DownloadRenderFixtures.kt`, via Coil's preview handler,
  offline) and plausible titles/episodes/sizes; the screen harness now renders the production
  `downloadsRootContent` inside `NuvioScreen`. The review caught and fixed: Choose sources' primary button eating
  the title column on desktop (title rendered one letter per line), a heading line-cap truncating dialog bodies,
  pills wrapping one per line on phones.
- **Revised render set:** `Nuvio Z/render-review/phase-9-stage-7-composition/` (`screen/` 8, `flows/` 44 PNGs;
  360 / 420 / 1280 / 1920 wide). Source: `NuvioZDesktop/composeApp/build/{downloads-screen-render,download-flow-render}/`.

Verification: pure **903/903**; Android host **2,494/2,494** (results deleted, `--rerun-tasks`) +
`:androidApp:compileFullDebugKotlin`; desktop `desktopTest` **2,641 run, 2,640 pass** - the one failure is
`NetworkQualityPlatformDesktopTest.currentReturnsPromptlyWithoutBlockingCaller` (a 200ms wall-clock assertion on a
PowerShell probe), which failed twice while other Gradle builds loaded the machine and then passed 2/2 on this tree
and 2/2 at the pre-pass commit `890518221`: load-sensitive, not this change. iOS build (dispatched) **passed** on
`d1ac7d472`, run `36145095349`.

**Stage 7 render review (maintainer, 2026-09-25): revised set APPROVED in direction.** Do not redesign stage 7
again. Five small polish items were asked for and done (`822563046`; desktop `41f0d6e0b` + fixture `3a1da754d`):
- Choose sources: "Let Nuvio pick the rest" -> a **tonal "Auto-pick remaining"** (the Needs you action uses the
  same words); the episode list stays the focus.
- Chosen rows read **"1080p · 2.3 GB · WEB-DL"** (resolution · size · `releaseQuality`), not the stream's file name.
- Season chooser: **"187 episodes selected"** over **"9 seasons"**. The count already followed Unwatched / All
  episodes - the old one-line "N episodes · N seasons" just did not say so, and wrapped mid-phrase on phones.
- Resolution sheet: **"4K unavailable for 2 episodes" / "720p unavailable for 1 episode"** (plurals), one caution
  per full-width line under the row. Before, the caution shared a column with the size and wrapped letter by
  letter at 360dp.
- Needs you: several problems on one title/season render under **one poster and name**, each with its own
  problem line, Remove, episodes and actions. Presentation only (`groupBy(parentMetaId, season)` in the panel);
  `AttentionGrouping` and the cards are unchanged.
Re-rendered at four widths and read; no further full render review is owed unless the UI changes materially.

**Size telemetry (`575f247eb`; desktop cherry-pick):** `DownloadSizeTelemetry`, **debug builds only**. Every
discovery writes `event=size_sample kind=episode|movie runtime=N total=N part=i/n sources=...`, 20 sources per line,
80 max; each source is `height:MB:GBh:cache:quality:codec:hdr:dur` (`GBh` from the source's own duration `s`, else
the title runtime `t`; `cache` C/H/N is the selector's evidence). Every decided entry - Automatic, Assisted
resolution pick, Use nearest - writes `event=size_pick ... decision=... source=<token>`. **No URL, header, token,
file name, stream title, provider, addon or title**; quality/codec are reduced to 12-char tags and anything URL- or
header-shaped becomes `other` (tested). Lines land where `DownloadDiagnostics` already goes: Android
`Download/NuvioZ-diagnostics/`, the iOS debug probe log, the desktop debug log. **The size levels stay
provisional**; proposed calibrated values go to the maintainer once real samples exist.

Verification: pure **903/903**; Android host **2,498/2,498** (results deleted, `--rerun-tasks`; +4 telemetry) +
`:androidApp:compileFullDebugKotlin`; desktop `desktopTest` **2,645/2,645** (results deleted,
`--rerun-tasks`; the load-sensitive `NetworkQualityPlatformDesktopTest` passed this time).

**Published for physical QA (2026-09-25):** mobile **debug 51**
([`debug-v0.4.13-z1.51`](https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.4.13-z1.51), run `36166846582`,
IPA + APK, commit `1d8c9ee32` - the IPA build is also the iOS compile check for the polish) and desktop **debug 63**
(`debug-v0.1.23-alpha-z6.63`, run `36167041339`). What to test on it: stage 6 flows (Automatic / Assisted / Manual,
season chooser, Choose sources, free-space warning, mobile-data Ask, delete confirms, NothingCached); stage 7 screen
and Needs you; **iPhone locked-screen queue regression** (must match `.46`); **Android screen-off/background on
Wi-Fi**; Android mobile-data vs Wi-Fi rules (the rule is still only settable from stage 8, which is *not* in 51 -
Wi-Fi only is the default); size samples (`size_sample` / `size_pick` in the diagnostics logs). **Nothing is
verified until the maintainer reports it.**

**Stage 8 - wizard + settings (`1ebb6da97`, fix `d92655767`; desktop `aaf98b2b3` + `8997cffcd` + actual/harness
`e9d3d0f90`). Not in debug 51.**
- **Wizard revision 10.** Two new steps after Playback setup: **Download Mode** (Automatic "Recommended" /
  Assisted / Manual cards; the mode storyboard reuses playback's three processes - Manual = Classic, Assisted =
  Streamlined, Automatic = Instant - ending on a download icon) and **Download setup**, per mode (plan stage 2):
  Automatic = resolution, file size (with "About 2 GB per hour of video at 1080p"), fallback; Assisted = file size;
  Manual = nothing; phones add mobile data. Manual on desktop drops the step.
- **Three runs** (`setupWizardRun`, pure, tested): **Full** (fresh, or completed < 8); **Upgrade** (8 or 9: only
  the two download steps, no Welcome, subtitle "New: downloads have their own mode now", closable - the close
  control is "Not now"); **Device** (profile current, this *phone* never set up: the mobile-data question alone).
  Skipping any run records its revision; skipping an upgrade leaves `DownloadPolicy.mode` null (derived). Walking
  past the mode step commits the preselected (derived) mode, as the social step does. Sources is still never
  replayed for revision 8.
- **Device revision:** new device-local `DeviceSetupStorage` (Android SharedPreferences, iOS NSUserDefaults,
  desktop `DesktopStorage`). Its own store because the gate reads it before anything starts and loading the
  download store starts the engine. The gate re-reads it in the wizard's `onFinished`.
- Android asks for `POST_NOTIFICATIONS` once, when leaving the download-setup step (the existing request-once path).
- **Settings -> Downloads rebuilt:** Download Mode cards ("Following Playback Mode until you choose one" while
  unanswered), Preferences (resolution, file size + GB/hour, fallback, pick rule, HDR), On this device (mobile data
  on phones; downloads at once 1-4 and the folder off iOS), Advanced (addon filter, unchanged). **Preset editor
  retired** (the repository's preset API stays for migration). Settings search indexes the new rows. All labels live
  once in `DownloadModeUi.kt`.
- Renders (desktop harnesses): `setup-wizard-render/` gains the download steps at three desktop sizes, a phone pass
  (full x3 modes, upgrade, device at 360 and 420) and the download storyboard frames; `downloads-screen-render/`
  gains `settings-*` at four widths. Read; one defect fixed (the empty-addons line rendered near-black on black -
  older code, newly in view). Known: Automatic's four controls scroll inside the panel on a 360x780 phone, as
  Playback setup already does. The storyboard PNGs show only the title frame - a harness limit (a single render at a
  virtual time does not advance the `delay` loop), the same for the existing playback storyboards; the frame data is
  pure-tested.
- **Deliberately not done:** the separate "Set up this device" notification step - the request rides on the
  download-setup step instead; ROADMAP §D wording ("Automatic never asks") still to be updated at the release gate.

Verification: pure **918/918** (setup group 72 -> 87); Android host **2,507/2,507** (results deleted,
`--rerun-tasks`) + `:androidApp:compileFullDebugKotlin`.

iOS build (dispatched) **passed** on stage 8, run `36174107743`.

**Stage 9 - What's New (`3889e237e`; desktop `5fc9479dc` + actual/release step/test).**
- **One changelog for both repos:** `composeApp/src/commonMain/composeResources/files/changelog.json`. Releases by
  family and `RELEASE_SERIAL`; entries feature/improvement/fix tagged android/ios/desktop; `debug` lines per debug
  build. **Deviation from plan 4.10, implementation only:** it ships as a Compose resource parsed at runtime
  (`ChangelogCatalog`), not a Gradle-generated Kotlin catalog - equally offline, shared by cherry-pick, and no
  generator to port into desktop's divergent `build.gradle.kts`.
- **Seeded:** mobile **127 / `0.4.13-z1`** - 127 is the *unreleased* serial (the last stable is `0.5.0-beta+126`),
  so it carries the Phase 8 notes that were hand-written in `CurrentReleaseNotes` (moved verbatim) plus draft Phase 9
  entries; desktop **132 / `0.1.23-alpha-z7`** (desktop is on 131) with the desktop subset. Both dated
  `unreleased`. **The copy is a draft for the maintainer.** Entries that claim physical behaviour (Android
  notification, offline) must match the QA results before release. Version strings for 127/132 are placeholders the
  release sets. No history before these (older releases still come from the releases feed in Settings).
- **Selection** (`WhatsNewSelection.kt`, import-free, pure-suite tested): fresh install (no ack, no old key) shows
  nothing and acks; upgrade from the old `last_seen_version` shows only the current release (nothing if the old key
  already names it); otherwise every missed release of the family merged by category, newest first, with version
  tags when more than one release is merged; debug builds add unseen debug lines ("THIS DEBUG BUILD"). Device-local
  ack `(serial, debugBuild)` in new keys; Continue acknowledges; a downgrade never lowers it.
- **Identity per platform** (`WhatsNewStorage.releaseIdentity`): mobile = `RELEASE_SERIAL` / `VERSION_NAME` /
  `DEBUG_BUILD` when `isDebugBuild`; **desktop** = `DESKTOP_VERSION_NAME` (debug number from its fourth component)
  and desktop's own serial - the desktop fix. ⚠ iOS debug lines depend on `Platform.isDebugBinary`; if the debug IPA
  is a release binary they simply don't show.
- Post-update screen = missed notes only; **Settings -> What's new** = this release + shipped history + older feed
  releases not in the changelog.
- **Release guard:** `scripts/check-changelog.py --family --serial check|notes`, wired into `android-release.yml`
  and desktop's `desktop-release.yml` (no notes for the serial fails; curated notes lead the body under "What's
  new"). `ChangelogFileTest` (mobile host) runs the same guard on every push; desktop's test checks shape and
  identity only (desktop's current serial predates the changelog). `AGENTS.md` updated.
- Retired: `CurrentReleaseNotes`, `shouldShowWhatsNew` (+ its test).

Verification: pure **931/931** (+13); Android host **2,519/2,519** (results deleted, `--rerun-tasks`) +
`:androidApp:compileFullDebugKotlin`.

**Published (2026-09-25):** mobile **debug 52** ([`debug-v0.4.13-z1.52`](https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.4.13-z1.52),
run `36182730459`, IPA + APK - the IPA build is the iOS compile check for stage 9) and desktop **debug 64**
(`debug-v0.1.23-alpha-z6.64`, run `36182733969`). Both carry stages 6-9.

### Physical `.52` findings (Android, 2026-09-25) - diagnosed from ADB, fixed, debug 53 / desktop 65

Lanterns S1, Assisted, 6 episodes over StremThru -> TorBox (`sourceOrigin: null`: the resolver mints
the TorBox link *inside* our GET, then 302s to `store-0xx.wnam.tb-cdn.io`).

**Root cause of the eps 3/4/6 "Starting" -> "Retrying shortly" loop: a dead pooled HTTP/2 connection.**
From ~23:35 every request in the app hit the 60 s watchdog with no response headers (`bytes=0`, no
`transfer_open`), retries included, for 20 minutes. Evidence: `curl` on the *same phone and cellular
network* fetched all six links in 1.6-3.8 s at the same time; a PC OkHttp 4.12 repro showed the
StremThru hop is h2 (one shared connection for every episode) and the CDN hop HTTP/1.1; and after
`am force-stop`, Retry opened eps 3 and 4 in ~2 s. OkHttp never learns about a dead connection from a
*cancelled* call (our watchdog cancels), and there was no `pingInterval`. Not explained: ep 4's very
first attempt (23:31:55) also hung while ep 5 at 23:32:55 went through - slow first TorBox link
generation or the same fault; the new `http_*` diagnostics will say next time.
- Ep 3's first failure was a genuine mid-body stall; attempts 2-5 were unanswered requests, after which
  the restart-from-zero rule **discarded its 2.47 GB partial**. Eps 4/6 failed with "stopped part-way
  through" though they never received a byte.
- FIFO held: every slot went to the lowest-ranked eligible item. Ep 5 starting while ep 4 was in a 2 s
  backoff is the planner's intended work-conserving behaviour (backoff items are skipped); cost: that
  2 s became ~3 min. Left as is.
- No lifecycle involvement (`foreground=true hosting=true` throughout, no process death, no host
  loss); no sign of the `.49` screen-off/mobile-data problem (no connection/Wi-Fi waits; Ask worked).
- **Pause all** (notification, 23:26:58) paused one item at a time; each pause freed a slot the queue
  refilled - three real requests fired and cancelled (eps 4, 5, 6 `slot` burst).

**Fixes (`87db7ee3e`, `74b205152`; desktop `565e83140`, `4e1bb07ca` + desktop actual):**
- Android: a `ConnectionPool` per transfer attempt, evicted at its end, + h2 pings (15 s). Desktop: an
  `HttpClient` per attempt (`shutdownNow` at the end); its request timeout now reads
  `DownloadsTiming.stallTimeoutMs` so the harness can drive it.
- `DownloadFailureReason.NoResponse` (a stall/timeout before any response): Transient budget, never
  restart-from-zero, message "This source isn't answering". Desktop E2E `requests nobody answers keep
  the partial file and a retry resumes it` (`FaultyMediaServer.Behavior.NeverAnswer`).
- `DownloadDiag` `http_request` (hop, conn new/reused, protocol), `http_response`, `http_failed`.
- `DownloadsRepository.pauseDownloads` pauses a set atomically; `pauseDownload` and Pause all use it.
- **Season/batch progress** (`DownloadAggregateProgress`): the selection is the denominator - unfinished
  episodes (Needs-you included), finished ones from the same run, batch entries still preparing. Bytes
  when every size is known (advertised size until the transfer opens), otherwise episode-weighted;
  indeterminate when nothing is measurable. One model for the season row ("5.2 GB of 12 GB · 43%" /
  "2 of 6 episodes · 38%"), the Android notification ("2 of 6 done · 38%", bar = whole queue) and the
  iOS Live Activity (same queue aggregate; iOS compile is checked only by the debug IPA build).

Verification: Android host downloads package **370/370** (results deleted, `--rerun`) incl. 11 new
aggregate tests; `:androidApp:compileFullDebugKotlin` green; desktop `features.downloads.*` **415/415** (414 on the first
run; the new E2E then asserted exactly one-third of the file on disk, but the drop fault's RST discards
unread bytes - it now asserts recorded bytes == partial file and that the retry resumes from there).

**Assisted discovery UX - DECIDED 2026-09-25, refined 2026-09-26, BUILT (see below).** The maintainer's
refinement supersedes two details recorded here the day before: the "ready" state is **not** a Needs-you card, and
the system notification is sent **only when Nuvio is in the background** (in-app prompt otherwise).

**Published (2026-09-26):** mobile **debug 53** (`debug-v0.4.13-z1.53`, run `36194043123`, APK + IPA - the IPA
build is the iOS compile check for the Live Activity change) and desktop **debug 65** (`debug-v0.1.23-alpha-z6.65`, run
`36195874627`; the first dispatch `36194046412` failed: CI compiles desktop against JDK 17, which has no
`HttpClient.shutdownNow`, now called reflectively - `60a3ea1d3`).

### Phase 9 - `.53` results, long-pause contract, Assisted "choose when ready" (2026-09-26)

**Physical Android `.53` (maintainer):** Lanterns S1 completed; Pause all no longer bursts; Resume works; season
progress and the notification match the screen; the `.52` dead-connection loop did not recur. **Passed.**

**`.53` throughput, episode 1 vs 2 (ADB log `downloads-20260926-013530-18397`, concurrency 2, metered):** both took
the same path (StremThru h2 hop, 302 to a TorBox CDN over HTTP/1.1, **new connections each**), with the same latencies
(302 in ~2.0-2.4 s, 200 at 2.8/3.4 s). First pass until Pause all: E1 **11.0 MB/s** (2.51 GB file), E2 **29.8 MB/s**
(2.20 GB). After Resume - new connections, range 206s from the partials - E1 **21.0**, E2 **21.8 MB/s**; the pair's
combined rate stayed ~41-43 MB/s throughout. E3-E6 ran at 12.6-25.2 MB/s with the same per-pass variance. Same code,
same host path, parity once the connections were re-made: **per-connection (CDN node / TCP share) variance, not
app-side. No scheduler/network change.** No stalls, timeouts or reconnects. The two `SocketException` lines are the
Pause all cancellations. Backing hosts are not logged (no URLs, by design). Added for next time: debug
`transfer_progress` every 15 s per transfer (bytes, total, window KB/s).

**Long-pause contract - verified, one gap fixed (`f623e6796`; desktop `1491a44b3`, E2E `716b9db19`).** Already true:
Resume keeps the partial (reads it from disk), clears the resolve stamp, and every start of a download with an origin
re-mints before the transfer, which then sends `Range` from the partial's length (`If-Range` with the old validator;
`.53` re-mints answered 206 four times out of four). **Gap:** the stall rule's restart-from-zero also fired on
`SourceExpired` - after the re-mint budget, and **at once** for a download with no origin (a 403 is not retryable
there) - deleting the partial to replay the same dead URL. `canRestartFromZero` (pure, tested) now excludes
`SourceExpired` as it already excluded `NoResponse`/`Fatal`: an expired link fails the download with the partial
kept for a later Retry. Desktop E2E: `a long pause whose link expired resumes on a fresh link from the partial file`
(dead link never replayed, fresh link's first range = the paused length, no zero-start) and `an expired link that
cannot be re-minted keeps the partial file` (**fails on the old rule** - mutation-checked). Residual, not changed: if a
fresh link's host answers `If-Range` with a different validator for the same bytes, the server's 200 still restarts
the file - that is the corruption guard, and `.53` gave no sign of it.

**Assisted "choose when ready" (`cecfdce2f` + render fix; desktop cherry-picks + desktop actual/tests):**
- Assisted with **more than one** episode (not Change, not Manual's "pick the rest") saves a batch at once
  (`awaitsQualityChoice`, entries `DISCOVERING`) and `AssistedDiscovery` finds sources outside the flow session. The
  finding sheet says "You can leave this…" with **Continue in background**; closing it never cancels. One film or
  episode keeps the modal sheet (seconds).
- Downloads: **"Lanterns S1 · Finding sources · 7 of 22"** with progress, then **"Ready to choose quality · 22
  episodes"** + **Choose quality** + Remove (confirms, cancels discovery). Tapping a still-finding row opens the
  finding sheet, which moves to the choice by itself.
- New entry state `AWAITING_CHOICE` / phase `READY_TO_CHOOSE` - **not** Needs you (tested: no attention card). Only a
  discovery that found nothing at all converts entries to NO_SOURCES / NOTHING_CACHED Needs-you cards.
- When done (`AssistedChoiceRules.announcement`): sheet still open -> straight to the quality sheet; Nuvio on screen ->
  in-app toast "Lanterns S1 is ready · Choose download quality" with **Choose**; backgrounded -> system notification
  (Android channel "Ready to choose"; iOS local notification), deep link `nuvio://downloads?choose=<batch>` ->
  Downloads + the quality sheet. Never both. Desktop is always "on screen". Choosing clears the notification.
- The choice writes into the same batch (flag cleared, candidates dropped) and queues through the existing free-space
  check. Totals are exact - the sheet only opens once every source is found.
- **Process death:** the batch survives the store load (no longer turned into "Preparation was interrupted");
  candidates were **memory only** (no provider URLs on disk); `DownloadFlowHost` re-runs discovery for such batches
  ("Refreshing sources…") and does not prompt a second time if it already did.
- Keep-alive: Android schedules its download host while discovery runs (`awaitDownloadQueueIdle` waits for it too; the
  summary notification already shows "Finding sources"); iOS takes background time (a few minutes; what is left
  finishes when the app is back). **Neither is physically verified.**
- Tests: `AssistedChoiceTest` (8, pure + deep link) and desktop `AssistedChoiceFlowTest` (8, real controller + store:
  dismiss keeps discovery, in-app vs system, sheet-open straight to choice with real totals, choice into the same batch,
  process-death refresh without a second prompt, choose-while-finding, nothing-found -> Needs you, remove stops it).
  Render review: Downloads screen + finding sheet (background / refreshing) x 4 widths, read; one defect fixed (the
  pill beside the text cut the phone title to "Lantern…").

Verification: pure **932/932**; Android host **2,546/2,546** (results deleted, `--rerun-tasks`) +
`:androidApp:compileFullDebugKotlin`. Desktop: see `NuvioZDesktop/STATUS.md`.

**Published (2026-09-26):** mobile **debug 54** (`debug-v0.4.13-z1.54`, run `36203714804`, APK + IPA - the IPA
build is the iOS compile check for the new notification / background-task code) and desktop **debug 66**
(`debug-v0.1.23-alpha-z6.66`, run `36203717889`, MSI + DMG).

### Phase 9 - `.54` physical results, the iOS profile-loading fix, paused notification, Assisted "Choose now" (2026-09-26)

**Physical `.54` (maintainer):** Android essentially **passed** - Assisted background discovery, the background "ready"
notification (present; DND kept it from interrupting), downloads complete, Pause all / Resume, whole-season and notification
progress, deleting active downloads and discovery batches (no zombie work or notification), Lanterns season complete, a
~1-minute pause resumed fine. Two findings: the Android notification vanished while the queue was paused, and **iOS stuck on
the loading screen after choosing a profile** (new, blocks iOS QA). Desktop `.66`: no result yet.

**iOS profile-loading hang - root cause from the code, fixed (`f2bfbf475`; desktop `19190b5c8`).** No device log was
available on this machine (no libimobiledevice), so this is a code diagnosis, **not yet confirmed on the phone**. On iOS the
gate hosts no `MainAppContent` (`renderMainContent = false`, the native tabs render it) and shows its launch overlay (profile
backdrop + spinner, `AppLaunchOverlay`) until the native main content reports ready. Since Phase 8's iOS bring-up
(`7e293c7de`), main content is deliberately **not mounted while the setup wizard gates the app** - so it can never report
ready, and the overlay sat on top of the wizard forever. Latent until stage 8: revision 10 made the Upgrade run owed by every
existing profile, and the new per-device run is owed by every phone that never answered it - so every existing iPhone hit it.
Android renders main content inline and never shows that overlay. Fix: `appLaunchOverlayVisible` (pure, pure-suite group 3,
3 tests) is false while the wizard gates. Expected on the phone: the wizard's download steps (or the mobile-data question)
appear after choosing a profile, then Home.

**Paused queue keeps its Android notification (`65b94b458`; desktop `832bca85d`).** Paused work is unfinished work in
`DownloadsSummaryPolicy` (`pausedCount`, `isPausedOnly`); when it is all that is left the summary reads **"Downloads paused ·
N remaining · 38%"** with a static bar and **Resume** (every paused item, user or system, device-wide). It posts under its own
id (`0x4e5a47`): the host runs under the summary's id with `JOB_END_NOTIFICATION_POLICY_REMOVE` (WorkManager likewise), and a
paused queue lets the host go idle - under the same id the job's end would remove it the moment it was posted. Exactly one of
the two ids carries the summary. Removed only when nothing is downloading, queued, preparing or paused (failed/Needs-you
alone still removes it, as before). +3 `DownloadsSummaryPolicyTest`. **Not physically verified.**

**Published:** mobile **debug 55** (`debug-v0.4.13-z1.55`, run `36210064323`, APK + IPA) carries the two fixes above - the
IPA build is the iOS compile check. No desktop build for them (desktop renders main content inline; no Android notification).

**Assisted "Choose now" (`ff2ef1715` + `4908e540c`; desktop `b69eaaff7` + `22b201950`).** Waiting for the exact sizes stays the
default. The finding sheet of a background batch now offers **Choose now** under **Continue in background**:
- The familiar resolution sheet at **4K / 1080p / 720p** (the resolutions a preference can name - which exist is unknown yet),
  preferred pre-selected, each row **"~12–25 GB · Estimated"**, plus "Estimated size · Exact size available after source
  discovery"; primary button **Choose**. Estimate (`DownloadSizeLevels.estimateBytes`, pure): the episodes' runtimes (unknown
  ones = the known average) x the size level's GB/hour, from the level below to the level itself. **"Size estimate
  unavailable"** when not one runtime is known or the level is Any - no assumed runtimes, no fake precision. Provisional with
  the size table.
- The choice is stored on the batch (`DownloadBatch.earlyResolutionHeight`, persisted - survives a process death; candidates
  still memory-only) and never asked again. Toast "1080p chosen · downloads start when sources are found"; the Downloads row
  reads **"Finding sources · 7 of 22 · 1080p chosen"**; tapping it opens the finding sheet with that line and **Change
  quality**.
- When discovery ends, each entry is decided **as Automatic would with the chosen resolution as the preference**
  (`automaticEntry` with `preferredResolution` overridden): inside the size rule; missing resolution -> the user's fallback
  (Lower / Higher, or **Ask -> the grouped Use-nearest Needs you card**); real sizes over the rule -> the over-limit decision
  (the estimate was not a promise); nothing cached / no sources -> Needs you. Then the usual free-space check. No "ready"
  prompt; foreground toasts what started, background relies on the summary notification (a system notice only if nothing
  could start). Queued rows carry the real sizes.
- If the estimate sheet is still open when discovery ends, the exact sheet replaces it (like the finding sheet); a choice that
  lands in that instant is applied at once.
- Tests: pure +5 (estimate range, unknown runtimes, no estimate; early heights / preference mapping; range label); desktop
  `AssistedChoiceFlowTest` +8 (real controller + store: estimates and no start, Any -> no estimate, starts without a second
  prompt, row-opened sheet closes at the end, fallback Ask -> `RESOLUTION_MISSING`, fallback Lower -> 1080p, over the rule ->
  `OVER_LIMIT`, survives a process death, estimate sheet -> exact sheet). Renders (desktop flow harness): `finding-chosen`,
  `resolution-estimated`, `resolution-estimate-unavailable` x 4 widths, read; no defects.

Verification: pure **940/940**; Android host **2,557/2,557** (results deleted, `--rerun`) + `:androidApp:compileFullDebugKotlin`;
desktop `desktopTest` **2,723/2,723** (results deleted, `--rerun`, JBR SDK).

**Published (2026-09-26):** mobile **debug 56** (`debug-v0.4.13-z1.56`, run `36212095114`, APK + IPA - the IPA build is the
iOS compile check for Choose now) and desktop **debug 67** (run `36212103659`). Both carry everything above.
**Nothing in this section is physically verified.**

**Owed:** ~~Phase 9 has no rows in `Docs/Z-FEATURES.md` yet~~ - done at closeout (revision 14).

**Next:** physical QA of debug 56 / desktop 67 - **iPhone first**: choosing a profile reaches the wizard's download steps
(or the mobile-data question) and then Home; then the iOS baseline owed since `.54` (Assisted background discovery, ready
notification, Ready to choose quality, locked-screen queue vs `.46`, aggregate Live Activity, long-pause resume, Choose now);
Android: paused queue keeps "Downloads paused · N remaining" with Resume, Choose now (estimates, chosen row, starts without a
second prompt, fallback/over-limit cases); desktop `.67`: fully offline playback, season/autoplay, no network fallback,
background discovery, long-pause resume. Then size-level calibration from the `size_sample` logs (maintainer approval), iOS
experiments 10a/10b only if still wanted, `Docs/Z-FEATURES.md` rows, changelog QA, release gate (12). Cleanup list: the iOS
workflow's path filter misses shared-code-only pushes (keep dispatching by hand).

### Phase 9 - `.56` findings, Choose-now visibility, tabs, desktop destination, iOS experiments 10a/10b (2026-09-26)

**Physical `.56` (maintainer):** iOS profile -> wizard -> Home **passes** (the `.54` hang is fixed). Tapping **Choose now**
works. **Bug:** after Choose now the Downloads screen was empty while the season was being resolved. iOS still starts
~6 downloads at once (the known system-owned behaviour; window 12).

**Choose-now visibility - root cause and fix (`5cdf0bbd9`; desktop `f6b9afc62`).** Not iOS-specific. When discovery
ended, `applyEarlyChoice` "claimed" the batch by clearing `awaitsQualityChoice` and only then decided each entry -
and `automaticEntry` HEAD-checks a direct source's size (through StremThru that mints the TorBox link: seconds each),
one episode after another. For that whole pass the batch was neither an Assisted row (flag cleared) nor preparing
(entries still `AWAITING_CHOICE`) and had no items: the screen, the iOS Live Activity (`firstOrNull { isPreparing }` ->
no payload -> activity ended) and the Android summary all showed nothing, for minutes on a 22-episode season.
- The claim moves the entries to `RESOLVING` in the same write; entries are decided 3 at a time and written as
  decided; a batch removed meanwhile stops and queues nothing.
- `DownloadBatch.showsAsChoiceRow` / `choiceStatus` - one reading for the row and the Live Activity: **"Finding sources ·
  7 of 22 · 1080p chosen"**, then **"Checking sources · 3 of 22 · 1080p chosen"**. The Live Activity now shows
  "Lanterns S1" with that line instead of a bare "Finding sources". The empty state no longer shows under a finding row.
- Process death mid-check: `EarlyChoiceRestart` re-runs discovery and applies the same early choice (was "Preparation
  was interrupted").
- Tests: `AssistedChoiceTest` +4 (including the old claim's no-row state); desktop `AssistedChoiceFlowTest` +2 (size
  check held open: still an Assisted CHECKING row and still preparing; removing it then queues nothing).
- **Not physically verified.** Next iPhone check: Choose now on a season, stay on Downloads - the row never disappears;
  lock the phone during "Checking sources" - the Live Activity shows the same line.

**Mobile Library/Downloads tabs (`b013fd855`).** Two layout causes, no animation: (1) `LibraryScreen` runs an unpadded
`NuvioScreen` and pads its switcher 16dp; `DownloadsScreen` kept the default 16dp screen padding and padded the switcher
**another** 16dp - the chips jumped 16dp sideways on every switch; (2) `LibraryChip` renders the selected label
SemiBold, so selecting changed the chip's width and moved its neighbour. Fixed by dropping the second padding and
having the chip always measure its SemiBold label (drawn invisibly, no semantics). Verified by desktop
`LibraryTabSwitcherRenderHarness` - the **production** Library and Downloads screens at 360/420, chip bounds equal to the
pixel across both tabs; mutation-checked (the old padding fails it with a 32px shift). Header icons tinted like
Library's (`f404a7a37` desktop / mobile `fix(downloads): header icons tinted`). Renders:
`Nuvio Z/render-review/phase-9-tabs-and-desktop/`.

**Desktop: Downloads is its own destination (decided 2026-09-26, supersedes "inside Library").** `downloadsIsOwnDestination
= isDesktop` (`AppScreenTab.kt`): sidebar item restored, `AppScreenTab.Downloads` is a real tab, `coerceAvailableTab` /
`NavigationIntent.fromTab` keep it, and every "open Downloads" (toast, notification, deep link, choose-quality link) goes
through `openDownloads()`. One `DownloadsScreen`, no Library switcher on desktop. Phones unchanged (tested both ways in
`SocialTabAvailabilityTest`).

**Desktop Downloads width.** Cause: the screen's own 880dp cap (`DownloadsContentMaxWidth`) - ~290dp of nothing each side
at 1920 (logical width ~1458dp at UI scale 1.32). Widening the column would bring back rows whose actions sit a screen
from their title, so from 1000dp of content the destination is **two panes** (`DownloadsWideLayout`): Needs you + the
downloads under way (max 860dp) and a 340dp rail with storage, the watched-cleanup suggestion and On this device - the
same sections in the same order, 32dp gutters, the pair centres beyond ~1300dp. Narrow windows and a show's page keep one
column; everything finished -> "Nothing downloading right now" in the main pane. Rendered 960 / 1280 / 1440 / 1920 (+ full
height) by `DownloadsScreenRenderHarness` with a 68dp sidebar.

**iOS transfer experiments (not adopted - awaiting the maintainer's physical comparison).**

| Build | Branch | Transfer model |
| --- | --- | --- |
| **debug 57** `debug-v0.4.13-z1.57` | `claude/phase-9-downloads` | **Baseline** = `.56` exactly (window 12, created and resumed in the foreground). Carries the fixes above + diagnostics. |
| **debug 58** `debug-v0.4.13-z1.58` | `claude/phase-9-ios-exp-10a` | **10a controlled resume**: window's tasks still created in the foreground, at most **2** resumed; the rest held suspended in the session, each finished task (also on a background wake) resumes the next held one in queue order. Held tasks keep their window slot. |
| **debug 59** `debug-v0.4.13-z1.59` | `claude/phase-9-ios-exp-10b` | **10b connection limit**: `.56` window unchanged; `HTTPMaximumConnectionsPerHost = 2` on the background session. |

58 and 59 are each 57 + one change; neither is merged. Diagnostics in all three (`0973dc707`, iOS probe log): `session_config`
(variant, window, the session's per-host limit - 57 logs iOS's default), `concurrency` (held / running / suspended / moving in
the last 5 s; every 15 s while bytes arrive and at each completion), `metrics` gains `hosts` and a 24-bit `hostTag` (never a
host or URL), 12 log files kept. `scripts/ios-transfer-report.py <folder>` prints peak/average concurrent responses from the
system's own metrics (valid while locked), per locked period the transfers started / finished, outcomes, errors, throughput
and distinct final hosts. **Adoption needs the maintainer's physical evidence**; if neither keeps `.57`'s locked progression,
the `.56` model stays for Phase 9 and iOS keeps no "Downloads at once" setting.

**Verification:** Android host **2,562 run, 2,561 pass** (results deleted, `--rerun`) - the one failure is
`WatchedItemsStoreTest.concurrent updates publish coherent item snapshots`, unrelated (watched store) and failing again when run
alone; `:androidApp:compileFullDebugKotlin` passes. Desktop: see `NuvioZDesktop/STATUS.md`. iOS: compiled only by the Debug
release runs below.

**Published:** mobile **debug 57** (`debug-v0.4.13-z1.57`, run `36239064765`; the first dispatch `36238405990` failed the iOS compile - an `@OptIn` displaced by the host-tag helper, fixed in `fix(ios): keep ExperimentalForeignApi opt-in`), **debug 58** = 10a (run `36239750427`), **debug 59** = 10b (run `36239759753`), each APK + IPA. Desktop **debug 68** (run `36238907396`). ⚠ The debug updater offers the newest prerelease (59) to 57/58 - install each IPA by hand and decline the update prompt during the comparison. **Nothing here is physically verified.**

**Next:** the maintainer's physical comparison of 57 / 58 / 59 (procedure in the session handoff and below), then adopt a
winner or keep the baseline; size-level calibration; desktop offline QA if still pending; `Docs/Z-FEATURES.md` rows (owed);
changelog audit; final matrix; release gate.

**iOS comparison procedure (each of 57, 58, 59, same phone, same conditions):** Wi-Fi, battery > 50 %, not charging, Low
Power Mode off. Delete `nuvio_diagnostics` files (Files -> On My iPhone -> Nuvio Z Debug) before each run. Same ~10-episode
season each time (delete it between runs), Automatic or Assisted at the same quality. Start it in the foreground; after ~30 s
count the rows whose bytes are moving; lock the phone and leave it untouched **30-40 min**; unlock, open Downloads, note
completed / failed / still waiting and any Live Activity oddity. Pause one downloading episode > 1 min and resume it (must
continue from its partial). Export the whole `nuvio_diagnostics` folder and run `python scripts/ios-transfer-report.py
<folder>`. In 58, rows beyond the first two read "Starting" while held - expected.

### Phase 9 - physical iOS comparison 57 / 58 / 59: results (2026-09-26)

Logs: `Nuvio Z/ios-download-tests-57-58-59/nuvio_diagnostics {57,58,59}` (one `downloads-*.jsonl` each; the 57 file starts
after the session was created, so it has no `session_config` line, but every `concurrency` line reads `experiment=baseline`).
Same iPhone, Reacher S1 (8 episodes, 720p) in each run; 57 adds a 6-episode season with the pause test. Every task in all
three runs completed at exactly the expected size: no errors, no system cancels, no retries.

**Reading the logs - a report caveat.** `metrics` describes a task's **last transaction only**. When a task was interrupted
and range-resumed (3 transactions, HTTP 206), the report's intervals lose its earlier transfer. That is 58's t4/t5 and
57's paused episode, so 58's report figures (peak 5, avg 2.37, "1 started while locked") are **under-counts**. The
script now flags such tasks.

| | 57 baseline | 58 = 10a (2 runnable) | 59 = 10b (2 per host) |
| --- | --- | --- | --- |
| Peak truly transferring | **6** (foreground and locked) | **>=3 locked, 5 foreground** (6 for a few s) | **4** |
| Average while any active | 4.42 | ~2.8 (corrected) | 2.30 |
| Time at 2 or fewer | 95 s of 514 s | ~170 s of 435 s | 237 s of 301 s |
| Started while locked | 2 (the daemon's own ceiling of 6) | t3 at +2 s, t4/t5 (inferred) | 3 (per-host handoffs) |
| Stalled until unlock | none | none | none |
| Final hosts | 7 over 14 tasks | 3 over 8 | 3 over 8 (6 tasks on one) |

**57 (baseline).** The system runs **6 at once**, a session-wide ceiling: with 4 tasks on host A and 2 on host B, the
7th/8th waited ~1.5 and ~3 min and each started the moment *any* transfer ended, whatever its host. Locked progression is
excellent. **The pause test is a control that matters for 10a:** the episode paused at 16:04:00 after 20 s of running stayed
suspended through a 3.5-min lock *and* through the unlock (inventory `state=1`, bytes unchanged at 200 MB) until the app
resumed it at 16:09:33. It resumed from its partial with a 206.

**58 (10a) - what actually happened.** Tasks 1-2 were resumed, 3-8 created and held (never resumed). Then:
- **16:14:44 the app is backgrounded; 16:14:46 task 3's request starts.** t1/t2 were still running, and **no `release` or
  `resume` was logged**. Every `task.resume()` in the build is followed by a logged `create`/`resume`/`release`. None exists
  for t3 here, for t4/t5, or for t6-t8 later. **iOS started never-resumed tasks by itself.**
- While locked: t2 ended 16:15:23, t1 16:15:58, with **no wake** (their `complete`/`release` lines are stamped 16:17:03, at
  the unlock, when the queued delegate events arrived). Yet at 16:17:03 t4 already had 1.31 GB and t5 0.84 GB: the system
  replaced each finished transfer with a held one, keeping **~3 running while locked** (the maintainer's "about 3" was
  right). The `release` lines at 16:17:03 "released" t3/t4, which had been transferring for minutes.
- **The foreground burst:** the app became active at 16:17:04.045 and inventory showed t6-t8 `state=1` with 0 bytes. Their
  requests started at 16:17:04.9-05.0, **again with no app `resume()`**. Foreground reconciliation (`requestInventory` ->
  adoption) resumes nothing; 10a's `start()`/`resumeOrHold`/`releaseHeld` never ran for them. The burst is iOS, not our
  reconciliation.
- **`task.state` lies for held tasks:** at 16:17:04 t5 read `state=1` (suspended) with 850 MB received and climbing. 10a's
  bookkeeping (`running=2 heldByLimit=3` while 5 moved) was built on that property.
- Second lock (1 min): t3, t6, t7, t8 = 4 running; three ended, no wake. Third lock: t3 ended 16:21:21, and the wake and
  finish events came in the same second. The whole season was done in 7.2 min.

**So the reading "10a proved held work advances from background callbacks" does not hold.** 10a's release path never
executed while locked in this run. The progress while locked was iOS starting tasks that 10a thought were held.

**When iOS wakes a locked app (all three builds, 16 completions while locked):** exactly three wakes, each **in the same
second the session's last task ended** (57 15:45:33, 58 16:21:21, 59 16:30:04). The 13 other completions while locked woke
nothing. 57's third lock is the decisive case: the four running tasks ended 16:06:19-16:06:36 with the paused one still
**suspended** in the session, and there was **no wake for 3 minutes, until the user unlocked**. A suspended task keeps the
session "unfinished", so the app is never woken.

**Answers to the 10a questions.**
1. Locked concurrency was **~3, not 2** (>=3 proven: the metrics show t1/t2/t3 overlapping 16:14:49-16:15:23, and the byte
   counts show t3/t4/t5 overlapping).
2. It exceeded 2 because **iOS resumed never-resumed tasks on its own**. It was not a completion race, double callbacks or
   misclassification. Our accounting was also wrong (it trusted `task.state`), but correct accounting would not have
   stopped it.
3./4. The foreground explosion was **iOS starting the three remaining never-resumed tasks ~1 s after the app became active**.
   No foreground path of ours resumed anything.
5. The adoption code cannot tell "held by 10a" from "user-paused" from "running but reporting suspended". It cannot be
   made to, because the native state property is not truthful for these tasks.
6. **10a cannot be corrected into a locked-safe cap.** Both ways to hold a task fail. A never-resumed task is not a hold,
   because iOS starts it. A task suspended after running *is* honoured (57), but then the app is never woken while it sits
   there, so nothing can release it until the unlock (57, third lock). Even with a wake, a transfer begun from the background
   is discretionary and delayed (`.45`, Apple's "Downloading files in the background"). A "10a-v2" that re-suspends extras in
   the foreground would turn them into the honoured-but-stranded kind, and the queue would stall while locked. **No 10a-v2 is
   built.** It would spend a physical test cycle on a result the logs already predict.

**59 (10b).** `HTTPMaximumConnectionsPerHost = 2` is enforced **exactly, per final (post-redirect) host, locked or not**. The
6 tasks on host `aae81e` ran 2 at a time, and each next request started within **1 ms** of the previous transfer ending
(t7->t8, t8->t4, t3->t6, t4->t5). t1 and t2 ended on two other hosts, so the peak was 2 + 1 + 1 = **4**. Global concurrency
is `2 x (distinct CDN hosts in play)`, and the debrid service decides the host per file (57 saw 7 hosts over 14 files).
**As a global cap or a "Downloads at once" setting, 10b fails.** It did show that the per-host limit is the only limit iOS
demonstrably enforces: zero stalls, handoffs while locked, and no unlock burst (the "ep5 Starting" at unlock was t5 waiting
for host `aae81e`).

**Decision - confirmed by the maintainer 2026-09-26:**
- **10a rejected** (the wake/hold evidence above). **10b rejected**: its limit is per CDN host, not global. Neither is
  merged; branches `claude/phase-9-ios-exp-10a` / `-10b` stay pushed and unmerged as the record.
- **The `.57` system-owned model is the final Phase 9 iOS architecture** (window 12, created and resumed while Nuvio is
  open; iOS decides concurrency, observed ~6 at once). Reliability wins.
- **iOS has no "Downloads at once" setting.** Settings -> Downloads already hid the row on iOS (`if (!isIos)`) and the iOS
  window ignores `maxConcurrent` (`DownloadEngineSplitTest.theIosWindowIgnoresTheDownloadsAtOnceSetting`); **Settings
  search still indexed it on iOS**, pointing at a row that is not there - fixed (`SettingsSearch.kt`, `takeUnless { isIos }`).

**Research behind "is there really no way" (2026-09-26).** Apple's documentation and DTS confirm each mechanism the logs showed:
- The only concurrency control is `httpMaximumConnectionsPerHost`: "per session", per host, HTTP/1.1 only ("HTTP/2 and later
  ... ignore this property"). = 59.
- `suspend()` is not a hold. Quinn (DTS): suspend/resume "is not really designed to implement a user-level 'pause the
  transfer' feature ... a suspended task can still be active on the wire". = 58.
- `application(_:handleEventsForBackgroundURLSession:)` is called "after all background transfers associated with an
  URLSession object are done", or when authentication is required. = our 3 wakes out of 16 locked completions.
- Transfers started while the app is in the background are always discretionary; "the delay increases each time the system
  resumes or relaunches your app" and resets only when the user brings the app to the foreground. = `.45`.
- `earliestBeginDate` only guarantees "not sooner"; it cannot be triggered on demand.
- Rejected tricks: forced auth challenges to get wakes (each wake grows the delay; needs our server in the path), one proxy
  host so the per-host limit becomes global (every video byte through a server we pay for), silent-audio keep-alive (App
  Review), several sessions (limits are per session).
- **The one real route to a cap: iOS 26 `BGContinuedProcessingTask`** (user-initiated, keeps the app running in the
  background, "can also use the network", system Live Activity with Cancel). Not pursued: DTS confirmed a bug where its work
  stops when the device locks/sleeps (FB19916760, Aug 2025; still reported on 26.1 and 26.2 beta, FB21233240); DTS calls the
  system "very aggressive" at expiring these tasks; iOS 26+ only. Post-Phase-9 avenue, worth a small lock-survival probe first.
- Streaming apps (Netflix, Disney+) use `AVAssetDownloadURLSession`, a subclass of the same background session - same rules.
  They get away with it: small HLS files, iOS schedules the segments, and they hand the batch over while the app is open.
- Unlocking the phone without opening Nuvio refreshes nothing: Nuvio stays suspended. Only opening Nuvio resets iOS's delay,
  re-mints links and submits the next window.

**Open, not decided - the window vs a long season.** A 22-episode season submits episodes 1-12; 13-22 are never handed to iOS
while the app is open. When the 12th ends iOS wakes the app once; by then the minted links are usually past the 15-minute
freshness and anything submitted from that wake is discretionary (`.45`), so **13-22 most likely wait until Nuvio is opened**.
Not physically tested (every run had <= 8 episodes). Proposed fix inside the `.57` model: window 12 -> ~30 (Quinn: "tens is
definitely fine"; iOS still runs ~6 at once). Risk: late episodes start on links 30-60 min old; an expired link fails that
episode, retried on the next open - no worse than today. The probe log already records URL age and HTTP status per task.
Awaiting the maintainer.

### Phase 9 - size-level calibration: first pass (2026-09-26)

**Data on this PC:** every `size_sample` line from the iPhone 57/58/59 logs, the desktop debug log of 2026-09-26 and two
Android diagnostics logs from 2026-09-25/26. 40 discoveries and 3,200 source rows, but **only two shows**: Reacher S1
(runtime 49, re-discovered in each iPhone run) and one 6-episode show (runtime 52, on iPhone, desktop and Android). After
removing the files that repeat across runs, 1,021 distinct cached files remain. All are TV episodes. There are no films,
no sitcoms, no animation and nothing older.

**The telemetry was biased - fixed.** Discovery returns candidates in addon order, and addons list their **biggest files
first**. `DownloadSizeTelemetry` kept the first 80 of 100-440 candidates, so it dropped the small end of every list: the
files the Small and Medium levels are about. It now keeps 80 **spread evenly across the whole list**
(`DownloadSizeTelemetry.spread`), and the header says `sample=spread` so new lines can't be mixed with old ones. Tests: +2.

**What the biased sample says about the provisional table** (GB per hour, distinct cached files; the share of candidates
each level admits):

| res | n | p25 | median | p75 | p90 | Small | Medium | Large | Huge |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 720 | 124 | 0.63 | 1.35 | 1.99 | 2.47 | 0.5 -> 16% | 1.0 -> 40% | 2.0 -> 77% | 3.5 -> 93% |
| 1080 | 493 | 1.30 | 2.00 | 3.60 | 4.95 | 1.0 -> 17% | 2.0 -> 50% | 4.0 -> 78% | 8.0 -> 96% |
| 2160 | 392 | 6.34 | 7.47 | 9.81 | 16.76 | 4.0 -> 20% | 8.0 -> 57% | 15 -> 88% | 30 -> 100% |

By release type (medians): 1080 WEB-DL 2.26 (AVC files 3.58, HEVC 1.35), 1080 BluRay encode 1.85, 1080 REMUX 17.4; 2160
WEB-DL 7.25, BluRay encode 9.4, REMUX 18.9; 720 WEB-DL 1.79.

Reading: the ladder is **not obviously wrong** - Small keeps roughly the compact fifth, Medium lands near the typical file
at 1080 and 2160, Large admits ~80%, Huge nearly everything. Three product questions came out of it, **for the maintainer**:
1. **What is Huge?** At 1080 it (8 GB/h) excludes REMUX (~17); at 2160 it (30) includes REMUX (~19). One definition should
   hold at every resolution: either "everything short of a disc copy" (2160 Huge ~16) or "disc copies too" (1080 Huge ~20).
2. **720 Medium (1.0) sits below the typical 720p WEB-DL (1.8)**, so 720 Medium mostly picks small re-encodes. Is that the
   intent of "Medium", or should Medium mean "the ordinary streaming file" (720 ~2.0, 1080 ~2.5)?
3. **480 Small (0.3) admits nothing** here (all 480p files are 0.33-0.48). Minor: 480 is only reached by Best available or
   a fallback.

**No numbers change yet.** Two dramas are not "a sample of titles", and the lower levels can't be judged from a sample
missing its small files. Needed: a spread-sampled pass over a varied title set - films (recent 4K, older, animated, 3 h),
a 22-minute sitcom (Modern Family), an animated series, an anime, an older SD-era show. Then the maintainer reviews the
proposed table.

### Phase 9 - size levels calibrated, renamed and shown with their numbers (2026-09-26)

**Dataset.** The maintainer ran the spread-sampled build (a local run of the desktop branch with
`-Pnuvio.desktop.debugChannel=true`) through a planned title list in Assisted mode, plus extras: **166 discoveries,
3,521 distinct cached files** (3,081 uncached files ignored). That covers 5 films (runtimes 113-181), about 10 shows
(21/22/25/35/41/48/49/53/58/65-minute episodes), sitcoms, animation, anime, older shows and 4K documentaries. Log:
`%APPDATA%\Nuvio Z Debug\logs\nuvio-debug-20260926-174457-p9492-cf44.log`.

**Distributions** (GB/h, cached, outliers above 60 excluded): 720p median 0.93 (WEB-DL 1.46); 1080p median 2.32
(WEB-DL 2.49, BluRay encode 2.62, REMUX 16.3, REMUX p25 12.2); 4K median 7.5 (WEB-DL 6.56, BluRay encode 7.42, REMUX
21.0, REMUX p25 19.2); 480p median 0.64.

**Maintainer decisions:**
- **Names:** Small / **Standard** / Large / Huge / Any. Standard is the recommended default, "about what Netflix
  serves, if not a bit more". Only the label changed: the stored and synced value stays `MEDIUM`, so no preference
  resets.
- **Calibrate by meaning:** Small = the compressed end; Standard = an ordinary streaming file; Large = a high-quality
  encode; Huge = the top of normal encodes, **stopping below REMUX at every resolution**; Any = no limit. 480p Small
  must admit something.
- **Presentation: per hour, quoted at both 1080p and 4K** on every level (episodes vary too much for "per episode").

**The table (`fc270bbd1`), old -> new, GB/h:**

| res | Small | Standard | Large | Huge |
| --- | --- | --- | --- | --- |
| 480 | 0.3 -> 0.4 | 0.6 -> 1.0 | 1.0 -> 1.5 | 2.0 -> 2.5 |
| 720 | 0.5 -> 0.6 | 1.0 -> 2.0 | 2.0 -> 3.0 | 3.5 -> 4.0 |
| 1080 | 1.0 -> 1.2 | 2.0 -> 3.0 | 4.0 -> 6.0 | 8.0 -> 10 |
| 1440 | 2.0 -> 2.5 | 4.0 -> 5.0 | 8.0 -> 9.0 | 14 (interpolated; 7 files) |
| 2160 | 4 | 8 | 15 -> 14 | 30 -> 18 |

Share admitted at 1080p: 25 / 61 / 83 / 93%. At 4K, Huge now admits 11 of 89 REMUX files instead of 66. 4320p is
unchanged and has no data.

**Preset migration changed with it.** The rule's stated intent is "nobody's downloads get worse on upgrade", but it
picked the *nearest* level, and with the new numbers that would have sent Balanced (1.5 at 1080p) - and every user
with no preset history - to Small. It now picks the smallest level admitting the preset's limit: Saver -> Standard,
Balanced -> Standard, 4K Low -> Standard, 4K High -> **Huge** (15 > Large's 14).

**Presentation (`330f3b464`).** The wizard's size chips carry a second line, "1080p · 3 GB/h / 4K · 8 GB/h" (Any:
"No limit"), so no level has to be tapped to be read. Under them is the chosen level at the resolution chosen (1080p
for Best available and Assisted): "At 1080p: about 1 GB for a 20-minute episode, 3 GB for an hour-long one, 6 GB for
a 2-hour film". Settings -> Downloads uses the same line as the row's description, and its dropdown lists each level
with both figures. Rendered with `SetupWizardRenderHarness` (phone 360/420, desktop 1280/2560/3840) and
`DownloadsScreenRenderHarness`; PNGs read.

Verification: Android host downloads + setup **394/394**; desktop policy/flow/telemetry suites pass. Full suites not
re-run. **Not physically seen yet** - the next debug builds carry it.

### Phase 9 - iOS handover window 30 + notice; debug 60 / desktop 69 (2026-09-26)

- **Window 12 -> 30** (`f46c3058d`; desktop `493f47b07`): `IosBackgroundTransferReconciler.SUBMISSION_WINDOW`, used by
  the iOS downloader (`IOS_SUBMISSION_WINDOW`), still logged by `session_config` / `engine_start`. Safeguards unchanged
  (freshness boundary, queue order, running tasks count against it). Tests +4: a 22-episode season is submitted whole, a
  40-item queue is cut at 30 in order, running tasks count, and a stale link is still a boundary.
- **Notice past 30** (`4450a5350`; desktop `3bd7cd15d`), maintainer request, iOS only, once per app session: when a
  request takes queued + downloading from <= 30 to > 30, a dialog ("Keep Nuvio handy for big queues" - the first 30 keep
  going while locked, the rest start when Nuvio is next opened). Never on app start. Logged `handover_notice`. Tests +2.
  Not rendered.
- Android host downloads **400/400**; desktop reconciler/flow-rules/engine suites pass.
- **Published:** mobile **debug 60** (run `36252233600`, commit `8ae73d336`; 58/59 were the experiment builds) and
  desktop **debug 69** (run `36252557375`, commit `4da3aed56`). Both carry the calibrated size levels; mobile also
  carries window 30 + the notice. **Not physically verified.** The iPhone check: queue a 22-episode season, lock for an
  hour, and count the finished episodes; queue past 30 to see the notice once.

### Phase 9 - Wizard UX Polish Pass + title-level Download at every width (2026-09-27)

Maintainer brief: wizard/setup UX, copy and layout cleanup plus one responsive title-page bug. **Presentation and copy
only** - stored values, sync payloads (`download_policy`, the playback preferences) and engine behaviour are unchanged.
Made on desktop (render harness) and cherry-picked: mobile `988451b6c` (wizard), `fea73e700` (details; mobile's
`MetaDetailsScreen.kt` edited by hand - known divergence), `8bbc817ae` (no-break space). Desktop: see its STATUS.

- **Shared choice controls** (`core/ui/NuvioChoiceControls.kt`, new): radio cards (modes), a radio list with per-row
  figures (size levels) and a measured segmented control (labels wrap between words only, never mid-word). Every wizard
  question is `SetupQuestion` (heading, control, one line saying what the answer does); the old pill/chip groups
  (`SetupChoiceGroup`) are gone, the Look step included.
- **Download preferences:** each level on its own row - Small "Saves storage", Standard **Recommended** "Streaming
  quality", Large "Higher-quality encodes", Huge "Very high quality", Any size "Best file available" / "No limit" - with
  **GB/h at 1080p and 4K** on the right, and "GB/h is the size of one hour of video." The pill grid and the per-episode /
  film caption are gone; Settings -> Downloads' summary is GB/h too ("Streaming quality · 3 GB/h at 1080p"). Contextual
  per-title estimates (Choose now, season rows) are unchanged. Subtitle (Assisted): "The largest file Nuvio may pick. You
  still choose the quality each time."
- **Download Mode:** Recommended moved to **Assisted** (`RecommendedDownloadMode`; only the badge - the preselected mode is
  still derived from Playback Mode). Automatic "Nuvio chooses everything / It only asks when something needs your
  attention."; Assisted "You choose the quality / Nuvio chooses the best matching file."; Manual "You choose the exact
  file / Nothing is selected automatically." ("Downloading never opens the player" removed.)
- **Playback Mode cards:** playback only - the STREAMING/DOWNLOADING sections and every "Downloads use X unless..." line
  removed (the derivation itself is untouched). Classic "Full control / Every source is listed. You pick one.";
  Streamlined "Choose a quality / Nuvio picks the best release at that quality."; Instant "Press play, it plays / Nuvio
  matches quality to your connection." The escape hatch is a footnote. Fits without scrolling at 393x852.
- **Playback setup ("How should Nuvio choose?"):** **Quality limit** = Auto / Data saver / Balanced / High / Very high
  (0 / 10 / 20 / 35 / 60 Mb/s, Mb/s secondary under each; one line under the row says what it admits). 0 is
  **Automatic** (was "No limit"): no cap - in Instant the measured connection decides, in Streamlined every quality stays
  on offer, and the sentence says which. **Your language** Any / Prefer / Require (Settings: "Any language" / "Prefer my
  language" / "Require my language"; Require is described as demoting, which is what `byLanguage` does). **HDR**
  Automatic / Prefer SDR / Prefer HDR in the row, "Require HDR" / "Require Dolby Vision" as quiet secondary pills
  ("...used only if nothing else works" - they demote, `UNSATISFIED_REQUIREMENT`); Automatic = "Prefers HDR for 4K, no
  preference below that" (the per-resolution default in `PlaybackQualityOptions`). Settings shows the same names
  ("Balanced · up to 20 Mb/s", one-line seam in `PlaybackSettingsPage.playbackQualityCeilingLabel`).
- **Sources:** `setupSourcesStatus` (pure, +6 tests) -> Recommended ("Recommended setup is already active", no "use
  recommended instead", secondary "Add a source manually"), Custom ("Your sources are already configured / Using X...",
  outlined "Use recommended setup" + "Your current addons stay installed."), NeedsAttention (warning banner, addons failed
  to load or turned off), Checking (still loading - no verdict), None ("Set up sources", Use recommended / Set up
  manually). **Going on is always the footer:** Next for working sources, a quiet **"Skip for now"** otherwise (the old
  in-body "Keep current sources" / "Do it later" are gone). The manual path hides "Use recommended setup instead" when it
  is already active. Judgment: "Add a source manually" rather than "Manage sources" - the wizard can add, not remove.
- **Assisted discovery sheet:** "Choose now" -> **"Choose now with size estimates"** (copy only).
- **Title-level Download at every width** (`TitleDownloadAction.kt`): cause - on desktop >= 1000 dp the details screen
  draws `DesktopDetailHero`, which owns the ACTIONS section (where the stacked layout's Download lives) and built its own
  list without it. Both layouts now take one `titleDownloadSecondaryAction` (show: whole-show flow + season chooser;
  film: start, or manage an existing download), first in the row. The season row's download is unchanged. The film's
  label is "Download" (was the retired "Download with preset"). Mobile never draws the wide hero, so phones and tablets
  already had it; the shared file is updated anyway.

**Renders** (desktop, `composeApp/build/`; read): `setup-wizard-render/phone-step-*`, `phone-sources-*`,
`phone-step-playbacksetup-instant-*` at 360x780 / 393x852 / 412x915 in the production stacked frame (40/24 dp insets),
`desktop-*` at three window sizes; `title-download-render/{series,movie}-{400x860,820x900,1280x820}.png`;
`downloads-screen-render/settings-*`. Fixed from the review: a double-measure crash in the segmented control (caught by
the harness), the Recommended badge truncating, "Automat/ic" mid-word breaks, Playback Mode / setup overflowing by a line,
an off-theme tonal button, "3 / GB/h". **Known:** at 360x780 with insets, Download preferences (Assisted: the last row)
and Playback setup (the strict pills) still scroll inside the panel - the 150 dp band plus five 56 dp level rows do not
fit; 393x852 and up fit. Shrinking the band per step was left alone.

**Verification:** Android host **2,577/2,577** (results deleted, `--rerun`) + `:androidApp:compileFullDebugKotlin`.
Pure suites: groups 1 and 3-8 **691/691** (setup group 109, +6). ⚠ **Group 2 does not compile at `1c3821f24` either**
(`DownloadFlowRules.kt` references `DownloadItem`, `DownloadPolicyTest` uses `downloadSizeFigure` from a Compose file) -
pre-existing, it stops the script before group 3; not fixed here. Desktop `desktopTest` **2,753 run, 2,751 pass, 1
skipped**; the one failure was `AssistedChoiceFlowTest.chooseNowShowsEstimates...` asserting the provisional 1-2 GB/h band
since calibration - fixed to read the table (desktop `1ae657e9a`), 19/19. New `TitleDownloadActionBreakpointTest` fails at
1280 only without the hero fix (mutation-checked). iOS build (dispatched, build-only) **passed** on `05db2bd7c`, run
`36327862396`. **No debug build cut** (per brief). Renders for review: `Nuvio Z/render-review/phase-9-wizard-polish/`.

### Phase 9 - responsive wizard band; debug 61 / desktop 70 for physical QA (2026-09-27)

Maintainer decision on the polish pass's open question: on a phone the priority is **controls > the pinned footer >
the illustration**, so the band gives way when the panel would scroll - adaptively, not a one-off for 360x780.

- **How** (desktop `f59ef67d7`, mobile `c15249216`, byte-identical): `SetupPanel` measures what it needs
  (`SetupPanelFit`: panel chrome + the body's natural height inside the scroll). The stacked band's target is
  `setupStackedBandHeightDp` (pure, `SetupWizardSteps.kt`): the specimen's preferred height capped at half the window as
  before, shrinking toward `SetupSpecimen.minimumHeight` only by the panel's overflow. Neither input moves with the band,
  so it settles in one step (no oscillation). Only **Diagram** gives way (150 -> min **80 dp**); its drawing is scaled as a
  whole through the existing density override (`setupDiagramScale`, floor 0.6) rather than clipped. Cards / Theme /
  Home / Details keep minimum = preferred. The desktop two-pane layout is untouched. Pure tests +6.
- **The harness now uses the production rule** (desktop `818c967b2`): `renderPhoneFrame` measures with `SetupPanelFit`,
  renders two frames, prints `band Xdp, panel overflow Ydp` per frame and fails a frame that scrolls while the band is
  above its minimum.
- **Measured result (harness insets: 40 dp status bar, 24 dp gesture bar):**

  | step | 360x780 | 393x852 | 412x915 |
  | --- | --- | --- | --- |
  | Download preferences (phone: + Mobile data + notification note) | band 80, **still scrolls 68 dp** (was 138) | band **84, fits** (was 66 dp over, cut mid Mobile-data control) | 150, fits (unchanged) |
  | Playback setup (Streamlined) | band 80, **still scrolls 60 dp** (was 130) | 150, fits (unchanged) | 150, fits |
  | Playback setup (Instant, Require HDR) | band 80, still scrolls 78 dp | 150, fits | 150, fits |
  | Playback Mode | band **103, fits** (used to scroll) | 150 | 150 |
  | Language | band 146, fits | 150 | 150 |

  ⚠ **Two corrections to the polish pass's note.** (1) 360x780 was not "about one row" over: Download preferences was
  ~138 dp over and Playback setup ~130 dp, so no sensible band size makes them fit - reaching zero would mean removing
  the illustration, which the brief ruled out. They now scroll by 60-70 dp with the band at its 80 dp minimum. (2) "393x852 fits" was
  wrong for the **phone** Download preferences step (the Mobile-data question sat under the fold,
  `render-review/phase-9-wizard-polish/wizard-phone/phone-step-downloadsetup-393x852.png`); it now fits. Real iPhones
  have larger insets (59/34 pt) than the harness, so on an iPhone 15/16 that step likely still scrolls ~25 dp (band at its minimum).
  Automatic-mode Download preferences scrolls at every phone size (247 dp at 360) - it asks more; unchanged in kind.
- Renders (read): `Nuvio Z/render-review/phase-9-wizard-responsive-band/` (after) and `.../before/` (the polish pass).

**Verification:** pure setup group **115/115** (+6); Android host setup + gate + changelog **112/112** (results deleted,
`--rerun`) + `:androidApp:compileFullDebugKotlin` pass; desktop `features.setup.*` + `AppGate*` **153/153** (JBR SDK,
`--rerun`) including the harness. Full suites not re-run (setup-only change; the polish pass's full runs stand).

**Published for physical QA** (debug only - no stable, no TestFlight):
- mobile **debug 61** `debug-v0.4.13-z1.61` - Debug release run ``36330862477``, commit `5b252a474`: published - `androidApp-full-debug.apk`, `Nuvio-Z-iOS-0.4.13-z1-61-debug-unsigned.ipa`, `SHA256SUMS-Debug.txt`, prerelease; SideStore feed `source-debug.json` on `main` updated (`a2998577f`, version 0.4.13-z1.61 / build 61).
- desktop **debug 70** `debug-v0.1.23-alpha-z6.70` - Desktop debug release run ``36330864845``, commit `fb5d1c7e9`:
  published - `Nuvio-Z-Debug-Windows-x64-0.1.23-alpha-z6.70.msi` and `Nuvio-Z-Debug-macOS-arm64-0.1.23-alpha-z6.70.dmg`, prerelease.

Both carry everything on `claude/phase-9-downloads`: the wizard polish, the responsive band, title-level Download,
the calibrated size table, the Downloads UI/navigation, and on iOS the final `.57` transfer model with window 30 + notice.
Changelog debug lines 61 / 70 added (the mobile file also gained desktop 68's line, so the two files are identical again).
**None of this is physically verified.**

### Phase 9 - final library polish + the desktop 60-second retry, diagnosed live (2026-09-27)

The last pass before closeout, on the maintainer's review of debug 62 / desktop 71.

**1. Desktop "Retrying shortly" at ~60 % - an app-side (runtime) defect, fixed.** Diagnosed from the live
desktop debug log (`nuvio-debug-20260927-223322-p51872-1fb8.log`, Modern Family S1, 158 MB episodes, 2 at once,
`net=WIFI metered=false` throughout) before any change:
- **Every attempt longer than 60 s failed at 60.0 s (+-0.05) after its slot**, while `transfer_progress` showed
  1-2.5 MB/s in the window before; every attempt shorter than 60 s completed. E1/E2 started together and failed
  together; E5/E6 started 3 s apart and failed 3 s apart - a per-request timer, not a shared network event.
  Category `Transient`; the one persisted `errorMessage` was `"closed"`. No `http_failed`, no connection or Wi-Fi
  waits, no stall-watchdog message, one `HttpClient` per attempt (no reused connection).
- **Resume was correct every time:** retry = `206`, `transfer_open resumed=` exactly the bytes at the failure
  (e.g. E1 81,059,840 -> resumed 81,059,840), completion = the advertised total. Partial files kept; nothing from zero.
- **Not the server:** curl on the same live link (one redirect, HTTP/1.1) at 1 MB/s ran 154 s to the full
  158,275,568 bytes with no cut.
- **Cause, reproduced:** on the shipped runtime (Temurin **17.0.20.1**) `HttpRequest.timeout` stays armed for the
  whole body when the request **followed a redirect** - debrid links always do (resolver -> CDN). Local repro, 40 MB
  at 1 MB/s through one 302 with a 5 s timeout: body dies at 5.0 s with `IOException: closed` (cause
  `HttpTimeoutException: request timed out`) on 17; completes on JDK 25; completes on 17 without the redirect. Our
  request timeout was the 60 s stall deadline - hence 60.0 s. The comment in the downloader said the timeout "stops
  short of the body", which is true only without a redirect.
- **Fix (desktop `a30843126`):** no `HttpRequest.timeout`; the header deadline (still `stallTimeoutMs`, still ->
  `NoResponse`) is enforced around `sendAsync(...).get(...)`. Verified on Temurin 17.0.20.1 with the redirect (full
  40 MB). `DesktopDownloadRequestTest` pins "no timeout on the request" (the test JVM is 25, so an E2E cannot see the
  defect); `DesktopDownloadQueueE2ETest` **45/45** incl. the never-answering server. Android (OkHttp) and iOS are not
  affected. Cost before the fix: one reconnect and a "Retrying shortly" per minute of every transfer, the queue
  opening the next episode meanwhile; the progress-based budget meant it never failed outright.

**2. Local identity on a show's page** (shared, `e91793c04` / mobile `77fee8199`): a **Downloaded** badge over the
logo, and **On this device / 3 seasons · 58 episodes · 99.3 GB** (+ "2 more on the way") as its own block with an icon
chip, replacing the muted line. Same page, playback, offline behaviour and season management.

**3. Desktop Downloads composition** (same commit): nothing under way (no queue, Needs you or preparing batch) ->
**no split**: one column up to 1400 dp, storage and the cleanup suggestion side by side, the library as a grid
(`downloadsLibraryColumns`, cards >= 360 dp: 3 at 1280 / 1440 / 1920). Something under way -> two panes, the library
pane **38 % of the width (360-520 dp)** instead of a fixed 340 dp rail, with **2.1:1 banner** cards. Mobile unchanged.
Renders: `Nuvio Z/render-review/phase-9-downloaded-library/final-pass/` (`library-*` idle, `screen-desktop*` active,
`show-*`), read at 1280 / 1440 / 1920 and phone.

Verification: desktop `DownloadsScreenRenderHarness` pass; `DesktopDownloadRequestTest` 2/2; download E2E 45/45;
mobile `DownloadLibraryTest` 9/9 + `:androidApp:compileFullDebugKotlin`. Full suites not re-run.
Published for the maintainer: mobile **debug 63** (`debug-v0.4.13-z1.63`, run `36348950109`, APK + IPA - the iOS compile check for the shared change) and desktop **debug 72** (`debug-v0.1.23-alpha-z6.72`, run `36348951840`, MSI + DMG). **Not physically verified** - the 60-second fix wants the same Modern Family queue on desktop 72: no `failure` lines at ~60 s in the debug log.

### Phase 9 - downloaded library redesign (2026-09-27)

The maintainer asked for the last pre-Phase-9 surface: "On this device" (a poster + a byte count per title) and a
show's page (every episode of every season as its own card - a Modern Family season is 24). Priorities given: clean,
practical for many episodes, and **use the title's metadata**, not just its poster. All platforms (shared commonMain).

- **Library cards** (`DownloadsLibraryUi.kt`): the backdrop with the title's logo (name if none), "3 seasons · 58
  episodes · 99.3 GB" (films: year · runtime · size), "Resume S3 E7" with the resume bar on the card's edge, a round
  play button that plays what is next, delete in an overflow. Two to a row once the single column fits two (>= 600 dp);
  the desktop rail stays one. Most recently finished title first.
- **A show's page** (`DownloadedShowPage`): hero (backdrop, logo, year / age rating / IMDb / genres, "on this device"
  line with what is still coming, 3-line synopsis, **Resume S3 E7** / Play + minutes left, delete all), seasons as
  **tabs, one season at a time**, compact episode rows (still with watched tick or resume bar, "7. Phil on Wire",
  runtime or "12 min left", size, overview; unfinished episodes show their presenter line and open the detail sheet).
  Season menu: **Delete watched episodes (N)** (confirms) / Delete this season. "Continue to Season 4" at the end of a
  season. Two episode rows across from 1000 dp; content capped at 1180 dp. Floating back button that becomes a solid
  bar with the title once the hero scrolls away (not drawn under iOS native navigation). Deleting the whole title from
  its page goes back. Mobile's `DownloadShowRoute` and the offline title fallback both land here.
- **Next up** (`DownloadLibrary.nextUp`, tested): the most recent in-progress download (2-95 %), else the first
  unwatched after the furthest watched, else the first unwatched, else S1 E1 again. Watched = a watched mark or effectively
  completed progress, from `WatchProgressRepository` + `WatchedRepository` (the active profile's).
- **Metadata offline** (`DownloadTitleMetadata` / `DownloadTitleMetadataStore`): per title, synopsis, year, genres (3),
  IMDb, age rating, runtime, logo/backdrop, and for each **downloaded season** every episode's still, overview, runtime.
  Its own `DownloadsStorage` key (`downloads_title_metadata`), not the engine payload (rewritten every second while
  bytes arrive). Filled from `MetaDetailsRepository.peek` or one `fetch(cacheResult = false)` per title while
  **Online**, one after another, retried once per session; refreshed after 7 days or when a new season appears; pruned
  when a title has nothing left on the device (any profile). Side benefit: batch downloads never stored an episode
  still (`episodeThumbnail = null` in `queueBatch`), so their rows get one from here.
- Retired: `DownloadTitleRow`, `DownloadRow`, the queue `QueueMenu` it carried, `downloadsShowContent`,
  `DownloadTitleGroup`.
- Patch surface: `DownloadsStorage` gains two members (every actual: Android, iOS, desktop); strings appended as one Z block.

Commits: mobile `4cd57664e` + `cbf992c63` (render fix); desktop `ee74654b8` + `f9a9c5717` (cherry-picks) +
`79511b5d3` (desktop storage actual, harness).

**Verification:** `DownloadLibraryTest` **9/9** (Android host); `:androidApp:compileFullDebugKotlin` pass after both commits;
desktop `DownloadsScreenRenderHarness` passes with the new scenes (compiles the desktop actual). **Not run:** the full host
suite, full `desktopTest`, iOS compile (the new iOS actual is two `NSUserDefaults` calls; the next Debug release run is
its compile check). Render review: `Nuvio Z/render-review/phase-9-downloaded-library/` - `library-*` (library alone)
and `show-*` (window, `-full` whole season, `-season1`) at 360 / 420 / 960 / 1280 / 1440 / 1920. Two defects found and
fixed (tabs 10 dp off the content edge on desktop; phone stills starving the overview). **The maintainer has not reviewed
the renders yet; nothing is physically verified** - in particular that real logos (varied aspect ratios) sit well at
38 dp on a card and that the metadata fetch fills in on a real library.

**Published for the maintainer to look at on devices** (asked for instead of reading the renders):
- mobile **debug 62** `debug-v0.4.13-z1.62` - Debug release run `36343623524`, commit `2cf1609bf`: APK + unsigned IPA
  (the IPA build is the iOS compile check for the new `DownloadsStorage` actual - passed), prerelease.
- desktop **debug 71** `debug-v0.1.23-alpha-z6.71` - run `36343625718`, commit `66f7a05b1`: MSI + DMG, prerelease.
Changelog debug lines 62 / 71 added (both `changelog.json` files identical). No feedback yet.

## Phase 8 closeout: DONE WITH DOCUMENTED DEBT (2026-09-24)

> ⛔ **No stable mobile release follows Phase 8, and no TestFlight upload.** This is a maintainer
> decision. The next stable Android/iOS release waits for **Phase 9 — Downloads Redesign** and
> its release gate (`ROADMAP.md`, Phase 9 §L). The `debug-v*` prereleases are QA artifacts only.
> Do not read "Phase 8 closed" as permission to publish mobile stable.

**Roadmap renumbered:** Phase 9 is now **Downloads Redesign**, a full phase (it was queued as a
"Phase 8 follow-up"). TV / Tizen / webOS moves to **Phase 10** with its scope unchanged. The
per-item evidence and debt tables are in `ROADMAP.md`, Phase 8. This section records the closeout
mechanics.

**Branches and merges:**
- Mobile: `claude/phase-8-ios-queue-ownership` (last code commit `223443bf1`) merged to `main` as
  `fcffb844f` (feed conflict resolved to `main`'s canonical `source-debug.json`), then the
  closeout fix `4b172884c` on `main`; the branch was fast-forwarded to it.
- Desktop: the Phase 8 shared Kotlin is on `NuvioZDesktop` branch
  `claude/phase-8-shared-convergence` (`04538a637`), **not merged to `Dev`**. It carries:
  - the `commonMain`/`commonTest` diff `cd08ca322..223443bf1` and the unbuilt
    `androidMain`/`iosMain` copies, 3-way applied;
  - desktop's own `strings.xml` plus Phase 8's new Z block;
  - `MetaDetailsScreen.kt` (never copied), with the whole-title season scope ported by hand to
    both of desktop's call sites;
  - six new `DownloadsPlatformDownloader.desktop.kt` actuals: `maxConcurrentTransfers = 2`,
    `ownsTransferLiveness = false`, and no-op `schedulingDeferredToPlatform`,
    `requestTransferInventory` (answers `null`), `suspendTransfer` and `cancelTransfer`.

  **Why not `Dev`:** the shared `.43` navigation change moves Downloads under Library, and that
  also takes Downloads out of the **desktop sidebar**, which was never reviewed for desktop.
  Desktop is live, so this waits for Phase 9 §J. The branch stays mergeable, and the ledger (D6)
  says so. `iosApp/` in the desktop repo was already a stale, unbuilt copy before Phase 8 and was
  not touched.
- Desktop pre-existing: `codex/phase-7-release-engineering` (48 commits: the Phase 7 desktop
  release hardening) is **still not on `Dev`**. The convergence branch is cut from it. The next
  desktop release from `Dev` would not carry the Phase 7 guards until that merge happens. This is a
  maintainer call and is recorded here rather than made silently.

**One must-fix found at closeout, fixed (`4b172884c`).** `prepareUpcomingTransfers` (from `.44`)
resolves the next queued sources ahead of their slots so the iOS background session can chain past
the submitted window. It ran on **every** platform. On Android and desktop it contacted providers
while offline and resolved episodes ahead of their turn, breaking the Phase 3 queue contract.
`NuvioZDesktop`'s `DesktopDownloadQueueE2ETest` ("unresolved sources wait for slots and never
resolve while offline") failed deterministically on the convergence branch. It now returns
unless `ownsTransferLiveness` is set, so iOS is byte-for-byte unchanged and Android/desktop are back
to pre-`.44` behaviour. This is not in the `.48` build. The next Android debug build carries it,
and no new build was cut for it.

**`.48`:** published. [`debug-v0.4.13-z1.48`](https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.4.13-z1.48)
is a prerelease targeting `223443bf1` (Debug release run `36014554236`, 2026-09-24 14:59 UTC). It
contains the unsigned IPA `Nuvio-Z-iOS-0.4.13-z1-48-debug-unsigned.ipa` (sha256 `fab650c1…a76c5a74`), the
APK `androidApp-full-debug.apk` (sha256 `d34ad0a1…0e93a00f`), `SHA256SUMS-Debug.txt` and
`source-debug.json`. The canonical SideStore debug feed on `main` lists `com.nuvio.app.z.debug`
`0.4.13-z1.48` (48) first, with a matching sha (`f2e4369ff`, feed file only). `.48` is the final
Phase 8 debug build. It does **not** contain `4b172884c`.

**Verification at closeout:**
- Mobile, local, on `223443bf1` and again on `4b172884c` (results dir deleted, `--rerun-tasks`):
  pure suites **859 / 859** (8 groups); Android host suite **2,371 / 2,371**; `compileCommonMainKotlinMetadata` and
  `:androidApp:compileFullDebugKotlin` pass.
- Release guards: `scripts/test-store-source.py` passes (feed isolation, cross-talk, stale-build
  race, workflow static checks). `release-metadata.sh` resolves stable `0.4.13-z1+127`, and nothing
  was tagged or published.
- CI: `ci.yml` passed on `223443bf1` (`36014183651`), `ecfd5fd48`, `fcffb844f` (`36017025481`) and
  `4b172884c` (`36021522325`). The push quick iOS check passed on `223443bf1` (`36014182993`).
- **Full iOS checkpoint** (`ios-build.yml` by `workflow_dispatch`: the device framework link,
  the simulator framework link, and the unsigned Xcode app): **passed** on the merge `fcffb844f` (run `36017039908`): device
  link, simulator link and unsigned Xcode build all succeeded. It was re-dispatched on the final `main` `4b172884c`
  (run `36022650848`, iOS no-op change). Its result was pending when this was written; check the run.
- Desktop, on the convergence branch: JBR SDK, results dir deleted, `--rerun-tasks`: pure **780 / 780**;
  `compileKotlinDesktop` passes; `desktopTest` **2,512 / 2,512** after the fix (the first run was 2,511 / 2,512,
  with the E2E regression above). No MSI was built and nothing was published.

**Physically validated on iPhone during Phase 8** (SideStore Debug builds):
- foreground episode download and offline playback (`.42`);
- byte delivery under lock (`.43`);
- queue order, and the Delete freeze gone (`.45`);
- **downloads continuing while locked** (`.46`, and the `.47` log with six episodes completing
  in locked wakes);
- diagnostics in Files (`.47`).

**Not physically run:** the `.48` fixes, and most `.43`-`.48` checklist rows. **No UltraReview
was run.** Ultra 2 is still held.

## Phase 8 Batch 7 — `.48` stabilization after physical `.47` (2026-09-24)

`.47` made the diagnostics readable, and the `.46` logs explain Pilot (`Docs/PHASE-8-IOS-BRINGUP-AUDIT.md`,
"Batch 7"). In short:
- iOS resumed Pilot's transfer with range requests, and the last response was a 206;
- `.46` sized the file from that 206's Content-Length, called it an overrun, and deleted it;
- the retry attached to the finished task, which a `===` comparison had left in `tasksById`, and
  "resumed" it. That is a no-op, so the row stayed at 282.9 / 282.9.

`.47` did not cover this path.

Fixes (`DownloadsPlatformDownloader.ios.kt`, `IosBackgroundTransferReconciler.kt`):
- tasks are matched by `taskIdentifier`;
- `dropFinishedTasks()` runs before every inventory and start;
- a 206 is sized from Content-Range (`finishedTransferTotal`, 3 new tests).

Also: the batch's **Choose source manually** opened the player. It now opens the download-intent
source list (`MainAppContent.kt`, 1 call site).

**Scope held by maintainer decision:**
- no source-selection redesign;
- no "nearest acceptable source" automation;
- no review-card redesign.

All of that is queued as the **cross-platform Downloads UX and source-policy pass**, now **Phase 9 — Downloads
Redesign** in `ROADMAP.md` (it was "Phase 8 follow-up" when written). Concurrency stays at the submitted window of 12 (Batch 6 decision).

Debug counter 48. Not published until the maintainer asks.

Verification (local; results dir deleted, `--rerun-tasks`):
- pure suites **859 / 859**;
- Android host suite **2,371 / 2,371**; `compileCommonMainKotlinMetadata` and `:androidApp:compileFullDebugKotlin` pass. The quick iOS build on push is the gate for the iOS Kotlin change.

## Phase 8 Batch 6 — `.47` follow-ups to physical `.46` (2026-09-24)

Physical `.46`: **locked-screen downloading works. Do not regress the submitted window.**

Findings and changes (full analysis: `Docs/PHASE-8-IOS-BRINGUP-AUDIT.md`, "Batch 6"):

1. **The Live Activity went stale while locked, and it named one arbitrary episode.** While the app is
   backgrounded with an active queue, the payload is now a fixed, queue-level "Nuvio Z Downloads /
   Downloading in background", with no title, percentage, bytes or counts. The widget shows only
   that. The rich view returns in the foreground. Files: `DownloadsLiveStatusPlatform.ios.kt`,
   `DownloadsLiveActivityWidget.swift`, and two new Z strings.
2. **Six simultaneous transfers:** no code change. iOS offers no reliable native concurrency cap
   for submitted background tasks; the reasoning is in the audit doc. The window (12) is the only
   honest lever, and it is kept at 12 for locked-screen reliability.
3. **Needs your attention was a dead end.** The review ▶ bulk-approved uncached debrid sources,
   which `DirectDebridResolver` rejects from the addon's `NOT_CACHED` snapshot forever ("Waiting
   for provider 1/5", then failure). Fixes:
   - `DownloadBatchEntry.needsManualSource` / `canBeApproved`;
   - `queueBatch` approves only what an approval can help;
   - the review card sends uncached, skipped and failed entries to **Choose source manually**,
     with a localized summary;
   - a queued known-uncached download fails at once with a clear message;
   - a failed batch download offers **Choose source manually** under its row.

   Scoped to the Z download/batch code. `DirectDebridResolver` is unchanged.
4. **Pilot stuck at 282.9 / 282.9 MB (release blocker).** The cause is unconfirmed, because the `.46`
   logs were unreadable (see 5). Both `.46` holes that can freeze a row at 100% are closed:
   - a Running task holding every byte for 2+ minutes is cancelled and retried (`isStalledAtEnd`,
     checked at each foreground inventory);
   - a held claim already handed to the session, with no task left, is released and requeued
     (`planAdoption.releaseLost`).

   New `finalize`, `inventory_task`, `stalled_at_end` and `repo` log lines will show which case
   Pilot hit.
5. **Diagnostics were never in Files.** Xcode drops `INFOPLIST_KEY_UIFileSharingEnabled` from the
   generated plist. `scripts/build-ios-ipa.sh` now sets it and `LSSupportsOpeningDocumentsInPlace`
   on the **Debug** app only, and fails the build otherwise. The same bundle id keeps the `.46`
   container.

Debug counter 47. Published [`debug-v0.4.13-z1.47`](https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.4.13-z1.47)
from `e15e7843c` (run `36008713787`). The IPA is unsigned, `com.nuvio.app.z.debug` 0.4.13-z1.47 (47), with
`UIFileSharingEnabled` and `LSSupportsOpeningDocumentsInPlace` both true and the widget extension
present. IPA sha256 `a7e31a4c…3b1d1c` and APK `2d097d0b…5138a8` match `SHA256SUMS-Debug.txt`. The
SideStore debug feed on `main` lists `.47` first (`fcb92a008`, feed file only).

Next: the physical `.47` pass (audit doc section 10). Install over `.46` and send every
`downloads-*.jsonl` from `Files > On My iPhone > Nuvio Z Debug > nuvio_diagnostics`, including `.46`'s if
they survived.

Verification (local; results dir deleted, `--rerun-tasks`):
- pure suites **856 / 856**;
- Android host suite **2,368 / 2,368**; `compileCommonMainKotlinMetadata` and `:androidApp:compileFullDebugKotlin` pass. iOS CI and a Debug test IPA are the gate for the iOS Kotlin, Swift and packaging changes.

## Phase 8 Batch 5 — iOS submitted window (`.46`) (2026-09-24)

Branch `claude/phase-8-ios-queue-ownership`, continuing from `.45`. **Not published**: the maintainer
reviews the design before a release. The debug counter is already at 46.

Physical `.45` findings:
- queue order is fixed;
- the Delete freeze is gone;
- while the phone is locked, #3/#4 never start when #1/#2 finish. They show `Starting` on unlock;
- the Live Activity only moves while unlocked.

Cause: `.45` created each next task from a background completion wake. Apple documents that such a
task is discretionary and rate-limited, with a delay that grows per wake and resets only in the
foreground. The quote and the analysis are in `Docs/PHASE-8-IOS-BRINGUP-AUDIT.md`, "Batch 5".

Requirement change from the maintainer: **no concurrency cap on iOS**. A queue built while Nuvio is
open must keep moving after the lock. Order is kept where URLSession allows it.

Code changes:
- **`expect` surface:** new `maxConcurrentTransfers` (iOS 12, Android 2) and `ownsTransferLiveness`
  (iOS true). `DownloadPlatformRequest` gains `queuePosition` and `sourceUrlResolvedAtEpochMs`, both
  defaulted. **NuvioZDesktop needs `maxConcurrentTransfers = 2` and `ownsTransferLiveness = false`
  at the next merge**, on top of the four `.45` actuals already pending.
- **`DownloadsRepository.kt`:**
  - every `MAX_CONCURRENT_TRANSFERS` use now reads the platform value;
  - with `ownsTransferLiveness` set, the silence watchdog and the stall wake are off;
  - resolved starts are parked and released in queue order when `ownsTransferLiveness` is set
    (`releaseInQueueOrder`, pure and tested).
- **`DownloadsPlatformDownloader.ios.kt`:**
  - window constant, with the rationale in its KDoc;
  - task priority is re-ranked by queue position, as a hint only;
  - a system cancellation (a force-quit) is no longer claimed and failed. A live one becomes a
    system pause;
  - `didFinishCollectingMetrics` is logged;
  - the Live Activity is refreshed on background/active transitions.
- **`DownloadsProbeLog.ios.kt` (new):** Debug-only JSONL in `nuvio_diagnostics/downloads-*.jsonl`,
  enabled from `OrientationLockCoordinator.swift` under `#if DEBUG`. No URLs or headers are logged.
- **Live Activity:** the payload and `ContentState` gain an optional `backgroundStatusText` (new Z
  string `downloads_live_in_background`). While it is set, the widget hides the percentage, bytes and
  bar and shows it with the queue summary.

Not changed:
- `SOURCE_URL_FRESHNESS_MS` (15 min). It is the resolver's cache TTL, and the metrics will show real
  link ages;
- best-effort background chaining beyond the window;
- Android behaviour.

Not done:
- resume data from a force-quit cancellation is not used. The restart is from zero, in place.

Verification (local; results dir deleted, `--rerun-tasks`):
- pure suites **850 / 850** (9 new in `IosBackgroundTransferReconcilerTest`);
- Android host suite **2,355 / 2,355**; `compileCommonMainKotlinMetadata` and `:androidApp:compileFullDebugKotlin` pass.

The iOS source set cannot compile on Windows, so iOS CI is the gate. On `bd28fcd8c`, `ci.yml` passed
(run `35990649203`) and `ios-build.yml` passed (run `35990649250`: device and simulator framework
links and the unsigned Xcode build). Nothing here is physical verification.

Published [`debug-v0.4.13-z1.46`](https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.4.13-z1.46)
from `5bfff9597` (Debug release run `35995592422`), a prerelease:
- IPA `Nuvio-Z-iOS-0.4.13-z1-46-debug-unsigned.ipa`, unsigned. Bundle `com.nuvio.app.z.debug`,
  version `0.4.13-z1.46` (build 46), `DownloadsWidgetExtension.appex` at the same version;
- IPA sha256 `d7533e33…87b8261`; APK sha256 `1e5e9945…8f20f834`. Both match `SHA256SUMS-Debug.txt`;
- the canonical `source-debug.json` on `main` lists `.46` first (`1aaaf47da`, feed file only).
  The stable `source.json` is untouched.

Next: the physical `.46` pass (audit doc section 9). Return the `downloads-*.jsonl` files. **No
architecture changes until those metrics are back.**

## Phase 8 Batch 4 — iOS queue ownership (`.45`) (2026-09-23)

Active branch: `claude/phase-8-ios-queue-ownership`, from `gemini/phase-8-ios-background-orchestration`
(`ac84da767`, the `.44` commit). Not merged to `main`; debug prerelease only.

Physical `.44` findings:
- the season stayed at `Queued #1`;
- after reopening, #3 and #4 started first, then fell back to Queued;
- screen-off was unreliable;
- intermittent total input freeze (Delete on a Downloads episode reproduces it).

Root causes and the new ownership model are in `Docs/PHASE-8-IOS-BRINGUP-AUDIT.md`
("Batch 4"). In short:
- `.44` ran a second, native scheduler on a persisted copy of the queue whose `RUNNING` meant "the
  repository has claimed it", not "a task exists".
- Its journal demoted items the repository was resolving.
- Every progress tick did queue sync and Live Activity work.

Code changes:
- **`IosBackgroundTransferReconciler.kt`:** the `.44` prepared-state/journal/codec machinery is
  replaced by two pure policies:
  - `scheduleNextTransfers`: slots are running tasks ∪ repository claims; strict FIFO with a stale
    boundary; suspended tasks are resumed.
  - `planAdoption`: adopt real running tasks in queue order, suspend any beyond capacity, cancel
    ones nobody wants, and re-queue stale `Downloading` in place with no attempt charged.
- **`DownloadsPlatformDownloader.ios.kt`:** all state is confined to the session's serial delegate
  queue. There is no lock, one task per download, and an inventory from `getAllTasks` before any
  task is created.
  - Background slot-fill pulls `DownloadsRepository.nativeSchedulingSnapshot()`.
  - Tasks with no listener are handed to `claimNativeTransfer`.
  - Progress is reported at most once a second.
  - The background-session completion handler is called on main.
  - `recoversSystemPauses` is now `false`: nothing on iOS has resumed a system pause since `.43`.
  - The `.44` NSUserDefaults keys are deleted.
- **`DownloadsRepository.kt`:**
  - Scheduling defers while iOS is backgrounded and is held until the platform inventory arrives
    (3 s fallback). This runs on load, profile change and return to the foreground.
  - Adoption and native claims go through the normal generation-fenced listener.
  - Removed: the `.43`/`.44` direct `reconcileIosBackground*` paths, the per-publish native sync
    and the journal. Every completion now goes through `onTransferCompleted`'s
    implausibly-small check.
- **`expect` surface:** the three `.44` members are replaced by `schedulingDeferredToPlatform`,
  `requestTransferInventory`, `suspendTransfer` and `cancelTransfer`, with no-op Android actuals.
  **`NuvioZDesktop` needs the same four no-op actuals at the next merge** (`requestTransferInventory`
  must call `onResult(null)`).
- **Live Activity:**
  - progress-only payload writes are limited to one a second;
  - the queue summary and "Finding sources" are localized (new Z strings block);
  - `DownloadsLiveActivityManager.swift` applies updates serially, latest wins.
- **Freeze:** not root-caused. The candidates are a main-thread stall (the progress floods above are
  fixed) or a window-level view taking touches (`AppGateComposeView`, Issue 2's sibling). The Debug
  configuration only adds:
  - `FreezeDiagnostics.swift`: a watchdog, a touch hit-test probe, a window/overlay dump on
    background, gate notes and MetricKit hangs;
  - Files-app visibility, so the logs can be retrieved from `Nuvio Z Debug/nuvio_diagnostics`.

Verification: local, after a clean results dir and `--rerun-tasks`:
- pure suites **841 / 841**;
- Android host suite **2,346 / 2,346**;
- `compileCommonMainKotlinMetadata` and `:androidApp:compileFullDebugKotlin` pass.

The new regressions are in `IosBackgroundTransferReconcilerTest`.

CI on the branch:
- `ci.yml` passed: run `35923370814`.
- `ios-build.yml` passed: run `35923371207`, covering the Kotlin framework device and simulator links and the unsigned Xcode build. The first attempt, `35922141103`, failed because `NSURLSessionTaskState` imports as constants in Kotlin/Native; this was fixed in `cb95f4bf2`.

Published [`debug-v0.4.13-z1.45`](https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.4.13-z1.45) from `cb95f4bf2` (run `35926684747`):
- a prerelease with the Android debug APK and the iOS Debug unsigned IPA;
- the SideStore debug feed was updated on `main` by the workflow (`f3fb3e6eb`, feed file only).

Nothing here is physical verification.

Next: physical `.45` pass (checklist in the audit doc, section 8). Send the diagnostics folder if
the freeze recurs.

## Phase 8 Batch 3 — iOS background queue, completion journaling, and stable Live Activity (2026-09-23)

Continuation work is on `gemini/phase-8-ios-background-orchestration`, branched from `gemini/phase-8-ios-downloads-nav-hardening` (`4d338bc09`).
Physical `.43` validation confirmed native `NSURLSessionDownloadTask` maintains byte delivery while the screen is locked,
resolving the raw transport boundary. However, it surfaced three higher-level orchestration boundaries:

1. **Stalled completion bookkeeping**: Downloads finishing while suspended had their files saved to sandbox disk, but
   Kotlin/Compose state did not finalize until app foregrounding because the Kotlin runtime is paused while suspended.
2. **Stalled queue advancement**: Subsequent queued items in a multi-episode batch did not start while locked because
   Kotlin coroutines cannot run in background to resolve debrid download URLs.
3. **Live Activity churn & concurrency collision**: Live Activity flickered, progress ping-ponged between concurrent downloads,
   and ActivityKit rejected rapid recreation loops caused by tying activity lifecycle to individual `downloadId`s.

Code-fixed for `.44`:
- **Durable Completion Journal**: Native delegate synchronously logs atomic events (`COMPLETED`, `FAILED`, `NEEDS_SOURCE_REFRESH`, `PROGRESS`)
  to `NSUserDefaults` (`nuvio.ios_downloads.journal.v1`). `DownloadsRepository.reconcileIosBackgroundJournal()` idempotently reconciles
  and acknowledges events on app resume via pure reconciler `IosBackgroundTransferReconciler.kt`.
- **Ahead-of-Time Source Preparation**: While foregrounded, resolves direct URLs for up to 5 upcoming items in approved batches with
  15-minute debrid TTL, persisting descriptors in `nuvio.ios_downloads.prepared_queue.v1`.
- **Synchronous Native Queue Scheduler**: When a transfer finishes in background, `advanceNativeQueueLocked()` checks active slots
  (concurrency limit: 2) and launches the next fresh prepared transfer immediately before the background completion handler returns.
- **Strict FIFO Queue Ordering at Stale Boundaries**: If the next queued item's prepared link is stale (>15m), the native scheduler halts
  queue advancement at that boundary, records `NeedsSourceRefresh`, and pauses until foreground wake. It preserves episode order without
  corrupting downstream transfers.
- **Stable Live Activity Identity & Sticky Selection**: Migrated to a single persistent session (`sessionKey = "nuvio.downloads.session"`).
  Selection policy prioritizes lowest queue rank and remains sticky to prevent flip-flop. Presentation includes queue summary text
  (e.g., `2 downloading • 3 remaining`). Native layer directly updates the Live Activity payload during background transfers.

Verification:
- Pure test suites: **825 / 825 passing** (+13 new pure tests in `IosBackgroundTransferReconcilerTest` and `DownloadsLiveStatusPolicyTest`).
- Android host suite: **2,324 / 2,324 passing** (+13 new tests).
- Kotlin metadata: `compileCommonMainKotlinMetadata` passes cleanly.
- Debug build counter: bumped to 44 (`DEBUG_BUILD=44`) for `0.4.13-z1.44` prerelease.
- Status: Awaiting physical `.44` device validation.

## Phase 8 Batch 2 — iOS downloads and navigation hardening (2026-09-23)

Continuation work is on `gemini/phase-8-ios-downloads-nav-hardening`; it preserves and completes
the interrupted Gemini patch. The `.42` device pass established the following physical facts:

- individual episode download and offline playback pass;
- screen-off transfer fails (it stops, then foreground recovery shows a synthetic retry);
- six native iPhone tabs produce a `More` destination;
- whole-title context-menu Download does not produce a usable batch;
- Live Activity shows dishonest unknown progress and can remain after completion;
- the season download control is unreadable.

Code-fixed for `.43`, awaiting physical validation: a stable per-bundle background
`URLSessionDownloadTask` session with durable task metadata and relaunch attachment; no
background-triggered repository pause; Library + Downloads as one top-level destination; old
Downloads intent/deep-link/toast migration; whole-title season targeting; honest Live Activity
states and orphan cleanup; semantic season-control colors; and removal of inert iOS navigation
appearance choices. Legacy `.42` `.part` files restart once rather than risk corrupt concatenation.
Android shares the routing, batch, Library and color changes and requires physical spot-checking.
The desktop completed-file report belongs to `NuvioZDesktop` (this repository has no desktop
downloads actual) and remains an explicit desktop retest.

The inherited pure-suite state was **799 / 799** (the previous 790 plus Gemini's 9 reconciler
tests). After completing the reconciler and Live Activity policy matrices it is **812 / 812**.
The Android host suite is **2,311 / 2,311** and common Kotlin metadata compiles.
The dedicated native iOS build succeeded in GitHub Actions run `35810809573` following commit
`64d349231` (declaring the background download manager as a class with a lazy singleton reference to satisfy Kotlin/Native
LLVM lowering). Normal CI passed in run `35810809530`. Debug counter is bumped to 43 for `.43` publication.
None is represented here as physical verification.

## Phase 8 — iOS Device Validation & Bringup Audit (2026-09-22)

**Physical-iPhone QA bringup completed on branch `gemini/phase-8-ios-bringup-audit`.**
All 9 physical-iPhone findings were traced, root-caused, cross-checked against Android, and audited
mobile-wide for bug-class prevalence. 8 issues resolved with targeted fixes; Issue 4 (platform settings
ownership) formally deferred with comprehensive architectural specification and migration blueprint.

- **Issue 1 (Watch Together Join Indicator Obscured)**: Anchored mobile `WatchTogetherDock` to
  `Alignment.TopEnd` with `safeDrawing.only(Top) + 12.dp`, avoiding bottom navigation bar (64–84dp)
  and notification toast conflicts.
- **Issue 2 (Setup Wizard Non-Interactive on iOS)**: Fixed `AppGate` readiness gate race condition
  where fast background home query triggered `onAppReady(true)` and caused SwiftUI
  `AppGateComposeView` to apply `.allowsHitTesting(false)`. Gate now holds readiness and delays
  `onMainContentMountChanged(true)` while `isSetupWizardActive` or `isWhatsNewActive`.
- **Issue 3 (Email Sign-In / Sign-Up Unreliable)**: Fixed anonymous user retention trap in
  `AuthRepository`. Removed `sessionStatus.collect` drop when anonymous ID was present, immediately
  cleared anonymous user ID on successful auth, and synchronously updated `_state.value = Authenticated`.
- **Issue 4 (Platform Settings Ownership)**: DEFERRED. Documented architectural analysis of cross-device
  settings collisions. Recommended Hybrid A + C model where global profile preferences remain synced
  via Supabase while platform-specific hardware capabilities and wizard completion revisions reside in
  device-local storage (`nuvio_device_settings`).
- **Issue 5 (Settings Parity & Run Setup Again Missing)**: Added `runSetupAgainRequests` and
  `whatsNewRequests` channels to `AppGateController` and connected iOS `bypassAppGate = true` root
  tabs, enabling on-demand setup wizard and release notes.
- **Issue 6 (Social vs Downloads Navigation Bar Collision)**: Restored `downloads` tab and
  `socialCoordinator` in `ContentView.swift`. Downloads and Social tabs now operate independently
  with dedicated icons, labels, and coordinators.
- **Issue 7 (Downloads Route Mismatch & iOS Storage Parity)**: Repaired `DownloadsDestination`
  in `SettingsDestinations.kt` to route to `DownloadsSettingsScreen` instead of `DownloadsScreen`.
  Confirmed iOS native background download engine (`NSURLSession` + file storage) is operational.
- **Issue 8 (Playback Preferences Dialog Layered Behind Sheet)**: Plumbed `preferencesDialog`
  slot directly into `PlaybackQualitySheet`, rendering preferences inside the sheet's active
  `UIViewController` hierarchy on iOS and within the modal bottom sheet container.
- **Issue 9 (Playback Startup Insets & Dynamic Island Collision)**: Replaced `safeContent` with
  `safeDrawing` in `PlaybackLoadingScreen`, adding explicit `WindowInsets.safeDrawing.only(Top + Start)`
  padding to back button and horizontal/bottom insets to metadata and loading bands.
- **Pure Test Suites**: All 8 pure test suite groups (790 tests total) pass cleanly. Added unit
  regression suites in `BottomNavItemIdentityTest` and `SetupWizardStepsTest`.
- **Audit Documentation**: Canonical audit published in `Docs/PHASE-8-IOS-BRINGUP-AUDIT.md`.
- **Debug Prerelease 0.4.13-z1.42**: Published for physical iPhone QA validation via SideStore Developer Channel.
  - GitHub Actions Run: `35773022968` (all 4 jobs green).
  - Release: [`debug-v0.4.13-z1.42`](https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.4.13-z1.42)
  - iOS IPA: `Nuvio-Z-iOS-0.4.13-z1-42-debug-unsigned.ipa` (73,004,543 bytes, SHA-256 `0983212e7f61f0d3ae3f63d2d226d7dd4e7109f18e027465f2a7613da2b5013e`).
  - Identity: `com.nuvio.app.z.debug`, `Nuvio Z Debug`, unsigned, contains `DownloadsWidgetExtension.appex` (`com.nuvio.app.z.debug.DownloadsWidgetExtension`).
  - Android APK: `androidApp-full-debug.apk` (151,789,765 bytes, SHA-256 `9ef2faf32aaac876b8e9a0a2db82c8e92d86692e214ccd47e42f7b04214c9753`).
  - **Feed Promotion & Workflow Hardening**: Canonical `distribution/sidestore/source-debug.json`
    on `main` promoted to `0.4.13-z1.42` (`cd08ca322`) without rebuilding IPA or merging feature branch.
    Hardened `.github/workflows/debug-release.yml` to clone canonical `main` and push feed updates directly
    to `main` with rebase retry and race condition prevention (`update-store-source.py`). Feed isolation
    and promotion test suite expanded to 10/10 tests.


## Nuvio Z iOS Setup GUI v1 (2026-09-22)

**A portable Compose Desktop setup wizard now replaces the terminal bootstrap as the intended
SideStore onboarding path.** The PowerShell and shell scripts remain in place as advanced fallback
and diagnostic tools. No Nuvio Z IPA, stable release, or release workflow was changed.

- New `iosSetup/` Kotlin/JVM + Compose Desktop module packages a self-contained jpackage app-image
  for Windows and macOS. The acceptance artifacts are portable ZIPs; no MSI/PKG installation is
  required to run the setup utility.
- The explicit 14-step state machine keeps USB detection, iloader installation, SideStore
  appearance, pairing placement, profile trust, Developer Mode, first refresh, source addition and
  Nuvio Z installation as separate gates. A child-process exit is not a state-machine event, so
  closing iloader cannot advance any human-controlled step.
- Stable is the default. The Debug developer channel is available only through Advanced settings
  or `--developer`, and requires a deliberate warning confirmation before selecting
  `source-debug.json` / `com.nuvio.app.z.debug`.
- Progress is stored in per-user app data as `setup-state.json`; it contains only the schema,
  current/completed steps, channel and boolean confirmation/repair/override flags. Credentials,
  Apple Account details, 2FA codes and tokens have no model fields and are not logged.
- Current official SideStore guidance is reflected in separate install, pairing, trust, Developer
  Mode and first-refresh pages. Pairing repair includes Reset Pairing File, Delete Stored Pairing,
  re-trust, Manage Pairing File, Place and the required green success message.
- The source page makes manual URL copy/paste the reliable path and keeps a locally generated ZXing
  QR as optional convenience. A round-trip decode test pins the exact `sidestore://source?url=...`
  payload.
- `.github/workflows/ios-setup-build.yml` builds and uploads
  `Nuvio-Z-iOS-Setup-Windows-x64.zip` and `Nuvio-Z-iOS-Setup-macOS.zip` without attaching either to
  normal Nuvio Z releases.

Local verification: `:iosSetup:test` **11 / 11**, `:iosSetup:createDistributable` successful,
packaged Windows executable launched and remained responsive, and the existing SideStore feed
isolation suite passed all stable/debug cross-talk checks. Physical iPhone flow and macOS runtime
remain acceptance-test work; CI packaging is tracked by the dedicated workflow.

### Acceptance hotfix 1.0.1

The first tester installed iTunes successfully but the Apple Device Support page stayed blocked.
The page had made one exact `Apple Mobile Device Service == Running` probe part of its completion
condition even after the driver/package probe succeeded. Detection now recognizes registry,
installed-package, driver-directory and Apple mobile-service variants; installed Apple device
support completes that page even if the service is stopped or starts only when the phone is
connected. The next page's real USB-device detection remains the authoritative gate, so this does
not let the wizard skip the prerequisite in practice.

Automated operations now draw an in-page indeterminate progress bar and a concrete activity label
for downloading/installing Apple support, downloading/installing iloader, rechecking, and opening
iloader. Buttons remain disabled while the operation is active. `:iosSetup:test` is now **12 / 12**,
including the stopped-service regression. Installer-only `ios-setup-v*` prereleases are explicitly
excluded from `update-store-source.yml`, so publishing the portable GUI cannot mutate either
SideStore feed or be mistaken for a mobile debug release.

### Acceptance hotfix 1.0.2

The same tester's machine still reported iTunes as current through winget while the service,
registry/driver-directory and current-user Store-package probes remained invisible to the setup
process. Automatic detection now also uses `winget list --id Apple.iTunes -e`, the same package
authority used by the install button, and diagnostics record each Apple probe separately. Step 3
also has an explicit **iTunes or Apple Devices is already installed** escape from detection-only
failure. This is safe because it advances only to Step 4, whose actual USB Apple-device detection
remains mandatory. Setup tests are now **14 / 14**.

### Acceptance hotfix 1.0.3

The next physical run reached iloader, which then reported **failed to connect to devices:
usbmuxd**. Windows PnP visibility is not sufficient evidence for iloader: its transport also needs
Apple Mobile Device Service's usbmuxd endpoint. The Connect iPhone page now checks both the real
USB device and `127.0.0.1:27015`, logs `usbmuxd_ready`, and will not present the normal Next path
until both are live. If Windows sees the phone but usbmuxd is unavailable, the wizard names the
problem, opens Windows Services, and embeds Apple's AMDS restart sequence. This keeps the failure
in our guided UI instead of discovering it only after iloader opens. The probe was verified against
the local physical iPhone/AMDS setup and the portable app still builds with **14 / 14** tests.

The first 1.0.3 CI attempt exposed the actual regression before publication: the GUI had replaced
the CLI's proven direct Apple `iTunes64Setup.exe` with `winget Apple.iTunes`. A package being listed
by winget did not guarantee that Apple Mobile Device Support/usbmuxd was installed and live, while
the original physical CLI run's Apple desktop installer did exactly that without a reboot. The GUI
now downloads and launches the same official Apple installer URL as the retained CLI. If Windows
sees the phone but usbmuxd is absent, **Repair with Apple's desktop installer** is the recommended
first action; restarting AMDS is the fallback rather than the happy path. The intermediate artifact
was never published as a prerelease.

The corrected portable packages passed both jobs in dedicated build run `35762793455` and were
published as prerelease `ios-setup-v1.0.3-beta.1`. The Windows ZIP SHA-256 is
`6450D2647316C99509EB59931A66300B7ED437A45FE13295B060C80586A36071`; the macOS ZIP SHA-256 is
`F688CEC67D145D9D88B18537C7D33FDFCC793452A4DDEE30026883B8664570FA`. The release was created
with the SideStore-source workflow temporarily disabled and that workflow was immediately restored
to active, so neither source feed was changed.

## iOS Debug Releases & SideStore Developer Channel (2026-09-22)

**First-Ever iOS Debug Release published & Hidden SideStore Developer Channel established.**
As part of our dual-track SideStore distribution system, iOS debug builds now publish automatically
alongside Android debug APKs, and a dedicated Developer Channel provides side-by-side sideloading.

### 1. First-Ever iOS Debug Release (debug-v0.4.13-z1.41)
- **GitHub Actions Run**: `35729744670` completed all jobs successfully (`Resolve debug version`, `Build Android debug APK`, `Build iOS Debug unsigned IPA`, `Publish to debug channel`).
- **Release**: [`debug-v0.4.13-z1.41`](https://github.com/Zokaper/nuvio-z/releases/tag/debug-v0.4.13-z1.41) (GitHub prerelease, invisible to stable updater).
- **iOS Artifact**: `Nuvio-Z-iOS-0.4.13-z1-41-debug-unsigned.ipa` (72,903,576 bytes).
  - SHA256: `5a5102889a3c613ec5ef92c8ee2a9d392df0a56c70ca0914ecc5fd4cfe70972a` (verified against `SHA256SUMS-Debug.txt`).
  - Bundle Identifier: `com.nuvio.app.z.debug` (confirmed via extracted `Info.plist`).
  - Display Name: `Nuvio Z Debug` (confirmed via extracted `Info.plist`).
  - Code Signature: Unsigned (verified no `_CodeSignature` in IPA archive).
  - Deployment Target: iOS 16.1+ (`MinimumOSVersion: 16.1`).

### 2. SideStore Developer Channel (source-debug.json)
- **Feed Isolation**:
  - `distribution/sidestore/source-debug.json`: Dedicated SideStore source containing only `Nuvio Z Debug` (`com.nuvio.app.z.debug`).
  - `distribution/sidestore/source.json`: Remains strictly stable-only (`com.nuvio.app.z`).
  - Unit test suite `scripts/test-store-source.py` added and passing; verifies bidirectional cross-talk prevention via `--expected-bundle-id`.
- **Interactive Bootstrap Integration**:
  - Windows (`setup-windows.ps1 -DeveloperMode`) and macOS (`setup-macos.sh --developer`).
  - Mandatory interactive confirmation prompt (default No) detailing:
    1. Bundle ID: `com.nuvio.app.z.debug`.
    2. Independent app container: side-by-side coexistence with separate database, preferences, and keychain partition.
    3. Apple Account slot limits: Free accounts allow 3 active sideloaded apps. SideStore (1) + Stable (1) + Debug (1) = 3/3 (all slots consumed).
  - Switches default source URL to `source-debug.json`.
  - Generates developer-styled HTML setup helper (orange accent, developer preview warning, QR code, deep links).
- **CI / Automation Isolation**:
  - `.github/workflows/debug-release.yml`: Automatically updates `source-debug.json` and attaches it to the debug prerelease.
  - `.github/workflows/update-store-source.yml`: Routes prereleases to `source-debug.json` (`com.nuvio.app.z.debug`) and stable releases to `source.json` (`com.nuvio.app.z`), with `workflow_dispatch` support.

## iOS Sideload Distribution via SideStore & iloader (2026-09-22)

**iOS distribution path added: unsigned IPA releases via SideStore/AltStore source.**
Following upstream Nuvio's distribution model, Nuvio Z now distributes unsigned iOS IPAs directly
through GitHub Releases and provides an official SideStore source feed. A fully-guided bootstrap
experience has been implemented for both Windows (PowerShell) and macOS (Bash).

### What landed

- **Guided Bootstrap Scripts**:
  - `distribution/sidestore/setup-windows.ps1`: 7-step guided terminal experience for Windows.
    Checks 64-bit OS and internet connectivity; checks and offers automatic installation for Apple
    Mobile Device drivers/iTunes; auto-detects USB connection; guides on-device LocalDevVPN setup;
    downloads and launches official `nab138/iloader`; walks through developer certificate trust and
    iOS 16+ Developer Mode approvals; generates and launches an interactive HTML helper with a crisp
    QR code and deep links (`sidestore://source?url=...`) to add the Nuvio Z source and install;
    explains 7-day wireless refreshing and in-app updates.
  - `distribution/sidestore/setup-macos.sh`: Parity implementation for macOS with native device
    detection, DMG mounting, standard OS security / Gatekeeper approval guidance (no automatic quarantine
    bypass), and HTML QR code helper launching.
- **Safety & Correctness Pass**:
  - Removed automatic Gatekeeper quarantine bypass (`xattr -dr com.apple.quarantine`); user guided through
    Apple's standard Privacy & Security approval flow.
  - Clarified pairing file lifespan: corrected UI/docs to state that the computer is normally only needed
    for initial setup, but pairing files can expire (iOS updates, device resets, or Apple lifecycle), requiring
    re-pairing via iloader.
  - Explicit Wi-Fi requirements: both scripts and docs explicitly state that an active Wi-Fi connection on
    the iPhone is strictly required (cellular data alone is not supported for SideStore loopback).
  - Release-time bundle ID invariant: `scripts/update-store-source.py` strictly validates extracted IPA
    `CFBundleIdentifier` against `--expected-bundle-id` (`com.nuvio.app.z`), failing loudly on mismatch.
  - Sideload source workflow audit: confirmed recursion safety, validated `contents: write` permissions,
    added `[skip ci]` to metadata commits, and verified fail-visible behavior on branch protection rejections.
- **SideStore Source Metadata**:
  - `distribution/sidestore/source.json`: Canonical AltStore/SideStore source feed for Nuvio Z
    (`com.nuvio.app.z`), configured with `sourceURL` for automatic app updates.
- **Source Sync & Release Automation**:
  - `scripts/update-store-source.py`: Updated to target `distribution/sidestore/source.json` by default,
    updating versions, checksums, and app permissions from compiled unsigned IPAs.
  - `.github/workflows/android-release.yml`: Release publication now publishes signed Android APKs
    alongside the unsigned iOS IPA, `SHA256SUMS-iOS.txt`, `setup-windows.ps1`, and `setup-macos.sh`.
    Unsigned IPA compilation (`ios_unsigned`) runs in all modes (`build-only`, `dry-run`, `publish`).
  - `.github/workflows/update-store-source.yml`: Updated to synchronize `distribution/sidestore/source.json`,
    commit feed updates to `main`, and attach `source.json` as a release asset on published releases.
- **Documentation & User Guide**:
  - `distribution/sidestore/README.md`: Comprehensive walkthrough covering architecture, prerequisites,
    step-by-step installation, 7-day refreshing, updates, deep links, security guarantees, and FAQ.
  - `Docs/RELEASES.md`: Updated to document the SideStore unsigned IPA distribution model.

## Phase 7 closeout: Release Engineering v1 (2026-09-22)

**Phase 7 is complete.** The superseding road-map scope is live-desktop release hardening plus
joint Android/iOS release readiness; Tizen and webOS distribution moved to Phase 9 (the TV phase, renumbered Phase 10 on 2026-09-24). Desktop keeps
its installed-user version/serial/MSI lineage. Android and iOS share the mobile marketing version
and build number. The policy and channel semantics are unified without forcing the two families
onto equal numbers. The operational runbook is `Docs/RELEASES.md`. No stable release, tag,
TestFlight upload or updater-visible artifact was created.

### What landed

- Stable and debug updater channels now fail closed. Stable rejects drafts, every prerelease,
  `debug-v*`, malformed tags and missing/excess serials; debug requires both a prerelease and the
  debug tag grammar. Equal/lower serials remain non-updates, so rollback is forward-only.
- `Build Mobile Release` has real `build-only`, `dry-run` and `publish` modes. Build-only/dry-run
  produce four metadata-checked ABI APKs, checksums, release notes and an unsigned iOS verification
  IPA. Publish requires both signing families, uploads iOS to TestFlight first, and only then may
  create the stable GitHub APK release. There is no Android-only stable or public unsigned-IPA path.
- Android release signing is explicit: all keystore fields or none; partial configuration fails.
  Credential-free verification requires `-Pnuvio.android.unsignedRelease=true`. Stable remains
  `com.nuvio.app.z`; debug remains isolated at `com.nuvio.app.z.debug`.
- iOS is now `Nuvio Z`, stable bundle `com.nuvio.app.z` with matching widget identity, and the
  debug `.debug` family. The historical team and signing identity were removed from source. The
  unsigned packaging script validates version/build/bundle/arm64/widget/signature; the TestFlight
  script provides the automatic-provisioning archive/export/upload seam without storing credentials.
- Release guards cover source branch/ref, clean checkout, duplicate tag/release, final bump,
  release notes, missing/partial secrets, stale outputs, artifact count/name/metadata/signature,
  and forbidden IPA publication. The first rehearsal caught and fixed the x86 glob also matching
  x86_64 (`f64f3c602`).

### Verification and artifacts

- pure suites: **8/8, 788 tests** on mobile; **8/8, 778 tests** on desktop
- mobile `:composeApp:testAndroidHostTest`: **2286 / 0 failures**
- desktop `:composeApp:desktopTest`: **2427 / 0 failures**, BUILD SUCCESSFUL
- Android debug: `androidApp-full-debug.apk`, `com.nuvio.app.z.debug`,
  `0.4.13-z1.40` / versionCode `125040`
- Android release: four explicit unsigned ABI APKs, `com.nuvio.app.z`,
  `0.4.13-z1` / versionCode `125`; signing-ready and locally verified unsigned
- desktop local: stable `Nuvio-Z-Windows-x64-0.1.23-alpha-z6.msi` at ProductVersion
  `2.0.131`; debug `Nuvio-Z-Debug-Windows-x64-0.1.23-alpha-z6.61.msi` at `1.45.61`
- desktop build-only CI `35666931626`: Windows x64 MSI, macOS arm64 DMG, macOS x86_64 DMG,
  release notes and consolidated checksums all verified; publish job skipped
- mobile build-only CI `35710339961` (active run on `ae9324ec6` with bounded 3G/4G memory and 120m timeout, superseding `35702518407`): four Android ABI artifacts plus checksums and release notes verified; TestFlight/GitHub publication jobs skipped; unsigned iOS verification IPA in flight
- both release workflows pass `actionlint`; release metadata and iOS shell scripts pass their
  syntax/contract checks

### Credentials and next phase

The existing Android CI keystore secret produced signature-verified build-only APKs; no signing
material was exposed or committed. Apple still requires the Developer team id, distribution
certificate/password, and App Store Connect key/id/issuer plus the app/identifier/capability
records. Those values and the exact account-side TestFlight steps are listed in
`Docs/RELEASES.md`; none is committed. Phase 8 owns Apple credentials, the first signed upload,
processing/group/beta-review steps, physical iPhone QA and launch fixes. Missing Apple access did
not block this credential-neutral Phase 7 seam.

## Phase 6 closeout: DONE WITH NON-BLOCKING QA DEBT (2026-09-21)

**Phase 6 (Social + Watch Together to mobile) is closed.** The mobile responsive/UI pass was
physically tested on the S25 and accepted by the maintainer. Together with the Android↔desktop
hardware runs of 2026-09-20/21, that meets the Android gate, with the lifecycle rows below carried
as debt by the maintainer's call. Ledger: `Docs/Z-FEATURES.md` revision 11. Roadmap and plan
ledger updated. **No code changed in the closeout.**

### Deliverables

| Deliverable | State |
| --- | --- |
| A - shared-code inventory | complete (`Docs/PHASE-6-CONVERGENCE-INVENTORY.md`) |
| B - mobile repointed to the Z backend | complete; the formal `/security-review` was never recorded. A light pass at closeout found no secrets in the tree, and the Z session stays memory-only and derived from the official one. The formal review moves to Phase 7's backend `/security-review` |
| C - Social runtime on mobile | complete, on hardware (S25) |
| D - shared Watch Together core | complete (the convergence merge) |
| E - mobile player contract | Android complete (`samplePositionMs`, `seekToExact`, `engineReadiness` on media3 and libmpv). iOS: `seekToExact` done, `engineReadiness` not reported (falls back to buffered-ahead) - Phase 8 |
| F - Android Watch Together | complete; background behaviour decided and built as Away (S10), verified in `z1.40` |
| G - iOS Watch Together | builds in CI (green on `8e38804f8`); `NowPlayingController.swift` still bypasses the party transport - Phase 8 |
| H - phone UI | complete, accepted on the S25 |
| I - cross-platform matrix | partial, closed as QA debt (below) |
| Backend drift | resolved in `nuvio-z-backend` `62673cf`/`cc81430` (only the enum ordinal order of `watch_party_ready_state` differs, deliberately) |

### Desktop -> mobile parity audit

Method: `scripts/shared-code-drift.sh desktop/claude/mobile-ui-responsive-pass --expected`, every
differing `commonMain` file read line by line, then every desktop commit since 2026-09-10 not
mirrored on mobile checked for what it touched. **No desktop feature is missing on mobile.** Of the
26 differing `commonMain` files, all are mobile ahead (the phone surfaces, `PlayerExternalTransport`,
the notification-by-id fix, `socialRuntimeProfileId`, `MemorySessionManager`,
`playerMayOfferSourceList`, updater channel refactor, the details menu) or a platform adaptation
(desktop's `onPointerEvent` / mouse back-button code behind `platformPointer*` expect/actuals,
`atomicfu` instead of `@Volatile`/`System.nanoTime`). Desktop's `androidMain` copy is stale by design:
desktop has no Android target.

| Area | Result |
| --- | --- |
| Playback: shared state, modes, source selection/realization/switching, loading surface, failure chain, watchdog, next episode (P12), language decision (S14-S16), resume | shared, identical `commonMain`, exercised by Android |
| Playback: engine contract | Android implements the full contract incl. engine-native readiness; iOS partial (above) |
| Playback: premature end-of-stream guard (P18), mpv readiness bridge, native player handoff, Next Episode button (P11), wide quality columns (P17) | desktop/mpv only by design; Android has its own ExoPlayer/libmpv equivalents where needed |
| Downloads | shared queue/state/presets/ranking; Android has its own downloader and stall watchdog (D11); the desktop E2E harness (D15) is desktop infrastructure; iOS notification hook is the known D12 gap |
| Social | same shared implementation, on hardware (S25) |
| Watch Together | same shared implementation; Android↔desktop on hardware both directions; mobile owns its lobby, room rail, status pill and route |
| Onboarding / settings | the same wizard (revision 9, Sources step included), Social opt-in and ordered shutdown (W8/W9) shared and wired through `MainAppContent`. **Gap:** the ledger said iOS adapts the Sources step out (W10); it does not - `setupWizardSteps` keeps it everywhere. Phase 8 |
| Metadata / UI | shared (logos, loading surface, cards, window classes); the details screen is a deliberate `MetaDetailsScreen` divergence |
| Updater | mobile ahead (pure `isChannelEligible`); desktop's MSI install path is desktop-only |

**Reverse drift (mobile -> desktop), not fixed:** desktop's in-player social card still acts on the
*first* unread notification with actions, while the card itself skips join requests - so with a
join request pending, Accept on a friend request's card would let the requester into the party.
Mobile fixed this (by notification id, `inPlayerSocialCardNotification`). Desktop is closed for
feature work; this is a small bug fix for the next desktop touch.

### QA debt carried out of Phase 6

- Android↔Android party (S20+/S25+); doze after 10+ minutes; an incoming call; Wi-Fi↔cellular handover.
- Natural source-failure paths: host failover, guest compatible and incompatible fallback.
- iOS: all physical verification; the two adapter items above; W10's iOS Sources step.
- Join-request "Let in" hidden while the player chrome is hidden; a solo party's pill reading
  "Reconnecting to the party..." while polling carries it.

### Verification at closeout

- mobile pure suites: 8 / 8 groups, 788 tests, OK
- mobile `:composeApp:testAndroidHostTest --rerun`, results dir cleared first: **2278 / 0 failures**
- mobile `:androidApp:assembleFullDebug`: BUILD SUCCESSFUL (`0.4.13-z1.40`, unchanged)
- desktop `:composeApp:desktopTest`: **2425 / 0 failures**, BUILD SUCCESSFUL
- shared-code drift vs `desktop/claude/mobile-ui-responsive-pass`: 68 differing files, all read; none is a desktop change mobile lacks
- iOS: CI `iOS build` green on the closeout HEAD `8e38804f8` (run 35648673700, dispatched by hand at wrap-up because the UI-pass commits touch only `commonMain`, which the workflow's path filter does not watch). Mobile `CI` green on the same commit (run 35648657705). Desktop `CI` on `f7e1d841` fails in `buildNativeLinux` (`frame_copy_test`) exactly as it has on every push since before Phase 6 - pre-existing, not a Phase 6 regression; its Windows MSI job passes

Next: **Phase 7 - identity and release engineering** (`ROADMAP.md`). Not started.

## Details: Watch Together folded into the three-dot menu (2026-09-21)

The phone details screen still carried the old standalone "Watch Together" button above the
actions row. It is now the last entry of the play button's three-dot menu (People icon,
`watch_party_title`), matching `DesktopDetailHero`. Plumbed as `onWatchTogetherClick` through
`configuredMetaSectionItems` -> `ConfiguredMetaSections`; hidden when `onWatchTogether` is null.
Mobile only; desktop's `MetaDetailsScreen` was not touched. Built and installed on the S25
(`0.4.13-z1.40`); the maintainer checks it on device.

Follow-up: with four actions the expanded row squeezed Play to "Re..." on a portrait phone.
`DetailActionButtons` (upstream-owned) now keeps Play at >= 128dp; when the full-size row does
not fit, the circles shrink (floor 40dp) and gaps drop to 8dp, interpolated with the menu's
open progress so the collapsed row is unchanged. Rows that already fit (tablet, desktop, wide
landscape) are untouched.

## Mobile UI pass, stages 5-10: phone lobby and phone Social, render-verified (2026-09-21)

Stages 5-8 of `../HANDOFF-mobile-ui-responsive-pass.md` landed. **Presentation only** - no change
to the realizer, sync, the barrier, host authority, transport health, the session state machine,
source matching, RPCs or social behaviour; callbacks were moved, not redefined. Nothing pushed,
no version bump: `androidApp-full-debug.apk` is `0.4.13-z1.40` / versionCode 125040, the same
as the last hardware APK, so `adb install -r` accepts it over that install.

**Structure first.** Both screens now split into a state-gathering wrapper and a stateless layout,
so the desktop render harnesses compose the real thing instead of a replica:
`WatchPartyLobbyFrame` + `PartyLobbyContent(PartyLobbyModel, PartyLobbyActions)`, and
`SocialFeed(SocialFeedModel, SocialFeedActions)`. `SocialRenderHarness.SocialFeedSceneBody` (the
hand-built replica the handoff warned about) is gone.

**Lobby** picks one of four compositions from `nuvioWindowClass()`:
- wide and not short -> the desktop two-pane (old code, moved verbatim)
- short and not compact-width -> **landscape phone**: left region (hero, invite card capped at the
  pane, notices), right region (participant rows, host settings), each scrolling on its own, over
  a pinned full-width action strip
- compact width -> **portrait phone**: 64x96 hero with the stage rail as four dots naming only the
  current step, invite code as its own card, participant rows (name ellipsizes, pill keeps its
  width), one-line expandable addon notice, host switches beside their explanations, pinned
  action bar with Change source as a text button beside the host sentence
- anything else -> the tablet column (old code, moved verbatim)

**Social** gets a phone density chosen inside `socialFeedMetrics` from the window's shape
(`isPhoneSurface`), never from the nav style: label-style section headings, a row-shaped Watching
Now card (~100dp, was ~150dp+ stacked), 8dp rhythm and 16dp margins, a header that slims on scroll
(latched on the feed's own list so it cannot oscillate) and stays slim in landscape, the roster
first and folded to three with search under it and privacy behind a disclosure, and join-by-code
as a one-line disclosure at the end. Landscape needed nothing else: the existing grid gives two
Watching Now and two activity columns at 891dp.

**Verification**
- mobile `:composeApp:testAndroidHostTest` **2278 / 0 failures** (2277 + `densityFollowsTheWindowsShapeNotItsWidthAlone`); pure suites 8/8
- desktop `:composeApp:desktopTest` **2425 / 0 failures** after the cherry-picks (the only desktopMain compile); `NavigationBarRenderHarness`, `SocialRenderHarness` and `WatchPartyLobbyRenderHarness` all inside it
- renders looked at: lobby 5 fixture parties x 411x914 / 891x411 / 360x780 / 320x600 / 800x1280
  plus desktop 1280x820 and 1920x1080; Social typical/full/empty at the same phone sizes
- desktop Social scenes (1280-3840, and Home's shelves at every size) **byte-identical** before and
  after the redesign; only the 420dp scene changed, which is the phone path
- **Not on a device.** No phone was attached over adb (USB or wireless) for this session, so the
  consolidated physical pass - the plan's rows 1-11 plus nav/insets - is still owed. The APK below
  is built from the final state and is ready for it.

**Defects the renders caught before commit:** the invite code ellipsized at 320dp (the Copy pill's
label now drops below a 340dp card, the code never does); the not-yet-reached stage dots were
invisible (`outline` on a phone card); the compact error notice was red on pale grey over the
backdrop (now grounded on the card surface).

**Deferred / known:** join-request "Let in" still hidden while the player chrome is hidden (left
alone, per the maintainer); the solo-party "Reconnecting to the party…" pill is sync scope; the
desktop title rail in the lobby harness is a stand-in (it fetches metadata over the network).

Commits - mobile: `06479f313` (stage 5), `b2a18ce8e` (6), `e394abd6c` (7a refactor), `b17110ff0`
(7b), `3839d94a4` (8), `734fda8c2` (test fixture). Desktop: the same six by cherry-pick
(`d79c88d6`, `d098792d`, `7692602a`, `91a0ff21`, `e296258f`, `93537c00`) plus the harnesses
`c757619e`.

## Mobile UI pass, stages 2-4: first device pass, three defects fixed (2026-09-21)

The responsive/stabilization pass (`../HANDOFF-mobile-ui-responsive-pass.md`, stages 0-4 of 10)
was put on the S25 (411x891dp, and 360dp via `wm density 320`) for the first time. Nothing pushed,
no version bump; the hardware APK is the ordinary `androidApp-full-debug.apk` (`0.4.13-z1.40`).

**Passed on device:** Social portrait/landscape insets (header under the status bar, list end
clears the nav, landscape cutout side padded); lobby portrait/landscape insets; nav at 411
(six labels, no clipping) and 360 (clean icon-only); landscape uses upstream's
`TabletFloatingTopBar`, whose labels are complete; party pill compact placement, gesture
hand-off (pill drops below the volume pill, no overlap) and the dot-for-tone treatment.

**Found and fixed** (mobile `62769eddb`, `bebe2df44`, `b5551e112`; desktop `931cbfad`,
`e53c0dfc`, `666de3cb`):

1. **Nav labels gone for good after one scroll.** The fit check fired mid-collapse (padding
   animates 12->58dp under still-drawn labels) and latched the demote. Now asked only at
   `labelFraction == 1`. A new harness scene drives the collapse/expand and fails without the fix.
2. **Lobby rows crushed on a phone.** "Wait for everyone" switch off the card; "End session" one
   letter wide. `LeadingBesideTrailingRow` wraps by measurement; wide layouts unchanged.
3. **Landscape party pill with buttons would land on play/pause** (render harness had no
   transport). Short surface + chrome up: pill at 64dp, buttons inline, one row.

**Not verified live:** the join-request pill (needs a second participant); judged from renders.
**Seen, not touched (sync scope):** a solo party's pill read "Reconnecting to the party..." for
the whole session, with realtime at `subscribed-unverified` and polling carrying it.

## Away return: fixed for the right reason this time, and verified on the phone (2026-09-21)

**The third attempt at this, and the first with evidence instead of a theory.** `z1.38` and `z1.39`
each fixed a real defect in this path and neither fixed the bug, because both were reasoned from
the code rather than from the device. This one was diagnosed on a live S25 over adb and then
verified on it. Cut as Android **`0.4.13-z1.40`** (versionCode 125040) against desktop
**`z6.61`** (MSI ProductVersion 1.45.61) - debug channel only, stable untouched.

### What the device actually said

With `0.4.13-z1.39` installed and a party live, `adb logcat` showed:

```
11:48:02.253  presence Watching -> Away reason=lock
                     ... nothing at all for eight minutes ...
11:56:52.944  presence Away -> Watching reason=foreground     <- only when the app was foregrounded again
11:56:54.725  peer publish ... away=false
```

Three facts settled it, none of which could be read off the source:

1. **`reason=lock`**, so the stuck fact is `screenLocked` and not `appForeground`.
2. **The receiver was registered the whole time.** `dumpsys activity broadcasts` on the live pid
   showed the filter holding `SCREEN_OFF`, `SCREEN_ON` **and** `USER_PRESENT`. Nothing had torn
   down, so every "the composable was disposed" theory was wrong.
3. **`USER_PRESENT` never arrived anyway.** The process is cached while the screen is locked, and
   broadcasts to a cached process are dropped. This is exactly the case the `ON_START` keyguard
   re-read was written for on 2026-09-20 - and it missed it too, because the only `ON_START` of an
   unlock-and-return fires *during* the keyguard dismiss animation, where `isKeyguardLocked` still
   answers `true`.

Foregrounding the app again minutes later - a *second* `ON_START`, with the keyguard long settled -
cleared it instantly. That is the whole bug in one line: **it cleared only by accident of timing,
and an unlock-and-return never supplies that accident.** "Sometimes" was whether a second
foreground happened to occur.

### The fix

`ON_RESUME`. An activity cannot be RESUMED behind the keyguard - this app sets `showWhenLocked`
nowhere, and a picture-in-picture window is paused rather than resumed - so **being resumed is proof
the lock is gone**. No keyguard read to get wrong, no broadcast to be dropped, and it arrives after
the dismiss animation rather than during it. It is the same kind of fact as `USER_PRESENT`, in the
one channel a cached process cannot lose.

`partyScreenLockedOnForeground` now takes `resumed`, so both callers keep their rule in the pure
file: resumed clears unconditionally; started remains the weaker second chance that may clear a
lock but never declare one. The two are deliberately not merged - they carry different evidence.

### Verified on hardware, not just in tests

Local build installed to the S25 over adb, party rejoined against the desktop:

```
12:21:29.924  presence Watching -> Away reason=lock          away roster [d3397924]
12:21:36.059  presence Away -> Watching reason=foreground    away roster []
12:21:36.149  away return catchup targetMs=171546 localMs=171566 reachable=true
12:21:43.305  presence Watching -> Away reason=lock
12:21:46.252  presence Away -> Watching reason=foreground    away roster []
12:21:46.317  away return catchup targetMs=178220 localMs=178219 reachable=true
```

Two lock/unlock cycles, two returns, roster cleared both times, and the catch-up landed 20ms and
1ms from target on the existing source (`reachable=true`) rather than re-realizing. A third lock is
in the log with no return because the phone was still locked when the capture was taken.

**The starve-recovery policy was confirmed on the same run**, which is what it was cut for:
`drift ... action=TEMPORARY_SPEED ... starveRecovery=true` with the gap closing 806 -> 727 -> 668
-> ... -> 108ms. No seek, no loop.

**Tests.** 8/8 pure groups; `:composeApp:testAndroidHostTest` **2264 tests, 0 failures**;
`:androidApp:assembleFullDebug`. `PartyPresenceTest` gains the unlock the device actually performed
- no `USER_PRESENT` at all and an `ON_START` whose keyguard read is wrong - which ends Watching only
because of the resume.

### One trap worth writing down

A locally built debug APK ships with **no Z backend** unless `local.properties` carries
`NUVIO_Z_SUPABASE_URL` and `NUVIO_Z_SUPABASE_PUBLISHABLE_KEY`. CI injects them from
`NUVIO_LOCAL_PROPERTIES_BASE64`; a dev machine may not have them, and the build succeeds anyway.
The app then reports **"social features are not enabled on this server"** and no party can be
joined - which is a missing key, not a regression. `nuviozdesktop/local.properties` has both.
Check `composeApp/build/generated/runtime-config/.../SupabaseConfig.kt` for
`ZSupabaseConfig.isConfigured` before blaming the build.

## The z1.38/z6.59 run: the unlock race, and the seek that was eating the buffer (2026-09-21)

Two findings from the `0.4.13-z1.38` / `z6.59` hardware run. Cut for retest as Android
**`0.4.13-z1.39`** (`debug-v0.4.13-z1.39`, versionCode 125039) against desktop **`z6.60`**
(`debug-v0.1.23-alpha-z6.60`, MSI ProductVersion 1.45.60) - debug channel only, prereleases, the
stable updater and the release line untouched. Only the debug counter moved to cut them.

### 1. Unlock cleared Away only sometimes, because the fix left the same bad read in a second place

Reported as "coming back from lock screen *sometimes* clears away but its inconsistent", which is
the shape of a race rather than a wrong rule - and it was one. `partyScreenLockedAfter` was fixed
on 2026-09-20 so that `USER_PRESENT` means unlocked without re-reading the keyguard. The
`ProcessLifecycleOwner` observer was not: `ON_START` still did `screenLocked = isKeyguardLocked`,
the same read, through a different door.

Unlocking delivers `ACTION_USER_PRESENT` and the process foreground at nearly the same instant, in
**no guaranteed order**. `USER_PRESENT` last cleared the lock and the member returned; `ON_START`
last re-read a keyguard still playing its going-away animation, got `true`, and the member stayed
Away. The same unlock on the same phone went both ways depending on which landed last, which is
exactly "sometimes".

`partyScreenLockedOnForeground(heldScreenLocked, keyguardLocked) = held && keyguard` - **one
direction only**, the same rule shape as `partyStaleAwayNeedsClearing`. A foreground may *clear* a
lock that is no longer there, which is the whole of what the second chance was for (a broadcast
dropped while the process was cached); it may never *declare* one. Both orderings now converge.

**Why the tests passed and the phone did not.** `PartyPresenceTest` modelled the unlock only as a
broadcast, and never modelled `ON_START` arriving after `USER_PRESENT` - so the one ordering that
failed was the one nothing exercised. `unlockReturnsWatchingWhicheverOfForegroundAndUserPresentLandsLast`
runs the cycle both ways round with the keyguard answering `true` at every read.

### 2. The buffer -> seek -> buffer loop is two constants, not a detection limit

Reported as the laptop taking "a couple seconds to realise the android is struggling to buffer" and
keeping "the buffer -> sync ahead -> buffer loop going", with the reasonable guess that this is just
how fast buffering can be detected. **It is not.** The couple of seconds is
`WatchPartyGuestBufferingGraceMs = 2_500`, a deliberate choice so a routine one-second rebuffer does
not stop the film for everyone. The loop is a different thing:

- a guest takes a corrective **seek** once it is `WatchPartySeekThresholdMs = 1_000` behind;
- the host only **holds** the party after 2.5s of *continuous* buffering.

So any rebuffer between 1s and 2.5s guaranteed a seek while the host was still deciding whether to
wait - and a seek discards the buffer that had just been rebuilt, which starved the stream again.
Self-sustaining, and the host's hold never fired to break it because no single rebuffer lasted long
enough. The two constants were chosen independently and nothing stated their relationship. This is
the same family as the bug already recorded on `WatchPartyGuestBufferingGraceMs` itself, where it
being *equal* to the guest's own hold made the host pause and resume on every corrective seek.

**A bounded recent-starvation recovery policy**, inside the existing drift machinery rather than
beside it. `DriftTracker` gains `starvedAtMs`, recorded by `followPartyTick` before any of its
guards return - by the time a gap is measurable the starve is over, so asking "is this buffering
now" always answers no. While recovering, an ordinary corrective seek becomes a nudge instead.

Bounded three ways, because none of these may be suppressed indefinitely:

- `WatchPartyStarveRecoverySeekSuppressionMs = 20_000` - the window, sized so the nudge can
  actually finish: at 10% max rate, absorbing the ~2.5s the host tolerates takes ~25s.
- `WatchPartyStarveRecoverySeekOverrideMs = 3_000` - drift past which it seeks anyway. Deliberately
  just **above** the host's 2.5s grace, so the two mechanisms hand over instead of both standing
  down. `theStarveOverrideStaysAboveTheHostsBufferingGrace` asserts that ordering, because the pair
  being ordered the wrong way round is the entire bug.
- A taken seek clears the starve; the buffer it was protecting is the one that seek just spent.

**Nothing else is suppressed.** Commanded seeks, host scrubs, source-generation changes and Away
returns are scheduled through `partySeekPlan` against the barrier, and `followPartyTick` returns
before the tracker is consulted at all - the guard is structural, not a condition that could be got
wrong. `aCommandedSeekIsUnaffectedByAStarve` pins it. The host's 2.5s hold is untouched.

**Verified here.** 8/8 pure groups; `:composeApp:testAndroidHostTest` **2262 tests, 0 failures**
(2254 before this change, on the full distribution); `:androidApp:compileFullDebugKotlin`.

Note on that count: the plain `:composeApp:testAndroidHostTest` builds the **playstore**
distribution and reports **2248**, because `androidFullHostTest` - `AndroidUpdateChannelTest` and
`PluginScraperCodeFileStoreTest`, 6 between them - is not in that variant. Running it alongside
`:androidApp:compileFullDebugKotlin` selects `full` and reports 6 more. Both numbers are honest;
they are different suites, and a 2248 is not a regression against a 2254.

**Still needs hardware.**

- Lock and unlock repeatedly with the party live. The point is the *repetition*: one success never
  distinguished these two orderings.
- A guest on a struggling source: the loop must stop. `drift ... action=` should show
  `TEMPORARY_SPEED` with `starveRecovery=true` after a rebuffer, not `SEEK`.
- A guest that falls genuinely far behind must still seek, and the host's hold must still fire.
- A host scrub and an Away return while a guest is freshly rebuffered: both must still seek at once.

## Phase 6 Away hardware run: three defects found and fixed, none verified again yet (2026-09-21)

The `0.4.13-z1.37` / `z6.58` device run passed on almost everything Away was written for - ordinary
background and return, PiP without a flap, the away hold, a host going away, Play anyway, and the
source surviving a backgrounding. Two things failed; chasing the first one turned up a third
that nobody had reported. **Cut for hardware as Android `0.4.13-z1.38` (`debug-v0.4.13-z1.38`,
versionCode 125038) against desktop `z6.59` (`debug-v0.1.23-alpha-z6.59`, MSI ProductVersion
1.45.59) - debug channel only, prereleases, the stable updater and the release line untouched.
Nothing in the fixes moved to cut these builds; the only change is the debug counter. None of the
three defects has been re-tested on a device yet.**

### 1. Screen-lock return got stuck Away, and `USER_PRESENT` was being second-guessed

Reproduced live on the S25 through `adb`, with the party still up: lock, and
`presence Watching -> Away reason=lock` is correct. Unlock, and **nothing** - no transition, no
publish - while `dumpsys` says `isKeyguardShowing=false`, the app is `topResumedActivity` and
`USER_PRESENT` was broadcast. The receiver was alive with all three actions registered, and it had
demonstrably just received `SCREEN_OFF`, so the broadcasts were arriving and the *answer* was wrong.

`ACTION_USER_PRESENT` re-read `KeyguardManager.isKeyguardLocked`. On this device that read returns
`true` while the keyguard is still playing its going-away animation. `screenLocked` latched there,
nothing else was coming to correct it, and `screenLocked` outranks `appForeground` in
`partyPresenceFor` - so the member stayed Away for the rest of the session with the film in front of
them.

`USER_PRESENT` **is** the fact: it is broadcast for exactly one reason. It now means unlocked, full
stop. `SCREEN_ON` keeps the keyguard read, which is the one honest question and the only signal a
device with no lock set will ever produce. The mapping moved into `PartyPresence.kt` as
`partyScreenLockedAfter`, so the adapter still decides nothing and the rule is executed by the pure
suites. `ON_START` also re-reads the keyguard now, as a second chance at a lock fact that went
missing - a broadcast dropped while the process was cached, an unlock straight into the app.

### 2. The away flag outlived its party, so every publish said `away=true`

Found in the same logs and easy to miss: **every** `peer publish` in the buffer carried `away=true`,
across two consecutive parties, including while the phone was demonstrably in a hand and playing.
The live repro settled which way round it was - the runtime logged `Watching -> Away` on lock, so it
had thought itself Watching all along while the wire said otherwise.

`WatchPartySyncTransport.selfAway` deliberately survives a channel reset and a generation change,
which is right: a reconnect does not put the phone back into a hand. But that left a return and
nothing else able to clear it, and a *new* party cannot produce a return - a fresh player composes
as Watching, and a presence that never transitions never calls `setLocalPresence`. So a member who
went away, left, and joined again reported away forever.

Two cheap closures, both in `PlayerWatchPartyEffect`: leaving a party clears it
(`presence cleared reason=left-party`), and a member holding `Watching` while the transport still
reports away withdraws it (`presence reconciled away=false`). **One direction only** -
`partyStaleAwayNeedsClearing` refuses to *declare* an absence, because an away that reached the wire
without `enterPartyAway` would have no generation key captured at away-time and no retained intent,
and the return would have nothing to compare against or restore.

### 3. A host changing source in the native controls told nobody

Separate bug, same run. The desktop host opened Change Source, picked another source, loaded and
played it; the Android guest stayed on the old source completely and went on syncing its timeline
against a host that had left it.

`"selectSource"` in the native/HTML player-controls handler called `switchToSource(stream)`. The
Compose sources panel calls `switchToUserSelectedSource(stream)`, and that is the one that calls
`publishPartySourceChange` and advances `sourceGeneration`. Two panels, one person, two functions.
Nothing threw and nothing logged: `switchToSource` is a legitimate call from a dozen automatic
paths, and the panel looked like one more.

The handler now routes through `switchToUserSelectedSource`. **Base `switchToSource` still publishes
nothing** - automatic retries, party adoption, credential re-mints and debrid re-resolution all
reach it, and none of them is somebody choosing what everyone watches.

**P2P had the same bypass, and one of its own.** The native consent continuation
(`enableP2pForPlayerControls`) called `switchToP2pSourceStream` directly, so a host enabling P2P for
a hand-picked torrent hit the identical silence one dialog further along. The Compose path had the
inverse defect: `switchToUserSelectedSource` published *before* the dialog, so cancelling moved the
whole party onto a source nobody started. Both are now the same rule - a pick that stops at the
consent dialog has not happened yet, and `switchToUserSelectedSourceAfterP2pConsent` publishes it
when the dialog is answered. The automatic chain reaches that dialog too and still stays local;
`PendingPlayerP2pSwitch.userSelected` is what tells them apart.

**Play-anyway needed no fix.** The desync followed a phone that was falsely Away, so the host was
pressing Play anyway at a member that had never left. The existing Away return catch-up
(`partySeekPlan` plus the barrier park) is the mechanism for it, and it was never reached because
the return never happened. It stays on the hardware list rather than in the changelog: if it
reproduces once lock return works, it is a real second bug.

**Tests.** `PartyPresenceTest` gains 9: the three screen signals, the whole lock/unlock cycle run
with the keyguard answering `true` at every single read - which is what the S25 did, and is the
assertion the shipped build fails - and the four reconciliation cases including a PiP watcher, which
withdraws a stale away because the PiP exception outranks both away rules. `PlayerSourcePickRouting-
Test` (6) is a source-contract test, deliberately: the defect it exists for is invisible to every
other kind of test, since both functions compile, neither throws, and the difference is only which
one talks to the party. It pins both panels, both consent continuations, and that `switchToSource`
and the automatic consent branch stay silent. It lives in `androidHostTest` here and `desktopTest`
on the desktop side - the one deliberate divergence in this change.

**Verified here.** Mobile: 8/8 pure groups, `:composeApp:testAndroidHostTest` **2254 tests, 0
failures**, plus `:androidApp:compileFullDebugKotlin`. Desktop: 8/8 pure groups,
`:composeApp:desktopTest` **2397 tests, 0 failures**. All shared Watch Together and player files are
byte-identical across the two repos (`diff --strip-trailing-cr`).

**Still needs hardware, and nothing here has had any.** The list below is what
`z1.38`/`z6.59` were cut to answer.

- Lock and unlock with the party live, on the S25: `presence Away -> Watching reason=foreground`
  must appear, and the peer publish after it must say `away=false`. This is the one that was
  reproduced failing, so it is the one to run first.
- Leave a party while away, join another: the first `peer publish` of the new party must say
  `away=false`.
- Host Change Source, desktop host to Android guest, through the **native** controls: the guest must
  reach "Host source changed", re-realize and resume through the readiness barrier.
- The same pick through the Compose panel, to confirm it was not disturbed.
- A P2P source picked with P2P disabled, accepted **and** cancelled, on both panels: accepting must
  move the party, cancelling must move nobody.
- Play anyway after a *correct* away and return, to see whether the residual desync survives the
  lock fix at all.

## Phase 6 Away lifecycle - PUBLISHED FOR HARDWARE, UNVERIFIED ON HARDWARE (2026-09-20)

Mobile `a1cb8afd` on `claude/phase-6-convergence-linear`, desktop `f7bec859` on
`claude/heartbeat-session-renewal`. Cut for the device run as Android **`0.4.13-z1.37`**
(`debug-v0.4.13-z1.37`) against desktop **`z6.58`** (`debug-v0.1.23-alpha-z6.58`) - debug channel
only, prereleases, the stable updater untouched. Ledger: **S10** in `Docs/Z-FEATURES.md`.

Nothing in the Away implementation moved to cut these builds; the only change is the debug counter.

**What it fixes.** `PlayerEngine.android.kt` pauses the engine at `ON_STOP`, so a member who pressed
Home reached the party as a member that had stopped reporting `playing` - indistinguishable from a
stalled stream. The host's stall guard held the party for them and abandoned them at
`WatchPartyStallHoldMaxMs`. `ON_START` then restored `playWhenReady`, so they resumed at the frame
they were frozen at and the drift tracker dragged them forward through a seek. None of that was a
fault in the stall guard; it was a fact the party was never told.

**Where it lives.** `features/watchparty/PartyPresence.kt` - import-free, executed by the pure
suites - holds every decision. `PartyLifecycleMonitor` (expect/actual, three actuals) reports
platform facts and decides nothing. The runtime folds them in `PlayerWatchPartyEffect`.

**The three things most likely to be wrong on a device, and how they are guarded.**

1. **PiP ordering.** The facts arrive as a *snapshot with a monotonic sequence*, not as events.
   Entering PiP delivers a pause, a configuration change, a mode change and on some devices a stop,
   in an order that is not guaranteed; read together the PiP exception cannot be got wrong, and a
   late callback carrying an older sequence is dropped whole.
2. **Source preservation.** Nothing on the away or return path touches the realizer, the route, the
   readiness row or the descriptor. `partyReturnAction` compares the generation key captured at
   away-time with the current one; unchanged means catch up, changed means the existing realization
   flow owns it.
3. **Hold cross-talk.** The away hold has its own reactor and its own retained list
   (`partyAutoPausedForAway`), never the stall guard's. A user transport command and "Don't wait"
   clear both; nothing else can clear one from the other.

**On the wire.** Two additive optional fields, **no protocol bump**. A guest reports its own
presence on its peer status (`aw`); the host aggregates and republishes the roster on its tick
(`away`, absent unless somebody is away). The currently shipped desktop release decodes every
message unchanged, and this build reads an older peer's silence as "nobody is away" - which is that
build's actual behaviour. **No backend change was needed and none was made.**

**"Pause for away users"** is a separate host switch from "Pause when someone buffers", defaulting
**off** (the party plays on; whoever returns catches up). Session-scoped and host-side, exactly like
`waitForEveryone`. A host's own absence pauses the party whatever the switch says - the host is the
clock - and it is issued as a real command so it is ordered and attributable.

**Host authority is untouched.** Away writes no member row; transfer remains
`party_transfer_stale_host`.

**Logs to grep on the hardware run:**

```
presence Watching -> Away reason=background|lock|interrupt|pip-dismissed
presence Away -> Watching reason=foreground
presence Watching -> Watching reason=pip        # the exception doing its job
peer publish ... away=true
away roster party=... away=[...]
party hold reason=away waitingOn=[...]
party release reason=away returned=[...]
away return catchup targetMs=... localMs=... status=... reachable=...
away return realize awayAt=... now=...          # generation moved while away
away return host intent=playing|paused
```

**Verified here.** Mobile: 8/8 pure groups, `:composeApp:testAndroidHostTest` 2235 tests, 0
failures. Desktop: 8/8 pure groups, `:composeApp:desktopTest` 2384 tests, 0 failures. All shared
Watch Together files are byte-identical across the two repos (`diff --strip-trailing-cr`).

**Not verified, and the next session should not assume otherwise.** Every one of the 21 edge cases
is covered by `PartyPresenceTest` against the pure model; **none has been exercised on a phone.**
The ones a device can contradict:

- PiP entry/exit ordering on the actual S25 (case 5-8, 21). The model cannot flap, but the *facts*
  this build feeds it come from `ProcessLifecycleOwner` plus
  `addOnPictureInPictureModeChangedListener`, and whether those two agree on a real device is the
  open question.
- Screen lock (case 4). `ACTION_SCREEN_OFF` plus `KeyguardManager.isKeyguardLocked`; on a device
  with no lock set this should read as an ordinary background, not as a lock.
- The catch-up seek after a long absence (case 9). It reuses `partySeekPlan`, so it should behave
  like any large drift correction, but nobody has watched one land after four minutes away.
- A phone call (`PartyAwayReason.Interrupted`). **Nothing sets it on Android.** The model carries and
  tests it, and the adapter does not supply it, because the only honest sources are audio focus -
  which would mean requesting focus and changing playback behaviour - and telephony permissions. A
  call backgrounds the app and turns the screen off, so it is already covered as `background` or
  `lock`; the reason code is reserved for an adapter that can do better.
- iOS: `didEnterBackground` rather than `willResignActive` (a notification shade is not somebody
  walking away), `screenLocked` always false. Compiled only - iOS is SKIPPED on Windows - and, per
  the chunk brief, no physical iOS verification was attempted.

**Also fixed on the way.** Groups 6 and 7 of `run-pure-suites.sh` had been failing to compile in
**both** repos since the source-resolution UX pass: `PartyPlaybackStatus.kt` calls into
`PartySourceActivity.kt` and neither group listed it. A group that does not compile does not report
as missing - JUnitCore prints one `initializationError` per named class - so the run showed eleven
and six nameless "failures" right after five groups of OK lines. Mobile `1f25f6e8`; folded into the
desktop commit. 236 tests are running again that were not.

## Phase 6 Watch Together playback/source stabilization - DONE WITH NON-BLOCKING QA DEBT (2026-09-20)

The chunk is closed. Published as Android **`0.4.13-z1.36`** and desktop **`z6.57`**. What it
contains, end to end:

- **Engine-native starvation and readiness.** Android and desktop both ask the engine whether it is
  buffering or ready instead of inferring it from roughly a second of buffered-ahead. Reactive stall
  handling stays for the buffering nobody expected.
- **The watchdog's viability rule.** A party hold freezes startup-watchdog time only once the local
  source has proven itself through real media progress, so a dead source can no longer become
  immortal behind a hold. Headers, a reachable URL, a parsed duration and a party-commanded seek are
  explicitly not proof.
- **The seek positive-readiness barrier.** Seek, everyone stays paused, clients seek, fresh post-seek
  readiness is reported, the host checks its own, and the play barrier resumes the party together.
  Every exit is named in the log: `all-ready`, `dont-wait`, `ceiling`, `degraded`.
- **Timeline-safe source failover.** Different URLs are fine, different timelines are not. A host
  staying on its release retries locally; a host leaving it advances the authoritative source and
  `sourceGeneration`. A guest's failure never advances it, its local fallback must be
  timeline-compatible, and an incompatible one never silently reports ready.
- **Source-resolution UX.** Joining, matching the host's source, host source changed, own source
  failed, trying a compatible fallback, cannot match, waiting for everyone and ordinary buffering are
  distinct states. They must not regress into a generic "Loading".
- **Explicit host manual source authority.** A host picking a different `EquivalentMedia` release
  from the sources panel is an authoritative source change. Re-picks of the party's own release,
  automatic paths and guests all keep the full duplicate test.

**Hardware-verified** on 2026-09-20 in both directions (Android `z1.35` host + desktop `z6.56` guest,
and the reverse): the host waited for the slower member rather than playing ahead, and **every
observed barrier resume was `reason=all-ready`** - no `ceiling`, no `degraded`, no `dont-wait`.
Observed waits: 478 ms / 3.6 s / 3.9 s with the Android host, 3.7 s / 3.9 s / 8.5 s with the desktop
host. **The 12 s ceiling is unchanged**, and 8.5 s is 71% of it.

**Non-blocking QA debt**, carried deliberately rather than folded into the pass. Real source failures
cannot be forced reliably, so these three remain opportunistic, trial-by-fire from normal usage:

- a natural **host** source failure,
- a natural **guest** compatible fallback,
- a natural **guest** incompatible / no-compatible-fallback.

When one happens, preserve the live state and logs and debug that incident. None of them blocks the
next chunk.

Ledger: **S9** in `Docs/Z-FEATURES.md`.

## Phase 6 hardware run: clean, and the last source-authority gap is closed (2026-09-20)

**The run passed.** Both seek directions (desktop host → Android guest, Android host → desktop
guest) held the readiness barrier and resumed together; the host waited rather than playing ahead;
no buffering or readiness regression; the source status copy read correctly in every case exercised.
Captured on Android `0.4.13-z1.35` (125035) against desktop `z6.56` (1.45.56).

**Every barrier resume was `reason=all-ready`. The 12 s ceiling never fired on either side**, and
neither did `dont-wait` or `degraded`. Observed waits: 478 ms, 3.6 s, 3.9 s on the Android host and
3.7 s, 3.9 s, 8.5 s on the desktop host. The 8.5 s is the number to keep: it is 71% of the budget,
so the ceiling is doing real work and there is no evidence for lowering it. Leave it at 12 s.

Real source failures could not be forced - they are too random to manufacture - so host failover,
guest compatible fallback and guest-with-no-fallback remain **trial by fire from normal usage**. If
one happens, preserve the live state and logs and inspect that incident rather than reproducing it.

With that evidence in hand, `2b81383d9` (desktop `ccac89fe`) closes the one known inconsistency the
run was gating: **a manual host pick of an `EquivalentMedia` look-alike now advances the party.**
The sources panel is a person, and the party's timeline is whatever the host is watching, so an
explicit host pick narrows the duplicate test from `PartyExactMatchTiers` to `PartySameReleaseTiers`
and a look-alike release falls outside it. It moves the door rather than opening one - re-picking
the release the party is already on is still a change nobody made, and still refused.

Deliberately narrow, and the tests assert the narrowness as hard as the fix:

- only the sources panel passes `explicitHostSelection`, so **automatic duplicate protection is
  unchanged** - a realization that flaps onto a look-alike still says nothing to the party;
- only the **host** may use it. A collaborative guest's pick faces the full test whatever flag it
  arrives with, because a guest promoting a look-alike asserts a timeline it does not define;
- the one-shot `publishedSourceGeneration` guard sits above both doors, so `sourceGeneration` still
  advances exactly once;
- guests reach the existing "Host source changed" resolution UI and the existing readiness barrier.
  Nothing in either was touched.

`PartyHostManualSourcePickTest` (11) covers it: the tier fixtures themselves, the look-alike pick in
both control modes, re-picking the party's own source and the same release through another provider
and the same origin, a guest's look-alike refused with the flag set, a guest's plainly different
release still publishing, a guest under host-only control refused, the automatic path keeping the
full test, and no second advance for the same generation.

Verified: mobile **2199 tests, 0 failures** (`:composeApp:testAndroidHostTest`, full suite) plus
`:androidApp:compileFullDebugKotlin`; desktop **2348 tests, 0 failures** (`:composeApp:desktopTest`, full suite).

Published as Android `0.4.13-z1.36` / desktop `z6.57`. **Away is not implemented and was deliberately not part of this change.**

## The host's republish was suppressed twice, and the check could not fire (2026-09-20)

`84c3ec5cc`, published as Android **`.35`** (`0b7fb77b8`) and desktop **z6.56** (`95ebc494` +
`fb4d327c`). The edge was **not** already correct; it needed a fix, and the test written for it found
a second defect of the same shape.

1. **The duplicate test swallowed the publish.** `shouldPublishPartySourceChange` refuses anything
   inside `PartyExactMatchTiers`, which is right for a hand-picked source and wrong for a host
   realignment - and it covered *both* shapes the realignment exists for: a file re-cut under the
   same descriptor, and a fall back to a look-alike release, which is `EquivalentMedia` and therefore
   inside that set. `partySourceTimelineDecision` said `AdvancePartySource`; the heuristic said
   duplicate; the heuristic won with nothing in the log.
2. **The host was excluded from its own duration comparison** (`takeIf { !isHost }`), so
   `durationsAgree` was vacuously true for the one client whose duration defines the timeline. The
   contradiction branch was reachable only from its own unit test.

The fix is the host realignment path passing its own verdict - `timelineChanged`, reached only
through `AdvancePartySource` - and the duplicate test being bypassed for that caller alone. Every
other caller keeps it exactly as it was; a manual pick still refuses to republish an equivalent.
(Superseded for the **host's** manual pick by `2b81383d9` above - an explicit host selection of a
look-alike now advances the party. An automatic path, and any guest, still refuse it.) The
one-shot guard on `publishedSourceGeneration` sits outside the bypass, so "exactly once" holds
whichever way a publish was justified. `partyHostTimelineContradicted` is the narrow duration
reading: same release identity, both durations known, genuinely disagreeing - a missing duration is
never evidence, or a host would republish its own source at every start.

`EquivalentMedia` is unchanged for guests: with a compatible duration it is still `KeepLocal` and
still reports ready.

`PartyHostSourceRepublishTest` (12) covers every case: same descriptor + compatible duration, a
credential re-mint and the same release through another provider, the proven contradiction, the
ordinary guard still refusing that same descriptor without one, no double advance on recomposition,
the contradiction going away once the new duration is on record, a different release, a look-alike
release, unknown durations, the bypass never opening for a tier that is not the party's own release,
and the two guest halves.

Verified: mobile **910 tests, 0 failures** (`watchparty`, `player`, `playback`) plus
`:androidApp:compileFullDebugKotlin`; desktop **942 tests, 0 failures**.

## Different URLs are fine. Different timelines are not. (2026-09-20)

`7ff3a02ba` on `claude/phase-6-convergence-linear`, `8044f0b1` on desktop. Not in any build yet.

### The rule

The failure chain is a route-level mechanism with no idea a party exists, and every step of it was
local. That is right for most of what it does - a credential re-mint, a renewed debrid link, the same
torrent file through another provider are all new URLs for bytes the party has already agreed on -
and wrong in exactly one way: a host whose chain lands on a **different release** is playing
different frames at the same timestamps, and nothing told the party.

| Who | What changed | What happens now |
| --- | --- | --- |
| Host | same release, new URL (`ExactTorrentFile` / `ExactOriginRelease` / `ExactRelease`) | nothing - stays local, as before |
| Host | a different release, including a look-alike (`EquivalentMedia`) | `publishHostPartySourceRealignment` advances the authoritative source: gate closes, guests re-realize, readiness barrier resumes everyone |
| Host | same release identity, contradicted by duration | treated as a release change - the host's timeline is the party's |
| Guest | same release | local, reports `ready` |
| Guest | `EquivalentMedia` **and** duration compatible | local, reports `ready` |
| Guest | `Fallback`, `None`, or any duration contradiction | reports `choosing_fallback`, never `ready`; stays in the party |

A guest never advances the authoritative source, whatever it lands on. `PartySameReleaseTiers` is the
new narrower set for the host's publish decision; `PartyExactMatchTiers` keeps its old meaning of
"close enough not to re-adopt" for the handoff and realizer. Duration can only ever subtract: two
cuts can run to the same minute and differ by a distributor logo at the head.

### The copy, derived rather than guessed

`PartySourceActivity` is a pure state machine over facts the player already holds - realization
phase, whether the party has played this generation, whether the party's source moved, the local
attempt number, the timeline verdict - and `partySourceMessage` is the only place the words live.
Ordering is the design: a client with no source open yet is *not* buffering, which is how every one
of these collapsed into "Matching source…" before.

| State | Headline | Detail |
| --- | --- | --- |
| InitialPartyMatch | Joining playback | Matching <host>'s source… |
| HostSourceChangedMatching | Host source changed | Finding a compatible source… |
| HostSourceChangedResolving | Host source changed | Resolving the new source… |
| HostSwitchingSource | Switching source | The current source failed. Finding a replacement… |
| LocalSourceRetry (host) | Source failed | Trying another connection… |
| LocalSourceRetry (guest) | Your source stopped working | Trying another compatible source… |
| LocalCompatibleFallback | Using a compatible source | Preparing playback… |
| PartySourceUnmatched | Couldn't match the party source | Choose another source to continue with the group. |
| FailedTryingNext | Source didn't work | Trying the next option… |
| WaitingForPartyReadiness | Waiting for everyone… | - |
| Buffering | Buffering… | - |

`PartyStatusLine` gained `detail`, the mobile pill stacks it dimmed under the headline, and the
desktop controls got the same pair in `controls.html/css/js`. The host's member list says **Needs
source** for `choosing_fallback` rather than "Choosing alternate". The generic "Matching …'s source…"
row is still there as the answer for a caller that has not derived an activity - a projector that
drops a row because an input defaulted is worse than a generic sentence.

### Coverage

`PartySourceTimelineTest` (12): host re-mint, host alternate realization, host different release,
host look-alike release, host duration contradiction, guest on the party's release, guest compatible
equivalent, guest duration-incompatible, guest arbitrary `Fallback`, guest contradicted identity, a
guest never advancing the source, and unknown durations leaving the identity verdict standing.
`PartySourceActivityTest` (11) asserts the copy itself, including that a client with no source is
never called buffering and that no tier name reaches a person.

Verified: mobile `:composeApp:testAndroidHostTest` over `watchparty`, `player`, `playback` - **898
tests, 0 failures**; `:composeApp:compileAndroidMain` green. Desktop `:composeApp:desktopTest` over
`watchparty` and `player` - **571 tests, 0 failures**.

**Owed**: no hardware run for any of it. The DV7 selection question is still open, and Away is still
not implemented.

## A dead source, a deadlock, and a seek that waits for people (2026-09-20)

Four things, in the order they happened: the desktop mirror of the engine-native starvation signal
was published as **`debug-v0.1.23-alpha-z6.54`**; a two-client hardware run on the S25 and that build
named the black-picture cause and found a worse defect behind it; the deadlock was fixed
(`989e1d10c`); and seeks stopped resuming on a timer (`2554f48c8`). Mobile commits on
`claude/phase-6-convergence-linear`, desktop on `claude/heartbeat-session-renewal` (`280d11d2`,
`6c9a0843`). No build has been cut for either fix yet.

### Desktop now answers the same question Android does

`NuvioZDesktop` carried the 1000 ms heuristic until this run. The mirror adds one JNI export,
`engineReadinessFlags`, to all three bridges - `paused-for-cache`, `cache-buffering-state`, `pause`,
`seeking`, `core-idle` packed into one int - and maps them in Kotlin with the same rules the Android
bridge uses. `isLoading` could not be reused: its `core-idle && !paused` term is blended with intent,
so the instant the party pauses a starving guest the guest stops reporting that it is empty.

First live evidence, from the desktop guest of the Android-hosted party:

```
peer status settled=buffering starved=false engine=Desktop-mpv/NoSource bufferedAheadMs=0
peer status settled=paused    starved=false engine=Desktop-mpv/Ready    bufferedAheadMs=0
```

A missing export is caught and latched rather than left to `snapshot`'s `runCatching`: the Gradle
task skips the native build whenever a DLL is already there, so a stale local bridge would otherwise
turn every poll into an all-loading snapshot and break playback outright.

### The black picture was Dolby Vision profile 7

`videoPresentation=no_supported_video` on the first hardware attempt, which is exactly what the
`.33` diagnostics were added to answer. The candidate's only video track was
`mime=video/dolby-vision codecs=dvhe.07.06`, 3840x2160, `supported=false decodable=false` - dual-layer
DV, which the S25's decoders do not take. Classified fatal, fell back to libmpv as designed, and
libmpv then said `Dolby Vision enhancement-layer playback is not supported`. **The `.32` audio-only
run is almost certainly the same source shape.** No fix is owed for the classification; what to do
about DV7 sources (reject at selection? prefer a profile-8 or HDR10 release?) is still open.

### A party hold made a dead source immortal — fixed

Behind the DV7 track, the same URL was serving a 21 KB placeholder claiming 59.4 GB:
`probe status=206 total=21982 verdict=placeholder:served_21982_claimed_59400000000`. The failure
chain exists for exactly this and would have run in twenty seconds outside a party.

Inside one it could not run at all. The host's own start gate held the player at
`WAITING_FOR_PARTICIPANTS` while it waited for the guest; `PlaybackStartupSample.isHeld` froze every
deadline; and a frozen deadline cannot fail a source. The host waited for a guest that was waiting
for the host, and the one clock that could have broken the tie had been stopped by the wait itself -
seven minutes on the loading screen when the run was stopped by hand, with the probe's verdict
already in the log.

**The rule now**: a hold stops the clock only for a source that has delivered media.
`State.hasProvenViability` is sticky and set by `progressMs` alone, so a parsed duration (a header), a
successful probe (a reachable host), the URL existing (a string) and a party-commanded seek (the
baseline moves with it, so the jump measures zero) are all worth nothing. An unproven source falls
through to the ordinary deadline it would have had outside a party - 20 s, or 35 s with evidence of
life - and fails over normally. Everything the hold was built for is untouched: every case of it had
already produced media, and those tests pass unchanged.

### Seeks wait for readiness instead of a lead

The same run measured the other half of the host's behaviour. The host released its seek barrier at
10:14:31.516 and the guest's `starved=true` arrived at 10:14:31.954. Neither client was slow: a
member holding for a barrier publishes nothing by design, so the answer could not exist before the
host had already started, and the stall guard then pulled the party back - a pause, a resume and a
pause, for a cost that was known in advance.

A seek that resumes is now issued with `playAfter = false`. Everybody lands on the frame and stays
there; the resume is a second command, issued once they have all said they can play it. The rule is
the start barrier's own - `partyStartPlaybackRelease` - with `freshSincePartyMs` added so a report
from before the seek cannot answer a question the seek asked (the sender's stamp, not the receipt: a
report that crossed with the command arrives after it and describes the member before it). It now
also requires `!starved` of a `paused` member, which is the 2026-09-19 failure in its second form.

Bounded by the start barrier's 12 s ceiling, released immediately by "Don't wait", revoked by any
user transport command, never waiting on members who are disconnected, failed, gone or not in a
player, and skipped entirely when there is no live peer plane. The reactive stall guard is untouched
and still owns buffering nobody asked for. **No wire or backend change was needed**: `starved` was
already on the peer plane, and only `PartyPeerTelemetry` had to start carrying it inward.

**One engine change came with it.** libmpv's `cache-buffering-state` was read only while playback was
intended, against a stale percentage. Measured against the shipped libmpv (a 16 Mbps file served at
250 KB/s, the player held paused the moment the cache ran dry) it is not stale: it reads 100 whenever
mpv is not buffering, playing and paused alike, and climbed 0 → 96 → 100 live through a refill the
player was held paused for. The `&& !paused` guard is gone in both repositories, which corrects the
table in the 2026-09-19 entry above. Without it the barrier had no answer on desktop: a member seeked
into an unbuffered region and told to wait there reported `Ready` with an empty cache.

### Coverage and what is still owed

`PlaybackStartupWatchdogTest` (+5: the held dead source at the ordinary deadline, the header-and-probe
case at the 35 s one, repeated party seeks under a hold, one millisecond of media buying the
protection back, and proof earned after a hold began). `PartySeekReadinessBarrierTest` (10, new:
staleness, a report that crossed with the command, `paused`-but-starved, the ceiling, members who
cannot be waited for, a degraded plane, and the start barrier's own call unchanged).
`NativePlayerReadinessTest` and `PlayerEngineReadinessAndroidTest` updated for the pause-flag change.

Verified: mobile `:composeApp:testAndroidHostTest` over `watchparty`, `player` and `playback` -
**873 tests, 0 failures**; `:composeApp:compileAndroidMain` green. Desktop `:composeApp:desktopTest`
over the same packages - **905 tests, 0 failures**. Both with `--rerun-tasks` and the results
directory deleted first.

**Owed**: a hardware run for both fixes - the deadlock case (a dead source inside a party must now
fail over) and the seek barrier (the host must not start before the guest can). Neither has been on a
device. The DV7 selection question is open. Away is still not implemented.

## Starvation is the engine's verdict now, not a one-second buffer (2026-09-19)

`6b937f65c`, on `claude/phase-6-convergence-linear`, and published as debug **`.33`**
(`debug-v0.4.13-z1.33`). This is the fix the inspection below pointed at; the inspection's reading of
the defect stands unchanged.

`PlayerPlaybackSnapshot` now carries `engineReadiness` - `Buffering`, `Ready`, `NoSource` or
`Unknown` - and `partyStarvedFor` believes it:

| Engine state | Readiness | Starved |
| --- | --- | --- |
| ExoPlayer `STATE_BUFFERING` | `Buffering` | **yes**, at any buffer level |
| ExoPlayer `STATE_READY` / `STATE_ENDED` | `Ready` | no, at any buffer level |
| ExoPlayer `STATE_IDLE` | `NoSource` | no |
| libmpv `paused-for-cache` | `Buffering` | **yes**, even while `pause` is set |
| libmpv `cache-buffering-state` 0-99 **and not paused** | `Buffering` | **yes** |
| libmpv cache filled, or `cache-buffering-state` standing while paused | `Ready` | no |
| libmpv `seeking` | `Unknown` | falls back to buffer occupancy |
| anything else - iOS today | `Unknown` | falls back to buffer occupancy |

Two exclusions sit in the party rather than in the engines, because both are facts about the party:
a client holding for a barrier or its own corrective seek is never starved, and neither is one with
no duration yet - that one belongs to the start gate, and calling it starved would have every join
hold the party from outside.

**Why the engine and not a bigger constant.** The engine is what decides when playback resumes.
Raising 1000 to 5000 would have matched today's `bufferForPlaybackAfterRebuffer` and drifted from it
the next time the load control is tuned, and it would still have been guessing on libmpv, which sets
no cache timing in this repo at all. `bufferedAheadMs` stays in the peer-status log line (now beside
`engine=<name>/<readiness>`) and stays the rule where nothing better exists, but it no longer
overrules an engine that says it is still buffering.

**What did not change**: the host grace, the hold budget and its ceiling, the transport and its wire
format, Away, and the backend. `starved` is the same boolean on the same field - only how a member
decides its own value moved.

**Coverage.** `PartyStarvationTest` (9, `commonTest`) and `PlayerEngineReadinessAndroidTest` (6,
`androidHostTest`, mapping the Media3 states and the libmpv properties). Buffering at 1200 ms ahead
is starved; engine-ready at 120 ms is not; a host-forced pause over a buffering engine still is; an
ordinary pause is not; a barrier hold never is; `paused-for-cache` is and a recovered cache is not.
The stall-hold feedback-loop regressions in `WatchPartySyncTest` take `starved` as an input and are
unchanged and green.

**Verified**: `:composeApp:testAndroidHostTest --rerun` 2137 tests, 0 failures, 0 skipped (results
directory deleted first); `:androidApp:compileFullDebugKotlin` green; the `debug-release.yml` run for
`.33` green, which is the host suite and `assembleFullDebug` again in CI.

**Not carried to desktop.** `NuvioZDesktop`'s copy of `PlayerWatchPartyEffect.kt` was byte-identical
before this commit and is now behind it, so desktop parties still clear starvation on the 1000 ms
heuristic. Mirroring it also means teaching the desktop native bridge's snapshot to report
readiness - it already reads `paused-for-cache` - or desktop silently keeps the old rule through the
`Unknown` fallback. No desktop build was cut.

## Android black picture: the diagnostic that skipped video, and a dead escape hatch (2026-09-19)

Three Android changes, all on `claude/phase-6-convergence-linear`. None of them is a fix for the
audio-only run itself - that run is still undiagnosed, deliberately. They make the next occurrence
say which of four things it is, and they stop the user being stranded meanwhile.

### 1. `logCurrentTracks` could not answer the question it was being read for

On debug `.32` a clean Matroska remux played audio for ~27 minutes across three attempts with
`onRenderedFirstFrame` firing **zero** times. The logs could not say whether the video track was
supported, selected, or even present, and that was structural rather than bad luck:

```kotlin
C.TRACK_TYPE_VIDEO -> "VIDEO"                                        // label built
...
if (group.type != C.TRACK_TYPE_TEXT && group.type != C.TRACK_TYPE_AUDIO) continue   // then skipped
```

It also described each group by `getFormat(0)` and by the group-level `isSupported`/`isSelected`,
so a multi-track group was reported through one arbitrary member of it.

**Now**: one line per *track*, video included, carrying group index, track index, format id,
sample MIME, codecs, WxH, frame rate, bitrate, rotation, `selected`, `supported` (Media3's strict
answer) and `decodable` (the same question allowing a format above the device's advertised decoder
headroom). `onVideoSizeChanged` logs dimensions, pixel ratio, unapplied rotation and whether a
first frame has arrived; `onRenderedFirstFrame` and the dropped-frame batches are unchanged.

### 2. A black picture is classified from track evidence, never from a timer

`features/playback/VideoPresentation.kt` (pure, in the standalone pure-suite group) takes a census
- video groups, tracks, decodable tracks, selected tracks, selected-and-decodable tracks - and
separates the four causes `STATE_READY + no first frame` collapses into one:

| verdict | meaning | acted on |
| --- | --- | --- |
| `NoVideoTracks` | no video groups at all | no - audio-only content is legitimate |
| `NoSupportedVideoTrack` | groups exist, **nothing decodable** | **yes** - fatal, source fallback |
| `NoSelectedVideoTrack` | decodable track exists, none selected | no - a selection bug, logged |
| `SelectedNotRendering` | decodable and selected, no frame | no - a presentation bug, logged |

Only the codec verdict is fatal (`isFatalVideoPresentation` has one member, and a test pins that).
There is deliberately **no elapsed-time parameter**: a timer cannot tell a dead decoder from a slow
one, and one would have reported "unsupported codec" about whichever cause happened to be slow.

`allowExceedsCapabilities` is true in the census on purpose - Media3's strict answer is false for
any format above a device's rated decoder headroom, which `DefaultTrackSelector` selects anyway and
which usually plays. Counting those out would fire the one fatal verdict on ordinary 4K remuxes.
The strict answer is still printed per track, where it diagnoses rather than decides.

### 3. The loading surface's escape hatch was drawn but wired to a dead lambda

`PlaybackLoadingHost` passes `PlaybackLoadingController.actions` straight through, and in the
automatic modes those actions belong to `entry<StreamRoute>` - which has stopped composing while
the player is on top, so its `giveUpToSourceList` writes flags into saved state nobody reads. This
is the same defect `StreamsRepository.signalManualSourceRequest` documents for the player's own
copy of the button, and the player's copy was fixed while the surface's was not. A start that hung
behind the loading surface therefore offered a way out that did nothing, and Back - which abandons
the play rather than dropping to the list - was the only working exit.

The player now **takes the actions over** while it is on top and signals-and-pops instead, which is
the path that works. It restores the previous registration on disposal, because a failover disposes
the player and re-enters the route, which must get its own escape back untouched. `Choose source
manually` is offered only where a list exists behind the player - the route registered one, or the
launch is an auto-pick whose `StreamRoute` is deliberately retained (`playerMayOfferSourceList`).
Continue Watching, a next episode and a resumed download get Back and nothing else, or
`manualSourceRequestPending` would be left set for whatever played next.

Watch Together is unaffected: nothing here touches transport, readiness or the hold.

### Verification

- Pure suites (`scripts/run-pure-suites.sh`) — all eight groups green; 279 + 121 + 70 + 17 + 29 +
  137 + 63 + 3 tests, 0 failures. Includes the 9 new `VideoPresentationTest` cases and the new
  `playerMayOfferSourceList` case in `StreamRouteSurfaceTest`.
- `:composeApp:testAndroidHostTest` — **2128 tests, 0 failures** (up from 2112).
- `:androidApp:compileFullDebugKotlin` — green.

### What this does *not* establish

- **The audio-only run is still undiagnosed.** No verdict has been observed on hardware yet. The
  next occurrence should print exactly one of `no_video_tracks`, `no_supported_video`,
  `no_selected_video` or `selected_not_rendering`, and until it does, none of the four may be
  asserted.
- The fatal path (`no_supported_video` → error → source fallback) has unit coverage and **no
  hardware run**.
- The 1000 ms starvation recovery threshold was **untouched by the three changes above**, as
  instructed, and has since been replaced by the engine-native signal at the top of this file.
  Inspected first, and the inspection already said it was the wrong number:

  - `PartyStarvedBufferMs` (`PlayerWatchPartyEffect.kt:139`) is `1_000L`.
  - The Android `DefaultLoadControl` is built with
    `setBufferDurationsMs(15_000, 70_000, DEFAULT_BUFFER_FOR_PLAYBACK_MS, 5_000)`, so ExoPlayer's
    own **resume-after-rebuffer** figure is **5000 ms** (and its initial-playback figure is
    Media3's 2500 ms default). Nothing in the app is configured at 1000 ms.
  - So a guest publishes `starved=false` at ~1000 ms of buffer while its own engine will not leave
    `STATE_BUFFERING` until 5000 ms. That is exactly the 1001-1276 ms cluster the hardware run
    produced: the party un-starves roughly four seconds before the player actually resumes.
  - libmpv is configured with `demuxer-max-bytes` only - no `cache-secs`, `demuxer-readahead-secs`
    or `cache-pause-wait` is set, so those run at mpv's defaults and are not pinned by this repo.
    It does, however, already expose and observe two **engine-level** readiness facts that need no
    threshold at all: `paused-for-cache` and `cache-buffering-state` (0-100), both read in
    `readSnapshotNow`.

  The shape of the fix this points at - report the engine's own readiness rather than compare a
  buffer figure to a constant - is what `6b937f65c` implements; see the top of this file. The
  constant survives as the fallback for engines that cannot answer, under the name
  `PartyStarvedFallbackBufferMs`.

## The stall hold released itself, and a party seek looked like startup progress (2026-09-19)

Second S25 handset run, desktop host (`debugmain`, debug **z6.52** / 1.45.52, `716195ff`) and
Android guest (`debug-v0.4.13-z1.31`, `f45aea06c`). The guest never finished starting: it was
kicked back to the source list with "No safe source found", having been the only candidate the
party had. Two independent defects, each sufficient on its own, and they compound.

**Both are fixed** in mobile `c3ef420e7` and desktop `26f96d6b` (same change, cherry-picked; the
ten touched files are byte-identical across the repos).

### 1. A host hold was released by the guest obeying it

From the two logs, to the millisecond:

| time | who | what |
| --- | --- | --- |
| 13:32:34.544 | guest | `peer publish status=buffering` (edge at .344) |
| 13:32:36.141 | host | `peer status from=d3397924 status=buffering transitMs=173` |
| 13:32:43.354 | host | `waiting for d3397924 intent=playing` → `pause src=stall-guard` |
| 13:32:42.612 | guest | `peer publish status=paused` — obeying that pause, still empty |
| 13:32:44.192 | host | `peer status … status=paused` |
| 13:32:44.624 | host | `stalled guests recovered, resuming for=d3397924` |
| 13:32:43.992 | guest | `peer publish status=buffering` — it had never recovered |

The hold lasted **1.27 s**. `GuestBufferingWatch` read `paused` as recovery, per a doc comment
asserting that a starving member says `buffering` instead. **That assertion was false.**
`partyStatusFor` tests `snapshot.isLoading`, which is starvation measured *against an intent to
play*; the host's own pause removes the intent, so a starving player stops looking starved the
moment it is held. The host read its own command coming back as evidence the guest was fine.

The spurious hold also spent the single hold `StallHoldBudget` allowed, so the guest's real
buffering at 13:32:43.992 produced nothing at all and the host played on for **26 s**.

**Fix.** `PartyPeerStatusMessage.starved` carries buffer occupancy - a fact no command can change -
beside the status. `GuestBufferingWatch.observe` normalises a starved `paused` to the stall it is,
at the edge, so such a member both *enters* the stall window and stays in it. A hold now ends on
genuine recovery or on the ceiling, never on obedience.

Two consequences that needed handling, both caught by the new tests rather than by reasoning:

- `WatchPartyStallHoldMaxMs` was reachable only for a member that had *stopped* reporting a stall,
  which was survivable only because of the bug. It is now checked ahead of "still stalling", or one
  guest that never recovers would hold the party for the rest of the film.
- A member released by that ceiling keeps no stall window, or the next `advance` would promote it
  straight back and the party would flap once per poll. A later stall is a new fact, and how often
  a host may act on one remains `StallHoldBudget`'s decision.

Wire-compatible: absent from older senders, where it decodes `false` - exactly what those builds
already do. Both ends of a party need `.32`/`z6.53` for the fix to apply.

### 2. A commanded seek counted as startup progress

```
13:32:56 W PlaybackStartup: abandoning [TB⚡] ComeTorz 2160p: reason=Stalled
  elapsed=43419ms effective=20147ms heldTotal=23272ms progress=12012ms lastAdvance=8086ms
```

The hold-exclusion worked: all 23.3 s of held time was subtracted. What killed the source is that
`progress=12012ms` was reached by the host's pause-align **seek** (4339 → 12012), not by decoding.
The engine reports a seek target immediately, so `PlaybackStartupWatchdog` recorded 12012 ms of
progress no byte had been fetched for. That flipped the play off the patient `bestProgressMs <= 0`
path (35 s) onto `STALL_DEADLINE_MS` (12 s), measured against a position only the host could move.

**Fix.** `seekPartyToExact` - the one choke point for every authoritative move of a party
playhead - publishes its target as `partyAlignedBaselineMs`, the sampler passes it as the
watchdog's baseline, and `observe` rebases `bestProgressMs` into the new baseline's units. The jump
measures zero; real advancement past the target measures normally. Nothing else is touched:
`elapsedMs`, `holdMs` and `lastAdvanceMs` all carry, so a correction resets no deadline, and both
deadlines that survive a rebase are absolute in effective elapsed time - which is what makes
"repeated corrections cannot extend the watchdog" a property rather than an intention.

### Verification

- Mobile `:composeApp:testAndroidHostTest` — **2112 tests, 0 failures** (full suite, `--rerun`,
  results directory deleted first).
- Mobile `:androidApp:compileFullDebugKotlin` — green.
- Desktop `:composeApp:desktopTest` — **2271 tests, 0 failures** (full suite, `--rerun`, results
  directory deleted first). The three known flakes - `WatchedItemsStoreTest`,
  `DesktopDownloadQueueE2ETest`, `NativePlayerControllerTeardownTest` - all passed this run.
- All 14 new tests confirmed present in both result sets, not silently skipped.
- New tests: `aHostHoldDoesNotReleaseItselfWhenTheGuestObeysIt` replays the eight steps above;
  plus a starved `paused` starting a stall, an ordinary user pause not becoming one, a barrier park
  creating none, the ceiling still abandoning a guest that never recovers, and a second genuine
  stall still reaching the budget. Watchdog: party seek counts as zero progress, grants no fresh
  startup, cannot extend the watchdog when repeated, real advancement past the target still counts,
  and held time stays excluded exactly as before. Protocol: `starved` round-trips, an older
  sender decodes as not starved, and an older decoder sees every field it knew unchanged.

### Carried forward, unresolved

- **#2/#4 (frozen frame under running audio) was not exercised by this run** and must not be
  diagnosed from it: ExoPlayer failed the container outright
  (`ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED`, 13:32:16), libmpv took over on a **58.9 GB 4K
  BluRay MPEG-TS remux**, the phone was genuinely starving, and there was exactly one candidate.
  Re-run on a normal-bitrate MP4/MKV with several candidates.
- **#3 measured, and it is worse than the static 3.3 s estimate.** Guest edge → desktop pause was
  **9.01 s**: 200 ms settle, ~1.4 s publish/transport (`transitMs` reports only 173 ms, so ~1.2 s
  is queueing on the publish side and is worth its own look), then **7.21 s** of host-side grace.
  The grace is unchanged, as instructed.
- **#1 considered fixed.** All party and barrier state stayed `speed=1.0` on both sides. The
  `1.1x` in the Android media session is the real engine rate during drift correction, which that
  surface uses deliberately for position extrapolation.
- **Heartbeat silence did not recur** (no desktop poll gap over 8 s). But the desktop log contains
  **zero** lines matching `heartbeat`, so this run does not establish that the new diagnostics can
  fire at all. Confirm that before reading silence as a pass.
- **Risk to watch on the next run.** `starved` is `bufferedPositionMs - positionMs < 1000 ms`. Both
  engines behaved on this run - 1.4-7.2 s ahead when healthy, exactly 0 when frozen - but an engine
  that never reports a buffer ahead of the playhead would read as permanently starved and stall a
  party for up to `WatchPartyStallHoldMaxMs`. The guest's `peer status settled=` line now carries
  `bufferedAheadMs=` so this is measurable rather than assumed.
- **Away is still blocked**, deliberately: it sits on the same readiness model this entry corrects.

## Host-authority incident: root cause, fixes, and the handset findings (2026-09-18)

**Timeline, from `realtime.messages`** (party-row broadcasts carry each host position heartbeat):
the desktop host's heartbeats land every ~5.2 s until **10:31:37.166**, then stop. At 10:31:50.968 the
phone pauses (seq 19). At **10:31:54.969** host moves to the phone (epoch 0→1). The desktop had been
silent for 17.8 s. At 10:32:00.208 the phone's heartbeat marks the desktop disconnected (20 s). At
**10:32:48.938** the desktop's first heartbeat back takes host again (epoch 1→2), because by then the
phone had been silent for more than 15 s. The desktop was silent for **~71 s**.

**Ruled out:** Z-token expiry. `auth.sessions` shows the desktop exchanged once, at 10:22:24, and
not again on recovery. The laptop's Windows System, WLAN, NCSI and DHCP logs show no sleep, power
or connectivity event between 13:28 and 13:37 local. The installed release (2.0.131) writes no
debug log, so why its requests stopped landing for 71 s is still **unknown**.

**Fixed:**

- **Backend** `nuvio-z-backend` `claude/host-authority-grace` (`cc81430`), migration
  `202609180001_host_authority_grace.sql`:
  - Host moves only after **60 s of continuous absence**.
  - An Away host (new nullable `away_since`) is never replaced for being silent.
  - The successor prefers a member who is watching.
  - Explicit leave is still immediate, and a completed transfer is still permanent.
  - Test suite `host_authority_grace.sql`: 25 assertions; 12 of them fail on the old body.
    Backend suite **323/323**.
  - **Deployed 2026-09-18** by the maintainer (`supabase db push --linked`). Read back:
    `202609170002` and `202609180001` recorded, `away_since` present and nullable, both function
    bodies hash-identical to the tested local database, grants still service-role only, the
    heartbeat trigger enabled, and `party_heartbeat`/`party_create` signatures unchanged, so released
    desktop is unaffected.
- **Client, both repos** (mobile `575f27af7`, `313a96910`; desktop `claude/heartbeat-session-renewal`
  off `Dev`):
  - `ZSessionBridge.ensureSession` renews a Z token within 2 min of its expiry. A token that is
    still fresh costs one in-memory comparison and takes no lock.
  - A token in its renewal window never blocks a caller, and a failed renewal is retried after 15 s.
  - The exchange HTTP client is now bounded.
  - The poll heartbeat runs through `runWithZSession`: it makes sure a session exists first, and
    re-exchanges once on a 401.
  - Each heartbeat attempt is capped at 10 s end to end, and a failed one is retried after 2 s.
  - One `poll silent` / `poll recovered` warning pair per silence of 15 s or more, with failure
    class, attempt duration and loop lag.

**Next occurrence of the 71 s gap:** reproduce it on the desktop **debug** build. Its log now names
whether requests failed, timed out, or were never run.

**Handset findings (S25, same run):**

1. **Tiny speeds such as `1.0035x` shown on the speed control: confirmed and fixed.**
   - Cause: drift correction wrote the corrected rate to the engine, and every reader used the
     engine rate.
   - It was also a correctness bug. `startPartyPlayback`, `pausePartyPlayback` and
     `submitPartySeek` stamped that rate on commands as the party's speed, and host ticks and
     presence published it.
   - Fix: every party rate write records the nominal speed alongside it
     (`partyNominalSpeedDuringCorrection`). Controls, the speed sheet, speed gestures, presence,
     commands and ticks all read `nominalPlaybackSpeed`.
   - The lock-screen media session keeps the real engine rate, because it uses it to extrapolate
     position.
2. **Frozen picture under running audio after a resync (#2), and after pause → play (#4): two
   hypotheses, not a diagnosis.**
   - (a) `seekPartyToExact` treats a seek as landed once the engine's position reaches the
     target. ExoPlayer reports the target position immediately, so `play()` can arrive while the
     decoder is still working forward from a keyframe up to ~9 s back.
   - (b) Every barrier and drift correction calls `setPlaybackSpeed` right before `play()`.
   - (b) fits #4, where an aligned pause → play needs no seek; (a) does not.
   - Engine diagnostics added (`NuvioPlayerDiag`: `speed=`, `droppedFrames=` bursts, alongside the
     existing `firstFrame`/`state` lines). One logcat reproduction will separate the two.
     **Not fixed yet.**
3. **Buffering hold ~3 s late: cause measured statically.**
   - Pipeline: snapshot ~250 ms + settle 200 ms + transit ~0.2 s + **`WatchPartyGuestBufferingGraceMs`
     2,500 ms** + stall poll 150 ms ≈ 3.3 s.
   - The grace has two stated reasons:
     - a guest's own corrective hold, now covered by status silence while
       `partyHoldingForBarrier` is set (also in released z6);
     - brief torrent rebuffers.
   - A shorter grace needs one measurement first: how long the post-barrier refill on the S25
     reports `buffering`.
   - The grace runs on the **host**, so for a desktop host only a desktop build changes it.
   - Timing fields added: guest `peer status settled=… afterEdgeMs=`, host `peer status … transitMs=`.

## INCIDENT: host moved to the phone mid-party without anyone leaving (2026-09-18, evidence as captured)

First S25 handset run on `debug-v0.4.13-z1.29` (commit `1f159e76f`). Android (Big Z, profile
`d3397924…`, handle `zokaper`) and desktop (debugmain, `11cee346…`, the installed **release**
2.0.131 from `C:\Program Files\Nuvio Z`, started 10:22:07 UTC). The desktop hosted. Host moved to
the phone with no leave, end, transfer or sign-out.

**Live server capture, read-only, taken 10:35 UTC** (party `31d64d49-c761-47e1-82f8-cab1bb8a0d72`,
created 10:24:05):

- party: `status=paused`, `stage=playing`, `control_mode=collaborative`, **`authority_epoch=2`**,
  `sequence=21`, `host_profile_id=debugmain`, `host_disconnected_at=NULL`,
  `state_updated_at=10:32:54.19`.
- debugmain: `role=host`, `ready`, `connected=true`, `last_seen_at=10:35:36`, `client_location=player`.
- zokaper: `role=participant`, `ready_state=disconnected`, `connected=false`,
  `last_seen_at=10:34:49`, `client_location=lobby`, `left_at=NULL`.
- `watch_party_commands` holds seq 3–19 (10:24:54 → 10:31:50). Every row carries
  `authority_epoch=0`. Seq 20 and 21 have no command rows.

**What that proves:**

1. Authority moved **twice**: desktop → phone (epoch 1), then phone → desktop (epoch 2). The
   only deployed code that bumps `authority_epoch` on a live party is `party_transfer_stale_host`
   (`party_reap_stale` bumps it only when ending a party). Both transfers happened after
   10:31:50, with the last one at or before 10:32:54.
2. The mechanism is `party_transfer_stale_host`. The `watch_party_heartbeat_transfer` trigger runs
   it on **every member's** `last_seen_at` update. It moves host to `party_live_successor` (connected,
   seen within 20 s, earliest joiner) as soon as the host's `last_seen_at` is **more than 15 s** old.
   Nothing gives host back. It returns only if the new host goes stale as well, which explains the
   ping-pong.
3. `last_seen_at` is written only by the `party_heartbeat` RPC (the 5 s poll). Realtime
   presence is not consulted. **Missing three polls is enough to lose host**, even with a healthy
   socket.
4. For epoch 1, the desktop must have gone ≥15 s without a successful heartbeat while the phone kept
   succeeding. For epoch 2, the phone must then have gone ≥15 s stale while the desktop was fresh.
   That points to a shared network outage lasting at least 15 s (both clients on one network),
   with the first client to recover taking host. This is a **hypothesis**: no request log has been
   read yet.

**Latent defect found while tracing, not the cause here:** the poll heartbeat
(`WatchPartyRepository.startPolling`) is deliberately not routed through `call()`, so a 401 from an
expired Z token is never re-exchanged. After the Z JWT expires (about 1 h), an idle host's
heartbeats all fail and it loses host 15 s later. This did not happen here: the desktop's Z token
was minted around 10:22 and was still valid at 10:32.

**Evidence still to collect:** `realtime.messages` for this party's topic (party-row broadcasts give
per-heartbeat timing for both transfers), Supabase edge logs for `party_heartbeat` around
10:31:50–10:33, and the S25's logcat. Desktop evidence is gone: the release build writes no debug log.

**Invariant to restore:** a transient network, Realtime, buffering or lifecycle gap must not
permanently move host while the host is still a member. Fix this before building Away, because Away
deliberately makes a member go quiet.

## Phase 6: Android system transport now goes through the party (2026-09-18)

The media notification, the lock screen, headset and Bluetooth buttons, and the picture-in-picture
play/pause button all moved the Android engine **directly** (`exoPlayer.pause()` and
`view.setPaused(true)`), bypassing the runtime. That produced two defects:

- **In a party**, a lock-screen pause never became a party command. From a host it read as
  "buffering" to every guest. A guest without control could stop their own player, and drift
  correction would then restart it behind their back.
- **Outside a party**, `shouldPlay` never learned about the pause. `ON_START` restores
  `playWhenReady` from it, so a film paused from the notification **started again when the app
  came back to the foreground**.

`PlayerExternalTransport` (`commonMain`, 4 tests) now sends these requests through
`setPlaybackStateQuiet` and the finished-scrub seek, the same events desktop's controls page uses.
So the party's permission check, refusal and barrier apply as they do for an on-screen button. With
no party active the engine is also moved directly, because the runtime reaches the engine only
through recomposition, and nothing recomposes while the app is in the background. PiP **dismissal**
is unchanged: it is still a local pause (see the open decision below).
Android host **2,081/2,081**; pure 695/695.

`/code-review high` over `390bf66c7..HEAD` found two issues, both fixed in the follow-up commit. **(1)** The
transport decided "a party is active" from the controls state, which is only as fresh as the last
frame, while the command path asks the live repository. A party that ended while the phone was
locked left the lock-screen buttons doing nothing. The runtime now decides, through the answer to a
dedicated `externalSetPlaybackState` event. **(2)** The rail, pill and card were drawn inside the
PiP window. They are now hidden in PiP, like the controls. Host suite **2,080/2,080**: the removed
state-based check took one test with it.

**iOS has the same bypass, and it is left unfixed.** `iosApp/Player/NowPlayingController.swift`
calls `owner.pausePlayback()` and its siblings directly. The fix needs the Swift bridge to call back
into Kotlin's `onPlayerControlsEvent`, and without a local iOS compiler that should not be written
blind. **It is an iOS adapter item**: route the remote-command targets through the same
`PlayerExternalTransport` semantics.

### ⚠ Open product decision: what a party member's phone does when it leaves the foreground

The current behaviour is inherited, not designed. On Android the Now Playing session is normally
active, so backgrounding does **not** pause: the film keeps playing (with its audio) under the
media foreground service, and the party carries on. A client whose session is inactive pauses on
`ON_STOP`, and in a party that pause reads as buffering. Dismissing PiP pauses locally. Nothing
marks a backgrounded member as "away". Invites still have **no delivery path while the app is in
the background** (there is no FCM/APNs, as recorded at Stage C). Choosing among "keep playing in
the background", "pause yourself and show as away" and "pause the whole party" changes what every
peer sees, so it needs the maintainer's call rather than an agent's. Physical testing on the
S20+/S25+ should record what actually happens first: screen lock, home button, PiP
dismiss, an incoming call, doze after 10+ minutes, and Wi-Fi↔cellular handover, each with the
host and then a guest backgrounded.

## Phase 6: the mobile in-player Watch Together surface (2026-09-18)

Branch `claude/phase-6-convergence-linear`. **The push blocker recorded below is resolved.** The
convergence was reproduced as the single-parent commit `e606c2290` (parent `3ac11a9b9`), so no
desktop LFS history is reachable; the branch is pushed. iOS CI run `35300592476` (*Compile Kotlin
framework and Xcode app*, on `4d34c1fee`) **passed**. That is buildability evidence only: there is
still no Apple Developer account, and nothing on iOS is physically verified. `390bf66c7` then
implemented exact seek on both Android engines (media3 `SeekParameters.EXACT`; libmpv `hr-seek`)
with three contract tests. The Android host suite was **2,065/2,065** at that point.

### What was missing

Shared Watch Together state reached Android and iOS, but **nothing on mobile drew it inside the
player**. Desktop renders three things on its native HTML controls page, and mobile had no Compose
counterpart for any of them:

- **the party room.** Mobile had no header button and no panel.
- **the status pill's actions.** Mobile drew the pill's text and no buttons, so a host held at the
  start gate had no *Start anyway*, a guest with no source had no *Choose source*, and a stall hold
  had no *Don't wait*.
- **the in-player social card.** `MainAppContent` suppresses its floating prompt on `PlayerRoute`
  because desktop's page draws the card. On mobile, a party invite or friend request that arrived
  mid-playback was invisible until the user left the player.

### What landed

- `MobileWatchTogetherPanel.kt` renders `WatchTogetherBridgeState`. **It uses `PlayerSidePanel`,
  the same right-hand rail as Sources and Episodes, not a dialog.** The mobile player is locked to
  landscape (`SCREEN_ORIENTATION_SENSOR_LANDSCAPE`). The previous session's WIP used a
  `Dialog` sized to 94%×92%, which covered the whole video and opened a second window that
  immersive mode does not govern. The panel covers every bridge state: unshareable, idle (Start),
  starting/connecting, start failed (Try again / Open existing), active host or guest,
  active elsewhere (Open / Leave), and ended (Keep watching / Exit). It also shows the connection
  chip and delayed tooltip, people with Host/You badges and tone-coloured status, and incoming
  (Let in / Decline) and outgoing (Cancel, or Join now / Not now) requests. There are dismissable
  errors, the host's switches, Who can join (Direct / Ask / Off, locked while saving), per-friend
  invites with an Invited state, and a tap-to-copy invite code. End asks for confirmation inline.
- `MobilePartyOverlays.kt` draws the status pill with the bridge's own actions, plus the in-player
  social card (Join / Accept / Decline / Dismiss). They stack at the top centre, so neither can sit
  on the other. The pill stays visible while the player is locked; its buttons do not.
- `PlayerControls` got a Groups header button, labelled with the bridge's `buttonLabel`. It shows
  wherever desktop offers the control, and also whenever the badge is not `none`. So a running
  party, or a request in either direction, always has a way back into the room.
- Every button emits an existing `handlePlayerControlsEvent` command. Each one was traced to its
  handler, and no new event or party state was invented. The action tables are pure functions
  (`mobilePartyStateActions`, `mobileOutgoingRequestActions`, `mobilePartyStatusActions`,
  `mobileSocialNotificationActions`, `mobileWatchTogetherButtonVisible`) with 12 tests in
  `MobileWatchTogetherPanelTest`.

### A shared bug fixed on the way (desktop inherits it on the next merge)

The `socialNotificationAccept` / `Decline` / `Join` / `Dismiss` events acted on *the first unread
notification offering that action*. The card deliberately skips `WatchingNowJoinRequest`, because
those belong to the panel and the pill. So with a join request pending, pressing **Accept on a
friend request's card let the join requester into the party** instead. The card and its handlers
now resolve the same notification through `inPlayerSocialCardNotification` and act on it by id.
This is `commonMain`, so desktop has the same defect today. It was **not** changed in
`nuviozdesktop` (closed for feature work). Carry it across with the next shared merge.

### Verification

- `:androidApp:compileFullDebugKotlin` passes.
- Android host suite **2,077/2,077**, zero failures, errors or skips. That is 2,065 plus exactly the
  12 new tests. ⚠ A first read of the results said 2,127: eight stale XML files from an earlier run
  were still in the results directory. The directory was deleted and the task run again with
  `--rerun`.
- Pure suites **695/695**.
- iOS CI run `35326357624` (a manual dispatch on `a53e0eb30`) **passed**: the Kotlin framework and the Xcode app
  compile with the new common UI. That shows it builds; it is not an iOS verification.
- The new files use only common APIs (FlowRow, `LocalClipboardManager`, and icons already used in
  `commonMain`), with no `java.*` or `android.*` imports. iOS compilation remains CI's gate.
- **Rendered.** An `ImageComposeScene` harness ran nine scenes at 915×412, 800×360, 640×360 and
  1280×800 dp. It ran in a throwaway, detached `nuviozdesktop` worktree, because the mobile repo
  has no desktop target; the worktree was removed afterwards, and desktop `Dev` and the desktop
  branches were untouched. Long names ellipsize, badges fit, the rail leaves the video visible, and
  the pill and card stack cleanly. Some lines broke mid-word in the render ("in st/ep"). That is
  probably the test renderer's text shaping, but **confirm it on a handset**.

### Pending physical checks for this surface

On a handset (S20+/S25+), with desktop as the reference peer:

1. The header button appears, opens and closes the rail, and system Back closes the rail before
   leaving the player.
2. The rail does not break immersive mode.
3. Start a party from the rail.
4. As host: switches, Who can join, invite a friend, copy the invite code, End → confirm.
5. As a guest: Leave.
6. An incoming join request: Let in and Decline, from both the rail and the pill.
7. Your own request: Cancel, then Join now / Not now.
8. The pill's Start anyway / Choose source / Don't wait each do what they say.
9. A party invite arriving mid-playback shows the card, and Join works.
10. Test 9 again with a join request also pending (the fixed bug).
11. The pill stays up while the player is locked, with no buttons.
12. Text wraps at word boundaries.

## Phase 6 Stage B client configuration landed (2026-09-18)

The mobile client now has an explicit, secret-free configuration path for the Nuvio Z Supabase
project (`pzbpghmmordvzcfbayoh`). `NUVIO_Z_SUPABASE_URL` and
`NUVIO_Z_SUPABASE_PUBLISHABLE_KEY` are read from ignored `local.properties` first and the process
environment second; blank configuration leaves the Social/Watch Together runtime unavailable and
never falls back to the official `api.nuvio.tv` client. The repository Actions secret
`NUVIO_LOCAL_PROPERTIES_BASE64` was updated out of band to include the two publishable-client
properties. No credential value was written to Git, and no backend deployment occurred.

`ZSupabaseProvider` installs Auth, PostgREST and Realtime and now explicitly keeps its derived Z
session and PKCE verifier in memory. `ZSessionBridge` remains the only bridge from the official
session. The application exposes an active profile to the Social repositories only while the
profile-scoped Social preference is enabled, so disabled mode cannot begin capability discovery,
session exchange or Realtime startup. `SocialRepository` retains `explicitNulls = false`, matching
the deployed `202609110002` JSON-null contract.

Read-only production checks reached the canonical Z host and returned both Social and Watch Party
capabilities enabled with party contract version 2. A linked schema query confirmed the current
`party_*`, `social_get_state_v2`, `social_publish_presence`, and `social_upsert_profile` RPCs. The
current party client still sends `authority_epoch`, matching production; the legacy compatibility
window is therefore retained rather than removed while older clients remain in circulation.

Verification: configured Android full-debug compilation passes; blank-config and configured-client
tests both pass; the complete Android host suite is **2,063/2,063** with zero failures, errors or
skips; and all pure suites pass (**695 tests**). The increase from the convergence baseline of
2,060 is exactly three new Stage B tests: configured Z-client initialization plus the disabled and
enabled runtime-gate cases.

Remaining verification debt is explicit. A real signed-in handset session is still needed to
exercise official-token exchange, profile/social calls, and an authenticated Realtime channel end
to end. Windows cannot compile the cinterop-backed iOS targets; the iOS workflow is the compiler
gate, and physical iOS behavior remains unverified until Apple signing/device access exists.

The feature branch is committed locally but cannot yet be pushed to GitHub. Although the controlled
merge's final tree contains no LFS pointers, its `desktop/Dev` second-parent history makes 142 old
desktop LFS objects reachable; GitHub rejects the ref because those objects do not exist in the
mobile LFS store. Both the ordinary LFS upload and a refs-only push were rejected. Resolving this
requires an explicit topology choice: retain the true merge locally, or reproduce the exact final
tree as a single-parent convergence commit that does not import desktop history. Until that choice
is made, mobile CI—including the manually dispatched macOS/iOS compiler gate—cannot run on this
branch. No LFS checks were disabled persistently and no missing binary was added to mobile.

## Phase 6 convergence implementation verified and committed (2026-09-18)

The controlled `desktop/Dev` merge is committed as `45ab72994` on
`claude/phase-6-convergence`, with no unresolved index entries and no `desktopMain` import. The
first compile corrected two Stage A classifications:
`AppFeaturePolicy.kt` is a shared contract rather than a whole-file mobile divergence, and
`strings.xml` must converge shared resource keys while preserving mobile-only values additively.
Keeping the old mobile files caused roughly 40 policy errors and 335 unresolved resource errors.

Shared Compose UI had also leaked JVM mouse APIs into `commonMain`. The three affected call sites
now use `PlatformPointerBackNavigation`: desktop retains mouse Back/Forward guarding and hover-wheel
dismissal, while Android/iOS actuals deliberately do nothing because system Back remains handled by
`PlatformBackHandler`. The matching desktop change is isolated on
`claude/phase-6-pointer-seam` as `2b8b8708`; local `Dev` still equals `origin/Dev`.
That branch is pushed. Its Windows CI MSI build passed, which compiles the desktop seam; the Linux
test job stopped earlier in the vendored compose-media-player native `frame_copy_test`
(`player != NULL`), before Kotlin desktop tests, and is unrelated to the pointer-only diff. Local
desktop compilation, all 695 pure tests, and 14 focused player navigation tests pass.

Verification on the committed mobile tree: all pure-suite groups pass (695 tests); Android full
debug compilation passes; the Android host suite reports **2,060/2,060** with zero failures, errors,
or skips; `git lfs fsck` passes; and every current common expect has an Android and iOS actual by
static inspection. The handoff's 2,059 figure was one lower, but no test source changed during the
pointer cleanup and a fresh generated JUnit report contains 2,060 tests. iOS native compilation is
disabled on Windows because of its cinterop targets, so CI/macOS compilation remains required and
no iOS runtime behaviour is claimed verified.

## Phase 6 Stage A closed: the convergence is a merge, not a port (2026-09-17)

Branch `claude/phase-6-stage-a`, commit `a6a78669`. Deliverable:
`Docs/PHASE-6-CONVERGENCE-INVENTORY.md`. **No product code was touched** — Stage A is a measurement
gate. Desktop received one docs commit on its own branch
(`nuviozdesktop` `claude/phase-6-stage-a-verification-record`, `5fd878a6`); `Dev` is untouched.

### The finding that resizes the phase

`nuvio-z` has **35 commits `desktop/Dev` does not contain, and 34 are documentation.** The one code
commit already landed on desktop as `276489e5`. So the 203 desktop-only and 286 differing shared
files are **desktop moving ahead of a static mobile**, not two-way divergence — there are no
competing mobile edits to reconcile against. A trial merge gives **0 conflicts in `composeApp/src`**
(2 total, both docs) and leaves `commonMain`/`commonTest`/`androidMain`/`iosMain` **byte-identical
to `desktop/Dev`**.

Stage A and Stage D are therefore **one mechanical merge**, and the plan's "repo topology — High,
and the real cost" is downgraded. Mobile's stale watchparty trio is overwritten as ordinary
content; "delete, do not reconcile" needs no deletion commit. `nuvio-z` now has `desktop` as a
remote, mirroring desktop's `mobile`.

### The merge is clean, which is exactly what makes it dangerous

Five silent reverts, **none of which git reports as a conflict**:

1. It reverts **all four documented-deliberate divergences** — `SetupHomeStill.kt` included, which
   has broken the setup wizard before.
2. It **deletes** the Android launcher icons, `nuvio-debug.keystore`, `.github/workflows/ios-build.yml`
   (the iOS CI Stage G depends on) and `Docs/UPSTREAM.md`/`PATCH-SURFACE.md`/`VANILLA-BUGS.md` —
   the docs `AGENTS.md` says govern every repo.
3. It imports 324 `desktopMain` files and **141 LFS pointers whose objects are not on mobile's LFS
   remote**. This aborted the first trial merge outright and forecloses the full-tree merge.
4. `samplePositionMs()` and `seekToExact()` arrive as **no-op defaults** (`= null`,
   `= seekTo(...)`) that **no** mobile engine overrides — media3, libmpv and iOS all inherit them.
   Compiles, runs, never converges.
5. ⚠ **Desktop declares no `androidTarget` at all.** Its `androidMain` is dead source no compiler in
   that repo has ever read — and it has already rotted: `c9e47509` ("add NVIDIA RTX VSR support", a
   desktop-only feature) deleted the `platformDisplayMaxHeight` actuals from `Platform.android.kt`
   *and* `Platform.ios.kt`, while `commonMain` still declares the `expect` and calls it. Taking
   desktop's platform source sets wholesale **breaks the Android and iOS builds**, silently.

So "byte-identical to desktop" is the right goal for `commonMain`/`commonTest` and **not** for the
66 `androidMain`/`iosMain` files, which stay a reviewed subset. `Docs/PHASE-6-CONVERGENCE-INVENTORY.md`
§5 is the executable procedure, with assertions rather than eyeballs.

**Standing rule this exposes:** desktop can silently break mobile's platform source sets, because
nothing in its CI compiles them. Every desktop→mobile sync must gate on the *mobile* compile.

### Also corrected

- **`scripts/shared-code-drift.sh`** pointed at `desktop/claude/upstream-doctrine-stage0`, deleted
  long ago, so it exited 2 rather than reporting. Now `desktop/Dev`, and it no longer counts
  whitespace-only drift (498 → **495**, agreeing exactly with an independent measurement).
- **`AGENTS.md` rule 5's CRLF warning does not apply to blob comparison.** `.gitattributes`
  normalizes to LF in the index; across all 495 differing files **not one** differs by line endings
  alone. The 3 phantoms are a trailing blank line. The warning remains true for working-tree diffs.
- **`Z-FEATURES.md` revision 9** — the state sweep revision 8 asked Stage A for. 54 rows move from
  `**branch**` to a new `shipped **DSK**` (desktop's `Dev` tip *is* the `z6` bump, so everything
  before it shipped). Shipping is not verification: rows saying *unverified on hardware* keep saying
  it. Three rows carried the missing-cell defect the Phase 2 audit fixed for **P11**; on **C19** the
  shifted column was one step from recording a web-only fix as a desktop release.
- **`PHASE-4-TWO-CLIENT-VERIFICATION.md`** — its header claimed it "records no manual result", which
  stopped being true when the 2026-09-10 retest was appended below it. Phase 6 planning read the
  blanket `NOT RUN` as "never worked". Added: three-user field use with host transfer through
  `z2`..`z6`, recorded as weaker evidence than the 2026-09-10 run, with every table row still
  `NOT RUN`. Consequence: **desktop is a trusted reference peer** for Android↔desktop testing.

**Stage B (backend repointing) is next.**


## Phase 6 opened and rescoped: Social **+ Watch Together** to mobile (2026-09-17)

**Planning only. No code was touched in any repo.** Deliverables: `ROADMAP.md` (Phase 6 rescoped,
Phase 9 (now Phase 10) TV target set, stale ordering/review-budget text corrected), `Docs/Z-FEATURES.md` revision 8
(Android/iOS/TV targets), and `PLAN-phase-6-social-watch-together-mobile.md` at the workspace root.

⚠ **`ROADMAP.md` and the `PLAN-*.md` files are not under version control** - the workspace root has
no `.git`. Only `Docs/Z-FEATURES.md` and this file are committed. Anyone reading a Phase 6 commit
should not expect to find the roadmap or the plan in its diff.

### The rescope, and what it rests on

Phase 6 was "Social to mobile", with Watch Together deliberately staying desktop-only. It now
carries **both** to Android and iOS. That was not assumed - the load-bearing question was whether
Phase 4 genuinely separated the party architecture from desktop player ownership, and it was checked
against the code:

- **All 35 Watch Together files are in `commonMain`. Zero in `desktopMain`.**
- `features/watchparty` and the party player glue contain **no** `java.*`, `javax.*`, AWT, Swing or
  `System.getProperty` reference at all. `WatchPartyBarrier.kt` is deliberately import-free.
- Party code reaches the player **only** through `PlayerEngineController`, whose `samplePositionMs()`
  and `seekToExact()` exist purely for sync and whose documentation already reasons about Android's
  250ms polling and mpv's keyframe under-shoot.

So the durable model, membership, invites, join requests, Direct/Ask/Off, authority, host transfer,
lifecycle, transport, sync, drift, source descriptors, matching, readiness, recovery and episode
handoff are **reused unchanged**, and the platform work is the player adapter, lifecycle, navigation,
source realization, phone UI and QA.

### Four findings the plan has to absorb

- **The obstacle is repo topology, not architecture.** No shared module - two forks kept in step by
  merge. 690 desktop vs 587 mobile `commonMain` files, **103 desktop-only, 204 shared files already
  differing**, 383 byte-identical. `nuviozdesktop` has `mobile` as a remote; **`nuvio-z` has no
  `desktop` remote** - adding it is Stage A step one. Measure with `scripts/shared-code-drift.sh`.
- **Mobile's party code is a stub to delete.** Three files from 2026-09-01/02 against desktop's 35,
  with no barrier, clock, drift, protocol, transport, coordinator, session state or realizer - and
  it calls the *official* `SupabaseProvider`, which hosts none of the `party_*` RPCs. It cannot ever
  have worked. Delete, do not reconcile.
- **Mobile's `PlayerEngineController` is an older fork** - no `samplePositionMs`, `seekToExact`,
  `trySeekTo` or `releaseBeforeNavigation`, and neither repo's `androidMain`/`iosMain` implements the
  two sync methods. Android carries **two** engines (media3 + `NuvioLibmpvView`), so the mpv seek
  trap applies there too, not only on iOS.
- **Background lifecycle is genuinely new.** Desktop never backgrounds, dozes, loses cellular or
  takes a phone call mid-party. None of its experience transfers.

### Ledger corrections made while doing this

- **S1, S2 and S3 read `yes`/`yes*` on AND/iOS. That was false** - the code is present but points at
  `api.nuvio.tv`, which hosts no `social_*` or `party_*` RPCs, so it has never functioned on a
  handset. Corrected to targets.
- **W10 added.** The built-in Z source setup (AIOStreams + TorBox) shipped on desktop in
  `0.1.23-alpha-z4` **with no ledger row at all**. It is `iOS = **defer**`, to minimise App Store
  review risk - deferred and unresolved, not solved, with no workaround and nothing designed to hide
  functionality from review. It costs iOS nothing architecturally: addons are per-profile and sync
  through the official backend, so iOS inherits a source set configured on Android or desktop.
- Two new legend markers, `**defer**` and `**publish**`, so a *planned* state is expressible without
  corrupting current-state columns. `port`, `defer` and `publish` are all targets; a row becomes
  `yes` only in the commit that makes it true.
- **§12 gained the iOS physical-verification debt entry**, and a correction to the desktop Watch
  Together entry (below).

### Verification ground truth (standing rule, from the maintainer)

Recent desktop builds have had **real three-user party use, host transfer included**, and it held up.
No formal matrix has been walked. So `PHASE-4-TWO-CLIENT-VERIFICATION.md`'s blanket `NOT RUN`
**understates** reality; what is genuinely open is that the untested edges are unknown rather than
known-good. Practical consequence: **desktop is a trusted reference peer** for Android↔desktop
testing. Stage A records what has actually been observed beside the still-unwalked table.

### Decisions

- **Ultra 2 is held for Phase 8 (iOS).** It is the last non-renewable run. The roadmap contained
  contradictory history - an allocation table saying #2 was banked on 2026-09-06, and a prose
  paragraph saying all three were spent by Phase 4. The table and the dated decision win; the prose
  is corrected in place rather than quietly overwritten. Phase 6 uses `/code-review high --fix` per
  stage and `/security-review` on Stage B.
- **Hardware: Galaxy S20+, S25+, desktop.** Android↔Android is not redundant with Android↔desktop -
  two mobile peers is the only pair exercising both ends backgrounding, both on cellular, and two
  doze timers at once.
- **iOS is implemented in Phase 6, and honestly unverified.** No Apple Developer account, so no
  device run. Phase 6 maximizes shared code, compiles in CI, leans on pure tests, and keeps a precise
  **physical-verification debt checklist** for Phase 8 to discharge. Nothing untested is called
  verified, and no iOS row becomes `yes` on the strength of a compile.

### Two risks worth stating outside the plan

- **The Android seek-landing check (Stage E) is the highest-value single test in the phase.** An
  under-shooting `seekToExact` is re-measured as the same gap and **the guest never converges** - it
  presents as "sync is broken" and costs days if it is not caught at the seam.
- **Mobile has no FCM/APNs.** In-app notification state ports without push, but a party invite has
  **no delivery path while the app is backgrounded**. Open product question, to settle in Stage C
  rather than discover in Stage F.

**Nothing in Phase 6 has started. Stage A is next.**

## Desktop is consolidated and closed for feature work; Phase 6 is next (2026-09-16)

**No mobile code was touched.**

Desktop's completed work had split across two branches that both forked from the same commit and
**neither of which contained the other** - the 2,016-vs-1,990 desktop test counts were the symptom.
They are now merged onto one canonical branch, `nuviozdesktop`'s **`claude/desktop-consolidation`**,
and gated there: `compileKotlinDesktop` green, `desktopTest` **2,050 tests / 0 failures** with results
cleared first, all eight pure-suite groups green, backend pgTAP 12 files / 286 tests PASS. Detail and
the merge-conflict reasoning are in `nuviozdesktop/STATUS.md`.

**Desktop feature development through the current roadmap work is complete enough to move on.** What
is included: Phase 5 onboarding, Social + Watch Together stabilization and the UX pass, the later
Direct Join / Next Episode / party-lifecycle fixes, the friend-machine playback fixes, source-language
inference and "Prefer built-in subtitles", and the unified playback-preferences pass. Remaining desktop
issues are **backlog and QA debt, not an active development phase**.

⚠ **Broad physical QA is deferred, and nothing on the consolidated branch has been on hardware.** The
friend's previously reproducible playback failures *did* pass on his dedicated test build, but that
build was `01524bb1` - before the built-in-subtitle work and on the other side of the merge from the
preferences pass. A short checklist covering only the changed seams is at the workspace root
(`HANDOFF-desktop-consolidation.md`).

### What Phase 6 inherits that the earlier entries do not already list

Two feature areas landed on the branch the previous desktop write-ups never saw, so they are new rows
in `Docs/Z-FEATURES.md` (**S15**, **S16**, **P18**) and new porting work for mobile:

- **S15 - the language slot tells the truth or says nothing.** The band printed a release-name claim
  verbatim, and a release name can only ever *confirm* a language, never deny one. English is the
  unmarked case, so English releases showed nothing and the blank read as "no language". Audio evidence
  and subtitle evidence are now split; the title's own language is read **synchronously from already-
  loaded meta** so the band cannot change under the reader; and a production country is never read as a
  language on this path, because this value is displayed.
- **S16 - Prefer built-in subtitles.** Off by default, automatic picks only, nothing fetched or probed
  before open, and post-open verification against mpv's `track-list`. Mobile's player will need its own
  answer to the verification half. **The quality panel deliberately says nothing about subtitles** - a
  chip was built and reverted the same day on hardware evidence; do not re-derive it as missing work.
- **P18 - premature EOF and probing after the player opens.** The preflight probe ran from the app's
  own connection, so an AIOStreams link bound to the *player's* egress IP failed as **Wrong IP** on a
  source that would have played. Mobile shares the probe (P16) and so shares the trap.

## The desktop preference pass changes shared playback rules Phase 6 inherits (2026-09-16)

**No mobile code was touched.** Desktop landed the playback-preferences cleanup on
`claude/social-wt-ux-pass` (ledger: `nuviozdesktop/STATUS.md`, 2026-09-16). Mobile has the same defect,
the same files and the same sentinels, so this is a port rather than a desktop quirk.

**The defect.** `preferredAudioLanguage` ships as the sentinel `device`, and `rankableAudioLanguage`
stripped `device`/`default`/`original` to null before `SourceRanking` saw it. `LanguageStrictness.REQUIRE`
- the shipped default - was therefore **inert for every profile that had never opened the language
dialog**, and "original audio, subtitles in my language" could never influence which file opened.

What a Phase 6 merge must carry, and must not "fix back":

- `features/playback/PlaybackLanguageResolution.kt` is **new, pure and import-free** - copy it. It is the
  only place the sentinels are interpreted for ranking: `device` to the OS locale, `original` to the
  title's own language, everything else that names no language to **no opinion rather than a guess**.
  `rankableAudioLanguage` / `rankableSecondaryAudioLanguage` are deleted.
- `features/playback/PlaybackSelectionContextFactory.kt` is **new** - one builder for every
  `PlaybackSelectionContext`. Three hand-built copies had drifted; the in-player next-episode one set 6
  of 13 fields, so episode 2 was chosen without the ceiling or the language rule episode 1 honoured.
- `SourceRanking` gains `subtitleLanguageBonus`: a separate comparator key below `languageScore`,
  **promoting only**. Source names carry subtitle metadata far less reliably than audio, so a release
  that names nothing must score the same as one that names the wrong thing.
- **`playbackLanguageStrictness` now defaults to `PREFER`, not `REQUIRE`.** Deliberate and paired: the
  sentinel fix makes the setting live for the first time, and shipping it live *and* strict in one change
  would alter what plays for every existing install on a preference none of them stated.
- A one-shot migration keyed on `playback_language_migrated_v1` (synced) writes the resolved device code
  over the sentinel. It must run **before** the first sync import - on desktop it lives in `loadFromDisk`,
  which `ProfileSettingsSync.ensureRepositoriesLoaded()` calls first. The subtitle preference is **not**
  migrated: `none` is a deliberate answer, not an unanswered question.
- `playback_mode_selector_seen` is **deleted** as a preference and kept in `syncKeys` as a tombstone, so
  an older client's payload still clears the orphaned local value. `intro_submit_enabled` was decoded on
  import, never exported and missing from `syncKeys`; it now round-trips.
- Settings IA: one **Language** section holding all four language rows, never greyed on playback mode
  (they drive the player's own track selection, which runs in Classic too). Mobile's Subtitles page keeps
  the appearance rows and a pointer.
- The setup wizard is **revision 8** on desktop with a new `SetupStep.Language` shown in all three mode
  branches. Mobile is still on revision 6; adopting the step means adopting 7 and 8 together.
## The stabilization pass's second hardware run changed shared rules Phase 6 inherits (2026-09-15)

**No mobile code was touched.** Desktop fixed six hardware defects on `claude/phase-5-onboarding`
(ledger: workspace-root `PLAN-social-watch-together-stabilization.md`, Stage 16). The platform-neutral
parts a Phase 6 merge must carry, and must not "fix back":

- `PartyContentSwitch.kt` - `ownsNextEpisodeChoice` is read against the party's **title**, not
  `matchesPlayback`; a guest behind the host mid-transition does not own its next episode. And
  `decidePartyContentHandoff` takes the host's in-flight publish latch, or the host is pulled back to
  the episode it just left.
- The guest content handoff realizes from the **episode** streams catalogue it requested
  (`partyEpisodeCatalogueFor`), never from the sources panel's.
- `PartyTermination.kt` - a guest is **never** sent "ended": `party_close_ended` stamps every member
  `left_at`, so every member RPC afterwards raises `party_membership_required`. Confirm through
  `party_get_active` and conclude locally. `observePartySnapshot` owns the terminal transition.
- `WatchPartyLobbyExit.kt` - the lobby is on the back stack exactly as long as its party; a system
  back (Android Back, desktop Escape) asks to leave, never pops.
- `WatchingNowJoin.kt` - nothing on the backend tells a requester it was accepted or a host that a
  direct join promoted its playback; both are discovered through `party_get_active`.
- `playerOpeningPresentation` - a next episode draws the show logo like a first launch.
- `PlayerEpisodeModeRouter` changed for **desktop only**: Streamlined auto-picks within its
  preferences in the player. Mobile Streamlined still opens the quality sheet.

## A desktop stabilization pass changed what Phase 6 inherits (2026-09-11)

**No mobile code was touched.** Desktop ran a **Desktop Social + Watch Together Stabilization Pass**
- a named pre-Phase-6 release gate, **not** a numbered phase; Phases 6-9 are unchanged. Ledger:
workspace-root `PLAN-social-watch-together-stabilization.md`. Stages 0-11 are code complete on
`claude/phase-5-onboarding`; the physical matrix is **not** run and the pass is **not closed**.

⚠ **One backend change is already deployed and Phase 6 depends on it.**
`202609110002_json_null_is_an_absent_payload.sql` makes `sanitize_source_descriptor_v2`,
`sanitize_party_track_intent` and `sanitize_party_content` treat an explicit JSON `null` exactly as
they treat an absent key. **Mobile would have hit this the moment it was repointed at the Z
backend**: kotlinx defaults `explicitNulls` to true, and a nullable field serialized as an explicit
null was aborting `social_publish_presence` outright - which is why Watching Now showed nobody on
desktop for three days. Desktop also fixed it at its encoder (`explicitNulls = false` on
`SocialRepository`'s Json); **mobile should do the same rather than rely on the backend alone.**

What Phase 6 inherits beyond the Phase 5 list below, all of it platform-neutral:

- `features/watchparty/PartyContentSwitch.kt` - the host-only next-episode content change,
  `decidePartyContentHandoff`, and `ownsNextEpisodeChoice` (guests get no countdown).
- `features/watchparty/PartyLaunchArtwork.kt` - local artwork hydration, because the party wire
  carries identity and not presentation. **Do not widen the wire to ship artwork URLs.**
- `features/social/SocialCards.kt` - `SocialActivityCard` and `SocialWatchingNowCard` over shared
  primitives. ⚠ **Do not reuse `TitlePresentationCard` for social content**; that is the mistake
  this file exists to undo, and a phone has even less room to spare for it.
- The `PlaybackModeRouter` rule that a party host's source choice is routed by the *host's* mode,
  with no party-specific input on `PlaybackRouteInputs`.

⚠ Watch Together itself remains **desktop-only**; mobile still points at `api.nuvio.tv`.

## Desktop Phase 5 changed the shared setup model — mobile is now behind (2026-09-10)

**No mobile code was touched, deliberately.** Desktop's `claude/phase-5-onboarding` rebuilt the
setup wizard as revision 7, and `features/setup/SetupWizardSteps.kt` — until now byte-identical
across both repositories — has diverged. Mirroring it here on its own **breaks this build**: this
repo's `SetupWizardScreen.kt` and `SetupDiagram.kt` reference `SetupStep.Cards`, `Home` and
`Details` in nine places, and revision 7 deletes all three. Reconciling means porting the wizard
body, which is Phase 6 work rather than a merge.

What Phase 6 can take wholesale, all of it import-free or platform-neutral:

- `features/setup/SetupWizardSteps.kt` **entire** — the nine-step model, `SetupWizardPlan`,
  `PlaybackSetupVariant` + `playbackSetupVariant` (the playback branch rule), `SocialIdentityProbe`
  + `resolveSocialFeaturesEnabled` (the social migration rule), and `SETUP_WIZARD_REVISION = 7`.
- `features/social/SocialFeaturePreferences{Repository,Storage}` — the app-level social preference.
  ⚠ Its own repository with its own `ProfileSettingsSync` payload, **not** a field on
  `PlayerSettingsStorage`; the android and ios `actual`s are already written on the desktop branch.
- `SocialFeatureGate`, `SocialFeatureShutdown`, `SocialIdentityBody`, `coerceAvailableTab`.

What needs a phone design rather than a port: the wizard body and the Settings social page.

Still identical and to be left alone: `SetupModeStoryboard.kt`, `SetupSampleTitle.kt`.
Still divergent by design: `SetupHomeStill.kt` — its header forbids `cp`.

⚠ **Roadmap renumbering.** Onboarding took the Phase 5 slot on 2026-09-10, so "Social to mobile" is
**Phase 6** now. Anything in this repo or in the handoffs that says "Phase 5 repointing" means
Phase 6.

## Active work

| | |
| --- | --- |
| Active branch | `codex/watch-together-architecture` in both KMP repositories. |
| Current work | Watch Together deterministic architecture. Stage 4 is `DONE`; Stages 5 and 6 are at automated checkpoints and Stage 7's deletions are begun. Stages 2, 3, 5 and 6 remain open only for recorded physical gates, Stage 7 on the full physical matrix, and the Stage 5 migration awaits `supabase db push`. Persistent ledger: workspace-root `PLAN-watch-together-architecture.md`. |
| Verified | Desktop `7365d45`: compile passes, focused Stage 2 tests 32/32, and mandatory full `desktopTest` 1,687/1,687. Debug-tools MSI is packaged; physical Stage 2 timing and recovery evidence is not run. |
| Constraint | Do not start Stage 3 until Stage 2 proves p95 command delivery below 500 ms/no sample above 1 s, local directive below 50 ms, truthful degradation/recovery, and per-member labels on two clients. Faster durable polling remains out of scope. |
| Join invariant | Joining an existing party always exits any active player through Phase 2F and launches a fresh party attachment/`PlayerRoute`; only explicit creation around current playback may promote in place. |

Stage 7 begins at desktop `5ba9858b` with the deletions that are provably safe. `WatchPartyUiState`
no longer caches `connection` or `connectionBannerMessage`: both were copies of projector output that
made the repository a second presentation authority, and the banner field had no reader at all. The
Stage 1 shadow comparison against the legacy snapshot is gone, having had no reader since the
switchover. Four further Stage 7 targets were checked and need nothing: location publishing is
already intent-driven rather than disposal-driven, and Stages 3, 4 and 5 removed the destructive
lobby flow, the repository launch latch and the duplicate host claim. v2 contract removal is
deliberately not started - mobile still calls the v2 party RPCs, so it waits on the Phase 5
repointing. Stage 7's exit is the full physical matrix and remains open.

Stage 6 desktop implementation `f98adb69` makes an active party source switch in-route. A member
picking from the player's own sources panel moves the whole party, gated on matching content, on
permission - host always, guest only while collaborative - and on the pick not being the source the
party is already on; the advance names the generation it expects, so simultaneous picks produce one
advance and one rejection, and a local latch prevents a retry advancing it twice. Every other member
adopts it in place: the player loads its own catalogue, runs the Stage 4 strict matcher over it and
hands off with the same `switchToSource` an in-player pick uses, with the old source playing
throughout and route, controller and HWND untouched. A member who cannot realize the new pick reports
`choosing_fallback` and keeps playing what they have - no silent generation rollback, and no retry
against a catalogue that has already answered. The player's party identity key now carries the whole
authority tuple rather than party and content generation alone, and an active player spends the
automatic-launch claim for the authority it is playing. Focused party/player tests 289/289 and
desktop compilation pass; the two-client switch gate is physical and outstanding.

Stage 5 pairs desktop `ca8677a4` with backend `b681c45` and is deliberately the minimum the Stage
1-4 client evidence proved necessary. The party state broadcast now carries `authority_epoch`, which
a transfer bumps alongside the sequence - without it a client installed the new host under the epoch
that transfer replaced and then rejected every command that host sent. The member broadcast fires on
`client_location`, the one member field the presentation reads that nothing announced, while a bare
`last_seen_at` write stays silent. Liveness has one owner per question: 15 seconds is host-transfer
grace only, a member is offline at 20 in both the heartbeat and the reaper, and a party is abandoned
at 60. Host transfer has a single implementation - `party_transfer_stale_host`, restricted to live
members - and the client's duplicate grace-and-claim race is deleted; `party_claim_or_transfer_host`
survives as a delegating RPC because mobile still calls it. On the client, broadcast application is
now a pure typed function that treats an authority advance as an invalidation. pgTAP 165/165 on a
fresh local database, focused desktop tests 280/280, desktop compilation green. **The migration is
committed but not deployed:** `supabase db push` against `pzbpghmmordvzcfbayoh` is the maintainer's
to run, and both directions are compatible so client and backend may land in either order.

Stage 4 desktop implementation `3940ddb0` moves party source realization out of navigation and into
a process-scoped `PartySourceRealizer` keyed on `(partyId, contentGeneration, sourceGeneration,
descriptor)`. It owns the work states, the one-shot automatic-launch claim, and the sensitive
resolved `PlayerLaunch`, of which only an opaque realization ID is ever exposed; every entry point
is rejected unless it names the current authority, so work that completes after a source change can
neither report into nor resolve for the party as it now is. The repository launch latch, the
party-launch retention methods on `PlayerLaunchStore`, and the composition-local strict-match rule
are all removed - matching and the settle gate are now pure functions that need no composition to
exercise. Readiness is published from realizer transitions rather than from route lifecycle, so the
matching and resolving window the host's wait gate reads is finally reported. Realization is dropped
on generation advance, leave, end, profile change and account wipe; returning from the player to the
lobby reuses the retained realization without a `StreamRoute` and cannot re-arm the automatic launch.
Focused party/player tests 270/270, the mandatory Stage 4 full `desktopTest` gate 1,708/1,708 with
zero failures, and desktop compilation pass. Stage 4 has no physical gate of its own.

Stage 3 desktop architecture is now at an automated checkpoint: the active player owns Party Room
open/closed state, Back/Escape closes it before player exit, the destructive active-player lobby
command is gone, and a typed Kotlin view state drives native participants, health/sync, content,
invitations, settings, lifecycle, and recovery UI. Existing-party joins use an explicit
`OpenPrePlaybackLobby` outcome and never promote the current player. Focused tests, JavaScript
syntax validation, and desktop compilation pass; physical UI/controller/HWND verification remains.

The pending desktop Stage 2 stabilization checkpoint fixes the physical-test auth/Realtime race
without changing mobile code: rejected Z sessions are replaced atomically without publishing an
intermediate unauthenticated state; only HTTP 401 triggers re-exchange; platform auth auto-setup is
disabled; Realtime close/send cancellation is lifecycle-safe; and player removal no longer mutates
Swing visibility after Compose has disposed its `SkiaLayer`. Focused auth/transport/airspace tests
and desktop compilation pass. The physical two-client sync/leave gate remains outstanding.

Stage 2 desktop implementation commit `7365d45` moves authenticated private-channel lifecycle,
reconnect, protocol collectors, acknowledged broadcast sends, generation invalidation, and live
health reporting into the Realtime transport. Accepted local directives now precede both
asynchronous Realtime send and asynchronous durable persistence. Fresh peer telemetry is projected
per member on every client while only the host consumes it for the unchanged wait-for-everyone
hold logic. A pure presentation projector now supplies shared connection banners, fresh host state,
and participant labels to the lobby and native player surface; global durable party status is no
longer used as a participant engine proxy. Desktop handoff commit `a5aba1a0` records the full
verification and MSI hash. Backend authorization fix `67d4ced` was already deployed and its live
migration history repaired; no backend work was repeated in this checkpoint.

Stage 1 introduces domain-only durable/live seams and a serialized process-scoped session reducer,
with attachment loss distinct from lobby entry and a shadow comparison against the legacy
repository snapshot. Health now separates API reachability, polling/heartbeat, Realtime channel
lifecycle, send outcomes, peer freshness, and clock freshness; subscription/send success alone does
not claim live delivery. Durable heartbeat moved out of player composition into the process-scoped
poll and uses only fresh exact-generation player telemetry. Existing backend RPC/broadcast
contracts, generation validation, fallback cadence, and wait behavior are unchanged; no backend
deployment occurred. Detailed implementation and verification evidence is in the desktop handoff.
Desktop implementation and handoff commit: `2a05e116`.

Stage 0 instrumentation is implemented on the desktop branch: privacy-safe debug traces cover
T0–T4, Realtime send outcomes, channel instances, durable poll/broadcast arrival, independent
observed transport facts, clock/tick freshness, and guest hold transitions. Desktop compilation
passes; focused Watch Together/player-launch tests pass 96/96; the preceding complete instrumentation
revision passed the full desktop suite 1,674/1,674. Physical two-client evidence remains **NOT RUN**,
so Stage 0 remains active and behavioral work is blocked by design. See desktop
`WATCH-TOGETHER-STAGE0-TRACE.md` for the exact matrix.

The Gradle-managed JetBrains JDK completed release-style packaging with debug tools enabled. The
physical-test artifact is
`nuviozdesktop/composeApp/build/compose/release-msis/Nuvio-Z-Windows-x64-0.1.22-alpha-z1.msi`
(258,631,455 bytes; SHA-256
`133AEEA118C756CC326DD4EC33CA85B7F84A1C7513DED44476176DBC92E63F25`). All three generated and
published MSI copies are byte-identical. This verifies packaging only; Stage 0 remains blocked on
the physical run.

A partial two-client run on one physical Windows machine now reproduces the reported delay. Five
pauses, four resumes, and three seeks show every host T2 broadcast returning success while the guest
receives zero timing-plane commands, clocks, or ticks despite both clients reporting
`realtime=subscribed`. The guest instead follows durable state after 1,045–6,097 ms (3,560 ms median
across 11 observed user sequences); one short pause is coalesced before guest observation. This
attributes the symptom to absent peer live delivery plus durable fallback, but does not yet establish
why the private channel delivers nothing. Seven more seeks and the controlled Realtime
interruption/recovery segment remain outstanding, so Stage 0 remains active and Stage 1 remains
blocked. Detailed evidence is in desktop `WATCH-TOGETHER-STAGE0-TRACE.md`.

The maintainer explicitly accepted the attribution and closed Stage 0 without the remaining five
ordinary seeks or controlled interruption/recovery segment; those cases are **SKIPPED**, not passed.
Stage 1 is now `IN_PROGRESS`. The absent private-channel delivery remains unsolved and Stage 1/2
must diagnose and correct the live transport/health architecture, not hide it with faster polling.

## Phase 4 follow-up hardening: lifecycle resilience, truthful presence & UI fidelity (2026-09-08)

Completed an ironclad hardening pass for Watch Together covering disconnects, app exits, stale parties, reconnects, lobby/player transitions, truthful presence, and remaining Phase 4 UI issues:

1. **Friends Recently Watched Presentation Fidelity:**
   - Unified `TitlePresentationCard` with Continue Watching presentation modes: `Card` (landscape artwork with dark gradient overlay, top-right duration badge, bottom-left title/episode metadata, bottom progress bar), `Wide` (horizontal split card with fixed-width artwork strip and structured metadata block), and `Poster` (vertical 2:3 poster card with title block below).
   - In `HomeSocialSections.kt`, wrapped `SocialHomeRow` in `BoxWithConstraints` to dynamically evaluate layout style and card metrics (`continueWatchingLandscapeCardMetrics`), eliminating fixed 310.dp sizing and matching Continue Watching styling across all viewports.
2. **Notification Card Differentiation & Metadata Projection:**
   - Social notifications now render with contextual headers ("Watch Together", "Friend Request") and distinct social icons (`Icons.Filled.People`), dropping the misleading playback-resume header/icon.
   - Fixed backend `social_get_state_v2` and `SocialNotifications.kt` to project complete `content_summary` (`content_id`, `content_type`, `video_id`, `title`, `poster`, `release_year`, etc.), ensuring Watch Together invitation/join prompts display the target media's artwork and title.
   - Progress bar is suppressed on notification prompts (`showProgress = false`).
3. **Truthful Disconnect & Offline Presence:**
   - Expanded member status model (`DerivedMemberStatus` & `PartyReadyTone`: Ready, Working, Paused, Buffering, Reconnecting, Failed, Offline) across lobby tiles, player pills, and CEF HTML controls.
   - Reconnecting or disconnected members are honestly reported as "Reconnecting..." or "Offline" rather than claiming "Ready" or "Playing Together".
   - Local playback continues uninterrupted during network outages while honest offline banners and member statuses reflect actual connection state.
   - Reconnect heartbeat and epoch recovery restore live membership without duplicate entries.
4. **Stale Party & Content Guarding:**
   - Added content-identity guard in `resolveWatchPartyEntry`: entering a watch party for a specific target content verifies whether any held or active party matches the exact content; mismatched parties are automatically departed/closed first.
   - Backend migration `202609080002_party_lifecycle_and_notification_hardening.sql` deployed and recorded on Supabase project `pzbpghmmordvzcfbayoh`: provides `party_set_client_location` (updates `last_seen_at` and presence), automated stale reap (`party_reap_stale`), and snake_case `content_summary` projection in `social_get_state_v2`.
5. **Verification & Artifacts:**
   - Backend pgTAP tests pass: 153/153 tests green across all 6 test files (`stage14_lifecycle_hardening.sql` included).
   - Pure test suites pass: 495/495 tests green across all 8 groups.
   - Desktop test suite passes: 1,674/1,674 tests green in `:composeApp:desktopTest` with zero failures, errors, or skips.
   - Release-style debug-tools MSI packaged: `nuviozdesktop/composeApp/build/compose/release-msis/Nuvio-Z-Windows-x64-0.1.22-alpha-z1.msi` (258,619,167 bytes; SHA-256 `935F0A239BA845AE714B50BF7F056B519A716028BB3E85B293FE792CDA29D937`).
   - All physical verification scenarios in `PHASE-4-TWO-CLIENT-VERIFICATION.md` remain marked **NOT RUN** for physical maintainer validation; Phase 4 is not complete.

## Phase 4 Stage 14 desktop lifecycle correction ready for physical retest (2026-09-08)

The desktop PlayerRoute/lobby failure was a client lifecycle conflation, not a backend-contract defect. Player disposal downgraded durable readiness to `resolving`, while lobby Start invoked `party_begin_source_selection` again; that correctly advanced `source_generation`, cleared the selected descriptor, and reset members to `waiting_for_host`, but was wrong for a route-only detach/reattach. Desktop commit `25e8508b` now preserves party/content/source authority across lobby transitions, reuses the exact process-local resolved launch when valid, locally rematches the same authoritative descriptor when needed, rejects delayed older snapshots, serializes member location/readiness mutations, and prevents party resolution from entering the ordinary source-list surface. Real content/source generations still invalidate local realization and staged picks.

Desktop verification passes: pure suites 495/495, focused lifecycle/player/navigation/surface tests, full desktop tests 1,672/1,672, and desktop compilation. Replacement debug-tools MSI: `nuviozdesktop/composeApp/build/compose/release-msis/Nuvio-Z-Windows-x64-0.1.22-alpha-z1.msi` (258,590,495 bytes; SHA-256 `67C32A059D7866A21B478AC46A5FD346CA551825F46BD794B506DA5D744796D6`). The native bridge was unchanged and reused. No backend code/schema was changed or deployed. Stage 14 remains pending maintainer physical retest and is not marked PASS; Phase 4 remains incomplete.

## Phase 4 Stage 14 live source-selection hotfix (2026-09-08)

The first physical two-client run exposed a backend contract bug: desktop's repository serializer legitimately emitted nullable `info_hash` and `file_index` properties as JSON `null`, but `sanitize_source_descriptor_v2` treated the presence of the `file_index` key as a supplied integer and raised `invalid_file_index` for a normal non-torrent source. Additive migration `202609080001_accept_null_party_file_index.sql` now treats explicit JSON null like an omitted unknown index while retaining rejection of negative indices and real indices without an info hash. It is deployed and recorded only on Nuvio Z project `pzbpghmmordvzcfbayoh`; live behavioral probes pass.

Desktop production code and the Stage 14 MSI are unchanged. Focused descriptor/source tests pass, pure suites pass 484/484, and the reset-backed backend suite passes 142/142. The physical two-client source-selection scenario remains pending maintainer retest and is not marked PASS.

## Phase 4 desktop: automated gate green; watched matrix pending (2026-09-08)

Desktop Stages 1-13 are implemented in `nuviozdesktop`. Stage 12 now uses the shared title presentation on both Home and Social surfaces and retires `SocialActivityChip`. Verification passes: native controls 7/7, pure suites 481/481, desktop compilation, targeted player/navigation/social/watchparty tests, and full desktop tests 1,647/1,647 with zero failures/errors/skips. A release-style debug-tools MSI with a freshly rebuilt Windows native player bridge was built (252,670,144 bytes; SHA-256 `9083BFE6B7A2C1C579475635CE532612EF1CD1CCA27C4475DB8C568BF1B7A4B9`). Backend pgTAP passes 130/130 after the reconciliation migration was updated to preserve `party_member_broadcast_update` across the live `source_match` type conversion (`nuvio-z-backend` commit `3ddc6eb`).

The two scoped Phase 4 migrations, `202609030003` and `202609040001`, are deployed and recorded on Nuvio Z Supabase project `pzbpghmmordvzcfbayoh`. Live catalog verification confirms the four new enums and labels, `watch_join_requests`, all Phase 4 columns, both partial unique indexes, the checked-in RPC signatures, lifecycle/Realtime helpers, and the Realtime validator policy. `get_social_capabilities()` reports contract version 2 while preserving `social_enabled=true` and `watch_party_enabled=true`; live sanitizer probes reject URI-, URL-, header-, and credential-bearing source descriptors. No client scenario was run during deployment.

Phase 4 is **not complete**: the exact two-client physical matrix is prepared in `nuviozdesktop/PHASE-4-TWO-CLIENT-VERIFICATION.md` with every result marked `NOT RUN`. `ROADMAP.md` and feature-completion docs remain unchanged until that real matrix passes.

## Phase 2 follow-up: Seamless desktop player handoff (2026-09-07)

Watched desktop MSI update: Maintainer watched verification has been completed and Phase 2F is **COMPLETE / ACCEPTED (2026-09-07)**. Confirmed working in real use: mixed HDR/DV presentation (`HDR10/DV`), clean source/play to loading, 1dp startup-airspace gate preventing white-screen occlusion, real-first-frame promotion (`hasFirstFrame`) eliminating pre-frame flash, canonical failover ranking integrity, and one-press Escape directly popping to previous screen without returning to stale loading or white/black flashing. Full detail is in `nuviozdesktop/STATUS.md`.

**Accepted Presentation Limitation:**
- Desktop transitions involving the heavyweight native AWT/Win32 player (`NativePlayerHost` HWND) are now functionally clean and substantially smoother, but player <-> Compose transitions are not true crossfades.
- Loading -> player and player -> previous screen can still feel like controlled cuts rather than fully blended fades due to heavyweight HWND/AWT airspace dominance.
- The existing smooth loading -> cancel/details fade remains intact.
- Recorded as an accepted presentation limitation for Phase 2F, not an open blocker. No further presentation or native-airspace work is scheduled.

Desktop-only follow-up in repository `nuviozdesktop` on branch `claude/phase-2-desktop-handoff`:
- **Part A (Source → Player Startup & Airspace Gating):** Elevated existing Phase 2 loading surface across Classic, Streamlined, and Instant modes so it renders immediately upon candidate selection (before route change or debrid link resolution), persisting through automatic failovers without attempt 2 reload stutter. Added Win32 native airspace gating: `NativePlayerHost` HWND is kept concealed (`isVisible = false`) across source resolution, player initialization, and retries (attempt N -> N+1) without occluding Compose, with `SwingPanel` size-gated (`requiredSize(1.dp)` while unpromoted) to prevent the internal `SwingInteropViewGroup` (`JPanel`) from clearing Skia or occluding Compose in white, and is promoted (`promoteNativeSurface` -> `fillMaxSize()`) only when the first real video frame is decoded (`PlaybackHandover.hasFirstFrame`).
- **Part B (Player → Previous Screen Exit & EDT Probe):** Instrumented timestamped diagnostics (`T0`–`T4`). Concealed native surface synchronously on Swing EDT at `T0` inside `releaseBeforeNavigation`, ensuring `T3` (0 ms) occurs before `T1` (pop) and `T2` (previous destination paint at ~16 ms), completely eliminating the ~1.5s `#0D0D0D` dark gray frame on exit while teardown proceeds in background thread (`T4`). Eliminated ~891 ms Swing EDT stall by offloading the Windows PowerShell network probe to a background daemon executor.
- **Part C (Player → Previous Destination Direct Exit):** Solved exit loading loop by bypassing the transient failover-retained `StreamRoute` via atomic backstack pruning (`NuvioNavigator.popPlayerExit`), smoothly popping directly to the preceding destination (`DetailRoute`) in one action without recomposing `StreamRoute`, opening new loading tokens, or reloading sources, while strictly preserving `StreamRoute` retention for automatic failovers and manual source selection.
- **Final Verified State (Phase 2F COMPLETE / ACCEPTED):**
  - *Startup Handoff:* 1dp `SwingPanel`/native-airspace gate verified working; source → loading is visually smooth with heavyweight native player concealed underneath until first real frame.
  - *Native Airspace:* AWT/Win32 HWND occludes Compose; fullscreen hidden `SwingPanel` causes white screen via Skia hole-punching. 1dp parking until first real decoded frame is the proven working architecture.
  - *Player Exit:* Requires only one Escape, skipping transient `StreamRoute`. Fatal error and manual source selection retention preserved. Black gap and white flash eliminated.
  - *Mixed HDR/DV:* Shared parsing already retained both capabilities internally; shared UI formatter now emits composite labels (`HDR10/DV` or `HDR/DV`) with regression test coverage.
  - *Verification & Artifacts:* Pure test suites green (460 desktop, 409 mobile); mobile Android host tests passed (1,398/1,398); desktop unit tests passed clean (`NativePlayerAirspaceGateTest`, `NativePlayerControllerTeardownTest`, `PlayerExitNavigationTest`, `PlayerExitOrderingTest`). Release-style debug Windows MSI: `composeApp/build/compose/release-msis/Nuvio-Z-Windows-x64-0.1.22-alpha-z1.msi` (258,298,898 bytes). Maintainer watched verification passed. Phase 2F closed.

## Phase 2 manual-verification finding: Startup watchdog evidence-of-life deadline (2026-09-06)

Branch `claude/phase-2-playback`.

Following Phase 2 manual/diagnostic verification of playback failover, resolved false-positive timeouts where healthy-but-slow sources were prematurely abandoned at 20s despite showing credible evidence of life (parsed container duration, HTTP probe response, demuxer buffer):

1. **Two-Tier Startup Deadline (`PlaybackStartupWatchdog.kt`):**
   - Retained `NO_PROGRESS_DEADLINE_MS = 20_000L` for completely dead sources with no evidence of life.
   - Added `EVIDENCE_OF_LIFE_DEADLINE_MS = 35_000L` (`SLOW_STARTUP_DEADLINE_MS`) for slow-starting sources that have demonstrated credible evidence of life but have not yet advanced playback position.
   - Preserved `STALL_DEADLINE_MS = 12_000L` and `MAX_STARTUP_MS = 60_000L`.
2. **Evidence-of-Life Signals (`PlaybackStartupWatchdog.kt`, `PlayerScreenRuntimeEffects.kt`):**
   - Candidate handoff or URL existence alone explicitly does not constitute evidence of life.
   - Evidence of life is credited when `durationMs > 0L`, `bufferedPositionMs > 0L`, `progressMs > 0L`, or `hasExternalEvidenceOfLife` (successful HTTP probe `PlaybackProbeVerdict.Pass`).
   - Sticky state in `PlaybackStartupWatchdog.State`: once credible life is established, the 35s deadline protects the startup until first position advance or 35s timeout.
   - Added diagnostic logging for evidence-of-life transitions and watchdog abandon events.
3. **Regression Tests (`PlaybackStartupWatchdogTest.kt`):**
   - Dead sources abandoned at 20s.
   - Slow-but-alive sources with duration or probe evidence not abandoned at 20s.
   - Slow-but-alive sources starting between 22–30s succeed without false failover.
   - Sources with evidence of life that fail to advance by 35s properly abandon.
   - Stall deadline (12s) preserved after initial progress.
   - Strict deadline hierarchy enforced: `STALL_DEADLINE_MS < NO_PROGRESS_DEADLINE_MS < EVIDENCE_OF_LIFE_DEADLINE_MS < MAX_STARTUP_MS`.
4. **Verification:**
   - Pure test suites and mobile tests passed clean (`:androidApp:testFullDebugUnitTest`).

## Phase 2 manual-verification finding: 8K AI upscale & CAM/TS ranking and presentation (2026-09-06)

Branch `claude/phase-2-playback`.

Following Phase 2 manual/watched playback verification, corrected the selector and presentation logic for AI-upscaled releases (particularly nominal 8K streams) and theatrical captures (CAM/TS):

1. **AI Upscale Classification (`ReleaseTags.kt`, `SourceFacts.kt`):**
   - Added conservative `isAiUpscaled` detection for release title tokens (`AI Upscale`, `AI-Upscaled`, `AI Enhanced`, `AI Remastered`, `Topaz`, `Upscaled`, etc.).
   - Exposed on `SourceFacts` and pure-suite neighbour stubs.
2. **Display Capability Propagation (`Platform.kt`, `Platform.android.kt`, `Platform.ios.kt`):**
   - Added `platformDisplayMaxHeight()` to detect device display height (e.g. 1080/2160) and passed through `PlaybackSelectionContext` into `SourceRankingPreferences`.
3. **Automatic Ranking (`SourceRanking.kt`):**
   - `resolutionTier`: When display max height is below 8K (< 4320p), 8K and 4K fold into the same resolution tier (tier 5). On displays >= 8K, 8K native retains tier 6.
   - `mediaScore`: Added `AI_UPSCALE_PENALTY` (-8) and `CAM_TS_PENALTY` (-20).
   - Both Instant and Best Available inherit the model; proper 4K releases now comfortably beat nominal 8K AI upscales on 4K-or-lower displays.
4. **CAM/TS Demotion and Restrained Treatment:**
   - CAM/TS releases assigned `THEATRICAL_CAPTURE_TIER = -1`, ensuring any standard release (even SD) wins over CAM/TS, while preserving selectability if CAM is the sole available source.
5. **Restrained UI Presentation (`PlaybackQualitySheet.kt`):**
   - Added `AI Upscale` chip with restrained danger styling (`tokens.colors.danger` at 12% alpha bg, 35% hairline border) without interfering with HDR/DV/Atmos feature chips.
   - Set CAM/TS provenance text to restrained danger color without adding duplicate badges.
6. **Verification & Packages:**
   - Passed regression test Cases A through G (`SourceRankingTest.kt`), `ReleaseTagsTest.kt`, and `PlaybackQualityOptionsTest.kt`.
   - Pure test suites (402 tests) passed clean outside Gradle.
   - `:composeApp:testAndroidHostTest` passed clean (107 tests).
   - Packaged Android full debug APK: `androidApp/build/outputs/apk/full/debug/androidApp-full-debug.apk` (151,080,900 bytes).

Branch `claude/phase-2-playback`.

### UltraReview #1 remediation
All six review findings from UltraReview #1 are integrated on mobile, alongside the mobile-specific back-press lifecycle fix:
1. **Finding 1 (P2P auto-play failover):** Propagated `autoPickedWithFailureChain` for P2P auto-play in `StreamDestination`, kept `StreamRoute` on back stack during active failure chain, updated `lastHandedOffLabel`, and reset `autoPickFailure`.
2. **Finding 2 (P2P external subtitles):** Propagated `stream.externalSubtitles` into `buildP2pPlayerLaunch` so P2P retains external subtitles into `PlayerLaunch`.
3. **Finding 3 (Manual choice routing):** Routed choose-manually paths in quality sheet and uncached stream dialog through canonical `giveUpToSourceList` to preserve provenance and surface rules.
4. **Finding 4 (Loading escape clock guard):** Added token guard to `PlaybackLoadingSessions.tick` so superseded session escape clock coroutines cannot contaminate subsequent sessions.
5. **Finding 5 (Pure stream label fallback):** Removed `runBlocking` and Compose resource lookup from `StreamModels.kt`, providing pure stream label fallback and passing localized strings at Compose call sites.
6. **Finding 6 (Canonical P2P sentinel helper):** Extracted canonical `p2pSentinelUrl` helper to `StreamModels.kt` and eliminated duplicate definitions.
7. **Mobile Back-Press Lifecycle Fix:** Moved `autoPlayStream` null check in `StreamDestination` down into the retry branch so user back presses with spent/null `autoPlayStream` properly abandon auto-play and navigate out to details instead of being silently dropped.

### Product decision: P7 deleted
**P7 (auto source-swap / automatic downshift)** will not ship and is completely removed:
- Detector (`AutoDownshiftDetector.kt`), candidate builder (`AutoDownshiftCandidates`), and 334-line test suite removed.
- Diagnostic swap log (`SwapDiagnosticsLog.kt`, `SwapDiagnosticsLogTest.kt`) and HUD forced-swap controls removed.
- Setting keys (`playback_auto_downshift`), storage actuals, repository state, and settings page UI removed; leftover descriptions cleaned up.
- **Normal ranked-candidate failover remains completely intact**: automatic candidate failover across Classic/Streamlined/Instant, P2P failure chains, fatal playback error handling, manual fallback, and dead-source reporting are all preserved.

### Verification status
- Non-device verification (pure test suites: 408 passed, Android compilation, testAndroidHostTest: 107 passed, testFullDebugUnitTest passed) passes clean.
- **Manual verification passed on packaged builds** (2026-09-06) following the two-tier startup watchdog evidence-of-life fix. Exit gate passed; Phase 2 closed.

## Ultra 1 review record (2026-09-05)

Branch `claude/phase-2-playback`, open as [nuvio-z#1](https://github.com/Zokaper/nuvio-z/pull/1)
against `claude/upstream-sync-0.4.13` - 73 files, +6,110/−1,790. ⚠ **Not `main`**, which does not
carry the upstream sync; based there the PR would bundle 104 commits of it.

`ROADMAP.md` puts Ultra 1 on whichever repo holds the more divergent mode router, and the answer
was measured rather than argued: `PlaybackModeRouter.kt`, `PlaybackModeModels.kt`,
`PlaybackSourceSelector.kt`, `PlaybackQualityOptions.kt` and `StreamRouteSurface.kt` are
**byte-identical** to `nuviozdesktop`, and no file in `features/playback/` is unique to either
repo. All divergence is in `StreamDestination.kt` - 132 differing lines, 86 desktop-only against
46 mobile-only. So the shared logic is covered by the desktop run, and this repo's companion is a
`/code-review high` aimed at that 46-line delta and the Android-specific surfaces around it.

⚠ **The `high` draws on the weekly limit**, so it can wait for the ultra's findings - anything it
turns up in shared code applies here unchanged, and running the two together would spend the
weekly budget re-reading code that is byte-identical to what the ultra already read.

## Back was taken, then answered with another play (2026-09-05)

Branch `claude/phase-2-playback`. Reported as "pressing Escape mid-loading or mid-player is
jank - I had to spam it a few times to get out", plus a second report that sounded unrelated:
after escaping an Instant play, switching to Classic and returning to the same title started
the source Instant had picked. One bug, both faces.

**Escape was working. The app was restarting the source behind it.** From the z1.44 debug log:

```
22:03:54.697  PlayerControls action=Back   pos=360902        <- the Escape
22:03:55.116  loading surface token=2 closed (visibleMs=19229)
22:03:56.934  StreamsRepo Found 1 addons  (same title)
22:03:56.938  StreamsRepo Fetching streams ...               <- catalogue request starts
22:03:57.195  loading surface token=3 opened                 <- 257 ms later, already playing
22:03:57.326  attach requested ... initialPositionMs=361499
22:03:58.006  probe total=47595678623 host=store-071...      <- same file as token=2
22:03:58.578  PlayerControls action=Back   pos=0             <- the second Escape
```

⚠ **That fetch never logs a `Got ... streams` line - it was cancelled.** So the source that
relaunched came entirely from state held in `StreamsRepository`, with no catalogue in hand, and
it re-attached at 361499 ms against the 360902 ms the user had just exited at. Every press was
answered by a fresh play of the thing being escaped, which is what "spam it a few times" was.

### What was wrong

On the pop back from the player, two effects in `StreamDestination` wake on the same
`autoPlayStream`: the retry effect, which decides the user left and exits, and the auto-play
effect, which starts whatever is armed. **Whichever ran first decided what happened.**
`userAbandonedPlayback` already existed for exactly this distinction and its own KDoc said
"Read only by the stall backstop" - which was the fault, because the effect that *starts
playback* never consulted it.

The second face is `consumeAutoPlay`, which **retires** the chain into `retiredAutoPlayStream`
rather than dropping it. That is right for a source dying after the first frame and wrong for a
back press: it left the retained chain for `failOverAfterPlaybackStarted` and the live one for
`carriedAutoPlayChain`, which hands a chain back to the next load of the same request token.

### The fix

- `StreamsRepository.abandonAutoPlay()` - drops the live chain, the retired chain, and the
  pending retry signal. Deliberately not `consumeAutoPlay`; the difference is the bug.
- The auto-play effect returns early on `userAbandonedPlayback`. ⚠ Ordering two effects is not
  a fix - the abandon is a fact, and a fact outranks a race.
- `leaveToDetails()` abandons the chain and cancels the in-flight fetch, so "takes you back"
  and "stops what is running" are one action rather than two halves with one written.
- The route's `onDispose` does the same for exits the route does not own - the window closing,
  a deep link - keeping the hand-off exemption that lets the surface outlive the route.
- ⚠ **On this repo that `onDispose` had to be written, not extended: it did not exist.** The
  "or the user leaves" arm was added to `nuviozdesktop` in `0dc5776d` and never ported, so
  backing out of a loading play here left the chain armed *and* the loading session running
  above `NavDisplay` - the stuck-behind-the-loading-screen fault desktop had already closed.
  Both are closed here now.

**Verified:** `AutoPlayFailoverTest` passes on both repos - 14 tests, 0 failures - including two
new cases: an abandon leaves nothing for either mechanism, and an abandoned chain is not carried
into the next load of the same title. ⚠ The existing `a reload for the same video keeps a
re-armed chain` still passes, so the legitimate carry is intact and only the abandoned case is
cut.

**Not** verified: not yet watched on a packaged build. The effect race and the route teardown
are precisely what a hot run cannot exercise; z1.45 / mobile build 28 are cut for this.

Desktop source-to-player jank investigation continues on `claude/phase-2-playback`.
The native bridge now builds locally; a fresh run confirmed the loading scale is clamped to 1
by the controls JSON writer. See `nuviozdesktop/STATUS.md` for measurements and verification.

| | |
| --- | --- |
| Active branch | `codex/phase-3-downloads` in both KMP repositories, cut from mobile `main` and desktop `Dev` after Phase 2 merged. Phase 3 implements reliable downloads with lazy source resolution. |
| Version in the files | mobile **`0.4.13-z1`** and desktop **`0.1.22-alpha-z1`**, both with release serial **127**. |
| Released | bridge `0.5.0-beta+126`, published in both KMP repositories on 2026-08-24 |
| Next version | mobile has adopted `0.4.13-z1`. Desktop adopts `<vanilla>-z1` when its own sync to `0.1.22-alpha` lands. Note that the debug channel carries no serial, so a debug install on `0.5.0-beta.25` will not be offered a `0.4.13-z1` debug build - it needs one manual sideload. |
| Verified | the Z backend is deployed and live: 8 migrations applied to `pzbpghmmordvzcfbayoh`, `get_social_capabilities()` now returns both flags **true** - `202609010009_enable_social.sql` enabled them, and the desktop client renders the invite-code field and the Watch Together action, which it only does when `watchPartyEnabled` is set, so the earlier "both flags false" reading in this table predates that migration - direct table reads return 401, the `z-session` function is deployed and rejects every unauthenticated path correctly, and 61 pgTAP assertions pass on matching Postgres 17. Both standalone suites pass (290 tests each); focused Android host and desktop Gradle runs compile the real source sets and pass all 16 next-episode tests. Desktop Watch Together propagation measured about 225 ms in a real two-client session; the buffering-race follow-up compiles and all 1,318 desktop tests pass. Mobile CI `33327792025`, repaired desktop CI `33328140034`, mobile debug publish `33328752860` and desktop debug publish `33615211655` all pass. For the sync rework: `scripts/run-pure-suites.sh` passes all six groups (131, 64, 49, 17, 29, 42) with the new group 6 compiling the shipped sync sources and no stubs, and desktop CI `33627311248` passes the full `:composeApp:desktopTest` run and the Windows MSI build. For the UI rebuild: 1,360/1,360 desktop tests pass locally, and the social tab and the party lobby were both driven in the running app over Compose Hot Reload - the lobby across three live stage transitions. |
| **Not** verified | **Nothing in the Watch Together sync rework has run against a live party.** It compiles and both suites pass, and that is all: the party clock, the tick, the barriers and the wait-for-everyone policy have never had two machines on them. The matrix is cold start; pause and resume ten times, measuring the spread; seek ten times; a real host rebuffer; a real guest rebuffer with the toggle on and off; host migration; the socket killed mid-film; and a `debug-v0.5.0-beta.36` client against a `.35` one, which must degrade to the old five-second behaviour rather than break. Carried forward from `debug-v0.5.0-beta.35` and still open independently of the rework: every host transport action must bump `sequence`, offline Leave/End must permit a new party immediately, and the corrected next-episode transition and the desktop HTML button still need a device/install pass. Mobile is still not wired to the Z backend and has none of this; manual iOS verification remains outstanding. From the UI rebuild: the **in-player Watch Together panel has never been seen** - reaching it needs playback, and its CSS and JS are desktop resources that a Compose reload does not pick up, so it wants a deliberate restart. Nor has any **multi-member lobby state**: a one-person party cannot produce a green `ready` tile, a red `failed` tile with its error text, the alternate-source chip, or the dimming of a disconnected member, and a still cannot judge the resolving ring's animation. All of those fall out of the two-desktop matrix. |
| Next work | Build/install Phase 2 and run its watched playback matrix before release; then run the two-desktop Watch Together matrix against the current debug line with the playback HUD on. Port Watch Together to mobile only after that passes and after mobile reaches `ZSupabaseProvider`/`ZSessionBridge`; stable `0.5.0-beta+126` remains untouched. |
| Debug channel | desktop `debug-v0.5.0-beta.36` carries the sync rework, published 2026-09-02 from `claude/watch-together-sync-7ceki1`; `debug-v0.5.0-beta.35` from `f0aef43f` is the build the current sync report came from. Mobile `debug-v0.5.0-beta.25` was published 2026-08-30. Stale pre-sync desktop `debug-v0.4.14-beta.18` and mobile `debug-v0.4.14-beta.25` are superseded. |

> **The history moved.** Everything before 2026-08-24 is in [`Docs/STATUS-ARCHIVE.md`](Docs/STATUS-ARCHIVE.md) -
> 48 sections, kept whole and in order. This file is the live handoff only: the
> state table above, the work since the last release, and what is still open below.

## Phase 2 closing polish (2026-09-05)

Branch `claude/phase-2-playback`. Three closing polish designs address presentation feedback on the surfaces built in Phase 2, preparing the branch for Ultra 1 review:

1. **Streamlined Quality Columns (wide branch):** The wide-window branch of `PlaybackQualitySheet` (`isWide`, ≥768 dp — on this repo, large tablets in landscape) leads with Best available as a full-width strip — release, `Size`, `Needs` and the connection meter — and lays the alternatives out as **one column per resolution**, each column stacking only the bands that title actually has. ⚠ **Nothing scrolls, and that is the design.** `VideoResolution` has six members and `optionsForBucket` emits at most four bands each, so the offer is bounded and fits the width. Panel max width went 920 → 1200 dp (`wideDialogMaxWidth`). A matching skeleton renders on the same footprint before the figures settle.

   This replaced a quality *table* taken on the same day, which was watched on a desktop debug hot run and found to be a spreadsheet: a 480 dp cap slicing its last row mid-glyph with no scrollbar, a `RELEASE` column identical for two adjacent rows with ~270 dp of dead air beside it, a `FIT` column of five visually identical meters, and `Best available` printing `—` for a size the row beneath it printed in full.

   ⚠ **A collapsed bucket gets the class it would have been.** `Variant.SINGLE` carries no band
   - banding needs two sized sources to compare - and the row used to read "Only option", which
   told the reader nothing about what they would get. `PlaybackQualityOptions.bandFor` derives
   the class from the row's own bitrate against the same absolute boundaries, so a lone 8K
   release at 41 Mb/s reads `Mid (Max)`: a Mid-class file, and the best 8K this title has. The
   one row that keeps a fallback label is a release nobody reported a size for - there is no
   bitrate to band by, and handing an unmeasurable file a class is exactly what banding on sized
   sources alone exists to prevent.

   **What a cell says, and in what order.** Band name, then dynamic range and audio as outlined
   marks, then size and needs, then rip type and host on the last line in muted small caps. That
   order is the fix for "there isn't much differentiating between the cells": down a column
   `BLURAY` repeats four times and `DV / Atmos 7.1` does not, so the old order led with the
   repeating part. `describeProvenance` splits the rip type and host back out of
   `describeRelease`, which had folded the dynamic range into a sentence, so nothing is printed
   twice. `SDR` is drawn (via `PlaybackLoadingFacts.dynamicRangeSlot`, the same earned default
   the loading band uses) but **muted**, never accented - an empty mark row reads as a fact that
   failed to load, and an accented `SDR` spends the panel's one emphasis on the ordinary case.
   Cells sit on `surfaceCard`: `surface`, `surfaceElevated` and `surfaceDialog` are the same
   colour in this theme, so the first attempt tinted the panel over itself and drew nothing.
   The cell Best available resolves to is outlined rather than restated
   (`PlaybackQualityOptions.sourceKey`) - it is routinely the very row beneath the hero, and two
   identical offers side by side read as two files.

   **`High (Max)`.** A resolution whose releases all fall under its Max boundary offers no Max row, so its top row reads "High" — and a lone "High" reads as a middling pick rather than as this title's ceiling at that resolution. `PlaybackQualityOptions.isTopBandBelowMax` marks it and the cell appends the Max word. ⚠ The band word itself is **never** rewritten: the bands are absolute, and relabelling one would be exactly the catalogue-relative naming `Variant` exists to end. `Variant.SINGLE` is excluded — a collapsed bucket has no bands to top — and reads "Only option" instead.
2. **Fixed 5-Slot Loading Metadata Rail:** The loading band across Compose (`PlaybackLoadingScreen`) and desktop JCEF/HTML (`controls.html`, `controls.css`, `controls.js`) now renders a fixed five-slot spec strip: Resolution, Audio/Subs, Range, Audio, and Size. Absent metadata displays an honest em-dash (`—`) rather than phantom guesses; dynamic range safely falls back to `SDR`; the "Choose source manually" escape hatch resides in a reserved 36 dp row above the progress line so its appearance at 5 seconds never shifts the layout under the reader.
3. **Seamless Entrance Motion:** Pop and dip artifacts entering playback are resolved via `PlaybackEntranceMotion` (260 ms coordinated curve: color-alpha scrim, logo, and band arrival) and a desktop navigator fade-through on `entry<StreamRoute>` (220 ms in with 90 ms delay + 90 ms out).

**Verified:** `scripts/run-pure-suites.sh` passes, including the new `PlaybackQualityOptionsTest`
coverage for `bandFor`, `isTopBandBelowMax` and `sourceKey`. The same code passes
`:composeApp:desktopTest` on `nuviozdesktop`, where `PlaybackSourceSelectorTest` also runs.

**Not** verified: ⚠ **the columns panel has never been run on this repo at all** - not on a
device, not on an emulator. It is shared code ported from `nuviozdesktop`, where the only run
against it was a hot run that cannot reach a first frame, so neither repo has watched it. On
mobile the wide branch is reachable only on a large tablet in landscape; handsets keep the card
grid and are unaffected by everything above. A debug APK is what this needs.

**Deliberately NOT changed:**
- **Phone Card Grid:** The narrow branch of `PlaybackQualitySheet` (<768 dp) retains its proven touch-card layout and bottom sheet mechanics for phones and small tablets.
- **`entry<PlayerRoute>` No-Transition Rule:** Retains `EnterTransition.None`. Because `PlaybackLoadingHost` draws the identical loading surface across the entire route crossing at `zIndex(18f)`, adding any transition here would create a redundant crossfade between two identical frames.
- **Connection Figure Latch:** The bandwidth measurement figure and verdict remain latched upon initial determination; late background probes never cause figures or column alignments to jump under the reader.

## Phase 2 Playback: the hand-off made seamless, and a source that is actually there (2026-09-05)

Branch `claude/phase-2-playback`, continuing the work below. Three agents have now worked this
branch; **the previous round was left entirely uncommitted** - 18 modified files on desktop and 11
on mobile, with nothing written down anywhere. It is committed now, split by concern: `72029b43`
(the twelve code-review findings) and `ef5e209d` (the desktop native loading band). See the rule
about this added to the new parent `AGENTS.md`.

### What was reported

1. Choosing a source produced a UI stutter, then a black screen, then the loading screen popping
   in. The previous round shortened it but could not remove it.
2. *The Secret Woman*, 4K High: attempt 1 never produced a frame and cost 20 s; attempt 2 played
   the debrid provider's "being prepared" slate and the chain stopped there, satisfied. The
   loading screen also visibly **reloaded** to say "Attempt 2".

### Why the hand-off was not seamless

The pixels were already shared - Phase 2 made both sides render one `PlaybackLoadingState`. **The
lifetime was not.** A route entry stops composing when it is not on top and is re-created by a pop,
so the surface was destroyed and rebuilt at every hand-off and every failover. On desktop that
window contained four further faults, in this order:

| # | What | Where |
| --- | --- | --- |
| 1 | `entry<StreamRoute>` fades out over 160 ms while `entry<PlayerRoute>` had **no desktop spec** and fell through to `NavDisplay`'s much longer default - two crossfades running against each other | `MainAppContent.kt` |
| 2 | the player's root was `Color.Black` under a loading screen painted on `#0D0D0D` | `PlayerEngine.desktop.kt` |
| 3 | the AWT canvas filled `Color.BLACK` and, being heavyweight, painted over every Compose layer the instant the `SwingPanel` was promoted | `NativePlayerHost.kt` |
| 4 | the JCEF overlay then faded its artwork in over 260/520/620 ms - a re-entrance of a screen already at rest | `controls.css` |

**The fix is one move: the surface is owned above the navigator.** `PlaybackLoadingController` holds
one session; `PlaybackLoadingHost` draws it as a sibling of `NavDisplay` at `zIndex(18f)`. The
navigation now happens *underneath* a screen that never stops drawing, so there is nothing left to
animate or re-enter - and a failover becomes a state change, which is what "it should just say
attempt 2 of 3" asks for. `entry<PlayerRoute>` is given an explicit `EnterTransition.None` on
desktop (an `emptyMap()` is not "no animation"), the native canvas and the JCEF overlay are painted
the app's own background, and the JCEF artwork intro is gone.

Motion is now exactly two beats, both defined in `PlaybackLoadingMotion`: a 220 ms entrance when the
source list is replaced (backdrop first, band on an 80 ms stagger) and a 300 ms exit into the first
frame. **Everything between them is zero-duration by construction.**

### Why a placeholder played

`%APPDATA%\Nuvio Z\logs\nuvio-debug-20260905-005434.log`:

```
00:55:02.905  attach created  length=3092   <- [TB(bolt)] MediaFusion 2160p, marked cached
00:55:22.614  abandoning ...: reason=NeverStarted elapsed=20240ms duration=0ms engine=Unknown
00:55:24.418  attach created  length=1395
00:55:31.613  updateControls  pos=10160 duration=120960   <- 2:01, for a feature film
```

**Cache detection was not the fault, and mostly already worked.** `parseDebridCacheMarker` read the
cached marker correctly. Two other things were true:

- `PlaybackSourceSelector.isDebridBacked` did not recognise AIOStreams. It hands back a plain
  `https://` link to its own proxy, so a candidate through it had no `debridService`, no
  `clientResolve` and was not an `isDirectDebridStream` - `isUncachedDebrid` therefore never
  applied and an **unknown** cache state was auto-played. `isAioStreams` is now on that list.
- Nothing ever checked what the URL actually *returned*. A stale cached marker was
  indistinguishable from a true one, and nothing logged the response to a URL handed to the
  engine - which is why attempt 1's twenty seconds are, in that log, unexplainable after the fact.

So: **one `Range: bytes=0-1` before any frame is attached** (`PlaybackSourceProbe`). Status, content
type, and the served total against the release's claim. A rejected source never opens the player, so
the chain steps with nothing on screen changing but the attempt number. Every unknown passes, and a
failed or timed-out probe passes - it must never block a working play. `PlaybackDurationPlausibility`
is the backstop for what the probe cannot judge, and is deliberately conservative: both a
fifth-of-expected ratio **and** an absolute duration under ten minutes.

### Also fixed

- `PlaybackAttemptLog`'s give-up line read `streamsUiState.autoPlayStream` *after* the chain had
  moved on, so it printed `addon=unknown cached=unknown` on exactly the lines that needed them.
  It reads `lastHandedOffFacts` now.
- The stall backstop logged `uncover=dead_end_backstop` six seconds after the user pressed Back -
  a false entry in the one log that exists to explain why the source list appeared.
- The loading surface's exit is gated on a **decoded frame** (`videoWidth`/`videoHeight`, or real
  advancing playback), not on `isLoading` going false, which the engine drops before it has decoded
  anything. `firstFrameReached` is a second flag rather than a redefinition of
  `initialLoadCompleted`, which the seek, subtitle and watchdog paths all read and mean the weaker
  thing by.

### Verified

| | |
| --- | --- |
| Pure suites, desktop | **417** (from 397) |
| Pure suites, mobile | **365** (from 345) |
| `:composeApp:compileKotlinDesktop` | clean |
| `:androidApp:compileFullDebugKotlin` | clean |
| `NativePlayerControlsPageTest` | passes |
| **Watched run** | **not done - still the exit gate** |

New pure files, both wired into `scripts/run-pure-suites.sh`: `PlaybackLoadingSession.kt` (group 1,
it reads `SourceFacts`) and `PlaybackSourceProbe.kt` (group 2).
`scripts/pure-suite-stubs/Neighbours.kt` gained `SourceFacts.isAioStreams` - the stub had drifted
again, and per the script's own doctrine a failing compile is the alarm and the stub gets fixed.

### Still open

- **Nothing here has been watched.** The whole point is a transition, and a transition cannot be
  verified by a test or a compiler. It needs a debug MSI - Compose Hot Reload cannot attach the
  native player bridge, so the player route opens to an empty surface that looks exactly like the
  bug being fixed.
- **The remaining desktop hand-over gap is now measurable but has not been measured.** `controls.js`
  reports `didPaintOpening` and `NativePlayerController` logs `afterAttachMs=`. Read that figure on
  the first real run before deciding whether anything more is needed there; WebView2 is already
  warmed at process start, so there may be nothing left to win.
- The probe adds one round trip to every automatic play. It runs under a loading screen that is
  already up, so it should be invisible - but it is a real cost and worth watching on a slow
  connection.
- Mobile still has no debug build on the post-sync base.

## Phase 2 Playback: implementation complete, watched exit gate open (2026-09-04)

Branch `claude/phase-2-playback`, cut from the Phase 1 sync branch - **not** from trunk, which is
362 commits behind. Full handoff: `../HANDOFF-phase-2-playback.md`.

**Stages 0-4 and 6 are complete in both repos.** The code review and automated verification pass
are complete. Stage 5's installed playback matrix remains the release exit gate; Compose Hot
Reload cannot exercise the native player bridge on this machine.

### The finding that matters most

**The `0.1.22-alpha` sync silently disabled desktop's whole playback recovery path.** The App.kt
dissolution recorded above moved `MainAppContent`'s `onFatalPlaybackError`/`onPlaybackStarted`
handler nowhere: `PlayerDestination` stopped passing them, while `PlayerScreen` still declared
both. Nothing was deleted, everything compiled, and the deletion check the sync brief mandates
could not see it - a lambda simply stopped being passed.

Three things were dead in production until this phase:

- `PlaybackStartupWatchdog` arms only when `onFatalPlaybackError != null`, so **it never ran**;
- the post-playback-started failover chain never advanced;
- `consumeFailoverRetry()` always answered false, so every return from the player read as a back
  press.

`nuvio-z` kept its copy, which is exactly why the loading loop was reported on desktop only.
**Worth a rule for the next sync: a lambda that stops being passed is invisible to both the
conflict list and the deletion sweep.** Grep the callers of anything the dissolution moved.

### What landed

- **One loading surface** from chosen source to first frame, rendered by both the route overlay
  and the player's opening overlay from one state object. Three loading surfaces and four
  indeterminate motions became one.
- **Every duration-derived position bounded** through pure `PlaybackPosition`. The watchdog's
  baseline ignored the fraction-only resume path, so a dead source could be declared Started -
  bugs 1 and 2 shared that root.
- **`AddonStreamGroup.error` stops being discarded**, in the list and as the failure reason.
- **Content-identity gate**, auto modes only, a partition rather than a filter.
- **All 13 ways into the source list named and logged**, with `hasSilentUncover` making a
  reasonless uncover a failing test.
- **The route audit is closed**: download launches cannot enter auto playback, P2P consent no
  longer destroys an untried failure chain, rejected external-player launches advance or uncover
  honestly, and process restoration cannot preserve a phantom in-flight debrid resolve.
- **P7 automatic source-swap was deleted**, including its setting/storage/sync key, detector,
  candidates, forced-swap HUD controls and swap log. It had been held since `0.4.9`, had never run
  on a device, and Phase 2 confirmed that null direct URLs discarded every unresolved alternative.
  Passive network measurement and manual in-player source switching remain.

### Verified, and not

Suites green: pure 389 desktop / 337 mobile; Android host 1,312; desktop 1,518. All runs have zero
failures, errors or skips. Desktop compiled the native bridge and real desktop source set; its one
reported configuration-cache problem is the existing non-serializable bridge `Exec` task, and
Gradle discarded that cache entry after the successful run.

⚠ **Nothing here has been exercised against real playback.** Hot reload cannot reach a first
frame on this machine - the native bridge fails to attach (`java.desktop does not "opens
java.awt"`), so the player route opens to an empty surface that looks exactly like a hang. That
is a second, separate reason for the debug-MSI rule already recorded below. The watched matrix is
still the exit gate: Classic manual selection, Streamlined selection, Instant failover, P2P
consent/decline, external-player reject, debrid resolution, next episode, and back navigation.

## Mobile is synced to vanilla 0.4.13 (2026-09-04)

Phase 1 of `ROADMAP.md`, on `nuvio-z` branch `claude/upstream-sync-0.4.13`, merged in `bacb3a23`.
90 commits of vanilla, a 27-file conflict surface, 11 files actually in conflict.

The work was not the conflicts. Upstream dissolved `App.kt` into a 98-line shell plus 13 new
files, and our copy carried 1,639 lines of Z changes across 44 commits, so there was no "keep
ours": the new files merged in cleanly as additions and their declarations collided with the
monolith. Z's hunks were routed into `MainAppContent.kt`, `StreamDestination.kt` and the six
destination files, then read by hand.

**Five pieces of Z code went missing with no conflict marker.** Four were found by the compiler.
The fifth was not: `AddonSubtitleStartupPolicy.kt` and its 40-test suite were deleted outright
together with their last caller, so everything compiled while the Fast-startup subtitle setting
sat in the UI wired to nothing. The check that catches this class of loss is
`git diff --cached --diff-filter=D --name-only`, and it belongs in every sync.

Pure suites 285 green - the pre-merge baseline exactly - and the Android host suite 1,286 green.
`scripts/run-pure-suites.sh` had to be repaired first: its serialization compiler plugin was
pinned to Kotlin 2.3.0 against a 2.4.10 compiler, and there is no `java` on PATH on this machine,
so it had been exiting 0 while running nothing at all. CI `33861273289` passes, and the iOS build
`33861273328` compiles the Kotlin framework and the Xcode app in 38 minutes - the merge brought
upstream's `ios-test-build.yml` and `scripts/build-ios-ipa.sh` with it, so the IPA pipeline is
inherited rather than owed.

Full analysis, and the brief for the desktop sync, in `Docs/UPSTREAM-SYNC-0.4.13.md`.

## The social tab, the party lobby and the in-player panel were rebuilt (2026-09-03)

Landed on `NuvioZDesktop` branch `claude/watch-together-sync-7ceki1` in `12542f2f`, `4d63cbfa` and
`99b115ef`. **Desktop only.** Two of the three surfaces were verified in the running app; the third
was not - see the table above.

All three had been written without anyone being able to look at them, and it showed. Every element
was the same `tonalElevation` grey box, so an error message, the profile header and a privacy
toggle all carried equal weight; and the states people actually read - is this person ready, did my
friend request send - were the least legible things on screen.

**One vocabulary for readiness.** `WatchPartyPresentation.kt` names the tone
(ready/working/failed/offline), the label and the stage rail once. The lobby and the player were
each spelling this out for themselves and neither carried severity: the player sent
`readyState.name` with the underscores swapped - the codebase's words rather than the viewer's - and
disagreed with the lobby beside it. `PlayerPartyMember` now carries `statusTone` across the native
bridge, so the controls layer can colour a pill instead of printing a grey caption.

**Semantic colour is fixed, not themed.** Ready and live are a fixed green. `colorScheme.primary`
follows the user's theme picker, and under Crimson a red "ready" sits beside a pink
`colorScheme.error` "no source found" and the pair says nothing. The accent still carries emphasis -
the stage rail, the invite tile - where no state is meant.

`avatarUrl` and `avatarColorHex` were on `SocialProfileSummary`, `PartyParticipantProfile` and
`PlayerPartyMember` from the day the feature shipped and were drawn by nothing, so every avatar on
every social surface was a monogram. They render now.

**What looking at it actually caught.** Ten defects, none of which a test would have found:

- The lobby's blurred backdrop was invisible. The scrim ran `0.86 -> 1.0` alpha over the art, which
  is opaque; the screen read as flat black and the art might as well not have been fetched.
- `Modifier.fillMaxSize().widthIn(max = ...)` silently defeats the cap - `fillMaxSize` forces the
  node to the parent's width - so the lobby stretched across a 2880px window. The same line was
  written twice, in `SocialScreen.kt` and then again in `WatchPartyLobbyScreen.kt`.
- `NO SOURCE YET` ellipsised to `NO SOURCE ...` in a 150dp tile, so the longest and most alarming
  states were exactly the ones truncated away.
- The lobby was never centred: `widthIn` with no centring parent pinned it to the left edge of a
  wide monitor.
- Activity cropped a 2:3 poster into a 76x48 letterbox, mangling the art on every card, on the
  social tab and the home rows alike.
- The social header's tint had two hard edges and read as a mis-drawn panel rather than a header.
- Empty states stretched to about 1250px for two short lines, so an empty tab looked broken rather
  than empty.
- The recent-activity row's trailing avatar sat alone at the far right, separated from the name it
  belongs to by the entire empty middle, repeating what the subtitle already said.
- A dark `avatarColorHex` - zokaper's is near-black green - left the monogram floating with no
  visible circle.
- `social_no_activity` already says "Add friends to see what they watch", and the detail line under
  it said the same thing again.

**What the verification run established.** The social tab was driven against real friend activity.
`social_get_state` returns `activity` correctly, and the empty feed seen first was accurate, because
`zokaper` has published **zero** `social_activity_events` rows. That is not a fault:
`SocialWatchedActivity` bridges *explicit local mark-watched mutations* only and is not a backfill,
so an account whose history predates the social wiring has nothing to publish. `seraph`'s four rows
prove the path works end to end. Worth knowing before reading an empty feed as a bug.

The lobby was driven across three live stage transitions - the rail filling one, two and three
segments; the headline moving through "Waiting in the lobby", "Waiting for the host to pick a
source" and "Everyone is finding their source - 1 to go"; the pill through `NO SOURCE YET`,
`FINDING SOURCE` and `PICKING A SOURCE`; and the primary action flipping to "Resolve source" once a
fingerprint existed. Both test parties were ended afterwards.

**Two housekeeping notes from that run.** There are **20 open `watch_parties` rows** with
`ended_at is null`, from test sessions on 2026-09-01 and 02 that were never ended; they accumulate.
And `DesktopDownloadQueueE2ETest > a source that trickles and drops forever fails instead of
retrying forever` failed once in a full sweep and then passed 20/20 in isolation - it is a
wall-clock simulation of a starving source, and the failing run shared the machine with a running
Compose app and Gradle daemons. Run `desktopTest` on a quiet machine before believing it.

## Watch Together sync: the timing plane moved off the database (2026-09-02)

Landed on `NuvioZDesktop` branch `claude/watch-together-sync-7ceki1`. **Desktop only, and
unverified against a live party** - see the table above.

The "few seconds apart, pause is slow, unpause jumps" report is one design fault with three
faces, and none of them was a tuning problem:

- **The anchor was biased.** Party state carried `(position_ms, state_updated_at)`, where the
  position was a host sample lifted from a 500ms Compose polling loop and the timestamp was the
  *server's* `now()` at commit. Those are different instants, so every guest computed a position
  behind the host by the host's sample age plus its uplink - a constant, re-applied on every
  anchor, invisible from either side because both machines computed the same wrong number.
  `WatchPartyDriftDeadbandMs = 750` then declared that in sync, which is why no amount of
  correction tuning ever moved it.
- **A pause took two server hops** - PostgREST, a Postgres write, a trigger calling
  `realtime.send`, then Realtime - for which the recorded best case was about 225ms.
- **Every transition jumped by construction.** A guest was handed `position + delay` on resume
  and jumped forward by exactly the delay it had spent waiting; on pause it played on and was
  seeked backwards.

Postgres keeps everything it was already good at - membership, readiness, the host's identity,
content, the late-joiner snapshot, every authorization decision. What moved is the timing plane,
onto the private party channel that was already open and already RLS-gated. **No backend
migration.**

- The position now travels with **the instant it was read**. `PlayerEngineController` gained
  `samplePositionMs()`, answered on desktop straight off the mpv handle, and the host broadcasts
  that pair twice a second. This is the single change that removes the standing offset.
- The party clock is the **host's**, estimated NTP-style over the same socket the positions
  arrive on: min-RTT selection across a sliding window, slew-limited once locked, re-locked on a
  step no drift could produce. It replaces three PostgREST round trips taken once at party start
  and never again.
- Play and seek are **barriers**: a position and the party instant to be playing it at, executed
  by every client including the host through one code path. Pause deliberately carries no lead
  and aligns while paused, where closing a gap costs one frame rather than a visible jump.
- Bands retuned for an unbiased anchor - deadband 750ms to 200ms, seek 4s to 1.5s, with a seek
  needing the gap seen twice. The old bands are kept intact as `partyFallbackDriftCorrection` for
  the database path, which is still biased; exactly one of the two paths runs at a time.
- The host holds the party for a guest stalled past 1.5s and starts everyone together again,
  behind a lobby toggle. It is host-side and this session only: there is no party settings
  surface to persist it into yet.
- A guest without control can no longer move its own player. It always could - the press looked
  like it worked and silently desynced them - and it now says why instead.

**Three faults were found by executing rather than reading.** `minByOrNull` keeps the *first*
minimum, and on a steady link every round trip measures the same, so the opening exchange of a
party won every comparison for the life of the window and the clock estimate could never move. A
barrier scheduled against an offset of zero - which means "no estimate", not "no error" - would
be either far in the future or long past. And three helpers were top-level extensions the player
file never imported: eight files passed the `kotlinc` parser check cleanly while none of them
compiled, which is exactly the gap `AGENTS.md` names about that check. Only CI could see it.

The decision layer is deliberately import-free, for the reason `core/media/ReleaseTags.kt` is:
Gradle cannot configure in the agent sandbox, and two clients disagreeing about a clock is not
something a single-machine build can find. `scripts/run-pure-suites.sh` gained a **group 6** that
compiles the shipped sync sources - no stubs - and runs 42 tests against them.

A Watch Together row was added to the playback HUD (`errMs`, `offsetMs`, `rttMs`, `tickAgeMs`),
so the two-client matrix can be read off the screen instead of by lining up two log files
afterwards. Every previous round of this work was measured the second way.

**Verified:** all six pure-suite groups pass (131, 64, 49, 17, 29, 42); desktop CI
`33627311248` passes `:composeApp:desktopTest` in full and builds the Windows MSI.
**Not verified:** anything requiring two machines. Nothing here has met a live party.

## Desktop Watch Together recovery and control audit (2026-09-02)

The remaining desktop fixes landed on `codex/next-episode-debug-hotfix` in commits `d6f2e440`,
`2383ac75`, and `f0aef43f`, continuing commits `d9fb00a5` and `4b287aa1`:

- A guest labels a transient host stall as **Host is buffering** and remains held while the connected
  host continues to report buffering. The earlier 12-second auto-resume was removed after a live
  two-instance run proved it let a guest diverge while the host was genuinely stalled.
- Periodic and status-transition heartbeats are serialized. The same run caught `playing` and
  `buffering` requests starting four milliseconds apart and completing in the opposite order: the
  stale `playing` write undid a buffering broadcast after 26 ms, so the guest did not stay paused
  until the next five-second heartbeat. An older sampled request can no longer finish after a newer
  one and overwrite it.
- Every inspected desktop user seek path now submits the party command: native-fallback double tap,
  the native scrub bar, the Compose scrub bar, horizontal swipe, and skip-intro/outro. Play/pause,
  seek-by, and playback speed were already covered. The on-device invariant is one `sequence` bump
  for every permitted host action.
- Leave and End clear the held party, poll and realtime channel before issuing a bounded background
  RPC. This also covers `end()` failing before its RPC block because session refresh was unavailable;
  local teardown no longer depends on any network operation returning.
- Expected-position arithmetic now uses `Double`, preserving millisecond precision for long content
  rather than promoting the whole sum to 24-bit `Float` precision.

**Verified:** `:composeApp:compileKotlinDesktop` passes; the full `:composeApp:desktopTest` run passes
1,318/1,318 with no failures or skips. Desktop debug workflow `33615211655` built, verified and
published the Windows x64 MSI and unsigned macOS arm64 DMG as `debug-v0.5.0-beta.35`. Device
verification remains required: confirm a real host rebuffer pauses the guest promptly and keeps it
held until the host actually plays, exercise every host transport path while watching `sequence`,
and press Leave/End with the network down before creating a new party.

## Watch Together sync fixes carried ahead of the mobile port (2026-09-02)

**The tested client was desktop, not this one.** The two-device run that produced the five second
sync report was Windows host and macOS guest on the debug channel; mobile is still not wired to the
Z backend - `SupabaseConfig.URL` here is the official `api.nuvio.tv`, which hosts none of the party
RPCs. The diagnosis, the fixes and the verification for that run are in `NuvioZDesktop/STATUS.md`.

What landed here is the shared half of that work, applied early so the mobile port does not inherit
faults already understood. It compiles and the host suite passes, but **none of it has run against a
live party**, and it cannot until mobile reaches the Z backend.

- The drift policy: a nudge proportional to the gap and capped at +-10%, replacing a fixed 1.03x
  that recovered 300ms over its ten second hold and so escalated every drift that mattered to a
  seek; the band widened to 4s; the blocking `delay(10_000L)` removed so a snapshot arriving mid
  correction is no longer skipped; and a corrective seek that leads by the resume cost, because
  seeking to where the party is now lands where the party was.
- The `buffering` branch holds position instead of realigning. A host publishes `buffering` from its
  own `isLoading` and `expectedPartyPositionMs` freezes for any non-playing status, so the 500ms
  test passed almost every time and every host stutter cost every guest a seek.
- An `isLoading` guard and a duration clamp on the correction path, matching desktop.
- A bounded `subscribe`, the clock offset measured from a polling floor rather than behind the
  subscription, coalesced refreshes, broadcast payload decode ordered over
  `(sequence, state_updated_at)`, readiness keyed on whether a duration is known rather than on its
  value, and the `WatchParty` / `WatchPartyPlayer` log tags.

Mobile still lacks `ZSupabaseProvider` and `ZSessionBridge`, so the port itself is unstarted.

**Verified:** `:composeApp:testAndroidHostTest` passes, 1,246 tests, including new coverage of the
drift bands, the proportional nudge and its cap, and the seek lead applying only when behind.

## The social backend is Z-owned, and why it had to be (2026-09-01)

The social schema was written to extend `public.profiles`, with thirteen foreign keys into it. That
table lives in the **official Nuvio** project at `api.nuvio.tv`, which NuvioMedia operates and we
have no administrative relationship to. Nuvio Z is a mod of Nuvio, not a product we run. As written,
the feature was only deployable by NuvioMedia, and the local-only fixture that stood in for their
table during tests is precisely what kept that hidden - the suite passed against a stand-in for
infrastructure we cannot deploy to.

Nuvio Z now has its own Supabase project, `pzbpghmmordvzcfbayoh` (eu-central-1, Postgres 17), holding
**only** the social and Watch Together surface. Accounts, profiles and all base user data stay on the
official backend, so a Z install remains cross-compatible with vanilla Nuvio. `AGENTS.md` carries the
full rules under **The Two Backends**; the short version is that nothing may ever deploy to theirs.

`public.z_identities` replaces `public.profiles` as the anchor. Because every table is now ours, a
fresh database applies all migrations unaided and the fixture is deleted - `supabase db reset &&
supabase test db` works directly.

### One identity, two backends

Users still sign in once, to official Nuvio. Supabase third-party auth trusts only five named
providers, so the Z project cannot simply be told to trust that issuer; the `z-session` Edge Function
bridges instead. It works without any cooperation from NuvioMedia because their project publishes an
asymmetric ES256 JWKS, so a user's token can be verified with the public key alone.

The function verifies the presented token, then confirms the claimed profile belongs to its subject
by querying the official REST API **with the caller's own token** - their RLS answers it, so a
profile the caller does not own returns nothing. That step is load-bearing: profile UUIDs are visible
to friends through the feed, so without it any user could claim an identity they had merely seen.
`owns_profile()` then requires the token and the registry to agree, and reads the active profile from
the token rather than from a caller-supplied argument.

Two things were found by executing rather than reviewing, both of which would have failed in the
field:

- The exchange originally minted its own HS256 token signed with the project JWT secret. The Z
  project signs asymmetrically, so no shared secret exists and the token would have been rejected.
  Supabase now issues the session (`generateLink` + `verifyOtp`), which also yields refresh tokens.
- The follow-up fix was first written into migration `202609010002`, which was already applied.
  `db push` tracks migrations by version rather than content, so the change would silently never have
  reached the database - passing locally, failing live. It shipped as `202609010008` instead, and
  applied migrations stay immutable.

### Desktop client wiring

`ZSupabaseProvider` is a second Supabase client alongside the official one, and `ZSessionBridge`
performs the exchange, caches the session per profile, and re-exchanges once when a Z token is
rejected. `SocialRepository` and `WatchPartyRepository` now talk exclusively to the Z client; the
official client keeps playback and sign-in. Realtime is gated on a live Z session because both social
and party topics are private channels authorized by RLS on `realtime.messages`.

Endpoints come from the ignored `local.properties` as `NUVIO_Z_SUPABASE_URL` and
`NUVIO_Z_SUPABASE_PUBLISHABLE_KEY`. Blank values leave `ZSupabaseConfig.isConfigured` false and every
social surface hidden, which is the same degradation an undeployed backend produces, so a build
without them is valid rather than broken.

Desktop is wired first deliberately, to get one real exchange through before the shape is duplicated
into mobile.

## Social foundation and Watch Together implementation (2026-09-01)

A new private `Zokaper/nuvio-z-backend` repository now owns versioned social/party migrations,
RPC-only mutation boundaries, RLS/private-Realtime authorization, throttling and pgTAP coverage.
The KMP client has Realtime installed, stable profile-UUID activation, handle/friend/feed UI,
offline activity outbox, sanitized player presence, Home rows, a Social root tab, retained Downloads
routes plus a Library shortcut, and Watch Together lobby/player synchronization primitives.
Backend capabilities default off, so an undeployed or older server disables the surfaces cleanly.

The plan itself was only ever held in a Codex session; it is now checked in as
`Docs/SOCIAL-WATCH-TOGETHER-PLAN.md` and is the source of truth for this work.

Verified on 2026-09-01: `:composeApp:compileAndroidMain` and `:composeApp:testAndroidHostTest` pass
in `nuvio-z`. The desktop port landed the same day and is covered below. Backend deployment,
staging E2E and the iOS workflow remain required before either gate is enabled.

### Desktop port (2026-09-01)

`nuviozdesktop` now carries the shared `features/social` and `features/watchparty` packages, a
`DesktopStorage`-backed `SocialStorage` actual, Realtime installed on its Supabase client, the
`WatchPartyLobbyRoute`, Home social rows, the details and player Watch Together entries, and the
watched-activity publish/remove hooks. Three divergences from mobile are deliberate and recorded in
`Docs/PATCH-SURFACE.md`: Social is added *beside* the desktop Downloads sidebar entry rather than
replacing it, the Library Downloads shortcut is not ported, and the Watch Together entry is inserted
into both of desktop's mutually exclusive detail layouts. Folding Downloads into Library is a
separate pass the maintainer has deferred.

### The backend SQL had never been executed until 2026-09-01

Codex wrote the migrations but no database ever ran them. Installing the Supabase CLI and standing
up a local stack changed that, and `scripts/test-db.sh` now resets a database, applies all seven
migrations and runs the pgTAP suite in one command: **54 assertions across 3 files, all passing.**

`public.profiles` belongs to the main Nuvio project, not to the backend repository, so a fresh
database cannot apply migration 0001 unaided. `supabase/fixtures/` holds a local-only stand-in that
the script stages as a temporary first migration and always removes again, so it can never reach a
real project through `supabase db push`.

Executing the SQL immediately found a **blocking bug**. `party_change_broadcast_trigger` picked the
party id with a single CASE expression referencing both `new.id` and `new.party_id`. PL/pgSQL
compiles that assignment as one SQL expression and resolves every field in it against the real row
type regardless of branch, so inserting into `watch_parties` raised `record "new" has no field
"party_id"`. **Every watch party creation failed**, which also meant invites, joins and the whole
party flow were dead. `202609010007_fix_party_broadcast_trigger.sql` splits the branches so only the
field that exists on the triggering table is dereferenced.

The suite also grew beyond the original structural checks. `social_authorization.sql` drives real
`request.jwt.claims` through the RPCs to prove that profile impersonation is refused on every
mutation, that the two sharing toggles gate independently, that unfriending revokes feed access at
once, and that watched publishing is idempotent. `party_security.sql` pushes a payload containing a
stream URL, request headers, a debrid token and an addon key through `party_create` and asserts none
of it survives into the snapshot every guest receives, while the legitimate info hash still does.

### Two fixes found while verifying (2026-09-01)

`202609010006_sanitize_party_payloads.sql` adds a server-side key whitelist for
`watch_parties.content`, `.source_fingerprint` and `.quality_intent`. Those columns were free-form
`jsonb` written verbatim from client input, and `party_snapshot` fans the whole row out to every
member, so a buggy or hostile client could have published a resolved stream URL, request headers, an
addon credential or a debrid identifier to the party. The plan places that guarantee on the RPC
layer, not only on the client, and it is now enforced there, and `party_security.sql` proves it
end to end rather than only unit-testing the projection.

`generateInviteCode` drew from `kotlin.random.Random`, whose sequence is predictable once a few
outputs are observed. Party invite codes are a bearer credential, so both repositories now derive
them from `Uuid.random`, which is specified to use the platform secure generator on every target.
The 32-character alphabet keeps the five-bit mask uniform.

## Correcting the stale next-episode debug builds (2026-08-30)

The first 2026-08-30 debug builds came from `claude/release-0.5.0-beta-polish-ivcjsl`, whose merge
base predates the published bridge and the named upstream sync. The transition work was valid, but
the builds omitted the release-serial updater, About/version work, upstream merges and later Z
fixes. They are not promoted or merged wholesale.

Only the coordinated next-episode change is ported here onto `claude/upstream-doctrine-stage0`.
Manual Next episode actions now follow the active mode (Classic source list, Streamlined quality
sheet, Instant automatic pick); automatic transitions resolve without stopping the current
episode, count down with cancellation, ignore stale results and stay covered until the replacement
episode produces its first playable frame. The current failure chain, ranking preferences,
unwatched-artwork blur and desktop stream-settlement coordinator were retained during conflict
resolution. Desktop also carries the native HTML-overlay Next Episode control.

Verification and publishing: `scripts/run-pure-suites.sh` passes 290 tests in each repository;
focused `testAndroidHostTest` and `desktopTest` runs compile the real platform source sets and pass
the 16 new routing, transition and threshold tests. Mobile CI `33327792025` passes. Desktop's first clean CI run built and uploaded
the Windows MSI, then exposed a pre-existing Ubuntu job gap: the synced `compose-media-player`
module now builds a GStreamer shim during `desktopTest`, but CI installed no GStreamer development
packages. The job now installs the required core/base headers before Gradle, and replacement CI
`33328140034` passes. Debug publish runs `33328752860` and `33328752260` released mobile
`debug-v0.5.0-beta.25` from `921a62dc` and desktop `debug-v0.5.0-beta.18` from `d316a28e`.
Both tags resolve to those exact current-line commits. The behavior is not yet device-verified.

## The first named KMP upstream sync is complete (2026-08-24)

Mobile now contains upstream Nuvio `0.4.8` (`e27b9195`) via merge `33f368a5`, followed by the
compiler-led integration repairs at `2c24ffb7` and the two previously documented iOS portability
repairs at `21fd0d20`. Android run `32781826587` passed the host suite, built the debug APK and
uploaded it from the final commit. The merge keeps Z's download grouping, AIO request policy,
details actions, Continue Watching details affordance and next-episode safeguards while adding
upstream's tracking, app-icon, subtitle rendering, stream autoplay, P2P and cache-refresh work.

Desktop now contains NuvioDesktop `0.1.20-alpha` (`b32dd57b`) via merge `e649ff75`. The full local
desktop suite passed, and build-only run `32781339968` compiled the final tree, built the MSI,
verified it and uploaded it. Upstream Sentry credentials are optional in this fork: absent secrets
produce an explicit warning and skip only source-bundle upload, not compilation or packaging.

Mobile `0.4.9` and `0.4.10` both replace the monolithic app host with `MainAppContent.kt`. Merging
that split wholesale on top of Z's current host creates two application hosts, so it is deliberately
the next focused migration rather than an unsafe conflict choice inside this sync. Measured against
current upstream tips, mobile is now **266 ahead / 21 behind**, patch surface **138**, conflict
surface **7**; desktop is **193 ahead / 162 behind**, patch surface **144**, conflict surface **44**.

## The numbering bridge is published (2026-08-24)

Stable `0.5.0-beta+126` is live in both KMP repositories. It is the one-time bridge that ranks above
`0.4.14-beta` for old updaters while carrying the serial-aware updater needed for the later
`<vanilla>-z1` name. Mobile run `32777297537` published four signed ABI APKs from `6778a89f`;
desktop run `32777297995` published the verified Windows MSI and checksum file from `ee193661`.
Both tags resolve to those exact commits and both repositories return the bridge from
`/releases/latest`.




## KMP About names the vanilla base (2026-08-24)

Settings → About in both KMP repos now derives the vanilla base from the Z version name: a build
named `0.6.0-z2` shows `Based on Nuvio 0.6.0`, and a debug build `0.6.0-z2.3` names the same base.
The bridge (`0.5.0-beta`) and malformed/pre-scheme names show no base rather than inventing one.
The rule lives in the new import-free `core/build/NuvioZVersion.kt` instead of in updater or
platform code, with three tests per repo. Both `scripts/run-pure-suites.sh` runs pass: **287 tests,
0 failures** in each repo. Focused Gradle runs exceeded their bounded local runtime and were
stopped; Compose wiring remains a CI gate.

## Pending / Follow-up

### NEXT: make a download behave like a Netflix download

**This is the current priority, and it is the standard to hold the work to.** A
download in this app should be as boring and as certain as one in Netflix: you
start it, you can reorder it, pause it, resume it, close the app, lose the
network, come back tomorrow - and it either finishes or tells you plainly why it
cannot. No row that stops moving. No state only a restart can leave. Nothing that
needs the user to know what a debrid link is.

The harness in `NuvioZDesktop`
(`composeApp/src/desktopTest/.../DesktopDownloadQueueE2ETest.kt` and
`FaultyMediaServer.kt`) is where that gets proven. It now covers the local,
deterministic parts of items 1-3 below: queue controls under load and across a
repository reload, provider failures and controls during them, byte identity
across re-mint, and provider readiness immediately before transfer. The harness
was extended first and reproduced every production fault fixed in this pass.
The real-account and real connectivity-transition work in item 4 remains.

**1. The queue controls, under load - covered locally.** Every one of these
cancels a running transfer, and cancelling is what the stranding bug came out of.

- Reorder while transferring: move to top, up, down, to bottom; the promoted item
  starts at once and the preempted one keeps its `.part` file and resumes from
  where it stopped rather than restarting.
- Pause and resume, by hand, mid-transfer and mid-retry-backoff. A user pause is
  sticky - it must survive a queue nudge, a reclaim sweep and an app restart, and
  must never be undone by the recovery paths.
- Cancel and delete mid-transfer, including the last item and the only running
  one; files and `.part` files actually go.
- Reorder, pause and resume *while a fault is in flight* - during the re-mint
  round trip, during a backoff, in the window where a cancelled transfer is
  reporting its last word. That window is exactly where the fixed bug lived, and
  the other three controls reach it the same way the reclaim sweep did.
- Close and reopen: a queue that was mid-transfer comes back in the same order,
  from the same bytes, with user pauses still paused. `loadFromDiskLocked` has
  never been exercised against a queue in a real intermediate state.

**2. Provider failures - covered locally except a real connectivity observer
transition.** `FaultyMediaServer` and the re-mint stand-in now fail on demand:

- a link that expires *mid-transfer* rather than before it starts, at 20% and
  again at 90%;
- re-minting that fails once, then succeeds; that fails every time (the download
  must end `Failed` with a message a human can act on, not retry forever);
- a re-minted link that points at a *different or truncated* file - `If-Range`
  and the overrun/short checks should catch it rather than silently corrupting
  the `.part` file;
- the provider timing out or hanging rather than answering - re-mint runs off the
  lock while holding a slot, and nothing bounds it today;
- 429 and 5xx from the provider, and the whole account failing (every call 401)
  while a season batch is in flight;
- the network dropping entirely and coming back, which on desktop only
  `NetworkStatusRepository` reports.

**3. Cached-on-the-debrid, checked immediately before transfer - implemented and
covered through the provider seam.** This was the weakest link behind "download
queued" placeholders reaching the disk.

Today readiness is whatever the *addon* claimed at selection time
(`SourceFacts.isDebridReady` from `aio.debridCached` / `clientResolve.isCached`),
consulted once in `PresetSourceSelector` and only when `preferCachedSources` is
on. Nothing ever asks the provider directly, and nothing re-checks between
planning a season and reaching episode 9 an hour later. The placeholder check
(`isImplausiblySmallForMedia`) is the only real defence and it is *post-hoc* - it
downloads the wrong file first, then retries on a 1-to-10-minute backoff.

The queue now bypasses the resolver's fifteen-minute success cache and asks the
provider again **before every debrid transfer starts**. Not-cached sources wait
without touching the media URL, provider uncertainty retries with a visible
reason, dead accounts fail plainly, and a placeholder that arrives after a
successful check is still rejected. Cached, not cached, cached-then-evicted,
provider unsure, and post-check placeholder outcomes all have harness cases.

**4. Prove it against a real account - still pending.** The local server cannot imitate provider
quirks, which is where every fault so far has come from. Run the same queue
against TorBox with `NUVIO_DOWNLOAD_TEST_URLS`, and run a real season batch left
going long enough to cross the fifteen-minute link window - that is the only
thing that exercises re-minting for real, and it has still never been done.

Whatever this turns up: fix it in `nuvio-z` and mirror to `NuvioZDesktop`, keep
the harness green in CI on both, and record here what was covered and what was
found. A fault reproduced in the harness is worth more than a fix argued for in a
commit message.

### Preset/discovery work: code complete, release not cut

All five planned pieces have landed. `4ba89f7`/`59fa2ecb` carried the first
three; `55e8ccb` (nuvio-z) and `d74779f2` (NuvioZDesktop), both on
`claude/status-md-continuation-tkc41p`, carry the last two. What is done:

- Per-preset `sizePreference`: `Balanced`/`Quality` take the largest source that
  still fits the cap, `Saver` keeps taking the smallest. This reversed the old
  behaviour, which sorted size ascending and so picked the *smallest* under the
  cap.
- Per-preset `preferCachedSources` (default on). `SourceFacts.isDebridReady` is
  now its own tie-break below every quality key, so cached never costs a
  resolution tier, and an uncached debrid winner is sent to review instead of
  started.
- `PresetDownloadDialog` no longer awaits preparation or blocks dismissal.
- A Preparing section in `DownloadsScreen.kt`, above review, driven by batches
  with any entry still `DISCOVERING`/`RESOLVING`: artwork, title, a
  "Finding sources · 4 of 13" count, a progress bar and per-episode state. A
  batch is held *out* of the review section while it is still preparing, so the
  user is not asked to review a list that is still growing.
- `DownloadsLiveStatusPlatform.onBatchesChanged(batches)` with all four actuals
  (android and ios in both repositories, desktop in `NuvioZDesktop`), and an
  ongoing low-priority Android notification while any batch is preparing. It is
  called from every batch mutation as well as from `publishLocked`: preparation
  moves through `saveBatch`/`updateBatchEntry`, which never touch the item list,
  so hanging it off item changes alone would show nothing for the whole
  discovery pass.
- The unreachable in-dialog review branch is gone from `PresetDownloadDialog`,
  along with the `batch`/`error`/`approveUnknown` state and the `onQueued` and
  `onChooseManually` parameters behind it.

Remaining:

1. **Smoke-test preparation on-device.** Start a season batch and confirm the
   Preparing section fills in episode by episode, that the ongoing notification
   appears and clears, and that the batch moves to review or straight to the
   queue when discovery finishes.
2. **Check the desktop in-app update path.** `0.1.20-alpha` is installed on a
   Windows machine and launches with a responsive main window and no matching
   Application event-log crash. The actual `0.1.19-alpha` to `0.1.20-alpha`
   in-app update path has not been exercised.

### Latest release: CI verified, runtime testing pending

Two changes shipped in `0.3.8` / `0.1.21-alpha`. The merged release branches
passed Android host tests/debug assembly in run `30944119268` and desktop tests/
Windows MSI assembly in run `30944124462`. Publish runs `30944744977` and
`30944920882` then built and published the signed APKs and verified MSI. They
have not been runtime-smoke-tested. On 2026-08-04 the release was explicitly
approved without an Android device; device verification remains a post-release
follow-up.

The former `claude/status-md-continuation-tkc41p` branches are merged. The code
below is released from `main` / `Dev`.

#### (a) The two missing preset controls

`4ba89f7`/`59fa2ecb` added `preferCachedSources` and `sizePreference` to
`DownloadPreset` and wired them into `PresetSourceSelector`, but **never added
editor UI**, so they were stuck at their built-in defaults and the user could not
reach them. Added to `PresetSettingsCard` in `DownloadsSettingsScreen.kt`:

- a row that toggles `sizePreference` between `LARGEST_UNDER_CAP` and `SMALLEST`;
- a `Prefer cached sources` switch for `preferCachedSources`.

Four new strings in both `strings.xml` files:
`download_preset_size_preference`, `download_preset_size_largest`,
`download_preset_size_smallest`, `download_preset_prefer_cached`.

Both fields are already `@Serializable` on `DownloadPreset` and go through
`DownloadsRepository.updatePreset`, so persistence needed no change.

#### (b) Series page and Downloads page disagreeing (reported bug)

**Symptom.** Delete everything from the Downloads tab, then open the series page:
episodes still show download states - some "downloading", some "downloaded".

**Cause.** `buildTitleDownloadState` (`DownloadPresence.kt`) layers batch entries
underneath persisted items, items winning. The old `publishLocked` only synced an
entry when a matching item still existed (`?: return@map entry`), so deleting a
download left its batch entry frozen at `DOWNLOADING`/`COMPLETED`/`QUEUED`
forever. With the item gone the detail screen fell through to that stale entry.
The Downloads tab looked correct because it renders items, not entries.

**Fix as written.** A new pure `reconcileBatches(batches, items)` in
`DownloadBatches.kt`, called from both `publishLocked` and `loadFromDiskLocked`:

- an entry with a matching item follows that item's status, as before;
- an entry in an *item-backed* state whose item is gone becomes `CANCELLED`,
  which `toPresence()` already maps to `DownloadPresence.None`;
- a batch whose entries are now all `CANCELLED` is dropped entirely;
- `isItemBacked` covers `QUEUED`, `DOWNLOADING`, `PAUSED`, `COMPLETED` and
  **deliberately excludes `FAILED`**, because discovery failures and queueing
  failures land there with no item ever created, and those entries must stay in
  review so the user can still pick a source by hand. The trade-off: deleting a
  *failed* download leaves the episode reading as failed until the batch is
  dismissed. Left as-is on purpose; revisit only with a way to tell the two
  failures apart.

Calling it from `loadFromDiskLocked` is what heals **installs that are already
broken**, including the reporter's device - it reconciles on the next launch
rather than waiting for the next queue change. That path also had to widen its
persist condition to `normalized != stored.items || reconciledBatches !=
stored.batches`.

`DownloadBatchReconcileTest` (8 tests) covers the delete cases, the `FAILED`
carve-out, idempotence, and the empty-batch case. It ran successfully in both
CI suites above.

#### Next steps, in order

1. **Smoke-test the bug fix when a device is available**, because this is a
   persistence fix and no test touches real storage: queue a season, let some
   episodes finish, delete everything from the Downloads tab, reopen the series
   page and confirm every episode reads as not downloaded; then force-stop,
   relaunch, and confirm it still does.
2. **Exercise the desktop updater** from the installed `0.1.20-alpha` to
   `0.1.21-alpha`; merely launching `0.1.20-alpha` did not verify replacement.


- No Gradle task can configure in this sandbox: `dl.google.com` is denied by
  the egress policy, so the Android Gradle Plugin never resolves. CI is the only
  compiler available here, which makes each fix a full release-run round trip.
  Run `.\gradlew.bat :composeApp:testAndroidHostTest` locally to get the host
  suite, including the new `DownloadPresenceTest`, actually executed.
- The download transfer/queue rework **compiles** - CI built and published
  `0.3.6` from it - but its behaviour is still unverified. Only the two new
  pure-logic files have executing tests (see Verification); the repository, the
  three platform downloaders and the screen have never been run. Run
  `.\gradlew.bat :composeApp:testAndroidHostTest` locally to execute the host
  suite, which CI's assemble-only release job never runs.
- Smoke-test the reworked transfers on-device with a deliberately small file:
  pause/resume mid-transfer, resume after the source URL has expired (must not
  report a completed download at the partial size), process death mid-transfer,
  background/foreground on iOS, and a season batch to confirm E01 starts first and
  that "Download next" preempts.
- The unwatched-season download work has **not** been compiled or tested in this
  environment either: the sandbox blocks `dl.google.com`, so the Android Gradle
  Plugin cannot be resolved and no Gradle task can configure. Run
  `.\gradlew.bat :composeApp:testAndroidHostTest` and an `assembleFullDebug`
  locally before trusting it.
- Smoke-test the unwatched season download on-device: open a partly watched
  season, use the season download menu, and confirm only the current episode
  onwards is queued.
- Smoke-test the downloads redesign on-device: confirm the Downloads tab appears
  in the classic, adaptive and tablet nav bars; queue one small episode and check
  that the episode card ring, the tab's “Downloading now” row, and pause/resume
  stay in sync; confirm the “Downloaded” section appears on the entry once the
  transfer completes and disappears after deleting.
- `onBatchesChanged` is a no-op on iOS and desktop. The iOS bridge publishes one
  live item to Swift and a second payload needs matching Swift work; desktop has
  no notification surface at all. Both show preparation in the Downloads tab.
- A batch cannot be cancelled while it is preparing, on any platform. See the
  Work Log entry for why the obvious button would lie.
- The iOS Downloads tab currently falls back to the `arrow.down.circle.fill` SF
  Symbol. Add a `NuvioTabDownloads` xcasset to match the other tab icons.
- Existing profiles get the new meta-screen “Downloaded” section appended last in
  their saved section order, because `normalizePreferences` sorts unknown keys to
  the end. New profiles get it right after Actions.
- The local workspace directory is still named `stremio-z`; renaming it is
  deferred.
- Run the full host suite again after the next substantial code change.
- Test a real transfer end-to-end, including pause/resume, process death,
  network constraints, and cap-crossing approval, using a deliberately small
  file.
- Review lifecycle/cleanup for prepared batches dismissed from the review
  dialog so cancelled all-ready batches do not remain as hidden persisted
  records.
- Trakt functionality requires local client credentials and has not been
  reconfigured for this personal build.
- iOS parity gaps in the preset download feature, all in platform seams:
  `freeStorageBytes()` returns `-1` so low-space warnings and
  storage-triggered review never fire; `allowMeteredNetwork` is ignored
  because the iOS session hardcodes cellular access; downloads pause on
  app background because iOS uses a foreground `NSURLSession`.
- `DownloadsStorage.ios.kt` no longer profile-scopes its payload key,
  unlike every other iOS storage and unlike the desktop fork. Decide
  whether that de-scoping was intended.
- Desktop CI cannot be verified from a sandbox that blocks `dl.google.com`;
  the Android Gradle Plugin will not resolve there.
- `0.3.6` (versionCode 105) is released from `main` and is the first build to
  carry the download transfer/queue rework. `assembleFullRelease` succeeded, so
  the merged redesign and rework compile together; nothing in the rework has
  been exercised on a device yet.
- Queue reordering has a known rough edge: the needs-attention section is
  filtered out of the queue list, so a Move up/down that would swap with an
  attention item looks like it did nothing. "Download next" is unaffected.
- `Zokaper/nuvio-z` is public, which the unauthenticated updater requires.
  `0.3.7` (versionCode 106) is the current release; `0.3.6`, `0.3.5`, `0.3.4`
  and `0.3.3` precede it. All carry signed APKs for all four ABIs.
- CI release signing is stable: `0.3.3`, `0.3.4` and `0.3.5` all carry signer
  certificate SHA-256
  `2325A3399F9BBF5ECE1391EBE6B5A0E0F016058520FB1597B1CF30CF6184787C`.
  A locally built APK signed with a different keystore cannot be updated over
  by these releases, and Android reports only "App not installed". The installed
  build's version identifies which key it carries, because `0.3.3` and later
  exist only as CI output.
- The earlier "App not installed" in-app update failure is **resolved**: the
  in-app update from `0.3.5` to `0.3.6` succeeded on the Samsung device. It was
  the signing-key mismatch rather than Auto Blocker - once the installed build
  came from CI, later CI-signed releases update over it cleanly. A locally built
  APK still cannot be updated over by a CI release, so a local build has to be
  uninstalled first.
- `NuvioZDesktop` desktop releases are now Windows-only. Every macOS job failed
  at "Configure desktop runtime" because the repository holds none of the Apple
  signing and notarisation secrets it requires, so the target choice was
  narrowed to `windows`; the macOS job is still in the workflow behind a guard
  that can no longer match. Restoring macOS means adding the secrets and
  putting the options back.
- Compiling the desktop mirror for the first time found that the redesign added
  a `downloads` parameter to the `publishNativeTabTitles` expect and updated the
  Android and iOS actuals but not the desktop one. Fixed in `NuvioZDesktop`.
  A Windows build of the pre-redesign commit compiles, which is what identified
  the redesign mirror rather than the transfer rework as the source.
- The desktop Windows job now runs `compileKotlinDesktop` as its own step
  without `--stacktrace`, because packaging with it buried the compiler's `e:`
  lines under roughly 250 lines of Gradle internals.
- `NuvioZDesktop` compiles and produces a verified MSI in CI. `0.1.20-alpha` is
  the current release and `0.1.19-alpha` (2026-08-03) precedes it, each carrying
  one Windows x64 MSI and a `SHA256SUMS.txt`. `0.1.20-alpha` is installed and
  launches on Windows; the in-app replacement flow is still untested.
