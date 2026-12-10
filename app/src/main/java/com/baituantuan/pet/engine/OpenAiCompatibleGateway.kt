package com.baituantuan.pet.engine

import com.baituantuan.pet.data.AiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class OpenAiCompatibleGateway {
    data class ChatTurn(val role: String, val content: String, val id: String = java.util.UUID.randomUUID().toString())

    suspend fun fetchModels(config: AiConfig): Result<List<String>> = withContext(Dispatchers.IO) {
        request(config, "/models") { body ->
            val json = JSONObject(body)
            val source = json.optJSONArray("data") ?: json.optJSONArray("models")
            val ids = (0 until (source?.length() ?: 0)).mapNotNull { index ->
                val item = source?.opt(index)
                when (item) {
                    is JSONObject -> item.optString("id").takeIf { it.isNotBlank() }
                    is String -> item.takeIf { it.isNotBlank() }
                    else -> null
                }
            }.distinct()
            if (ids.isEmpty()) error("模型列表为空")
            ids
        }
    }

    suspend fun chat(config: AiConfig, messages: List<ChatTurn>): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = AiConfig.normalizeBaseUrl(config.baseUrl)
            require(AiConfig.isSecureBaseUrl(base)) { AiConfig.HTTPS_ERROR }
            val connection = (URL("$base/chat/completions").openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 12_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            }
            try {
                val body = JSONObject().apply {
                    put("model", config.model)
                    put("messages", org.json.JSONArray().apply {
                        val systemTurns = messages.filter { it.role == "system" }.take(1)
                        val contextTurns = messages.filterNot { it.role == "system" }.takeLast(20)
                        (systemTurns + contextTurns).forEach { turn ->
                            put(JSONObject().put("role", turn.role).put("content", turn.content))
                        }
                    })
                    put("temperature", 0.8)
                    put("max_tokens", 300)
                }.toString()
                connection.outputStream.bufferedWriter().use { it.write(body) }
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader()?.use { readBounded(it) }.orEmpty()
                if (connection.responseCode !in 200..299) error("接口返回 ${connection.responseCode}")
                JSONObject(response).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.trim().orEmpty().ifBlank { error("接口没有返回内容") }.take(12_000)
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun readBounded(reader: java.io.Reader): String {
        val buffer = CharArray(4096)
        val result = StringBuilder()
        while (true) {
            val count = reader.read(buffer)
            if (count < 0) break
            check(result.length + count <= 262_144) { "接口响应过大，请检查服务配置" }
            result.append(buffer, 0, count)
        }
        return result.toString()
    }

    private suspend fun <T> request(config: AiConfig, path: String, parse: (String) -> T): Result<T> = runCatching {
        val base = AiConfig.normalizeBaseUrl(config.baseUrl)
        require(AiConfig.isSecureBaseUrl(base)) { AiConfig.HTTPS_ERROR }
        val connection = (URL("$base$path").openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 18_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer ${config.apiKey}")
        }
        try {
            val http = connection
            val stream = if (http.responseCode in 200..299) http.inputStream else http.errorStream
            val body = stream?.bufferedReader()?.use { readBounded(it) }.orEmpty()
            if (http.responseCode !in 200..299) error("接口返回 ${http.responseCode}")
            parse(body)
        } finally {
            connection.disconnect()
        }
    }
}
