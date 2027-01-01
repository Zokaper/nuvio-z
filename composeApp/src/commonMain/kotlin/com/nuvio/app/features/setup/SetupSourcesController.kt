package com.nuvio.app.features.setup

import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.AddAddonResult
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.ManagedAddon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Which part of the Sources step is showing. Saved by name; carries nothing secret. */
internal enum class SetupSourcesMode {
    /** What is already set up, or the four ways in when nothing is. */
    Choice,

    /** The four ways in, for somebody whose source already works and who wants another. */
    Change,

    /** Their own TorBox account, approved with a code. */
    TorBoxAccount,

    /** On a TV: a code for whoever shares their TorBox, so nobody types a key with a remote. */
    SharedCode,

    /** A TorBox key somebody shares with them. */
    SharedKey,

    /** No TorBox yet: what to get, and where. */
    NoTorBox,

    /** An add-on address of their own. */
    Manual,
}

/**
 * Everything the Sources step draws.
 *
 * ⚠ [torBoxApiKey] is the only secret, and it is **never** in a saveable, a log, or [toString]. It is
 * blanked in the same state write that ends a setup attempt, success or failure.
 */
internal data class SetupSourcesState(
    val mode: SetupSourcesMode = SetupSourcesMode.Choice,
    val torBoxApiKey: String = "",
    val languages: SourceLanguages = SourceLanguages(),
    val busy: Boolean = false,
    val recommendedFailure: RecommendedSourceFailure? = null,
    val recommendedFailureDetail: String? = null,
    /** Set once sources were configured during this visit, by either path. */
    val configuredName: String? = null,
    val recovery: AioStreamsRecovery? = null,
    val manualUrl: String = "",
    val manualError: String? = null,
    /** Linking TorBox with a code; null while the key is typed instead. */
    val torBoxLink: TorBoxLinkState? = null,
) {
    override fun toString(): String =
        "SetupSourcesState(mode=$mode, torBoxApiKey=${if (torBoxApiKey.isEmpty()) "empty" else "redacted"}, " +
            "languages=$languages, busy=$busy, " +
            "failure=$recommendedFailure, configured=$configuredName, manualError=$manualError)"
}

/**
 * The Sources step's behaviour, outside Compose so every path is testable.
 *
 * ## Duplicate installs
 *
 * Three ways a second copy could appear, each closed here:
 *
 * 1. **A double press.** Both setup actions take [inFlight] with `tryLock`; the second press returns
 *    without doing anything, so there is never a second config created on AIOStreams.
 * 2. **Re-running the recommended setup** - to change a language or a key. The new config is
 *    installed first and only then are earlier Nuvio Z recommended installs from the same instance
 *    removed, so a failure never leaves the profile with no sources. Anyone else's addon, AIOStreams
 *    or not, is left alone: "use recommended instead" must not delete a setup the user built.
 * 3. **A URL that is already installed.** Answered from the installed list before calling the
 *    installer, which would otherwise report it as an error.
 */
internal class SetupSourcesController(
    private val createConfig: suspend (RecommendedSourceRequest) -> AioStreamsConfigResult =
        AioStreamsRecommendedSetup()::createConfig,
    private val install: suspend (String) -> AddAddonResult = AddonRepository::addAddon,
    private val remove: (String) -> Unit = AddonRepository::removeAddon,
    private val installedAddons: () -> List<ManagedAddon> = { AddonRepository.uiState.value.addons },
    /** Keeps the install's AIOStreams credentials, so template changes can reach it later. */
    private val rememberCredentials: (manifestUrl: String, AioStreamsRecovery) -> Unit = ::rememberAioStreamsCredentials,
    /** Changes the languages a source made here sorts by; false when that did not work. */
    private val changeLanguages: suspend (AioStreamsRecovery, from: SourceLanguages, to: SourceLanguages) -> Boolean =
        AioStreamsRecommendedSetup()::changeLanguages,
    private val instanceBaseUrl: String = AIOSTREAMS_INSTANCE_BASE_URL,
    private val linkApi: TorBoxLinkApi = TorBoxLinkApi(),
    initial: SetupSourcesState = SetupSourcesState(),
) {
    private val log = Logger.withTag("SetupSources")
    private val inFlight = Mutex()
    private val changing = Mutex()
    private val _state = MutableStateFlow(initial)
    val state: StateFlow<SetupSourcesState> = _state.asStateFlow()

    /** The source made during this visit and the languages it has. Never in [state]: it holds a password. */
    private var made: Pair<AioStreamsRecovery, SourceLanguages>? = null

    /** What a source set up from here on sorts by. The Language page comes later: see [applyLanguages]. */
    fun setLanguages(languages: SourceLanguages) = _state.update { it.copy(languages = languages) }

    /**
     * The Language page's answer, for the source this visit already made with the device's language.
     * The languages only sort its results, so a failure here is logged and costs nothing else. A source
     * from before this visit is left alone: its owner may have changed it on the AIOStreams website.
     */
    suspend fun applyLanguages(languages: SourceLanguages) = changing.withLock {
        setLanguages(languages)
        val (recovery, current) = made ?: return@withLock
        if (current == languages) return@withLock
        val changed = try {
            changeLanguages(recovery, current, languages)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            false
        }
        if (changed) made = recovery to languages
        log.i { if (changed) "Source languages updated" else "Source languages could not be updated" }
    }

    fun choose(mode: SetupSourcesMode) = _state.update { it.cleared(mode) }

    /** Back to the question, dropping anything typed. */
    fun backToChoice() = choose(SetupSourcesMode.Choice)

    private fun SetupSourcesState.cleared(mode: SetupSourcesMode) = copy(
        mode = mode,
        torBoxApiKey = "",
        recommendedFailure = null,
        recommendedFailureDetail = null,
        manualError = null,
        torBoxLink = null,
        // Choosing another source starts over; the one just set up stays installed until it is replaced.
        configuredName = configuredName.takeIf { mode == SetupSourcesMode.Choice },
    )

    /**
     * Links TorBox with a code and sets the sources up with the key that comes back. Runs for as long as
     * its caller does: leaving the page cancels it. A new code for every call.
     */
    suspend fun linkTorBoxAndSetUp() {
        _state.update { it.copy(recommendedFailure = null, recommendedFailureDetail = null) }
        val key = linkTorBox(linkApi) { link -> _state.update { it.copy(torBoxLink = link) } } ?: return
        _state.update { it.copy(torBoxApiKey = key) }
        setUpRecommended()
        // Approved but not set up: the code is spent, so the way on is a new one.
        if (_state.value.configuredName == null) _state.update { it.copy(torBoxLink = TorBoxLinkState.Used) }
    }

    fun setTorBoxApiKey(value: String) = _state.update {
        it.copy(torBoxApiKey = value, recommendedFailure = null, recommendedFailureDetail = null)
    }

    fun setManualUrl(value: String) = _state.update { it.copy(manualUrl = value, manualError = null) }

    /** The Sources page left the screen: nothing sensitive outlives it, and it opens on its start again. */
    fun leavePage() = _state.update { it.cleared(SetupSourcesMode.Choice).copy(recovery = null) }

    suspend fun setUpRecommended() {
        if (!inFlight.tryLock()) return
        try {
            val snapshot = _state.value
            // ⚠ Read once and blanked in the very next write, before any network call, so the key
            // is not sitting in observable UI state for the length of a slow AIOStreams validation.
            val key = TorBoxApiKey(snapshot.torBoxApiKey)
            _state.update {
                it.copy(torBoxApiKey = "", busy = true, recommendedFailure = null, recommendedFailureDetail = null)
            }

            val request = RecommendedSourceRequest(
                torBoxApiKey = key,
                sourceLanguage = aioStreamsLanguageForCode(snapshot.languages.audio) ?: "English",
                subtitleLanguage = aioStreamsLanguageForCode(snapshot.languages.subtitles) ?: "English",
            )
            val result = try {
                createConfig(request)
            } catch (error: CancellationException) {
                _state.update { it.copy(busy = false) }
                throw error
            } catch (_: Throwable) {
                // Deliberately not logged or shown: an unexpected exception's message is not ours to
                // vouch for, and this one was thrown while the key was in hand.
                AioStreamsConfigResult.Failed(RecommendedSourceFailure.InstanceUnavailable)
            }
            when (val created = result) {
                is AioStreamsConfigResult.Failed -> {
                    log.i { "Recommended source setup failed: ${created.reason}" }
                    fail(created.reason, created.detail)
                }
                is AioStreamsConfigResult.Created -> {
                    val previous = previousRecommendedInstalls(except = created.manifestUrl)
                    val installed = installOnce(created.manifestUrl)
                    if (installed is SetupSourceInstallResult.Failed) {
                        log.i { "Recommended source install failed" }
                        fail(RecommendedSourceFailure.InstallFailed, redactSetupError(installed.message))
                        return
                    }
                    previous.forEach(remove)
                    rememberCredentials(created.manifestUrl, created.recovery)
                    made = created.recovery to snapshot.languages
                    val name = (installed as SetupSourceInstallResult.Installed).addonName
                    _state.update {
                        it.copy(mode = SetupSourcesMode.Choice, busy = false, configuredName = name, recovery = created.recovery)
                    }
                }
            }
        } finally {
            inFlight.unlock()
        }
    }

    /** [noStreamsMessage] (with the add-on's name in it) is for one that installs but plays nothing. */
    suspend fun installManual(emptyUrlMessage: String, noStreamsMessage: String = "") {
        if (!inFlight.tryLock()) return
        try {
            val url = _state.value.manualUrl
            _state.update { it.copy(busy = true, manualError = null) }
            when (val result = installOnce(url, emptyUrlMessage)) {
                is SetupSourceInstallResult.Installed -> {
                    val addon = installedAddons().firstOrNull { it.displayTitle == result.addonName }?.setupFacts()
                    _state.update {
                        if (addon != null && addon.loaded && !addon.providesStreams) {
                            it.copy(busy = false, manualUrl = "", manualError = noStreamsMessage.replace("%1\$s", result.addonName))
                        } else {
                            it.copy(
                                mode = SetupSourcesMode.Choice,
                                busy = false,
                                manualUrl = "",
                                configuredName = result.addonName,
                                // The source this visit made before it, if any, is no longer the one shown.
                                recovery = null,
                            )
                        }
                    }
                }
                is SetupSourceInstallResult.Failed -> _state.update {
                    it.copy(busy = false, manualError = result.message)
                }
            }
        } finally {
            inFlight.unlock()
        }
    }

    private fun fail(reason: RecommendedSourceFailure, detail: String?) = _state.update {
        it.copy(torBoxApiKey = "", busy = false, recommendedFailure = reason, recommendedFailureDetail = detail)
    }

    private suspend fun installOnce(url: String, emptyUrlMessage: String = ""): SetupSourceInstallResult {
        installedAddons().firstOrNull { it.manifestUrl.equals(url.trim(), ignoreCase = false) }?.let { existing ->
            return SetupSourceInstallResult.Installed(existing.displayTitle)
        }
        return installSetupSource(url, emptyUrlMessage, install)
    }

    private fun previousRecommendedInstalls(except: String): List<String> {
        val prefix = instanceBaseUrl.trimEnd('/') + "/stremio/"
        return installedAddons()
            .filter { addon ->
                addon.manifestUrl != except &&
                    addon.manifestUrl.startsWith(prefix) &&
                    addon.manifest?.name in NUVIO_Z_RECOMMENDED_ADDON_NAMES
            }
            .map(ManagedAddon::manifestUrl)
    }
}
