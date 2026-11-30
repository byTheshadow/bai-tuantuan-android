package com.baituantuan.pet.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

data class CatchStarsSession(val score: Int = 0, val remainingSeconds: Int = 30, val isRunning: Boolean = false)
interface CatchStarsGame { fun start(): CatchStarsSession; fun catchStar(): CatchStarsSession; fun stop(): CatchStarsSession }

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun CatchStarsScreen(onFinished: (Int) -> Unit, onDismiss: () -> Unit) {
    var score by remember { mutableStateOf(0) }
    var seconds by remember { mutableStateOf(30) }
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(running) {
        if (running) while (seconds > 0) { delay(1000); seconds -= 1 }
        if (running && seconds == 0) { running = false; onFinished((score / 2).coerceIn(1, 8)) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFFF8F5FF), shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
            Text("⭐  接住星星", style = MaterialTheme.typography.titleLarge)
            Text(if (running) "星星正在掉下来，快接住它们！" else "和团团玩一局 30 秒的小游戏吧。", color = Color(0xFF6B7399))
            Box(Modifier.fillMaxWidth().height(150.dp).background(Color(0xFFEAF5FF), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) { Text(if (running) "✦   ✧   ★\n\n✧   ✦   ✩" else "准备好了吗？", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF9F8BE8)) }
            Text("得分：$score    剩余：${seconds}s")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { if (!running) { score = 0; seconds = 30; running = true } else score += 1 }, shape = RoundedCornerShape(16.dp)) { Text(if (running) "接住 ✦" else "开始游戏") }
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(16.dp)) { Text("退出") }
            }
        }
    }
}
