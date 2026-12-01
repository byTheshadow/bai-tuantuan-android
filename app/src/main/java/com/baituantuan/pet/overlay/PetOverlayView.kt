package com.baituantuan.pet.overlay

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.Toast
import android.widget.TextView
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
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
import com.baituantuan.pet.data.UserMood
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private class BoundedScrollView(context: Context) : ScrollView(context) {
    private val maxHeightPx = (resources.displayMetrics.heightPixels * 0.62f).toInt().coerceAtLeast(360)
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val capped = MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST)
        super.onMeasure(widthMeasureSpec, capped)
    }
}

class PetOverlayView(context: Context, private val onTap: () -> Unit, private val onLongPress: () -> Unit, private val onMoodSelected: (UserMood) -> Unit, private val onPatHead: () -> Unit) : FrameLayout(context) {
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
        includeFontPadding = true; minHeight = 76; maxLines = 4; setPadding(16, 14, 16, 14); background = rounded(Color.argb(242, 255, 255, 255), 20f)
    }
    private val statusText = TextView(context).apply {
        setTextColor(Color.rgb(46, 58, 107)); textSize = 13f; gravity = Gravity.CENTER_VERTICAL
        setPadding(16, 12, 16, 4)
    }
    private val statusContent = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, 12)
        addView(statusText, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        val label = TextView(context).apply { text = "现在的你感觉怎么样？"; setTextColor(Color.rgb(107, 115, 153)); textSize = 12f; setPadding(16, 0, 16, 4) }
        addView(label, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        val moodRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; setPadding(10, 0, 10, 0) }
        listOf(UserMood.GOOD to "开心", UserMood.OKAY to "还好", UserMood.TIRED to "有点累", UserMood.LOW to "低落").forEach { (mood, labelText) ->
            moodRow.addView(Button(context).apply {
                text = labelText; textSize = 11f; minHeight = 0; minimumHeight = 0; setPadding(2, 0, 2, 0)
                setOnClickListener { onMoodSelected(mood) }
            }, LinearLayout.LayoutParams(0, 38, 1f).apply { marginStart = 2; marginEnd = 2 })
        }
        addView(moodRow, LinearLayout.LayoutParams(-1, 48))
        addView(Button(context).apply {
            text = "🤍  摸摸头"
            setOnClickListener { onPatHead() }
        }, LinearLayout.LayoutParams(-1, 48).apply { setMargins(12, 8, 12, 0) })
    }
    private val statusPanel = BoundedScrollView(context).apply {
        setPadding(0, 0, 0, 8)
        background = rounded(Color.argb(244, 246, 242, 255), 24f); visibility = GONE
        addView(statusContent, LayoutParams(-1, LayoutParams.WRAP_CONTENT))
    }
    private var currentState = PetState()
    private var temporaryPoseToken = 0
    init {
        setBackgroundColor(Color.TRANSPARENT)
        addView(petImage, LayoutParams(220, 220).apply { leftMargin = 0; topMargin = 42 })
        addView(speechBubble, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { leftMargin = 10; rightMargin = 10; topMargin = 0 })
        val panelWidth = min(380, max(270, resources.displayMetrics.widthPixels - 250))
        addView(statusPanel, LayoutParams(panelWidth, LayoutParams.WRAP_CONTENT).apply { leftMargin = 220; topMargin = 135 })
        petImage.setOnTouchListener { _, event -> handleTouchEvent(event) }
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
        currentState = state
        statusText.text = "白团团的状态\n${moodText(state)} · ${activityFor(state)}\n\n心情 ${state.mood}　精力 ${state.energy}\n想你 ${state.lonely}　亲密 ${state.intimacy}\n饱腹 ${state.fullness}"
        statusPanel.visibility = VISIBLE
        speechBubble.text = "被你摸到啦，团团会安静陪着你。"
    }
    fun showMoodSaved(label: String) { speechBubble.text = "收到啦，团团会记得你现在的感觉：$label"; bounce() }
    fun showBubble(text: String) { speechBubble.text = text }
    fun updateState(state: PetState) { currentState = state; if (statusPanel.visibility == VISIBLE) showStatus(state); setPoseForState(state) }
    fun showPoseFor(action: String, durationMs: Long = 4200L) {
        val pose = when (action) {
            "tap", "pat_head", "happy" -> R.drawable.pet_happy
            "school" -> R.drawable.pet_school
            "coding" -> R.drawable.pet_coding
            "eating" -> R.drawable.pet_eating
            "drink" -> R.drawable.pet_drink
            "sleepy" -> R.drawable.pet_sleepy
            else -> R.drawable.pet_companion
        }
        petImage.setImageResource(pose)
        val token = ++temporaryPoseToken
        if (durationMs > 0) handler.postDelayed({ if (token == temporaryPoseToken) setPoseForState(currentState) }, durationMs)
    }
    private fun setPoseForState(state: PetState) {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val pose = when {
            state.energy < 30 || hour >= 23 || hour < 7 -> R.drawable.pet_sleepy
            state.fullness < 35 -> R.drawable.pet_eating
            hour in 7..12 -> R.drawable.pet_school
            hour in 13..18 -> R.drawable.pet_coding
            state.mood >= 80 -> R.drawable.pet_happy
            else -> R.drawable.pet_companion
        }
        petImage.setImageResource(pose)
    }
    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply { setColor(color); cornerRadius = radius }
    private fun moodText(state: PetState) = when { state.mood >= 80 -> "软乎乎的"; state.mood < 40 -> "有一点安静"; else -> "舒服地陪着你" }
    private fun activityFor(state: PetState) = when { state.energy < 30 -> "准备睡觉"; state.fullness < 30 -> "肚肚空空"; state.mood > 80 -> "轻松画画"; else -> "上学 / 写代码" }

    private fun handleTouchEvent(event: MotionEvent): Boolean {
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

    override fun onTouchEvent(event: MotionEvent): Boolean = handleTouchEvent(event)

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
