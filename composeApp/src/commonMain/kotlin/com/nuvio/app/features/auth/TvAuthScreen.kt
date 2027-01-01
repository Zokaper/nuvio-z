package com.nuvio.app.features.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.DeviceLinkAuthFailure
import com.nuvio.app.core.auth.DeviceLinkAuthRepository
import com.nuvio.app.core.auth.DeviceLinkAuthState
import com.nuvio.app.features.auth.ServerConnectionController
import com.nuvio.app.features.settings.AppBrandWordmark
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioQrCode
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.nuvioRemoteStart
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.auth_problem_server_unreachable
import nuvio.composeapp.generated.resources.compose_auth_link_creating_code
import nuvio.composeapp.generated.resources.compose_auth_link_signing_in
import nuvio.composeapp.generated.resources.compose_auth_link_try_again
import nuvio.composeapp.generated.resources.ztv_auth_body
import nuvio.composeapp.generated.resources.ztv_auth_code
import nuvio.composeapp.generated.resources.ztv_auth_guest
import nuvio.composeapp.generated.resources.ztv_auth_guest_note
import nuvio.composeapp.generated.resources.ztv_auth_title
import nuvio.composeapp.generated.resources.ztv_auth_type
import org.jetbrains.compose.resources.stringResource

/**
 * Nuvio Z: the first screen on a television. Signing in, or making an account, happens on a phone that
 * scans the code, so nobody has to type an address and a password with a remote. Typing is still there,
 * one press away, as the screen every other device has.
 *
 * The remote starts on that press and not on going on without an account: a stray OK must be undone by Back.
 */
@Composable
internal fun TvAuthScreen(modifier: Modifier = Modifier) {
    val link by DeviceLinkAuthRepository.state.collectAsStateWithLifecycle()
    val server by ServerConnectionController.state.collectAsStateWithLifecycle()
    var typing by rememberSaveable { mutableStateOf(false) }

    if (typing || !server.activeServer.capabilities.tvLogin) {
        PlatformBackHandler(enabled = typing) { typing = false }
        AuthScreen(modifier)
        return
    }

    LaunchedEffect(Unit) { DeviceLinkAuthRepository.start() }
    DisposableEffect(Unit) { onDispose(DeviceLinkAuthRepository::cancel) }
    LaunchedEffect(link) {
        // A code only lasts a few minutes, and the TV may have been left on this screen for hours.
        if ((link as? DeviceLinkAuthState.Failed)?.reason == DeviceLinkAuthFailure.Expired) DeviceLinkAuthRepository.start()
    }

    Box(modifier.fillMaxSize().authGradientBackground(largeScreen = true), contentAlignment = Alignment.Center) {
        Row(
            Modifier.padding(horizontal = 72.dp),
            horizontalArrangement = Arrangement.spacedBy(72.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).widthIn(max = 520.dp)) {
                AppBrandWordmark(contentDescription = null, modifier = Modifier.height(44.dp))
                Spacer(Modifier.height(28.dp))
                Text(
                    stringResource(Res.string.ztv_auth_title),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = AuthTextPrimary,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(Res.string.ztv_auth_body),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Normal,
                    color = AuthTextSecondary,
                )
                Spacer(Modifier.height(36.dp))
                Column(Modifier.widthIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (link is DeviceLinkAuthState.Failed) {
                        AuthPrimaryButton(
                            text = stringResource(Res.string.compose_auth_link_try_again),
                            isLoading = false,
                            enabled = true,
                            height = ButtonHeight,
                            scale = 1f,
                            onClick = DeviceLinkAuthRepository::start,
                        )
                    }
                    Box(Modifier.nuvioRemoteStart()) {
                        AuthSecondaryButton(stringResource(Res.string.ztv_auth_type), true, ButtonHeight, 1f) { typing = true }
                    }
                    AuthSecondaryButton(stringResource(Res.string.ztv_auth_guest), true, ButtonHeight, 1f) {
                        DeviceLinkAuthRepository.cancel()
                        AuthRepository.signInAnonymously()
                    }
                    Text(
                        stringResource(Res.string.ztv_auth_guest_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuthTextSecondary,
                    )
                }
            }
            Column(
                Modifier.widthIn(min = CodeSize),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                val waiting = link as? DeviceLinkAuthState.Waiting
                Box(Modifier.size(CodeSize), contentAlignment = Alignment.Center) {
                    when {
                        waiting != null && !waiting.isCompleting -> NuvioQrCode(waiting.verificationUrl, Modifier.size(CodeSize))
                        link !is DeviceLinkAuthState.Failed -> NuvioLoadingIndicator(color = AuthTextPrimary)
                    }
                }
                Text(
                    when {
                        waiting == null && link is DeviceLinkAuthState.Failed -> stringResource(Res.string.auth_problem_server_unreachable)
                        waiting == null -> stringResource(Res.string.compose_auth_link_creating_code)
                        waiting.isCompleting -> stringResource(Res.string.compose_auth_link_signing_in)
                        else -> stringResource(Res.string.ztv_auth_code, waiting.verificationUrl.address())
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = AuthTextSecondary,
                )
                if (waiting != null && !waiting.isCompleting) {
                    Text(
                        waiting.code,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp,
                        color = AuthTextPrimary,
                    )
                }
            }
        }
    }
}

/** What to type into a browser: no scheme, and not the code that is shown by itself. */
private fun String.address(): String = substringAfter("://").substringBefore('?').trimEnd('/')

private val ButtonHeight = 52.dp
private val CodeSize = 320.dp
