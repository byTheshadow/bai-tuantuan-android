package com.baituantuan.pet.engine

import android.content.Context
import com.baituantuan.pet.R
import com.baituantuan.pet.data.PetState
import com.baituantuan.pet.data.UserMood
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class LocalSpeechEngine(private val context: Context) : SpeechEngine {
    override fun choose(trigger: String, state: PetState, userInitiated: Boolean): SpeechLine? {
        val lines = runCatching {
            context.resources.openRawResource(R.raw.white_tuantu_speech_v1).bufferedReader().use { JSONObject(it.readText()).getJSONArray("lines") }
        }.getOrNull() ?: return fallback(trigger)
        val candidates = (0 until lines.length()).mapNotNull { index ->
            val item = lines.getJSONObject(index)
            val policy = item.optJSONObject("quietModePolicy")
            if (!matchesTrigger(item, trigger)) return@mapNotNull null
            if (!userInitiated && isQuietHours() && policy?.optBoolean("allowedInQuietHours", false) != true) return@mapNotNull null
            SpeechLine(item.optString("id"), item.optString("text"), strings(item.optJSONArray("emotionTags")), intMap(item.optJSONObject("stateChanges"))) to score(item, state, trigger)
        }
        return candidates.sortedByDescending { it.second + (0..3).random() }.firstOrNull()?.first ?: fallback(trigger)
    }

    private fun matchesTrigger(item: JSONObject, trigger: String): Boolean {
        val category = item.optString("category")
        if (trigger.startsWith("user_mood_")) return false
        return when (trigger) {
            "tap" -> category in setOf("tap", "touch", "welcome", "kaomoji")
            "long_press", "pat_head" -> category in setOf("touch", "comfort", "intimacy", "kaomoji")
            "feed" -> category in setOf("food", "meal_care")
            "game" -> category == "game"
            "morning" -> category == "morning"
            "breakfast" -> category == "breakfast"
            "meal" -> category == "meal_care"
            "sleep" -> category in setOf("sleepy", "late_night_care")
            else -> false
        }
    }

    private fun score(item: JSONObject, state: PetState, trigger: String): Int {
        var score = 10
        val mood = strings(item.optJSONArray("petMood"))
        val energy = strings(item.optJSONArray("petEnergy"))
        val lonely = strings(item.optJSONArray("petLonely"))
        val moodLabel = when { state.mood >= 80 -> "happy"; state.mood < 25 -> "low"; state.mood < 50 -> "calm"; else -> "normal" }
        val energyLabel = if (state.energy < 30) "low" else "normal"
        val lonelyLabel = if (state.lonely >= 45) "high" else "low"
        if (moodLabel in mood || "any" in mood) score += 8
        if (energyLabel in energy || "any" in energy) score += 5
        if (lonelyLabel in lonely || "any" in lonely) score += 4
        if (state.userMood != UserMood.UNKNOWN && contextMatches(item.opt("userMoodContext"), state.userMood)) score += 10
        if (isLateNight() && (item.optString("category") in setOf("late_night_care", "sleepy") || trigger == "sleep")) score += 12
        return score
    }

    private fun contextMatches(value: Any?, mood: UserMood): Boolean {
        val keyword = when (mood) {
            UserMood.GOOD -> "good"; UserMood.OKAY -> "okay"; UserMood.LOW -> "low"; UserMood.OVERWHELMED -> "overwhelmed"
            UserMood.TIRED -> "tired"; UserMood.ANXIOUS -> "anxious"; UserMood.SAD -> "sad"; UserMood.CALM -> "calm"; UserMood.UNKNOWN -> return false
        }
        return when (value) {
            is String -> value.contains(keyword, ignoreCase = true)
            is JSONArray -> (0 until value.length()).any { value.optString(it).contains(keyword, ignoreCase = true) }
            else -> false
        }
    }

    private fun strings(array: JSONArray?): List<String> = array?.let { (0 until it.length()).map { index -> it.optString(index) } } ?: emptyList()
    private fun intMap(json: JSONObject?): Map<String, Int> = json?.keys()?.asSequence()?.associateWith { json.optInt(it) } ?: emptyMap()
    private fun isLateNight(): Boolean = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) in 0..1
    private fun isQuietHours(): Boolean = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) in 2..6

    private fun fallback(trigger: String) = SpeechLine(
        "fallback_$trigger",
        when (trigger) {
            "long_press" -> "被你摸到啦，团团会安静陪着你。"
            "pat_head" -> "呼噜……摸摸头的感觉好安心呀。"
            "feed" -> "谢谢投喂，团团充满力气啦！"
            "game" -> "接住星星，一起玩一小会儿吧。"
            "morning" -> "早安呀，今天也慢慢开始吧。"
            "breakfast" -> "到早餐时间啦，给身体一点启动能量吧。"
            "meal" -> "到吃饭时间啦，先照顾好自己。"
            "sleep" -> "团团要休息啦，你也别一直撑着。"
            "user_mood_good" -> "听起来今天是晴天呢！团团也跟着你开心起来啦。"
            "user_mood_okay" -> "还好也很好，团团会安静陪着你，不用勉强自己。"
            "user_mood_tired" -> "有点累的话就慢一点，团团陪你把今天拆成小小的一步。"
            "user_mood_low" -> "低落的时候不用马上变好，团团先陪你待一会儿。"
            else -> "嗯？团团在这里呢。"
        }
    )
}
