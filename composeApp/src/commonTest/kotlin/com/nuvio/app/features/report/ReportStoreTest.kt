package com.nuvio.app.features.report

import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReportStoreTest {
    private val folder = Path(SystemTemporaryDirectory, "nuvio-report-store-${Random.nextInt().toUInt()}")
    private val store = ReportStore(folder)

    private fun report(n: Int) = ProblemReport("id$n", "install", "2026-12-29T10:00:0${n}Z", "shake", "text $n", "app", "device", "INSTANT")

    @Test
    fun waitingReportsSurviveARestartOldestFirstAndAreCapped() {
        (7 downTo 1).forEach { store.add(report(it)) }
        assertEquals(5, ReportStore(folder).waitingIds().size)
        assertEquals(ReportStore(folder).waitingIds().sorted(), ReportStore(folder).waitingIds())
        val first = store.waitingIds().first()
        assertEquals("text ${first.removePrefix("id")}", store.read(first)?.text)
        store.remove(first)
        assertNull(store.read(first))
    }

    @Test
    fun smallThingsAreRememberedAndForgotten() {
        assertNull(store.remembered("crash"))
        store.remember("crash", "boom")
        assertEquals("boom", ReportStore(folder).remembered("crash"))
        store.remember("crash", null)
        assertNull(store.remembered("crash"))
    }

    @Test
    fun onlyAFinalNoIsFinal() {
        assertEquals(ReportDelivery.Sent, deliveryFor(200))
        listOf(null, 401, 404, 429, 500, 503).forEach { assertEquals(ReportDelivery.Later, deliveryFor(it), "$it") }
        listOf(400, 413).forEach { assertEquals(ReportDelivery.Refused, deliveryFor(it), "$it") }
    }
}
