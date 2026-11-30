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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.baituantuan.pet.data.AppPreferences
import com.baituantuan.pet.overlay.PetOverlayService
import com.baituantuan.pet.ui.SettingsScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val prefs by lazy { AppPreferences(applicationContext) }
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { BaiTuantuanApp() } }
    @Composable private fun BaiTuantuanApp() {
        var name by remember { mutableStateOf<String?>(null) }
        var nameInput by remember { mutableStateOf("") }
        var running by remember { mutableStateOf(false) }
        var showSettings by remember { mutableStateOf(false) }
        val notificationPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            if (Settings.canDrawOverlays(this@MainActivity)) {
                startForegroundService(Intent(this@MainActivity, PetOverlayService::class.java))
                running = true
            }
        }
        LaunchedEffect(Unit) { name = prefs.readUserName() }
        MaterialTheme { Surface(Modifier.fillMaxSize()) { Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("白团团", style = MaterialTheme.typography.headlineLarge)
            Text(if (name == null) "第一次见面，应该怎么称呼你？" else "你好，${name}。")
            if (name == null) { OutlinedTextField(nameInput, { nameInput = it }, label = { Text("你的称呼") }); Button(enabled = nameInput.isNotBlank(), onClick = { lifecycleScope.launch { prefs.saveUserName(nameInput); name = nameInput } }) { Text("保存称呼") } }
            HorizontalDivider()
            Text("悬浮陪伴", style = MaterialTheme.typography.titleLarge)
            Button(onClick = {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    startForegroundService(Intent(this@MainActivity, PetOverlayService::class.java))
                    running = true
                }
            }) { Text(if (running) "白团团运行中" else "开启悬浮窗") }
            OutlinedButton(onClick = { stopService(Intent(this@MainActivity, PetOverlayService::class.java)); running = false }) { Text("停止悬浮窗") }
            TextButton(onClick = { showSettings = !showSettings }) { Text(if (showSettings) "收起基础设置" else "打开基础设置") }
            if (showSettings) SettingsScreen()
        } } }
    }
}
