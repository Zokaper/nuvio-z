@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.nuvio.app.features.tv

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.net.Uri
import android.util.Log
import android.view.Display
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ForwardingTrackOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SniffFailure
import androidx.media3.extractor.TrackOutput
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.features.player.RewrappableExtractor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.lang.ref.WeakReference

/** Nuvio Z: the Android half of [TvFrameRate]. */
internal object TvFrameRateSwitch {
    private const val TAG = "TvFrameRate"
    private const val PREFS = "nuvio_tv_display"
    private const val KEY = "match_frame_rate"
    private const val CHANGE_MS = 3_000L

    /** The TV is black for a moment after the box says it is done. */
    private const val SETTLE_MS = 900L
    private var changed: WeakReference<Activity>? = null

    /** What the film on screen has, while the TV follows it. */
    private var following: Float? = null

    fun start(base: Context) {
        // The activity itself is not ready yet, and its display cannot be asked for.
        val context = base.applicationContext ?: return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        TvFrameRate.enabled = prefs.getBoolean(KEY, false)
        TvFrameRate.save = { on -> prefs.edit().putBoolean(KEY, on).apply() }
        TvFrameRate.release = ::release
        val displays = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = displays.getDisplay(Display.DEFAULT_DISPLAY)
        displays.registerDisplayListener(object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                // The TV went its own way, so pictures must not be timed for what it showed before.
                val rate = displays.getDisplay(displayId)?.mode?.refreshRate ?: return
                if (displayId == Display.DEFAULT_DISPLAY && TvPace.current?.fits(rate) == false) TvPace.current = null
            }
        }, null)
        TvFrameRate.available = display != null && display.sameSize().map { it.refreshRate }.distinct().size > 1
    }

    val wanted: Boolean get() = RemoteInput.isTelevision && TvFrameRate.enabled

    /** Returns once the TV shows it, or cannot. */
    suspend fun match(activity: Activity?, film: Float) {
        val window = activity?.window ?: return
        val display = window.decorView.display ?: return
        val modes = display.sameSize()
        val now = display.mode
        val best = TvFrameRate.best(film, modes.map { it.refreshRate }, now.refreshRate)
        Log.i(TAG, "film=$film now=${now.refreshRate} best=$best")
        val mode = modes.firstOrNull { it.refreshRate == best } ?: return
        following = film
        changed = WeakReference(activity)
        if (window.attributes.preferredDisplayModeId != mode.modeId) {
            window.attributes = window.attributes.apply { preferredDisplayModeId = mode.modeId }
        }
        if (now.modeId == mode.modeId) {
            TvPace.current = TvPace.of(film, now.refreshRate)
            return
        }
        var waited = 0L
        while (display.mode.modeId != mode.modeId && waited < CHANGE_MS) {
            delay(50)
            waited += 50
        }
        Log.i(TAG, "now=${display.mode.refreshRate} after=${waited}ms")
        if (display.mode.modeId != mode.modeId) return
        TvPace.current = TvPace.of(film, mode.refreshRate)
        delay(SETTLE_MS)
    }

    /** Finds out how many pictures a second the film has, and has the TV ready for it before it starts. */
    suspend fun beforeStart(activity: Activity?, film: StateFlow<Float?>, player: () -> ExoPlayer) {
        TvPace.current = null
        following = null
        var readyMs = 0L
        while (film.value == null && player().playerError == null && readyMs < CHANGE_MS) {
            delay(50)
            if (player().playbackState == Player.STATE_READY) {
                // A stream in pieces is not read by our own reader, but says it itself.
                player().videoFormat?.frameRate?.let(TvFrameRate::filmRate)?.let { return match(activity, it) }
                readyMs += 50
            }
        }
        film.value?.let { match(activity, it) } ?: Log.i(TAG, "the film does not say")
    }

    /** The box numbers its screen modes anew when it wakes, so the one asked for is gone and the TV shows its usual one. */
    suspend fun matchAgain() {
        match(changed?.get(), following ?: return)
    }

    private fun release() {
        TvPace.current = null
        following = null
        val window = changed?.get()?.window ?: return
        changed = null
        window.attributes = window.attributes.apply { preferredDisplayModeId = 0 }
    }

    private fun Display.sameSize(): List<Display.Mode> {
        val now = mode
        return supportedModes.filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
    }
}

/** Reads how many pictures a second a film has from the times in the file, before it plays. */
internal class FilmRateExtractorsFactory(
    private val delegate: ExtractorsFactory,
    private val onRate: (Float) -> Unit,
) : ExtractorsFactory {
    override fun createExtractors(): Array<Extractor> = wrap(delegate.createExtractors())

    override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
        wrap(delegate.createExtractors(uri, responseHeaders))

    private fun wrap(extractors: Array<Extractor>): Array<Extractor> {
        val meter = FilmRateMeter(onRate)
        return Array(extractors.size) { FilmRateExtractor(extractors[it], meter) }
    }
}

private class FilmRateMeter(private val onRate: (Float) -> Unit) {
    private val times = LongArray(TvFrameRate.MEASURED)
    private var count = 0
    private var done = false
    var track: Int? = null

    fun add(timeUs: Long) {
        if (done || timeUs == C.TIME_UNSET || count == times.size) return
        times[count++] = timeUs
        if (count == times.size) TvFrameRate.measure(times, count)?.let(::found)
    }

    fun format(format: Format) {
        if (!done && format.frameRate > 10f) TvFrameRate.filmRate(format.frameRate)?.let(::found)
    }

    /** What follows comes from another place in the film. */
    fun restart() {
        count = 0
    }

    private fun found(rate: Float) {
        done = true
        onRate(rate)
    }
}

private class FilmRateExtractor(private val delegate: Extractor, private val meter: FilmRateMeter) : RewrappableExtractor {
    override val wrappedExtractor: Extractor get() = delegate
    override fun rewrap(inner: Extractor): Extractor = FilmRateExtractor(inner, meter)
    override fun sniff(input: ExtractorInput) = delegate.sniff(input)
    override fun getSniffFailureDetails(): List<SniffFailure> = delegate.getSniffFailureDetails()
    override fun init(output: ExtractorOutput) = delegate.init(FilmRateOutput(output, meter))
    override fun read(input: ExtractorInput, seekPosition: PositionHolder) = delegate.read(input, seekPosition)
    override fun seek(position: Long, timeUs: Long) {
        meter.restart()
        delegate.seek(position, timeUs)
    }
    override fun release() = delegate.release()
    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation
}

private class FilmRateOutput(private val delegate: ExtractorOutput, private val meter: FilmRateMeter) : ExtractorOutput {
    override fun track(id: Int, type: Int): TrackOutput {
        val output = delegate.track(id, type)
        if (type != C.TRACK_TYPE_VIDEO || meter.track.let { it != null && it != id }) return output
        meter.track = id
        return object : ForwardingTrackOutput(output) {
            override fun format(format: Format) {
                meter.format(format)
                super.format(format)
            }

            override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
                meter.add(timeUs)
                super.sampleMetadata(timeUs, flags, size, offset, cryptoData)
            }
        }
    }

    override fun endTracks() = delegate.endTracks()
    override fun seekMap(seekMap: SeekMap) = delegate.seekMap(seekMap)
}
