package com.nuvio.app.features.report

import co.touchlab.kermit.Logger
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.build.AppVersionConfig
import com.nuvio.app.core.debug.isDebugBuild
import com.nuvio.app.core.network.NetworkStatusRepository
import com.nuvio.app.core.network.ZSupabaseConfig
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.debrid.DebridSettingsRepository
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.servers.ServerRepository
import com.nuvio.app.features.social.SocialRepository
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.watchparty.WatchPartyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.files.Path
import kotlin.io.encoding.Base64
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal enum class ReportOrigin(val key: String, val takesScreenshot: Boolean, val textRequired: Boolean) {
    Shake("shake", takesScreenshot = true, textRequired = true),
    Shortcut("shortcut", takesScreenshot = true, textRequired = true),
    Settings("settings", takesScreenshot = false, textRequired = true),
    PlaybackError("playback-error", takesScreenshot = true, textRequired = false),
    Crash("crash", takesScreenshot = false, textRequired = false),
}

internal enum class ReportStep { ShakePrompt, CrashPrompt, Form, WhatsSent, Log, Sent, Saved }

internal data class ReportUiState(
    val step: ReportStep? = null,
    val origin: ReportOrigin = ReportOrigin.Settings,
    val text: String = "",
    /** JPEG bytes. */
    val screenshot: ByteArray? = null,
    val sending: Boolean = false,
    val failed: Boolean = false,
    /** What "Read the log" shows: exactly what goes with the report. */
    val log: String? = null,
) {
    /** The form or one of its pages is open, rather than nothing or a small prompt. */
    val isOpen: Boolean get() = step != null && step != ReportStep.ShakePrompt && step != ReportStep.CrashPrompt
    val canSend: Boolean get() = !sending && (text.isNotBlank() || !origin.textRequired)
}

/** Only what each platform has to do itself. */
internal expect object ReportPlatform {
    /** The app as it looks now, JPEG and at most ~1280 px, or null. Never anything outside the app. */
    suspend fun screenshot(): ByteArray?
}

/**
 * "Report a problem": the form's state, what goes into a report, and getting it to us.
 *
 * Nothing leaves the device without a tap on Send. A report is stored before it is sent, so a lost
 * connection, a closed app or our own server being down only makes it late.
 */
internal object ProblemReports {
    private val log = Logger.withTag("ProblemReports")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sending = Mutex()

    private val _state = MutableStateFlow(ReportUiState())
    val state: StateFlow<ReportUiState> = _state.asStateFlow()

    private val _shakeEnabled = MutableStateFlow(true)
    val shakeEnabled: StateFlow<Boolean> = _shakeEnabled.asStateFlow()

    private var store: ReportStore? = null
    private var directory: String? = null
    private var device = ""
    private var about = ""
    private var crash = ""
    private var logs: Deferred<RecentLogText>? = null
    private var retrying: Job? = null

    private val app: String
        get() = "${AppVersionConfig.VERSION_NAME} (${AppVersionConfig.VERSION_CODE})" +
            if (isDebugBuild) " debug ${AppVersionConfig.DEBUG_BUILD}" else ""

    /**
     * Once, at startup, before anything worth logging. [platformCrash] is asked for a crash this app could not
     * note down itself: native code, or not answering.
     */
    fun start(directory: String, device: String, platformCrash: (ReportStore) -> String? = { null }) {
        if (store != null) return
        val opened = ReportStore(Path(directory))
        this.directory = directory
        this.device = device
        store = opened
        RecentLog.start(directory, "$app on $device")
        _shakeEnabled.value = opened.remembered(SHAKE_OFF) == null
        scope.launch {
            val noted = opened.remembered(CRASH)
            opened.remember(CRASH, null)
            crash = listOfNotNull(noted, runCatching { platformCrash(opened) }.getOrNull()).joinToString("\n\n")
            delay(CRASH_PROMPT_DELAY_MS)
            if (crash.isNotBlank()) _state.update { if (it.step == null) it.copy(step = ReportStep.CrashPrompt, origin = ReportOrigin.Crash) else it }
        }
        scope.launch {
            NetworkStatusRepository.uiState.map { it.isOnline }.distinctUntilChanged().filter { it }.collect {
                delay(QUIET_START_MS)
                sendWaiting()
                keepTrying()
            }
        }
    }

    /** From the crash handler, on whatever thread is dying: write, do nothing else. */
    fun noteCrash(error: Throwable) {
        runCatching {
            val lines = stackLines(error) + listOf("", "Just before:") + RecentLog.drainForCrash()
            store?.remember(CRASH, "${Clock.System.now()} $app\n" + lines.joinToString("\n"))
        }
    }

    /** The app outlived it. */
    fun forgetCrash() {
        store?.remember(CRASH, null)
    }

    fun shaken() {
        if (!_shakeEnabled.value || _state.value.step != null) return
        begin(ReportOrigin.Shake, ReportStep.ShakePrompt, "")
    }

    fun setShakeEnabled(enabled: Boolean) {
        _shakeEnabled.value = enabled
        store?.remember(SHAKE_OFF, if (enabled) null else "off")
    }

    fun open(origin: ReportOrigin, about: String = "") {
        if (_state.value.step != null) return
        begin(origin, ReportStep.Form, about)
    }

    private fun begin(origin: ReportOrigin, step: ReportStep, about: String) {
        this.about = about
        gatherLogs()
        scope.launch {
            // Before anything of ours is on screen.
            val picture = if (origin.takesScreenshot) withTimeoutOrNull(SCREENSHOT_MS) { runCatching { ReportPlatform.screenshot() }.getOrNull() } else null
            _state.update { if (it.step != null) it else ReportUiState(step = step, origin = origin, text = it.text, screenshot = picture) }
        }
    }

    /** From either prompt to the form. */
    fun writeReport() {
        if (_state.value.origin == ReportOrigin.Crash) {
            about = ""
            gatherLogs()
        }
        _state.update { it.copy(step = ReportStep.Form) }
    }

    fun setText(text: String) = _state.update { it.copy(text = text.take(MAX_TEXT), failed = false) }

    fun removeScreenshot() = _state.update { it.copy(screenshot = null) }

    fun showWhatsSent() = _state.update { it.copy(step = ReportStep.WhatsSent) }

    fun showLog() {
        _state.update { it.copy(step = ReportStep.Log) }
        scope.launch {
            val text = logs?.await() ?: return@launch
            val shown = listOf(crash, text.previous, text.current).filter { it.isNotBlank() }.joinToString("\n\n")
            _state.update { it.copy(log = shown) }
        }
    }

    /** The back button, Escape, the cross and a tap beside the form. What was typed is kept until it is sent. */
    fun back() {
        if (_state.value.sending) return
        when (_state.value.step) {
            ReportStep.Log -> _state.update { it.copy(step = ReportStep.WhatsSent) }
            ReportStep.WhatsSent -> _state.update { it.copy(step = ReportStep.Form) }
            else -> close()
        }
    }

    fun close() {
        if (_state.value.sending) return
        if (_state.value.origin == ReportOrigin.Crash) crash = ""
        logs = null
        _state.update { ReportUiState(text = it.text) }
    }

    fun send() {
        val draft = _state.value
        val store = store ?: return
        if (!draft.canSend) return
        _state.update { it.copy(sending = true, failed = false) }
        scope.launch {
            val outcome = runCatching {
                val report = build(draft)
                val stored = store.add(report)
                val delivery = withTimeoutOrNull(SEND_MS) { deliver(store, report.id, store.body(report.id)) } ?: ReportDelivery.Later
                when {
                    delivery == ReportDelivery.Sent -> ReportStep.Sent
                    delivery == ReportDelivery.Later && stored -> ReportStep.Saved
                    else -> null
                }
            }.onFailure { log.w(it) { "report could not be made" } }.getOrNull()
            _state.update {
                if (outcome == null) it.copy(sending = false, failed = true) else ReportUiState(step = outcome)
            }
            if (outcome != null) crash = ""
            if (outcome == ReportStep.Saved) keepTrying()
        }
    }

    private fun gatherLogs() {
        logs = scope.async {
            val text = RecentLog.read()
            val private = privateValues()
            crash = ReportCleaner.report(crash, private)
            RecentLogText(ReportCleaner.report(text.current, private), ReportCleaner.report(text.previous, private))
        }
    }

    private suspend fun build(draft: ReportUiState): ProblemReport {
        val store = checkNotNull(store)
        val private = privateValues()
        val text = logs?.await() ?: RecentLogText("", "")
        return ProblemReport(
            id = newId(),
            installId = store.remembered(INSTALL) ?: newId().also { store.remember(INSTALL, it) },
            createdAt = Clock.System.now().toString(),
            origin = draft.origin.key,
            // Written by the person: only what is certainly a key or a link goes, their words stay.
            text = ReportCleaner.report(draft.text.trim()),
            app = app,
            device = device,
            mode = PlayerSettingsRepository.uiState.value.playbackMode.name,
            about = ReportCleaner.report(about, private),
            crash = crash,
            log = text.current,
            previousLog = text.previous,
            screenshot = draft.screenshot?.let { Base64.encode(it) },
        )
    }

    /** With a connection it is our side that did not take it, and nothing would say when it is back. */
    private fun keepTrying() {
        if (retrying?.isActive == true) return
        retrying = scope.launch {
            for (minutes in listOf(1, 2, 5, 15, 30, 60)) {
                if (store?.waitingIds().isNullOrEmpty()) return@launch
                delay(minutes * 60_000L)
                sendWaiting()
            }
        }
    }

    private suspend fun sendWaiting() {
        val store = store ?: return
        for (id in store.waitingIds()) {
            if (_state.value.sending) return
            if (deliver(store, id, store.body(id)) == ReportDelivery.Later) return
        }
    }

    private suspend fun deliver(store: ReportStore, id: String, body: String?): ReportDelivery = sending.withLock {
        if (body == null) {
            store.remove(id)
            return ReportDelivery.Refused
        }
        val status = try {
            httpRequestRaw(
                method = "POST",
                url = "${ZSupabaseConfig.URL}/functions/v1/report-problem",
                headers = mapOf("apikey" to ZSupabaseConfig.PUBLISHABLE_KEY, "Content-Type" to "application/json"),
                body = body,
            ).status
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            null
        }
        deliveryFor(status).also {
            log.i { "report ${it.name.lowercase()} status=$status" }
            if (it != ReportDelivery.Later) store.remove(id)
        }
    }

    /** Everything on this device that must not be in a report and has no shape a pattern could know. */
    private fun privateValues(): Set<String> = buildSet {
        fun collect(block: () -> Unit) = runCatching(block)
        collect {
            (AuthRepository.state.value as? AuthState.Authenticated)?.let { auth ->
                auth.email?.let { add(it); add(it.substringBefore('@')) }
            }
        }
        collect { ProfileRepository.state.value.profiles.forEach { add(it.name) } }
        collect { DebridSettingsRepository.uiState.value.providerApiKeys.values.forEach { add(it) } }
        collect { AddonRepository.uiState.value.addons.forEach { addon -> addon.userSetName?.let { add(it) } } }
        collect { TraktAuthRepository.uiState.value.username?.let { add(it) } }
        collect { ServerRepository.uiState.value.connections.forEach { add(it.name); add(it.userName); add(it.address) } }
        collect {
            val social = SocialRepository.uiState.value
            (social.friends + listOfNotNull(social.me)).forEach { add(it.displayName); add(it.handle) }
        }
        collect {
            val party = WatchPartyRepository.uiState.value
            party.inviteCode?.let { add(it) }
            party.party?.members?.forEach { member -> member.profile?.let { add(it.displayName); it.handle?.let(::add) } }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun newId(): String = Uuid.random().toString()

    private const val SHAKE_OFF = "shake-off"
    private const val INSTALL = "install-id"
    private const val CRASH = "crash"
    private const val MAX_TEXT = 4_000
    private const val SCREENSHOT_MS = 1_500L
    private const val SEND_MS = 20_000L
    private const val QUIET_START_MS = 15_000L
    private const val CRASH_PROMPT_DELAY_MS = 4_000L
}
