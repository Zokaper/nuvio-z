package com.nuvio.app.features.report

import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What reaches us. Everything in it has been through [ReportCleaner]. */
@Serializable
internal data class ProblemReport(
    val id: String,
    /** Random, made on this device for reports only. Groups them; says nothing about who. */
    @SerialName("install_id") val installId: String,
    @SerialName("created_at") val createdAt: String,
    val origin: String,
    val text: String,
    val app: String,
    val device: String,
    val mode: String,
    /** For the error screen: the title, the source and what failed. */
    val about: String = "",
    val crash: String = "",
    val log: String = "",
    @SerialName("previous_log") val previousLog: String = "",
    /** JPEG, base64. */
    val screenshot: String? = null,
)

/** Reports waiting to be sent, and the few things this feature remembers. Plain files beside the log. */
internal class ReportStore(private val directory: Path) {
    private val waiting = Path(directory, "waiting")
    private val json = Json { ignoreUnknownKeys = true }

    fun add(report: ProblemReport): Boolean = runCatching {
        SystemFileSystem.createDirectories(waiting)
        waitingIds().dropLast(MAX_WAITING - 1).forEach(::remove)
        writeText(file(report.id), json.encodeToString(ProblemReport.serializer(), report))
    }.isSuccess

    /** Oldest first. */
    fun waitingIds(): List<String> = runCatching {
        SystemFileSystem.list(waiting).map { it.name }.filter { it.endsWith(".json") }.map { it.removeSuffix(".json") }
            .sortedBy { read(it)?.createdAt.orEmpty() }
    }.getOrDefault(emptyList())

    fun read(id: String): ProblemReport? =
        readTextOrNull(file(id))?.let { text -> runCatching { json.decodeFromString(ProblemReport.serializer(), text) }.getOrNull() }

    /** The body as it goes out. Null when the file is gone or damaged. */
    fun body(id: String): String? = read(id)?.let { json.encodeToString(ProblemReport.serializer(), it) }

    fun remove(id: String) {
        runCatching { SystemFileSystem.delete(file(id), mustExist = false) }
    }

    fun remembered(name: String): String? = readTextOrNull(Path(directory, "$name.txt"))

    fun remember(name: String, value: String?) {
        runCatching {
            SystemFileSystem.createDirectories(directory)
            val path = Path(directory, "$name.txt")
            if (value == null) SystemFileSystem.delete(path, mustExist = false) else writeText(path, value)
        }
    }

    private fun file(id: String) = Path(waiting, "$id.json")

    private companion object {
        const val MAX_WAITING = 5
    }
}

internal enum class ReportDelivery { Sent, Later, Refused }

/** What the server's answer means for a report in the queue. Null: no answer at all. */
internal fun deliveryFor(status: Int?): ReportDelivery = when (status) {
    in 200..299 -> ReportDelivery.Sent
    // Not a report, or too big: sending the same thing again cannot end differently.
    400, 413, 422 -> ReportDelivery.Refused
    else -> ReportDelivery.Later
}
