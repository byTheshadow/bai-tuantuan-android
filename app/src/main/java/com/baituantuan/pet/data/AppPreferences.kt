package com.baituantuan.pet.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlin.math.floor

private const val LONELINESS_DECAY_INTERVAL_MS = 6 * 60 * 60 * 1000L
private const val LONELINESS_DECAY_AMOUNT = 3
private const val MOOD_DECAY_PER_INTERVAL = 1

private val Context.dataStore by preferencesDataStore("bai_tuantuan_preferences")

class AppPreferences(private val context: Context) : LocalStateStore {
    private object Keys {
        val userName = stringPreferencesKey("user_name")
        val mood = intPreferencesKey("pet_mood")
        val energy = intPreferencesKey("pet_energy")
        val lonely = intPreferencesKey("pet_lonely")
        val intimacy = intPreferencesKey("pet_intimacy")
        val userMood = stringPreferencesKey("user_mood")
        val fullness = intPreferencesKey("pet_fullness")
        val lastInteraction = longPreferencesKey("last_interaction_at")
        val lastLonelinessDecay = longPreferencesKey("last_loneliness_decay_at")
        val wakeUpTime = stringPreferencesKey("wake_up_time")
        val breakfastEnabled = booleanPreferencesKey("breakfast_enabled")
        val breakfastTime = stringPreferencesKey("breakfast_time")
        val lunchTime = stringPreferencesKey("lunch_time")
        val dinnerStart = stringPreferencesKey("dinner_start")
        val dinnerEnd = stringPreferencesKey("dinner_end")
        val sleepTime = stringPreferencesKey("sleep_time")
        val lastProactiveReminder = stringPreferencesKey("last_proactive_reminder")
        val petSizePercent = intPreferencesKey("pet_size_percent")
    }

    override suspend fun readPetState(): PetState {
        val p = context.dataStore.data.first()
        val raw = PetState(
            mood = p[Keys.mood] ?: 72, energy = p[Keys.energy] ?: 68,
            lonely = p[Keys.lonely] ?: 10, intimacy = p[Keys.intimacy] ?: 0,
            userMood = p[Keys.userMood]?.let { runCatching { UserMood.valueOf(it) }.getOrNull() } ?: UserMood.UNKNOWN,
            fullness = p[Keys.fullness] ?: 70, lastInteractionAt = p[Keys.lastInteraction]
        )
        val interactionAt = raw.lastInteractionAt ?: return raw
        val now = System.currentTimeMillis()
        val decayCursor = (p[Keys.lastLonelinessDecay] ?: interactionAt).coerceAtLeast(interactionAt)
        val intervals = floor((now - decayCursor).coerceAtLeast(0L).toDouble() / LONELINESS_DECAY_INTERVAL_MS).toInt()
        if (intervals <= 0) return raw
        val next = raw.copy(
            lonely = (raw.lonely + intervals * LONELINESS_DECAY_AMOUNT).coerceAtMost(100),
            mood = (raw.mood - intervals * MOOD_DECAY_PER_INTERVAL).coerceAtLeast(0)
        )
        context.dataStore.edit { values ->
            values[Keys.lonely] = next.lonely
            values[Keys.mood] = next.mood
            values[Keys.lastLonelinessDecay] = decayCursor + intervals * LONELINESS_DECAY_INTERVAL_MS
        }
        return next
    }

    override suspend fun savePetState(state: PetState) { context.dataStore.edit { p ->
        val previousInteraction = p[Keys.lastInteraction]
        p[Keys.mood] = state.mood; p[Keys.energy] = state.energy; p[Keys.lonely] = state.lonely
        p[Keys.intimacy] = state.intimacy; p[Keys.userMood] = state.userMood.name; p[Keys.fullness] = state.fullness
        state.lastInteractionAt?.let {
            p[Keys.lastInteraction] = it
            if (previousInteraction != it) p[Keys.lastLonelinessDecay] = it
        }
    } }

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
    override suspend fun saveSchedule(schedule: UserSchedule) { context.dataStore.edit { p ->
        p[Keys.wakeUpTime] = schedule.wakeUpTime
        p[Keys.breakfastEnabled] = schedule.breakfastReminderEnabled
        schedule.breakfastReminderTime?.let { p[Keys.breakfastTime] = it }
        p[Keys.lunchTime] = schedule.lunchTime
        p[Keys.dinnerStart] = schedule.dinnerStart
        p[Keys.dinnerEnd] = schedule.dinnerEnd
        p[Keys.sleepTime] = schedule.expectedSleepTime
    } }
    override suspend fun readUserName() = context.dataStore.data.first()[Keys.userName]
    override suspend fun saveUserName(name: String) { context.dataStore.edit { it[Keys.userName] = name.trim() } }

    suspend fun readPetSizePercent(): Int = context.dataStore.data.first()[Keys.petSizePercent] ?: 100
    suspend fun savePetSizePercent(value: Int) { context.dataStore.edit { it[Keys.petSizePercent] = value.coerceIn(70, 135) } }

    suspend fun readLastProactiveReminder(): String? = context.dataStore.data.first()[Keys.lastProactiveReminder]
    suspend fun saveLastProactiveReminder(key: String) { context.dataStore.edit { it[Keys.lastProactiveReminder] = key } }
}
