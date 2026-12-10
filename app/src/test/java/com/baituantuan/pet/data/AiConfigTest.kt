package com.baituantuan.pet.data

import org.junit.Assert.*
import org.junit.Test

class AiConfigTest {
    @Test fun acceptsHttpsAndNormalizesEndpointSuffixes() {
        assertTrue(AiConfig.isSecureBaseUrl(" https://example.com:8443/v1/models/ "))
        assertEquals("https://example.com/v1", AiConfig.normalizeBaseUrl("https://example.com/v1/CHAT/COMPLETIONS"))
    }

    @Test fun rejectsCleartextAndAmbiguousCredentialDestinations() {
        listOf("http://example.com/v1", "https://", "https://user:pass@example.com/v1",
            "https://example.com/v1?redirect=http://evil.test", "https://example.com/#fragment",
            "https://example.com:99999", "file:///tmp/test").forEach {
            assertFalse(it, AiConfig.isSecureBaseUrl(it))
        }
    }

    @Test fun legacyHttpAndUnreadableKeyRemainEditableButNotReady() {
        assertFalse(AiConfig(baseUrl = "http://example.com/v1", apiKey = "key", model = "model").isReady)
        assertFalse(AiConfig(baseUrl = "https://example.com/v1", apiKey = "key", model = "model", credentialError = "unreadable").isReady)
        assertTrue(AiConfig(baseUrl = "https://example.com/v1", apiKey = "key", model = "model").isReady)
    }
}
