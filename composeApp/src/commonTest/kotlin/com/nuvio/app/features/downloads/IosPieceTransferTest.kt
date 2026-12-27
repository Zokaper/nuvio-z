package com.nuvio.app.features.downloads

import com.nuvio.app.features.downloads.IosPieceTransfer.Piece
import com.nuvio.app.features.downloads.IosPieceTransfer.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IosPieceTransferTest {
    private val mb = 1024L * 1024L

    @Test
    fun onlyALossWorthTheTroubleCutsADownloadUp() {
        assertNull(IosPieceTransfer.pieceBytesAfterLoss(10 * mb))
        assertEquals(32 * mb, IosPieceTransfer.pieceBytesAfterLoss(40 * mb))
        assertEquals(300 * mb, IosPieceTransfer.pieceBytesAfterLoss(600 * mb))
        assertEquals(512 * mb, IosPieceTransfer.pieceBytesAfterLoss(9_000 * mb))
    }

    @Test
    fun thePiecesMakeExactlyTheWholeFile() {
        val total = 1_271L * mb + 123
        var kept = 0L
        var asked = 0
        while (true) {
            val piece = IosPieceTransfer.nextPiece(kept, total, 300 * mb) ?: break
            assertEquals(kept, piece.start)
            kept += piece.length
            asked += 1
        }
        assertEquals(total, kept)
        assertEquals(5, asked)
        assertEquals("bytes=0-99", Piece(0, 100).rangeHeader)
        // No request of its own for a last crumb.
        assertEquals(Piece(0, 101 * mb), IosPieceTransfer.nextPiece(0, 101 * mb, 100 * mb))
    }

    @Test
    fun aPieceIsKeptOnlyWhenItFits() {
        val piece = Piece(100, 50)
        fun judge(status: Int = 206, range: String? = "bytes 100-149/1000", kept: Long = 100, received: Long = 50) =
            IosPieceTransfer.judge(piece, kept, 1000, status, range, received)
        assertEquals(Verdict.KEEP, judge())
        assertEquals(Verdict.KEEP, judge(range = "bytes 120-149/1000"))
        assertEquals(Verdict.TRY_AGAIN, judge(received = 49))
        assertEquals(Verdict.TRY_AGAIN, judge(kept = 90))
        assertEquals(Verdict.TRY_AGAIN, judge(range = "bytes 0-49/1000"))
        assertEquals(Verdict.OTHER_FILE, judge(range = "bytes 100-149/2000"))
        assertEquals(Verdict.WHOLE_FILE, judge(status = 200, range = null, received = 1000))
    }
}
