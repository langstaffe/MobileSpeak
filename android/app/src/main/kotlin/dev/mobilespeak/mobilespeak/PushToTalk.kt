package dev.mobilespeak.mobilespeak

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// One physical press owns one core token; leaving the hit rectangle ends it permanently.
internal class PushToTalkHold(private val submit: (Boolean, String) -> Unit) {
    private var token: String? = null
    fun down(value: String, enabled: Boolean): Boolean {
        if (!enabled || value.isEmpty() || token != null) return false
        token = value
        submit(true, value)
        return true
    }
    fun stop() {
        val value = token ?: return
        token = null
        submit(false, value)
    }
}

// The two bars keep their natural layout (including permission prompts and the IME).
// Only the inert face travels between them, above both clipped panes.
internal class TalkMotion(private val sidebar: State<Float>) {
    private var homeY by mutableFloatStateOf(Float.NaN)
    private var chatY by mutableFloatStateOf(Float.NaN)
    private var originY by mutableFloatStateOf(Float.NaN)

    fun bar(home: Boolean) = Modifier.alpha(if (home) sidebar.value else 1f - sidebar.value)
        .clearAndSetSemantics {}

    fun slot(home: Boolean) = Modifier.onPlaced {
        val y = it.positionInRoot().y
        if (home) homeY = y else chatY = y
    }.alpha(0f)

    @Composable
    fun Overlay(ui: SessionUiState, area: WindowLayout.PairArea, sides: WindowInsets) {
        val reveal = sidebar.value
        val full = area.bounds.width
        val width = full + (area.left.width - full) * reveal
        Box(Modifier.windowInsetsPadding(sides).onPlaced { originY = it.positionInRoot().y }
            // Scaffold and the chat can place their slots after this overlay. Read
            // both coordinates at draw time, never treating an unplaced slot as y=0.
            .drawWithContent {
                val top = chatY + (homeY - chatY) * reveal - originY
                if (top.isFinite()) translate(top = top) { this@drawWithContent.drawContent() }
            }
            .width(width.dp).padding(horizontal = 20.dp).clearAndSetSemantics {}) {
            PushToTalkButton(ui, interactive = false)
        }
    }
}

internal val SessionUiState.needsTalkPermission: Boolean
    get() = !microphonePermission && snapshot.status == "connected" && !microphoneMuted && !deafened

@Composable
internal fun PushToTalkBar(
    ui: SessionUiState,
    requestPermission: () -> Unit,
    active: Boolean = true,
    showTarget: Boolean = false,
    motion: TalkMotion? = null,
    home: Boolean = false,
    onTransmit: (Boolean, String) -> Unit = ClientSession::pushToTalk,
) {
    if (ui.speech.mode != "push_to_talk") return
    val bar = motion?.bar(home) ?: Modifier
    val landscape = LocalWindowLayout.current?.compactLandscape == true
    Column(bar.fillMaxWidth().background(palette.bottom).padding(horizontal = 20.dp)
        .padding(top = if (landscape) 4.dp else 12.dp, bottom = if (landscape) 4.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f) 4.dp else 8.dp)) {
        if (showTarget) {
            val own = ui.snapshot.clients.firstOrNull { it.id == ui.snapshot.ownClient }
            val channel = ui.snapshot.channels.firstOrNull { it.id == own?.channel }?.name
            Text(if (ui.snapshot.status == "connected" && channel != null) stringResource(R.string.voice_target_channel, channel)
                else stringResource(R.string.voice_target_unavailable), fontSize = 13.sp, lineHeight = 16.sp,
                color = palette.muted, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
        }
        val permission: @Composable () -> Unit = {
            TextButton(enabled = active && motion == null, onClick = requestPermission,
                modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(stringResource(R.string.voice_grant_microphone), fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
        if (landscape && ui.needsTalkPermission) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(64.dp)) { PushToTalkButton(ui, active = false, iconOnly = true) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { permission() }
            }
        } else {
            if (motion == null) PushToTalkButton(ui, active, onTransmit = onTransmit)
            else Box(motion.slot(home)) { PushToTalkButton(ui, active, interactive = false) }
            if (ui.needsTalkPermission) permission()
        }
    }
}

@Composable
internal fun PushToTalkButton(
    ui: SessionUiState,
    active: Boolean = true,
    interactive: Boolean = true,
    iconOnly: Boolean = false,
    onTransmit: (Boolean, String) -> Unit = ClientSession::pushToTalk,
) {
    val enabled = active && ui.speech.available && ui.microphonePermission && !ui.microphoneMuted && !ui.deafened && ui.audioProcessingStatus != "switching"
    val latestSubmit by rememberUpdatedState(onTransmit)
    val hold = remember { PushToTalkHold { pressed, token -> latestSubmit(pressed, token) } }
    var pressed by remember { mutableStateOf(false) }
    var heldKey by remember { mutableStateOf<Key?>(null) }
    val stop = { heldKey = null; hold.stop(); pressed = false }
    // A hardware key can start a hold before pointerInput has ever run.
    // Release it even when no pointer coroutine exists to execute finally.
    DisposableEffect(hold, enabled, ui.speech.token) { onDispose { stop() } }
    val loading = palette.material && ui.audioProcessingStatus == "switching" && !ui.speech.transmitting
    val title = stringResource(when {
        loading -> R.string.settings_audio_switching
        ui.speech.transmitting -> R.string.voice_transmitting
        else -> R.string.voice_hold_to_talk
    })
    val visibleTitle = if (!loading && !ui.speech.transmitting && androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f)
        stringResource(R.string.voice_hold_compact) else title
    val help = stringResource(R.string.voice_hold_help)
    // iOS native recording shows approximately 18% white brightening while pressed.
    // shortcut: 80/200ms press/recovery durations remain approximations; remeasure native timing when possible.
    val shade by animateFloatAsState(if (pressed) .18f else 0f,
        tween(if (pressed) 80 else 200), label = "Push to talk feedback")
    val background = if (!enabled) palette.disabled else if (ui.speech.transmitting) palette.transmitting else palette.fill
    val foreground = when {
        !enabled -> palette.onDisabled
        ui.speech.transmitting || !palette.material -> Color.White
        else -> palette.onFill
    }
    val radius by androidx.compose.animation.core.animateDpAsState(
        if (!palette.material) 14.dp else if (pressed) 18.dp else 36.dp,
        MaterialTheme.motionScheme.fastSpatialSpec(), label = "PTT corner")
    val overlay = if (palette.material) foreground else Color.White
    val input = if (!interactive) Modifier else Modifier
        .testTag("push-to-talk")
        .clearAndSetSemantics {
            role = Role.Button
            contentDescription = title
            stateDescription = help
            if (!enabled) disabled()
            onClick(label = help) { false }
        }
        // Observe clickable's focus target before it. Key-up may go to a newly focused editor.
        .onFocusChanged { if (!it.isFocused && heldKey != null) stop() }
        .clickable(enabled = enabled, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null, role = Role.Button, onClickLabel = help, onClick = {})
        .onPreviewKeyEvent { event ->
            if (event.key !in listOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.Spacebar)) false
            else {
                if (event.type == KeyEventType.KeyDown) {
                    if (event.nativeKeyEvent.repeatCount == 0 && hold.down(ui.speech.token, enabled)) {
                        heldKey = event.key
                        pressed = true
                    }
                } else if (event.type == KeyEventType.KeyUp && heldKey == event.key) stop()
                true
            }
        }
        .pointerInput(enabled, ui.speech.token) {
            try {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Initial)
                    if (hold.down(ui.speech.token, enabled)) {
                        pressed = true
                        down.consume()
                        var held = true
                        while (held) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed || change.isConsumed ||
                                change.position.x < 0f || change.position.y < 0f ||
                                change.position.x >= size.width || change.position.y >= size.height) {
                                stop()
                                held = false
                            }
                            change?.consume()
                        }
                    }
                }
            } finally { stop() }
        }
    val minimumHeight = if (LocalWindowLayout.current?.compactLandscape == true) 58.dp else 70.dp
    Row(Modifier.fillMaxWidth().heightIn(min = minimumHeight).clip(RoundedCornerShape(radius)).background(background)
        .drawWithContent { drawContent(); if (shade > 0f) drawRect(overlay.copy(alpha = shade)) }
        .then(input).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (loading) {
            CircularWavyProgressIndicator(Modifier.size(28.dp), color = foreground, trackColor = foreground.copy(alpha = .18f))
        } else {
            Icon(if (palette.material && ui.speech.transmitting) UiIcons.Wave else UiIcons.Mic, null, Modifier.size(20.dp), tint = foreground)
        }
        if (!iconOnly) {
            Spacer(Modifier.width(10.dp))
            Text(visibleTitle, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
                color = foreground, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics {})
        }
    }
}
