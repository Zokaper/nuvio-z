**2026-11-11 release follow-up:** desktop 0.1.31-alpha-z3 is published. Mobile packaging retries as 0.6.2-z4 after the unpublished z3 candidate failed its iOS release link; no additional runtime features are included. Physical retest remains pending.

**2026-11-10 critical recovery hotfix:** desktop takes mobile's existing realtime recovery,
retains protocol/hold state on reconnect, and refreshes the durable party after sleep. All Kotlin
platforms show a brief confirmed reconnect status. No stall monitor, automatic player fallback,
failover-position changes or OS link monitor is included. S15 records the headless-start crash fix.
Hardware acceptance remains pending (maintainer reports no new tests).

# Nuvio Z Feature Ledger

**2026-12-27, changes to existing rows (unreleased; device results in `Nuvio Z/DIAGNOSTIC-2026-12-26.md`):**
S8: a guest is told "<host> went back to the lobby" for ten seconds when the host closes the player. P12: in Instant, an episode picked in
the player's own list plays straight away on Windows too, as it did on phones. D24: Home's offline notice shows with or without downloads,
takes the banner's place when the app was opened without internet, and only after `OfflineNotice` is sure; being taken to Downloads by one
failed attempt is gone. C22: Trakt, Simkl and MDBList are only offered in a build that has the app's key for them (`TrackingOffer`).
No acceptance cell is promoted; nothing of this has run on an iPhone.

**2026-10-29 S3 recovery follow-up:** guest native loads defer their initial position until
the local duration is available to Watch Together's seek guard. Social capability timeouts
remain retryable rather than reading as a confirmed server disable. Desktop's 500 focused
tests and native mpv held-EOF reproduction pass; installed two-client acceptance remains
open. [Trace and verification](WATCH-TOGETHER-EOF-OUTAGE-2026-10-29.md). No new feature or
platform acceptance is claimed.

**2026-10-28 S3/S6 guest-source repair (code; device retest pending):** guests may explicitly choose
their own source without changing the host's source, including collaborative parties. A playable
choice completes local realization and lobby readiness; material timing differences produce a
brief player notice rather than a permanent banner. Actual filenames take precedence over AIO's
parsed title when matching releases across addon configurations. Source-picker guests do not enter
the host's buffering hold. Failed episode matching offers the party's new episode and preserves
manual picks through P2P consent. Desktop/mobile share the fix; no platform acceptance cell is promoted.

**2026-10-20 language port and upstream integration:** C25 records the new per-title language model;
Advanced Setup (W12) now includes its three Language pages. Mobile and desktop implementations
are complete, with compiler, pure-suite and render evidence in STATUS. Mobile inherits 0.6.2-beta
and desktop 0.1.31-alpha. No installed acceptance is promoted by this sync; the maintainer reports
no additional testing. Existing iOS Social/Watch Together defer cells remain unchanged.

**Revision 20 is Social V2 (2026-10-18, branches `claude/social-v2` / `claude/social-v2-design`, unreleased).** New rows S12-S17 (Inbox, friend profile and switches, Social settings + Home shelf, desktop tray and Start with Windows, Android push, recommendations); S11 brought up to date. S1, S2 and S5 move to iOS `yes` on the maintainer's on-device test of Social on 2026-10-18. The Watch Together rows (S3, S4, S6-S10) and every new row keep iOS `**defer**` until an iPhone has been seen doing them.

**2026-10-18 iOS install flow released (C21/C22):** mobile 0.5.4-z3 and Installer 3 for Windows and
universal Mac are published. The maintainer confirmed installation on a friend's phone, a successful
renewal-automation smoke test, and announcement of the update. The 94 → 95 update, reopen and data
retention also passed. Long-duration expiry proof remains waived; see `STATUS.md` for acceptance details.

**2026-10-13 iOS setup 2.1.1: Re-sign SideStore (C20):** Settings and the finished page gain a page for a SideStore
that has itself expired: it reinstalls SideStore through iloader over the expired copy (same Apple Account), with the
phone and pairing file shown live. The assistant still never signs anything or sees Apple credentials.

**2026-10-13 iOS setup 2.1: daily auto-refresh (C20):** a 13th checklist step walks the user through a Shortcuts
automation that connects LocalDevVPN and runs SideStore's Refresh All Apps every night, plus a second one that
disconnects LocalDevVPN, so a free account's 7-day signature is renewed without anyone remembering. It is also
reachable from Settings (and the finished page) without a cable, for phones set up before it existed. The shortcut
link is hosted (`distribution/sidestore/ios-setup-autorefresh.json`); until one is published the step shows how to
build the shortcut by hand.

**2026-10-05 iOS setup assistant v2 (C20):** the wizard is now a live checklist that detects the iPhone, trust, Developer Mode,
LocalDevVPN, SideStore, Nuvio Z and the pairing file by itself, places SideStore's pairing file, downloads a pinned and
checksum-verified iloader (never bundled) and shows a scan-to-add source QR. Only Apple sign-in, developer-profile trust,
SideStore notifications, SideStore's first refresh and adding the source stay human steps - see the C20 row and `STATUS.md`.

**2026-10-03 shared Social switch:** W8's on/off is now one value per profile across platform families
(backend `profile_preferences`), no longer two family-blob values - see the W8 row. Every other setting stays per family.

**2026-10-02 release-mode freeze:** current device-QA pair is mobile Debug **75** and desktop
Debug **81**, with final owned auth/session corrections. Both full Kotlin matrices pass;
installable debug artifacts are built and independently hash-verified. No additional recent
hardware acceptance was reported by the maintainer. iOS Social/WT cells remain `defer`;
Downloads retains its implemented device-wide background architecture and prior device
success, with current-head lifecycle/offline acceptance still required. Performance is
post-release. Exact frozen SHAs/artifacts/recent missed checks: `Docs/RC-DEVICE-QA.md`.


**2026-10-01 physical retest:** the new diagnostic IPA and durable-Away desktop host pass
foreground reconnect recovery per the maintainer. Home pauses; lock remains an acceptance blocker
despite visible Away. Return readiness now uses fresh player evidence and the existing short recovery settle.
The build-only stable MSI did not capture host logs; exact lock eligibility inputs remain unproven.
Shared host hold ownership/retry fixes, readiness withdrawal and new diagnostics/regressions apply
to Android, iOS and desktop. Mobile debug 74 and desktop debug 80 are published with all four
package hashes verified,
after 3,395 mobile host and 416 desktop focused tests pass. Logged Home/lock physical acceptance
remains pending; the old release MSI did not capture the needed host policy inputs.

**2026-09-30 final WT RC follow-up:** maintainer's mobile 72 / desktop 78 physical run passes
Android guest behavior; iOS Home/Away pause and foreground reconnects remain open. Durable Away
now participates in the host hold policy with the existing ten-minute lease and return clearing;
the minimal host policy is merged to desktop. The missing Away invalidation trigger is fixed in
a locally tested migration deployed to the Z project. Mobile reconnect recovery preserves useful
protocol evidence and adds persistent iOS socket diagnostics. The 22:08 diagnostic retest exposes
a missing WebSockets setup in the probe (23 failed opens). The corrected 23:06–23:12 capture
shows return-triggered socket loss, competing channel rejoin/replacement and an interrupted
heartbeat carried into a healthy socket. Mobile fixes retain SDK-owned rejoin, restore receive
callbacks, re-send the pending heartbeat for a real acknowledgement, and guard stale lifecycle
return publications. Installed desktop debug 79 predates the merged Away policy; final host
acceptance requires a build containing it. Neither iOS blocker is declared
physically cleared. Evidence and remaining gate: `IOS-WATCH-TOGETHER-RC.md`.

**Revision 19 is the iOS / Watch Together hardening branch (2026-09-29).** S1/S3's
physically reproduced iOS lobby, paused-guest, background-return and Social error paths
have code fixes and a bounded backend Away lease. Shared WT diagnostics now correlate command
creation, RPC, receipt, execution and seek landing. Desktop receives applicable shared changes.
The iOS cells remain `**defer**` until the combined physical QA; a compile and pgTAP run do not
turn those cells into `yes`. Neither stable nor Phase 10 changes here.

**Revision 15 is the Phase 9 release-gate pass (2026-09-28).** D24 loses the Downloaded badge (removed at closeout; the On this device block says it) and records that the first-launch folder migration has not been watched on a device yet. D22 records that desktop never holds a download for a metered connection. The "cannot cancel a preparing batch" limitation is struck: Phase 9 deletes a discovering batch (physically on Android). Phase 9 is **done, release gate pending**; the two physical checks it still owes are in §12 Open.

**Revision 14 is the Phase 9 closeout (2026-09-27).** Downloads Redesign gets its rows: **D17-D24**, **W11** and **C21**. **D1, D3 and D4** (the download presets and their picker and editor) are superseded by D17/D18 and move to §11. **D16** moves to the final Phase 9 iOS model: a handover window of 30 and no "Downloads at once" on iOS, with the ~42-episode locked queue as its physical evidence. Every Phase 9 row reads `debug`: it is on the `debug-v*` line only (mobile `.63`, desktop `.72`), and **no stable build carries it yet**. What each row has been physically seen doing is stated in the row; everything else is test- and render-verified only.

**Revision 13 is the Phase 8 closeout (2026-09-24).** D16 moves to `.48`: the submitted-window
background transfers are physically verified on an iPhone (downloads continue while locked, `.46`
and `.47`), and `.48`'s fixes for a resumed 206 and finished-task re-attachment are CI-verified only.
The TV phase is renumbered **Phase 9 → Phase 10** throughout, because Downloads Redesign is now Phase
9. **No stable mobile release follows Phase 8.** Mobile stable waits for Phase 9's gate
(`ROADMAP.md`). Nothing in the Social and Watch Together iOS cells moves: they stay `**defer**` until an iOS hardware pass,
which is on the mobile stable release gate together with the `NowPlayingController` transport
bypass and iOS `engineReadiness`.

**Revision 12 adds C20, the portable Compose Desktop iOS setup wizard.** It replaces the terminal
bootstrap as the intended onboarding path while retaining both scripts as advanced fallbacks.

**This file is the canonical answer to "what is Nuvio Z".** Every feature Nuvio Z adds on top of
vanilla Nuvio has a numbered row here, with its state and the platforms it exists on. It covers all
three clients; `STATUS.md` remains the working handoff and records *how* each change was made and
what is still unverified.

Base: NuvioMobile `979d5680` (2026-07-29), which is **205 commits behind** `upstream/cmp-rewrite`
as of 2026-08-23 - run `scripts/upstream-drift.sh` for the current distance. 245 commits in
`nuvio-z`, 176 in `NuvioZDesktop`, 12 in `NuvioZWeb`. Last updated 2026-09-28 — **revision 16**.
Revision 8 set the Android, iOS and TV **targets** for Phase 6 and the TV phase (Phase 9 then, Phase 10 now) and left the state column
stale, because desktop had since shipped `0.1.23-alpha-z2` and hotfixed through `z6` while 57 rows
still read `**branch**`.

**Revision 18 is the pre-release upstream sync (2026-09-28, branch `claude/pre-release-upstream-sync`).** Mobile moves to vanilla `0.5.4-beta`, desktop to `0.1.26-alpha`; the record is `Docs/UPSTREAM-SYNC-0.5.4.md`. No cell changes: every Z feature survives, and the vanilla features that arrived (new player controls, credit skipping, custom posters, shuffle, MDBList, desktop Picture-in-Picture) are not Z features. Two Z seams moved: Watch Together gains an entry in upstream's new default controls layout (the legacy layout keeps its header button), and the Social recovery (revision 17) and the V2/V3 patches are carried onto the synced base. Upstream still has V2 and V3, so both patches stay `drop-at-next-sync`.

**Revision 17 is the social session recovery (2026-09-28, branch `claude/social-session-recovery`).** No cell changes. S1/S2's Social tab could stay on "Sign in to your Nuvio account" or "JWT expired" until a restart, because the Z exchange read the official token without waiting for it to settle or checking its expiry, and activation never retried. It now waits, refreshes and recovers by itself. Two vanilla bugs underneath it are patched as `drop-at-next-sync` (`Docs/VANILLA-BUGS.md` V2, V3): an expired token no longer signs the app out, and each desktop install keeps its own official login. Test-verified only; nothing here has been watched on a device yet.

**Revision 16 is the mobile release-hardening pass (2026-09-28).** The two iOS Watch Together adapter items in S3 and §12 are fixed in code (lock-screen routing, `engineReadiness`). No cell changes: nothing here has been seen on a device yet, and the iOS Watch Together cells stay `**defer**` until the physical pass is reported.

**Revision 11 is the Phase 6 closeout (2026-09-21).** S1-S8 move to `AND yes`: the Social tab, presence and Watch Together have run on the S25 against desktop in both directions, Away and the phone layouts included. Their iOS cells move from `port` to `**defer**`, not to `yes`: the same shared implementation is present and the iOS build is green in CI, but §12 forbids an iOS Social/Watch Together `yes` on the strength of a compile, and two iOS adapter items are open (see the closeout note in §0). S14-S16, W8 and W9 read `port` although the code had arrived with the convergence merge; a drift check against desktop finds those files identical, so they are `yes`. W10 is `AND yes`; its iOS text claimed an adaptation that does not exist and is corrected.

**Revision 10 records Phase 6 Stage B without promoting a target to verified.** Mobile now has the
canonical Z Supabase configuration, separate in-memory Z session client, Social-off runtime gate,
and the converged Social/Watch Together core. Android compilation and host tests are green and the
public client reached the canonical capability RPC. The `port` cells below deliberately remain
targets: authenticated profile/session/Realtime behavior and the mobile product surfaces still
need device verification and later Phase 6 stages; iOS has neither compiled in macOS CI nor run on
hardware for this branch yet.

**Revision 9 is that sweep, done in Phase 6 Stage A.** Every `**branch**` row whose `DSK` cell reads
`yes` is, by construction, in the `z6` build — desktop's `Dev` tip *is* the `z6` version bump, so
everything merged before it shipped. Those 54 rows now read `shipped **DSK**`, a new state that says
released-on-desktop-only rather than overloading `shipped`, which the legend defines against the
mobile line. Three rows still read `**branch**` — **D11** and **C9** (mobile) and **C19** (web) —
because desktop's release line never carried them. Shipping is not verification: rows whose text says *unverified on hardware* keep
saying it.

The sweep also turned up **three** rows carrying the exact defect the Phase 2 audit fixed for
**P11** — a missing cell shifting every value one column left. **C17** and **C18**, whose own text
says *(desktop only)*, read `AND=n/a iOS=yes DSK=n/a` and are corrected to `AND=n/a iOS=n/a DSK=yes
TV=n/a`. **C19**, a web updater fix, read `AND=n/a iOS=n/a DSK=yes` — and that stray `yes` was the
**TV** cell, so a shifted column was one step from recording a web-only fix as a desktop release. It
is corrected to `AND=n/a iOS=n/a DSK=n/a TV=yes`. All 88 feature rows now have eight columns, and
that is worth asserting on edit.

**Audited 2026-08-23.** Every `feat:` and `refactor:` subject in all three repositories since its
fork base was mapped to a row here: 39 subjects in `nuvio-z`, 38 in `NuvioZDesktop`, 7 in
`NuvioZWeb`. Three desktop-only features had no row and were added - **P11**, **C17**, **C18**.
Everything else already had one. The audit also turned up two live faults in the web updater, now
fixed and recorded in **C5** and **C19**.

> Nuvio Z is a **mod** of Nuvio: a bounded, named set of patches that rides on a stated vanilla
> base. Vanilla features arrive by inheritance, not by re-implementation. See `Docs/UPSTREAM.md`.

## How to read this

**State**

| | |
| --- | --- |
| shipped | in a published release, through `0.4.14-beta` |
| shipped **DSK** | released on the **desktop** line, `0.1.23-alpha-z2`..`z6`, and still unreleased on the mobile line. Swept in Phase 6 Stage A, 2026-09-17: 54 rows moved here from `**branch**`. The state column is one cell for a row that spans four clients, so where a feature has shipped on one line and not another, this names which. Read it with the platform columns, which carry the per-platform truth |
| **branch** | built and unreleased. After the Stage A sweep this means *unreleased everywhere*, and only **D11**, **C9** (mobile) and **C19** (web) still carry it — desktop's release line never carried them, so `z2`..`z6` did not ship them |
| **held** | built and deliberately not enabled |
| removed | built, then withdrawn; kept here so nobody re-derives it as missing work |

**Platforms** - `AND` Android, `iOS`, `DSK` Windows desktop, `TV` Tizen + webOS.

| | |
| --- | --- |
| yes | present |
| **port** | planned for that platform, and **not built there yet** - a target, never a claim |
| **defer** | that platform is targeted, but this feature is deliberately deferred or unresolved there. The reason is in the row |
| **publish** | the platform participates as a *producer only* - it emits the data, and never renders or browses it |
| **no** | deliberately absent - the reason is in the row or in `nuvioweb/docs/Z-PORT-MATRIX.md` |
| n/a | the feature is that platform's own infrastructure |

`**defer**` and `**publish**` were added 2026-09-17, when Phase 6 set the Android/iOS targets and
Phase 10's TV target was decided early. They exist so a *planned* state can be recorded precisely
without touching what a platform actually has today. **`port`, `defer` and `publish` are all
targets**: a row only becomes `yes` in the same commit as the code that makes it true.

**`v1`** - the **target** state: does this feature ship in the first real release? Added 2026-09-04
in Phase 0 of `ROADMAP.md`. The State column says what exists; this column says what is *intended*.

| | |
| --- | --- |
| ships | in v1 |
| **held** | built, deliberately off, and a decision is owed before release. No feature is currently held |
| dropped | not in v1. The reason is in the row and in §11 |

**The desktop/mobile v1 gate covers Windows, macOS, Android and iOS.** Desktop is already live;
Android and iOS launch together as mobile. Tizen and webOS remain product targets, but their build
and distribution gate belongs to Phase 10 rather than Phase 7. A TV `port` target therefore does not
block the desktop/mobile release-engineering phase.

> **Superseded 2026-09-17.** This paragraph used to end: "`ships, **desktop**` on **S3** is the one
> platform-split target: Watch Together stays desktop-only, per Phase 5." Phase 6 was rescoped to
> carry **both** Social and Watch Together to Android and iOS, so S3 is no longer desktop-split. The
> platform split that remains is TV, which is excluded from Watch Together entirely.

**The TV column now carries a target** *(set 2026-09-17; it previously said "carries no target on
purpose")*. Phase 0 left it unset so that Phase 10 could cherry-pick the whole list, but that left
the ledger unable to answer what the television is *for*, which is a product question and not an
implementation detail. So the target is recorded here now and Phase 10 still owns building it, the
remaining per-feature judgement calls, and `nuviozweb/docs/Z-PORT-MATRIX.md`, which stays the better
answer for how a given feature has to change on its way to a television.

The TV target in one line: **playback in full, Social as a producer only, nothing interactive.**
Classic/Streamlined/Instant, ranking, failover, quality, the preferences that make sense on a TV,
automatic audio/subtitle selection, enhanced loading and next-episode all `**port**`. Downloads, Z
source setup, the full theme system, the Social tab, friends management, profile editing, the inbox
and Watch Together are all `**no**`. The presence and activity rows are `**publish**`: watching
something on the television publishes Watching Now and Recently Watched so friends on desktop and
mobile see it, and the set displays none of it, respecting the profile's existing Social and privacy
configuration rather than carrying a Social settings UI of its own.

> ⚠ **Three rows are still missing a platform cell**: **C17**, **C18**, **C19** carry six
> columns where the table has seven, so at least one platform value is absent or shifted. Do not
> read those three rows' platform columns until they are corrected; they belong to whichever
> phase owns them.
>
> **P11 and P12 were corrected in Phase 2**, which owns the playback area they sit in. Both were
> missing their **iOS** cell, which had shifted every value after it one column left - so P11
> read `AND=n/a iOS=yes DSK=n/a` for a feature whose own text says *desktop only*. P11 is now
> `AND=n/a iOS=n/a DSK=yes TV=n/a`; P12's transition lives in `commonMain`, so it is
> `AND=yes iOS=yes DSK=yes TV=n/a`.

**iOS carries a standing caveat.** Everything in `commonMain` applies to iOS in principle, and
**iOS compiles** - the Kotlin framework and the Xcode app both build in CI, unsigned, since
`21fd0d20` and `43155318` on 2026-08-25. But it has never been *run*: no signing, no installable
build, nobody has held it. An `iOS: yes` below means "shared code, no iOS-specific gap", not "seen
working". See §12 and Phase 7 of `ROADMAP.md`.

**Rule:** a new Z feature is not done until it has a row here with its platform column filled in.

---

## 0. Social and Watch Together (unreleased, feature-gated)

> **Platform targets set 2026-09-17, when Phase 6 was rescoped to "Social + Watch Together to
> mobile".** Every row here now targets Android and iOS in full. Three things to read correctly:
>
> - **`port` on AND/iOS is a target, not a claim.** S1, S2 and S3 previously read `yes`/`yes*` on
>   mobile. That was wrong: the code is present but calls the official `api.nuvio.tv` client, which
>   hosts none of the `social_*` or `party_*` RPCs, so none of it has ever functioned on a handset.
>   They are corrected to targets here and become `yes` only in the commits that make them true.
> - **Watch Together is no longer desktop-only.** The `ships, **desktop**` v1 target on S3-S8 is
>   retired. The phase rests on an inspection: all 35 Watch Together files are in `commonMain` with
>   no desktop dependency, and party code reaches the player only through `PlayerEngineController`,
>   whose `samplePositionMs()` and `seekToExact()` were written for this. Mobile reuses that core
>   rather than growing a second implementation.
> - **iOS carries one deliberate deferral**, and it is not in this section: the built-in Z
>   source/addon setup flow (§5 **W-rows**). It does not affect anything here - iOS inherits a
>   configured source set through the existing per-profile addon sync.
>
> TV takes nothing from this section except S2, as a `publish`-only producer.

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **S1** | **Mutual friends and social profiles** — stable profile-UUID identity, unique handles, requests, removal, separate live/recent privacy controls, private Realtime invalidations and offline feed cache. **AND/iOS corrected to a target 2026-09-17:** mobile carries `SocialRepository`, `SocialModels`, `SocialScreen` and `HomeSocialSections`, but they call the *official* `SupabaseProvider` (`api.nuvio.tv`), which hosts none of the `social_*` RPCs, and the gate, preferences, notifications, presence session and presentation layer are absent — so this has never functioned on a handset and `yes` was a false claim. Phase 6 target. **TV `no`:** friends management and profile editing are not a television surface. **iOS `yes` 2026-10-18:** the maintainer tested Social on an iPhone (Debug 96-99) against Android and desktop, and it works. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **S2** | **Watching Now and Friends Recently Watched** — sanitized 20-second playback presence with a 90-second server TTL, permanent idempotent watched events, consecutive episode runs, Home rows and the Social tab. Provider imports never create activity. **AND/iOS corrected to a target 2026-09-17** for the same reason as S1 — the code is present but points at a backend with no `social_*` RPCs and has never published a real event from a handset. Phase 6 target. **TV `publish`:** watching on the television publishes Watching Now, playback/presence state where supported, and Recently Watched on completion, so friends on desktop and mobile see it; the set renders none of it and respects the profile's existing Social/privacy configuration rather than carrying a Social settings UI. Phase 10 target; see the open master-social-control question there. **iOS `yes` 2026-10-18:** the maintainer tested Social on an iPhone (Debug 96-99) against Android and desktop, and it works. | shipped **DSK** | ships | yes | yes | yes | **publish** |
| **S3** | **Watch Together** — private eight-profile lobby, invite codes, independent source fingerprints, host/collaborative commands, deterministic host transfer, and a timing plane carried between clients over the party channel: positions paired with the instant they were read, a host-anchored clock, and play and seek scheduled at a shared instant. The host picks a source and then starts the party as two separate presses, so nobody leaves the lobby until the host says so. Desktop only so far; verified 2026-09-03 against a live two-profile party (both members reached `ready` on one source, `status=playing`). **Rescoped 2026-09-17: no longer desktop-only.** Phase 6 carries Watch Together to Android and iOS in full — creation, joining, Direct/Ask/Off, invites, lobby and readiness, independent per-client source matching and realization, synchronized playback, host vs collaborative control, episode handoff, in-player UI, connection/status UX, reconnect and recovery, host transfer and complete lifecycle. The durable core is reused, not reimplemented: all of it already lives in `commonMain` with no desktop dependency. **AND/iOS corrected to a target:** mobile's `features/watchparty` is a three-file stub from 2026-09-01/02 wired to the wrong backend and has never worked — Phase 6 deletes it and merges desktop's across. **TV `no`:** deliberately excluded, and not a Phase 10 target. | shipped **DSK** | ships | yes | **defer** | yes | **no** |

| **S4** | **Party episode handoff** *(desktop branch, unverified on hardware)* - the host advances the party to the next episode through the existing `party_change_content_v2`, one accepted content generation at a time; every client matches the equivalent source locally, publishes readiness and passes the existing barrier, then swaps episode **in place** with no route, controller or HWND teardown. Manual next, autoplay-next and the episode picker converge on one content-change path. The countdown is **host-only** - guests follow rather than choosing. The host's `PlaybackMode` decides how the *host* picks the source; guests never get an ordinary chooser. | shipped **DSK** | ships | yes | **defer** | yes | **no** |
| **S5** | **Social presentation of its own** *(desktop branch, unverified on hardware; redesigned 2026-09-15)* - Watching Now and Friends Recently Watched are two distinct components over shared low-level primitives rather than reuses of `TitlePresentationCard`, so a friend's history reads as ambient social activity and stays visibly subordinate to the viewer's own Continue Watching. Friends' activity is a **per-friend timeline** (redesigned 2026-10-06 from rendered candidates): within each of Today / Yesterday / This week / Last week / Earlier, one card per friend whose titles form a sideways-fanned deck of 16:9 stills (a title two friends watched in the same bucket is its own card), with the bucket label inside the grid so short buckets share a line; backdrops are hydrated locally from metadata because activity events carry none. It pages automatically. Watching Now cards are 16:9 in the Social tab. Watching Now is identity-first (avatar with a playing/paused dot, progress on the artwork) and never merges two people's sessions by matching content. Its tonal action follows the effective join policy and the outgoing request - Join, Ask to join, Requested, Joining…, In your party, or nothing. **iOS `yes` 2026-10-18:** the maintainer tested Social on an iPhone (Debug 96-99) against Android and desktop, and it works. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **S6** | **In-player Watch Together panel** *(desktop branch, unverified on hardware)* - the header button only opens a panel; it never creates a party. The panel has a state for every situation, including not being in one: unshareable source, idle with **Start a party**, starting, start failed with Try again, connecting, active (host or guest), in a party elsewhere, and ended. Active shows one connection chip (Live / Reconnecting… / Delayed / Offline), people with plain-language status, inline invites with a sent state, host settings written as switches, **Who can join** (Direct / Ask / Off, optimistic with rollback - moved off the player header), a Leave that says who becomes host, and an End that asks inline. | shipped **DSK** | ships | yes | **defer** | yes | **no** |
| **S7** | **Ask-to-join lifecycle** *(desktop branch, unverified on hardware)* - an outgoing request is a process-owned store that survives tab changes, the lobby and the player: pending with an expiry ring and Cancel, declined / expired / friend stopped watching with Ask again, and accepted as a 3s countdown while browsing or an explicit Join / Not now inside your own player, handing off through a lobby hero and loading line that name the person. The request is bound to the profile and token that sent it and is cancelled as that profile at every identity boundary (profile switch, sign-out, Social off, wipe, capability loss). Backed by `social_join_request_status`, `social_cancel_join_request` and a broadcast trigger for immediate delivery to both sides (deployed to `pzbpghmmordvzcfbayoh`). | shipped **DSK** | ships | yes | **defer** | yes | **no** |
| **S8** | **Party status pill** *(desktop branch, unverified on hardware)* - one debounced line over the video about what the party is waiting on, with at most one action, projected by a pure priority table: a guest's own source or episode handoff (Choose source), a too-short version, the host choosing, the start gate (Start anyway), a stall hold seen from both sides (Don't wait), host buffering, catching up, an incoming request (Let in / Decline), an outgoing request (Cancel), reconnecting, offline, and **Paused by**. Pause is a condition, not a toast, and a host stall hold travels on the timeline tick (`PartyTick.hold`) so it is never read as a person pausing. Compacts rather than hiding when the chrome fades. | shipped **DSK** | ships | yes | **defer** | yes | **no** |
| **S9** | **Timeline-safe party source authority** *(both branches, hardware-verified 2026-09-20 for the seek/readiness half)* - the invariant is **different URLs are fine, different timelines are not**. The host defines the party timeline, so a host whose chain lands on the same authoritative release (renewed URL, re-mint, same torrent file) retries locally and the party never moves, while a host that genuinely leaves its release advances `sourceGeneration` and takes everyone with it. A guest's failure never changes the authoritative source: it may silently fall back only to a source proven timeline-compatible, and otherwise stays in the party, withholds readiness and is offered the source UI rather than reporting a ready it cannot honour. Duration agreement is a contradiction check, never a proof. Seek-caused buffering is resolved by **positive readiness** - everyone stays paused, lands on target, republishes post-seek readiness, and the existing play barrier resumes the party together - with the exit named in the log as `all-ready`, `dont-wait`, `ceiling` or `degraded`. The startup watchdog no longer freezes for a party hold until the source has proven viability through real media progress, so a dead source cannot become immortal behind the start gate; a parsed duration, a reachable URL and a party-commanded seek are explicitly not proof. **Manual host selection is authority:** a host picking a different release from the sources panel advances the party even at the `EquivalentMedia` tier, while re-picking the party's own release, any automatic path, and any guest's pick all keep the full duplicate test. Hardware run 2026-09-20 (Android `z1.35` + desktop `z6.56`, both seek directions): every barrier resume was `all-ready`, the 12 s ceiling never fired, worst wait 8.5 s. **Real source-failure paths are unverified** - they cannot be forced reliably and are trial-by-fire from normal usage. | **branch** (AND + DSK) | ships | yes | **defer** | yes | **no** |
| **S10** | **Away, and “Pause for away users”** *(both branches, unverified on hardware)* - a member who backgrounds the app, locks the screen or dismisses a picture-in-picture window into the background is **Away**: still in the party, deliberately not watching. It is explicitly not disconnected, buffering, leaving, a source failure or evidence about the host. Before this, `ON_STOP` paused the engine and all the party could see was a member that had stopped reporting `playing`, so the stall guard read somebody pressing Home as a stalled stream, held the party and abandoned them at the hold ceiling - and `ON_START` then resumed them at the stale frame for the drift tracker to drag forward. **Picture-in-picture is not Away:** the lifecycle arrives as a snapshot with a monotonic sequence rather than as events, so the four callbacks a PiP transition delivers in an unguaranteed order cannot flap Watching↔Away, and a late callback is dropped whole. **Returning never resumes at the stale local position:** the party's content and source generations decide between a catch-up and a realization, and an unchanged generation means the open stream is still the party's - no realizer reset, no route disposal and no re-resolution. Return deliberately withdraws stale peer readiness through catch-up/channel recovery, then republishes fresh engine readiness; the host uses the existing 400 ms settle and 12 s ceiling. The catch-up is the existing `partySeekPlan` and barrier park, taken at a known moment instead of waited for. **“Pause for away users” is a host switch separate from “Pause when someone buffers”**, defaulting off, with its own reactor and its own held list so neither hold can release the other; the status pill says *Waiting for … to return*, never *Buffering*. A host's own absence pauses the party whatever the switch says, because the host is the clock, and it is issued as a real command so it is ordered and attributable. **Host authority is untouched** - Away persists the bounded `away_since` lease through the member RPC, with authority-plane invalidation on entry/return/expiry; transfer stays `party_transfer_stale_host`. Member rows are `Watching` / `Away` / `Buffering` / `Reconnecting` / `Offline`, with transport outranking Away. On the wire: two additive optional fields, no protocol bump, and the shipped desktop release decodes every message unchanged. Desktop produces no local Away by design - window focus is not somebody leaving - but consumes every part of it. | **branch** (AND + DSK) | ships | yes | **defer** | yes | **no** |
| **S11** | **Social pop-ups** *(Social V2 branches, unverified on hardware)* - friend requests, party invites, requests to join your playback, and "a friend started watching" for friends with Notify on, each shown once per profile per device (`SocialPopupLedger`, shared). **Desktop:** Steam-style cards in their own always-on-top corner window, whether Nuvio is in front, behind or in the tray, with per-kind switches and an over-fullscreen switch; a click opens the place in Social, or only dismisses while a video is on screen. **Phone:** the same card, compact, as an in-app banner under the status bar; tap opens, swipe up dismisses; not over the player, whose own social card says friend requests, invites and (mobile) a friend starting to watch. Desktop pop-ups queue (three on screen, the rest wait), hold while hovered and slide in and out. **2026-12-23** *(desktop `claude/tray-polish`, unreleased)*: one ready-made window instead of one per pop-up, so they slide smoothly; each is up five seconds counted from when it is seen, and an "is watching" older than 10 minutes stays in the Inbox unless the friend is still on that title. The phone's in-player social card is the same compact banner. Phone switches per device (Settings -> Social -> Notifications: master, friend requests, parties, friends watching, recommendations). Android system notifications are S16; iOS has none (no APNs on SideStore). | **branch** (AND + DSK) | ships | yes | **defer** | yes | **no** |
| **S12** | **Social Inbox and badges** *(Social V2 branches)* - stored events (`social_inbox_events`: friend accepted, friend started watching, recommendation, someone started a title you recommended) merged with the derived notices (friend requests, party invites, join requests) into one timeline, Unread / Read (including arrivals while open), marked read on open. Reached from an **Inbox** pill top-right of the Social tab: a right-hand panel over the dashboard on desktop, a page on phones. Unread counts badge the Social item on both navigation shells and the iOS native tab (`NativeSocialBadge`). Events expire after 60 days, recommendations excepted until watched or removed. Backend deployed 2026-10-16. | **branch** (AND + DSK) | ships | yes | **defer** | yes | **no** |
| **S13** | **Friend profile and per-friend switches** *(Social V2 branches)* - a full profile page with an HTTPS picture banner or recent-title strip, live status and Join / Ask, month shelves of shared history, and a "You two" column on desktop / tab on phones with together stats, Watched together, per-friend audience switches and Remove with confirmation. The Friends view adds **Sent** requests with Cancel and invite outcomes (`party_cancel_invite`). | **branch** (AND + DSK; compiled/rendered, device acceptance pending) | ships | **port** | **defer** | **port** | **no** |
| **S14** | **Social settings in the Social tab, and the Home Friends shelf** *(Social V2 branches)* - one page behind the gear beside Inbox (desktop panel / phone page), also reachable from Settings while Social is off. Watching Now, Recently watched and watching notifications each offer All my friends / All my friends, except? / No one, except? / No one, with separately remembered lists and a friend picker; enforced by the server on feeds, history and notices (`202610240001`, deployed). You can set an HTTPS profile banner under You. Home's live-first **Friends** shelf is switched by **Show friends on Home** (`z_features.social_home`, per profile, synced). | **branch** (AND + DSK; compiled/rendered, device acceptance pending) | ships | **port** | **defer** | **port** | **no** |
| **S15** | **Desktop tray, close to tray and Start with Windows** *(desktop Social V2 branch)* - the first close asks once whether to hide to the tray (the answer becomes a setting); hidden, the window and its composition are torn down, image caches cleared and the working set trimmed while Social keeps running for pop-ups (Stage T0: ~135 MB plus ~80 MB of WebView2 helpers after use). One Nuvio per install channel (`DesktopSingleInstance`): a second launch hands its links over and shows the window. **2026-11-10 hotfix:** configures the image loader before headless cache access, preventing a crash when the first window opens after a background start. **Start with Windows** (2026-10-18, installed builds only) is the channel's own value under the user's `Run` key, launching `--background`: straight to the tray with no window and no player / WebView2 warm-up until it is opened, Social started headless for the last profile used (never one behind a PIN). **2026-12-23** *(desktop `claude/tray-polish`, unreleased)*: one left click on the Windows tray icon opens Nuvio, the tray menu can pause pop-ups for an hour, and a window coming back from the tray comes to the front. | **branch** (DSK) | ships | **no** | **no** | yes | **no** |
| **S16** | **Android push** *(mobile Social V2 branch, unverified on hardware)* - FCM notifications for friend requests, party invites, join requests, friend accepted and recommendations, sent by the `social-push` Edge Function from `pg_net` triggers (`202610180002`); **deployed and switched on** (table, function and both vault secrets checked in production 2026-10-18). "A friend started watching" and "started your recommendation" are never pushed: in-app only. The phone switches of S11 gate it; a push for another profile, a switched-off kind or while Nuvio is in front is dropped. iOS has no push (SideStore, no APNs): banners and the badge only. | **branch** (AND) | ships | yes | **no** | **no** | **no** |
| **S17** | **Recommendations** *(Social V2 branches)* - details page -> three-dot menu -> **Recommend**: a friend picker (face grid on phones, list on desktop), an optional 280-character message, and **Sent** for friends who already have the title from you (deduplicated server-side too). The receiver gets a pop-up / banner / push and a **Recommended to you** card (one per title, every friend and note on it) that stays until they start the title or remove it, and the details page says "Recommended to you by ..." with the notes. The sender is told, in-app only, when the friend starts it. Backend `202610180003`, deployed 2026-10-18. The cards lead the **Inbox** (picked 2026-10-19 over the Social-tab feed, the Friends rail and a "For you" pill; a recommendation is not repeated as an Inbox card), and Social settings -> Home -> **Show recommendations on Home** (off by default, synced per profile) adds them as a shelf under Friends. | **branch** (AND + DSK) | ships | yes | **defer** | yes | **no** |

Both capabilities default off in the backend and must be enabled independently after migrations and staging checks. Letterboxd, provider-history ingestion, OS push and NuvioZWeb are intentionally outside this release. `yes*` retains the standing manual-iOS verification caveat.

> **Stage B foundation, 2026-09-18:** mobile now reads ignored/CI-provided
> `NUVIO_Z_SUPABASE_URL` and `NUVIO_Z_SUPABASE_PUBLISHABLE_KEY`, initializes only the canonical Z
> Auth/PostgREST/Realtime client, keeps its derived session in memory, gates runtime startup on the
> Social preference, and serializes repository JSON with `explicitNulls = false`. This is plumbing,
> not completion of S1-S8: the Android client compile and host tests pass and the public capability
> RPC is reachable, while signed-in profile exchange, authenticated Realtime, device behavior and
> every iOS claim remain unverified.

> **Mobile in-player surface, 2026-09-18:** S6 and S8 now have a phone rendering in `commonMain`
> (`MobileWatchTogetherPanel`, `MobilePartyOverlays`): the Watch Together room as a right-hand rail
> beside the landscape video, the status pill with its actions, and the in-player social card, all
> drawn from the same `WatchTogetherBridgeState` / `PartyStatusBridgeState` desktop's page draws and
> sending only the commands desktop's page sends. Built, compiled for Android, rendered at four
> landscape widths; **not yet run on a handset**, so the AND and iOS columns stay `port` until the
> Stage F physical pass rather than moving on the strength of a compile.

> **Mobile layout pass, 2026-09-21 (presentation only):** S3's lobby and S1/S2/S5's Social tab
> now have phone compositions in the shared `commonMain` files rather than the desktop layout at
> 411dp. The lobby picks one of four compositions from `NuvioWindowClass`: desktop two-pane and
> the tablet column unchanged; a **portrait phone** gets a compact hero with stage dots, the invite
> code as its own card, participant rows and a pinned action bar; a **landscape phone** (short
> height) gets two independently scrolling regions over a pinned action strip. Social chooses a
> phone density inside `socialFeedMetrics` (label headings, a row-shaped Watching Now card, a
> scroll-collapsing header that stays collapsed in landscape, a folded roster, join-by-code as a
> closing disclosure). No party, sync, matching or social behaviour moved; every desktop Social
> render is byte-identical before and after, and the lobby's desktop branches are the old code,
> moved verbatim. Render-verified at 320-891dp; the AND and iOS columns
> stay `port` until the Stage F physical pass, for the same reason as the note above.

> **Phase 6 closeout, 2026-09-21.** The `port` targets above are now `AND yes`. The claim rests on the device, not the compile: Android↔desktop parties in both directions (seek barrier, timeline-safe source authority, Away and its return, all on the S25), and the phone Social tab, lobby and in-player surfaces accepted on the S25. The iOS column reads `**defer**`: built from the same `commonMain` code and compiling in CI, with physical verification and two adapter items owned by Phase 8 - `iosApp/Player/NowPlayingController.swift` moves the player directly instead of through `PlayerExternalTransport`, so a lock-screen pause never becomes a party command; and `PlayerEngine.ios.kt` reports no `engineReadiness`, so starvation uses the buffered-ahead fallback. *(Both fixed in code 2026-09-28, mobile release hardening; physical verification still open.)* **Not walked, carried as QA debt (§12):** an Android↔Android party, doze after 10+ minutes, an incoming call and a Wi-Fi↔cellular handover mid-party, and the natural source-failure paths of S9.

⚠ **Every client publishing presence must omit nulls rather than serialize them.** The backend's
payload sanitizers now treat an explicit JSON `null` as absent (`202609110002`), but kotlinx defaults
`explicitNulls` to **true**, and before both halves landed a nullable field serialized as an explicit
null aborted `social_publish_presence` outright - S2 showed nobody at all. Desktop sets
`explicitNulls = false` on `SocialRepository`'s Json; a port must do the same.

---

## 1. Downloads

The largest area, and the one the TV app cannot have at all - NuvioWeb has no download stack, and
anything reading a completed local download there is a constant `false` kept only so shared
ordering stays identical.

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **D1** | **Download presets** - Saver / Balanced / Quality / 4K Low / 4K High, each with an editable target resolution, GB-per-hour cap, codec preference, HDR/Dolby-Vision policy, preferred audio language and a prefer-cached switch. Picking a preset is how any bulk download starts, so nobody hand-picks twenty releases. `mergeStoredPresets` + `RetiredBuiltIns` carry new built-ins to existing installs. Quality was originally 2160p at 4 GB/h, which rejected every real 4K source; it was split into 4K Low (8) and 4K High (15). **Superseded in Phase 9 by D17/D18; see §11.** | removed | dropped | yes | yes | yes | **no** |
| **D2** | **Size preference within a preset** - largest-under-cap, smallest, or `MID_RANGE`: the median of the candidates that actually fit, so a title whose sources all sit far below the cap still lands somewhere sensible. Sizes above the cap are excluded first so an unusable remux cannot drag the target up. | shipped | ships | yes | yes | yes | **no** |
| **D3** | **Preset picker dialog** - the app's own tokens rather than Material defaults, a subtitle naming exactly what will download, localised season chips with All/None, one card per preset with a plain-language summary, and **select-then-start**. Tapping a preset used to queue a whole season on the spot. **Superseded in Phase 9 by D17/D18; see §11.** | removed | dropped | yes | yes | yes | **no** |
| **D4** | **Preset editor** - dropdown chips instead of tap-to-cycle enum rows, a cap slider showing what it works out to for an episode *and* a film, switches carrying descriptions, and a confirmed **Reset presets** wired to a repository function that had no UI at all. Raw enum names like `AVOID_HDR` are gone. **Superseded in Phase 9 by D17/D18; see §11.** | removed | dropped | yes | yes | yes | **no** |
| **D5** | **Batch downloads and the unwatched-season scope** - movie, episode, whole-season and selected-season planning, plus **unwatched episodes only**: a part-watched season downloads from where you are, not from episode 1. The option hides itself when nothing is left, and a scope resolving to zero episodes says so instead of persisting an empty batch. | shipped | ships | yes | yes | yes | **no** |
| **D6** | **Downloads as a first-class surface** - promoted from a settings page to a top-level tab in the classic, adaptive and tablet nav bars, the desktop sidebar and the iOS native tab bar. Artwork-driven needs-attention / live / **Preparing** / on-device sections, per-title and per-season delete, live download state on movie and series entries, per-episode idle / preparing / progress / paused / failed / downloaded controls, and a configurable **Downloaded** section on the meta screen. | shipped | ships | yes | yes* | yes | **no** |
| **D7** | **A real queue** - explicit `Queued` state with persisted ranks, append-on-enqueue (a season batch no longer downloads in reverse episode order), menu-based reorder with preemption of the lowest-priority running transfer, retry with backoff, cancel and bulk delete. Menu-based rather than drag so it works with a TV remote. | shipped | ships | yes | yes | yes | **no** |
| **D8** | **Transfer integrity** - a finished byte loop only counts as complete when bytes on disk match an authoritative total, and a total is never inferred from a transfer that stopped early. `If-Range` validators, correct 416 handling, honest short and overrun outcomes on all three downloaders. | shipped | ships | yes | yes | yes | **no** |
| **D9** | **Pause as a first-class outcome** - split into User and System rather than swallowed as a cancellation, with automatic resume on app foreground, reload and connectivity recovery. A user pause is sticky and survives a queue nudge, a reclaim sweep and a restart. | shipped | ships | yes | yes | yes | **no** |
| **D10** | **The download-freezing family** - four faults behind downloads stopping near 80%: body reads with no deadline, transfers the queue had lost, a size cap firing mid-transfer on an already-approved source, and debrid links minted once and never refreshed. Plus a generation fence so a cancelled attempt's last callback cannot be applied to its replacement. | shipped | ships | yes | yes | yes | **no** |
| **D11** | **Android stall watchdog** - Android sat on OkHttp's hardcoded 60 s read timeout and ignored the configured stall timeout entirely, so a silent source held a slot. It now decides before the read timeout and reports a stall as a stall rather than as a user pause. | **branch** | ships | yes | n/a | n/a | **no** |
| **D12** | **Notifications and background scheduling** - an ongoing notification while any batch prepares, and JobScheduler/WorkManager transfers with user-initiated-job handling. A declined job used to throw straight out of `start()`. | shipped | ships | yes | **gap** | **gap** | **no** |
| **D13** | **Batch reconciliation** - deleting everything from the Downloads tab used to leave series pages showing phantom "downloading" episodes. Reconciliation runs on publish and on load-from-disk, so already-broken installs heal on next launch. `FAILED` is excluded so discovery failures stay reviewable. | shipped | ships | yes | yes | yes | **no** |
| **D14** | **Tappable downloads toast** - unwinds the nav stack back to the tabs so the Downloads tab is actually visible from the details screen you started at. Typed action rather than a lambda, so navigation stays out of `core/ui`. Duration 2.5 s to 5 s. | shipped | ships | yes | yes | yes | **no** |
| **D15** | **Desktop download E2E harness** - the real repository and the real downloader over a raw socket with injectable faults. 30 local scenarios plus opt-in real-TorBox runs. It reproduced four production faults before their fixes: permanent re-mint failure retrying forever, a hung provider holding a slot forever, a same-sized different file appended to the old part file and marked complete, and a truncated replacement accepted at its shorter total. | shipped | ships | n/a | n/a | yes | n/a |
| **D16** | **iOS background transfers and queue ownership** - downloads run as background `URLSession` tasks that survive screen lock and relaunch. The repository owns the queue, a live task is the only proof a download is running, and relaunch adopts the tasks that really exist instead of reordering. On iOS there is no concurrency cap: while the app is open the repository resolves and submits a window of up to **30** items (12 until Phase 9) from the one global queue, created in queue order with a priority hint, and the system runs them while locked (a task created from the background is discretionary and rate-limited, which is why `.45`'s one-at-a-time background chaining stalled until unlock; it survives only as best effort beyond the window). A force-quit requeues the window in place without charging attempts. `.44` ran two schedulers against one queue and started #3/#4 ahead of #1/#2; `.45` replaced it. Plus a Live Activity with one stable session and a queue summary in the foreground, which turns queue-level ("Nuvio Z Downloads / Downloading in background", no episode, percentage or counts) while the app is suspended, since nothing it could show there stays true. `.47` also stops the batch review from approving sources the debrid service has not cached (they could never resolve) and sends them to the manual source picker. `.48` matches native tasks by `taskIdentifier`, drops finished tasks before any inventory or start, and sizes a resumed 206 from `Content-Range`: `.46` had deleted a complete file that ended on a 206, then re-attached to the finished task as a fake live 100%. **Physically verified:** locked-screen continuation (`.46`/`.47`). **CI only:** the `.48` fixes. **Phase 9 made this the final iOS architecture** (maintainer, 2026-09-26, from the physical 57/58/59 comparison): holding tasks suspended (10a) and `HTTPMaximumConnectionsPerHost` (10b, per CDN host, not global) were both rejected, so iOS decides concurrency (~6 at once was observed) and **iOS has no "Downloads at once" setting**. The window went 12 -> 30 (`IosBackgroundTransferReconciler.SUBMISSION_WINDOW`) so a long season is handed over whole; a request that takes the queue past 30 shows "Keep Nuvio handy for big queues" once per app session. **Physically verified on the 30 model:** Modern Family S2 + S3, about 42 episodes, queued, phone locked, all complete and valid on return (maintainer, 2026-09-27). Not shown: a queue beyond 30, force-quit mid-queue, the `.48` checklist as a formal pass. Branches `claude/phase-9-ios-exp-10a` / `-10b` stay unmerged as the record. | debug (`.63`) | ships | n/a | yes | n/a | n/a |
| **D17** | **Download Mode** *(Phase 9)* - **Automatic** / **Assisted** (badged Recommended) / **Manual**, a profile-level policy **independent of Playback Mode**: every combination is valid, the preselected mode is only derived from the playback one. Automatic chooses under the user's rules and asks only when a decision is genuinely needed (over the size limit, the resolution missing, nothing cached); Assisted asks the quality and picks the best matching file; Manual picks the exact file and **never routes into playback**. Synced in its own `download_policy` payload (`DownloadPolicyRepository`), not in `PlayerSettings`. **Physically:** all three flows on Android (`.51`-`.54`); used on desktop and iPhone through Phase 9. | debug | ships | yes | yes | yes | **no** |
| **D18** | **Download preferences and calibrated size levels** *(Phase 9)* - preferred resolution, a size level, the pick rule, HDR range and what to do when a resolution is missing. Levels **Small / Standard (Recommended) / Large / Huge / Any size**, shown as GB per hour at 1080p and 4K: 1.2 / 3 / 6 / 10 and 4 / 8 / 14 / 18, no limit for Any (full table in `DownloadSizeLevels`, `DownloadPolicy.kt`). Calibrated from 3,521 cached files over 166 discoveries; Huge stops below REMUX at every resolution. **The stored and synced value for Standard stays `MEDIUM`**, so nothing resets. Presets migrate to the smallest level admitting the preset's cap (Saver / Balanced / 4K Low -> Standard, 4K High -> Huge). Debug builds log `size_sample` / `size_pick` lines for calibration: no URL, header, token, file or title names. Replaces D1/D3/D4. | debug | ships | yes | yes | yes | **no** |
| **D19** | **One download flow for every entry point** *(Phase 9)* - `DownloadFlowController`: the title-level Download (a film, or a whole show through the season chooser, **at every width**: the wide desktop hero had lost it, pinned by `TitleDownloadActionBreakpointTest` at 400 / 820 / 1280 dp), season and episode rows, long-press sheets, "Change" on the toast and queue rows, attention cards. Season chooser (Unwatched / All episodes plus a per-season checklist); the Assisted resolution sheet with per-season size estimates and "unavailable for N episodes"; Manual's download source list (a tap enqueues with Undo and never plays; uncached rows are disabled) and **Choose sources** for several episodes with Auto-pick remaining. Free-space warning before a batch; every delete confirms. Retired: `PresetDownloadDialog`, `PlaybackModeDownloadRouter`. | debug | ships | yes | yes | yes | **no** |
| **D20** | **Assisted background discovery** *(Phase 9)* - a season's sources are found in the background: the user may leave, Downloads shows the discovery's progress, and Android notifies when it is ready. The quality is then chosen once from exact sizes, or earlier with **Choose now with size estimates**, which persists and is never asked a second time; a real over-limit or missing resolution still reaches the normal decision. **Physically:** Android background discovery and the ready notification (`.54`); Choose-now visibility fixed after `.56`. | debug | ships | yes | yes | yes | **no** |
| **D21** | **Downloads screen and Needs you** *(Phase 9)* - `DownloadPresenter` is the one vocabulary (Finding a source / Queued / Downloading / Waiting / Paused / Needs you / Downloaded) for the screen, the Android summary notification and the iOS Live Activity, with attempts, errors and countdowns as detail on tap. **Needs you** has exactly four kinds of card, one per title/season and reason, with actions that fit them (Allow / Use nearest / Check again / Free up space / Choose sources), never a manual pick where one cannot help. Storage bar, a confirmed watched-episode cleanup suggestion, a season as one expandable queue row with its own totals, queue moves. **Phones:** under Library (Library / Downloads, the tab jitter fixed). **Desktop:** its own sidebar destination again; with nothing under way the library is the main content, and while work is active the queue and the library split the window. | debug | ships | yes | yes | yes | **no** |
| **D22** | **Device download settings** *(Phase 9)* - device-local, never synced. **Mobile data:** Wi-Fi only (default) / Ask / Always, with "Waiting for Wi-Fi" and **Download now anyway** on the row; the platform request carries the permission (Android job constraint, iOS `allowsCellularAccess`). **Downloads at once:** 1-4, default 2, on Android and desktop. **iOS has none**: the row and its Settings-search entry are hidden, because iOS decides concurrency (D16). **Physically:** Android mobile data vs Wi-Fi (`.53`-`.54`). | debug | ships | yes | yes* | yes* | **no** |
| **D23** | **One device-wide download engine** *(Phase 9)* - `DownloadStore` (one store for the device, per-profile views, desktop's per-profile payloads migrated and left on disk), `DownloadScheduler`, `SourceRealizer`, and `TransferHost` in place of seven platform members (Android in-process with system-pause recovery, desktop in-process, iOS system-owned). **Android:** a user-initiated job with a `dataSync` foreground fallback, a connectivity callback, one summary notification that stays for a paused queue (with Resume), a per-title "finished" notification and an atomic Pause all. **Fixed on evidence:** a transfer inherited a dead pooled HTTP/2 connection (`.52`'s Starting -> Retrying loop); an expired link threw away the partial file; season and notification progress had a moving denominator; a waiting retry blocked free slots. **Desktop:** one `HttpClient` per attempt, and the **60-second cut**: on the shipped Java 17 runtime `HttpRequest.timeout` stays armed for the whole body after a redirect, and debrid links always redirect, so every transfer was cut at 60 s and resumed ("Retrying shortly"). It shipped in `z6`. The header deadline now sits around `sendAsync`. **Physically:** the Android list (`.53`-`.55`: Pause all / Resume, partials surviving retries, stable season progress, deleting active work and discovery, queue order). **The desktop 60 s fix has not been re-run on a device** (desktop `.72`). | debug | ships | yes | yes | yes | **no** |
| **D24** | **Offline playback and the downloaded library** *(Phase 9)* - `LocalPlaybackPolicy`: offline never reaches for the network. Missing- and damaged-file messages, offline autoplay through downloaded episodes (stops at a gap) and an offline Home banner. **Library:** backdrop-and-logo cards with a play button for what is next. **A downloaded show's page** (`DownloadedShowPage`): an **On this device** block (seasons, episodes, size, "N more on the way"), Resume / Play, seasons as tabs, compact episode rows, and delete watched / season / all. It is built from an offline metadata snapshot (`downloads_title_metadata`). **This page is finalized local content and never falls through to online source discovery.** **Finished files are organized on disk** (closeout, `DownloadFileLayout` / `DownloadFileOrganizer`): `Title/Season 01/S01E01 - Pilot.mkv`, specials under `Specials/`, films under `Title (Year)/`. Only completed files move, by rename, with the new path persisted first; flat libraries migrate on load, idempotently. Names are presentation only, and the store stays authoritative. The Downloaded badge over the logo was removed at closeout: the On this device block already says it. **Physically:** desktop offline playback and offline autoplay to the next episode (maintainer, Phase 9 debug builds; the plane crash that opened §I was never reproduced). **Not yet watched on a device:** the first launch that migrates an existing flat library into folders (automated only: 22 common tests, 2 desktop E2E on real files). | debug | ships | yes | yes | yes | **no** |

\* **D6 on phones:** since `.43` Downloads is reached through Library's Library / Downloads
switch rather than its own tab, to stay within iOS's five native tabs. The same shared change took
it out of the tablet top bar and the desktop sidebar as well. That is unreviewed for desktop and
awaits a decision (Phase 8 audit, Batch 4 UI review). **Settled in Phase 9 (2026-09-26):** phones keep
Downloads under Library; on desktop it is its own sidebar destination again (`downloadsIsOwnDestination`). See D21.

\* **D22:** iOS has the mobile-data rule but no "Downloads at once"; desktop has "Downloads at once" but no
mobile-data rule, and never holds a download for a metered connection (Windows flags hotspots and some
Wi-Fi/Ethernet as metered; before the closeout review that held every desktop download waiting for Wi-Fi).

**D12 gap:** the live-status hook is a **no-op on desktop**. iOS has a Live Activity (D16) in
debug builds; desktop only shows preparation inside the Downloads tab.

~~**Known limitation, all platforms:** a batch cannot be cancelled while it is preparing.~~ **Resolved in
Phase 9:** deleting a batch during discovery removes it with no leftover work or notification (physically on
Android, `.53`-`.55`).

---

## 2. Playback modes

> **TV target, set 2026-09-17.** Playback is the part of Nuvio Z the television gets essentially in
> full: Classic, Streamlined and Instant, source ranking, failover, quality selection, the playback
> preferences that make sense on a TV, automatic audio/subtitle selection, the enhanced loading
> experience and next-episode/autoplay. The per-row TV cells below already carry `port` with their
> porting notes; Phase 10 settles the remaining per-feature judgement calls against this target
> rather than deciding the target itself. `**no**` on **P4** is not an exception to it - that row is
> a *download* entry point, and downloads are not a TV target.

Three global modes, chosen once, stored per profile and synced across devices, with a per-play
escape hatch - long-press on mobile, right-click on desktop, the existing hold menu on TV - that
always reaches the Classic source list. The player keeps a "Change source" action in every mode.

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **P1** | **The mode system** - Classic is upstream's flow untouched and the fallback when auto-pick misjudges. Streamlined asks one question. Instant asks none. The router is a pure function carrying the precedence table: explicit manual play, then a completed local download, then the mode. One shared mode card with a tagline and Streaming / Downloading blocks is used by both the settings dialog and the wizard, so the copy cannot drift - that drift is exactly how Instant kept a stale "Not ready yet" caption in `0.4.0-beta`. | shipped **DSK** | ships | yes | yes | yes | all three modes implemented; browser verified; TV chunk pending |
| **P2** | **Streamlined** - show a quality sheet, pick the source, cover the source list while deciding, and carry a capped three-source failure chain. The sheet is shown on every title and every episode: the remembered quality band and reuse-last-link both skipped it for a choice made earlier, which read as the app deciding for you with nothing on screen to disagree with. | shipped **DSK** | ships | yes | yes | yes | Q60B quality ? playback watched; failover browser verified |
| **P3** | **Instant** - Streamlined with the sheet auto-answered: same picker, same failure chain, same overlay. Waits for the connection measurement to settle before deciding, asks once on a metered connection (Data saver / High quality; dismissing answers Data saver), and raises *"Playing 1080p - WEB-DL - TorBox - Change"* naming what actually opened. Withdrawn twice; every reason it was pulled has been answered by work done for Streamlined. | shipped **DSK** | ships | yes | yes | yes | enabled + real-video browser verified; TV pending |
| **P4** | **Mode-aware download entry point** - the mode changes where a download *starts*, not the engine. Classic downloading a single item opens the source list and downloads the release you tap, but a whole season still gets the preset dialog. Streamlined keeps the dialog. Instant starts with no dialog, on the preset matching the connection tier. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **P5** | **Progress overlay and the covered-screen rules** - Instant and Streamlined no longer make you watch a wall of releases populate and get replaced. Named steps - Finding sources, Choosing source, Checking connection, Resolving link, Starting playback - every one mapped to state that already existed rather than a timed fake, plus an "Attempt 2 of 3" counter naming the source that died and a **Choose source manually** escape after the first failure or 5 s. A pure function decides the whole stack in one place, and **every bail-out uncovers the list**: a spinner over a screen the user has to answer is worse than never covering it. | shipped **DSK** | ships | yes | yes | yes | host + exits wired; Q60B loading watched |
| **P6** | **Startup watchdog** - the old rule waited 8 s and asked "is it playing yet", which cannot see a filling buffer, so Streamlined and Instant were discarding perfectly healthy sources - a debrid mint, a cold provider, a 60 GB remux seeking a keyframe - and then blaming the catalogue. Replaced by a progress-measuring watchdog with four clocks / two-tier startup deadline: 20 s for a completely dead source with no evidence of life, 35 s when credible evidence of life exists (duration > 0, buffer > 0, progress > 0, or HTTP probe pass), 12 s stall deadline after progress, and a 60 s hard ceiling. Failures log the reason, elapsed time, best progress and engine. Verified on desktop and packaged builds. | shipped **DSK** | ships | yes | yes | yes | automatic picks wired; browser verified |
| **P7** | **Auto source-swap / automatic downshift** - the proposed mid-playback swap was never enabled or run on a device. Phase 2 deleted the detector, candidate builder, setting/storage/sync key, forced-swap HUD controls and swap log after confirming that null direct URLs made its identity check discard every unresolved alternative. Manual in-player source switching remains. | removed | dropped | - | - | - | **no** |
| **P8** | **First-launch mode selector** - originally a standalone full-screen question; now step 2 of the setup wizard on the KMPs. On TV it stays standalone: once per profile/device, Classic, Streamlined or Instant. Optional one-time Mobile/Desktop import brings compatible playback/language preferences only; existing TV settings and device-specific picture/hardware values are preserved. Imported Instant stays stored and runs Instant. Back keeps current values and dismisses the offer. | removed as standalone | via wizard | via wizard | via wizard | via wizard | earlier selector Q60B; three modes/import browser verified; new chunk TV pending |
| **P9** | **Sticky season pin** - release group, then binge group, then addon/provider/resolution, with a scored match. | removed | dropped | - | - | - | **no** |
| **P10** | **`PlaybackQualityTier`** - the original preset-shaped bandwidth budget, replaced by catalogue-derived options and then deleted outright with its storage key and all four actuals. | removed | dropped | - | - | - | **no** |
| **P11** | **Desktop player Next Episode control** (desktop only) - the desktop player had no Next Episode button. The Compose player has had one all along, but desktop does not render that control bar: the desktop player moved to a native HTML overlay and its action row was never given a next-episode entry. `controls.html` / `controls.js` / `NativePlayerController` gain a `nextEpisode` command wired to the same `playNextEpisode()` the Compose pill calls, reusing the existing `#icon-skip-next` symbol and the `player_next_episode` string - no new icon, no new string key. The `!isDesktop` guards on the Compose next-episode card and skip prompt are deliberate and stay: the HTML layer owns both. ⚠ `controls.js` has no automated coverage and **the button has never been clicked**. | shipped **DSK** | ships | n/a | n/a | yes | n/a |
| **P12** | **Coordinated in-player next-episode transition** - manual actions follow the active mode (Classic list, Streamlined sheet, Instant auto-pick), while automatic transitions resolve without interrupting the current episode, count down with cancellation, reject stale results and remain covered until the next episode's first playable frame. Repeated taps cannot create a second request or player swap. | shipped **DSK** | ships | yes | yes | yes | choice/countdown/cancellation browser verified; maintainer passes focused Instant manual Next Episode picture/motion and spinner retest on Q60B debug 14; automatic countdown/failover TV acceptance open |
| **P14** | **One loading surface, from chosen source to first frame** - `PlaybackLoadingScreen` is owned by `PlaybackLoadingController` and drawn by `PlaybackLoadingHost` **above `NavDisplay`**, so one surface spans the route change and every failover rather than being destroyed and re-created by whichever route was on top. Rendering it from one `PlaybackLoadingState` was not enough: the *lifetime* was the fault. A failover is now a state change under a screen that never stops drawing, so it reads as "Attempt 2 of 3" rather than as a reload. Features a fixed five-slot rail (Resolution, Audio/Subs, Range, Audio, Size) with honest `—` unknown indicators and SDR fallback, plus a reserved escape-hatch row above the progress line so "Choose source manually" appearing at 5 s never grows the band under the reader. One entrance (`PlaybackEntranceMotion`, 260 ms, backdrop then staggered title and band; fade-through navigator on desktop), one exit (300 ms, gated on a decoded frame via `PlaybackHandover.hasFirstFrame`), and nothing in between may animate. On desktop the native canvas and the JCEF overlay are painted the app's background so the takeover is invisible; `didPaintOpening` measures what is left. | shipped **DSK** | ships | yes | yes | yes | Q60B: debug 14 Next Episode retest passes; debug 15 removes repeated status/quality/alias work; debug 16 coalesces gated startup track refreshes after paint; overall smoothness acceptance open |
| **P15** | **Content-identity gate** - `ContentIdentityGuard` demotes confidently wrong season/episode/year candidates in auto modes. It partitions rather than filters, so a bad catalogue cannot create a dead end, and every demotion is logged. `ReleaseTitleIdentity` also removes releases of a **different show** before the quality rows are built, unless nothing else is left: a title found only inside a longer word (Baki in "Baking"), or a longer title whose releases name another episode (Baki Hanma). Next episodes are now checked too; they were not. | shipped **DSK** | ships | yes | yes | yes | ranking wired; browser verified |
| **P16** | **Preflight source probe** - one `Range: bytes=0-1` GET against a resolved URL before a frame is attached (`PlaybackSourceProbe`, `probePlaybackSource`). Turns two things that were previously invisible into facts: a source that answers 4xx/5xx or an HTML/JSON body is failed in one round trip instead of costing the startup watchdog twenty seconds, and a debrid provider's "being prepared" slate is caught by its served size against the release's claim. Backed by `PlaybackDurationPlausibility`, which abandons a source whose reported duration is both a fifth of the expected runtime and under ten minutes - the case that *played*, and so was scored as a successful start. Every unknown passes; the probe never blocks a working play. | shipped **DSK** | ships | yes | yes | yes | side probe + duration guard browser verified; TV pending |
| **P17** | **Streamlined quality columns (wide)** - the wide branch (>= 768 dp, so desktop and large tablets) leads with Best available as a full-width strip quoting its release, size, needs and connection meter, then lays the alternatives out as one column per resolution, each stacking only the bands that title has. ⚠ **Nothing scrolls, by construction:** `VideoResolution` has six members and `optionsForBucket` emits at most four bands each, so the offer is bounded and fits the width. The card grid it replaced was a phone layout scaled up; the quality table between them was capped at 480 dp and cut its last row mid-glyph with no scrollbar. A band that tops its resolution without reaching Max is marked `High (Max)` (`PlaybackQualityOptions.isTopBandBelowMax`) - the band word is never rewritten, because the bands are absolute. A resolution with one release has no band of its own, so `bandFor` derives its class from its own bitrate against the same boundaries and it reads `Mid (Max)` as well; only a release nobody sized keeps a fallback label, because inventing a class for an unmeasurable file is what banding on sized sources alone exists to prevent. Each cell leads with dynamic range and audio as marks (`describeProvenance` splits the rip type and host back out of `describeRelease`, which had folded `DV` into a sentence whose loudest tokens were the two least useful facts on offer); `SDR` is drawn muted rather than accented, since the ordinary case must not wear the emphasis. The cell Best available resolves to is outlined, not restated (`PlaybackQualityOptions.sourceKey`). Panel max width 920 -> 1200 dp. The phone branch keeps its card grid. | shipped **DSK** | ships | n/a | n/a | yes | wide columns watched on Q60B |
| **P18** | **Premature end-of-stream, and probing after the player opens** *(desktop branch)* - two failures a friend's machine reproduced and this one never did. A source could report end-of-stream seconds in, which the player took at face value and answered by jumping the timeline to the end; `PrematureEndOfStreamGuard` now weighs the claim against elapsed progress and known duration and drives a reconnect instead of a credit roll. Separately, the preflight probe (P16) ran from the app's own connection, so an AIOStreams link bound to the *player's* egress IP was probed from the wrong one and failed as **Wrong IP** on a source that would have played; the probe moved to after mpv opens, which is the only point where the link is exercised by the process that owns it. `NativePlayerController` gained the matching failover/reconnect handling in all three bridges. ⚠ Confirmed on the friend's dedicated test build at `01524bb1`; re-confirmation across the consolidation merge is on the hardware list. The guard is shared since 2026-12-23 and also covers Android and iOS. | shipped **DSK** | ships | yes | yes | yes | n/a |
| **P19** | **Waits out a lost connection** - before a source is blamed for an error, a dead start or a long stall, `PlayerConnectionHold` checks whether anything at all is reachable. If not, the player says "You're offline", waits, and reopens the same source at the same spot. Preparing a debrid link waits the same way. Downloads and servers on the home network are left alone. All three modes. | unreleased | ships | yes | yes | yes | no |
| **P20** | **One screen for "this will not play"** - `PlaybackProblemScreen` says what happened and leads with the likeliest fix: every automatic source failed, a source stopped, a source never started, this device cannot decode it, or a download is damaged. Classic now watches a hand-picked source for never starting, and offers another instead of spinning. Centred by the maintainer's choice. Desktop draws the same words and buttons on its controls page. | unreleased | ships | yes | yes | yes | no |
| **P23** | **Never plays another title in its place** - the automatic modes check every source against what was asked for: a film's year, and its title without any year or date ("Avengers Infinity War" is not "Avengers: Doomsday"). If every source is something else, nothing plays and one screen says so, with the list one press away; before, the best wrong one played. A film more than a week from release, or an episode more than two days, is said to be not out yet, unless five or more properly named sources show that it is. Never for a source picked by hand, a title already begun or a Watch Together guest. `ReleaseTitleIdentity`, `ContentIdentityGuard`, `UpcomingRelease`. | unreleased | ships | yes | yes | yes | no |
| **P24** | **Says how TorBox is doing** - when a TorBox source would not play, the error screen repeats what TorBox's own status page reports and links to it. It never concludes by itself that TorBox is down. `TorboxStatus`. | unreleased | ships | yes | yes | yes | no |
| **P25** | **Subtitle sync you can see, and wait for** *(2026-12-29)* - a notice while subtitles are being synced and how it ended, with "Choose another" when it could not; and "Wait for subtitle sync before playing" (Off / Up to 15 s / Up to 30 s), which holds the start behind the loading screen with "Play now". The syncing itself is upstream's, except that Z also syncs subtitles carried over to the next episode, and follows a subtitle made for another cut part by part when the video has subtitles of its own (2026-12-30). | **branch** | ships | yes, untested on a phone | yes, untested on a phone | yes | **no** |
| **P21** | **Leaves a source that keeps stopping** - `SourceStallWatch` counts one 12 s stop, or three of 1.5 s or more in two minutes, ignoring seeks, pauses and lost connections. Instant switches from a source it picked and offers Undo; Streamlined, Classic and hand-picked sources ask. Same spot, never a higher quality, and a different cut (over 2.5 s apart) is put back. Off in a party. One switch in Playback settings, synced under `z_features.playback_recovery`. | unreleased | ships | yes | yes | yes | no |
| **P22** | **Watching offline is not lost** - progress, watched marks, library changes and removals made without a connection are kept and sent after the next sync; a removal cannot come back from an older copy, and watching the same thing later elsewhere wins. Nuvio Sync only. Finishing an episode updates Continue Watching and the resume pop-up at once. | unreleased | ships | yes | yes | yes | no |

**P7 was deleted rather than promoted.** It had been held since `0.4.9`, had never run on a
device, and Phase 2 confirmed a catalogue-wide failure for unresolved sources. Mid-playback source
replacement is too invasive to keep as dormant release code without evidence that it is clearly
better than the manual action already available.

**P9 was withdrawn for cause**: reachable only from the escape hatch, invisible once set, and it
silently suppressed the quality sheet for a whole season with no way to see or clear it. The model
survives in code with no readers.

**Do not reset the "Instant selection handled" latch.** Resetting it re-seeds the failure chain and
loops forever. Recorded here because it is a trap, not an implementation detail.

**Phase 10 web drift (2026-10-26):** the 1.2.9 TV line copies Kotlin policies rather than
sharing their source. Its content-identity partition, persistent loading host, N1-N3 measurement,
P12 transitions and P16 side probes/duration guard are implemented and PC-verified. The maintainer
has deferred hardware acceptance to one combined playback chunk. `PlaybackPosition`'s full
duration-derived seek/clamping policy and desktop-only P18 are not claimed by this TV work.

---

## 3. Source and stream selection

The largest *shared* area - almost all of it pure logic with no framework in it, which is why it
ported to a completely different codebase at all.

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **S1** | **Quality options derived from the catalogue** - instead of a fixed tier list filtered down, the real candidates are bucketed by resolution and each bucket banded. An empty bucket produces no row, so a title with no 4K release simply has no 4K option, and each row quotes the connection speed the file it would actually open needs. | shipped **DSK** | ships | yes | yes | yes | modules **landed** |
| **S2** | **Absolute quality bands** - Max / High / Mid / Low with fixed Mb/s boundaries (4K 10/25/50, 1080p 3/8/16), replacing geometric thirds of each title's own spread where "4K High" meant an 88 GB remux on one title and a 14 GB WEB-DL on the next. Fewer than two occupied bands collapse to one unlabelled row: a lone row reading "1080p Mid" is a comparison with nothing to compare against. Sizeless sources join the cheapest band rather than forming a phantom Low row. | shipped **DSK** | ships | yes | yes | yes | modules **landed** |
| **S3** | **Quality selector grid** - one card per resolution with the bands stacked inside as the tap targets, in a responsive grid: a centred panel at 768 dp and above, a modal bottom sheet below. The body renders **one of three states and never a blend** - a skeleton while the figures are still moving, the final grid, or the no-match text. Dismissing returns to details; only "Choose source manually" reaches the source list. | shipped **DSK** | ships | yes | yes | yes | **port** |
| **S4** | **Preferences dialog on the sheet** - a dialog, not a navigation, because Settings is a different back stack and going there would cost the user the episode. Rows cycle rather than opening pickers, writes go through the real repository setters, and the grid behind rebuilds itself. | shipped **DSK** | ships | yes | yes | yes | **port** |
| **S5** | **Codec, HDR, audio-format and language preferences applied to playback** - these existed for downloads only and were dead on the playback path, so `REQUIRE_HDR` meant nothing. They now decide what auto-pick opens. `REQUIRE_*` **demotes by -100 rather than excluding**, so the source stays in the failure chain; downloads still exclude. | shipped **DSK** | ships | yes | yes | yes | ranking wired; browser verified |
| **S6** | **One release-name parser** - the app had **two that disagreed about the same file**: the badge row read HDR10+, Dolby Vision and Atmos correctly while the picker read them as SDR. Both now delegate to one import-free parser, and four defects died with it - a regex that backtracked so every HDR10+ release was labelled HDR10, `hdr10plus` matching nothing at all (so such a release read as SDR and was ranked *below* a plain HDR one by the very preference asking for HDR), `dovi` unrecognised, and substring matching so `cam` hit inside *Camelot*. | shipped **DSK** | ships | yes | yes | yes | **landed** |
| **S7** | **Language vocabulary and the language gate** - the token list knew **seven** languages, so Hindi, Italian and Russian releases declared nothing and were indistinguishable from an untagged English one; `MULTi` and `DUAL` were unrecognised and are not languages; flag emoji were unhandled, which is how Torrentio, Comet and MediaFusion all label audio. Now ~120 ISO aliases and ~72 names. The gate **partitions, never filters**: deleting unwatchable candidates empties the chain on a title released only for another market. | shipped **DSK** | ships | yes | yes | yes | **landed** |
| **S8** | **Plausibility ceiling, fake-8K demotion and AI upscale / CAM ranking** - an 85 GB "1080p" season pack used to head every row because size sorts descending. A per-resolution plausibility ceiling now stops an implausible size heading a row, setting its bandwidth or setting its displayed size. Separately, nominal 8K AI upscales fold into 4K tier on displays below 8K (< 4320p), AI-upscaled releases receive an `AI_UPSCALE_PENALTY` (-8) and restrained danger chip, and CAM/TS releases receive a `CAM_TS_PENALTY` (-20, tier -1) with restrained provenance styling. Proper 4K releases comfortably beat nominal 8K AI upscales. | shipped **DSK** | ships | yes | yes | yes | **landed** |
| **S9** | **Failure chain and dead ends** - a family of fixes so no path leaves the user on a covered blank screen: the chain is capped to its budget, the P2P-decline and uncached and early-return paths all report something, both unbounded waits are bounded, a dead debrid link can no longer loop forever inside the player, backing out of a not-yet-started player no longer relaunches it, and backing out of Streamlined lands on details in **one** press rather than the source list. **Phase 2 extended this.** Desktop's `onFatalPlaybackError`/`onPlaybackStarted` had been dropped by the `0.1.22-alpha` sync, which left the startup watchdog unarmed, the post-playback failover chain unable to advance, and `consumeFailoverRetry()` permanently false - restored. Every position derived from a duration now goes through pure `PlaybackPosition`, which clamps and refuses implausible durations by name rather than seeking into them. `AddonStreamGroup.error` is no longer discarded: it prints in the list and becomes the failure reason when the caller has none. All 13 ways into the source list carry a named path and log it, and `hasSilentUncover` makes "the list appeared and nothing said why" a failing test rather than a convention. | shipped **DSK** | ships | yes | yes | yes | capped chain + exits; browser verified |
| **S10** | **Unknown is not cached** - Instant auto-played a not-cached-yet placeholder because the cached flag was *null* rather than false. Auto-pick now requires positive evidence of a cached copy, and uncached candidates stay out of the fallbacks list. Scoped to debrid-backed candidates only: a plain HTTP link legitimately has no cache state. | shipped **DSK** | ships | yes | yes | yes | **landed** |
| **S11** | **Debrid stream preferences without a built-in cloud account** - a user whose debrid runs *inside* the addon (AIOStreams and anything like it) had the **entire Debrid settings page doing nothing**: filter, sort, cap and name templates were all gated on owning your own API key. New persisted scope - resolver-only / debrid / **all addon streams**, defaulting to all - with a Stream preferences section that is always enabled, a hint when no account is connected, and AIO metadata read as a fallback for resolution, codec, HDR, audio, languages, size and sub-addon name. | shipped **DSK** | ships | yes | yes | yes | **port**, after Phase E |
| **S12** | **"No streams found" over a full catalogue** - the list auto-filtered to the addon that last served a show, but a group exists for every addon that was *asked*; filter to one that answered nothing and the empty state drew over everything the others found. | shipped **DSK** | ships | yes | yes | yes | **no** - upstream bug, send it to vanilla |
| **S13** | **Plugin metadata survives ingestion** - scraper results had quality, size, seeders, peers, provider and language joined into one display string, dropping seeders and peers entirely, which the facts extractor then regexed back apart. Now a typed record. | shipped **DSK** | ships | yes | yes | yes | **no** - no JS plugin runtime on TV |
| **S14** | **One language decision, honoured by both halves** *(desktop branch)* - the picker and the player disagreed about what a language preference meant. `preferredAudioLanguage` ships as the sentinel `device`, and the source picker discarded every sentinel (`device`, `default`, `original`) one call before ranking read it, so **`LanguageStrictness.REQUIRE` - the shipped default - did nothing at all** for any profile that had never opened the language dialog. One pure resolver now settles the sentinels for ranking exactly as the player settles them for track selection: `device` to the OS locale, `original` to the title's own language (fetched for movies only when that preference is set), and a sentinel naming no language to no opinion rather than to a guess. Subtitle language joins the ranking as a **bonus that promotes and never demotes**, because source names are thin on subtitle metadata. The default strictness drops `REQUIRE` -> `PREFER` in the same change, and a one-shot migration writes the resolved device code over the sentinel, so nobody is silently promoted from an inert requirement to a live one. All four language rows now sit in one **Language** section on the Playback page, ungreyed in every mode, and the wizard asks for them once. | shipped **DSK** | ships | yes | yes | yes | **port** |
| **S15** | **The language slot tells the truth, or says nothing** *(desktop branch)* - the loading band printed `SourceFacts.languages` verbatim. That field is only ever a *positive* release-name claim and English is the unmarked case, so an English release showed **nothing** while a tagged release showed its tag - the absence read as "this source has no language", which is the one thing a release name can never say. Worse, `VOSTFR` / `LEGENDADO` / `ENG.SUBS` / `MultiSubs` were all counted as *audio*, and the subtitle list fell back to the parsed audio languages. `releaseLanguageEvidenceIn` now splits audio evidence from subtitle evidence and adds `DUBBED` / `HC` markers; `SourceLanguageInference` resolves in a fixed order - structured field, release name, then the title's own original language, **read synchronously from already-loaded meta so the band never changes under the reader**, and skipped outright when `DUBBED` or `MULTi` contradicts it - and otherwise says unknown. Subtitles never fall back to the title's language. A production country is never read as a language here, because this value is *displayed*. | shipped **DSK** | ships | yes | yes | yes | **port** |
| **S16** | **Prefer built-in subtitles** *(desktop branch, unverified on hardware)* - `playback_prefer_embedded_subtitles`, off by default, synced, in the Source preferences section. Active **only** for Streamlined/Instant automatic picks: Classic, every manual pick and every download return null, and the player additionally gates on the launch having been auto-picked. Two halves that never fetch anything. *Before* open, `SourceRanking.embeddedSubtitleScore` gives +2 for a release-name subtitle claim in the primary subtitle language and +1 for `MultiSubs`, inside `mediaScore` only - it never touches the resolution or language tier, and a hard-subbed release scores 0. *After* open, `verifyEmbeddedSubtitles` reads mpv's `track-list` (all three native bridges now emit `external` and `default`): a non-forced container track in the target language beats a sidecar or addon track in that language, `default` breaks ties, and **any** other outcome logs once and falls through to the unchanged auto-selection. No source retry; forced-only mode never enters the path. ⚠ **The quality panel deliberately says nothing about subtitles** - a chip was built and removed the same day on hardware evidence, because its *absence* read as a denial the release name had not made. | shipped **DSK** | ships | yes | yes | yes | ranking hint; vanilla internal-track preference |

**S11 has a behaviour change to declare in release notes.** Under the default scope, existing users
*with* an account now see non-resolver addon results participate in filtering, sorting and result
caps where they previously passed through untouched. The sharpest edge: a plain addon row with an
unparseable name reads as unknown resolution, so a minimum-quality setting of 1080p now hides it.
Resolver-only is the one-tap opt-out on the same page.

**S6, S7, S8 and S10 have already landed on TV** as Phase A of the web port. There they are a
larger upgrade than they were here: vanilla NuvioWeb's only structured reading of a source was four
string-contains checks returning one of five quality labels.

---

## 4. Network strength

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **N1** | **Measured, not assumed** - the quality sheet was printing a *preset* as if it were a measurement: 50 Mb/s for any Wi-Fi, rendered verbatim as "Your connection: about 50 Mb/s" with no hedge, and every meter and over-connection warning scored against it. Now a bounded ranged GET runs beside the source fetch the screen is already waiting on, a passive meter converts buffer growth against the playing file's bitrate into a real rate, estimates persist across cold starts (aged out at 7 days, 32 entries), and the connection line is tappable to re-test - there was previously no way to ask for a fresh reading at all. | shipped `0.4.13-beta` | ships | yes | yes | yes | bounded active measurement + HTML passive meter; browser verified; TV pending |
| **N2** | **The throughput gauge** - the measured figure has been wrong in both directions across three corrective passes. Final shape: skip the first eighth of the bytes (TCP slow start), partition the rest into eight fixed byte blocks, report the **lower median** - so a mid-transfer stall and a kernel-buffer drain are both discarded. | shipped **DSK** | ships | yes | yes | yes | Kotlin byte-window/lower-median rules ported + tested; TV pending |
| **N3** | **The figure does not move while it is read** - the sheet used to show a stale number, then "Checking", then a new one. A device falsified the first fix: the five-second deadline published a link-type guess while the real probe was still running, then the late measurement replaced it. Decision settlement and figure settlement are now separate: Instant may choose at the deadline, but the sheet withholds its figure and derived verdicts until the probe actually finishes. Three pure cases pin the deadline-first/probe-later ordering. **Confirmed on the reporting handset:** `.24` displayed 541 Mb/s once without changing, versus 497 Mb/s from Ookla. | shipped **DSK** | ships | yes | yes | yes | decision/figure settlement + remote re-test browser verified; TV pending |

**The probe measures the source, not the line.** When the top option has a direct URL it pulls from
that host with that source's own headers and files the answer under its provider id. Only a
candidate that still needs resolution, or a manifest, falls back to a generic speed test, and that
result is stored against **no provider** - a fast CDN must never vouch for a slow debrid. **No
debrid link is ever minted to run a probe**, and metered connections are never probed at all.

**A flat buffer and a draining buffer are not the same reading.** A full buffer back-pressures the
transfer down to the file's own bitrate, so a flat window measures the *file*; two of them stop the
meter. A *draining* buffer is the line failing to keep up and is reported even when it is below an
earlier window, because suppressing it is how an estimate survives being disproved.

**TV open question:** the meter reads the video element's buffered range. Tizen's AVPlay pipeline
has no such element. Settle that before Phase C is written - a different reader, or null and no
figure.

---

## 5. Setup wizard

Vanilla Nuvio has **no onboarding at all**. Everything below is Nuvio Z's, is unreleased, and has
never been rendered outside CI.

**Not ported to TV.** It is a redesign, not a port: the shape is phone-specific throughout, and the
TV already has its own onboarding. The one step Z genuinely adds is the playback-mode question,
which ports on its own as **P8**. See `nuvioweb/docs/Z-PORT-MATRIX.md`.

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **W1** | **The ten-step wizard** *(revision 10 in both repositories - W11 added the download steps; the setup + settings pass, 2026-09-29, kept 10: no re-ask for anyone)* - Welcome, playback mode, **playback setup**, **language**, sources, **social opt-in**, **social identity**, look, theme, done. Three of the ten are conditional: playback setup only for a mode that has something to ask (Classic has nothing), sources only without an enabled addon, social identity only with social on and no handle yet. **Language is asked in all three mode branches**, Classic included: everything the playback-setup step asks feeds the automatic source picker, which Classic has none of, while the language answer also drives the player's own track selection, which runs in every mode. Appearance is down from four steps and fourteen controls to two and four. Two opaque regions and **nothing is ever drawn behind text**: a full-bleed specimen band showing what this step changes, an opaque panel of at most four controls, a hairline between. Nothing exceeds four controls so **no panel scrolls on a phone**. An optional step is *dropped*, not shown-and-skipped; and a step that leaves the plan while the user is standing on it - all three can - heals forward rather than stranding them. Choices apply the instant they are tapped, through the real settings setters. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **W2** | **Welcome is a real screenshot** - the app's actual home composables at the app's real metrics with a seeded list state so the hero parallax is the app's own, under a blur, pointer-blocked so it cannot scroll under your thumb. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **W3** | **The playback-mode storyboard** - an animated loop per mode from tapping a title to playing it. Classic stops on a wall of releases with a finger walking every row; Streamlined asks one short question and settles a release **with no pointer anywhere**; Instant goes straight to play. The sequences are data in an import-free file, so "Streamlined picks the release itself" is a claim a test can hold. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **W4** | **Show-once-by-revision** - an integer, profile-scoped and synced, currently at **revision 10** in both repositories (8 added the language step, 10 the download steps), beside a device-local device revision, also 10. A boolean could never re-ask, and keying on the app version would re-show the whole wizard every release. Finishing used to also mark the old mode selector seen; `playback_mode_selector_seen` is deleted - nothing had read it since the wizard replaced that selector - and the key survives in `syncKeys` only, as a tombstone that lets an older client's payload clear the orphaned local value. Settings → Setup & about → **Run Initial Setup again** re-runs it dismissibly, over the app rather than gating it (✕ writes no revision; finishing is a monotonic no-op). | shipped **DSK** | ships | yes | yes | yes | **no** |
| **W5** | **Fetched sample artwork** - public metadata-hub URLs (episode stills: pinned files on TMDB's keyless image CDN, so a player preview never falls back to title art), never bundled, because poster art is copyright and both repos are public. The wizard must be fully usable with no network. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **W6** | **Wizard-adjacent fixes that reached the real app** - a root that consumed no pointer input, so taps missing a control went through to the page underneath (**the second time that defect shipped**; now a rule in `AGENTS.md`); "Group sections into tabs" doing nothing anywhere, because a tab group needs more than one member and normalisation seeded every section with none; and details-section tabs below the interactive minimum tap target, with the outgoing crossfade half hit-testable for 200 ms. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **W8** | **Social opt-in as a real feature preference** *(desktop branch)* - the wizard's social step gates the whole social product layer, not just handle setup: with it off the Social tab, the home activity rows, both Watch Together entry points, presence, the realtime channel, activity publishing and the notification prompts are gone, and the runtime never starts. The one deliberate exception is the master control in Settings → Social. Turning it off **deletes nothing** - handle, friends and activity all survive, and re-enabling brings them back. Profile-scoped, and **one value shared by every platform family** (2026-10-03): the canonical copy lives in the Z backend (`profile_preferences`, read and written by Android, iOS and desktop alike) rather than in the per-family settings blobs, which no longer carry it - so Social off on a phone is Social off on the desktop, tab, Watch Together controls and presence included. Stored nullable (absent = never answered) so an established social user is never hidden by a new boolean defaulting false. One-time migration for profiles that predate it: one family's answer is used; two that agree stand; two that disagree become **ON**; thereafter the shared value is the only authority. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **W9** | **Ordered social shutdown** *(desktop branch)* - turning social off while in a Watch Together party departs it through the Phase 4 coordinator first, waits for the phase to settle, then clears the profile, then closes presence and realtime - and only then writes the preference, so the surfaces cannot vanish out from under an in-flight departure. Lifecycle only; no party authority, sync or matching logic is touched. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **W10** | **Z source setup, built in** *(desktop, shipped in `0.1.23-alpha-z4`; row added 2026-09-17 - it shipped without one)* - the wizard's Sources step installs a working stream source in place rather than sending the user off to configure a Stremio addon by hand: a recommended AIOStreams + TorBox card, the Z template fetched from the templates branch at setup time, and the key link, all through the ordinary `AddonRepository.addAddon` installer, so nothing about the addon model is special-cased. **iOS `defer`:** deliberately *not* targeted, to minimise App Store review risk around a conspicuous in-app third-party addon/source installation surface. This is deferred and unresolved, not solved - there is no workaround here and none is wanted, and nothing is designed to hide functionality from review. It costs iOS nothing architecturally: addons are per-profile and sync through the official backend (`AddonRepository.pullFromServer` / `pushToServer`), so an iOS user signed into the same account inherits a source set configured on Android or desktop, and playback, Social and Watch Together are unaffected. ⚠ **Not implemented yet (found at the Phase 6 closeout, 2026-09-21):** `setupWizardSteps` keeps Sources unconditionally on every platform, so an iOS build shows this step today. Adapting it out on iOS is a Phase 8 item. **AND `yes` 2026-09-21:** the step is shared `commonMain` code and Android runs the same wizard. | shipped | ships | yes | **defer** | yes | **no** |
| **W12** | **Advanced Setup** *(setup + settings pass, 2026-09-29)* - an optional, rerunnable hub over the app for everything Initial Setup does not ask: 15 categories in five groups (Playback mode & sources, Player, Skipping & next episode, Subtitles, Language; Downloads; Navigation, Theme, Posters & cards; Home, Detail page, Source list; Social, Enhanced metadata, Tracking). Each card carries a live one-line summary; a category is one to three panels of at most four controls over a live preview; **Take the full tour** walks every panel in hub order; a session-only tick marks what was reviewed. Always dismissible, never gating, and every control writes the same repository its Settings row writes. Which panels and controls a platform gets is decided by the pure `AdvancedSetupModel.kt` (Random Episode, the touch panel and the legacy layout are mobile-only; Navigation is iOS 26+ only on iOS; Tracking hides without build credentials; the hover panel is desktop-only). Opened from Settings → Setup & about (with a per-profile **New** badge until first opened), from Initial Setup's Done page, and from this release's What's New card; `AppGateController.requestAdvancedSetup()` for native hosts. Desktop windows >= 1000 dp get the wizard's two-pane frame, the hub a three-column grid. MDBList and Tracking are explanation + a link to the real Settings page, never an inline connect. **Physical-QA polish (same branch):** previews built from the real components and interactive where they invite it (see the note below); "Set up in Settings" opens the real page *over* the hub (`ZNestedSettingsPage`) and Back returns to the same panel and tour position; Social switches move at once and revert with a toast only if the server refuses (`OptimisticSetting`), with Settings' leave-party confirmation; **Take the full tour** is a prominent card; the tour keeps its frame and animates only the panel content, as Initial Setup does. | **branch** | ships | yes | yes | yes | **no** |
| **W13** | **Device Setup** *(redesign 2026-10-24, Social V2; was "Device Setup and cross-family arrival" from the setup + settings pass)* - a setup type of its own: a **fixed set of steps per platform family, once per profile per device**, every step an existing Advanced Setup panel narrowed by `deviceSetupControls` (no page of its own). **Mobile:** picture (PlaybackSetup: quality limit, HDR, + metered cap in Instant), downloads (mobile data, downloads at once on Android), navigation, the player's layout and touch, notifications (new-episode alerts, the phone's Social alerts). **TV** (2027-01-01, emulator only): picture and subtitle size, kept on that TV. **Desktop:** picture, navigation, notifications (pop-ups), **This computer** (close button, Start with Windows, Discord Rich Presence, interface size). Questions that belong to the machine (downloads, Social alerts / pop-ups, This computer) are asked only while the machine revision (11) is owed, so a second profile never changes the first one's machine. **Offered, not gating:** after What's New, a "First time on this device" pop-up (*Set up (recommended)* / *Not now*, which keeps the current values and counts as done); new settings are offered by a card on top of What's New (since 2026-12-29; it was a pop-up of its own, "New settings available"). A new profile's Initial Setup ends with the device steps instead; Settings -> Setup & About -> *Set up this device / computer* runs it any time. **Per device:** once a profile has set a device up, pulls no longer apply its navigation, quality / HDR / metered cap, player touch and episode alerts there (`DeviceOwnedSettings`); pushes continue, so a new device starts on the profile's latest answers. **Seeding:** the first launch of the build marks an installation that predates it (device revision 1-10, or none with cached profiles) as legacy - every profile counts as set up, no wizard on update day. **Cross-family arrival** is unchanged in substance: the import (section 3 keys, never quality, HDR, codec or navigation) still runs on profile entry and the arrival is a gating Device run that opens on **Welcome back**. | **branch** | ships | yes | yes | yes | **no** |
| **W14** | **Done offers Advanced Setup** *(setup + settings pass)* - Initial Setup's last page keeps its summary and gains a secondary **Advanced Setup**, which completes the run first (both revisions written and pushed) and then opens the hub over the now-mounted app. Its copy (maintainer's text, physical-QA polish): "Nuvio Z has many more appearance, playback, discovery, and customization options to fine tune your experience. You can change them anytime in Settings, or configure them interactively now with Advanced Setup." The wizard gained a system back handler (back walks back; on the first step it is ignored while gating and dismisses when on demand), and What's New waits until a gating wizard has finished. | **branch** | ships | yes | yes | yes | **no** |
| **W7** | **Render harness** - every specimen at two widths in every palette, with and without AMOLED, plus every storyboard frame, plus **three full walks through the conditional flow** (Streamlined, Instant, Classic-with-social-off) at four window sizes, written as PNGs and uploaded by CI on every push. It has already earned itself twice: it caught a playback step whose chips truncated four distinct dynamic-range options into two readable words. | shipped **DSK** | ships | n/a | n/a | yes | n/a |
| **W11** | **Wizard revision 10: downloads and plain language** *(Phase 9)* - two new steps after Playback setup, **Download Mode** and **Download preferences** (size levels as a radio list with GB/h at 1080p and 4K, and on phones the mobile-data rule). Playback Mode cards talk about playback only (Classic / Streamlined / Instant). Playback setup uses plain names: Quality limit (Auto / Data saver / Balanced / High / Very high), Your language, HDR. The underlying settings are unchanged. **Sources** is state-aware (recommended active / custom / nothing configured / needs attention / checking), and moving on is always the footer's Next or Skip for now. On short phones the illustration band gives way (to a minimum of 80 dp) before the controls do; a 360x780 phone still scrolls about 60-70 dp on two steps, which is accepted. | debug | ships | yes | yes | yes | **no** |

**Five earlier shapes shipped to the debug line and were wrong. Do not restore any of them:**
preset-first; a translucent sheet over a live preview (on a device the home screen read straight
through it, and the sheet's gradient was most transparent at its top edge, so the worst of it was
behind the heading); a preview that followed whichever control was last touched (every control
changed something visible, and the object being studied kept getting swapped out mid-thought); a
Trakt step (it offered a connection that is not functional yet); and a hand-drawn home miniature.

**The specimens are purpose-built, and that was a reversal.** Revisions 1 and 2 rendered the
shipped composables on the argument that a preview built from the real thing can never drift. That
argument is true and it was still the wrong trade.

**Nobody has looked at the render-harness PNGs yet** - five passes running.

**Advanced Setup's previews are a hybrid, on purpose (W12).** The wizard's specimens (§5 above:
cards, home, details, theme, the storyboards) are reused as they are through `SetupSpecimenBand`, so
the two flows draw the same thing for the same setting. Where a shipped component can be fed fixed
sample data without an engine behind it, the preview **is** the component: the real
`NavigationBarPreview`, a rail of the real `NuvioPosterCard` (which reads the very poster style the
panel writes), and real `StreamCard` rows. Where it cannot - the player's chrome, a skip timeline,
subtitle text over a frame, friend activity, enriched metadata, the iOS 26 tab bar - the specimen is
drawn from primitives in `AdvancedSetupPreviews.kt`, parameter-driven like the rest. Every preview is
pointer-blocked and offline-safe. `AdvancedSetupRenderHarness` (desktop) draws the hub, every panel
at four windows and the new specimens in every palette.

**Physical-QA polish (2026-09-29, same branch): the balance moved towards the real thing.** The
device pass found the drawn player, home and detail previews read as diagrams and cropped on a
phone. Screen previews now lay the app's own composables out at a real screen's size and scale the
whole screen to fit the band (`PreviewStage`), so nothing is cut: the player is `PlayerControlsShell`
(new or legacy), `PauseMetadataOverlay`, `PlaybackLoadingScreen` and `ParentalGuideOverlay` over an
episode frame; Home is `HomeHeroSection` / `HomeContinueWatchingSection` / `HomeCatalogRowSection`;
the detail page uses `DetailActionButtons` and `DetailMetaInfo` (the IMDb rating a fresh install
shows, or MDBList's row); the desktop navigation preview is `DesktopHoverSidebar` /
`DesktopNavigationBar`; hover cards are `HomePosterHoverPreview`. Subtitles are drawn from
`SubtitleRenderGeometry`, the players' own mapping. Previews meant to be **tried** are no longer
pointer-blocked (Touch, Navigation, Hover, Detail page, Metadata, Source list); the rest still are.
The harness adds a 360 x 740 pass over every Android panel.

---

**Social V2 language rebuild (2026-10-20):** wizard revision 11 in both Kotlin branches.
Language uses the shared plain settings surface, without image previews. Upgrade runs are offered
after What's New instead of gating launch; Yes opens the changed steps, No records the revision,
and X returns to What's New. The centered offer caps at 460 dp. Initial/device gates are retained.
Advanced Setup's Language category splits the same controls across three pages (3 / 1 / 2 controls).
Automated verification is recorded in STATUS; installed-build acceptance remains pending.

## 6. Settings

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **C1** | **Global "Show advanced settings"** - one switch; rows tagged advanced render nothing when it is off. Per-row annotation rather than restructuring pages, because a defaulted parameter is something a future row gets right for free. **The default when unset does not guess how old an install is**: it asks whether this profile has ever *stored* a value for an advanced setting, and an explicit stored `false` counts - turning something off is as deliberate as turning it on. Settings search deliberately keeps indexing hidden rows and reveals them on the page it lands on; hiding a setting the user just searched for by name would be worse than showing it. | shipped | ships | yes | yes | yes | **no** |
| **C2** | **Settings page reorganisation** - Playback was 3,903 lines carrying 11 sections, with decoder options sitting next to Content Warnings while the Advanced page had four rows. Playback is now Player, Source Preferences, Audio, Skip Segments, Next Episode, plus a Subtitles page of its own; decoder, the iOS output sections, P2P, Stream Selection and Stream Auto-Play moved to Advanced. Nothing was deleted and every row kept its storage key, so there is no migration. Settings content on a wide monitor is clamped to 960 dp centred - it was spanning ~2,200 px on a 2560 px window. | shipped **DSK** | ships | yes | yes | yes | **no** |
| **C3** | **Sync-wipe fix across every settings store** - the replace-from-payload path cleared **all** sync keys before applying, so a remote blob written by an older build silently deleted every new key. That is what wiped playback settings in `0.4.0-beta` and what re-gated the app behind the wizard. Six stores across **19 actuals** now clear only the keys the payload carries. | shipped **DSK** | ships | yes | yes | yes | n/a |
| **C25** | **Per-title language settings** *(Social V2)* - My language, fallback and subtitle language; own-language titles get Off / Forced / Full / SDH subtitles, other-language titles get original/dub audio and their own subtitle choice. Title origin determines audio; unknown origin plays my language (then the fallback), and the playing audio decides the group when the origin is unknown or the original audio is unavailable. Full prefers plain subtitles and SDH prefers SDH, each falling back to the other. One profile-scoped store/sync payload projects onto the old fields for compatibility. Settings, Initial/Upgrade setup and Advanced Setup share the controls. Code is implemented on all three targets; installed language/player acceptance is pending, with iPhone acceptance deferred. | **branch** | ships | yes | **defer** | yes | **no** |
| **C22** | **The Settings hub** *(setup + settings pass, 2026-09-29)* - the root reorganised by what you are doing: **Watching** (Playback, with the mode as its description; Downloads, with the derived download mode), **Look & feel** (Appearance; a new **Navigation** page - Android style + glow with the real bar preview, desktop sidebar/top bar + style, iOS 26+ Liquid Glass, the row the upstream convergence had lost), **Content & services** (Sources & addons; Integrations, now with Trakt & Simkl moved from Account), **Profile & social** (Account, Switch profile, Social, Notifications on mobile), **Setup & about** (Advanced Setup [New], Run Initial Setup again, What's New, a new **About** page), **Advanced**. Tablet and desktop rails list these sections. The duplicate Playback Mode row under Account is gone. Custom Poster URL is tagged advanced. Done in Z files at the hub level: upstream's root is kept unused and its pages are only re-parented (Tracking) or guarded (the navigation rows leave Appearance → Display) - the opposite of C2. Search is re-indexed through one hook, pinned by `ZSettingsHubTest` / `ZSettingsHubDesktopTest`. Desktop no longer shows the Android engine, libmpv, DV7 and tunneling rows (a Z regression: vanilla desktop hides them and keeps Decoder priority). | **branch** | ships | yes | yes | yes | **no** |
| **C23** | **Sync that tells the truth** *(setup + settings pass)* - the push signature is built from the same list the observers watch, so a key that is in the blob can no longer be skipped on change (it was, for custom theme colours, nav glow and the custom poster URL on mobile, and custom poster screens on both). Newly synced within a platform family: the legacy/new player layout, the addon logo, Random Episode availability (own nullable payload `episode_shuffle`, mobile) and home hero on/off (own payload `home_presentation`) through a new `ZProfileSyncContributor` seam. Also: `addon_subtitle_startup_mode` in the Android/iOS sync keys, Android's plugin-list decode, and `selectProfile` reloading Debrid and Trakt comments (the Debrid half is vanilla - `VANILLA-BUGS.md`). `ZProfileSyncCoverageTest` keeps the signature and the exported keys in step. | **branch** | ships | yes | yes | yes | n/a |
| **C24** | **Sign-out that keeps the device and drops the account** *(setup + settings pass)* - one common `LocalStoreRegistry` classifies every local store as account/profile data, credential, cache or device-local. The Android, iOS and desktop cleaners wipe the first three and keep the device's own (app language, desktop UI zoom, app icon, renderer, Discord, Sentry, window, download device rules, What's New ack, device setup revision). The mobile lists gained the ~14 stores they were missing (TMDB settings and key, AIOStreams credentials, search history, social prefs, download policy and more); desktop's `DesktopStorage.wipe()` became a selective wipe that also leaves downloads, logs, updates and TorrServer alone. Registry coverage tests fail a store declared without a class. | **branch** | ships | yes | yes | yes | n/a |
| **C17** | **Adjustable interface size** (desktop only) - the automatic UI scale clamped at 1.18x, so a 3840x2160 window asked for 2.63 and was handed 1.18, laying the app out into a 3254x1831 dp space and drawing every fixed dp at roughly a third of its intended size. Nothing was broken; there was simply no headroom, and on a 4K panel it read as tiny. The automatic ceiling is raised to 2.2 and an explicit setting sits on top of it, with Ctrl +, Ctrl - and Ctrl 0. The stored value is a zoom **percentage of the automatic scale**, not an absolute density, so 100% means the same thing on a laptop and on a 4K panel and Ctrl 0 is simply "reset". At the default, 1280x820 is unchanged at 1.00, 1920x1080 goes 1.18 -> 1.32, 2560x1440 -> 1.76, 3840x2160 -> 2.20. The 1080p change is the one worth watching. | shipped **DSK** | ships | n/a | n/a | yes | n/a |

**C1's advanced tagging is deliberately small** - the Advanced page row, torrent auto-pick,
decoder priority, and two playback compatibility switches. Nothing a normal user
changes is tagged.

**The Advanced nav row is no longer tagged advanced.** Playback Engine lives there now and it is
the main lever for fixing broken playback; hiding it behind the switch would hide it from exactly
the users who need it.

**C2's silent failure mode:** settings search was repointed in the same change. A row indexed
against its old page is still *found*, and then navigates somewhere that does not contain it. Two
groups ended up split across two pages, so rows carry a section and a page override.

**C2 has never been seen on a screen**, and no test in either repo can see where a settings row is
drawn.

**C2 is also the case study for the patch-surface rules** in `Docs/UPSTREAM.md`: a pure re-layout
of upstream-owned settings pages, still unverified, permanently on the merge path. Under the
doctrine we stop making changes shaped like this.

**Why C2 is not ported to TV:** the TV's settings are twelve sections organised differently, and
the mobile layout does not map onto them.

**Why C1 is not ported to TV:** the TV already ships an Essential/Advanced experience mode chosen
at first launch - vanilla's own answer to the same problem. Porting ours would give one television
two competing advanced-mode concepts. If TV settings need trimming, extend the existing experience
mode instead.

---

## 7. What's New and the updater

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **C4** | **What's New** - after an update, a screen listing what changed. The current version's notes are **curated and offline**, because the screen has to work on the first launch after an update and on builds where the updater is off; the fetched history below it reuses the request the updater already makes. Markdown is actually rendered rather than shown as literal `## Fixes` and `- ` text, and unrecognised syntax falls through as a paragraph - showing a line we did not understand beats dropping it. Also reachable from Settings → Setup & about, and **that path deliberately does not record the version as seen**. **Action cards** *(setup + settings pass)*: a changelog entry may carry an optional `"action"` (`advanced_setup` today) and renders a button - "Try Advanced Setup" acknowledges exactly as Done does, closes and opens the hub (W12). Parsed leniently: an unknown key drops the action, never the entry, and older builds ignore the field. *(2026-10-02)* The screen now shows release events from the global changelog (C21); a fresh install no longer opens on it and instead badges Settings -> What's New. | shipped | ships | yes | yes | yes | defer |
| **C5** | **Fork update line** - in-app updates repointed from upstream to `Zokaper/nuvio-z`, which is why that repo must stay public: the updater is unauthenticated. The release-channel filter was cleared - it matched a branch name against a release's target commitish, which is a commit SHA, so it rejected every release. **On web this was still pointed at `NuvioMedia/NuvioWeb`** and was found by the 2026-08-23 audit: a Nuvio Z install would have been offered a vanilla NuvioWeb package and overwritten the mod with the thing it is a mod of. `scripts/release-build-poller.mjs` had the same default. Both repointed at `Zokaper/NuvioZWeb`, with the updater's first tests. | shipped | ships | yes | yes | yes | **fixed, unwatched** |
| **C6** | **Debug update line** - debug builds install under their own application id, so stable APKs could never update them and testing a fix meant sideloading by hand every time. Debug builds now read prereleases on a `debug-v*` tag prefix; the stable channel already discards prereleases, so the two lines cannot see each other. | shipped | ships | yes | n/a | yes | built, **never dispatched** |
| **C7** | **Desktop debug channel** - a separate "Nuvio Z Debug" application installing beside the release app, switched by one build flag: different package name, different MSI upgrade UUID, different macOS bundle id, separate data directory, diagnostics HUD and file log on by default. | shipped | ships | n/a | n/a | yes | n/a |
| **C21** | **One global changelog of release events** *(Phase 9; global since 2026-10-02, branch `claude/whatsnew-global`)* - `composeResources/files/changelog.json`, byte-identical in both repos (`scripts/check-changelog.py compare`; CI compares the same-named branch, the release workflows the other trunk), holds **release events**: a global monotonic `seq`, an optional one-line `summary`, and per platform the `version` / `serial` / `date` it shipped in (`ships`). Nothing orders by a version string, a date or one family's serial. **Eligibility:** an event shipping on this platform appears once this platform's serial reaches it (a debug build also previews its platform's unreleased ship); an event for other platforms appears once released somewhere. **Seen state:** device-local floor + seen seqs above it, acknowledged (post-update screen) and viewed (Settings badge) kept apart. **Migration** (once, saved): `ack_serial` (debug builds only) counts events below that serial as seen; `last_seen_version` (desktop `z6`, the Android pre-alpha) counts everything before the platform's first event as seen; legacy keys are never rewritten. **Fresh install:** no screen over onboarding; Settings -> What's New shows **New** until opened. The screen leads each event with its date, lists only the versions it shipped in (this device's emphasised), then this platform's entries, then *Also in this update, on other devices*. **Social V2 redesign (2026-10-20, both Kotlin branches):** one stream of picture cards for features and improvements, smaller changes as text below, and folded fixes, without category headings. Every entry has platform tags, including other-platform changes in the same stream; all three collapse to All platforms. An optional `image` names bundled card artwork; `review_settings` reopens the changed setup steps. The dialog keeps a bounded width and scrolls within available height. Preview artwork/copy stays test-only until the maintainer writes the release notes and approves final images. Debug-build notes live per repo in `changelog-debug.json`. `check-changelog.py` finds the event a platform serial ships, validates the schema and refuses an event that still carries a `qa` (open acceptance) marker. Not yet seen on a stable upgrade. | debug | ships | yes | yes | yes | **no** |
| **C26** | **What's New tour** *(2026-12-29, branch `claude/whats-new-tour`)* - an update with two or more `"tour"` entries opens as a click-through: one feature per page with an animated scene, what it does and how to use it, a chapter bar that fills as the scene plays, then a last page listing everything else with platform tags. A panel of up to 1100 x 700 over the app on desktop (arrow keys, controller, Escape and a close button), full screen on phones (swipe, back goes to the page before). Pages for other platforms are skipped and stay in the list. Smaller updates keep the ordinary screen (C4), and Settings -> What's New can play the tour again. Respects the system's reduced motion setting on Android and iOS. | built, unwatched | ships | built | built, never compiled | built | defer |

**Three pieces of C6 exist for reasons that are not obvious:**

- **A committed debug keystore**, with an explicit ignore negation. It is not a secret - it signs
  debug builds only. It exists because Android refuses an install whose signature changed, and the
  build tool's default debug key lives per machine, so two machines (or a machine and CI) produce
  mutually un-installable APKs. The release keystore is still excluded and must stay that way.
- **A debug counter** producing a fourth version component and a derived version code. Without it,
  every debug APK cut from one release version looks identical to the installed one and no update
  is ever offered. **Bump it for every debug build you publish** - that is the whole mechanism.
- **Version normalisation strips the `debug-` prefix before the `v`.** Left on, `debug-v0.4.9-beta.2`
  tokenises to `[4, 9, 2]` - the leading zero is lost with the `v0` token - and every debug release
  outranks every local version permanently.

**C7's load-bearing detail is the MSI upgrade UUID.** Sharing it would make debug MSIs *replace*
the release install. The desktop channel is keyed on the **tag prefix**, not the prerelease flag,
because the desktop updater already includes prereleases - so a naive mirror of the mobile approach
would have offered every debug build to every release install.

**C4 requires a curated entry per release, committed before the version bump.** The release
workflow rejects any file changed between the bump and the release commit.

**The debug counter must live in its own file.** A counter bump inside the release version file was
read as a release bump by the notes script, which truncated the next release's notes to whatever
came after it. `0.5.0-beta`'s generated notes are **already broken** by this and must be curated by
hand.

**C5 on TV is unverified**: check whether `js/core/update/appUpdateService.js` points at
`Zokaper/NuvioZWeb` or is still on upstream.

**C4 on TV is deferred, not refused.** Cheap - the TV already fetches releases for its update
prompt - but a full-screen changelog on a television at launch is more intrusive than on a phone,
and nothing on the TV has been watched running yet. Revisit after Phase E.

---

## 8. Diagnostics

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **C8** | **Playback diagnostics HUD** - debug-gated and off by default. Real buffer-ahead, position and duration **labelled with the live engine**, source resolution / release group / provider / addon, the provider-keyed network estimate and its confidence, attempt state, and the last failure. It warns explicitly when libmpv is live, because the ExoPlayer throttle cannot reach it. P7's forced-swap controls were deleted with automatic downshift. | shipped **DSK** | ships | yes | yes | yes | log lines only |
| **C9** | **Debug bandwidth throttle** - live throttling of the player's download speed to off / 20 / 10 / 5 / 2 Mb/s, so "I walked downstairs" becomes a button and buffering behaviour can be reproduced on demand. | **branch** | ships | yes | **no** | **no** | **no** |
| **C10** | **Swap log** - the bounded diagnostic log for automatic or forced P7 swaps. | removed with P7 | dropped | - | - | - | **no** |
| **C11** | **Desktop self-test harness** - one debug-only button (or a keyboard shortcut, or a build flag) that runs the device script against **real services** and writes a report plus screenshots. Suites: environment, real source fan-out with per-addon latency, debrid resolve plus a 1 MiB range GET proving the link serves bytes, real playback read straight out of mpv, settings and sync round-trip, and a screen-grabbing UI walk **with a network** so the artwork is real. | shipped **DSK** | ships | n/a | n/a | yes | n/a |
| **C18** | **Desktop debug run mode and session log** (desktop only) - a desktop playback failure gets reported as "it just stopped", and a packaged build has no console, so the evidence is gone. `DesktopDebugLog` tees stdout and stderr into a timestamped file under the app data dir, beside the state it explains, plus a default uncaught-exception handler - the AWT event thread is how a desktop playback crash normally presents, and it would otherwise vanish with the window. Capture is via the stream tee, deliberately **not** a Kermit `LogWriter`: Kermit's JVM writer already prints to stdout, so a file writer on top wrote every line twice. The tee buffers to the newline before stamping, because print-without-terminator shredded single log lines across several entries. Both observed, not theorised. Gated by `-Pnuvio.desktop.debugTools=true`, the same flag as the HUD, so both stay out of the shipped app. | shipped **DSK** | ships | n/a | n/a | yes | n/a |
| **C19** | **Z-revision ordering in the web updater** - a Nuvio Z version is a vanilla version plus a Z revision, and the web comparison could not see the revision at all: `parseAppVersionParts` splits on `-` and keeps only leading digits, so `z2` yielded nothing and `0.3.40-z2` parsed to the same `[0, 3, 40]` as `0.3.40-z1`. The *first* `-z1` release would have shipped fine, because the base moves forward from `0.3.37`; every release after it on that base would silently never have been offered. `parseZRevision` reads the suffix and the comparison uses it as a tie-break **after** the vanilla base, so the base decides first (which is what lets the revision reset), a suffix-less build is revision 0, and the debug counter does not hide it (`0.3.40-z1.3` is revision 1). Known limit, pinned by a test: a base going *backwards* still cannot be ordered by the string - that is what `RELEASE_SERIAL` is for on the KMP apps. | **branch** | ships | n/a | n/a | n/a | yes |
| **C20** | **iOS setup assistant (v2)** - a dedicated Compose Desktop utility that sets up SideStore and Nuvio Z on an iPhone as a live checklist rather than a page-per-step wizard. A bundled read-only device checker (Rust, `idevice` pinned) detects USB, trust, Developer Mode, LocalDevVPN, SideStore, Nuvio Z and the pairing file, so those pages advance by themselves; the assistant builds and places SideStore's pairing file, fetches a pinned and checksum-verified iloader (never bundled) and Apple's signature-verified driver installer, and shows a scan-to-add source QR (`sidestore://source?url=`, never a web address). Only Apple sign-in (iloader/Apple, never this app), developer-profile trust, allowing SideStore notifications, SideStore's first refresh and adding the source remain human confirmations. **2.1 adds daily auto-refresh** (a human step, also opened directly from Settings with no cable): two Shortcuts automations that connect LocalDevVPN and run SideStore's Refresh All Apps nightly, then disconnect it; the shared iCloud shortcut link is a hosted, validated file (iCloud shortcut links only), with build-it-yourself steps while none is published. Persists only non-sensitive progress, resumes by re-probing the phone, keeps Repair and a manual mode, and packages self-contained Windows/macOS app images. The old shell scripts remain advanced fallback tools. | **branch** | ships | n/a | n/a | yes | n/a |

| **C21** | **Nuvio Z signs itself (iOS)** *(mobile `0.5.4-z3`)* - the installer's Rust signer (isideload + idevice, `ffi/` of Zokaper/nuviozinstaller, pinned by commit in `signer/Cargo.toml` since 2026-10-24) is linked into the iOS app and reaches the phone's own services through a VPN that leads back to the phone: LocalDevVPN where it is still installed, otherwise the App Store's WireGuard app with a per-phone file and a small server inside Nuvio Z *(from the release after `0.6.2-z5`)*. It renews the app the way SideStore's refresh does: a fresh 7-day provisioning profile installed through `misagent`, with no re-sign or reinstall. Renewal runs daily from one Shortcuts automation ("Refresh Nuvio Z", an App Intent), when the app opens with under 3 days left, and opportunistically in the background. The Apple Account is kept in the Keychain (this device only). The device's anisette identity stays on the server that made it, so Apple asks for a code once. Updates come from the in-app banner, which downloads, signs and installs over itself; only releases marked `nuvio-ios:self-signing` are offered, and `signing-changed` makes one Important. Settings › Keep Nuvio Z working and the launch set-up are its surfaces. **Active only in a copy the installer installed** (its connection file in Documents): the same IPA reaches SideStore's source, which keeps managing those copies. Plan: `Nuvio Z/PLAN-nuvio-z-self-signing.md`. | shipped | ships | n/a | yes | n/a | n/a |
| **C22** | **iOS Installer 3** *(Windows + universal Mac; replaces C20)* - a Tauri + Rust installer (its own repository, **Zokaper/nuviozinstaller**, since 2026-10-24; `iosInstaller/` here before) that installs Nuvio Z itself, not SideStore. It installs Apple Devices silently, handles trust and Developer Mode, signs in to Apple (2FA, the certificate chooser, remember-me in Credential Manager on Windows or Keychain on Mac), and downloads the IPA named in `distribution/ios-installer/nuvio.json`, pinned to its SHA-256. It then places the connection file and the computer's signing key, and walks the daily-refresh automation one tap at a time. The first screen offers Install or Repair; Repair installs over the existing copy and keeps its data. Ctrl+Shift+D picks the Debug build. Published by that repository's Release workflow as `v<version>`, marked latest (`releases/latest/download/<file>`); the older `ios-setup-v*` releases and `ios-setup-vlatest` links here are frozen. Its Auto-release workflow adopts new isideload/idevice versions and iloader's anisette server list behind a Sonnet review, and watches upstream for Apple breaking sign-in every 3 days. | shipped | ships | n/a | yes | n/a | n/a |
| **C24** | **Installer on Android, and installer self-update** *(Installer 3.1.0-alpha.1, Zokaper/nuviozinstaller; published 2026-10-24)* - the same installer runs on an Android phone that is a USB host: desktop's own screens (`ui/`) in a WebView, over a native Rust core that pairs the iPhone itself (Android asks once for USB access; the installer sends the Trust request), signs in to Apple, signs and installs Nuvio Z, and places its connection file and signing key, so Nuvio Z renews itself exactly as after a desktop install. Only the email is remembered on Android, never the password. After Developer Mode's restart the cable is re-plugged at the Android end. Every platform checks the installer's latest release on the welcome screen and offers it before anything is signed; a `nuviozinstaller:signing-changed` release (written when Auto-release changed the signing libraries) is Important. Desktop swaps its .exe or .app and restarts; Android hands the APK, signed with the installer's own release key, to Android's package installer. Android signing and installation passed on a Galaxy S25+ and iPhone15,2 with proof build 0.5.2 on 2026-10-24. The released shared-UI build passed CI on all three platforms; real self-update replacement/restart tests remain unverified and are deferred by the maintainer. | shipped | ships | yes | yes | yes | n/a |
| **C26** | **Report a problem** *(2026-12-29, for the next release)* - one box, "What happened?", with a screenshot and the app's recent log, sent from inside the app without an account. Ways in: shake the phone (can be turned off), Ctrl+Shift+B on a computer, Settings, "Report this" on the error screen, and a question at the next start after a crash. Nothing leaves without a tap on Send, and the log can be read first. A report that cannot be sent now is kept and sent later. The log is kept in release builds too: two 250 KB halves plus the end of the session before, with links, keys, addresses and names taken out before it reaches the disk, again before sending, and again on the server. Received by `report-problem` in nuvio-z-backend, which files it as an issue in a private repository and deletes it after 90 days. | **branch** | - | yes | yes | yes | **no** |

**C8's flag is a non-persisted in-memory value** - it resets on every app start.

**C11's shared-code cost is 12 lines with no expect/actual.** On mobile every hook stays null,
which hides the row. Two new mpv bridge exports are gated behind the debug-build check.

**Three C11 suites are not written yet:** seek and track switching, playback modes and the failure
chain, and a real download. Two findings from actually running it are open: the home screen draws
with **zero catalog rows** on a profile whose addons return 88 to 1,020 sources, reproduced 3 of 3
and unresolved.

**C10 on TV should go into the debug console the TV already has**, not as a port of the HUD. Cheap,
and the difference between a bug report and a guess when something goes wrong on a television.

---

## 9. Product identity

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **C12** | **Nuvio Z identity** - Android label, application ids for release and debug, launcher icons, and the downloads notification. The Kotlin namespace and callback schemes stay upstream's on purpose. | shipped, **partial** | ships | yes | **gap** | yes | minimal only |

**The rename is deliberately incomplete, and this is the honest statement of it:**

- **42 of the 43 product-name strings still say "Nuvio"**, including the brand name, each with
  about 20 locale variants. Only the wizard's own copy was renamed.
- **The logo wordmark has "Nuvio" baked in as pixels** and is drawn on the splash and both auth
  screens.
- One licences row still says "Nuvio Mobile".
- **iOS's product name is still `Nuvio`**, so the iOS home-screen name is wrong.

**Finishing it is a patch-surface decision, not a cosmetic one.** The shared strings file is our
**single worst conflict file - 47 of our commits on mobile**. On TV it is 2,884 strings across 30
locales, all upstream-owned. Recommendation: rename the app title and one About line, and leave
`res/values*/` alone.

---

## 10. Test, build and release plumbing

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **C13** | **Pure-suite harness** - compiles and runs the **shipped** sources with a standalone compiler and JUnit, outside the build system, because the agent sandbox cannot resolve the Android plugin. Group 1 has **284 tests**; all nine groups pass **1,090 mobile / 1,080 desktop** checks after the 2026-10-20 integration repaired the download/model-neighbor compile gaps and made compiler failures propagate. A full release pass also requires the Gradle host/desktop suites. This is why so many Nuvio Z files are deliberately import-free. | shipped | ships | yes | yes | yes | `npm test`, 177 |
| **C14** | **CI on every push** - host tests and an unsigned debug build. Upstream had none. | shipped | ships | yes | n/a | yes | yes |
| **C15** | **Dispatchable debug-release workflow** - runs the suite, builds, and publishes a `debug-v*` prerelease with the artifact attached. It replaced a manual release ritual that needed a working local build, so every device-testing loop had to wait for the maintainer. Tags are single-use and the workflow refuses to run if one exists. | shipped | ships | yes | n/a | yes | built, unrun |
| **C16** | **iOS build workflow** - build-only, unsigned, dispatch plus an iOS paths filter because macOS runners bill at 10x. The dedicated build-only iOS compiler check; debug and stable IPA workflows also compile iOS. Manual dispatch includes the simulator framework. Needs no Apple Developer account. | shipped | ships | n/a | yes | n/a | n/a |

**The pure suites are load-bearing, not a convenience.** They are why the playback and source logic
is pure in the first place, and they are why that logic ported to a completely different codebase
in twelve commits.

**Do not put a second copy of a rule in a test stub.** A stub once carried its own hardcoded copy of
the mode-availability rule and would have gone on asserting a withdrawn one.

---

## 10a. TV navigation

| # | Feature | State | **v1** | AND | iOS | DSK | TV |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **TV1** | **Bounded Tizen Home pagination** - later modern Home catalogue requests append at most two DOM cards per turn, preserving initial rows, provider pages, cached order and existing load-ahead/lifecycle guards. Measured on the Q60B in debug 17: 8.8-19.8 ms append turns versus a warm original 63.1 ms. This is a targeted append improvement; overall navigation budgets and physical smoothness remain open. Browser/webOS keep vanilla batching. | **branch** | ships | n/a | n/a | n/a | yes, Tizen |
| **TV2** | **Settled vertical Home artwork** - eligible modern Tizen Home previews use an 800 ms minimum during the existing background-input quiet window, avoiding intermediate hero uploads while navigating. Vanilla retains its timers, focus/cancellation and enrichment; horizontal/immediate and other-runtime scheduling stay unchanged. Debug 18 is installed on Q60B; measured limits and the additional settled-preview latency are in the TV handoff. Individual uploads and physical smoothness remain open. | **branch** | ships | n/a | n/a | n/a | yes, Tizen |
| **TV3** | **The Android app with a TV remote** - arrows, OK and Back work on every screen through one Android file (`RemoteNavigation.android.kt`): a ring on the selected element, the nearest element when Compose finds none, panels that keep the arrows inside, the keyboard only on OK. In the player OK pauses, left and right seek 10 s, up and down go to the controls. Listed on the Android TV home screen (full flavour). On a TV it has its own Home (the selected title on top, one shelf under it) and a menu on the left, and everything is a fifth smaller. Checked on a Xiaomi TV Box S 3rd Gen at 1080p (2027-01-01); HDR not yet. What is left is in `STATUS.md`. | **branch** | - | yes, Android TV | n/a | n/a | n/a |

---

## 11. Removed - do not re-derive as missing work

| | What | Why |
| --- | --- | --- |
| **P7** | Auto source-swap | **Deleted in Phase 2.** It was built, then held behind `AUTO_DOWNSHIFT_AVAILABLE = false` from `0.4.9-beta` onward and never ran on a device. The bar the phase set was "clearly good", not "no worse", and nothing cleared it: a mid-playback source swap is the riskiest possible addition to the subsystem the phase existed to stabilise. The Stage 1 audit also found it defective - `AutoDownshiftDetector.kt:236` and `:269` used `playableDirectUrl` equality as an identity check, so an unresolved current source matched `null == null` and discarded **every** other unresolved candidate, meaning `select` returned null for a whole class of catalogues. Removed: the detector and its 334-line test, `AutoDownshiftCandidates`, `SwapDiagnosticsLog`, the diagnostics HUD's forced-swap buttons, the settings row and its search entry, and the `playback_auto_downshift` key from the storage actuals and the repository read. A profile carrying `playback_auto_downshift = true` from `0.4.9-beta` now reads a key nothing consumes. |
| **P9** | Sticky season pin | Withdrawn. Reachable only from the escape hatch, invisible once set, and it silently suppressed the quality sheet for a whole season with no way to clear it. |
| **D1 / D3 / D4** | Download presets, the preset picker and the preset editor | **Superseded in Phase 9** by Download Mode (D17) and Download preferences (D18). A preset answered "which file" and "which mode of asking" at once, and it reached no further than bulk downloads. The preset data survives only as migration input: an existing install's last preset maps to the smallest size level admitting its cap, so nobody's downloads get worse on upgrade. |
| **P10** | `PlaybackQualityTier` | Removed entirely, with its storage key and all four actuals. Replaced by catalogue-derived options. |
| **P8** | Standalone mode-selector screen | Deleted on the KMPs, replaced by wizard step 2. Still the right shape on TV, which has no wizard. |
| **P2-web** | The remembered quality band, on the web port | Removed 2026-09-04, bringing the web port into line with the decision the KMPs had already taken. A band chosen earlier in the sitting silently answered the sheet, which reads as the app deciding for you with nothing on screen to disagree with. It also forced a second mechanism to exist - `hasRememberedBand`, which suppressed a skeleton grid that would otherwise be drawn and withdrawn on every episode. Both are gone; `streamPreferencesStore.js` was deleted outright with its settings row, its profile sync key and its player wiring. |
| - | The ranking helper on the source selector | Deleted; it had no production callers. The comparator survives only inside its own test. |
| **W-** | Five earlier wizard shapes | See §5. Preset-first, translucent-sheet, preview-follows-touch, Trakt step, hand-drawn miniature. |
| - | Metered cap height and auto-downshift keys on TV | Never ported. A television is never metered and neither platform reports it honestly. |
| - | Downloads on TV | There is no download stack. Anything reading a completed local download is a constant `false`, kept only so shared ordering stays identical. |

---

## 12. Standing verification debt

**This list is the point of the ledger.** Everything above compiles and passes its tests. This
section records what has been *watched*, and what has not.

**Refreshed 2026-09-04** by asking the maintainer directly, per the standing rule in `ROADMAP.md`.
The previous revision of this section listed as never-watched several things that had in fact been
used for weeks. The testing had happened; the write-up had not.

**Three states, because two were not enough.**

| | |
| --- | --- |
| **watched** | somebody deliberately looked at this thing doing its job |
| **in daily use** | the maintainer has run Nuvio Z for weeks and nothing attributable to it has failed. This is real evidence and it is not the same as the check having been run - these systems are invisible when working, so "no complaint" is the only signal they emit |
| **open** | genuinely unchecked, or checked and found wanting |

### Watched

| What | Where it was seen | Caveat |
| --- | --- | --- |
| **Instant** | On the debug line, in normal use; watched on packaged builds (2026-09-06). | Exit gate met in Phase 2. |
| **Debrid playback** | In normal use, including resolver-backed streams; failover and recovery verified (2026-09-06). | Exit gate met in Phase 2. |
| **The startup watchdog** | Under real playback load on desktop and packaged builds (2026-09-06). | Two-tier evidence-of-life model verified in Phase 2. |
| **The setup wizard** | Revision 6 walked end to end on a real desktop build (maintainer, 2026-09-10). | ⚠ Revisions 7 and 8 have **not** been on hardware at all - 8 adds the language step, which needs walking in all three mode branches - and `Settings → Run setup again` has had no physical result since the pointer-consumption fix. |
| **The settings reorganisation** | Playback, Advanced and Subtitles walked on a real screen. | - |
| **The social tab** | Handle setup, friends and recent activity used against the Z backend on a real build (maintainer, 2026-09-10). | The new Settings → Social page is unverified. |
| **The web port on a television** | It ran on a TV. | Buggy. Phase 10 owns the bugs; the claim being settled here is only that it runs at all. |
| **The connection-gauge correction** | Confirmed on the handset that reported the over-read. | - |

### In daily use, never isolated

These are under-the-hood systems with no visible output when correct. Weeks of use without an
attributable failure is the evidence available, and it is worth recording - but none of them has
had its specific check run.

| What | The check that would settle it |
| --- | --- |
| **The nine review-pass fixes** | The three device checks in the 2026-08-22 review-pass entry, now in `Docs/STATUS-ARCHIVE.md`. |
| **Downloads across a connectivity transition** | Item 4 of the downloads follow-up in `STATUS.md`. The link-expiry half has been run; this half has not. |

**Why these stay listed.** When something does break in this area, the failure is rarely
attributable to one system - source resolution, the watchdog, the debrid mint and the network probe
all participate in the same second of wall-clock time, and a user-visible symptom names none of
them. So the phase that owns each of these opens with investigation rather than with a fix. That is
the reason the checks are still worth running even though nothing is currently complaining.

### Open

| What | Where it stands |
| --- | --- |
| **The home screen sometimes draws only the Continue Watching row.** | **Revised 2026-09-04, and the revision matters.** The self-test recorded "zero catalog rows, 3 of 3" on an addon-heavy profile. Observed behaviour is narrower and stranger: it is **intermittent**, Continue Watching **survives**, and **scrolling down sometimes forces the missing rows to load**. That is not a catalogue-fetch failure - a failed fetch would not be rescued by a scroll. It points at row virtualisation or a lazy-load viewport calculation losing its first pass. **Unattributed: this may be a vanilla Nuvio bug.** Settle that first, per Rule 7 in `Docs/UPSTREAM.md` - if vanilla reproduces it, it goes to `Docs/VANILLA-BUGS.md` and the Phase 1 sync may fix it for nothing. |
| **iOS has been run - on SideStore, not TestFlight.** | *Revised 2026-09-24, Phase 8 closeout.* Unsigned Debug IPAs `.41`-`.48` from the SideStore debug feed have run on a physical iPhone. What that proved is recorded in `ROADMAP.md` Phase 8 and `PHASE-8-IOS-BRINGUP-AUDIT.md`: locked-screen background downloads (submitted window), queue order, foreground download and offline playback, and Files-visible diagnostics. What is **still open**: most `.43`-`.48` checklist rows were never reported back (including every `.48` fix); signing, an Apple Developer account and a TestFlight build do not exist. **No stable mobile release follows Phase 8**; see Phase 9's gate. *Phase 9 (2026-09-27):* the 57/58/59 concurrency comparison ran on the phone, and on the final 30-window model about 42 Modern Family episodes (S2 + S3) finished while locked and were checked valid (D16). The `.48` checklist was never run as a formal pass, and TestFlight still does not exist. |
| **The whole consolidated desktop branch (2026-09-16).** | `nuviozdesktop` `claude/desktop-consolidation` merges two lines that had never been built together. Automated gates are green - `desktopTest` 2,050 tests / 0 failures, all pure suites, backend pgTAP - and **nothing on it has been on hardware**. A short checklist covering only the changed seams is at `HANDOFF-desktop-consolidation.md`. Broad physical QA stays deferred; this is QA debt, not open development. |
| **The friend's playback fixes, across the merge.** | Premature EOF and the AIOStreams **Wrong IP** failure were reproducible on a friend's machine and **passed on his dedicated test build**. That build was `01524bb1`, which predates the built-in-subtitle work and sits on the far side of the consolidation merge from the preferences pass. The fixes are verified *as they were then*; re-confirmation on the consolidated MSI is owed. |
| **Prefer built-in subtitles (S16).** | Never exercised. Needs a known embedded-subtitle MKV for the confirm path and a source with no built-in track for the fall-through path. The post-open `track-list` verification is the part with no hardware evidence at all. |
| **iOS Social and Watch Together, physically.** | *Opened 2026-09-17, for Phase 6.* Phase 6 implements Social and Watch Together on iOS rather than deferring them to Phase 8, because the architecture is shared and leaving a whole stack unwritten would only move the work. But **there is still no Apple Developer account**, so none of it can be run on a device. What Phase 6 can honestly claim for iOS is: it builds, the shared implementation is the *same* implementation Android uses, the platform adapters compile, the iOS TODOs are adapter details rather than architectural placeholders, and the shared/pure tests are green. Everything else is debt, and Phase 6 carries a **precise physical-verification matrix** - the Android cross-platform matrix, restated for iOS - written to be *run* when hardware arrives rather than invented then. **Nothing in it may be marked verified, and no iOS row here may become `yes` on the strength of a compile.** Phase 8 owns discharging it. **2026-09-24: Phase 8 did not discharge it.** Phase 8 went to downloads; no iOS party or Social pass was reported. The matrix, the `NowPlayingController` lock-screen transport bypass (Android has `PlayerExternalTransport`, iOS Swift calls mpv directly) and the missing iOS `engineReadiness` now sit on the **mobile stable release gate** (`ROADMAP.md`, Phase 9 §L). **2026-09-28, mobile release hardening:** both adapter items are **fixed in code**, not yet seen on a device - lock-screen, Control Center and headset commands go through `PlayerRemoteCommands` → `PlayerExternalTransport` (the party decides, as for an on-screen button), the foreground return restores the runtime's intent instead of always playing, and iOS reports libmpv's own `engineReadiness` through the shared `mpvEngineReadiness`. The physical matrix itself is still open (`nuvio-z/STATUS.md`, "Mobile release hardening"). |
| **Phase 6 lifecycle matrix, on Android.** | *Opened 2026-09-21 at the Phase 6 closeout, which the maintainer closed without it.* Never run: a party between two Android phones (S20+ and S25+), a phone left in doze for 10+ minutes mid-party, an incoming call, and a Wi-Fi↔cellular handover. Android↔desktop in both directions and the screen-lock Away return **have** been run. Non-blocking QA debt; run it opportunistically, and preserve logs when something goes wrong. |
| **Watch Together on desktop, formally.** | *Corrected 2026-09-17.* `PHASE-4-TWO-CLIENT-VERIFICATION.md` marks all 21 scenarios `NOT RUN`, which now **understates** reality: recent builds have had real **three-user** party use, host transfer included, and it has held up - which is why desktop is treated as a trusted reference peer for Android↔desktop testing in Phase 6. What is genuinely open is that no formal matrix has been *walked*, so the untested edges are unknown rather than known-good. Phase 6 Stage A records what has actually been observed beside the still-unwalked table instead of leaving the blanket `NOT RUN` to be read as "never worked". |
| **Phase 9: two physical checks (2026-09-28).** | Everything else in Phase 9 has physical evidence where the gate asks for it. Still owed, both automated-green: **(1) the folder migration** (D24): launch a build with it over an existing flat library, then check the files moved into `Title/Season XX/`, the library still lists them, Play, autoplay and delete still work, and nothing disappeared. Desktop once, plus one mobile platform (the iOS debug build shows `nuvio_downloads` in Files; Android's folder is app-private, readable with `adb shell run-as com.nuvio.app.z.debug`). **(2) the desktop 60-second fix** (D23): one desktop transfer that keeps receiving for **more than 60 s** through a debrid redirect, with no "Retrying shortly" at the minute and a normal finish. Desktop `.72`'s 24-episode season had no transfer longer than about 30 s. |
| **The Playback settings page, visually.** | ⚠ **It has no render harness** - only setup and social do - so the new Language section and the metered-cap row have been compiled and never drawn. Everything else on that page that moved in the preferences pass is in the same position. |


---

## Maintaining this file

- A new Z feature gets a numbered row **in the same commit as the code**, with its platform column
  filled in. Absent is `no` with a reason, never a blank.
- A feature that is withdrawn moves to §11 with the reason. It does not get deleted - the reason is
  the whole value.
- When something is finally watched running, move it out of §12 and say where it was seen.
- Verify completeness against the commit log:

```
git log --author=Claude --author=Codex --author=Zokaper --format='%s' | grep -E '^(feat|refactor)'
```

Every subject should map to a row here.

**Related:** `Docs/UPSTREAM.md` (the doctrine, versioning and sync), `Docs/PATCH-SURFACE.md` (every
upstream-owned file we modify), `nuvioweb/docs/Z-PORT-MATRIX.md` (the TV app's own answer),
`STATUS.md` (the working handoff), `PLAYBACK_MODES_PLAN.md` (the mode plan and its ledger).

### RC auth correctness verification (2026-10-01)

Existing email/anonymous/browser-code auth and profile startup behavior is corrected on both
RC families through a tested production coordinator. This is a bug correction, not a new
feature or a shipped claim. Full merged-head validation and desktop/iOS physical auth smoke
remain required; all physical iPhone Watch Together acceptance remains open. No stable.
