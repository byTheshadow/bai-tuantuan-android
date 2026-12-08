package com.baituantuan.pet.engine

import com.baituantuan.pet.data.AiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class OpenAiCompatibleGateway {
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

    private suspend fun <T> request(config: AiConfig, path: String, parse: (String) -> T): Result<T> = runCatching {
        val base = AiConfig.normalizeBaseUrl(config.baseUrl)
        require(base.startsWith("http://") || base.startsWith("https://")) { "Base URL 需要以 http:// 或 https:// 开头" }
        val connection = (URL("$base$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 18_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer ${config.apiKey}")
        }
        try {
            val http = connection
            val stream = if (http.responseCode in 200..299) http.inputStream else http.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (http.responseCode !in 200..299) error("接口返回 ${http.responseCode}")
            parse(body)
        } finally {
            connection.disconnect()
        }
    }
}
