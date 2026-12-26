package dev.mobilespeak.mobilespeak

import android.content.Context
import android.os.Build
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

internal enum class AppTheme(val key: String, val title: Int) {
    // Keep Material You's key for upgrades and per-theme colors.
    Classic("classic", R.string.appearance_default), Material("material", R.string.appearance_material)
}

internal enum class DisplayMode(val key: String, val title: Int) {
    System("system", R.string.appearance_system), Light("light", R.string.appearance_light), Dark("dark", R.string.appearance_dark)
}

internal enum class Accent(val key: String, val title: Int, val fill: Color, val light: Color, val dark: Color) {
    Indigo("indigo", R.string.accent_indigo, Color(0xFF5865F2), Color(0xFF414DC7), Color(0xFFB8BEFF)),
    Blue("blue", R.string.accent_blue, Color(0xFF1565C0), Color(0xFF1255A6), Color(0xFF83BEFF)),
    Purple("purple", R.string.accent_purple, Color(0xFF8546C6), Color(0xFF7332AD), Color(0xFFD5A6FF)),
    Pink("pink", R.string.accent_pink, Color(0xFFB82B74), Color(0xFFA32163), Color(0xFFFF9FD0)),
    Red("red", R.string.accent_red, Color(0xFFB53536), Color(0xFFA22929), Color(0xFFFFAAA2)),
    Orange("orange", R.string.accent_orange, Color(0xFFAC490D), Color(0xFF913D08), Color(0xFFFFB37C)),
    Green("green", R.string.accent_green, Color(0xFF12734D), Color(0xFF0E6242), Color(0xFF7DDFB0)),
    Cyan("cyan", R.string.accent_cyan, Color(0xFF006E80), Color(0xFF005F72), Color(0xFF72D9EC))
}

internal data class ThemeOptions(val accent: Accent, val dynamic: Boolean)

internal class AppearanceSettings(context: Context) {
    private val prefs = context.getSharedPreferences("mobilespeak.settings", Context.MODE_PRIVATE)
    var theme by mutableStateOf(AppTheme.Classic)
        private set
    var mode by mutableStateOf(DisplayMode.Dark)
        private set
    private val options = mutableStateMapOf<AppTheme, ThemeOptions>()

    init {
        val stored = prefs.all
        theme = AppTheme.entries.find { it.key == stored["appearance.theme"] } ?: AppTheme.Classic
        // Preserve the active theme's mode on upgrade, even if it used its implicit default.
        mode = DisplayMode.entries.find { it.key == stored["appearance.mode"] } ?: run {
            val initial = DisplayMode.entries.find { it.key == stored["appearance.${theme.key}.mode"] }
                ?: if (theme == AppTheme.Classic) DisplayMode.Dark else DisplayMode.System
            prefs.edit { putString("appearance.mode", initial.key) }
            initial
        }
        for (t in AppTheme.entries) {
            val prefix = "appearance." + t.key
            options[t] = ThemeOptions(
                Accent.entries.find { it.key == stored[prefix + ".accent"] } ?: Accent.Indigo,
                t == AppTheme.Material && (stored[prefix + ".dynamic"] as? Boolean ?: true),
            )
        }
    }

    fun configuration(theme: AppTheme) = options.getValue(theme)
    val current get() = configuration(theme)

    fun select(next: AppTheme) {
        if (theme == next) return
        prefs.edit { putString("appearance.theme", next.key) }
        theme = next
    }

    fun update(mode: DisplayMode) {
        if (this.mode == mode) return
        prefs.edit { putString("appearance.mode", mode.key) }
        this.mode = mode
    }

    fun update(next: ThemeOptions) {
        if (next == current) return
        val prefix = "appearance." + theme.key
        prefs.edit {
            putString(prefix + ".accent", next.accent.key)
            if (theme == AppTheme.Material) putBoolean(prefix + ".dynamic", next.dynamic)
        }
        options[theme] = next
    }
}

@Immutable
internal class AppPalette(val dark: Boolean, val preset: Accent, private val scheme: ColorScheme? = null) {
    val material = scheme != null
    val original = !material && dark && preset == Accent.Indigo
    val cardRadius = if (material) 20.dp else 14.dp
    val cardShape = RoundedCornerShape(cardRadius)
    val groupSpacing = if (material) 20.dp else 35.dp
    val inputShape = RoundedCornerShape(if (material) 22.dp else 5.dp)
    val text = if (dark) scheme?.onSurface ?: Color(0xFFF2F3F5) else Color.Black
    val background = scheme?.let { if (dark) it.surface else it.surfaceContainerLow }
        ?: if (dark) Color(0xFF2B2D31) else Color(0xFFF3F5F9)
    val bottom = scheme?.surfaceContainer ?: if (dark) Color(0xFF292B2F) else Color(0xFFEAEDF3)
    val card = scheme?.let { if (dark) it.surfaceContainerLow else it.surfaceContainerLowest }
        ?: if (dark) Color(0xFF36393F) else Color.White
    val muted = scheme?.onSurfaceVariant ?: if (original) Color(0xFF949BA4) else if (dark) Color(0xFFAEB5BF) else Color(0xFF555F70)
    val border = scheme?.outlineVariant ?: if (dark) Color(0xFF3A3E46) else Color(0xFFD3D9E3)
    val accent = scheme?.primary ?: if (original) preset.fill else if (dark) preset.dark else preset.light
    val selectionMark = if (original) preset.dark else accent
    val fill = scheme?.primary ?: preset.fill
    val onFill = scheme?.onPrimary ?: if (original) text else Color.White
    fun messageTime(own: Boolean) = when {
        own -> if (original) Color.White else onFill
        original -> Color(0xFFAEB5BF)
        else -> muted
    }
    val selected = scheme?.primaryContainer ?: if (original) Color(0xFF3A3D42) else
        accent.copy(alpha = if (dark) .17f else .11f).compositeOver(background)
    val onSelected = scheme?.onPrimaryContainer ?: if (original) text else accent
    val drawerCard = if (scheme == null) card else if (dark) scheme.surfaceContainerHighest else scheme.surfaceContainerLowest
    val green = if (original) Color(0xFF23A559) else if (dark) Color(0xFF64DD98) else Color(0xFF087342)
    val transmitting = if (original) green else Color(0xFF087342)
    val disconnect = scheme?.error ?: if (original) Color(0xFFC83F4A) else if (dark) Color(0xFFFF9DA5) else Color(0xFFB31B38)
    val badge = if (dark) Color(0xFFC83F4A) else Color(0xFFB31B38)
    val warning = if (dark) Color(0xFFFFB340) else Color(0xFF8B4B00)
    val errorBackground = scheme?.errorContainer ?: if (dark) Color(0xFF542A30) else Color(0xFFFFE1E5)
    val onErrorBackground = scheme?.onErrorContainer ?: text
    val blocked = if (dark) Color(0xFF202225) else Color(0xFFFFE1E5)
    val icon = if (original) Color.White else text
    val input = scheme?.surfaceContainerHighest ?: if (dark) Color.Black else Color.White
    val placeholder = if (original) Color(0xFF646468) else muted
    val sheet = scheme?.surfaceContainerLow ?: if (dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    val group = scheme?.surfaceContainerHigh ?: if (dark) Color(0xFF2C2C2E) else Color.White
    val close = scheme?.secondaryContainer ?: if (dark) Color(0xFF3A3A3E) else Color.White
    val divider = scheme?.outlineVariant ?: if (dark) Color(0xFF424246) else Color(0xFFD3D9E3)
    val disabled = if (original) Color(0xFF424448) else text.copy(alpha = .12f).compositeOver(bottom)
    val onDisabled = if (original) Color(0xFFD0D0D1) else text.copy(alpha = .55f)
    val track = if (dark) Color.White.copy(alpha = .12f) else text.copy(alpha = .2f)
    val thumb = if (dark) Color.White else accent
    val switchOff = if (dark) Color(0xFF63656B) else Color(0xFF858D99)

    // Preserve the inherited component defaults of the original dark theme.
    val colors = if (scheme != null) {
        if (dark) scheme else scheme.copy(onSurface = text, onBackground = text)
    } else if (original) darkColorScheme(
        background = background, surface = card, surfaceVariant = selected, primary = accent,
        secondary = green, error = disconnect, onBackground = text, onPrimary = text, onSurface = text,
    ) else (if (dark) darkColorScheme() else lightColorScheme()).copy(
        background = background, surface = card, surfaceVariant = selected, primary = accent,
        secondary = green, error = disconnect, onBackground = text, onPrimary = if (dark) background else onFill, onSurface = text,
        primaryContainer = selected, onPrimaryContainer = onSelected, onSurfaceVariant = muted,
        outline = muted, outlineVariant = border, errorContainer = errorBackground, onErrorContainer = text,
    )
}

// Standalone components and tests without a provider retain the original appearance.
internal val Palette = AppPalette(true, Accent.Indigo)
internal val LocalPalette = compositionLocalOf { Palette }
internal val palette: AppPalette @Composable @ReadOnlyComposable get() = LocalPalette.current
internal val LocalAppearance = staticCompositionLocalOf<AppearanceSettings?> { null }
private val LocalResume = compositionLocalOf { 0 }

@Composable
internal fun rememberPalette(theme: AppTheme, options: ThemeOptions, mode: DisplayMode): AppPalette {
    val context = LocalContext.current
    val dark = when (mode) {
        DisplayMode.Dark -> true
        DisplayMode.Light -> false
        DisplayMode.System -> isSystemInDarkTheme()
    }
    val dynamic = theme == AppTheme.Material && options.dynamic && Build.VERSION.SDK_INT >= 31
    val config = if (dynamic) LocalConfiguration.current else null
    val resume = if (dynamic) LocalResume.current else 0
    return remember(context, theme, options, dark, config, resume) {
        val scheme = when {
            theme == AppTheme.Classic -> null
            dynamic -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            else -> options.accent.materialScheme(dark)
        }
        AppPalette(dark, options.accent, scheme)
    }
}

@Composable
internal fun MobileSpeakTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val settings = remember { AppearanceSettings(context.applicationContext) }
    var resume by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resume++
        onPauseOrDispose {}
    }
    CompositionLocalProvider(LocalAppearance provides settings, LocalResume provides resume) {
        val p = rememberPalette(settings.theme, settings.current, settings.mode)
        val window = LocalActivity.current?.window
        if (window != null) {
            TransparentNavigationBar(window)
            DisposableEffect(window, p, isSystemInDarkTheme()) {
                window.setBackgroundDrawable(p.background.toArgb().toDrawable())
                window.applyBarColors(p.dark)
                onDispose {}
            }
        }
        CompositionLocalProvider(LocalPalette provides p, LocalContentColor provides p.text) {
            // One host keeps the composition (including navigation and drafts) alive across switches.
            MaterialExpressiveTheme(
                colorScheme = p.colors,
                motionScheme = if (p.material) MotionScheme.expressive() else MotionScheme.standard(),
                shapes = if (p.material) expressiveShapes else MaterialTheme.shapes,
                typography = MaterialTheme.typography,
            ) {
                ProvideTextStyle(AppTypography.body, content)
            }
        }
    }
}

private val expressiveShapes = Shapes(large = ShapeDefaults.LargeIncreased)

// The app paints the bottom surface (or the modal scrim) under the system controls.
// Each sheet has its own Window, with its own navigation bar contrast setting.
@Suppress("DEPRECATION")
@Composable
private fun TransparentNavigationBar(window: Window) {
    if (Build.VERSION.SDK_INT < 26) return
    DisposableEffect(window) {
        val color = window.navigationBarColor
        val divider = if (Build.VERSION.SDK_INT >= 28) window.navigationBarDividerColor else 0
        val contrast = Build.VERSION.SDK_INT >= 29 && window.isNavigationBarContrastEnforced
        if (Build.VERSION.SDK_INT < 35) window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT in 28..34) window.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        onDispose {
            if (Build.VERSION.SDK_INT < 35) window.navigationBarColor = color
            if (Build.VERSION.SDK_INT in 28..34) window.navigationBarDividerColor = divider
            if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = contrast
        }
    }
}

@Suppress("DEPRECATION")
private fun Window.applyBarColors(dark: Boolean, lightNavigationBar: Boolean = !dark) {
    if (Build.VERSION.SDK_INT >= 29) decorView.isForceDarkAllowed = false
    WindowCompat.getInsetsController(this, decorView).apply {
        isAppearanceLightStatusBars = !dark
        isAppearanceLightNavigationBars = lightNavigationBar
    }
    // Android 7 only supports white navigation buttons.
    if (Build.VERSION.SDK_INT < 26) navigationBarColor = Palette.bottom.toArgb()
}

@Composable
internal fun DialogBarColors(lightNavigationBar: Boolean = !palette.dark) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val dark = palette.dark
    TransparentNavigationBar(window)
    DisposableEffect(window, dark, lightNavigationBar) {
        window.applyBarColors(dark, lightNavigationBar)
        onDispose {}
    }
}
