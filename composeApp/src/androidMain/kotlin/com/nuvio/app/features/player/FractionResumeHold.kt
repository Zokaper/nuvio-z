package com.nuvio.app.features.player

internal class FractionResumeHold(var fraction: Float?) {
    var seekIssued: Boolean = false
    val isHolding: Boolean get() = fraction != null

    /** Z: the TV is changing its frame rate for this film, see `TvFrameRateSwitch`. */
    var waitsForTv: Boolean = false
    val holdsStart: Boolean get() = isHolding || waitsForTv
}

internal fun Float?.resumeStartFraction(startPositionMs: Long): Float? =
    this?.takeIf { startPositionMs <= 0L && it > 0f && it < 1f }

internal fun PlayerPlaybackSnapshot.withFractionResumeHold(hold: FractionResumeHold): PlayerPlaybackSnapshot =
    if (hold.holdsStart) copy(isLoading = true) else this
