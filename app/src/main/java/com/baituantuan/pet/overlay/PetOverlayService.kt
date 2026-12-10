package com.baituantuan.pet.overlay

import android.app.*
import android.content.Intent
import android.content.Context
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.WindowManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.baituantuan.pet.MainActivity
import com.baituantuan.pet.R
import com.baituantuan.pet.engine.LocalSpeechEngine
import com.baituantuan.pet.engine.AndroidFeedbackPlayer
import com.baituantuan.pet.engine.OpenAiCompatibleGateway
import com.baituantuan.pet.engine.AiConversationMemory
import com.baituantuan.pet.data.AppPreferences
import com.baituantuan.pet.data.buildAiSystemPrompt
import com.baituantuan.pet.data.PetFood
import com.baituantuan.pet.data.PetStateEngine
import com.baituantuan.pet.data.UserMood
import com.baituantuan.pet.data.WeatherService
import com.baituantuan.pet.data.WeatherSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PetOverlayService : Service() {
    private var windowManager: WindowManager? = null
    private var overlayView: PetOverlayView? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var startupFailed = false
    private val serviceJob = SupervisorJob()
    private val scope = CoroutineScope(
        serviceJob + Dispatchers.IO + CoroutineExceptionHandler { _, error ->
            if (error !is CancellationException) {
                Log.e(TAG, "Unhandled overlay coroutine failure", error)
            }
        }
    )
    private val prefs by lazy { AppPreferences(applicationContext) }
    private val aiGateway by lazy { OpenAiCompatibleGateway() }
    private val quickSpeech by lazy { LocalSpeechEngine(applicationContext) }
    private val handler = Handler(Looper.getMainLooper())
    private val feedback = AndroidFeedbackPlayer()
    private val reminderCheck = Runnable { checkProactiveReminderAndScheduleNext() }
    private val recentTapTimes = ArrayDeque<Long>()
    private var angryUntilMs = 0L
    private var tapGeneration = 0L
    private var tapStateJob: Job? = null
    private var poutLineIndex = 0
    private val poutLines = listOf(
        "哼！一直戳团团的脸，都要被戳圆啦 (｡•̀︿•́｡)",
        "别、别戳这么快啦！再戳团团要鼓起腮帮子了哦～",
        "哎呀好痒呀！哼，要摸摸头或者投喂才原谅你～",
        "唔……戳太快团团都要晕乎乎啦，先气鼓鼓一小会儿！"
    )
    private val stillPoutLines = listOf(
        "还在气鼓鼓呢……摸摸头就能哄好我啦～",
        "哼哼，先不理你三秒钟！除非给团团摸摸头～"
    )

    override fun onCreate() {
        super.onCreate()
        try {
            createChannel()
            startForeground(NOTIFICATION_ID, notification())
            check(Settings.canDrawOverlays(this)) { "请先允许悬浮窗权限" }
            showOverlay()
            runningState.value = true
            checkProactiveReminder()
            scheduleNextReminderCheck()
        } catch (error: Exception) {
            startupFailed = true
            runningState.value = false
            Log.e(TAG, "Overlay startup failed", error)
            releaseOverlay()
            handler.removeCallbacksAndMessages(null)
            scope.cancel()
            feedback.release()
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
            Toast.makeText(this, "悬浮宠物未能启动，请检查悬浮权限和后台限制后重试。", Toast.LENGTH_LONG).show()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (startupFailed) { stopSelf(); return START_NOT_STICKY }
        if (intent?.action == ACTION_RESCHEDULE_REMINDERS) { checkProactiveReminder(); scheduleNextReminderCheck() }
        if (intent?.action == ACTION_REFRESH_WEATHER) { syncWeatherForOverlay(forceRefresh = false) }
        if (intent?.action == ACTION_REFRESH_FEEDBACK) { syncFeedbackSettings() }
        return START_STICKY
    }

    private fun showOverlay() {
        if (overlayView != null) return
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val speech = LocalSpeechEngine(this)
        overlayView = PetOverlayView(this, onTap = {
            val now = System.currentTimeMillis()
            // A fast burst of taps should not leave several state mutations and
            // speech lookups running against one another. The latest tap wins;
            // the visible pout threshold below is still handled synchronously.
            tapStateJob?.cancel()
            if (now < angryUntilMs) {
                tapGeneration += 1
                angryUntilMs = maxOf(angryUntilMs, now + 2500L)
                val stillLine = stillPoutLines[poutLineIndex % stillPoutLines.size]
                poutLineIndex += 1
                feedback.play("pout")
                overlayView?.showAngryPout(stillLine, (angryUntilMs - now).coerceIn(2500L, 6000L))
                return@PetOverlayView
            }
            while (recentTapTimes.isNotEmpty() && now - recentTapTimes.first() > POUT_WINDOW_MS) {
                recentTapTimes.removeFirst()
            }
            recentTapTimes.addLast(now)
            if (recentTapTimes.size >= POUT_TAP_THRESHOLD) {
                recentTapTimes.clear()
                tapGeneration += 1
                angryUntilMs = now + POUT_DURATION_MS
                val poutText = poutLines[poutLineIndex % poutLines.size]
                poutLineIndex += 1
                feedback.play("pout")
                overlayView?.showAngryPout(poutText, POUT_DURATION_MS)
                tapStateJob = scope.launch {
                    val state = prefs.readPetState()
                    val next = state.copy(
                        mood = (state.mood - 1).coerceAtLeast(PetStateEngine.MIN_MOOD),
                        lastInteractionAt = now
                    )
                    prefs.savePetState(next)
                    android.os.Handler(mainLooper).post {
                        overlayView?.updateState(next)
                    }
                }
                return@PetOverlayView
            }
            val myGen = ++tapGeneration
            overlayView?.bounce()
            tapStateJob = scope.launch {
                val state = prefs.readPetState()
                val line = speech.choose("tap", state, true)
                val baseNext = applyChanges(
                    state.copy(
                        mood = (state.mood + 2).coerceAtMost(100),
                        lonely = (state.lonely - 5).coerceAtLeast(0),
                        lastInteractionAt = now
                    ),
                    line?.stateChanges.orEmpty()
                )
                val next = prefs.savePetStateWithIntimacyGain(baseNext, 1 + (line?.stateChanges?.get("intimacy") ?: 0))
                android.os.Handler(mainLooper).post {
                    if (myGen != tapGeneration || System.currentTimeMillis() < angryUntilMs) return@post
                    feedback.play("tap")
                    overlayView?.updateState(next)
                    overlayView?.showPoseFor("tap")
                    line?.let { overlayView?.showBubble(it.text) }
                }
            }
        }, onLongPress = {
            scope.launch {
                val state = prefs.readPetState()
                val lastMoodQuestionAt = prefs.readLastMoodQuestionAt()
                android.os.Handler(mainLooper).post {
                    feedback.play("tap")
                    overlayView?.updateState(state)
                    overlayView?.setMoodQuestionCooldown(
                        lastMoodQuestionAt?.plus(MOOD_QUESTION_COOLDOWN_MS) ?: 0L
                    )
                    overlayView?.showStatus(state)
                }
            }
        }, onMoodSelected = { mood ->
            scope.launch {
                val now = System.currentTimeMillis()
                val lastMoodQuestionAt = prefs.readLastMoodQuestionAt()
                val cooldownUntil = lastMoodQuestionAt?.plus(MOOD_QUESTION_COOLDOWN_MS) ?: 0L
                if (now < cooldownUntil) {
                    android.os.Handler(mainLooper).post {
                        overlayView?.setMoodQuestionCooldown(cooldownUntil)
                        overlayView?.showBubble("团团记住啦，过一会儿再问你的心情吧～", 2600L)
                    }
                    return@launch
                }
                prefs.saveLastMoodQuestionAt(now)
                android.os.Handler(mainLooper).post {
                    overlayView?.setMoodQuestionCooldown(now + MOOD_QUESTION_COOLDOWN_MS)
                }
                val current = prefs.readPetState()
                val trigger = when (mood) { UserMood.GOOD -> "user_mood_good"; UserMood.OKAY -> "user_mood_okay"; UserMood.TIRED -> "user_mood_tired"; UserMood.LOW, UserMood.SAD -> "user_mood_low"; else -> "user_mood_okay" }
                val line = speech.choose(trigger, current.copy(userMood = mood), true)
                val moodBonus = if (mood == UserMood.GOOD) 3 else 1
                val baseNext = applyChanges(
                    current.copy(
                        userMood = mood,
                        mood = (current.mood + moodBonus).coerceAtMost(100),
                        lonely = (current.lonely - 10).coerceAtLeast(0),
                        lastInteractionAt = System.currentTimeMillis()
                    ),
                    line?.stateChanges.orEmpty()
                )
                val state = prefs.savePetStateWithIntimacyGain(baseNext, 1 + (line?.stateChanges?.get("intimacy") ?: 0))
                val label = when (mood) { UserMood.GOOD -> "开心"; UserMood.OKAY -> "还好"; UserMood.TIRED -> "有点累"; UserMood.LOW, UserMood.SAD -> "低落"; else -> "现在的感觉" }
                android.os.Handler(mainLooper).post {
                    feedback.play("tap")
                    overlayView?.updateState(state)
                    val moodPose = when (mood) {
                        UserMood.GOOD -> "excited"
                        UserMood.OKAY -> "curious"
                        UserMood.LOW, UserMood.SAD, UserMood.TIRED -> "hug_leg"
                        else -> "curious"
                    }
                    overlayView?.showPoseFor(moodPose)
                    overlayView?.showMoodSaved(line?.text ?: "收到啦，团团会记得你现在的感觉：$label")
                }
            }
        }, onPatHead = {
            tapGeneration += 1
            val wasAngry = System.currentTimeMillis() < angryUntilMs
            if (wasAngry) {
                angryUntilMs = 0L
                recentTapTimes.clear()
            }
            scope.launch {
                val state = prefs.readPetState()
                val line = speech.choose("pat_head", state, true)
                val baseNext = state.copy(
                    mood = (state.mood + if (wasAngry) 6 else 4).coerceAtMost(100),
                    lonely = (state.lonely - 12).coerceAtLeast(0),
                    lastInteractionAt = System.currentTimeMillis()
                )
                val next = prefs.savePetStateWithIntimacyGain(baseNext, 2)
                prefs.recordPatHeadMemory()
                val patCount = prefs.readMemoryBookStats().totalPatCount
                val giveFlower = !wasAngry && next.intimacy >= 50 && patCount % 3 == 0
                val bubbleText = when {
                    wasAngry -> "哼……好吧，摸摸头这么舒服，那团团就原谅你啦～"
                    giveFlower -> "💐 送你一朵今天偷偷摘的小花，谢谢你一直陪着团团呀～"
                    else -> line?.text ?: "呼噜……摸摸头的感觉好安心呀"
                }
                android.os.Handler(mainLooper).post {
                    feedback.play("pat_head")
                    overlayView?.calmDownFromAngry()
                    overlayView?.updateState(next)
                    val patPose = when {
                        giveFlower -> "flower"
                        !wasAngry && next.intimacy >= 30 -> "shy"
                        else -> "pat_head"
                    }
                    overlayView?.showPoseFor(patPose)
                    overlayView?.showBubble(bubbleText)
                }
            }
        }, onSizeChanged = { percent -> scope.launch { prefs.savePetSizePercent(percent) } }, onPlayCatchStars = {
            val gameIntent = Intent(this@PetOverlayService, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_OPEN_GAME, true)
            }
            startActivity(gameIntent)
        }, onPlayRps = {
            val rpsIntent = Intent(this@PetOverlayService, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_OPEN_RPS_GAME, true)
            }
            startActivity(rpsIntent)
        }, onFeedFood = { food ->
            tapGeneration += 1
            val wasAngry = System.currentTimeMillis() < angryUntilMs
            if (wasAngry) {
                angryUntilMs = 0L
                recentTapTimes.clear()
            }
            scope.launch {
                val state = prefs.readPetState()
                val outcome = PetStateEngine.applyFeed(state, food)
                val next = prefs.savePetStateWithIntimacyGain(outcome.nextState, outcome.intimacyGain)
                prefs.recordFeedMemory()
                val feedLine = if (!outcome.alreadyFull && (0..2).random() == 0) speech.choose("feed", next, true)?.text else null
                val bubbleText = if (wasAngry) {
                    "唔，看在你给团团${food.label.substringAfter(' ')}的份上，不生气啦！"
                } else {
                    feedLine ?: outcome.message
                }
                android.os.Handler(mainLooper).post {
                    feedback.play("pat_head")
                    overlayView?.calmDownFromAngry()
                    overlayView?.updateState(next)
                    overlayView?.showPoseFor(food.poseAction)
                    overlayView?.showBubble(bubbleText)
                }
            }
        }, onOpenLightDay = {
            val lightDayIntent = Intent(this@PetOverlayService, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_OPEN_LIGHT_DAY, true)
            }
            startActivity(lightDayIntent)
        }, onQuickChatMessage = { text -> handleQuickChat(text) }, onQuickChatInputMode = { enabled -> setQuickChatInputMode(enabled) }, onOpenFullChat = {
            val chatIntent = Intent(this@PetOverlayService, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_OPEN_CHAT, true)
            }
            startActivity(chatIntent)
        })
        scope.launch {
            val percent = prefs.readPetSizePercent()
            val state = prefs.readPetState()
            val specialConfig = prefs.readSpecialDayConfig()
            val restConfig = prefs.readRestDayConfig()
            val userName = prefs.readUserName()
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val specialKind = specialConfig.activeKind()
            val shouldCelebrateSpecial = specialConfig.shouldCelebrateNow(respectQuietHours = true)
            val shouldCongratulate = !shouldCelebrateSpecial && restConfig.shouldCongratulateNow(respectQuietHours = true)
            if (shouldCelebrateSpecial) {
                prefs.markSpecialDayCelebrated(specialConfig.todayKey())
            } else if (shouldCongratulate) {
                prefs.markRestDayCongratulated(restConfig.todayKey())
            }
            android.os.Handler(mainLooper).post {
                overlayView?.setPetSize(percent)
                overlayView?.updateState(state)
                if (shouldCelebrateSpecial) {
                    val pose = specialConfig.poseAction(specialKind) ?: "excited"
                    overlayView?.showPoseFor(pose, 5500L)
                    overlayView?.showBubble(specialConfig.celebrationLine(userName, specialKind), 5500L)
                } else if (shouldCongratulate) {
                    overlayView?.showPoseFor("excited", 5200L)
                    overlayView?.showBubble(restConfig.congratulationLine(userName), 5200L)
                } else if (hour in 7..22 && state.energy >= 30) {
                    overlayView?.showPoseFor("welcome", 3500L)
                }
            }
        }
        syncFeedbackSettings()
        syncWeatherForOverlay(forceRefresh = false)
        val screenWidth = resources.displayMetrics.widthPixels
        val initialWidth = maxOf(220 + (20 * resources.displayMetrics.density).toInt(), (180 * resources.displayMetrics.density).toInt())
        val params = WindowManager.LayoutParams(
            initialWidth, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            x = (screenWidth - initialWidth).coerceAtLeast(0)
            y = 120
        }
        overlayParams = params
        checkNotNull(windowManager).addView(checkNotNull(overlayView), params)
    }

    private fun setQuickChatInputMode(enabled: Boolean) {
        handler.post {
            val view = overlayView ?: return@post
            val params = overlayParams ?: return@post
            params.flags = if (enabled) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            runCatching { windowManager?.updateViewLayout(view, params) }
        }
    }

    private fun postQuickChatReply(answer: String, fallback: Boolean) {
        handler.post {
            runCatching {
                overlayView?.takeIf { it.isAttachedToWindow }?.let { view ->
                    view.setQuickChatReply(answer, fallback)
                    view.setQuickChatBusy(false)
                }
            }.onFailure { error ->
                Log.e(TAG, "Failed to update quick chat view", error)
            }
        }
    }

    private fun handleQuickChat(text: String) {
        scope.launch {
            try {
                AiConversationMemory.withRequestLock {
                    val config = prefs.readAiConfig()
                    val state = prefs.readPetState()
                    val schedule = prefs.readSchedule()
                    val weatherCity = prefs.readWeatherSnapshot().city
                    val soundEnabled = prefs.readSoundEnabled()
                    val hapticEnabled = prefs.readHapticEnabled()
                    AiConversationMemory.add(OpenAiCompatibleGateway.ChatTurn("user", text))
                    val turns = buildList {
                        add(OpenAiCompatibleGateway.ChatTurn("system", buildAiSystemPrompt(config, prefs.readUserName(), state, schedule, weatherCity, soundEnabled, hapticEnabled)))
                        addAll(AiConversationMemory.snapshot())
                    }
                    val result = if (config.isReady) aiGateway.chat(config, turns) else Result.failure(IllegalStateException("AI 尚未配置"))
                    val answer = result.getOrElse {
                        quickSpeech.chooseChat(text, state, true)?.text
                            ?: "嗯嗯，团团在认真听。可以再多说一点点吗？"
                    }
                    AiConversationMemory.add(OpenAiCompatibleGateway.ChatTurn("assistant", answer))
                    postQuickChatReply(answer, result.isFailure)
                }
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                Log.e(TAG, "Quick chat failed", error)
                postQuickChatReply("团团刚刚卡住了，我们再试一次吧～", fallback = true)
            }
        }
    }

    private fun syncFeedbackSettings() {
        scope.launch {
            val sound = prefs.readSoundEnabled()
            val haptic = prefs.readHapticEnabled()
            feedback.soundEnabled = sound
            android.os.Handler(mainLooper).post { overlayView?.setHapticEnabled(haptic) }
        }
    }

    private fun syncWeatherForOverlay(forceRefresh: Boolean) {
        scope.launch {
            val cached = prefs.readWeatherSnapshot()
            android.os.Handler(mainLooper).post { overlayView?.updateWeather(cached) }
            if (cached.city.isBlank()) return@launch
            if (!forceRefresh && cached.isFresh()) return@launch
            WeatherService.fetchByCity(cached.city).onSuccess { fresh ->
                prefs.saveWeatherSnapshot(fresh)
                android.os.Handler(mainLooper).post { overlayView?.updateWeather(fresh) }
            }
        }
    }

    private fun checkProactiveReminderAndScheduleNext() {
        checkProactiveReminder()
        scheduleNextReminderCheck()
    }

    private fun checkProactiveReminder() {
        if (!Settings.canDrawOverlays(this)) return
        val now = Calendar.getInstance()
        val hour = now.get(Calendar.HOUR_OF_DAY)
        if (hour in 2..6) return
        scope.launch {
            val schedule = prefs.readSchedule()
            if (!schedule.proactiveRemindersEnabled) return@launch
            val trigger = matchingTrigger(schedule)
            if (trigger != null) {
                val key = "${dateKey()}_${SimpleDateFormat("HH:mm", Locale.US).format(Date())}_$trigger"
                if (prefs.readLastProactiveReminder() == key) return@launch
                val state = prefs.readPetState()
                val line = LocalSpeechEngine(this@PetOverlayService).choose(trigger, state, false) ?: return@launch
                val nextState = applyChanges(state, line.stateChanges)
                prefs.saveLastProactiveReminder(key)
                prefs.savePetState(nextState)
                android.os.Handler(mainLooper).post {
                    feedback.play("reminder")
                    overlayView?.bounce()
                    overlayView?.updateState(nextState)
                    overlayView?.showPoseFor(if (trigger == "meal" || trigger == "breakfast") "eating" else if (trigger == "sleep") "sleepy" else "companion")
                    overlayView?.showBubble(line.text)
                }
            }
        }
    }

    private fun matchingTrigger(schedule: com.baituantuan.pet.data.UserSchedule): String? {
        val now = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        return when {
            schedule.morningReminderEnabled && now == schedule.wakeUpTime -> "morning"
            schedule.breakfastReminderEnabled && now == schedule.breakfastReminderTime -> "breakfast"
            schedule.lunchReminderEnabled && now == schedule.lunchTime -> "meal"
            schedule.dinnerReminderEnabled && now == schedule.dinnerStart -> "meal"
            schedule.sleepReminderEnabled && now == schedule.expectedSleepTime -> "sleep"
            else -> null
        }
    }

    private fun applyChanges(state: com.baituantuan.pet.data.PetState, changes: Map<String, Int>): com.baituantuan.pet.data.PetState = state.copy(
        mood = (state.mood + (changes["mood"] ?: 0)).coerceIn(PetStateEngine.MIN_MOOD, 100),
        energy = (state.energy + (changes["energy"] ?: 0)).coerceIn(PetStateEngine.MIN_ENERGY, 100),
        lonely = (state.lonely + (changes["lonely"] ?: 0)).coerceIn(0, PetStateEngine.MAX_LONELY),
        fullness = (state.fullness + (changes["fullness"] ?: 0)).coerceIn(PetStateEngine.MIN_FULLNESS, 100)
    )

    private fun dateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun scheduleNextReminderCheck() {
        handler.removeCallbacks(reminderCheck)
        scope.launch {
            val schedule = AppPreferences(this@PetOverlayService).readSchedule()
            if (!schedule.proactiveRemindersEnabled) return@launch
            val now = Calendar.getInstance()
            val candidates = listOfNotNull(
                if (schedule.morningReminderEnabled) nextOccurrence(schedule.wakeUpTime, now) else null,
                if (schedule.breakfastReminderEnabled) schedule.breakfastReminderTime?.let { nextOccurrence(it, now) } else null,
                if (schedule.lunchReminderEnabled) nextOccurrence(schedule.lunchTime, now) else null,
                if (schedule.dinnerReminderEnabled) nextOccurrence(schedule.dinnerStart, now) else null,
                if (schedule.sleepReminderEnabled) nextOccurrence(schedule.expectedSleepTime, now) else null
            )
            val next = candidates.minOrNull() ?: return@launch
            val delay = (next - System.currentTimeMillis()).coerceAtLeast(1_000L)
            handler.postDelayed(reminderCheck, delay)
        }
    }

    private fun nextOccurrence(time: String, now: Calendar): Long? {
        val parts = time.split(":")
        if (parts.size != 2) return null
        val candidate = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, parts[0].toIntOrNull() ?: return null)
            set(Calendar.MINUTE, parts[1].toIntOrNull() ?: return null)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis + 500L) add(Calendar.DAY_OF_YEAR, 1)
        }
        return candidate.timeInMillis
    }

    private fun releaseOverlay() {
        overlayView?.let { view ->
            view.releaseResources()
            runCatching { windowManager?.removeViewImmediate(view) }
        }
        overlayView = null
        overlayParams = null
        windowManager = null
    }

    override fun onDestroy() {
        runningState.value = false
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        tapStateJob = null
        feedback.release()
        releaseOverlay()
        super.onDestroy()
    }

    /** Keep the overlay alive when the launcher task is dismissed from recents. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!startupFailed && isRunning && Settings.canDrawOverlays(this)) {
            val restartIntent = Intent(applicationContext, PetOverlayService::class.java)
            requestStart(applicationContext, restartIntent)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification() = Notification.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_pet_notification).setContentTitle(getString(R.string.overlay_notification_title))
        .setContentText(getString(R.string.overlay_notification_text))
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        .setOngoing(true).build()

    private fun createChannel() { getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL_ID, getString(R.string.overlay_channel_name), NotificationManager.IMPORTANCE_LOW).apply { description = getString(R.string.overlay_channel_description) }) }
    companion object {
        private const val TAG = "PetOverlayService"
        private val runningState = MutableStateFlow(false)
        val running = runningState.asStateFlow()
        val isRunning: Boolean get() = runningState.value

        fun requestStart(context: Context, intent: Intent): Result<Unit> = try {
            context.startForegroundService(intent)
            Result.success(Unit)
        } catch (error: Exception) {
            Log.e(TAG, "Service start request rejected", error)
            Result.failure(error)
        }
        const val ACTION_RESCHEDULE_REMINDERS = "com.baituantuan.pet.RESCHEDULE_REMINDERS"
        const val ACTION_REFRESH_WEATHER = "com.baituantuan.pet.REFRESH_WEATHER"
        const val ACTION_REFRESH_FEEDBACK = "com.baituantuan.pet.REFRESH_FEEDBACK"
        private const val CHANNEL_ID = "pet_overlay"
        private const val NOTIFICATION_ID = 1001
        private const val POUT_WINDOW_MS = 4_000L
        private const val POUT_TAP_THRESHOLD = 5
        private const val POUT_DURATION_MS = 7_500L
        private const val MOOD_QUESTION_COOLDOWN_MS = 60L * 60L * 1000L
    }
}
