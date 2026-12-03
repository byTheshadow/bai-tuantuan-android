package com.baituantuan.pet.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baituantuan.pet.R
import com.baituantuan.pet.data.AfterSchoolNote
import java.time.format.DateTimeFormatter
import java.util.Locale

private val NoteInk = Color(0xFF2E3A6B)
private val NoteSub = Color(0xFF6E7B9F)
private val NotePink = Color(0xFFF2729F)

@Composable
fun AfterSchoolNoteDialog(note: AfterSchoolNote, userName: String?, onDismiss: () -> Unit) {
    val displayName = userName?.takeIf { it.isNotBlank() } ?: "你"
    var selectedEvent by remember(note.date) { mutableIntStateOf(-1) }
    var touchCount by remember(note.date) { mutableIntStateOf(0) }
    val bubble = when {
        selectedEvent >= 0 -> note.events[selectedEvent].thought
        touchCount > 0 -> note.touchLines[(touchCount - 1) % note.touchLines.size]
        else -> note.greeting
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(14.dp),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFFEDF3FF),
            shadowElevation = 12.dp
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📮 放学小纸条", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NoteInk)
                    TextButton(onClick = onDismiss) { Text("关闭", color = NoteSub) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFFFFFDF7),
                        border = BorderStroke(1.dp, Color(0xFFF3EBDD)),
                        shadowElevation = 5.dp
                    ) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("团团的在校小日记", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = NoteInk)
                            Text(note.date.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)), style = MaterialTheme.typography.labelMedium, color = NoteSub)
                            HorizontalDivider(color = Color(0x55F2729F))
                            Text("给 $displayName：", fontWeight = FontWeight.SemiBold, color = NoteInk)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = { selectedEvent = -1; touchCount += 1 },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xFFF2F8FF),
                                    modifier = Modifier.size(84.dp)
                                ) {
                                    Image(painterResource(R.drawable.pet_school_bag), contentDescription = "摸摸团团", modifier = Modifier.padding(3.dp))
                                }
                                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF2F8FF), modifier = Modifier.weight(1f)) {
                                    Text(bubble, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = NoteInk)
                                }
                            }
                            HorizontalDivider(color = Color(0x55F2729F))
                            Text("🏫 团团今天做了什么", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NoteInk)
                            Text("点一点小事件，听团团说心里话", style = MaterialTheme.typography.labelSmall, color = NoteSub)
                            note.events.forEachIndexed { index, event ->
                                Surface(
                                    onClick = { selectedEvent = index },
                                    shape = RoundedCornerShape(15.dp),
                                    color = if (selectedEvent == index) Color(0xFFFFF1F6) else Color(0xFFF5F8FF),
                                    border = BorderStroke(1.dp, if (selectedEvent == index) NotePink else Color(0xFFE5ECFA)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("✦  ${event.text}", Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium, color = NoteInk)
                                }
                            }
                            HorizontalDivider(color = Color(0x55F2729F))
                            Text("🌟 团团的今日小结", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NoteInk)
                            Text(note.review, style = MaterialTheme.typography.bodyMedium, color = NoteInk)
                            Surface(shape = RoundedCornerShape(15.dp), color = Color(0xFFFFF9E4)) {
                                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text("🌙 明日小约定", fontWeight = FontWeight.Bold, color = NoteInk)
                                    Text(note.tomorrow, style = MaterialTheme.typography.bodyMedium, color = NoteInk)
                                }
                            }
                            Text(note.closing, style = MaterialTheme.typography.bodySmall, color = NoteSub)
                            Text("你的团团 ♡", Modifier.align(Alignment.End), color = NotePink, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
