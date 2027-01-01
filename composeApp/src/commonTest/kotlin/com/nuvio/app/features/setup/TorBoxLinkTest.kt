package com.nuvio.app.features.setup

import com.nuvio.app.core.ui.qrCodeOf
import com.nuvio.app.features.debrid.DebridDeviceAuthorization
import com.nuvio.app.features.debrid.DebridDeviceAuthorizationTokenResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class TorBoxLinkTest {
    private val session = DebridDeviceAuthorization(
        providerId = "torbox",
        deviceCode = "secret",
        userCode = "809407",
        verificationUrl = "https://torbox.app/oauth/device?app=Nuvio",
        friendlyVerificationUrl = "https://tor.box/link",
        intervalSeconds = 5,
        expiresAt = null,
    )

    private fun api(vararg answers: () -> DebridDeviceAuthorizationTokenResult): TorBoxLinkApi {
        var call = 0
        return TorBoxLinkApi(start = { session }, redeem = { answers[minOf(call++, answers.lastIndex)]() })
    }

    @Test
    fun theKeyComesBackOnceItIsApproved() = runTest {
        val states = mutableListOf<TorBoxLinkState>()
        val key = linkTorBox(
            api(
                { DebridDeviceAuthorizationTokenResult.Pending },
                { error("no connection for a moment") },
                { DebridDeviceAuthorizationTokenResult.Authorized("key") },
            ),
        ) { states += it }
        assertEquals("key", key)
        assertEquals(
            listOf(
                TorBoxLinkState.Starting,
                TorBoxLinkState.Waiting("809407", "tor.box/link", "https://torbox.app/oauth/device?app=Nuvio&code=809407"),
            ),
            states,
        )
    }

    @Test
    fun aCodeNobodyUsesEnds() = runTest {
        val states = mutableListOf<TorBoxLinkState>()
        assertNull(linkTorBox(api({ DebridDeviceAuthorizationTokenResult.Pending })) { states += it })
        assertEquals(TorBoxLinkState.Ended(expired = true), states.last())
    }

    @Test
    fun noCodeSaysSo() = runTest {
        val states = mutableListOf<TorBoxLinkState>()
        assertNull(linkTorBox(TorBoxLinkApi(start = { error("offline") }, redeem = { error("never") })) { states += it })
        assertEquals(TorBoxLinkState.Ended(expired = false), states.last())
    }

    @Test
    fun aLinkFitsInAQrCode() {
        val code = assertNotNull(qrCodeOf("https://torbox.app/oauth/device?app=Nuvio&code=809407"))
        assertEquals(29, code.size) // version 3
        assertTrue(code.all { it.size == 29 })
        assertNull(qrCodeOf("x".repeat(107)))
    }
}
