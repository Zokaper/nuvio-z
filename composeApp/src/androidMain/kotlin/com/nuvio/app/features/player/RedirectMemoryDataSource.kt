package com.nuvio.app.features.player

import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import java.util.concurrent.ConcurrentHashMap

/**
 * Goes straight to the file once an addon's link has said where it is.
 *
 * Debrid addons hand out a link to themselves that redirects to the file. Starting an MKV opens it about three
 * times (header, index, first picture) and every seek opens it again, and each one asked the addon first:
 * 0.5 to 1.7 s a time, measured 2026-12-23.
 *
 * The memory belongs to one factory, so to one source in one player. When the remembered address refuses, as an
 * expired one does, the original link is asked again at once.
 */
@OptIn(UnstableApi::class)
internal class RedirectMemoryDataSourceFactory(
    private val upstream: DataSource.Factory,
) : DataSource.Factory {
    private val memory = RedirectMemory<Uri>()

    override fun createDataSource(): DataSource = RedirectMemoryDataSource(upstream.createDataSource(), memory)
}

@OptIn(UnstableApi::class)
private class RedirectMemoryDataSource(
    private val upstream: DataSource,
    private val memory: RedirectMemory<Uri>,
) : DataSource by upstream {
    override fun open(dataSpec: DataSpec): Long = memory.open(
        requested = dataSpec.uri,
        open = { uri -> upstream.open(if (uri == dataSpec.uri) dataSpec else dataSpec.withUri(uri)) },
        openedUri = { upstream.uri },
        isRefusal = { it is HttpDataSource.InvalidResponseCodeException },
        beforeRetry = {
            Log.i("NuvioPlayerDiag", "remembered address refused; asking the original link again")
            upstream.close()
        },
    )

    // Kotlin's `by` does not forward a Java default method.
    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders
}

/** Where each link really leads. */
internal class RedirectMemory<T : Any> {
    private val addresses = ConcurrentHashMap<T, T>()

    /**
     * Opens [requested], or the address it led to last time.
     *
     * Only a refusal is retried here. A lost connection would fail on the original too, and the player already
     * retries those; that retry asks the original, because the address is forgotten either way.
     */
    fun open(
        requested: T,
        open: (T) -> Long,
        openedUri: () -> T?,
        isRefusal: (Exception) -> Boolean,
        beforeRetry: () -> Unit,
    ): Long {
        addresses[requested]?.let { address ->
            try {
                return open(address)
            } catch (error: Exception) {
                addresses.remove(requested, address)
                if (!isRefusal(error)) throw error
                beforeRetry()
            }
        }
        val length = open(requested)
        // ⚠ Playlists and segments stay out: a live playlist may be sent somewhere new on every reload.
        if (length != C.LENGTH_UNSET.toLong() && length >= MIN_FILE_BYTES) {
            openedUri()?.takeIf { it != requested }?.let { addresses[requested] = it }
        }
        return length
    }

    private companion object {
        const val MIN_FILE_BYTES = 32L * 1024 * 1024
    }
}
