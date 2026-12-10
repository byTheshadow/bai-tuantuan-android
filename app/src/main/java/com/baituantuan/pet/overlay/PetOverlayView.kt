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
import android.widget.TextView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.EditText
import android.text.InputType
import android.view.inputmethod.InputMethodManager
import android.graphics.drawable.GradientDrawable
import android.view.WindowManager
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.os.Handler
import android.os.Looper
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import com.baituantuan.pet.R
import com.baituantuan.pet.data.PetFood
import com.baituantuan.pet.data.PetState
import com.baituantuan.pet.data.PetStateEngine
import com.baituantuan.pet.data.UserMood
import com.baituantuan.pet.data.WeatherKind
import com.baituantuan.pet.data.WeatherSnapshot
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val MOOD_QUESTION_COOLDOWN_MS = 60L * 60L * 1000L

private class BoundedScrollView(context: Context) : ScrollView(context) {
    private var maxHeightPx = (resources.displayMetrics.heightPixels * 0.50f).toInt().coerceAtLeast(320)

    fun setMaxHeightPx(limitPx: Int) {
        val next = limitPx.coerceAtLeast(240)
        if (next != maxHeightPx) {
            maxHeightPx = next
            requestLayout()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val capped = MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST)
        super.onMeasure(widthMeasureSpec, capped)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_MOVE) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        super.onTouchEvent(ev)
        return true
    }
}

private class CuteRingStatView(
    context: Context,
    private val label: String,
    private val iconText: String,
    private val accentColor: Int
) : View(context) {
    private val density = resources.displayMetrics.density
    private fun dpF(value: Float) = value * density

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpF(5f)
        color = Color.WHITE
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpF(5f)
        strokeCap = Paint.Cap.ROUND
        color = accentColor
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dpF(13f)
        color = accentColor
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dpF(12.5f)
        color = Color.rgb(62, 76, 112)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dpF(10.5f)
        color = Color.rgb(140, 152, 182)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private var value = 0

    fun setValue(next: Int) {
        value = next.coerceIn(0, 100)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val centerX = width / 2f
        val ringDiameter = min(width.toFloat() - dpF(8f), dpF(42f))
        val radius = ringDiameter / 2f
        val centerY = radius + dpF(4f)
        val bounds = RectF(centerX - radius, centerY - radius, centerX + radius, centerY + radius)

        canvas.drawArc(bounds, 0f, 360f, false, trackPaint)
        canvas.drawArc(bounds, -90f, 360f * value / 100f, false, progressPaint)

        val iconBaseline = centerY - (iconPaint.descent() + iconPaint.ascent()) / 2f
        canvas.drawText(iconText, centerX, iconBaseline, iconPaint)

        val valueY = centerY + radius + dpF(14f)
        canvas.drawText(value.toString(), centerX, valueY, valuePaint)

        val labelY = valueY + dpF(13f)
        canvas.drawText(label, centerX, labelY, labelPaint)
    }
}

class PetOverlayView(
    context: Context,
    private val onTap: () -> Unit,
    private val onLongPress: () -> Unit,
    private val onMoodSelected: (UserMood) -> Unit,
    private val onPatHead: () -> Unit,
    private val onSizeChanged: (Int) -> Unit,
    private val onPlayCatchStars: () -> Unit = {},
    private val onPlayRps: () -> Unit = {},
    private val onFeedFood: (PetFood) -> Unit = {},
    private val onOpenLightDay: () -> Unit = {},
    private val onQuickChatMessage: (String) -> Unit = {},
    private val onQuickChatInputMode: (Boolean) -> Unit = {},
    private val onOpenFullChat: () -> Unit = {}
) : FrameLayout(context) {
    private val density = resources.displayMetrics.density
    private fun dp(value: Int) = (value * density).toInt()
    private fun dpF(value: Float) = value * density

    private var downRawX = 0f
    private var downRawY = 0f
    private var lastDragRawX = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false
    private var longPressed = false
    private var isDraggingPet = false
    private var isDockedPose = false
    private var petSizePercent = 100
    private var petSizePx = 220
    private var dockedEdge = 1 // 0: 左边, 1: 右边, 2: 底边
    private var bubbleToken = 0
    private var temporaryPoseUntilMs = 0L
    private var hapticEnabled = true
    private var isHiddenToHandle = false
    private var moodQuestionCooldownUntilMs = 0L
    private val defaultBubbleDurationMs = 3200L
    private var snapAnimator: ValueAnimator? = null
    private var poutRotAnimator: ObjectAnimator? = null
    private var poutShiftAnimator: ObjectAnimator? = null
    private val breathingAnimators = mutableListOf<ObjectAnimator>()
    private val handler = Handler(Looper.getMainLooper())
    private val longPressTask = Runnable { if (!moved) { longPressed = true; onLongPress() } }
    private val idlePoseRefresh = object : Runnable {
        override fun run() {
            if (!isDraggingPet && !isDockedPose && !isHiddenToHandle &&
                statusPanel.visibility != VISIBLE && System.currentTimeMillis() >= temporaryPoseUntilMs
            ) {
                setPoseForState(currentState)
            }
            scheduleNextIdlePoseRefresh()
        }
    }
    private val petImage = ImageView(context).apply {
        setImageResource(R.drawable.pet_standing_default)
        adjustViewBounds = true
        contentDescription = "白团团"
    }
    private val petHolder = FrameLayout(context).apply {
        clipChildren = false
        clipToPadding = false
        addView(petImage, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }
    private val speechBubble = TextView(context).apply {
        text = "团团在这里呢，等你来摸摸～"
        setTextColor(Color.rgb(62, 76, 112))
        textSize = 13.5f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        includeFontPadding = true
        minHeight = dp(38)
        maxLines = 4
        setPadding(dp(13), dp(9), dp(13), dp(9))
        background = bubbleBackground()
        elevation = dpF(5f)
    }
    private val statusAvatar = ImageView(context).apply {
        adjustViewBounds = true
        scaleType = ImageView.ScaleType.FIT_CENTER
        contentDescription = "白团团当前状态"
    }
    private val feelText = TextView(context).apply {
        setTextColor(Color.rgb(242, 114, 159))
        textSize = 12f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val activityText = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 10f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setPadding(dp(7), dp(2), dp(7), dp(2))
        background = rounded(Color.rgb(90, 166, 242), dpF(10f))
    }
    private val moodRing = CuteRingStatView(context, "心情", "♥", Color.rgb(255, 158, 196))
    private val energyRing = CuteRingStatView(context, "精力", "⚡", Color.rgb(90, 166, 242))
    private val lonelyRing = CuteRingStatView(context, "想你", "★", Color.rgb(183, 155, 255))
    private val intimacyRing = CuteRingStatView(context, "亲密", "♡", Color.rgb(242, 114, 159))
    private val fullnessRing = CuteRingStatView(context, "饱腹", "●", Color.rgb(104, 187, 219))
    private val moodButtons = linkedMapOf<UserMood, TextView>()
    private val foodDrawer = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(8), dp(8), dp(8), dp(8))
        background = rounded(Color.rgb(245, 250, 255), dpF(16f), Color.rgb(198, 221, 246), dp(1))
        visibility = GONE
    }
    private val quickChatReply = TextView(context).apply {
        text = "想说什么都可以，团团会轻轻听着～"
        setTextColor(Color.rgb(68, 56, 110))
        textSize = 12f
        maxLines = 2
        setPadding(dp(10), dp(7), dp(10), dp(7))
        background = rounded(Color.WHITE, dpF(14f), Color.rgb(255, 214, 230), dp(1))
    }
    private val quickChatInput = EditText(context).apply {
        hint = "和团团说一句…"
        setHintTextColor(android.content.res.ColorStateList.valueOf(Color.rgb(129, 122, 157)))
        setTextColor(Color.rgb(68, 56, 110))
        textSize = 12.5f
        maxLines = 2
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        setPadding(dp(11), dp(4), dp(11), dp(4))
        background = rounded(Color.WHITE, dpF(16f), Color.rgb(220, 210, 246), dp(1))
        setOnFocusChangeListener { _, hasFocus -> onQuickChatInputMode(hasFocus) }
        setOnTouchListener { view, event ->
            if (event.action == android.view.MotionEvent.ACTION_DOWN) {
                onQuickChatInputMode(true)
                post {
                    view.requestFocus()
                    (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                        ?.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
                }
            }
            false
        }
    }
    private val quickChatSend = TextView(context).apply {
        text = "↑"
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        textSize = 19f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        background = rounded(Color.rgb(242, 141, 181), dpF(16f))
    }
    private val quickChatCard = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(10), dp(10), dp(10), dp(10))
        background = rounded(Color.rgb(255, 240, 247), dpF(18f), Color.rgb(255, 205, 224), dp(1))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(context).apply {
                text = "☁  和团团聊聊"
                setTextColor(Color.rgb(68, 56, 110))
                textSize = 13.5f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            addView(TextView(context).apply {
                text = "展开完整聊天  ›"
                setTextColor(Color.rgb(138, 122, 217))
                textSize = 11f
                isClickable = true
                isFocusable = true
                setOnClickListener { onOpenFullChat() }
            })
        }, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        addView(quickChatReply, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(7) })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(quickChatInput, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(7) })
            addView(quickChatSend, LinearLayout.LayoutParams(dp(42), dp(42)))
        }, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(7) })
        quickChatSend.setOnClickListener {
            val text = quickChatInput.text?.toString().orEmpty().trim()
            if (text.isNotBlank() && quickChatSend.isEnabled) {
                quickChatInput.text?.clear()
                setQuickChatBusy(true)
                onQuickChatMessage(text)
            }
        }
    }
    private val statusContent = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(12), dp(12), dp(12))

        // 1. 顶部角色区（desk-pet-panel 风格）
        val headerCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(8))

            val avatarFrame = FrameLayout(context).apply {
                setPadding(dp(4), dp(4), dp(4), dp(4))
                background = rounded(Color.rgb(232, 243, 255), dpF(24f), Color.rgb(198, 221, 246), dp(1))
                addView(statusAvatar, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            }
            addView(avatarFrame, LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(9) })

            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(TextView(context).apply {
                        text = "白团团"
                        setTextColor(Color.rgb(62, 76, 112))
                        textSize = 17f
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                    })
                    addView(activityText, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                        marginStart = dp(6)
                    })
                }, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))
                addView(feelText, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(3) })
            }, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

            addView(TextView(context).apply {
                text = "×"
                textSize = 15f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(242, 114, 159))
                isClickable = true
                isFocusable = true
                background = rounded(Color.rgb(255, 217, 231), dpF(14f))
                contentDescription = "收起状态面板"
                setOnClickListener { hideStatus() }
            }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { gravity = Gravity.TOP })
        }
        addView(headerCard, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))

        // 2. 可爱圆环状态区（浅蓝云朵底 + 白轨彩色圆环）
        val statsCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(8), dp(6), dp(6))
            background = rounded(Color.rgb(232, 243, 255), dpF(20f))

            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                addView(moodRing, LinearLayout.LayoutParams(0, dp(76), 1f))
                addView(energyRing, LinearLayout.LayoutParams(0, dp(76), 1f))
                addView(lonelyRing, LinearLayout.LayoutParams(0, dp(76), 1f))
            }, LinearLayout.LayoutParams(-1, dp(76)))

            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dp(26), dp(2), dp(26), 0)
                addView(intimacyRing, LinearLayout.LayoutParams(0, dp(76), 1f))
                addView(fullnessRing, LinearLayout.LayoutParams(0, dp(76), 1f))
            }, LinearLayout.LayoutParams(-1, dp(78)))
        }
        addView(statsCard, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))

        // 3. 摸摸头 + 投喂团团 并排糖果主按钮
        val primaryActionsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(TextView(context).apply {
                text = "♥  摸摸头"
                setTextColor(Color.rgb(242, 114, 159))
                textSize = 14.5f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                includeFontPadding = false
                minHeight = dp(42)
                setPadding(dp(8), 0, dp(8), 0)
                background = rounded(Color.rgb(255, 217, 231), dpF(18f), Color.rgb(255, 194, 216), dp(1))
                setOnClickListener {
                    squish()
                    spawnFloatingHearts("♥")
                    onPatHead()
                }
            }, LinearLayout.LayoutParams(0, dp(42), 1f))

            addView(TextView(context).apply {
                text = "🍙  投喂团团"
                setTextColor(Color.rgb(66, 128, 204))
                textSize = 14.5f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                includeFontPadding = false
                minHeight = dp(42)
                setPadding(dp(8), 0, dp(8), 0)
                background = rounded(Color.rgb(225, 241, 255), dpF(18f), Color.rgb(184, 215, 248), dp(1))
                setOnClickListener {
                    foodDrawer.visibility = if (foodDrawer.visibility == VISIBLE) GONE else VISIBLE
                }
            }, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(8) })
        }
        addView(primaryActionsRow, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(10) })

        // 3.5 长按面板内的轻量 AI 对话入口：保留面板上下文，不强迫用户离开当前 App。
        addView(quickChatCard, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(9) })

        // 3.6 食物与饮品投喂抽屉（点击「投喂团团」展开）
        foodDrawer.apply {
            addView(TextView(context).apply {
                text = "挑一样喂给白团团吧："
                setTextColor(Color.rgb(140, 152, 182))
                textSize = 11f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setPadding(dp(2), 0, dp(2), dp(6))
            }, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))

            val foodRows = PetFood.values().toList().chunked(2)
            foodRows.forEachIndexed { rowIndex, items ->
                val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                items.forEachIndexed { colIndex, food ->
                    val btn = TextView(context).apply {
                        text = food.label
                        textSize = 11.5f
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        isClickable = true
                        isFocusable = true
                        setTextColor(Color.rgb(62, 76, 112))
                        minHeight = dp(33)
                        background = rounded(Color.WHITE, dpF(12f), Color.rgb(198, 221, 246), dp(1))
                        setOnClickListener {
                            squish()
                            spawnFloatingHearts("✦")
                            foodDrawer.visibility = GONE
                            onFeedFood(food)
                        }
                    }
                    row.addView(btn, LinearLayout.LayoutParams(0, dp(33), 1f).apply {
                        if (colIndex > 0) marginStart = dp(6)
                    })
                }
                if (items.size == 1) {
                    row.addView(View(context), LinearLayout.LayoutParams(0, dp(33), 1f).apply {
                        marginStart = dp(6)
                    })
                }
                addView(row, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT).apply {
                    if (rowIndex > 0) topMargin = dp(6)
                })
            }
        }
        addView(foodDrawer, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

        // 4. 用户心情 2x2 糖果按钮
        addView(TextView(context).apply {
            text = "现在的你感觉怎么样？"
            setTextColor(Color.rgb(140, 152, 182))
            textSize = 11.5f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(2), dp(9), dp(2), dp(4))
        }, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT))

        val moodPairs = listOf(
            listOf(UserMood.GOOD to "开心", UserMood.OKAY to "还好"),
            listOf(UserMood.TIRED to "有点累", UserMood.LOW to "低落")
        )
        moodPairs.forEachIndexed { rowIndex, rowItems ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            rowItems.forEachIndexed { colIndex, (mood, labelText) ->
                val btn = TextView(context).apply {
                    text = labelText
                    textSize = 12f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    isClickable = true
                    isFocusable = true
                    setTextColor(Color.rgb(62, 76, 112))
                    minHeight = dp(34)
                    background = rounded(Color.rgb(232, 243, 255), dpF(14f), Color.rgb(198, 221, 246), dp(1))
                    setOnClickListener {
                        if (!moodQuestionAvailable()) return@setOnClickListener
                        setMoodQuestionCooldown(System.currentTimeMillis() + MOOD_QUESTION_COOLDOWN_MS)
                        squish()
                        spawnFloatingHearts("✦")
                        onMoodSelected(mood)
                    }
                }
                moodButtons[mood] = btn
                row.addView(btn, LinearLayout.LayoutParams(0, dp(34), 1f).apply {
                    if (colIndex > 0) marginStart = dp(6)
                })
            }
            addView(row, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT).apply {
                if (rowIndex > 0) topMargin = dp(6)
            })
        }

        // 5. 团团大小调节条（仅在长按展开面板时可见）
        val sizeCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(8), dp(6))
            background = rounded(Color.rgb(245, 250, 255), dpF(16f), Color.rgb(198, 221, 246), dp(1))

            addView(TextView(context).apply {
                text = "团团大小"
                setTextColor(Color.rgb(140, 152, 182))
                textSize = 11.5f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

            addView(TextView(context).apply {
                text = "−"
                textSize = 17f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(62, 76, 112))
                isClickable = true
                isFocusable = true
                background = rounded(Color.WHITE, dpF(10f), Color.rgb(198, 221, 246), dp(1))
                setOnClickListener { setPetSize(petSizePercent - 10, true) }
            }, LinearLayout.LayoutParams(dp(30), dp(28)))

            addView(TextView(context).apply {
                tag = "size_value"
                text = "100%"
                gravity = Gravity.CENTER
                textSize = 12.5f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setTextColor(Color.rgb(62, 76, 112))
            }, LinearLayout.LayoutParams(dp(44), dp(28)))

            addView(TextView(context).apply {
                text = "+"
                textSize = 17f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(62, 76, 112))
                isClickable = true
                isFocusable = true
                background = rounded(Color.WHITE, dpF(10f), Color.rgb(198, 221, 246), dp(1))
                setOnClickListener { setPetSize(petSizePercent + 10, true) }
            }, LinearLayout.LayoutParams(dp(30), dp(28)))
        }
        addView(sizeCard, LinearLayout.LayoutParams(-1, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(9) })

        // 6. 小游戏双列入口按钮（接住星星 + 和团团猜拳）
        val gamesRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(TextView(context).apply {
                text = "★ 接住星星"
                setTextColor(Color.rgb(98, 92, 184))
                textSize = 13f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                includeFontPadding = false
                minHeight = dp(38)
                setPadding(dp(8), 0, dp(8), 0)
                background = rounded(Color.rgb(241, 236, 255), dpF(16f), Color.rgb(212, 202, 245), dp(1))
                setOnClickListener {
                    hideStatus()
                    onPlayCatchStars()
                }
            }, LinearLayout.LayoutParams(0, dp(38), 1f))

            addView(TextView(context).apply {
                text = "✊ 和团团猜拳"
                setTextColor(Color.rgb(242, 114, 159))
                textSize = 13f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                includeFontPadding = false
                minHeight = dp(38)
                setPadding(dp(8), 0, dp(8), 0)
                background = rounded(Color.rgb(255, 240, 246), dpF(16f), Color.rgb(255, 205, 224), dp(1))
                setOnClickListener {
                    hideStatus()
                    onPlayRps()
                }
            }, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginStart = dp(8) })
        }
        addView(gamesRow, LinearLayout.LayoutParams(-1, dp(38)).apply { topMargin = dp(8) })

        // 7. 随机轻松日入口按钮（仅由用户主动点击，每周最多 2 次）
        addView(TextView(context).apply {
            text = "☁  今天的轻松日"
            setTextColor(Color.rgb(66, 128, 204))
            textSize = 13.5f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            includeFontPadding = false
            minHeight = dp(38)
            setPadding(dp(12), 0, dp(12), 0)
            background = rounded(Color.rgb(235, 247, 255), dpF(16f), Color.rgb(190, 222, 248), dp(1))
            setOnClickListener {
                hideStatus()
                onOpenLightDay()
            }
        }, LinearLayout.LayoutParams(-1, dp(38)).apply { topMargin = dp(8) })

        addView(TextView(context).apply {
            text = "🙈  先躲一下"
            setTextColor(Color.rgb(110, 123, 159))
            textSize = 12.5f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            includeFontPadding = false
            minHeight = dp(34)
            setPadding(dp(12), 0, dp(12), 0)
            background = rounded(Color.rgb(245, 248, 255), dpF(14f), Color.rgb(212, 224, 246), dp(1))
            setOnClickListener { hideToHandle() }
        }, LinearLayout.LayoutParams(-1, dp(34)).apply { topMargin = dp(8) })
    }
    private val hideHandle = TextView(context).apply {
        text = "☁\n‹"
        setTextColor(Color.rgb(62, 76, 112))
        textSize = 12f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        alpha = 0.84f
        elevation = dpF(6f)
        contentDescription = "点击唤回白团团"
        visibility = GONE
        setOnClickListener { restoreFromHandle() }
        setOnTouchListener { _, event -> handleHandleTouchEvent(event) }
    }
    private val statusPanel = BoundedScrollView(context).apply {
        isVerticalScrollBarEnabled = true
        isScrollbarFadingEnabled = false
        clipChildren = true
        clipToPadding = true
        clipToOutline = true
        overScrollMode = View.OVER_SCROLL_NEVER
        background = rounded(Color.WHITE, dpF(26f), Color.rgb(198, 221, 246), dp(2))
        elevation = dpF(12f)
        visibility = GONE
        addView(statusContent, LayoutParams(-1, LayoutParams.WRAP_CONTENT))
    }
    private var currentState = PetState()
    private var currentWeather = WeatherSnapshot()
    private var temporaryPoseToken = 0
    private val panelWidth = min(dp(304), (resources.displayMetrics.widthPixels * 0.88f).toInt().coerceAtLeast(dp(260)))
    init {
        setBackgroundColor(Color.TRANSPARENT)
        clipChildren = false
        clipToPadding = false
        addView(petHolder, LayoutParams(petSizePx, petSizePx).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = dp(42)
        })
        addView(speechBubble, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.END
            leftMargin = dp(6)
            rightMargin = dp(6)
            topMargin = 0
        })
        addView(statusPanel, LayoutParams(panelWidth, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            leftMargin = dp(4)
            rightMargin = dp(4)
            topMargin = petSizePx + dp(46)
        })
        // 隐藏态窗口会缩小到把手尺寸；把手必须填满整个窗口，避免父子
        // View 在贴边重布局时因 END/START 重力和固定尺寸不同步而被裁剪。
        addView(hideHandle, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        petImage.setOnTouchListener { _, event -> handleTouchEvent(event) }
        setOnClickListener { if (statusPanel.visibility == VISIBLE) hideStatus() }
        speechBubble.setOnClickListener { }
        startBreathing()
        showBubble("团团在这里呢，等你来摸摸～", 3500L)
    }

    private fun startBreathing() {
        stopBreathing()
        if (!isAttachedToWindow || isHiddenToHandle) return
        breathingAnimators += ObjectAnimator.ofFloat(petImage, View.SCALE_X, 1f, 1.032f).apply {
            duration = 1900; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
        }
        breathingAnimators += ObjectAnimator.ofFloat(petImage, View.SCALE_Y, 1f, 1.032f).apply {
            duration = 1900; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
        }
        breathingAnimators += ObjectAnimator.ofFloat(petHolder, View.TRANSLATION_Y, 0f, -dpF(2.5f)).apply {
            duration = 2200; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
        }
        breathingAnimators.forEach { it.start() }
    }

    private fun stopBreathing() {
        breathingAnimators.forEach { it.cancel() }
        breathingAnimators.clear()
    }

    fun bounce() {
        squish()
    }

    fun squish() {
        calmDownFromAngry()
        petImage.animate().cancel()
        petImage.rotation = 0f
        petImage.pivotX = petSizePx / 2f
        petImage.pivotY = petSizePx / 2f
        petImage.animate().translationY(-dpF(8f)).scaleX(1.13f).scaleY(0.86f).setDuration(120)
            .withEndAction {
                petImage.animate().translationY(-dpF(4f)).scaleX(0.94f).scaleY(1.08f).setDuration(120)
                    .withEndAction {
                        petImage.animate().translationY(0f).scaleX(1f).scaleY(1f).setDuration(140).start()
                    }.start()
            }.start()
    }

    fun showAngryPout(message: String, durationMs: Long = 7500L) {
        showPoseFor("angry", durationMs)
        poutShake()
        showBubble(message, durationMs.coerceAtMost(4800L))
    }

    fun poutShake() {
        poutRotAnimator?.cancel()
        poutShiftAnimator?.cancel()
        petImage.animate().cancel()
        petImage.pivotX = petSizePx / 2f
        petImage.pivotY = petSizePx * 0.72f
        poutRotAnimator = ObjectAnimator.ofFloat(petImage, View.ROTATION, 0f, -8f, 8f, -6f, 6f, -3f, 0f).apply {
            duration = 460L
            start()
        }
        val d = dpF(5f)
        poutShiftAnimator = ObjectAnimator.ofFloat(petImage, View.TRANSLATION_X, 0f, -d, d, -d * 0.7f, d * 0.7f, 0f).apply {
            duration = 460L
            start()
        }
        petImage.animate().scaleX(1.07f).scaleY(0.94f).setDuration(110L)
            .withEndAction {
                petImage.animate().scaleX(1f).scaleY(1f).setDuration(180L).start()
            }.start()
    }

    fun calmDownFromAngry() {
        poutRotAnimator?.cancel()
        poutShiftAnimator?.cancel()
        petImage.rotation = 0f
        if (!isDockedPose || statusPanel.visibility == VISIBLE) {
            petImage.translationX = 0f
        }
    }

    private fun spawnFloatingHearts(symbol: String) {
        val offsets = listOf(-24f, -6f, 12f, 26f)
        val anchorX = if (petHolder.width > 0) petHolder.left + petHolder.width * 0.45f else petSizePx * 0.42f
        offsets.forEachIndexed { idx, dxDp ->
            val heart = TextView(context).apply {
                text = symbol
                textSize = 15f
                setTextColor(if (idx % 2 == 0) Color.rgb(242, 114, 159) else Color.rgb(255, 158, 196))
                alpha = 0f
                scaleX = 0.6f
                scaleY = 0.6f
            }
            val startLeft = (anchorX + dpF(dxDp * 0.6f)).toInt().coerceAtLeast(0)
            val startTop = dp(28)
            addView(heart, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                leftMargin = startLeft
                topMargin = startTop
            })
            heart.animate()
                .alpha(1f)
                .scaleX(1.15f)
                .scaleY(1.15f)
                .translationX(dpF(dxDp))
                .translationY(-dpF(48f + idx * 6f))
                .setStartDelay(idx * 75L)
                .setDuration(420L)
                .withEndAction {
                    heart.animate()
                        .alpha(0f)
                        .translationY(-dpF(70f + idx * 6f))
                        .setDuration(360L)
                        .withEndAction { removeView(heart) }
                        .start()
                }.start()
        }
    }

    private fun bindStatus(state: PetState) {
        currentState = state
        feelText.text = "现在 ${moodText(state)} · ${PetStateEngine.intimacyStageName(state.intimacy)}"
        activityText.text = activityFor(state)
        statusAvatar.setImageResource(poseForState(state))
        moodRing.setValue(state.mood)
        energyRing.setValue(state.energy)
        lonelyRing.setValue(state.lonely)
        intimacyRing.setValue(state.intimacy)
        fullnessRing.setValue(state.fullness)
        updateMoodSelection(state.userMood)
    }

    fun showStatus(state: PetState) {
        bindStatus(state)
        petImage.animate().translationX(0f).setDuration(160L).start()
        petHolder.scaleX = 1f
        petImage.setImageResource(poseForState(state))
        statusPanel.visibility = VISIBLE
        statusPanel.post { statusPanel.scrollTo(0, 0) }
        statusPanel.alpha = 0f
        statusPanel.translationY = -dpF(10f)
        statusPanel.animate().alpha(1f).translationY(0f).setDuration(200L).setInterpolator(DecelerateInterpolator()).start()
        syncWindowBounds(expanded = true)
        showBubble("被你摸到啦，团团会安静陪着你～")
    }
    private fun updateMoodSelection(selected: UserMood) {
        moodButtons.forEach { (mood, btn) ->
            if (mood == selected) {
                btn.background = rounded(Color.rgb(255, 217, 231), dpF(14f), Color.rgb(255, 194, 216), dp(1))
                btn.setTextColor(Color.rgb(242, 114, 159))
            } else {
                btn.background = rounded(Color.rgb(232, 243, 255), dpF(14f), Color.rgb(198, 221, 246), dp(1))
                btn.setTextColor(Color.rgb(62, 76, 112))
            }
        }
    }

    private fun moodQuestionAvailable(): Boolean {
        val available = System.currentTimeMillis() >= moodQuestionCooldownUntilMs
        if (!available) {
            showBubble("团团记住啦，过一会儿再问你的心情吧～", 2600L)
        }
        return available
    }

    fun setMoodQuestionCooldown(untilMs: Long) {
        moodQuestionCooldownUntilMs = untilMs.coerceAtLeast(0L)
        val available = System.currentTimeMillis() >= moodQuestionCooldownUntilMs
        moodButtons.values.forEach { button ->
            button.isEnabled = available
            button.alpha = if (available) 1f else 0.55f
        }
        if (!available) {
            handler.postDelayed({
                if (System.currentTimeMillis() >= moodQuestionCooldownUntilMs) {
                    setMoodQuestionCooldown(0L)
                }
            }, (moodQuestionCooldownUntilMs - System.currentTimeMillis() + 50L).coerceAtLeast(50L))
        }
    }
    fun hideStatus() {
        quickChatInput.clearFocus()
        setQuickChatInputMode(false)
        foodDrawer.visibility = GONE
        statusPanel.visibility = GONE
        syncWindowBounds(expanded = false)
        if (isDockedPose) {
            setEdgePose(dockedEdge)
        }
    }

    private fun setQuickChatInputMode(enabled: Boolean) {
        onQuickChatInputMode(enabled)
    }

    fun setQuickChatBusy(busy: Boolean) {
        quickChatInput.isEnabled = !busy
        quickChatSend.isEnabled = !busy
        quickChatSend.text = if (busy) "…" else "↑"
        if (busy) {
            quickChatReply.text = "团团正在输入…"
            quickChatReply.setTextColor(Color.rgb(138, 122, 217))
        }
        if (!busy) {
            quickChatInput.clearFocus()
            (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.hideSoftInputFromWindow(quickChatInput.windowToken, 0)
            setQuickChatInputMode(false)
        }
    }

    fun setQuickChatReply(text: String, fallback: Boolean = false) {
        quickChatReply.text = if (fallback) "☁ $text\n本地陪伴语料 · 网络暂时没接上" else text
        quickChatReply.setTextColor(if (fallback) Color.rgb(184, 77, 120) else Color.rgb(68, 56, 110))
    }
    fun hideToHandle() {
        isHiddenToHandle = true
        stopBreathing()
        foodDrawer.visibility = GONE
        statusPanel.visibility = GONE
        speechBubble.visibility = GONE
        petHolder.visibility = GONE
        configureHideHandleAppearance()
        hideHandle.visibility = VISIBLE
        val params = layoutParams as? WindowManager.LayoutParams ?: return
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val dockLeft = dockedEdge == 0
        val dockBottom = dockedEdge == 2
        val handleW = hiddenHandleWidthPx()
        val handleH = hiddenHandleHeightPx()
        params.gravity = Gravity.TOP or Gravity.START
        params.width = handleW
        params.height = handleH
        params.x = if (dockBottom) {
            ((screenWidth - handleW) / 2).coerceAtLeast(0)
        } else if (dockLeft) 0 else (screenWidth - handleW).coerceAtLeast(0)
        params.y = if (dockBottom) {
            (screenHeight - handleH - systemBottomInsetPx()).coerceAtLeast(0)
        } else {
            params.y.coerceIn(0, (screenHeight - handleH).coerceAtLeast(0))
        }
        runCatching { manager.updateViewLayout(this, params) }
    }

    private var handleDownRawX = 0f
    private var handleDownRawY = 0f
    private var handleStartX = 0
    private var handleStartY = 0
    private var handleMoved = false

    private fun hiddenHandleWidthPx() = if (dockedEdge == 2) dp(64) else dp(40)
    private fun hiddenHandleHeightPx() = if (dockedEdge == 2) dp(30) else dp(64)

    private fun configureHideHandleAppearance() {
        val dockLeft = dockedEdge == 0
        val dockBottom = dockedEdge == 2
        val r = dpF(16f)
        hideHandle.text = when {
            dockBottom -> "☁  ↑"
            dockLeft -> "☁\n›"
            else -> "☁\n‹"
        }
        hideHandle.background = GradientDrawable().apply {
            setColor(Color.rgb(238, 246, 255))
            cornerRadii = if (dockBottom) {
                floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            } else if (dockLeft) {
                floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
            } else {
                floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
            }
            setStroke(dp(1), Color.rgb(188, 214, 246))
        }
        (hideHandle.layoutParams as? LayoutParams)?.let {
            it.width = LayoutParams.MATCH_PARENT
            it.height = LayoutParams.MATCH_PARENT
            it.gravity = Gravity.TOP or Gravity.START
            hideHandle.layoutParams = it
        }
        hideHandle.requestLayout()
    }

    private fun handleHandleTouchEvent(event: MotionEvent): Boolean {
        val params = layoutParams as? WindowManager.LayoutParams ?: return true
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                handleDownRawX = event.rawX
                handleDownRawY = event.rawY
                handleStartX = params.x
                handleStartY = params.y
                handleMoved = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - handleDownRawX).toInt()
                val dy = (event.rawY - handleDownRawY).toInt()
                if (abs(dx) > dp(6) || abs(dy) > dp(6)) handleMoved = true
                if (handleMoved) {
                    params.gravity = Gravity.TOP or Gravity.START
                    params.x = (handleStartX + dx).coerceIn(0, (screenWidth - params.width).coerceAtLeast(0))
                    params.y = (handleStartY + dy).coerceIn(0, (screenHeight - params.height - systemBottomInsetPx()).coerceAtLeast(0))
                    runCatching { manager.updateViewLayout(this, params) }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!handleMoved) {
                    restoreFromHandle()
                } else {
                    val right = screenWidth - event.rawX
                    val bottom = screenHeight - event.rawY
                    dockedEdge = if (bottom <= min(event.rawX, right)) 2 else if (event.rawX <= right) 0 else 1
                    configureHideHandleAppearance()
                    val currentParams = layoutParams as? WindowManager.LayoutParams ?: return true
                    val handleW = hiddenHandleWidthPx()
                    val handleH = hiddenHandleHeightPx()
                    currentParams.width = handleW
                    currentParams.height = handleH
                    currentParams.x = when (dockedEdge) {
                        0 -> 0
                        1 -> (screenWidth - handleW).coerceAtLeast(0)
                        else -> ((screenWidth - handleW) / 2).coerceAtLeast(0)
                    }
                    currentParams.y = if (dockedEdge == 2) {
                        (screenHeight - handleH - systemBottomInsetPx()).coerceAtLeast(0)
                    } else {
                        currentParams.y.coerceIn(0, (screenHeight - handleH).coerceAtLeast(0))
                    }
                    runCatching { manager.updateViewLayout(this, currentParams) }
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handleMoved = false
                return true
            }
        }
        return true
    }
    fun restoreFromHandle() {
        if (!isHiddenToHandle) return
        isHiddenToHandle = false
        hideHandle.visibility = GONE
        petHolder.visibility = VISIBLE
        startBreathing()
        syncWindowBounds(expanded = false)
        if (isDockedPose) {
            setEdgePose(dockedEdge)
        } else {
            setPoseForState(currentState)
        }
        squish()
        showBubble("嘿嘿，团团回来陪你啦～", 2600L)
    }
    private fun collapsedWindowWidth() = max(petSizePx + dp(20), dp(180))
    private fun expandedWindowWidth() = panelWidth + dp(12)
    private fun bottomSnapY(screenHeight: Int) =
        (screenHeight - systemBottomInsetPx() - dp(42) - petSizePx + (petSizePx * 0.08f).toInt())
            .coerceAtLeast(0)
    private fun sidePeekOffsetPx() = -petSizePx * 0.24f
    private fun applyDockAlignment() {
        val horizontalGravity = when (dockedEdge) {
            0 -> Gravity.START
            1 -> Gravity.END
            else -> Gravity.CENTER_HORIZONTAL
        }
        (petHolder.layoutParams as? LayoutParams)?.let {
            it.gravity = Gravity.TOP or horizontalGravity
            petHolder.layoutParams = it
        }
        (speechBubble.layoutParams as? LayoutParams)?.let {
            it.gravity = Gravity.TOP or horizontalGravity
            speechBubble.layoutParams = it
        }
    }
    private fun systemBottomInsetPx(): Int {
        val insets = rootWindowInsets
        val reported = if (insets != null) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                insets.getInsets(android.view.WindowInsets.Type.systemBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
        } else 0
        if (reported > 0) return reported
        val resourceId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resourceId != 0) resources.getDimensionPixelSize(resourceId) else 0
    }

    private fun bottomSafeInsetPx(): Int {
        val systemBottom = systemBottomInsetPx()
        return max(systemBottom, dp(16)) + dp(20)
    }

    private fun syncWindowBounds(expanded: Boolean) {
        val params = layoutParams as? WindowManager.LayoutParams ?: return
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val targetWidth = if (expanded) expandedWindowWidth() else collapsedWindowWidth()
        params.gravity = Gravity.TOP or Gravity.START
        params.width = targetWidth
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        params.x = when (dockedEdge) {
            0 -> 0
            1 -> (screenWidth - targetWidth).coerceAtLeast(0)
            else -> ((screenWidth - targetWidth) / 2).coerceAtLeast(0)
        }
        if (expanded) {
            val panelTopMargin = petSizePx + dp(46)
            val bottomSafe = bottomSafeInsetPx()
            val topSafe = dp(12)
            val minPanelHeight = dp(220)
            val maxYBySpace = (screenHeight - bottomSafe - panelTopMargin - minPanelHeight).coerceAtLeast(topSafe)
            val maxY = min((screenHeight * 0.22f).toInt().coerceAtLeast(topSafe), maxYBySpace)
            params.y = params.y.coerceIn(topSafe, maxY)
            val availablePanelHeight = (screenHeight - params.y - panelTopMargin - bottomSafe)
                .coerceIn(dp(180), (screenHeight * 0.56f).toInt().coerceAtLeast(dp(240)))
            statusPanel.setMaxHeightPx(availablePanelHeight)
        } else if (dockedEdge == 2) {
            params.y = bottomSnapY(screenHeight)
        }
        applyDockAlignment()
        runCatching { manager.updateViewLayout(this, params) }
    }
    fun showMoodSaved(message: String) { showBubble(message); bounce() }
    fun showBubble(text: String, durationMs: Long = defaultBubbleDurationMs) {
        if (isHiddenToHandle) return
        val token = ++bubbleToken
        speechBubble.animate().cancel()
        speechBubble.text = text
        speechBubble.visibility = VISIBLE
        speechBubble.alpha = 0f
        speechBubble.scaleX = 0.88f
        speechBubble.scaleY = 0.88f
        speechBubble.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(180L)
            .setInterpolator(OvershootInterpolator(1.3f))
            .start()
        if (durationMs > 0L) {
            handler.postDelayed({
                if (token == bubbleToken) {
                    speechBubble.animate()
                        .alpha(0f)
                        .scaleX(0.92f)
                        .scaleY(0.92f)
                        .setDuration(240L)
                        .withEndAction {
                            if (token == bubbleToken) {
                                speechBubble.visibility = GONE
                                speechBubble.alpha = 1f
                                speechBubble.scaleX = 1f
                                speechBubble.scaleY = 1f
                            }
                        }
                        .start()
                }
            }, durationMs)
        }
    }
    fun updateState(state: PetState) {
        currentState = state
        if (statusPanel.visibility == VISIBLE) bindStatus(state)
        if (!isDraggingPet && System.currentTimeMillis() >= temporaryPoseUntilMs &&
            (!isDockedPose || statusPanel.visibility == VISIBLE)
        ) {
            setPoseForState(state)
        }
    }
    fun setHapticEnabled(enabled: Boolean) {
        hapticEnabled = enabled
    }
    fun updateWeather(snapshot: WeatherSnapshot) {
        currentWeather = snapshot
        if (statusPanel.visibility == VISIBLE) bindStatus(currentState)
        if (!isDraggingPet && System.currentTimeMillis() >= temporaryPoseUntilMs && (!isDockedPose || statusPanel.visibility == VISIBLE)) {
            setPoseForState(currentState)
        }
    }
    fun setPetSize(percent: Int, notify: Boolean = false) {
        petSizePercent = percent.coerceIn(70, 135)
        petSizePx = (220 * petSizePercent / 100f).toInt()
        petHolder.layoutParams = (petHolder.layoutParams as LayoutParams).apply { width = petSizePx; height = petSizePx }
        (statusPanel.layoutParams as? LayoutParams)?.let { it.topMargin = petSizePx + dp(46); statusPanel.layoutParams = it }
        statusContent.findViewWithTag<TextView>("size_value")?.text = "$petSizePercent%"
        if (notify) onSizeChanged(petSizePercent)
        syncWindowBounds(statusPanel.visibility == VISIBLE)
        if (isDockedPose && statusPanel.visibility != VISIBLE && dockedEdge in 0..1) {
            petImage.translationX = sidePeekOffsetPx()
        }
        requestLayout()
    }
    fun showPoseFor(action: String, durationMs: Long = 4200L) {
        val pose = when (action) {
            "tap", "pat_head", "happy" -> R.drawable.pet_happy
            "welcome" -> R.drawable.pet_welcome
            "shy" -> R.drawable.pet_shy
            "aggrieved" -> R.drawable.pet_aggrieved
            "hug_leg" -> R.drawable.pet_hug_leg
            "curious" -> R.drawable.pet_curious
            "excited" -> R.drawable.pet_excited
            "flower" -> R.drawable.pet_flower
            "birthday" -> R.drawable.pet_birthday
            "valentine" -> R.drawable.pet_valentine
            "angry" -> R.drawable.pet_angry
            "school" -> schoolPoseDrawable()
            "put_down" -> R.drawable.pet_bottom
            "coding" -> R.drawable.pet_coding
            "eating" -> R.drawable.pet_eating
            "drink" -> R.drawable.pet_drink
            "milk" -> R.drawable.pet_milk
            "juice" -> R.drawable.pet_juice
            "coffee" -> R.drawable.pet_coffee
            "watermelon" -> R.drawable.pet_watermelon
            "reading" -> R.drawable.pet_reading
            "desk_rest" -> R.drawable.pet_desk_rest
            "very_sleepy" -> R.drawable.pet_very_sleepy
            "sleepy" -> R.drawable.pet_sleepy
            else -> R.drawable.pet_companion
        }
        petHolder.scaleX = 1f
        petImage.animate().translationX(0f).setDuration(140L).start()
        petImage.setImageResource(pose)
        val token = ++temporaryPoseToken
        temporaryPoseUntilMs = if (durationMs > 0) System.currentTimeMillis() + durationMs else 0L
        if (durationMs > 0) {
            handler.postDelayed({
                if (token == temporaryPoseToken && !isDraggingPet) {
                    if (isDockedPose && statusPanel.visibility != VISIBLE) {
                        setEdgePose(dockedEdge)
                    } else {
                        setPoseForState(currentState)
                    }
                }
            }, durationMs)
        }
    }
    private fun setPoseForState(state: PetState) {
        petHolder.scaleX = 1f
        petImage.translationX = 0f
        petImage.setImageResource(poseForState(state))
    }
    private fun schoolPoseDrawable(): Int =
        if (Calendar.getInstance().get(Calendar.MINUTE) < 30) R.drawable.pet_school else R.drawable.pet_school_bag

    private fun poseForState(state: PetState): Int {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val weatherPose = currentWeather.poseDrawableOrNull(hour)
        return when {
            hour in 0..6 || state.energy < 22 -> R.drawable.pet_very_sleepy
            state.energy < 30 || hour >= 23 -> R.drawable.pet_sleepy
            state.fullness < 35 -> R.drawable.pet_eating
            state.lonely >= 65 -> R.drawable.pet_aggrieved
            state.energy in 30..45 -> R.drawable.pet_desk_rest
            hour in 7..12 -> schoolPoseDrawable()
            weatherPose != null -> weatherPose
            hour in 13..18 -> R.drawable.pet_coding
            hour in 19..21 -> R.drawable.pet_reading
            state.mood >= 80 -> R.drawable.pet_happy
            else -> R.drawable.pet_companion
        }
    }
    private fun setEdgePose(edge: Int) {
        isDockedPose = true
        ++temporaryPoseToken
        petImage.rotation = 0f
        petImage.pivotX = petSizePx / 2f
        petImage.pivotY = petSizePx / 2f
        if (edge == 0 || edge == 1) {
            petHolder.scaleX = if (edge == 1) -1f else 1f
            petImage.setImageResource(R.drawable.pet_side_peek)
            val targetOffset = sidePeekOffsetPx()
            petImage.translationX = targetOffset - petSizePx * 0.12f
            petImage.animate()
                .translationX(targetOffset)
                .setDuration(240L)
                .setInterpolator(OvershootInterpolator(1.2f))
                .start()
        } else {
            petHolder.scaleX = 1f
            petImage.translationX = 0f
            petImage.setImageResource(R.drawable.pet_screen)
            petImage.scaleX = 1.09f
            petImage.scaleY = 0.90f
            petImage.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(240L)
                .setInterpolator(OvershootInterpolator(1.3f))
                .start()
        }
    }

    private fun scheduleNextIdlePoseRefresh() {
        handler.removeCallbacks(idlePoseRefresh)
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            if (get(Calendar.MINUTE) < 30) {
                set(Calendar.MINUTE, 30)
            } else {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
            }
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        handler.postDelayed(idlePoseRefresh, (next.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L))
    }
    private fun bubbleBackground() = GradientDrawable().apply {
        setColor(Color.WHITE)
        val r = dpF(18f)
        val tail = dpF(4f)
        cornerRadii = floatArrayOf(r, r, r, r, r, r, tail, tail)
        setStroke(dp(1), Color.rgb(198, 221, 246))
    }
    private fun rounded(color: Int, radius: Float, strokeColor: Int? = null, strokeWidth: Int = 0) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
            if (strokeColor != null && strokeWidth > 0) setStroke(strokeWidth, strokeColor)
        }
    private fun moodText(state: PetState) = when {
        state.lonely >= 65 -> "好想你呀，有点委屈"
        state.mood >= 80 -> "软乎乎的"
        state.mood < 40 -> "有一点安静"
        else -> "舒服地陪着你"
    }
    private fun activityFor(state: PetState): String {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return when {
            hour in 0..6 || state.energy < 22 -> "深夜好困"
            state.energy < 30 || hour >= 23 -> "准备睡觉"
            state.fullness < 30 -> "肚肚空空"
            currentWeather.kind == WeatherKind.SUNNY -> "晴天吃冰棍"
            currentWeather.kind == WeatherKind.RAINY -> "雨天躲雨"
            currentWeather.kind == WeatherKind.SNOWY -> "雪地玩雪"
            state.energy in 30..45 -> "趴桌发呆"
            hour in 19..21 -> "安静看书"
            state.mood > 80 -> "轻松画画"
            else -> "上学 / 写代码"
        }
    }

    private fun handleTouchEvent(event: MotionEvent): Boolean {
        val params = layoutParams as? WindowManager.LayoutParams ?: return true
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                snapAnimator?.cancel()
                downRawX = event.rawX
                downRawY = event.rawY
                lastDragRawX = event.rawX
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
                if (abs(dx) > 12 || abs(dy) > 12) {
                    if (!moved && statusPanel.visibility == VISIBLE) {
                        val widthDelta = expandedWindowWidth() - collapsedWindowWidth()
                        foodDrawer.visibility = GONE
                        statusPanel.visibility = GONE
                        params.width = collapsedWindowWidth()
                        if (dockedEdge == 1) {
                            startX += widthDelta
                        } else if (dockedEdge == 2) {
                            startX += widthDelta / 2
                        }
                    }
                    if (!isDraggingPet) {
                        isDraggingPet = true
                        isDockedPose = false
                        ++temporaryPoseToken
                        petImage.animate().cancel()
                        petHolder.scaleX = 1f
                        petImage.translationX = 0f
                        petImage.pivotX = petSizePx * 0.45f
                        petImage.pivotY = petSizePx * 0.12f
                        petImage.setImageResource(R.drawable.pet_picked_up)
                    }
                    moved = true
                    handler.removeCallbacks(longPressTask)
                }
                if (isDraggingPet) {
                    val vx = event.rawX - lastDragRawX
                    val targetAngle = (-vx * 0.75f).coerceIn(-16f, 16f)
                    petImage.rotation = petImage.rotation * 0.68f + targetAngle * 0.32f
                }
                lastDragRawX = event.rawX
                val screenWidth = resources.displayMetrics.widthPixels
                val screenHeight = resources.displayMetrics.heightPixels
                val currentWidth = if (params.width > 0) params.width else collapsedWindowWidth()
                val currentHeight = dp(42) + petSizePx
                params.gravity = Gravity.TOP or Gravity.START
                params.x = (startX + dx).coerceIn(0, (screenWidth - currentWidth).coerceAtLeast(0))
                params.y = (startY + dy).coerceIn(0, (screenHeight - currentHeight).coerceAtLeast(0))
                runCatching { manager.updateViewLayout(this, params) }
                return true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressTask)
                isDraggingPet = false
                if (!moved && !longPressed) {
                    petImage.rotation = 0f
                    if (hapticEnabled) {
                        performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                    }
                    onTap()
                    performClick()
                } else if (moved) {
                    petImage.animate().rotation(0f).setDuration(220L).setInterpolator(OvershootInterpolator(1.4f)).start()
                    snapToNearestEdge(params, event.rawX, event.rawY, manager)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressTask)
                isDraggingPet = false
                petImage.animate().rotation(0f).setDuration(220L).setInterpolator(OvershootInterpolator(1.4f)).start()
                if (moved) {
                    snapToNearestEdge(params, event.rawX, event.rawY, manager)
                }
                return true
            }
        }
        return true
    }

    private fun snapToNearestEdge(params: WindowManager.LayoutParams, rawX: Float, rawY: Float, manager: WindowManager) {
        snapAnimator?.cancel()
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val right = screenWidth - rawX
        val bottom = screenHeight - rawY
        val edge = if (bottom <= min(rawX, right)) 2 else if (rawX <= right) 0 else 1
        dockedEdge = edge
        applyDockAlignment()
        val targetWidth = if (statusPanel.visibility == VISIBLE) expandedWindowWidth() else collapsedWindowWidth()
        val petTopOffset = dp(42)
        val sideMaxY = (screenHeight - petTopOffset - petSizePx).coerceAtLeast(0)
        params.gravity = Gravity.TOP or Gravity.START
        params.width = targetWidth
        params.height = WindowManager.LayoutParams.WRAP_CONTENT

        val fromX = params.x
        val fromY = params.y
        val targetX: Int
        val targetY: Int
        when (edge) {
            0 -> {
                targetX = 0
                targetY = (rawY - petTopOffset - petSizePx / 2f).toInt().coerceIn(0, sideMaxY)
            }
            1 -> {
                targetX = (screenWidth - targetWidth).coerceAtLeast(0)
                targetY = (rawY - petTopOffset - petSizePx / 2f).toInt().coerceIn(0, sideMaxY)
            }
            else -> {
                targetX = ((screenWidth - targetWidth) / 2).coerceAtLeast(0)
                targetY = bottomSnapY(screenHeight)
            }
        }

        snapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val frac = anim.animatedValue as Float
                params.x = (fromX + (targetX - fromX) * frac).toInt()
                params.y = (fromY + (targetY - fromY) * frac).toInt()
                runCatching { manager.updateViewLayout(this@PetOverlayView, params) }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    cancelled = true
                }
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!cancelled && !isDraggingPet) {
                        isDockedPose = true
                        showPoseFor("put_down", 1100L)
                    }
                }
            })
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (breathingAnimators.isEmpty() && !isHiddenToHandle) startBreathing()
        scheduleNextIdlePoseRefresh()
    }

    override fun onDetachedFromWindow() {
        releaseResources()
        super.onDetachedFromWindow()
    }

    /** Also called when WindowManager rejects the view before attachment. */
    fun releaseResources() {
        handler.removeCallbacksAndMessages(null)
        stopBreathing()
        snapAnimator?.cancel()
        poutRotAnimator?.cancel()
        poutShiftAnimator?.cancel()
        petImage.animate().cancel()
        petHolder.animate().cancel()
    }

    private fun isInsidePetHitRect(x: Float, y: Float): Boolean {
        if (petHolder.visibility != VISIBLE || petHolder.width <= 0 || petHolder.height <= 0) return false
        // Side docking intentionally translates the image outside its holder.
        // Use the rendered image bounds so the visible peek remains tappable.
        val imageScaleX = kotlin.math.abs(petImage.scaleX)
        val imageScaleY = kotlin.math.abs(petImage.scaleY)
        val halfWidth = petImage.width * imageScaleX / 2f
        val halfHeight = petImage.height * imageScaleY / 2f
        val centerX = petHolder.left + petHolder.width / 2f + petImage.translationX
        val centerY = petHolder.top + petHolder.height / 2f + petImage.translationY
        return x >= centerX - halfWidth && x < centerX + halfWidth &&
            y >= centerY - halfHeight && y < centerY + halfHeight
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // The overlay window is intentionally wider/taller than the pet so that
        // edge docking and the speech bubble have room. Do not let that empty
        // area become an accidental pet hit target after the pet is resized.
        if (event.actionMasked == MotionEvent.ACTION_DOWN &&
            !isInsidePetHitRect(event.x, event.y)
        ) {
            return false
        }
        return handleTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
