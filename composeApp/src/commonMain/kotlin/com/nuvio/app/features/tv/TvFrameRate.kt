package com.nuvio.app.features.tv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.round

/**
 * Nuvio Z: a film has 24 pictures a second and a TV usually shows 60, so some stand longer than others
 * and slow movements stutter. This has the TV show exactly as many as the film has. It belongs to the
 * TV in front of you, so it is kept on the device and not synced. Android fills in the rest.
 */
internal object TvFrameRate {
    /** The TV offers more than one. */
    var available by mutableStateOf(false)
    var enabled by mutableStateOf(false)

    var save: (Boolean) -> Unit = {}

    /** The player is gone, so the TV goes back to what it had. */
    var release: () -> Unit = {}

    fun set(on: Boolean) {
        enabled = on
        save(on)
    }

    /**
     * The best of [rates] for a film with [film] pictures a second: each picture stands for a whole
     * number of the TV's. [now] stays when it fits, as every change is a black screen for a moment.
     * Otherwise the highest one, which keeps the player's own movements smooth. Null when none fits.
     */
    fun best(film: Float, rates: List<Float>, now: Float): Float? {
        if (film < 10f) return null
        fun fits(rate: Float): Boolean {
            val times = round(rate / film)
            return times >= 1f && abs(rate - film * times) / rate < FITS
        }
        return if (fits(now)) now else rates.filter(::fits).maxOrNull()
    }

    /**
     * Pictures a second, from the times of the first pictures in a file, or null while there are too
     * few. Files round those times, so the result is moved to the nearest rate films are made in.
     */
    fun measure(timesUs: LongArray, count: Int): Float? {
        if (count < MEASURED) return null
        val sorted = timesUs.copyOf(count).also { it.sort() }
        // The last few may still have pictures coming in between them.
        val last = count - 1 - LATE
        val spanUs = sorted[last] - sorted[0]
        if (spanUs <= 0L) return null
        return filmRate(last * 1_000_000f / spanUs)
    }

    fun filmRate(rate: Float): Float? = FILM_RATES.minBy { abs(it - rate) }.takeIf { abs(it - rate) / rate < 0.012f }

    const val MEASURED = 48
    private const val LATE = 8
    private const val FITS = 0.0006f

    /** 24 and 23.976 cannot be told apart this early. Nearly every film is the second. */
    private val FILM_RATES = listOf(23.976f, 25f, 29.97f, 50f, 59.94f)
}
