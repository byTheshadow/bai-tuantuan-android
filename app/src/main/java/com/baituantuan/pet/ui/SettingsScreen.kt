package com.baituantuan.pet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.baituantuan.pet.data.PetState
import com.baituantuan.pet.data.UserSchedule
import com.baituantuan.pet.data.UserMood

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun SettingsScreen(schedule: UserSchedule, userMood: UserMood = UserMood.UNKNOWN, onSave: (UserSchedule) -> Unit, onMoodSave: (UserMood) -> Unit = {}) {
    var current by remember(schedule) { mutableStateOf(schedule) }
    var sheet by remember { mutableStateOf<String?>(null) }
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xCFFFFFFF))) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("团团的陪伴计划", style = MaterialTheme.typography.titleLarge, color = Color(0xFF2E3A6B))
            Text("点开一项，团团会把细节收进小抽屉里。", color = Color(0xFF6B7399))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PlanTile(Modifier.weight(1f), "🌤", "作息", "${current.wakeUpTime} 起 · ${current.expectedSleepTime} 睡") { sheet = "sleep" }
                PlanTile(Modifier.weight(1f), "🍚", "吃饭", "${current.lunchTime} · ${current.dinnerStart}") { sheet = "meals" }
                PlanTile(Modifier.weight(1f), "🤫", "安静", "02:00–07:00") { sheet = "quiet" }
            }
            Text(if (current.breakfastReminderEnabled) "🥐 早餐提醒：${current.breakfastReminderTime ?: "08:00"}" else "🥐 早餐：团团自己吃，不打扰你", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7399))
            Text("今天的你感觉怎么样？", style = MaterialTheme.typography.titleMedium, color = Color(0xFF2E3A6B))
            Text("只在你主动选择后记录，团团不会擅自替你下结论。", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7399))
            MoodChoices(userMood, onMoodSave)
        }
    }
    if (sheet != null) {
        ModalBottomSheet(onDismissRequest = { sheet = null }, containerColor = Color(0xFFF8F5FF), shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (sheet == "sleep") "🌤 作息时间" else if (sheet == "meals") "🍚 吃饭时间" else "🤫 安静时间", style = MaterialTheme.typography.titleLarge, color = Color(0xFF2E3A6B))
                Text(if (sheet == "sleep") "团团跟着你一起起床、睡觉。" else if (sheet == "meals") "团团会按这个时间陪你吃饭。" else "团团会安静守着你，但仍回应主动操作。", color = Color(0xFF6B7399))
                when (sheet) {
                    "sleep" -> { ScheduleEditor("🌤 起床", current.wakeUpTime) { current = current.copy(wakeUpTime = it) }; ScheduleEditor("🌙 睡觉", current.expectedSleepTime) { current = current.copy(expectedSleepTime = it) } }
                    "meals" -> { ScheduleEditor("🍚 午饭", current.lunchTime) { current = current.copy(lunchTime = it) }; ScheduleEditor("🍱 晚饭开始", current.dinnerStart) { current = current.copy(dinnerStart = it) }; ScheduleEditor("🍱 晚饭结束", current.dinnerEnd) { current = current.copy(dinnerEnd = it) }; Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) { Text("🥐 早餐提醒\n团团自己吃，不打扰你"); Switch(checked = current.breakfastReminderEnabled, onCheckedChange = { current = current.copy(breakfastReminderEnabled = it, breakfastReminderTime = if (it) (current.breakfastReminderTime ?: "08:00") else null) }) }; if (current.breakfastReminderEnabled) ScheduleEditor("🥐 早餐时间", current.breakfastReminderTime ?: "08:00") { current = current.copy(breakfastReminderTime = it) } }
                    "quiet" -> Text("02:00–07:00", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF9F8BE8))
                }
                Button(onClick = { onSave(current); sheet = null }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) { Text("保存") }
            }
        }
    }
}

@Composable
private fun MoodChoices(selected: UserMood, onSelected: (UserMood) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            UserMood.GOOD to "开心", UserMood.OKAY to "还好", UserMood.CALM to "平静", UserMood.TIRED to "疲惫",
            UserMood.LOW to "低落", UserMood.OVERWHELMED to "压力大", UserMood.ANXIOUS to "焦虑", UserMood.SAD to "难过"
        ).chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (mood, label) ->
                    FilterChip(selected = selected == mood, onClick = { onSelected(mood) }, label = { Text(label) }, modifier = Modifier.weight(1f))
                }
            }
        }
        TextButton(onClick = { onSelected(UserMood.UNKNOWN) }) { Text("暂不记录") }
    }
}

@Composable
private fun PlanTile(modifier: Modifier, icon: String, title: String, detail: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xCCFFFFFF))) {
        Column(Modifier.padding(12.dp)) { Text(icon, style = MaterialTheme.typography.titleLarge); Text(title, color = Color(0xFF2E3A6B)); Text(detail, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7399), maxLines = 1) }
    }
}

@Composable
private fun ScheduleEditor(label: String, value: String, onValueChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().background(Color(0xFFEDE4FF), RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 6.dp)) {
        Text(label, modifier = Modifier.weight(1f))
        OutlinedTextField(value, onValueChange, modifier = Modifier.width(92.dp), singleLine = true, shape = RoundedCornerShape(14.dp), textStyle = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun PetStatusPanel(state: PetState, onFeed: () -> Unit, onGame: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFFF8F5FF), shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(58.dp).background(Color(0xFFE3F3FF), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) { Text("🤍", style = MaterialTheme.typography.headlineSmall) }
                Column(Modifier.weight(1f)) { Text("白团团的状态", style = MaterialTheme.typography.titleLarge, color = Color(0xFF2E3A6B)); Text("长按的时候，团团会安静靠过来", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7399)) }
            }
            Text(when { state.mood >= 80 -> "今天感觉软乎乎的 (｡･ω･｡)"; state.mood < 40 -> "团团有一点安静，想靠近你"; else -> "团团正在舒服地陪着你" }, color = Color(0xFF2E3A6B))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { MiniRing("😊", "心情", state.mood); MiniRing("⚡", "精力", state.energy); MiniRing("🤍", "想你", state.lonely); MiniRing("💗", "亲密", state.intimacy); MiniRing("🍙", "饱腹", state.fullness) }
            Text("当前状态：${activityFor(state)}", color = Color(0xFF6B7399))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) { Button(onClick = onFeed, modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp)) { Text("🍙  喂团团") }; OutlinedButton(onClick = onGame, modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp)) { Text("⭐  接住星星") } }
        }
    }
}

@Composable
private fun MiniRing(emoji: String, label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(progress = value.coerceIn(0, 100) / 100f, modifier = Modifier.size(50.dp), strokeWidth = 5.dp, color = Color(0xFF9F8BE8), trackColor = Color(0xFFE5E2F4)); Text(emoji) }
        Text("$value", style = MaterialTheme.typography.labelMedium, color = Color(0xFF2E3A6B)); Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7399))
    }
}

@Composable private fun StatBar(label: String, value: Int, note: String) {
    Column { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(label); Text("$value / 100", color = Color(0xFF6B7399)) }; LinearProgressIndicator(progress = value.coerceIn(0, 100) / 100f, modifier = Modifier.fillMaxWidth().height(8.dp), color = Color(0xFF9F8BE8), trackColor = Color(0xFFE3E8F7)); Text(note, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7399)) }
}

private fun activityFor(state: PetState) = when { state.energy < 30 -> "睡觉前的小困倦"; state.fullness < 30 -> "肚肚空空"; state.mood > 80 -> "轻松地画画"; else -> "上学 / 写代码" }
