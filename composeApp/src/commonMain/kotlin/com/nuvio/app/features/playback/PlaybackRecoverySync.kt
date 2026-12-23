package com.nuvio.app.features.playback

import com.nuvio.app.core.sync.ZProfileSyncContributor
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal object PlaybackRecoverySync : ZProfileSyncContributor {
    private const val SWITCH_WHEN_STALLING = "switch_when_stalling"

    override val key: String = "playback_recovery"

    override val observed: StateFlow<*> get() = PlaybackRecoveryRepository.uiState

    override fun ensureLoaded() = PlaybackRecoveryRepository.ensureLoaded()

    override fun export(): JsonElement = buildJsonObject {
        put(SWITCH_WHEN_STALLING, PlaybackRecoveryRepository.uiState.value.switchWhenStalling)
    }

    override fun applyFromSync(element: JsonElement?) {
        val enabled = (element as? JsonObject)?.get(SWITCH_WHEN_STALLING)?.jsonPrimitive?.booleanOrNull ?: return
        PlaybackRecoveryRepository.setSwitchWhenStalling(enabled)
    }
}
