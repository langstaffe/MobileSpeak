package dev.mobilespeak.mobilespeak

import androidx.compose.runtime.retain.retain
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File

data class FileCacheState(val bytes: Long? = null, val status: String = "idle", val busy: Boolean = false, val error: String? = null, val items: Long = 0) {
    val working get() = status == "loading" || status == "clearing"
    val canClear get() = !busy && !working && bytes != null && (bytes > 0L || items > 0L)
}
internal fun JSONObject.fileCache() = FileCacheState(
    if (isNull("bytes")) null else getLong("bytes"), getString("status"), getBoolean("busy"), stringOrNull("error"), getLong("items"),
)

@Composable internal fun FileCacheSettings(ui: SessionUiState) {
    var confirming by retain { mutableStateOf(false) }
    val refreshed = retain { mutableStateOf(false) }
    LaunchedEffect(ui.fileCache.busy, ui.fileImporting) {
        val idle = !ui.fileCache.busy && !ui.fileImporting
        if (idle && !refreshed.value) ClientSession.refreshFileCache()
        refreshed.value = idle
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.files_cache_storage), style = AppTypography.subheadline)
        Column(Modifier.fillMaxWidth().clip(palette.cardShape).background(palette.card)
            .clickable(role = Role.Button, enabled = ui.fileCache.canClear && !ui.fileImporting && !ui.fileCachePending) { confirming = true }
            .testTag("clear-file-cache").padding(14.dp).heightIn(min = 48.dp),
            verticalArrangement = Arrangement.Center) {
            if (LocalDensity.current.fontScale > 1.4f) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { FileCacheLabel(ui); FileCacheSize(ui) }
            } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FileCacheLabel(ui, Modifier.weight(1f)); FileCacheSize(ui)
            }
        }
        ui.fileCacheMessage?.let { Text(it, Modifier.testTag("file-cache-result"), color = if (ui.fileCache.error == null) palette.muted else palette.disconnect, style = AppTypography.footnote) }
        if (ui.fileCache.status == "failed" || (ui.fileCache.bytes == null && !ui.fileCache.working)) {
            TextButton(onClick = ClientSession::refreshFileCache) { Text(stringResource(R.string.files_cache_reload), style = AppTypography.body) }
        }
    }
    if (confirming) AlertDialog(onDismissRequest = { confirming = false },
        title = { Text(stringResource(R.string.files_cache_confirm_title)) },
        text = { Text(stringResource(R.string.files_cache_confirm_message)) },
        confirmButton = { TextButton(enabled = ui.fileCache.canClear && !ui.fileImporting && !ui.fileCachePending, onClick = { confirming = false; ClientSession.clearFileCache() }) { Text(stringResource(R.string.files_cache_confirm_action), color = palette.disconnect) } },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.action_cancel)) } },
        containerColor = palette.card, titleContentColor = palette.text, textContentColor = palette.text)
}
@Composable private fun FileCacheLabel(ui: SessionUiState, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(stringResource(R.string.files_cache_clear), color = palette.text)
        Text(stringResource(if (ui.fileImporting || ui.fileCache.busy) R.string.files_cache_waiting else R.string.files_cache_subtitle),
            color = palette.muted, style = AppTypography.footnote)
    }
}
@Composable private fun FileCacheSize(ui: SessionUiState) {
    val context = LocalContext.current
    if (ui.fileCache.working || ui.fileCachePending) CircularProgressIndicator(Modifier.size(20.dp))
    else Text(ui.fileCache.bytes?.let(context::localizedFileSize) ?: "—", color = palette.muted, style = AppTypography.callout)
}
data class ChannelFileEntry(val name: String, val size: Long, val timestamp: Long, val directory: Boolean, val icon: String, val localPath: String?)
data class ChannelFileTransfer(val id: Long, val server: String, val channel: Long, val path: String, val name: String,
    val upload: Boolean, val size: Long, val transferred: Long, val status: String, val error: String?, val localPath: String?)
data class ChannelFilesState(val open: Boolean = false, val server: String? = null, val channel: Long? = null,
    val channelName: String? = null, val path: String = "/", val sort: String = "name", val status: String = "idle",
    val error: String? = null, val entries: List<ChannelFileEntry> = emptyList(), val transfers: List<ChannelFileTransfer> = emptyList(),
    val directoryToken: Long? = null, val mutationPending: Boolean = false, val mutationError: ChannelFileMutationError? = null,
    val mutationBlockedNames: Set<String> = emptySet(),
    val canCreateDirectory: Boolean? = null, val canRename: Boolean? = null, val canDelete: Boolean? = null) {
    fun transfer(name: String) = transfers.lastOrNull { it.path == path && it.name == name }
    fun denies(operation: ChannelFileMutation) = when (operation) {
        ChannelFileMutation.CreateDirectory -> canCreateDirectory == false
        ChannelFileMutation.Rename -> canRename == false
        ChannelFileMutation.Delete -> canDelete == false
    }
    fun allows(operation: ChannelFileMutation, name: String? = null) =
        !mutationPending && name !in mutationBlockedNames && (status == "ready" || denies(operation))
}
data class ChannelFileMutationError(val id: Long, val code: String)
data class ChannelFileTarget(
    val server: String, val channel: Long, val path: String, val directoryToken: Long? = null,
    val connection: ServerConnectionTarget? = null,
) {
    fun matches(ui: SessionUiState): Boolean =
        connection != null && ui.channelFiles.open && ui.channelFileTarget == this &&
            ui.snapshot.clients.any { it.id == ui.snapshot.ownClient && it.channel == channel }

    fun command() = JSONObject().put("server", server).put("channel", channel).put("path", path).put("directory", path)
        .put("directoryToken", directoryToken)
}
enum class ChannelFileMutation(val wireName: String, val title: Int, val denied: String) {
    CreateDirectory("create_directory", R.string.files_create_folder, "files_create_denied"),
    Rename("rename", R.string.files_rename, "files_rename_denied"),
    Delete("delete", R.string.action_delete, "files_delete_denied")
}
internal data class ChannelFileMutationPrompt(
    val target: ChannelFileTarget, val operation: ChannelFileMutation, val entry: ChannelFileEntry?
)
internal val SessionUiState.channelFileTarget: ChannelFileTarget?
    get() = channelFiles.run {
        val own = snapshot.clients.firstOrNull { it.id == snapshot.ownClient }
        if (snapshot.status == "connected" && server != null && channel != null &&
            (snapshot.serverId == null || snapshot.serverId == server) && (own == null || own.channel == channel))
            ChannelFileTarget(server, channel, path, directoryToken, snapshot.serverConnectionTarget)
        else null
    }

internal fun JSONObject.channelFiles() = ChannelFilesState(
    getBoolean("open"), stringOrNull("server"), if (isNull("channel")) null else getLong("channel"), stringOrNull("channelName"),
    getString("path"), getString("sort"), getString("status"), stringOrNull("error"),
    getJSONArray("entries").objects().map { ChannelFileEntry(it.getString("name"), it.getLong("size"), it.getLong("timestamp"), it.getBoolean("directory"), it.getString("icon"), it.stringOrNull("localPath")) },
    getJSONArray("transfers").objects().map { ChannelFileTransfer(it.getLong("id"), it.getString("server"), it.getLong("channel"), it.getString("path"), it.getString("name"), it.getBoolean("upload"), it.getLong("size"), it.getLong("transferred"), it.getString("status"), it.stringOrNull("error"), it.stringOrNull("localPath")) },
    directoryToken = if (isNull("directoryToken")) null else getLong("directoryToken"),
    mutationPending = optBoolean("mutationPending"),
    mutationError = optJSONObject("mutationError")?.let { ChannelFileMutationError(it.getLong("id"), it.getString("code")) },
    mutationBlockedNames = optJSONArray("mutationBlockedNames")?.let { names ->
        (0 until names.length()).map(names::getString).toSet()
    }.orEmpty(),
    canCreateDirectory = if (isNull("canCreateDirectory")) null else getBoolean("canCreateDirectory"),
    canRename = if (isNull("canRename")) null else getBoolean("canRename"),
    canDelete = if (isNull("canDelete")) null else getBoolean("canDelete"),
)

@Composable private fun fileIcon(name: String): ImageVector = when(name) {
    "folder" -> UiIcons.Folder
    "file-text" -> UiIcons.FileText
    "file-image" -> UiIcons.FileImage
    "file-audio" -> UiIcons.FileAudio
    "file-archive" -> UiIcons.FileArchive
    else -> UiIcons.File
}
internal fun fileErrorSource(value: String): LocalizedMessage? = when (value) {
    "files_cache_busy" -> LocalizedMessage(R.string.files_cache_busy)
    "files_permission_denied" -> LocalizedMessage(R.string.files_permission_denied)
    "files_invalid_offset" -> LocalizedMessage(R.string.files_invalid_offset)
    "files_unexpected_response" -> LocalizedMessage(R.string.files_unexpected_response)
    "files_disconnected" -> LocalizedMessage(R.string.files_disconnected)
    "files_channel_changed" -> LocalizedMessage(R.string.files_channel_changed)
    "files_timeout" -> LocalizedMessage(R.string.files_timeout)
    "files_invalid_path" -> LocalizedMessage(R.string.files_invalid_path)
    "files_storage_failed" -> LocalizedMessage(R.string.files_storage_failed)
    "files_load_first" -> LocalizedMessage(R.string.files_load_first)
    "files_busy" -> LocalizedMessage(R.string.files_busy)
    "files_changed" -> LocalizedMessage(R.string.files_changed)
    "files_incomplete" -> LocalizedMessage(R.string.files_incomplete)
    "files_exists" -> LocalizedMessage(R.string.files_exists)
    "files_create_denied" -> LocalizedMessage(R.string.files_create_denied)
    "files_rename_denied" -> LocalizedMessage(R.string.files_rename_denied)
    "files_delete_denied" -> LocalizedMessage(R.string.files_delete_denied)
    "files_mutation_busy" -> LocalizedMessage(R.string.files_mutation_busy)
    "files_mutation_exists" -> LocalizedMessage(R.string.files_mutation_exists)
    "files_mutation_transfer" -> LocalizedMessage(R.string.files_mutation_transfer)
    else -> null
}
internal fun android.content.Context.fileError(value: String): String =
    fileErrorSource(value)?.render(languageContext()) ?: value

@Composable private fun DrawerPageHeader(title: String, subtitle: String, onBack: () -> Unit,
                                        onUpload: (() -> Unit)? = null, canUpload: Boolean = false) {
    val density = LocalDensity.current
    val stacked = density.fontScale >= 1.5f
    val titleSize = minOf(17f * density.fontScale, 22f)
    val subtitleSize = minOf(12f * density.fontScale, 16f)
    val actionSize = minOf(14f * density.fontScale, 20f)
    val actionStyle = androidx.compose.ui.text.TextStyle(fontSize = actionSize.sp, lineHeight = (actionSize * 17f / 14f).sp,
        fontWeight = FontWeight.Normal, fontFamily = FontFamily.SansSerif, letterSpacing = 0.sp)
    CompositionLocalProvider(LocalDensity provides Density(density.density, 1f),
        LocalTextStyle provides actionStyle) {
        Layout(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).testTag("drawer-page-header"), content = {
            PressFeedback(ToolbarPressFeedback) { source, feedback, _ ->
                TextButton(interactionSource = source, modifier = feedback.widthIn(min = 64.dp).testTag("drawer-page-back"),
                    onClick = onBack, contentPadding = PaddingValues(2.dp)) {
                    Icon(UiIcons.ChevronRight, null, Modifier.size(18.dp).scale(-1f, 1f))
                    Spacer(Modifier.width(2.dp))
                    Text(stringResource(R.string.action_back), style = actionStyle, maxLines = 1)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, Modifier.fillMaxWidth().testTag("drawer-page-title"), color = palette.text, fontSize = titleSize.sp,
                    lineHeight = (titleSize * 20f / 17f).sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp, textAlign = TextAlign.Center)
                Text(subtitle, Modifier.fillMaxWidth().testTag("drawer-page-subtitle"), color = palette.muted, fontSize = subtitleSize.sp,
                    lineHeight = (subtitleSize * 14f / 12f).sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
            if (onUpload == null) Spacer(Modifier.size(64.dp, 44.dp))
            else PressFeedback(ToolbarPressFeedback) { source, feedback, _ ->
                TextButton(interactionSource = source, modifier = feedback.widthIn(min = 64.dp).testTag("files-upload"),
                    onClick = onUpload, enabled = canUpload, contentPadding = PaddingValues(4.dp)) {
                    Icon(UiIcons.Upload, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.files_upload), style = actionStyle, maxLines = 1)
                }
            }
        }) { children, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val back = children[0].measure(loose)
            val upload = children[2].measure(loose)
            val gap = 4.dp.roundToPx()
            val leading = if (onUpload == null) maxOf(back.width, upload.width) else back.width
            val trailing = if (onUpload == null) leading else upload.width
            val titleWidth = if (stacked) constraints.maxWidth else (constraints.maxWidth - leading - trailing - 2 * gap).coerceAtLeast(0)
            val heading = children[1].measure(loose.copy(minWidth = titleWidth, maxWidth = titleWidth))
            val actionsHeight = maxOf(back.height, upload.height)
            val height = if (stacked) actionsHeight + gap + heading.height else maxOf(actionsHeight, heading.height)
            val rowHeight = if (stacked) actionsHeight else height
            layout(constraints.maxWidth, height) {
                back.placeRelative(0, (rowHeight - back.height) / 2)
                heading.placeRelative(if (stacked) 0 else leading + gap, if (stacked) actionsHeight + gap else (height - heading.height) / 2)
                upload.placeRelative(constraints.maxWidth - upload.width, (rowHeight - upload.height) / 2)
            }
        }
    }
}

private enum class DrawerPage { Home, Volumes, Files }

@Composable internal fun ChannelFileTools(
    ui: SessionUiState, fileHeaderModifier: Modifier = Modifier,
    browser: ChannelFileBrowser? = null,
    split: Boolean = false, expandedHeightPx: Float = Float.POSITIVE_INFINITY,
    onFiles: () -> Unit = { ClientSession.openChannelFiles() },
    onVolumes: () -> Unit = ClientSession::openUserVolumes,
    volumeScroll: LazyListState? = null,
    onToolsHeight: (Int) -> Unit = {},
) {
    val page = when {
        ui.snapshot.status != "connected" -> DrawerPage.Home
        !split && ui.userVolumesOpen -> DrawerPage.Volumes
        !split && ui.channelFiles.open -> DrawerPage.Files
        else -> DrawerPage.Home
    }
    val navigation = updateTransition(page, label = "Drawer navigation")
    val transitioning = navigation.isRunning || navigation.currentState != page
    val homeScroll = rememberScrollState()
    var networkHeight by remember { mutableIntStateOf(0) }
    var cardsHeight by remember { mutableIntStateOf(0) }
    LaunchedEffect(networkHeight, cardsHeight) {
        if (networkHeight > 0 && cardsHeight > 0) onToolsHeight(networkHeight + cardsHeight)
    }
    BackHandler(enabled = transitioning) { /* A second back must not collapse the drawer during a pop. */ }
    navigation.AnimatedContent(
        modifier = Modifier.fillMaxSize().clipToBounds().background(palette.bottom)
            .pointerInput(transitioning) {
                if (transitioning) awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }.onPreviewKeyEvent { transitioning },
        transitionSpec = { detailNavigationTransition(targetState != DrawerPage.Home).using(null) },
    ) { target ->
        val active = target == page
        // The core clears files immediately on root back; only the departing UI keeps its last frame.
        var retained by remember { mutableStateOf(ui) }
        if (active) retained = ui
        val contentUi = if (active) ui else retained
        val header = if (active) fileHeaderModifier else Modifier
        Box(Modifier.fillMaxSize().background(palette.bottom).testTag("drawer-page-${target.name.lowercase()}").then(
            if (!active || transitioning) Modifier.clearAndSetSemantics {} else Modifier,
        )) {
            when (target) {
                DrawerPage.Volumes -> UserVolumesDrawer(contentUi, header, active,
                    with(LocalDensity.current) { expandedHeightPx < 220.dp.toPx() }, scroll = volumeScroll)
                DrawerPage.Files -> if (!split) {
                    // Only the file page needs a document picker in a standalone drawer.
                    // The home host supplies its single browser across window changes.
                    ChannelFilesDrawer(contentUi, header, active,
                        browser ?: rememberChannelFileBrowser(contentUi), expandedHeightPx = expandedHeightPx)
                }
                DrawerPage.Home -> {
                    // Small drawers scroll the whole body so long network labels cannot hide the tools.
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val density = LocalDensity.current
                        val toolsHeight = (maxHeight - with(density) { networkHeight.toDp() }).coerceAtLeast(0.dp)
                        val scrollAll = toolsHeight < 96.dp
                        val body = if (scrollAll) Modifier.height(maxHeight).verticalScroll(homeScroll).testTag("drawer-home-scroll")
                            else Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true)
                        Column(body) {
                            if (scrollAll) Spacer(header.fillMaxWidth().height(0.dp))
                            val network = (if (scrollAll) Modifier else header).onSizeChanged { networkHeight = it.height }
                            NetworkQualityPanel(contentUi.snapshot.networkQuality ?: NetworkQuality(),
                                if (palette.material) network.padding(horizontal = 16.dp).padding(top = 12.dp)
                                    .background(palette.drawerCard, palette.cardShape).padding(4.dp)
                                else network)
                            CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, 1.4f))) {
                                Column((if (scrollAll) Modifier else Modifier.height(toolsHeight).verticalScroll(homeScroll))
                                    .testTag("drawer-tools-list").onSizeChanged { cardsHeight = it.height }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    val enabled = ui.snapshot.status == "connected" && ui.snapshot.ownClient != null
                                    DrawerTool(stringResource(R.string.volume_tools), stringResource(R.string.volume_title),
                                        UiIcons.Speaker, enabled, "user-volumes-tool") {
                                        if (active && !transitioning) onVolumes()
                                    }
                                    DrawerTool(stringResource(R.string.files_tools), stringResource(R.string.files_title),
                                        UiIcons.Folder, enabled, "channel-files-tool", stringResource(R.string.files_subtitle)) {
                                        if (active && !transitioning) onFiles()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun DrawerTool(
    section: String, title: String, icon: ImageVector, enabled: Boolean, tag: String,
    subtitle: String? = null, onClick: () -> Unit,
) {
    val material = palette.material
    Text(section, if (material) Modifier.padding(start = 8.dp, top = 4.dp).semantics { heading() } else Modifier,
        color = if (material) palette.accent else palette.muted, style = AppTypography.toolSection)
    Row(Modifier.fillMaxWidth()
        .clickable(interactionSource = null, indication = RowPressFeedback, enabled = enabled, onClick = onClick)
        .background(palette.drawerCard, palette.cardShape).testTag(tag)
        .heightIn(min = 72.dp).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        val leading = if (material) Modifier.size(40.dp).background(palette.colors.secondaryContainer, CircleShape).padding(9.dp)
            else Modifier.size(26.dp)
        Icon(icon, null, leading.testTag("$tag-icon"), tint = if (material) palette.colors.onSecondaryContainer else palette.accent)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = palette.text, style = AppTypography.body)
            if (subtitle != null) Text(subtitle, color = palette.muted, style = AppTypography.caption)
        }
        Icon(UiIcons.ChevronRight, null, Modifier.size(18.dp), tint = palette.muted)
    }
}

// Keep the picker registered once on the host. Only data and scroll positions
// survive an Activity recreation, never the launcher or its Activity.
internal class ChannelFileSelection(initialError: Long?) {
    var info = mutableStateOf<ChannelFileEntry?>(null)
    var prompt = mutableStateOf<ChannelFileMutationPrompt?>(null)
    var mutationName = mutableStateOf("")
    var notice = mutableStateOf<String?>(null)
    var lastError = initialError
    var picking by mutableStateOf(false)
}

internal class ChannelFileBrowser(
    val target: ChannelFileTarget?,
    val selection: ChannelFileSelection,
    val positions: MutableMap<String, LazyListState>,
    val upload: () -> Unit,
) {
    val presenting get() = selection.picking || selection.prompt.value != null || selection.notice.value != null
    fun back() {
        if (selection.info.value != null) selection.info.value = null
        else command("files_back")
    }

    fun command(type: String, fields: JSONObject = JSONObject()) {
        if (target != null) ClientSession.fileCommand(type, target, fields)
    }
}

@Composable internal fun rememberChannelFileBrowser(ui: SessionUiState): ChannelFileBrowser {
    val files = ui.channelFiles
    val target = ui.channelFileTarget
    val selection = retain(target, files.open) { ChannelFileSelection(files.mutationError?.id) }
    val positions = retain(ui.snapshot.serverConnectionTarget, files.channel, files.open) { mutableMapOf<String, LazyListState>() }
    var uploadTarget by retain(ui.snapshot.serverConnectionTarget) { mutableStateOf<ChannelFileTarget?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val original = uploadTarget
        uploadTarget = null
        selection.picking = false
        if (uri != null && original != null && original == target && files.open) ClientSession.uploadChannelFile(uri, original)
    }
    LaunchedEffect(selection, files.mutationError) {
        val error = files.mutationError
        if (files.open && error != null && error.id != selection.lastError) {
            selection.lastError = error.id
            selection.notice.value = error.code
        }
    }
    return ChannelFileBrowser(target, selection, positions) {
        if (target != null && !selection.picking && files.open) {
            uploadTarget = target
            selection.picking = true
            picker.launch(arrayOf("*/*"))
        }
    }
}

@Composable internal fun ChannelFilesDrawer(
    ui: SessionUiState, headerModifier: Modifier = Modifier, active: Boolean = true,
    browser: ChannelFileBrowser = rememberChannelFileBrowser(ui), embedded: Boolean = false,
    expandedHeightPx: Float = Float.POSITIVE_INFINITY,
) {
    val files = ui.channelFiles
    val context = LocalContext.current
    val target = ui.channelFileTarget
    val canRefresh = target != null && files.status != "loading" && ui.snapshot.status == "connected"
    fun command(type: String, fields: JSONObject = JSONObject()) {
        if (active && target == browser.target) browser.command(type, fields)
    }
    var info by browser.selection.info
    var prompt by browser.selection.prompt
    var mutationName by browser.selection.mutationName
    var notice by browser.selection.notice
    fun beginMutation(operation: ChannelFileMutation, entry: ChannelFileEntry? = null) {
        if (!active || !files.open || target?.directoryToken == null || !files.allows(operation, entry?.name)) return
        if (files.denies(operation)) {
            notice = operation.denied
        } else {
            mutationName = entry?.name.orEmpty()
            prompt = ChannelFileMutationPrompt(target, operation, entry)
        }
    }
    val preparing = ui.fileImporting
    val upload = { if (active) browser.upload() }
    val back: () -> Unit = { if (active) browser.back() }
    BackHandler(enabled = active && !embedded) { back() }
    val canUpload = files.status == "ready" && !preparing && ui.snapshot.status == "connected"
    // Measure the natural height of translated controls. Only move the toolbar
    // into the list when fixing it would leave less than 32 dp for scrolling.
    var headerHeight by remember { mutableIntStateOf(0) }
    val short = expandedHeightPx < headerHeight + with(LocalDensity.current) { 32.dp.toPx() }
    val header: @Composable () -> Unit = {
        val density = LocalDensity.current
        Column(Modifier.fillMaxWidth().wrapContentHeight(align = Alignment.Top, unbounded = true)
            .onSizeChanged { headerHeight = it.height }
            .then(if (short) Modifier else headerModifier).testTag("channel-files-header")) {
            if (embedded) {
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(files.channelName.orEmpty(), Modifier.weight(1f), style = AppTypography.headline,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    PressFeedback(ToolbarPressFeedback) { source, feedback, _ ->
                        TextButton(interactionSource = source, modifier = feedback.testTag("files-upload"),
                            onClick = upload, enabled = canUpload, contentPadding = PaddingValues(4.dp)) {
                            Icon(UiIcons.Upload, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.files_upload), style = AppTypography.callout)
                        }
                    }
                }
            } else DrawerPageHeader(stringResource(R.string.files_title), files.channelName.orEmpty(), back, upload, canUpload)
            CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, 1.4f))) {
                ChannelFileDirectoryToolbar(files, active, target?.directoryToken != null, canRefresh,
                    create = { beginMutation(ChannelFileMutation.CreateDirectory) },
                    refresh = { command("files_list") },
                    sort = { command("files_sort", JSONObject().put("newest", it)) })
            }
            HorizontalDivider(color = palette.border)
        }
    }
    // Use the fully expanded travel, not this frame's drag offset, to
    // keep the header and its drag boundary stable while the drawer moves.
    val listKey = info?.let { "info:" + files.path + "/" + it.name } ?: files.path
    val state = if (active && files.status == "ready") browser.positions.getOrPut(listKey) { LazyListState() }
                else remember(listKey) { LazyListState() }
    Column(Modifier.fillMaxSize()) {
        if (!short) header() else Spacer(headerModifier.height(0.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("channel-files-list"), state = state) {
            if (short) item(key = "toolbar") { header() }
            if (preparing) item { Text(stringResource(R.string.files_staging), Modifier.padding(16.dp), color = palette.muted) }
            (ui.channelFilesLocalError ?: files.error?.let(context::fileError))?.let { error ->
                item { Text(error, Modifier.padding(16.dp), color = palette.disconnect) }
            }
            val selected = info
            if (selected != null) item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Icon(fileIcon(selected.icon), null, Modifier.size(28.dp), tint = palette.muted)
                    Text(selected.name, color = palette.text, style = AppTypography.headline)
                    FileMetadata(R.string.files_type, selected.name.substringAfterLast('.', "").takeIf { selected.name.lastIndexOf('.') > 0 && it.isNotEmpty() }?.uppercase() ?: context.localized(R.string.files_file))
                    FileMetadata(R.string.files_size, context.localizedFileSize(selected.size))
                    FileMetadata(R.string.files_time, context.localizedFileDate(selected.timestamp))
                    FileMetadata(R.string.files_location, files.path)
                    TextButton(onClick = { if (active) target?.let { ClientSession.downloadChannelFile(selected.name, it) } }, enabled = files.transfer(selected.name)?.status != "running") {
                        Icon(UiIcons.Download, null, Modifier.size(20.dp)); Text(stringResource(R.string.files_download), style = AppTypography.body)
                    }
                    val task = files.transfer(selected.name)
                    if (task != null) FileTransferStatus(task, active, browser) else files.entries.firstOrNull { it.name == selected.name }?.localPath?.let { DownloadedFile(it, active) }
                }
            } else {
                items(files.transfers.filter { it.path == files.path && it.upload && (files.status != "ready" || files.entries.none { e -> e.name == it.name }) }, key = { "transfer:${it.id}" }) { task ->
                    Column(Modifier.padding(14.dp)) { Text(task.name, color = palette.text, maxLines = 1, overflow = TextOverflow.MiddleEllipsis); FileTransferStatus(task, active, browser) }
                }
                when(files.status) {
                    "loading" -> item { Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp))
                        Text(stringResource(R.string.files_loading), color = palette.text)
                    } }
                    "failed" -> item { Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(UiIcons.Error, null, Modifier.size(32.dp), tint = palette.disconnect)
                        Text(stringResource(R.string.files_load_failed), color = palette.text)
                        TextButton(onClick = { command("files_list") }, enabled = canRefresh, modifier = Modifier.testTag("files-refresh-retry")) { Text(stringResource(R.string.files_reload), style = AppTypography.body) }
                    } }
                    "ready" -> if (files.entries.isEmpty()) item { Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(UiIcons.Folder, null, Modifier.size(40.dp), tint = palette.muted)
                        Text(stringResource(R.string.files_empty), Modifier.padding(8.dp), color = palette.muted)
                    } }
                }
                items(files.entries, key = { "entry:${it.name}" }) { entry ->
                    var menu by remember(target) { mutableStateOf(false) }
                    Column {
                        Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(Modifier.weight(1f).clickable(interactionSource = null, indication = RowPressFeedback) {
                                if (entry.directory) command("files_list", JSONObject().put("path", if (files.path == "/") "/${entry.name}" else "${files.path}/${entry.name}")) else info = entry
                            }.heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(fileIcon(entry.icon), null, Modifier.size(24.dp), tint = palette.muted)
                                Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    ChannelFileName(entry.name)
                                    Text("${context.localizedFileSize(entry.size)} · ${context.localizedFileDate(entry.timestamp)}", color = palette.muted, style = AppTypography.caption)
                                }
                            }
                            Box {
                                PressFeedback(null) { source, _, _ ->
                                    IconButton(interactionSource = source, onClick = { menu = true }) {
                                        Icon(UiIcons.More, stringResource(R.string.files_actions_for, entry.name), Modifier.size(22.dp), tint = palette.text)
                                    }
                                }
                                AppMenu(menu && active, { menu = false }) {
                                    if (!entry.directory) {
                                        AppMenuItem(R.string.files_download, UiIcons.Download) {
                                            menu = false
                                            if (active) target?.let { ClientSession.downloadChannelFile(entry.name, it) }
                                        }
                                        AppMenuItem(R.string.files_info, UiIcons.Info) { menu = false; info = entry }
                                    }
                                    AppMenuItem(R.string.files_rename, UiIcons.Pencil,
                                        enabled = target?.directoryToken != null && files.allows(ChannelFileMutation.Rename, entry.name)) {
                                        menu = false
                                        beginMutation(ChannelFileMutation.Rename, entry)
                                    }
                                    AppMenuItem(R.string.action_delete, UiIcons.Trash,
                                        enabled = target?.directoryToken != null && files.allows(ChannelFileMutation.Delete, entry.name),
                                        destructive = true) {
                                        menu = false
                                        beginMutation(ChannelFileMutation.Delete, entry)
                                    }
                                }
                            }
                        }
                        val task = files.transfer(entry.name)
                        Column(Modifier.padding(horizontal = 14.dp)) { if (task != null) FileTransferStatus(task, active, browser) else entry.localPath?.let { DownloadedFile(it, active) } }
                        HorizontalDivider(color = palette.border)
                    }
                }
            }
        }
    }
    prompt?.takeIf { active && files.open && it.target == target }?.let { draft ->
        val deleting = draft.operation == ChannelFileMutation.Delete
        AlertDialog(
            onDismissRequest = { prompt = null },
            title = { Text(stringResource(draft.operation.title)) },
            text = {
                if (deleting) {
                    Text(stringResource(R.string.files_delete_confirm, draft.entry!!.name), Modifier.verticalScroll(rememberScrollState()))
                } else {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(focus) { focus.requestFocus() }
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (draft.operation == ChannelFileMutation.Rename && draft.entry?.directory == false) {
                            Text(stringResource(R.string.files_rename_concurrent))
                        }
                        OutlinedTextField(mutationName, { mutationName = it }, modifier = Modifier.focusRequester(focus), singleLine = true,
                            label = { Text(stringResource(R.string.files_name)) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false))
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = deleting || mutationName.isNotEmpty(), onClick = {
                    if (prompt != draft) return@TextButton
                    prompt = null
                    ClientSession.mutateChannelFile(draft.target, draft.operation, draft.entry?.name ?: mutationName, mutationName)
                }) {
                    Text(stringResource(if (draft.operation == ChannelFileMutation.Rename) R.string.action_save else draft.operation.title),
                        color = if (deleting) palette.disconnect else Color.Unspecified)
                }
            },
            dismissButton = { TextButton(onClick = { prompt = null }) { Text(stringResource(R.string.action_cancel)) } },
            containerColor = palette.card, titleContentColor = palette.text, textContentColor = palette.text
        )
    }
    notice?.takeIf { active && files.open }?.let { code ->
        val message = fileErrorSource(code)?.let { stringResource(it.id) } ?: code
        AlertDialog(onDismissRequest = { notice = null },
            title = { Text(stringResource(R.string.files_title)) }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text(stringResource(R.string.action_close)) } },
            containerColor = palette.card, titleContentColor = palette.text, textContentColor = palette.text)
    }
}

@Composable private fun ChannelFileDirectoryToolbar(
    files: ChannelFilesState, active: Boolean, hasTarget: Boolean, canRefresh: Boolean,
    create: () -> Unit, refresh: () -> Unit, sort: (Boolean) -> Unit
) {
    val createLabel = stringResource(R.string.files_create_folder)
    val refreshLabel = stringResource(R.string.files_reload)
    val sortLabel = stringResource(if (files.sort == "newest") R.string.files_sort_newest else R.string.files_sort_name)
    val textStyle = AppTypography.toolSection
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val oneLineWidth = with(density) {
        listOf(createLabel, refreshLabel, sortLabel).fold(66.dp) { width, label ->
            width + maxOf(48.dp, measurer.measure(AnnotatedString(label), textStyle, maxLines = 1).size.width.toDp() + 32.dp)
        }
    }
    var sortMenu by remember(active) { mutableStateOf(false) }
    val path: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(UiIcons.Folder, null, Modifier.size(18.dp), tint = palette.muted)
            Text(files.path, color = palette.text, style = textStyle, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
        }
    }
    val actions: @Composable (Boolean) -> Unit = { compact ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            val item = if (compact) Modifier.weight(1f) else Modifier
            ChannelFileToolbarButton(createLabel, UiIcons.Plus, "files-create-folder", active && hasTarget && files.allows(ChannelFileMutation.CreateDirectory),
                textStyle, item, create)
            ChannelFileToolbarButton(refreshLabel, UiIcons.Refresh, "files-refresh", active && canRefresh, textStyle, item, refresh)
            Box(item) {
                ChannelFileToolbarButton(sortLabel, UiIcons.Sort, "files-sort", active, textStyle,
                    if (compact) Modifier.fillMaxWidth() else Modifier, { sortMenu = true }, menu = true)
                AppMenu(expanded = sortMenu && active, onDismissRequest = { sortMenu = false }) {
                    for ((key, newest) in listOf(R.string.files_sort_name to false, R.string.files_sort_newest to true)) {
                        AppMenuItem(key) { sortMenu = false; sort(newest) }
                    }
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        if (maxWidth >= oneLineWidth) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                path(Modifier.weight(1f))
                actions(false)
            }
        } else {
            Column {
                path(Modifier.fillMaxWidth())
                actions(true)
            }
        }
    }
}

@Composable private fun ChannelFileToolbarButton(
    label: String, icon: ImageVector, tag: String, enabled: Boolean,
    textStyle: androidx.compose.ui.text.TextStyle, modifier: Modifier, onClick: () -> Unit, menu: Boolean = false
) {
    PressFeedback(if (menu) null else ToolbarPressFeedback) { source, feedback, _ ->
        TextButton(interactionSource = source, onClick = onClick, enabled = enabled,
            modifier = modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag(tag).then(feedback),
            colors = ButtonDefaults.textButtonColors(contentColor = palette.accent, disabledContentColor = palette.accent.copy(alpha = .4f)),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = textStyle)
        }
    }
}

@Composable private fun ChannelFileName(name: String) {
    val dot = name.lastIndexOf('.')
    if (dot > 0 && name.length - dot <= 9) Row(Modifier.clearAndSetSemantics { contentDescription = name }) {
        Text(name.substring(0, dot), Modifier.weight(1f, fill = false), color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(name.substring(dot), color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    } else Text(name, color = palette.text, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
}
@Composable private fun FileMetadata(key: Int, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(key), color = palette.muted, style = AppTypography.caption)
        Text(value, color = palette.text, style = AppTypography.callout)
    }
}
@Composable private fun FileTransferStatus(task: ChannelFileTransfer, active: Boolean, browser: ChannelFileBrowser) {
    val context = LocalContext.current
    when(task.status) {
        "running" -> Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(progress = { if (task.size > 0) (task.transferred.toDouble()/task.size).toFloat() else 0f }, modifier = Modifier.fillMaxWidth())
            Text("${stringResource(if (task.upload) R.string.files_upload else R.string.files_download)} · ${context.localizedFileSize(task.transferred)} / ${context.localizedFileSize(task.size)}", color = palette.muted, style = AppTypography.caption)
        }
        "failed" -> Column {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(UiIcons.Error, null, Modifier.size(16.dp), tint = palette.disconnect); Text(context.fileError(task.error ?: context.localized(R.string.files_failed)), Modifier.padding(4.dp), color = palette.disconnect, style = AppTypography.caption) }
            TextButton(onClick = { if (active) browser.command("files_retry", JSONObject().put("id", task.id)) }) { Text(stringResource(R.string.files_retry), style = AppTypography.body) }
        }
        "complete" -> if (!task.upload && task.localPath != null) DownloadedFile(task.localPath, active) else Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(UiIcons.Check, null, Modifier.size(16.dp), tint = palette.green); Text(stringResource(R.string.files_complete), Modifier.padding(4.dp), color = palette.green, style = AppTypography.caption)
        }
    }
}
@Composable private fun DownloadedFile(path: String, active: Boolean) {
    val context = LocalContext.current
    fun launch(share: Boolean) {
        if (!active) return
        runCatching {
            val file = File(path)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase(java.util.Locale.ROOT)) ?: "application/octet-stream"
            val intent = if (share) Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri) else Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            intent.clipData = android.content.ClipData.newRawUri("", uri)
            context.startActivity(Intent.createChooser(intent, context.localized(if (share) R.string.files_share else R.string.files_open)))
        }.onFailure { ClientSession.fileLocalError(LocalizedMessage(R.string.files_choose_failed)) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(UiIcons.Check, null, Modifier.size(16.dp), tint = palette.green)
        Text(stringResource(R.string.files_downloaded), Modifier.weight(1f).padding(4.dp), color = palette.green, style = AppTypography.caption)
        TextButton(onClick = { launch(false) }) { Text(stringResource(R.string.files_open), style = AppTypography.body) }
        IconButton(onClick = { launch(true) }) { Icon(UiIcons.Share, stringResource(R.string.files_share), tint = palette.accent) }
    }
}

private val Member.volumeRowId get() = volumeToken ?: "client:$id"

@Composable internal fun UserVolumesDrawer(
    ui: SessionUiState, headerModifier: Modifier = Modifier, active: Boolean = true, short: Boolean = false,
    embedded: Boolean = false, scroll: LazyListState? = null,
) {
    BackHandler(enabled = active && !embedded) { ClientSession.closeUserVolumes() }
    Column(Modifier.fillMaxSize().testTag("user-volumes-page")) {
        val title: @Composable () -> Unit = {
            if (embedded) Text(ui.snapshot.server.orEmpty(), Modifier.fillMaxWidth().padding(16.dp),
                style = AppTypography.headline, maxLines = 1, overflow = TextOverflow.Ellipsis)
            else DrawerPageHeader(stringResource(R.string.volume_title), ui.snapshot.server.orEmpty(), { if (active) ClientSession.closeUserVolumes() })
            HorizontalDivider(color = palette.border)
        }
        if (short) Spacer(headerModifier.height(0.dp))
        else Column(Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true).then(headerModifier)) { title() }
        // Preserve the core's member order, including the slots above a slider in use.
        val live = ui.snapshot.clients.filter { it.id != ui.snapshot.ownClient }
        var pinnedMembers by remember(ui.snapshot.serverConnectionTarget) { mutableStateOf<List<Member>?>(null) }
        val dragging = remember(ui.snapshot.serverConnectionTarget) { mutableSetOf<String>() }
        val members = pinnedMembers ?: live
        val online = if (pinnedMembers == null) null else live.mapTo(mutableSetOf()) { it.volumeRowId }
        val inset = if (members.isEmpty()) 0.dp else 12.dp
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("user-volumes-list"),
            state = scroll ?: androidx.compose.foundation.lazy.rememberLazyListState(),
            contentPadding = PaddingValues(top = if (short) 0.dp else inset)) {
            if (short) item { title(); Spacer(Modifier.height(inset)) }
            if (members.isEmpty()) item { Text(stringResource(R.string.volume_empty), Modifier.fillMaxWidth().padding(24.dp), color = palette.muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            items(members, key = { it.volumeRowId }) { member ->
                val present = online == null || member.volumeRowId in online
                UserVolumeRow(ui.snapshot, member, active, present) { token, pressed ->
                    if (pressed) {
                        if (dragging.isEmpty()) pinnedMembers = members
                        dragging.add(token)
                    } else {
                        dragging.remove(token)
                        if (dragging.isEmpty()) pinnedMembers = null
                    }
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun UserVolumeRow(snapshot: Snapshot, member: Member, active: Boolean, online: Boolean, onTouch: (String, Boolean) -> Unit) {
    var value by remember(snapshot.serverId, member.volumeToken) { mutableFloatStateOf(member.volumePercent.toFloat()) }
    var editing by remember(snapshot.serverId, member.volumeToken) { mutableStateOf(false) }
    LaunchedEffect(member.volumePercent, editing, online) {
        if (online && !editing) value = member.volumePercent.toFloat()
    }
    val label = stringResource(R.string.volume_accessibility, member.name)
    val percent = localizedPercent(value.toInt(), androidx.compose.ui.platform.LocalResources.current.configuration.locales[0])
    val enabled = online && snapshot.status == "connected" && member.volumeToken != null
    val touch by rememberUpdatedState(onTouch)
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        .then(if (online) Modifier else Modifier.clearAndSetSemantics {}), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.alpha(if (online) 1f else .4f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                Avatar(member.name, member.avatarPath, member.speaking, 34, member, accessible = false)
            }
            val description = member.accessibilityLabel(LocalContext.current)
            Text(member.name, Modifier.weight(1f).clearAndSetSemantics { contentDescription = description }, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(percent, color = palette.muted, maxLines = 1)
        }
        val slider = remember { SliderState(value, steps = 299, trackRange = 0f..300f) }
        slider.value = value
        Slider(state = slider, onValueChange = { next ->
            if (active && enabled) {
                editing = true; value = kotlin.math.round(next)
                ClientSession.setUserVolume(snapshot.serverId.orEmpty(), member, value.toInt())
            }
        }, onValueChangeFinished = {
            if (active && enabled) ClientSession.setUserVolume(snapshot.serverId.orEmpty(), member, value.toInt())
            editing = false
        }, enabled = enabled, interactionSource = interactions,
            thumb = { if (palette.material) SliderDefaults.Thumb(interactions, enabled = enabled)
                else Box(Modifier.size(36.dp, 24.dp).background(palette.thumb.copy(alpha = if (enabled) 1f else .38f), CircleShape)
                .then(if (focused && enabled) Modifier.border(2.dp, palette.accent, CircleShape) else Modifier)) },
            track = { state ->
                val colors = palette
                if (colors.material) SliderDefaults.Track(sliderState = state, enabled = enabled, drawTick = { _, _ -> })
                else Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    // Slider reserves half the thumb at each end; paint through that inset like UISlider.
                    val halfThumb = 18.dp.toPx()
                    val radius = size.height / 2
                    val left = Offset(-halfThumb + radius, radius)
                    val right = Offset(size.width + halfThumb - radius, radius)
                    drawLine(colors.track, left, right, size.height, StrokeCap.Round)
                    val fraction = ((state.value - state.trackRange.start) / (state.trackRange.endInclusive - state.trackRange.start)).coerceIn(0f, 1f)
                    val end = Offset(size.width * if (rtl) 1f - fraction else fraction, radius)
                    drawLine(colors.accent.copy(alpha = if (enabled) 1f else .38f), if (rtl) right else left, end, size.height, StrokeCap.Round)
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .pointerInput(active, member.volumeToken) {
                    val token = member.volumeToken ?: return@pointerInput
                    if (!active) return@pointerInput
                    // Observe without consuming. Hold from first contact through up/cancel, even if
                    // the member leaves and the native slider stops tracking before the finger lifts.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        touch(token, true)
                        try {
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Final)
                            } while (event.changes.any { it.pressed })
                        } finally {
                            touch(token, false)
                        }
                    }
                }
                .testTag("user-volume-${member.id}").semantics { contentDescription = label; stateDescription = percent })
    }
}
