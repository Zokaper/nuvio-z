package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerConnectionHoldTest {
    @Test
    fun aStreamFromTheInternetWaitsForIt() {
        assertTrue(needsInternet("https://store-1.example.com/dl/file.mkv?token=a"))
        assertTrue(needsInternet("http://user:pass@203.0.113.7:8080/file.mkv"))
        assertTrue(needsInternet("https://172.40.1.1/file.mkv"))
        assertTrue(needsInternet("https://[2606:4700::1111]/file.mkv"))
    }

    @Test
    fun downloadsAndServersAtHomeDoNot() {
        assertFalse(needsInternet("file:///storage/emulated/0/a.mkv"))
        assertFalse(needsInternet("C:\\Users\\a\\b.mkv"))
        assertFalse(needsInternet("http://192.168.1.20:8096/Videos/1/stream"))
        assertFalse(needsInternet("http://10.0.0.4/stream"))
        assertFalse(needsInternet("http://172.20.0.4/stream"))
        assertFalse(needsInternet("http://127.0.0.1:11470/hash/0"))
        assertFalse(needsInternet("http://jellyfin.local:8096/stream"))
        assertFalse(needsInternet("http://nas:8096/stream"))
        assertFalse(needsInternet("http://[::1]:11470/hash/0"))
        assertFalse(needsInternet(""))
    }

    @Test
    fun theWayToAServerInTheHouseCanBeLostToo() {
        assertTrue(isOnAnotherMachine("https://store-1.example.com/dl/file.mkv?token=a"))
        assertTrue(isOnAnotherMachine("http://192.168.1.20:8096/Videos/1/stream"))
        assertTrue(isOnAnotherMachine("http://nas:8096/stream"))
        assertFalse(isOnAnotherMachine("http://127.0.0.1:11470/hash/0"))
        assertFalse(isOnAnotherMachine("http://localhost:11470/hash/0"))
        assertFalse(isOnAnotherMachine("http://[::1]:11470/hash/0"))
        assertFalse(isOnAnotherMachine("file:///storage/emulated/0/a.mkv"))
        assertFalse(isOnAnotherMachine("C:\\Users\\a\\b.mkv"))
        assertFalse(isOnAnotherMachine(""))
    }
}
