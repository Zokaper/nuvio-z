package com.nuvio.app.features.playback

// No imports: which message and which buttons is decided here, so it can be tested without a screen.

/** Why nothing is playing. One value per thing worth telling the viewer. */
enum class PlaybackProblemKind {
    /** The automatic modes tried everything they had. */
    NoneWouldPlay,

    /** It played, then died. */
    StoppedWorking,

    /** It never showed a frame. */
    DidNotStart,

    /** The file is fine and this device has no decoder for it. */
    CannotDecode,

    DamagedDownload,

    /** Asked for before its release date. Nothing was tried. */
    NotOutYet,

    /** Sources were found and every one is a different title. Nothing was tried. */
    OnlyOtherTitles,
}

enum class PlaybackProblemAction { NextSource, ChooseSource, TryAgain, StreamInstead, OpenDownloads, GoBack }

data class PlaybackProblem(
    val kind: PlaybackProblemKind,
    /** How many sources were tried. Only [PlaybackProblemKind.NoneWouldPlay] says it. */
    val triedCount: Int = 0,
    /** Whole minutes watched, or 0 when saying it would be silly. */
    val minutesIn: Int = 0,
    /** Another source is ready to take over. */
    val hasNextSource: Boolean = false,
    /** A Watch Together guest who may not pick has no list to be sent to. */
    val canChooseSource: Boolean = true,
    /** TorBox served what failed, so its own status is worth showing. */
    val fromTorbox: Boolean = false,
    /** For [PlaybackProblemKind.NotOutYet], ready to read. Null when only the year is known. */
    val releaseDate: String? = null,
)

/** A file this device can't play or a broken download has nothing to do with TorBox. */
fun PlaybackProblem.asksTorbox(): Boolean = fromTorbox && when (kind) {
    PlaybackProblemKind.NoneWouldPlay, PlaybackProblemKind.StoppedWorking, PlaybackProblemKind.DidNotStart -> true
    else -> false
}

/** The buttons, the likeliest fix first. The way out is always there, and always last. */
fun playbackProblemActions(problem: PlaybackProblem): List<PlaybackProblemAction> {
    val choose = PlaybackProblemAction.ChooseSource.takeIf { problem.canChooseSource }
    val fixes = when (problem.kind) {
        PlaybackProblemKind.NoneWouldPlay,
        PlaybackProblemKind.StoppedWorking,
        PlaybackProblemKind.DidNotStart,
        -> if (problem.hasNextSource) {
            listOfNotNull(PlaybackProblemAction.NextSource, choose)
        } else {
            listOfNotNull(choose, PlaybackProblemAction.TryAgain)
        }
        // Trying the same file again cannot help.
        PlaybackProblemKind.CannotDecode ->
            listOfNotNull(PlaybackProblemAction.NextSource.takeIf { problem.hasNextSource }, choose)
        PlaybackProblemKind.DamagedDownload -> listOfNotNull(
            PlaybackProblemAction.StreamInstead.takeIf { problem.canChooseSource },
            PlaybackProblemAction.OpenDownloads,
        )
        PlaybackProblemKind.NotOutYet,
        PlaybackProblemKind.OnlyOtherTitles,
        -> listOfNotNull(choose)
    }
    return fixes + PlaybackProblemAction.GoBack
}

/** Minutes worth mentioning. Under one, "you were 0 minutes in" says nothing. */
fun playbackProblemMinutes(lastPlayedMs: Long): Int = (lastPlayedMs / 60_000L).coerceAtLeast(0L).toInt()
