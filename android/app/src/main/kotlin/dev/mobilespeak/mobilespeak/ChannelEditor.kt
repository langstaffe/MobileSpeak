package dev.mobilespeak.mobilespeak

import androidx.compose.runtime.retain.retain
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

internal data class ChannelEditSelection(val channel: Channel, val target: ServerConnectionTarget)

private val channelMoveEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

@Composable
internal fun ChannelCreator(
    target: ServerConnectionTarget, parent: Channel?, result: ChannelCommandResult?,
    onSaving: (Boolean) -> Unit, onClose: () -> Unit, onCreated: (Long) -> Unit,
) {
    var name by retain(target, parent?.conversation) { mutableStateOf("") }
    var password by retain(target, parent?.conversation) { mutableStateOf("") }
    var type by retain(target, parent?.conversation) { mutableStateOf("temporary") }
    var position by retain(target, parent?.conversation) { mutableStateOf("bottom") }
    var request by retain(target, parent?.conversation) { mutableStateOf<String?>(null) }
    var error by retain(target, parent?.conversation) { mutableStateOf<ChannelCommandResult?>(null) }
    val focus = LocalFocusManager.current
    val enabled = request == null
    LaunchedEffect(result) {
        if (result != null && result.requestId == request) {
            request = null
            onSaving(false)
            if (result.error == null && result.channel != null) onCreated(result.channel)
            else error = result.takeIf { it.error != null } ?: result.copy(error = "channel_create_failed")
        }
    }
    AppForm(if (parent == null) R.string.channel_create_title else R.string.channel_create_child, onClose, !enabled,
        firstHeader = parent?.let { stringResource(R.string.channel_create_under, it.name) }) {
        AppFormSection {
            AppFormField(name, { name = it }, R.string.channel_edit_name, enabled)
            AppFormDivider()
            AppFormField(password, { password = it }, R.string.channel_password, enabled, keyboard = KeyboardType.Password)
            AppFormDivider()
            EditChoice(R.string.channel_edit_type, type, listOf(
                "temporary" to R.string.channel_edit_temporary,
                "semi_permanent" to R.string.channel_edit_semi_permanent,
                "permanent" to R.string.channel_edit_permanent,
            ), enabled) { type = it }
            if (parent == null) {
                AppFormDivider()
                EditChoice(R.string.channel_position, position, listOf(
                    "top" to R.string.channel_position_top, "bottom" to R.string.channel_position_bottom,
                ), enabled) { position = it }
            }
        }
        AppFormAction(stringResource(R.string.channel_create_action), enabled && name.isNotBlank(), !enabled,
            error?.let { LocalContext.current.localizedCoreError(it.error, it.detail) }) {
            if (request != null || name.isBlank()) return@AppFormAction
            if (parent != null && ClientSession.state.value.snapshot.channels.none {
                    it.id == parent.id && it.conversation == parent.conversation
                }) return@AppFormAction
            val id = UUID.randomUUID().toString()
            val changes = JSONObject().put("name", name).put("password", password).put("channel_type", type)
            if (parent == null) changes.put("position", position)
            request = id; error = null; focus.clearFocus(); onSaving(true)
            ClientSession.channelCommand("create", target, parent?.id ?: 0, id, changes)
        }
    }
}

@Composable
internal fun ChannelMover(
    selection: ChannelEditSelection, live: List<Channel>, result: ChannelCommandResult?,
    onSaving: (Boolean) -> Unit, onClose: () -> Unit,
) {
    val tree = remember(live) { orderedChannels(live) }
    var original by retain(selection) { mutableStateOf(selection.channel) }
    var parent by retain(selection) { mutableLongStateOf(original.parent) }
    fun rows(id: Long) = tree.map { it.first }.filter { it.parent == id }
    var expected by retain(selection) { mutableStateOf(rows(parent).filter { it.id != original.id }) }
    var preview by retain(selection) { mutableStateOf(rows(parent)) }
    var choosing by retain(selection) { mutableStateOf(false) }
    var request by retain(selection) { mutableStateOf<String?>(null) }
    var error by retain(selection) { mutableStateOf<ChannelCommandResult?>(null) }
    val list = rememberLazyListState()
    var dragY by remember { mutableStateOf<Float?>(null) }
    var beforeDrag by remember { mutableStateOf<Int?>(null) }
    val edge = with(LocalDensity.current) { 54.dp.toPx() }
    val step = with(LocalDensity.current) { 9.dp.toPx() }
    val index = preview.indexOfFirst { it.id == original.id }
    val order = preview.getOrNull(index - 1)?.id ?: 0
    val enabled = request == null
    val excluded = remember(live, original.id) {
        val children = live.groupBy(Channel::parent)
        val visited = mutableSetOf<Long>()
        val stack = ArrayDeque(listOf(original.id))
        while (stack.isNotEmpty()) {
            val id = stack.removeLast()
            if (visited.add(id)) children[id]?.forEach { stack.addLast(it.id) }
        }
        visited
    }
    fun selectParent(id: Long) {
        parent = id
        val latest = rows(id)
        expected = latest.filter { it.id != original.id }
        preview = if (id == original.parent) latest else expected + original
    }
    fun moveTo(index: Int): Boolean {
        val from = preview.indexOfFirst { it.id == original.id }
        if (from < 0 || index !in preview.indices || from == index) return false
        if (list.firstVisibleItemIndex in minOf(from, index)..maxOf(from, index)) {
            // Keep the first visible slot from following a reordered row's key.
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        preview = preview.toMutableList().apply { add(index, removeAt(from)) }
        return true
    }
    fun place(y: Float) {
        val viewport = list.layoutInfo
        if (y < viewport.viewportStartOffset || y > viewport.viewportEndOffset) return
        val from = preview.indexOfFirst { it.id == original.id }
        val neighbors = viewport.visibleItemsInfo.filter { it.key != original.id }
        val next = neighbors.firstOrNull { y < it.offset + it.size / 2f }
        val anchor = next ?: neighbors.lastOrNull() ?: return
        val anchorIndex = preview.indexOfFirst { it.id == anchor.key }
        if (anchorIndex < 0) return
        val insertion = anchorIndex + if (next == null) 1 else 0
        moveTo(insertion - if (from < insertion) 1 else 0)
    }
    val located = retain(selection) { mutableStateOf<Long?>(null) }
    LaunchedEffect(choosing, parent) {
        if (choosing) located.value = null
        if (!choosing && index >= 0 && located.value != parent && list.layoutInfo.visibleItemsInfo.none { it.key == original.id }) {
            list.scrollToItem(index)
        }
        if (!choosing) located.value = parent
    }
    LaunchedEffect(dragY != null) {
        while (dragY != null) {
            withFrameNanos { }
            val y = dragY ?: break
            val viewport = list.layoutInfo
            val delta = when {
                y < viewport.viewportStartOffset + edge -> -step
                y > viewport.viewportEndOffset - edge -> step
                else -> 0f
            }
            if (delta != 0f && list.scrollBy(delta) != 0f) place(y)
        }
    }
    LaunchedEffect(result) {
        if (result != null && result.requestId == request) {
            request = null
            onSaving(false)
            if (result.error == null) onClose()
            else {
                error = result
                if (result.error == "channel_position_changed") live.firstOrNull { it.id == original.id }?.let {
                    original = it
                    selectParent(parent.takeIf { id -> id == 0L || live.any { row -> row.id == id } } ?: it.parent)
                }
            }
        }
    }
    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 16.dp)) {
        AppSheetHeader(stringResource(if (choosing) R.string.channel_choose_parent else R.string.channel_move_title), enabled) {
            if (choosing) choosing = false else onClose()
        }
        if (choosing) {
            LazyColumn(Modifier.padding(top = 32.dp).clip(formShape), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                item {
                    ChannelParentRow(stringResource(R.string.channel_root_level), parent == 0L, 0) {
                        if (parent != 0L) selectParent(0)
                        choosing = false
                    }
                }
                items(tree.filter { it.first.id !in excluded && channelSpacer(it.first) == null }, key = { it.first.id }) { (row, depth) ->
                    ChannelParentRow(row.name, row.id == parent, depth) {
                        if (parent != row.id) selectParent(row.id)
                        choosing = false
                    }
                }
            }
        } else {
            Spacer(Modifier.height(32.dp))
            Row(Modifier.fillMaxWidth().clip(formShape).background(palette.group).heightIn(min = 72.dp)
                .clickable(interactionSource = null, indication = RowPressFeedback, enabled = enabled && dragY == null,
                    role = Role.Button) { choosing = true }
                .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.channel_move_target), Modifier.weight(0.8f), fontSize = 17.sp)
                Text(if (parent == 0L) stringResource(R.string.channel_as_root) else
                    stringResource(R.string.channel_as_child, live.firstOrNull { it.id == parent }?.name.orEmpty()),
                    Modifier.weight(1.2f).padding(end = 8.dp), textAlign = TextAlign.End, color = palette.accent, fontSize = 17.sp)
                Icon(UiIcons.ChevronRight, null, Modifier.size(14.dp), tint = palette.accent)
            }
            Text(stringResource(R.string.channel_move_drag), Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp),
                color = palette.muted, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), state = list,
                verticalArrangement = Arrangement.spacedBy(30.dp)) {
                items(preview, key = { it.id }) { row ->
                    val selected = row.id == original.id
                    val shape = palette.cardShape
                    val handle = stringResource(R.string.channel_move_drag)
                    val up = stringResource(R.string.channel_move_up)
                    val down = stringResource(R.string.channel_move_down)
                    val placement = if (selected) Modifier.zIndex(1f).offset {
                        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == row.id }
                        val y = dragY
                        IntOffset(0, if (item == null || y == null) 0 else (y - item.offset - item.size / 2f).roundToInt())
                    } else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null,
                        placementSpec = tween(durationMillis = 180, easing = channelMoveEasing))
                    Row(Modifier.fillMaxWidth().then(placement), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).clip(shape).background(if (selected) palette.selected else palette.card)
                            .border(1.dp, if (selected) palette.accent else palette.border, shape)
                            .heightIn(min = 48.dp).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ChannelIcon(row)
                            Text(channelSpacer(row)?.takeIf { it.isNotEmpty() } ?: row.name, Modifier.weight(1f), fontSize = 17.sp, maxLines = 2)
                        }
                        if (selected) {
                            Box(Modifier.size(44.dp)
                                .semantics {
                                    contentDescription = handle
                                    if (enabled && dragY == null) customActions = listOf(
                                        CustomAccessibilityAction(up) { moveTo(preview.indexOfFirst { it.id == row.id } - 1) },
                                        CustomAccessibilityAction(down) { moveTo(preview.indexOfFirst { it.id == row.id } + 1) },
                                    )
                                }
                                .pointerInput(row.id, enabled) {
                                    if (enabled) detectDragGestures(
                                        onDragStart = {
                                            val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == row.id }
                                            if (item != null) {
                                                beforeDrag = item.index
                                                dragY = item.offset + item.size / 2f
                                            }
                                        },
                                        onDragEnd = { dragY = null; beforeDrag = null },
                                        onDragCancel = {
                                            beforeDrag?.let(::moveTo)
                                            dragY = null; beforeDrag = null
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragY?.let { old -> (old + amount.y).also { dragY = it; place(it) } }
                                        },
                                    )
                                }, contentAlignment = Alignment.Center) {
                                Icon(UiIcons.ChannelReorderHandle, null, Modifier.size(22.dp), tint = if (palette.original) Color(0xFF49494B) else palette.muted)
                            }
                        }
                    }
                }
            }
            Column(Modifier.padding(vertical = 8.dp)) {
                AppFormAction(stringResource(R.string.channel_move_save),
                    enabled && dragY == null && index >= 0 && (parent != original.parent || order != original.order),
                    !enabled, error?.let { LocalContext.current.localizedCoreError(it.error, it.detail) }) {
                    if (request != null || dragY != null || ClientSession.state.value.snapshot.channels.none {
                            it.id == original.id && it.conversation == original.conversation
                        }) return@AppFormAction
                    val id = UUID.randomUUID().toString()
                    request = id; error = null; onSaving(true)
                    val siblings = JSONArray().apply {
                        expected.forEach { put(JSONObject().put("id", it.id).put("order", it.order)) }
                    }
                    ClientSession.channelCommand("move", selection.target, original.id, id,
                        JSONObject().put("parent", parent).put("order", order).put("original_parent", original.parent)
                            .put("original_order", original.order).put("siblings", siblings))
                }
            }
        }
    }
}

@Composable
private fun ChannelParentRow(name: String, selected: Boolean, depth: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(palette.group).heightIn(min = 48.dp)
        .clickable(interactionSource = null, indication = RowPressFeedback, role = Role.Button, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 8.dp).padding(start = (depth.coerceAtMost(4) * 10).dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), fontSize = 17.sp)
        if (selected) Icon(UiIcons.Check, null, Modifier.size(18.dp), tint = palette.accent)
    }
}

@Composable
internal fun ChannelEditor(
    selection: ChannelEditSelection,
    current: Channel,
    results: Map<String, ChannelCommandResult>,
    onSaving: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val channel = selection.channel
    var name by retain(selection) { mutableStateOf(channel.name) }
    var topic by retain(selection) { mutableStateOf(channel.topic.orEmpty()) }
    var originalDescription by retain(selection) { mutableStateOf(channel.description) }
    var description by retain(selection) { mutableStateOf(channel.description.orEmpty()) }
    var passwordMode by retain(selection) { mutableStateOf("keep") }
    var password by retain(selection) { mutableStateOf("") }
    var limitMode by retain(selection) { mutableStateOf(channel.maxClients?.mode ?: "unknown") }
    var limit by retain(selection) { mutableStateOf(channel.maxClients?.value?.toString().orEmpty()) }
    var type by retain(selection) { mutableStateOf(channel.channelType ?: "unknown") }
    var request by retain(selection) { mutableStateOf<String?>(null) }
    var error by retain(selection) { mutableStateOf<ChannelCommandResult?>(null) }
    val focus = LocalFocusManager.current
    val enabled = request == null

    LaunchedEffect(current.description) {
        current.description?.let { value ->
            if (originalDescription == null) {
                originalDescription = value
                description = value
            }
        }
    }
    val result = results["edit"]
    LaunchedEffect(result) {
        if (result != null && result.requestId == request) {
            request = null
            onSaving(false)
            if (result.error == null) onClose() else error = result
        }
    }

    val count = limit.toIntOrNull()?.takeIf { it in 0..65_535 }
    val valid = name.isNotBlank() && (passwordMode != "set" || password.isNotEmpty())
        && (limitMode != "limited" || count != null)
    val changes = JSONObject().apply {
        if (name != channel.name) put("name", name)
        if (topic != channel.topic.orEmpty()) put("topic", topic)
        if (originalDescription != null && description != originalDescription) put("description", description)
        if (passwordMode == "set") put("password", JSONObject().put("mode", "set").put("value", password))
        if (passwordMode == "remove") put("password", JSONObject().put("mode", "remove"))
        if (limitMode == "unlimited" && channel.maxClients?.mode != "unlimited") {
            put("max_clients", JSONObject().put("mode", "unlimited"))
        }
        if (limitMode == "limited" && count != null &&
            (channel.maxClients?.mode != "limited" || count != channel.maxClients.value)) {
            put("max_clients", JSONObject().put("mode", "limited").put("value", count))
        }
        if (type != "unknown" && type != channel.channelType) put("channel_type", type)
    }
    val unknown = "unknown" to R.string.channel_edit_unknown

    AppForm(R.string.channel_edit_title, onClose, !enabled, firstHeader = channel.name) {
        AppFormSection {
            AppFormField(name, { name = it }, R.string.channel_edit_name, enabled, labeled = true)
            AppFormDivider()
            AppFormField(topic, { topic = it }, R.string.channel_edit_topic, enabled, labeled = true)
            AppFormDivider()
            if (originalDescription != null) {
                AppFormField(description, { description = it }, R.string.channel_edit_description, enabled, multiline = true, labeled = true)
            } else {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.channel_edit_description), color = palette.muted, fontSize = 15.sp)
                    if (results["description"]?.error != null) {
                        Text(stringResource(R.string.error_channel_description_failed), color = palette.muted, fontSize = 13.sp)
                    } else {
                        CircularProgressIndicator(Modifier.size(20.dp), color = palette.accent, strokeWidth = 2.dp)
                    }
                }
            }
        }
        AppFormSection {
            EditChoice(R.string.channel_password, passwordMode, listOf(
                "keep" to R.string.channel_edit_password_keep,
                "set" to R.string.channel_edit_password_set,
                "remove" to R.string.channel_edit_password_remove,
            ), enabled) { passwordMode = it; if (it != "set") password = "" }
            if (passwordMode == "set") {
                AppFormDivider()
                AppFormField(password, { password = it }, R.string.channel_edit_password_set, enabled, keyboard = KeyboardType.Password)
            }
            AppFormDivider()
            EditChoice(R.string.channel_edit_max_clients, limitMode,
                listOfNotNull(unknown.takeIf { channel.maxClients == null }) + listOf(
                    "unlimited" to R.string.channel_edit_unlimited,
                    "limited" to R.string.channel_edit_limited,
                ), enabled) { limitMode = it }
            if (limitMode == "limited") {
                AppFormDivider()
                AppFormField(limit, { limit = it }, R.string.channel_edit_max_clients, enabled, keyboard = KeyboardType.Number)
            }
            AppFormDivider()
            EditChoice(R.string.channel_edit_type, type,
                listOfNotNull(unknown.takeIf { channel.channelType == null }) + listOf(
                    "temporary" to R.string.channel_edit_temporary,
                    "semi_permanent" to R.string.channel_edit_semi_permanent,
                    "permanent" to R.string.channel_edit_permanent,
                ), enabled) { type = it }
        }
        AppFormAction(stringResource(R.string.action_save), enabled && valid && changes.length() != 0, !enabled,
            error?.let { LocalContext.current.localizedCoreError(it.error, it.detail) }) {
            if (request != null || ClientSession.state.value.snapshot.channels.none {
                    it.id == channel.id && it.conversation == channel.conversation && it.canEdit != false
                }) return@AppFormAction
            val id = UUID.randomUUID().toString()
            request = id; error = null; focus.clearFocus(); onSaving(true)
            ClientSession.channelCommand("edit", selection.target, channel.id, id, changes)
        }
    }
}

@Composable
private fun EditChoice(label: Int, value: String, options: List<Pair<String, Int>>, enabled: Boolean, select: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clickable(interactionSource = null, indication = RowPressFeedback, enabled = enabled, role = Role.Button) { expanded = true }
            .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label), Modifier.weight(0.9f), fontSize = 17.sp, color = palette.text)
            Text(stringResource(options.first { it.first == value }.second),
                Modifier.weight(1.1f).padding(start = 12.dp), fontSize = 17.sp,
                textAlign = TextAlign.End, color = palette.accent)
            Icon(UiIcons.ChevronsUpDown, null, Modifier.padding(start = 6.dp).size(14.dp), tint = palette.accent)
        }
        AppChoiceMenu(expanded && enabled, { expanded = false }) {
            options.forEach { (key, text) ->
                AppMenuItem(text, isSelected = key == value) {
                    expanded = false
                    select(key)
                }
            }
        }
    }
}
