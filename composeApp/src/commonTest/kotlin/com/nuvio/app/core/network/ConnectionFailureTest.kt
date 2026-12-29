package com.nuvio.app.core.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConnectionFailureTest {
    private class UnresolvedAddressException : Exception()
    private class ConnectException(message: String) : Exception(message)

    private fun of(message: String, cause: Throwable? = null) = connectionProblem(Exception(message, cause)).failure

    @Test
    fun namesWhatEachEngineSays() {
        assertEquals(ConnectionFailure.Dns, of("Unable to resolve host \"api.zokaper.cc\": No address associated with hostname"))
        assertEquals(ConnectionFailure.Dns, of("request failed", UnresolvedAddressException()))
        assertEquals(ConnectionFailure.Dns, of("Exception in http request: Error Domain=NSURLErrorDomain Code=-1003 \"A server with the specified hostname could not be found.\""))
        assertEquals(ConnectionFailure.Timeout, of("Request timeout has expired [url=https://api.zokaper.cc/rest/v1/rpc, request_timeout=15000 ms]"))
        assertEquals(ConnectionFailure.Timeout, of("Error Domain=NSURLErrorDomain Code=-1001"))
        assertEquals(ConnectionFailure.Secure, of("PKIX path building failed: unable to find valid certification path"))
        assertEquals(ConnectionFailure.Secure, of("Remote host terminated the handshake"))
        assertEquals(ConnectionFailure.Secure, of("Error Domain=NSURLErrorDomain Code=-1200"))
        assertEquals(ConnectionFailure.Refused, connectionProblem(ConnectException("getsockopt")).failure)
        assertEquals(ConnectionFailure.Unknown, of("something else"))
    }

    @Test
    fun saysTheHostAndNeverClaimsThereIsNoInternet() {
        ConnectionFailure.entries.forEach { failure ->
            val reason = ConnectionProblem(failure, 503).reason("api.zokaper.cc")
            assertTrue("api.zokaper.cc" in reason, reason)
            assertFalse(reason.contains("no internet", ignoreCase = true) || reason.contains("offline", ignoreCase = true), reason)
        }
        assertTrue("(503)" in ConnectionProblem(ConnectionFailure.Server, 503).reason("h"))
    }

    @Test
    fun theLogLineNeverCarriesTheMessage() {
        val line = connectionProblem(Exception("https://api.zokaper.cc/x?apikey=secret timed out")).logLine
        assertFalse("secret" in line, line)
        assertTrue(line.startsWith("Timeout"), line)
    }
}
