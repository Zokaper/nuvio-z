package com.nuvio.app.features.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Saved per profile, and synced as its own payload rather than inside the player settings. */
@Serializable
data class PlaybackRecoveryPreferences(
    /** Whether a source that keeps stopping is switched, or offered to be. */
    val switchWhenStalling: Boolean = true,
)

internal expect object PlaybackRecoveryStorage {
    fun loadPayload(): String?
    fun savePayload(payload: String)
}

object PlaybackRecoveryRepository {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _uiState = MutableStateFlow(PlaybackRecoveryPreferences())
    val uiState: StateFlow<PlaybackRecoveryPreferences> = _uiState.asStateFlow()

    private var hasLoaded = false

    fun ensureLoaded() {
        if (!hasLoaded) loadFromDisk()
    }

    fun onProfileChanged() = loadFromDisk()

    fun clearLocalState() {
        hasLoaded = false
        _uiState.value = PlaybackRecoveryPreferences()
    }

    fun setSwitchWhenStalling(enabled: Boolean) {
        ensureLoaded()
        if (_uiState.value.switchWhenStalling == enabled) return
        _uiState.value = _uiState.value.copy(switchWhenStalling = enabled)
        PlaybackRecoveryStorage.savePayload(json.encodeToString(_uiState.value))
    }

    private fun loadFromDisk() {
        hasLoaded = true
        val payload = PlaybackRecoveryStorage.loadPayload().orEmpty().trim()
        _uiState.value = payload.takeIf { it.isNotEmpty() }
            ?.let { runCatching { json.decodeFromString<PlaybackRecoveryPreferences>(it) }.getOrNull() }
            ?: PlaybackRecoveryPreferences()
    }
}
