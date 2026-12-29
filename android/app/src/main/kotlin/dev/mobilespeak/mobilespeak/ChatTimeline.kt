package dev.mobilespeak.mobilespeak

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

internal class ChatDates(context: Context, private val locale: Locale, now: Long = System.currentTimeMillis()) {
    private val zone = TimeZone.getDefault()
    private fun formatter(pattern: String) =
        SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, pattern), locale).apply { timeZone = zone }
    private val short = formatter("MMMMd")
    private val full = formatter("yMMMMd")
    private val year = formatter("y")
    private val clock = formatter(if (DateFormat.is24HourFormat(context)) "Hm" else "hm")
    private val today = day(now)
    private val thisYear = year.format(Date(now))

    // Offset each instant separately so a DST transition still counts as one calendar day.
    fun day(ms: Long) = Math.floorDiv(ms + zone.getOffset(ms), 86_400_000L)
    fun time(ms: Long): String = clock.format(Date(ms))
    fun description(ms: Long) = full.format(Date(ms)) + " " + time(ms)

    fun heading(context: Context, ms: Long): String = when (today - day(ms)) {
        0L -> context.getString(R.string.chat_today)
        1L -> context.getString(R.string.chat_yesterday)
        else -> (if (year.format(Date(ms)) == thisYear) short else full).format(Date(ms))
    }

    fun follows(message: ChatMessage?, previous: ChatMessage?): Boolean =
        message != null && previous != null && !message.poke && !previous.poke &&
            message.own == previous.own && message.senderName == previous.senderName &&
            message.senderUid == previous.senderUid && (message.own || message.senderUid.isNotEmpty()) &&
            message.status != "failed" && previous.status != "failed" &&
            message.timestamp - previous.timestamp in 0L until 300_000L && day(message.timestamp) == day(previous.timestamp)
}

@Composable
internal fun rememberChatDates(): ChatDates {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    var dates by remember(context, locale) { mutableStateOf(ChatDates(context, locale)) }
    LifecycleResumeEffect(context, locale) {
        dates = ChatDates(context, locale)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { dates = ChatDates(context, locale) }
        }
        context.registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
        onPauseOrDispose { context.unregisterReceiver(receiver) }
    }
    return dates
}

private class BodyLayout { var result: TextLayoutResult? = null }

@Composable
internal fun TimedMessage(
    message: ChatMessage, dates: ChatDates,
    text: AnnotatedString = AnnotatedString(message.text),
    modifier: Modifier = Modifier.clip(palette.cardShape).background(if (message.own) palette.fill else palette.card),
) {
    val colors = palette
    val bodyLayout = remember { BodyLayout() }
    Layout(
        modifier = modifier,
        content = {
            SelectionContainer {
                Text(text, style = AppTypography.body, color = if (message.own) colors.onFill else colors.text,
                    onTextLayout = { bodyLayout.result = it })
            }
            Text(dates.time(message.timestamp), style = AppTypography.caption, color = colors.messageTime(message.own),
                modifier = Modifier.clearAndSetSemantics { contentDescription = dates.description(message.timestamp) })
        }
    ) { children, constraints ->
        val x = 12.dp.roundToPx()
        val y = 9.dp.roundToPx()
        val inset = 2.dp.roundToPx()
        val available = (constraints.maxWidth - 2 * x).coerceAtLeast(1)
        val limits = Constraints(maxWidth = available)
        val body = children[0].measure(limits)
        val time = children[1].measure(limits)
        // Text reports the actual last line during measurement, including explicit newlines.
        val result = bodyLayout.result
        val end = result?.let { ceil(it.getLineRight(it.lineCount - 1)).toInt() } ?: body.width
        val needed = end + 8.dp.roundToPx() + time.width - inset
        val lineHeight = result?.let { it.getLineBottom(it.lineCount - 1) - it.getLineTop(it.lineCount - 1) } ?: 0f
        val inline = needed <= available && time.height <= lineHeight
        val width = maxOf(body.width, if (inline) needed else time.width) + 2 * x
        val height = body.height + 2 * y + if (inline) 0 else time.height
        layout(width, height) {
            body.place(x, y)
            time.place(width - x - time.width + inset, height - y - time.height + inset)
        }
    }
}
