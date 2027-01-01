package com.nuvio.app.features.settings

import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.features.player.DeviceLanguagePreferences
import com.nuvio.app.features.language.LanguagePreferencesRepository
import com.nuvio.app.features.setup.SetupParagraph
import com.nuvio.app.features.setup.SetupSourcesController
import com.nuvio.app.features.setup.SetupSourcesMode
import com.nuvio.app.features.setup.rememberAdvancedSetupLive
import com.nuvio.app.features.setup.rememberSetupPageValues
import com.nuvio.app.features.setup.rememberSetupSourcesActions
import com.nuvio.app.features.setup.setupUploadScope
import com.nuvio.app.features.setup.sourceLanguages
import com.nuvio.app.AppScreenTab
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.debug.SelfSigningSpike

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.LocalNuvioNavBarScrollState
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.features.addons.AddonListRow
import com.nuvio.app.features.addons.rememberAddonListRows
import com.nuvio.app.core.ui.NuvioScreenHeader
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.isLiquidGlassNativeTabBarSupported
import com.nuvio.app.core.ui.nuvioPlatformExtraTopPadding
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.core.ui.PosterCardStyleRepository
import com.nuvio.app.core.ui.PosterCardStyleUiState
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.addons.enabledAddons
import com.nuvio.app.features.addons.firstEnabledManifestError
import com.nuvio.app.features.addons.hasPendingEnabledManifests
import com.nuvio.app.features.addons.isWaitingForFirstEnabledManifest
import com.nuvio.app.features.debrid.DebridSettings
import com.nuvio.app.features.debrid.DebridSettingsRepository
import com.nuvio.app.features.home.HomeCatalogSettingsItem
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.home.buildAddonCatalogRefreshSignature
import com.nuvio.app.features.mdblist.MdbListSettings
import com.nuvio.app.features.mdblist.MdbListSettingsRepository
import com.nuvio.app.features.mdblist.MdbListTracker
import com.nuvio.app.features.notifications.EpisodeReleaseNotificationsRepository
import com.nuvio.app.features.notifications.EpisodeReleaseNotificationsUiState
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.simkl.SimklAuthRepository
import com.nuvio.app.features.simkl.SimklAuthUiState
import com.nuvio.app.features.trakt.TraktAuthUiState
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.trakt.TraktCommentsSettings
import com.nuvio.app.features.tracking.TrackingSettingsRepository
import com.nuvio.app.features.tracking.TrackingSettingsUiState
import com.nuvio.app.features.tmdb.TmdbSettings
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesUiState
import com.nuvio.app.navigation.LocalNativeNavigationBarHidden
import com.nuvio.app.features.party.PartyRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private val SettingsSearchRevealThreshold = 28.dp
private const val SettingsSearchRevealAnimationMillis = 240L
private const val SettingsSearchRevealHapticDelayMillis = 90L

@Composable
private fun watchPartyRow(onClick: () -> Unit): (() -> Unit)? {
    if (!com.nuvio.app.core.build.UPSTREAM_PARTY_UI_ENABLED) return null
    val available by PartyRepository.available.collectAsStateWithLifecycle()
    return onClick.takeIf { available }
}

private fun SettingsPage.isEnabledByPolicy(): Boolean =
    when (this) {
        SettingsPage.Notifications -> AppFeaturePolicy.notificationsEnabled
        SettingsPage.Downloads -> AppFeaturePolicy.downloadsEnabled
        SettingsPage.Plugins -> AppFeaturePolicy.pluginsEnabled
        SettingsPage.SupportersContributors -> AppFeaturePolicy.supportersContributorsPageEnabled
        SettingsPage.KeepNuvioWorking -> SelfSigningSpike.platform != null
        else -> true
    }

/** Settings search shows advanced rows on the page it lands on, and on an iPhone that page is a screen of its own. */
private var revealAdvancedOnNextPage = false

/** Above the names of the menu and the page beside it, so that both start level. */
@Composable
private fun zWideTopPadding(topChromePadding: Dp?): Dp =
    (topChromePadding ?: (WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + nuvioPlatformExtraTopPadding)) +
        if (RemoteInput.isTelevision) 24.dp else 12.dp

private fun settingsPageNamed(name: String): SettingsPage =
    SettingsPage.entries.firstOrNull { it.name == name } ?: SettingsPage.ContentDiscovery

@Composable
private fun settingsPageTitles(): Map<SettingsPage, String> {
    val titles = mutableMapOf<SettingsPage, String>()
    for (page in SettingsPage.entries) titles[page] = zPageTitle(page)
    return titles
}

/**
 * [onNavigatePage] opens a page as a route of its own instead of in place, and [onExternalBack] leaves such a
 * route. An iPhone needs both: its bar, with the title and Back, belongs to the route. A merge dropped them once,
 * and every settings page there was left without a title or a way out (2026-12-26).
 */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    topChromePadding: Dp? = null,
    rootActionRequests: Flow<Unit> = emptyFlow(),
    initialPageName: String = SettingsPage.Root.name,
    requestedPageName: String? = null,
    onRequestedPageConsumed: () -> Unit = {},
    rootActionsEnabled: Boolean = true,
    onNavigatePage: ((pageName: String, title: String) -> Unit)? = null,
    onExternalBack: (() -> Unit)? = null,
    onSwitchProfile: (() -> Unit)? = null,
    onHomescreenClick: () -> Unit = {},
    onMetaScreenClick: () -> Unit = {},
    onContinueWatchingClick: () -> Unit = {},
    onAddonsClick: () -> Unit = {},
    onPluginsClick: () -> Unit = {},
    onDownloadsClick: () -> Unit = {},
    onAccountClick: () -> Unit = {},
    onSupportersContributorsClick: () -> Unit = {},
    onLicensesAttributionsClick: () -> Unit = {},
    onCheckForUpdatesClick: (() -> Unit)? = null,
    onWhatsNewClick: (() -> Unit)? = null,
    onRunSetupAgainClick: (() -> Unit)? = null,
    onTestUpdateBannerClick: (() -> Unit)? = null,
    onCollectionsClick: () -> Unit = {},
    onWatchPartyClick: () -> Unit = {},
) {
    val playerSettingsUiState by remember {
        PlayerSettingsRepository.ensureLoaded()
        PlayerSettingsRepository.uiState
    }.collectAsStateWithLifecycle()

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val liquidGlassNativeTabBarSupported = remember { isLiquidGlassNativeTabBarSupported() }
        val tmdbSettings by remember {
            TmdbSettingsRepository.ensureLoaded()
            TmdbSettingsRepository.uiState
        }.collectAsStateWithLifecycle()
        val mdbListSettings by remember {
            MdbListSettingsRepository.ensureLoaded()
            MdbListSettingsRepository.uiState
        }.collectAsStateWithLifecycle()
        val debridSettings by remember {
            DebridSettingsRepository.ensureLoaded()
            DebridSettingsRepository.uiState
        }.collectAsStateWithLifecycle()
        val traktAuthUiState by remember {
            TraktAuthRepository.ensureLoaded()
            TraktAuthRepository.uiState
        }.collectAsStateWithLifecycle()
        val simklAuthUiState by remember {
            SimklAuthRepository.ensureLoaded()
            SimklAuthRepository.uiState
        }.collectAsStateWithLifecycle()
        val traktCommentsEnabled by remember {
            TraktCommentsSettings.ensureLoaded()
            TraktCommentsSettings.enabled
        }.collectAsStateWithLifecycle()
        val mdbListConnected by remember {
            MdbListTracker.ensureLoaded()
            MdbListTracker.isAuthenticated
        }.collectAsStateWithLifecycle()
        val trackingSettingsUiState by remember {
            TrackingSettingsRepository.ensureLoaded()
            TrackingSettingsRepository.uiState
        }.collectAsStateWithLifecycle()
        val addonsUiState by remember {
            AddonRepository.initialize()
            AddonRepository.uiState
        }.collectAsStateWithLifecycle()
        val homescreenCatalogRefreshKey = remember(addonsUiState.addons) {
            buildAddonCatalogRefreshSignature(addonsUiState.addons)
        }
        val addonManifestsLoading = addonsUiState.addons.hasPendingEnabledManifests()
        val addonManifestErrorMessage = addonsUiState.addons.firstEnabledManifestError()
        val homescreenSettingsUiState by remember {
            HomeCatalogSettingsRepository.snapshot()
            HomeCatalogSettingsRepository.uiState
        }.collectAsStateWithLifecycle()
        val collections by CollectionRepository.collections.collectAsStateWithLifecycle()
        val addonListRows = rememberAddonListRows()
        val metaScreenSettingsUiState by remember {
            MetaScreenSettingsRepository.ensureLoaded()
            MetaScreenSettingsRepository.uiState
        }.collectAsStateWithLifecycle()
        val continueWatchingPreferencesUiState by remember {
            ContinueWatchingPreferencesRepository.ensureLoaded()
            ContinueWatchingPreferencesRepository.uiState
        }.collectAsStateWithLifecycle()
        val posterCardStyleUiState by remember {
            PosterCardStyleRepository.ensureLoaded()
            PosterCardStyleRepository.uiState
        }.collectAsStateWithLifecycle()
        val episodeReleaseNotificationsUiState by remember {
            EpisodeReleaseNotificationsRepository.ensureLoaded()
            EpisodeReleaseNotificationsRepository.uiState
        }.collectAsStateWithLifecycle()

        LaunchedEffect(homescreenCatalogRefreshKey) {
            val enabledAddons = addonsUiState.addons.enabledAddons()
            if (!enabledAddons.isWaitingForFirstEnabledManifest()) {
                HomeCatalogSettingsRepository.syncCatalogs(enabledAddons)
            }
        }

        LaunchedEffect(Unit) {
            CollectionRepository.initialize()
        }

        LaunchedEffect(collections) {
            HomeCatalogSettingsRepository.syncCollections(collections)
        }

        var currentPage by rememberSaveable(initialPageName) { mutableStateOf(initialPageName) }
        // Settings search still finds advanced rows while they are hidden, and reveals them
        // on the page it lands on. Hiding a setting the user just searched for by name would
        // be worse than showing it. Ordinary navigation clears the reveal again.
        var revealAdvancedForSearch by rememberSaveable {
            mutableStateOf(onExternalBack != null && revealAdvancedOnNextPage.also { revealAdvancedOnNextPage = false })
        }
        val scrollToTopRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
        val page = remember(currentPage) {
            runCatching { SettingsPage.valueOf(currentPage) }
                .getOrDefault(SettingsPage.Root)
                .takeIf { it.isEnabledByPolicy() }
                ?: SettingsPage.Root
        }
        val previousPage = page.previousPage()
        val wide = maxWidth >= 960.dp || RemoteInput.isTelevision
        // The menu beside the page. A page that is a screen of its own, as on an iPad, has the system's bar instead.
        val besideMenu = wide && onExternalBack == null
        val pane = rememberZPaneState()
        // Which entry of the menu is shown. Its page is not "opened": Back from it would only lead to the menu beside it.
        var menuEntry by rememberSaveable { mutableStateOf(SettingsPage.ContentDiscovery.name) }
        val shown = if (besideMenu && page == SettingsPage.Root) {
            SettingsPage.entries.firstOrNull { it.name == menuEntry } ?: SettingsPage.Root
        } else {
            page
        }
        val pageTitles = settingsPageTitles()

        // Pages opened in place, oldest first: a page with two ways in goes back to the one that was used.
        var trail by rememberSaveable { mutableStateOf("") }
        val cameFrom = trail.substringAfterLast(',').takeIf(String::isNotEmpty)?.let(::settingsPageNamed)
        val backPage = if (onNavigatePage == null) cameFrom ?: previousPage else previousPage

        fun openPage(target: SettingsPage) {
            if (target != page) revealAdvancedForSearch = false
            if (besideMenu) {
                target.zMenuPage()?.let { menuEntry = it.name }
                if (target.zMenuPage() == target) {
                    trail = ""
                    currentPage = SettingsPage.Root.name
                    return
                }
            }
            when {
                onNavigatePage == null -> {
                    trail = when {
                        target == SettingsPage.Root -> ""
                        target == cameFrom -> trail.substringBeforeLast(',', "")
                        target == page -> trail
                        else -> "$trail,${page.name}"
                    }
                    currentPage = target.name
                }
                // The page before this one, not always the root: a page can be opened from outside Settings.
                onExternalBack != null && target == previousPage -> onExternalBack()
                target == SettingsPage.Root -> currentPage = target.name
                target.isEnabledByPolicy() -> onNavigatePage(target.name, pageTitles.getValue(target))
            }
        }

        // ⚠ `remember`, never `rememberSaveable`: this holds a TorBox key while it is being typed.
        val sourcesController = remember { SetupSourcesController() }
        val sources by sourcesController.state.collectAsStateWithLifecycle()
        LaunchedEffect(shown) {
            val languages = sourceLanguages(LanguagePreferencesRepository.uiState.value, DeviceLanguagePreferences.preferredLanguageCodes())
            when (shown) {
                SettingsPage.ContentDiscovery -> sourcesController.setLanguages(languages)
                SettingsPage.Language -> sourcesController.leavePage()
                else -> {
                    sourcesController.leavePage()
                    // A source made during this visit follows the languages picked after it.
                    setupUploadScope.launch { sourcesController.applyLanguages(languages) }
                }
            }
        }
        // Sources is several short pages, and Back from any of them is the first of its own.
        val insideSources = shown == SettingsPage.ContentDiscovery && sources.mode != SetupSourcesMode.Choice

        fun goBack() {
            if (insideSources) sourcesController.backToChoice() else backPage?.let(::openPage)
        }

        /** Opens [target] because something on the page was pressed. */
        fun openFromPage(target: SettingsPage) {
            val back = target == backPage
            openPage(target)
            if (besideMenu && !back) pane.enter()
        }

        fun revealAdvanced() {
            if (onNavigatePage == null) revealAdvancedForSearch = true else revealAdvancedOnNextPage = true
        }

        val values = rememberSetupPageValues(sources = sources)
        val live = rememberAdvancedSetupLive()
        val pages = ZPageScope(
            values = values,
            sourcesActions = rememberSetupSourcesActions(sourcesController),
            live = live,
            open = ::openFromPage,
            expanded = revealAdvancedForSearch,
            onCollections = onCollectionsClick,
            onSwitchProfile = onSwitchProfile,
        )
        var pickingIcon by rememberSaveable { mutableStateOf(false) }
        val menu = if (besideMenu || page == SettingsPage.Root) {
            zSettingsMenu(
                values,
                live,
                ZRootActions(
                    onAppIcon = {
                        if (AppIconRepository.state.value.pending == null) {
                            AppIconRepository.clearFailure()
                            pickingIcon = true
                        }
                    },
                    onWhatsNew = onWhatsNewClick,
                    onRunSetupAgain = onRunSetupAgainClick,
                ),
            )
        } else {
            emptyList()
        }
        if (pickingIcon) ZAppIconDialog { pickingIcon = false }

        LaunchedEffect(page, currentPage) {
            if (page.name != currentPage) {
                currentPage = page.name
            }
        }

        LaunchedEffect(rootActionRequests, rootActionsEnabled, page, trail, insideSources) {
            rootActionRequests.collect {
                if (!rootActionsEnabled) return@collect
                if (backPage != null || insideSources) {
                    goBack()
                } else {
                    scrollToTopRequests.tryEmit(Unit)
                }
            }
        }

        LaunchedEffect(requestedPageName, rootActionsEnabled) {
            val requestedPage = requestedPageName ?: return@LaunchedEffect
            val targetPage = runCatching { SettingsPage.valueOf(requestedPage) }.getOrNull()
            if (targetPage == null || !targetPage.isEnabledByPolicy()) {
                onRequestedPageConsumed()
                return@LaunchedEffect
            }
            if (!rootActionsEnabled) return@LaunchedEffect
            // Asked for from elsewhere in the app: Back leads up from it, not to where Settings was left.
            if (besideMenu) {
                trail = ""
                openPage(targetPage)
                pane.enter()
            } else if (onNavigatePage == null) {
                trail = ""
                currentPage = targetPage.name
            } else {
                openPage(targetPage)
            }
            onRequestedPageConsumed()
        }

        PlatformBackHandler(
            enabled = rootActionsEnabled && (backPage != null || insideSources || pane.inPage),
            onBack = { if (backPage != null || insideSources) goBack() else pane.leave() },
        )

        CompositionLocalProvider(
            // Nothing is hidden behind a switch any more: what is technical has pages of its own.
            LocalShowAdvancedSettings provides true,
        ) {
        val list: @Composable () -> Unit = {
            MobileSettingsScreen(
                page = shown,
                menu = menu,
                entry = if (besideMenu && shown == SettingsPage.Root) menu.flatMap { it.entries }.firstOrNull { it.key == menuEntry } else null,
                isTabletLayout = maxWidth >= 768.dp,
                wide = wide,
                windowHeight = maxHeight,
                backPage = backPage,
                onBack = ::goBack,
                pages = pages,
                topChromePadding = topChromePadding,
                scrollToTopRequests = scrollToTopRequests,
                opensInPlace = onExternalBack == null,
                onPageChange = ::openFromPage,
                onSearchNavigation = ::revealAdvanced,
                liquidGlassNativeTabBarSupported = liquidGlassNativeTabBarSupported,
                episodeReleaseNotificationsUiState = episodeReleaseNotificationsUiState,
                tmdbSettings = tmdbSettings,
                mdbListSettings = mdbListSettings,
                debridSettings = debridSettings,
                traktAuthUiState = traktAuthUiState,
                simklAuthUiState = simklAuthUiState,
                traktCommentsEnabled = traktCommentsEnabled,
                mdbListConnected = mdbListConnected,
                trackingSettingsUiState = trackingSettingsUiState,
                homescreenHeroEnabled = homescreenSettingsUiState.heroEnabled,
                homescreenShowCatalogType = homescreenSettingsUiState.showCatalogType,
                homescreenHideUnreleasedContent = homescreenSettingsUiState.hideUnreleasedContent,
                homescreenFollowAddonsOrder = homescreenSettingsUiState.followAddonsOrder,
                addonListRows = addonListRows,
                homescreenItems = homescreenSettingsUiState.items,
                homescreenCatalogLoading = addonManifestsLoading,
                homescreenCatalogErrorMessage = addonManifestErrorMessage,
                metaScreenSettingsUiState = metaScreenSettingsUiState,
                continueWatchingPreferencesUiState = continueWatchingPreferencesUiState,
                posterCardStyleUiState = posterCardStyleUiState,
                onSwitchProfile = onSwitchProfile,
                onCheckForUpdatesClick = onCheckForUpdatesClick,
                onWhatsNewClick = onWhatsNewClick,
                onRunSetupAgainClick = onRunSetupAgainClick,
                onTestUpdateBannerClick = onTestUpdateBannerClick,
                onCollectionsClick = onCollectionsClick,
            )
        }
        if (besideMenu) {
            ZSettingsWide(
                state = pane,
                menu = menu,
                selected = menuEntry,
                windowWidth = maxWidth,
                topPadding = zWideTopPadding(topChromePadding),
                onShow = { entry ->
                    if (entry.key != menuEntry || page != SettingsPage.Root) {
                        revealAdvancedForSearch = false
                        trail = ""
                        currentPage = SettingsPage.Root.name
                        menuEntry = entry.key
                    }
                },
                page = list,
            )
        } else {
            list()
        }
        }
    }
}

@Composable
private fun MobileSettingsScreen(
    page: SettingsPage,
    menu: List<ZMenuGroup>,
    /** The menu's entry that is shown when it leads to no page. */
    entry: ZMenuEntry?,
    isTabletLayout: Boolean = false,
    /** Beside the menu (`ZSettingsWide.kt`), so the first page is not one. */
    wide: Boolean = false,
    windowHeight: Dp,
    /** Where Back leads; null on the first page. */
    backPage: SettingsPage?,
    onBack: () -> Unit,
    pages: ZPageScope,
    topChromePadding: Dp? = null,
    scrollToTopRequests: Flow<Unit>,
    /** The page is drawn over the tab, so no system bar carries its title and Back. */
    opensInPlace: Boolean = true,
    onPageChange: (SettingsPage) -> Unit,
    onSearchNavigation: () -> Unit,
    liquidGlassNativeTabBarSupported: Boolean,
    episodeReleaseNotificationsUiState: EpisodeReleaseNotificationsUiState,
    tmdbSettings: TmdbSettings,
    mdbListSettings: MdbListSettings,
    debridSettings: DebridSettings,
    traktAuthUiState: TraktAuthUiState,
    simklAuthUiState: SimklAuthUiState,
    traktCommentsEnabled: Boolean,
    mdbListConnected: Boolean,
    trackingSettingsUiState: TrackingSettingsUiState,
    homescreenHeroEnabled: Boolean,
    homescreenShowCatalogType: Boolean,
    homescreenHideUnreleasedContent: Boolean,
    homescreenFollowAddonsOrder: Boolean,
    addonListRows: List<AddonListRow>,
    homescreenItems: List<HomeCatalogSettingsItem>,
    homescreenCatalogLoading: Boolean,
    homescreenCatalogErrorMessage: String?,
    metaScreenSettingsUiState: MetaScreenSettingsUiState,
    continueWatchingPreferencesUiState: ContinueWatchingPreferencesUiState,
    posterCardStyleUiState: PosterCardStyleUiState,
    onSwitchProfile: (() -> Unit)? = null,
    onCheckForUpdatesClick: (() -> Unit)? = null,
    onWhatsNewClick: (() -> Unit)? = null,
    onRunSetupAgainClick: (() -> Unit)? = null,
    onTestUpdateBannerClick: (() -> Unit)? = null,
    onCollectionsClick: () -> Unit = {},
    onWatchPartyClick: () -> Unit = {},
) {
    val saveableStateHolder = rememberSaveableStateHolder()
    saveableStateHolder.SaveableStateProvider(if (wide && page == SettingsPage.Root) entry?.key ?: ZSearchEntryKey else page.name) {
        var settingsSearchQuery by rememberSaveable { mutableStateOf("") }
        var rootSearchVisible by rememberSaveable { mutableStateOf(false) }
        var rootSearchRevealAnimating by rememberSaveable { mutableStateOf(false) }
        val listState = rememberLazyListState()
        val hapticFeedback = LocalHapticFeedback.current
        val hapticScope = rememberCoroutineScope()
        val rootSearchRevealConnection = rememberSettingsRootSearchRevealConnection(
            page = page,
            listState = listState,
            query = settingsSearchQuery,
            searchVisible = rootSearchVisible,
        ) {
            rootSearchVisible = true
            rootSearchRevealAnimating = true
            hapticScope.launch {
                delay(SettingsSearchRevealHapticDelayMillis)
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
        // Built only when a search query is typed: `settingsSearchRootContent` calls this lambda
        // inside the results item. Building it here eagerly read a few hundred string resources on
        // the UI thread every time Settings composed (990 ms on the first open, measured 2026-10-06).
        val searchEntries: @Composable () -> List<SettingsSearchEntry> = {
            settingsSearchEntries(
                isTablet = false,
                pluginsEnabled = AppFeaturePolicy.pluginsEnabled,
                downloadsEnabled = AppFeaturePolicy.downloadsEnabled,
                notificationsEnabled = AppFeaturePolicy.notificationsEnabled,
                externalPlayerSupported = AppFeaturePolicy.externalPlayerSupported,
                supportersContributorsPageEnabled = AppFeaturePolicy.supportersContributorsPageEnabled,
                accountDeletionEnabled = AppFeaturePolicy.accountDeletionEnabled,
                personalMediaAddonCopyEnabled = AppFeaturePolicy.personalMediaAddonCopyEnabled,
                liquidGlassNativeTabBarSupported = liquidGlassNativeTabBarSupported,
                switchProfileAvailable = onSwitchProfile != null,
                checkForUpdatesAvailable = onCheckForUpdatesClick != null,
                runSetupAgainAvailable = onRunSetupAgainClick != null,
            )
        }

        fun openSearchTarget(target: SettingsSearchTarget) {
            when (target) {
                is SettingsSearchTarget.Page -> onPageChange(target.page)
                SettingsSearchTarget.Downloads -> {
                    if (AppFeaturePolicy.downloadsEnabled) {
                        onPageChange(SettingsPage.Downloads)
                    }
                }
                SettingsSearchTarget.Collections -> onCollectionsClick()
                SettingsSearchTarget.SwitchProfile -> onSwitchProfile?.invoke()
                SettingsSearchTarget.CheckForUpdates -> onCheckForUpdatesClick?.invoke()
                SettingsSearchTarget.RunSetupAgain -> onRunSetupAgainClick?.invoke()
                SettingsSearchTarget.ReportProblem -> com.nuvio.app.features.report.ProblemReports.open(com.nuvio.app.features.report.ReportOrigin.Settings)
            }
            // After the page has changed, which hides them again.
            if (target is SettingsSearchTarget.Page || target == SettingsSearchTarget.Downloads) onSearchNavigation()
        }

        LaunchedEffect(rootSearchRevealAnimating) {
            if (rootSearchRevealAnimating) {
                delay(SettingsSearchRevealAnimationMillis)
                rootSearchRevealAnimating = false
            }
        }

        val navBarScrollState = LocalNuvioNavBarScrollState.current
        LaunchedEffect(Unit) {
            navBarScrollState?.updateScrollOffset(AppScreenTab.Settings, 0f)
        }

        LaunchedEffect(scrollToTopRequests) {
            scrollToTopRequests.collect {
                listState.animateScrollToItem(0)
                navBarScrollState?.expand()
            }
        }

        val watchPartyRowClick = watchPartyRow(onWatchPartyClick)
        NuvioScreen(
            modifier = Modifier.nestedScroll(rootSearchRevealConnection),
            topPadding = if (topChromePadding != null || wide) 0.dp else null,
            listState = listState,
            onReorder = ::moveSettingsListRow,
        ) {
            stickyHeader {
                CompositionLocalProvider(
                    LocalNativeNavigationBarHidden provides (opensInPlace || LocalNativeNavigationBarHidden.current),
                ) {
                    NuvioScreenHeader(
                        title = when {
                            !wide || page != SettingsPage.Root -> zPageTitle(page)
                            else -> entry?.title ?: stringResource(Res.string.compose_nav_search)
                        },
                        topPadding = if (wide) zWideTopPadding(topChromePadding) else topChromePadding,
                        // A remote has the button itself.
                        onBack = onBack.takeIf { backPage != null && !RemoteInput.isTelevision },
                    )
                }
                ZPagePicture(page, pages.live, windowHeight, wide)
            }
            if (wide) {
                val line = zPageLine(page)
                if (entry?.line != null || line != null) {
                    item(key = "z-line") { SetupParagraph(entry?.line ?: line?.let { stringResource(it) }.orEmpty()) }
                }
                if (entry != null) return@NuvioScreen
            }

            // Nuvio Z's own pages (`ZSettingsPages.kt`, `ZSettingsAdvanced.kt`), then the ones that are upstream's.
            if (page == SettingsPage.Downloads && !AppFeaturePolicy.downloadsEnabled) return@NuvioScreen
            if (zEverydayPageContent(page, pages)) return@NuvioScreen
            if (zAdvancedPageContent(page, pages.player, posterCardStyleUiState, pages.isTelevision, onPageChange)) return@NuvioScreen
            when (page) {
                SettingsPage.Root -> {
                    settingsSearchRootContent(
                        query = settingsSearchQuery,
                        entries = searchEntries,
                        isTablet = false,
                        showSearchField = true,
                        animateSearchField = false,
                        onQueryChange = { settingsSearchQuery = it },
                        onTargetClick = { openSearchTarget(it) },
                    )
                    if (settingsSearchQuery.isBlank() && !wide) {
                        zSettingsRootContent(menu, onPageChange)
                    }
                }
                SettingsPage.Social -> socialSettingsContent(isTablet = false)
                SettingsPage.SupportersContributors -> {
                    if (AppFeaturePolicy.supportersContributorsPageEnabled) {
                        supportersContributorsContent(isTablet = false)
                    }
                }
                SettingsPage.LicensesAttributions -> licensesAttributionsContent(
                    isTablet = false,
                )
                SettingsPage.HoverPreview -> hoverPreviewSettingsContent(
                    isTablet = false,
                    uiState = posterCardStyleUiState,
                )
                SettingsPage.KeepNuvioWorking -> SelfSigningSpike.platform?.let { keepNuvioWorkingSettingsContent(isTablet = false, platform = it) }
                SettingsPage.Notifications -> if (AppFeaturePolicy.notificationsEnabled) {
                    notificationsSettingsContent(
                        isTablet = false,
                        uiState = episodeReleaseNotificationsUiState,
                    )
                }
                SettingsPage.ContinueWatching -> continueWatchingSettingsContent(
                    isTablet = false,
                    isVisible = continueWatchingPreferencesUiState.isVisible,
                    style = continueWatchingPreferencesUiState.style,
                    upNextFromFurthestEpisode = continueWatchingPreferencesUiState.upNextFromFurthestEpisode,
                    useEpisodeThumbnails = continueWatchingPreferencesUiState.useEpisodeThumbnails,
                    showUnairedNextUp = continueWatchingPreferencesUiState.showUnairedNextUp,
                            showPremieresInCw = continueWatchingPreferencesUiState.showPremieresInCw,
                    blurNextUp = continueWatchingPreferencesUiState.blurNextUp,
                    showResumePromptOnLaunch = continueWatchingPreferencesUiState.showResumePromptOnLaunch,
                    sortMode = continueWatchingPreferencesUiState.sortMode,
                    clickAction = continueWatchingPreferencesUiState.clickAction,
                    rulesOnly = true,
                )
                SettingsPage.Addons -> addonsSettingsContent(addonListRows)
                SettingsPage.MediaServers -> mediaServersSettingsContent(
                    isTablet = false,
                    onServerClick = { onPageChange(SettingsPage.MediaServer) },
                )
                SettingsPage.MediaServer -> mediaServerSettingsContent(
                    isTablet = false,
                    onBack = { onPageChange(SettingsPage.MediaServers) },
                )
                SettingsPage.Plugins -> if (AppFeaturePolicy.pluginsEnabled) pluginsSettingsContent() else addonsSettingsContent(addonListRows)
                SettingsPage.HomeRows -> {
                    if (pages.isTelevision) item(key = "z-remote-order") { SetupParagraph(stringResource(Res.string.zset_remote_order)) }
                    // A TV has no banner to pick rows for.
                    if (!pages.isTelevision) {
                        homescreenSettingsContent(
                            isTablet = false,
                            heroEnabled = homescreenHeroEnabled,
                            showCatalogType = homescreenShowCatalogType,
                            hideUnreleasedContent = homescreenHideUnreleasedContent,
                            items = homescreenItems,
                            sourcesOnly = true,
                        )
                    }
                    // Upstream gave catalogs a page of their own; Nuvio Z keeps them with the rest of Home.
                    catalogsSettingsContent(
                        isTablet = false,
                        followAddonsOrder = homescreenFollowAddonsOrder,
                        items = homescreenItems,
                        isCatalogLoading = homescreenCatalogLoading,
                        catalogErrorMessage = homescreenCatalogErrorMessage,
                    )
                }
                SettingsPage.PageParts -> {
                    if (pages.isTelevision) item(key = "z-remote-order") { SetupParagraph(stringResource(Res.string.zset_remote_order)) }
                    metaScreenSettingsContent(
                    isTablet = false,
                    uiState = metaScreenSettingsUiState,
                    partsOnly = true,
                    )
                }
                SettingsPage.Navigation -> zNavigationSettingsContent(isTablet = isTabletLayout)
                SettingsPage.About -> zAboutSettingsContent(
                    isTablet = false,
                    onSupportersContributorsClick = { onPageChange(SettingsPage.SupportersContributors) },
                    onLicensesAttributionsClick = { onPageChange(SettingsPage.LicensesAttributions) },
                    onCheckForUpdatesClick = onCheckForUpdatesClick,
                    onTestUpdateBannerClick = onTestUpdateBannerClick,
                    showSupportersContributorsPage = AppFeaturePolicy.supportersContributorsPageEnabled,
                )
                SettingsPage.TmdbEnrichment -> tmdbSettingsContent(
                    isTablet = false,
                    settings = tmdbSettings,
                )
                SettingsPage.MdbListRatings -> mdbListSettingsContent(
                    isTablet = false,
                    settings = mdbListSettings,
                )
                SettingsPage.Debrid -> debridSettingsContent(
                    isTablet = false,
                    settings = debridSettings,
                )
                SettingsPage.TraktAuthentication -> trackingSettingsContent(
                    isTablet = false,
                    traktUiState = traktAuthUiState,
                    simklUiState = simklAuthUiState,
                    settingsUiState = trackingSettingsUiState,
                    commentsEnabled = traktCommentsEnabled,
                    mdbListConnected = mdbListConnected,
                    onCommentsEnabledChange = TraktCommentsSettings::setEnabled,
                )
                else -> Unit
            }
        }
    }
}

@Composable
private fun rememberSettingsRootSearchRevealConnection(
    page: SettingsPage,
    listState: LazyListState,
    query: String,
    searchVisible: Boolean,
    onReveal: () -> Unit,
): NestedScrollConnection {
    val revealThresholdPx = with(LocalDensity.current) { SettingsSearchRevealThreshold.toPx() }
    val currentOnReveal by rememberUpdatedState(onReveal)
    var pullDistancePx by remember(page) { mutableStateOf(0f) }
    var revealTriggered by remember(page) { mutableStateOf(false) }

    return remember(page, listState, query, searchVisible, revealThresholdPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val isRootAtTop = page == SettingsPage.Root &&
                    listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                val canRevealSearch = isRootAtTop && !searchVisible && !revealTriggered && query.isBlank()

                if (canRevealSearch && available.y > 0f) {
                    pullDistancePx += available.y
                    if (pullDistancePx >= revealThresholdPx) {
                        pullDistancePx = 0f
                        revealTriggered = true
                        currentOnReveal()
                    }
                } else if (!isRootAtTop || available.y < 0f) {
                    pullDistancePx = 0f
                }

                return Offset.Zero
            }
        }
    }
}
