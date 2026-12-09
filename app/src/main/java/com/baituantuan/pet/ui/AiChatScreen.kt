package com.baituantuan.pet.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baituantuan.pet.data.AiConfig
import com.baituantuan.pet.engine.OpenAiCompatibleGateway
import kotlinx.coroutines.launch
import java.util.UUID

private val ChatInk = Color(0xFF44386E)
private val ChatSub = Color(0xFF817A9D)
private val ChatPink = Color(0xFFF28DB5)
private val ChatViolet = Color(0xFF8A7AD9)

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
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(emptyList<ChatMessage>()) }
    var selected by remember { mutableStateOf<ChatMessage?>(null) }
    var sending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    fun conversation(): List<OpenAiCompatibleGateway.ChatTurn> = buildList {
        add(OpenAiCompatibleGateway.ChatTurn("system", config.persona + "\n用户的称呼是「${config.userName.ifBlank { "你" }}」。"))
        messages.filter { !it.pending }.takeLast(20).forEach { add(OpenAiCompatibleGateway.ChatTurn(it.role, it.text)) }
    }

    fun send(text: String, replaceId: String? = null) {
        val clean = text.trim()
        if (clean.isBlank() || sending) return
        sending = true
        input = ""
        val user = if (replaceId == null) ChatMessage(role = "user", text = clean) else null
        val pending = ChatMessage(role = "assistant", text = "", pending = true)
        messages = if (replaceId == null) messages + listOfNotNull(user, pending) else messages.map { if (it.id == replaceId) pending else it }
        scope.launch {
            val result = if (config.isReady) gateway.chat(config, conversation()) else Result.failure(IllegalStateException("AI 尚未配置"))
            val answer = result.getOrElse { localReply(clean) }
            val usedFallback = result.isFailure
            messages = messages.map { if (it.id == pending.id) pending.copy(text = answer, pending = false, fallback = usedFallback) else it }
            sending = false
        }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFFFF5FB), Color(0xFFF0F2FF)))) .imePadding()) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(Modifier.size(38.dp), shape = CircleShape, color = Color.White, shadowElevation = 2.dp) { Box(contentAlignment = Alignment.Center) { Text("☁", fontSize = 20.sp) } }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("和团团聊天", color = ChatInk, fontWeight = FontWeight.Bold)
                            Text(if (sending) "团团正在想一想…" else "在线 · 软乎乎的", style = MaterialTheme.typography.labelSmall, color = if (sending) ChatPink else ChatSub)
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onDismiss) { Text("‹", fontSize = 34.sp, color = ChatInk) } },
                actions = { TextButton(onClick = { messages = emptyList() }, enabled = messages.isNotEmpty() && !sending) { Text("清空", color = ChatViolet) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
            if (messages.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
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
                            if (!isUser) Text("☁", modifier = Modifier.padding(end = 6.dp), fontSize = 20.sp)
                            Surface(modifier = Modifier.combinedClickable(enabled = !isUser && !message.pending, onClick = {}, onLongClick = { selected = message }), shape = RoundedCornerShape(20.dp, 20.dp, if (isUser) 5.dp else 20.dp, if (isUser) 20.dp else 5.dp), color = if (isUser) Color(0xFFE9E1FF) else Color.White, shadowElevation = 2.dp) {
                                Column(Modifier.padding(horizontal = 15.dp, vertical = 11.dp)) {
                                    Text(if (message.pending) "♥  ♥  ♥" else message.text, color = ChatInk, style = MaterialTheme.typography.bodyLarge)
                                    if (message.fallback) Text("本地陪伴语料 · 网络暂时没接上", modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.labelSmall, color = ChatSub)
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), maxLines = 4, placeholder = { Text("和团团说点什么…", color = ChatSub) }, shape = RoundedCornerShape(22.dp), colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedBorderColor = ChatViolet, unfocusedBorderColor = Color.White, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
                Button(onClick = { send(input) }, enabled = input.isNotBlank() && !sending, modifier = Modifier.size(54.dp), shape = CircleShape, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp), colors = ButtonDefaults.buttonColors(containerColor = ChatPink)) { Text("↑", fontSize = 24.sp) }
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    selected?.let { message ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("这条回复要怎么处理？", color = ChatInk) },
            text = { Text(message.text, maxLines = 4, color = ChatSub) },
            confirmButton = { TextButton(onClick = { selected = null; send(messages.getOrNull(messages.indexOf(message) - 1)?.text.orEmpty(), message.id) }) { Text("重 roll", color = ChatViolet) } },
            dismissButton = { TextButton(onClick = {
                val removedIndex = messages.indexOfFirst { it.id == message.id }
                val removed = message
                messages = messages.filterNot { it.id == removed.id }
                selected = null
                scope.launch {
                    if (snackbar.showSnackbar("已删除这条回复", "撤销") == SnackbarResult.ActionPerformed) {
                        messages = messages.toMutableList().apply { add(removedIndex.coerceIn(0, size), removed) }
                    }
                }
            }) { Text("删除", color = ChatPink) } }
        )
    }
}
