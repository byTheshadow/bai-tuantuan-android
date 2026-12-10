package com.baituantuan.pet.engine

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AiConversationMemoryTest {
    @Before fun reset() = AiConversationMemory.clear()
    @After fun clear() = AiConversationMemory.clear()

    @Test fun retryOfEvictedAnswerDoesNotAppendOrOverwriteIdenticalRecentText() {
        AiConversationMemory.add(OpenAiCompatibleGateway.ChatTurn("assistant", "same", "old"))
        repeat(20) { AiConversationMemory.add(OpenAiCompatibleGateway.ChatTurn("assistant", "same", "recent-$it")) }
        val before = AiConversationMemory.snapshot()
        AiConversationMemory.replaceAssistant("old", "replacement")
        assertEquals(20, before.size)
        assertEquals(before, AiConversationMemory.snapshot())
        AiConversationMemory.replaceAssistant("recent-5", "replacement")
        assertEquals("replacement", AiConversationMemory.snapshot()[5].content)
        assertEquals("same", AiConversationMemory.snapshot().last().content)
    }
}
