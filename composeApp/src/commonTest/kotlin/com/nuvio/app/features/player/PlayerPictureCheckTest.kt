package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The property values are what the bundled libmpv reported for each kind of file on 2026-12-27. */
class PlayerPictureCheckTest {

    private val film = """[{"id":1,"type":"video","image":false,"albumart":false,"selected":false,"codec":""},{"id":1,"type":"audio","selected":true}]"""

    private fun gaveUp(vid: String?, asked: String?, tracks: String?) = mpvGaveUpOnPicture { name ->
        when (name) {
            "vid" -> vid
            "options/vid" -> asked
            "track-list" -> tracks
            else -> null
        }
    }

    @Test fun aPictureMpvDroppedIsNoticed() = assertTrue(gaveUp("no", "auto", film))

    @Test fun aPictureThatPlaysIsFine() = assertFalse(gaveUp("1", "auto", film))

    @Test fun aPictureTheAppSwitchedOffIsNotMissing() = assertFalse(gaveUp("no", "no", film))

    @Test fun aFileWithOnlySoundOrACoverHasNoneToMiss() {
        assertFalse(gaveUp("no", "auto", """[{"id":1,"type":"audio","selected":true}]"""))
        assertFalse(gaveUp("no", "auto", """[{"id":1,"type":"video","image":true,"albumart":true},{"id":1,"type":"audio"}]"""))
    }

    @Test fun nothingIsConcludedBeforeTheFileIsKnown() {
        assertFalse(gaveUp(null, null, null))
        assertFalse(gaveUp("no", null, film))
        assertFalse(gaveUp("no", "auto", "[]"))
        assertFalse(gaveUp("no", "auto", "not json"))
    }
}
