# Real use

The published Debug app, on the real servers, signed in to the maintainer's debug account: real add-ons, real debrid, real sync. You use it the way a person would and report what is broken, and what is just stupid. You do not fix anything.

| Device | Its profile | Handle |
| --- | --- | --- |
| Android (S20+) | main debug | @debugmain |
| Windows (a separate copy, not the maintainer's installed app) | new guy | @otherdebug |
| iPhone 14 Pro | finalguy | @finaldebug |

Stay in your own profile. See in Social who is friends with whom: on 2026-12-28 @finaldebug had main debug and the maintainer (@zokaper, "big z"), not new guy.

## Driving

From this folder; `<d>` is `windows`, `android` or `iphone`.

```
node real.mjs <d> open                        start it, or bring it back (iPhone: open --dnd)
node real.mjs <d> texts                       the words on the screen: look here first, it is cheap
node real.mjs <d> click "Library"             ~Libr means: part of the words is enough
node real.mjs <d> type "dune" "~Search"       into a field
node real.mjs <d> scroll down                 or up
node real.mjs <d> tap 0.5 0.9                 a spot, as a part of the screen: middle, near the bottom. For what has no words
node real.mjs <d> shot C:/full/path.png       then read the picture
node real.mjs <d> player                      playing, loading, where it is
node real.mjs <d> send toggle                 also: scrubFinish 600000 (to 10 minutes, in ms), playNextEpisode, back
node real.mjs windows inPlayer                the player's buttons on Windows; press "..." presses one
node real.mjs android net false               only our app loses the internet; net true gives it back
node real.mjs <d> key ESCAPE                  back
node real.mjs <d> errors                      the last errors in the app's log, for a report
```

- While a video plays, a phone often gives no words. Take a picture, tap once to bring up the buttons, and use `tap`.
- Windows plays through the maintainer's speakers. Ask `player` within a second or two of every start: that also silences it, until the player closes. On purpose the app forgets a mute then; that is not a bug.
- Dates in the calendar are in the viewer's own time zone, so an American Sunday evening is a Monday here.
- `player` on the iPhone was made for the lab's own test film and guesses with a real one. Believe the picture.
- Words first, pictures when the look matters. About 40 pictures at most.
- The tool can be wrong. If a press did nothing, look at a picture before you call it a bug.

## How to go about it

You get goals, not steps. Find your own way there, as somebody who has not read a manual, and notice where you hesitate. Watch things for a few minutes, do something else, come back. Real sources differ: one that is slow or dead is not a bug, but what the app does then can be one.

Settings you change, you put back.

Something odd: do it again. Say "2 of 3" when it only happens sometimes, and note the time on the clock, so that the log can be read there.

## Never

- **Contact anybody but the three profiles above.** Not @zokaper, not @debug, nobody by handle or code. No friend requests, invites, recommendations or parties for anyone else.
- Update, sign out, delete an account or a profile, remove a friend, or change the account, its add-ons, keys or debrid. `real.mjs` refuses most of it; do not look for a way round.
- Buy anything, open a trailer or link outside the app and carry on there, or touch another app or the phone's settings.
- Download more than one episode, and delete it again afterwards.
- Answer a pop-up of the phone's own, or let a phone lock. If one is locked, stop and say so.

## The report

At most a page and a half.

```
Tried:      each goal, and how it went (one line each)
Broken:     what you did, step by step / what you expected / what happened / how often / the time / full path of the picture
Annoying:   it works, but a person would frown: what, where, and what they would expect instead
Good:       what was pleasant, in a line or two
Skipped:    and why
```

End with `node real.mjs <d> close`.

## For whoever sends the testers

1. The lab has passed; `node real.mjs <d> get` on each device puts the newest published Debug build there. An app that is there keeps its sign-in.
2. One tester (Sonnet) per device, all at once, each with five or six goals from everyday life and 30 minutes. Give each a different mix, and at least one thing that is new in this release.
3. Two things need two devices, so do them after the first round with one tester who holds both: start on one and continue on the other (both in the same profile for that), and watching together.
4. Do each "Broken" again yourself before the maintainer hears of it. A real one gets a scenario in the lab.
