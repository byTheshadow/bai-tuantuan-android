package com.baituantuan.pet.ui

import android.util.Log
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import com.baituantuan.pet.data.AiConfig
import com.baituantuan.pet.data.PetState
import com.baituantuan.pet.data.UserSchedule
import com.baituantuan.pet.data.buildAiSystemPrompt
import com.baituantuan.pet.engine.OpenAiCompatibleGateway
import com.baituantuan.pet.engine.AiConversationMemory
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import java.util.UUID

private val ChatInk = Color(0xFF44386E)
private val ChatSub = Color(0xFF817A9D)
private val ChatPink = Color(0xFFF28DB5)
private val ChatBlue = Color(0xFF79B8EF)
private val ChatViolet = Color(0xFF8A7AD9)
private val ChatMint = Color(0xFF62C5AD)
private const val MAX_VISIBLE_MESSAGES = 100
private const val MAX_INPUT_CHARS = 4000

private data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String,
    val text: String,
    val pending: Boolean = false,
    val fallback: Boolean = false
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    config: AiConfig,
    gateway: OpenAiCompatibleGateway,
    localReply: (String) -> String,
    onDismiss: () -> Unit,
    userName: String? = null,
    petState: PetState = PetState(),
    schedule: UserSchedule = UserSchedule(),
    weatherCity: String = "",
    soundEnabled: Boolean = true,
    hapticEnabled: Boolean = true
) {
    var input by remember { mutableStateOf("") }
    var messages by remember {
        mutableStateOf(AiConversationMemory.snapshot().map { ChatMessage(id = it.id, role = it.role, text = it.content) })
    }
    var selected by remember { mutableStateOf<ChatMessage?>(null) }
    var sending by remember { mutableStateOf(false) }
    var undoJob by remember { mutableStateOf<Job?>(null) }
    var composerHeightPx by remember { mutableStateOf(0) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val snackbarBottomPadding = with(LocalDensity.current) { composerHeightPx.toDp() + 8.dp }

    fun conversation(): List<OpenAiCompatibleGateway.ChatTurn> = buildList {
        add(OpenAiCompatibleGateway.ChatTurn("system", buildAiSystemPrompt(config, userName, petState, schedule, weatherCity, soundEnabled, hapticEnabled)))
        AiConversationMemory.snapshot().forEach { add(it) }
    }

    fun send(text: String, replaceId: String? = null) {
        val clean = text.trim().take(MAX_INPUT_CHARS)
        if (clean.isBlank() || sending) return
        if (replaceId != null && messages.none { it.id == replaceId }) return
        if (replaceId != null) { undoJob?.cancel(); snackbar.currentSnackbarData?.dismiss() }
        sending = true
        input = ""
        val user = if (replaceId == null) ChatMessage(role = "user", text = clean) else null
        val pending = ChatMessage(id = replaceId ?: UUID.randomUUID().toString(), role = "assistant", text = "", pending = true)
        val previousAssistant = messages.firstOrNull { it.id == replaceId }?.text
        messages = (if (replaceId == null) messages + listOfNotNull(user, pending) else messages.map { if (it.id == replaceId) pending else it }).takeLast(MAX_VISIBLE_MESSAGES)
        // A retry uses only the visible history preceding that answer, not later turns.
        val retryTurns: List<OpenAiCompatibleGateway.ChatTurn>? = if (replaceId == null) null else buildList<OpenAiCompatibleGateway.ChatTurn> {
            add(OpenAiCompatibleGateway.ChatTurn("system", buildAiSystemPrompt(config, userName, petState, schedule, weatherCity, soundEnabled, hapticEnabled)))
            addAll(messages.takeWhile { it.id != pending.id }.takeLast(20).map { OpenAiCompatibleGateway.ChatTurn(it.role, it.text) })
        }
        scope.launch {
            try {
                AiConversationMemory.withRequestLock {
                    if (replaceId == null) AiConversationMemory.add(OpenAiCompatibleGateway.ChatTurn("user", clean, checkNotNull(user).id))
                    val result = if (config.isReady) gateway.chat(config, retryTurns ?: conversation()) else Result.failure(IllegalStateException("AI 尚未配置"))
                    val answer = result.getOrElse { localReply(clean) }
                    val usedFallback = result.isFailure
                    if (replaceId != null && previousAssistant != null) {
                        AiConversationMemory.replaceAssistant(replaceId, answer)
                    } else {
                        AiConversationMemory.add(OpenAiCompatibleGateway.ChatTurn("assistant", answer, pending.id))
                    }
                    messages = messages.map { if (it.id == pending.id) pending.copy(text = answer, pending = false, fallback = usedFallback) else it }
                }
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                Log.e("AiChatScreen", "Chat request failed", error)
                val answer = runCatching { localReply(clean) }
                    .getOrDefault("团团刚刚走神了一下，我们再试一次吧～")
                runCatching {
                    if (replaceId != null && previousAssistant != null) {
                        AiConversationMemory.replaceAssistant(replaceId, answer)
                    } else {
                        AiConversationMemory.add(OpenAiCompatibleGateway.ChatTurn("assistant", answer, pending.id))
                    }
                }.onFailure { memoryError ->
                    Log.e("AiChatScreen", "Failed to store fallback chat reply", memoryError)
                }
                messages = messages.map {
                    if (it.id == pending.id) pending.copy(text = answer, pending = false, fallback = true) else it
                }
            } finally {
                sending = false
            }
        }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.id, messages.lastOrNull()?.text) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFFFF8FB), Color(0xFFEEF6FF), Color(0xFFF5EFFF)))).cloudPolka().imePadding()) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CloudAvatar(size = 40.dp, thinking = sending)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("和团团聊天", color = ChatInk, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(6.dp).background(if (sending) ChatPink else ChatMint, CircleShape))
                                Spacer(Modifier.width(5.dp))
                                Text(if (sending) "团团正在想一想…" else "在线 · 软乎乎的", style = MaterialTheme.typography.labelSmall, color = if (sending) ChatPink else ChatSub)
                            }
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onDismiss) { Text("‹", fontSize = 34.sp, color = ChatInk) } },
                actions = { TextButton(onClick = { undoJob?.cancel(); snackbar.currentSnackbarData?.dismiss(); selected = null; messages = emptyList(); AiConversationMemory.clear() }, enabled = messages.isNotEmpty() && !sending) { Text("清空", color = ChatViolet) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
            config.configurationError?.let { Text(it, modifier = Modifier.padding(horizontal = 16.dp), color = ChatSub, style = MaterialTheme.typography.bodySmall) }
            if (messages.isEmpty()) {
                Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("✦", fontSize = 26.sp, color = ChatPink)
                    Text("团团等你好久啦～", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ChatInk)
                    Text("开心的、烦心的、随便的，团团都会认真听", modifier = Modifier.padding(top = 8.dp), color = ChatSub)
                    Spacer(Modifier.size(24.dp))
                    listOf("摸摸头～", "今天有点累…", "给我讲个小故事吧", "陪我聊一会儿").forEach { topic ->
                        Surface(onClick = { send(topic) }, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = 0.78f), border = BorderStroke(1.dp, Color.White), shadowElevation = 2.dp) {
                            Text(topic, modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp), color = ChatInk, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 15.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp)) {
                    items(messages, key = { it.id }) { message ->
                        val isUser = message.role == "user"
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Bottom) {
                            if (!isUser) CloudAvatar(size = 28.dp, thinking = message.pending)
                            Surface(modifier = Modifier.combinedClickable(enabled = !sending && !isUser && !message.pending, onClick = {}, onLongClick = { selected = message }), shape = RoundedCornerShape(20.dp, 20.dp, if (isUser) 5.dp else 20.dp, if (isUser) 20.dp else 5.dp), color = if (isUser) Color(0xFFE9E1FF) else Color.White, shadowElevation = 2.dp) {
                                Column(Modifier.padding(horizontal = 15.dp, vertical = 11.dp)) {
                                    Text(if (message.pending) "♥  ♥  ♥" else message.text, color = ChatInk, style = MaterialTheme.typography.bodyLarge)
                                    if (message.fallback) Text("本地陪伴语料 · AI 暂不可用", modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.labelSmall, color = ChatSub)
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().onSizeChanged { composerHeightPx = it.height }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = input, onValueChange = { input = it.take(MAX_INPUT_CHARS) }, modifier = Modifier.weight(1f), maxLines = 4, placeholder = { Text("和团团说点什么…", color = ChatSub) }, shape = RoundedCornerShape(22.dp), colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedBorderColor = ChatViolet, unfocusedBorderColor = Color.White, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
                Button(onClick = { send(input) }, enabled = input.isNotBlank() && !sending, modifier = Modifier.size(54.dp), shape = CircleShape, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp), colors = ButtonDefaults.buttonColors(containerColor = ChatPink)) { Text("↑", fontSize = 24.sp) }
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = snackbarBottomPadding))
    }

    selected?.let { message ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("这条回复要怎么处理？", color = ChatInk) },
            text = { Text(message.text, maxLines = 4, color = ChatSub) },
            confirmButton = { TextButton(enabled = !sending && messages.takeWhile { it.id != message.id }.lastOrNull()?.role == "user", onClick = { selected = null; send(messages.takeWhile { it.id != message.id }.lastOrNull()?.text.orEmpty(), message.id) }) { Text("重 roll", color = ChatViolet) } },
            dismissButton = { TextButton(enabled = !sending, onClick = {
                undoJob?.cancel()
                snackbar.currentSnackbarData?.dismiss()
                val removedIndex = messages.indexOfFirst { it.id == message.id }
                val beforeId = messages.getOrNull(removedIndex - 1)?.id
                val afterId = messages.getOrNull(removedIndex + 1)?.id
                val removed = message
                messages = messages.filterNot { it.id == removed.id }
                selected = null
                undoJob = scope.launch {
                    if (snackbar.showSnackbar("已删除这条回复", "撤销") == SnackbarResult.ActionPerformed) {
                        val before = messages.indexOfFirst { it.id == beforeId }
                        val after = messages.indexOfFirst { it.id == afterId }
                        if (before >= 0 || after >= 0 || messages.isEmpty()) {
                            messages = messages.toMutableList().apply {
                                add(if (after >= 0) after else if (before >= 0) before + 1 else 0, removed)
                            }.takeLast(MAX_VISIBLE_MESSAGES)
                        }
                    }
                }
            }) { Text("删除", color = ChatPink) } }
        )
    }
}

@Composable
private fun CloudAvatar(size: androidx.compose.ui.unit.Dp, thinking: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "chat_cloud")
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (thinking) 520 else 1800, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "cloud_bob"
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                translationY = -bob * (if (thinking) 3.dp else 1.dp).toPx()
                rotationZ = if (thinking) (bob - 0.5f) * 10f else 0f
            }
            .shadow(4.dp, CircleShape, spotColor = Color(0x44967FC5))
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFDCEEFF))))
            .border(2.dp, Color(0xFFFFC6DC), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text("☁", fontSize = (size.value * 0.48f).sp, color = Color(0xFFB9A8EF))
    }
}

private fun Modifier.cloudPolka(): Modifier = drawBehind {
    drawCircle(
        Brush.radialGradient(listOf(Color(0x66FFD7E8), Color.Transparent)),
        radius = size.width * 0.55f,
        center = androidx.compose.ui.geometry.Offset(size.width * 0.08f, size.height * 0.08f)
    )
    drawCircle(
        Brush.radialGradient(listOf(Color(0x66CCEAFF), Color.Transparent)),
        radius = size.width * 0.55f,
        center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, size.height * 0.16f)
    )
}
