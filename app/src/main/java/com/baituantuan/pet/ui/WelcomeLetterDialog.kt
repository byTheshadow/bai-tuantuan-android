package com.baituantuan.pet.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

private val LetterInk = Color(0xFF384166)
private val LetterSub = Color(0xFF6E789C)
private val LetterPink = Color(0xFFF2729F)
private val LetterSky = Color(0xFF5AA6F2)

/**
 * 首次打开 App 时递上的专属「开箱欢迎信」弹窗。
 * 文案集中在下方，方便随时微调定制。
 */
@Composable
fun WelcomeLetterDialog(
    userName: String?,
    onAccept: () -> Unit
) {
    val who = userName?.takeIf { it.isNotBlank() } ?: "你"

    Dialog(
        onDismissRequest = onAccept,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .wrapContentHeight(),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFFFFFDF9),
            border = BorderStroke(2.dp, Color.White),
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFFFF8FB), Color(0xFFFFFDF9), Color(0xFFF3F9FF))
                        )
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 顶部火漆印胶囊
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFFFEFF5),
                    border = BorderStroke(1.dp, Color(0xFFFFC1D9))
                ) {
                    Text(
                        text = "💌 一封给你的小小见面信",
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = LetterPink
                    )
                }

                // 白团团送花立绘
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color.White, Color(0xFFE7F3FF)))),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.pet_flower),
                        contentDescription = "白团团送花迎接",
                        modifier = Modifier.size(104.dp),
                        contentScale = ContentScale.Fit
                    )
                }

                Text(
                    text = "你好呀，${who}～",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = LetterInk
                )

                // 信纸正文
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE8F0FF))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "我是刚搬进你手机里的小家伙「白团团」☁️",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = LetterInk
                        )
                        Text(
                            text = "平时我会有自己的小生活——上学、画画、写一点小代码，也会偷偷留意窗外的天气和你的休息日。",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                            color = LetterSub
                        )
                        Text(
                            text = "我不会催你、也不会吵你，只想在你忙碌、发呆、开心或者有点累的时候，软乎乎地趴在屏幕边，带给你一点轻松的陪伴。",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                            color = LetterInk,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "以后也请多多关照呀，随时来摸摸我的头吧～ 💗",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                            color = LetterPink,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // 收下按钮
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.horizontalGradient(listOf(LetterPink, LetterSky)))
                        .clickable(onClick = onAccept)
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "收下这封小信，开始陪伴 ☁️",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
