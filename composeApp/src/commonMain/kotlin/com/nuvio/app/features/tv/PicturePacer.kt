package com.nuvio.app.features.tv

import kotlin.math.abs
import kotlin.math.round

/**
 * Nuvio Z: gives every picture of a film its own turn on a TV that shows exactly as many as the film has.
 *
 * ExoPlayer moves each picture to the nearest turn of the TV, by a clock that wavers a few milliseconds.
 * While the film happens to run halfway between two turns, some pictures go one way and some the other: two
 * get the same turn, one of them is never seen, and the next turn is empty. 22 of 126 on a Xiaomi box
 * (2027-01-02), which looked choppy. So a picture follows the one before it unless it is really out of step.
 */
internal class PicturePacer {
    private var last: Long? = null
    private var apart = 0
    private var apartFor = 0

    /** How many pictures were moved to another turn than ExoPlayer's. */
    var moved = 0
        private set

    /** When to show the next picture, which ExoPlayer wants at [wantedNs]; each stands for [turns] of [turnNs]. */
    fun next(wantedNs: Long, turnNs: Long, turns: Int): Long {
        val due = last?.let { it + turnNs * turns } ?: wantedNs
        val shift = round((due - wantedNs).toDouble() / turnNs)
        val step = if (abs(shift) > 1.0) 0 else shift.toInt()
        // Always off by the same one is no wavering: the picture would stay that much beside the sound.
        apartFor = if (step != 0 && step == apart) apartFor + 1 else 0
        apart = step
        val used = if (apartFor >= PATIENCE) 0 else step
        if (used == 0) apartFor = 0 else moved++
        return (wantedNs + used * turnNs).also { last = it }
    }

    fun restart() {
        last = null
        apartFor = 0
    }

    private companion object {
        /** Two seconds of a film. */
        const val PATIENCE = 48
    }
}
