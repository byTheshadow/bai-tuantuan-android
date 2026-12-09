package com.baituantuan.pet.engine

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Process-local conversation memory shared by the full chat and overlay quick chat. */
object AiConversationMemory {
    private const val MAX_TURNS = 20
    private val turns = ArrayDeque<OpenAiCompatibleGateway.ChatTurn>()
    private val requestMutex = Mutex()

    suspend fun <T> withRequestLock(block: suspend () -> T): T = requestMutex.withLock { block() }

    @Synchronized
    fun snapshot(): List<OpenAiCompatibleGateway.ChatTurn> = turns.toList()

    @Synchronized
    fun add(turn: OpenAiCompatibleGateway.ChatTurn) {
        turns.addLast(turn)
        while (turns.size > MAX_TURNS) turns.removeFirst()
    }

    @Synchronized
    fun replaceLastAssistant(oldContent: String, newContent: String) {
        val index = turns.indexOfLast { it.role == "assistant" && it.content == oldContent }
        if (index >= 0) turns[index] = OpenAiCompatibleGateway.ChatTurn("assistant", newContent)
        else add(OpenAiCompatibleGateway.ChatTurn("assistant", newContent))
    }

    @Synchronized
    fun clear() {
        turns.clear()
    }
}
