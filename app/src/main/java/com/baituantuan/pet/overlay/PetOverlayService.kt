package com.baituantuan.pet.overlay

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.WindowManager
import com.baituantuan.pet.MainActivity
import com.baituantuan.pet.R
import com.baituantuan.pet.engine.LocalSpeechEngine
import com.baituantuan.pet.data.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PetOverlayService : Service() {
    private var windowManager: WindowManager? = null
    private var overlayView: PetOverlayView? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, notification())
        if (Settings.canDrawOverlays(this)) showOverlay()
    }

    private fun showOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val prefs = AppPreferences(this)
        val speech = LocalSpeechEngine(this)
        overlayView = PetOverlayView(this, onTap = {
            scope.launch {
                val state = prefs.readPetState()
                val line = speech.choose("tap", state, true)
                val next = state.copy(mood = (state.mood + 2).coerceAtMost(100), lonely = (state.lonely - 1).coerceAtLeast(0), intimacy = (state.intimacy + 1).coerceAtMost(100), lastInteractionAt = System.currentTimeMillis())
                prefs.savePetState(next)
                line?.let { android.os.Handler(mainLooper).post { android.widget.Toast.makeText(this@PetOverlayService, it.text, android.widget.Toast.LENGTH_SHORT).show() } }
            }
        }, onLongPress = {
            startActivity(Intent(this, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP); putExtra(MainActivity.EXTRA_OPEN_PANEL, true) })
        })
        val params = WindowManager.LayoutParams(
            220, 220, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = android.view.Gravity.TOP or android.view.Gravity.END; y = 220 }
        runCatching { windowManager?.addView(overlayView, params) }
    }

    override fun onDestroy() { overlayView?.let { runCatching { windowManager?.removeView(it) } }; overlayView = null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification() = Notification.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_pet_notification).setContentTitle(getString(R.string.overlay_notification_title))
        .setContentText(getString(R.string.overlay_notification_text))
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        .setOngoing(true).build()

    private fun createChannel() { getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL_ID, getString(R.string.overlay_channel_name), NotificationManager.IMPORTANCE_LOW).apply { description = getString(R.string.overlay_channel_description) }) }
    companion object { private const val CHANNEL_ID = "pet_overlay"; private const val NOTIFICATION_ID = 1001 }
}
