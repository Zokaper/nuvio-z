package com.nuvio.app.features.settings

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.nuvio.app.core.debug.SelfSigningPlatform
import com.nuvio.app.core.debug.SigningTunnel
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.Test

/**
 * Draws the self-renewal set-up iPhones show, through its production composable, to
 * `composeApp/build/self-signing-render/`. The page is taller than a phone here so all of it is on one picture.
 *
 * ```
 * ./gradlew :composeApp:testAndroidHostTest --tests "*SelfSigningRenderHarness"
 * ```
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h1500dp-xhdpi", application = Application::class)
class SelfSigningRenderHarness {
    @get:Rule val compose = createComposeRule()

    @Test fun setUpWithWireGuard() = draw("setup-1-wireguard") { SelfSigningSetupScreen(FakeSigning(SigningTunnel.WireGuard, up = false)) {} }

    @Test fun setUpConnected() = draw("setup-2-connected") { SelfSigningSetupScreen(FakeSigning(SigningTunnel.WireGuard, up = true)) {} }

    @Test fun setUpWithLocalDevVpn() =
        draw("setup-3-localdevvpn") { SelfSigningSetupScreen(FakeSigning(SigningTunnel.LocalDevVpn, up = false, localDevVpn = true)) {} }

    private fun draw(name: String, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { MaterialTheme(colorScheme = darkColorScheme()) { content() } }
        repeat(20) { compose.mainClock.advanceTimeBy(100); Thread.sleep(50) }
        val out = File("build/self-signing-render").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

private class FakeSigning(private var tunnel: SigningTunnel, private val up: Boolean, private val localDevVpn: Boolean = false) : SelfSigningPlatform {
    override fun tunnel() = tunnel
    override fun useTunnel(tunnel: SigningTunnel) { this.tunnel = tunnel }
    override fun localDevVpnInstalled() = localDevVpn
    override suspend fun probe() = "{}"
    override suspend fun status() = "{}"
    override suspend fun signedUntilLabel(): String? = "4 Jan 2027"
    override fun localDate(iso: String): String? = iso
    override fun localDateTime(iso: String): String? = iso
    override suspend fun installedProfiles() = "{}"
    override fun shareWireGuardFile(): String? = null
    override suspend fun vpnReachable() = up
    override suspend fun reachableThrough(tunnel: SigningTunnel) = up
    override suspend fun refresh(email: String, password: String?, remember: Boolean) = "{}"
    override suspend fun refreshSaved(trigger: String) = "{}"
    override fun waitingForCode() = false
    override fun answerCode(code: String?) = Unit
    override fun resendCode() = Unit
    override fun pendingCertificates(): String? = null
    override fun answerCertificates(serials: List<String>?) = Unit
    override suspend fun installUpdate(source: String, sha256: String?) = "{}"
    override fun updateProgress(): String? = null
    override fun updateTestIpa(): String? = null
    override fun savedAccount(): String? = null
    override fun forgetAccount() = Unit
    override suspend fun resetSignIn() = "{}"
    override fun lastRefresh(): String? = null
    override suspend fun testReport() = ""
    override fun automationSetUp() = false
    override fun markAutomationSetUp(done: Boolean) = Unit
    override fun automationTunnel(): SigningTunnel? = null
}
