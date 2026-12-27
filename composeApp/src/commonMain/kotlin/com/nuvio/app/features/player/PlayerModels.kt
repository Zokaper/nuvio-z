package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.player_ios_hardware_decoder_off
import nuvio.composeapp.generated.resources.player_android_libmpv_output_gpu_desc
import nuvio.composeapp.generated.resources.player_android_libmpv_output_gpu_next_desc
import nuvio.composeapp.generated.resources.player_ios_preset_compatibility_desc
import nuvio.composeapp.generated.resources.player_ios_preset_compatibility_label
import nuvio.composeapp.generated.resources.player_ios_preset_custom_desc
import nuvio.composeapp.generated.resources.player_ios_preset_custom_label
import nuvio.composeapp.generated.resources.player_ios_preset_native_edr_desc
import nuvio.composeapp.generated.resources.player_ios_preset_native_edr_label
import nuvio.composeapp.generated.resources.player_ios_preset_sdr_tone_mapped_desc
import nuvio.composeapp.generated.resources.player_ios_preset_sdr_tone_mapped_label
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

data class PlayerLaunch(
    val profileId: Int,
    val title: String,
    val sourceUrl: String,
    val sourceAudioUrl: String? = null,
    val sourceHeaders: Map<String, String> = emptyMap(),
    val sourceResponseHeaders: Map<String, String> = emptyMap(),
    val externalSubtitles: List<com.nuvio.app.features.streams.StreamSubtitle> = emptyList(),
    val streamType: String? = null,
    val logo: String? = null,
    val poster: String? = null,
    val background: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val episodeThumbnail: String? = null,
    val streamTitle: String,
    val streamSubtitle: String? = null,
    val bingeGroup: String? = null,
    val pauseDescription: String? = null,
    val providerName: String,
    val providerAddonId: String? = null,
    val contentType: String? = null,
    val videoId: String? = null,
    val parentMetaId: String,
    val parentMetaType: String,
    val torrentInfoHash: String? = null,
    val torrentFileIdx: Int? = null,
    val torrentFilename: String? = null,
    val torrentTrackers: List<String> = emptyList(),
    val initialPositionMs: Long = 0L,
    val initialProgressFraction: Float? = null,
    val contentLanguage: String? = null,
    /**
     * Whether a ranked list of alternatives is standing behind this source.
     *
     * Instant and Streamlined both seed `StreamsRepository`'s auto-play chain before handing
     * off, so a source that refuses to resolve - or opens and dies a second later - can be
     * stepped past rather than surfaced as a dead end. Classic and every manual path leave
     * this false: there the user chose the source and picking a different one for them would
     * be a surprise, not a recovery.
     */
    val autoPickedWithFailureChain: Boolean = false,
    /**
     * The structured facts for this source, so the player's loading screen can name it.
     *
     * The route already parsed these to rank the candidate; carrying them across means the
     * band the user is reading does not change its mind about the file at the route change.
     */
    val sourceFacts: com.nuvio.app.features.downloads.SourceFacts? = null,
    /** Z: opened in place of the party host's release, which would not play. The party keeps this member on it. */
    val partyStandIn: Boolean = false,
    /** The route's attempt counter, so "attempt 2 of 3" survives the hand-off. */
    val playbackAttempt: Int = 1,
    /**
     * What the catalogue says this should run for, so the player can tell a feature from a
     * provider's two-minute "being prepared" slate.
     *
     * Already known at the route as `StreamRoute.runtimeMinutes` and already used there to size
     * a download; it simply never crossed the hand-off. Null on the paths that have no metadata -
     * Continue Watching without a fetched meta, most notably - and a null disables the check
     * rather than guessing. See `PlaybackDurationPlausibility`.
     */
    val expectedRuntimeMinutes: Int? = null,
    /** Credential-free identity captured before any local debrid resolution. */
    val partySourceDescriptor: com.nuvio.app.features.watchparty.PartySourceDescriptorV2? = null,
    val subtitleExtras: SubtitleRequestExtras? = null,
    val sourceFilename: String? = null,
    val stream: com.nuvio.app.features.streams.StreamItem? = null,
    /** The source was taken from the reuse-last-link cache, not picked fresh from add-ons. */
    val sourceFromLinkCache: Boolean = false,
    /** The source was picked by auto source selection (or reused from the link cache). */
    val sourceAutoSelected: Boolean = false,
)

object PlayerLaunchStore {
    /**
     * Hard cap on the launches kept in memory. A launch carries the whole playback payload
     * (headers, subtitles, stream metadata), so only the most recent ones are retained.
     */
    private const val MAX_LAUNCHES = 8

    /**
     * How long a launch stays readable after the player screen went away. A configuration
     * change disposes and recreates the composition and the player re-reads its launch from
     * the store, so the payload has to outlive the disposal by a small margin.
     */
    private const val EXITED_LAUNCH_GRACE_MS = 30_000L

    private val exitClock = TimeSource.Monotonic

    private var nextLaunchId = 1L
    private val launches = mutableMapOf<Long, LaunchEntry>()

    private data class LaunchEntry(
        val launch: PlayerLaunch,
        /** Set once the player screen for this launch is gone. */
        val exitedAt: TimeMark? = null,
    )

    fun put(launch: PlayerLaunch): Long {
        val launchId = nextLaunchId++
        launches[launchId] = LaunchEntry(launch)
        prune()
        return launchId
    }

    fun get(launchId: Long): PlayerLaunch? {
        prune()
        val entry = launches[launchId] ?: return null
        if (entry.exitedAt != null) {
            // The player came back (configuration change): reclaim the launch.
            launches[launchId] = entry.copy(exitedAt = null)
        }
        return entry.launch
    }

    fun update(launchId: Long, transform: (PlayerLaunch) -> PlayerLaunch) {
        val entry = launches[launchId] ?: return
        launches[launchId] = entry.copy(launch = transform(entry.launch))
    }

    fun remove(launchId: Long) {
        launches.remove(launchId)
    }

    fun clear() {
        nextLaunchId = 1L
        launches.clear()
    }

    /**
     * Called when the player screen goes away: the launch is dropped as soon as the restore
     * window expires, so leaving the player does not keep the payload alive for the session.
     */
    fun markExited(launchId: Long) {
        val entry = launches[launchId] ?: return
        launches[launchId] = entry.copy(exitedAt = exitClock.markNow())
    }

    /** Number of launches currently held by the store. */
    internal val size: Int get() = launches.size

    private fun prune() {
        val expired = launches.entries
            .filter { (_, entry) ->
                val exitedAt = entry.exitedAt
                exitedAt != null && exitedAt.elapsedNow() >= EXITED_LAUNCH_GRACE_MS.milliseconds
            }
            .map { it.key }
        expired.forEach { launches.remove(it) }

        while (launches.size > MAX_LAUNCHES) {
            // Prefer dropping launches whose player already exited, oldest first.
            val victim = launches.entries
                .filter { it.value.exitedAt != null }
                .minByOrNull { it.key }
                ?: launches.entries.minByOrNull { it.key }
                ?: break
            launches.remove(victim.key)
        }
    }
}

data class PartyPlayerLaunchKey(
    val partyId: String,
    val contentGeneration: Int,
    val sourceGeneration: Int,
    val descriptor: com.nuvio.app.features.watchparty.PartySourceDescriptorV2,
)

enum class PlayerResizeMode {
    Fit,
    Fill,
    Zoom,
    Stretch,
}

enum class AndroidPlaybackEngine(
    val label: String,
) {
    Auto("Auto"),
    ExoPlayer("ExoPlayer"),
    Libmpv("libmpv"),
}

enum class AndroidLibmpvVideoOutput(
    val mpvValue: String,
    val label: String,
    val description: String,
) {
    GpuNext(
        mpvValue = "gpu-next",
        label = "GPU next",
        description = "Modern libmpv renderer with higher quality processing.",
    ),
    Gpu(
        mpvValue = "gpu",
        label = "GPU",
        description = "Compatibility renderer for devices that have issues with GPU next.",
    ),
}

enum class IosVideoOutputPreset(
    val label: String,
    val description: String,
) {
    NativeEdr(
        label = "Native EDR",
        description = "Best for HDR-capable iPhones and iPads.",
    ),
    SdrToneMapped(
        label = "SDR tone mapped",
        description = "More predictable whites and blacks on SDR-style output.",
    ),
    Compatibility(
        label = "Compatibility",
        description = "Closest to the older iOS MPV behavior.",
    ),
    Custom(
        label = "Custom",
        description = "Use your advanced values below.",
    ),
}

enum class IosToneMappingMode(
    val mpvValue: String,
    val label: String,
) {
    Auto("auto", "Auto"),
    Bt2390("bt.2390", "BT.2390"),
    Mobius("mobius", "Mobius"),
    Reinhard("reinhard", "Reinhard"),
    Hable("hable", "Hable"),
    Gamma("gamma", "Gamma"),
    Clip("clip", "Clip"),
}

enum class IosTargetPrimaries(
    val mpvValue: String,
    val label: String,
) {
    Auto("auto", "Auto"),
    Bt709("bt.709", "BT.709"),
    DisplayP3("display-p3", "Display P3"),
    Bt2020("bt.2020", "BT.2020"),
}

enum class IosTargetTransfer(
    val mpvValue: String,
    val label: String,
) {
    Auto("auto", "Auto"),
    Srgb("srgb", "sRGB"),
    Bt1886("bt.1886", "BT.1886"),
    Gamma22("gamma2.2", "Gamma 2.2"),
    Gamma24("gamma2.4", "Gamma 2.4"),
    Pq("pq", "PQ"),
    Hlg("hlg", "HLG"),
}

enum class IosHardwareDecoderMode(
    val mpvValue: String,
    val label: String,
) {
    Auto("auto", "Auto"),
    VideoToolbox("videotoolbox", "VideoToolbox"),
    Off("no", "Off"),
}

enum class IosAudioOutputMode(
    val mpvValue: String,
    val label: String,
) {
    Auto("audiounit", "Auto"),
    AvFoundation("avfoundation", "AVFoundation"),
    AudioUnit("audiounit", "AudioUnit");

    companion object {
        val selectableEntries: List<IosAudioOutputMode> = listOf(Auto, AudioUnit)

        fun fromStoredName(name: String?): IosAudioOutputMode =
            name
                ?.let { runCatching { valueOf(it) }.getOrNull() }
                ?.takeUnless { it == AvFoundation }
                ?: Auto
    }
}

@Composable
fun AndroidLibmpvVideoOutput.localizedDescription(): String = when (this) {
    AndroidLibmpvVideoOutput.GpuNext -> stringResource(Res.string.player_android_libmpv_output_gpu_next_desc)
    AndroidLibmpvVideoOutput.Gpu -> stringResource(Res.string.player_android_libmpv_output_gpu_desc)
}

@Composable
fun IosVideoOutputPreset.localizedLabel(): String = when (this) {
    IosVideoOutputPreset.NativeEdr -> stringResource(Res.string.player_ios_preset_native_edr_label)
    IosVideoOutputPreset.SdrToneMapped -> stringResource(Res.string.player_ios_preset_sdr_tone_mapped_label)
    IosVideoOutputPreset.Compatibility -> stringResource(Res.string.player_ios_preset_compatibility_label)
    IosVideoOutputPreset.Custom -> stringResource(Res.string.player_ios_preset_custom_label)
}

@Composable
fun IosVideoOutputPreset.localizedDescription(): String = when (this) {
    IosVideoOutputPreset.NativeEdr -> stringResource(Res.string.player_ios_preset_native_edr_desc)
    IosVideoOutputPreset.SdrToneMapped -> stringResource(Res.string.player_ios_preset_sdr_tone_mapped_desc)
    IosVideoOutputPreset.Compatibility -> stringResource(Res.string.player_ios_preset_compatibility_desc)
    IosVideoOutputPreset.Custom -> stringResource(Res.string.player_ios_preset_custom_desc)
}

@Composable
fun IosHardwareDecoderMode.localizedLabel(): String = when (this) {
    IosHardwareDecoderMode.Off -> stringResource(Res.string.player_ios_hardware_decoder_off)
    else -> label
}

/**
 * What the playback engine itself says about its ability to present media right now.
 *
 * Distinct from [PlayerPlaybackSnapshot.isLoading], which is a *UI* verdict blended with intent, and
 * from buffer occupancy, which is a guess about the engine made from outside it. Watch Together
 * needs the engine's own answer: ExoPlayer will not leave `STATE_BUFFERING` until its own rebuffer
 * condition is satisfied - configured here at five seconds, not the one second a buffered-ahead
 * heuristic used to accept - and libmpv will not leave `paused-for-cache` until its cache says so.
 */
enum class PlayerEngineReadiness {
    /**
     * The engine cannot answer, so callers fall back to buffer occupancy.
     *
     * The default, and the honest reading for any engine whose snapshot path has not been taught to
     * report this.
     */
    Unknown,

    /**
     * There is nothing to be ready for: idle, released, or a source that has not become usable yet.
     *
     * Never starvation. A client that has not started is the start gate's business, not the stall
     * guard's.
     */
    NoSource,

    /** The engine says it cannot present media now, whatever it has been told to do. */
    Buffering,

    /** The engine says it can present media now, whatever it has been told to do. */
    Ready,
}
internal data class PlaybackKey(
    val sourceIdentity: String,
    val videoId: String?,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val playbackEngine: AndroidPlaybackEngine? = null,
)

data class PlayerPlaybackSnapshot(
    val isLoading: Boolean = true,
    /** The engine is still opening the source and has not read its tracks yet. */
    val isOpening: Boolean = isLoading,
    val isPlaying: Boolean = false,
    val isEnded: Boolean = false,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    /** Concrete engine producing this snapshot; especially important for buffer diagnostics. */
    val engineName: String = "Unknown",
    /**
     * The engine's own readiness, which is what Watch Together's starvation signal is built on.
     *
     * [PlayerEngineReadiness.Unknown] by default: an engine that has not been taught to answer
     * leaves the buffered-ahead fallback in place rather than silently reading as ready.
     */
    val engineReadiness: PlayerEngineReadiness = PlayerEngineReadiness.Unknown,
)

data class PlayerNowPlayingInfo(
    val title: String,
    val subtitle: String? = null,
    val artworkUrl: String? = null,
)
