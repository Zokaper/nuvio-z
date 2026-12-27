package com.nuvio.app.features.details.components

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DetailHeroHeightTest {
    /** An S20+ on its side is 914 x 411 dp, which the page counts as a tablet by its width. */
    @Test
    fun aWidePhoneOnItsSideLeavesRoomForPlay() {
        assertTrue(411.dp - detailHeroHeight(maxWidth = 914.dp, viewportHeight = 411.dp, isTablet = true) >= 120.dp)
    }

    @Test
    fun aNarrowPhoneOnItsSideLeavesRoomForPlay() {
        assertTrue(360.dp - detailHeroHeight(maxWidth = 640.dp, viewportHeight = 360.dp, isTablet = false) >= 120.dp)
    }

    @Test
    fun aPhoneUprightAndATabletKeepTheirPicture() {
        assertEquals((411 * 1.33f).dp.value, detailHeroHeight(411.dp, 914.dp, isTablet = false).value, 0.5f)
        assertEquals((800 * 0.72f).dp.value, detailHeroHeight(1280.dp, 800.dp, isTablet = true).value, 0.5f)
    }
}
