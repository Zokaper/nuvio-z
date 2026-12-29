package com.nuvio.app.features.report

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlin.time.Clock

/**
 * What the app did lately, kept on the device so a report can carry it. In every build, release included.
 *
 * It must never be the thing that slows the app or fills the disk: a caller only drops a line into a queue
 * (the oldest are lost if it is ever full), one coroutine cleans and writes, the size is capped, and a line
 * that keeps coming back is counted instead of written. One real session once logged the same error and its
 * stack 25,000 times, 180 MB of it.
 */
internal object RecentLog {
    private class Entry(val at: Long, val severity: Severity, val tag: String, val message: String, val error: Throwable?)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<Entry>(QUEUE, BufferOverflow.DROP_OLDEST)
    private val writing = Mutex()
    private val repeats = RepeatFilter()
    private var files: RecentLogFiles? = null

    /** Call first thing at startup. [header] names the build and device; nothing in it may be private. */
    fun start(directory: String, header: String) {
        if (files != null) return
        val opened = RecentLogFiles(Path(directory))
        files = opened
        Logger.addLogWriter(object : LogWriter() {
            override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
                queue.trySend(Entry(Clock.System.now().toEpochMilliseconds(), severity, tag, message, throwable))
            }
        })
        scope.launch {
            writing.withLock { runCatching { opened.beginSession("=== ${Clock.System.now()} $header") } }
            while (true) {
                val first = queue.receive()
                // Lines come in bursts; one write for each burst.
                delay(BATCH_MS)
                writing.withLock { writeWaiting(first) }
            }
        }
    }

    /** This session and the end of the one before, already cleaned. */
    suspend fun read(): RecentLogText = writing.withLock {
        writeWaiting(null)
        runCatching { files?.read() }.getOrNull() ?: RecentLogText("", "")
    }

    /** Everything still waiting, for a crash: the process ends before the writer gets another turn. */
    fun drainForCrash(): List<String> = generateSequence { queue.tryReceive().getOrNull() }.toList().takeLast(200).flatMap(::render)

    private fun writeWaiting(first: Entry?) {
        val lines = sequence {
            first?.let { yield(it) }
            repeat(QUEUE) { yield(queue.tryReceive().getOrNull() ?: return@sequence) }
        }.flatMap { render(it) }.toList()
        if (lines.isNotEmpty()) runCatching { files?.append(lines) }
    }

    private fun render(entry: Entry): List<String> {
        val skipped = repeats.skippedBefore("${entry.tag}|${entry.message}", entry.at) ?: return emptyList()
        return buildList {
            val again = if (skipped > 0) " (and $skipped more like it)" else ""
            add("${clockTime(entry.at)} ${entry.severity.name.first()} [${entry.tag}] ${ReportCleaner.line(entry.message.replace('\n', ' '))}$again")
            entry.error?.let { addAll(stackLines(it)) }
        }
    }

    private const val QUEUE = 1_000
    private const val BATCH_MS = 400L
}

internal data class RecentLogText(val current: String, val previous: String)

/** The start of a stack and of each cause. The rest is the same coroutine machinery every time. */
internal fun stackLines(error: Throwable): List<String> = buildList {
    val causes = generateSequence(error) { it.cause }.take(4).toList()
    causes.forEach { cause ->
        cause.stackTraceToString().lineSequence().filter { it.isNotBlank() }.take(14)
            .takeWhile { !it.trimStart().startsWith("Caused by") }
            .forEach { add("    " + ReportCleaner.line(it.trim())) }
    }
}

/** UTC, because the maintainer reads reports from everywhere side by side. */
internal fun clockTime(epochMs: Long): String {
    val ofDay = epochMs.mod(86_400_000L)
    fun two(value: Long) = value.toString().padStart(2, '0')
    return "${two(ofDay / 3_600_000)}:${two(ofDay / 60_000 % 60)}:${two(ofDay / 1_000 % 60)}.${(ofDay % 1_000).toString().padStart(3, '0')}"
}

/** Lets the first few of a repeating line through each minute and counts the rest. Numbers do not make a line new. */
internal class RepeatFilter(private val allowed: Int = 5, private val windowMs: Long = 60_000L) {
    private class Seen(var since: Long, var count: Int, var skipped: Int)

    private val seen = LinkedHashMap<String, Seen>()

    /** Null: leave this one out. Otherwise how many like it were left out since the last one written. */
    fun skippedBefore(line: String, now: Long): Int? {
        val key = line.take(160).filterNot(Char::isDigit)
        val entry = seen.getOrPut(key) {
            if (seen.size >= MAX_KEYS) seen.remove(seen.keys.first())
            Seen(now, 0, 0)
        }
        if (now - entry.since >= windowMs) {
            entry.since = now
            entry.count = 0
        }
        entry.count++
        if (entry.count > allowed) {
            entry.skipped++
            return null
        }
        return entry.skipped.also { entry.skipped = 0 }
    }

    private companion object {
        const val MAX_KEYS = 400
    }
}

/** Two files that take turns, so the oldest half goes at once and nothing is ever rewritten; and the end of last time. */
internal class RecentLogFiles(private val directory: Path, private val halfBytes: Int = 250_000, private val previousChars: Int = 120_000) {
    private val newer = Path(directory, "log.txt")
    private val older = Path(directory, "log-older.txt")
    private val previous = Path(directory, "log-previous.txt")
    private var newerBytes = 0

    fun beginSession(header: String) {
        SystemFileSystem.createDirectories(directory)
        val last = tail(text(older) + text(newer), previousChars)
        if (last.isNotBlank()) write(previous, last)
        SystemFileSystem.delete(older, mustExist = false)
        write(newer, "$header\n")
        newerBytes = header.length + 1
    }

    fun append(lines: List<String>) {
        val block = lines.joinToString("\n", postfix = "\n")
        if (newerBytes + block.length > halfBytes && newerBytes > 0) {
            SystemFileSystem.delete(older, mustExist = false)
            SystemFileSystem.atomicMove(newer, older)
            newerBytes = 0
        }
        SystemFileSystem.sink(newer, append = true).buffered().use { it.writeString(block) }
        newerBytes += block.length
    }

    fun read() = RecentLogText(current = text(older) + text(newer), previous = text(previous))

    private fun text(path: Path): String = readTextOrNull(path).orEmpty()

    private fun write(path: Path, text: String) = writeText(path, text)
}

/** The end of [text], from the start of a line. */
internal fun tail(text: String, maxChars: Int): String =
    if (text.length <= maxChars) text else text.takeLast(maxChars).substringAfter('\n')

internal fun readTextOrNull(path: Path): String? = runCatching {
    if (SystemFileSystem.exists(path)) SystemFileSystem.source(path).buffered().use { it.readString() } else null
}.getOrNull()

/** Through a second file, so a write cut short leaves the old text rather than half of the new. */
internal fun writeText(path: Path, text: String) {
    val fresh = Path("$path.new")
    SystemFileSystem.sink(fresh).buffered().use { it.writeString(text) }
    SystemFileSystem.delete(path, mustExist = false)
    SystemFileSystem.atomicMove(fresh, path)
}
