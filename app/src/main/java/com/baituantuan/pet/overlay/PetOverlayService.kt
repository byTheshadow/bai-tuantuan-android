package com.baituantuan.pet.overlay

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.WindowManager
import android.os.Handler
import android.os.Looper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.baituantuan.pet.MainActivity
import com.baituantuan.pet.R
import com.baituantuan.pet.engine.LocalSpeechEngine
import com.baituantuan.pet.engine.AndroidFeedbackPlayer
import com.baituantuan.pet.data.AppPreferences
import com.baituantuan.pet.data.UserMood
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PetOverlayService : Service() {
    private var windowManager: WindowManager? = null
    private var overlayView: PetOverlayView? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private val handler = Handler(Looper.getMainLooper())
    private val feedback = AndroidFeedbackPlayer()
    private val reminderTick = object : Runnable {
        override fun run() { checkProactiveReminder(); handler.postDelayed(this, millisUntilNextMinute()) }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, notification())
        if (Settings.canDrawOverlays(this)) { showOverlay(); handler.post(reminderTick) }
    }

    private fun showOverlay() {
        if (overlayView != null) return
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val prefs = AppPreferences(this)
        val speech = LocalSpeechEngine(this)
        overlayView = PetOverlayView(this, onTap = {
            scope.launch {
                val state = prefs.readPetState()
                val line = speech.choose("tap", state, true)
                val next = applyChanges(state.copy(mood = (state.mood + 2).coerceAtMost(100), lonely = (state.lonely - 1).coerceAtLeast(0), intimacy = (state.intimacy + 1).coerceAtMost(100), lastInteractionAt = System.currentTimeMillis()), line?.stateChanges.orEmpty())
                prefs.savePetState(next)
                line?.let { android.os.Handler(mainLooper).post { feedback.play("tap"); overlayView?.showBubble(it.text); android.widget.Toast.makeText(this@PetOverlayService, it.text, android.widget.Toast.LENGTH_SHORT).show() } }
            }
        }, onLongPress = {
            scope.launch { val state = prefs.readPetState(); android.os.Handler(mainLooper).post { feedback.play("tap"); overlayView?.showStatus(state) } }
        }, onMoodSelected = { mood ->
            scope.launch {
                val state = prefs.readPetState().copy(userMood = mood, lastInteractionAt = System.currentTimeMillis())
                prefs.savePetState(state)
                val label = when (mood) { UserMood.GOOD -> "开心"; UserMood.OKAY -> "还好"; UserMood.TIRED -> "有点累"; UserMood.LOW -> "低落"; else -> "现在的感觉" }
                android.os.Handler(mainLooper).post { feedback.play("tap"); overlayView?.showMoodSaved(label) }
            }
        })
        val params = WindowManager.LayoutParams(
            520, 330, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = android.view.Gravity.TOP or android.view.Gravity.END; y = 220 }
        runCatching { windowManager?.addView(overlayView, params) }
    }

    private fun checkProactiveReminder() {
        if (!Settings.canDrawOverlays(this)) return
        val now = Calendar.getInstance()
        val hour = now.get(Calendar.HOUR_OF_DAY)
        if (hour in 2..6) return
        scope.launch {
            val schedule = prefs.readSchedule()
            val trigger = matchingTrigger(schedule)
            if (trigger != null) {
                val key = "${dateKey()}_${SimpleDateFormat("HH:mm", Locale.US).format(Date())}_$trigger"
                if (prefs.readLastProactiveReminder() == key) return@launch
                val state = prefs.readPetState()
                val line = LocalSpeechEngine(this@PetOverlayService).choose(trigger, state, false) ?: return@launch
                prefs.saveLastProactiveReminder(key)
                prefs.savePetState(applyChanges(state, line.stateChanges))
                android.os.Handler(mainLooper).post {
                    feedback.play("reminder")
                    overlayView?.bounce()
                    overlayView?.showBubble(line.text)
                }
            }
        }
    }

    private fun matchingTrigger(schedule: com.baituantuan.pet.data.UserSchedule): String? {
        val now = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        return when {
            now == schedule.wakeUpTime -> "morning"
            schedule.breakfastReminderEnabled && now == schedule.breakfastReminderTime -> "breakfast"
            now == schedule.lunchTime -> "meal"
            now == schedule.dinnerStart -> "meal"
            now == schedule.expectedSleepTime -> "sleep"
            else -> null
        }
    }

    private fun applyChanges(state: com.baituantuan.pet.data.PetState, changes: Map<String, Int>): com.baituantuan.pet.data.PetState = state.copy(
        mood = (state.mood + (changes["mood"] ?: 0)).coerceIn(0, 100),
        energy = (state.energy + (changes["energy"] ?: 0)).coerceIn(0, 100),
        lonely = (state.lonely + (changes["lonely"] ?: 0)).coerceIn(0, 100),
        intimacy = (state.intimacy + (changes["intimacy"] ?: 0)).coerceIn(0, 100)
    )

    private fun dateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun millisUntilNextMinute(): Long {
        val now = Calendar.getInstance()
        return ((60 - now.get(Calendar.SECOND)) * 1000L - now.get(Calendar.MILLISECOND)).coerceAtLeast(1_000L)
    }

    override fun onDestroy() { handler.removeCallbacks(reminderTick); overlayView?.let { runCatching { windowManager?.removeView(it) } }; overlayView = null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification() = Notification.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_pet_notification).setContentTitle(getString(R.string.overlay_notification_title))
        .setContentText(getString(R.string.overlay_notification_text))
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        .setOngoing(true).build()

    private fun createChannel() { getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL_ID, getString(R.string.overlay_channel_name), NotificationManager.IMPORTANCE_LOW).apply { description = getString(R.string.overlay_channel_description) }) }
    companion object { private const val CHANNEL_ID = "pet_overlay"; private const val NOTIFICATION_ID = 1001 }
}
