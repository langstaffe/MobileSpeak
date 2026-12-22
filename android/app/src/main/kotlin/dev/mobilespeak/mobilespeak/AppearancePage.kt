package dev.mobilespeak.mobilespeak

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun AppearancePage() {
    val store = LocalAppearance.current ?: return
    val current = store.current
    val supportsDynamic = store.theme == AppTheme.Material && Build.VERSION.SDK_INT >= 31
    val manual = !supportsDynamic || !current.dynamic
    Section(R.string.appearance_theme) {
        BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
            if (maxWidth < 304.dp || LocalDensity.current.fontScale >= 1.3f) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTheme.entries.forEach { ThemeCard(it, store, Modifier.fillMaxWidth()) }
                }
            } else {
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTheme.entries.forEach { ThemeCard(it, store, Modifier.weight(1f).fillMaxHeight(), twoLines = true) }
                }
            }
        }
    }
    Section(R.string.appearance_mode) {
        SettingsChoices(DisplayMode.entries, { it.title }, { it == store.mode }, compact = true,
            classicIndicator = { if (it) Icon(UiIcons.Check, null, Modifier.size(20.dp), tint = palette.selectionMark) },
        ) { mode -> store.update(mode) }
    }
    if (supportsDynamic) {
        Row(Modifier.fillMaxWidth().clip(palette.cardShape).background(palette.card)
            .toggleable(current.dynamic, interactionSource = null, indication = null,
                role = Role.Switch) { store.update(current.copy(dynamic = it)) }
            .padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.appearance_dynamic))
                Text(stringResource(R.string.appearance_dynamic_info), style = AppTypography.footnote, color = palette.muted)
            }
            Switch(current.dynamic, onCheckedChange = null)
        }
    }
    Section(R.string.appearance_accent) {
        Column(Modifier.fillMaxWidth().background(palette.card, palette.cardShape)
            .padding(10.dp).selectableGroup().alpha(if (manual) 1f else .38f),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Accent.entries.chunked(4).forEach { group ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (accent in group) {
                        val name = stringResource(accent.title)
                        val chosen = current.accent == accent
                        Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                            .selectable(chosen, interactionSource = null, indication = RowPressFeedback,
                                enabled = manual, role = Role.RadioButton) { store.update(current.copy(accent = accent)) }
                            .semantics { contentDescription = name }, contentAlignment = Alignment.Center) {
                            if (chosen) Box(Modifier.size(44.dp).border(2.dp, palette.text, CircleShape))
                            Box(Modifier.size(34.dp).background(accent.fill, CircleShape), contentAlignment = Alignment.Center) {
                                if (chosen) Icon(UiIcons.Check, null, Modifier.size(18.dp), tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(title), Modifier.semantics { heading() }, style = AppTypography.headline)
        content()
    }
}

@Composable
private fun ThemeCard(theme: AppTheme, store: AppearanceSettings, modifier: Modifier, twoLines: Boolean = false) {
    val chosen = theme == store.theme
    val preview = rememberPalette(theme, store.configuration(theme), store.mode)
    val shape = palette.cardShape
    Column(modifier.clip(shape).background(palette.card)
        .border(if (chosen) 2.dp else 1.dp, if (chosen) palette.selectionMark else palette.border, shape)
        .selectable(chosen, interactionSource = null, indication = RowPressFeedback, role = Role.RadioButton) { store.select(theme) }
        .padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CompositionLocalProvider(LocalPalette provides preview) { ThemePreview(preview) }
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(theme.title), Modifier.weight(1f), fontSize = 15.sp, lineHeight = 19.sp,
                minLines = if (twoLines) 2 else 1, fontWeight = FontWeight.SemiBold)
            Box(Modifier.size(18.dp).then(if (chosen) Modifier.background(palette.selectionMark, CircleShape)
                else Modifier.border(1.dp, palette.muted, CircleShape)), contentAlignment = Alignment.Center) {
                if (chosen) Icon(UiIcons.Check, null, Modifier.size(13.dp), tint = if (palette.material) palette.onFill else palette.card)
            }
        }
    }
}

@Composable
private fun ThemePreview(p: AppPalette) {
    Column(Modifier.fillMaxWidth().background(p.background, RoundedCornerShape(10.dp)).padding(8.dp)
        .clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.padding(5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(11.dp).background(p.fill, CircleShape))
            Box(Modifier.size(43.dp, 4.dp).background(p.text, CircleShape))
        }
        repeat(2) { i ->
            val shape = RoundedCornerShape(if (p.material) 10.dp else 5.dp)
            val color = if (i == 0) p.onSelected else p.muted
            Row(Modifier.fillMaxWidth().heightIn(min = 27.dp).background(if (i == 0) p.selected else p.card, shape)
                .then(if (p.material) Modifier else Modifier.border(1.dp, if (i == 0) p.accent else p.border, shape)).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (p.material) {
                    Box(Modifier.size(15.dp).background(if (i == 0) p.fill else p.colors.secondaryContainer,
                        if (i == 0) RoundedCornerShape(5.dp) else CircleShape), contentAlignment = Alignment.Center) {
                        Icon(UiIcons.Number, null, Modifier.size(10.dp), tint = if (i == 0) p.onFill else p.colors.onSecondaryContainer)
                    }
                } else Icon(UiIcons.Number, null, Modifier.size(11.dp), tint = color)
                Box(Modifier.size(if (i == 0) 37.dp else 26.dp, 3.dp).background(color, CircleShape))
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(6.dp).background(p.green, CircleShape))
            }
        }
        val drawer = if (p.material) RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp) else RoundedCornerShape(0.dp)
        Row(Modifier.background(p.bottom, drawer).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(UiIcons.Wave, null, Modifier.size(11.dp), tint = p.green)
            Spacer(Modifier.weight(1f))
            Icon(UiIcons.Mic, null, Modifier.size(11.dp), tint = p.text)
            Icon(UiIcons.Speaker, null, Modifier.size(11.dp), tint = p.text)
        }
        Row(Modifier.fillMaxWidth().background(p.bottom).padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp, 15.dp).background(if (p.material) p.colors.secondaryContainer else p.bottom, CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(UiIcons.Number, null, Modifier.size(11.dp), tint = p.accent)
            }
            Icon(UiIcons.People, null, Modifier.size(11.dp), tint = p.muted)
            Icon(UiIcons.Gear, null, Modifier.size(11.dp), tint = p.muted)
        }
    }
}
