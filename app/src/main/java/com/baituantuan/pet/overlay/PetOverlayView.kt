package com.baituantuan.pet.overlay

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.Toast
import android.view.WindowManager
import android.view.ViewConfiguration
import android.os.Handler
import android.os.Looper
import com.baituantuan.pet.R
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
    init {
        setBackgroundColor(Color.TRANSPARENT)
        addView(petImage, LayoutParams(220, 220, Gravity.CENTER))
    }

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
