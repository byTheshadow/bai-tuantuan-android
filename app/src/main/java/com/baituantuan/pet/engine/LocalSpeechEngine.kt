package com.baituantuan.pet.engine

import android.content.Context
import com.baituantuan.pet.R
import com.baituantuan.pet.data.PetState
import com.baituantuan.pet.data.UserMood
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class LocalSpeechEngine(private val context: Context) : SpeechEngine {
    companion object {
        private val recentLineIds = ArrayDeque<String>()
        private var cachedLines: List<JSONObject>? = null
        private var cachedLinesByCategory: Map<String, List<JSONObject>>? = null
        private const val MAX_RECENT_IDS = 8

        @Synchronized
        private fun speechLines(context: Context): List<JSONObject> {
            cachedLines?.let { return it }
            val loaded = runCatching {
                context.applicationContext.resources
                    .openRawResource(R.raw.white_tuantu_speech_v1)
                    .bufferedReader()
                    .use { reader ->
                        val array = JSONObject(reader.readText()).getJSONArray("lines")
                        (0 until array.length()).map { index -> array.getJSONObject(index) }
                    }
            }.getOrDefault(emptyList())
            cachedLines = loaded
            cachedLinesByCategory = loaded.groupBy { it.optString("category") }
            return loaded
        }

        @Synchronized
        private fun speechLinesByCategory(context: Context): Map<String, List<JSONObject>> {
            speechLines(context)
            return cachedLinesByCategory.orEmpty()
        }

        @Synchronized
        private fun isRecent(id: String): Boolean = id.isNotBlank() && recentLineIds.contains(id)

        @Synchronized
        private fun remember(id: String) {
            if (id.isBlank()) return
            recentLineIds.remove(id)
            recentLineIds.addLast(id)
            while (recentLineIds.size > MAX_RECENT_IDS) {
                recentLineIds.removeFirst()
            }
        }
    }

    fun chooseChat(text: String, state: PetState, userInitiated: Boolean = true): SpeechLine? =
        choose(chatTrigger(text), state, userInitiated)

    override fun choose(trigger: String, state: PetState, userInitiated: Boolean): SpeechLine? {
        val lines = speechLines(context)
        if (lines.isEmpty()) return fallback(trigger)
        val indexedLines = speechLinesByCategory(context)
        val sourceLines = categoriesForTrigger(trigger)
            ?.flatMap { indexedLines[it].orEmpty() }
            ?.distinctBy { it.optString("id") }
            ?: lines

        val candidates = sourceLines.mapNotNull { item ->
            val policy = item.optJSONObject("quietModePolicy")
            if (!matchesTrigger(item, trigger)) return@mapNotNull null
            if (!userInitiated && isQuietHours() && policy?.optBoolean("allowedInQuietHours", false) != true) return@mapNotNull null
            val line = SpeechLine(
                id = item.optString("id"),
                text = item.optString("text"),
                emotionTags = strings(item.optJSONArray("emotionTags")),
                stateChanges = intMap(item.optJSONObject("stateChanges"))
            )
            line to score(item, state, trigger)
        }

        val chosen = candidates
            .sortedByDescending { it.second + (0..5).random() }
            .firstOrNull()
            ?.first
            ?: if (!userInitiated && isQuietHours()) return null else fallback(trigger)

        remember(chosen.id)
        return chosen
    }

    private fun isCategoryAllowedNow(category: String, trigger: String, hour: Int): Boolean {
        return when (category) {
            "morning", "breakfast" -> trigger == category || hour in 6..10
            "noon_emotion" -> hour in 11..14
            "daytime" -> hour in 7..17
            "evening" -> hour in 17..21
            "sleepy" -> trigger == "sleep" || trigger == "user_mood_tired" || hour >= 22 || hour <= 5
            "late_night", "late_night_care" -> trigger == "sleep" || hour >= 22 || hour <= 5
            else -> true
        }
    }

    private fun matchesTrigger(item: JSONObject, trigger: String): Boolean {
        val category = item.optString("category")
        val text = item.optString("text")
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (!isCategoryAllowedNow(category, trigger, hour)) return false
        return when (trigger) {
            "tap" -> category in setOf("tap", "daytime", "evening", "morning", "late_night", "welcome", "return", "kaomoji")
            "long_press", "pat_head" -> category in setOf("hold", "intimacy", "return", "kaomoji")
            "feed" -> category in setOf("feeding", "meal_care")
            "game" -> category == "game"
            "morning" -> category == "morning"
            "breakfast" -> category == "breakfast"
            "meal" -> category == "meal_care"
            "sleep" -> category in setOf("sleepy", "late_night", "late_night_care")
            "user_mood_good" -> category in setOf("daytime", "return", "tap", "evening", "morning") &&
                !text.contains("卡住了") && !text.contains("有点累") && !text.contains("一点点累")
            "user_mood_okay" -> category in setOf("noon_emotion", "daily_mood", "evening", "daytime", "return", "tap")
            "user_mood_tired" -> category in setOf("noon_emotion", "evening", "sleepy", "low_mood_care", "late_night_care")
            "user_mood_low", "user_mood_sad" -> category in setOf("low_mood_care", "emotional_suppression")
            "chat_greeting", "chat_companion", "chat_listening", "chat_follow_up", "chat_story" -> category == trigger
            else -> false
        }
    }

    private fun categoriesForTrigger(trigger: String): Set<String>? = when (trigger) {
        "tap" -> setOf("tap", "daytime", "evening", "morning", "late_night", "welcome", "return", "kaomoji")
        "long_press", "pat_head" -> setOf("hold", "intimacy", "return", "kaomoji")
        "feed" -> setOf("feeding", "meal_care")
        "game" -> setOf("game")
        "morning" -> setOf("morning")
        "breakfast" -> setOf("breakfast")
        "meal" -> setOf("meal_care")
        "sleep" -> setOf("sleepy", "late_night", "late_night_care")
        "user_mood_good" -> setOf("daytime", "return", "tap", "evening", "morning")
        "user_mood_okay" -> setOf("noon_emotion", "daily_mood", "evening", "daytime", "return", "tap")
        "user_mood_tired" -> setOf("noon_emotion", "evening", "sleepy", "low_mood_care", "late_night_care")
        "user_mood_low", "user_mood_sad" -> setOf("low_mood_care", "emotional_suppression")
        "chat_greeting", "chat_companion", "chat_listening", "chat_follow_up", "chat_story" -> setOf(trigger)
        else -> null
    }

    private fun chatTrigger(text: String): String {
        val clean = text.trim()
        return when {
            clean.contains(Regex("故事|童话|讲个|讲一段|小故事")) -> "chat_story"
            clean.contains(Regex("难过|伤心|崩溃|低落|焦虑|压力|委屈|烦躁|孤单|害怕|撑不住|累|困|疲惫|不太好")) -> "chat_listening"
            clean.length <= 20 && clean.matches(Regex(".*(早安|早上好|晚上好|晚安|你好|嗨|哈喽|hello|hi|在吗|你在吗).*", RegexOption.IGNORE_CASE)) -> "chat_greeting"
            clean.contains(Regex("为什么|怎么|如何|什么|哪一|哪个|可以吗|要不要|你觉得|告诉我|分享|后来|最近|聊聊")) -> "chat_follow_up"
            else -> "chat_companion"
        }
    }

    private fun score(item: JSONObject, state: PetState, trigger: String): Int {
        var score = 10
        val id = item.optString("id")
        val category = item.optString("category")
        val mood = strings(item.optJSONArray("petMood"))
        val energy = strings(item.optJSONArray("petEnergy"))
        val lonely = strings(item.optJSONArray("petLonely"))

        val moodLabel = when {
            state.mood >= 80 -> "happy"
            state.mood < 35 -> "low"
            state.mood < 55 -> "calm"
            else -> "normal"
        }
        val energyLabel = if (state.energy < 30) "low" else "normal"
        val lonelyLabel = if (state.lonely >= 45) "high" else "low"

        if (moodLabel in mood || "any" in mood) score += 8
        if (energyLabel in energy || "any" in energy) score += 5
        if (lonelyLabel in lonely || "any" in lonely) score += 4

        // 按触发类型给最贴切的核心分类加权
        if (trigger == "tap" && category == "tap") score += 6
        if (trigger == "pat_head" && category in setOf("hold", "intimacy")) score += 8
        if (trigger == "feed" && category == "feeding") score += 10
        if (trigger == "user_mood_low" && category in setOf("low_mood_care", "emotional_suppression")) score += 10
        if (trigger == "user_mood_tired" && category in setOf("sleepy", "noon_emotion", "low_mood_care")) score += 6
        if (trigger == "user_mood_good" && category in setOf("return", "tap", "daytime")) score += 6
        if (trigger.startsWith("chat_") && category == trigger) score += 8

        // 慢热亲密度阶段加成：亲密度越高越偏爱亲密/深度陪伴语料
        if (state.intimacy >= 65 && category in setOf("hold", "intimacy", "return", "emotional_suppression")) {
            score += 6
        }

        if (state.userMood != UserMood.UNKNOWN && contextMatches(item.opt("userMoodContext"), state.userMood)) {
            score += 8
        }
        if (isLateNight() && (category in setOf("late_night", "late_night_care", "sleepy") || trigger == "sleep")) {
            score += 12
        }

        // 避免短时间内连续抽到同一句
        if (isRecent(id)) {
            score -= 25
        }
        return score
    }

    private fun contextMatches(value: Any?, mood: UserMood): Boolean {
        val keyword = when (mood) {
            UserMood.GOOD -> "good"
            UserMood.OKAY -> "okay"
            UserMood.LOW -> "low"
            UserMood.OVERWHELMED -> "overwhelmed"
            UserMood.TIRED -> "tired"
            UserMood.ANXIOUS -> "anxious"
            UserMood.SAD -> "sad"
            UserMood.CALM -> "calm"
            UserMood.UNKNOWN -> return false
        }
        return when (value) {
            is String -> value.contains(keyword, ignoreCase = true)
            is JSONArray -> (0 until value.length()).any { value.optString(it).contains(keyword, ignoreCase = true) }
            else -> false
        }
    }

    private fun strings(array: JSONArray?): List<String> =
        array?.let { (0 until it.length()).map { index -> it.optString(index) } } ?: emptyList()

    private fun intMap(json: JSONObject?): Map<String, Int> =
        json?.keys()?.asSequence()?.associateWith { json.optInt(it) } ?: emptyMap()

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
            "user_mood_low", "user_mood_sad" -> "低落的时候不用马上变好，团团先陪你待一会儿。"
            "chat_greeting" -> "团团在呢，想到什么都可以慢慢说。"
            "chat_companion" -> "嗯嗯，团团陪你待一会儿。"
            "chat_listening" -> "谢谢你告诉团团，先不用急着整理好。"
            "chat_follow_up" -> "团团在听，你愿意再多说一点点吗？"
            "chat_story" -> "团团先送你一小段软绵绵的故事。"
            else -> "嗯？团团在这里呢。"
        }
    )
}
