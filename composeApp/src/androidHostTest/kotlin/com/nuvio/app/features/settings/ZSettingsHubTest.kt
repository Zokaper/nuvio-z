package com.nuvio.app.features.settings

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.buildHasKeyFor
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The reorganised Settings hub (setup + settings pass) and the search that has to follow it.
 *
 * ⚠ Settings search fails silently: a row that moved but was not re-indexed still finds, then lands
 * on a page where the row no longer is. These pin every entry the move touched.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h900dp-port")
class ZSettingsHubTest {
    @get:Rule
    val compose = createComposeRule()

    private fun entries(
        liquidGlass: Boolean = false,
        runSetupAgain: Boolean = true,
        checkForUpdates: Boolean = true,
    ): List<SettingsSearchEntry> {
        var result = emptyList<SettingsSearchEntry>()
        compose.setContent {
            NuvioTheme {
                result = settingsSearchEntries(
                    isTablet = false,
                    pluginsEnabled = true,
                    downloadsEnabled = true,
                    notificationsEnabled = true,
                    externalPlayerSupported = true,
                    supportersContributorsPageEnabled = true,
                    accountDeletionEnabled = false,
                    personalMediaAddonCopyEnabled = false,
                    liquidGlassNativeTabBarSupported = liquidGlass,
                    switchProfileAvailable = true,
                    checkForUpdatesAvailable = checkForUpdates,
                    runSetupAgainAvailable = runSetupAgain,
                )
            }
        }
        compose.waitForIdle()
        return result
    }

    private fun List<SettingsSearchEntry>.byKey(key: String): SettingsSearchEntry =
        assertNotNull(firstOrNull { it.key == key }, "no search entry '$key'")

    @Test
    fun whatIsGoneIsNotFound() {
        val keys = entries().map { it.key }
        assertFalse("advanced-setup" in keys)
        assertFalse("show-advanced-settings" in keys)
    }

    @Test
    fun navigationRowsLandOnTheNavigationPageNotAppearance() {
        val all = entries()
        assertEquals(SettingsSearchTarget.Page(SettingsPage.Navigation), all.byKey("navigation").target)
        assertEquals(SettingsSearchTarget.Page(SettingsPage.Navigation), all.byKey("nav-bar-style").target)
        // Android only; a Liquid Glass entry would be a dead end on this platform.
        assertFalse(all.any { it.key == "liquid-glass" })
    }

    @Test
    fun movedRowsSayWhereTheyNowLive() {
        val all = entries()
        assertEquals("Go through setup again", all.byKey("run-setup-again").title)
        assertEquals(SettingsSearchTarget.RunSetupAgain, all.byKey("run-setup-again").target)
        assertEquals(SettingsSearchTarget.Page(SettingsPage.About), all.byKey("page-About").target)
        // Done from the result itself, not by opening the page it is on.
        assertEquals("About and updates", all.byKey("check-updates").page)
        assertEquals(SettingsSearchTarget.CheckForUpdates, all.byKey("check-updates").target)
        assertEquals("Colour", all.byKey("layout").title)
        assertEquals("Sources", all.byKey("content-discovery").title)
        mapOf(
            "playback-decoder-priority" to SettingsPage.PlayerEngine,
            "playback-stream-mode" to SettingsPage.ChoosingFiles,
            "playback-preferred-audio" to SettingsPage.Language,
            "playback-auto-play-next" to SettingsPage.SkippingAndControls,
            "playback-vod-cache" to SettingsPage.Buffering,
            "playback-downmix" to SettingsPage.SoundOutput,
            "playback-introdb-key" to SettingsPage.SkipTimes,
            "playback-libass" to SettingsPage.SubtitleLoading,
            "home-catalogs" to SettingsPage.HomeRows,
            "meta-cast" to SettingsPage.PageParts,
            "stream-badge-urls" to SettingsPage.PostersAndBadges,
        ).forEach { (key, page) ->
            all.firstOrNull { it.key == key }?.let { assertEquals(SettingsSearchTarget.Page(page), it.target, key) }
        }
    }

    @Test
    fun noRowIsLeftOnAPageThatWasTakenApart() {
        // Each row of these pages moved by name. One that upstream adds lands here until it has a home.
        val strays = entries().filter { it.key.startsWith("playback-") && zSearchHome(it.key) == null }
        assertEquals(emptyList(), strays.map { it.key })
    }

    @Test
    fun aKeyIsUsedOnce() {
        val keys = entries().map { it.key }
        assertEquals(emptyList(), keys.groupBy { it }.filterValues { it.size > 1 }.keys.toList())
    }

    @Test
    fun runSetupAgainIsOnlyIndexedWhereItCanOpen() {
        assertFalse(entries(runSetupAgain = false).any { it.key == "run-setup-again" })
    }

    @Test
    fun trackingLivesUnderIntegrations() {
        assertEquals(SettingsPage.Integrations, SettingsPage.TraktAuthentication.parentPage)
        // A build without a key for any tracker (a local one, as a rule) has nothing to find there.
        val offered = TrackingProviderId.entries.any(::buildHasKeyFor)
        assertEquals(offered, entries().any { it.key == "tracking" })
    }

    @Test
    fun everyPageTargetIsReachableFromTheHub() {
        // Back from any page ends at the first one.
        SettingsPage.entries.forEach { page ->
            var current: SettingsPage? = page
            var steps = 0
            while (current != null && current != SettingsPage.Root && steps < 8) {
                current = current.previousPage()
                steps++
            }
            assertTrue(page == SettingsPage.Root || current == SettingsPage.Root, "$page is not under Root")
        }
    }

    @Test
    fun theZPagesAreAppendedNeverInserted() {
        // Saved navigation state and `SettingsPageRoute` match pages by name, and upstream's order
        // must survive a sync: the Z pages come last, in the order they were added.
        val own = SettingsPage.entries.dropWhile { it != SettingsPage.Navigation }.map { it.name }
        assertEquals(
            listOf(
                "Navigation", "About", "Downloads", "KeepNuvioWorking", "Language", "SkippingAndControls", "ThisDevice",
                "HomeRows", "PageParts", "ChoosingFiles", "PlayerEngine", "Buffering", "SoundOutput", "SubtitleLoading",
                "SkipTimes", "TmdbAndRatings", "PostersAndBadges", "MoreConnections", "CrashReports",
            ),
            own,
        )
    }
}
