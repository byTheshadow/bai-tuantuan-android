package com.baituantuan.pet

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.baituantuan.pet.data.AppPreferences
import com.baituantuan.pet.data.AiConfig
import com.baituantuan.pet.data.AfterSchoolNote
import com.baituantuan.pet.data.AfterSchoolNoteRepository
import com.baituantuan.pet.data.LightDayStore
import com.baituantuan.pet.data.LightDayWeeklyStatus
import com.baituantuan.pet.data.MemoryBookStats
import com.baituantuan.pet.data.PetFood
import com.baituantuan.pet.data.PetState
import com.baituantuan.pet.data.PetStateEngine
import com.baituantuan.pet.data.RestDayConfig
import com.baituantuan.pet.data.SpecialDayConfig
import com.baituantuan.pet.data.SpecialDayKind
import com.baituantuan.pet.data.UserSchedule
import com.baituantuan.pet.data.WeatherService
import com.baituantuan.pet.data.WeatherSnapshot
import com.baituantuan.pet.engine.AndroidFeedbackPlayer
import com.baituantuan.pet.engine.LocalSpeechEngine
import com.baituantuan.pet.engine.OpenAiCompatibleGateway
import com.baituantuan.pet.game.CatchStarsScreen
import com.baituantuan.pet.game.RockPaperScissorsScreen
import com.baituantuan.pet.overlay.PetOverlayService
import com.baituantuan.pet.ui.LightDayDialog
import com.baituantuan.pet.ui.AfterSchoolNoteDialog
import com.baituantuan.pet.ui.AiChatScreen
import com.baituantuan.pet.ui.MemoryBookDialog
import com.baituantuan.pet.ui.PetStatusPanel
import com.baituantuan.pet.ui.SettingsScreen
import com.baituantuan.pet.ui.WelcomeLetterDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val InkMain = Color(0xFF2E3A6B)
private val InkSub = Color(0xFF6E7B9F)
private val InkMuted = Color(0xFF93A0C2)
private val SkyMain = Color(0xFF5AA6F2)
private val PinkMain = Color(0xFFF2729F)
private val VioletMain = Color(0xFF7C73D6)
private val MintMain = Color(0xFF46B89A)
private val CardGlass = Color(0xDCFFFFFF)

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_PANEL = "open_pet_panel"
        const val EXTRA_OPEN_GAME = "open_catch_stars_game"
        const val EXTRA_OPEN_RPS_GAME = "open_rps_game"
        const val EXTRA_OPEN_LIGHT_DAY = "open_light_day"
        const val EXTRA_OPEN_CHAT = "open_ai_chat"
    }

    private val prefs by lazy { AppPreferences(applicationContext) }
    private val lightDayStore by lazy { LightDayStore(applicationContext) }
    private val feedback by lazy { AndroidFeedbackPlayer() }
    private val aiGateway by lazy { OpenAiCompatibleGateway() }
    private val localSpeechEngine by lazy { LocalSpeechEngine(applicationContext) }
    private var waitingForOverlayPermission = false

    private var openGameTrigger by mutableIntStateOf(0)
    private var openRpsGameTrigger by mutableIntStateOf(0)
    private var openLightDayTrigger by mutableIntStateOf(0)
    private var openChatOnCreate = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openChatOnCreate = openChatOnCreate || intent.getBooleanExtra(EXTRA_OPEN_CHAT, false)
        intent.removeExtra(EXTRA_OPEN_CHAT)
        if (intent.getBooleanExtra(EXTRA_OPEN_GAME, false)) {
            openGameTrigger += 1
            intent.removeExtra(EXTRA_OPEN_GAME)
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_RPS_GAME, false)) {
            openRpsGameTrigger += 1
            intent.removeExtra(EXTRA_OPEN_RPS_GAME)
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_LIGHT_DAY, false)) {
            openLightDayTrigger += 1
            intent.removeExtra(EXTRA_OPEN_LIGHT_DAY)
        }
        setContent { BaiTuantuanApp() }
    }

    @Composable
    private fun BaiTuantuanApp() {
        var name by remember { mutableStateOf<String?>(null) }
        var nameInput by remember { mutableStateOf("") }
        val running by PetOverlayService.running.collectAsState()
        var showSettings by remember { mutableStateOf(false) }
        var showChat by remember { mutableStateOf(openChatOnCreate) }
        var schedule by remember { mutableStateOf(UserSchedule()) }
        var petState by remember { mutableStateOf(PetState()) }
        var showPanel by remember { mutableStateOf(intent.getBooleanExtra(EXTRA_OPEN_PANEL, false)) }
        var showGame by remember { mutableStateOf(intent.getBooleanExtra(EXTRA_OPEN_GAME, false)) }
        var showRpsGame by remember { mutableStateOf(intent.getBooleanExtra(EXTRA_OPEN_RPS_GAME, false)) }
        var showLightDay by remember { mutableStateOf(false) }
        var lightDayStatus by remember { mutableStateOf<LightDayWeeklyStatus?>(null) }
        var remainingLightDays by remember { mutableIntStateOf(LightDayStore.MAX_PER_WEEK) }
        var weatherSnapshot by remember { mutableStateOf(WeatherSnapshot()) }
        var weatherCity by remember { mutableStateOf("") }
        var weatherUpdating by remember { mutableStateOf(false) }
        var weatherStatusNote by remember { mutableStateOf("") }
        var restDayConfig by remember { mutableStateOf(RestDayConfig()) }
        var restDayBannerText by remember { mutableStateOf<String?>(null) }
        var specialDayConfig by remember { mutableStateOf(SpecialDayConfig()) }
        var specialBannerText by remember { mutableStateOf<String?>(null) }
        var specialBannerKind by remember { mutableStateOf(SpecialDayKind.NONE) }
        var soundEnabled by remember { mutableStateOf(true) }
        var hapticEnabled by remember { mutableStateOf(true) }
        var aiConfig by remember { mutableStateOf(AiConfig()) }
        var aiModels by remember { mutableStateOf(emptyList<String>()) }
        var aiBusy by remember { mutableStateOf(false) }
        var aiStatus by remember { mutableStateOf("") }
        var showMemoryBook by remember { mutableStateOf(false) }
        var schoolNote by remember { mutableStateOf<AfterSchoolNote?>(null) }
        var memoryStats by remember { mutableStateOf(MemoryBookStats()) }
        var showWelcomeLetter by remember { mutableStateOf(false) }

        // 主界面点击白团团的小互动
        var heroTapCount by remember { mutableIntStateOf(0) }
        var heroHappy by remember { mutableStateOf(false) }
        val heroLines = remember {
            listOf(
                "团团在这里呢，等你来摸摸～",
                "今天也要慢慢来，团团一直陪着你呀。",
                "点开悬浮窗，团团就能趴在屏幕边陪你啦！",
                "呼噜……被点到头顶的感觉软乎乎的～"
            )
        }
        val heroScale by animateFloatAsState(
            targetValue = if (heroHappy) 1.07f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            label = "heroPetScale"
        )
        LaunchedEffect(heroTapCount) {
            if (heroTapCount > 0) {
                heroHappy = true
                delay(1200L)
                heroHappy = false
            }
        }

        LaunchedEffect(openGameTrigger) {
            if (openGameTrigger > 0) {
                petState = prefs.readPetState()
                showGame = true
            }
        }
        LaunchedEffect(openRpsGameTrigger) {
            if (openRpsGameTrigger > 0) {
                petState = prefs.readPetState()
                showRpsGame = true
            }
        }
        LaunchedEffect(openLightDayTrigger) {
            if (openLightDayTrigger > 0) {
                petState = prefs.readPetState()
                val latestLightDay = lightDayStore.readWeeklyStatus()
                lightDayStatus = latestLightDay
                remainingLightDays = latestLightDay.remainingCount
                showLightDay = true
            }
        }

        val notificationPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            if (Settings.canDrawOverlays(this@MainActivity)) {
                startOverlaySafely(Intent(this@MainActivity, PetOverlayService::class.java))
            }
        }

        LaunchedEffect(Unit) {
            name = prefs.readUserName()
            schedule = prefs.readSchedule()
            petState = prefs.readPetState()
            remainingLightDays = lightDayStore.readWeeklyStatus().remainingCount
            val loadedSpecial = prefs.readSpecialDayConfig()
            specialDayConfig = loadedSpecial
            val activeSpecialKind = loadedSpecial.activeKind()
            if (loadedSpecial.shouldCelebrateNow(respectQuietHours = false)) {
                val today = loadedSpecial.todayKey()
                prefs.markSpecialDayCelebrated(today)
                specialDayConfig = loadedSpecial.copy(lastCelebratedDate = today)
                specialBannerKind = activeSpecialKind
                specialBannerText = loadedSpecial.celebrationLine(name, activeSpecialKind)
            }
            val loadedRest = prefs.readRestDayConfig()
            restDayConfig = loadedRest
            soundEnabled = prefs.readSoundEnabled()
            hapticEnabled = prefs.readHapticEnabled()
            aiConfig = try {
                prefs.readAiConfig()
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                AiConfig(credentialError = "AI 配置读取失败，请在设置中重新保存。")
            }
            aiStatus = aiConfig.configurationError.orEmpty()
            feedback.soundEnabled = soundEnabled
            memoryStats = prefs.readMemoryBookStats()
            if (!prefs.readWelcomeLetterSeen()) {
                showWelcomeLetter = true
            }
            if (loadedRest.shouldCongratulateNow(respectQuietHours = false)) {
                val today = loadedRest.todayKey()
                prefs.markRestDayCongratulated(today)
                restDayConfig = loadedRest.copy(lastCongratulatedDate = today)
                restDayBannerText = loadedRest.congratulationLine(name)
            }
            val cachedWeather = prefs.readWeatherSnapshot()
            weatherSnapshot = cachedWeather
            weatherCity = cachedWeather.city
            if (cachedWeather.isValid) {
                weatherStatusNote = "当前：${cachedWeather.badgeText()}"
            }
            if (cachedWeather.city.isNotBlank() && !cachedWeather.isFresh()) {
                withContext(Dispatchers.IO) { WeatherService.fetchByCity(cachedWeather.city) }.onSuccess { fresh ->
                    prefs.saveWeatherSnapshot(fresh)
                    weatherSnapshot = fresh
                    weatherCity = fresh.city
                    weatherStatusNote = "当前：${fresh.badgeText()}"
                }
            }
        }

        val bubbleText = remember(name, heroTapCount, weatherSnapshot, restDayBannerText, specialBannerText, petState.intimacy) {
            if (heroTapCount > 0) {
                if (petState.intimacy >= 50 && heroTapCount % 3 == 0) {
                    "💐 送你一朵今天偷偷摘的小花，谢谢你一直陪着团团呀～"
                } else {
                    heroLines[heroTapCount % heroLines.size]
                }
            } else if (!specialBannerText.isNullOrBlank()) {
                specialBannerText!!
            } else if (!restDayBannerText.isNullOrBlank()) {
                restDayBannerText!!
            } else if (weatherSnapshot.isValid && weatherSnapshot.gentleHint().isNotBlank()) {
                weatherSnapshot.gentleHint()
            } else if (name.isNullOrBlank()) {
                "团团在这里呢，等你来摸摸～"
            } else {
                "${name}，团团在这里呢，今天也要好好照顾自己呀。"
            }
        }

        MaterialTheme {
            Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFFF5FBFF),
                                    Color(0xFFE5F3FF),
                                    Color(0xFFEFEAFF),
                                    Color(0xFFFDEEF6)
                                )
                            )
                        )
                ) {
                    // 柔和云朵光晕背景装饰
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 60.dp, y = (-40).dp)
                            .size(230.dp)
                            .background(
                                Brush.radialGradient(listOf(Color(0x66A4D9FF), Color.Transparent)),
                                CircleShape
                            )
                    )
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = (-75).dp, y = (-60).dp)
                            .size(220.dp)
                            .background(
                                Brush.radialGradient(listOf(Color(0x55FFC6E0), Color.Transparent)),
                                CircleShape
                            )
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 65.dp, y = 40.dp)
                            .size(250.dp)
                            .background(
                                Brush.radialGradient(listOf(Color(0x55C4BAFF), Color.Transparent)),
                                CircleShape
                            )
                    )

                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 1. 顶部实时陪伴状态胶囊 + 标题
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (running) Color(0xEAEBFCF6) else CardGlass,
                                border = BorderStroke(1.dp, if (running) Color(0xD99BE8CF) else Color.White),
                                shadowElevation = 3.dp
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (running) MintMain else Color(0xFFA7B5D6))
                                    )
                                    Text(
                                        text = if (running) "白团团 · 桌面陪伴中" else "白团团 · 等待开启陪伴",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (running) Color(0xFF2B7E6B) else InkSub
                                    )
                                }
                            }
                            Text(
                                text = "今天也陪着你",
                                modifier = Modifier.padding(top = 10.dp),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkMain
                            )
                            Text(
                                text = "拖动、轻点，或者长按团团试试看",
                                modifier = Modifier.padding(top = 3.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSub
                            )
                        }

                        // 2. 主角云朵舞台区（气泡独立在上方，不遮挡呆毛）
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                modifier = Modifier.widthIn(min = 200.dp, max = 300.dp),
                                color = Color(0xF2FFFFFF),
                                shape = RoundedCornerShape(20.dp),
                                shadowElevation = 6.dp,
                                border = BorderStroke(1.dp, Color.White)
                            ) {
                                Text(
                                    text = bubbleText,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                                    color = InkMain,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            Box(
                                modifier = Modifier
                                    .size(214.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        heroTapCount += 1
                                        feedback.play("tap")
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier
                                        .size(196.dp)
                                        .background(
                                            Brush.radialGradient(
                                                listOf(Color(0xF5FFFFFF), Color(0x84BAE2FF), Color.Transparent)
                                            ),
                                            CircleShape
                                        )
                                )
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 10.dp)
                                        .width(108.dp)
                                        .height(16.dp)
                                        .background(
                                            Brush.radialGradient(listOf(Color(0x3D7C98CE), Color.Transparent)),
                                            CircleShape
                                        )
                                )
                                Text("✦", color = SkyMain, fontSize = 13.sp, modifier = Modifier.align(Alignment.TopStart).padding(top = 18.dp, start = 16.dp))
                                Text("✧", color = PinkMain, fontSize = 11.sp, modifier = Modifier.align(Alignment.TopEnd).padding(top = 38.dp, end = 14.dp))
                                Text("✦", color = VioletMain, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 36.dp, start = 18.dp))

                                val heroPoseRes = when {
                                    heroHappy && petState.intimacy >= 50 && heroTapCount % 3 == 0 -> R.drawable.pet_flower
                                    heroHappy && petState.intimacy >= 30 && heroTapCount % 2 == 0 -> R.drawable.pet_shy
                                    heroHappy -> R.drawable.pet_happy
                                    !specialBannerText.isNullOrBlank() -> specialDayConfig.poseDrawableOrNull(specialBannerKind) ?: R.drawable.pet_excited
                                    !restDayBannerText.isNullOrBlank() -> R.drawable.pet_excited
                                    petState.lonely >= 65 -> R.drawable.pet_aggrieved
                                    else -> weatherSnapshot.poseDrawableOrNull() ?: R.drawable.pet_welcome
                                }
                                Image(
                                    painter = painterResource(heroPoseRes),
                                    contentDescription = "白团团",
                                    modifier = Modifier
                                        .size(194.dp)
                                        .scale(heroScale),
                                    contentScale = ContentScale.Fit
                                )
                            }

                            if (weatherSnapshot.isValid) {
                                Surface(
                                    modifier = Modifier.padding(bottom = 6.dp),
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xE8EAF5FF),
                                    border = BorderStroke(1.dp, Color.White),
                                    shadowElevation = 2.dp
                                ) {
                                    Text(
                                        text = weatherSnapshot.badgeText(),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF3E78BE)
                                    )
                                }
                            }

                            // 轻量陪伴状态胶囊（点击查看完整状态面板）
                            Row(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MoodMiniChip("♥ 心情 ${petState.mood}", Color(0xFFFFF0F6), Color(0xFFC75280)) { showPanel = true }
                                MoodMiniChip("★ ${PetStateEngine.intimacyStageName(petState.intimacy)}", Color(0xFFF1EEFF), Color(0xFF675EC0)) { showPanel = true }
                                MoodMiniChip("🍙 饱腹 ${petState.fullness}", Color(0xFFEBF6FF), Color(0xFF3E82CA)) { showPanel = true }
                            }
                        }

                        // 3. 首次见面取名卡片（仅首次未填称呼时展示）
                        if (name == null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(26.dp),
                                color = Color(0xF0FFF8FB),
                                border = BorderStroke(1.5.dp, Color.White),
                                shadowElevation = 6.dp
                            ) {
                                Column(
                                    Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFFFFF1F6)
                                    ) {
                                        Text(
                                            text = "👋 初次见面",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFC75280)
                                        )
                                    }
                                    Text(
                                        text = "应该怎么称呼你呢？",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = InkMain
                                    )
                                    Text(
                                        text = "告诉我你的名字，团团以后就能轻轻叫你啦。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSub
                                    )
                                    OutlinedTextField(
                                        value = nameInput,
                                        onValueChange = { nameInput = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        label = { Text("你的称呼") },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = SkyMain,
                                            unfocusedBorderColor = Color(0x475AA6F2),
                                            focusedContainerColor = Color.White,
                                            unfocusedContainerColor = Color(0xF2FFFFFF)
                                        )
                                    )
                                    GradientActionButton(
                                        text = "和团团见面",
                                        enabled = nameInput.isNotBlank(),
                                        brush = Brush.linearGradient(listOf(Color(0xFFF584AC), SkyMain)),
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            val trimmed = nameInput.trim()
                                            if (trimmed.isNotEmpty()) {
                                                lifecycleScope.launch {
                                                    prefs.saveUserName(trimmed)
                                                    name = trimmed
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        // 4. 悬浮陪伴主控卡片
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = CardGlass,
                            border = BorderStroke(1.dp, Color.White),
                            shadowElevation = 5.dp
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "☁  悬浮陪伴",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = InkMain
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (running) Color(0xFFE9FBF5) else Color(0xFFEFF4FF)
                                    ) {
                                        Text(
                                            text = if (running) "陪伴中" else "未开启",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (running) Color(0xFF2B7E6B) else InkSub
                                        )
                                    }
                                }
                                Text(
                                    text = "让团团在其他应用上方陪着你。长按它会在旁边展开状态面板。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSub
                                )
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GradientActionButton(
                                        text = if (running) "✓  正在桌面上陪你" else "✨  开启悬浮窗陪伴",
                                        enabled = true,
                                        brush = if (running) {
                                            Brush.linearGradient(listOf(Color(0xFF56C6A8), Color(0xFF42B295)))
                                        } else {
                                            Brush.linearGradient(listOf(Color(0xFF6EB9FF), SkyMain, Color(0xFF4A92E3)))
                                        },
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            if (!Settings.canDrawOverlays(this@MainActivity)) {
                                                waitingForOverlayPermission = true
                                                startActivity(
                                                    Intent(
                                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                        Uri.parse("package:$packageName")
                                                    )
                                                )
                                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                            ) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                startOverlaySafely(Intent(this@MainActivity, PetOverlayService::class.java))
                                            }
                                        }
                                    )
                                    if (running) {
                                        Surface(
                                            onClick = {
                                                stopService(Intent(this@MainActivity, PetOverlayService::class.java))
                                            },
                                            shape = RoundedCornerShape(18.dp),
                                            color = Color(0xFFF4F7FF),
                                            border = BorderStroke(1.dp, Color(0x386E7B9F))
                                        ) {
                                            Text(
                                                text = "暂停陪伴",
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = InkSub
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 5. 互动双列功能磁贴（接住星星 + 今天的轻松日）
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            FeatureTile(
                                icon = "☁",
                                iconTint = PinkMain,
                                title = "和团团聊天",
                                subtitle = if (aiConfig.isReady) "AI 已连接 · 随时来聊" else "本地陪伴也可以先聊",
                                brush = Brush.linearGradient(listOf(Color(0xFFFFF0F7), Color(0xFFF0ECFF))),
                                modifier = Modifier.weight(1f),
                                onClick = { showChat = true }
                            )
                            FeatureTile(
                                icon = "★",
                                iconTint = VioletMain,
                                title = "接住星星",
                                subtitle = "30 秒接星小游戏",
                                brush = Brush.linearGradient(listOf(Color(0xFFF7F4FF), Color(0xFFEBE5FF))),
                                modifier = Modifier.weight(1f),
                                onClick = { showGame = true }
                            )
                        }

                        FeatureTile(
                            icon = "☀",
                            iconTint = SkyMain,
                            title = "今天的轻松日",
                            subtitle = "本周剩余 $remainingLightDays / ${LightDayStore.MAX_PER_WEEK} 次",
                            brush = Brush.linearGradient(listOf(Color(0xFFFFF5F9), Color(0xFFEAF5FF))),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                lifecycleScope.launch {
                                    val latestLightDay = lightDayStore.readWeeklyStatus()
                                    lightDayStatus = latestLightDay
                                    remainingLightDays = latestLightDay.remainingCount
                                    showLightDay = true
                                }
                            }
                        )

                        // 5.2 和团团猜拳小游戏入口条
                        Surface(
                            onClick = { showRpsGame = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = Color(0xFFFFF8FB),
                            border = BorderStroke(1.2.dp, Color.White),
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFF3F8), Color(0xFFF6F2FF))))
                                    .padding(horizontal = 15.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(Color.White),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("✊", fontSize = 18.sp)
                                    }
                                    Column {
                                        Text(
                                            text = "和团团猜拳",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = InkMain
                                        )
                                        Text(
                                            text = "30 秒轻松解压 · 石头剪刀布比默契",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSub
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFFFD1E3))
                                ) {
                                    Text(
                                        text = "来一局 →",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PinkMain
                                    )
                                }
                            }
                        }

                        // 5.4 放学小纸条：用户主动打开，不触发主动提醒
                        Surface(
                            onClick = {
                                schoolNote = AfterSchoolNoteRepository(applicationContext).noteFor(LocalDate.now())
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = Color(0xFFFFFDF7),
                            border = BorderStroke(1.2.dp, Color.White),
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFF8F2), Color(0xFFFFF1F6))))
                                    .padding(horizontal = 15.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("📮", fontSize = 22.sp)
                                Column {
                                    Text("放学小纸条", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkMain)
                                    Text("看看团团今天的在校小日记", style = MaterialTheme.typography.labelSmall, color = InkSub)
                                }
                            }
                        }

                        // 5.5 团团的小手账入口条
                        Surface(
                            onClick = {
                                lifecycleScope.launch {
                                    petState = prefs.readPetState()
                                    memoryStats = prefs.readMemoryBookStats()
                                    showMemoryBook = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = Color(0xFFFFF8FB),
                            border = BorderStroke(1.2.dp, Color.White),
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFF8F2), Color(0xFFFFF2F8), Color(0xFFF3F6FF))))
                                    .padding(horizontal = 15.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(Color.White),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("📖", fontSize = 18.sp)
                                    }
                                    Column {
                                        Text(
                                            text = "团团的小手账",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = InkMain
                                        )
                                        Text(
                                            text = "相遇第 ${memoryStats.daysTogether} 天 · 翻看陪伴印章与拍立得",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSub
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFFFD1E3))
                                ) {
                                    Text(
                                        text = "翻开 →",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PinkMain
                                    )
                                }
                            }
                        }

                        // 6. 今日作息与安静时间统一卡片
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = CardGlass,
                            border = BorderStroke(1.dp, Color.White),
                            shadowElevation = 5.dp
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "🕒  今日作息",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = InkMain
                                    )
                                    Text(
                                        text = "跟着你的节奏",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkMuted
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    ScheduleCell("🌤 起床", schedule.wakeUpTime, Color(0xFFF0F8FF), Modifier.weight(1f))
                                    ScheduleCell("🌙 睡觉", schedule.expectedSleepTime, Color(0xFFF4F1FF), Modifier.weight(1f))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    ScheduleCell("🍚 午饭", schedule.lunchTime, Color(0xFFFFF5F8), Modifier.weight(1f))
                                    ScheduleCell("🍱 晚饭", schedule.dinnerStart, Color(0xFFF2F6FF), Modifier.weight(1f))
                                }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Brush.horizontalGradient(listOf(Color(0xFFF3F0FF), Color(0xFFEEF6FF))))
                                        .padding(horizontal = 13.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "🤫  安静时间",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = InkMain
                                            )
                                            Text(
                                                text = "不主动打扰，仍回应你的主动点击",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InkSub
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xDBFFFFFF)
                                        ) {
                                            Text(
                                                text = "02:00–07:00",
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = VioletMain
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 7. 底部可折叠「团团的小设置」卡片
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = CardGlass,
                            border = BorderStroke(1.dp, Color.White),
                            shadowElevation = 5.dp
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showSettings = !showSettings }
                                        .padding(horizontal = 16.dp, vertical = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(13.dp))
                                                .background(
                                                    Brush.linearGradient(listOf(Color(0xFFEBF5FF), Color(0xFFF3EEFF)))
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("⚙", fontSize = 16.sp, color = SkyMain)
                                        }
                                        Column {
                                            Text(
                                                text = "团团的小设置",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = InkMain
                                            )
                                            Text(
                                                text = "调整作息与定时提醒",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InkSub
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(if (showSettings) Color(0xFFEBF6FF) else Color(0xFFF1F5FF)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (showSettings) "⌃" else "⌄",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (showSettings) SkyMain else InkSub
                                        )
                                    }
                                }
                                AnimatedVisibility(visible = showSettings) {
                                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                                        HorizontalDivider(color = Color(0x248296C8), modifier = Modifier.padding(bottom = 12.dp))
                                        SettingsScreen(
                                            schedule = schedule,
                                            weatherCity = weatherCity,
                                            weatherSummary = weatherStatusNote,
                                            weatherUpdating = weatherUpdating,
                                            restDayConfig = restDayConfig,
                                            specialDayConfig = specialDayConfig,
                                            onSaveBirthday = { rawBday ->
                                                lifecycleScope.launch {
                                                    var saved = prefs.saveBirthdayMd(rawBday)
                                                    val kind = saved.activeKind()
                                                    if (saved.shouldCelebrateNow(respectQuietHours = false)) {
                                                        val today = saved.todayKey()
                                                        prefs.markSpecialDayCelebrated(today)
                                                        saved = saved.copy(lastCelebratedDate = today)
                                                        specialBannerKind = kind
                                                        specialBannerText = saved.celebrationLine(name, kind)
                                                    }
                                                    specialDayConfig = saved
                                                }
                                            },
                                            soundEnabled = soundEnabled,
                                            onToggleSound = { enabled ->
                                                soundEnabled = enabled
                                                feedback.soundEnabled = enabled
                                                lifecycleScope.launch {
                                                    prefs.saveSoundEnabled(enabled)
                                                    if (running) {
                                                        startOverlaySafely(
                                                            Intent(this@MainActivity, PetOverlayService::class.java)
                                                                .setAction(PetOverlayService.ACTION_REFRESH_FEEDBACK)
                                                        )
                                                    }
                                                }
                                            },
                                            hapticEnabled = hapticEnabled,
                                            onToggleHaptic = { enabled ->
                                                hapticEnabled = enabled
                                                lifecycleScope.launch {
                                                    prefs.saveHapticEnabled(enabled)
                                                    if (running) {
                                                        startOverlaySafely(
                                                            Intent(this@MainActivity, PetOverlayService::class.java)
                                                                .setAction(PetOverlayService.ACTION_REFRESH_FEEDBACK)
                                                        )
                                                    }
                                                }
                                            },
                                            aiConfig = aiConfig,
                                            aiModels = aiModels,
                                            aiBusy = aiBusy,
                                            aiStatus = aiStatus,
                                            onFetchAiModels = { draft ->
                                                aiBusy = true
                                                aiStatus = "正在连接模型服务…"
                                                lifecycleScope.launch {
                                                    val result = aiGateway.fetchModels(draft)
                                                    aiBusy = false
                                                    result.onSuccess { models ->
                                                        aiModels = models
                                                        aiConfig = draft.copy(baseUrl = AiConfig.normalizeBaseUrl(draft.baseUrl))
                                                        aiStatus = "已获取 ${models.size} 个模型，可以点选或手动填写。"
                                                    }.onFailure { error ->
                                                        aiStatus = error.message ?: "模型获取失败，请检查接口地址和 API Key。"
                                                    }
                                                }
                                            },
                                            onSaveAiConfig = { draft ->
                                                val normalized = draft.copy(baseUrl = AiConfig.normalizeBaseUrl(draft.baseUrl))
                                                aiBusy = true
                                                lifecycleScope.launch {
                                                    try {
                                                        prefs.saveAiConfig(normalized)
                                                        aiConfig = normalized.copy(credentialError = null)
                                                        aiStatus = "已安全保存，团团会记住这份配置。"
                                                    } catch (error: Exception) {
                                                        if (error is kotlinx.coroutines.CancellationException) throw error
                                                        aiStatus = if (error is IllegalArgumentException) AiConfig.HTTPS_ERROR else "保存失败，设备安全存储暂不可用，请重试；原配置已保留。"
                                                    } finally {
                                                        aiBusy = false
                                                    }
                                                }
                                            },
                                            onSaveRestDayConfig = { nextRest ->
                                                lifecycleScope.launch {
                                                    prefs.saveRestDayConfig(nextRest)
                                                    var updated = nextRest
                                                    if (updated.shouldCongratulateNow(respectQuietHours = false)) {
                                                        val today = updated.todayKey()
                                                        prefs.markRestDayCongratulated(today)
                                                        updated = updated.copy(lastCongratulatedDate = today)
                                                        restDayBannerText = updated.congratulationLine(name)
                                                    }
                                                    restDayConfig = updated
                                                }
                                            },
                                            onSaveWeatherCity = { nextCity ->
                                                if (nextCity.isBlank()) {
                                                    lifecycleScope.launch {
                                                        val empty = WeatherSnapshot()
                                                        prefs.saveWeatherSnapshot(empty)
                                                        weatherSnapshot = empty
                                                        weatherCity = ""
                                                        weatherStatusNote = "已关闭天气联动换图"
                                                        if (running) {
                                                            startOverlaySafely(
                                                                Intent(this@MainActivity, PetOverlayService::class.java)
                                                                    .setAction(PetOverlayService.ACTION_REFRESH_WEATHER)
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    weatherUpdating = true
                                                    weatherStatusNote = "正在查询「$nextCity」的天气…"
                                                    lifecycleScope.launch {
                                                        val result = withContext(Dispatchers.IO) {
                                                            WeatherService.fetchByCity(nextCity)
                                                        }
                                                        weatherUpdating = false
                                                        result.onSuccess { fresh ->
                                                            prefs.saveWeatherSnapshot(fresh)
                                                            weatherSnapshot = fresh
                                                            weatherCity = fresh.city
                                                            weatherStatusNote = "已更新：${fresh.badgeText()}"
                                                            feedback.play("success")
                                                            if (running) {
                                                                startOverlaySafely(
                                                                    Intent(this@MainActivity, PetOverlayService::class.java)
                                                                        .setAction(PetOverlayService.ACTION_REFRESH_WEATHER)
                                                                )
                                                            }
                                                        }.onFailure { err ->
                                                            weatherStatusNote = err.message ?: "暂时没查到天气，请检查网络或城市名"
                                                        }
                                                    }
                                                }
                                            }
                                        ) { updated ->
                                            schedule = updated
                                            showSettings = false
                                            lifecycleScope.launch {
                                                prefs.saveSchedule(updated)
                                                if (running) {
                                                    startOverlaySafely(
                                                        Intent(this@MainActivity, PetOverlayService::class.java)
                                                            .setAction(PetOverlayService.ACTION_RESCHEDULE_REMINDERS)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                    }
                }

                if (showChat) {
                    AiChatScreen(
                        config = aiConfig,
                        gateway = aiGateway,
                        localReply = { text ->
                            localSpeechEngine.chooseChat(text, petState, true)?.text
                                ?: "嗯嗯，团团在认真听。可以再多说一点点吗？"
                        },
                        userName = name,
                        petState = petState,
                        schedule = schedule,
                        weatherCity = weatherCity,
                        soundEnabled = soundEnabled,
                        hapticEnabled = hapticEnabled,
                        onDismiss = { showChat = false; openChatOnCreate = false; intent.removeExtra(EXTRA_OPEN_CHAT) }
                    )
                }

                if (showPanel) {
                    PetStatusPanel(
                        state = petState,
                        onFeed = {
                            lifecycleScope.launch {
                                val latest = prefs.readPetState()
                                val outcome = PetStateEngine.applyFeed(latest, PetFood.ONIGIRI)
                                petState = prefs.savePetStateWithIntimacyGain(outcome.nextState, outcome.intimacyGain)
                                prefs.recordFeedMemory()
                            }
                        },
                        onGame = { showPanel = false; showGame = true },
                        onDismiss = { showPanel = false }
                    )
                }

                if (showGame) {
                    CatchStarsScreen(
                        onFinished = { reward ->
                            lifecycleScope.launch {
                                val latest = prefs.readPetState()
                                val updatedBase = latest.copy(
                                    mood = (latest.mood + reward.moodDelta).coerceIn(PetStateEngine.MIN_MOOD, 100),
                                    lonely = (latest.lonely - 15).coerceAtLeast(0),
                                    lastInteractionAt = System.currentTimeMillis()
                                )
                                petState = prefs.savePetStateWithIntimacyGain(updatedBase, reward.intimacyDelta)
                                prefs.recordCatchStarsScore(reward.score)
                            }
                        },
                        onDismiss = { showGame = false }
                    )
                }

                if (showRpsGame) {
                    RockPaperScissorsScreen(
                        soundEnabled = soundEnabled,
                        onFinished = { reward ->
                            lifecycleScope.launch {
                                val latest = prefs.readPetState()
                                val updatedBase = latest.copy(
                                    mood = (latest.mood + reward.moodDelta).coerceIn(PetStateEngine.MIN_MOOD, 100),
                                    lonely = (latest.lonely - 12).coerceAtLeast(0),
                                    lastInteractionAt = System.currentTimeMillis()
                                )
                                petState = prefs.savePetStateWithIntimacyGain(updatedBase, reward.intimacyDelta)
                            }
                        },
                        onDismiss = { showRpsGame = false }
                    )
                }

                val currentLightDay = lightDayStatus
                if (showLightDay && currentLightDay != null) {
                    LightDayDialog(
                        status = currentLightDay,
                        userName = name,
                        onComplete = { _, choice ->
                            lifecycleScope.launch {
                                lightDayStore.markShown()
                                remainingLightDays = lightDayStore.readWeeklyStatus().remainingCount
                                val latest = prefs.readPetState()
                                val updatedBase = latest.copy(
                                    mood = (latest.mood + choice.moodBonus).coerceIn(PetStateEngine.MIN_MOOD, 100),
                                    energy = (latest.energy + choice.energyBonus).coerceIn(PetStateEngine.MIN_ENERGY, 100),
                                    lonely = (latest.lonely - choice.lonelyReduce).coerceAtLeast(0),
                                    lastInteractionAt = System.currentTimeMillis()
                                )
                                petState = prefs.savePetStateWithIntimacyGain(updatedBase, choice.intimacyGain)
                                prefs.recordLightDayMemory()
                            }
                        },
                        onDismiss = { showLightDay = false }
                    )
                }

                if (showMemoryBook) {
                    MemoryBookDialog(
                        stats = memoryStats,
                        petState = petState,
                        userName = name,
                        daysUntilBirthday = specialDayConfig.daysUntilBirthday(),
                        onDismiss = { showMemoryBook = false }
                    )
                }

                schoolNote?.let { note ->
                    AfterSchoolNoteDialog(note = note, userName = name, onDismiss = { schoolNote = null })
                }

                if (showWelcomeLetter) {
                    WelcomeLetterDialog(
                        userName = name,
                        onAccept = {
                            showWelcomeLetter = false
                            lifecycleScope.launch { prefs.markWelcomeLetterSeen() }
                        }
                    )
                }
            }
        }
    }

    @Composable
    private fun MoodMiniChip(text: String, bg: Color, contentColor: Color, onClick: () -> Unit) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(999.dp),
            color = bg,
            border = BorderStroke(1.dp, Color.White),
            shadowElevation = 2.dp
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }

    @Composable
    private fun GradientActionButton(
        text: String,
        enabled: Boolean,
        brush: Brush,
        modifier: Modifier = Modifier,
        onClick: () -> Unit
    ) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(18.dp))
                .background(if (enabled) brush else Brush.linearGradient(listOf(Color(0x80B0BCD8), Color(0x80B0BCD8))))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }

    @Composable
    private fun FeatureTile(
        icon: String,
        iconTint: Color,
        title: String,
        subtitle: String,
        brush: Brush,
        modifier: Modifier = Modifier,
        onClick: () -> Unit
    ) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color.White),
            shadowElevation = 5.dp
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(brush)
                    .padding(14.dp)
            ) {
                Text(
                    text = "›",
                    modifier = Modifier.align(Alignment.TopEnd),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkMuted
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xEBFFFFFF),
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(icon, fontSize = 18.sp, color = iconTint, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = InkMain
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSub,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun ScheduleCell(label: String, value: String, bg: Color, modifier: Modifier) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            color = bg,
            border = BorderStroke(1.dp, Color(0xE6FFFFFF))
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, color = InkSub, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(value, color = InkMain, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_GAME, false)) {
            openGameTrigger += 1
            intent.removeExtra(EXTRA_OPEN_GAME)
        } else if (intent.getBooleanExtra(EXTRA_OPEN_RPS_GAME, false)) {
            openRpsGameTrigger += 1
            intent.removeExtra(EXTRA_OPEN_RPS_GAME)
        } else if (intent.getBooleanExtra(EXTRA_OPEN_LIGHT_DAY, false)) {
            openLightDayTrigger += 1
            intent.removeExtra(EXTRA_OPEN_LIGHT_DAY)
        } else if (intent.getBooleanExtra(EXTRA_OPEN_CHAT, false)) {
            recreate()
        } else if (intent.getBooleanExtra(EXTRA_OPEN_PANEL, false)) {
            recreate()
        }
    }

    private fun startOverlaySafely(intent: Intent) {
        PetOverlayService.requestStart(this, intent).onFailure {
            android.widget.Toast.makeText(this, "启动未成功，请检查悬浮权限和后台限制后重试。", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (waitingForOverlayPermission && Settings.canDrawOverlays(this)) {
            waitingForOverlayPermission = false
            startOverlaySafely(Intent(this, PetOverlayService::class.java))
        }
    }

    override fun onDestroy() {
        feedback.release()
        super.onDestroy()
    }
}
