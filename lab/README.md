# The lab

Real copies of the Windows app, used the way a person uses them, against servers we control. For finding bugs, above all the ones that only happen sometimes.

Nothing in the app is changed for it: `agent.jar` is loaded next to a normal build, points it at the lab's servers and presses its buttons. The computer's own mouse and keyboard stay free. No real account, no real source and none of our hosted servers are used.

## "The feature is done, test it, merge if it's good"

That sentence is the whole request. What the agent does:

1. **Write what the feature should do** as scenarios in `scenarios/<feature>.mjs`, if they are not there yet: the normal use, each way it can go wrong, and two people if it touches Social or Watch Together. A scenario is a few lines, see below. A bug that was reported gets a scenario too, and it should fail on the old build.
2. `node lab.mjs build` builds the desktop code as it is now. The build that was there becomes the old one, to compare with. `build phone` builds the Android app from the last commit.
3. `node lab.mjs test <feature>` starts whatever is not running and tries the feature on Windows, Android and iPhone at the same time: on a good line **and on every bad one** (slow, standing still for seconds, failing connections, a far-away friend). `--quick` leaves the bad ones out; it is for while you are still working on it, never for the merge, and its verdict says so.
   Before a release: `--full`, every condition in `lib/conditions.mjs` and one pass over everything else.
4. Have somebody explore it by hand, from a brief made for this change (`TESTER.md`; the maintainer's command for all of this is `/lab <feature>`).
5. Read the verdict, and look at the screenshots in the report even when it says GOOD.

| Verdict | What to do |
| --- | --- |
| `GOOD on ...` | Merge, if the maintainer asked for that. Name the devices, and any bug listed as "the old build fails too". |
| `NOT FINISHED` | Nothing went wrong, but bad connections were not all tried. Not enough for a merge. |
| `NOT TESTED on ...` | That device proves nothing. Say so and why. |
| `NOT GOOD on ...` | Do not merge. Fix it, build, test again. Never make a check looser to get past it: if a check is wrong, say so and say why. |

**Before anything starts it looks for what stands in the way** (`node lab.mjs check` does only that): a phone that is locked, not connected, low on battery or about to lock itself, a pop-up on the iPhone, a build older than the code, a PC that is busy, on its battery, or short of memory because of build tools left running. It then says `NOT STARTED` and what to put right. `--anyway` goes on without the devices that are missing. The iPhone takes part only with `--dnd`, which means: a person has just said that Do Not Disturb is on.

**Each test runs once, and again only where that says something.** Three times for tests marked `moody: true`, which go wrong only now and then, and for those that passed and failed with one and the same build in the last ten days. After a fix, `test <name> --in slow-line` repeats just that test on just that line; no need for `--times`.

A failure is run three times with the same seed (the last time from a new sign-in), so the verdict says "3 of 3" or "1 of 3", and on the old build, so it says whether it is new. A build with no `base` next to it has nothing to compare with, and then every failure counts. So does every failure on a phone, which has only one build.

A freeze counts only when the PC had room to spare; the verdict says how many were left out because it had not. Before a long run, look at Task Manager: on 2026-12-26 a forgotten file search kept a core busy for twelve hours and made the app freeze. A run that was cut off goes on with `--go-on <its folder in runs>` (several with commas, oldest first): what passed, or failed for a reason of the app's own three times over, is not done again. Only with the same builds.

The verdict says which platforms were tried. Repeat that when you report it: what was not tried is not tested.

## One change, the right tests, every device at once

Nobody runs everything. Say in one line what the change could affect and why, then name those tests:

```
node lab.mjs run nothing-works next-episode --on windows,android,iphone     these two, on all three, side by side
node lab.mjs test social --on windows,iphone --quick                        an area, two devices
node lab.mjs run party --on iphone                                          one device
```

**Tests begin signed in.** Signing in, the welcome page and choosing Instant took a third of every test, so the lab does that once per build and person, keeps what the app had stored (`lib/saved.mjs`), and puts it back at the start of each test. `--set start=fresh` signs in every time; `wrong-password`, `setup-wizard`, the public version and short sign-ins always do. On the iPhone `lab_iphone.exe keep` and `put` copy the files over the cable.

`run` is one pass on a good line, for while you write or repair something; `test` is what counts. Never use `run` for a verdict: on 2026-12-26 a whole day of testing went by on perfect connections that way.

It ends in one table, a row per test and condition and a column per device. A device that cannot be used (locked, not connected, build older than the code) is `NOT TESTED` with the reason, never a pass and never a failure. With two people in a test the device under test is the friend's, and Ana is on Windows.

**Who hosts matters.** Two devices with a plus, host first: `--on android+iphone` is Android hosting and the iPhone joining. For a change to Watch Together let each phone host once: `node lab.mjs test party --on iphone+android,android+iphone`. Runs that need the same phone take turns by themselves.

Each device has a lane (`lib/lane.mjs`): its own sources, accounts, knobs and lines, on ports 1000 higher than the lane before, with its own page of knobs (Windows 18200, Android 19200, iPhone 20200). Breaking something for one leaves the others alone. `set`, `open`, `do` and `close` take `--on iphone` too. In a scenario use `mail('ana')`, never a fixed address: the Social backend is shared, so every lane has its own people.

## Real use, before a release

The lab has its own servers, sources and accounts, so it never meets a real add-on, a debrid service or our hosted servers. `real.mjs` does: the published Debug app on all three devices, signed in to the debug account, used by testers like a person would. No scripts, no verdict; it finds what nobody thought of. Guide: `REAL.md`. After the lab has passed, never at the same time: they share the phones.

## Bad connections

They belong to whoever holds the device under test: write `me.` and `friend.` in `lib/conditions.mjs`, and `run --set slow-line` or `--set me.ping=300` works too. They begin once the person is signed in, so that a test reaches what it is about; signing in on a bad line is for `wrong-password` and `setup-wizard`, which sign in by themselves. Every result says what went over the bad line; if nothing did, the run counts as failed, because it proved nothing. Downloads are not tried on the slow line: a whole film would take 15 minutes.

## Phones

`node lab.mjs build phone` makes the Android app from the last commit (in its own worktree, `lab-mobile`), pointed at the lab and named `com.nuvio.app.z.lab`, so the real app and its account on that phone stay as they are. `--on android` uses the S20+ when it is connected and unlocked, or else on an emulator that starts by itself. Other connected phones are never touched (`LAB_PHONES` lists the allowed models). **Never let the S20+ screen go off: only the maintainer can unlock it.** iPhone: on the cable and unlocked it takes part by itself, with a published Debug build whose number the verdict names; setting it up is in `IPHONE.md`.

## Knobs

Everything the lab can change is one list in `lib/knobs.mjs`: each person's ping, jitter, speed and loss, what each source does, delays on every server, how long a sign-in lasts, and numbers the scenarios use. `node lab.mjs knobs` prints them.

```
node lab.mjs run party --set ben.ping=400,a.mode=freeze      hold them for a whole run
node lab.mjs run party-in-step --sweep ben.ping=0,150,400,800      once for each value
node lab.mjs run chaos --times 20                            twenty different seeds
node lab.mjs run chaos --seed 7                              that one again
node lab.mjs set far-friend                                  while it runs, by name of a preset
```

The same knobs are on a page, http://127.0.0.1:18200/, for turning them while looking. A new knob is one `add(...)` line, and then it exists in all of these.

## By hand

`node lab.mjs open 0 ana@lab.test` and `open 1 ben@lab.test` start two people (any e-mail works, any password but `wrong`). `do 0 texts`, `do 0 click "Library"`, `do 0 player`, `do 0 shot C:/x.png` look and press. `close` ends them.

## A scenario

```js
export default [{ area: 'social', people: 2, name: 'my-feature', about: 'One sentence about what must be true.', async run(x) {
  await clean([mail('ana')]);                    // blank account, everything working
  const a = await x.client();                    // a fresh app
  await watching(a, mail('ana'));                // signed in and playing
  await a.click('Some button');
  x.check(await a.has('Some words'), 'says it'); // stops here if it is not so
} }];
```

A test can start partway in, as if the person had used another device: `await before(mail('ana'), { at: [['The Mentalist', 1, 3, 20]], seen: [['The Mentalist', 1, 1]], saved: ['Inception'] })` before they sign in, and then `carryOn(a, 'The Mentalist')`.

`area` groups them (`test social`), `people: 2` lets the two-person conditions apply, `without: ['...']` leaves out a condition that makes no sense, `signs: true` is for a test that signs in by itself instead of with `enter` or `watching`, `moody: true` for one that fails only now and then, `manual: true` keeps it out of `all`, `star: 'ana'` puts Ana instead of the friend on the phone being tested. Steps are in `lib/steps.mjs`, everything a client can do in `lib/client.mjs`. Whatever the scenario does, a run also fails on: a crash or exception in the log, a spinner over 45 seconds with no words, the app freezing, the app gone.

## Pieces

| | |
| --- | --- |
| 18200 | fake add-on and file server, and the knobs (`lib/sources.mjs`, `lib/server.mjs`) |
| 18400 | fake Nuvio account server (`lib/accounts.mjs`) |
| 18401 | the way to the **real** Social backend, running privately in Docker from `nuvio-z-backend`'s own migrations |
| 18700+ | one internet connection per person, where ping, speed, loss and cuts happen (`lib/line.mjs`). `lib/line.check.mjs` runs when the servers start and stops everything if a line damages what it carries: until 2026-12-26 it did, and results on slow, shaky and far lines from before that prove nothing |
| 18500+, 18600+ | the agent inside each app, and its player page |

Files live in `%LOCALAPPDATA%\nuvio-lab`: `build`, `base`, `public`, `media`, `clients`, and `runs` with every report. `R.mkv` is optional: a real episode with people talking and no subtitles in it, with `ext_speechdrift.srt` (25 fps subtitles for that episode) and `ext_otherfilm.srt`; without it the two tests that match subtitles to the sound are left out. Five short test films with a clock in the picture must be in `media` (`A.mkv`, `B.mkv`, `CH.mkv`, `CUT.mkv`, and `MULTI.mkv` with several sound tracks and subtitles). `public` is the Windows version people have now, for `update-public`: download the release's MSI, compare its checksum, and unpack it without installing (`msiexec /a <msi> /qn TARGETDIR=<folder>`) so that `public\Nuvio Z\Nuvio Z.exe` exists. Renew it after every release.

## What the tests cover

| Area | |
| --- | --- |
| `playback` | sources that die, stall, freeze or refuse; losing the internet; the next episode; coming back later, also on another device |
| `social` | friends, recommendations, Watch Together with two and three people, inviting, asking, leaving, Social off |
| `downloads` | sizes, offline, cut off, dead links, closing the app halfway |
| `titles`, `tracks` | Library, marking watched, search; sound, subtitles, sources and episodes picked by hand |
| `accounts`, `starting` | sign-in, two people on one device, profiles and PIN, the setup wizard; opening offline or with the server down, updating from the public version |
| `trakt` | against a stand-in for Trakt. Not on the iPhone: its builds come from GitHub, and those have no Trakt key |

## Not covered yet

TV and Mac. Simkl and MDBList. Downloads of whole seasons and from debrid. An iPhone losing the internet altogether (only the lab's servers can be cut off there). Updating on a phone. Casting, HDR and anything that has to be seen moving to be judged.
