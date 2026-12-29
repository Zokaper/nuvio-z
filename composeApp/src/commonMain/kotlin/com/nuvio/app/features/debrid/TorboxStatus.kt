package com.nuvio.app.features.debrid

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.downloads.SourceFacts
import com.nuvio.app.features.downloads.SourceFactsExtractor
import com.nuvio.app.features.streams.StreamItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** What TorBox says about itself. [Unknown] when its status page did not answer. */
enum class TorboxState { Checking, Trouble, Fine, Unknown }

/**
 * TorBox's own status page, asked when a source of theirs would not play.
 *
 * The app never concludes by itself that TorBox is down: it repeats what TorBox reports, or only links to the page.
 */
internal object TorboxStatus {
    const val PAGE_URL = "https://status.torbox.app"
    private const val DATA_URL = "https://status.torbox.app/index.json"
    private const val PATIENCE_MS = 4_000L

    suspend fun ask(): TorboxState = try {
        withTimeoutOrNull(PATIENCE_MS) { read(httpGetText(DATA_URL)) } ?: TorboxState.Unknown
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        TorboxState.Unknown
    }

    fun read(payload: String): TorboxState = runCatching {
        val state = Json.parseToJsonElement(payload).jsonObject["data"]?.jsonObject
            ?.get("attributes")?.jsonObject?.get("aggregate_state")?.jsonPrimitive?.contentOrNull
        when (state) {
            "operational" -> TorboxState.Fine
            "degraded", "downtime", "maintenance" -> TorboxState.Trouble
            else -> TorboxState.Unknown
        }
    }.getOrDefault(TorboxState.Unknown)

    /** Whether TorBox serves this source. */
    fun serves(stream: StreamItem?, facts: SourceFacts? = stream?.let(SourceFactsExtractor::extract), url: String? = null): Boolean {
        val service = facts?.debridService?.trim()?.lowercase()
        if (service != null) return service == DebridProviders.TORBOX_ID || service == "tb"
        val host = (url ?: stream?.playableDirectUrl)?.substringAfter("://", "")?.substringBefore('/')?.lowercase().orEmpty()
        if ("torbox" in host || "tb-cdn" in host) return true
        return listOfNotNull(stream?.name, stream?.description).any(NAMED::containsMatchIn)
    }

    private val NAMED = Regex("""torbox|\[TB(?![a-z0-9])""", RegexOption.IGNORE_CASE)
}

/** Asked once each time a screen about a failed TorBox source comes up. */
@Composable
internal fun rememberTorboxState(asked: Boolean): TorboxState {
    val state by produceState(TorboxState.Checking, asked) {
        value = TorboxState.Checking
        if (asked) value = TorboxStatus.ask()
    }
    return state
}
