package dev.mobilespeak.mobilespeak

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri

internal enum class LegalDocument(val title: Int, val file: String, private val heading: String) {
    Privacy(R.string.legal_privacy, "privacy-policy", "# Privacy Policy"),
    Terms(R.string.legal_terms, "terms-of-use", "# Terms of Use");

    fun load(context: Context): List<String>? {
        val lines = try {
            context.assets.open("legal/en/$file.md").bufferedReader().useLines { input ->
                input.map(String::trim).filter(String::isNotEmpty).toList()
            }
        } catch (_: java.io.IOException) {
            return null
        }
        if (lines.firstOrNull() != heading || lines.getOrNull(1)?.startsWith("Last updated: ") != true ||
            !lines.last().startsWith("<mailto:") || !lines.last().endsWith(">")) return null
        var section = 0
        lines.forEachIndexed { index, line ->
            if (line.startsWith("## ")) {
                section++
                if (!line.startsWith("## $section. ") || lines.getOrNull(index + 1)?.startsWith("## ") != false) return null
            }
        }
        if (section < 2 || lines[lines.lastIndex - 1] != "## $section. Contact Us") return null
        return lines.drop(1)
    }
}

private val linkStyles = TextLinkStyles(
    style = SpanStyle(color = Palette.accent, textDecoration = TextDecoration.Underline),
    pressedStyle = SpanStyle(color = Palette.accent.copy(alpha = 0.4f)),
)

@Composable
internal fun LegalReader(document: LegalDocument, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var failedLink by remember(document) { mutableStateOf<String?>(null) }
    val lines = remember(document, attempt) { document.load(context) }
    Column(Modifier.fillMaxSize().background(Palette.background).safeDrawingPadding()) {
        SettingsHeader(stringResource(document.title), onBack)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {
            if (lines == null) {
                Text(stringResource(R.string.legal_load_error))
                RetryButton { attempt++ }
            } else SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    lines.forEach { line ->
                        when {
                            line.startsWith("## ") -> Text(line.drop(3), Modifier.padding(top = 12.dp)
                                .semantics { heading() }, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
                            line.endsWith(">") && (line.startsWith("<https://") || line.startsWith("<mailto:")) -> {
                                val url = line.removeSurrounding("<", ">")
                                if (failedLink == url) {
                                    Text(stringResource(R.string.legal_link_error), lineHeight = 25.sp)
                                    Text(url.removePrefix("mailto:"), lineHeight = 25.sp)
                                } else Text(buildAnnotatedString {
                                    withLink(LinkAnnotation.Url(url, linkStyles) {
                                        val action = if (url.startsWith("mailto:")) Intent.ACTION_SENDTO else Intent.ACTION_VIEW
                                        failedLink = try {
                                            context.startActivity(Intent(action, url.toUri()))
                                            null
                                        } catch (_: android.content.ActivityNotFoundException) {
                                            url
                                        } catch (_: SecurityException) {
                                            url
                                        }
                                    }) { append(url.removePrefix("mailto:")) }
                                }, lineHeight = 25.sp)
                            }
                            else -> Text(line, lineHeight = 25.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RetryButton(action: () -> Unit) {
    Text(stringResource(R.string.files_retry), Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .clickable(interactionSource = null, indication = RowPressFeedback, role = Role.Button, onClick = action)
        .background(Palette.accent)
        .heightIn(min = 48.dp).padding(8.dp).wrapContentHeight(), textAlign = TextAlign.Center,
        lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
}
