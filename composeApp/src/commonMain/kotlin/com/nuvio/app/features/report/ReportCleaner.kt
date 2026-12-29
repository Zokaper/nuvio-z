package com.nuvio.app.features.report

import kotlin.random.Random

/**
 * Takes out of a log line everything that is not ours to send: keys, links, addresses, names.
 *
 * Runs before a line is written to the device ([RecentLog]) and again over the whole report before it is
 * sent, that time with the exact values this device knows to be private ([exactly]). The server runs its
 * own version of the patterns as a third pass. Losing a harmless word is fine here; keeping a key is not.
 *
 * A secret is dropped whole, never shortened: `sk-****1234` still says whose it is.
 */
internal object ReportCleaner {
    const val REMOVED = "[removed]"
    const val MAX_LINE = 2_000

    /** New every start, so a label such as `site#1f3a` cannot be matched against a list of known sites. */
    private val salt = Random.nextInt()

    /** Services whose name helps and says nothing about the person. Anything else might be somebody's own server. */
    private val knownSites = setOf(
        "real-debrid.com", "torbox.app", "tb-cdn.io", "premiumize.me", "alldebrid.com", "debrid.it", "debrid-link.com",
        "strem.fun", "strem.io", "strem.tech", "elfhosted.com", "github.com", "githubusercontent.com", "github.io", "themoviedb.org",
        "tmdb.org", "trakt.tv", "simkl.com", "mdblist.com", "supabase.co", "nuvio.tv", "zokaper.cc", "metahub.space",
        "plex.tv", "plex.direct", "gstatic.com", "googleapis.com", "cloudflare.com", "opensubtitles.org", "opensubtitles.com",
        "thetvdb.com", "fanart.tv", "imdb.com", "introdb.app", "aniskip.com", "localhost",
    )

    private val url = Regex("""\b[a-zA-Z][a-zA-Z0-9+.-]{1,20}://[^\s"'<>]+""")
    private val magnet = Regex("""\bmagnet:\?[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val bareAddonHost = Regex("""\b(?:[a-z0-9-]+\.)+(?:duckdns\.org|elfhosted\.com|ts\.net|ddns\.net|hopto\.org|no-ip\.org)\b""", RegexOption.IGNORE_CASE)
    private val email = Regex("""[A-Za-z0-9._%+-]+(?:@|%40)[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val bearer = Regex("""\b(bearer|basic)\s+[A-Za-z0-9._~+/=-]{6,}""", RegexOption.IGNORE_CASE)
    private val named = Regex(
        """([A-Za-z0-9_-]*(?:token|api[-_ ]?key|passw(?:or)?d|secret|authorization|cookie|user_?code|device_?code|pin_?code|\bpin|signature|credential)s?)(["']?\s*[:=]\s*)(\[removed]|"[^"]*"|'[^']*'|[^\s,;&)}\]]+)""",
        RegexOption.IGNORE_CASE,
    )
    private val harmlessValue = setOf("true", "false", "null", "none", "", "0", "\"\"", REMOVED)
    private val uuid = Regex("""\b[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}\b""")
    private val longRun = Regex("""[A-Za-z0-9_+/=-]{32,}""")
    private val mixedRun = Regex("""[A-Za-z0-9]{16,}""")
    private val ipv4 = Regex("""(?<![\d.])(?:\d{1,3}\.){3}\d{1,3}(?![\d.])""")
    private val ipv6 = Regex("""(?<![0-9a-fA-F:])(?:[0-9a-fA-F]{1,4}:){4,7}[0-9a-fA-F]{1,4}(?![0-9a-fA-F:])|(?<![0-9a-fA-F:])(?:[0-9a-fA-F]{1,4}:){2,6}:[0-9a-fA-F:]*""")
    private val homeFolder = Regex("""((?:[A-Za-z]:)?[\\/]+(?:Users|home)[\\/]+)[^\\/\s"']+(?: [^\\/\s"']+)*(?=[\\/])""", RegexOption.IGNORE_CASE)

    fun line(raw: String): String = clean(cut(raw))

    /** Every line of a finished text. [private] holds values this device knows: keys, names, the email. */
    fun report(text: String, private: Collection<String> = emptyList()): String =
        exactly(text, private).lineSequence().joinToString("\n") { line(it) }

    /**
     * Cuts an overlong line at a gap. Cutting inside a word could leave the first characters of a key, too
     * short for the patterns to know it as one.
     */
    private fun cut(raw: String): String {
        if (raw.length <= MAX_LINE) return raw
        val kept = raw.take(MAX_LINE)
        val gap = kept.indexOfLast { it.isWhitespace() }
        return (if (gap > 0) kept.substring(0, gap) else "") + " [cut]"
    }

    private fun exactly(text: String, private: Collection<String>): String =
        private.asSequence()
            .map { it.trim() }
            // One or two letters would eat ordinary words.
            .filter { it.length >= 3 }
            .distinct()
            .sortedByDescending { it.length }
            .fold(text) { result, value ->
                if (value.all(Char::isLetterOrDigit) && value.length < 12) {
                    // A short name: only where it stands on its own ("Sam", not "Same").
                    Regex("(?<![A-Za-z0-9])${Regex.escape(value)}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE).replace(result, REMOVED)
                } else {
                    result.replace(value, REMOVED, ignoreCase = true)
                }
            }

    private fun clean(value: String): String {
        if (value.isBlank()) return value
        var text = magnet.replace(value, "magnet:$REMOVED")
        text = url.replace(text) { site(it.value) }
        text = bareAddonHost.replace(text) { label(it.value) }
        text = email.replace(text, REMOVED)
        text = homeFolder.replace(text) { it.groupValues[1] + REMOVED }
        text = bearer.replace(text) { "${it.groupValues[1]} $REMOVED" }
        text = named.replace(text) { match ->
            val (name, between, content) = match.destructured
            if (content.lowercase() in harmlessValue) match.value else "$name$between$REMOVED"
        }
        text = uuid.replace(text, REMOVED)
        text = longRun.replace(text) { if (it.value.isDivider()) it.value else REMOVED }
        text = mixedRun.replace(text) { if (it.value.looksLikeKey()) REMOVED else it.value }
        text = ipv4.replace(text) { ip(it.value) }
        text = ipv6.replace(text, "[address]")
        return text
    }

    /** `https://user:pass@host:80/path?key=…` becomes `https://torbox.app/….mkv`. The path is where keys live. */
    private fun site(value: String): String {
        val scheme = value.substringBefore("://")
        val rest = value.substringAfter("://")
        val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
        val host = if (authority.startsWith('[')) "[address]" else authority.substringBefore(':')
        val path = rest.substringAfter('/', "").substringBefore('?').substringBefore('#')
        val extension = path.substringAfterLast('/').substringAfterLast('.', "")
            .takeIf { it.length in 2..4 && it.all(Char::isLetterOrDigit) }
        return "$scheme://${label(host)}/…${extension?.let { ".$it" }.orEmpty()}"
    }

    private fun label(host: String): String {
        val name = host.lowercase().trim('.')
        if (ipv4.matches(name)) return ip(name)
        if (name == "[address]") return name
        knownSites.firstOrNull { name == it || name.endsWith(".$it") }?.let { return it }
        return "site#" + (name.hashCode() xor salt).toUInt().toString(16).padStart(8, '0').take(6)
    }

    private fun ip(value: String): String {
        val parts = value.split('.').map { it.toIntOrNull() ?: 999 }
        return when {
            // Four numbers that cannot be an address: a version such as 5.0.300.1.
            parts.any { it > 255 } -> value
            parts[0] == 127 -> "this-device"
            parts[0] == 10 || (parts[0] == 192 && parts[1] == 168) || (parts[0] == 172 && parts[1] in 16..31) -> "home-network"
            else -> "[address]"
        }
    }

    private fun String.isDivider() = all { it == '-' || it == '=' || it == '_' || it == '+' || it == '/' }

    /** Letters and digits in one unbroken run. `PlaybackSourceSelector` has no digits, `1735468800000` no letters. */
    private fun String.looksLikeKey() = any(Char::isDigit) && any(Char::isLetter)
}
