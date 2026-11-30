package com.baituantuan.pet.engine

import com.baituantuan.pet.data.PetState

data class SpeechLine(
    val id: String,
    val text: String,
    val emotionTags: List<String> = emptyList(),
    val stateChanges: Map<String, Int> = emptyMap()
)
interface SpeechEngine { fun choose(trigger: String, state: PetState, userInitiated: Boolean): SpeechLine? }
interface ReminderEngine { fun canProactivelySpeak(nowMinutes: Int, quietHours: Boolean): Boolean }
interface SoundEffectPlayer { fun play(effect: String) }
data class FutureChatRequest(val text: String, val state: PetState, val userName: String?)
data class FutureChatResponse(val text: String, val emotion: String, val animation: String, val stateChanges: Map<String, Int>)
interface AiGateway { suspend fun chat(request: FutureChatRequest): FutureChatResponse? }
