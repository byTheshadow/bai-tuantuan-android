package com.baituantuan.pet.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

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
    }

    override suspend fun readPetState(): PetState {
        val p = context.dataStore.data.first()
        return PetState(
            mood = p[Keys.mood] ?: 72, energy = p[Keys.energy] ?: 68,
            lonely = p[Keys.lonely] ?: 10, intimacy = p[Keys.intimacy] ?: 0,
            userMood = p[Keys.userMood]?.let { runCatching { UserMood.valueOf(it) }.getOrNull() } ?: UserMood.UNKNOWN,
            fullness = p[Keys.fullness] ?: 70, lastInteractionAt = p[Keys.lastInteraction]
        )
    }

    override suspend fun savePetState(state: PetState) { context.dataStore.edit { p ->
        p[Keys.mood] = state.mood; p[Keys.energy] = state.energy; p[Keys.lonely] = state.lonely
        p[Keys.intimacy] = state.intimacy; p[Keys.userMood] = state.userMood.name; p[Keys.fullness] = state.fullness
        state.lastInteractionAt?.let { p[Keys.lastInteraction] = it }
    } }

    override suspend fun readSchedule() = UserSchedule()
    override suspend fun saveSchedule(schedule: UserSchedule) { /* schema reserved for settings persistence */ }
    override suspend fun readUserName() = context.dataStore.data.first()[Keys.userName]
    override suspend fun saveUserName(name: String) { context.dataStore.edit { it[Keys.userName] = name.trim() } }
}
