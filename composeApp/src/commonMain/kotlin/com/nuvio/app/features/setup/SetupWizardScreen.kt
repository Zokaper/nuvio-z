package com.nuvio.app.features.setup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.sync.ProfileSettingsSync
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.nuvioRemoteStart
import com.nuvio.app.isDesktop
import com.nuvio.app.isIos
import com.nuvio.app.core.ui.AppTheme
import com.nuvio.app.core.ui.NuvioSegment
import com.nuvio.app.core.ui.NuvioSegmentedChoice
import com.nuvio.app.core.ui.PosterCardStyleRepository
import com.nuvio.app.core.ui.ThemeColors
import com.nuvio.app.features.membership.MemberAccessRepository
import com.nuvio.app.features.membership.availableAppThemes
import com.nuvio.app.features.settings.CustomThemeEditor
import com.nuvio.app.core.ui.labelRes
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioConsumePointerEvents
import com.nuvio.app.core.ui.nuvioRemoteModal
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.downloads.DownloadMobileDataRule
import com.nuvio.app.features.downloads.DownloadMode
import com.nuvio.app.features.downloads.DownloadPolicy
import com.nuvio.app.features.downloads.DownloadPolicyRepository
import com.nuvio.app.features.downloads.DownloadResolutionFallback
import com.nuvio.app.features.downloads.DownloadResolutionPreference
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.downloads.DynamicRangePolicy
import com.nuvio.app.features.downloads.downloadFallbackLabel
import com.nuvio.app.features.downloads.downloadMobileDataLabel
import com.nuvio.app.features.downloads.downloadModeName
import com.nuvio.app.features.downloads.downloadResolutionLabel
import com.nuvio.app.features.downloads.DownloadSizeLevelList
import com.nuvio.app.features.downloads.forDownloads
import com.nuvio.app.features.playback.LanguageStrictness
import com.nuvio.app.features.playback.PlaybackMode
import com.nuvio.app.features.playback.PlaybackModeCard
import com.nuvio.app.features.playback.playbackModeName
import com.nuvio.app.features.playback.PlaybackHdrEverydayChoices
import com.nuvio.app.features.playback.PlaybackHdrStrictChoices
import com.nuvio.app.features.playback.PlaybackQualityLimitOrder
import com.nuvio.app.features.playback.playbackDynamicRangeDetail
import com.nuvio.app.features.playback.playbackLanguageStrictnessDetail
import com.nuvio.app.features.playback.playbackLanguageStrictnessShort
import com.nuvio.app.features.playback.playbackQualityLimitDetail
import com.nuvio.app.features.playback.playbackQualityLimitShortName
import com.nuvio.app.features.playback.playbackQualityLimitRate
import com.nuvio.app.features.settings.playbackDynamicRangeLabel
import com.nuvio.app.features.social.SocialFeaturePreferencesRepository
import com.nuvio.app.features.social.SocialRepository
import com.nuvio.app.features.social.shutdownSocialLayer
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import androidx.compose.runtime.key
import com.nuvio.app.core.language.OtherLanguageAudio
import com.nuvio.app.features.language.LanguagePreferencesRepository
import com.nuvio.app.features.playback.RecommendedPlaybackMode
import com.nuvio.app.features.player.DeviceLanguagePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import com.nuvio.app.features.settings.PLAYBACK_METERED_CAP_HEIGHTS
import nuvio.composeapp.generated.resources.settings_playback_metered_cap
import nuvio.composeapp.generated.resources.settings_playback_metered_cap_description
import nuvio.composeapp.generated.resources.setup_device_notifications_title
import nuvio.composeapp.generated.resources.advanced_setup_panel_notifications_desktop
import nuvio.composeapp.generated.resources.advanced_setup_panel_notifications_mobile
import nuvio.composeapp.generated.resources.advanced_setup_category_startup
import nuvio.composeapp.generated.resources.advanced_setup_panel_startup_subtitle

// String keys are imported by wildcard, which is the style HomeScreen.kt, MetaDetailsScreen.kt
// and DetailHero.kt already use. Deliberate: this screen reads about sixty keys.
//
// ⚠ That decision covers THIS file only. `SettingsRootPage.kt` imports every key explicitly,
// and adding the "Run setup again" row there without its two imports is what failed the first
// debug-release run of the wizard. Check the host file's style before using a key in it.

/**
 * The first-launch setup wizard.
 *
 * ## Two opaque regions, and the reason it is not one
 *
 * Revision 2 put the controls in a translucent sheet floating over a full-bleed preview of the
 * real home screen. On a device the home screen read straight through the panel - "Continue
 * watching", episode titles and poster art behind the heading - and it was not a matter of
 * tuning the alpha: the gradient made the top of the sheet the most transparent part, which is
 * exactly where the heading sits.
 *
 * So there is no overlap here at all. A [SetupSpecimenBand] on top, an opaque panel below,
 * separated by a hairline. **Nothing is ever drawn behind the text**, which makes readability a
 * property of the layout rather than something to check on each theme.
 *
 * ## The specimen shows what the step changes, and does not move
 *
 * The other half of revision 2's problem was that the preview was a whole fake screen: a step
 * about Continue Watching spent most of its band on a hero banner, and the per-step scroll
 * anchoring that tried to fix that left rows half-clipped. Each step now draws one thing - see
 * [SetupSpecimen].
 *
 * ⚠ Revision 3 went one step further and moved the band to whichever control the user last
 * touched. That was worse on a device: the object being studied kept getting swapped out. The
 * band is **fixed per step** now, and the merged steps draw everything they cover at once so
 * the controls can change it in place instead.
 *
 * ⚠ **Every choice is written the moment it is tapped**, through the same repository setter the
 * settings page uses. There is no undo, which matches how every settings page in this app
 * already behaves - and why the exit on the first step is "Skip for now" rather than "use
 * defaults": nothing has been written yet, so there is nothing to restore.
 *
 * @param dismissible true when opened from Settings rather than gating the app.
 * @param arrival the profile has just arrived from the other platform family (Device Setup after
 *   the cross-family import): the run greets it with [SetupStep.WelcomeBack].
 * @param onReviewSetup Welcome back's "Review setup": the gate switches to a normal Initial Setup,
 *   whose steps then open on the imported answers because they are the stored values.
 * @param importRetry offered on the first page when the cross-family import could not reach the other
 *   family. A successful retry changes the run the gate owes, which replaces this wizard.
 */
@Composable
fun SetupWizardScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    dismissible: Boolean = false,
    onDismiss: () -> Unit = {},
    run: SetupWizardRun = SetupWizardRun.Full,
    arrival: Boolean = false,
    onReviewSetup: (() -> Unit)? = null,
    importRetry: (suspend () -> Unit)? = null,
    /**
     * Z: an Upgrade run that re-asks the steps added after this revision whatever the profile has
     * finished - What's New's "Review new settings". Null plans from the profile's own revision.
     */
    reviewFromRevision: Int? = null,
) {
    val tokens = MaterialTheme.nuvio
    val scope = rememberCoroutineScope()

    val playerSettings by remember {
        PlayerSettingsRepository.ensureLoaded()
        PlayerSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val posterStyle by remember {
        PosterCardStyleRepository.ensureLoaded()
        PosterCardStyleRepository.uiState
    }.collectAsStateWithLifecycle()
    val homeSettings by remember {
        HomeCatalogSettingsRepository.ensureLoaded()
        HomeCatalogSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val continueWatching by remember {
        ContinueWatchingPreferencesRepository.ensureLoaded()
        ContinueWatchingPreferencesRepository.uiState
    }.collectAsStateWithLifecycle()
    val metaSettings by remember {
        MetaScreenSettingsRepository.ensureLoaded()
        MetaScreenSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val selectedTheme by remember { ThemeSettingsRepository.selectedTheme }.collectAsStateWithLifecycle()
    val amoledEnabled by remember { ThemeSettingsRepository.amoledEnabled }.collectAsStateWithLifecycle()
    val addons by remember { AddonRepository.uiState }.collectAsStateWithLifecycle()
    val socialPreferences by remember {
        SocialFeaturePreferencesRepository.ensureLoaded()
        SocialFeaturePreferencesRepository.uiState
    }.collectAsStateWithLifecycle()
    val socialState by remember { SocialRepository.uiState }.collectAsStateWithLifecycle()
    val languages by remember {
        LanguagePreferencesRepository.ensureLoaded()
        LanguagePreferencesRepository.uiState
    }.collectAsStateWithLifecycle()
    val profileState by remember { ProfileRepository.state }.collectAsStateWithLifecycle()
    val downloadPolicy by remember {
        DownloadPolicyRepository.ensureLoaded()
        DownloadPolicyRepository.policy
    }.collectAsStateWithLifecycle()
    // Read, not loaded: loading the download store starts the engine, so that waits for the step
    // that asks the device question (below).
    val deviceDownloadSettings by remember { DownloadsRepository.deviceSettings }.collectAsStateWithLifecycle()

    // The mode the download steps show: the stored answer, or the one Playback Mode implies while
    // there is none - exactly what downloads would use right now.
    val effectiveDownloadMode = downloadPolicy.effectiveMode(playerSettings.playbackMode.forDownloads())
    val isTelevision = RemoteInput.isTelevision
    val isPhone = !isDesktop && !isTelevision
    // Captured once: finishing writes the new revision, and an upgrade must not re-plan itself
    // from the value it just wrote.
    val fromRevision = remember { reviewFromRevision ?: playerSettings.setupWizardCompletedRevision }
    // Captured once for the same reason: finishing writes the machine's revision.
    val deviceStale = remember { isDeviceSetupStale(DeviceSetupStorage.loadRevision()) }
    // The device steps are Advanced Setup panels, narrowed (`deviceSetupControls`): they read the same
    // live state those do, so the two can never ask differently.
    val deviceLive = rememberAdvancedSetupLive()
    val offerDeviceNavigation = deviceSetupControls(SetupStep.DeviceNavigation, deviceLive.facts).isNotEmpty()
    val offerDevicePlayer = deviceSetupControls(SetupStep.DevicePlayer, deviceLive.facts).isNotEmpty()
    val offerDeviceNotifications = deviceSetupControls(SetupStep.DeviceNotifications, deviceLive.facts, deviceStale).isNotEmpty()
    val offerThisComputer = deviceSetupControls(SetupStep.ThisComputer, deviceLive.facts, deviceStale).isNotEmpty()
    val offerDeviceSubtitles = deviceSetupControls(SetupStep.DeviceSubtitles, deviceLive.facts).isNotEmpty()

    // ⚠ **Kicked off here rather than on the social step, and that head start is the point.** The
    // probe only runs for a profile the local cache cannot answer for - a second install, a
    // cleared data root - and it is a signed-in round trip. Starting it when the wizard opens
    // gives it four screens to land in, so the social switch is already pre-selected correctly by
    // the time anyone reads the question. Starting it on the step itself would show the wrong
    // default first and correct it under the user, which is the one thing that must not happen on
    // a question about their existing account.
    val socialProfileId = profileState.activeProfile?.id?.takeIf(String::isNotBlank)
    LaunchedEffect(socialProfileId) {
        SocialFeaturePreferencesRepository.refreshIdentityProbe(socialProfileId)
    }

    // Every input is live repository state, so the plan is derived rather than stored. That is
    // what keeps the immediate-write model honest: each choice is written through the real setter
    // the moment it is tapped, and the shape of the remaining flow is a pure function of what has
    // been written. A draft would mean the wizard and Settings disagreed about the current value
    // for the length of the flow, which is the drift the shared `PlaybackModeCard` exists to stop.
    val plan = SetupWizardPlan(
        playbackModeName = playerSettings.playbackMode.name,
        downloadModeName = effectiveDownloadMode.name,
        isPhone = isPhone,
        run = run,
        fromRevision = fromRevision,
        arrival = arrival,
        deviceStale = deviceStale,
        offerDeviceNavigation = offerDeviceNavigation,
        offerDevicePlayer = offerDevicePlayer,
        offerDeviceNotifications = offerDeviceNotifications,
        offerThisComputer = offerThisComputer,
        offerDeviceSubtitles = offerDeviceSubtitles,
    )
    // Saved by name, not by ordinal: see `setupStepForSavedName`.
    var stepName by rememberSaveable { mutableStateOf((setupWizardSteps(plan).firstOrNull() ?: SetupStep.Done).name) }
    val step = remember(stepName) { setupStepForSavedName(stepName) }
    val specimen = step.specimen
    // A page opened from the closing checklist goes back to it, both ways, instead of walking on.
    var returnToDone by rememberSaveable { mutableStateOf(false) }

    // A gating upgrade or device run can be put off: its close control is "Not now", and that
    // records the revision like finishing does, so it is not asked again.
    // First setup can be skipped from its first page, and then counts as done the same way.
    val skippable = !dismissible && (run != SetupWizardRun.Full || step == SetupStep.Sources)
    val sourcesStatus = addons.addons.setupSourcesStatus()
    // The name the Sources step shows: the recommended source itself when that is what is active,
    // otherwise the first working stream addon.
    val existingStreamAddonName = if (sourcesStatus == SetupSourcesStatus.Recommended) {
        addons.addons.recommendedSourceName()
    } else {
        null
    } ?: addons.addons.firstEnabledStreamAddonName()

    // A step can leave the plan while the user is standing on it (a device run's facts are live).
    // `nextSetupStep` already answers for a step outside the plan; this acts on that answer.
    LaunchedEffect(plan) {
        if (setupStepPosition(step, plan) == null) {
            stepName = (nextSetupStep(step, plan) ?: SetupStep.Done).name
        }
    }

    // Which way the panel body should slide. Read from the step's position in the plan, so a
    // dropped optional step cannot make Back animate forwards.
    val position = setupStepPosition(step, plan) ?: 1
    var lastPosition by remember { mutableStateOf(position) }
    val goingForward = position >= lastPosition
    LaunchedEffect(position) { lastPosition = position }

    // ⚠ `remember`, never `rememberSaveable`: this state holds the TorBox key while it is being typed,
    // and a saveable would write it into the saved-instance bundle. Only the mode is saved.
    var sourcesModeName by rememberSaveable { mutableStateOf(SetupSourcesMode.Choice.name) }
    val sourcesController = remember {
        SetupSourcesController(
            initial = SetupSourcesState(
                mode = SetupSourcesMode.entries.firstOrNull { it.name == sourcesModeName } ?: SetupSourcesMode.Choice,
            ),
        )
    }
    val sources by sourcesController.state.collectAsStateWithLifecycle()
    LaunchedEffect(sources.mode) { sourcesModeName = sources.mode.name }
    LaunchedEffect(step) {
        if (isPhone && (step == SetupStep.DownloadMode || step == SetupStep.DownloadSetup)) DownloadsRepository.ensureLoaded()
        val languages = sourceLanguages(LanguagePreferencesRepository.uiState.value, DeviceLanguagePreferences.preferredLanguageCodes())
        when (step) {
            SetupStep.Sources -> sourcesController.setLanguages(languages)
            SetupStep.Language -> sourcesController.leavePage()
            // Past the Language page: the source made two pages earlier follows its answer. Not on this
            // screen's scope, which finishing disposes.
            else -> {
                sourcesController.leavePage()
                setupUploadScope.launch { sourcesController.applyLanguages(languages) }
            }
        }
    }

    // What somebody brand new starts on, set as each page opens so its picture shows it: the
    // recommended modes, and subtitles for the lines they would not understand. Nothing already
    // answered is touched, and a page that is never reached sets nothing.
    val brandNew = run == SetupWizardRun.Full && !dismissible && fromRevision == 0
    var started by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(step) {
        if (!brandNew || step.name in started.split(',')) return@LaunchedEffect
        started += ",${step.name}"
        when (step) {
            SetupStep.PlaybackMode ->
                if (playerSettings.playbackMode == PlaybackMode.Default && RecommendedPlaybackMode.isSelectable) {
                    PlayerSettingsRepository.setPlaybackMode(RecommendedPlaybackMode)
                }
            SetupStep.DownloadMode -> if (downloadPolicy.mode == null) DownloadPolicyRepository.setMode(DownloadMode.ASSISTED)
            SetupStep.Language -> if (LanguagePreferencesRepository.isUntouched()) {
                LanguagePreferencesRepository.update { it.copy(otherAudio = OtherLanguageAudio.ORIGINAL).withSubtitleHabit(SubtitleHabit.WhenNeeded) }
            }
            else -> Unit
        }
    }

    // The handle draft survives a process-death restore for the same reason `stepName` does: a
    // half-typed handle is work, and losing it on a step that gates the app is a bad trade.
    var socialHandle by rememberSaveable { mutableStateOf("") }
    var socialHandleBusy by remember { mutableStateOf(false) }
    var socialHandleMessage by remember { mutableStateOf<String?>(null) }
    // The social layer is not running while setup gates the app, so a handle saved here is remembered here.
    var savedHandle by rememberSaveable { mutableStateOf<String?>(null) }

    val emptyUrlMessage = stringResource(Res.string.addons_error_enter_url)
    val noStreamsMessage = stringResource(Res.string.zsetup_sources_no_streams)
    val nextUpLabel = stringResource(Res.string.setup_specimen_next_up)

    /**
     * Record the social answer, taking the layer down first when it is being switched off.
     *
     * ⚠ **Teardown before the flag, never after.** Turning social off has to leave any live party
     * through the coordinator - which is what tells the server and, for a host, transfers the
     * party - and that has to finish while the social surfaces still exist. Flipping the
     * preference first would remove them mid-departure. `shutdownSocialLayer` is idempotent, so
     * the ordinary first-run case (nothing running) costs nothing.
     */
    fun setSocialEnabled(enabled: Boolean) {
        if (enabled) {
            SocialFeaturePreferencesRepository.setEnabled(true)
            return
        }
        scope.launch {
            shutdownSocialLayer()
            SocialFeaturePreferencesRepository.setEnabled(false)
        }
    }

    fun complete() {
        // ⚠ `playback_mode_selector_seen` used to be written here too. It is gone: nothing had
        // read it since the setup wizard replaced the standalone selector, and it was being
        // kept alive only to spare a 0.4.x downgrade one extra prompt. The key survives as a
        // sync tombstone so an older client's payload still clears the stale local value.
        PlayerSettingsRepository.markSetupWizardCompleted(SETUP_WIZARD_REVISION)
        // First setup counts as setting this device up - for the profile, and for the machine - and a
        // Device run is exactly that. A plain upgrade is neither.
        if (run != SetupWizardRun.Upgrade || arrival) {
            SetupProfileFlags.markDeviceSetupDone(ProfileRepository.activeProfileId)
            DeviceSetupStorage.saveRevision(SETUP_DEVICE_REVISION)
        }
        // An arrival is answered by finishing any run here - Device Setup, or the Initial Setup that
        // "Review setup" switched to.
        SetupProfileFlags.setArrivalPending(ProfileRepository.activeProfileId, false)

        // ⚠ Push immediately rather than leaving it to the observer, because while the wizard is
        // gating the app the observer has *just* been started and `combine(...).drop(1)` throws
        // away the first signature - which is the one carrying the revision that was written a
        // line above. Nothing else changes a setting right after setup, so the remote went on
        // answering with the old revision indefinitely and the pull re-gated the app with it.
        // `exportSettingsBlob` exports the whole blob, so this carries every choice the wizard
        // made too. Launched before `onFinished`, so it normally reaches the sync lock before the full pull
        // that Home starts, which then finds the remote matching instead of rolling the last steps back.
        // ⚠ **Not on this screen's scope, and `onFinished` is not deferred until it settles.** The
        // revision written above drops a gating run's gate at the next frame, which disposes this
        // screen and cancelled the push mid-flight ("rememberCoroutineScope left the composition",
        // 2026-10-24): another device then pulled an unfinished setup and ran Initial Setup again,
        // and `onFinished` never ran, so the gate's bookkeeping (the debug settings offer, the
        // device-setup flag) was left stale and "New settings available" followed a whole setup.
        // A failed push still lets this device proceed; the other device treats transport failure
        // separately from an absent blob.
        setupUploadScope.launch {
            kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                ProfileSettingsSync.pushCurrentProfileToRemote()
            }
        }
        onFinished()
    }

    fun advance() {
        // ⚠ **Leaving the social step forward is an answer, and this is where it becomes one.**
        // The page shows an answer resolved from this profile's history, or none at all, and until
        // somebody commits it the migration rule keeps re-deriving it on every launch. Seeing the
        // question and walking past it is a decision (off, unless they already use Social); skipping
        // setup, which never gets here, deliberately is not - see `resolveSocialFeaturesEnabled`.
        // ⚠ Through `setSocialEnabled`, so that turning it off takes the layer down in the same order
        // as pressing No does: this same screen is the re-run from Settings.
        if (step == SetupStep.Social && socialPreferences.storedPreference == null) {
            setSocialEnabled(socialPreferences.enabled)
        }
        // The same rule for the Download Mode: walking past the preselected (derived) mode is
        // choosing it. Skipping the run, which never gets here, leaves it unanswered.
        if (step == SetupStep.DownloadMode && downloadPolicy.mode == null) {
            DownloadPolicyRepository.setMode(effectiveDownloadMode)
        }
        if (returnToDone) {
            returnToDone = false
            stepName = SetupStep.Done.name
            return
        }
        if (isFinalSetupStep(step, plan)) {
            complete()
        } else {
            stepName = (nextSetupStep(step, plan) ?: SetupStep.Done).name
        }
    }

    val values = SetupPageValues(
        playbackMode = playerSettings.playbackMode,
        qualityCeilingMbps = playerSettings.playbackQualityCeilingMbps,
        dynamicRangePolicy = playerSettings.playbackDynamicRangePolicy,
        languageStrictness = playerSettings.playbackLanguageStrictness,
        downloadMode = effectiveDownloadMode,
        downloadPolicy = downloadPolicy,
        mobileDataRule = deviceDownloadSettings.mobileData,
        languages = languages,
        social = SetupSocialValues(
            // Somebody who already uses Social has answered, whether or not it was ever written down.
            answer = socialPreferences.storedPreference ?: true.takeIf { socialPreferences.enabled },
            handle = socialState.me?.handle ?: savedHandle,
            // Either half can answer: the local cache for anyone who has used social on this machine,
            // the probe for a cache-cold install that still has a backend identity.
            needsHandle = socialState.me == null && !socialPreferences.hasKnownIdentity,
            signedIn = socialProfileId != null,
            unknown = socialPreferences.identityProbe == SocialIdentityProbe.Indeterminate,
            draft = socialHandle,
            busy = socialHandleBusy,
            message = socialHandleMessage,
        ),
        sources = sources,
        sourcesStatus = sourcesStatus,
        existingSourceName = existingStreamAddonName,
        selectedTheme = selectedTheme,
        amoledEnabled = amoledEnabled,
        isPhone = isPhone,
        isTelevision = isTelevision,
    )

    val previous = previousSetupStep(step, plan)
    // Sources is several short pages, and Back from any of them is its four rows.
    val insideSources = step == SetupStep.Sources && sources.mode != SetupSourcesMode.Choice
    val canGoBack = returnToDone || insideSources || previous != null

    fun back() {
        when {
            insideSources -> sourcesController.backToChoice()
            returnToDone -> {
                returnToDone = false
                stepName = SetupStep.Done.name
            }
            previous != null -> stepName = previous.name
        }
    }

    val chrome = SetupChrome(
        title = setupStepTitle(step, values, plan),
        subtitle = setupStepSubtitle(step, values, plan),
        position = setupStepPosition(step, plan),
        total = setupWizardSteps(plan).size,
        canGoBack = canGoBack,
        advance = setupAdvanceFor(step, values),
        nextLabel = stringResource(
            when {
                setupAdvanceFor(step, values) == SetupAdvance.Later -> Res.string.zsetup_later
                returnToDone -> Res.string.zsetup_done
                step == SetupStep.WelcomeBack -> Res.string.setup_welcome_back_continue
                isFinalSetupStep(step, plan) ->
                    if (run == SetupWizardRun.Full && values.sourceMissing) Res.string.zsetup_look_around else Res.string.setup_done_finish
                else -> Res.string.setup_next
            },
        ),
    )
    val close: (() -> Unit)? = when {
        dismissible -> onDismiss
        skippable -> ::complete
        else -> null
    }

    val body: @Composable () -> Unit = {
        SetupStepBody(
            step = step,
            plan = plan,
            goingForward = goingForward,
            values = values,
            deviceLive = deviceLive,
            meteredCapHeight = playerSettings.playbackMeteredCapHeight.takeIf {
                isPhone && playerSettings.playbackMode == PlaybackMode.INSTANT
            },
            sourcesActions = SetupSourcesActions(
                onChoose = sourcesController::choose,
                onTorBoxApiKeyChange = sourcesController::setTorBoxApiKey,
                onSetUpWithKey = { scope.launch { sourcesController.setUpRecommended() } },
                onLinkTorBox = sourcesController::linkTorBoxAndSetUp,
                onManualUrlChange = sourcesController::setManualUrl,
                onInstallManual = { scope.launch { sourcesController.installManual(emptyUrlMessage, noStreamsMessage) } },
                onImportRetry = importRetry,
            ),
            onSocialAnswer = ::setSocialEnabled,
            onSocialDraftChange = {
                socialHandle = it
                socialHandleMessage = null
            },
            onSaveSocialHandle = {
                saveSocialHandle(
                    scope = scope,
                    profileId = socialProfileId,
                    handle = socialHandle,
                    setBusy = { socialHandleBusy = it },
                    onFailed = { socialHandleMessage = it },
                    onSaved = { savedHandle = it },
                )
            },
            onChange = {
                returnToDone = true
                stepName = it.name
            },
            onReviewSetup = onReviewSetup,
        )
    }
    val customSpecimen: (@Composable (large: Boolean) -> Unit)? = when (specimen) {
        SetupSpecimen.Device -> { large -> DeviceStepPreview(step = step, live = deviceLive, desktop = large) }
        SetupSpecimen.Page -> { large -> SetupPagePreview(step = step, values = values, large = large) }
        else -> null
    }

    // System back walks the wizard back. A dismissible replay closes on its first step; a gating
    // run consumes back there because setup is still owed and there is no earlier screen to show.
    PlatformBackHandler(enabled = true) {
        when {
            canGoBack -> back()
            dismissible -> onDismiss()
            else -> Unit
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.colors.background)
            // ⚠ **A background does not consume pointer input, and this screen is drawn OVER the
            // app.** `Settings → Run setup again` renders this on top of `MainAppContent` rather
            // than in place of it (`App.kt`, and its comment there says so), so before this line
            // every tap that missed one of the wizard's own controls - the whole preview band,
            // the paragraphs, the gaps - landed on the settings screen behind it. It was
            // reported as "pressing the tabs takes me to the nuvio mobile vanilla repo, also
            // this random website": those were the user's installed addons, and the tab row
            // happened to sit where an addon row sits.
            //
            // ⚠ **This is the second time this defect has shipped.** `0.5.0-beta` item 1 was the
            // same thing on the stream route - "the surface consumed no pointer input, so the
            // invisible source list underneath was fully tappable". `nuvioConsumePointerEvents`
            // is the fix written then. ⚠ It now consumes only presses and releases: consuming the
            // movement inside a click cancelled this screen's own buttons, which is the post-release
            // "wizard buttons need several presses on macOS" - see the modifier's own comment.
            //
            // The gate path never showed it because there `MainAppContent` is not composed at
            // all. Only the dismissible re-run is affected, which is why it took a re-run to
            // find. The other on-demand overlay, `WhatsNewScreen`, is a `Dialog` and is immune
            // by construction - this one is a plain full-screen sibling and is not.
            .nuvioRemoteModal()
            .nuvioConsumePointerEvents(),
    ) {
        val windowHeight = maxHeight
        val windowWidth = maxWidth
        val insets = WindowInsets.safeDrawing.asPaddingValues()

        // ⚠ **The one thing that decides mobile-shaped or desktop-shaped, and it is deliberately
        // the same expression `MetaDetailsScreen` uses for `useDesktopDetailLayout`.** Both
        // halves matter: `isDesktop` keeps an Android tablet on the stacked layout it was
        // designed and tested for, and the width test keeps a desktop window the user has
        // dragged narrow from being handed a two-pane layout that no longer fits in it.
        //
        // The default desktop window is 1280x820 (`Main.kt`), so this is true on launch. Note
        // that `NuvioTheme` scales density by `desktopUiScaleForWindow` against that same
        // 1280x820 base, so this threshold is in scaled dp - at the default window the scale is
        // exactly 1.0 and below it the layout only ever gets *more* room per dp.
        // A TV is the same shape as a desktop window, seen from further away (`TvScale` gives it the room).
        val useDesktopWizardLayout = (isDesktop || isTelevision) && windowWidth >= DesktopWizardMinWidth

        // Each specimen asks for the height it needs, capped so that a short phone always
        // leaves the panel the larger share.
        //
        // ⚠ The cap only bites on the three specimens that ask for more than half the window -
        // Cards, Home and Details. The playback-mode step asks for 150 dp and is nowhere near
        // it: that step has the tallest panel in the flow (three `PlaybackModeCard`s), revision
        // 2 cut it off mid-card and revision 5 cut it off again at 200 dp. Keep
        // `SetupSpecimen.Diagram.preferredHeight` small rather than trusting this cap.
        //
        // On top of the cap, the Diagram band gives way to what the panel measured it needs, so a
        // short phone does not scroll the controls to keep an illustration - see `SetupPanelFit`.
        val panelFit = remember { SetupPanelFit() }
        val bandHeight by animateDpAsState(
            targetValue = setupStackedBandHeight(
                specimen = specimen,
                windowHeight = windowHeight,
                topInset = insets.calculateTopPadding(),
                fit = panelFit,
            ),
            animationSpec = tween(340, easing = LinearOutSlowInEasing),
            label = "setup_band_height",
        )

        // A wide window: the specimen beside the controls rather than above them.
        // Everything the step *is* - the questions, their order, what each control writes - comes
        // from the same `SetupStepBody` the stacked layout calls. Only the frame differs.
        if (useDesktopWizardLayout) {
            SetupWizardDesktopLayout(
                step = step,
                chrome = chrome,
                downloadModeName = plan.downloadModeName,
                specimen = specimen,
                onClose = close,
                playbackMode = playerSettings.playbackMode,
                posterWidthDp = posterStyle.widthDp,
                posterCornerRadiusDp = posterStyle.cornerRadiusDp,
                landscapeCards = posterStyle.catalogLandscapeModeEnabled,
                showCardTitles = !posterStyle.hideLabelsEnabled,
                heroEnabled = homeSettings.heroEnabled,
                continueWatchingStyle = continueWatching.style,
                useEpisodeThumbnails = continueWatching.useEpisodeThumbnails,
                blurNextUp = continueWatching.blurNextUp,
                backgroundMode = metaSettings.backgroundMode,
                episodeCardStyle = metaSettings.episodeCardStyle,
                blurUnwatchedEpisodes = metaSettings.blurUnwatchedEpisodes,
                tabLayout = metaSettings.tabLayout,
                nextUpLabel = nextUpLabel,
                topInset = insets.calculateTopPadding(),
                bottomInset = insets.calculateBottomPadding(),
                onBack = ::back,
                onAdvance = ::advance,
                customSpecimen = customSpecimen?.let { { it(true) } },
                body = body,
            )
            return@BoxWithConstraints
        }

        Column(modifier = Modifier.fillMaxSize()) {
            if (customSpecimen != null) Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bandHeight + insets.calculateTopPadding())
                    .background(tokens.colors.background)
                    .padding(top = insets.calculateTopPadding()),
            ) {
                customSpecimen(false)
            } else SetupSpecimenBand(
                specimen = specimen,
                step = step,
                playbackMode = playerSettings.playbackMode,
                height = bandHeight,
                contentPaddingTop = insets.calculateTopPadding(),
                posterWidthDp = posterStyle.widthDp,
                posterCornerRadiusDp = posterStyle.cornerRadiusDp,
                landscapeCards = posterStyle.catalogLandscapeModeEnabled,
                showCardTitles = !posterStyle.hideLabelsEnabled,
                heroEnabled = homeSettings.heroEnabled,
                continueWatchingStyle = continueWatching.style,
                useEpisodeThumbnails = continueWatching.useEpisodeThumbnails,
                blurNextUp = continueWatching.blurNextUp,
                backgroundMode = metaSettings.backgroundMode,
                episodeCardStyle = metaSettings.episodeCardStyle,
                blurUnwatchedEpisodes = metaSettings.blurUnwatchedEpisodes,
                tabLayout = metaSettings.tabLayout,
                nextUpLabel = nextUpLabel,
                modifier = Modifier.fillMaxWidth(),
                scale = if (specimen == SetupSpecimen.Diagram) setupDiagramScale(bandHeight.value) else 1f,
                downloadModeName = plan.downloadModeName,
            )

            // The seam. A hairline alone drew a hard rule across the screen; this is the same
            // hairline over a short gradient that lifts the panel's colour up into the bottom
            // of the band, so the two regions stay distinct without a line through them.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(tokens.borders.hairline)
                    .background(tokens.colors.borderSubtle.copy(alpha = 0.6f)),
            )

            SetupPanel(
                chrome = chrome,
                onClose = close,
                // Centred and capped on wide windows. The band is what should use the extra
                // width, not a line of body text stretched across a desktop monitor.
                maxPanelWidth = if (windowWidth >= 768.dp) 620.dp else windowWidth,
                bottomInset = insets.calculateBottomPadding(),
                onBack = ::back,
                onAdvance = ::advance,
                fit = panelFit,
                // Its own scroll position for each page, and for each of Sources' pages.
                scrollKey = step to sources.mode,
                modifier = Modifier.weight(1f),
                body = body,
            )
        }
    }
}

/**
 * The band for Device Setup's navigation and player steps: Advanced Setup's own previews, interactive
 * - the real navigation bar to tap and scroll, the player frame to tap, double-tap, hold and swipe.
 */
@Composable
private fun DeviceStepPreview(step: SetupStep, live: AdvancedSetupLive, desktop: Boolean) {
    val p = live.values.player
    AdvancedPreviewFrame(Modifier.fillMaxSize(), interactive = true) {
        when (step) {
            SetupStep.DeviceNavigation, SetupStep.DeviceNotifications, SetupStep.ThisComputer, SetupStep.DeviceSubtitles -> AdvancedPanelPreview(
                panel = step.devicePanel,
                facts = live.facts,
                values = live.values,
                desktop = desktop,
            )
            else -> SpecimenPlayerTouch(
                legacyLayout = p.useLegacyPlayerLayout,
                showLayoutChoice = live.facts.isMobile,
                gestures = p.touchGesturesEnabled,
                holdToSpeed = p.holdToSpeedEnabled,
                holdSpeed = p.holdToSpeedValue,
                interactive = true,
            )
        }
    }
}

/** The finished wizard's upload: it must outlive the wizard, which finishing disposes. */
private val setupUploadScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * The width the two-pane layout needs before it is worth using.
 *
 * Same threshold as `MetaDetailsScreen`'s `useDesktopDetailLayout`. Below it the control pane
 * would be clamped to its 460 dp minimum and the specimen would get less room than the stacked
 * layout already gives it, so the stacked layout is simply better there.
 */
private val DesktopWizardMinWidth = 1000.dp

/**
 * What the band shows for a step.
 *
 * ⚠ **Fixed, and it used to be state.** Revision 3 held the current specimen in a
 * `remember(step)` and let each control move it, so the band followed whatever the user last
 * touched. Tested on a device that read as jarring - the object you were studying kept being
 * swapped out from under you. Each step now draws one thing that never changes while you are on
 * it, and the controls change that thing *in place*. There is no specimen state left to get
 * wrong.
 */
private val SetupStep.specimen: SetupSpecimen
    get() = when (this) {
        SetupStep.Sources,
        SetupStep.PlaybackMode,
        SetupStep.PlaybackSetup,
        SetupStep.DownloadMode,
        SetupStep.Language,
        SetupStep.Social,
        SetupStep.Done,
        -> SetupSpecimen.Page
        SetupStep.Theme -> SetupSpecimen.Theme
        SetupStep.DownloadSetup, SetupStep.WelcomeBack -> SetupSpecimen.Diagram
        SetupStep.DeviceNavigation,
        SetupStep.DevicePlayer,
        SetupStep.DeviceNotifications,
        SetupStep.ThisComputer,
        SetupStep.DeviceSubtitles,
        -> SetupSpecimen.Device
    }

/** The Advanced Setup panel a device step is (Device Setup redesign): same body, same preview. */
internal val SetupStep.devicePanel: AdvancedSetupPanel
    get() = when (this) {
        SetupStep.DeviceNavigation -> AdvancedSetupPanel.NavigationStyle
        SetupStep.DeviceNotifications -> AdvancedSetupPanel.Notifications
        SetupStep.ThisComputer -> AdvancedSetupPanel.StartupTray
        SetupStep.DeviceSubtitles -> AdvancedSetupPanel.SubtitleLook
        else -> AdvancedSetupPanel.PlayerTouch
    }

/**
 * What surrounds a page: its heading, where it is in the run, and the two buttons under it. Worked out
 * once, in `SetupWizardScreen`, so the stacked and the two-pane layouts cannot answer differently.
 */
internal data class SetupChrome(
    val title: String,
    val subtitle: String?,
    val position: Int?,
    val total: Int,
    val nextLabel: String,
    val canGoBack: Boolean,
    val advance: SetupAdvance = SetupAdvance.Shown,
)

/**
 * The opaque panel the controls live in.
 *
 * Plain `colors.surface` and nothing else. ⚠ Note that `surfaceSheet`, `surfaceElevated` and
 * `surface` are all the same colour in this token set - only `surfaceCard` differs - so the
 * separation from the band above comes from the hairline and from the band's own darker
 * gradient floor, **not** from stacking two surfaces. A card-on-surface here would be invisible,
 * which is the trap the quality sheet already hit.
 *
 * `internal` so `SetupWizardRenderHarness` can draw phone steps in the real stacked frame.
 */
@Composable
internal fun SetupPanel(
    chrome: SetupChrome,
    onClose: (() -> Unit)?,
    maxPanelWidth: Dp,
    bottomInset: Dp,
    onBack: () -> Unit,
    onAdvance: () -> Unit,
    fit: SetupPanelFit? = null,
    scrollKey: Any? = null,
    modifier: Modifier = Modifier,
    body: @Composable () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val scroll = key(scrollKey) { rememberScrollState() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(tokens.colors.surface)
            .then(if (fit != null) Modifier.onSizeChanged { fit.panelPx = it.height } else Modifier),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = maxPanelWidth)
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(
                    start = 22.dp,
                    end = 22.dp,
                    top = 18.dp,
                    bottom = 14.dp + bottomInset,
                ),
        ) {
            SetupPanelHeader(chrome, onClose)
            Spacer(modifier = Modifier.height(16.dp))
            // Scrolls only as a safety net - for a large font scale or a very short window.
            // The band caps itself, and gives way to what `fit` measures here, so that in
            // ordinary use nothing here needs scrolling, which is what went wrong in revision 2.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(if (fit != null) Modifier.onSizeChanged { fit.viewportPx = it.height } else Modifier)
                    .verticalScroll(scroll),
            ) {
                Box(
                    modifier = if (fit != null) {
                        Modifier.onSizeChanged { fit.contentPx = it.height }
                    } else {
                        Modifier
                    },
                ) {
                    body()
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            SetupPanelFooter(chrome, onBack, onAdvance)
        }
    }
}

/**
 * What the stacked panel measured it needs, so the band above it can give way.
 *
 * Three heights in px, written from layout: the whole panel, its scrolling viewport and the body's
 * natural height inside that viewport. The panel *needs* its chrome (panel - viewport: header,
 * spacers, footer, padding, the gesture inset) plus the body. Neither term moves with the band -
 * the chrome is fixed for a step and the body is measured unbounded inside the scroll - so the
 * band settles in one step instead of chasing its own tail.
 */
@Stable
internal class SetupPanelFit {
    var panelPx by mutableStateOf(0)
    var viewportPx by mutableStateOf(0)
    var contentPx by mutableStateOf(0)

    /** Null until the panel has been laid out once. */
    val requiredPx: Int?
        get() = if (panelPx == 0 || contentPx == 0) null else panelPx - viewportPx + contentPx
}

/**
 * The band's target height in the stacked layout: the specimen's preferred height, capped at half
 * the window, giving way down to its `minimumHeight` when [fit] says the panel would scroll. The
 * rule is [setupStackedBandHeightDp] (pure, tested); this only converts units.
 *
 * `internal` so `SetupWizardRenderHarness` draws the phone frame with this rule, not a copy of it.
 */
@Composable
internal fun setupStackedBandHeight(
    specimen: SetupSpecimen,
    windowHeight: Dp,
    topInset: Dp,
    fit: SetupPanelFit,
): Dp {
    val density = LocalDensity.current
    val seam = MaterialTheme.nuvio.borders.hairline
    val required = fit.requiredPx?.let { with(density) { it.toDp() } }
    return setupStackedBandHeightDp(
        preferredDp = specimen.preferredHeight.value,
        minimumDp = specimen.minimumHeight.value,
        windowHeightDp = windowHeight.value,
        aboveDp = (topInset + seam).value,
        requiredPanelDp = required?.value,
    ).dp
}

/**
 * Step counter, title, subtitle and the optional close button.
 *
 * `internal` rather than private because `SetupWizardDesktopLayout` draws the same header in its
 * control pane. Sharing it is the point: a second copy is a second place for the progress line to
 * drift from `setupStepPosition`.
 */
@Composable
internal fun SetupPanelHeader(chrome: SetupChrome, onClose: (() -> Unit)?) {
    val tokens = MaterialTheme.nuvio

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (chrome.position != null) {
                Text(
                    text = stringResource(Res.string.setup_step_progress, chrome.position, chrome.total),
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.colors.textMuted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = chrome.title,
                style = MaterialTheme.typography.headlineSmall,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            if (chrome.subtitle != null) {
                Text(
                    text = chrome.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textSecondary,
                )
            }
        }
        if (onClose != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tokens.colors.overlayHover)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.setup_close),
                    tint = tokens.colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** Back on the left, the way on at the right; shared with the two-pane layout's footer. */
@Composable
internal fun SetupPanelFooter(chrome: SetupChrome, onBack: () -> Unit, onAdvance: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (chrome.canGoBack) {
            TextButton(onClick = onBack) {
                Text(text = stringResource(Res.string.setup_back))
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        when (chrome.advance) {
            SetupAdvance.Later -> TextButton(onClick = onAdvance) { Text(chrome.nextLabel) }
            // With a remote every page starts on the way forward; the answers are one Up away.
            SetupAdvance.Shown -> Button(onClick = onAdvance, modifier = Modifier.nuvioRemoteStart()) { Text(chrome.nextLabel) }
        }
    }
}

/** What the footer's forward action is: the page's own button, or a quiet "Later". */
enum class SetupAdvance { Shown, Later }

/**
 * Only Sources varies it: **Next** once something can play, a quiet **Later** until then. People press
 * a big Next without reading, and this is the one page where that leaves them with an app that plays
 * nothing. The footer is always where "go on" lives - never a button in the body.
 */
internal fun setupAdvanceFor(step: SetupStep, values: SetupPageValues): SetupAdvance =
    if (step != SetupStep.Sources || values.sourceReady) SetupAdvance.Shown else SetupAdvance.Later

/**
 * The controls for the current step.
 *
 * `internal` so `SetupWizardRenderHarness` can draw a real step body inside the desktop layout.
 * Before the desktop layout existed no wizard step could be rendered off-screen at all - the step
 * lives in `rememberSaveable` state in [SetupWizardScreen] and there is no way in from outside -
 * so the harness could only ever cover Welcome and the bands in isolation. ⚠ Keep it callable.
 *
 * ⚠ **Reads no repository for its state.** Every displayed value arrives as a parameter, which is
 * what lets the harness draw a step without the app around it, and what lets one implementation
 * serve both the stacked and the two-pane layouts.
 */
@Composable
internal fun SetupStepBody(
    step: SetupStep,
    plan: SetupWizardPlan,
    goingForward: Boolean,
    values: SetupPageValues,
    deviceLive: AdvancedSetupLive,
    /** Instant on a phone: Device Setup's picture page also asks the metered cap. */
    meteredCapHeight: Int?,
    sourcesActions: SetupSourcesActions,
    onSocialAnswer: (Boolean) -> Unit,
    onSocialDraftChange: (String) -> Unit,
    onSaveSocialHandle: () -> Unit,
    /** From the closing checklist, back to one page. */
    onChange: (SetupStep) -> Unit,
    onReviewSetup: (() -> Unit)?,
) {
    AnimatedContent(
        targetState = step,
        // Slide as well as fade, in the direction of travel, so Back visibly reverses Next.
        // A crossfade alone read as a flicker: two sets of controls at similar positions
        // dissolving into each other with nothing to say which way the flow went.
        transitionSpec = {
            val offset = if (goingForward) 1 else -1
            (
                fadeIn(tween(220)) +
                    slideInHorizontally(tween(280, easing = LinearOutSlowInEasing)) { it / 6 * offset }
                ) togetherWith (
                fadeOut(tween(140)) +
                    slideOutHorizontally(tween(280, easing = LinearOutSlowInEasing)) { -it / 6 * offset }
                )
        },
        label = "setup_step_body",
    ) { current ->
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (current) {
                // Device Setup after a cross-family import: what came over, and the way to look at
                // every answer instead. Sets nothing.
                SetupStep.WelcomeBack -> {
                    SetupParagraph(
                        stringResource(
                            if (setupWizardSteps(plan) == listOf(SetupStep.WelcomeBack, SetupStep.Done)) {
                                Res.string.setup_welcome_back_body_nothing_left
                            } else {
                                Res.string.setup_welcome_back_body
                            },
                        ),
                    )
                    SetupSummaryRow(
                        label = stringResource(Res.string.setup_done_playback),
                        value = playbackModeName(values.playbackMode),
                    )
                    SetupSummaryRow(
                        label = stringResource(Res.string.setup_done_downloads),
                        value = downloadModeName(values.downloadMode),
                    )
                    SetupSummaryRow(
                        label = stringResource(Res.string.setup_done_social),
                        value = stringResource(
                            if (values.social.answer == true) Res.string.setup_done_social_on else Res.string.setup_done_social_off,
                        ),
                    )
                    SetupSummaryRow(
                        label = stringResource(Res.string.setup_welcome_back_theme),
                        value = stringResource(values.selectedTheme.labelRes),
                    )
                    if (onReviewSetup != null) {
                        TextButton(onClick = onReviewSetup) {
                            Text(text = stringResource(Res.string.setup_welcome_back_review))
                        }
                    }
                }

                // Device Setup's curated "this device" steps: the same controls as the matching
                // Advanced Setup panels, written through the same setters.
                SetupStep.DeviceNavigation,
                SetupStep.DevicePlayer,
                SetupStep.DeviceNotifications,
                SetupStep.ThisComputer,
                SetupStep.DeviceSubtitles,
                -> AdvancedPanelBody(
                    panel = current.devicePanel,
                    facts = deviceLive.facts,
                    values = deviceLive.values,
                    onSocialEnabledChange = {},
                    controlsOverride = deviceSetupControls(current, deviceLive.facts, plan.deviceStale),
                )

                SetupStep.Sources -> SetupSourcesBody(values, sourcesActions)

                SetupStep.PlaybackMode -> SetupPlaybackPage(values)

                SetupStep.PlaybackSetup -> SetupPlaybackSetupBody(
                    variant = playbackSetupVariant(values.playbackMode.name),
                    languageStrictness = values.languageStrictness,
                    dynamicRangePolicy = values.dynamicRangePolicy,
                    qualityCeilingMbps = values.qualityCeilingMbps,
                    meteredCapHeight = meteredCapHeight,
                )

                SetupStep.DownloadMode -> SetupDownloadPage(values)

                // The machine's download questions: Advanced Setup's device panel.
                SetupStep.DownloadSetup -> AdvancedPanelBody(
                    panel = AdvancedSetupPanel.DownloadDevice,
                    facts = deviceLive.facts,
                    values = deviceLive.values,
                    onSocialEnabledChange = {},
                )

                SetupStep.Language -> SetupLanguagePage(values)

                SetupStep.Social -> SetupSocialPage(
                    values = values.social,
                    onAnswer = onSocialAnswer,
                    onDraftChange = onSocialDraftChange,
                    onSaveHandle = onSaveSocialHandle,
                )

                SetupStep.Theme -> {
                    SetupThemeGrid(
                        selected = values.selectedTheme,
                        onSelected = ThemeSettingsRepository::setTheme,
                    )
                    SetupToggleRow(
                        title = stringResource(Res.string.setup_theme_amoled),
                        description = stringResource(Res.string.setup_theme_amoled_description),
                        checked = values.amoledEnabled,
                        onCheckedChange = ThemeSettingsRepository::setAmoled,
                    )
                }

                SetupStep.Done -> {
                    val answers = setupChecklistSteps(plan)
                    if (answers.isEmpty()) {
                        SetupParagraph(stringResource(Res.string.setup_done_body))
                    } else {
                        SetupDonePage(answers, values, onChange)
                    }
                }
            }
        }
    }
}

/**
 * The picture questions Device Setup and Advanced Setup ask. First setup asks the first and third of
 * them on its Playback page (`SetupPictureQuestions`).
 *
 * The playback configuration that the chosen mode can actually use.
 *
 * ⚠ **Renders from [playbackSetupVariant] rather than deciding for itself what a mode means.**
 * The rule lives in `SetupWizardSteps.kt` because that file is the only part of the wizard a test
 * can reach; a second `when (mode)` here would be a rule nothing checks, and mode-descriptive
 * logic has already drifted once for exactly that reason - see `PlaybackModeCard`.
 *
 * [PlaybackSetupVariant.None] is unreachable: the plan drops the whole step for a mode with
 * nothing to ask. It is handled anyway, so that a variant added without a body renders nothing
 * rather than crashing a screen that gates the app.
 *
 * Every control writes through the same `PlayerSettingsRepository` setter that
 * Settings - Playback - Source preferences uses, and shows the same words for the same values by
 * importing that page own label functions. There is no wizard-only copy of any of it.
 */
/** A label and the current answer, sized to its content like [SetupChoiceGroup]'s chips. */
@Composable
internal fun SetupLanguageRow(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Surface(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
            shape = RoundedCornerShape(12.dp),
            color = tokens.colors.surfaceCard,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
internal fun SetupPlaybackSetupBody(
    variant: PlaybackSetupVariant,
    languageStrictness: LanguageStrictness,
    dynamicRangePolicy: DynamicRangePolicy,
    qualityCeilingMbps: Int,
    /** Instant on a phone (Device Setup, 2026-10-24): the metered cap to ask too; null hides it. */
    meteredCapHeight: Int? = null,
) {
    if (variant == PlaybackSetupVariant.None) return
    val instant = variant == PlaybackSetupVariant.AutomaticBand

    // ⚠ The limit leads, and in Instant that ordering is the whole point: the user never sees a
    // quality list there, so this is the only lever they have over what gets chosen for them.
    // A stored ceiling need not be one of the five steps: it can arrive from a build with a
    // different ladder, or from the quality sheet's cycling row. Snap to the nearest rather than
    // drawing a row with nothing selected.
    val ceiling = PlaybackQualityLimitOrder.minByOrNull { step -> abs(step - qualityCeilingMbps) } ?: 0
    SetupQuestion(
        title = stringResource(Res.string.settings_playback_quality_ceiling),
        detail = playbackQualityLimitDetail(ceiling, instant),
    ) {
        NuvioSegmentedChoice(
            segments = PlaybackQualityLimitOrder.map { mbps ->
                NuvioSegment(playbackQualityLimitShortName(mbps), mbps, playbackQualityLimitRate(mbps))
            },
            selected = ceiling,
            onSelected = PlayerSettingsRepository::setPlaybackQualityCeilingMbps,
            compact = true,
        )
    }
    SetupQuestion(
        title = stringResource(Res.string.setup_playback_language_title),
        detail = playbackLanguageStrictnessDetail(languageStrictness),
    ) {
        NuvioSegmentedChoice(
            segments = LanguageStrictness.entries.map { NuvioSegment(playbackLanguageStrictnessShort(it), it) },
            selected = languageStrictness,
            onSelected = PlayerSettingsRepository::setPlaybackLanguageStrictness,
        )
    }
    SetupQuestion(
        title = stringResource(Res.string.setup_playback_hdr_title),
        detail = playbackDynamicRangeDetail(dynamicRangePolicy),
    ) {
        // The everyday three in the row; the two strict rules below it, quieter, because they
        // only make sense for someone who knows their display and wants nothing else.
        NuvioSegmentedChoice(
            segments = PlaybackHdrEverydayChoices.map { NuvioSegment(playbackDynamicRangeLabel(it), it) },
            selected = dynamicRangePolicy.takeIf { it in PlaybackHdrEverydayChoices },
            onSelected = PlayerSettingsRepository::setPlaybackDynamicRangePolicy,
        )
        SetupSecondaryChoices(
            label = stringResource(Res.string.setup_playback_hdr_strict),
            options = PlaybackHdrStrictChoices.map { playbackDynamicRangeLabel(it) to it },
            selected = dynamicRangePolicy,
            onSelected = PlayerSettingsRepository::setPlaybackDynamicRangePolicy,
        )
    }
    if (meteredCapHeight != null) {
        SetupQuestion(
            title = stringResource(Res.string.settings_playback_metered_cap),
            detail = stringResource(Res.string.settings_playback_metered_cap_description),
        ) {
            NuvioSegmentedChoice(
                segments = PLAYBACK_METERED_CAP_HEIGHTS.map { NuvioSegment(if (it == 2160) "4K" else "${it}p", it) },
                // A stored height need not be one of the four; snap like the Settings dialog does.
                selected = PLAYBACK_METERED_CAP_HEIGHTS.minByOrNull { abs(it - meteredCapHeight) },
                onSelected = PlayerSettingsRepository::setPlaybackMeteredCapHeight,
                compact = true,
            )
        }
    }
    SetupFootnote(stringResource(Res.string.setup_playback_setup_more))
}

/**
 * The download preferences the chosen Download Mode uses (Phase 9), from [downloadSetupVariant].
 *
 * At most four controls - the plan's limit, so the step does not scroll on a phone: Automatic asks
 * resolution, size level and fallback; Assisted only the size level (the user picks the
 * resolution per download); Manual nothing. Phones add the device's mobile-data rule, and a
 * [SetupWizardRun.Device] run is that question alone. Every control writes through the setter
 * Settings -> Downloads uses, with the same labels from `DownloadModeUi.kt`.
 */
@Composable
internal fun SetupDownloadSetupBody(
    variant: DownloadSetupVariant,
    policy: DownloadPolicy,
    mobileDataRule: DownloadMobileDataRule,
    askMobileData: Boolean,
    showNotificationNote: Boolean,
) {
    if (variant == DownloadSetupVariant.None) return
    if (variant == DownloadSetupVariant.Automatic) {
        SetupQuestion(title = stringResource(Res.string.download_pref_resolution)) {
            NuvioSegmentedChoice(
                // Best first: the order people read a quality ladder in.
                segments = DownloadResolutionPreference.entries.reversed().map { NuvioSegment(downloadResolutionLabel(it), it) },
                selected = policy.preferredResolution,
                onSelected = { value -> DownloadPolicyRepository.update { it.copy(preferredResolution = value) } },
            )
        }
    }
    if (variant == DownloadSetupVariant.Automatic || variant == DownloadSetupVariant.Assisted) {
        // Every level on its own row with its GB/h at 1080p and 4K, so none has to be tapped to be
        // understood - the pill grid and its one changing caption made each level a guess.
        SetupQuestion(
            title = stringResource(Res.string.download_pref_size_level),
            detail = stringResource(Res.string.download_size_per_hour_note),
        ) {
            DownloadSizeLevelList(
                selected = policy.sizeLevel,
                onSelected = { value -> DownloadPolicyRepository.update { it.copy(sizeLevel = value) } },
            )
        }
    }
    if (variant == DownloadSetupVariant.Automatic) {
        SetupQuestion(title = stringResource(Res.string.download_pref_fallback)) {
            NuvioSegmentedChoice(
                segments = DownloadResolutionFallback.entries.map { NuvioSegment(downloadFallbackLabel(it), it) },
                selected = policy.resolutionFallback,
                onSelected = { value -> DownloadPolicyRepository.update { it.copy(resolutionFallback = value) } },
            )
        }
    }
    if (askMobileData || variant == DownloadSetupVariant.DeviceOnly) {
        SetupQuestion(
            title = stringResource(Res.string.download_pref_mobile_data),
            detail = if (showNotificationNote) stringResource(Res.string.download_setup_notifications) else null,
        ) {
            NuvioSegmentedChoice(
                segments = DownloadMobileDataRule.entries.map { NuvioSegment(downloadMobileDataLabel(it), it) },
                selected = mobileDataRule,
                onSelected = { value -> DownloadsRepository.updateDeviceSettings { it.copy(mobileData = value) } },
            )
        }
    }
}

/**
 * One line of what came over from another device.
 *
 * A label and a value, and nothing else.
 */
@Composable
internal fun SetupSummaryRow(label: String, value: String) {
    val tokens = MaterialTheme.nuvio
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

// --- the things that can fail --------------------------------------------------------------

/**
 * Saves the handle through the same call the Social tab uses.
 *
 * ⚠ **The result is read.** `SocialScreen` discarded it once and a handle that never saved looked
 * exactly like one that had - which is how an empty database went unnoticed while the screen
 * appeared to work. Server-side uniqueness lives in `social_upsert_profile`, so its rejection is
 * what the user is shown, verbatim.
 *
 * Like the addon install, this never blocks the step: a failure leaves a message and the user can
 * still press Next. The wizard gates the app.
 */
internal fun saveSocialHandle(
    scope: CoroutineScope,
    profileId: String?,
    handle: String,
    setBusy: (Boolean) -> Unit,
    onFailed: (message: String) -> Unit,
    onSaved: (handle: String) -> Unit = {},
) {
    scope.launch {
        setBusy(true)
        // ⚠ The profile is passed explicitly: the social layer is not activated until the app shell
        // runs, which is after the wizard.
        SocialRepository.setupHandle(handle, profileId)
            .onSuccess { profile ->
                onSaved(profile.handle)
                SocialFeaturePreferencesRepository.recordKnownIdentity()
            }
            .onFailure { error -> onFailed(error.message ?: "Could not save that handle") }
        setBusy(false)
    }
}

// --- small shared pieces -----------------------------------------------------------------

@Composable
internal fun SetupParagraph(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.nuvio.colors.textSecondary,
    )
}

/** A pointer elsewhere ("more in Settings"): quieter than a paragraph, so it never reads as a question. */
@Composable
internal fun SetupFootnote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.nuvio.colors.textMuted,
    )
}

/**
 * One question on a step: a short heading, the control, and one line under it saying what the
 * current answer does. Every question on every step has this shape, so a step reads as a short list
 * of questions rather than a settings dump.
 */
@Composable
internal fun SetupQuestion(
    title: String,
    detail: String? = null,
    control: @Composable () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        control()
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
        }
    }
}

/**
 * Advanced alternatives to a [NuvioSegmentedChoice], kept visibly secondary: a muted label and small
 * outlined pills. The row above is how you leave one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> SetupSecondaryChoices(
    label: String,
    options: List<Pair<String, T>>,
    selected: T,
    onSelected: (T) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tokens.colors.textMuted,
        )
        options.forEach { (text, value) ->
            val isSelected = value == selected
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isSelected) tokens.colors.onAccent else tokens.colors.textSecondary,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .then(
                        if (isSelected) {
                            Modifier.background(tokens.colors.accent)
                        } else {
                            Modifier.border(1.dp, tokens.colors.borderSubtle, RoundedCornerShape(999.dp))
                        },
                    )
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelected(value) }
                    .heightIn(min = 32.dp)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
internal fun SetupToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String? = null,
) {
    val tokens = MaterialTheme.nuvio
    Row(
        // The whole row is the switch: easier to hit, and its title is what a screen reader calls it.
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            // Room for the remote's highlight, which is drawn around the row.
            .then(if (RemoteInput.isTelevision) Modifier.padding(horizontal = 12.dp, vertical = 8.dp) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textMuted,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.colors.onAccent,
                checkedTrackColor = tokens.colors.accent,
                uncheckedThumbColor = tokens.colors.textSecondary,
                uncheckedTrackColor = tokens.colors.overlayHover,
            ),
        )
    }
}

/**
 * The palettes this account can use, as colour swatches.
 *
 * ⚠ **The same list Settings offers, from [availableAppThemes].** Listing every [AppTheme] showed
 * supporter-only palettes (Gold, Jade, Rose Gold, Arctic Blue, Graphite) that
 * `ThemeSettingsRepository.setTheme` silently refuses without the entitlement, so tapping them did
 * nothing. Custom opens the same editor Settings does rather than applying unseen colours.
 *
 * The swatch is the palette's own accent read straight from [ThemeColors], so it cannot drift
 * from what tapping it produces - and tapping it recolours the whole wizard, band included,
 * because the wizard lives inside the app's real `NuvioTheme`.
 */
@Composable
internal fun SetupThemeGrid(
    selected: AppTheme,
    onSelected: (AppTheme) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val memberAccess by remember {
        MemberAccessRepository.ensureStarted()
        MemberAccessRepository.access
    }.collectAsStateWithLifecycle()
    val customColors by ThemeSettingsRepository.customThemeColors.collectAsStateWithLifecycle()
    var showCustomEditor by remember { mutableStateOf(false) }
    val themes = availableAppThemes(memberAccess.entitlements)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        themes.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { theme ->
                    val isSelected = theme == selected
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.colors.overlayHover)
                            .border(
                                width = if (isSelected) 1.5.dp else tokens.borders.hairline,
                                color = if (isSelected) tokens.colors.accent else tokens.colors.borderSubtle,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable {
                                if (theme == AppTheme.CUSTOM) showCustomEditor = true else onSelected(theme)
                            }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(ThemeColors.getColorPalette(theme, customColors).secondary),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = tokens.colors.onAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(theme.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) tokens.colors.textPrimary else tokens.colors.textMuted,
                            maxLines = 1,
                        )
                    }
                }
                // A short last row keeps its chips the same width as a full row's instead of
                // stretching them.
                repeat(4 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
    if (showCustomEditor) {
        CustomThemeEditor(
            initialColors = customColors,
            allowGradient = memberAccess.tier != null,
            onSave = ThemeSettingsRepository::setCustomTheme,
            onDismiss = { showCustomEditor = false },
        )
    }
}

// --- copy ---------------------------------------------------------------------------------

/** A page's heading. Sources and Done say where things stand, so theirs follow the state. */
@Composable
internal fun setupStepTitle(step: SetupStep, values: SetupPageValues, plan: SetupWizardPlan): String = stringResource(
    when (step) {
        SetupStep.WelcomeBack -> Res.string.setup_welcome_back_title
        SetupStep.Sources -> when (values.sources.mode) {
            SetupSourcesMode.Choice -> when {
                values.sourceReady -> Res.string.zsetup_sources_ready_title
                values.sourcesStatus == SetupSourcesStatus.NeedsAttention -> Res.string.zsetup_sources_broken_title
                else -> Res.string.zsetup_sources_title
            }
            SetupSourcesMode.Change -> Res.string.zsetup_sources_title
            SetupSourcesMode.TorBoxAccount -> Res.string.zsetup_sources_own_title
            SetupSourcesMode.SharedKey -> Res.string.zsetup_sources_shared_title
            SetupSourcesMode.NoTorBox -> Res.string.zsetup_sources_none_title
            SetupSourcesMode.Manual -> Res.string.zsetup_sources_other_title
        }
        SetupStep.PlaybackMode -> Res.string.zsetup_play_title
        SetupStep.PlaybackSetup -> Res.string.setup_playback_setup_title
        SetupStep.DownloadMode -> Res.string.zsetup_download_title
        SetupStep.DownloadSetup -> Res.string.download_setup_title
        SetupStep.Language -> Res.string.setup_language_title
        SetupStep.Social -> Res.string.zsetup_social_title
        SetupStep.Theme -> Res.string.setup_theme_title
        SetupStep.DeviceNavigation -> Res.string.setup_device_navigation_title
        SetupStep.DevicePlayer -> Res.string.setup_device_player_title
        SetupStep.DeviceNotifications -> Res.string.setup_device_notifications_title
        SetupStep.ThisComputer -> Res.string.advanced_setup_category_startup
        SetupStep.DeviceSubtitles -> Res.string.setup_device_subtitles_title
        SetupStep.Done ->
            if (plan.run == SetupWizardRun.Full && values.sourceMissing) Res.string.zsetup_done_missing_title else Res.string.zsetup_done_title
    },
)

/** The line under the heading, only where the heading does not say it all. */
@Composable
internal fun setupStepSubtitle(step: SetupStep, values: SetupPageValues, plan: SetupWizardPlan): String? = when (step) {
    SetupStep.WelcomeBack -> stringResource(Res.string.setup_welcome_back_subtitle)
    SetupStep.Sources -> when (values.sources.mode) {
        SetupSourcesMode.Choice -> when {
            values.sourceReady -> stringResource(Res.string.zsetup_sources_ready_body)
            values.sourcesStatus == SetupSourcesStatus.NeedsAttention -> stringResource(Res.string.zsetup_sources_broken_body)
            else -> stringResource(Res.string.zsetup_sources_body)
        }
        SetupSourcesMode.Change -> stringResource(Res.string.zsetup_sources_body)
        SetupSourcesMode.TorBoxAccount -> if (!values.isTelevision) {
            stringResource(Res.string.zsetup_sources_own_body)
        } else {
            // The address comes with the code; until then there is nothing to scan or to open.
            (values.sources.torBoxLink as? TorBoxLinkState.Waiting)?.let { stringResource(Res.string.zsetup_sources_own_body_tv, it.address) }
        }
        SetupSourcesMode.SharedKey -> stringResource(Res.string.zsetup_sources_shared_body)
        SetupSourcesMode.NoTorBox -> stringResource(Res.string.zsetup_sources_none_body)
        SetupSourcesMode.Manual -> stringResource(Res.string.zsetup_sources_other_body)
    }
    SetupStep.PlaybackSetup -> stringResource(
        when (playbackSetupVariant(values.playbackMode.name)) {
            PlaybackSetupVariant.AutomaticBand -> Res.string.setup_playback_setup_subtitle_instant
            else -> Res.string.setup_playback_setup_subtitle_streamlined
        },
    )
    // An upgrade opens on this page with nothing in front of it, so it says why it is here.
    SetupStep.DownloadMode ->
        if (plan.run == SetupWizardRun.Upgrade) stringResource(Res.string.download_mode_upgrade_subtitle) else null
    SetupStep.DownloadSetup -> stringResource(Res.string.download_setup_subtitle_device)
    SetupStep.Social -> stringResource(Res.string.zsetup_social_body)
    SetupStep.DeviceNavigation -> stringResource(
        when {
            isDesktop -> Res.string.setup_device_navigation_subtitle_desktop
            isIos -> Res.string.setup_device_navigation_subtitle_ios
            else -> Res.string.setup_device_navigation_subtitle_android
        },
    )
    SetupStep.DevicePlayer -> stringResource(Res.string.setup_device_player_subtitle)
    SetupStep.DeviceNotifications -> stringResource(
        if (isDesktop) Res.string.advanced_setup_panel_notifications_desktop else Res.string.advanced_setup_panel_notifications_mobile,
    )
    SetupStep.ThisComputer -> stringResource(Res.string.advanced_setup_panel_startup_subtitle)
    SetupStep.DeviceSubtitles -> stringResource(Res.string.setup_device_subtitles_subtitle)
    SetupStep.Done ->
        if (plan.run == SetupWizardRun.Full && values.sourceMissing) stringResource(Res.string.zsetup_done_missing_body) else null
    SetupStep.PlaybackMode, SetupStep.Language, SetupStep.Theme -> null
}
