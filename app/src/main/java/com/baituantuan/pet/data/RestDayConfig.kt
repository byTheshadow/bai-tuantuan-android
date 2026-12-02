package com.baituantuan.pet.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 用户的休息日 / 节假日配置：
 * - weeklyDays: 每周固定休息日（1=周一 .. 7=周日），可多选也可全不选
 * - customDatesRaw: 不固定排班/本月特别休息日，支持 "12-05, 12-12" 或 "2026-12-05" 等格式
 * - lastCongratulatedDate: 上次恭喜过的日期（yyyy-MM-dd），保证每天最多特别恭喜一次
 */
data class RestDayConfig(
    val weeklyDays: Set<Int> = emptySet(),
    val customDatesRaw: String = "",
    val lastCongratulatedDate: String = ""
) {
    fun isConfigured(): Boolean = weeklyDays.isNotEmpty() || parseCustomTokens(customDatesRaw).isNotEmpty()

    fun todayKey(calendar: Calendar = Calendar.getInstance()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(calendar.timeInMillis))

    fun isRestDay(calendar: Calendar = Calendar.getInstance()): Boolean {
        val isoWeekday = toIsoWeekday(calendar.get(Calendar.DAY_OF_WEEK))
        if (isoWeekday in weeklyDays) return true

        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val fullKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
        val shortKey = String.format(Locale.US, "%02d-%02d", month, day)

        val tokens = parseCustomTokens(customDatesRaw)
        return fullKey in tokens || shortKey in tokens
    }

    fun hasCongratulatedToday(calendar: Calendar = Calendar.getInstance()): Boolean =
        lastCongratulatedDate == todayKey(calendar)

    fun shouldCongratulateNow(calendar: Calendar = Calendar.getInstance(), respectQuietHours: Boolean = true): Boolean {
        if (!isRestDay(calendar) || hasCongratulatedToday(calendar)) return false
        if (respectQuietHours) {
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            if (hour in 2..6) return false
        }
        return true
    }

    fun congratulationLine(userName: String?): String {
        val who = userName?.takeIf { it.isNotBlank() } ?: "你"
        return "🎉 哇！${who}今天终于迎来休息日啦！辛苦了这么久，今天要好好放松、吃点喜欢的，团团为你开心～"
    }

    fun summaryText(): String {
        if (!isConfigured()) {
            return "团团还不知道你什么时候休息呢～告诉我之后，到了休息日我会特别恭喜你一次哦！"
        }
        val parts = mutableListOf<String>()
        if (weeklyDays.isNotEmpty()) {
            val labels = weeklyDays.sorted().mapNotNull { WEEKDAY_LABELS[it] }
            if (labels.isNotEmpty()) parts.add("每周 ${labels.joinToString("、")}")
        }
        val tokens = parseCustomTokens(customDatesRaw)
        if (tokens.isNotEmpty()) {
            parts.add("特别休息日 ${tokens.size} 天")
        }
        return "已记住：${parts.joinToString(" + ")}（每个月变动随时改）"
    }

    companion object {
        val WEEKDAY_LABELS: Map<Int, String> = linkedMapOf(
            1 to "周一",
            2 to "周二",
            3 to "周三",
            4 to "周四",
            5 to "周五",
            6 to "周六",
            7 to "周日"
        )

        fun toIsoWeekday(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 0
        }

        fun serializeWeeklyDays(days: Set<Int>): String =
            days.filter { it in 1..7 }.sorted().joinToString(",")

        fun parseWeeklyDays(raw: String?): Set<Int> =
            raw.orEmpty()
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..7 }
                .toSet()

        fun parseCustomTokens(raw: String): Set<String> {
            if (raw.isBlank()) return emptySet()
            val result = linkedSetOf<String>()
            val pieces = raw.split(',', '，', '、', ' ', '\n', '\t', ';', '；')
            for (piece in pieces) {
                val cleaned = piece.trim()
                    .replace('/', '-')
                    .replace('.', '-')
                    .replace('月', '-')
                    .replace("日", "")
                    .replace("号", "")
                if (cleaned.isBlank()) continue
                val segs = cleaned.split('-').filter { it.isNotBlank() }
                when (segs.size) {
                    2 -> {
                        val m = segs[0].toIntOrNull()
                        val d = segs[1].toIntOrNull()
                        if (m != null && d != null && m in 1..12 && d in 1..31) {
                            result.add(String.format(Locale.US, "%02d-%02d", m, d))
                        }
                    }
                    3 -> {
                        val y = segs[0].toIntOrNull()
                        val m = segs[1].toIntOrNull()
                        val d = segs[2].toIntOrNull()
                        if (y != null && m != null && d != null && y in 2000..2100 && m in 1..12 && d in 1..31) {
                            result.add(String.format(Locale.US, "%04d-%02d-%02d", y, m, d))
                        }
                    }
                }
            }
            return result
        }
    }
}
