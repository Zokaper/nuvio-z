package com.nuvio.app.features.autosync

import com.nuvio.app.features.player.SubtitleSyncCue
import kotlin.math.abs
import kotlin.math.max

/**
 * Z: lines a subtitle up with the video's own subtitles part by part.
 *
 * A subtitle made for another cut (a TV broadcast against a web release) is off by a different amount after
 * every ad break. [AutoSyncTimelineRetimer] looks for one shift and one speed for the whole film and refuses it.
 * Here every line may have its own shift, and changing it costs [SWITCH_COST], so it changes only where many
 * lines agree on it.
 *
 * Measured 2026-12-30 on 230 subtitle files of 14 videos: a subtitle of another film never scored above 0.073,
 * the one this was written for (The Mentalist S3E5, HDTV against WEB-DL) 0.37. Runs only after the retimer gave up.
 */
internal object AutoSyncStepAligner {
    private const val MAX_SHIFT_MS = 15_000L
    private const val STEP_MS = 100L
    private const val TOLERANCE_MS = 300.0
    private const val SWITCH_COST = 5.0
    private const val MIN_SCORE = 0.2
    private const val MIN_CUES = 60
    private const val MIN_LINE_MS = 700L
    private const val SHIFTS = (2 * MAX_SHIFT_MS / STEP_MS + 1).toInt()

    fun align(
        reference: List<SubtitleSyncCue>,
        target: List<SubtitleSyncCue>,
        cancellationCheck: () -> Unit = {},
    ): AutoSyncTimelineRetimeResult? {
        if (target.size < MIN_CUES) return null
        val starts = reference.map { it.startTimeMs }.distinct().sorted().toLongArray()
        if (starts.size < MIN_CUES) return null

        // Viterbi: rows are lines, columns are shifts. A line's score is how close a line of the video starts,
        // less what any shift would give at that place, so that dense dialogue proves nothing by itself.
        val from = Array(target.size) { ShortArray(SHIFTS) }
        var total = DoubleArray(SHIFTS)
        val scores = DoubleArray(SHIFTS)
        for (row in target.indices) {
            if (row % 64 == 0) cancellationCheck()
            scoreRow(starts, target[row].startTimeMs, scores)
            var best = 0
            for (shift in 1 until SHIFTS) if (total[shift] > total[best]) best = shift
            val jump = total[best] - SWITCH_COST
            val next = DoubleArray(SHIFTS)
            for (shift in 0 until SHIFTS) {
                val stay = row == 0 || total[shift] >= jump
                from[row][shift] = (if (stay) shift else best).toShort()
                next[shift] = (if (stay) total[shift] else jump) + scores[shift]
            }
            total = next
        }
        var column = total.indices.maxBy { total[it] }
        val score = total[column] / target.size
        if (score < MIN_SCORE) return null

        val columns = IntArray(target.size)
        for (row in target.indices.reversed()) {
            columns[row] = column
            column = from[row][column].toInt()
        }
        val shifts = LongArray(target.size)
        var parts = 0
        var matched = 0
        var begin = 0
        while (begin < target.size) {
            var end = begin
            while (end < target.size && columns[end] == columns[begin]) end++
            val coarse = columns[begin] * STEP_MS - MAX_SHIFT_MS
            val residuals = (begin until end)
                .map { nearestDistance(starts, target[it].startTimeMs + coarse) }
                .filter { abs(it) <= TOLERANCE_MS }
                .sorted()
            matched += residuals.size
            shifts.fill(coarse + (residuals.getOrNull(residuals.size / 2) ?: 0L), begin, end)
            parts++
            begin = end
        }
        // Where the timing jumps back, the line before the jump may land on the first one after it. That line
        // belongs to the new part then: the jump was put one line too late.
        for (row in target.lastIndex - 1 downTo 0) {
            val apart = target[row].endTimeMs <= target[row + 1].startTimeMs
            val shortest = minOf(target[row + 1].startTimeMs - target[row].startTimeMs, MIN_LINE_MS)
            val between = target[row + 1].startTimeMs + shifts[row + 1] - target[row].startTimeMs - shifts[row]
            if (apart && between < shortest) shifts[row] = shifts[row + 1]
        }

        return AutoSyncTimelineRetimeResult(
            cues = moved(target, shifts),
            groups = emptyList(),
            targetCoverage = matched.toDouble() / target.size,
            referenceCoverage = (matched.toDouble() / starts.size).coerceAtMost(1.0),
            skippedTargetCues = target.size - matched,
            skippedReferenceCues = max(0, starts.size - matched),
            longestTargetSkipRun = 0,
            averageGroupCost = 0.0,
            oneToOneGroups = matched,
            oneToTwoGroups = 0,
            twoToOneGroups = 0,
            oneToThreeGroups = 0,
            threeToOneGroups = 0,
            twoToTwoGroups = 0,
            confident = true,
            alignmentSource = "steps:$parts",
            alignmentInterceptMs = shifts.sorted()[shifts.size / 2].toDouble(),
            activityScore = score,
        )
    }

    private fun scoreRow(starts: LongArray, startMs: Long, into: DoubleArray) {
        var sum = 0.0
        val first = startMs - MAX_SHIFT_MS
        var index = firstAtOrAfter(starts, first)
        for (shift in 0 until SHIFTS) {
            val at = first + shift * STEP_MS
            while (index < starts.size && starts[index] < at) index++
            var distance = Double.MAX_VALUE
            if (index < starts.size) distance = (starts[index] - at).toDouble()
            if (index > 0) distance = minOf(distance, (at - starts[index - 1]).toDouble())
            into[shift] = max(0.0, 1.0 - distance / TOLERANCE_MS)
            sum += into[shift]
        }
        val chance = sum / SHIFTS
        for (shift in 0 until SHIFTS) into[shift] -= chance
    }

    /** Where the closest start is, seen from [at]. */
    private fun nearestDistance(starts: LongArray, at: Long): Long {
        val index = firstAtOrAfter(starts, at)
        val after = starts.getOrNull(index)?.minus(at)
        val before = starts.getOrNull(index - 1)?.minus(at)
        return when {
            after == null -> before ?: 0L
            before == null -> after
            else -> if (after <= -before) after else before
        }
    }

    private fun firstAtOrAfter(starts: LongArray, at: Long): Int {
        var low = 0
        var high = starts.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (starts[middle] < at) low = middle + 1 else high = middle
        }
        return low
    }

    /** In order, and without lines on top of each other where a part moves back over the one before it. */
    private fun moved(target: List<SubtitleSyncCue>, shifts: LongArray): List<AutoSyncRetimedCue> {
        val cues = ArrayList<AutoSyncRetimedCue>(target.size)
        var previous = 0L
        for (index in target.indices) {
            val cue = target[index]
            val start = max(cue.startTimeMs + shifts[index], previous)
            cues += AutoSyncRetimedCue(cue.startTimeMs, cue.endTimeMs, start, max(cue.endTimeMs + shifts[index], start + 1L))
            previous = start
        }
        for (index in 0 until cues.lastIndex) {
            if (target[index].endTimeMs > target[index + 1].startTimeMs) continue
            val next = cues[index + 1].startTimeMs
            if (cues[index].endTimeMs > next && next > cues[index].startTimeMs) cues[index] = cues[index].copy(endTimeMs = next)
        }
        return cues
    }
}
