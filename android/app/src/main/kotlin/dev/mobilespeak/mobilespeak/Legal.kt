package dev.mobilespeak.mobilespeak

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.saveable.rememberSaveable
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
    Terms(R.string.legal_terms, "terms-of-use", "# Terms of Use"),
    Licenses(R.string.legal_licenses, "licenses", "");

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

private val linkStyles: TextLinkStyles @Composable get() = TextLinkStyles(
    style = SpanStyle(color = palette.accent, textDecoration = TextDecoration.Underline),
    pressedStyle = SpanStyle(color = palette.accent.copy(alpha = 0.4f)),
)

@Composable
internal fun LegalReader(
    document: LegalDocument,
    route: SettingsNavigation = rememberSaveable(saver = SettingsNavigation.Saver) { SettingsNavigation() },
    positions: SettingsDetailState = remember { SettingsDetailState() },
    paneHeader: PaneHeader? = null,
    onBack: () -> Unit,
) {
    if (document == LegalDocument.Licenses) {
        LicenseReader(route, positions, paneHeader, onBack)
        return
    }
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var failedLink by remember(document) { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(palette.background).safeDrawingPadding()) {
        if (paneHeader != null) paneHeader(stringResource(document.title), onBack)
        else SettingsHeader(stringResource(document.title), onBack)
        val lines = remember(document, attempt, positions) {
            positions.documents[document] ?: document.load(context)?.also { positions.documents[document] = it }
        }
        Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 800.dp).fillMaxWidth()
            .verticalScroll(positions.scroll(document.file)).padding(20.dp)) {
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
        .background(palette.fill)
        .heightIn(min = 48.dp).padding(8.dp).wrapContentHeight(), textAlign = TextAlign.Center,
        color = palette.onFill, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
}

internal data class LicenseComponent(val name: String, val sections: List<List<String>>)

internal data class LicenseCatalog(
    val primary: List<LicenseComponent>,
    val others: List<LicenseComponent>,
    val notices: LicenseComponent,
)

private fun readLicenses(json: JSONObject): LicenseCatalog {
    val texts = json.getJSONArray("texts").mapEntries { index ->
        val parts = getJSONArray(index)
        List(parts.length()) { parts.getString(it) }
    }
    fun component(row: JSONObject): LicenseComponent {
        val sections = row.getJSONArray("sections").mapEntries { i ->
            val section = getJSONObject(i)
            texts.getOrNull(section.getInt("id"))
                ?: throw org.json.JSONException("Invalid license reference")
        }
        return LicenseComponent(row.getString("name"), sections)
    }
    fun components(key: String) = json.getJSONArray(key).mapEntries { component(getJSONObject(it)) }
    return LicenseCatalog(components("primary"), components("others"), component(json.getJSONObject("notices")))
}

private fun <T> JSONArray.mapEntries(read: JSONArray.(Int) -> T) = List(length()) { read(it) }

@Composable
private fun LicenseReader(route: SettingsNavigation, positions: SettingsDetailState, paneHeader: PaneHeader?, onBack: () -> Unit) {
    val assets = LocalContext.current.assets
    var attempt by remember { mutableIntStateOf(0) }
    val catalog by produceState(positions.catalog, positions, attempt) {
        if (positions.catalog != null) return@produceState
        value = null
        value = withContext(Dispatchers.IO) {
            try {
                readLicenses(JSONObject(assets.open("licenses.json").bufferedReader().use { it.readText() }))
            } catch (_: java.io.IOException) {
                LicenseCatalog(emptyList(), emptyList(), LicenseComponent("", emptyList()))
            } catch (_: org.json.JSONException) {
                LicenseCatalog(emptyList(), emptyList(), LicenseComponent("", emptyList()))
            }
        }.also { if (it.primary.isNotEmpty()) positions.catalog = it }
    }
    val selected = route.selected
    val showingOthers = route.showingOthers
    val rows = if (showingOthers) catalog?.others else catalog?.primary
    val title = stringResource(if (showingOthers) R.string.legal_other_components else R.string.legal_licenses)
    val notices = catalog?.notices
    val noticesTitle = stringResource(R.string.legal_third_party_notices)
    val detail = if (selected == notices?.name) notices else rows?.firstOrNull { it.name == selected }
    val back = {
        when {
            selected != null -> route.selected = null
            showingOthers -> route.showingOthers = false
            else -> onBack()
        }
    }
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize().background(palette.background).safeDrawingPadding()) {
        val heading = if (selected != null && selected == notices?.name) noticesTitle else selected ?: title
        if (paneHeader != null) paneHeader(heading, back) else SettingsHeader(heading, back)
        val body = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 800.dp).fillMaxSize()
        when {
            rows == null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            rows.isEmpty() -> Column(Modifier.padding(20.dp)) {
                Text(stringResource(R.string.legal_load_error))
                RetryButton { attempt++ }
            }
            detail != null -> LazyColumn(body, state = positions.list("detail:$selected"), contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                detail.sections.forEachIndexed { index, notice ->
                    if (index > 0) item { HorizontalDivider(color = palette.border) }
                    itemsIndexed(notice) { _, part ->
                        SelectionContainer { Text(part, lineHeight = 25.sp) }
                    }
                }
            }
            else -> LazyColumn(body.padding(horizontal = 20.dp), state = positions.list("components:$showingOthers"),
                contentPadding = PaddingValues(vertical = 20.dp)) {
                val entries = if (showingOthers) rows else buildList<LicenseComponent?> {
                    addAll(rows)
                    if (!catalog?.others.isNullOrEmpty()) add(null)
                    if (notices != null) add(notices)
                }
                itemsIndexed(entries) { index, row ->
                    val top = if (index == 0) palette.cardRadius else 0.dp
                    val bottom = if (index == entries.lastIndex) palette.cardRadius else 0.dp
                    Column(Modifier.clip(RoundedCornerShape(top, top, bottom, bottom)).background(palette.card)) {
                        if (index > 0) HorizontalDivider(Modifier.padding(start = 16.dp), color = palette.border)
                        if (row == null) {
                            SettingsEntry(stringResource(R.string.legal_other_components), grouped = true) {
                                route.showingOthers = true
                            }
                        } else {
                            SettingsEntry(if (row === notices) noticesTitle else row.name, grouped = true) {
                                route.selected = row.name
                            }
                        }
                    }
                }
            }
        }
    }
}
