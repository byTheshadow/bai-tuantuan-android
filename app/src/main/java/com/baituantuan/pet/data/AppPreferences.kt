package com.baituantuan.pet.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val HOUR_MS = 60L * 60L * 1000L

private val Context.dataStore by preferencesDataStore("bai_tuantuan_preferences")

class AppPreferences(private val context: Context) : LocalStateStore {
    private object Keys {
        val aiApiKeyEncrypted = stringPreferencesKey("ai_api_key_encrypted_v1")
        val userName = stringPreferencesKey("user_name")
        val mood = intPreferencesKey("pet_mood")
        val energy = intPreferencesKey("pet_energy")
        val lonely = intPreferencesKey("pet_lonely")
        val intimacy = intPreferencesKey("pet_intimacy")
        val intimacyDate = stringPreferencesKey("intimacy_date")
        val intimacyTodayGained = intPreferencesKey("intimacy_today_gained")
        val userMood = stringPreferencesKey("user_mood")
        val fullness = intPreferencesKey("pet_fullness")
        val selfMealsDate = stringPreferencesKey("self_meals_date")
        val selfMealsDone = stringPreferencesKey("self_meals_done")
        val lastInteraction = longPreferencesKey("last_interaction_at")
        val lastSimulatedAt = longPreferencesKey("last_loneliness_decay_at")
        val lastMoodQuestionAt = longPreferencesKey("last_mood_question_at")
        val wakeUpTime = stringPreferencesKey("wake_up_time")
        val proactiveRemindersEnabled = booleanPreferencesKey("proactive_reminders_enabled")
        val morningReminderEnabled = booleanPreferencesKey("morning_reminder_enabled")
        val breakfastEnabled = booleanPreferencesKey("breakfast_enabled")
        val breakfastTime = stringPreferencesKey("breakfast_time")
        val lunchTime = stringPreferencesKey("lunch_time")
        val lunchReminderEnabled = booleanPreferencesKey("lunch_reminder_enabled")
        val dinnerStart = stringPreferencesKey("dinner_start")
        val dinnerEnd = stringPreferencesKey("dinner_end")
        val dinnerReminderEnabled = booleanPreferencesKey("dinner_reminder_enabled")
        val sleepTime = stringPreferencesKey("sleep_time")
        val sleepReminderEnabled = booleanPreferencesKey("sleep_reminder_enabled")
        val lastProactiveReminder = stringPreferencesKey("last_proactive_reminder")
        val petSizePercent = intPreferencesKey("pet_size_percent")
        val weatherCity = stringPreferencesKey("weather_city")
        val weatherKind = stringPreferencesKey("weather_kind")
        val weatherTemp = intPreferencesKey("weather_temp")
        val weatherHasTemp = booleanPreferencesKey("weather_has_temp")
        val weatherDesc = stringPreferencesKey("weather_desc")
        val weatherFetchedAt = longPreferencesKey("weather_fetched_at")
        val restWeeklyDays = stringPreferencesKey("rest_weekly_days")
        val restCustomDates = stringPreferencesKey("rest_custom_dates")
        val restLastCongratulatedDate = stringPreferencesKey("rest_last_congratulated_date")
        val soundEnabled = booleanPreferencesKey("sound_enabled")
        val hapticEnabled = booleanPreferencesKey("haptic_enabled")
        val firstMetDate = stringPreferencesKey("memory_first_met_date")
        val totalPatCount = intPreferencesKey("memory_total_pat_count")
        val totalFeedCount = intPreferencesKey("memory_total_feed_count")
        val bestCatchStarsScore = intPreferencesKey("memory_best_catch_stars_score")
        val totalLightDayCount = intPreferencesKey("memory_total_light_day_count")
        val birthdayMd = stringPreferencesKey("special_birthday_md")
        val specialLastCelebratedDate = stringPreferencesKey("special_last_celebrated_date")
        val welcomeLetterSeen = booleanPreferencesKey("welcome_letter_seen")
        val aiUserName = stringPreferencesKey("ai_user_name")
        val aiBaseUrl = stringPreferencesKey("ai_base_url")
        val aiApiKey = stringPreferencesKey("ai_api_key")
        val aiModel = stringPreferencesKey("ai_model")
        val aiPersona = stringPreferencesKey("ai_persona")
        val aiUserPreferences = stringPreferencesKey("ai_user_preferences")
    }

    private fun todayKey(nowMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))

    override suspend fun readPetState(): PetState {
        val p = context.dataStore.data.first()
        val now = System.currentTimeMillis()
        val today = todayKey(now)
        val raw = PetState(
            mood = (p[Keys.mood] ?: 72).coerceIn(PetStateEngine.MIN_MOOD, 100),
            energy = (p[Keys.energy] ?: 68).coerceIn(PetStateEngine.MIN_ENERGY, 100),
            lonely = (p[Keys.lonely] ?: 10).coerceIn(0, PetStateEngine.MAX_LONELY),
            intimacy = (p[Keys.intimacy] ?: 0).coerceIn(0, 100),
            userMood = p[Keys.userMood]?.let { runCatching { UserMood.valueOf(it) }.getOrNull() } ?: UserMood.UNKNOWN,
            fullness = (p[Keys.fullness] ?: 70).coerceIn(PetStateEngine.MIN_FULLNESS, 100),
            lastInteractionAt = p[Keys.lastInteraction]
        )
        val cursor = p[Keys.lastSimulatedAt] ?: raw.lastInteractionAt
        if (cursor == null) {
            context.dataStore.edit { it[Keys.lastSimulatedAt] = now }
            return raw
        }
        val elapsedHours = ((now - cursor) / HOUR_MS).toInt()
        if (elapsedHours <= 0) return raw

        val eatenToday = if (p[Keys.selfMealsDate] == today) {
            p[Keys.selfMealsDone].orEmpty().split(",").filter { it.isNotBlank() }.toSet()
        } else {
            emptySet()
        }
        val (next, nextMeals) = PetStateEngine.advanceByTime(raw, cursor, now, eatenToday)
        context.dataStore.edit { values ->
            values[Keys.mood] = next.mood
            values[Keys.energy] = next.energy
            values[Keys.lonely] = next.lonely
            values[Keys.fullness] = next.fullness
            values[Keys.selfMealsDate] = today
            values[Keys.selfMealsDone] = nextMeals.joinToString(",")
            values[Keys.lastSimulatedAt] = cursor + elapsedHours * HOUR_MS
        }
        return next
    }

    override suspend fun savePetState(state: PetState) {
        context.dataStore.edit { p ->
            val previousInteraction = p[Keys.lastInteraction]
            p[Keys.mood] = state.mood.coerceIn(PetStateEngine.MIN_MOOD, 100)
            p[Keys.energy] = state.energy.coerceIn(PetStateEngine.MIN_ENERGY, 100)
            p[Keys.lonely] = state.lonely.coerceIn(0, PetStateEngine.MAX_LONELY)
            p[Keys.intimacy] = state.intimacy.coerceIn(0, 100)
            p[Keys.userMood] = state.userMood.name
            p[Keys.fullness] = state.fullness.coerceIn(PetStateEngine.MIN_FULLNESS, 100)
            state.lastInteractionAt?.let {
                p[Keys.lastInteraction] = it
                if (previousInteraction != it) p[Keys.lastSimulatedAt] = it
            }
        }
    }

    /**
     * 按每日上限(+8)慢热结算亲密度并保存完整状态，返回实际保存后的 PetState。
     */
    suspend fun savePetStateWithIntimacyGain(baseState: PetState, rawIntimacyGain: Int): PetState {
        val now = System.currentTimeMillis()
        val today = todayKey(now)
        var saved = baseState
        context.dataStore.edit { p ->
            val todayGained = if (p[Keys.intimacyDate] == today) p[Keys.intimacyTodayGained] ?: 0 else 0
            val currentIntimacy = p[Keys.intimacy] ?: baseState.intimacy
            val (nextIntimacy, nextTodayGained) = PetStateEngine.clampIntimacyGain(
                currentIntimacy = currentIntimacy,
                todayGained = todayGained,
                rawGain = rawIntimacyGain
            )
            saved = baseState.copy(
                mood = baseState.mood.coerceIn(PetStateEngine.MIN_MOOD, 100),
                energy = baseState.energy.coerceIn(PetStateEngine.MIN_ENERGY, 100),
                lonely = baseState.lonely.coerceIn(0, PetStateEngine.MAX_LONELY),
                intimacy = nextIntimacy,
                fullness = baseState.fullness.coerceIn(PetStateEngine.MIN_FULLNESS, 100)
            )
            val previousInteraction = p[Keys.lastInteraction]
            p[Keys.mood] = saved.mood
            p[Keys.energy] = saved.energy
            p[Keys.lonely] = saved.lonely
            p[Keys.intimacy] = saved.intimacy
            p[Keys.intimacyDate] = today
            p[Keys.intimacyTodayGained] = nextTodayGained
            p[Keys.userMood] = saved.userMood.name
            p[Keys.fullness] = saved.fullness
            saved.lastInteractionAt?.let {
                p[Keys.lastInteraction] = it
                if (previousInteraction != it) p[Keys.lastSimulatedAt] = it
            }
        }
        return saved
    }

    override suspend fun readSchedule(): UserSchedule {
        val p = context.dataStore.data.first()
        return UserSchedule(
            wakeUpTime = p[Keys.wakeUpTime] ?: "07:00",
            proactiveRemindersEnabled = p[Keys.proactiveRemindersEnabled] ?: true,
            morningReminderEnabled = p[Keys.morningReminderEnabled] ?: true,
            breakfastReminderEnabled = p[Keys.breakfastEnabled] ?: false,
            breakfastReminderTime = p[Keys.breakfastTime],
            lunchTime = p[Keys.lunchTime] ?: "13:00",
            lunchReminderEnabled = p[Keys.lunchReminderEnabled] ?: true,
            dinnerStart = p[Keys.dinnerStart] ?: "18:00",
            dinnerEnd = p[Keys.dinnerEnd] ?: "19:00",
            dinnerReminderEnabled = p[Keys.dinnerReminderEnabled] ?: true,
            expectedSleepTime = p[Keys.sleepTime] ?: "01:00",
            sleepReminderEnabled = p[Keys.sleepReminderEnabled] ?: true
        )
    }

    override suspend fun saveSchedule(schedule: UserSchedule) {
        context.dataStore.edit { p ->
            p[Keys.wakeUpTime] = schedule.wakeUpTime
            p[Keys.proactiveRemindersEnabled] = schedule.proactiveRemindersEnabled
            p[Keys.morningReminderEnabled] = schedule.morningReminderEnabled
            p[Keys.breakfastEnabled] = schedule.breakfastReminderEnabled
            schedule.breakfastReminderTime?.let { p[Keys.breakfastTime] = it }
            p[Keys.lunchTime] = schedule.lunchTime
            p[Keys.lunchReminderEnabled] = schedule.lunchReminderEnabled
            p[Keys.dinnerStart] = schedule.dinnerStart
            p[Keys.dinnerEnd] = schedule.dinnerEnd
            p[Keys.dinnerReminderEnabled] = schedule.dinnerReminderEnabled
            p[Keys.sleepTime] = schedule.expectedSleepTime
            p[Keys.sleepReminderEnabled] = schedule.sleepReminderEnabled
        }
    }

    override suspend fun readUserName() = context.dataStore.data.first()[Keys.userName]
    override suspend fun saveUserName(name: String) { context.dataStore.edit { it[Keys.userName] = name.trim() } }

    suspend fun readPetSizePercent(): Int = context.dataStore.data.first()[Keys.petSizePercent] ?: 100
    suspend fun savePetSizePercent(value: Int) { context.dataStore.edit { it[Keys.petSizePercent] = value.coerceIn(70, 135) } }

    suspend fun readLastProactiveReminder(): String? = context.dataStore.data.first()[Keys.lastProactiveReminder]
    suspend fun saveLastProactiveReminder(key: String) { context.dataStore.edit { it[Keys.lastProactiveReminder] = key } }

    suspend fun readLastMoodQuestionAt(): Long? = context.dataStore.data.first()[Keys.lastMoodQuestionAt]
    suspend fun saveLastMoodQuestionAt(value: Long) {
        context.dataStore.edit { it[Keys.lastMoodQuestionAt] = value }
    }

    suspend fun readWeatherCity(): String = context.dataStore.data.first()[Keys.weatherCity].orEmpty()
    suspend fun saveWeatherCity(city: String) {
        context.dataStore.edit { it[Keys.weatherCity] = city.trim() }
    }

    suspend fun readWeatherSnapshot(): WeatherSnapshot {
        val p = context.dataStore.data.first()
        val kind = p[Keys.weatherKind]?.let { runCatching { WeatherKind.valueOf(it) }.getOrNull() } ?: WeatherKind.NONE
        val hasTemp = p[Keys.weatherHasTemp] ?: false
        return WeatherSnapshot(
            city = p[Keys.weatherCity].orEmpty(),
            kind = kind,
            temperatureC = if (hasTemp) p[Keys.weatherTemp] else null,
            description = p[Keys.weatherDesc].orEmpty(),
            fetchedAtMs = p[Keys.weatherFetchedAt] ?: 0L
        )
    }

    suspend fun saveWeatherSnapshot(snapshot: WeatherSnapshot) {
        context.dataStore.edit { p ->
            p[Keys.weatherCity] = snapshot.city.trim()
            p[Keys.weatherKind] = snapshot.kind.name
            if (snapshot.temperatureC != null) {
                p[Keys.weatherHasTemp] = true
                p[Keys.weatherTemp] = snapshot.temperatureC
            } else {
                p[Keys.weatherHasTemp] = false
            }
            p[Keys.weatherDesc] = snapshot.description
            p[Keys.weatherFetchedAt] = snapshot.fetchedAtMs
        }
    }

    suspend fun readRestDayConfig(): RestDayConfig {
        val p = context.dataStore.data.first()
        return RestDayConfig(
            weeklyDays = RestDayConfig.parseWeeklyDays(p[Keys.restWeeklyDays]),
            customDatesRaw = p[Keys.restCustomDates].orEmpty(),
            lastCongratulatedDate = p[Keys.restLastCongratulatedDate].orEmpty()
        )
    }

    suspend fun saveRestDayConfig(config: RestDayConfig) {
        context.dataStore.edit { p ->
            p[Keys.restWeeklyDays] = RestDayConfig.serializeWeeklyDays(config.weeklyDays)
            p[Keys.restCustomDates] = config.customDatesRaw.trim()
        }
    }

    suspend fun markRestDayCongratulated(dateKey: String) {
        context.dataStore.edit { p ->
            p[Keys.restLastCongratulatedDate] = dateKey
        }
    }

    suspend fun readSoundEnabled(): Boolean = context.dataStore.data.first()[Keys.soundEnabled] ?: true
    suspend fun saveSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.soundEnabled] = enabled }
    }

    suspend fun readHapticEnabled(): Boolean = context.dataStore.data.first()[Keys.hapticEnabled] ?: true
    suspend fun saveHapticEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.hapticEnabled] = enabled }
    }

    suspend fun readMemoryBookStats(): MemoryBookStats {
        val now = System.currentTimeMillis()
        val today = todayKey(now)
        val p = context.dataStore.data.first()
        val firstMet = p[Keys.firstMetDate]?.takeIf { it.isNotBlank() } ?: run {
            context.dataStore.edit { it[Keys.firstMetDate] = today }
            today
        }
        val daysTogether = computeDaysTogether(firstMet, today)
        return MemoryBookStats(
            firstMetDate = firstMet,
            daysTogether = daysTogether,
            totalPatCount = p[Keys.totalPatCount] ?: 0,
            totalFeedCount = p[Keys.totalFeedCount] ?: 0,
            bestCatchStarsScore = p[Keys.bestCatchStarsScore] ?: 0,
            totalLightDayCount = p[Keys.totalLightDayCount] ?: 0
        )
    }

    suspend fun recordPatHeadMemory() {
        val today = todayKey()
        context.dataStore.edit { p ->
            if (p[Keys.firstMetDate].isNullOrBlank()) p[Keys.firstMetDate] = today
            p[Keys.totalPatCount] = (p[Keys.totalPatCount] ?: 0) + 1
        }
    }

    suspend fun recordFeedMemory() {
        val today = todayKey()
        context.dataStore.edit { p ->
            if (p[Keys.firstMetDate].isNullOrBlank()) p[Keys.firstMetDate] = today
            p[Keys.totalFeedCount] = (p[Keys.totalFeedCount] ?: 0) + 1
        }
    }

    suspend fun recordCatchStarsScore(score: Int) {
        val today = todayKey()
        context.dataStore.edit { p ->
            if (p[Keys.firstMetDate].isNullOrBlank()) p[Keys.firstMetDate] = today
            val prev = p[Keys.bestCatchStarsScore] ?: 0
            if (score > prev) p[Keys.bestCatchStarsScore] = score
        }
    }

    suspend fun recordLightDayMemory() {
        val today = todayKey()
        context.dataStore.edit { p ->
            if (p[Keys.firstMetDate].isNullOrBlank()) p[Keys.firstMetDate] = today
            p[Keys.totalLightDayCount] = (p[Keys.totalLightDayCount] ?: 0) + 1
        }
    }

    suspend fun readSpecialDayConfig(): SpecialDayConfig {
        val p = context.dataStore.data.first()
        return SpecialDayConfig(
            birthdayMd = p[Keys.birthdayMd].orEmpty(),
            lastCelebratedDate = p[Keys.specialLastCelebratedDate].orEmpty()
        )
    }

    suspend fun saveBirthdayMd(rawInput: String): SpecialDayConfig {
        val normalized = SpecialDayConfig.normalizeMonthDay(rawInput)
        context.dataStore.edit { p ->
            p[Keys.birthdayMd] = normalized
        }
        return readSpecialDayConfig()
    }

    suspend fun markSpecialDayCelebrated(dateKey: String) {
        context.dataStore.edit { p ->
            p[Keys.specialLastCelebratedDate] = dateKey
        }
    }

    suspend fun readWelcomeLetterSeen(): Boolean = context.dataStore.data.first()[Keys.welcomeLetterSeen] ?: false
    suspend fun markWelcomeLetterSeen() {
        context.dataStore.edit { it[Keys.welcomeLetterSeen] = true }
    }

    suspend fun readAiConfig(): AiConfig = withContext(Dispatchers.IO) {
        var credentialError: String? = null
        var p = context.dataStore.data.first()
        var apiKey = ""
        try {
            if (p[Keys.aiApiKey] != null) {
                // Encrypt and remove the legacy value in one atomic DataStore update.
                p = context.dataStore.edit { current ->
                    if (current[Keys.aiApiKeyEncrypted] == null) {
                        current[Keys.aiApiKeyEncrypted] = ApiKeyCipher.encrypt(current[Keys.aiApiKey].orEmpty())
                    }
                    current.remove(Keys.aiApiKey)
                }
            }
            apiKey = ApiKeyCipher.decrypt(p[Keys.aiApiKeyEncrypted].orEmpty())
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            // Keep the existing data for recovery; never fall back to using plaintext.
            credentialError = "API Key 无法安全读取，请重新输入并保存；也可以留空保存以清除密钥。"
        }
        AiConfig(
            userName = p[Keys.aiUserName].orEmpty(),
            baseUrl = p[Keys.aiBaseUrl].orEmpty(),
            apiKey = apiKey,
            credentialError = credentialError,
            model = p[Keys.aiModel].orEmpty(),
            // 人设是应用内固定的保密设定，不从用户可写入的偏好中恢复。
            persona = AiConfig.DEFAULT_PERSONA,
            userPreferences = p[Keys.aiUserPreferences].orEmpty()
        )
    }

    suspend fun saveAiConfig(config: AiConfig) = withContext(Dispatchers.IO) {
        require(config.apiKey.isBlank() || config.baseUrl.isBlank() || AiConfig.isSecureBaseUrl(config.baseUrl)) { AiConfig.HTTPS_ERROR }
        val encrypted = ApiKeyCipher.encrypt(config.apiKey.trim())
        context.dataStore.edit { p ->
            p[Keys.aiUserName] = config.userName.trim()
            p[Keys.aiBaseUrl] = AiConfig.normalizeBaseUrl(config.baseUrl)
            p[Keys.aiApiKeyEncrypted] = encrypted
            p.remove(Keys.aiApiKey)
            p[Keys.aiModel] = config.model.trim()
            p[Keys.aiPersona] = AiConfig.DEFAULT_PERSONA
            p[Keys.aiUserPreferences] = config.userPreferences.trim()
        }
    }

    private fun computeDaysTogether(firstMetDate: String, todayDate: String): Int {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val start = runCatching { fmt.parse(firstMetDate)?.time }.getOrNull() ?: return 1
        val end = runCatching { fmt.parse(todayDate)?.time }.getOrNull() ?: return 1
        val diffDays = ((end - start) / (24L * HOUR_MS)).toInt()
        return (diffDays + 1).coerceAtLeast(1)
    }
}

data class MemoryBookStats(
    val firstMetDate: String = "",
    val daysTogether: Int = 1,
    val totalPatCount: Int = 0,
    val totalFeedCount: Int = 0,
    val bestCatchStarsScore: Int = 0,
    val totalLightDayCount: Int = 0
)
