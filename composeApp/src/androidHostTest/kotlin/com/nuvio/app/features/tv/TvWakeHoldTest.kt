package com.nuvio.app.features.tv

import androidx.media3.exoplayer.ExoTimeoutException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TvWakeHoldTest {
    /** 2027-01-02: this one was blamed on the source that was just opening. */
    @Test
    fun onlyAPlayerThatIsClosingIsIgnored() {
        fun timeout(operation: Int) = RuntimeException("Unexpected runtime error", ExoTimeoutException(operation))
        assertTrue(timeout(ExoTimeoutException.TIMEOUT_OPERATION_RELEASE).isFromClosing())
        assertFalse(timeout(ExoTimeoutException.TIMEOUT_OPERATION_DETACH_SURFACE).isFromClosing())
        assertFalse(RuntimeException("no cause").isFromClosing())
    }
}
