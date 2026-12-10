package com.baituantuan.pet.engine

import android.media.AudioManager
import android.media.ToneGenerator

class AndroidFeedbackPlayer(
    @Volatile var soundEnabled: Boolean = true
) : SoundEffectPlayer {
    private var toneGenerator: ToneGenerator? = null

    override fun play(effect: String) {
        if (!soundEnabled) return
        val tone = when (effect) {
            "tap" -> ToneGenerator.TONE_PROP_BEEP
            "pat_head" -> ToneGenerator.TONE_PROP_ACK
            "pout" -> ToneGenerator.TONE_PROP_NACK
            "reminder" -> ToneGenerator.TONE_PROP_ACK
            "success" -> ToneGenerator.TONE_PROP_BEEP2
            else -> ToneGenerator.TONE_PROP_ACK
        }
        synchronized(this) {
            val generator = toneGenerator ?: runCatching {
                ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35)
            }.getOrNull()?.also { toneGenerator = it }
            runCatching { generator?.startTone(tone, 90) }
        }
    }

    fun release() {
        synchronized(this) {
            runCatching { toneGenerator?.release() }
            toneGenerator = null
        }
    }
}
