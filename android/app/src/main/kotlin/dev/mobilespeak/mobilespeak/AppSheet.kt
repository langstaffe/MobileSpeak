package dev.mobilespeak.mobilespeak

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Match the native form on a regular-width iPad. Apply the width after
// reserving a continuous region, so the dialog scrim can still fill the window.
internal val sheetWidth = 580.dp

@Composable
internal fun Modifier.avoidHinge(): Modifier {
    val layout = LocalWindowLayout.current
    return if (layout == null || layout.folds.isEmpty()) this else windowInsetsPadding(layout.exclusion())
}

internal val formGroup = Palette.group // Baseline used by the pixel regression test.
internal val formShape: RoundedCornerShape @Composable get() = RoundedCornerShape(if (palette.material) 20.dp else 26.dp)

// Both sheets skip the partial anchor. Material measures the hidden offset at
// the available bottom and the expanded offset one measured sheet height above it.
@OptIn(ExperimentalMaterial3Api::class)
internal class SheetMotion(val state: SheetState, pendingClose: MutableState<Boolean>) {
    private var bottom by mutableIntStateOf(0)
    private var height by mutableIntStateOf(0)

    var closing by pendingClose
        private set

    fun dismiss() { closing = true }

    @Composable
    fun DismissEffect(locked: Boolean, onClose: () -> Unit, hidePane: (suspend () -> Unit)? = null) {
        val currentClose by rememberUpdatedState(onClose)
        val activity = LocalActivity.current
        // A successful edit can unlock and request dismissal in the same frame.
        LaunchedEffect(this, closing, locked) {
            if (closing && !locked) {
                try {
                    if (hidePane != null) hidePane() else state.hide()
                    if (hidePane != null || !state.isVisible) currentClose()
                } finally {
                    // A cancelled drag can be retried. Only recreation carries the close to a new sheet.
                    if (activity?.isChangingConfigurations != true) closing = false
                }
            }
        }
    }

    val measure = Modifier.layout { measurable, constraints ->
        val sheet = measurable.measure(constraints)
        bottom = constraints.maxHeight
        height = sheet.height
        layout(sheet.width, sheet.height) { sheet.place(0, 0) }
    }

    // Read at draw time so dragging doesn't recompose the list.
    val progress: Float
        get() = if (height > 0 && state.hasExpandedState) {
            ((bottom - state.requireOffset()) / height).coerceIn(0f, 1f)
        } else 0f
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSheetMotion(): SheetMotion {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pendingClose = retain { mutableStateOf(false) }
    return remember(state) { SheetMotion(state, pendingClose) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSheet(
    saving: Boolean, onClose: () -> Unit, swipeToClose: Boolean = true,
    content: @Composable (dismiss: () -> Unit) -> Unit,
) {
    val motion = rememberSheetMotion()
    val sheet = motion.state
    motion.DismissEffect(saving, onClose)
    val window = LocalWindowLayout.current
    // The dialog has its own insets. Keep horizontal avoidance outside the
    // centered surface, even when a system bar reports a side inset there.
    val landscape = window?.compactLandscape == true
    val frame = if (window?.compactLandscape == true) {
        val margin = maxOf(window.content.left, window.bounds.right - window.content.right, 16f)
        Modifier.padding(horizontal = margin.dp).wrapContentWidth()
            .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
            .padding(top = 12.dp)
            .windowInsetsPadding(WindowInsets.ime.only(WindowInsetsSides.Bottom))
    } else {
        Modifier.avoidHinge().wrapContentWidth().statusBarsPadding().padding(top = 12.dp).imePadding()
    }
    ModalBottomSheet(
        onDismissRequest = { if (!saving) onClose() },
        sheetState = sheet,
        sheetMaxWidth = sheetWidth,
        // Draw outside the moving surface, before insets and the Material width cap.
        modifier = Modifier.fillMaxWidth().drawBehind {
            drawRect(Color.Black, alpha = .55f * motion.progress)
        }.then(frame).then(motion.measure),
        contentWindowInsets = {
            val defaults = BottomSheetDefaults.modalWindowInsets
            if (landscape) defaults.only(WindowInsetsSides.Vertical) else defaults
        },
        containerColor = palette.sheet, contentColor = palette.text,
        shape = if (palette.material) BottomSheetDefaults.ExpandedShape else RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp),
        // Keep Material's outside-tap and accessibility handling without double dimming.
        dragHandle = null, scrimColor = Color.Transparent,
        sheetGesturesEnabled = !saving && swipeToClose,
        properties = ModalBottomSheetProperties(shouldDismissOnClickOutside = !saving),
    ) {
        // Material 3 registers its back callback when the dialog is created.
        // Intercept before it hides the sheet while a submission is pending.
        DialogBarColors()
        BackHandler(enabled = saving) {}
        content(motion::dismiss)
    }
}

@Composable
internal fun AppSheetHeader(title: String, enabled: Boolean, closeLabel: Int = R.string.action_cancel, onClose: () -> Unit) {
    Layout(modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 12.dp), content = {
        Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50))
            .clickable(interactionSource = null, indication = ToolbarPressFeedback, enabled = enabled,
                role = Role.Button, onClick = onClose)
            .padding(vertical = 2.dp).background(palette.close, RoundedCornerShape(50))
            .widthIn(min = 66.dp).heightIn(min = 44.dp).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center) {
            Text(stringResource(closeLabel), style = AppTypography.form, textAlign = TextAlign.Center,
                color = if (enabled) palette.accent else palette.muted)
        }
        Text(title, Modifier.semantics { heading() }, style = AppTypography.navigationTitle, textAlign = TextAlign.Center)
    }) { children, constraints ->
        val available = constraints.copy(minWidth = 0, minHeight = 0)
        val button = children[0].measure(available)
        val label = children[1].measure(available)
        val gap = 8.dp.roundToPx()
        // Keep the title centered. Long translations and large text get a separate line.
        val stacked = label.width + 2 * (button.width + gap) > constraints.maxWidth
        val height = if (stacked) button.height + gap + label.height else maxOf(button.height, label.height)
        layout(constraints.maxWidth, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            button.placeRelative(0, if (stacked) 0 else (height - button.height) / 2)
            label.placeRelative((constraints.maxWidth - label.width) / 2,
                if (stacked) button.height + gap else (height - label.height) / 2)
        }
    }
}

@Composable
internal fun Modifier.formBody(): Modifier {
    val navigation = if (LocalWindowLayout.current?.compactLandscape == true) {
        WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
    } else WindowInsets.navigationBars
    return fillMaxSize().windowInsetsPadding(navigation).padding(horizontal = 16.dp)
}

@Composable
internal fun AppForm(
    title: Int, onClose: () -> Unit, saving: Boolean = false, closeLabel: Int = R.string.action_cancel,
    firstHeader: String? = null, content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.formBody()) {
        // When an IME leaves only a short strip, let the heading scroll as
        // well. Keep the same fields mounted, including the focused editor.
        val short = maxHeight < 180.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Column(Modifier.fillMaxWidth().then(if (short) Modifier.verticalScroll(scroll) else Modifier)) {
            AppSheetHeader(stringResource(title), !saving, closeLabel, onClose)
            Column(Modifier.fillMaxWidth().then(if (short) Modifier else Modifier.verticalScroll(scroll)).padding(bottom = 20.dp)) {
                if (firstHeader == null) Spacer(Modifier.height(32.dp))
                else Text(firstHeader, Modifier.padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 8.dp),
                    color = palette.muted, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Column(verticalArrangement = Arrangement.spacedBy(palette.groupSpacing), content = content)
            }
        }
    }
}

@Composable
internal fun AppFormSection(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(formShape).background(palette.group), content = content)
}

@Composable
internal fun AppFormDivider() {
    HorizontalDivider(Modifier.padding(start = 16.dp), color = palette.divider)
}

@Composable
internal fun AppFormField(
    value: String, onChange: (String) -> Unit, label: Int, enabled: Boolean = true,
    keyboard: KeyboardType = KeyboardType.Text, multiline: Boolean = false, labeled: Boolean = false,
    autoCorrect: Boolean = keyboard == KeyboardType.Text, showPlaceholder: Boolean = !labeled,
) {
    val name = stringResource(label)
    // Only the focus intent survives recreation. The new dialog owns its requester and IME.
    val activity = LocalActivity.current
    var focused by retain { mutableStateOf(false) }
    val restore = remember { focused }
    val requester = remember { FocusRequester() }
    var hadFocus by remember { mutableStateOf(false) }
    LaunchedEffect(requester) {
        if (restore && enabled) requester.requestFocus()
    }
    BasicTextField(
        value, onChange, Modifier.fillMaxWidth().focusRequester(requester).onFocusChanged {
            if (it.isFocused || (hadFocus && activity?.isChangingConfigurations != true)) focused = it.isFocused
            hadFocus = it.isFocused
        }.semantics { contentDescription = name }, enabled = enabled,
        singleLine = !multiline, keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = autoCorrect),
        visualTransformation = if (keyboard == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None,
        textStyle = TextStyle(color = palette.text, fontSize = 17.sp, lineHeight = 22.sp),
        cursorBrush = SolidColor(palette.accent),
    ) { field ->
        Column(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center) {
            if (labeled) Text(name, Modifier.padding(bottom = 6.dp).clearAndSetSemantics {},
                fontSize = 15.sp, color = palette.muted)
            Box(Modifier.fillMaxWidth().heightIn(min = if (multiline) 120.dp else 22.dp)) {
                if (value.isEmpty() && showPlaceholder) Text(name, Modifier.clearAndSetSemantics {},
                    color = palette.placeholder, fontSize = 17.sp, lineHeight = 22.sp)
                field()
            }
        }
    }
}

@Composable
internal fun AppFormAction(text: String, enabled: Boolean, saving: Boolean, error: String? = null, onClick: () -> Unit) {
    if (palette.material) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (error != null) Text(error, color = palette.disconnect, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            PressFeedback(RowPressFeedback) { source, feedback, _ ->
                Button(onClick = onClick, enabled = enabled && !saving, interactionSource = source,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    if (saving) CircularWavyProgressIndicator(Modifier.size(28.dp).semantics { contentDescription = text },
                        color = LocalContentColor.current, trackColor = LocalContentColor.current.copy(alpha = .18f))
                    else Text(text, modifier = feedback, style = AppTypography.form)
                }
            }
        }
        return
    }
    AppFormSection {
        if (error != null) {
            Text(error, Modifier.padding(16.dp), color = palette.disconnect)
            AppFormDivider()
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clickable(interactionSource = null, indication = RowPressFeedback, enabled = enabled && !saving,
                role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart) {
            if (saving) CircularProgressIndicator(Modifier.size(20.dp).semantics { contentDescription = text },
                color = palette.accent, strokeWidth = 2.dp)
            else Text(text, style = AppTypography.form, color = if (enabled) palette.accent else palette.placeholder)
        }
    }
}

@Composable
internal fun AppFormText(text: String, bold: Boolean = false, muted: Boolean = false) {
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart) {
        Text(text, fontSize = 17.sp, lineHeight = 22.sp, color = if (muted) palette.muted else palette.text,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    }
}
