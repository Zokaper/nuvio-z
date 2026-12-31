package com.nuvio.app.core.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics

/** Nuvio Z: what shared code needs to know about being used with a remote. */
internal object RemoteInput {
    /** True on a TV, where arrows and OK are all there is. Set by Android at start. */
    var isTelevision by mutableStateOf(false)

    /** True while the player's picture is what the remote acts on, rather than one of its buttons. */
    var pictureSelected by mutableStateOf(false)

    /** How many [nuvioRemoteModal] surfaces are up, and a number that changes when one comes or goes. */
    var modals by mutableIntStateOf(0)
    var modalGeneration = 0
}

/**
 * For content that stays composed while something else is on screen: arrows cannot select it and a
 * screen reader does not read it. The counterpart of [nuvioBlockPointerEvents] for touch.
 */
internal fun Modifier.nuvioBlockFocus(): Modifier =
    clearAndSetSemantics {}
        .focusProperties { onEnter = { cancelFocusChange() } }
        .focusGroup()

/** Marks what [nuvioRemoteModal] covers. True when its first element should be selected at once. */
internal val RemoteModalKey = SemanticsPropertyKey<Boolean>("NuvioRemoteModal")

/**
 * For a surface drawn over the page in the same window, such as a side panel or a loading screen:
 * the arrows stay inside it. The counterpart of [nuvioConsumePointerEvents] for touch. A `Dialog`
 * does not need it.
 */
internal fun Modifier.nuvioRemoteModal(selectFirst: Boolean = true): Modifier =
    this then RemoteModalElement(selectFirst)

private data class RemoteModalElement(val selectFirst: Boolean) : ModifierNodeElement<RemoteModalNode>() {
    override fun create() = RemoteModalNode(selectFirst)

    override fun update(node: RemoteModalNode) {
        node.selectFirst = selectFirst
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "nuvioRemoteModal"
    }
}

private class RemoteModalNode(var selectFirst: Boolean) : Modifier.Node(), SemanticsModifierNode {
    override fun SemanticsPropertyReceiver.applySemantics() {
        set(RemoteModalKey, selectFirst)
    }

    override fun onAttach() {
        RemoteInput.modals++
        RemoteInput.modalGeneration++
    }

    override fun onDetach() {
        RemoteInput.modals--
        RemoteInput.modalGeneration++
    }
}
