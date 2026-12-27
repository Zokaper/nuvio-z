package com.nuvio.app.features.downloads

/**
 * How a download goes on after its link died, on iOS.
 *
 * The background session keeps what it has received to itself and throws it away when the task ends, and a link that
 * expires halfway ends it: the session asks for the rest, gets a refusal of a few bytes, and that is the "file". A big
 * film from a source with short-lived links could therefore never finish. After such a loss the rest is asked for in
 * pieces, each kept on disk, so that a dead link costs one piece. A download whose link holds is never cut up: the
 * whole file in one task is what keeps moving while the phone is locked.
 */
internal object IosPieceTransfer {
    const val SMALLEST_PIECE_BYTES = 32L * 1024L * 1024L
    const val LARGEST_PIECE_BYTES = 512L * 1024L * 1024L

    /** For a download found with pieces on disk after a restart, when nobody remembers how far its link got. */
    const val DEFAULT_PIECE_BYTES = 128L * 1024L * 1024L

    data class Piece(val start: Long, val length: Long) {
        val rangeHeader: String get() = "bytes=$start-${start + length - 1}"
    }

    /** Null when so little was lost that starting again is simpler. Half, so that the next link most likely holds. */
    fun pieceBytesAfterLoss(arrivedBytes: Long): Long? =
        if (arrivedBytes < SMALLEST_PIECE_BYTES) null
        else (arrivedBytes / 2).coerceIn(SMALLEST_PIECE_BYTES, LARGEST_PIECE_BYTES)

    /** What to ask for next, or null when everything is there. Without a known size there is no telling the end. */
    fun nextPiece(keptBytes: Long, totalBytes: Long, pieceBytes: Long): Piece? {
        val left = totalBytes - keptBytes
        if (left <= 0L) return null
        // A last crumb is not worth a request of its own.
        return Piece(keptBytes, if (left < pieceBytes + SMALLEST_PIECE_BYTES / 4) left else pieceBytes)
    }

    enum class Verdict {
        /** Belongs behind what is on disk. */
        KEEP,

        /** The server ignored the range and sent all of it. */
        WHOLE_FILE,

        /** Another file than the one the pieces came from: they are worthless. */
        OTHER_FILE,

        /** Cut short, or not the part that was asked for. */
        TRY_AGAIN,
    }

    fun judge(
        piece: Piece,
        keptBytes: Long,
        totalBytes: Long,
        statusCode: Int,
        contentRange: String?,
        receivedBytes: Long,
    ): Verdict {
        if (statusCode != 206) return Verdict.WHOLE_FILE
        val sentTotal = parseContentRangeTotal(contentRange)
        if (sentTotal != null && sentTotal != totalBytes) return Verdict.OTHER_FILE
        // The session may itself have asked again inside the piece, so the range can begin later, never earlier.
        val sentStart = parseContentRangeStart(contentRange)
        if (sentStart != null && sentStart !in piece.start until piece.start + piece.length) return Verdict.TRY_AGAIN
        return if (keptBytes == piece.start && receivedBytes == piece.length) Verdict.KEEP else Verdict.TRY_AGAIN
    }
}
