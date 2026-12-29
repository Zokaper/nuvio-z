package com.nuvio.app.core.network

import io.github.jan.supabase.exceptions.RestException

/**
 * Why a request to our own server got no useful answer (2026-12-29).
 *
 * A tester whose network blocked api.zokaper.cc saw the same line as everybody whose request failed for any other reason, and
 * the log said no more. Every engine names these failures in its own way (Java by class, iOS by an NSURLError
 * code inside the message, ktor by its own timeouts, supabase-kt by wrapping the text and dropping the cause), so the
 * whole cause chain is read, names and messages both.
 */
internal enum class ConnectionFailure { Dns, Timeout, Secure, Refused, Server, Unknown }

internal data class ConnectionProblem(val failure: ConnectionFailure, val status: Int? = null, private val names: String = "") {
    /** For the log: never the messages, which can carry the address with its key. */
    val logLine: String get() = listOfNotNull(failure.name, status?.toString(), names.ifEmpty { null }).joinToString(" ")

    /** Ends a sentence that began with what could not be done. Never claims "no internet": only OfflineNotice may. */
    fun reason(host: String = zBackendHost): String = when (failure) {
        ConnectionFailure.Dns ->
            "$host could not be found. If everything else loads, a VPN, ad blocker, firewall or your internet provider may be blocking it."
        ConnectionFailure.Timeout -> "$host did not answer in time."
        ConnectionFailure.Secure ->
            "A secure connection to $host failed. A VPN, an antivirus or a wrong date on this device can cause that."
        ConnectionFailure.Refused ->
            "The connection to $host was refused or cut off. If everything else loads, a VPN, ad blocker or firewall may be blocking it."
        ConnectionFailure.Server -> "$host answered with an error${status?.let { " ($it)" }.orEmpty()}."
        ConnectionFailure.Unknown -> "$host could not be reached."
    }
}

internal val zBackendHost: String = ZSupabaseConfig.URL.substringAfter("://").substringBefore('/')

internal fun connectionProblem(error: Throwable): ConnectionProblem {
    val chain = generateSequence(error) { it.cause }.take(8).toList()
    val names = chain.mapNotNull { it::class.simpleName }.distinct().joinToString(" < ")
    chain.firstNotNullOfOrNull { (it as? RestException)?.statusCode }
        ?.let { return ConnectionProblem(ConnectionFailure.Server, it, names) }
    val said = chain.joinToString("\n") { "${it::class.simpleName}: ${it.message}" }
    val code = NS_URL_ERROR.find(said)?.groupValues?.get(1)?.toIntOrNull()
    val failure = when {
        code != null -> when (code) {
            1003, 1006 -> ConnectionFailure.Dns
            1001 -> ConnectionFailure.Timeout
            1022, in 1200..1206 -> ConnectionFailure.Secure
            1004, 1005 -> ConnectionFailure.Refused
            else -> ConnectionFailure.Unknown
        }
        DNS.containsMatchIn(said) -> ConnectionFailure.Dns
        SECURE.containsMatchIn(said) -> ConnectionFailure.Secure
        TIMEOUT.containsMatchIn(said) -> ConnectionFailure.Timeout
        REFUSED.containsMatchIn(said) -> ConnectionFailure.Refused
        else -> ConnectionFailure.Unknown
    }
    return ConnectionProblem(failure, names = names)
}

private val NS_URL_ERROR = Regex("""NSURLErrorDomain\D{0,12}-(\d{4})\b""")
private val DNS = Regex("UnknownHost|UnresolvedAddress|resolve host|No such host|nodename nor servname|Name or service not known", RegexOption.IGNORE_CASE)
private val SECURE = Regex("SSL|TLS|Certificat|CertPath|handshake", RegexOption.IGNORE_CASE)
private val TIMEOUT = Regex("Timeout|timed out", RegexOption.IGNORE_CASE)
private val REFUSED = Regex("ConnectException|Connection refused|Connection reset|unreachable|No route to host|Failed to connect|Broken pipe|EOFException|unexpected end of stream", RegexOption.IGNORE_CASE)
