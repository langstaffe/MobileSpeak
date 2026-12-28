package dev.mobilespeak.mobilespeak

import androidx.compose.runtime.retain.retain
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.Indication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

// Kept above the compact destination and the pane. Only navigation identifiers
// are saved to the Bundle, never forms, credentials, or the license catalog.
internal class SettingsNavigation(
    category: String = "appearance", explicit: Boolean = false, document: LegalDocument? = null,
    otherComponents: Boolean = false, component: String? = null,
) {
    var page by mutableStateOf(category)
        private set
    var detail by mutableStateOf(explicit)
    var reading by mutableStateOf(document)
    var showingOthers by mutableStateOf(otherComponents)
    var selected by mutableStateOf(component)

    fun select(category: String) {
        page = category
        detail = true
    }

    fun compactPage(split: Boolean, inSettings: Boolean) = page.takeIf { !split && inSettings && detail }

    companion object {
        val Saver = listSaver<SettingsNavigation, Any>(
            save = { listOf(it.page, it.detail, it.reading?.name.orEmpty(), it.showingOthers, it.selected.orEmpty()) },
            restore = { saved ->
                SettingsNavigation(saved[0] as String, saved[1] as Boolean,
                    LegalDocument.entries.firstOrNull { it.name == saved[2] },
                    saved[3] as Boolean, (saved[4] as String).ifEmpty { null })
            },
        )
    }
}

// Owned by Home, so changing pane hosts never resets an open page.
internal class SettingsDetailState {
    val documents = mutableMapOf<LegalDocument, List<String>>()
    var catalog: LicenseCatalog? = null
    var installConfirmation by mutableStateOf(false)
    private val scrolls = mutableMapOf<String, ScrollState>()
    private val lists = mutableMapOf<String, LazyListState>()
    fun scroll(name: String) = scrolls.getOrPut(name) { ScrollState(0) }
    fun list(name: String) = lists.getOrPut(name) { LazyListState() }
}

internal typealias PaneHeader = @Composable (String, (() -> Unit)?) -> Unit

@Composable
internal fun <T> SettingsChoices(
    options: List<T>,
    title: (T) -> Int,
    selected: (T) -> Boolean,
    compact: Boolean = false,
    classicIndicator: @Composable (Boolean) -> Unit,
    onSelect: (T) -> Unit,
) {
    val material = palette.material
    Column(
        modifier = Modifier.selectableGroup().then(if (material) Modifier else Modifier.clip(palette.cardShape).background(palette.card)),
        verticalArrangement = Arrangement.spacedBy(if (material) ListItemDefaults.SegmentedGap else 0.dp),
    ) {
        options.forEachIndexed { index, option ->
            val checked = selected(option)
            val label = stringResource(title(option))
            val selection = stringResource(if (checked) R.string.selection_selected else R.string.selection_not_selected)
            val action = Modifier.fillMaxWidth().semantics { stateDescription = selection }
                .selectable(checked, interactionSource = null, indication = RowPressFeedback, role = Role.RadioButton) {
                    onSelect(option)
                }
            if (material) {
                // A single selectable parent owns both accessibility and press feedback.
                SegmentedListItem(
                    shapes = ListItemDefaults.segmentedShapes(index, options.size),
                    modifier = action,
                    colors = ListItemDefaults.segmentedColors(
                        containerColor = if (checked) palette.selected else palette.card,
                        contentColor = if (checked) palette.onSelected else palette.text,
                    ),
                    trailingContent = { RadioButton(checked, onClick = null) },
                ) {
                    Text(label, style = AppTypography.body)
                }
            } else {
                if (index > 0) HorizontalDivider(Modifier.padding(start = 16.dp), color = palette.border)
                Row(action.heightIn(min = if (compact) 52.dp else 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f))
                    classicIndicator(checked)
                }
            }
        }
    }
}

@Composable
internal fun SettingsEntry(title: String, value: String? = null, onClickLabel: String = title, pressFeedback: Indication? = RowPressFeedback, grouped: Boolean = false, current: Boolean? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().then(if (grouped) Modifier else Modifier.clip(palette.cardShape))
        .clickable(interactionSource = null, indication = pressFeedback, role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
        .background(if (current == true) palette.selected else palette.card)
        .then(if (current == true && !palette.material) Modifier.border(2.dp, palette.accent, palette.cardShape) else Modifier)
        .semantics {
            if (value != null) stateDescription = value
            if (current != null) selected = current
        }
        .heightIn(min = if (grouped || current != null) 64.dp else 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (value == null) {
            Text(title, Modifier.weight(1f), style = AppTypography.form)
        } else BoxWithConstraints(Modifier.weight(1f)) {
            val measure = rememberTextMeasurer()
            val style = AppTypography.form
            val gap = 8.dp
            val available = with(androidx.compose.ui.platform.LocalDensity.current) { (maxWidth - gap).roundToPx() }
            if (measure.measure(title, style).size.width + measure.measure(value, style).size.width <= available) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(title, style = style)
                    Text(value, color = palette.muted, style = style)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = style)
                    Text(value, color = palette.muted, style = style)
                }
            }
        }
        Icon(UiIcons.ChevronRight, null, Modifier.size(16.dp), tint = palette.muted)
    }
}

@Composable
internal fun SettingsHeader(title: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp)) {
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).size(44.dp)) {
            Icon(UiIcons.Back, stringResource(R.string.action_back), Modifier.size(24.dp), tint = palette.text)
        }
        Text(title, Modifier.align(Alignment.Center).padding(horizontal = 52.dp, vertical = 16.dp), textAlign = TextAlign.Center,
            style = AppTypography.navigationTitle)
    }
}

@Composable
internal fun SettingsDetailPage(
    page: String, onBack: () -> Unit, onModal: (Boolean) -> Unit = {},
    route: SettingsNavigation = rememberSaveable(saver = SettingsNavigation.Saver) { SettingsNavigation() },
    positions: SettingsDetailState = retain { SettingsDetailState() },
    paneHeader: PaneHeader? = null,
) {
    val context = LocalContext.current
    val updates by AppUpdates.state.collectAsStateWithLifecycle()
    var installConfirmation by positions::installConfirmation
    val document = route.reading.takeIf { page == "about" }
    DisposableEffect(installConfirmation) {
        onModal(installConfirmation)
        onDispose { onModal(false) }
    }
    if (document != null) {
        LegalReader(document, route, positions, paneHeader) { route.reading = null }
        return
    }
    val title = stringResource(when (page) { "appearance" -> R.string.settings_appearance; "language" -> R.string.settings_language; "blocked" -> R.string.members_blocked; else -> R.string.settings_about })
    Column(Modifier.fillMaxSize().background(palette.background)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).navigationBarsPadding()) {
        if (paneHeader != null) paneHeader(title, null) else SettingsHeader(title, onBack)
        Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 680.dp).weight(1f)
            .fillMaxWidth().verticalScroll(positions.scroll(page)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            if (page == "appearance") {
                Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 405.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    AppearancePage()
                }
            } else if (page == "blocked") {
                val ui by ClientSession.state.collectAsStateWithLifecycle()
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (ui.blocked.isEmpty()) Text(stringResource(R.string.blocked_empty), Modifier.align(Alignment.CenterHorizontally), color = palette.muted)
                    ui.blocked.forEach { entry ->
                        Row(Modifier.fillMaxWidth().background(palette.card, palette.cardShape).padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val online = if (ui.snapshot.serverId == entry.server) ui.snapshot.onlineMember(entry.uid) else null
                            Avatar(online?.name ?: entry.name, online?.avatarPath, false, 34, accessible = false)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(online?.name ?: entry.name, fontSize = 17.sp)
                                Text(entry.serverName, color = palette.muted, fontSize = 15.sp)
                            }
                            Text(stringResource(R.string.member_unblock), Modifier.widthIn(max = 148.dp).heightIn(min = 44.dp)
                                .clickable(interactionSource = null, indication = ToolbarPressFeedback, role = Role.Button) {
                                    ClientSession.unblock(entry.server, entry.uid)
                                }.wrapContentHeight(), color = palette.disconnect, fontSize = 17.sp)
                        }
                    }
                }
            } else if (page == "language") {
                val selected = AppLanguage.selected()
                SettingsChoices(AppLanguage.entries, { it.title }, { it == selected },
                    classicIndicator = { if (it) Icon(UiIcons.Check, null, Modifier.size(20.dp), tint = palette.accent) },
                    onSelect = { AppLanguage.select(it) })
            } else {
                Column(Modifier.fillMaxWidth().clip(palette.cardShape).background(palette.card)
                    .clickable(interactionSource = null, indication = null, role = Role.Button, onClickLabel = stringResource(R.string.about_browser)) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/langstaffe/MobileSpeak".toUri())) }
                    }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.about_project))
                    Text("https://github.com/langstaffe/MobileSpeak", color = palette.accent, style = AppTypography.callout)
                }
                Column(Modifier.clip(palette.cardShape).background(palette.card)) {
                    LegalDocument.entries.forEach { document ->
                        if (document != LegalDocument.Privacy) HorizontalDivider(Modifier.padding(start = 16.dp), color = palette.border)
                        SettingsEntry(stringResource(document.title), grouped = true) { route.reading = document }
                    }
                }
                Box(Modifier.fillMaxWidth().clip(palette.cardShape).background(palette.card).heightIn(min = 56.dp).padding(16.dp)) {
                    if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.about_version))
                            Text("v" + AppUpdates.installedVersion(), Modifier.align(Alignment.End), color = palette.muted, maxLines = 1)
                        }
                    } else Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.about_version), Modifier.weight(1f))
                        Text("v" + AppUpdates.installedVersion(), color = palette.muted, maxLines = 1)
                    }
                }
                SettingsEntry(stringResource(if (updates.checking) R.string.update_checking else R.string.update_check), pressFeedback = null) { AppUpdates.check(manual = true) }
                updates.result?.let { result ->
                    Text(stringResource(result.message, result.version) + result.detail.takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty(), color = palette.muted)
                    if (result.asset != null && UpdatePolicy.downloadAllowed(updates.download, updates.downloadVersion, result.version)) {
                        Button(onClick = { AppUpdates.download(result) }) { Text(stringResource(R.string.update_download)) }
                    }
                }
                when (updates.download) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.VERIFYING -> Text(stringResource(if (updates.download == DownloadStatus.VERIFYING) R.string.update_verifying else R.string.update_downloading, updates.downloadVersion), color = palette.muted)
                    DownloadStatus.FAILED -> Text(stringResource(updates.downloadError) + updates.detail.takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty(), color = palette.disconnect)
                    DownloadStatus.READY -> {
                        Text(stringResource(R.string.update_downloaded, updates.downloadVersion), color = palette.muted)
                        Button(enabled = !updates.installing, onClick = { installConfirmation = true }) { Text(stringResource(R.string.update_install)) }
                        Text(stringResource(R.string.update_install_permission), color = palette.muted, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    DownloadStatus.NONE -> Unit
                }
            }
        }
    }
    if (installConfirmation) AlertDialog(onDismissRequest = { installConfirmation = false },
        title = { Text(stringResource(R.string.update_install)) }, text = { Text(stringResource(R.string.update_install_warning)) },
        confirmButton = { TextButton(onClick = { installConfirmation = false; AppUpdates.install(context) }) { Text(stringResource(R.string.update_install)) } },
        dismissButton = { TextButton(onClick = { installConfirmation = false }) { Text(stringResource(R.string.action_cancel)) } })
}

@Composable
internal fun UpdatePrompt(suitable: Boolean, manualSuitable: Boolean) {
    val updates by AppUpdates.state.collectAsStateWithLifecycle()
    SideEffect { AppUpdates.suitable = suitable && !updates.installing }
    LaunchedEffect(suitable, manualSuitable, updates.installing, updates.prompt) {
        if (updates.prompt != null && (!suitable || updates.installing || (updates.manual && !manualSuitable))) AppUpdates.dismissPrompt()
    }
    val prompt = updates.prompt
    if (prompt != null && suitable && !updates.installing && (!updates.manual || manualSuitable)) {
        AlertDialog(onDismissRequest = AppUpdates::dismissPrompt,
            title = { Text(stringResource(R.string.update_available, prompt.version)) },
            text = { Text(stringResource(R.string.update_prompt_message)) },
            confirmButton = { TextButton(enabled = UpdatePolicy.downloadAllowed(updates.download, updates.downloadVersion, prompt.version), onClick = { AppUpdates.download(prompt) }) { Text(stringResource(R.string.update_download)) } },
            dismissButton = { TextButton(onClick = AppUpdates::dismissPrompt) { Text(stringResource(R.string.update_later)) } })
    }
}
