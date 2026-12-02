package com.baituantuan.pet

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.lifecycleScope
import com.baituantuan.pet.data.AppPreferences
import com.baituantuan.pet.data.LightDayStore
import com.baituantuan.pet.data.LightDayWeeklyStatus
import com.baituantuan.pet.data.PetFood
import com.baituantuan.pet.data.PetState
import com.baituantuan.pet.data.PetStateEngine
import com.baituantuan.pet.data.UserSchedule
import com.baituantuan.pet.overlay.PetOverlayService
import com.baituantuan.pet.ui.LightDayDialog
import com.baituantuan.pet.ui.SettingsScreen
import com.baituantuan.pet.ui.PetStatusPanel
import com.baituantuan.pet.game.CatchStarsScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_PANEL = "open_pet_panel"
        const val EXTRA_OPEN_GAME = "open_catch_stars_game"
        const val EXTRA_OPEN_LIGHT_DAY = "open_light_day"
    }
    private val prefs by lazy { AppPreferences(applicationContext) }
    private val lightDayStore by lazy { LightDayStore(applicationContext) }
    private var waitingForOverlayPermission = false
    private var openGameTrigger by mutableIntStateOf(0)
    private var openLightDayTrigger by mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra(EXTRA_OPEN_GAME, false)) {
            openGameTrigger += 1
            intent.removeExtra(EXTRA_OPEN_GAME)
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_LIGHT_DAY, false)) {
            openLightDayTrigger += 1
            intent.removeExtra(EXTRA_OPEN_LIGHT_DAY)
        }
        setContent { BaiTuantuanApp() }
    }
    @Composable private fun BaiTuantuanApp() {
        var name by remember { mutableStateOf<String?>(null) }
        var nameInput by remember { mutableStateOf("") }
        var running by remember { mutableStateOf(false) }
        var showSettings by remember { mutableStateOf(false) }
        var schedule by remember { mutableStateOf(UserSchedule()) }
        var petState by remember { mutableStateOf(PetState()) }
        var showPanel by remember { mutableStateOf(intent.getBooleanExtra(EXTRA_OPEN_PANEL, false)) }
        var showGame by remember { mutableStateOf(intent.getBooleanExtra(EXTRA_OPEN_GAME, false)) }
        var showLightDay by remember { mutableStateOf(false) }
        var lightDayStatus by remember { mutableStateOf<LightDayWeeklyStatus?>(null) }
        LaunchedEffect(openGameTrigger) {
            if (openGameTrigger > 0) {
                petState = prefs.readPetState()
                showGame = true
            }
        }
        LaunchedEffect(openLightDayTrigger) {
            if (openLightDayTrigger > 0) {
                petState = prefs.readPetState()
                lightDayStatus = lightDayStore.readWeeklyStatus()
                showLightDay = true
            }
        }
        val notificationPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            if (Settings.canDrawOverlays(this@MainActivity)) {
                startForegroundService(Intent(this@MainActivity, PetOverlayService::class.java))
                running = true
            }
        }
        LaunchedEffect(Unit) { name = prefs.readUserName(); schedule = prefs.readSchedule(); petState = prefs.readPetState() }
        MaterialTheme { Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFF7FCFF), Color(0xFFE4F2FF), Color(0xFFECE5FF), Color(0xFFFCEAF3))))) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(color = Color(0xB8FFFFFF), shape = RoundedCornerShape(999.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White)) { Text("白团团 · Kobiton 002", Modifier.padding(horizontal = 13.dp, vertical = 7.dp), style = MaterialTheme.typography.labelSmall, color = Color(0xFF7C8CC4)) }
                        Text("今天也陪着你", Modifier.padding(top = 11.dp), style = MaterialTheme.typography.headlineMedium, color = Color(0xFF2E3A6B))
                        Text("拖动、轻点，或者长按团团试试看", color = Color(0xFF6B7399), style = MaterialTheme.typography.bodySmall)
                    }
                    Box(Modifier.fillMaxWidth().height(290.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(220.dp).background(Brush.radialGradient(listOf(Color(0xF9FFFFFF), Color(0x8ABFE9F7), Color.Transparent)), RoundedCornerShape(999.dp)))
                        Image(painterResource(R.drawable.pet_standing_default), "白团团", modifier = Modifier.size(210.dp), contentScale = ContentScale.Fit)
                        Surface(Modifier.align(Alignment.TopCenter).padding(top = 8.dp).widthIn(min = 190.dp, max = 280.dp), color = Color(0xEFFFFFFF), shape = RoundedCornerShape(20.dp), shadowElevation = 7.dp, border = androidx.compose.foundation.BorderStroke(1.dp, Color.White)) {
                            Text(if (name == null) "团团在这里呢，等你来摸摸。" else "${name}，团团在这里呢。", Modifier.padding(horizontal = 16.dp, vertical = 14.dp), style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp), color = Color(0xFF2E3A6B), softWrap = true, maxLines = 3)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SchedulePill("🌤 起床", schedule.wakeUpTime, Modifier.weight(1f))
                        SchedulePill("🌙 睡觉", schedule.expectedSleepTime, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SchedulePill("🍚 午饭", schedule.lunchTime, Modifier.weight(1f))
                        SchedulePill("🍱 晚饭", schedule.dinnerStart, Modifier.weight(1f))
                    }
                    SchedulePill("🤫 安静时间", "02:00–07:00", Modifier.fillMaxWidth())
                    if (name == null) {
                        Surface(Modifier.fillMaxWidth(), color = Color(0xCFFFFFFF), shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("第一次见面，应该怎么称呼你？", style = MaterialTheme.typography.titleMedium, color = Color(0xFF2E3A6B))
                                OutlinedTextField(nameInput, { nameInput = it }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), label = { Text("你的称呼") }, singleLine = true)
                                Button(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), enabled = nameInput.isNotBlank(), onClick = { lifecycleScope.launch { prefs.saveUserName(nameInput); name = nameInput } }) { Text("和团团见面") }
                            }
                        }
                    }
                    Surface(Modifier.fillMaxWidth(), color = Color(0xB8FFFFFF), shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text("悬浮陪伴", style = MaterialTheme.typography.titleMedium, color = Color(0xFF2E3A6B))
                            Text("让团团在其他应用上方陪着你。长按它会在旁边展开状态气泡。", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7399))
            Button(onClick = {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    waitingForOverlayPermission = true
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    startForegroundService(Intent(this@MainActivity, PetOverlayService::class.java))
                    running = true
                }
            }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Text(if (running) "白团团运行中" else "开启悬浮窗") }
            OutlinedButton(onClick = { stopService(Intent(this@MainActivity, PetOverlayService::class.java)); running = false }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Text("停止悬浮窗") }
                        }
                    }
                    Button(
                        onClick = { showGame = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6C63C9))
                    ) { Text("★  和团团玩：接住星星") }
                    Button(
                        onClick = {
                            lifecycleScope.launch {
                                lightDayStatus = lightDayStore.readWeeklyStatus()
                                showLightDay = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5AA6F2))
                    ) { Text("☁  查看今天的轻松日") }
                    Button(onClick = { showSettings = !showSettings }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Text(if (showSettings) "收起团团的小设置" else "打开团团的小设置") }
                    if (showSettings) SettingsScreen(schedule) { updated -> schedule = updated; lifecycleScope.launch { prefs.saveSchedule(updated); if (running) startForegroundService(Intent(this@MainActivity, PetOverlayService::class.java).setAction(PetOverlayService.ACTION_RESCHEDULE_REMINDERS)) } }
                }
            }
            if (showPanel) PetStatusPanel(petState, onFeed = {
                lifecycleScope.launch {
                    val latest = prefs.readPetState()
                    val outcome = PetStateEngine.applyFeed(latest, PetFood.ONIGIRI)
                    petState = prefs.savePetStateWithIntimacyGain(outcome.nextState, outcome.intimacyGain)
                }
            }, onGame = { showPanel = false; showGame = true }, onDismiss = { showPanel = false })
            if (showGame) CatchStarsScreen(onFinished = { reward ->
                lifecycleScope.launch {
                    val latest = prefs.readPetState()
                    val updatedBase = latest.copy(
                        mood = (latest.mood + reward.moodDelta).coerceIn(PetStateEngine.MIN_MOOD, 100),
                        lonely = (latest.lonely - 15).coerceAtLeast(0),
                        lastInteractionAt = System.currentTimeMillis()
                    )
                    petState = prefs.savePetStateWithIntimacyGain(updatedBase, reward.intimacyDelta)
                }
            }, onDismiss = { showGame = false })
            val currentLightDay = lightDayStatus
            if (showLightDay && currentLightDay != null) {
                LightDayDialog(
                    status = currentLightDay,
                    userName = name,
                    onComplete = { _, choice ->
                        lifecycleScope.launch {
                            lightDayStore.markShown()
                            val latest = prefs.readPetState()
                            val updatedBase = latest.copy(
                                mood = (latest.mood + choice.moodBonus).coerceIn(PetStateEngine.MIN_MOOD, 100),
                                energy = (latest.energy + choice.energyBonus).coerceIn(PetStateEngine.MIN_ENERGY, 100),
                                lonely = (latest.lonely - choice.lonelyReduce).coerceAtLeast(0),
                                lastInteractionAt = System.currentTimeMillis()
                            )
                            petState = prefs.savePetStateWithIntimacyGain(updatedBase, choice.intimacyGain)
                        }
                    },
                    onDismiss = { showLightDay = false }
                )
            }
        } }
    }

    @Composable private fun SchedulePill(label: String, value: String, modifier: Modifier) {
        Surface(modifier, color = Color(0xB8FFFFFF), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White)) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(label, color = Color(0xFF6B7399), style = MaterialTheme.typography.bodySmall); Text(value, color = Color(0xFF7F77BD), style = MaterialTheme.typography.labelMedium) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_GAME, false)) {
            openGameTrigger += 1
            intent.removeExtra(EXTRA_OPEN_GAME)
        } else if (intent.getBooleanExtra(EXTRA_OPEN_LIGHT_DAY, false)) {
            openLightDayTrigger += 1
            intent.removeExtra(EXTRA_OPEN_LIGHT_DAY)
        } else if (intent.getBooleanExtra(EXTRA_OPEN_PANEL, false)) {
            recreate()
        }
    }
    override fun onResume() {
        super.onResume()
        if (waitingForOverlayPermission && Settings.canDrawOverlays(this)) {
            waitingForOverlayPermission = false
            startForegroundService(Intent(this, PetOverlayService::class.java))
        }
    }
}
