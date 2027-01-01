package com.nuvio.app.features.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.downloads.DownloadPolicyRepository
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.downloads.forDownloads
import com.nuvio.app.features.language.LanguagePreferencesRepository
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.features.social.SocialFeaturePreferencesRepository
import com.nuvio.app.features.social.SocialRepository
import com.nuvio.app.isDesktop
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.addons_error_enter_url
import nuvio.composeapp.generated.resources.zsetup_sources_no_streams
import org.jetbrains.compose.resources.stringResource

/**
 * What the setup pages show, read from the app. First setup and Settings draw the same pages, so they
 * read the same values from here. The Social page's answer is the caller's: it has a draft.
 */
@Composable
internal fun rememberSetupPageValues(
    sources: SetupSourcesState = SetupSourcesState(),
    social: SetupSocialValues? = null,
): SetupPageValues {
    val player by remember {
        PlayerSettingsRepository.ensureLoaded()
        PlayerSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val languages by remember {
        LanguagePreferencesRepository.ensureLoaded()
        LanguagePreferencesRepository.uiState
    }.collectAsStateWithLifecycle()
    val downloadPolicy by remember {
        DownloadPolicyRepository.ensureLoaded()
        DownloadPolicyRepository.policy
    }.collectAsStateWithLifecycle()
    // Read, not loaded: loading the download store starts the engine, so that waits for a page that
    // asks the device question.
    val deviceDownloads by remember { DownloadsRepository.deviceSettings }.collectAsStateWithLifecycle()
    val addons by remember { AddonRepository.uiState }.collectAsStateWithLifecycle()
    val socialPreferences by remember {
        SocialFeaturePreferencesRepository.ensureLoaded()
        SocialFeaturePreferencesRepository.uiState
    }.collectAsStateWithLifecycle()
    val socialState by remember { SocialRepository.uiState }.collectAsStateWithLifecycle()
    val selectedTheme by remember { ThemeSettingsRepository.selectedTheme }.collectAsStateWithLifecycle()
    val amoledEnabled by remember { ThemeSettingsRepository.amoledEnabled }.collectAsStateWithLifecycle()

    val sourcesStatus = addons.addons.setupSourcesStatus()
    val recommended = if (sourcesStatus == SetupSourcesStatus.Recommended) addons.addons.recommendedSourceName() else null
    return SetupPageValues(
        playbackMode = player.playbackMode,
        qualityCeilingMbps = player.playbackQualityCeilingMbps,
        dynamicRangePolicy = player.playbackDynamicRangePolicy,
        languageStrictness = player.playbackLanguageStrictness,
        // The stored answer, or the one the playback mode implies while there is none.
        downloadMode = downloadPolicy.effectiveMode(player.playbackMode.forDownloads()),
        downloadPolicy = downloadPolicy,
        mobileDataRule = deviceDownloads.mobileData,
        languages = languages,
        social = social ?: SetupSocialValues(
            answer = socialPreferences.storedPreference ?: true.takeIf { socialPreferences.enabled },
            handle = socialState.me?.handle,
        ),
        sources = sources,
        sourcesStatus = sourcesStatus,
        existingSourceName = recommended ?: addons.addons.firstEnabledStreamAddonName(),
        selectedTheme = selectedTheme,
        amoledEnabled = amoledEnabled,
        isPhone = !isDesktop && !RemoteInput.isTelevision,
        isTelevision = RemoteInput.isTelevision,
    )
}

/** What the Sources page's rows do. */
@Composable
internal fun rememberSetupSourcesActions(
    controller: SetupSourcesController,
    onImportRetry: (suspend () -> Unit)? = null,
): SetupSourcesActions {
    val scope = rememberCoroutineScope()
    val emptyUrlMessage = stringResource(Res.string.addons_error_enter_url)
    val noStreamsMessage = stringResource(Res.string.zsetup_sources_no_streams)
    return remember(controller, onImportRetry, emptyUrlMessage, noStreamsMessage) {
        SetupSourcesActions(
            onChoose = controller::choose,
            onTorBoxApiKeyChange = controller::setTorBoxApiKey,
            onSetUpWithKey = { scope.launch { controller.setUpRecommended() } },
            onLinkTorBox = controller::linkTorBoxAndSetUp,
            onManualUrlChange = controller::setManualUrl,
            onInstallManual = { scope.launch { controller.installManual(emptyUrlMessage, noStreamsMessage) } },
            onImportRetry = onImportRetry,
        )
    }
}
