package com.baituantuan.pet.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.util.Calendar

/**
 * 轻松日只提供“用户主动打开/点击时可查询”的本地接口。
 * 不注册通知、不启动后台任务，也不会在安静时间主动弹出。
 */
data class LightDayChoice(
    val id: String,
    val label: String,
    val reaction: String,
    val moodBonus: Int = 6,
    val energyBonus: Int = 2,
    val lonelyReduce: Int = 12,
    val intimacyGain: Int = 2
)

data class LightDayOffer(
    val id: String,
    val title: String,
    val description: String,
    val badge: String = "☁",
    val sceneHint: String = "",
    val choices: List<LightDayChoice> = emptyList()
)

data class LightDayWeeklyStatus(
    val usedCount: Int,
    val maxPerWeek: Int,
    val nextOffer: LightDayOffer?
) {
    val remainingCount: Int get() = (maxPerWeek - usedCount).coerceAtLeast(0)
}

private val Context.lightDayDataStore by preferencesDataStore("bai_tuantuan_light_days")

class LightDayStore(private val context: Context) {
    private val weekKey = stringPreferencesKey("shown_week")
    private val countKey = intPreferencesKey("shown_count")

    private val catalog = listOf(
        LightDayOffer(
            id = "hot_spring",
            title = "泡温泉日",
            description = "今天想和你一起泡一会儿温暖的云朵温泉。",
            badge = "♨",
            sceneHint = "热气腾腾的云朵小池边，空气里飘着淡淡的柑橘香。",
            choices = listOf(
                LightDayChoice(
                    id = "towel_on_head",
                    label = "一起把小毛巾顶在头上",
                    reaction = "呼噜噜……暖呼呼的云朵温泉好舒服呀，感觉一整天的疲惫都化掉啦～",
                    moodBonus = 6,
                    energyBonus = 4,
                    lonelyReduce = 12,
                    intimacyGain = 2
                ),
                LightDayChoice(
                    id = "warm_milk",
                    label = "递给团团一杯温牛奶",
                    reaction = "咕噜咕噜～泡完暖暖的温泉再喝一口温牛奶，团团现在元气满满！",
                    moodBonus = 5,
                    energyBonus = 8,
                    lonelyReduce = 10,
                    intimacyGain = 2
                )
            )
        ),
        LightDayOffer(
            id = "amusement_park",
            title = "游乐园日",
            description = "要不要和团团去想象中的游乐园逛一圈？",
            badge = "🎡",
            sceneHint = "远处响着轻轻的八音盒音乐，云朵摩天轮正慢慢转着圈。",
            choices = listOf(
                LightDayChoice(
                    id = "ferris_wheel",
                    label = "坐慢慢转的云朵摩天轮",
                    reaction = "升到高处的时候风好温柔呀，有你陪在旁边，团团一点也不怕高～",
                    moodBonus = 7,
                    energyBonus = 2,
                    lonelyReduce = 14,
                    intimacyGain = 2
                ),
                LightDayChoice(
                    id = "cotton_candy",
                    label = "分享一根软绵绵棉花糖",
                    reaction = "哇，像云朵一样软乎乎的！团团先咬一小口，剩下的都分给你～",
                    moodBonus = 8,
                    energyBonus = 3,
                    lonelyReduce = 12,
                    intimacyGain = 2
                )
            )
        ),
        LightDayOffer(
            id = "photo_day",
            title = "拍照片日",
            description = "今天给团团拍一张纪念照片吧。",
            badge = "📷",
            sceneHint = "阳光刚刚好落在肩头，团团已经悄悄整理好蝴蝶结啦。",
            choices = listOf(
                LightDayChoice(
                    id = "peace_pose",
                    label = "比个耶拍一张纪念照",
                    reaction = "咔嚓！团团把今天的好心情洗成了一张小拍立得，好好夹进回忆册啦～",
                    moodBonus = 6,
                    energyBonus = 2,
                    lonelyReduce = 12,
                    intimacyGain = 2
                ),
                LightDayChoice(
                    id = "close_photo",
                    label = "拍一张靠在一起的合影",
                    reaction = "咔嚓！团团悄悄往你这边靠了一点点，这张照片要放在最显眼的地方～",
                    moodBonus = 7,
                    energyBonus = 2,
                    lonelyReduce = 15,
                    intimacyGain = 2
                )
            )
        )
    )

    suspend fun readWeeklyStatus(now: Calendar = Calendar.getInstance()): LightDayWeeklyStatus {
        val week = weekId(now)
        val preferences = context.lightDayDataStore.data.first()
        val count = if (preferences[weekKey] == week) (preferences[countKey] ?: 0).coerceIn(0, MAX_PER_WEEK) else 0
        val offer = if (count >= MAX_PER_WEEK) {
            null
        } else {
            catalog[(count + week.hashCode()).absoluteValue % catalog.size]
        }
        return LightDayWeeklyStatus(usedCount = count, maxPerWeek = MAX_PER_WEEK, nextOffer = offer)
    }

    suspend fun offerIfUserRequests(now: Calendar = Calendar.getInstance()): LightDayOffer? =
        readWeeklyStatus(now).nextOffer

    suspend fun markShown(now: Calendar = Calendar.getInstance()) {
        val week = weekId(now)
        context.lightDayDataStore.edit { preferences ->
            val count = if (preferences[weekKey] == week) preferences[countKey] ?: 0 else 0
            preferences[weekKey] = week
            preferences[countKey] = (count + 1).coerceAtMost(MAX_PER_WEEK)
        }
    }

    private fun weekId(calendar: Calendar): String = "${calendar.get(Calendar.YEAR)}-${calendar.get(Calendar.WEEK_OF_YEAR)}"

    companion object {
        const val MAX_PER_WEEK = 2
    }
}

private val Int.absoluteValue: Int
    get() = if (this == Int.MIN_VALUE) Int.MAX_VALUE else kotlin.math.abs(this)
