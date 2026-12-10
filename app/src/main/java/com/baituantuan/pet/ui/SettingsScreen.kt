package com.baituantuan.pet.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baituantuan.pet.data.AiConfig
import com.baituantuan.pet.data.PetState
import com.baituantuan.pet.data.RestDayConfig
import com.baituantuan.pet.data.SpecialDayConfig
import com.baituantuan.pet.data.UserSchedule

private val SettingsInk = Color(0xFF2E3A6B)
private val SettingsSub = Color(0xFF6E7B9F)
private val SettingsSky = Color(0xFF5AA6F2)
private val SettingsPink = Color(0xFFF2729F)
private val SettingsViolet = Color(0xFF7C73D6)

@Composable
fun SettingsScreen(
    schedule: UserSchedule,
    weatherCity: String = "",
    weatherSummary: String = "",
    weatherUpdating: Boolean = false,
    onSaveWeatherCity: (String) -> Unit = {},
    restDayConfig: RestDayConfig = RestDayConfig(),
    onSaveRestDayConfig: (RestDayConfig) -> Unit = {},
    specialDayConfig: SpecialDayConfig = SpecialDayConfig(),
    onSaveBirthday: (String) -> Unit = {},
    soundEnabled: Boolean = true,
    onToggleSound: (Boolean) -> Unit = {},
    hapticEnabled: Boolean = true,
    onToggleHaptic: (Boolean) -> Unit = {},
    aiConfig: AiConfig = AiConfig(),
    aiModels: List<String> = emptyList(),
    aiBusy: Boolean = false,
    aiStatus: String = "",
    onFetchAiModels: (AiConfig) -> Unit = {},
    onSaveAiConfig: (AiConfig) -> Unit = {},
    onSave: (UserSchedule) -> Unit
) {
    var current by remember(schedule) { mutableStateOf(schedule) }
    var cityInput by remember(weatherCity) { mutableStateOf(weatherCity) }
    var weeklyRestDays by remember(restDayConfig) { mutableStateOf(restDayConfig.weeklyDays) }
    var customRestDates by remember(restDayConfig) { mutableStateOf(restDayConfig.customDatesRaw) }
    var birthdayInput by remember(specialDayConfig) { mutableStateOf(specialDayConfig.birthdayMd) }
    var aiName by remember(aiConfig) { mutableStateOf(aiConfig.userName) }
    var aiUrl by remember(aiConfig) { mutableStateOf(aiConfig.baseUrl) }
    var aiKey by remember(aiConfig) { mutableStateOf(aiConfig.apiKey) }
    var aiModel by remember(aiConfig) { mutableStateOf(aiConfig.model) }
    var aiPreferences by remember(aiConfig) { mutableStateOf(aiConfig.userPreferences) }
    var modelMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFFF7F1FF),
            border = BorderStroke(1.dp, Color(0x557C73D6)),
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(15.dp), color = Color(0xFFE9DEFF), modifier = Modifier.size(42.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text("✦", fontSize = 22.sp, color = SettingsViolet) }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("AI 对话设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = SettingsInk)
                        Text("让团团在本地语料之外，也能听懂你的话", style = MaterialTheme.typography.labelSmall, color = SettingsSub)
                    }
                    Surface(shape = RoundedCornerShape(999.dp), color = if (aiConfig.isReady) Color(0xFFD8F5EA) else Color(0xFFFFE6EF)) {
                        Text(if (aiConfig.isReady) "已连接" else "待配置", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (aiConfig.isReady) Color(0xFF267C63) else Color(0xFFB84D78))
                    }
                }
                Text("未配置完成时，团团仍会使用本地陪伴语料。", style = MaterialTheme.typography.bodySmall, color = SettingsSub)
                OutlinedTextField(value = aiName, onValueChange = { aiName = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("怎么称呼你") }, placeholder = { Text("例如：小明") }, shape = RoundedCornerShape(15.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SettingsViolet, unfocusedBorderColor = Color(0x407C73D6), focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
                OutlinedTextField(value = aiUrl, onValueChange = { aiUrl = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("OpenAI 兼容接口") }, placeholder = { Text("https://example.com/v1") }, supportingText = { Text("仅支持 HTTPS；末尾的 /models 或 /chat/completions 会自动整理") }, shape = RoundedCornerShape(15.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SettingsViolet, unfocusedBorderColor = Color(0x407C73D6), focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
                OutlinedTextField(value = aiKey, onValueChange = { aiKey = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("API Key") }, placeholder = { Text("加密保存在这台设备，留空保存可清除") }, visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(15.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SettingsViolet, unfocusedBorderColor = Color(0x407C73D6), focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
                Box {
                    OutlinedTextField(value = aiModel, onValueChange = { aiModel = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("模型名称") }, placeholder = { Text("例如：gpt-4o-mini") }, trailingIcon = { TextButton(onClick = { modelMenuOpen = true }, enabled = aiModels.isNotEmpty()) { Text("选择") } }, shape = RoundedCornerShape(15.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SettingsViolet, unfocusedBorderColor = Color(0x407C73D6), focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
                    DropdownMenu(expanded = modelMenuOpen, onDismissRequest = { modelMenuOpen = false }) {
                        aiModels.forEach { model -> DropdownMenuItem(text = { Text(model) }, onClick = { aiModel = model; modelMenuOpen = false }) }
                    }
                }
                OutlinedTextField(value = aiPreferences, onValueChange = { aiPreferences = it }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4, label = { Text("你的偏好与相处习惯") }, placeholder = { Text("例如：喜欢被叫小名、工作日少打扰、喜欢简短回应") }, supportingText = { Text("会作为长期记忆提示带给团团，不会发送 API Key") }, shape = RoundedCornerShape(15.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SettingsViolet, unfocusedBorderColor = Color(0x407C73D6), focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
                if (aiStatus.isNotBlank()) Text(aiStatus, style = MaterialTheme.typography.labelSmall, color = if (aiStatus.startsWith("已") || aiStatus.startsWith("成功")) Color(0xFF267C63) else Color(0xFFB84D78))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onFetchAiModels(AiConfig(userName = aiName, baseUrl = aiUrl, apiKey = aiKey, model = aiModel, userPreferences = aiPreferences)) }, enabled = !aiBusy, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, SettingsViolet)) { Text(if (aiBusy) "连接中…" else "获取模型") }
                    Button(onClick = { onSaveAiConfig(AiConfig(userName = aiName, baseUrl = aiUrl, apiKey = aiKey, model = aiModel, userPreferences = aiPreferences)) }, enabled = !aiBusy, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = SettingsViolet)) { Text("保存设置") }
                }
            }
        }

        // 天气联动城市设置（方案 A：不申请定位权限）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFEFF7FF),
            border = BorderStroke(1.dp, Color(0x455AA6F2))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "🌤  天气联动城市（免定位权限）",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SettingsInk
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = cityInput,
                        onValueChange = { cityInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("如：北京、上海、杭州", color = SettingsSub) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = SettingsInk,
                            fontWeight = FontWeight.SemiBold
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SettingsSky,
                            unfocusedBorderColor = Color(0x405AA6F2),
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (weatherUpdating) Color(0xFFA8C6EC) else SettingsSky)
                            .clickable(enabled = !weatherUpdating) { onSaveWeatherCity(cityInput.trim()) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (weatherUpdating) "查询中…" else "更新天气",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                Text(
                    text = weatherSummary.ifBlank { "填上你所在的城市，晴天/雨天/雪天团团会换对应装扮（留空关闭）" },
                    style = MaterialTheme.typography.labelSmall,
                    color = SettingsSub
                )
            }
        }

        // 节假日 / 休息日彩蛋卡片（支持每周固定 + 每月灵活排班日期）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFFFF8F2),
            border = BorderStroke(1.dp, Color(0x45F29F67))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "🎉  团团想问：你什么时候休息呀？",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SettingsInk
                )
                Text(
                    text = "每周固定休息日（不固定可不选）：",
                    style = MaterialTheme.typography.labelSmall,
                    color = SettingsSub
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val shortLabels = listOf(1 to "一", 2 to "二", 3 to "三", 4 to "四", 5 to "五", 6 to "六", 7 to "日")
                    for ((dayNum, label) in shortLabels) {
                        val selected = dayNum in weeklyRestDays
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) SettingsPink else Color.White)
                                .clickable {
                                    weeklyRestDays = if (selected) weeklyRestDays - dayNum else weeklyRestDays + dayNum
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else SettingsInk
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customRestDates,
                        onValueChange = { customRestDates = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("本月/特别休息日，如 12-05, 12-12", color = SettingsSub) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            color = SettingsInk,
                            fontWeight = FontWeight.SemiBold
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SettingsPink,
                            unfocusedBorderColor = Color(0x40F29F67),
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SettingsPink)
                            .clickable {
                                onSaveRestDayConfig(
                                    restDayConfig.copy(
                                        weeklyDays = weeklyRestDays,
                                        customDatesRaw = customRestDates.trim()
                                    )
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "记住休息日",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                val previewConfig = restDayConfig.copy(
                    weeklyDays = weeklyRestDays,
                    customDatesRaw = customRestDates.trim()
                )
                Text(
                    text = previewConfig.summaryText(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SettingsSub
                )
            }
        }

        // 生日 / 情人节特别彩蛋卡片
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFFFF5FA),
            border = BorderStroke(1.dp, Color(0x45F2729F))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "🎂  团团想记住你的生日",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SettingsInk
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = birthdayInput,
                        onValueChange = { birthdayInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("如：05-20 或 5月20日（留空关闭）", color = SettingsSub) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            color = SettingsInk,
                            fontWeight = FontWeight.SemiBold
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SettingsPink,
                            unfocusedBorderColor = Color(0x40F2729F),
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SettingsPink)
                            .clickable { onSaveBirthday(birthdayInput.trim()) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "记住生日",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                Text(
                    text = specialDayConfig.summaryText(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SettingsSub
                )
            }
        }

        // 声音与触感反馈开关（图书馆/办公室可一键静音）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFF4F6FF),
            border = BorderStroke(1.dp, Color(0x337C73D6))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "🔊  互动音效",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = SettingsInk
                        )
                        Text(
                            text = if (soundEnabled) "轻点、摸摸头时会发出提示音" else "已静音，适合图书馆或办公场合",
                            style = MaterialTheme.typography.labelSmall,
                            color = SettingsSub
                        )
                    }
                    Switch(
                        checked = soundEnabled,
                        onCheckedChange = onToggleSound,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = SettingsSky,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFD5DCEE),
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
                HorizontalDivider(color = Color(0x1F7C73D6))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "📳  触感震动",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = SettingsInk
                        )
                        Text(
                            text = if (hapticEnabled) "轻点团团时会有轻轻的震动回应" else "已关闭触感震动",
                            style = MaterialTheme.typography.labelSmall,
                            color = SettingsSub
                        )
                    }
                    Switch(
                        checked = hapticEnabled,
                        onCheckedChange = onToggleHaptic,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = SettingsViolet,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFD5DCEE),
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
            }
        }

        ScheduleEditor("🌤  起床时间", current.wakeUpTime) { current = current.copy(wakeUpTime = it) }
        ScheduleEditor("🍚  午饭时间", current.lunchTime) { current = current.copy(lunchTime = it) }
        ScheduleEditor("🍱  晚饭开始", current.dinnerStart) { current = current.copy(dinnerStart = it) }
        ScheduleEditor("🍱  晚饭结束", current.dinnerEnd) { current = current.copy(dinnerEnd = it) }
        ScheduleEditor("🌙  睡觉时间", current.expectedSleepTime) { current = current.copy(expectedSleepTime = it) }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFFFF7FA),
            border = BorderStroke(1.dp, Color(0x40F2729F))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReminderSwitchRow(
                    title = "🔔  定时提醒总开关",
                    description = if (current.proactiveRemindersEnabled) "按下面的开关选择团团何时提醒你" else "已暂停早安、三餐和睡前提醒，主动互动仍可回应",
                    checked = current.proactiveRemindersEnabled,
                    onCheckedChange = { current = current.copy(proactiveRemindersEnabled = it) }
                )
                HorizontalDivider(color = Color(0x1FF2729F))
                ReminderSwitchRow(
                    title = "🌤  早安问候",
                    description = "在设定的起床时间问候你",
                    checked = current.morningReminderEnabled,
                    enabled = current.proactiveRemindersEnabled,
                    onCheckedChange = { current = current.copy(morningReminderEnabled = it) }
                )
                ReminderSwitchRow(
                    title = "🥐  早餐提醒",
                    description = if (current.breakfastReminderEnabled) "到点轻轻提醒你吃早餐" else "团团自己吃，不打扰你",
                    checked = current.breakfastReminderEnabled,
                    enabled = current.proactiveRemindersEnabled,
                    onCheckedChange = {
                        current = current.copy(
                            breakfastReminderEnabled = it,
                            breakfastReminderTime = if (it) (current.breakfastReminderTime ?: "08:00") else null
                        )
                    }
                )
                ReminderSwitchRow(
                    title = "🍚  午饭提醒",
                    description = "在设定的午饭时间提醒你",
                    checked = current.lunchReminderEnabled,
                    enabled = current.proactiveRemindersEnabled,
                    onCheckedChange = { current = current.copy(lunchReminderEnabled = it) }
                )
                ReminderSwitchRow(
                    title = "🍱  晚饭提醒",
                    description = "在设定的晚饭开始时间提醒你",
                    checked = current.dinnerReminderEnabled,
                    enabled = current.proactiveRemindersEnabled,
                    onCheckedChange = { current = current.copy(dinnerReminderEnabled = it) }
                )
                ReminderSwitchRow(
                    title = "🌙  睡前提醒",
                    description = "在设定的睡觉时间提醒你",
                    checked = current.sleepReminderEnabled,
                    enabled = current.proactiveRemindersEnabled,
                    onCheckedChange = { current = current.copy(sleepReminderEnabled = it) }
                )
            }
        }

        if (current.proactiveRemindersEnabled && current.breakfastReminderEnabled) {
            ScheduleEditor("🥐  早餐时间", current.breakfastReminderTime ?: "08:00") {
                current = current.copy(breakfastReminderTime = it)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(SettingsViolet, SettingsSky)))
                .clickable { onSave(current) }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "保存小设置",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun ReminderSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (enabled) SettingsInk else SettingsSub
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = SettingsSub
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SettingsPink,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFD5DCEE),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun ScheduleEditor(label: String, value: String, onValueChange: (String) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = Color(0xFFF6F8FF),
        border = BorderStroke(1.dp, Color(0x267C73D6))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = SettingsInk
            )
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.widthIn(min = 104.dp, max = 116.dp),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = SettingsInk,
                    fontWeight = FontWeight.Bold
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SettingsSky,
                    unfocusedBorderColor = Color(0x3D7C73D6),
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                )
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun PetStatusPanel(state: PetState, onFeed: () -> Unit, onGame: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFFFBF9FF),
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier
                        .size(56.dp)
                        .background(Color(0xFFE7F4FF), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🤍", style = MaterialTheme.typography.headlineSmall)
                }
                Column(Modifier.weight(1f)) {
                    Text("白团团的状态", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = SettingsInk)
                    Text("长按悬浮团团时，它会安静靠过来", style = MaterialTheme.typography.bodySmall, color = SettingsSub)
                }
            }
            Text(
                when {
                    state.mood >= 80 -> "今天感觉软乎乎的 (｡･ω･｡)"
                    state.mood < 40 -> "团团有一点安静，想靠近你"
                    else -> "团团正在舒服地陪着你"
                },
                color = SettingsInk,
                fontWeight = FontWeight.Medium
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                MiniRing("♥", "心情", state.mood, SettingsPink)
                MiniRing("⚡", "精力", state.energy, SettingsSky)
                MiniRing("★", "想你", state.lonely, SettingsViolet)
                MiniRing("♡", "亲密", state.intimacy, Color(0xFFE86692))
                MiniRing("🍙", "饱腹", state.fullness, Color(0xFF46B89A))
            }
            Text("当前状态：${activityFor(state)}", color = SettingsSub, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onFeed,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SettingsSky)
                ) {
                    Text("🍙  喂团团", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onGame,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text("★  接住星星", color = SettingsViolet, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MiniRing(emoji: String, label: String, value: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { value.coerceIn(0, 100) / 100f },
                modifier = Modifier.size(50.dp),
                strokeWidth = 5.dp,
                color = color,
                trackColor = Color(0xFFE9EEFA)
            )
            Text(emoji)
        }
        Text("$value", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = SettingsInk)
        Text(label, style = MaterialTheme.typography.labelSmall, color = SettingsSub)
    }
}

private fun activityFor(state: PetState) = when {
    state.energy < 30 -> "睡觉前的小困倦"
    state.fullness < 30 -> "肚肚空空"
    state.mood > 80 -> "轻松地画画"
    else -> "上学 / 写代码"
}
