package com.baituantuan.pet.data

enum class UserMood { UNKNOWN, GOOD, OKAY, LOW, OVERWHELMED, TIRED, ANXIOUS, SAD, CALM }
enum class Fullness { EMPTY, LOW, OKAY, FULL }

data class PetState(
    val mood: Int = 72,
    val energy: Int = 68,
    val lonely: Int = 10,
    val intimacy: Int = 0,
    val userMood: UserMood = UserMood.UNKNOWN,
    val fullness: Int = 70,
    val lastInteractionAt: Long? = null
)

data class QuietHoursConfig(
    val start: String = "02:00",
    val end: String = "07:00",
    val allowUserRequested: Boolean = true,
    val allowUserInitiatedResponse: Boolean = true,
    val allowProactivePlayInvite: Boolean = false
)

data class UserSchedule(
    val wakeUpTime: String = "07:00",
    val proactiveRemindersEnabled: Boolean = true,
    val morningReminderEnabled: Boolean = true,
    val breakfastReminderEnabled: Boolean = false,
    val breakfastReminderTime: String? = null,
    val lunchTime: String = "13:00",
    val lunchReminderEnabled: Boolean = true,
    val dinnerStart: String = "18:00",
    val dinnerEnd: String = "19:00",
    val dinnerReminderEnabled: Boolean = true,
    val expectedSleepTime: String = "01:00",
    val sleepReminderEnabled: Boolean = true,
    val quietHours: QuietHoursConfig = QuietHoursConfig()
)

interface LocalStateStore {
    suspend fun readPetState(): PetState
    suspend fun savePetState(state: PetState)
    suspend fun readSchedule(): UserSchedule
    suspend fun saveSchedule(schedule: UserSchedule)
    suspend fun readUserName(): String?
    suspend fun saveUserName(name: String)
}
