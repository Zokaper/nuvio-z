package com.nuvio.app.features.player

/**
 * Whose turn it is with something all player screens share.
 *
 * When a source dies, the next player is on screen before the old one has finished leaving. The old one used to clear the
 * shared source search as it went, and with it the fresh link the new one had just asked for: that waited fifteen seconds
 * for a list that never came, and ended in "None of these sources would play" (iPhone on a slow line, 2026-12-28).
 */
internal class PlayerScreenTurns {
    private var latest = 0

    var isTaken = false
        private set

    fun take(): Int {
        isTaken = true
        return ++latest
    }

    /** True when nobody took over since [turn], so whoever leaves also cleans up. */
    fun giveBack(turn: Int): Boolean {
        if (turn != latest || !isTaken) return false
        isTaken = false
        return true
    }
}
