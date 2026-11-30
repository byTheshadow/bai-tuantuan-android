package com.baituantuan.pet.ui

import androidx.compose.foundation.background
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

@Composable
fun SettingsScreen(schedule: UserSchedule, onSave: (UserSchedule) -> Unit) {
    var current by remember(schedule) { mutableStateOf(schedule) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xCCFFFFFF))
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(20.dp)) {
            Text("团团的陪伴计划", style = MaterialTheme.typography.titleLarge, color = Color(0xFF2E3A6B))
            Text("团团拿着小本子，记下今天要陪你的时刻。", color = Color(0xFF6B7399))
            ScheduleEditor("🌤  起床", current.wakeUpTime) { current = current.copy(wakeUpTime = it) }
            ScheduleEditor("🍚  午饭", current.lunchTime) { current = current.copy(lunchTime = it) }
            ScheduleEditor("🍱  晚饭开始", current.dinnerStart) { current = current.copy(dinnerStart = it) }
            ScheduleEditor("🍱  晚饭结束", current.dinnerEnd) { current = current.copy(dinnerEnd = it) }
            ScheduleEditor("🌙  睡觉", current.expectedSleepTime) { current = current.copy(expectedSleepTime = it) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) { Text("🥐  早餐提醒"); Text("团团自己吃，不打扰你", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7399)) }
                Switch(checked = current.breakfastReminderEnabled, onCheckedChange = { current = current.copy(breakfastReminderEnabled = it, breakfastReminderTime = if (it) (current.breakfastReminderTime ?: "08:00") else null) })
            }
            if (current.breakfastReminderEnabled) ScheduleEditor("🥐  早餐时间", current.breakfastReminderTime ?: "08:00") { current = current.copy(breakfastReminderTime = it) }
            Text("🤫  安静时间  02:00–07:00", color = Color(0xFF6B7399))
            Text("团团会安静守着你；你主动点它或要求提醒时，团团还是会回应。", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7399))
            Button(onClick = { onSave(current) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) { Text("保存陪伴计划") }
        }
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
fun PetStatusPanel(state: PetState, onFeed: () -> Unit, onGame: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, confirmButton = {}, containerColor = Color(0xF7F7FBFF), shape = RoundedCornerShape(30.dp), title = { Column { Text("白团团的状态"); Text("长按打开的陪伴面板", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7399)) } }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(when { state.mood >= 80 -> "(｡･ω･｡) 今天感觉软乎乎的"; state.mood < 40 -> "团团有一点安静，想靠近你"; else -> "团团正在舒服地陪着你" })
            StatBar("心情", state.mood, "还能陪你一会儿")
            StatBar("精力", state.energy, if (state.energy < 35) "团团有点困啦" else "还能继续上学/画画/写代码")
            StatBar("孤单", state.lonely, if (state.lonely > 60) "想你了" else "身边有你就很好")
            StatBar("亲密度", state.intimacy, "我们正在慢慢熟悉")
            StatBar("饱腹度", state.fullness, if (state.fullness < 30) "团团想吃点东西" else "肚肚暖暖的")
            Text("当前状态：${activityFor(state)}", color = Color(0xFF6B7399))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) { Button(onClick = onFeed, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) { Text("喂团团") }; OutlinedButton(onClick = onGame, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) { Text("接住星星") } }
        }
    })
}

@Composable private fun StatBar(label: String, value: Int, note: String) {
    Column { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(label); Text("$value / 100", color = Color(0xFF6B7399)) }; LinearProgressIndicator(progress = value.coerceIn(0, 100) / 100f, modifier = Modifier.fillMaxWidth().height(8.dp), color = Color(0xFF9F8BE8), trackColor = Color(0xFFE3E8F7)); Text(note, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7399)) }
}

private fun activityFor(state: PetState) = when { state.energy < 30 -> "睡觉前的小困倦"; state.fullness < 30 -> "肚肚空空"; state.mood > 80 -> "轻松地画画"; else -> "上学 / 写代码" }
