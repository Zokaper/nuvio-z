package com.nuvio.app.features.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.DialogButtonStyle
import com.nuvio.app.core.ui.DialogButtons
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.isDesktop
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource

/** What the form can ask for. [ProblemReports] answers in the app, a harness with nothing. */
internal class ReportActions(
    val write: () -> Unit = {},
    val stopAsking: () -> Unit = {},
    val type: (String) -> Unit = {},
    val removeScreenshot: () -> Unit = {},
    val showWhatsSent: () -> Unit = {},
    val showLog: () -> Unit = {},
    val send: () -> Unit = {},
    val back: () -> Unit = {},
) {
    companion object {
        val live = ReportActions(
            write = ProblemReports::writeReport,
            stopAsking = { ProblemReports.setShakeEnabled(false); ProblemReports.close() },
            type = ProblemReports::setText,
            removeScreenshot = ProblemReports::removeScreenshot,
            showWhatsSent = ProblemReports::showWhatsSent,
            showLog = ProblemReports::showLog,
            send = ProblemReports::send,
            back = ProblemReports::back,
        )
    }
}

/**
 * All of "Report a problem", filling whatever it is put in: over the whole app on a phone, over the window on
 * a computer. Each platform only decides how to get it on top of everything, the player included.
 */
@Composable
internal fun ReportSurface(state: ReportUiState, actions: ReportActions, modifier: Modifier = Modifier) {
    val step = state.step ?: return
    val isPrompt = step == ReportStep.ShakePrompt || step == ReportStep.CrashPrompt
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        // A phone on its side: everything has to fit beside the title and Send.
        val low = maxHeight < 480.dp
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = if (isPrompt) 0.35f else 0.6f))
                .pointerInput(actions) { detectTapGestures { actions.back() } },
        )
        when {
            isPrompt -> Panel(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = if (wide) 32.dp else 88.dp).widthIn(max = 460.dp),
                MaterialTheme.nuvio.colors.surfaceCard,
            ) { Prompt(step, actions) }

            wide -> Panel(Modifier.align(Alignment.Center).statusBarsPadding().imePadding().padding(16.dp).widthIn(max = 520.dp)) {
                Step(step, state, actions, low)
            }

            else -> Panel(Modifier.align(Alignment.BottomCenter).statusBarsPadding().imePadding().navigationBarsPadding().padding(10.dp)) {
                Step(step, state, actions, low)
            }
        }
    }
}

@Composable
private fun Panel(modifier: Modifier, color: Color = MaterialTheme.nuvio.colors.surfaceDialog, content: @Composable ColumnScope.() -> Unit) {
    val tokens = MaterialTheme.nuvio
    Surface(
        modifier = modifier.fillMaxWidth()
            // A tap on the panel is not a tap beside it. Not `clickable`: that makes the whole form one button to a screen reader.
            .pointerInput(Unit) { detectTapGestures {} },
        shape = tokens.shapes.dialog,
        color = color,
        contentColor = tokens.colors.textPrimary,
        border = BorderStroke(tokens.borders.thin, tokens.colors.borderDefault),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), content = content)
    }
}

@Composable
private fun ColumnScope.Step(step: ReportStep, state: ReportUiState, actions: ReportActions, low: Boolean) {
    when (step) {
        ReportStep.WhatsSent -> WhatsSent(actions)
        ReportStep.Log -> LogText(state.log, actions)
        ReportStep.Sent -> Finished(Icons.Rounded.Check, stringResource(Res.string.report_sent_title), stringResource(Res.string.report_sent_body), actions)
        ReportStep.Saved -> Finished(Icons.Rounded.Schedule, stringResource(Res.string.report_saved_title), stringResource(Res.string.report_saved_body), actions)
        else -> Form(state, actions, low)
    }
}

@Composable
private fun ColumnScope.Prompt(step: ReportStep, actions: ReportActions) {
    val crashed = step == ReportStep.CrashPrompt
    Text(
        stringResource(if (crashed) Res.string.report_crash_title else Res.string.report_shake_title),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
    )
    Text(
        stringResource(if (crashed) Res.string.report_crash_body else Res.string.report_shake_body),
        modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.nuvio.colors.textSecondary,
    )
    DialogButtons {
        DialogButton(stringResource(if (crashed) Res.string.report_crash_no else Res.string.report_not_now), actions.back)
        DialogButton(stringResource(if (crashed) Res.string.report_crash_yes else Res.string.report_title), actions.write, style = DialogButtonStyle.Primary)
    }
    if (!crashed) Link(stringResource(Res.string.report_shake_off), actions.stopAsking, Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp))
}

@Composable
private fun ColumnScope.Form(state: ReportUiState, actions: ReportActions, low: Boolean) {
    val tokens = MaterialTheme.nuvio
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val focus = remember { FocusRequester() }
    // Coming back to a report half written: carry on at its end.
    var field by remember { mutableStateOf(TextFieldValue(state.text, TextRange(state.text.length))) }
    // A computer has no keyboard to slide over the form, so it can be ready to type.
    LaunchedEffect(Unit) { if (isDesktop) runCatching { focus.requestFocus() } }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        Heading(stringResource(Res.string.report_form_title), actions.back)
        OutlinedTextField(
            value = if (field.text == state.text) field else field.copy(text = state.text),
            onValueChange = { field = it; actions.type(it.text) },
            modifier = Modifier.fillMaxWidth().heightIn(min = if (low) 72.dp else if (typing) 92.dp else 150.dp, max = if (low) 96.dp else 220.dp).focusRequester(focus),
            enabled = !state.sending,
            shape = tokens.shapes.compactCard,
            placeholder = {
                Text(
                    stringResource(if (state.origin.textRequired) Res.string.report_form_hint else Res.string.report_form_hint_optional),
                    color = tokens.colors.textMuted, style = MaterialTheme.typography.bodyLarge,
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.colors.textPrimary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = tokens.colors.borderFocus,
                unfocusedBorderColor = tokens.colors.borderDefault,
                focusedContainerColor = tokens.colors.surfaceCard,
                unfocusedContainerColor = tokens.colors.surfaceCard,
                disabledContainerColor = tokens.colors.surfaceCard,
                cursorColor = tokens.colors.accent,
            ),
        )
        if (!typing) Attached(state, actions)
        if (state.failed) {
            Text(
                stringResource(Res.string.report_failed), modifier = Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodyMedium, color = tokens.colors.danger,
            )
        }
    }
    DialogButton(
        stringResource(if (state.sending) Res.string.report_sending else Res.string.report_send),
        actions.send,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
        style = DialogButtonStyle.Primary,
        enabled = state.canSend,
        loading = state.sending,
    )
}

@Composable
private fun Attached(state: ReportUiState, actions: ReportActions) {
    val tokens = MaterialTheme.nuvio
    val picture = remember(state.screenshot) { state.screenshot?.let { runCatching { it.decodeToImageBitmap() }.getOrNull() } }
    Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        if (picture != null) {
            Box {
                Image(
                    picture, contentDescription = stringResource(Res.string.report_screenshot),
                    modifier = Modifier.padding(top = 8.dp, end = 8.dp)
                        .size(width = if (picture.width > picture.height) 104.dp else 60.dp, height = 64.dp)
                        .clip(RoundedCornerShape(NuvioTokens.Radius.lg)),
                    contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
                )
                // The cross is small; what takes the tap is not.
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-12).dp).size(48.dp).clip(CircleShape)
                        .clickable(enabled = !state.sending, role = Role.Button, onClick = actions.removeScreenshot),
                    Alignment.Center,
                ) {
                    Box(Modifier.size(24.dp).background(tokens.colors.accent, CircleShape), Alignment.Center) {
                        Icon(Icons.Rounded.Close, stringResource(Res.string.report_remove_screenshot), Modifier.size(16.dp), tokens.colors.onAccent)
                    }
                }
            }
        }
        Column {
            Text(
                stringResource(if (picture != null) Res.string.report_attached_both else Res.string.report_attached_log),
                style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textSecondary,
            )
            Link(stringResource(Res.string.report_see_whats_sent), actions.showWhatsSent, Modifier.offset(x = (-6).dp))
        }
    }
}

@Composable
private fun ColumnScope.WhatsSent(actions: ReportActions) {
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        Heading(stringResource(Res.string.report_whats_sent_title), actions.back)
        Fact(stringResource(Res.string.report_whats_sent_report), stringResource(Res.string.report_whats_sent_report_body))
        Fact(stringResource(Res.string.report_whats_sent_log), stringResource(Res.string.report_whats_sent_log_body))
        Fact(stringResource(Res.string.report_whats_sent_device), stringResource(Res.string.report_whats_sent_device_body))
        Fact(stringResource(Res.string.report_whats_sent_never), stringResource(Res.string.report_whats_sent_never_body))
    }
    DialogButtons {
        DialogButton(stringResource(Res.string.report_read_log), actions.showLog)
        DialogButton(stringResource(Res.string.report_back), actions.back, style = DialogButtonStyle.Primary)
    }
}

@Composable
private fun Fact(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    Text(
        body, modifier = Modifier.padding(top = 2.dp, bottom = 14.dp),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.nuvio.colors.textSecondary,
    )
}

@Composable
private fun ColumnScope.LogText(log: String?, actions: ReportActions) {
    Heading(stringResource(Res.string.report_log_title), actions.back)
    val lines = remember(log) { log?.lines().orEmpty() }
    LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth()) {
        if (log != null && log.isBlank()) item { Text(stringResource(Res.string.report_log_empty), color = MaterialTheme.nuvio.colors.textSecondary) }
        items(lines) { line ->
            Text(line, Modifier.padding(vertical = 2.dp), MaterialTheme.nuvio.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
    DialogButton(stringResource(Res.string.report_back), actions.back, Modifier.fillMaxWidth().padding(top = 14.dp), DialogButtonStyle.Primary)
}

@Composable
private fun ColumnScope.Finished(icon: ImageVector, title: String, body: String, actions: ReportActions) {
    val tokens = MaterialTheme.nuvio
    Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).size(52.dp).background(tokens.colors.accent, CircleShape), Alignment.Center) {
        Icon(icon, contentDescription = null, Modifier.size(30.dp), tokens.colors.onAccent)
    }
    Text(
        title, Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
    )
    Text(
        body, Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 18.dp),
        color = tokens.colors.textSecondary, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
    )
    DialogButton(stringResource(Res.string.report_done), actions.back, Modifier.fillMaxWidth(), DialogButtonStyle.Primary)
}

@Composable
private fun Heading(title: String, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        IconButton(onClose, Modifier.offset(x = 12.dp).size(48.dp)) {
            Icon(Icons.Rounded.Close, stringResource(Res.string.action_close), tint = MaterialTheme.nuvio.colors.textSecondary)
        }
    }
}

@Composable
private fun Link(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.Underline),
        color = MaterialTheme.nuvio.colors.textPrimary,
    )
}
