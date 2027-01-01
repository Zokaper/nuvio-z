package com.nuvio.app.features.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioRemoteStart
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Where TorBox shows the account's key, for whoever shares theirs. */
private const val TorBoxApiKeySettingsUrl = "https://torbox.app/settings?section=account"

/** What somebody without TorBox is sent to; a TV shows it as a code to scan. */
internal const val TorBoxPlansUrl = "https://torbox.app/pricing"

/** Every callback the Sources page can fire. A class so the body's signature stays readable. */
internal class SetupSourcesActions(
    val onChoose: (SetupSourcesMode) -> Unit = {},
    val onTorBoxApiKeyChange: (String) -> Unit = {},
    val onSetUpWithKey: () -> Unit = {},
    /** Links TorBox with a code and sets the source up, for as long as it is being called. */
    val onLinkTorBox: suspend () -> Unit = {},
    val onManualUrlChange: (String) -> Unit = {},
    val onInstallManual: () -> Unit = {},
    /** Looks for settings from the user's other devices again, when that could not be done before. */
    val onImportRetry: (suspend () -> Unit)? = null,
)

/**
 * First setup's first page (simpler setup, 2027-01-01): where Nuvio Z plays from.
 *
 * Four rows, each a page of its own behind Back: their own TorBox account (approved with a code, so
 * nobody has to find a key), a key somebody shares with them, no TorBox yet, and their own add-on.
 * The first two end in the same recommended source, made without leaving the app; see
 * [AioStreamsRecommendedSetup] for how and [SetupSourcesController] for the rules.
 *
 * **Going on is always the footer** - Next once something can play, a quiet "Later" until then
 * (`setupAdvanceFor`). The heading above this follows the same state (`setupStepTitle`).
 */
@Composable
internal fun SetupSourcesBody(values: SetupPageValues, actions: SetupSourcesActions) {
    val state = values.sources
    when (state.mode) {
        SetupSourcesMode.Choice -> {
            actions.onImportRetry?.let { SourcesImportRetry(it) }
            when {
                values.sourceReady -> SourcesReady(values, actions)
                // An add-on is still loading: no verdict yet, so none is shown.
                values.sourcesStatus == SetupSourcesStatus.Checking ->
                    SourcesWaiting(stringResource(Res.string.setup_sources_checking))
                else -> SourcesWays(values, actions)
            }
        }
        SetupSourcesMode.Change -> {
            SourcesWays(values, actions)
            SetupFootnote(stringResource(Res.string.setup_sources_switch_note))
        }
        SetupSourcesMode.TorBoxAccount, SetupSourcesMode.SharedCode -> SourcesAccount(values, actions)
        SetupSourcesMode.SharedKey -> SourcesSharedKey(values, actions)
        SetupSourcesMode.NoTorBox -> SourcesNoTorBox(values, actions)
        SetupSourcesMode.Manual -> SourcesManual(values, actions)
    }
}

@Composable
private fun SourcesWays(values: SetupPageValues, actions: SetupSourcesActions) {
    SetupCards {
        SetupLinkRow(stringResource(Res.string.zsetup_sources_own), Modifier.nuvioRemoteStart()) {
            actions.onChoose(SetupSourcesMode.TorBoxAccount)
        }
        SetupLinkRow(stringResource(Res.string.zsetup_sources_shared)) {
            actions.onChoose(if (values.isTelevision) SetupSourcesMode.SharedCode else SetupSourcesMode.SharedKey)
        }
        SetupLinkRow(stringResource(Res.string.zsetup_sources_none)) { actions.onChoose(SetupSourcesMode.NoTorBox) }
        SetupLinkRow(stringResource(Res.string.zsetup_sources_other)) { actions.onChoose(SetupSourcesMode.Manual) }
    }
}

@Composable
private fun SourcesReady(values: SetupPageValues, actions: SetupSourcesActions) {
    val state = values.sources
    val ours = state.recovery != null || (state.configuredName == null && values.sourcesStatus == SetupSourcesStatus.Recommended)
    if (ours) {
        SetupCheckRow(
            title = stringResource(Res.string.zsetup_sources_ready_name),
            detail = stringResource(Res.string.zsetup_sources_ready_detail),
        )
    } else {
        SetupCheckRow(title = state.configuredName ?: values.existingSourceName.orEmpty(), detail = null)
    }
    Column {
        TextButton(onClick = { actions.onChoose(SetupSourcesMode.Change) }) {
            Text(stringResource(Res.string.zsetup_sources_change))
        }
        state.recovery?.let { SourcesRecovery(it) }
    }
}

// --- their own account -------------------------------------------------------------------------

/**
 * A phone or a computer opens TorBox with the code already in it; a TV shows the code, and the
 * picture beside this is the same link to scan. Either way the page carries on by itself.
 */
@Composable
private fun SourcesAccount(values: SetupPageValues, actions: SetupSourcesActions) {
    val state = values.sources
    val shared = state.mode == SetupSourcesMode.SharedCode
    val browser = LocalUriHandler.current
    var attempt by remember { mutableStateOf(0) }
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(attempt) {
        opened = false
        actions.onLinkTorBox()
    }
    if (state.busy) {
        SourcesWaiting(stringResource(Res.string.setup_sources_setting_up))
        return
    }
    SourcesFailure(state)
    when (val link = state.torBoxLink ?: TorBoxLinkState.Starting) {
        TorBoxLinkState.Starting -> SourcesWaiting(stringResource(Res.string.setup_sources_link_starting))
        is TorBoxLinkState.Waiting -> {
            if (values.isTelevision) {
                SourcesCode(link.code, shared)
            } else {
                Button(
                    onClick = {
                        opened = true
                        runCatching { browser.openUri(link.link) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(Res.string.zsetup_sources_open_torbox)) }
                SetupFootnote(stringResource(Res.string.zsetup_sources_code_hint, link.code))
            }
            if (values.isTelevision || opened) SourcesWaiting(
                stringResource(if (shared) Res.string.zsetup_sources_waiting_shared else Res.string.zsetup_sources_waiting),
            )
        }
        is TorBoxLinkState.Ended -> {
            SetupParagraph(
                stringResource(if (link.expired) Res.string.setup_sources_link_expired else Res.string.setup_sources_link_failed),
            )
            SourcesNewCode { attempt++ }
        }
        TorBoxLinkState.Used -> SourcesNewCode { attempt++ }
    }
    TextButton(onClick = { actions.onChoose(SetupSourcesMode.SharedKey) }) {
        Text(stringResource(if (values.isTelevision) Res.string.zsetup_sources_type_key else Res.string.zsetup_sources_use_key))
    }
}

@Composable
private fun SourcesNewCode(onClick: () -> Unit) {
    Button(onClick = onClick) { Text(stringResource(Res.string.setup_sources_link_again)) }
}

@Composable
private fun SourcesCode(code: String, shared: Boolean) {
    val colors = MaterialTheme.nuvio.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(if (shared) Res.string.zsetup_sources_code_shared else Res.string.zsetup_sources_code),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Text(
            code,
            style = MaterialTheme.typography.displaySmall,
            letterSpacing = 4.sp,
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
        )
    }
}

// --- a shared key ------------------------------------------------------------------------------

@Composable
private fun SourcesSharedKey(values: SetupPageValues, actions: SetupSourcesActions) {
    val state = values.sources
    SourcesPasteField(
        value = state.torBoxApiKey,
        placeholder = stringResource(Res.string.zsetup_sources_key),
        onValueChange = actions.onTorBoxApiKeyChange,
        canPaste = !values.isTelevision,
        enabled = !state.busy,
        secret = true,
    )
    SourcesFailure(state)
    SourcesSubmit(
        label = stringResource(Res.string.zsetup_sources_set_up),
        busy = state.busy,
        enabled = state.torBoxApiKey.isNotBlank(),
        onClick = actions.onSetUpWithKey,
    )
    if (state.busy) {
        SetupParagraph(stringResource(Res.string.setup_sources_setting_up))
    } else {
        SourcesKeyHint()
    }
}

/** For whoever is sharing: where their key is. The app never keeps it. */
@Composable
private fun SourcesKeyHint() {
    val colors = MaterialTheme.nuvio.colors
    val where = stringResource(Res.string.zsetup_sources_key_where)
    val link = stringResource(Res.string.zsetup_sources_key_where_link)
    Text(
        text = buildAnnotatedString {
            append(where)
            append(" ")
            withLink(
                LinkAnnotation.Url(
                    url = TorBoxApiKeySettingsUrl,
                    styles = TextLinkStyles(
                        SpanStyle(
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline,
                        ),
                    ),
                ),
            ) { append(link) }
            append(".")
        },
        style = MaterialTheme.typography.bodySmall,
        color = colors.textMuted,
    )
}

// --- no TorBox yet -----------------------------------------------------------------------------

@Composable
private fun SourcesNoTorBox(values: SetupPageValues, actions: SetupSourcesActions) {
    val browser = LocalUriHandler.current
    // A TV has no browser worth sending anybody to: the picture beside this is the link to scan.
    if (!values.isTelevision) {
        Button(onClick = { runCatching { browser.openUri(TorBoxPlansUrl) } }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.zsetup_sources_open_torbox))
        }
    }
    SetupParagraph(stringResource(Res.string.zsetup_sources_none_wait))
    SetupLinkRow(stringResource(Res.string.zsetup_sources_have_plan)) { actions.onChoose(SetupSourcesMode.TorBoxAccount) }
}

// --- their own add-on --------------------------------------------------------------------------

@Composable
private fun SourcesManual(values: SetupPageValues, actions: SetupSourcesActions) {
    val state = values.sources
    SourcesPasteField(
        value = state.manualUrl,
        placeholder = "https://",
        onValueChange = actions.onManualUrlChange,
        canPaste = !values.isTelevision,
        enabled = !state.busy,
    )
    state.manualError?.let { error ->
        Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.nuvio.colors.danger)
    }
    SourcesSubmit(
        label = stringResource(Res.string.setup_sources_install),
        busy = state.busy,
        enabled = state.manualUrl.isNotBlank(),
        onClick = actions.onInstallManual,
    )
}

// --- the pieces --------------------------------------------------------------------------------

@Composable
private fun SourcesPasteField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    canPaste: Boolean,
    enabled: Boolean,
    secret: Boolean = false,
) {
    val clipboard = LocalClipboardManager.current
    NuvioInputField(
        value = value,
        onValueChange = { if (enabled) onValueChange(it) },
        placeholder = placeholder,
        modifier = Modifier.nuvioRemoteStart(),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        // Otherwise the keyboard learns the key, and offers words for it.
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Uri),
        trailingContent = if (!canPaste) {
            null
        } else {
            {
                TextButton(
                    onClick = { clipboard.getText()?.text?.trim()?.takeIf(String::isNotEmpty)?.let(onValueChange) },
                    enabled = enabled,
                ) { Text(stringResource(Res.string.zsetup_sources_paste)) }
            }
        },
    )
}

@Composable
private fun SourcesSubmit(label: String, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled && !busy, modifier = Modifier.fillMaxWidth()) {
        if (busy) {
            NuvioLoadingIndicator(color = MaterialTheme.nuvio.colors.textSecondary, modifier = Modifier.size(18.dp))
        } else {
            Text(label)
        }
    }
}

@Composable
private fun SourcesWaiting(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        NuvioLoadingIndicator(color = MaterialTheme.nuvio.colors.textSecondary, modifier = Modifier.size(18.dp))
        SetupParagraph(text)
    }
}

@Composable
private fun SourcesFailure(state: SetupSourcesState) {
    val colors = MaterialTheme.nuvio.colors
    val failure = state.recommendedFailure ?: return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(failure.messageRes), style = MaterialTheme.typography.bodyMedium, color = colors.danger)
        state.recommendedFailureDetail?.let { detail ->
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
    }
}

/**
 * ⚠ Collapsed by default and gone when the page is left. Nuvio never needs these again; they are
 * offered once for someone who wants to edit the config on the AIOStreams website, and that is the
 * only reason the generated password is shown anywhere at all.
 */
@Composable
internal fun SourcesRecovery(recovery: AioStreamsRecovery) {
    val colors = MaterialTheme.nuvio.colors
    var shown by remember { mutableStateOf(false) }
    TextButton(onClick = { shown = !shown }) {
        Text(
            stringResource(if (shown) Res.string.setup_sources_recovery_hide else Res.string.setup_sources_recovery_show),
            color = colors.textMuted,
        )
    }
    if (!shown) return
    Surface(color = colors.surfaceCard, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        SelectionContainer {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SetupParagraph(stringResource(Res.string.setup_sources_recovery_body))
                Text(recovery.configureUrl, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                RecoveryLine(stringResource(Res.string.setup_sources_recovery_uuid), recovery.uuid)
                RecoveryLine(stringResource(Res.string.setup_sources_recovery_password), recovery.password)
            }
        }
    }
}

@Composable
private fun RecoveryLine(label: String, value: String) {
    val colors = MaterialTheme.nuvio.colors
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
    }
}

/** One quiet line after the user's other devices could not be reached. Never a blocker. */
@Composable
private fun SourcesImportRetry(onRetry: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var foundNothing by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(if (foundNothing) Res.string.setup_import_retry_none else Res.string.setup_import_retry_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.nuvio.colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        if (!foundNothing) {
            TextButton(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        runCatching { onRetry() }
                        busy = false
                        // Still here means the retry did not import: nothing was found.
                        foundNothing = true
                    }
                },
            ) {
                Text(stringResource(if (busy) Res.string.setup_import_retry_busy else Res.string.setup_import_retry_action))
            }
        }
    }
}

private val RecommendedSourceFailure.messageRes: StringResource
    get() = when (this) {
        RecommendedSourceFailure.MissingKey -> Res.string.setup_sources_error_missing_key
        RecommendedSourceFailure.TemplateUnavailable -> Res.string.setup_sources_error_template
        RecommendedSourceFailure.TemplateUnsupported -> Res.string.setup_sources_error_template_unsupported
        RecommendedSourceFailure.InstanceUnavailable -> Res.string.setup_sources_error_instance
        RecommendedSourceFailure.Rejected -> Res.string.setup_sources_error_rejected
        RecommendedSourceFailure.RateLimited -> Res.string.setup_sources_error_rate_limited
        RecommendedSourceFailure.InstallFailed -> Res.string.setup_sources_error_install
    }
