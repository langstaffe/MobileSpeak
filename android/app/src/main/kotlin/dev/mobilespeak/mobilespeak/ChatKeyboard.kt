package dev.mobilespeak.mobilespeak

import android.animation.ValueAnimator
import android.os.Build
import android.os.CancellationSignal
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.OverScroller
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.core.animation.doOnEnd
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsAnimationControlListenerCompat
import androidx.core.view.WindowInsetsAnimationControllerCompat
import androidx.core.view.WindowInsetsCompat.Type
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun rememberChatKeyboard(active: Boolean, list: LazyListState): ChatKeyboard {
    val view = LocalView.current
    val focus = LocalFocusManager.current
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val window = LocalActivity.current?.window
    // Focus can survive a navigation transition without another onFocusChanged callback.
    val keyboard = remember(view, window) {
        ChatKeyboard(view, window?.let { WindowCompat.getInsetsController(it, view) })
    }
    LifecycleResumeEffect(keyboard, active) {
        onPauseOrDispose { keyboard.cancel() }
    }
    LaunchedEffect(keyboard, density, active) {
        if (!active) return@LaunchedEffect
        var shown = false
        snapshotFlow { ime.getBottom(density) > 0 || keyboard.controlling }.collect { visible ->
            if (shown && !visible && keyboard.focused) focus.clearFocus()
            shown = visible
        }
    }
    // Only compensate a shrinking viewport if the previous layout ended at the last row.
    LaunchedEffect(list, keyboard) {
        var height = 0
        var atEnd = false
        snapshotFlow { list.layoutInfo }.collect { info ->
            val next = info.viewportSize.height
            if (next < height && atEnd && !list.isScrollInProgress && !keyboard.touching) {
                list.dispatchRawDelta((height - next).toFloat())
            }
            height = next
            atEnd = !list.canScrollForward
        }
    }
    return keyboard
}

internal class ChatKeyboard(private val view: View, private val window: WindowInsetsControllerCompat?) {
    private var coordinates: LayoutCoordinates? = null
    private var onMessage = false
    var dismissChatActions: () -> Unit = {}
    var focused = false
    var touching = false
        private set
    private var drag by mutableStateOf<ImeDrag?>(null)
    val controlling get() = drag != null

    fun cancel() {
        drag?.cancel()
        drag = null
    }

    // Mark hit-tested content without adding a click action to selectable text.
    val message = Modifier.pointerInput(this) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onMessage = true
        }
    }

    @Composable
    fun historyModifier(): Modifier {
        val ime = WindowInsets.ime
        val bars = WindowInsets.navigationBars
        return Modifier.onGloballyPositioned { coordinates = it }.pointerInput(this, ime, bars) {
            trackGesture(ime, bars)
        }
    }

    private suspend fun PointerInputScope.trackGesture(
        ime: WindowInsets, bars: WindowInsets,
    ) {
        val config = ViewConfiguration.get(view.context)
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (window == null || controlling) return@awaitEachGesture
            onMessage = false
            touching = true
            var crossed = false
            var released = false
            try {
                val root = view.rootView
                val velocity = VelocityTracker()
                velocity.addPointerInputChange(down)
                var moved = false
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.singleOrNull() ?: break
                    if (change.id != down.id || change.isConsumed) break
                    // Compose may synthesize a release without an underlying UP on cancellation.
                    if (!change.pressed && event.motionEvent?.actionMasked != MotionEvent.ACTION_UP) break
                    val delta = change.position - down.position
                    val elapsed = change.uptimeMillis - down.uptimeMillis
                    if (!moved && elapsed >= viewConfiguration.longPressTimeoutMillis) break
                    if (!moved && delta.getDistance() > viewConfiguration.touchSlop) {
                        moved = true
                        // Only observe the initial direction. The list still owns the drag.
                        if (delta.y > abs(delta.x)) dismissChatActions()
                    }
                    velocity.addPointerInputChange(change)
                    val layout = coordinates?.takeIf { it.isAttached } ?: break
                    val y = layout.localToWindow(change.position).y
                    // Root insets may already describe the animation target. Read the
                    // same per-frame IME inset used by imePadding until we take control.
                    val bottom = (root.height - y).roundToInt()
                    val height = ime.getBottom(this)
                    if (!crossed && focused && height > bars.getBottom(this) && moved &&
                        delta.y > abs(delta.x) && change.position.y > change.previousPosition.y && bottom < height) {
                        crossed = true
                        if (Build.VERSION.SDK_INT >= 30) {
                            val request = ImeDrag(view, window) { if (drag === it) drag = null }
                            drag = request
                            request.start()
                        } else {
                            window.hide(Type.ime())
                        }
                    }
                    if (crossed) {
                        change.consume()
                        drag?.move(bottom)
                    }
                    if (!change.pressed) {
                        released = true
                        if (crossed) {
                            val limit = config.scaledMaximumFlingVelocity.toFloat()
                            // A held finger may produce no MOVE samples until UP. Do not
                            // apply the velocity from before the pause to a stationary release.
                            val paused = change.uptimeMillis - change.previousUptimeMillis >= ViewConfiguration.getTapTimeout()
                            val speed = if (paused) 0f else velocity.calculateVelocity().y.coerceIn(-limit, limit)
                            drag?.release(if (abs(speed) >= config.scaledMinimumFlingVelocity) speed.toInt() else 0)
                        } else if (!moved && !onMessage) {
                            dismissChatActions()
                            if (focused) window.hide(Type.ime())
                        }
                        break
                    }
                } while (true)
            } finally {
                touching = false
                if (crossed && !released) drag?.restore()
            }
        }
    }
}

// A request can become ready after ACTION_UP. Keep the final position and release
// velocity until the system grants control, and discard callbacks after disposal.
private class ImeDrag(
    private val view: View,
    private val window: WindowInsetsControllerCompat,
    private val done: (ImeDrag) -> Unit,
) : WindowInsetsAnimationControlListenerCompat {
    private val signal = CancellationSignal()
    private var controller: WindowInsetsAnimationControllerCompat? = null
    private var animation: ValueAnimator? = null
    private var remaining: Int? = null
    private var releaseSpeed: Int? = null
    private var restoring = false
    private var ended = false

    fun start() {
        window.controlWindowInsetsAnimation(Type.ime(), -1, null, signal, this)
    }

    override fun onReady(controller: WindowInsetsAnimationControllerCompat, types: Int) {
        if (ended || controller.shownStateInsets.bottom <= controller.hiddenStateInsets.bottom) {
            if (controller.isReady) controller.finish(true)
            if (!ended && !restoring && view.hasWindowFocus()) window.hide(Type.ime())
            end()
            return
        }
        this.controller = controller
        remaining?.let(::move)
        releaseSpeed?.let { release(it) }
    }

    fun move(bottom: Int) {
        remaining = bottom
        val control = controller?.takeIf { it.isReady } ?: return
        val shown = control.shownStateInsets
        val range = shown.bottom - control.hiddenStateInsets.bottom
        val offset = (shown.bottom - bottom).coerceIn(0, range)
        control.setInsetsAndAlpha(androidx.core.graphics.Insets.of(shown.left, shown.top, shown.right,
            shown.bottom - offset), 1f, offset.toFloat() / range)
    }

    fun restore() {
        // Keep focus protected until the animated inset is back at the shown endpoint.
        restoring = true
        release(0)
    }

    fun release(speed: Int) {
        releaseSpeed = speed
        val control = controller?.takeIf { it.isReady } ?: return
        val shown = control.shownStateInsets.bottom
        val range = shown - control.hiddenStateInsets.bottom
        val distance = (shown - (remaining ?: shown)).coerceIn(0, range)
        val scroller = OverScroller(view.context)
        scroller.fling(0, distance, 0, speed, 0, 0, 0, range)
        // Settle at the endpoint nearest the platform's projected fling position.
        val hide = !restoring && distance > 0 && scroller.finalY > range / 2
        val target = if (hide) range else 0
        animation = ValueAnimator.ofInt(shown - distance, shown - target).apply {
            duration = duration * abs(target - distance) / range
            addUpdateListener { move(it.animatedValue as Int) }
            doOnEnd { if (!ended && control.isReady) control.finish(!hide) }
            start()
        }
    }

    fun cancel() {
        if (ended) return
        end()
        if (controller?.isReady == true) controller?.finish(true) else signal.cancel()
    }

    override fun onFinished(controller: WindowInsetsAnimationControllerCompat) = end()

    override fun onCancelled(controller: WindowInsetsAnimationControllerCompat?) {
        val fallback = !ended && !restoring && controller == null && view.hasWindowFocus()
        end()
        if (fallback) window.hide(Type.ime())
    }

    private fun end() {
        ended = true
        animation?.cancel()
        done(this)
    }
}
