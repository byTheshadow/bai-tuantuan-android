package com.baituantuan.pet.data

import com.baituantuan.pet.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class SpecialDayKind { NONE, BIRTHDAY, VALENTINE }

/**
 * 特别日子彩蛋配置：
 * - birthdayMd: 用户生日（规范化为 "MM-dd"，支持用户输入 "05-20"、"5/20"、"5月20日" 等）
 * - lastCelebratedDate: 上次已触发特别祝福的日期（"yyyy-MM-dd"），每天最多主动祝福一次
 */
data class SpecialDayConfig(
    val birthdayMd: String = "",
    val lastCelebratedDate: String = ""
) {
    fun todayKey(calendar: Calendar = Calendar.getInstance()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(calendar.timeInMillis))

    fun todayMd(calendar: Calendar = Calendar.getInstance()): String {
        val m = calendar.get(Calendar.MONTH) + 1
        val d = calendar.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%02d-%02d", m, d)
    }

    fun activeKind(calendar: Calendar = Calendar.getInstance()): SpecialDayKind {
        val md = todayMd(calendar)
        val normalizedBday = normalizeMonthDay(birthdayMd)
        if (normalizedBday.isNotEmpty() && md == normalizedBday) return SpecialDayKind.BIRTHDAY
        if (md == "02-14" || md == "05-20") return SpecialDayKind.VALENTINE
        return SpecialDayKind.NONE
    }

    fun shouldCelebrateNow(calendar: Calendar = Calendar.getInstance(), respectQuietHours: Boolean = true): Boolean {
        if (activeKind(calendar) == SpecialDayKind.NONE) return false
        if (lastCelebratedDate == todayKey(calendar)) return false
        if (respectQuietHours) {
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            if (hour in 2..6) return false
        }
        return true
    }

    fun poseAction(kind: SpecialDayKind = activeKind()): String? = when (kind) {
        SpecialDayKind.BIRTHDAY -> "birthday"
        SpecialDayKind.VALENTINE -> "valentine"
        SpecialDayKind.NONE -> null
    }

    fun poseDrawableOrNull(kind: SpecialDayKind = activeKind()): Int? = when (kind) {
        SpecialDayKind.BIRTHDAY -> R.drawable.pet_birthday
        SpecialDayKind.VALENTINE -> R.drawable.pet_valentine
        SpecialDayKind.NONE -> null
    }

    fun celebrationLine(userName: String?, kind: SpecialDayKind = activeKind()): String {
        val who = userName?.takeIf { it.isNotBlank() } ?: "你"
        return when (kind) {
            SpecialDayKind.BIRTHDAY -> "🎂 生日快乐呀，${who}！白团团准备了小蛋糕，祝你新的一岁被温柔和好运包围～"
            SpecialDayKind.VALENTINE -> "💝 节日快乐呀，${who}！今天也要把一整份温柔和甜意送给你，团团一直陪着你～"
            SpecialDayKind.NONE -> ""
        }
    }

    /**
     * 计算距离下一次生日还有多少天（今天就是生日返回 0，未设置返回 null）。
     */
    fun daysUntilBirthday(calendar: Calendar = Calendar.getInstance()): Int? {
        val normalized = normalizeMonthDay(birthdayMd)
        if (normalized.isEmpty()) return null
        val parts = normalized.split("-")
        val targetM = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val targetD = parts.getOrNull(1)?.toIntOrNull() ?: return null

        val today = (calendar.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val next = (today.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.MONTH, targetM - 1)
            set(Calendar.DAY_OF_MONTH, targetD.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        if (next.before(today)) {
            next.set(Calendar.DAY_OF_MONTH, 1)
            next.add(Calendar.YEAR, 1)
            next.set(Calendar.MONTH, targetM - 1)
            next.set(Calendar.DAY_OF_MONTH, targetD.coerceAtMost(next.getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        val diffMs = next.timeInMillis - today.timeInMillis
        return Math.round(diffMs / 86_400_000.0).toInt().coerceAtLeast(0)
    }

    fun summaryText(): String {
        val normalized = normalizeMonthDay(birthdayMd)
        if (normalized.isEmpty()) {
            return "填上生日（如 05-20），那天团团会端出小蛋糕祝你生日快乐；情人节/520 也会自动触发小惊喜哦～"
        }
        val days = daysUntilBirthday()
        return when (days) {
            0 -> "🎂 今天就是你的生日呀！团团已经准备好小蛋糕啦～"
            null -> "已记住生日：$normalized"
            else -> "已记住生日：$normalized（距离下次生日还有 $days 天）"
        }
    }

    companion object {
        fun normalizeMonthDay(raw: String): String {
            val cleaned = raw.trim()
                .replace('/', '-')
                .replace('.', '-')
                .replace('月', '-')
                .replace("日", "")
                .replace("号", "")
            if (cleaned.isBlank()) return ""
            val segs = cleaned.split('-').filter { it.isNotBlank() }
            val (m, d) = when (segs.size) {
                2 -> segs[0].toIntOrNull() to segs[1].toIntOrNull()
                3 -> segs[1].toIntOrNull() to segs[2].toIntOrNull()
                else -> null to null
            }
            if (m == null || d == null || m !in 1..12 || d !in 1..31) return ""
            return String.format(Locale.US, "%02d-%02d", m, d)
        }
    }
}
