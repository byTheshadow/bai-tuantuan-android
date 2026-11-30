package com.baituantuan.pet.engine

import android.content.Context
import com.baituantuan.pet.R
import com.baituantuan.pet.data.PetState
import org.json.JSONObject

class LocalSpeechEngine(private val context: Context) : SpeechEngine {
    override fun choose(trigger: String, state: PetState, userInitiated: Boolean): SpeechLine? {
        val lines = runCatching {
            val json = context.resources.openRawResource(R.raw.white_tuantu_speech_v1).bufferedReader().use { JSONObject(it.readText()) }
            json.getJSONArray("lines")
        }.getOrNull() ?: return fallback(trigger)
        val candidates = (0 until lines.length()).mapNotNull { i ->
            val item = lines.getJSONObject(i)
            val policy = item.optJSONObject("quietModePolicy")
            if (trigger !in listOf("tap", "long_press", "feed", "game")) return@mapNotNull null
            val contextTrigger = item.optString("triggerContext")
            val category = item.optString("category")
            if (trigger == "tap" && category !in listOf("tap", "touch", "welcome", "kaomoji")) return@mapNotNull null
            if (trigger == "long_press" && category !in listOf("touch", "comfort", "intimacy")) return@mapNotNull null
            if (trigger == "feed" && category !in listOf("food", "meal_care")) return@mapNotNull null
            if (trigger == "game" && category != "game") return@mapNotNull null
            if (!userInitiated && policy?.optBoolean("allowedInQuietHours", false) == false) return@mapNotNull null
            SpeechLine(item.optString("id"), item.optString("text"), item.optJSONArray("emotionTags")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList())
        }
        return candidates.randomOrNull() ?: fallback(trigger)
    }

    private fun fallback(trigger: String) = SpeechLine(
        "fallback_$trigger",
        when (trigger) {
            "long_press" -> "被你摸到啦，团团会安静陪着你。"
            "feed" -> "谢谢投喂，团团充满力气啦！"
            "game" -> "接住星星，一起玩一小会儿吧。"
            else -> "嗯？团团在这里呢。"
        }
    )
}
