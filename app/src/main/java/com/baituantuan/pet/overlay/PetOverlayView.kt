package com.baituantuan.pet.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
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

private class RingStatView(context: Context, private val label: String, private val color: Int) : View(context) {
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 9f; color = Color.argb(50, 90, 166, 242) }
    private val progress = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 9f; strokeCap = Paint.Cap.ROUND; this.color = color }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; textSize = 18f; this.color = Color.rgb(62, 76, 112) }
    private val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 12f; this.color = Color.rgb(140, 152, 182) }
    private var value = 0
    fun setValue(next: Int) { value = next.coerceIn(0, 100); invalidate() }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val centerX = width / 2f
        val radius = min(width, height - 28) / 2f - 7f
        val centerY = radius + 7f
        val bounds = RectF(centerX - radius, centerY - radius, centerX + radius, centerY + radius)
        canvas.drawArc(bounds, 0f, 360f, false, track)
        canvas.drawArc(bounds, -90f, 360f * value / 100f, false, progress)
        canvas.drawText(value.toString(), centerX, centerY + 6f, text)
        canvas.drawText(label, centerX, height - 4f, caption)
    }
}

class PetOverlayView(context: Context, private val onTap: () -> Unit, private val onLongPress: () -> Unit, private val onMoodSelected: (UserMood) -> Unit, private val onPatHead: () -> Unit, private val onSizeChanged: (Int) -> Unit) : FrameLayout(context) {
    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false
    private var longPressed = false
    private var petSizePercent = 100
    private var petSizePx = 220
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
    private val statusAvatar = ImageView(context).apply {
        adjustViewBounds = true
        contentDescription = "白团团当前状态"
    }
    private val feelText = TextView(context).apply {
        setTextColor(Color.rgb(242, 114, 159)); textSize = 13f
    }
    private val activityText = TextView(context).apply {
        setTextColor(Color.rgb(140, 152, 182)); textSize = 12f
    }
    private val moodRing = RingStatView(context, "心情", Color.rgb(255, 158, 196))
    private val energyRing = RingStatView(context, "精力", Color.rgb(90, 166, 242))
    private val lonelyRing = RingStatView(context, "想你", Color.rgb(183, 155, 255))
    private val intimacyRing = RingStatView(context, "亲密", Color.rgb(242, 114, 159))
    private val fullnessRing = RingStatView(context, "饱腹", Color.rgb(104, 187, 219))
    private val statusContent = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, 12)
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(14, 14, 14, 4)
            addView(statusAvatar, LinearLayout.LayoutParams(72, 72).apply { marginEnd = 10 })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(context).apply { text = "白团团"; setTextColor(Color.rgb(62, 76, 112)); textSize = 19f; typeface = android.graphics.Typeface.DEFAULT_BOLD })
                addView(feelText, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT).apply { topMargin = 3 })
                addView(activityText, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT).apply { topMargin = 4 })
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        addView(header, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(8, 6, 8, 2)
            addView(moodRing, LinearLayout.LayoutParams(0, 88, 1f))
            addView(energyRing, LinearLayout.LayoutParams(0, 88, 1f))
            addView(lonelyRing, LinearLayout.LayoutParams(0, 88, 1f))
        }, LinearLayout.LayoutParams(-1, 94))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(56, 0, 56, 2)
            addView(intimacyRing, LinearLayout.LayoutParams(0, 88, 1f))
            addView(fullnessRing, LinearLayout.LayoutParams(0, 88, 1f))
        }, LinearLayout.LayoutParams(-1, 94))
        addView(TextView(context).apply {
            text = "🤍  摸摸头"
            setTextColor(Color.rgb(180, 55, 112)); textSize = 15f; gravity = Gravity.CENTER; isClickable = true; isFocusable = true
            includeFontPadding = false; minHeight = 52; setPadding(12, 0, 12, 0)
            background = rounded(Color.rgb(255, 217, 231), 22f)
            setOnClickListener { onPatHead() }
        }, LinearLayout.LayoutParams(-1, 52).apply { setMargins(14, 4, 14, 8) })
        val label = TextView(context).apply { text = "现在的你感觉怎么样？"; setTextColor(Color.rgb(107, 115, 153)); textSize = 12f; setPadding(16, 0, 16, 4) }
        addView(label, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        val moodRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; setPadding(10, 0, 10, 0) }
        listOf(UserMood.GOOD to "开心", UserMood.OKAY to "还好", UserMood.TIRED to "有点累", UserMood.LOW to "低落").forEach { (mood, labelText) ->
            moodRow.addView(TextView(context).apply {
                text = labelText; textSize = 12f; gravity = Gravity.CENTER; isClickable = true; isFocusable = true
                setTextColor(Color.rgb(62, 76, 112)); minHeight = 40; setPadding(2, 0, 2, 0); background = rounded(Color.rgb(239, 246, 255), 16f)
                setOnClickListener { onMoodSelected(mood) }
            }, LinearLayout.LayoutParams(0, 42, 1f).apply { marginStart = 2; marginEnd = 2 })
        }
        addView(moodRow, LinearLayout.LayoutParams(-1, 48))
        val sizeLabel = TextView(context).apply { text = "团团大小"; setTextColor(Color.rgb(107, 115, 153)); textSize = 12f; setPadding(16, 8, 16, 2) }
        addView(sizeLabel, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(14, 2, 14, 8)
            addView(TextView(context).apply { text = "−"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(Color.rgb(62, 76, 112)); isClickable = true; background = rounded(Color.rgb(239, 246, 255), 14f); setOnClickListener { setPetSize(petSizePercent - 10, true) } }, LinearLayout.LayoutParams(48, 42))
            addView(TextView(context).apply { tag = "size_value"; text = "100%"; gravity = Gravity.CENTER; textSize = 13f; setTextColor(Color.rgb(62, 76, 112)) }, LinearLayout.LayoutParams(0, 42, 1f))
            addView(TextView(context).apply { text = "+"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(Color.rgb(62, 76, 112)); isClickable = true; background = rounded(Color.rgb(239, 246, 255), 14f); setOnClickListener { setPetSize(petSizePercent + 10, true) } }, LinearLayout.LayoutParams(48, 42))
        }, LinearLayout.LayoutParams(-1, 50))
    }
    private val statusPanel = BoundedScrollView(context).apply {
        setPadding(0, 0, 0, 8)
        background = rounded(Color.argb(248, 255, 255, 255), 28f).apply { setStroke(3, Color.rgb(198, 221, 246)) }
        elevation = 16f; visibility = GONE
        addView(statusContent, LayoutParams(-1, LayoutParams.WRAP_CONTENT))
    }
    private var currentState = PetState()
    private var temporaryPoseToken = 0
    init {
        setBackgroundColor(Color.TRANSPARENT)
        addView(petImage, LayoutParams(petSizePx, petSizePx).apply { leftMargin = 0; topMargin = 42 })
        addView(speechBubble, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { leftMargin = 10; rightMargin = 10; topMargin = 0 })
        val panelWidth = min(380, max(270, resources.displayMetrics.widthPixels - 250))
        addView(statusPanel, LayoutParams(panelWidth, LayoutParams.WRAP_CONTENT).apply { leftMargin = petSizePx; topMargin = 135 })
        petImage.setOnTouchListener { _, event -> handleTouchEvent(event) }
        setOnClickListener { if (statusPanel.visibility == VISIBLE) hideStatus() }
        statusPanel.setOnClickListener { }
        speechBubble.setOnClickListener { }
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
        feelText.text = "现在 ${moodText(state)}"
        activityText.text = "正在${activityFor(state)}"
        statusAvatar.setImageResource(poseForState(state))
        moodRing.setValue(state.mood); energyRing.setValue(state.energy); lonelyRing.setValue(state.lonely)
        intimacyRing.setValue(state.intimacy); fullnessRing.setValue(state.fullness)
        statusPanel.visibility = VISIBLE
        speechBubble.text = "被你摸到啦，团团会安静陪着你。"
    }
    fun hideStatus() { statusPanel.visibility = GONE }
    fun showMoodSaved(label: String) { speechBubble.text = "收到啦，团团会记得你现在的感觉：$label"; bounce() }
    fun showBubble(text: String) { speechBubble.text = text }
    fun updateState(state: PetState) { currentState = state; if (statusPanel.visibility == VISIBLE) showStatus(state); setPoseForState(state) }
    fun setPetSize(percent: Int, notify: Boolean = false) {
        petSizePercent = percent.coerceIn(70, 135)
        petSizePx = (220 * petSizePercent / 100f).toInt()
        petImage.layoutParams = (petImage.layoutParams as LayoutParams).apply { width = petSizePx; height = petSizePx }
        (statusPanel.layoutParams as? LayoutParams)?.let { it.leftMargin = petSizePx; statusPanel.layoutParams = it }
        statusContent.findViewWithTag<TextView>("size_value")?.text = "$petSizePercent%"
        if (notify) onSizeChanged(petSizePercent)
        requestLayout()
    }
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
        petImage.setImageResource(poseForState(state))
    }
    private fun poseForState(state: PetState): Int {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return when {
            state.energy < 30 || hour >= 23 || hour < 7 -> R.drawable.pet_sleepy
            state.fullness < 35 -> R.drawable.pet_eating
            hour in 7..12 -> R.drawable.pet_school
            hour in 13..18 -> R.drawable.pet_coding
            state.mood >= 80 -> R.drawable.pet_happy
            else -> R.drawable.pet_companion
        }
    }
    private fun setEdgePose(edge: Int) {
        petImage.setImageResource(when (edge) { 0 -> R.drawable.pet_side_peek; 1 -> R.drawable.pet_side_peek; else -> R.drawable.pet_bottom })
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
                    performClick()
                } else if (moved) {
                    snapToNearestEdge(params, event.rawX, event.rawY, manager)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> return true
        }
        return true
    }

    private fun snapToNearestEdge(params: WindowManager.LayoutParams, rawX: Float, rawY: Float, manager: WindowManager) {
        val width = resources.displayMetrics.widthPixels
        val height = resources.displayMetrics.heightPixels
        val right = width - rawX
        val bottom = height - rawY
        val edge = if (bottom <= min(rawX, right)) 2 else if (rawX <= right) 0 else 1
        when (edge) {
            0 -> { params.gravity = Gravity.TOP or Gravity.START; params.x = 0; params.y = (rawY - petSizePx / 2f).toInt().coerceIn(0, height - petSizePx) }
            1 -> { params.gravity = Gravity.TOP or Gravity.END; params.x = 0; params.y = (rawY - petSizePx / 2f).toInt().coerceIn(0, height - petSizePx) }
            else -> { params.gravity = Gravity.TOP or Gravity.START; params.x = ((width - params.width) / 2).coerceAtLeast(0); params.y = (height - petSizePx - 58).coerceAtLeast(0) }
        }
        runCatching { manager.updateViewLayout(this, params) }
        setEdgePose(edge)
        handler.postDelayed({ setPoseForState(currentState) }, 4200L)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = handleTouchEvent(event)

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
