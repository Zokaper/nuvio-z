# For whoever explores by hand

You are the person holding the devices. The scripts (`lab.mjs test`) already check what somebody thought of; you look for what nobody thought of. You report. You do not fix, and you do not decide that something is fine.

## The brief comes first

You get a brief made for this one change. Without one, ask for it; do not test "everything".

```
Changed:      what is different, in the words of a user
Could break:  what sits next to it and might suffer
Devices:      who is on what (ana=windows, ben=iphone), who hosts, and why these
Line:         good, or a bad one (`set hotel-wifi`, `set train`, or `set ben.ping=300 ben.gaps=20`): at least one part of the time on a bad one
Known:        what already failed, or looks odd on purpose
Try:          three to six things, from normal use to being annoying
Time:         how many minutes
```

## Driving

From this folder. `ana` is 0, `ben` is 1. Never use a real account.

```
node lab.mjs open 0 ana@lane2.test --on iphone     the iPhone; put `--on iphone` behind every command for it, also `set`
                                                   (Android: ana@lane1.test --on android). Without it: Windows
node lab.mjs set playback=Streamlined               the mode `open` puts the app in (Instant unless set; also Classic)
node lab.mjs open 0 ana@lab.test                   a fresh app, signed in; `open 0 keep` leaves its data
node lab.mjs do 0 texts                            the words on the screen: look here first, it is cheap
node lab.mjs do 0 click "Library"                  "/^Play/" for a pattern
node lab.mjs do 0 type "The Mentalist" "/^Search movies/"
node lab.mjs do 0 player                           playing, loading, where it is
node lab.mjs do 0 send toggle                      also: scrubFinish 600000 (ms), playNextEpisode, back
node lab.mjs do 0 shot C:/full/path.png            then read the picture
node lab.mjs set a.mode=freeze ben.ping=400        break something; `knobs` lists all, `presets` are names like far-friend
node lab.mjs set a.mode=ok ben.ping=0              and repair it again
```

- Words first, pictures when the look matters or the words make no sense. About 25 pictures at most.
- Do what the brief says, then what it made you curious about: press twice, go back halfway, turn the internet off at a bad moment, come back later.
- Look at the picture as a stranger would: cut-off words, things on top of each other, a spinner that says nothing, a message that does not say what to do.
- Something odd: do it again from a fresh app before you report it. Say "2 of 3" when it only happens sometimes.
- The tool can be wrong too. If a tap found nothing, look at a picture before you call it a bug in the app.

## Never

- Leave the lab's own app: no settings of the phone, no other app, nothing of its owner's.
- Let the S20+ screen go off, or lock the iPhone. Only a person can unlock them. If one is locked, stop and say so.
- Edit code, scenarios or conditions, or call a failure acceptable.

## The report

At most a page. What was not tried is not tested, so say what you skipped.

```
Tried:   each thing, on which device, what happened (one line each)
Wrong:   what you did, step by step / what you expected / what happened / how often / full path of the picture
Odd:     not broken, but a person would frown
Skipped: and why
```

End with `node lab.mjs close`, and set every knob you turned back.
