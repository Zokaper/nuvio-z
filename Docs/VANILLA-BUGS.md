# Vanilla bugs Nuvio Z inherits

**This file exists so a bug is investigated once.** Nuvio Z is a mod: it inherits vanilla Nuvio's
features and it inherits vanilla's bugs with them. Without a register, the same upstream defect gets
picked up as a suspected Z regression every few weeks, re-diagnosed from scratch, and put down again
when it turns out not to be ours. That has already happened.

**The rule that governs this file is Rule 7 in `Docs/UPSTREAM.md`.** In short: note it, do not fix
it, unless it breaks something of ours. Read the rule before adding a fix rather than a row.

## How to use it

- **A row is a claim about where a bug lives**, so it carries how confident that claim is.
  `confirmed` means it was reproduced on a vanilla build. `suspected` means it looks upstream and
  nobody has checked. A `suspected` row settles nothing - it is a note that the check is worth
  doing, not a reason to stop looking.
- **Check the drift before adding a row.** `scripts/upstream-drift.sh` says how far behind vanilla
  we are. A bug in that window may already be fixed, and the next sync will take it away for free.
- **Delete rows a sync fixes**, and say so in the sync's commit. The register is a list of live
  inherited defects, not a history.
- **If it breaks a Z feature or a `ROADMAP.md` exit gate**, it stops being a row here and becomes a
  patch - with a `Docs/PATCH-SURFACE.md` entry and a `drop-at-next-sync` tag. Note in the row that
  it was promoted, and where.

## 2026-10-03 dependency lifecycle correction

**V6 — Desktop concurrent scrapers can time out without provider/network work.**
The pinned quickjs-kt 1.0.15 source has unsynchronized process-global JNI VM/cache
instance accounting. The real Z repository's 32-execution Promise/literal test
timed out in round seven after six passes, logging an unavailable cached JVM.
Dependency source is confirmed; the exact lost-update interleaving is inferred,
and an unmodified vanilla application was not run. Reviewed upstream Desktop
`b1e00724c55e65f8f325d4d9d52eb6827872a7c2` uses the same unfenced QuickJS lifetime
and dependency version. Promoted to a narrow patch for the RC exit gate: only native
create/close is serialized, with eleven independent JVMs / 352000 executions passing
and a ten-runtime parallel-host barrier. **drop-at-next-sync:** see the existing
`JsRuntime.kt` seam in `PATCH-SURFACE.md`; recheck native lifecycle accounting and
rerun multi-JVM stress before removing it. No third-party/native source was edited.

## Rechecked during the 2026-10-20 Social V2 sync

At mobile `0.6.2-beta` / desktop `0.1.31-alpha`: V2's broad expired-JWT/401/403
classifier and destructive cleanup remain in upstream source; V3 still installs Auth
with the default JVM store; V4 still omits Debrid's profile reload. Keep the Z patches.
The new iOS PiP work does not replace Z's serial native ownership (V5); stream-info
property reads now also use an executor-owned snapshot. Both tags still pin QuickJS
1.0.15, so the reviewed V6 lifecycle fence remains. V1 has no new installed acceptance.

**V7 ? Desktop JAR resource installation retains open archive handles on Windows.**
New upstream `DesktopCache.kt` in `0.1.31-alpha` uses cached JarURLConnection access
for stamps and streaming. Its inherited `DesktopCacheTest` fails deleting second.jar
on Windows in the full Z suite. Upstream source is confirmed identical before the fix;
an unmodified vanilla application was not run. Promoted to a narrow release/test gate
patch: disable connection caching, close the stamp's JarFile, and close the uncached
resource stream. Both inherited cache regressions pass against the patched shipped
class (with real compiled DesktopStorage). **drop-at-next-sync:** remove only after
upstream closes these handles and the Windows resource-install test passes.

## The register

| # | Bug | Where | Confidence | Notes |
| --- | --- | --- | --- | --- |
| **V1** | The home screen sometimes draws only the Continue Watching row; the catalog rows are absent. Intermittent. Scrolling down sometimes forces them to load. | Desktop, observed. **Did not reproduce on the post-sync `0.1.22-alpha-z1` build (2026-09-04):** the home screen came up complete on the addon-heavy `big z` profile - Continue Watching plus three fully-populated catalogue rows, read from the Compose semantic tree rather than from a screenshot. One clean launch is not a closed intermittent bug, so this stays open at lower confidence; ~90 commits of vanilla may have closed it for free. Still unchecked on mobile and web. | **suspected, weakened** | A failed catalogue fetch would not be rescued by a scroll, so this reads as row virtualisation or a lazy-load viewport calculation losing its first pass rather than a fetch failure. Recorded in `Docs/Z-FEATURES.md` §12 as the one open defect. **The check that settles it: run a vanilla Nuvio desktop build on an addon-heavy profile and try to reproduce.** Until that is done this row proves nothing - if it turns out to be ours it is serious, because a home screen that intermittently shows nothing is the first thing a new user sees. |
| **V2** | **An expired access token signs the whole app out.** `AuthRepository.isInvalidRemoteSessionError` reads any 401, any 403, and any message containing "jwt" + "expired" as *the account no longer exists*; `signOutIfSessionInvalid` (called by profile pull/push/delete and provider-credential sync) and `validateRemoteSession` then clear the official session and run `LocalAccountDataCleaner.wipe()`. A token that has merely expired - the normal state for the seconds after a machine wakes from sleep, before supabase-kt's refresh timer fires - is not a dead account. | Mobile and desktop, shared `commonMain`. Present unchanged in `upstream/cmp-rewrite` `fc4608d29` and desktop `upstream/Dev` `379b9235d` (both 2026-09-28). **Re-checked at the sync to mobile `0.5.4-beta` / desktop `0.1.26-alpha` (2026-09-28): still present** - `AuthRepository.kt` is byte-identical from `0.4.13` to `0.5.4-beta` (the only auth change in the window, `cf6cf2d62`, locks client creation in `SupabaseProvider`). The patch stays; check again at the next sync. | **confirmed in upstream source**, not reproduced on a vanilla build | **Promoted to a patch 2026-09-28** (`claude/social-session-recovery`), because it breaks Social (S1/S2): on desktop the app carries on over cached profiles after the wipe, so the only symptom is the Social tab saying "Sign in to your Nuvio account". The patch is `core/auth/OfficialSessionRejection.kt` (Z-owned): upstream's classifier is kept and passed in unchanged, and a rejection only signs out if `refreshCurrentSession()` is then refused by the auth server with a 4xx other than 429. Two one-line call sites in `AuthRepository.kt`, tagged `drop-at-next-sync`; see `Docs/PATCH-SURFACE.md` (2026-09-28 official-session note). Not proven to be what signed the maintainer's Debug build out - see V3. |
| **V3** | **Every desktop app shares one stored official login.** Upstream installs `Auth` with supabase-kt's default session storage, which on the JVM is `Preferences.userRoot()` - on Windows the registry value `HKCU\Software\JavaSoft\Prefs\sb-api-nuvio-tv-session`, named from the backend host alone. Nuvio Z, Nuvio Z Debug and vanilla Nuvio desktop therefore share one login while each refreshes its own in-memory copy; Supabase's refresh-token reuse detection revokes the whole session when a rotated token is presented again, and a sign-out in any one clears it under all of them. | Desktop only (Android SharedPreferences and iOS user defaults are per app). Present unchanged in desktop `upstream/Dev` `379b9235d` (2026-09-28). **Re-checked at the sync to desktop `0.1.26-alpha` (2026-09-28): still present** - `SupabaseProvider` still calls `install(Auth)` with supabase-kt's default storage. The patch stays; check again at the next sync. | **confirmed in upstream source and on the maintainer's machine**, not reproduced on a vanilla build | **Promoted to a patch 2026-09-28** (`claude/social-session-recovery`), because it breaks Social (S1/S2). Observed: the Debug build's log reads `(Supabase-Auth) No session found in storage.` on every launch from 2026-09-25 22:28, after loading one on every launch to 2026-09-21 14:26, and the registry value is gone - consistent with a revocation or a sign-out elsewhere, not proven to be one (no logs cover the gap, and the release build writes none). The patch keeps the login in the install's own data root (`OfficialSessionStorage.desktop.kt`, Z-owned, behind an `expect` in `core/network/OfficialSessionStorage.kt` whose mobile actuals return null) and **moves** the shared value there once per install - moved, not copied, since a copy would recreate two holders of one refresh token. One line in `SupabaseProvider.kt`, tagged `drop-at-next-sync`. |
| **V4** | **Switching profile leaves the previous profile's Debrid settings loaded.** `ProfileRepository.selectProfile` reloads the profile-bound repositories but not `DebridSettingsRepository`, so the debrid service, key state and rules of the profile you left stay in memory until something else reloads them. | Mobile and desktop, shared `commonMain`; found reading upstream `cmp-rewrite` during the setup + settings audit (2026-09-29). | **confirmed in upstream source**, not reproduced on a vanilla build | **Patched in the same pass** (`claude/setup-settings-architecture`, commit `40d6e87c0`): `selectProfile` now reloads Debrid (and Trakt comments, which were Z's own gap). A one-line addition in an upstream file, recorded in `Docs/PATCH-SURFACE.md` (2026-09-29 note); check at the next sync whether upstream has added the reload. |
| **V5** | **iOS player controls visibly lag by roughly 2–3 seconds even in singleplayer.** The Swift/mpv bridge queued a full `updateState` for every property event on the main thread, rereading scalar properties and all tracks synchronously; Kotlin polling also forced a native refresh. | iOS `MPVPlayerBridge.swift` on the mobile fork. Physically reproduced in Z singleplayer, not yet on an unmodified vanilla app. | **suspected upstream-derived** | **Patched for the release gate** on `claude/ios-watch-together-hardening`: mpv scalar reads and event-burst coalescing happen on the event queue, track lists rebuild only on track changes, and Kotlin reads a cached main-thread snapshot. See the 2026-09-29 seam in `Docs/PATCH-SURFACE.md`. This removes an architectural main-thread hazard; a real iPhone must confirm the visible response time. At the next sync, compare upstream's bridge before dropping the patch. |

---

**Related:** `Docs/UPSTREAM.md` (Rule 7, and the sync procedure), `Docs/PATCH-SURFACE.md` (what we
patch in upstream files and why), `Docs/Z-FEATURES.md` (§12, what has and has not been watched).

## V8: TV Home catalogue append blocks navigation

**Scope:** modern Home on Samsung Q60B / Tizen 6.5, measured in the Z build. The upstream-owned
pagination callback creates and registers a row-sized DOM batch in one turn: about 138 ms in
the first trace, 63.1 ms in a warm same-row replay. This callback is unchanged from vanilla
1.2.9 base `c8674f2d` through fetched upstream `50d1a57f` on 2026-10-27. Confirmed in upstream
source; not separately reproduced in an installed vanilla build.

**Patched for Phase 10 Stage 3's navigation gate (`drop-at-next-sync`):** debug 17 imports the
Z-owned two-card Tizen append limit at the captured chunk-size seam. Initial rows, provider
pages, cached order, load-ahead and lifecycle guards remain vanilla; other runtimes retain
their existing batch size. The installed Q60B records 8.8-19.8 ms append turns. This does not
close the overall frame/focus budget or the separate image/compositing pauses. Drop the seam
when upstream bounds the same work; details are in `nuviozweb/docs/TV-HOME-DEBUG17-2026-10-27.md`.

## V9: TV Home hero uploads interrupt vertical browsing

On the Q60B, ordinary 450 ms hero-focus commits can start another image/compositing upload
between vertical clicks 500 ms apart. Debug 17 light tracing shows main-renderer CompositeLayers
work up to 243.1 ms; a warm navigation replay has a 335.3 ms sampled frame gap. The Home assembly,
delay/cancellation methods and focus scheduler are unchanged from vanilla `c8674f2d` through
fetched upstream `50d1a57f` (2026-10-27). Confirmed in upstream source and observed in the Z build;
not independently reproduced in an installed vanilla build.

Patched for Phase 10 Stage 3's navigation gate in debug 18 (`drop-at-next-sync`): a Z decorator
scopes an 800 ms minimum to eligible modern Tizen vertical-preview delay lookups. Vanilla
continues to own scheduling, preloading, cancellation and metadata. Horizontal/immediate and
other-runtime paths remain. The preview starts about 350 ms later after ordinary vertical
input on this set; intermediate uploads are avoided, not made cheaper. Final uploads, cold
cache/network variability and physical smoothness remain open. Drop when upstream integrates
the same settlement policy; see `nuviozweb/docs/TV-HOME-ARTWORK-DEBUG18-2026-10-27.md`.

## V10: Samsung phones show black blocks every second on Blu-ray VC-1

**Confirmed in the phone's decoder; not reproduced in an installed vanilla build.** Samsung's software VC-1 decoder
(`c2.sec.vc1.decoder`) breaks two to four frames each time the stream repeats its sequence header, which Blu-ray VC-1
does at every keyframe. ExoPlayer passes the repeats through, and vanilla does nothing about it.

Patched because it breaks the first source Instant picks for The Mentalist season 1: `SamsungVc1CodecAdapter.kt` (Z) leaves
exact repeats out. Drop it if upstream or Media3 starts filtering them.

## V11: watch history made offline never syncs, and removals come back

**Confirmed in upstream source by the unchanged functions; not reproduced on a vanilla build.** Progress, watched marks and their
removals are sent once, and a failure is only logged. Patched 2026-12-24 because an episode watched offline never reached the account.

## V12: the resume pop-up and Continue Watching fall behind a binge

**Seen by the maintainer in Nuvio Z; the code is upstream's.** The pop-up keeps the episode the player was opened with, and Home saves
its next-up cards only while it is on screen. Patched 2026-12-24.

## V13: a Trakt refresh during a profile change can empty the Trakt snapshot

**Reproduced by a unit test; not seen in an app.** `TraktSyncRepository` marked its snapshot unloaded and cleared it in two steps, and a
refresh could start before the new profile's snapshot was in. Trakt looked empty until the next full sync; the account was never touched.
Patched 2026-12-25 (state is cleared and published under `loadLock`). It first showed as a flaky `TraktHistoryServiceTest`.

## V14: tapping the seek bar does nothing in the old player layout and the trailer player

**Reproduced in Debug 132 on the S20+ (2026-12-28); the line is upstream's, not tried on a vanilla build.** Dragging works.
`PlayerSeekBar` in `PlayerControls.kt` ends a scrub at `displayedPositionMs`; a tap changes and ends the value in one go,
before that is drawn again, so it seeks to where it already was. `PlayerTimeline`, the default layout, keeps the scrubbed
position itself, and `PlayerSeekBar` now does the same. Patched 2026-12-28 at the maintainer's word (`drop-at-next-sync`).

## V15: small things in the phone player's panels

**Seen in Debug 132 (2026-12-28); upstream's code.** The audio list opens at the top, so with many tracks the one playing is
out of sight (the desktop list too). The heading of the audio and subtitle panels is drawn over the dimmed film title. A
film's paused screen shows the source's name where an episode's number goes, which with us reads "Nuvio Z Recommended".

## V16: Blu-ray VC-1 is a slideshow on Amlogic TV boxes

**Seen on a Xiaomi TV Box S 3rd Gen with our app (2027-01-01); not tried in vanilla.** The box decodes VC-1 in hardware, but Amlogic registers the
decoder as `video/vc1` while Media3 asks for `video/wvc1`, so the film goes to libmpv in software, 7 pictures a second. Once it is found,
it gives about half of its pictures a wrong time, and only every second one is shown.

Patched because it hits the first source Instant picks for The Mentalist season 1: `Vc1DecoderNames.kt` finds the decoder, `AmlogicVc1CodecAdapter.kt` gives the
pictures their times back (both Z). Now 24 a second. Drop them if Media3 learns the name and Amlogic fixes the times.
