package com.baituantuan.pet.engine

import android.media.AudioManager
import android.media.ToneGenerator

class AndroidFeedbackPlayer(
    @Volatile var soundEnabled: Boolean = true
) : SoundEffectPlayer {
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
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35).startTone(tone, 90) }
    }
}
