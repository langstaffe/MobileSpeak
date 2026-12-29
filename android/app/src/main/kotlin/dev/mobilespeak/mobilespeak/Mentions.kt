package dev.mobilespeak.mobilespeak

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Transition
import androidx.compose.material3.Surface
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

internal data class MentionRoute(val connection: ServerConnectionTarget, val conversation: String, val id: String)

internal object Mentions {
    val route = MutableStateFlow<MentionRoute?>(null)
    val jump = MutableStateFlow<MentionRoute?>(null)

    fun fromIntent(intent: Intent) {
        val id = intent.getStringExtra("mentionId") ?: return
        val conversation = intent.getStringExtra("conversation") ?: return
        val server = intent.getStringExtra("server") ?: return
        val connection = intent.getStringExtra("connectionId") ?: return
        intent.removeExtra("mentionId")
        route.value = MentionRoute(ServerConnectionTarget(server, connection), conversation, id)
    }

    fun notify(context: Context, event: JSONObject) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val connection = event.optString("connectionId")
        val conversation = event.getString("conversation")
        val tag = "mention-$connection-$conversation"
        val channel = "mentions"
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channel, context.localized(R.string.mentions),
                NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) })
        }
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setData(android.net.Uri.fromParts("mobilespeak", tag, null))
            .putExtra("server", event.getString("server")).putExtra("connectionId", connection)
            .putExtra("conversation", conversation).putExtra("mentionId", event.getString("id"))
        val action = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title = if (event.optString("mention") == "everyone") R.string.mention_everyone else R.string.mention_personal
        val notification = NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_channel_chat)
            .setContentTitle(context.localized(title, event.getString("name"))).setContentText(event.getString("channel"))
            .setSilent(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(action).build()
        try { manager.notify(tag, 3, notification) } catch (_: SecurityException) { /* Permission revoked in flight. */ }
    }
}

internal fun TextFieldValue.deleteMention(old: TextFieldValue, marks: List<DraftMention>): TextFieldValue {
    if (!old.selection.collapsed || composition != null || text.length >= old.text.length) return this
    val end = old.selection.end
    val start = end - (old.text.length - text.length)
    val mark = marks.firstOrNull { it.end == end && start >= it.start } ?: return this
    if (old.text.removeRange(start, end) != text) return this
    return TextFieldValue(old.text.removeRange(mark.start, end), TextRange(mark.start))
}

@Composable
internal fun mentionStyle(marks: List<DraftMention>): VisualTransformation {
    if (marks.isEmpty()) return VisualTransformation.None
    val color = palette.selectionMark
    return remember(color, marks) {
        VisualTransformation { source ->
            val value = buildAnnotatedString {
                append(source)
                marks.filter { it.end <= source.length }.forEach { addStyle(SpanStyle(color), it.start, it.end) }
            }
            TransformedText(value, OffsetMapping.Identity)
        }
    }
}

internal data class MentionOptions(val start: Int, val query: String, val all: Boolean, val members: List<Member>)

internal fun mentionOptions(
    editor: TextFieldValue, marks: List<DraftMention>, ui: SessionUiState, channel: Channel,
): MentionOptions? {
    if (!editor.selection.collapsed || editor.composition != null) return null
    val end = editor.selection.end
    val start = editor.text.lastIndexOf('@', end - 1)
    if (start < 0 || end - start > 129 || (start > 0 && !editor.text[start - 1].isWhitespace()) ||
        marks.any { start in it.start until it.end }) return null
    val query = editor.text.substring(start + 1, end)
    if ('\n' in query) return null
    val all = "everyone".contains(query, ignoreCase = true)
    val members = ui.snapshot.clients.filter { it.channel == channel.id && it.id != ui.snapshot.ownClient &&
        !it.uid.isNullOrEmpty() && !ui.isBlocked(it.uid) && it.name.contains(query, ignoreCase = true) }
    if (!all && members.isEmpty()) return null
    return MentionOptions(start, query, all, members)
}

@Composable
internal fun MentionPicker(
    editor: TextFieldValue, transition: Transition<MentionOptions?>,
    onPick: (TextFieldValue, DraftMention) -> Unit,
) {
    transition.AnimatedContent(
        contentKey = { it != null }, contentAlignment = Alignment.BottomCenter,
        transitionSpec = {
            val bottom = TransformOrigin(.5f, 1f)
            val enter = tween<Float>(150, easing = LinearOutSlowInEasing)
            val exit = tween<Float>(120, easing = LinearOutSlowInEasing)
            ((fadeIn(enter) + scaleIn(enter, .94f, bottom)) togetherWith
                (fadeOut(exit) + scaleOut(exit, .94f, bottom))).using(null)
        }
    ) { displayed ->
        if (displayed != null) {
            val (start, query, all, members) = displayed
            fun select(peer: Member?) {
                if (transition.targetState != displayed) return
                val label = "@" + (peer?.name ?: "everyone")
                val mark = DraftMention(start, start + label.length, peer?.id ?: 0L, peer?.uid ?: "_")
                onPick(TextFieldValue(editor.text.replaceRange(start, editor.selection.end, "$label "), TextRange(mark.end + 1)), mark)
            }
            key(query) {
                Surface(
                    modifier = Modifier.widthIn(max = 756.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                        .heightIn(max = 198.dp),
                    shape = palette.cardShape, color = palette.card,
                    shadowElevation = if (palette.material) 6.dp else 4.dp,
                ) {
                    LazyColumn {
                        if (all) item(key = "_") { MentionOption(null) { select(null) } }
                        items(members, key = { it.id }) { peer -> MentionOption(peer) { select(peer) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun MentionOption(peer: Member?, choose: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(interactionSource = null,
        indication = if (palette.material) ripple() else ToolbarPressFeedback, role = Role.Button, onClick = choose)
        .heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (peer == null) Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            Icon(UiIcons.People, null, Modifier.size(21.dp), tint = palette.text)
        } else Avatar(peer.name, peer.avatarPath, peer.speaking, 30, peer, accessible = false)
        Column {
            Text(peer?.name ?: "@everyone", style = AppTypography.body.copy(fontWeight = FontWeight.SemiBold),
                color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (peer == null) Text(stringResource(R.string.mention_all_hint), style = AppTypography.caption,
                color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
