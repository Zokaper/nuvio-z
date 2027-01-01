package com.nuvio.app.features.settings

import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.features.setup.AdvancedSetupCategory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** The page with what a release changed in [area]. */
internal fun zSettingsPageFor(area: AdvancedSetupCategory): SettingsPage = when (area) {
    AdvancedSetupCategory.PlaybackMode -> SettingsPage.Playback
    AdvancedSetupCategory.Player, AdvancedSetupCategory.Skipping -> SettingsPage.SkippingAndControls
    AdvancedSetupCategory.Subtitles -> SettingsPage.Subtitles
    AdvancedSetupCategory.Language -> SettingsPage.Language
    AdvancedSetupCategory.Downloads -> SettingsPage.Downloads
    AdvancedSetupCategory.Navigation -> if (RemoteInput.isTelevision) SettingsPage.Root else SettingsPage.Navigation
    AdvancedSetupCategory.Theme -> SettingsPage.Appearance
    AdvancedSetupCategory.Posters -> SettingsPage.PosterCustomization
    AdvancedSetupCategory.Home -> SettingsPage.Homescreen
    AdvancedSetupCategory.DetailPage -> SettingsPage.MetaScreen
    AdvancedSetupCategory.SourceList -> SettingsPage.Streams
    AdvancedSetupCategory.Social -> SettingsPage.Social
    AdvancedSetupCategory.Metadata -> SettingsPage.TmdbAndRatings
    AdvancedSetupCategory.Tracking -> SettingsPage.Integrations
    AdvancedSetupCategory.Notifications -> if (RemoteInput.isTelevision) SettingsPage.Root else SettingsPage.Notifications
    AdvancedSetupCategory.Startup -> SettingsPage.ThisDevice
}

/**
 * A Settings page from outside Settings, such as What's New's "Review new settings".
 *
 * `MainAppContent` collects these and navigates exactly as its own "connect cloud" shortcut does -
 * a `SettingsPageRoute` on a phone with native navigation, the in-screen page on a tablet or
 * desktop. A request, not a callback: the asker is an overlay drawn by `AppGate`, several upstream
 * composables away from the navigation controller.
 */
object ZSettingsNavigation {
    private val requestChannel = Channel<String>(Channel.CONFLATED)

    internal val requests: Flow<String> = requestChannel.receiveAsFlow()

    /** [page] by constant name - the same name `SettingsPageRoute` and saved state use. */
    internal fun open(page: SettingsPage) {
        requestChannel.trySend(page.name)
    }
}
