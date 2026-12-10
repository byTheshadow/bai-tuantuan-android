package com.baituantuan.pet.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baituantuan.pet.R
import com.baituantuan.pet.engine.AndroidFeedbackPlayer
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

data class CatchStarsSession(val score: Int = 0, val remainingSeconds: Int = 30, val isRunning: Boolean = false)
interface CatchStarsGame { fun start(): CatchStarsSession; fun catchStar(): CatchStarsSession; fun stop(): CatchStarsSession }

data class CatchStarsReward(
    val score: Int,
    val caughtCount: Int,
    val moodDelta: Int,
    val intimacyDelta: Int
)

private enum class CatchStarsPhase { READY, PLAYING, FINISHED }

private data class FallingStar(
    val id: Long,
    val xFraction: Float,
    val yFraction: Float,
    val speedPerSec: Float,
    val isBonus: Boolean
)

private data class ScorePop(
    val id: Long,
    val xFraction: Float,
    val yFraction: Float,
    val text: String,
    val isBonus: Boolean,
    val createdAtMs: Long
)

private fun calculateReward(score: Int, caughtCount: Int): CatchStarsReward {
    val moodDelta = if (score <= 0) 2 else (score / 2 + 1).coerceIn(2, 10)
    val intimacyDelta = when {
        score >= 18 -> 3
        score >= 8 -> 2
        else -> 1
    }
    return CatchStarsReward(
        score = score,
        caughtCount = caughtCount,
        moodDelta = moodDelta,
        intimacyDelta = intimacyDelta
    )
}

@Composable
fun CatchStarsScreen(
    onFinished: (CatchStarsReward) -> Unit,
    onDismiss: () -> Unit
) {
    val feedback = remember { AndroidFeedbackPlayer() }
    DisposableEffect(feedback) { onDispose { feedback.release() } }
    var phase by remember { mutableStateOf(CatchStarsPhase.READY) }
    var score by remember { mutableIntStateOf(0) }
    var caughtCount by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(30) }
    var petXFraction by remember { mutableFloatStateOf(0.5f) }
    var stars by remember { mutableStateOf<List<FallingStar>>(emptyList()) }
    var scorePops by remember { mutableStateOf<List<ScorePop>>(emptyList()) }
    var happyUntilMs by remember { mutableLongStateOf(0L) }
    var rewardSettled by remember { mutableStateOf(false) }
    var lastReward by remember { mutableStateOf<CatchStarsReward?>(null) }

    val petScale by animateFloatAsState(
        targetValue = if (happyUntilMs > System.currentTimeMillis()) 1.12f else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "petCatchScale"
    )

    fun startNewRound() {
        score = 0
        caughtCount = 0
        combo = 0
        seconds = 30
        petXFraction = 0.5f
        stars = emptyList()
        scorePops = emptyList()
        happyUntilMs = 0L
        rewardSettled = false
        lastReward = null
        phase = CatchStarsPhase.PLAYING
        feedback.play("tap")
    }

    fun finishRound() {
        if (phase == CatchStarsPhase.FINISHED) return
        phase = CatchStarsPhase.FINISHED
        stars = emptyList()
        val reward = calculateReward(score, caughtCount)
        lastReward = reward
        if (!rewardSettled) {
            rewardSettled = true
            onFinished(reward)
        }
        feedback.play("success")
    }

    // 倒计时协程
    LaunchedEffect(phase) {
        if (phase != CatchStarsPhase.PLAYING) return@LaunchedEffect
        while (seconds > 0 && phase == CatchStarsPhase.PLAYING) {
            delay(1000L)
            if (phase == CatchStarsPhase.PLAYING) {
                seconds -= 1
            }
        }
        if (phase == CatchStarsPhase.PLAYING && seconds <= 0) {
            finishRound()
        }
    }

    // 星星生成与下落循环
    LaunchedEffect(phase) {
        if (phase != CatchStarsPhase.PLAYING) return@LaunchedEffect
        var nextStarId = 1L
        var nextPopId = 1L
        var spawnTimerMs = 0L
        val frameMs = 20L
        val dtSec = frameMs / 1000f

        while (phase == CatchStarsPhase.PLAYING) {
            delay(frameMs)
            val now = System.currentTimeMillis()
            spawnTimerMs += frameMs
            val spawnIntervalMs = if (seconds <= 10) 480L else 640L

            val updatedStars = mutableListOf<FallingStar>()
            val newPops = scorePops.filter { now - it.createdAtMs < 560L }.toMutableList()
            var gainedScore = 0
            var gainedCount = 0
            var missedAny = false
            var caughtBonus = false

            for (star in stars) {
                val nextY = star.yFraction + star.speedPerSec * dtSec
                val inCatchZone = nextY in 0.72f..0.92f && abs(star.xFraction - petXFraction) <= 0.145f
                if (inCatchZone) {
                    val points = if (star.isBonus) 2 else 1
                    gainedScore += points
                    gainedCount += 1
                    if (star.isBonus) caughtBonus = true
                    newPops += ScorePop(
                        id = nextPopId++,
                        xFraction = star.xFraction,
                        yFraction = 0.72f,
                        text = if (star.isBonus) "+2 ★" else "+1",
                        isBonus = star.isBonus,
                        createdAtMs = now
                    )
                } else if (nextY > 1.04f) {
                    missedAny = true
                } else {
                    updatedStars += star.copy(yFraction = nextY)
                }
            }

            if (spawnTimerMs >= spawnIntervalMs) {
                spawnTimerMs = 0L
                val isBonus = Random.nextFloat() < 0.22f
                updatedStars += FallingStar(
                    id = nextStarId++,
                    xFraction = 0.10f + Random.nextFloat() * 0.80f,
                    yFraction = -0.04f,
                    speedPerSec = if (isBonus) 0.44f + Random.nextFloat() * 0.12f else 0.34f + Random.nextFloat() * 0.14f,
                    isBonus = isBonus
                )
            }

            if (gainedCount > 0) {
                score += gainedScore
                caughtCount += gainedCount
                combo += gainedCount
                happyUntilMs = now + 260L
                feedback.play(if (caughtBonus) "success" else "tap")
            } else if (missedAny) {
                combo = 0
            }

            stars = updatedStars
            scorePops = newPops
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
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
                // 顶部标题栏
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "★ 接住星星",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E3A6B)
                        )
                        Text(
                            text = when (phase) {
                                CatchStarsPhase.READY -> "和白团团一起接住夜空里的小星星"
                                CatchStarsPhase.PLAYING -> "左右拖动或点按星空移动团团"
                                CatchStarsPhase.FINISHED -> "这一局玩得很开心呀"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF6B7399)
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

                when (phase) {
                    CatchStarsPhase.READY -> {
                        ReadyStage(
                            onStart = { startNewRound() },
                            onDismiss = onDismiss
                        )
                    }
                    CatchStarsPhase.PLAYING -> {
                        PlayingStage(
                            score = score,
                            seconds = seconds,
                            combo = combo,
                            petXFraction = petXFraction,
                            petScale = petScale,
                            isHappyPose = happyUntilMs > System.currentTimeMillis(),
                            stars = stars,
                            scorePops = scorePops,
                            onMovePet = { nextX -> petXFraction = nextX.coerceIn(0.10f, 0.90f) },
                            onFinishEarly = { finishRound() },
                            onDismiss = onDismiss
                        )
                    }
                    CatchStarsPhase.FINISHED -> {
                        val reward = lastReward ?: calculateReward(score, caughtCount)
                        FinishedStage(
                            reward = reward,
                            onPlayAgain = { startNewRound() },
                            onDismiss = onDismiss
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadyStage(
    onStart: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF253263), Color(0xFF3E4E8B), Color(0xFF6B7BC0))
                )
            )
            .padding(16.dp)
    ) {
        Text("✦", color = Color(0xFFFFE58A), fontSize = 22.sp, modifier = Modifier.align(Alignment.TopStart).padding(12.dp))
        Text("★", color = Color(0xFFFFB2D0), fontSize = 26.sp, modifier = Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 22.dp))
        Text("✧", color = Color(0xFFD6E9FF), fontSize = 18.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp, bottom = 36.dp))
        Text("✦", color = Color(0xFFFFE58A), fontSize = 18.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp, bottom = 24.dp))

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.pet_standing_default),
                contentDescription = "白团团准备接星星",
                modifier = Modifier.size(136.dp),
                contentScale = ContentScale.Fit
            )
            Surface(
                color = Color(0xD9FFFFFF),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "金色星星 +1 分  ·  粉色大星星 +2 分",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    color = Color(0xFF2E3A6B),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    Text(
        text = "每局 30 秒，接住越多星星，团团的心情和亲密度提升越多。",
        style = MaterialTheme.typography.bodySmall,
        color = Color(0xFF6B7399),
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
            Text("先不玩了")
        }
        Button(
            onClick = onStart,
            modifier = Modifier.weight(1.4f),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6C63C9))
        ) {
            Text("开始游戏", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PlayingStage(
    score: Int,
    seconds: Int,
    combo: Int,
    petXFraction: Float,
    petScale: Float,
    isHappyPose: Boolean,
    stars: List<FallingStar>,
    scorePops: List<ScorePop>,
    onMovePet: (Float) -> Unit,
    onFinishEarly: () -> Unit,
    onDismiss: () -> Unit
) {
    val currentPetX by rememberUpdatedState(petXFraction)

    // 计分与倒计时信息栏
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HudChip(label = "得分", value = "$score", accent = Color(0xFF6C63C9), modifier = Modifier.weight(1f))
        HudChip(label = "剩余", value = "${seconds}s", accent = if (seconds <= 5) Color(0xFFE86692) else Color(0xFF4C95E8), modifier = Modifier.weight(1f))
        HudChip(label = "连击", value = if (combo >= 2) "x$combo" else "-", accent = Color(0xFFF2729F), modifier = Modifier.weight(1f))
    }

    // 星空接星星画布
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(310.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1F2A56), Color(0xFF33447E), Color(0xFF5D6EB3))
                )
            )
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onMovePet(offset.x / size.width.toFloat())
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    if (size.width > 0) {
                        onMovePet(currentPetX + dragAmount / size.width.toFloat())
                    }
                }
            }
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // 背景微光小星点
        val backdropStars = remember {
            listOf(
                Triple(0.14f, 0.16f, "·"),
                Triple(0.32f, 0.28f, "✧"),
                Triple(0.76f, 0.14f, "·"),
                Triple(0.86f, 0.36f, "✧"),
                Triple(0.54f, 0.20f, "·")
            )
        }
        backdropStars.forEach { (bx, by, glyph) ->
            Text(
                text = glyph,
                color = Color(0x66FFFFFF),
                fontSize = 14.sp,
                modifier = Modifier.offset {
                    IntOffset((bx * widthPx).roundToInt(), (by * heightPx).roundToInt())
                }
            )
        }

        // 下落中的星星
        stars.forEach { star ->
            val starSizePx = if (star.isBonus) 34.dp else 26.dp
            Box(
                modifier = Modifier
                    .offset {
                        val half = starSizePx.toPx() / 2f
                        IntOffset(
                            (star.xFraction * widthPx - half).roundToInt(),
                            (star.yFraction * heightPx - half).roundToInt()
                        )
                    }
                    .size(starSizePx),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (star.isBonus) "✦" else "★",
                    fontSize = if (star.isBonus) 28.sp else 22.sp,
                    color = if (star.isBonus) Color(0xFFFFA8CC) else Color(0xFFFFE57F),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 接住时的飘分提示
        scorePops.forEach { pop ->
            val age = ((System.currentTimeMillis() - pop.createdAtMs).coerceIn(0L, 560L)) / 560f
            Text(
                text = pop.text,
                color = if (pop.isBonus) Color(0xFFFFB2D0) else Color(0xFFFFEC99),
                fontSize = if (pop.isBonus) 16.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.offset {
                    IntOffset(
                        (pop.xFraction * widthPx - 18.dp.toPx()).roundToInt(),
                        ((pop.yFraction - age * 0.14f) * heightPx).roundToInt()
                    )
                }
            )
        }

        // 底部移动的白团团
        val petDp = 76.dp
        Image(
            painter = painterResource(if (isHappyPose) R.drawable.pet_happy else R.drawable.pet_standing_default),
            contentDescription = "白团团",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .offset {
                    val halfPet = petDp.toPx() / 2f
                    IntOffset(
                        (petXFraction * widthPx - halfPet).roundToInt(),
                        (heightPx - petDp.toPx() - 10.dp.toPx()).roundToInt()
                    )
                }
                .size(petDp)
                .scale(petScale)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("退出")
        }
        Button(
            onClick = onFinishEarly,
            modifier = Modifier.weight(1.3f),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5AA6F2))
        ) {
            Text("结束并结算")
        }
    }
}

@Composable
private fun FinishedStage(
    reward: CatchStarsReward,
    onPlayAgain: () -> Unit,
    onDismiss: () -> Unit
) {
    val praise = when {
        reward.score >= 22 -> "哇！接住了好多亮晶晶的星星，团团开心得转圈圈啦！"
        reward.score >= 10 -> "配合得真默契，团团把这些星星都好好收起来啦～"
        reward.score > 0 -> "谢谢你陪团团玩了一会儿，感觉心里暖乎乎的。"
        else -> "没关系，只要你陪在旁边，团团就已经很开心啦。"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFEAF4FF)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(if (reward.score >= 8) R.drawable.pet_happy else R.drawable.pet_companion),
                contentDescription = "白团团结算",
                modifier = Modifier.size(116.dp),
                contentScale = ContentScale.Fit
            )
            Text(
                text = praise,
                color = Color(0xFF2E3A6B),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Medium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HudChip(label = "得分", value = "${reward.score}", accent = Color(0xFF6C63C9), modifier = Modifier.weight(1f))
                HudChip(label = "心情", value = "+${reward.moodDelta}", accent = Color(0xFFF2729F), modifier = Modifier.weight(1f))
                HudChip(label = "亲密", value = "+${reward.intimacyDelta}", accent = Color(0xFF4C95E8), modifier = Modifier.weight(1f))
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onPlayAgain,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("再来一局")
        }
        Button(
            onClick = onDismiss,
            modifier = Modifier.weight(1.3f),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6C63C9))
        ) {
            Text("收下星星", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HudChip(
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
