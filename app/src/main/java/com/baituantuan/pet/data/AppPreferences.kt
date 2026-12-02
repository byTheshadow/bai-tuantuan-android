package com.baituantuan.pet.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val HOUR_MS = 60L * 60L * 1000L

private val Context.dataStore by preferencesDataStore("bai_tuantuan_preferences")

class AppPreferences(private val context: Context) : LocalStateStore {
    private object Keys {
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
        val wakeUpTime = stringPreferencesKey("wake_up_time")
        val breakfastEnabled = booleanPreferencesKey("breakfast_enabled")
        val breakfastTime = stringPreferencesKey("breakfast_time")
        val lunchTime = stringPreferencesKey("lunch_time")
        val dinnerStart = stringPreferencesKey("dinner_start")
        val dinnerEnd = stringPreferencesKey("dinner_end")
        val sleepTime = stringPreferencesKey("sleep_time")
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
            breakfastReminderEnabled = p[Keys.breakfastEnabled] ?: false,
            breakfastReminderTime = p[Keys.breakfastTime],
            lunchTime = p[Keys.lunchTime] ?: "13:00",
            dinnerStart = p[Keys.dinnerStart] ?: "18:00",
            dinnerEnd = p[Keys.dinnerEnd] ?: "19:00",
            expectedSleepTime = p[Keys.sleepTime] ?: "01:00"
        )
    }

    override suspend fun saveSchedule(schedule: UserSchedule) {
        context.dataStore.edit { p ->
            p[Keys.wakeUpTime] = schedule.wakeUpTime
            p[Keys.breakfastEnabled] = schedule.breakfastReminderEnabled
            schedule.breakfastReminderTime?.let { p[Keys.breakfastTime] = it }
            p[Keys.lunchTime] = schedule.lunchTime
            p[Keys.dinnerStart] = schedule.dinnerStart
            p[Keys.dinnerEnd] = schedule.dinnerEnd
            p[Keys.sleepTime] = schedule.expectedSleepTime
        }
    }

    override suspend fun readUserName() = context.dataStore.data.first()[Keys.userName]
    override suspend fun saveUserName(name: String) { context.dataStore.edit { it[Keys.userName] = name.trim() } }

    suspend fun readPetSizePercent(): Int = context.dataStore.data.first()[Keys.petSizePercent] ?: 100
    suspend fun savePetSizePercent(value: Int) { context.dataStore.edit { it[Keys.petSizePercent] = value.coerceIn(70, 135) } }

    suspend fun readLastProactiveReminder(): String? = context.dataStore.data.first()[Keys.lastProactiveReminder]
    suspend fun saveLastProactiveReminder(key: String) { context.dataStore.edit { it[Keys.lastProactiveReminder] = key } }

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
}
