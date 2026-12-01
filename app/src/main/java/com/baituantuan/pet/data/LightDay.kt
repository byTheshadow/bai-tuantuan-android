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
data class LightDayOffer(val id: String, val title: String, val description: String)

private val Context.lightDayDataStore by preferencesDataStore("bai_tuantuan_light_days")

class LightDayStore(private val context: Context) {
    private val weekKey = stringPreferencesKey("shown_week")
    private val countKey = intPreferencesKey("shown_count")

    private val catalog = listOf(
        LightDayOffer("hot_spring", "泡温泉日", "今天想和你一起泡一会儿温暖的云朵温泉。"),
        LightDayOffer("amusement_park", "游乐园日", "要不要和团团去想象中的游乐园逛一圈？"),
        LightDayOffer("photo_day", "拍照片日", "今天给团团拍一张纪念照片吧。")
    )

    suspend fun offerIfUserRequests(now: Calendar = Calendar.getInstance()): LightDayOffer? {
        val week = weekId(now)
        val preferences = context.lightDayDataStore.data.first()
        val count = if (preferences[weekKey] == week) preferences[countKey] ?: 0 else 0
        if (count >= 2) return null
        return catalog[(count + week.hashCode()).absoluteValue % catalog.size]
    }

    suspend fun markShown(now: Calendar = Calendar.getInstance()) {
        val week = weekId(now)
        context.lightDayDataStore.edit { preferences ->
            val count = if (preferences[weekKey] == week) preferences[countKey] ?: 0 else 0
            preferences[weekKey] = week
            preferences[countKey] = (count + 1).coerceAtMost(2)
        }
    }

    private fun weekId(calendar: Calendar): String = "${calendar.get(Calendar.YEAR)}-${calendar.get(Calendar.WEEK_OF_YEAR)}"
}

private val Int.absoluteValue: Int
    get() = if (this == Int.MIN_VALUE) Int.MAX_VALUE else kotlin.math.abs(this)
