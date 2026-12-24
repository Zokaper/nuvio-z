package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.DialogButtons
import com.nuvio.app.core.ui.DialogOption
import com.nuvio.app.core.ui.DialogSurface
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Upstream 1.1.0 replaced the five libass render types with these two drawing modes. */
@Composable
internal fun libassRenderModeLabel(mode: String, tunneled: Boolean): String = stringResource(
    when {
        tunneled -> Res.string.settings_playback_render_mode_tunneled
        mode == "OVERLAY" -> Res.string.settings_playback_render_mode_overlay
        else -> Res.string.settings_playback_render_mode_video_effect
    },
)

@Composable
internal fun LibassRenderModeDialog(
    selectedMode: String,
    onModeSelected: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(
        Triple(
            "OVERLAY",
            Res.string.settings_playback_render_mode_overlay,
            Res.string.settings_playback_render_mode_overlay_description,
        ),
        Triple(
            "VIDEO_EFFECT",
            Res.string.settings_playback_render_mode_video_effect,
            Res.string.settings_playback_render_mode_video_effect_description,
        ),
    )
    DialogSurface(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_playback_render_mode),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, title, description) ->
                DialogOption(
                    text = stringResource(title),
                    description = stringResource(description),
                    selected = value == selectedMode,
                    onClick = { onModeSelected(value) },
                )
            }
        }
        DialogButtons {
            DialogButton(text = stringResource(Res.string.action_done), onClick = onDismiss)
        }
    }
}
