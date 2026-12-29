package com.nuvio.app.features.report

import kotlin.test.Test
import kotlin.test.assertEquals

class ShakeDetectorTest {
    private fun shakes(samples: Sequence<Pair<Long, Float>>): Int {
        val detector = ShakeDetector()
        return samples.count { (at, g) -> detector.onSample(g * 9.81f, 0f, 0f, at) }
    }

    @Test
    fun shakingForASecondAndAHalfIsOneShake() =
        assertEquals(1, shakes((0L..1_500L step 20).asSequence().map { it to if (it / 60 % 2 == 0L) 3.2f else 0.6f }))

    @Test
    fun aDropWalkingAndTurningOverInBedAreNot() {
        assertEquals(0, shakes(sequenceOf(0L to 1f, 20L to 6f, 40L to 5f, 60L to 1f, 500L to 3f)))
        assertEquals(0, shakes((0L..10_000L step 20).asSequence().map { it to if (it % 500 < 40) 1.7f else 1f }))
        assertEquals(0, shakes((0L..10_000L step 20).asSequence().map { it to if (it % 900 < 20) 2.6f else 1f }))
    }
}
