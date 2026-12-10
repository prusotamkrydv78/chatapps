package com.example.chatbot

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class Msg(val role: String, val text: String, val id: Long = System.nanoTime())

// ---------- Theme ----------
private val Accent = Color(0xFF0F9D7A)

private val LightColors = lightColorScheme(
    primary = Accent, onPrimary = Color.White,
    background = Color(0xFFF6F5F2), surface = Color.White,
    surfaceVariant = Color(0xFFECEAE5), onSurface = Color(0xFF1C1B19),
    onSurfaceVariant = Color(0xFF6B6862), outline = Color(0xFFDDDAD3)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF3CC79F), onPrimary = Color(0xFF00281D),
    background = Color(0xFF121312), surface = Color(0xFF1B1D1C),
    surfaceVariant = Color(0xFF262928), onSurface = Color(0xFFE8E7E3),
    onSurfaceVariant = Color(0xFF9C9A94), outline = Color(0xFF34373A)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ChatScreen()
                }
            }
        }
    }
}

private val suggestions = listOf(
    "Explain black holes simply",
    "Write a short poem about rain",
    "Give me 3 dinner ideas",
    "How do I learn Kotlin fast?"
)

@Composable
fun ChatScreen() {
    val messages = remember { mutableStateListOf<Msg>() }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current

    fun send(text: String) {
        val q = text.trim()
        if (q.isEmpty() || loading) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        messages.add(Msg("user", q))
        input = ""
        loading = true
        scope.launch {
            val reply = try { askAI(messages.toList()) } catch (e: Exception) { "Error: ${e.message}" }
            messages.add(Msg("assistant", reply))
            loading = false
        }
    }

    LaunchedEffect(messages.size, loading) {
        val count = messages.size + if (loading) 1 else 0
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        TopBar(
            loading = loading,
            canReset = messages.isNotEmpty() && !loading,
            onNewChat = { messages.clear() }
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Crossfade(targetState = messages.isEmpty(), animationSpec = tween(400), label = "empty") { empty ->
                if (empty) {
                    EmptyState(onPick = { send(it) })
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(messages, key = { _, m -> m.id }) { _, m ->
                            MessageBubble(m)
                        }
                        if (loading) item(key = "typing") { TypingBubble() }
                    }
                }
            }
        }

        InputBar(
            value = input,
            onValueChange = { input = it },
            enabled = !loading,
            onSend = { send(input) }
        )
    }
}

@Composable
private fun TopBar(loading: Boolean, canReset: Boolean, onNewChat: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(size = 40, pulsing = loading)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Chat Assistant", fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = c.onSurface)
            AnimatedContent(
                targetState = loading,
                transitionSpec = {
                    (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                },
                label = "status"
            ) { busy ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(7.dp).clip(CircleShape)
                            .background(if (busy) Color(0xFFE0A030) else c.primary)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (busy) "Typing…" else "Online", fontSize = 13.sp, color = c.onSurfaceVariant)
                }
            }
        }
        AnimatedVisibility(
            visible = canReset,
            enter = scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(),
            exit = scaleOut() + fadeOut()
        ) {
            FilledTonalIconButton(onClick = onNewChat) {
                Icon(Icons.Filled.Add, contentDescription = "New chat")
            }
        }
    }
    HorizontalDivider(color = c.outline.copy(alpha = 0.6f))
}

@Composable
private fun Avatar(size: Int, pulsing: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val t = rememberInfiniteTransition(label = "avatar")
    val pulse by t.animateFloat(
        1f, 1.12f,
        infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    Box(
        Modifier.size(size.dp).scale(if (pulsing) pulse else 1f)
            .clip(CircleShape).background(c.primary),
        contentAlignment = Alignment.Center
    ) {
        Text("AI", color = c.onPrimary, fontWeight = FontWeight.Bold, fontSize = (size * 0.36f).sp)
    }
}

@Composable
private fun EmptyState(onPick: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    val float by rememberInfiniteTransition(label = "float").animateFloat(
        -6f, 6f, infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "f"
    )

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimatedVisibility(shown, enter = scaleIn(spring(dampingRatio = 0.45f)) + fadeIn()) {
            Box(Modifier.graphicsLayer { translationY = float }) { Avatar(size = 72) }
        }
        Spacer(Modifier.height(20.dp))
        AnimatedVisibility(shown, enter = fadeIn(tween(500, 150)) + slideInVertically(tween(500, 150)) { 40 }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("How can I help today?", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                Spacer(Modifier.height(6.dp))
                Text("Ask anything, or try one of these:", fontSize = 15.sp, color = c.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(24.dp))
        suggestions.forEachIndexed { i, s ->
            AnimatedVisibility(
                shown,
                enter = fadeIn(tween(400, 300 + i * 90)) +
                        slideInVertically(tween(400, 300 + i * 90, easing = FastOutSlowInEasing)) { 60 }
            ) {
                Text(
                    s,
                    color = c.onSurface,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .padding(vertical = 5.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surface)
                        .border(1.dp, c.outline, RoundedCornerShape(14.dp))
                        .clickable { onPick(s) }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(m: Msg) {
    val c = MaterialTheme.colorScheme
    val mine = m.role == "user"
    val isError = m.text.startsWith("Error")
    val context = LocalContext.current

    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 300f)) }

    // Assistant replies "type out" progressively
    var visibleChars by remember { mutableIntStateOf(if (mine) m.text.length else 0) }
    LaunchedEffect(m.id) {
        if (!mine) {
            val step = maxOf(1, m.text.length / 120)
            while (visibleChars < m.text.length) {
                visibleChars = minOf(m.text.length, visibleChars + step)
                delay(12)
            }
        }
    }

    val shape = if (mine) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
                else RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)

    Row(
        Modifier.fillMaxWidth().graphicsLayer {
            alpha = anim.value
            translationY = (1f - anim.value) * 40f
            translationX = (1f - anim.value) * (if (mine) 30f else -30f)
            scaleX = 0.9f + 0.1f * anim.value
            scaleY = 0.9f + 0.1f * anim.value
        },
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!mine) { Avatar(size = 28); Spacer(Modifier.width(8.dp)) }
        Box(
            Modifier.widthIn(max = 290.dp).clip(shape)
                .background(
                    when {
                        mine -> c.primary
                        isError -> Color(0xFFFCE4E2)
                        else -> c.surface
                    }
                )
                .then(if (!mine) Modifier.border(1.dp, c.outline, shape) else Modifier)
                .combinedClickable(onClick = {}, onLongClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("message", m.text))
                    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                })
                .padding(horizontal = 15.dp, vertical = 11.dp)
                .animateContentSize()
        ) {
            Text(
                m.text.take(visibleChars),
                color = when { mine -> c.onPrimary; isError -> Color(0xFF9B2C22); else -> c.onSurface },
                fontSize = 15.sp, lineHeight = 22.sp
            )
        }
    }
}

@Composable
private fun TypingBubble() {
    val c = MaterialTheme.colorScheme
    val t = rememberInfiniteTransition(label = "dots")
    Row(verticalAlignment = Alignment.Bottom) {
        Avatar(size = 28, pulsing = true)
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier.clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp))
                .background(c.surface)
                .border(1.dp, c.outline, RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(3) { i ->
                val y by t.animateFloat(
                    0f, 1f,
                    infiniteRepeatable(
                        keyframes {
                            durationMillis = 1200
                            0f at 0
                            1f at 300 using FastOutSlowInEasing
                            0f at 600
                        },
                        initialStartOffset = StartOffset(i * 150)
                    ),
                    label = "dot$i"
                )
                Box(
                    Modifier.size(8.dp)
                        .graphicsLayer { translationY = -y * 10f; alpha = 0.4f + 0.6f * y }
                        .clip(CircleShape).background(c.onSurfaceVariant)
                )
            }
        }
    }
}

@Composable
private fun InputBar(value: String, onValueChange: (String) -> Unit, enabled: Boolean, onSend: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val canSend = value.isNotBlank() && enabled
    val btnScale by animateFloatAsState(if (canSend) 1f else 0.85f, spring(dampingRatio = 0.4f), label = "s")
    val btnColor by animateColorAsState(if (canSend) c.primary else c.surfaceVariant, tween(250), label = "c")
    val iconColor by animateColorAsState(if (canSend) c.onPrimary else c.onSurfaceVariant, tween(250), label = "i")
    val rot by animateFloatAsState(if (canSend) 0f else -30f, spring(dampingRatio = 0.5f), label = "r")

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).border(1.dp, c.outline, RoundedCornerShape(24.dp)),
            placeholder = { Text("Message…", color = c.onSurfaceVariant) },
            maxLines = 5,
            shape = RoundedCornerShape(24.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = c.surface, unfocusedContainerColor = c.surface,
                disabledContainerColor = c.surface,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            )
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(54.dp).scale(btnScale).clip(CircleShape).background(btnColor)
                .clickable(enabled = canSend) { onSend() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = iconColor,
                modifier = Modifier.graphicsLayer { rotationZ = rot }
            )
        }
    }
}

// ---------- API (unchanged) ----------
private val client = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build()

suspend fun askAI(history: List<Msg>): String = withContext(Dispatchers.IO) {
    val msgs = JSONArray()
    msgs.put(JSONObject().put("role", "system").put("content", "You are a helpful assistant."))
    history.filterNot { it.text.startsWith("Error") }.forEach {
        msgs.put(JSONObject().put("role", it.role).put("content", it.text))
    }
    val body = JSONObject()
        .put("model", "gpt-4o-mini")
        .put("messages", msgs)
        .toString()

    val req = Request.Builder()
        .url("https://api.openai.com/v1/chat/completions")
        .header("Authorization", "Bearer ${BuildConfig.API_KEY}")
        .post(body.toRequestBody("application/json".toMediaType()))
        .build()

    client.newCall(req).execute().use { res ->
        val text = res.body?.string().orEmpty()
        if (!res.isSuccessful) return@withContext "Error ${res.code}: $text"
        JSONObject(text).getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content")
    }
}
