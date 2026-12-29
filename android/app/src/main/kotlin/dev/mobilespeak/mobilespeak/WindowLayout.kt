package dev.mobilespeak.mobilespeak

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowMetricsCalculator

internal enum class Columns { Single, Double }

// All coordinates are window-relative dp. A separating fold can have zero thickness.
internal data class Fold(val bounds: Rect, val vertical: Boolean)

internal data class WindowLayout(
    val bounds: Rect,
    val content: Rect,
    val fontScale: Float,
    val folds: List<Fold>,
    val regions: List<Rect>,
    val capacity: Columns,
    val compactLandscape: Boolean = false,
    val tabletDrawer: Boolean = minOf(bounds.width, bounds.height) >= 600f,
) {
    // Retain the actual pair, not just a count. A hinge may leave neither
    // region large enough for both columns on its own.
    data class PairArea(
        val left: Rect, val chat: Rect, val separated: Boolean = false,
    ) {
        val bounds get() = Rect(left.left, left.top, chat.right, chat.bottom)
        val focusedBounds get() = if (separated) bounds.copy(left = chat.left) else bounds
    }

    fun panes(channelHome: Boolean): PairArea? {
        if (!channelHome || !supportsTwo || fontScale >= 1.5f) return null
        val extra = (fontScale - 1f).coerceAtLeast(0f)
        val row = regions.filter { it.height >= minimumHeight(compactLandscape, extra) }.sortedBy { it.left }
        val minimum = 300 + 160 * extra
        val main = mainWidth(compactLandscape, extra)
        return row.mapNotNull { region ->
            if (region.width < minimum) return@mapNotNull null
            if (region.width >= listWidth(compactLandscape, extra) + 1 + main) {
                val available = region.width - 1
                val width = maxOf(minimum, minOf(available * .45f, 402f, available - main))
                PairArea(region.copy(right = region.left + width), region.copy(left = region.left + width + 1))
            } else {
                val peer = row.firstOrNull { it.top == region.top && it.bottom == region.bottom &&
                    it.left >= region.right && it.width >= main } ?: return@mapNotNull null
                // A zero-width separating crease still divides the window.
                // Reserve the divider on the sidebar side of the crease.
                val end = minOf(region.right, peer.left - 1)
                PairArea(region.copy(left = maxOf(region.left, end - 402), right = end), peer, separated = true)
            }
        }.maxByOrNull { it.bounds.width * it.bounds.height }
    }

    fun exclusion(area: Rect = regions.maxBy { it.width * it.height }) = WindowInsets(
        left = (if (area.left > content.left) area.left else 0f).dp,
        top = (if (area.top > content.top) area.top else 0f).dp,
        right = (if (area.right < content.right) bounds.right - area.right else 0f).dp,
        bottom = (if (area.bottom < content.bottom) bounds.bottom - area.bottom else 0f).dp,
    )
    val largeWindow get() = minOf(bounds.width, bounds.height) >= 600f
    val usesPaneLayout get() = largeWindow || compactLandscape
    val compact get() = capacity == Columns.Single
    val supportsTwo get() = capacity != Columns.Single

    companion object {
        private fun listWidth(short: Boolean, extra: Float) = (if (short) 300 else 320) + 160 * extra
        private fun mainWidth(short: Boolean, extra: Float) = (if (short) 320 else 360) + 160 * extra
        private fun minimumHeight(short: Boolean, extra: Float) = (if (short) 280 else 388) + 128 * extra

        fun measure(
            bounds: Rect, content: Rect, fontScale: Float, folds: List<Fold>, previous: Columns,
            phone: Boolean = false,
        ): WindowLayout {
            val compactLandscape = phone && bounds.width > bounds.height && folds.isEmpty()
            val regions = folds.fold(listOf(content)) { parts, fold ->
                val cut = fold.bounds
                parts.flatMap { rect ->
                    // A cut can start inside a system inset or end at the
                    // window edge. Keep only the unobstructed portion(s).
                    if (cut.right <= rect.left || cut.left >= rect.right ||
                        cut.bottom <= rect.top || cut.top >= rect.bottom) {
                        listOf(rect)
                    } else if (fold.vertical) {
                        listOfNotNull(
                            rect.copy(right = cut.left).takeIf { cut.left > rect.left },
                            rect.copy(left = cut.right).takeIf { cut.right < rect.right },
                        )
                    } else {
                        listOfNotNull(
                            rect.copy(bottom = cut.top).takeIf { cut.top > rect.top },
                            rect.copy(top = cut.bottom).takeIf { cut.bottom < rect.bottom },
                        )
                    }
                }
            }.ifEmpty { listOf(Rect.Zero) }
            val extra = (fontScale - 1f).coerceAtLeast(0f)
            val left = listWidth(compactLandscape, extra)
            val main = mainWidth(compactLandscape, extra)
            val height = minimumHeight(compactLandscape, extra)
            // A pane must fit wholly on one side of a separating feature.
            fun fitsPair(): Boolean {
                val entering = previous == Columns.Single
                val minHeight = height + if (entering) 16 else 0
                val widths = listOf(left, main)
                return regions.filter { it.height >= minHeight }.groupBy { it.top to it.bottom }.values.any { row ->
                    var next = 0
                    for (region in row.sortedBy { it.left }) {
                        var free = region.width
                        while (next < widths.size) {
                            val need = widths[next] + if (entering && next == 1) 24 else 0
                            if (free < need) break
                            free -= need + 1
                            next++
                        }
                    }
                    next == widths.size
                }
            }
            val capacity = if (fitsPair()) Columns.Double else Columns.Single
            return WindowLayout(bounds, content, fontScale, folds, regions, capacity, compactLandscape, tabletDrawer = !phone)
        }
    }
}

internal val LocalWindowLayout = compositionLocalOf<WindowLayout?> { null }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WindowLayoutProvider(content: @Composable () -> Unit) {
    val activity = LocalActivity.current
    val tracker = remember(activity) { activity?.let { WindowInfoTracker.getOrCreate(it).windowLayoutInfo(it) } }
    val info = tracker?.collectAsStateWithLifecycle(null)?.value
    val density = LocalDensity.current
    val size = LocalWindowInfo.current.containerSize
    // Read raw insets above the Scaffold. safeDrawing would also include the IME.
    val bars = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout).union(WindowInsets.waterfall)
    val bounds = Rect(0f, 0f, size.width / density.density, size.height / density.density)
    val left = bars.getLeft(density, LayoutDirection.Ltr) / density.density
    val top = bars.getTop(density) / density.density
    val safe = Rect(left, top,
        maxOf(left, bounds.right - bars.getRight(density, LayoutDirection.Ltr) / density.density),
        maxOf(top, bounds.bottom - bars.getBottom(density) / density.density))
    val folds = remember(info, density) {
        info?.displayFeatures?.filterIsInstance<FoldingFeature>()?.filter {
            it.isSeparating || it.occlusionType == FoldingFeature.OcclusionType.FULL
        }?.map {
            val r = it.bounds
            val d = density.density
            Fold(Rect(r.left / d, r.top / d, r.right / d, r.bottom / d), it.orientation == FoldingFeature.Orientation.VERTICAL)
        }.orEmpty()
    }
    val previous = retain { mutableStateOf(Columns.Single) }
    // A short freeform tablet window must keep the tablet thresholds. Only
    // use the display's maximum bounds to identify phones, never to size panes.
    val phone = remember(activity, size, density.density) {
        activity != null &&
            WindowMetricsCalculator.getOrCreate().computeMaximumWindowMetrics(activity).bounds.let {
                minOf(it.width(), it.height()) / density.density < 600f
            }
    }
    val layout = WindowLayout.measure(bounds, safe, density.fontScale, folds, previous.value, phone)
    SideEffect {
        if (!safe.isEmpty && info != null) previous.value = layout.capacity
    }
    CompositionLocalProvider(LocalWindowLayout provides layout, content = content)
}
