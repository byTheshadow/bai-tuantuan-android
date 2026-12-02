package com.baituantuan.pet.data

import java.util.Calendar
import kotlin.math.min

enum class PetFood(
    val id: String,
    val label: String,
    val fullnessGain: Int,
    val moodGain: Int,
    val energyGain: Int,
    val lonelyReduce: Int,
    val intimacyGain: Int,
    val poseAction: String,
    val reactionHint: String
) {
    ONIGIRI("onigiri", "🍙 小饭团", 20, 2, 3, 6, 2, "eating", "啊呜一口小饭团，肚肚暖呼呼的！"),
    SET_MEAL("set_meal", "🍱 定食套餐", 30, 4, 6, 8, 2, "eating", "哇是丰盛的定食套餐！营养满满～"),
    STRAWBERRY_CAKE("strawberry_cake", "🍰 草莓蛋糕", 14, 7, 2, 8, 2, "eating", "甜甜的草莓蛋糕，团团开心得晃耳朵啦！"),
    WARM_MILK("warm_milk", "🥛 热牛奶", 12, 3, 8, 6, 2, "milk", "咕噜咕噜喝完热牛奶，精神回来一点啦～"),
    WARM_WATER("warm_water", "💧 温水", 6, 2, 5, 4, 1, "drink", "喝口温水润润喉，你也要记得喝水呀。"),
    COOKIES("cookies", "🍪 小曲奇", 10, 5, 2, 6, 2, "eating", "咔滋咔滋，小曲奇好香呀！"),
    WATERMELON("watermelon", "🍉 冰西瓜", 12, 6, 4, 6, 2, "watermelon", "咔嚓一口甜西瓜，清爽得想转圈圈～"),
    ORANGE_JUICE("orange_juice", "🍊 鲜榨果汁", 10, 5, 6, 5, 2, "juice", "酸酸甜甜的果汁，喝完心情亮晶晶的！"),
    LATTE("latte", "☕ 香浓咖啡", 6, 4, 12, 5, 2, "coffee", "唔，微苦带香的咖啡，团团瞬间精神起来啦～")
}

data class FeedOutcome(
    val nextState: PetState,
    val intimacyGain: Int,
    val alreadyFull: Boolean,
    val message: String
)

object PetStateEngine {
    const val MIN_MOOD = 25
    const val MIN_ENERGY = 15
    const val MIN_FULLNESS = 25
    const val MAX_LONELY = 75
    const val SELF_MEAL_CAP = 75
    const val DAILY_INTIMACY_CAP = 8

    private const val HOUR_MS = 60L * 60L * 1000L

    fun intimacyStageName(intimacy: Int): String = when {
        intimacy >= 85 -> "特别陪伴"
        intimacy >= 65 -> "亲近"
        intimacy >= 40 -> "默契"
        intimacy >= 20 -> "熟悉"
        else -> "初见"
    }

    /**
     * 按经过的小时数推进白团团的温柔保底数值：
     * - 心情向平静值(55)缓慢靠拢，最低 25
     * - 白天精力每小时 -4（最低 15），夜间睡觉每小时 +12（最高 95）
     * - 想你每小时 +4（最高 75）
     * - 饱腹白天每小时 -6、夜间 -2（最低 25）；跨过团团早/午/晚饭点自己吃饭（+30，最多吃到 75）
     */
    fun advanceByTime(
        state: PetState,
        fromMillis: Long,
        nowMillis: Long,
        eatenMealsToday: Set<String>
    ): Pair<PetState, Set<String>> {
        if (nowMillis <= fromMillis) return state to eatenMealsToday
        val elapsedHours = ((nowMillis - fromMillis) / HOUR_MS).toInt().coerceAtMost(48)
        if (elapsedHours <= 0) return state to eatenMealsToday

        var mood = state.mood
        var energy = state.energy
        var lonely = state.lonely
        var fullness = state.fullness
        val meals = eatenMealsToday.toMutableSet()
        val cal = Calendar.getInstance()
        cal.timeInMillis = fromMillis
        var lastDayOfYear = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)

        for (step in 1..elapsedHours) {
            cal.timeInMillis = fromMillis + step * HOUR_MS
            val currentDay = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
            if (currentDay != lastDayOfYear) {
                meals.clear()
                lastDayOfYear = currentDay
            }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val isNightSleep = hour >= 23 || hour < 7

            // 长时间无互动时，心情每 2 小时缓慢下降 1 点，保底 25
            if (step % 2 == 0 && mood > MIN_MOOD) {
                mood = (mood - 1).coerceAtLeast(MIN_MOOD)
            }

            // 精力：白天活动消耗，夜间自动睡觉恢复
            energy = if (isNightSleep) {
                (energy + 12).coerceAtMost(95)
            } else {
                (energy - 4).coerceAtLeast(MIN_ENERGY)
            }

            // 想你：温和上升，最高停在 75
            lonely = (lonely + 4).coerceAtMost(MAX_LONELY)

            // 饱腹：活动消耗，保底 25
            fullness = (fullness - if (isNightSleep) 2 else 6).coerceAtLeast(MIN_FULLNESS)

            // 团团自己按时吃饭（只吃到 75，把空间留给用户投喂）
            val mealKey = when (hour) {
                8 -> "breakfast"
                12, 13 -> "lunch"
                18, 19 -> "dinner"
                else -> null
            }
            if (mealKey != null && mealKey !in meals && fullness < SELF_MEAL_CAP) {
                fullness = (fullness + 30).coerceAtMost(SELF_MEAL_CAP)
                meals.add(mealKey)
            }
        }

        return state.copy(
            mood = mood.coerceIn(MIN_MOOD, 100),
            energy = energy.coerceIn(MIN_ENERGY, 100),
            lonely = lonely.coerceIn(0, MAX_LONELY),
            fullness = fullness.coerceIn(MIN_FULLNESS, 100)
        ) to meals
    }

    fun applyFeed(state: PetState, food: PetFood, nowMillis: Long = System.currentTimeMillis()): FeedOutcome {
        if (state.fullness >= 95 && food != PetFood.WARM_WATER) {
            val next = state.copy(
                mood = (state.mood + 2).coerceIn(MIN_MOOD, 100),
                lonely = (state.lonely - 4).coerceIn(0, MAX_LONELY),
                fullness = 100,
                lastInteractionAt = nowMillis
            )
            return FeedOutcome(
                nextState = next,
                intimacyGain = 1,
                alreadyFull = true,
                message = "团团吃饱啦，先把${food.label.substringAfter(' ')}收起来待会儿吃～"
            )
        }
        val next = state.copy(
            fullness = (state.fullness + food.fullnessGain).coerceIn(MIN_FULLNESS, 100),
            mood = (state.mood + food.moodGain).coerceIn(MIN_MOOD, 100),
            energy = (state.energy + food.energyGain).coerceIn(MIN_ENERGY, 100),
            lonely = (state.lonely - food.lonelyReduce).coerceIn(0, MAX_LONELY),
            lastInteractionAt = nowMillis
        )
        return FeedOutcome(
            nextState = next,
            intimacyGain = food.intimacyGain,
            alreadyFull = false,
            message = food.reactionHint
        )
    }

    fun clampIntimacyGain(currentIntimacy: Int, todayGained: Int, rawGain: Int): Pair<Int, Int> {
        if (rawGain <= 0) return currentIntimacy to todayGained
        val remaining = (DAILY_INTIMACY_CAP - todayGained).coerceAtLeast(0)
        val actual = min(rawGain, remaining)
        val nextIntimacy = (currentIntimacy + actual).coerceAtMost(100)
        return nextIntimacy to (todayGained + actual)
    }
}
