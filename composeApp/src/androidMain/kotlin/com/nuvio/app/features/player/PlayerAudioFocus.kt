package com.nuvio.app.features.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.audio.AudioFocusRequestCompat
import androidx.media3.common.audio.AudioManagerCompat
import androidx.media3.common.util.UnstableApi

internal val playbackAudioAttributes: AudioAttributes = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
    .build()

@OptIn(UnstableApi::class)
internal class PlayerAudioFocus(private val context: Context, onLoss: () -> Unit) {
    private val audioManager = AudioManagerCompat.getAudioManager(context)
    private val request = AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN)
        .setAudioAttributes(playbackAudioAttributes)
        .setOnAudioFocusChangeListener { focusChange ->
            if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                onLoss()
            }
        }
        .build()

    /** Z: headphones or a speaker disconnected. The system moves the sound to the phone; pausing is up to the app. */
    private val outputLost = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) onLoss()
        }
    }
    private var listening = false

    fun request() {
        AudioManagerCompat.requestAudioFocus(audioManager, request)
        if (listening) return
        listening = true
        ContextCompat.registerReceiver(
            context,
            outputLost,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    fun abandon() {
        AudioManagerCompat.abandonAudioFocusRequest(audioManager, request)
        if (!listening) return
        listening = false
        context.unregisterReceiver(outputLost)
    }
}
