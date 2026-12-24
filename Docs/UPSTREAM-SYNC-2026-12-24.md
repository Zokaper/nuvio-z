# Upstream sync - 2026-12-24

On branch `claude/upstream-sync-2026-12` in both Kotlin repositories, on top of `claude/unhappy-paths-2`. The maintainer asked
for the sync and the unhappy-paths work to go out together. Survey and decisions: `Nuvio Z/PLAN-upstream-sync-2026-12.md`.

| Family | Previous base | New base | Upstream commits | Merge commit |
| --- | --- | --- | --- | --- |
| Mobile | 0.6.2-beta, `1cfae0fe7` | **1.1.0-beta.10**, `94be015af` | 1,311 | `b11b457d8` |
| Desktop | 0.1.31-alpha, `e808a584e` | **0.1.45-beta**, `1d282e566` | 1,790 | `67455669d` |

The desktop tag contains exactly that mobile tag, so the shared code is one version. No rebases, no upstream pushes, no backend
deployment.

## What arrives

Shared: episode calendar, library statuses and filters, star ratings and rating sources, Plex and Silo servers, a rebuilt Trakt
sync, Simkl rewatches, chapters, "Are you still watching?", styled subtitles with saved styles and imported fonts, automatic
subtitle timing, ClearKey streams, premieres in Continue Watching, a choice of what a Continue Watching tap opens, add-on order on
Home with drag to reorder, a memory-only torrent cache, retry with another User-Agent after a refusal.

Android: audio delay, volume boost, downmix, night mode, a startup watchdog for libmpv, foldable layout.

Desktop: gamepad and keyboard navigation with sounds, mpv or VLC as an external player, RTX HDR, a visible settings search that
returns to its results on Back, middle-click scrolling, window repair when a screen is unplugged, larger icons.

## Kept ours or left out

| Upstream | Decision |
| --- | --- |
| Usenet | Off on every platform and out of the builds: engine, native link, settings pages and strings. Upstream's shared code still compiles in, and `usenetEnabled` is `false` everywhere. |
| Source fallback (`PlayerSourceFallbackRun`), "switch engine on error", automatic engine choice | Not used. Our playback modes, `FailoverResume` and stall switching own this. Android stays on **Auto**. |
| "Remember last link" (`StreamLinkCacheRepository`), `StreamLoadingScreen`, `AndroidDownloadScheduler` | Stay deleted. |
| Downloads redesign, torrent downloads, media-server downloads | Ours kept. The last two are not ported yet. |
| Playback split into eight settings pages, regrouped root | Our hub kept. New rows were placed on our pages and in our search. |
| `AuthRepository` | Ours kept (V2 in `VANILLA-BUGS.md`). |
| Desktop tray | Ours kept; theirs is removed. |
| Installer (`prepare-msi.ps1`, `upgrade.cpp`, `test-upgrade.ps1`) | Ours kept; theirs only accepts upstream's product. |
| Animated splash, gold icon, update channels, upstream's party screens | Left out. |
| "Play without audio" on ClearKey streams | Not taken. |
| Desktop image scaling | Ours kept; animated artwork taken. |
| iPhone Duo layout (video above the fold, vertical bar edge) | In the code, not in our builds. It needs the iOS 27.1 SDK and we build with Xcode 26.6: GitHub has 27 only on small ARM Macs, and the stable release link needs the 14 GB Intel one. `#if compiler(>=6.4)` in `ContentView.swift` turns it on by itself once the workflows move. |

## Behaviour changes to know about

- "View details" is gone from the mobile Home banner; the whole banner opens the title.
- Automatic subtitle timing is on by default and ignores differences under 300 ms. Timing by listening is off by default; turning it
  on downloads a speech model from upstream's GitHub releases.
- Styled subtitles are on by default.
- Desktop seeks are exact now. Before, a skip landed on the nearest earlier key frame, which was quicker but could miss by seconds.
- An audio failure in mpv on desktop is reported as a playback problem. Upstream ignores it.
- Desktop keeps its cache in its own `Nuvio Z` folder. It used to share official Nuvio's, and upstream now deletes other versions'
  files there. The old cache is left behind once.
- "Test notification" is gone from settings.
- The desktop build needs Java 25 (compile, tests, packaging). The Windows app already shipped on it.

## Verification

All CI passes:

- Desktop `b769c5fb`: tests and Windows MSI (run 51597967019).
- Mobile `dcdb66289`: Android tests and debug APK (51616444595), iPhone device framework and unsigned app (51616444587, third attempt; the
  first two never got a Mac).

The iPhone app needed two fixes after the merge: explicit C strings in `AudioSyncNativeBridge.swift`, and the iPhone Duo guards above. The
simulator framework is only linked on a manual `iOS build` run, so that is still open before a stable release.

`TraktHistoryServiceTest`, "removing a movie by tmdb id leaves a show with the same tmdb id alone", failed once (51608892604) and passed on the
commits before and after with no Trakt change between them. Cause not found; watch it.

Not done: no phone, iPhone or installed desktop app has run this yet. The Trakt rebuild needs a real account and a second profile.
