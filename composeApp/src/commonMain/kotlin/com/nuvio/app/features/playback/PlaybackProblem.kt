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
)

/** The buttons, the likeliest fix first. The way out is always there, and always last. */
fun playbackProblemActions(problem: PlaybackProblem): List<PlaybackProblemAction> {
    val choose = PlaybackProblemAction.ChooseSource.takeIf { problem.canChooseSource }
    val fixes = when (problem.kind) {
        PlaybackProblemKind.NoneWouldPlay -> listOfNotNull(choose, PlaybackProblemAction.TryAgain)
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
    }
    return fixes + PlaybackProblemAction.GoBack
}

/** Minutes worth mentioning. Under one, "you were 0 minutes in" says nothing. */
fun playbackProblemMinutes(lastPlayedMs: Long): Int = (lastPlayedMs / 60_000L).coerceAtLeast(0L).toInt()
