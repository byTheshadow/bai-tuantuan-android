package com.baituantuan.pet.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baituantuan.pet.R
import com.baituantuan.pet.data.AfterSchoolNote
import com.baituantuan.pet.data.AfterSchoolNoteRepository
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private object NoteStyle {
    val ink = Color(0xFF2E3A6B)
    val sub = Color(0xFF6E7B9F)
    val muted = Color(0xFF93A0C2)
    val pink = Color(0xFFF2729F)
    val sky = Color(0xFF5AA6F2)
    val mint = Color(0xFF46B89A)
    val paper = Color(0xFFFFFDF7)
    val dash = Color(0xFFD8DCEA)
    val page = Brush.verticalGradient(listOf(Color(0xFFF3F9FF), Color(0xFFEDF3FF), Color(0xFFF8F1FA)))
    val blue = Brush.horizontalGradient(listOf(Color(0xFF6BB5FF), sky, Color(0xFF7C73D6)))
    val paperShape = RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    val contentGap = 16.dp
    val paperInset = 20.dp
}

@Composable
fun AfterSchoolNoteDialog(note: AfterSchoolNote, userName: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { AfterSchoolNoteRepository(context) }
    val preferences = remember(context) { context.getSharedPreferences("after_school_note_pocket", Context.MODE_PRIVATE) }
    LaunchedEffect(note.date) {
        if (isSchoolDay(note.date)) preferences.edit().putBoolean("opened_${note.date}", true).apply()
    }
    val displayName = userName?.trim()?.takeIf { it.isNotEmpty() } ?: "你"
    val dayScroll = rememberScrollState()
    LaunchedEffect(dayScroll.maxValue) { dayScroll.scrollTo(dayScroll.maxValue) }
    var selectedDate by remember(note.date) { mutableStateOf(note.date) }
    val visibleDates = remember(note.date) { (-4..1).map { schoolDayAt(note.date, it) } }
    val selectedNote = remember(selectedDate, note) {
        if (selectedDate == note.date) note else repository.noteFor(selectedDate)
    }
    val isReadable = isSchoolDay(selectedDate) && (selectedDate == note.date ||
        (selectedDate < note.date && preferences.getBoolean("opened_$selectedDate", false)))
    var selectedEvent by remember(selectedDate) { mutableIntStateOf(-1) }
    var touchCount by remember(selectedDate) { mutableIntStateOf(0) }
    var kept by remember(selectedDate) { mutableStateOf(preferences.getBoolean(selectedDate.toString(), false)) }
    val bubble = when {
        selectedEvent in selectedNote.events.indices -> selectedNote.events[selectedEvent].thought
        touchCount > 0 && selectedNote.touchLines.isNotEmpty() -> selectedNote.touchLines[(touchCount - 1) % selectedNote.touchLines.size]
        else -> selectedNote.greeting
    }
    fun touchPet() { selectedEvent = -1; touchCount++ }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.94f).padding(horizontal = 10.dp)
                .clip(RoundedCornerShape(25.dp)).background(NoteStyle.page),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("✦  团团的放学小纸条", color = NoteStyle.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)) {
                    Text("关闭", color = NoteStyle.sub)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 15.dp).horizontalScroll(dayScroll),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                visibleDates.forEach { date ->
                    val active = selectedDate == date
                    val future = date > note.date
                    Column(
                        Modifier.widthIn(min = 54.dp).clip(RoundedCornerShape(50))
                            .then(if (active) Modifier.background(NoteStyle.blue) else Modifier.background(Color.White.copy(alpha = 0.74f)))
                            .clickable { selectedDate = date }
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (future) "🔒" else date.format(DateTimeFormatter.ofPattern("E", Locale.CHINA)),
                            color = if (active) Color.White else NoteStyle.ink,
                            fontWeight = FontWeight.Bold, fontSize = 13.sp
                        )
                        Text(
                            if (date == note.date) "今天" else "${date.monthValue}/${date.dayOfMonth}",
                            color = if (active) Color.White else NoteStyle.sub, fontSize = 11.sp
                        )
                    }
                }
            }
            Text(
                "翻翻旧纸条，点点校园小事，听团团说心里话 ✦",
                Modifier.padding(top = 9.dp, bottom = 6.dp),
                color = NoteStyle.sub, fontSize = 11.sp, textAlign = TextAlign.Center
            )
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 15.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(top = 13.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().rotate(-0.6f),
                        shape = NoteStyle.paperShape,
                        color = NoteStyle.paper,
                        shadowElevation = 14.dp,
                        border = BorderStroke(1.dp, Color(0xFFF3EBDD))
                    ) {
                        if (!isReadable) {
                            SealedNote(isFuture = selectedDate > note.date, isRestDay = !isSchoolDay(selectedDate))
                        } else {
                            NotePaper(
                                note = selectedNote, displayName = displayName, bubble = bubble,
                                selectedEvent = selectedEvent, kept = kept,
                                onEventTap = { selectedEvent = it }, onPetTap = ::touchPet
                            )
                        }
                    }
                    Tape(Modifier.align(Alignment.TopCenter).offset(y = (-13).dp).rotate(2.5f))
                }
                Spacer(Modifier.height(20.dp))
            }
            if (isReadable) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            kept = !kept
                            preferences.edit().putBoolean(selectedDate.toString(), kept).apply()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(17.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (kept) NoteStyle.mint else NoteStyle.sky)
                    ) { Text(if (kept) "✓ 已收进口袋" else "收进口袋 🎒", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = ::touchPet,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(17.dp),
                        border = BorderStroke(1.dp, NoteStyle.dash)
                    ) { Text("摸摸团团", color = NoteStyle.sub) }
                }
            } else {
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun Tape(modifier: Modifier = Modifier) {
    Canvas(modifier.width(112.dp).height(30.dp)) {
        drawRoundRect(Color(0xA6F2729F), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
        val step = 12.dp.toPx()
        var x = -size.height
        while (x < size.width) {
            drawLine(Color.White.copy(alpha = 0.42f), androidx.compose.ui.geometry.Offset(x, size.height),
                androidx.compose.ui.geometry.Offset(x + size.height, 0f), strokeWidth = 5.dp.toPx())
            x += step
        }
    }
}

@Composable
private fun NotePaper(
    note: AfterSchoolNote, displayName: String, bubble: String, selectedEvent: Int,
    kept: Boolean, onEventTap: (Int) -> Unit, onPetTap: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(top = 31.dp, bottom = 24.dp, start = NoteStyle.paperInset, end = NoteStyle.paperInset),
        verticalArrangement = Arrangement.spacedBy(NoteStyle.contentGap)
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "✦  放学后 · 团团来信  ✦",
                Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFFFF0F6)).padding(horizontal = 14.dp, vertical = 6.dp),
                color = Color(0xFFC75280), fontSize = 12.sp, fontWeight = FontWeight.Bold
            )
            Text("团团的在校小日记", Modifier.padding(top = 9.dp), color = NoteStyle.ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(
                note.date.format(DateTimeFormatter.ofPattern("M月d日  EEEE", Locale.CHINA)),
                color = NoteStyle.sub, fontSize = 12.sp
            )
        }
        PaperDivider()
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("给 $displayName：", color = NoteStyle.ink, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = onPetTap, modifier = Modifier.size(86.dp),
                    shape = RoundedCornerShape(24.dp), color = Color(0xFFF2F8FF),
                    border = BorderStroke(1.dp, Color(0xFFD9EAFB))
                ) {
                    Image(painterResource(R.drawable.pet_school_bag), "摸摸团团", Modifier.padding(3.dp))
                }
                Surface(
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFF2F8FF), border = BorderStroke(1.dp, Color(0xFFD9EAFB))
                ) {
                    Text(bubble, Modifier.padding(13.dp), color = NoteStyle.ink, fontSize = 13.sp, lineHeight = 21.sp)
                }
            }
        }
        PaperDivider()
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            SectionTitle("🏫  团团今天做了什么")
            Text("点一点，看看团团的心里话", color = NoteStyle.muted, fontSize = 11.sp)
            note.events.forEachIndexed { index, event ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                        .background(if (selectedEvent == index) Color(0xFFFFF1F6) else Color.Transparent)
                        .clickable { onEventTap(index) }.padding(vertical = 8.dp, horizontal = 5.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("0${index + 1}", color = NoteStyle.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp))
                    Box(
                        Modifier.size(30.dp).clip(RoundedCornerShape(10.dp))
                            .background(listOf(Color(0xFFFFF0F6), Color(0xFFF1EEFF), Color(0xFFE9FBF5))[index % 3]),
                        contentAlignment = Alignment.Center
                    ) { Text(listOf("✿", "✦", "♡")[index % 3], color = listOf(NoteStyle.pink, Color(0xFF7C73D6), NoteStyle.mint)[index % 3]) }
                    Text(event.text, Modifier.weight(1f).padding(top = 3.dp), color = NoteStyle.ink, fontSize = 13.sp, lineHeight = 21.sp)
                }
            }
        }
        PaperDivider()
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionTitle("🌟  团团的今日小结")
            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFFFF9E4)) {
                Text(note.review, Modifier.fillMaxWidth().padding(14.dp), color = Color(0xFF7A5A2C), fontSize = 15.sp, lineHeight = 25.sp)
            }
        }
        PaperDivider()
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("🌙  团团的明日小约定")
            Text(note.tomorrow, color = NoteStyle.ink, fontSize = 15.sp, lineHeight = 25.sp)
            Text(note.closing, color = NoteStyle.sub, fontSize = 12.sp, lineHeight = 20.sp)
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (kept) {
                Box(
                    Modifier.size(66.dp).rotate(-14f).clip(RoundedCornerShape(50))
                        .background(Color(0xFFFFF0F6)), contentAlignment = Alignment.Center
                ) { Text("已收好", color = Color(0xFFE0527F), fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            }
            Spacer(Modifier.width(8.dp))
            Text("你的团团 ♡", color = NoteStyle.ink, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun PaperDivider() {
    Canvas(Modifier.fillMaxWidth().height(2.dp)) {
        val dash = 5.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(NoteStyle.dash, androidx.compose.ui.geometry.Offset(x, 0f),
                androidx.compose.ui.geometry.Offset((x + dash).coerceAtMost(size.width), 0f), strokeWidth = 1.5.dp.toPx())
            x += dash * 2
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, color = NoteStyle.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun SealedNote(isFuture: Boolean, isRestDay: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Box(
            Modifier.size(width = 140.dp, height = 100.dp).clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF1EEFF)), contentAlignment = Alignment.Center
        ) {
            Text("✉", color = Color(0xFF7C73D6), fontSize = 64.sp)
            Text("✦", Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp), color = NoteStyle.pink, fontSize = 25.sp)
        }
        Text(if (isRestDay) "周末休息一下" else if (isFuture) "下个上学日见" else "那天没有留下纸条", color = NoteStyle.ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text(
            if (isRestDay) "今天不用上学，团团也在放松哦。\n等到下个上学日再来读新故事 ♡"
            else if (isFuture) "这张小纸条还没有写完呢。\n放学以后，团团会把新故事送给你 ♡"
            else "那天没有打开过小纸条。\n从今天起，团团会把你读过的纸条好好留着 ♡",
            color = NoteStyle.sub, fontSize = 13.sp, lineHeight = 23.sp, textAlign = TextAlign.Center
        )
    }
}

private fun isSchoolDay(date: LocalDate): Boolean = date.dayOfWeek.value <= 5

private fun schoolDayAt(anchor: LocalDate, offset: Int): LocalDate {
    if (offset == 0) return anchor
    val step = if (offset < 0) -1L else 1L
    var result = anchor
    repeat(if (offset < 0) -offset else offset) {
        do { result = result.plusDays(step) } while (!isSchoolDay(result))
    }
    return result
}
