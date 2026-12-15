package dev.mobilespeak.mobilespeak

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val formGroup = Color(0xFF2C2C2E)
internal val formShape = RoundedCornerShape(26.dp)

// Both sheets skip the partial anchor. Material measures the hidden offset at
// the available bottom and the expanded offset one measured sheet height above it.
@OptIn(ExperimentalMaterial3Api::class)
internal class SheetMotion(val state: SheetState) {
    private var bottom by mutableIntStateOf(0)
    private var height by mutableIntStateOf(0)

    var closing by mutableStateOf(false)
        private set

    fun dismiss() { closing = true }

    @Composable
    fun DismissEffect(locked: Boolean, onClose: () -> Unit) {
        val currentClose by rememberUpdatedState(onClose)
        // A successful edit can unlock and request dismissal in the same frame.
        LaunchedEffect(this, closing, locked) {
            if (closing && !locked) {
                try {
                    state.hide()
                    if (!state.isVisible) currentClose()
                } finally {
                    closing = false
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
    return remember(state) { SheetMotion(state) }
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
    ModalBottomSheet(
        onDismissRequest = { if (!saving) onClose() },
        sheetState = sheet,
        // Draw outside the moving surface, before insets and the Material width cap.
        modifier = Modifier.fillMaxWidth().drawBehind {
            drawRect(Color.Black, alpha = .55f * motion.progress)
        }.wrapContentWidth().statusBarsPadding().padding(top = 12.dp).imePadding()
            .then(motion.measure),
        containerColor = Color(0xFF1C1C1E), contentColor = Palette.text,
        shape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp),
        // Keep Material's outside-tap and accessibility handling without double dimming.
        dragHandle = null, scrimColor = Color.Transparent,
        sheetGesturesEnabled = !saving && swipeToClose,
        properties = ModalBottomSheetProperties(shouldDismissOnClickOutside = !saving),
    ) {
        // Material 3 registers its back callback when the dialog is created.
        // Intercept before it hides the sheet while a submission is pending.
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
            .padding(vertical = 2.dp).background(Color(0xFF3A3A3E), RoundedCornerShape(50))
            .widthIn(min = 66.dp).heightIn(min = 44.dp).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center) {
            Text(stringResource(closeLabel), fontSize = 17.sp, lineHeight = 22.sp, textAlign = TextAlign.Center,
                color = if (enabled) Palette.accent else Palette.muted)
        }
        Text(title, Modifier.semantics { heading() }, fontSize = 17.sp, lineHeight = 22.sp,
            textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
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
internal fun AppForm(
    title: Int, onClose: () -> Unit, saving: Boolean = false, closeLabel: Int = R.string.action_cancel,
    firstHeader: String? = null, content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 16.dp)) {
        AppSheetHeader(stringResource(title), !saving, closeLabel, onClose)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
            if (firstHeader == null) Spacer(Modifier.height(32.dp))
            else Text(firstHeader, Modifier.padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 8.dp),
                color = Palette.muted, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Column(verticalArrangement = Arrangement.spacedBy(35.dp), content = content)
        }
    }
}

@Composable
internal fun AppFormSection(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(formShape).background(formGroup), content = content)
}

@Composable
internal fun AppFormDivider() {
    HorizontalDivider(Modifier.padding(start = 16.dp), color = Color(0xFF424246))
}

@Composable
internal fun AppFormField(
    value: String, onChange: (String) -> Unit, label: Int, enabled: Boolean = true,
    keyboard: KeyboardType = KeyboardType.Text, multiline: Boolean = false, labeled: Boolean = false,
    autoCorrect: Boolean = keyboard == KeyboardType.Text, showPlaceholder: Boolean = !labeled,
) {
    val name = stringResource(label)
    BasicTextField(
        value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = name }, enabled = enabled,
        singleLine = !multiline, keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = autoCorrect),
        visualTransformation = if (keyboard == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None,
        textStyle = TextStyle(color = Palette.text, fontSize = 17.sp, lineHeight = 22.sp),
        cursorBrush = SolidColor(Palette.accent),
    ) { field ->
        Column(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center) {
            if (labeled) Text(name, Modifier.padding(bottom = 6.dp).clearAndSetSemantics {},
                fontSize = 15.sp, color = Palette.muted)
            Box(Modifier.fillMaxWidth().heightIn(min = if (multiline) 120.dp else 22.dp)) {
                if (value.isEmpty() && showPlaceholder) Text(name, Modifier.clearAndSetSemantics {},
                    color = Color(0xFF646468), fontSize = 17.sp, lineHeight = 22.sp)
                field()
            }
        }
    }
}

@Composable
internal fun AppFormAction(text: String, enabled: Boolean, saving: Boolean, error: String? = null, onClick: () -> Unit) {
    AppFormSection {
        if (error != null) {
            Text(error, Modifier.padding(16.dp), color = Palette.disconnect)
            AppFormDivider()
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clickable(interactionSource = null, indication = RowPressFeedback, enabled = enabled && !saving,
                role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart) {
            if (saving) CircularProgressIndicator(Modifier.size(20.dp).semantics { contentDescription = text },
                color = Palette.accent, strokeWidth = 2.dp)
            else Text(text, fontSize = 17.sp, lineHeight = 22.sp, color = if (enabled) Palette.accent else Color(0xFF646468))
        }
    }
}

@Composable
internal fun AppFormText(text: String, bold: Boolean = false, muted: Boolean = false) {
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart) {
        Text(text, fontSize = 17.sp, lineHeight = 22.sp, color = if (muted) Palette.muted else Palette.text,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    }
}
