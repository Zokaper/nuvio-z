package com.nuvio.app.features.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import com.nuvio.app.features.social.SocialPopup
import com.nuvio.app.features.social.SocialPopupCard
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioTypeScale
import com.nuvio.app.core.ui.nuvioWindowClass
import com.nuvio.app.features.profiles.parseHexColor

/** The pill's buttons, in drawing order; each is the command the bridge chose for it. */
internal fun mobilePartyStatusActions(status: PartyStatusBridgeState): List<MobilePartyAction> = buildList {
    if (status.action.isNotBlank()) {
        add(MobilePartyAction(status.actionLabel, status.action, emphasis = MobilePartyActionEmphasis.Primary))
    }
    if (status.secondaryAction.isNotBlank()) {
        add(MobilePartyAction(status.secondaryActionLabel, status.secondaryAction))
    }
}

/**
 * The in-player social card's buttons. `socialNotificationActions` carries lower-cased
 * `SocialNotificationAction` names; each maps onto the event desktop's page sends for it, and the
 * card can always be dismissed.
 */
internal fun mobileSocialNotificationActions(actions: List<String>): List<MobilePartyAction> = buildList {
    if ("join" in actions) add(MobilePartyAction("Join", "socialNotificationJoin", emphasis = MobilePartyActionEmphasis.Primary))
    if ("accept" in actions) add(MobilePartyAction("Accept", "socialNotificationAccept", emphasis = MobilePartyActionEmphasis.Primary))
    if ("decline" in actions) add(MobilePartyAction("Decline", "socialNotificationDecline"))
    add(MobilePartyAction("Dismiss", "socialNotificationDismiss"))
}

/**
 * The status pill's shape for one frame: which density it is drawn at, where it sits, and which of
 * its optional lines it carries.
 *
 * Pure, so the rules below are asserted by a test rather than by looking at a phone.
 */
internal data class MobilePartyStatusLayout(
    /** The chrome has faded: smaller, dimmer, one line. */
    val compact: Boolean,
    /** Sitting in the gesture pill's 40dp slot rather than under the title row. */
    val raised: Boolean,
    val showDetail: Boolean,
    val showActions: Boolean,
    /**
     * The chrome is up on a short (landscape) surface: the pill sits higher and its buttons share
     * the sentence's row, so it stays one row tall.
     *
     * WARN **A landscape phone has about 100dp between the title block and the transport row.**
     * At 96dp below the top inset, a pill whose buttons wrap under the sentence is ~88dp tall and
     * lands on the play/pause button - seen on an S25 at 891x411dp. The render harness draws no
     * transport controls, so it never showed.
     */
    val singleRow: Boolean = false,
)

internal fun mobilePartyStatusLayout(
    status: PartyStatusBridgeState,
    controlsVisible: Boolean,
    locked: Boolean,
    gestureFeedbackShowing: Boolean,
    shortSurface: Boolean,
): MobilePartyStatusLayout {
    // A locked player draws no chrome whatever `controlsVisible` says, so it gets the compact pill.
    // Z: a question about the source comes up while the controls are hidden, so it keeps its buttons and says
    // what it would switch to.
    // The same goes for what became of the subtitles.
    val asksAboutSource = status.standsAlone()
    val compact = locked || (!controlsVisible && !asksAboutSource)
    return MobilePartyStatusLayout(
        compact = compact,
        // The 40dp slot is the gesture pill's, and it is only free while no gesture is running.
        // Gesture feedback is the higher-priority transient and clears itself in 900ms.
        raised = compact && !gestureFeedbackShowing,
        // On a landscape phone the second line is what would reach down towards the scrub bar.
        showDetail = !compact && (!shortSurface || asksAboutSource) && status.detail.isNotBlank(),
        showActions = !compact && !locked && mobilePartyStatusActions(status).isNotEmpty(),
        singleRow = !compact && shortSurface,
    )
}

/** What the pill's leading chip draws when nobody is named in the status. */
internal enum class PartyStatusGlyph { Sync, Waiting, Offline, Paused, JoinRequest, Problem, Party }

/** [PartyStatusBridgeState.kind] carries a `PartyStatusKind` name; unknown names fall back to [PartyStatusGlyph.Party]. */
internal fun partyStatusGlyph(kind: String): PartyStatusGlyph = when (kind) {
    "SourceActivity", "MatchingSource", "CatchingUp", "SwitchingEpisode", "Reconnected" -> PartyStatusGlyph.Sync
    "HostChoosingSource", "WaitingForSources", "WaitingForBuffering", "WaitingForAway",
    "EveryoneWaitingOnYou", "HostBuffering", "WaitingForHostStart", "HostInLobby" -> PartyStatusGlyph.Waiting
    "Reconnecting", "Offline", "HostOffline" -> PartyStatusGlyph.Offline
    "PausedBy" -> PartyStatusGlyph.Paused
    "IncomingJoinRequest", "OutgoingJoinRequest" -> PartyStatusGlyph.JoinRequest
    "SourceNotFound", "VersionTooShort" -> PartyStatusGlyph.Problem
    else -> PartyStatusGlyph.Party
}

/**
 * The party's status pill and the in-player social card, stacked at the top centre so neither can
 * sit on the other. Desktop draws both on its native controls page from the same
 * [PlayerControlsState] fields; this is their phone rendering.
 *
 * The pill stays up when the chrome fades — a player held still because it is waiting on somebody
 * has to say so — but its buttons, like every other control, are withheld while the player is
 * locked. With the chrome gone it compacts and rises into the gesture pill's slot, so the message
 * sits where the eye already expects HUD instead of floating over an empty frame.
 */
@Composable
internal fun BoxScope.MobilePartyOverlays(
    partyStatus: PartyStatusBridgeState,
    state: PlayerControlsState,
    locked: Boolean,
    controlsVisible: Boolean,
    gestureFeedbackShowing: Boolean,
    horizontalSafePadding: Dp,
    /** What the in-player social card shows; null hides it. */
    socialCard: SocialPopup?,
    onDismissSocialCard: () -> Unit,
    onEvent: (String, Double) -> Boolean,
) {
    // Only for the window's height; it draws nothing and takes no input of its own.
    BoxWithConstraints(Modifier.matchParentSize()) {
        val shortSurface = nuvioWindowClass().isShortSurface
        val layout = mobilePartyStatusLayout(
            status = partyStatus,
            controlsVisible = controlsVisible,
            locked = locked,
            gestureFeedbackShowing = gestureFeedbackShowing,
            shortSurface = shortSurface,
        )
        val top by animateDpAsState(
            targetValue = when {
                layout.raised -> 40.dp
                layout.singleRow -> 64.dp
                else -> 96.dp
            },
            animationSpec = tween(NuvioTokens.Motion.normalMillis, easing = NuvioTokens.Motion.standard),
            label = "partyStatusTop",
        )
        AnimatedVisibility(
            visible = partyStatus.visible && partyStatus.kind == SUBTITLE_SYNC_SMALL,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Top))
                .padding(horizontal = horizontalSafePadding)
                // Under the row of buttons while the controls are up.
                .padding(top = if (controlsVisible && !locked) 64.dp else 16.dp, end = 16.dp),
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.62f)),
                contentAlignment = Alignment.Center,
            ) { TurningSyncIcon(18.dp) }
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Top))
                .padding(horizontal = horizontalSafePadding)
                .padding(top = top)
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (partyStatus.visible && partyStatus.kind != SUBTITLE_SYNC_SMALL) {
                StatusPill(partyStatus, layout, onEvent = onEvent)
            }
            // Held across the exit, so the card fades out showing what it showed.
            var shownCard by remember { mutableStateOf(socialCard) }
            if (socialCard != null) shownCard = socialCard
            AnimatedVisibility(
                visible = state.z.socialNotificationVisible && socialCard != null && !locked,
                enter = slideInVertically { -it / 2 } + fadeIn(),
                exit = fadeOut(),
            ) {
                shownCard?.let { card ->
                    SocialNotificationCard(
                        card = card,
                        actions = state.z.socialNotificationActions,
                        inline = shortSurface,
                        onDismiss = onDismissSocialCard,
                        onEvent = onEvent,
                    )
                }
            }
        }
    }
}

/**
 * The gesture pill's anatomy — a 28dp leading chip, then white text on `Black @ 0.75` — so the two
 * HUD surfaces read as one family. Severity lives in the chip and its dot, never in the sentence:
 * an amber sentence reads as a warning banner, not as player chrome.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatusPill(
    status: PartyStatusBridgeState,
    layout: MobilePartyStatusLayout,
    onEvent: (String, Double) -> Boolean,
) {
    val tokens = MaterialTheme.nuvio
    val toneColor = when (status.tone) {
        "waiting", "warning" -> tokens.colors.warning
        "error" -> tokens.colors.danger
        else -> null
    }
    val motion = tween<Float>(NuvioTokens.Motion.normalMillis, easing = NuvioTokens.Motion.standard)
    val scale by animateFloatAsState(if (layout.compact) 0.88f else 1f, motion, label = "partyStatusScale")
    val backgroundAlpha by animateFloatAsState(if (layout.compact) 0.62f else 0.75f, motion, label = "partyStatusAlpha")
    val actions = if (layout.showActions) mobilePartyStatusActions(status) else emptyList()
    Surface(
        color = Color.Black.copy(alpha = backgroundAlpha),
        contentColor = Color.White,
        shape = RoundedCornerShape(if (actions.isEmpty()) 24.dp else 20.dp),
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0.5f, 0f)
        },
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .animateContentSize(tween(NuvioTokens.Motion.normalMillis, easing = NuvioTokens.Motion.standard)),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (status.kind.startsWith("SubtitleSync")) SubtitleSyncChip(status.kind) else StatusChip(status, toneColor)
                Column(Modifier.weight(1f, fill = false)) {
                    Text(
                        text = status.text,
                        color = Color.White,
                        style = MaterialTheme.nuvioTypeScale.bodyLg.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = if (layout.compact || layout.singleRow) 1 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // The second line, dimmed: what happened is the headline, what is being done
                    // about it reads as the subordinate clause it is.
                    if (layout.showDetail) {
                        Text(
                            text = status.detail,
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.nuvioTypeScale.bodyMd,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (layout.singleRow && actions.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        actions.forEach { OverlayButton(it, onEvent) }
                    }
                }
            }
            if (!layout.singleRow && actions.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.align(Alignment.End),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    actions.forEach { OverlayButton(it, onEvent) }
                }
            }
        }
    }
}

@Composable
private fun TurningSyncIcon(size: Dp) {
    val angle by rememberInfiniteTransition(label = "subtitle_sync").animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1_400, easing = LinearEasing)),
        label = "subtitle_sync_angle",
    )
    Icon(Icons.Rounded.Sync, contentDescription = null, tint = Color.White, modifier = Modifier.size(size).graphicsLayer { rotationZ = angle })
}

@Composable
private fun SubtitleSyncChip(kind: String) {
    val colors = MaterialTheme.nuvio.colors
    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
        if (kind == SUBTITLE_SYNC_BUSY) {
            TurningSyncIcon(20.dp)
        } else {
            val done = kind == SUBTITLE_SYNC_DONE
            Box(Modifier.size(22.dp).clip(CircleShape).background(if (done) colors.success else colors.warning), contentAlignment = Alignment.Center) {
                Icon(
                    if (done) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
                    contentDescription = null,
                    tint = if (done) Color.White else Color.Black,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/**
 * The person the status is about when it names one — the bridge has always carried them — and
 * otherwise a glyph for what is happening. A 6dp dot on the chip's corner carries the tone.
 */
@Composable
private fun StatusChip(status: PartyStatusBridgeState, toneColor: Color?) {
    val person = status.people.firstOrNull()
    Box(Modifier.size(28.dp)) {
        if (person != null) {
            Box(
                Modifier.fillMaxSize().clip(CircleShape).background(parseHexColor(person.colorHex)),
                contentAlignment = Alignment.Center,
            ) {
                // Under the image, so a URL that fails to load still leaves the initial.
                Text(
                    person.name.trim().take(1).uppercase(),
                    style = MaterialTheme.nuvioTypeScale.bodyMd.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                if (person.avatarUrl.isNotBlank()) {
                    NuvioAsyncImage(
                        model = person.avatarUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(toneColor?.copy(alpha = 0.22f) ?: Color.White.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when (partyStatusGlyph(status.kind)) {
                        PartyStatusGlyph.Sync -> Icons.Rounded.Sync
                        PartyStatusGlyph.Waiting -> Icons.Rounded.HourglassTop
                        PartyStatusGlyph.Offline -> Icons.Rounded.WifiOff
                        PartyStatusGlyph.Paused -> Icons.Rounded.Pause
                        PartyStatusGlyph.JoinRequest -> Icons.Rounded.PersonAdd
                        PartyStatusGlyph.Problem -> Icons.Rounded.ErrorOutline
                        PartyStatusGlyph.Party -> Icons.Rounded.Groups
                    },
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        if (toneColor != null) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .padding(1.dp)
                    .clip(CircleShape)
                    .background(toneColor),
            )
        }
    }
}

/**
 * The in-player social card: the phone's in-app banner (2026-10-18, design A of `SocialJoinSheetHarness`),
 * so a notice looks the same over a video as anywhere else in the app. Its answer buttons sit inside the
 * banner on a short (landscape) surface, where a second row would land on the transport controls, and
 * under it otherwise. No Dismiss button: a swipe up dismisses, and a friend-started-watching card goes by
 * itself.
 */
@Composable
private fun SocialNotificationCard(
    card: SocialPopup,
    actions: List<String>,
    inline: Boolean,
    onDismiss: () -> Unit,
    onEvent: (String, Double) -> Boolean,
) {
    val buttons = mobileSocialNotificationActions(actions).filter { it.event != "socialNotificationDismiss" }
    var dragY by remember(card.key) { mutableFloatStateOf(0f) }
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = dragY.coerceAtMost(0f) }
            .shadow(12.dp, SocialCardShape)
            .clip(SocialCardShape)
            .background(Color(0xFF17181C))
            .pointerInput(card.key) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragY < -24.dp.toPx()) onDismiss()
                        dragY = 0f
                    },
                    onDragCancel = { dragY = 0f },
                ) { _, dy -> dragY += dy }
            },
    ) {
        SocialPopupCard(
            card,
            compact = true,
            trailing = if (inline && buttons.isNotEmpty()) {
                { buttons.forEach { CardButton(it, onEvent) } }
            } else {
                null
            },
        )
        if (!inline && buttons.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                buttons.forEach { CardButton(it, onEvent, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CardButton(action: MobilePartyAction, onEvent: (String, Double) -> Boolean, modifier: Modifier = Modifier) {
    val primary = action.emphasis == MobilePartyActionEmphasis.Primary
    Text(
        text = action.label,
        color = if (primary) Color.Black else Color.White,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(if (primary) Color.White else Color.White.copy(alpha = 0.16f))
            .clickable(role = Role.Button) { onEvent(action.event, action.value) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

private val SocialCardShape = RoundedCornerShape(14.dp)

@Composable
private fun OverlayButton(action: MobilePartyAction, onEvent: (String, Double) -> Boolean) {
    val tokens = MaterialTheme.nuvio
    val primary = action.emphasis == MobilePartyActionEmphasis.Primary
    Text(
        text = action.label,
        color = if (primary) tokens.colors.onAccent else Color.White,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (primary) tokens.colors.accent else Color.White.copy(alpha = 0.16f))
            .clickable(role = Role.Button) { onEvent(action.event, action.value) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
