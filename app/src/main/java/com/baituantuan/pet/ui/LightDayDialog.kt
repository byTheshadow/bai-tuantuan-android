package com.baituantuan.pet.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baituantuan.pet.R
import com.baituantuan.pet.data.LightDayChoice
import com.baituantuan.pet.data.LightDayOffer
import com.baituantuan.pet.data.LightDayWeeklyStatus
import com.baituantuan.pet.engine.AndroidFeedbackPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LightDayStage { PREVIEW, ACTIVE, COMPLETED }

@Composable
fun LightDayDialog(
    status: LightDayWeeklyStatus,
    userName: String?,
    onComplete: (LightDayOffer, LightDayChoice) -> Unit,
    onDismiss: () -> Unit
) {
    val feedback = remember { AndroidFeedbackPlayer() }
    DisposableEffect(feedback) { onDispose { feedback.release() } }
    val offer = status.nextOffer
    var stage by remember(offer?.id) { mutableStateOf(LightDayStage.PREVIEW) }
    var chosen by remember(offer?.id) { mutableStateOf<LightDayChoice?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight(),
            shape = RoundedCornerShape(30.dp),
            color = Color(0xFFFDFBFF),
            border = BorderStroke(1.5.dp, Color(0xFFD6E6FB)),
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 顶部栏
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (offer != null) "${offer.badge}  ${offer.title}" else "☁  本周轻松日",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E3A6B)
                        )
                        Text(
                            text = "每周最多 2 次 · 由你主动打开，绝不打扰",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7B88AD)
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = Color(0xFFFFD9E7),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("×", color = Color(0xFFF2729F), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 本周次数状态胶囊
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFEAF4FF),
                    border = BorderStroke(1.dp, Color(0xFFCDE1FA))
                ) {
                    val countText = if (stage == LightDayStage.COMPLETED) {
                        val nextUsed = (status.usedCount + 1).coerceAtMost(status.maxPerWeek)
                        "本周轻松日：$nextUsed / ${status.maxPerWeek} 次（本次已记录）"
                    } else {
                        "本周剩余：${status.remainingCount} / ${status.maxPerWeek} 次"
                    }
                    Text(
                        text = countText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF4B7EC4)
                    )
                }

                if (offer == null) {
                    WeeklyLimitReachedCard(onDismiss = onDismiss)
                } else {
                    when (stage) {
                        LightDayStage.PREVIEW -> {
                            LightDayPreviewCard(
                                offer = offer,
                                onStart = {
                                    feedback.play("tap")
                                    stage = LightDayStage.ACTIVE
                                },
                                onDismiss = onDismiss
                            )
                        }
                        LightDayStage.ACTIVE -> {
                            LightDayActiveCard(
                                offer = offer,
                                onPickChoice = { choice ->
                                    chosen = choice
                                    stage = LightDayStage.COMPLETED
                                    feedback.play("success")
                                    onComplete(offer, choice)
                                },
                                onBack = { stage = LightDayStage.PREVIEW }
                            )
                        }
                        LightDayStage.COMPLETED -> {
                            val selected = chosen ?: offer.choices.firstOrNull()
                            if (selected != null) {
                                LightDayCompletedCard(
                                    offer = offer,
                                    choice = selected,
                                    userName = userName,
                                    onDismiss = onDismiss
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyLimitReachedCard(onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFF1F6FF)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.pet_companion),
                contentDescription = "白团团陪伴",
                modifier = Modifier.size(124.dp),
                contentScale = ContentScale.Fit
            )
            Text(
                text = "这周的两次轻松日都已经和团团一起度过啦～",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2E3A6B),
                textAlign = TextAlign.Center
            )
            Text(
                text = "美好的小约会留一点期待最舒服，下周我们再挑一天一起出去玩吧。",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF6B7399),
                textAlign = TextAlign.Center
            )
        }
    }
    Button(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5AA6F2))
    ) {
        Text("好呀，下周见", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LightDayPreviewCard(
    offer: LightDayOffer,
    onStart: () -> Unit,
    onDismiss: () -> Unit
) {
    val (bgColors, poseRes) = themePaletteFor(offer.id)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(bgColors))
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(poseRes),
                contentDescription = offer.title,
                modifier = Modifier.size(136.dp),
                contentScale = ContentScale.Fit
            )
            Text(
                text = offer.description,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2E3A6B),
                textAlign = TextAlign.Center
            )
            if (offer.sceneHint.isNotBlank()) {
                Text(
                    text = offer.sceneHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF65729B),
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    Text(
        text = "点「改天再去」不会消耗本周轻松日次数哦。",
        style = MaterialTheme.typography.labelSmall,
        color = Color(0xFF8A96B8),
        textAlign = TextAlign.Center
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("改天再去")
        }
        Button(
            onClick = onStart,
            modifier = Modifier.weight(1.35f),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5AA6F2))
        ) {
            Text("和团团出发", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LightDayActiveCard(
    offer: LightDayOffer,
    onPickChoice: (LightDayChoice) -> Unit,
    onBack: () -> Unit
) {
    val (bgColors, poseRes) = themePaletteFor(offer.id)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(bgColors))
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(poseRes),
                contentDescription = offer.title,
                modifier = Modifier.size(120.dp),
                contentScale = ContentScale.Fit
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xE8FFFFFF),
                border = BorderStroke(1.dp, Color.White)
            ) {
                Text(
                    text = "选一件今天想和团团一起做的小事吧：",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2E3A6B)
                )
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        offer.choices.forEachIndexed { idx, choice ->
            val container = if (idx == 0) Color(0xFFFFE5F0) else Color(0xFFE7F3FF)
            val border = if (idx == 0) Color(0xFFFFC2DA) else Color(0xFFC2DDFB)
            val content = if (idx == 0) Color(0xFFD65686) else Color(0xFF3E78BE)
            Surface(
                onClick = { onPickChoice(choice) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = container,
                border = BorderStroke(1.dp, border)
            ) {
                Text(
                    text = "✦  ${choice.label}",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = content,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    TextButton(onClick = onBack) {
        Text("返回上一页", color = Color(0xFF7B88AD))
    }
}

@Composable
private fun LightDayCompletedCard(
    offer: LightDayOffer,
    choice: LightDayChoice,
    userName: String?,
    onDismiss: () -> Unit
) {
    val resultPose = when {
        offer.id == "hot_spring" && choice.id == "warm_milk" -> R.drawable.pet_drink
        else -> R.drawable.pet_happy
    }
    val todayLabel = remember { SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date()) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feedback = remember { AndroidFeedbackPlayer() }
    DisposableEffect(feedback) { onDispose { feedback.release() } }
    var isSavingPhoto by remember { mutableStateOf(false) }
    var photoSaved by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf<String?>(null) }

    if (offer.id == "photo_day") {
        // 拍立得风格小纪念相框（纯本地绘制，不需要相机权限）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            border = BorderStroke(1.5.dp, Color(0xFFE2E9FA)),
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFEAF5FF), Color(0xFFFCEBF4))))
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(resultPose),
                        contentDescription = "纪念照片",
                        modifier = Modifier.size(126.dp),
                        contentScale = ContentScale.Fit
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (userName.isNullOrBlank()) "白团团的小纪念" else "团团 & $userName",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF4A5885)
                    )
                    Text(
                        text = todayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF8B97B8)
                    )
                }
            }
        }
    } else {
        val (bgColors, _) = themePaletteFor(offer.id)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(bgColors))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(resultPose),
                contentDescription = offer.title,
                modifier = Modifier.size(124.dp),
                contentScale = ContentScale.Fit
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFFF4F8FF),
        border = BorderStroke(1.dp, Color(0xFFDCE8FA))
    ) {
        Text(
            text = choice.reaction,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF2E3A6B),
            textAlign = TextAlign.Center
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LightDayStatChip("心情", "+${choice.moodBonus}", Color(0xFFF2729F), Modifier.weight(1f))
        LightDayStatChip("精力", "+${choice.energyBonus}", Color(0xFF4C95E8), Modifier.weight(1f))
        LightDayStatChip("亲密", "+${choice.intimacyGain}", Color(0xFF7B6FD6), Modifier.weight(1f))
    }

    if (offer.id == "photo_day") {
        fun performSavePhoto() {
            if (isSavingPhoto || photoSaved) return
            isSavingPhoto = true
            saveMessage = null
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    PolaroidSaver.saveToGallery(
                        context = context.applicationContext,
                        petResId = resultPose,
                        userName = userName,
                        subtitle = "拍照片日 · ${choice.label}"
                    )
                }
                isSavingPhoto = false
                result.onSuccess { msg ->
                    photoSaved = true
                    saveMessage = msg
                    feedback.play("success")
                }.onFailure {
                    saveMessage = "保存没有成功，可以稍后再试一次哦。"
                }
            }
        }
        val legacyStorageLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                performSavePhoto()
            } else {
                saveMessage = "需要相册写入权限才能保存纪念照哦～"
            }
        }
        Button(
            onClick = {
                if (isSavingPhoto || photoSaved) return@Button
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                ) {
                    legacyStorageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    performSavePhoto()
                }
            },
            enabled = !isSavingPhoto,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (photoSaved) Color(0xFF7BC496) else Color(0xFFF2729F)
            )
        ) {
            Text(
                text = when {
                    isSavingPhoto -> "正在洗照片…"
                    photoSaved -> "✓  已保存到手机相册"
                    else -> "📷  保存纪念照到手机相册"
                },
                fontWeight = FontWeight.Bold
            )
        }
        saveMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium,
                color = if (photoSaved) Color(0xFF4B8E64) else Color(0xFFD65686),
                textAlign = TextAlign.Center
            )
        }
    }

    Button(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5AA6F2))
    ) {
        Text("收进回忆里", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LightDayStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF3F6FF),
        border = BorderStroke(1.dp, Color(0xFFDCE6FA))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF7B88AD))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

private fun themePaletteFor(offerId: String): Pair<List<Color>, Int> = when (offerId) {
    "hot_spring" -> listOf(Color(0xFFE7F5FF), Color(0xFFFCECF3)) to R.drawable.pet_companion
    "amusement_park" -> listOf(Color(0xFFEEEAFF), Color(0xFFFFEDF5)) to R.drawable.pet_happy
    "photo_day" -> listOf(Color(0xFFEBF6FF), Color(0xFFF3EEFF)) to R.drawable.pet_standing_default
    else -> listOf(Color(0xFFEAF5FF), Color(0xFFF8F0FF)) to R.drawable.pet_companion
}
