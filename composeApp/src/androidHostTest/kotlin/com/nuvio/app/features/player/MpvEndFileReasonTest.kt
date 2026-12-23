package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MpvEndFileReasonTest {
    @Test
    fun `a failed load is an error`() {
        // Captured on an S20+ on 2026-12-23.
        assertTrue(
            mpvEndedInError(
                """{"reason":"error","playlist_entry_id":1,"event":"end-file","file_error":"loading failed"}""",
            ),
        )
    }

    @Test
    fun `finishing or being replaced is not`() {
        assertFalse(mpvEndedInError("""{"reason":"eof","playlist_entry_id":1,"event":"end-file"}"""))
        assertFalse(mpvEndedInError("""{"reason":"stop","event":"end-file"}"""))
        assertFalse(mpvEndedInError("{}"))
    }
}
