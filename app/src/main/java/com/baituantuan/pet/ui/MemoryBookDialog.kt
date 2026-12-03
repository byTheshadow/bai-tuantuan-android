package com.baituantuan.pet.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.draw.rotate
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
import com.baituantuan.pet.data.MemoryBookStats
import com.baituantuan.pet.data.PetState
import com.baituantuan.pet.data.PetStateEngine

private val BookInk = Color(0xFF384166)
private val BookSub = Color(0xFF6E789C)
private val BookPink = Color(0xFFE26493)

private data class PolaroidMemory(
    val imageRes: Int,
    val caption: String,
    val sub: String,
    val tapeColor: Color,
    val tilt: Float
)

@Composable
fun MemoryBookDialog(
    stats: MemoryBookStats,
    petState: PetState,
    userName: String?,
    daysUntilBirthday: Int? = null,
    onDismiss: () -> Unit
) {
    val displayName = userName?.takeIf { it.isNotBlank() } ?: "你"
    var pokeCount by remember { mutableIntStateOf(0) }
    var selectedStampIdx by remember { mutableIntStateOf(-1) }
    var letterOpened by remember { mutableStateOf(false) }

    val petLines = remember(displayName, stats.daysTogether) {
        listOf(
            "点点我呀～团团把我们的每一天都偷偷记在小本子里啦！",
            "嘿嘿，${displayName}已经陪团团度过 ${stats.daysTogether} 天啦～",
            "每一张拍立得我都贴得整整齐齐的！",
            "不管晴天还是下雨，团团都会在这里等你回来呀。"
        )
    }

    val stampWhispers = remember(stats) {
        listOf(
            "被你摸了 ${stats.totalPatCount} 次头啦，每次都软乎乎的～",
            "一共投喂了 ${stats.totalFeedCount} 次小零食，肚肚暖呼呼的！",
            if (stats.bestCatchStarsScore > 0) "接星星最高接了 ${stats.bestCatchStarsScore} 分，你好厉害呀！" else "还没玩过接星星呢，有空一起去接星星吧～",
            if (stats.totalLightDayCount > 0) "一起度过了 ${stats.totalLightDayCount} 次轻松日，回忆都收好啦～" else "每周有两次轻松日，累了就一起去放松一下吧～"
        )
    }

    val polaroids = remember(stats, petState.intimacy) {
        buildList {
            if (stats.totalLightDayCount > 0) {
                add(
                    PolaroidMemory(
                        imageRes = R.drawable.pet_excited,
                        caption = "轻松日小确幸",
                        sub = "共 ${stats.totalLightDayCount} 次美好时光",
                        tapeColor = Color(0xB38CC8FF),
                        tilt = -2f
                    )
                )
            }
            if (petState.intimacy >= 30) {
                add(
                    PolaroidMemory(
                        imageRes = R.drawable.pet_shy,
                        caption = "摸头会脸红了",
                        sub = "亲密「${PetStateEngine.intimacyStageName(petState.intimacy)}」",
                        tapeColor = Color(0xB3FFAFCE),
                        tilt = 1.8f
                    )
                )
            }
            if (stats.totalFeedCount > 0) {
                add(
                    PolaroidMemory(
                        imageRes = R.drawable.pet_watermelon,
                        caption = "甜甜的小投喂",
                        sub = "已收到 ${stats.totalFeedCount} 份心意",
                        tapeColor = Color(0xB3B6A9FF),
                        tilt = -1.6f
                    )
                )
            }
            add(
                PolaroidMemory(
                    imageRes = R.drawable.pet_welcome,
                    caption = "第一次相遇",
                    sub = stats.firstMetDate.ifBlank { "相遇纪念日" },
                    tapeColor = Color(0xB38CE3C8),
                    tilt = 1.5f
                )
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "bookPetFloat")
    val floatY by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "floatY"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(30.dp),
            color = Color(0xFFFFFDF9),
            border = BorderStroke(2.dp, Color.White),
            shadowElevation = 14.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFFFFDF9), Color(0xFFF7FAFF), Color(0xFFFFF6FA))
                        )
                    )
            ) {
                // 左侧手账活页孔装饰
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .padding(start = 7.dp, top = 56.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    repeat(8) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE3ECFA))
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 24.dp, end = 16.dp, top = 16.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 顶部导航
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE3EEFF)),
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = "← 回小客厅",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = BookInk
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFFFF2F7),
                            border = BorderStroke(1.dp, Color(0xFFFFB8D2))
                        ) {
                            Text(
                                text = "✦ 团团的小手账",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = BookPink
                            )
                        }
                    }

                    // 1. 封面拍立得（带和纸胶带 + 可戳团团）
                    Box(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .rotate(-0.7f),
                            shape = RoundedCornerShape(22.dp),
                            color = Color.White,
                            border = BorderStroke(1.5.dp, Color(0xFFF0F5FF)),
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 14.dp, top = 18.dp, bottom = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(92.dp)
                                        .clickable { pokeCount += 1 },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(if (pokeCount % 2 == 1) R.drawable.pet_happy else R.drawable.pet_welcome),
                                        contentDescription = "白团团手账封面",
                                        modifier = Modifier
                                            .size(88.dp)
                                            .offset(y = floatY.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFFFF1D6),
                                        border = BorderStroke(1.dp, Color.White)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text("相遇第", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BookInk)
                                            Text("${stats.daysTogether}", fontSize = 24.sp, fontWeight = FontWeight.Black, color = BookPink)
                                            Text("天", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BookInk)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(13.dp),
                                        color = Color(0xFFF3F9FF),
                                        border = BorderStroke(1.dp, Color(0xFFDCEBFF))
                                    ) {
                                        Text(
                                            text = petLines[pokeCount % petLines.size],
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                                            color = BookInk
                                        )
                                    }
                                    val bdaySuffix = when (daysUntilBirthday) {
                                        null -> ""
                                        0 -> " · 🎂 今天是生日！"
                                        else -> " · 🎂 距生日 ${daysUntilBirthday} 天"
                                    }
                                    Text(
                                        text = "🌱 ${stats.firstMetDate.ifBlank { "相遇纪念日" }} 相遇$bdaySuffix",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BookSub
                                    )
                                }
                            }
                        }
                        // 顶部粉色和纸胶带
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = (-8).dp)
                                .rotate(1.5f)
                                .width(84.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xC8FFB8D2))
                        )
                    }

                    // 2. Q 弹陪伴印章
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("✨ 我们的陪伴印章", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = BookInk)
                        Text("点一点印章试试", style = MaterialTheme.typography.labelSmall, color = BookSub)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        StampBadge("🐾", "${stats.totalPatCount}", "摸摸头", Color(0xFFFFF7FB), Color(0xFFFFB8D2), -2.2f, selectedStampIdx == 0, Modifier.weight(1f)) { selectedStampIdx = 0 }
                        StampBadge("🍓", "${stats.totalFeedCount}", "小投喂", Color(0xFFF5FAFF), Color(0xFFA8D5FF), 1.8f, selectedStampIdx == 1, Modifier.weight(1f)) { selectedStampIdx = 1 }
                        StampBadge("⭐", "${stats.bestCatchStarsScore}", "接星星", Color(0xFFF7F5FF), Color(0xFFC9BEFF), -1.5f, selectedStampIdx == 2, Modifier.weight(1f)) { selectedStampIdx = 2 }
                        StampBadge("☁️", "${stats.totalLightDayCount}", "轻松日", Color(0xFFF3FCF9), Color(0xFF9DE2CB), 2.2f, selectedStampIdx == 3, Modifier.weight(1f)) { selectedStampIdx = 3 }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFFF9E8),
                        border = BorderStroke(1.dp, Color(0xFFFFE4A3))
                    ) {
                        Text(
                            text = if (selectedStampIdx in stampWhispers.indices) "☁️ ${stampWhispers[selectedStampIdx]}" else "💡 点一下上面的小印章，听团团说一句悄悄话～",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF825D24),
                            textAlign = TextAlign.Center
                        )
                    }

                    // 3. 横向拍立得回忆墙
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📸 拍立得回忆墙", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = BookInk)
                        Text("左右滑动翻看 →", style = MaterialTheme.typography.labelSmall, color = BookSub)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        polaroids.forEach { item ->
                            Box(modifier = Modifier.padding(top = 6.dp)) {
                                Surface(
                                    modifier = Modifier
                                        .width(126.dp)
                                        .rotate(item.tilt),
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFEEF4FF)),
                                    shadowElevation = 5.dp
                                ) {
                                    Column(
                                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(82.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Brush.linearGradient(listOf(Color(0xFFEEF7FF), Color(0xFFFFF0F7)))),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Image(
                                                painter = painterResource(item.imageRes),
                                                contentDescription = item.caption,
                                                modifier = Modifier.size(72.dp),
                                                contentScale = ContentScale.Fit
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = item.caption,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = BookInk,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = item.sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BookSub,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = (-5).dp)
                                        .width(32.dp)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(item.tapeColor)
                                )
                            }
                        }
                    }

                    // 4. 页尾火漆小信封
                    Surface(
                        onClick = { letterOpened = !letterOpened },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFFFFF5F9),
                        border = BorderStroke(1.5.dp, Color.White),
                        shadowElevation = 5.dp
                    ) {
                        Column(modifier = Modifier.padding(13.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(Color(0xFFFF96BD), Color(0xFFFF70A6)))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("💌", fontSize = 16.sp)
                                    }
                                    Column {
                                        Text("团团夹在页尾的小纸条", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = BookInk)
                                        Text("贴着粉色火漆印，点一下拆开看看", style = MaterialTheme.typography.labelSmall, color = BookSub)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFFFD2E4))
                                ) {
                                    Text(
                                        text = if (letterOpened) "收起" else "拆开",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookPink
                                    )
                                }
                            }
                            AnimatedVisibility(visible = letterOpened) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFFFC1D9))
                                ) {
                                    Text(
                                        text = "“不管今天是晴天还是下雨，不管忙碌还是放假，只要点开手机，团团都会在这里软乎乎地等你回来呀。${displayName}辛苦啦，要一直照顾好自己哦！” ☁️💗",
                                        modifier = Modifier.padding(12.dp),
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                                        color = BookInk
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StampBadge(
    emoji: String,
    value: String,
    label: String,
    bgColor: Color,
    borderColor: Color,
    tilt: Float,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "stampScale"
    )
    Surface(
        onClick = onClick,
        modifier = modifier
            .scale(scale)
            .rotate(if (selected) 0f else tilt),
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.5.dp, borderColor),
        shadowElevation = if (selected) 5.dp else 2.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(emoji, fontSize = 18.sp)
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.Black, color = BookInk)
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BookSub)
        }
    }
}
