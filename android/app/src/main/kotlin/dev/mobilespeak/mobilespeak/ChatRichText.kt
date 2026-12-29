package dev.mobilespeak.mobilespeak

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private class Run(obj: JSONObject) {
    val text = obj.getString("text")
    val url = obj.getString("url")
    val spoiler = obj.getInt("spoiler")
    val width = obj.optInt("width", 640).coerceIn(1, 640)
    val widthFraction = obj.optInt("widthPercent", 100).coerceIn(1, 100) / 100f
    val height = obj.optInt("height", 480).coerceIn(1, 480)
    val styles = obj.getJSONArray("styles").let { array -> List(array.length()) { array.getString(it) } }
}

private class Block(obj: JSONObject) {
    val kind = obj.getString("kind")
    val meta = obj.getString("meta")
    val runs = obj.getJSONArray("runs").let { array -> List(array.length()) { Run(array.getJSONObject(it)) } }
    val children: List<Block> = blocks(obj.getJSONArray("children"))
}

private fun blocks(array: JSONArray): List<Block> = List(array.length()) { Block(array.getJSONObject(it)) }

private fun Context.copyMessage(text: String) {
    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(null, text))
}

@Composable
internal fun ChatMessageBody(message: ChatMessage, dates: ChatDates) {
    val document = remember(message.text) {
        val bytes = message.text.encodeToByteArray()
        if (bytes.isEmpty() || bytes.size > 16384) emptyList()
        else runCatching { blocks(JSONArray(NativeCore.chatFormat(bytes).decodeToString())) }.getOrDefault(emptyList())
    }
    if (document.isEmpty()) {
        TimedMessage(message, dates)
        return
    }
    val colors = palette
    val ink = if (message.own) colors.onFill else colors.text
    val context = LocalContext.current
    val label = stringResource(R.string.chat_copy_raw)
    key(message.id) {
        var menu by remember { mutableStateOf(false) }
        Box {
            val mentioned = message.mention != null
            val hint = stringResource(R.string.mentions)
            val bubble = Modifier.clip(colors.cardShape)
                .background(if (message.own) colors.fill else colors.card)
                .semantics {
                    if (mentioned) stateDescription = hint
                    onLongClick(label) { menu = true; true }
                }
                .pointerInput(Unit) {
                    // Let text selection, child buttons and scrolling win the gesture.
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (awaitLongPressOrCancellation(down.id) != null) menu = true
                    }
                }
            val runs = document.singleOrNull()?.takeIf { it.kind == "text" }?.runs
            if (runs != null && runs.any { "mention" in it.styles } && runs.all {
                    it.url.isEmpty() && it.spoiler == 0 && (it.styles.isEmpty() || it.styles.toSet() == setOf("mention", "bold"))
                }) {
                val text = buildAnnotatedString {
                    for (run in runs) {
                        if ("mention" in run.styles) {
                            withStyle(SpanStyle(color = if (message.own) ink else colors.selectionMark,
                                fontWeight = FontWeight.Bold)) { append(run.text) }
                        } else append(run.text)
                    }
                }
                TimedMessage(message, dates, text, bubble)
            } else Column(bubble.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CompositionLocalProvider(LocalOwnMessage provides message.own) {
                    ChatBlocks(document, ink)
                }
                Text(dates.time(message.timestamp), Modifier.align(Alignment.End)
                    .clearAndSetSemantics { contentDescription = dates.description(message.timestamp) },
                    style = AppTypography.caption, color = colors.messageTime(message.own))
            }
            AppMenu(menu, { menu = false }) {
                AppMenuItem(R.string.chat_copy_raw) { menu = false; context.copyMessage(message.text) }
            }
        }
    }
}

private val LocalOwnMessage = staticCompositionLocalOf { false }

@Composable
private fun ChatBlocks(blocks: List<Block>, ink: Color, align: TextAlign = TextAlign.Left) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { ChatBlock(it, ink, align) }
    }
}

@Composable
private fun ChatAction(label: String, ink: Color, modifier: Modifier = Modifier, style: TextStyle = AppTypography.footnote.copy(fontWeight = FontWeight.Bold), action: () -> Unit) {
    val clickable = if (palette.material) Modifier.clickable(role = Role.Button, onClick = action)
    else Modifier.clickable(interactionSource = null, indication = ToolbarPressFeedback, role = Role.Button, onClick = action)
    Box(modifier.then(clickable).sizeIn(minWidth = 48.dp, minHeight = 48.dp), contentAlignment = Alignment.Center) {
        Text(label, style = style, color = ink)
    }
}

@Composable
private fun ChatBlock(block: Block, ink: Color, align: TextAlign) {
    val colors = palette
    when (block.kind) {
        "heading", "text" -> ChatParagraph(block, ink, align)
        "rule" -> Spacer(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = .3f)))
        "item" -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(block.meta, Modifier.width(32.dp), color = ink, textAlign = TextAlign.End, style = AppTypography.body)
            ChatBlocks(block.children, ink, align)
        }
        "quote" -> {
            val stripe = when (block.meta) {
                "WARNING", "CAUTION" -> colors.warning
                "TIP" -> colors.green
                else -> colors.selectionMark
            }
            Box(Modifier.background(colors.background)) {
                Spacer(Modifier.matchParentSize().background(stripe))
                Column(Modifier.padding(start = 3.dp).background(colors.background)
                    .padding(start = 7.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (block.meta.isNotEmpty()) Text(block.meta, style = AppTypography.tab, color = stripe)
                    ChatBlocks(block.children, colors.text)
                }
            }
        }
        "code" -> ChatCode(block)
        "details" -> {
            var expanded by remember { mutableStateOf(false) }
            val action = stringResource(if (expanded) R.string.chat_collapse else R.string.chat_expand)
            ChatAction(listOf(block.meta, action).filter { it.isNotEmpty() }.joinToString(" · "), ink,
                style = AppTypography.channel.copy(textDecoration = TextDecoration.Underline)) { expanded = !expanded }
            if (expanded) ChatBlocks(block.children, ink)
        }
        "table" -> Column(Modifier.horizontalScroll(rememberScrollState()).background(colors.border).padding(1.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)) {
            block.children.forEachIndexed { index, row ->
                Row(Modifier.background(if (index == 0) colors.selected else colors.card),
                    horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    row.children.forEach { cell ->
                        Box(Modifier.width(136.dp).padding(8.dp)) { ChatBlock(cell, colors.text, TextAlign.Left) }
                    }
                }
            }
        }
        "image" -> block.runs.firstOrNull()?.let { ChatRemoteImage(it, ink) }
        "align" -> ChatBlocks(block.children, ink, when (block.meta) {
            "center" -> TextAlign.Center
            "right" -> TextAlign.Right
            "justify" -> TextAlign.Justify
            else -> TextAlign.Left
        })
        else -> ChatBlocks(block.children, ink, align)
    }
}

@Composable
private fun ChatParagraph(block: Block, ink: Color, align: TextAlign) {
    val colors = palette
    val context = LocalContext.current
    val reveal = stringResource(R.string.chat_reveal)
    val revealed = remember { mutableStateListOf<Int>() }
    var failed by remember { mutableStateOf<String?>(null) }
    val heading = block.meta.toIntOrNull() ?: 0
    val size = listOf(17, 26, 23, 21, 19, 18, 17)[heading.coerceIn(0, 6)]
    val mentionColor = if (LocalOwnMessage.current) ink else colors.selectionMark
    val text = buildAnnotatedString {
        val hidden = mutableSetOf<Int>()
        val links = TextLinkStyles(style = SpanStyle(color = ink, textDecoration = TextDecoration.Underline),
            pressedStyle = SpanStyle(background = ink.copy(alpha = .2f)))
        block.runs.forEach { run ->
            val s = run.styles
            if (run.spoiler > 0 && run.spoiler !in revealed) {
                if (hidden.add(run.spoiler)) withLink(LinkAnnotation.Clickable("spoiler-${run.spoiler}", links) {
                    revealed.add(run.spoiler)
                }) { withStyle(SpanStyle(background = ink.copy(alpha = .13f))) { append(reveal) } }
                return@forEach
            }
            val shift = when {
                "sup" in s -> BaselineShift.Superscript
                "sub" in s -> BaselineShift.Subscript
                else -> null
            }
            val decorations = buildList {
                if ("underline" in s) add(TextDecoration.Underline)
                if ("strike" in s) add(TextDecoration.LineThrough)
            }
            withStyle(SpanStyle(
                color = if ("mention" in s) mentionColor else Color.Unspecified,
                fontWeight = if ("bold" in s) FontWeight.Bold else null,
                fontStyle = if ("italic" in s) FontStyle.Italic else null,
                fontFamily = if ("mono" in s) FontFamily.Monospace else null,
                fontSize = (size * when { shift != null -> .75f; "mono" in s -> .9f; else -> 1f }).sp,
                baselineShift = shift,
                textDecoration = if (decorations.isEmpty()) null else TextDecoration.combine(decorations),
                background = when {
                    "mark" in s -> colors.warning.copy(alpha = .28f)
                    "mono" in s -> ink.copy(alpha = .13f)
                    else -> Color.Unspecified
                }
            )) {
                if (run.url.isEmpty()) append(run.text)
                else withLink(LinkAnnotation.Url(run.url, links) {
                    val action = if (run.url.startsWith("mailto:")) Intent.ACTION_SENDTO else Intent.ACTION_VIEW
                    try {
                        context.startActivity(Intent(action, Uri.parse(run.url)))
                        failed = null
                    } catch (_: android.content.ActivityNotFoundException) {
                        failed = run.url
                    } catch (_: SecurityException) {
                        failed = run.url
                    }
                }) { append(run.text) }
            }
        }
    }
    SelectionContainer {
        Text(text, Modifier.fillMaxWidth().semantics { if (heading > 0) heading() },
            style = AppTypography.body, fontSize = size.sp, lineHeight = (size + 3).sp, color = ink,
            fontWeight = if (heading > 0) FontWeight.Bold else FontWeight.Normal, textAlign = align)
    }
    failed?.let { SelectionContainer { Text(stringResource(R.string.legal_link_error) + "\n" + it, style = AppTypography.footnote, color = ink) } }
}

@Composable
private fun ChatCode(block: Block) {
    val colors = palette
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val source = remember(block, colors) {
        buildAnnotatedString {
            for (run in block.runs) {
                val style = when (run.styles.firstOrNull()) {
                    "keyword" -> SpanStyle(color = colors.selectionMark)
                    "number" -> SpanStyle(color = colors.warning)
                    "string" -> SpanStyle(color = colors.green)
                    "comment" -> SpanStyle(color = colors.muted)
                    "function" -> SpanStyle(fontWeight = FontWeight.Bold)
                    else -> SpanStyle()
                }
                withStyle(style) { append(run.text) }
            }
        }
    }
    val lines = source.text.count { it == '\n' } + 1
    val count = if (!expanded && lines > 16) 12 else lines
    val visible = if (count == lines) source else source.subSequence(0, source.text.lines().take(count).joinToString("\n").length)
    val code = AppTypography.footnote.copy(fontFamily = FontFamily.Monospace, letterSpacing = 0.sp)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(colors.background)) {
        Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(block.meta.uppercase(), Modifier.weight(1f), maxLines = 1, style = AppTypography.tab, color = colors.muted)
            ChatAction(stringResource(if (copied) R.string.chat_copied else R.string.chat_copy_code), colors.text) {
                context.copyMessage(source.text)
                copied = true
            }
            if (copied) LaunchedEffect(Unit) { delay(1500); copied = false }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text((1..count).joinToString("\n"), Modifier.clearAndSetSemantics { }, style = code,
                color = colors.muted, textAlign = TextAlign.End)
            SelectionContainer { Text(visible, style = code, color = colors.text, softWrap = false) }
        }
        if (lines > 16) ChatAction(stringResource(if (expanded) R.string.chat_collapse else R.string.chat_expand),
            colors.text, Modifier.fillMaxWidth()) { expanded = !expanded }
    }
}

@Composable
private fun ChatRemoteImage(run: Run, ink: Color) {
    val url = remember(run.url) { Uri.parse(run.url) }
    if (url.scheme != "https") return
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val bitmap = image
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), run.text.ifEmpty { url.host },
            Modifier.sizeIn(maxWidth = run.width.dp, maxHeight = run.height.dp).fillMaxWidth(run.widthFraction))
    } else if (loading) {
        CircularProgressIndicator(Modifier.size(32.dp), color = ink)
        LaunchedEffect(run.url) {
            image = withContext(Dispatchers.IO) { runCatching { fetchImage(run.url) }.getOrNull() }
            failed = image == null
            loading = false
        }
    } else {
        val label = stringResource(if (failed) R.string.files_retry else R.string.chat_load_image)
        ChatAction(listOfNotNull(label, url.host, run.text).filter { it.isNotEmpty() }.joinToString(" · "), ink,
            style = AppTypography.subheadline.copy(textDecoration = TextDecoration.Underline)) { loading = true }
    }
}

private fun fetchImage(url: String): Bitmap? {
    val connection = URL(url).openConnection() as HttpsURLConnection
    val limit = 5 * 1024 * 1024
    try {
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.connectTimeout = 12000
        connection.readTimeout = 12000
        if (connection.responseCode != 200 || connection.contentLengthLong > limit ||
            connection.contentType?.startsWith("image/") != true) return null
        val bytes = connection.inputStream.use { input ->
            val buffer = ByteArray(8192)
            val output = ByteArrayOutputStream()
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > limit) return null
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        options.inJustDecodeBounds = false
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize.coerceAtLeast(1) > 1280) {
            options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    } finally {
        connection.disconnect()
    }
}
