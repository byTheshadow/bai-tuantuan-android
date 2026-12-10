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
    fun replaceAssistant(id: String, newContent: String) {
        val index = turns.indexOfLast { it.role == "assistant" && it.id == id }
        if (index >= 0) turns[index] = turns[index].copy(content = newContent)
        // A retried UI message may already be outside the bounded API memory.
        // Do not append its old answer to the current conversation.
    }

    @Synchronized
    fun clear() {
        turns.clear()
    }
}
