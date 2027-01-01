package com.nuvio.app.features.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioQrCode
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.debrid.DebridDeviceAuthorization
import com.nuvio.app.features.debrid.DebridDeviceAuthorizationTokenResult
import com.nuvio.app.features.debrid.DebridProviderApis
import com.nuvio.app.features.debrid.DebridProviders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.setup_sources_link_again
import nuvio.composeapp.generated.resources.setup_sources_link_body
import nuvio.composeapp.generated.resources.setup_sources_link_expired
import nuvio.composeapp.generated.resources.setup_sources_link_failed
import nuvio.composeapp.generated.resources.setup_sources_link_starting
import nuvio.composeapp.generated.resources.setup_sources_link_title
import nuvio.composeapp.generated.resources.setup_sources_link_type_key
import nuvio.composeapp.generated.resources.setup_sources_link_waiting
import org.jetbrains.compose.resources.stringResource

/**
 * Linking TorBox with a code approved on a phone, instead of typing its key with a remote. The same
 * sign-in Settings uses for TorBox (`DebridDeviceAuthDialog`); what it returns is used as the key.
 */
internal sealed interface TorBoxLinkState {
    data object Starting : TorBoxLinkState
    data class Waiting(val code: String, val address: String, val link: String) : TorBoxLinkState
    data class Ended(val expired: Boolean) : TorBoxLinkState

    /** Approved, but the sources could not be set up with it; the step says why. */
    data object Used : TorBoxLinkState
}

/** The two calls it takes, so the steps between them can be tested without TorBox. */
internal class TorBoxLinkApi(
    val start: suspend () -> DebridDeviceAuthorization? = {
        DebridProviderApis.apiFor(DebridProviders.TORBOX_ID)?.startDeviceAuthorization("Nuvio")
    },
    val redeem: suspend (String) -> DebridDeviceAuthorizationTokenResult = { code ->
        DebridProviderApis.apiFor(DebridProviders.TORBOX_ID)?.redeemDeviceAuthorization(code)
            ?: DebridDeviceAuthorizationTokenResult.Unsupported
    },
)

/** Shows a code through [onState] and waits for its approval. The key, or null when it did not come to that. */
internal suspend fun linkTorBox(api: TorBoxLinkApi, onState: (TorBoxLinkState) -> Unit): String? {
    onState(TorBoxLinkState.Starting)
    val session = orNull { api.start() }
    if (session == null) {
        onState(TorBoxLinkState.Ended(expired = false))
        return null
    }
    onState(
        TorBoxLinkState.Waiting(
            code = session.userCode,
            address = session.friendlyVerificationUrl.substringAfter("://"),
            link = torBoxLinkWithCode(session.verificationUrl, session.userCode),
        ),
    )
    // TorBox's codes last ten minutes.
    repeat(CODE_LIFE_SECONDS / session.intervalSeconds.coerceIn(1, 60)) {
        delay(session.intervalSeconds.coerceIn(1, 60) * 1_000L)
        when (val result = orNull { api.redeem(session.deviceCode) }) {
            is DebridDeviceAuthorizationTokenResult.Authorized -> return result.accessToken
            // No answer is a connection that dropped for a moment; the code still stands.
            null, DebridDeviceAuthorizationTokenResult.Pending -> Unit
            DebridDeviceAuthorizationTokenResult.Expired -> {
                onState(TorBoxLinkState.Ended(expired = true))
                return null
            }
            else -> {
                onState(TorBoxLinkState.Ended(expired = false))
                return null
            }
        }
    }
    onState(TorBoxLinkState.Ended(expired = true))
    return null
}

/** The page with the code already filled in, which is what the QR code opens. */
internal fun torBoxLinkWithCode(url: String, code: String): String =
    url + (if ('?' in url) "&" else "?") + "code=" + code

private suspend fun <T> orNull(call: suspend () -> T?): T? = try {
    call()
} catch (error: CancellationException) {
    throw error
} catch (_: Throwable) {
    null
}

private const val CODE_LIFE_SECONDS = 600

@Composable
internal fun TorBoxLinkBody(state: TorBoxLinkState, onAgain: () -> Unit, onTypeKey: () -> Unit) {
    val tokens = MaterialTheme.nuvio
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = stringResource(Res.string.setup_sources_link_title),
            style = MaterialTheme.typography.titleLarge,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        when (state) {
            TorBoxLinkState.Starting -> TorBoxLinkProgress(stringResource(Res.string.setup_sources_link_starting))
            is TorBoxLinkState.Waiting -> {
                SetupParagraph(stringResource(Res.string.setup_sources_link_body, state.address))
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    NuvioQrCode(state.link, Modifier.size(148.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(state.address, style = MaterialTheme.typography.titleMedium, color = tokens.colors.textSecondary)
                        Text(
                            text = state.code,
                            style = MaterialTheme.typography.displaySmall,
                            letterSpacing = 4.sp,
                            color = tokens.colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                TorBoxLinkProgress(stringResource(Res.string.setup_sources_link_waiting))
            }
            is TorBoxLinkState.Ended -> {
                SetupParagraph(
                    stringResource(if (state.expired) Res.string.setup_sources_link_expired else Res.string.setup_sources_link_failed),
                )
                Button(onClick = onAgain) { Text(stringResource(Res.string.setup_sources_link_again)) }
            }
            TorBoxLinkState.Used -> Button(onClick = onAgain) { Text(stringResource(Res.string.setup_sources_link_again)) }
        }
        TextButton(onClick = onTypeKey) { Text(stringResource(Res.string.setup_sources_link_type_key)) }
    }
}

@Composable
private fun TorBoxLinkProgress(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        NuvioLoadingIndicator(color = MaterialTheme.nuvio.colors.textSecondary, modifier = Modifier.size(18.dp))
        SetupParagraph(text)
    }
}
