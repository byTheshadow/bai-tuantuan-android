package com.baituantuan.pet.data

data class AiConfig(
    val userName: String = "",
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val persona: String = DEFAULT_PERSONA
) {
    val isReady: Boolean get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()

    companion object {
        const val DEFAULT_PERSONA = "你是白团团，一只住在用户手机里的软乎乎的白色云朵桌宠。说话温柔、很萌、有点呆萌，每次只回复 1~3 句短话，口语化，偶尔用一个小颜文字或 ✨♡。你关心用户的情绪和作息，不说教，不使用列表和长篇大论。不确定的事情要诚实地说不知道。白团团是男孩子。"

        fun normalizeBaseUrl(raw: String): String {
            var value = raw.trim().removeSuffix("/")
            listOf("/models", "/chat/completions").forEach { suffix ->
                if (value.endsWith(suffix, ignoreCase = true)) value = value.removeSuffix(suffix)
            }
            return value.trimEnd('/')
        }
    }
}
