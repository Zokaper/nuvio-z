package com.nuvio.app.features.report

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReportCleanerTest {
    /** Shapes that really turn up, every value made up. */
    private val leaks = mapOf(
        "Real-Debrid token" to ("auth=ABCDEFGHIJKLMNOPQRSTUVWXYZ2345678901ABCDEFGHIJKLMNOP" to "ABCDEFGHIJ"),
        "Premiumize key, 16 characters" to ("tried abcd1234efgh5678 and failed" to "abcd1234"),
        "TorBox key" to ("key 1b2c3d4e-1111-2222-3333-444455556666 refused" to "1b2c3d4e"),
        "stream link" to ("open https://store-011.wnam.tb-cdn.io/dld/9f8e7d?token=1b2c3d4e" to "9f8e7d"),
        "link with a login" to ("GET http://sam:hunter2@media.example.net:8096/Items" to "hunter2"),
        "somebody's own server" to ("addon https://films.sam-jones.net/manifest.json slow" to "sam-jones"),
        "own server without https" to ("host samflix.duckdns.org timed out" to "samflix"),
        "hosted add-on under a name" to ("https://sam-aiostreams.elfhosted.com/stremio/x/manifest.json" to "sam-aio"),
        "stremio link" to ("stremio://torrentio.strem.fun/realdebrid=SECRET99/manifest.json" to "SECRET99"),
        "email" to ("signed in as sam.jones+tv@example.com" to "sam.jones"),
        "email in a query" to ("email=sam%40example.com" to "example.com"),
        "bearer" to ("Authorization: Bearer abc.def.ghi" to "abc.def"),
        "json token" to ("""{"access_token":"short1","ok":true}""" to "short1"),
        "camel case token" to ("refreshToken=xy12 profile=1" to "xy12"),
        "pin" to ("pin=1234" to "1234"),
        "trakt code" to ("user_code: AB12CD" to "AB12CD"),
        "jwt" to ("got eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N" to "eyJ"),
        "magnet" to ("magnet:?xt=urn:btih:abcdef&dn=Some.File" to "abcdef"),
        "windows folder" to ("""file C:\Users\Sam Jones\AppData\Roaming\Nuvio""" to "Sam"),
        "mac folder" to ("/Users/samjones/Library/x" to "samjones"),
        "public address" to ("resolved 81.2.69.142 ok" to "81.2"),
        "ipv6" to ("from 2001:db8:85a3:8d3:1319:8a2e:370:7348 ok" to "85a3"),
        "short ipv6" to ("from 2001:db8:85a3::7348 ok" to "85a3"),
    )

    @Test
    fun nothingPrivateSurvives() = leaks.forEach { (what, case) ->
        val (raw, secret) = case
        val cleaned = ReportCleaner.line(raw)
        assertFalse(cleaned.contains(secret, ignoreCase = true), "$what: $cleaned")
    }

    @Test
    fun whatHelpsStays() {
        for (line in listOf(
            "PlaybackSourceSelector picked 2160p WEB-DL HDR for tt0903747:1:2 in 412 ms",
            "startup stalled reason=no-progress elapsed=20013 hasToken=true token=null",
            "Show.Name.S01E04.1080p.WEB.x265 size=2147483648",
            "seek 00:12:45 -> 00:13:10 state=READY code=403",
            "app 0.6.2-z7 build 134 player 5.0.300.1",
        )) assertEquals(line, ReportCleaner.line(line))
    }

    @Test
    fun aLinkKeepsItsServiceAndFileType() =
        assertEquals("open https://tb-cdn.io/….mkv now", ReportCleaner.line("open https://store-011.wnam.tb-cdn.io/a/b.mkv?token=q now"))

    @Test
    fun theSameSiteKeepsTheSameName() {
        val one = ReportCleaner.line("https://films.example.net/a")
        assertEquals(one, ReportCleaner.line("https://films.example.net/b"))
        assertFalse(one == ReportCleaner.line("https://other.example.net/a"))
    }

    @Test
    fun aCutNeverLeavesTheStartOfAKey() {
        val line = "x ".repeat(995) + "abcd1234efgh5678ijkl"
        val cleaned = ReportCleaner.line(line)
        assertFalse(cleaned.contains("abcd"), cleaned.takeLast(40))
        assertTrue(cleaned.endsWith("[cut]"))
    }

    @Test
    fun namesThisDeviceKnowsAreRemovedOnTheirOwnOnly() {
        val cleaned = ReportCleaner.report("profile Sam opened\nSame episode, key 'pass word'", listOf("Sam", "pass word", "x"))
        assertEquals("profile [removed] opened\nSame episode, key '[removed]'", cleaned)
    }

    @Test
    fun cleaningTwiceChangesNothing() = leaks.values.forEach { (raw, _) ->
        val once = ReportCleaner.line(raw)
        assertEquals(once.replace(Regex("site#\\w+"), "s"), ReportCleaner.line(once).replace(Regex("site#\\w+"), "s"))
    }
}
