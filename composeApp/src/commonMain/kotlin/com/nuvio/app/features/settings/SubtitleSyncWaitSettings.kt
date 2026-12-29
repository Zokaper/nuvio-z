package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioSegment
import com.nuvio.app.core.ui.NuvioSegmentedChoice
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.autosync.AutoSyncPreferencesRepository
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.zsubsync_wait_description
import nuvio.composeapp.generated.resources.zsubsync_wait_off
import nuvio.composeapp.generated.resources.zsubsync_wait_title
import nuvio.composeapp.generated.resources.zsubsync_wait_up_to
import org.jetbrains.compose.resources.stringResource

/** Off, or the longest the start may be held. Shared by Settings and Advanced Setup. */
@Composable
internal fun SubtitleSyncWaitChoice(modifier: Modifier = Modifier) {
    val seconds by remember {
        AutoSyncPreferencesRepository.ensureLoaded()
        AutoSyncPreferencesRepository.waitForSyncSeconds
    }.collectAsStateWithLifecycle()
    NuvioSegmentedChoice(
        segments = AutoSyncPreferencesRepository.waitForSyncOptions.map { option ->
            NuvioSegment(
                if (option == 0) stringResource(Res.string.zsubsync_wait_off) else stringResource(Res.string.zsubsync_wait_up_to, option),
                option,
            )
        },
        selected = seconds,
        onSelected = AutoSyncPreferencesRepository::setWaitForSyncSeconds,
        modifier = modifier,
    )
}

/** "Wait for subtitle sync before playing", under the two sync settings and only while syncing is on. */
@Composable
internal fun SubtitleSyncWaitSettingsRow(isTablet: Boolean, enabled: Boolean) {
    val autoSyncOn by remember {
        AutoSyncPreferencesRepository.ensureLoaded()
        AutoSyncPreferencesRepository.preferredSubtitleAutoSyncOnStart
    }.collectAsStateWithLifecycle()
    if (!autoSyncOn || !enabled) return
    val tokens = MaterialTheme.nuvio
    val words: @Composable (Modifier) -> Unit = { place ->
        Column(place, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(Res.string.zsubsync_wait_title),
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = stringResource(Res.string.zsubsync_wait_description),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textMuted,
            )
        }
    }
    SettingsGroupDivider(isTablet = isTablet)
    if (isTablet) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            words(Modifier.weight(1f))
            SubtitleSyncWaitChoice(Modifier.width(300.dp))
        }
    } else {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            words(Modifier)
            SubtitleSyncWaitChoice()
        }
    }
}
