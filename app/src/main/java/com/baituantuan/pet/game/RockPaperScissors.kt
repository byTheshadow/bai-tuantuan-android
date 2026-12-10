package com.baituantuan.pet.game

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baituantuan.pet.R
import com.baituantuan.pet.engine.AndroidFeedbackPlayer
import kotlinx.coroutines.delay
import kotlin.random.Random

enum class RpsChoice(val emoji: String, val label: String) {
    ROCK("✊", "石头"),
    SCISSORS("✌️", "剪刀"),
    PAPER("🖐", "布")
}

enum class RpsOutcome { WIN, DRAW, LOSE }

data class RpsReward(
    val score: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val bestStreak: Int,
    val moodDelta: Int,
    val intimacyDelta: Int
)

private enum class RpsPhase { READY, PLAYING, FINISHED }

private fun judgeRps(player: RpsChoice, pet: RpsChoice): RpsOutcome = when {
    player == pet -> RpsOutcome.DRAW
    player == RpsChoice.ROCK && pet == RpsChoice.SCISSORS -> RpsOutcome.WIN
    player == RpsChoice.SCISSORS && pet == RpsChoice.PAPER -> RpsOutcome.WIN
    player == RpsChoice.PAPER && pet == RpsChoice.ROCK -> RpsOutcome.WIN
    else -> RpsOutcome.LOSE
}

private fun calculateRpsReward(
    score: Int,
    wins: Int,
    draws: Int,
    losses: Int,
    bestStreak: Int
): RpsReward {
    val totalRounds = wins + draws + losses
    val moodDelta = when {
        totalRounds <= 0 -> 2
        score >= 16 -> 8
        score >= 8 -> 6
        else -> 4
    }
    val intimacyDelta = when {
        wins >= 6 || score >= 16 -> 3
        totalRounds >= 3 -> 2
        else -> 1
    }
    return RpsReward(
        score = score,
        wins = wins,
        draws = draws,
        losses = losses,
        bestStreak = bestStreak,
        moodDelta = moodDelta,
        intimacyDelta = intimacyDelta
    )
}

@Composable
fun RockPaperScissorsScreen(
    soundEnabled: Boolean = true,
    onFinished: (RpsReward) -> Unit,
    onDismiss: () -> Unit
) {
    val feedback = remember { AndroidFeedbackPlayer() }
    DisposableEffect(feedback) { onDispose { feedback.release() } }
    LaunchedEffect(soundEnabled) {
        feedback.soundEnabled = soundEnabled
    }
    var phase by remember { mutableStateOf(RpsPhase.READY) }
    var seconds by remember { mutableIntStateOf(30) }
    var score by remember { mutableIntStateOf(0) }
    var wins by remember { mutableIntStateOf(0) }
    var draws by remember { mutableIntStateOf(0) }
    var losses by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var roundCount by remember { mutableIntStateOf(0) }
    var playerChoice by remember { mutableStateOf<RpsChoice?>(null) }
    var petChoice by remember { mutableStateOf<RpsChoice?>(null) }
    var lastOutcome by remember { mutableStateOf<RpsOutcome?>(null) }
    var petLine by remember { mutableStateOf("准备好了吗？点下面出拳，石头、剪刀、布！") }
    var bounceTick by remember { mutableIntStateOf(0) }
    var rewardSettled by remember { mutableStateOf(false) }
    var lastReward by remember { mutableStateOf<RpsReward?>(null) }

    val winLines = remember {
        listOf(
            "哇！被你猜中啦，团团甘拜下风～",
            "呜哇你好厉害呀，团团的小爪子输啦！",
            "嘿嘿，这一局算你赢，奖励你一颗小星星 ✦"
        )
    }
    val drawLines = remember {
        listOf(
            "心有灵犀耶！我们出了一样的～",
            "哇，居然平局啦，咱俩好默契呀！",
            "一模一样呢，再来一拳分胜负吧～"
        )
    }
    val loseLines = remember {
        listOf(
            "耶！这一回合是团团小赢一点点～",
            "嘿嘿，团团赢啦！不过还是最喜欢你～",
            "哼哼，团团今天手感超好的哟！"
        )
    }

    var isBouncing by remember { mutableStateOf(false) }
    val petScale by animateFloatAsState(
        targetValue = if (isBouncing) 1.11f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "rpsPetScale"
    )
    LaunchedEffect(bounceTick) {
        if (bounceTick > 0) {
            isBouncing = true
            delay(200L)
            isBouncing = false
        }
    }

    fun startNewGame() {
        seconds = 30
        score = 0
        wins = 0
        draws = 0
        losses = 0
        streak = 0
        bestStreak = 0
        roundCount = 0
        playerChoice = null
        petChoice = null
        lastOutcome = null
        petLine = "准备好了吗？点下面出拳，石头、剪刀、布！"
        rewardSettled = false
        lastReward = null
        phase = RpsPhase.PLAYING
        feedback.play("tap")
    }

    fun finishGame() {
        if (phase == RpsPhase.FINISHED) return
        phase = RpsPhase.FINISHED
        val reward = calculateRpsReward(score, wins, draws, losses, bestStreak)
        lastReward = reward
        if (!rewardSettled) {
            rewardSettled = true
            onFinished(reward)
        }
        feedback.play("success")
    }

    fun playHand(choice: RpsChoice) {
        if (phase != RpsPhase.PLAYING) return
        val choices = RpsChoice.values()
        val pickedByPet = choices[Random.nextInt(choices.size)]
        val outcome = judgeRps(choice, pickedByPet)
        playerChoice = choice
        petChoice = pickedByPet
        lastOutcome = outcome
        roundCount += 1
        bounceTick += 1

        when (outcome) {
            RpsOutcome.WIN -> {
                wins += 1
                score += 2
                streak += 1
                if (streak > bestStreak) bestStreak = streak
                petLine = winLines[roundCount % winLines.size]
                feedback.play("success")
            }
            RpsOutcome.DRAW -> {
                draws += 1
                score += 1
                petLine = drawLines[roundCount % drawLines.size]
                feedback.play("tap")
            }
            RpsOutcome.LOSE -> {
                losses += 1
                streak = 0
                petLine = loseLines[roundCount % loseLines.size]
                feedback.play("pout")
            }
        }
    }

    LaunchedEffect(phase) {
        if (phase != RpsPhase.PLAYING) return@LaunchedEffect
        while (seconds > 0 && phase == RpsPhase.PLAYING) {
            delay(1000L)
            if (phase == RpsPhase.PLAYING) {
                seconds -= 1
            }
        }
        if (phase == RpsPhase.PLAYING && seconds <= 0) {
            finishGame()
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
            color = Color(0xFFFFFCFE),
            border = BorderStroke(1.5.dp, Color(0xFFFFD8E8)),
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
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = "✊✌️🖐 和团团猜拳",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E3A6B)
                        )
                        Text(
                            text = when (phase) {
                                RpsPhase.READY -> "30 秒轻松解压小游戏，和团团比比默契"
                                RpsPhase.PLAYING -> "点下面的手势出拳，赢 +2 分 · 平 +1 分"
                                RpsPhase.FINISHED -> "这一局猜拳玩得好开心呀"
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
                    RpsPhase.READY -> {
                        RpsReadyStage(
                            onStart = { startNewGame() },
                            onDismiss = onDismiss
                        )
                    }
                    RpsPhase.PLAYING -> {
                        RpsPlayingStage(
                            seconds = seconds,
                            score = score,
                            wins = wins,
                            draws = draws,
                            losses = losses,
                            streak = streak,
                            playerChoice = playerChoice,
                            petChoice = petChoice,
                            lastOutcome = lastOutcome,
                            petLine = petLine,
                            petScale = petScale,
                            onChoose = { playHand(it) },
                            onFinishEarly = { finishGame() },
                            onDismiss = onDismiss
                        )
                    }
                    RpsPhase.FINISHED -> {
                        val reward = lastReward ?: calculateRpsReward(score, wins, draws, losses, bestStreak)
                        RpsFinishedStage(
                            reward = reward,
                            onReplay = { startNewGame() },
                            onDismiss = onDismiss
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RpsReadyStage(
    onStart: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFFFF5FA),
        border = BorderStroke(1.dp, Color(0xFFFFD6E7))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.pet_curious),
                contentDescription = "白团团准备猜拳",
                modifier = Modifier.size(116.dp),
                contentScale = ContentScale.Fit
            )
            Text(
                text = "石头、剪刀、布！",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2E3A6B)
            )
            Text(
                text = "每局 30 秒，随时点选 ✊ ✌️ 🖐 和白团团出拳。\n赢一回合 +2 分，平局也有 +1 默契分，结算时团团的心情和亲密度都会提升哦～",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF6B7399),
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFFD6DFF5))
        ) {
            Text("先不玩啦", color = Color(0xFF6B7399), fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = onStart,
            modifier = Modifier.weight(1.4f),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2729F))
        ) {
            Text("开始猜拳 ✊", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RpsPlayingStage(
    seconds: Int,
    score: Int,
    wins: Int,
    draws: Int,
    losses: Int,
    streak: Int,
    playerChoice: RpsChoice?,
    petChoice: RpsChoice?,
    lastOutcome: RpsOutcome?,
    petLine: String,
    petScale: Float,
    onChoose: (RpsChoice) -> Unit,
    onFinishEarly: () -> Unit,
    onDismiss: () -> Unit
) {
    // 顶部计分与倒计时条
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RpsMetricPill(
            label = "剩余时间",
            value = "${seconds}s",
            bg = if (seconds <= 6) Color(0xFFFFEEF3) else Color(0xFFEFF7FF),
            accent = if (seconds <= 6) Color(0xFFF2729F) else Color(0xFF5AA6F2),
            modifier = Modifier.weight(1f)
        )
        RpsMetricPill(
            label = "当前得分",
            value = "$score 分",
            bg = Color(0xFFFFF5FA),
            accent = Color(0xFFF2729F),
            modifier = Modifier.weight(1f)
        )
        RpsMetricPill(
            label = if (streak >= 2) "连胜中" else "战绩",
            value = if (streak >= 2) "${streak} 连胜" else "${wins}胜 ${draws}平 ${losses}负",
            bg = Color(0xFFF4F1FF),
            accent = Color(0xFF7C73D6),
            modifier = Modifier.weight(1.15f)
        )
    }

    // 中央对决舞台
    val petDrawable = when (lastOutcome) {
        RpsOutcome.WIN -> R.drawable.pet_shy
        RpsOutcome.DRAW -> R.drawable.pet_curious
        RpsOutcome.LOSE -> R.drawable.pet_excited
        null -> R.drawable.pet_companion
    }
    val outcomeBadgeText = when (lastOutcome) {
        RpsOutcome.WIN -> "你赢啦！+2 分"
        RpsOutcome.DRAW -> "平局默契 +1 分"
        RpsOutcome.LOSE -> "团团赢了这回合～"
        null -> "等待你的出拳"
    }
    val outcomeBadgeColor = when (lastOutcome) {
        RpsOutcome.WIN -> Color(0xFF46B89A)
        RpsOutcome.DRAW -> Color(0xFF5AA6F2)
        RpsOutcome.LOSE -> Color(0xFFF2729F)
        null -> Color(0xFF93A0C2)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFFFF7FB), Color(0xFFF2F8FF))
                )
            )
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White,
                border = BorderStroke(1.dp, outcomeBadgeColor.copy(alpha = 0.35f))
            ) {
                Text(
                    text = outcomeBadgeText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = outcomeBadgeColor
                )
            }

            Image(
                painter = painterResource(id = petDrawable),
                contentDescription = "白团团猜拳表情",
                modifier = Modifier
                    .size(104.dp)
                    .scale(petScale),
                contentScale = ContentScale.Fit
            )

            // 出拳对比行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HandCompareCard(
                    title = "你出的是",
                    choice = playerChoice,
                    bg = Color.White,
                    borderColor = Color(0xFFD6E6FB),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "VS",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF93A0C2)
                )
                HandCompareCard(
                    title = "团团出的是",
                    choice = petChoice,
                    bg = Color.White,
                    borderColor = Color(0xFFFFD6E7),
                    modifier = Modifier.weight(1f)
                )
            }

            // 团团台词气泡
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE6EEFA))
            ) {
                Text(
                    text = petLine,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF2E3A6B),
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    // 底部三枚出拳糖果按钮
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val buttonSpecs = listOf(
            Triple(RpsChoice.ROCK, Color(0xFFFFEFF5), Color(0xFFF2729F)),
            Triple(RpsChoice.SCISSORS, Color(0xFFEFF7FF), Color(0xFF5AA6F2)),
            Triple(RpsChoice.PAPER, Color(0xFFF4F1FF), Color(0xFF7C73D6))
        )
        buttonSpecs.forEach { (choice, bgColor, accentColor) ->
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onChoose(choice) },
                shape = RoundedCornerShape(20.dp),
                color = bgColor,
                border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.4f)),
                shadowElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = choice.emoji, fontSize = 26.sp)
                    Text(
                        text = choice.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }
        }
    }

    // 底部辅助按钮
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0xFFD6DFF5))
        ) {
            Text("退出", color = Color(0xFF6B7399), fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = onFinishEarly,
            modifier = Modifier.weight(1.2f),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C73D6))
        ) {
            Text("提前结算", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HandCompareCard(
    title: String,
    choice: RpsChoice?,
    bg: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF8C98B6)
            )
            Text(
                text = choice?.let { "${it.emoji} ${it.label}" } ?: "？",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2E3A6B)
            )
        }
    }
}

@Composable
private fun RpsMetricPill(
    label: String,
    value: String,
    bg: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF7B86A8)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RpsFinishedStage(
    reward: RpsReward,
    onReplay: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFFFF6FA),
        border = BorderStroke(1.dp, Color(0xFFFFD6E7))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.pet_happy),
                contentDescription = "猜拳结算",
                modifier = Modifier.size(106.dp),
                contentScale = ContentScale.Fit
            )
            Text(
                text = "本局获得 ${reward.score} 分！",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2E3A6B)
            )
            Text(
                text = "胜 ${reward.wins} · 平 ${reward.draws} · 负 ${reward.losses}" +
                    if (reward.bestStreak >= 2) " · 最高 ${reward.bestStreak} 连胜" else "",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF6B7399),
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE6EEFA))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "♥ 心情 +${reward.moodDelta}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF2729F)
                    )
                    Text(
                        text = "♡ 亲密 +${reward.intimacyDelta}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF7C73D6)
                    )
                }
            }
            Text(
                text = "和你猜拳的时间过得好快呀，下次还要一起玩～",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF6B7399),
                textAlign = TextAlign.Center
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFFD6DFF5))
        ) {
            Text("回到团团身边", color = Color(0xFF6B7399), fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = onReplay,
            modifier = Modifier.weight(1.2f),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2729F))
        ) {
            Text("再来一局 ✊", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
