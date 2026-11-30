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
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.lifecycleScope
import com.baituantuan.pet.data.AppPreferences
import com.baituantuan.pet.data.PetState
import com.baituantuan.pet.data.UserSchedule
import com.baituantuan.pet.overlay.PetOverlayService
import com.baituantuan.pet.ui.SettingsScreen
import com.baituantuan.pet.ui.PetStatusPanel
import com.baituantuan.pet.game.CatchStarsScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object { const val EXTRA_OPEN_PANEL = "open_pet_panel" }
    private val prefs by lazy { AppPreferences(applicationContext) }
    private var waitingForOverlayPermission = false
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { BaiTuantuanApp() } }
    @Composable private fun BaiTuantuanApp() {
        var name by remember { mutableStateOf<String?>(null) }
        var nameInput by remember { mutableStateOf("") }
        var running by remember { mutableStateOf(false) }
        var showSettings by remember { mutableStateOf(false) }
        var schedule by remember { mutableStateOf(UserSchedule()) }
        var petState by remember { mutableStateOf(PetState()) }
        var showPanel by remember { mutableStateOf(intent.getBooleanExtra(EXTRA_OPEN_PANEL, false)) }
        var showGame by remember { mutableStateOf(false) }
        val notificationPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            if (Settings.canDrawOverlays(this@MainActivity)) {
                startForegroundService(Intent(this@MainActivity, PetOverlayService::class.java))
                running = true
            }
        }
        LaunchedEffect(Unit) { name = prefs.readUserName(); schedule = prefs.readSchedule(); petState = prefs.readPetState() }
        MaterialTheme { Surface(Modifier.fillMaxSize(), color = Color(0xFFEAF5FF)) { Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.fillMaxWidth().background(Color(0xFFF2EDFF), RoundedCornerShape(28.dp)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("白团团", style = MaterialTheme.typography.headlineLarge, color = Color(0xFF2E3A6B))
                Text("一只住在你手机里的小伙伴", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF6B7399))
            }
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(210.dp).background(Color(0xBFFFFFFF), RoundedCornerShape(105.dp)))
                Image(painterResource(R.drawable.pet_standing_default), "白团团", modifier = Modifier.size(190.dp), contentScale = ContentScale.Fit)
            }
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xCCFFFFFF)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (name == null) "第一次见面，应该怎么称呼你？" else "你好，${name}。", style = MaterialTheme.typography.titleLarge)
                    Text(if (name == null) "告诉团团一个喜欢的称呼吧。" else "团团会记住这个称呼。", style = MaterialTheme.typography.bodyMedium)
                    if (name == null) { OutlinedTextField(nameInput, { nameInput = it }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), label = { Text("你的称呼") }); Button(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), enabled = nameInput.isNotBlank(), onClick = { lifecycleScope.launch { prefs.saveUserName(nameInput); name = nameInput } }) { Text("和团团见面") } }
                }
            }
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xCCFFFFFF)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("悬浮陪伴", style = MaterialTheme.typography.titleLarge)
                    Text("让白团团陪在其他应用上方。", style = MaterialTheme.typography.bodyMedium)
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
            TextButton(onClick = { showSettings = !showSettings }) { Text(if (showSettings) "收起基础设置" else "打开基础设置") }
            if (showSettings) SettingsScreen(schedule) { updated -> schedule = updated; lifecycleScope.launch { prefs.saveSchedule(updated) } }
            if (showPanel) PetStatusPanel(petState, onFeed = {
                petState = petState.copy(fullness = (petState.fullness + 25).coerceAtMost(100), mood = (petState.mood + 4).coerceAtMost(100), energy = (petState.energy + 3).coerceAtMost(100), intimacy = (petState.intimacy + 1).coerceAtMost(100), lastInteractionAt = System.currentTimeMillis())
                lifecycleScope.launch { prefs.savePetState(petState) }
            }, onGame = { showPanel = false; showGame = true }, onDismiss = { showPanel = false })
            if (showGame) CatchStarsScreen(onFinished = { delta -> petState = petState.copy(mood = (petState.mood + delta).coerceIn(0, 100), intimacy = (petState.intimacy + 1).coerceAtMost(100)); lifecycleScope.launch { prefs.savePetState(petState) }; showGame = false }, onDismiss = { showGame = false })
        } } }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); if (intent.getBooleanExtra(EXTRA_OPEN_PANEL, false)) { setIntent(intent); recreate() } }
    override fun onResume() {
        super.onResume()
        if (waitingForOverlayPermission && Settings.canDrawOverlays(this)) {
            waitingForOverlayPermission = false
            startForegroundService(Intent(this, PetOverlayService::class.java))
        }
    }
}
