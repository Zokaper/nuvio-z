package com.nuvio.app.features.watching

import android.app.Application
import android.content.Context
import com.nuvio.app.core.sync.SyncAccount
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.player.PlayerPlaybackSnapshot
import com.nuvio.app.features.tracking.WatchProgressSource
import com.nuvio.app.features.watched.WatchedItem
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watched.WatchedStorage
import com.nuvio.app.features.watching.sync.ProgressDeltaEvent
import com.nuvio.app.features.watching.sync.ProgressSyncAdapter
import com.nuvio.app.features.watching.sync.ProgressSyncRecord
import com.nuvio.app.features.watching.sync.WatchedDeltaEvent
import com.nuvio.app.features.watching.sync.WatchedSyncAdapter
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.features.watchprogress.WatchProgressPlaybackSession
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.features.watchprogress.WatchProgressStorage
import com.nuvio.app.features.watchprogress.resolvedProgressKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What was watched, or removed, while the server could not be reached has to reach it later. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class UnsentWatchChangesTest {
    private val progress = FakeProgressServer()
    private val watched = FakeWatchedServer()
    private val realProgress = WatchProgressRepository.syncAdapter
    private val realWatched = WatchedRepository.syncAdapter
    private val realSignedIn = SyncAccount.isSignedIn
    private val profile get() = ProfileRepository.activeProfileId

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        WatchProgressStorage.initialize(context)
        WatchedStorage.initialize(context)
        clear()
        SyncAccount.isSignedIn = { true }
        WatchProgressRepository.syncAdapter = progress
        WatchedRepository.syncAdapter = watched
    }

    @After
    fun tearDown() {
        clear()
        SyncAccount.isSignedIn = realSignedIn
        WatchProgressRepository.syncAdapter = realProgress
        WatchedRepository.syncAdapter = realWatched
    }

    private fun clear() {
        WatchProgressRepository.clearLocalState()
        WatchedRepository.clearLocalState()
        listOf("nuvio_watch_progress", "nuvio_watched").forEach { name ->
            RuntimeEnvironment.getApplication().getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    private suspend fun sync(force: Boolean = false) {
        WatchProgressRepository.refreshForSource(profile, WatchProgressSource.NUVIO_SYNC, sourceChanged = false, force = force)
        WatchedRepository.refreshForSource(profile, WatchProgressSource.NUVIO_SYNC, forceSnapshot = force)
    }

    /** What closing and reopening the app does to the two stores. */
    private fun restart() {
        WatchProgressRepository.clearLocalState()
        WatchedRepository.clearLocalState()
    }

    private suspend fun eventually(message: String, check: () -> Boolean) {
        val met = withTimeoutOrNull(3_000) { while (!check()) delay(10); true }
        assertTrue(met == true, message)
    }

    private suspend fun watchPart(episode: Int, positionMs: Long = 600_000L) {
        val attempts = progress.attempts.get()
        WatchProgressRepository.flushPlaybackProgress(
            session = WatchProgressPlaybackSession(
                profileId = profile, contentType = "series", parentMetaId = "tt1", parentMetaType = "series",
                videoId = "tt1:1:$episode", title = "Show", seasonNumber = 1, episodeNumber = episode,
            ),
            snapshot = PlayerPlaybackSnapshot(positionMs = positionMs, durationMs = 2_400_000L, isLoading = false),
        )
        eventually("nothing was sent") { progress.attempts.get() > attempts }
    }

    private fun episode(number: Int) = WatchedItem(
        id = "tt1", type = "series", name = "Show", season = 1, episode = number, markedAtEpochMs = 1L,
    )

    @Test
    fun progressMadeOfflineIsSentByTheNextSync() = runBlocking {
        sync()
        progress.offline = true
        watchPart(3)
        assertTrue(progress.records.isEmpty())

        restart()
        progress.offline = false
        sync()

        eventually("the server never got it") { progress.records.values.any { it.episode == 3 && it.position == 600_000L } }
    }

    @Test
    fun aTitleRemovedOfflineStaysRemovedAndIsRemovedFromTheServer() = runBlocking {
        sync()
        watchPart(3)
        eventually("not on the server") { progress.records.size == 1 }

        progress.offline = true
        val attempts = progress.attempts.get()
        WatchProgressRepository.removeProgress("tt1")
        eventually("no removal was tried") { progress.attempts.get() > attempts }

        restart()
        progress.offline = false
        sync(force = true)

        assertNull(WatchProgressRepository.progressForVideo("tt1:1:3"))
        eventually("still on the server") { progress.records.isEmpty() }
    }

    /** The store is reopened before the write has finished, as when the profile is changed right after removing something. */
    @Test
    fun aRemovalStillBeingWrittenSurvivesReopeningTheStore() = runBlocking {
        repeat(20) { round ->
            sync()
            watchPart(3)
            eventually("not on the server") { progress.records.size == 1 }
            progress.offline = true
            WatchProgressRepository.removeProgress("tt1")

            restart()
            progress.offline = false
            sync(force = true)

            assertNull(WatchProgressRepository.progressForVideo("tt1:1:3"), "came back in round $round")
            eventually("still on the server in round $round") { progress.records.isEmpty() }
        }
    }

    @Test
    fun watchingItAgainElsewhereBeatsARemovalMadeOffline() = runBlocking {
        sync()
        watchPart(3)
        eventually("not on the server") { progress.records.size == 1 }
        progress.offline = true
        val attempts = progress.attempts.get()
        WatchProgressRepository.removeProgress("tt1")
        eventually("no removal was tried") { progress.attempts.get() > attempts }

        progress.offline = false
        val (key, record) = progress.records.entries.single()
        progress.records[key] = record.copy(position = 900_000L, lastWatched = System.currentTimeMillis() + 60_000L)
        sync(force = true)
        delay(200)

        assertEquals(900_000L, assertNotNull(WatchProgressRepository.progressForVideo("tt1:1:3")).lastPositionMs)
        assertEquals(1, progress.records.size)
    }

    @Test
    fun watchedMarksMadeOfflineAreSentByTheNextSync() = runBlocking {
        sync()
        watched.offline = true
        val attempts = watched.attempts.get()
        WatchedRepository.markWatched(episode(4))
        eventually("no mark was tried") { watched.attempts.get() > attempts }

        restart()
        watched.offline = false
        sync()

        eventually("the server never got it") { watched.items.values.any { it.episode == 4 } }
    }

    @Test
    fun unmarkingOfflineStaysUnmarkedAndReachesTheServer() = runBlocking {
        sync()
        WatchedRepository.markWatched(episode(4))
        eventually("not on the server") { watched.items.size == 1 }

        watched.offline = true
        val attempts = watched.attempts.get()
        WatchedRepository.unmarkWatched(episode(4))
        eventually("no removal was tried") { watched.attempts.get() > attempts }

        restart()
        watched.offline = false
        sync(force = true)

        assertTrue(WatchedRepository.uiState.value.items.isEmpty())
        eventually("still on the server") { watched.items.isEmpty() }
    }
}

private class FakeProgressServer : ProgressSyncAdapter {
    @Volatile var offline = false
    val attempts = AtomicInteger()
    val records = ConcurrentHashMap<String, ProgressSyncRecord>()

    private fun reach() {
        attempts.incrementAndGet()
        if (offline) throw IOException("offline")
    }

    override suspend fun getDeltaCursor(profileId: Int): Long { reach(); return 0L }
    override suspend fun pullDelta(profileId: Int, sinceEventId: Long, limit: Int): List<ProgressDeltaEvent> { reach(); return emptyList() }
    override suspend fun pull(profileId: Int, sinceLastWatched: Long?, limit: Int?): List<ProgressSyncRecord> { reach(); return records.values.toList() }

    override suspend fun push(profileId: Int, entries: Collection<WatchProgressEntry>) {
        reach()
        entries.forEach { entry ->
            val key = entry.resolvedProgressKey()
            records[key] = ProgressSyncRecord(
                progressKey = key, contentId = entry.parentMetaId, contentType = entry.contentType, videoId = entry.videoId,
                season = entry.seasonNumber, episode = entry.episodeNumber, position = entry.lastPositionMs,
                duration = entry.durationMs, lastWatched = entry.lastUpdatedEpochMs,
            )
        }
    }

    override suspend fun delete(profileId: Int, entries: Collection<WatchProgressEntry>) {
        reach()
        entries.forEach { records.remove(it.resolvedProgressKey()) }
    }
}

private class FakeWatchedServer : WatchedSyncAdapter {
    @Volatile var offline = false
    val attempts = AtomicInteger()
    val items = ConcurrentHashMap<String, WatchedItem>()

    private fun reach() {
        attempts.incrementAndGet()
        if (offline) throw IOException("offline")
    }

    private fun key(item: WatchedItem) = "${item.id}:${item.season}:${item.episode}"

    override suspend fun getDeltaCursor(profileId: Int): Long { reach(); return 0L }
    override suspend fun pullDelta(profileId: Int, sinceEventId: Long, limit: Int): List<WatchedDeltaEvent> { reach(); return emptyList() }
    override suspend fun pull(profileId: Int, pageSize: Int): List<WatchedItem> { reach(); return items.values.toList() }
    override suspend fun push(profileId: Int, items: Collection<WatchedItem>) { reach(); items.forEach { this.items[key(it)] = it } }
    override suspend fun delete(profileId: Int, items: Collection<WatchedItem>) { reach(); items.forEach { this.items.remove(key(it)) } }
}
