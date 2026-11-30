package com.baituantuan.pet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.baituantuan.pet.data.UserSchedule

@Composable
fun SettingsScreen(schedule: UserSchedule = UserSchedule()) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text("基础设置")
        Text("用户起床：${schedule.wakeUpTime} · 午饭：${schedule.lunchTime}")
        Text("晚饭：${schedule.dinnerStart}–${schedule.dinnerEnd} · 睡觉：${schedule.expectedSleepTime}")
        Text("安静时间：${schedule.quietHours.start}–${schedule.quietHours.end}")
    }
}
