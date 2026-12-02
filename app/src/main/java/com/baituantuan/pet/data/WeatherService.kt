package com.baituantuan.pet.data

import androidx.annotation.DrawableRes
import com.baituantuan.pet.R
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar

enum class WeatherKind {
    NONE,
    SUNNY,
    CLOUDY,
    RAINY,
    SNOWY
}

data class WeatherSnapshot(
    val city: String = "",
    val kind: WeatherKind = WeatherKind.NONE,
    val temperatureC: Int? = null,
    val description: String = "",
    val fetchedAtMs: Long = 0L
) {
    val isValid: Boolean get() = city.isNotBlank() && kind != WeatherKind.NONE && fetchedAtMs > 0L

    fun isFresh(nowMs: Long = System.currentTimeMillis()): Boolean =
        isValid && (nowMs - fetchedAtMs) < WeatherService.CACHE_TTL_MS

    fun badgeText(): String {
        val icon = when (kind) {
            WeatherKind.SUNNY -> "☀"
            WeatherKind.RAINY -> "🌧"
            WeatherKind.SNOWY -> "❄"
            WeatherKind.CLOUDY -> "☁"
            WeatherKind.NONE -> "☁"
        }
        val temp = temperatureC?.let { " ${it}°C" } ?: ""
        return "$icon $city · $description$temp"
    }

    fun gentleHint(): String = when (kind) {
        WeatherKind.SUNNY -> "今天外面是晴天呀，团团啃着冰棍陪你～"
        WeatherKind.RAINY -> "外面在下雨呢，出门记得带伞别淋湿啦。"
        WeatherKind.SNOWY -> "下雪啦！团团在雪地里等你，记得穿暖和一点哦。"
        WeatherKind.CLOUDY -> "云朵软软的天气，也很适合慢慢过今天。"
        WeatherKind.NONE -> ""
    }

    @DrawableRes
    fun poseDrawableOrNull(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Int? = when (kind) {
        WeatherKind.SUNNY -> R.drawable.pet_weather_sunny
        WeatherKind.RAINY -> if (hour % 2 == 0) R.drawable.pet_weather_rain_1 else R.drawable.pet_weather_rain_2
        WeatherKind.SNOWY -> if (hour % 2 == 0) R.drawable.pet_weather_snow else R.drawable.pet_weather_snowman
        WeatherKind.CLOUDY, WeatherKind.NONE -> null
    }
}

/**
 * 基于 Open-Meteo 免费免 Key 接口的城市天气查询服务。
 * 不申请定位权限；网络异常或未填城市时优雅返回失败，不影响离线使用。
 */
object WeatherService {
    const val CACHE_TTL_MS = 30L * 60L * 1000L
    private const val TIMEOUT_MS = 6000

    fun fetchByCity(cityQuery: String): Result<WeatherSnapshot> = runCatching {
        val trimmed = cityQuery.trim()
        require(trimmed.isNotEmpty()) { "请先填写城市名称" }

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=zh&format=json"
        val geoJson = JSONObject(httpGet(geoUrl))
        val results = geoJson.optJSONArray("results")
        require(results != null && results.length() > 0) { "没找到「$trimmed」，可以试试常见城市名哦" }

        val first = results.getJSONObject(0)
        val resolvedName = first.optString("name").ifBlank { trimmed }
        val lat = first.getDouble("latitude")
        val lon = first.getDouble("longitude")

        val weatherUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=weather_code,temperature_2m&timezone=auto"
        val weatherJson = JSONObject(httpGet(weatherUrl))
        val current = weatherJson.getJSONObject("current")
        val code = current.getInt("weather_code")
        val temp = if (current.has("temperature_2m")) kotlin.math.round(current.getDouble("temperature_2m")).toInt() else null
        val (kind, desc) = mapWmoCode(code)

        WeatherSnapshot(
            city = resolvedName,
            kind = kind,
            temperatureC = temp,
            description = desc,
            fetchedAtMs = System.currentTimeMillis()
        )
    }

    private fun mapWmoCode(code: Int): Pair<WeatherKind, String> = when (code) {
        0 -> WeatherKind.SUNNY to "晴朗"
        1 -> WeatherKind.SUNNY to "大部晴朗"
        2 -> WeatherKind.CLOUDY to "多云"
        3 -> WeatherKind.CLOUDY to "阴天"
        45, 48 -> WeatherKind.CLOUDY to "有雾"
        in 51..57 -> WeatherKind.RAINY to "毛毛雨"
        in 61..67 -> WeatherKind.RAINY to "下雨"
        in 80..82 -> WeatherKind.RAINY to "阵雨"
        in 95..99 -> WeatherKind.RAINY to "雷阵雨"
        in 71..77, 85, 86 -> WeatherKind.SNOWY to "下雪"
        else -> WeatherKind.CLOUDY to "多云"
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            check(code in 200..299) { "天气服务暂时响应异常 ($code)" }
            return body
        } finally {
            conn.disconnect()
        }
    }
}
