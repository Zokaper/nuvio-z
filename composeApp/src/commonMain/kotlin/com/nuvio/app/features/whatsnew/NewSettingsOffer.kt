package com.nuvio.app.features.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioRemoteStart
import com.nuvio.app.isDesktop
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.zdevice_offer_body_desktop
import nuvio.composeapp.generated.resources.zdevice_offer_body_mobile
import nuvio.composeapp.generated.resources.zdevice_offer_body_tv
import nuvio.composeapp.generated.resources.zdevice_offer_title_tv
import nuvio.composeapp.generated.resources.zdevice_offer_later
import nuvio.composeapp.generated.resources.zdevice_offer_no
import nuvio.composeapp.generated.resources.zdevice_offer_title_desktop
import nuvio.composeapp.generated.resources.zdevice_offer_title_mobile
import nuvio.composeapp.generated.resources.zdevice_offer_yes
import nuvio.composeapp.generated.resources.znew_settings_body
import nuvio.composeapp.generated.resources.znew_settings_title
import nuvio.composeapp.generated.resources.zoffer_close
import nuvio.composeapp.generated.resources.zwhatsnew_action_review_settings
import org.jetbrains.compose.resources.stringResource

/**
 * "This update has new settings" (2026-12-29): on the What's New screen itself, at the top of the tour's
 * last page and of the plain list. It replaced a pop-up that came after What's New and asked again.
 *
 * **Review new settings** opens the changed areas in Advanced Setup. Leaving What's New without pressing it
 * counts as answered: the update's own entry in Settings → What's New has the same button.
 */
@Composable
internal fun NewSettingsCard(onReview: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = MaterialTheme.nuvio
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF1D2122))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        val words: @Composable (Modifier) -> Unit = { place ->
            Column(place, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = stringResource(Res.string.znew_settings_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF5F7F8),
                )
                Text(
                    text = stringResource(Res.string.znew_settings_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB8BEC5),
                )
            }
        }
        val button: @Composable (Modifier) -> Unit = { place ->
            Button(
                onClick = onReview,
                shape = tokens.shapes.button,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF5F7F8), contentColor = Color(0xFF111111)),
                modifier = place,
            ) { Text(stringResource(Res.string.zwhatsnew_action_review_settings), fontWeight = FontWeight.SemiBold) }
        }
        // Large system text needs the button on its own row sooner.
        if (maxWidth < 480.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                words(Modifier)
                button(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                words(Modifier.weight(1f))
                button(Modifier)
            }
        }
    }
}

/**
 * "First time on this device" (Device Setup redesign, 2026-10-24): shown once per profile per device,
 * after What's New, when the profile has not set this device up. **Set up** opens Device Setup;
 * **Not now** keeps the current values and counts as done - Settings → Setup & About can run it later.
 * Closing it is "Not now" too: there is no screen behind it to go back to.
 */
@Composable
internal fun DeviceSetupOffer(onYes: () -> Unit, onNo: () -> Unit) {
    Dialog(
        onDismissRequest = onNo,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        DeviceSetupOfferContent(onYes, onNo)
    }
}

@Composable
internal fun DeviceSetupOfferContent(onYes: () -> Unit, onNo: () -> Unit) {
    SetupOfferContent(
        title = stringResource(
            when {
                isDesktop -> Res.string.zdevice_offer_title_desktop
                RemoteInput.isTelevision -> Res.string.zdevice_offer_title_tv
                else -> Res.string.zdevice_offer_title_mobile
            },
        ),
        body = stringResource(
            when {
                isDesktop -> Res.string.zdevice_offer_body_desktop
                RemoteInput.isTelevision -> Res.string.zdevice_offer_body_tv
                else -> Res.string.zdevice_offer_body_mobile
            },
        ),
        note = stringResource(Res.string.zdevice_offer_later),
        noLabel = stringResource(Res.string.zdevice_offer_no),
        yesLabel = stringResource(Res.string.zdevice_offer_yes),
        onYes = onYes,
        onNo = onNo,
        onClose = onNo,
    )
}

/** A setup offer's dialog: a question, what it means, where to find it later, two answers. */
@Composable
private fun SetupOfferContent(
    title: String,
    body: String,
    note: String,
    noLabel: String,
    yesLabel: String,
    onYes: () -> Unit,
    onNo: () -> Unit,
    onClose: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Surface(
        modifier = Modifier.padding(16.dp).widthIn(max = 460.dp).fillMaxWidth(),
        color = tokens.colors.surfaceDialog,
        shape = tokens.shapes.dialog,
    ) {
        Box {
            Column(
                modifier = Modifier.padding(tokens.spacing.dialogPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = tokens.colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 40.dp),
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textSecondary,
                )
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textMuted,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    FilledTonalButton(onClick = onNo, shape = tokens.shapes.button) {
                        Text(noLabel)
                    }
                    Button(onClick = onYes, modifier = Modifier.nuvioRemoteStart(), shape = tokens.shapes.button) {
                        Text(yesLabel)
                    }
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(36.dp)
                    .background(tokens.colors.surfaceCard, CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.zoffer_close),
                    tint = tokens.colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
