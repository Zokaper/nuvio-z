package com.nuvio.app.core.network

import co.touchlab.kermit.Logger
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select

/** Counts answers, of any status, that came from somewhere on the internet. */
object InternetAnswers {
    private val _count = MutableStateFlow(0L)
    val count: StateFlow<Long> = _count.asStateFlow()

    fun heardFrom(host: String) {
        if (!isHomeNetworkHost(host)) _count.update { it + 1 }
    }
}

/** This device or something in the same house: its answer says nothing about the internet. */
internal fun isHomeNetworkHost(host: String): Boolean {
    val name = host.trim('[', ']').lowercase()
    if (name == "localhost" || name.endsWith(".local") || name.endsWith(".lan") || name.endsWith(".home.arpa")) return true
    if (':' in name) return name == "::1" || name.startsWith("fe80:") || name.startsWith("fc") || name.startsWith("fd")
    val parts = name.split('.').map { it.toIntOrNull() ?: return false }
    if (parts.size != 4) return false
    return when (parts[0]) {
        10, 127 -> true
        172 -> parts[1] in 16..31
        192 -> parts[1] == 168
        169 -> parts[1] == 254
        else -> false
    }
}

/**
 * Decides when to tell somebody that there is no internet.
 *
 * A false "No internet" is worse than a late one, so one failed attempt is never enough:
 * - every attempt in a row has to fail, over seconds that depend on what the system says about the link;
 * - and in all that time nothing may have answered, whoever was asking. Some networks block the addresses we
 *   try while everything else works.
 *
 * It ends with the first sign of life.
 */
internal class OfflineJudge(
    private val linkDown: () -> Boolean,
    private val reachesInternet: suspend () -> Boolean,
    private val answers: StateFlow<Long>,
    /** Asks the ordinary network status to look again, so that what waited for it goes on. */
    private val onReached: () -> Unit,
) {
    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline.asStateFlow()

    /** Something answered while our own attempts failed: here, they prove nothing. */
    private var attemptsProveNothing = false

    /** Runs only while the app is in front. Leaving it forgets everything, since a sleeping app has no network. */
    suspend fun run(suspected: Flow<Boolean>) {
        try {
            while (true) {
                suspected.first { it }
                if (confirm()) {
                    _offline.value = true
                    awaitSignOfLife()
                    _offline.value = false
                    // The answer that ended it can have been our own attempt's.
                    attemptsProveNothing = !reachesInternet()
                }
                onReached()
                delay(if (attemptsProveNothing) PAUSE_WHEN_ATTEMPTS_PROVE_NOTHING_MS else PAUSE_AFTER_A_VERDICT_MS)
            }
        } finally {
            _offline.value = false
        }
    }

    internal suspend fun confirm(): Boolean {
        val heardBefore = answers.value
        var failed = 0
        var wasDown = linkDown()
        while (true) {
            val down = linkDown()
            // Wi-Fi to mobile data goes through "no link" for a few seconds; what counted before says nothing now.
            if (down != wasDown) failed = 0
            wasDown = down
            delay(if (down) LINK_DOWN_PAUSE_MS else LINK_UP_PAUSE_MS)
            if (reachesInternet()) {
                attemptsProveNothing = false
                return false
            }
            if (answers.value != heardBefore) {
                attemptsProveNothing = true
                return false
            }
            if (linkDown() != down) continue
            if (attemptsProveNothing && !down) return false
            failed++
            if (failed >= if (down) LINK_DOWN_ATTEMPTS else LINK_UP_ATTEMPTS) return true
        }
    }

    private suspend fun awaitSignOfLife() = coroutineScope {
        val heardBefore = answers.value
        val answered = async { answers.first { it != heardBefore } }
        val reached = async { while (!reachesInternet()) delay(RETRY_MS) }
        select {
            answered.onAwait { }
            reached.onAwait { }
        }
        answered.cancel()
        reached.cancel()
    }

    internal companion object {
        const val LINK_DOWN_PAUSE_MS = 2_000L
        const val LINK_DOWN_ATTEMPTS = 6
        const val LINK_UP_PAUSE_MS = 3_000L
        const val LINK_UP_ATTEMPTS = 5
        const val RETRY_MS = 3_000L
        const val PAUSE_AFTER_A_VERDICT_MS = 5_000L
        const val PAUSE_WHEN_ATTEMPTS_PROVE_NOTHING_MS = 60_000L
    }
}

/** Whether "No internet" may be said right now. See [OfflineJudge]. */
object OfflineNotice {
    private val log = Logger.withTag("OfflineNotice")

    private val judge = OfflineJudge(
        linkDown = { PlatformLink.state.value == PlatformLinkState.Down },
        reachesInternet = NetworkStatusRepository::reachesInternetNow,
        answers = InternetAnswers.count,
        onReached = { NetworkStatusRepository.requestRefresh(force = true) },
    )

    val isOffline: StateFlow<Boolean> = judge.offline

    suspend fun run() = coroutineScope {
        launch {
            isOffline.drop(1).collect { offline ->
                log.i { if (offline) "no internet, link=${PlatformLink.state.value}" else "internet again, or the app was left" }
            }
        }
        judge.run(
            combine(NetworkStatusRepository.uiState, PlatformLink.state) { network, link ->
                network.condition == NetworkCondition.NoInternet || link == PlatformLinkState.Down
            },
        )
    }
}
