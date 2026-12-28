package dev.mobilespeak.mobilespeak

import androidx.compose.runtime.retain.retain
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.util.UUID

internal data class PokeNotice(val connection: ServerConnectionTarget, val uid: String,
    val name: String, val text: String, val feedback: Boolean, val count: Int = 1, val id: String = UUID.randomUUID().toString())

internal object Pokes {
    val haptics = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val queue = MutableStateFlow<List<PokeNotice>>(emptyList())
    val route = MutableStateFlow<PokeNotice?>(null)
    val result = MutableStateFlow<Pair<String, String>?>(null)

    fun fromIntent(intent: Intent) {
        val uid = intent.getStringExtra("pokeUid") ?: return
        val server = intent.getStringExtra("pokeServer") ?: return
        val connection = intent.getStringExtra("pokeConnection") ?: return
        intent.removeExtra("pokeUid")
        route.value = PokeNotice(ServerConnectionTarget(server, connection), uid, "", "", false)
    }

    fun receive(context: Context, event: JSONObject, active: Boolean) {
        val notice = PokeNotice(ServerConnectionTarget(event.getString("server"), event.getString("connectionId")),
            event.getString("uid"), event.getString("name"), event.getString("text"), event.optBoolean("feedback"))
        if (!active) {
            notify(context, notice)
            return
        }
        if (notice.feedback) haptics.tryEmit(Unit)
        if (!event.optBoolean("notify", true)) return
        queue.update { old ->
            val i = old.indexOfFirst { it.uid == notice.uid && it.connection == notice.connection }
            if (i < 0) (old + notice).take(12)
            else old.toMutableList().apply { set(i, notice.copy(count = old[i].count + 1)) }
        }
    }

    private fun notify(context: Context, notice: PokeNotice) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = if (notice.feedback) "poke-feedback" else "poke"
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channel, context.localized(R.string.poke), if (notice.feedback) NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
                enableVibration(notice.feedback)
                if (notice.feedback) vibrationPattern = longArrayOf(0, 30)
            })
        }
        val tag = "poke-" + notice.connection.connectionId + "-" + notice.uid
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setData(android.net.Uri.fromParts("mobilespeak", tag, null))
            .putExtra("pokeUid", notice.uid).putExtra("pokeConnection", notice.connection.connectionId)
            .putExtra("pokeServer", notice.connection.serverId)
        val action = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_poke)
            .setContentTitle(context.localized(R.string.poke_received, notice.name)).setContentText(notice.text.take(180))
            .apply {
                if (!notice.feedback) setSilent(true)
                else if (Build.VERSION.SDK_INT < 26) setVibrate(longArrayOf(0, 30))
            }.setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(action).build()
        try { manager.notify(tag, 2, notification) } catch (_: SecurityException) { /* Permission revoked in flight. */ }
    }
}

@Composable
internal fun PokeDialog(target: MemberTarget, ui: SessionUiState, close: (Boolean) -> Unit) {
    var note by retain(target.connection.connectionId, target.member.volumeToken) { mutableStateOf("") }
    var request by retain { mutableStateOf<String?>(null) }
    var error by retain { mutableIntStateOf(0) }
    val result by Pokes.result.collectAsStateWithLifecycle()
    val valid = target.matches(ui.snapshot) && !ui.isBlocked(target.member.uid)
    LaunchedEffect(result, request) {
        val pending = request ?: return@LaunchedEffect
        if (result?.first != pending) {
            delay(32_000)
            if (Pokes.result.value?.first == pending) return@LaunchedEffect
        }
        request = null
        error = when (result?.takeIf { it.first == pending }?.second) {
            "sent" -> { close(true); return@LaunchedEffect }
            "length" -> R.string.chat_message_too_long
            "permission" -> R.string.poke_denied
            "cooldown" -> R.string.poke_cooldown
            "changed" -> R.string.error_user_connection_changed
            null, "unconfirmed" -> R.string.error_message_unconfirmed_after_reconnect
            else -> R.string.error_message_send_failed
        }
    }
    AlertDialog(onDismissRequest = { if (request == null) close(false) },
        title = { Text(stringResource(R.string.poke)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(target.member.name)
                OutlinedTextField(note, { note = it; error = 0 }, enabled = request == null, singleLine = true,
                    placeholder = { Text(stringResource(R.string.poke_note)) })
                val reason = if (!valid) R.string.error_user_connection_changed else error
                if (reason != 0) Text(stringResource(reason), color = palette.disconnect)
            }
        },
        dismissButton = { TextButton(enabled = request == null, onClick = { close(false) }) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            TextButton(enabled = valid && request == null, onClick = {
                if (request != null) return@TextButton
                if (note.toByteArray().size > 8192) { error = R.string.chat_message_too_long; return@TextButton }
                val id = UUID.randomUUID().toString()
                if (ClientSession.poke(target, id, note)) request = id else error = R.string.error_message_send_failed
            }) {
                if (request != null) CircularProgressIndicator(Modifier.size(22.dp))
                else Text(stringResource(R.string.poke))
            }
        })
}

// The channel sheet has its own window. Anchor to its viewport, not its bottom edge.
private object BannerPosition : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection,
        popupContentSize: IntSize) = IntOffset((windowSize.width - popupContentSize.width) / 2, 0)
}

@Composable
internal fun PokeSheetBanner(ui: SessionUiState) {
    val queue by Pokes.queue.collectAsStateWithLifecycle()
    if (queue.isNotEmpty()) {
        Popup(popupPositionProvider = BannerPosition, properties = PopupProperties(focusable = false, dismissOnClickOutside = false)) {
            PokeBanner(ui, null)
        }
    }
}

@Composable
internal fun PokeBanner(ui: SessionUiState, conversation: String?) {
    val queue by Pokes.queue.collectAsStateWithLifecycle()
    val item = queue.firstOrNull()
    var visible by remember { mutableStateOf<PokeNotice?>(null) }
    var previous by remember { mutableStateOf<PokeNotice?>(null) }
    fun dismiss(n: PokeNotice) { Pokes.queue.update { list -> list.filterNot { it.id == n.id } } }
    val blocked = ui.isBlocked(item?.uid)
    val inChat = item != null && conversation == "client:" + item.uid
    LaunchedEffect(item, ui.snapshot.serverConnectionTarget, inChat, blocked) {
        visible = null
        val n = item ?: return@LaunchedEffect
        if (ui.snapshot.serverConnectionTarget != n.connection || ui.isBlocked(n.uid)) {
            dismiss(n)
            return@LaunchedEffect
        }
        if (!inChat) {
            previous = n
            visible = n
            delay(4000)
        }
        dismiss(n)
    }
    Box(Modifier.fillMaxWidth().avoidHinge()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .wrapContentWidth().widthIn(max = sheetWidth).padding(horizontal = 12.dp, vertical = 6.dp)) {
        AnimatedVisibility(visible != null, enter = slideInVertically { -it }, exit = slideOutVertically { -it }) {
            val n = visible ?: previous ?: return@AnimatedVisibility
            Surface(shape = RoundedCornerShape(if (palette.material) 28.dp else 22.dp), color = palette.card,
                shadowElevation = 5.dp, modifier = Modifier.pointerInput(n.id) {
                    var y = 0f
                    detectVerticalDragGestures(onDragStart = { y = 0f }, onDragEnd = { if (y < -18.dp.toPx()) dismiss(n) }) { _, dy -> y += dy }
                }) {
                Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable {
                        dismiss(n)
                        Pokes.route.value = n
                    }.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val peer = ui.snapshot.onlineMember(n.uid)
                        Avatar(n.name, peer?.avatarPath, false, 34, peer, accessible = false)
                        Column {
                            Text(stringResource(R.string.poke_received, n.name) + if (n.count > 1) " ×"+n.count else "",
                                fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, color = palette.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (n.text.isNotEmpty()) Text(n.text, fontSize = 13.sp, lineHeight = 18.sp, color = palette.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = { dismiss(n) }) {
                        Icon(UiIcons.Plus, stringResource(R.string.action_close), Modifier.size(20.dp).rotate(45f), tint = palette.text)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PokeHistory(message: ChatMessage) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(UiIcons.Poke, null, Modifier.size(16.dp), tint = palette.muted)
            Text(if (message.own) stringResource(R.string.poke_sent, message.targetName)
                else stringResource(R.string.poke_received, message.senderName),
                color = palette.muted, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
        }
        if (message.text.isNotEmpty()) Text(message.text, color = palette.muted, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
    }
}
