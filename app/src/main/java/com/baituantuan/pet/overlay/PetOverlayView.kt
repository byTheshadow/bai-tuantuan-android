package com.baituantuan.pet.overlay

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.Toast
import android.widget.TextView
import android.graphics.drawable.GradientDrawable
import android.view.WindowManager
import android.view.View
import android.view.ViewConfiguration
import android.os.Handler
import android.os.Looper
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import com.baituantuan.pet.R
import com.baituantuan.pet.data.PetState
import kotlin.math.abs

class PetOverlayView(context: Context, private val onTap: () -> Unit, private val onLongPress: () -> Unit) : FrameLayout(context) {
    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false
    private var longPressed = false
    private val handler = Handler(Looper.getMainLooper())
    private val longPressTask = Runnable { if (!moved) { longPressed = true; onLongPress() } }
    private val petImage = ImageView(context).apply {
        setImageResource(R.drawable.pet_standing_default)
        adjustViewBounds = true
        contentDescription = "白团团"
    }
    private val speechBubble = TextView(context).apply {
        text = "团团在这里呢，等你来摸摸。"
        setTextColor(Color.rgb(46, 58, 107)); textSize = 14f; gravity = Gravity.CENTER
        setPadding(14, 8, 14, 8); background = rounded(Color.argb(242, 255, 255, 255), 20f)
    }
    private val statusPanel = TextView(context).apply {
        setTextColor(Color.rgb(46, 58, 107)); textSize = 13f; gravity = Gravity.CENTER_VERTICAL
        setPadding(16, 12, 16, 12); background = rounded(Color.argb(244, 246, 242, 255), 24f); visibility = GONE
    }
    init {
        setBackgroundColor(Color.TRANSPARENT)
        addView(petImage, LayoutParams(220, 220).apply { leftMargin = 0; topMargin = 42 })
        addView(speechBubble, LayoutParams(275, 72).apply { leftMargin = 225; topMargin = 20 })
        addView(statusPanel, LayoutParams(275, 190).apply { leftMargin = 225; topMargin = 105 })
        startBreathing()
    }

    private fun startBreathing() {
        ObjectAnimator.ofFloat(petImage, View.SCALE_X, 1f, 1.035f).apply {
            duration = 1800; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
        }.start()
        ObjectAnimator.ofFloat(petImage, View.SCALE_Y, 1f, 1.035f).apply {
            duration = 1800; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
        }.start()
    }

    fun bounce() {
        petImage.animate().translationY(-12f).scaleX(1.08f).scaleY(1.08f).setDuration(130)
            .withEndAction { petImage.animate().translationY(0f).scaleX(1f).scaleY(1f).setDuration(180).start() }.start()
    }

    fun showStatus(state: PetState) {
        statusPanel.text = "白团团的状态\n${moodText(state)} · ${activityFor(state)}\n\n心情 ${state.mood}　精力 ${state.energy}\n想你 ${state.lonely}　亲密 ${state.intimacy}\n饱腹 ${state.fullness}"
        statusPanel.visibility = VISIBLE
        speechBubble.text = "被你摸到啦，团团会安静陪着你。"
    }
    fun showBubble(text: String) { speechBubble.text = text }
    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply { setColor(color); cornerRadius = radius }
    private fun moodText(state: PetState) = when { state.mood >= 80 -> "软乎乎的"; state.mood < 40 -> "有一点安静"; else -> "舒服地陪着你" }
    private fun activityFor(state: PetState) = when { state.energy < 30 -> "准备睡觉"; state.fullness < 30 -> "肚肚空空"; state.mood > 80 -> "轻松画画"; else -> "上学 / 写代码" }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val params = layoutParams as? WindowManager.LayoutParams ?: return true
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                startX = params.x
                startY = params.y
                moved = false
                longPressed = false
                handler.postDelayed(longPressTask, ViewConfiguration.getLongPressTimeout().toLong())
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - downRawX).toInt()
                val dy = (event.rawY - downRawY).toInt()
                if (abs(dx) > 12 || abs(dy) > 12) { moved = true; handler.removeCallbacks(longPressTask) }
                params.x = startX - dx
                params.y = startY + dy
                runCatching { manager.updateViewLayout(this, params) }
                return true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressTask)
                if (!moved && !longPressed) {
                    bounce()
                    performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                    Toast.makeText(context, "团团收到啦", Toast.LENGTH_SHORT).show()
                    onTap()
                }
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> return true
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
