package dev.mobilespeak.mobilespeak

import androidx.compose.runtime.retain.retain
import android.Manifest
import androidx.compose.ui.draw.rotate
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.draw.shadow
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase.resolvedSystemLanguageContext())
    }

    private var openAbout by mutableStateOf(false)
    private var permissionEnablesMicrophone = true
    private var permissionSettingsPending = false

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Pokes.fromIntent(intent)
        Mentions.fromIntent(intent)
        if (intent.getBooleanExtra("show_about", false)) openAbout = true
    }

    private val permissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.RECORD_AUDIO] == true
        ClientSession.setMicrophonePermission(granted, enableMicrophone = false)
        if (granted && permissionEnablesMicrophone) ClientSession.setAudio(inputMuted = false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the Compose viewport stable when a sheet changes the system bar backgrounds.
        if (Build.VERSION.SDK_INT < 35) WindowCompat.setDecorFitsSystemWindows(window, false)
        openAbout = savedInstanceState?.getBoolean("openAbout") ?: intent.getBooleanExtra("show_about", false)
        permissionEnablesMicrophone = savedInstanceState?.getBoolean("enableMic", true) ?: true
        permissionSettingsPending = savedInstanceState?.getBoolean("micSettings") ?: false
        AppUpdates.initialize(applicationContext)
        ClientSession.initialize(applicationContext)
        if (savedInstanceState == null) { Pokes.fromIntent(intent); Mentions.fromIntent(intent) }
        ClientSession.refreshLanguage()
        AppUpdates.refreshLanguage()
        setContent {
            MobileSpeakTheme {
                Surface(Modifier.fillMaxSize(), color = palette.background, contentColor = palette.text) {
                    WindowLayoutProvider {
                        MobileSpeakApp({ requestVoicePermissions() }, openAbout,
                            requestPushToTalkPermission = { requestVoicePermissions(false) }) {
                            openAbout = false
                            intent.removeExtra("show_about")
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("openAbout", openAbout)
        outState.putBoolean("enableMic", permissionEnablesMicrophone)
        outState.putBoolean("micSettings", permissionSettingsPending)
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        ClientSession.setAppActive(true)
    }

    override fun onStop() {
        ClientSession.setAppActive(false, recreating = isChangingConfigurations)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        AppUpdates.onForeground()
        val granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted != ClientSession.microphonePermission) {
            ClientSession.setMicrophonePermission(granted, enableMicrophone = false)
        }
        if (permissionSettingsPending) {
            permissionSettingsPending = false
            if (granted && permissionEnablesMicrophone) ClientSession.setAudio(inputMuted = false)
        }
    }

    override fun onPause() {
        AppUpdates.onBackground()
        ClientSession.cancelPushToTalk()
        super.onPause()
    }

    private fun requestVoicePermissions(enableMicrophone: Boolean = true) {
        permissionEnablesMicrophone = enableMicrophone
        val preferences = getSharedPreferences("mobilespeak.permissions", MODE_PRIVATE)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED &&
            preferences.getBoolean("microphone_requested", false) && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            permissionSettingsPending = true
            startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.fromParts("package", packageName, null)))
            return
        }
        preferences.edit().putBoolean("microphone_requested", true).apply()
        val permissions = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionRequest.launch(permissions.toTypedArray())
    }
}

private val ChannelDetailScrim = Color.Black.copy(alpha = .55f)

internal data class ChannelSheetFrame(val image: ImageBitmap, val topLeft: IntOffset)

private data class ChannelChatSource(val sheet: ChannelSheetFrame?, val scrimAlpha: Float)

private suspend fun View.awaitChannelSourceFrame() {
    withFrameNanos { }
    if (Build.VERSION.SDK_INT >= 29 && isHardwareAccelerated) {
        suspendCancellableCoroutine { continuation ->
            val observer = viewTreeObserver
            val committed = Runnable { continuation.resume(Unit) }
            observer.registerFrameCommitCallback(committed)
            continuation.invokeOnCancellation { post { observer.unregisterFrameCommitCallback(committed) } }
            invalidate()
        }
    } else withFrameNanos { }
}

// One instance per activity retention scope. Never retain a View, Activity, gesture or callback.
internal class HomeNavigation {
    val drawerExpanded = mutableStateOf(false)
    val editingBookmark = mutableStateOf<Bookmark?>(null)
    val showNewBookmark = mutableStateOf(false)
    val deletingBookmark = mutableStateOf<Bookmark?>(null)
    val selectedChannel = mutableStateOf<Channel?>(null)
    // Explicit compact destination, independent of an automatically visible chat.
    var chatSelected by mutableStateOf(false)
    var lastChannel by mutableStateOf<ChatTarget?>(null)
    val privateChat = mutableStateOf<ChatTarget?>(null)
    var sourceTab = 0
    val serverEvents = mutableStateOf<ServerConnectionTarget?>(null)
    var filesChannel by mutableStateOf<String?>(null)
    fun leaveTools() {
        if (ClientSession.state.value.userVolumesOpen) ClientSession.closeUserVolumes()
        serverEvents.value = null
        filesChannel = null
    }
    var connection by mutableStateOf<ServerConnectionTarget?>(null)
        private set

    fun reconcile(snapshot: Snapshot): Boolean {
        if (snapshot.retrying(connection)) return false
        val changed = connection != snapshot.serverConnectionTarget || snapshot.status != "connected"
        connection = snapshot.serverConnectionTarget
        if (changed) {
            filesChannel = null
            // A kick can end voice while leaving this connection's event log readable.
            if (serverEvents.value?.connectionId != snapshot.connectionId) serverEvents.value = null
            lastChannel = null
            chatSelected = false
            drawerExpanded.value = false
            selectedChannel.value = null
        }
        return changed
    }
}

internal fun Snapshot.retrying(target: ServerConnectionTarget?) =
    status == "reconnecting" && connectionId != null && connectionId == target?.connectionId

private data class PageTarget(
    val chat: ChatTarget?,
    val settings: String?,
    val serverEvents: ServerConnectionTarget?,
    val split: Boolean,
) {
    val key: String get() = chat?.conversation ?: settings ?: serverEvents?.eventsVisibility ?: "home"
}

internal data class ChatTarget(
    val conversation: String,
    val title: String,
    val channel: Channel? = null,
    val member: Member? = null,
    val draftServer: ServerConnectionTarget? = null,
) {
    fun validIn(snapshot: Snapshot): Boolean {
        if (snapshot.retrying(draftServer)) return true
        if (snapshot.status != "connected" || draftServer != snapshot.serverConnectionTarget) return false
        return if (conversation.startsWith("channel:")) snapshot.currentChannelConversation == conversation
        else member?.conversation == conversation && conversation.startsWith("client:")
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MobileSpeakApp(requestPermissions: () -> Unit, openAbout: Boolean = false, requestPushToTalkPermission: () -> Unit = requestPermissions, consumedAbout: () -> Unit = {}) {
    val ui by ClientSession.state.collectAsStateWithLifecycle()
    val routes = retain { HomeNavigation() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var drawerExpanded by routes.drawerExpanded
    val connected = ui.snapshot.status == "connected"
    val drawerHaptic = LocalHapticFeedback.current
    var editingBookmark by routes.editingBookmark
    var showNewBookmark by routes.showNewBookmark
    var deletingBookmark by routes.deletingBookmark
    var selectedChannel by routes.selectedChannel
    val channelSheet = if (selectedChannel != null) rememberSheetMotion() else null
    var channelChatSource by remember(ui.snapshot.serverConnectionTarget) { mutableStateOf<ChannelChatSource?>(null) }
    var pageOrigin by remember { mutableStateOf(IntOffset.Zero) }
    val homeView = LocalView.current
    val activityWindow = LocalActivity.current?.window
    val channelOverlay = selectedChannel != null || channelChatSource != null
    val window = LocalWindowLayout.current
    var chat by routes.privateChat
    val settings = rememberSaveable(saver = SettingsNavigation.Saver) { SettingsNavigation() }
    val settingsDetails = retain { SettingsDetailState() }
    var detailModal by remember { mutableStateOf(false) }
    var settingsModal by remember { mutableStateOf(false) }
    var serverEvents by routes.serverEvents
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("mobilespeak.settings", 0) }
    var preferredHidden by remember { mutableStateOf(prefs.getBoolean("channelSidebarHidden", false)) }
    val owner = if (ui.snapshot.retrying(routes.connection)) routes.connection else ui.snapshot.serverConnectionTarget
    val tablet = window?.largeWindow == true
    val landscape = window?.compactLandscape == true
    // The same form is opened by the list in portrait and the toolbar in landscape.
    val createChannel = retain(ui.snapshot.serverConnectionTarget) { mutableStateOf(false) }
    var creatingChannel by createChannel
    val usesPaneLayout = window?.usesPaneLayout == true
    val pair = window?.panes(usesPaneLayout || owner != null || tab == 2)
    val paneDetail = landscape && pair != null
    var detailLocked by remember(channelSheet) { mutableStateOf(false) }
    if (activityWindow != null && channelOverlay && !paneDetail) {
        // Keep the scrim and the outgoing card in the same viewport as the system bars.
        @Suppress("DEPRECATION")
        DisposableEffect(activityWindow) {
            val statusColor = activityWindow.statusBarColor
            val statusContrast = Build.VERSION.SDK_INT >= 29 && activityWindow.isStatusBarContrastEnforced
            if (Build.VERSION.SDK_INT < 35) {
                activityWindow.statusBarColor = android.graphics.Color.TRANSPARENT
            }
            if (Build.VERSION.SDK_INT >= 29) {
                activityWindow.isStatusBarContrastEnforced = false
            }
            onDispose {
                if (Build.VERSION.SDK_INT < 35) {
                    activityWindow.statusBarColor = statusColor
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    activityWindow.isStatusBarContrastEnforced = statusContrast
                }
            }
        }
    }
    val welcomePane = usesPaneLayout && pair != null && owner == null && !connected && serverEvents == null && tab != 2
    val connecting = ui.snapshot.status in setOf("connecting", "reconnecting")
    var connectingId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(connecting) {
        if (!connecting) connectingId = null
    }
    val split = pair != null
    val currentChannelConversation = ui.snapshot.currentChannelConversation
    val browser = rememberChannelFileBrowser(ui)
    val volumeScroll = retain(owner, ui.userVolumesOpen) { LazyListState() }
    val eventScroll = retain(ui.snapshot.connectionId, ui.serverEventLog.serverId) { LazyListState() }
    val showingFiles = routes.filesChannel != null && routes.filesChannel == currentChannelConversation &&
        ui.channelFiles.open && browser.target != null && browser.target.connection == owner &&
        owner != null && owner == routes.connection && connected
    val showingVolumes = ui.userVolumesOpen && connected && owner != null && owner == routes.connection
    val toolActive = serverEvents != null || showingFiles || showingVolumes
    val settingsPage = settings.compactPage(split, tab == 2 && !toolActive)
    val settingsPane = split && tab == 2 && !toolActive
    val setDrawerExpanded: (Boolean) -> Unit = { expanded ->
        if (connected && expanded != drawerExpanded) {
            drawerHaptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
            drawerExpanded = expanded
            if (!split && ui.userVolumesOpen && !expanded) ClientSession.closeUserVolumes()
            if (!split && !ui.userVolumesOpen) {
                routes.filesChannel = currentChannelConversation.takeIf { expanded && ui.channelFiles.open && serverEvents == null }
            }
        }
    }
    val openFiles = {
        if (currentChannelConversation != null && owner != null && routes.connection == owner &&
            ClientSession.state.value.snapshot.serverConnectionTarget == owner && ClientSession.openChannelFiles()) {
            routes.leaveTools()
            routes.filesChannel = currentChannelConversation
            if (split) drawerExpanded = false
        }
    }
    val openVolumes = {
        if (connected && owner != null && routes.connection == owner && owner == ClientSession.state.value.snapshot.serverConnectionTarget) {
            serverEvents = null
            routes.filesChannel = null
            ClientSession.openUserVolumes()
            if (split) drawerExpanded = false
        }
    }
    val closeTool: () -> Unit = {
        if (showingVolumes) ClientSession.closeUserVolumes()
        else if (serverEvents != null) serverEvents = null
        else if (showingFiles) browser.back()
    }
    LaunchedEffect(split, showingFiles, showingVolumes) {
        if (showingFiles || showingVolumes) drawerExpanded = !split
    }
    LaunchedEffect(ui.channelFiles.open, currentChannelConversation) {
        if (!ui.channelFiles.open || routes.filesChannel != currentChannelConversation) routes.filesChannel = null
    }
    val channel = currentChannelConversation?.let { id -> ui.snapshot.channels.firstOrNull { it.conversation == id } }
    val live = if (channel != null && connected)
        ChatTarget(channel.conversation, channel.name, channel = channel, draftServer = owner) else null
    val previous = routes.lastChannel?.takeIf { it.draftServer == owner }
    val retry = ui.snapshot.retrying(owner)
    val channelTarget = if (retry) previous else live
    val replaced = previous != null && live != null && previous.channel?.id == live.channel?.id &&
        previous.conversation != live.conversation
    val readings = retain(owner) { mutableMapOf<String, ChatReading>() }
    fun readingFor(target: ChatTarget) = readings.getOrPut(target.conversation) { ChatReading() }
    val peerTarget = chat?.takeIf { it.validIn(ui.snapshot) }
    val conversation = peerTarget ?: channelTarget
    val area = pair
    val memberDialogs = retain(owner) { MemberDialogs() }
    val memberModal = memberDialogs.poke != null || memberDialogs.report != null
    // Keep the same chat host while typing. Temporary focus never writes the panel preference.
    val keyboardFocus = landscape && split && conversation != null && !welcomePane && !toolActive && !settingsPane &&
        !memberModal && !detailModal && !channelOverlay && !creatingChannel && WindowInsets.isImeVisible
    val inlineDetail = paneDetail && selectedChannel != null
    // Opening details over an existing tool is allowed. Only a new destination closes them.
    LaunchedEffect(tab, toolActive) {
        if (inlineDetail && !detailLocked && (tab != 0 || toolActive)) channelSheet?.dismiss()
    }
    val hideSidebar = preferredHidden && !welcomePane && !(landscape && creatingChannel) && !inlineDetail
    val hidden = hideSidebar || keyboardFocus
    val focused = split && hidden
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun chooseSidebar(hide: Boolean) {
        if (keyboardFocus) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
        if (preferredHidden == hide) return
        ClientSession.cancelPushToTalk()
        preferredHidden = hide
        if (hide) drawerExpanded = false
        if (!toolActive) {
            if (tab == 2) settings.detail = true else routes.chatSelected = true
        }
        prefs.edit().putBoolean("channelSidebarHidden", hide).apply()
    }
    val compactChat = if (!split && tab != 2 && routes.chatSelected && selectedChannel == null && !creatingChannel &&
        settingsPage == null && !toolActive && routes.connection == owner && (peerTarget != null || !replaced))
        conversation else null
    val page = PageTarget(compactChat, settingsPage, serverEvents.takeUnless { split }, split)
    val navigation = updateTransition(page, label = "Page navigation")
    val homeState = rememberSaveableStateHolder()
    val connectionKey = retain(owner?.serverId, connected || ui.snapshot.retrying(owner)) { UUID.randomUUID().toString() }
    val closeChat = {
        if (chat != null || compactChat != null) {
            conversation?.let { readingFor(it).editing = false }
            if (!split && peerTarget != null) tab = routes.sourceTab
            routes.chatSelected = split
            focusManager.clearFocus()
            keyboard?.hide()
            channelChatSource = null
            chat = null
        }
    }
    fun openPrivateChat(member: Member, connection: ServerConnectionTarget? = null): Boolean {
        if (settingsPage != null || (!split && serverEvents != null) || navigation.isRunning) return false
        val snapshot = ClientSession.state.value.snapshot
        if (snapshot.serverConnectionTarget != owner || (connection != null && owner != connection)) return false
        val peer = snapshot.privateChatPeer(member) ?: return false
        val conversation = peer.conversation ?: return false
        routes.leaveTools()
        routes.chatSelected = true
        routes.sourceTab = tab
        if (chat?.conversation == conversation && chat?.draftServer == owner) return true
        readings[conversation]?.let { it.editing = false; it.actions.value = false }
        chat = ChatTarget(conversation, peer.name, member = peer, draftServer = snapshot.serverConnectionTarget)
        return true
    }

    LaunchedEffect(openAbout) {
        if (openAbout) {
            routes.chatSelected = false
            routes.leaveTools()
            tab = 2
            settings.select("about")
            settings.reading = null
            settings.selected = null
            settings.showingOthers = false
            consumedAbout()
        }
    }

    var previousTab by remember { mutableIntStateOf(tab) }
    LaunchedEffect(tab) {
        if (previousTab != tab) ClientSession.cancelPushToTalk()
        previousTab = tab
    }

    val privatePane = split && tab != 2 && peerTarget != null && !toolActive
    memberDialogs.Show(ui)
    LaunchedEffect(memberModal) { if (memberModal) ClientSession.cancelPushToTalk() }
    BackHandler(enabled = privatePane || (settingsPane && focused) || navigation.isRunning || settingsPage != null || page.chat != null || toolActive || selectedChannel != null || editingBookmark != null || showNewBookmark || drawerExpanded) {
        when {
            settingsPage != null -> settings.detail = false
            page.chat != null -> closeChat()
            navigation.isRunning -> Unit
            selectedChannel != null -> channelSheet?.dismiss()
            editingBookmark != null -> editingBookmark = null
            showNewBookmark -> showNewBookmark = false
            drawerExpanded -> setDrawerExpanded(false)
            toolActive -> closeTool()
            settingsPane && focused -> chooseSidebar(false)
            privatePane -> closeChat()
        }
    }

    LaunchedEffect(navigation.currentState, page) {
        if (navigation.currentState == page || split) channelChatSource = null
    }
    LaunchedEffect(ui.snapshot.status, ui.snapshot.connectionId, ui.snapshot.serverConnectionTarget, currentChannelConversation, chat, focused) {
        routes.reconcile(ui.snapshot)
        if (!retry) routes.lastChannel = live
        if (chat == null && !split && (replaced || (connected && live == null))) routes.chatSelected = false
        if (focused && !toolActive && tab != 2 && conversation != null) routes.chatSelected = true
        if (chat?.validIn(ui.snapshot) == false) chat = null
        if (!connected) selectedChannel = null
    }

    LaunchedEffect(settingsPane, focused, settingsModal) {
        if (settingsModal) settings.detail = false
        else if (settingsPane && focused) settings.detail = true
    }

    LaunchedEffect(serverEvents, ui.snapshot.connectionId, ui.serverEventLog.serverId) {
        serverEvents?.let {
            if (it.connectionId != ui.snapshot.connectionId || it.serverId != ui.serverEventLog.serverId) serverEvents = null
        }
    }

    val exclusion = when {
        window == null -> WindowInsets(0)
        area == null || page.key != "home" -> window.exclusion()
        focused -> window.exclusion(area.focusedBounds)
        else -> window.exclusion(area.bounds)
    }
    navigation.AnimatedContent(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(exclusion).background(palette.background)
            .onGloballyPositioned { pageOrigin = it.positionOnScreen().round() }
            .pointerInput(navigation.isRunning) {
                if (navigation.isRunning) awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            },
        contentKey = { it.key },
        transitionSpec = {
            // Reflow replaces the chat host immediately. Sliding an already
            // empty outgoing host exposes the background during expansion.
            val chatHandoff = initialState.chat != null || targetState.chat != null
            if (initialState.split != targetState.split || (chatHandoff &&
                    initialState.chat?.channel != null && initialState.chat?.conversation != channelTarget?.conversation)) {
                (EnterTransition.None togetherWith ExitTransition.None).using(null)
            } else detailNavigationTransition(targetState.key != "home").using(null)
        },
    ) { target ->
        Box(Modifier.fillMaxSize().then(
            if (target.key != page.key) Modifier.clearAndSetSemantics {} else Modifier,
        )) {
            if (target.settings != null) {
                if (!split) SettingsDetailPage(target.settings, onBack = { settings.detail = false },
                    onModal = { detailModal = it }, route = settings, positions = settingsDetails)
            } else if (target.chat != null) {
                if (!split && target.chat.draftServer == owner &&
                    (target.chat.channel == null || target.chat.conversation == channelTarget?.conversation)) {
                    ChatScreen(target.chat, ui, active = page.chat == target.chat && !navigation.isRunning && !memberModal && !channelOverlay,
                        channelReading = readingFor(target.chat),
                        onBack = closeChat, requestPermissions = requestPushToTalkPermission)
                }
            } else if (target.serverEvents != null) {
                if (!split) ServerEventsScreen(target.serverEvents, ui,
                    active = serverEvents == target.serverEvents && !navigation.isRunning, scroll = eventScroll,
                    onBack = { serverEvents = null })
            } else homeState.SaveableStateProvider("home") {
                val tabState = rememberSaveableStateHolder()
                var savedConnectionKey by rememberSaveable { mutableStateOf(connectionKey) }
                if (savedConnectionKey != connectionKey) {
                    tabState.removeState("channels:$savedConnectionKey")
                    tabState.removeState("members:$savedConnectionKey")
                    savedConnectionKey = connectionKey
                }
                val tabPageKey = when {
                    tab == 2 -> "settings"
                    connecting && !welcomePane -> "busy:${ui.snapshot.status}"
                    ui.snapshot.status != "connected" -> "bookmarks"
                    tab == 0 -> "channels:$connectionKey"
                    else -> "members:$connectionKey"
                }
                val targetReveal = if (hideSidebar) 0f else 1f
                val chatTalk = area != null && !keyboardFocus && !(landscape && ui.needsTalkPermission) &&
                    !welcomePane && !toolActive && !settingsPane && conversation != null &&
                    page.key == "home" && ui.speech.mode == "push_to_talk"
                val easing = if (chatTalk) CubicBezierEasing(.42f, 0f, .58f, 1f) else FastOutSlowInEasing
                val reveal = animateFloatAsState(targetReveal, tween(if (tablet) 280 else 240, easing = easing),
                    label = "Channel sidebar")
                val welcome = !split && window?.supportsTwo == true && owner == null && tab != 2
                val safeSides = WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility).only(WindowInsetsSides.Horizontal)
                val fraction = when {
                    keyboardFocus -> 0f
                    window?.folds?.isNotEmpty() == true -> targetReveal
                    else -> reveal.value
                }
                val motion = if (chatTalk && fraction != targetReveal) {
                    remember(reveal) { TalkMotion(reveal) }
                } else null
                Row(Modifier.fillMaxSize().then(if (split || welcome) Modifier.windowInsetsPadding(safeSides) else Modifier),
                    horizontalArrangement = Arrangement.Center) {
                    val leftWidth = area?.left?.width?.dp ?: 0.dp
                    val homeModifier = when {
                        split -> Modifier.width(leftWidth * fraction).clipToBounds()
                            .wrapContentWidth(Alignment.End, unbounded = true).width(leftWidth)
                        welcome -> Modifier.widthIn(max = 560.dp)
                        else -> Modifier
                    }
                    if (!focused || fraction > 0f || motion != null) {
                        Scaffold(
                            containerColor = palette.background,
                            contentColor = palette.text,
                            contentWindowInsets = WindowInsets(0),
                            modifier = homeModifier.then(if (split) Modifier.imePadding() else Modifier).then(if (focused || (split && fraction < 1f)) Modifier.clearAndSetSemantics {}.pointerInput(Unit) {
                                awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
                            } else Modifier).windowInsetsPadding(
                                WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility)
                                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                            ),
                            topBar = {
                                val create: (() -> Unit)? = if (landscape && tab == 0 && ui.snapshot.serverConnectionTarget != null) ({
                                    if (!navigation.isRunning && owner == ClientSession.state.value.snapshot.serverConnectionTarget) {
                                        ClientSession.cancelPushToTalk()
                                        routes.chatSelected = false
                                        creatingChannel = true
                                    }
                                }) else null
                                Header(ui, create) { target ->
                                    if (!navigation.isRunning && target == ClientSession.state.value.snapshot.serverConnectionTarget) {
                                        drawerExpanded = false
                                        routes.leaveTools()
                                        serverEvents = target
                                    }
                                }
                            },
                            bottomBar = {
                                // Share the same baseline, moving both themes up together above taller system bars.
                                val navigationInsets = if (landscape) WindowInsets.navigationBarsIgnoringVisibility
                                else WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets(bottom = 24.dp))
                                val inlineTalk = landscape && !split && ui.speech.mode == "push_to_talk" && window.content.width >= 560f
                                HomeBottomBar(Modifier.background(palette.bottom).windowInsetsPadding(navigationInsets), inlineTalk, talk = {
                                    if (!focused || motion != null) PushToTalkBar(ui, requestPushToTalkPermission, motion = motion, home = true,
                                        active = page.key == "home" && !navigation.isRunning && !settingsModal && !detailModal && !memberModal && !browser.presenting && !creatingChannel &&
                                            editingBookmark == null && !showNewBookmark && deletingBookmark == null && (selectedChannel == null || inlineDetail && !detailLocked))
                                }) {
                                    NavigationItem(stringResource(R.string.tab_channels), UiIcons.Number, tab == 0,
                                        minOf(ui.unread.channelUnreadTotal(ui.snapshot), 100L).toInt()) { routes.leaveTools(); routes.chatSelected = false; tab = 0 }
                                    NavigationItem(stringResource(R.string.tab_members), UiIcons.People, tab == 1, ui.unread.privateUnreadTotal(ui.snapshot)) {
                                        if (!inlineDetail || !detailLocked) {
                                            routes.leaveTools(); routes.chatSelected = false; tab = 1
                                        }
                                    }
                                    NavigationItem(stringResource(R.string.tab_settings), UiIcons.Gear, tab == 2, 0) {
                                        if (inlineDetail && detailLocked) return@NavigationItem
                                        routes.leaveTools()
                                        routes.chatSelected = false
                                        if (!split) settings.detail = false
                                        tab = 2
                                    }
                                }
                            },
                        ) { padding ->
                            BoxWithConstraints(Modifier.padding(padding).fillMaxSize().clipToBounds()) {
                                Column(Modifier.fillMaxSize()) {
                                    val bannerOffsets = remember { HomeBannerOffsets() }
                                    val bannerGap = if (landscape && ui.error != null) 8.dp else 0.dp
                                    Box(Modifier.onSizeChanged { bannerOffsets.resize(it.height) }.padding(top = bannerGap)) {
                                        HomeErrorBanner(ui.error, ClientSession::clearError)
                                    }
                                    Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                                        // Let scrolling content show through the rounded corners. Reserve the
                                        // same space at the end of the scroll range, independent of expansion.
                                        Box(Modifier.fillMaxSize().padding(bottom = palette.voiceDrawerHeaderHeight - palette.drawerOverlap)) {
                                            CompositionLocalProvider(LocalHomeBannerOffsets provides bannerOffsets) {
                                                tabState.SaveableStateProvider(tabPageKey) { when {
                                                    tab == 2 -> SettingsScreen(ui, requestPermissions, onPage = { routes.leaveTools(); settings.select(it) },
                                                        onModal = { settingsModal = it }, current = settings.page.takeIf { settingsPane },
                                                        onBrowse = { settings.detail = false })
                                                    connecting && !welcomePane -> BusyScreen(ui.snapshot.status)
                                                    ui.snapshot.status != "connected" -> BookmarkScreen(
                                                        ui,
                                                        onAdd = { showNewBookmark = true },
                                                        onEdit = { editingBookmark = it },
                                                        onDelete = { deletingBookmark = it },
                                                        listOnly = welcomePane, busy = connecting,
                                                        pendingId = connectingId,
                                                        onConnect = {
                                                            if (welcomePane) connectingId = it.id
                                                            ClientSession.connect(it)
                                                            requestPermissions()
                                                        },
                                                    )
                                                    tab == 0 -> ChannelScreen(
                                                        ui, embedded = usesPaneLayout && split,
                                                        onSelect = {
                                                            if (!navigation.isRunning) {
                                                                routes.chatSelected = false
                                                                if (inlineDetail && selectedChannel?.conversation == it.conversation) {
                                                                    if (!detailLocked) channelSheet?.dismiss()
                                                                } else if (!inlineDetail || (!detailLocked && channelSheet?.closing != true)) {
                                                                    selectedChannel = it
                                                                }
                                                            }
                                                        },
                                                        onChat = {
                                                            if (!navigation.isRunning && live?.conversation == it.conversation) {
                                                                routes.leaveTools()
                                                                chat = null
                                                                routes.chatSelected = true
                                                            }
                                                        },
                                                        onBrowse = { routes.chatSelected = false },
                                                        createChannel = createChannel,
                                                    )
                                                    else -> MemberScreen(ui, onBrowse = { routes.chatSelected = false },
                                                        dialogs = memberDialogs) { openPrivateChat(it) }
                                                } }
                                            }
                                        }
                                    }
                                }
                                val gap = if (landscape || window?.tabletDrawer == true) 8.dp else 0.dp
                                VoiceDrawer(ui, requestPermissions, drawerExpanded, setDrawerExpanded,
                                    (maxHeight - gap).coerceAtLeast(0.dp), maxWidth,
                                    Modifier.align(Alignment.BottomCenter), browser, split, openFiles, openVolumes, volumeScroll)
                            }
                        }
                    }
                    if (area != null) {
                        val gap = (area.chat.left - area.left.right).coerceAtLeast(1f)
                        Spacer(Modifier.width((gap * fraction).dp).fillMaxHeight().background(palette.border))
                        val route = when {
                            serverEvents != null -> PaneRoute("events", tool = true)
                            showingVolumes -> PaneRoute("volumes", tool = true)
                            showingFiles -> PaneRoute("files", tool = true,
                                depth = ui.channelFiles.path.split('/').count { it.isNotEmpty() } +
                                    if (browser.selection.info.value != null) 1 else 0)
                            settingsPane && settings.page == "about" && settings.reading != null ->
                                PaneRoute("about", depth = 1 + (if (settings.showingOthers) 1 else 0) +
                                    (if (settings.selected != null) 1 else 0))
                            settingsPane -> PaneRoute(settings.page)
                            welcomePane -> PaneRoute("welcome")
                            else -> PaneRoute("chat")
                        }
                        Box(Modifier.weight(1f).fillMaxHeight().then(paneChange(route))
                            .then(if (inlineDetail) Modifier.clearAndSetSemantics {} else Modifier)) {
                            val titleBar: @Composable () -> Unit = {
                                val title = when {
                                    showingVolumes -> stringResource(R.string.volume_title)
                                    showingFiles -> stringResource(R.string.files_title)
                                    serverEvents != null -> stringResource(R.string.server_events_title)
                                    else -> conversation?.title.orEmpty()
                                }
                                val member = peerTarget?.member.takeUnless { toolActive }
                                ChannelPaneHeader(title, hidden, { chooseSidebar(!hidden) },
                                    member, ui.snapshot.onlineMember(member?.uid),
                                    if (toolActive) closeTool else closeChat.takeIf { member != null },
                                    animateChat = usesPaneLayout && !toolActive, settings = tab == 2, keyboardFocus = keyboardFocus) {
                                    IconButton(onClick = { chooseSidebar(false); setDrawerExpanded(true) }) {
                                        Icon(UiIcons.Wave, stringResource(R.string.voice_drawer_expand), Modifier.size(22.dp))
                                    }
                                    AudioButtons(ui, requestPermissions)
                                }
                            }
                            val header: @Composable () -> Unit = {
                                if (keyboardFocus && ui.error != null) {
                                    // Stacking a banner above the editor can consume the entire IME viewport.
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.weight(1f)) { HomeErrorBanner(ui.error, ClientSession::clearError) }
                                        Column(Modifier.weight(1f)) { titleBar() }
                                    }
                                } else {
                                    titleBar()
                                    if (hidden) HomeErrorBanner(ui.error, ClientSession::clearError)
                                }
                            }
                            if (welcomePane) {
                                Box(Modifier.fillMaxSize().systemBarsPadding(), contentAlignment = Alignment.Center) {
                                    if (connecting) {
                                        val name = ui.bookmarks.firstOrNull { it.id == connectingId }?.title
                                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                                            ConnectionProgress(ui.snapshot.status)
                                            if (name != null) Text(name, Modifier.padding(top = 8.dp), style = AppTypography.headline)
                                            TextButton(onClick = ClientSession::disconnect) { Text(stringResource(R.string.action_cancel)) }
                                        }
                                    } else WelcomeContent(if (ui.bookmarks.isEmpty()) ({ showNewBookmark = true }) else null)
                                }
                            } else if (toolActive && page.key == "home") {
                                Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().navigationBarsPadding(),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    header()
                                    Box(Modifier.weight(1f).widthIn(max = if (showingFiles) 840.dp else 760.dp)) {
                                        if (showingVolumes) {
                                            UserVolumesDrawer(ui, active = !navigation.isRunning, embedded = true, scroll = volumeScroll)
                                        } else if (showingFiles) {
                                            ChannelFilesDrawer(ui, active = !navigation.isRunning, browser = browser, embedded = true)
                                        } else serverEvents?.let { events ->
                                            ServerEventsScreen(events, ui, active = !navigation.isRunning,
                                                scroll = eventScroll, embedded = true, onBack = closeTool)
                                        }
                                    }
                                    if (focused) Box(Modifier.widthIn(max = 760.dp)) {
                                        PushToTalkBar(ui, requestPushToTalkPermission,
                                            active = !navigation.isRunning && !memberModal && !channelOverlay &&
                                                !creatingChannel && !browser.presenting && !settingsModal && !detailModal)
                                    }
                                }
                            } else if (settingsPane && page.key == "home") {
                                Column(Modifier.fillMaxSize().imePadding().trackPane { settings.detail = true }) {
                                    Box(Modifier.weight(1f)) {
                                        SettingsDetailPage(settings.page, onBack = { settings.detail = false },
                                            onModal = { detailModal = it }, route = settings, positions = settingsDetails,
                                            paneHeader = { title, back ->
                                                ChannelPaneHeader(title, hidden, { chooseSidebar(!hidden) }, null, null, back,
                                                    settings = true, hasVoice = connected) {
                                                    if (connected) {
                                                        IconButton(onClick = { chooseSidebar(false); setDrawerExpanded(true) }) {
                                                            Icon(UiIcons.Wave, stringResource(R.string.voice_drawer_expand), Modifier.size(22.dp))
                                                        }
                                                        AudioButtons(ui, requestPermissions)
                                                    }
                                                }
                                                if (hidden) HomeErrorBanner(ui.error, ClientSession::clearError)
                                            })
                                    }
                                    if (focused) {
                                        Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 760.dp).navigationBarsPadding()) {
                                            PushToTalkBar(ui, requestPushToTalkPermission,
                                                active = !navigation.isRunning && !settingsModal && !detailModal && serverEvents == null)
                                        }
                                    }
                                }
                            } else if (conversation != null && page.key == "home") {
                                val chatActive = !toolActive && !memberModal && !channelOverlay &&
                                    !creatingChannel && !navigation.isRunning && !retry
                                if (usesPaneLayout) key(conversation.draftServer) {
                                    Column(Modifier.fillMaxSize().background(palette.background)
                                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                                        .imePadding()) {
                                        header()
                                        TabletChat(conversation, ui, chatActive, requestPushToTalkPermission,
                                            ::readingFor, focused && !keyboardFocus, motion) { routes.chatSelected = true }
                                    }
                                } else key(conversation.draftServer, conversation.conversation) {
                                    ChatScreen(conversation, ui, active = chatActive,
                                        requestPermissions = requestPushToTalkPermission, channelReading = readingFor(conversation),
                                        paneHeader = header, showPTT = focused, talkMotion = motion, onInteraction = { routes.chatSelected = true },
                                        onBack = {})
                                }
                            } else {
                                Column(Modifier.statusBarsPadding()) {
                                    header()
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                                }
                            }
                        }
                    }
                }
                if (motion != null && area != null) motion.Overlay(ui, area, safeSides)
            }
            if (target.key == "home" && channelOverlay && !inlineDetail) {
                // Keep the backdrop in one window throughout the handoff.
                Canvas(Modifier.matchParentSize()) {
                    val source = channelChatSource
                    drawRect(ChannelDetailScrim, alpha = source?.scrimAlpha ?: channelSheet?.progress ?: 0f)
                    source?.sheet?.let { drawImage(it.image, (it.topLeft - pageOrigin).toOffset()) }
                }
            }
        }
    }

    LaunchedEffect(homeView) {
        Pokes.haptics.collect { homeView.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY) }
    }
    if (selectedChannel == null) PokeBanner(ui, if (privatePane && serverEvents == null) peerTarget.conversation else page.chat?.conversation)
    val pokeRoute by Pokes.route.collectAsStateWithLifecycle()
    val pokeContext = LocalContext.current
    val mentionRoute by Mentions.route.collectAsStateWithLifecycle()
    LaunchedEffect(mentionRoute, navigation.isRunning) {
        val route = mentionRoute ?: return@LaunchedEffect
        if (navigation.isRunning) return@LaunchedEffect
        Mentions.route.compareAndSet(route, null)
        if (route.connection == ui.snapshot.serverConnectionTarget && live?.conversation == route.conversation) {
            selectedChannel = null
            routes.leaveTools()
            drawerExpanded = false
            tab = 0
            chat = null
            routes.chatSelected = true
            Mentions.jump.value = route
        } else android.widget.Toast.makeText(pokeContext, R.string.error_channel_unavailable, android.widget.Toast.LENGTH_SHORT).show()
    }
    LaunchedEffect(pokeRoute, navigation.isRunning) {
        val notice = pokeRoute ?: return@LaunchedEffect
        if (navigation.isRunning) return@LaunchedEffect
        Pokes.route.compareAndSet(notice, null)
        val peer = ui.snapshot.onlineMember(notice.uid)
        if (notice.connection == ui.snapshot.serverConnectionTarget && peer != null && !ui.isBlocked(notice.uid)) {
            selectedChannel = null
            routes.leaveTools()
            drawerExpanded = false
            if (tab == 2) tab = 1
            openPrivateChat(peer, notice.connection)
        } else android.widget.Toast.makeText(pokeContext, R.string.error_user_connection_changed, android.widget.Toast.LENGTH_SHORT).show()
    }

    val showingAbout = settings.reading == null && !toolActive &&
        (settingsPage == "about" || (settingsPane && settings.page == "about"))
    UpdatePrompt(suitable = !toolActive && !settingsModal && !detailModal && !memberModal && page.chat == null && !navigation.isRunning && editingBookmark == null && !showNewBookmark && deletingBookmark == null && selectedChannel == null && (tab != 2 || showingAbout), manualSuitable = showingAbout)

    if (showNewBookmark || editingBookmark != null) {
        val existing = editingBookmark
        BookmarkDialog(existing, onDismiss = {
            showNewBookmark = false
            editingBookmark = null
        }) { saved ->
            showNewBookmark = false
            editingBookmark = null
            if (existing == null) {
                ClientSession.connect(saved)
                requestPermissions()
            }
        }
    }
    deletingBookmark?.let { bookmark ->
        AlertDialog(
            onDismissRequest = { deletingBookmark = null },
            title = { Text(stringResource(R.string.bookmark_delete_title)) },
            text = { Text(stringResource(R.string.bookmark_delete_message, bookmark.title)) },
            confirmButton = {
                Button(onClick = {
                    ClientSession.deleteBookmark(bookmark)
                    deletingBookmark = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { deletingBookmark = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    val selected = selectedChannel
    if (selected != null && channelSheet != null && connected && routes.connection == ui.snapshot.serverConnectionTarget) {
        ChannelDialog(
            selected,
            ui,
            onDismiss = { selectedChannel = null },
            onPrivateChat = { member, connection, frame ->
                if (selectedChannel === selected && split) {
                    if (ClientSession.state.value.snapshot.channels.any { it.conversation == selected.conversation } &&
                        openPrivateChat(member, connection)) selectedChannel = null
                } else if (selectedChannel === selected) {
                    channelChatSource = ChannelChatSource(frame, channelSheet.progress)
                    try {
                        // Render the same sheet in Home before removing the dialog window.
                        homeView.awaitChannelSourceFrame()
                        if (selectedChannel === selected &&
                            ClientSession.state.value.snapshot.channels.any { it.conversation == selected.conversation } &&
                            openPrivateChat(member, connection)) selectedChannel = null
                    } finally {
                        if (selectedChannel != null || split) channelChatSource = null
                    }
                }
            },
            homeSheet = channelSheet,
            paneStart = if (paneDetail && pair != null) (pair.chat.left - pair.left.left).dp else null,
            onLock = { detailLocked = it },
        )
    }
}

private val headerDividerThickness = .5.dp

// Measured before the list in the same column. Shift its existing anchor by
// only the banner delta, letting LazyColumn clamp at the beginning and end.
private class HomeBannerOffsets {
    var list: LazyListState? = null
    private var height: Int? = null

    fun resize(next: Int) {
        val previous = height
        height = next
        val state = list ?: return
        if (previous == null || previous == next || state.isScrollInProgress || !state.canScrollBackward) return
        state.requestScrollToItem(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset + next - previous)
    }
}

private val LocalHomeBannerOffsets = staticCompositionLocalOf<HomeBannerOffsets?> { null }

@Composable
private fun rememberHomeListState(): LazyListState {
    val state = rememberLazyListState()
    val offsets = LocalHomeBannerOffsets.current
    DisposableEffect(offsets, state) {
        offsets?.list = state
        onDispose { if (offsets?.list === state) offsets.list = null }
    }
    return state
}

private fun <T> bannerTween() = tween<T>(250, easing = CubicBezierEasing(0f, 0f, .58f, 1f))

@Composable
private fun HomeErrorBanner(message: String?, onClose: () -> Unit) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(bannerTween()) + expandVertically(bannerTween(), expandFrom = Alignment.Top),
        exit = fadeOut(bannerTween()) + shrinkVertically(bannerTween(), shrinkTowards = Alignment.Top),
    ) {
        // Retain the last text only while exiting. A new error can reverse the transition.
        var previous by remember { mutableStateOf(message) }
        if (message != null) SideEffect { previous = message }
        val text = message ?: previous ?: return@AnimatedVisibility
        HomeErrorRow(text, message != null, onClose)
    }
}

@Composable
private fun HomeErrorRow(message: String, active: Boolean, onClose: () -> Unit) {
    val material = palette.material
    val landscape = LocalWindowLayout.current?.compactLandscape == true
    val container = if (material) Modifier.padding(horizontal = 14.dp, vertical = if (landscape) 0.dp else 6.dp)
        .background(palette.errorBackground, MaterialTheme.shapes.large)
    else Modifier.background(palette.errorBackground)
    Row(
        Modifier.fillMaxWidth().then(if (active) Modifier else Modifier.clearAndSetSemantics { })
            .then(container).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (material) {
            Icon(UiIcons.Error, null, Modifier.size(22.dp), tint = palette.onErrorBackground)
            Spacer(Modifier.width(10.dp))
        }
        AnimatedContent(
            targetState = message,
            modifier = Modifier.weight(1f).padding(vertical = if (material && !landscape) 12.dp else 0.dp)
                .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
            transitionSpec = {
                (fadeIn(bannerTween()) togetherWith fadeOut(bannerTween()))
                    .using(SizeTransform { _, _ -> bannerTween() })
            },
            label = "Error message",
        ) { text ->
            val body = if (landscape) Modifier.heightIn(max = 48.dp).verticalScroll(rememberScrollState()) else Modifier
            Text(text, if (text == message) body else body.clearAndSetSemantics { },
                color = palette.onErrorBackground, style = AppTypography.footnote)
        }
        PressFeedback(ToolbarPressFeedback) { source, feedback, _ ->
            if (material || landscape) {
                IconButton(onClick = { if (active) onClose() }, interactionSource = source, modifier = feedback.size(48.dp)) {
                    Icon(UiIcons.Close, stringResource(R.string.action_close), Modifier.size(24.dp),
                        tint = palette.onErrorBackground)
                }
            } else {
                TextButton(interactionSource = source, modifier = feedback, onClick = { if (active) onClose() },
                    colors = ButtonDefaults.textButtonColors(contentColor = if (palette.original) palette.accent else palette.onErrorBackground),
                ) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}

@Composable
internal fun Header(
    ui: SessionUiState, onCreateChannel: (() -> Unit)? = null, onServerEvents: (ServerConnectionTarget) -> Unit = {},
) {
    if (palette.material) {
        ServerAppBar(ui, onCreateChannel, onServerEvents)
        return
    }
    val disconnectLabel = stringResource(R.string.action_disconnect)
    Column {
    Row(
        Modifier.fillMaxWidth().height(homeHeaderHeight).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        val server = ui.snapshot.server
        val target = ui.snapshot.serverConnectionTarget
        if (server != null && target != null) {
            val label = stringResource(R.string.server_events_open, server)
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .clickable(interactionSource = null, indication = RowPressFeedback, role = Role.Button) { onServerEvents(target) }
                    .clearAndSetSemantics { contentDescription = label },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                    Icon(UiIcons.ServerEvents, null, Modifier.size(28.dp), tint = palette.icon)
                }
                Text(server, style = AppTypography.server, overflow = TextOverflow.Ellipsis, maxLines = 1)
            }
        } else {
            if (server == null) {
                Image(
                    painterResource(R.mipmap.ic_launcher),
                    contentDescription = "MobileSpeak",
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
                )
            } else {
                Avatar(server, null, false, 34, accessible = false)
            }
            Text(server ?: "MobileSpeak", Modifier.weight(1f), style = AppTypography.server, overflow = TextOverflow.Ellipsis, maxLines = 1)
        }
        if (onCreateChannel != null) {
            Box(Modifier.size(48.dp).clickable(interactionSource = null, indication = ToolbarPressFeedback,
                role = Role.Button, onClick = onCreateChannel), contentAlignment = Alignment.Center) {
                Icon(UiIcons.Plus, stringResource(R.string.channel_create_title), Modifier.size(22.dp), tint = palette.accent)
            }
        }
        if (ui.snapshot.status != "disconnected") {
            Box(
                Modifier.size(44.dp).semantics { contentDescription = disconnectLabel }.clickable(interactionSource = null, indication = RowPressFeedback) { ClientSession.disconnect() },
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_off), contentDescription = null, modifier = Modifier.size(34.dp))
            }
        }
    }
    HorizontalDivider(color = palette.border, thickness = headerDividerThickness)
    }
}

@Composable
private fun BusyScreen(status: String) {
    Column(
        Modifier.fillMaxSize().padding(bottom = palette.drawerOverlap),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ConnectionProgress(status)
    }
}

@Composable
private fun ConnectionProgress(status: String) {
    if (palette.material) CircularWavyProgressIndicator() else CircularProgressIndicator()
    Spacer(Modifier.height(18.dp))
    Text(stringResource(if (status == "reconnecting") R.string.status_reconnecting else R.string.status_connecting_server))
}

@Composable
private fun WelcomeContent(onAdd: (() -> Unit)?) {
    Column(Modifier.fillMaxSize().padding(bottom = palette.drawerOverlap)
        .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(UiIcons.Headphones, null, Modifier.size(52.dp), tint = palette.muted)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.empty_title), style = AppTypography.pageTitle, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.empty_message), color = palette.muted, textAlign = TextAlign.Center, style = AppTypography.subheadline)
        if (onAdd != null) PressFeedback(RowPressFeedback) { source, feedback, pressed ->
            val background by animateColorAsState(if (pressed) lerp(palette.fill, Color.White, 0.2f) else palette.fill,
                tween(if (pressed) 0 else 350, easing = ObservedPressRecovery), label = "Connect press background")
            Button(onClick = onAdd, interactionSource = source, modifier = Modifier.padding(top = 8.dp), shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = palette.onFill)) {
                Row(feedback, verticalAlignment = Alignment.CenterVertically) {
                    Icon(UiIcons.Plus, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_connect_server), style = AppTypography.body)
                }
            }
        }
    }
}

@Composable
internal fun BookmarkScreen(
    ui: SessionUiState,
    onAdd: () -> Unit,
    onEdit: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
    onConnect: (Bookmark) -> Unit,
    listOnly: Boolean = false, busy: Boolean = false, pendingId: String? = null,
) {
    if (ui.bookmarks.isEmpty() && !listOnly) {
        WelcomeContent(onAdd)
        return
    }
    LazyColumn(Modifier.fillMaxSize(), state = rememberHomeListState(), contentPadding = PaddingValues(top = pageTitleInset, bottom = 16.dp + palette.drawerOverlap), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PageTitle(stringResource(R.string.bookmarks_title), Modifier.padding(horizontal = pageTitleInset)) }
        items(ui.bookmarks, key = { it.id }) { bookmark ->
            var menu by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(palette.cardShape)
                .background(if (busy && bookmark.id == pendingId) palette.selected else palette.card).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).heightIn(min = 64.dp).clickable(enabled = !busy, interactionSource = null, indication = RowPressFeedback) { onConnect(bookmark) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(bookmark.title, null, false, 34, accessible = false)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(bookmark.title, fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(bookmark.address, fontSize = 12.sp, lineHeight = 14.sp, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box {
                    PressFeedback(null) { source, _, _ ->
                        IconButton(enabled = !busy, interactionSource = source, onClick = { menu = true }, modifier = Modifier.size(44.dp)) { Icon(UiIcons.More, stringResource(R.string.bookmark_manage, bookmark.title), tint = palette.text) }
                    }
                    AppMenu(menu, { menu = false }) {
                        AppMenuItem(R.string.action_edit, UiIcons.Pencil) { menu = false; onEdit(bookmark) }
                        AppMenuItem(R.string.action_delete, UiIcons.Trash, destructive = true) { menu = false; onDelete(bookmark) }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp).clickable(interactionSource = null, indication = ToolbarPressFeedback, enabled = !busy, onClick = onAdd).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(UiIcons.Plus, null, Modifier.size(18.dp))
                Text(stringResource(R.string.bookmark_add_server), fontSize = 17.sp, lineHeight = 20.sp)
            }
        }
    }
}

@Composable
private fun BookmarkDialog(existing: Bookmark?, onDismiss: () -> Unit, onSaved: (Bookmark) -> Unit) {
    var title by retain(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var host by retain(existing) { mutableStateOf(existing?.host.orEmpty()) }
    var port by retain(existing) { mutableStateOf(existing?.port?.toString() ?: "9987") }
    var password by retain(existing) { mutableStateOf(existing?.password.orEmpty()) }
    var saveError by retain(existing) { mutableStateOf<LocalizedMessage?>(null) }
    var submitted by retain(existing) { mutableStateOf(false) }
    val formError = saveError?.render(LocalContext.current)
    AppSheet(false, onDismiss) { dismiss ->
        AppForm(if (existing == null) R.string.bookmark_add_server else R.string.bookmark_edit_server, dismiss,
            firstHeader = stringResource(R.string.server_section)) {
            AppFormSection {
                AppFormField(title, { title = it }, R.string.bookmark_name_optional)
                AppFormDivider()
                AppFormField(host, { host = it }, R.string.server_address, keyboard = KeyboardType.Uri, autoCorrect = false)
                AppFormDivider()
                AppFormField(port, { port = it }, R.string.server_port, keyboard = KeyboardType.Number)
                AppFormDivider()
                AppFormField(password, { password = it }, R.string.server_password_optional, keyboard = KeyboardType.Password)
            }
            AppFormAction(stringResource(if (existing == null) R.string.action_save_and_connect else R.string.bookmark_save),
                enabled = !submitted, saving = false, error = formError) {
                if (submitted) return@AppFormAction
                ClientSession.saveBookmark(existing?.id, title, host, port, password, onError = { saveError = it })
                    ?.let { saved ->
                        submitted = true
                        onSaved(saved)
                    }
            }
        }
    }
}

private val pageTitleInset = 14.dp
private val pageTitleBottomSpacing = 8.dp

@Composable
private fun PageTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.padding(bottom = pageTitleBottomSpacing), style = AppTypography.pageTitle)
}

@Composable
internal fun ChannelScreen(
    ui: SessionUiState, onSelect: (Channel) -> Unit, onChat: (Channel) -> Unit,
    onBrowse: () -> Unit = {}, embedded: Boolean = false,
    createChannel: MutableState<Boolean> = retain(ui.snapshot.serverConnectionTarget) { mutableStateOf(false) },
) {
    val haptic = LocalHapticFeedback.current
    val ownChannel = ui.snapshot.clients.firstOrNull { it.id == ui.snapshot.ownClient }?.channel
    val target = ui.snapshot.serverConnectionTarget
    val listState = rememberHomeListState()
    val browse by rememberUpdatedState(onBrowse)
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect {
            if (it is androidx.compose.foundation.interaction.DragInteraction.Start) browse()
        }
    }
    val tree = remember(ui.snapshot.channels) { orderedChannels(ui.snapshot.channels) }
    val blockedIDs = remember(ui.snapshot.clients, ui.snapshot.ownClient, ui.snapshot.serverId, ui.blocked) {
        ui.snapshot.clients.filter { it.id != ui.snapshot.ownClient && ui.isBlocked(it.uid) }.mapTo(mutableSetOf()) { it.id }
    }
    var creating by createChannel
    var saving by retain(target) { mutableStateOf(false) }
    var lastLocated by rememberSaveable { mutableStateOf<String?>(null) }
    val created = ui.channelCommandResults["create"]
    LaunchedEffect(created, tree) {
        if (created?.connectionId == target?.connectionId && created != null && created.error == null &&
            created.requestId != lastLocated) {
            val index = tree.indexOfFirst { it.first.id == created.channel }
            if (index >= 0) {
                listState.scrollToItem(index + 1)
                lastLocated = created.requestId
            }
        }
    }
    val landscape = LocalWindowLayout.current?.compactLandscape == true
    val titlePaddingDifference = with(LocalDensity.current) { pageTitleInset.roundToPx() - pageTitleBottomSpacing.roundToPx() }
    LazyColumn(Modifier.fillMaxSize(), state = listState,
        contentPadding = PaddingValues(start = pageTitleInset, end = pageTitleInset, bottom = pageTitleInset + palette.drawerOverlap),
        verticalArrangement = Arrangement.spacedBy(if (palette.material) ListItemDefaults.SegmentedGap else if (landscape) 5.dp else 9.dp)) {
        // Keep the title slot so channel positions survive rotation and newly created rows use the same index.
        if (landscape) item { Spacer(Modifier.height(if (palette.material) 4.dp else 1.dp)) }
        else item {
            Row(Modifier.padding(bottom = if (palette.material) 6.dp else 0.dp)) {
                // Align the button with the text inside the title's asymmetric padding.
                PageTitle(stringResource(R.string.tab_channels), Modifier.weight(1f).padding(top = pageTitleInset)
                    .alignBy { (it.measuredHeight + titlePaddingDifference) / 2 })
                if (target != null) {
                    Row(Modifier.heightIn(min = if (palette.material) 48.dp else 44.dp).alignBy { it.measuredHeight / 2 }
                        .clickable(interactionSource = null, indication = ToolbarPressFeedback, role = Role.Button) {
                        ClientSession.cancelPushToTalk()
                        onBrowse()
                        creating = true
                    }, verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (palette.material) {
                            Row(Modifier.background(palette.colors.secondaryContainer, CircleShape)
                                .padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(UiIcons.Plus, null, Modifier.size(18.dp), tint = palette.colors.onSecondaryContainer)
                                Text(stringResource(R.string.channel_create_title), color = palette.colors.onSecondaryContainer,
                                    style = AppTypography.body)
                            }
                        } else {
                            Icon(UiIcons.Plus, null, Modifier.size(18.dp), tint = palette.accent)
                            Text(stringResource(R.string.channel_create_title), color = palette.accent)
                        }
                    }
                }
            }
        }
        itemsIndexed(tree, key = { _, item -> item.first.conversation }) { index, (channel, depth) ->
            val spacer = channelSpacer(channel)
            val selected = channel.id == ownChannel
            val members = ui.snapshot.clients.filter { it.channel == channel.id }
            val material = palette.material
            val shape = if (material) {
                // Both sides of a shared edge round together when either row is current.
                val outer = palette.cardRadius
                fun edgeRadius(at: Int): Dp {
                    val (other, otherDepth) = tree.getOrNull(at) ?: return outer
                    return if (selected || other.id == ownChannel || depth != otherDepth ||
                        channel.parent != other.parent || spacer != null || channelSpacer(other) != null) outer else 4.dp
                }
                val motion = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
                val top by androidx.compose.animation.core.animateDpAsState(edgeRadius(index - 1), motion, label = "Channel top")
                val bottom by androidx.compose.animation.core.animateDpAsState(edgeRadius(index + 1), motion, label = "Channel bottom")
                RoundedCornerShape(top, top, bottom, bottom)
            } else palette.cardShape
            val card = Modifier.fillMaxWidth().padding(start = (depth.coerceAtMost(4) * 10).dp).clip(shape)
                .background(if (selected) palette.selected else palette.card)
            if (spacer != null) {
                val marker = channel.name.substringBefore(']').lowercase()
                val text = channelSpacerDisplayText(channel, spacer)
                Text(text, card.padding(horizontal = 10.dp, vertical = if (landscape) 3.dp else 10.dp).padding(start = 4.dp).heightIn(min = 48.dp), style = AppTypography.channel, maxLines = 1,
                    textAlign = when { marker.startsWith("[c") -> TextAlign.Center; marker.startsWith("[r") -> TextAlign.End; else -> TextAlign.Start })
            } else {
                val unread = ui.unread.channelUnread(ui.snapshot, channel, selected)
                val mentioned = !ui.unread.mentionIds[channel.conversation].isNullOrEmpty()
                val unreadLabel = if (unread > 0) stringResource(R.string.chat_unread, unread) +
                    (if (mentioned) ", " + stringResource(R.string.mentions) else "") else null
                val showsChat = !embedded && (selected || unread > 0)
                val outline = if (material) Modifier else Modifier.border(if (selected) 2.dp else 1.dp,
                    if (selected) palette.accent else palette.border, shape)
                Box(card.then(outline).padding(horizontal = 10.dp, vertical = if (landscape) 3.dp else if (material) 8.dp else 10.dp).padding(start = 4.dp)) {
                    Column(Modifier.fillMaxWidth().clickable(interactionSource = null, indication = RowPressFeedback) {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onSelect(channel)
                    }.semantics {
                        if ((embedded || !selected) && unreadLabel != null) stateDescription = unreadLabel
                    }, verticalArrangement = Arrangement.spacedBy(if (landscape) 2.dp else 8.dp)) {
                        Row(Modifier.fillMaxWidth().padding(end = if (showsChat) 56.dp else if (embedded && unread > 0) (if (mentioned) 52.dp else 36.dp) else 0.dp).heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                            if (material) {
                                Box(Modifier.size(38.dp).background(
                                    if (selected) palette.fill else palette.colors.secondaryContainer,
                                    if (selected) MaterialTheme.shapes.medium else CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    ChannelIcon(channel, 22, if (selected) palette.onFill else palette.colors.onSecondaryContainer)
                                }
                            } else ChannelIcon(channel)
                            Text(channel.name, color = if (selected && material) palette.onSelected else palette.text,
                                style = AppTypography.channel,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        ChannelMemberPreview(members, Modifier.padding(start = if (material) 49.dp else 30.dp), blockedIDs)
                    }
                    if (embedded && unread > 0) {
                        UnreadBadge(minOf(unread, 100L).toInt(), Modifier.align(Alignment.TopEnd)
                            .padding(top = 12.dp).clearAndSetSemantics {}, mentioned)
                    } else if (showsChat) {
                        val chatAction = if (selected) Modifier.clickable(interactionSource = null, indication = ToolbarPressFeedback) {
                            onChat(channel)
                        }.semantics {
                            if (unreadLabel != null) stateDescription = unreadLabel
                        } else Modifier
                        Box(Modifier.align(Alignment.TopEnd).size(48.dp).then(chatAction)) {
                            Box(Modifier.fillMaxSize().background(if (material && selected) palette.fill else palette.bottom,
                                if (material) CircleShape else RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                Icon(UiIcons.Chat, if (selected) stringResource(R.string.channel_chat_open, channel.name) else null,
                                    Modifier.size(if (material) 24.dp else 28.dp),
                                    tint = if (!selected) palette.muted.copy(alpha = .45f) else if (material) palette.onFill else palette.icon)
                            }
                            UnreadBadge(minOf(unread, 100L).toInt(), Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp)
                                .clearAndSetSemantics {}, mentioned)
                        }
                    }
                }
            }
        }
    }
    if (creating && target != null) {
        AppSheet(saving, { creating = false }) { dismiss ->
            ChannelCreator(target, null, created, { saving = it }, dismiss) { creating = false }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelPaneSheet(
    paneStart: Dp, navigationInsets: WindowInsets, bottomGap: Dp, sheetCornerRadius: Dp,
    motion: SheetMotion, canDismiss: Boolean, onDismiss: () -> Unit, body: @Composable (Modifier) -> Unit,
) {
    val slide = remember { Animatable(1f) }
    var drag by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val bottomInset = navigationInsets.getBottom(density)
    val dragState = rememberDraggableState { delta ->
        drag = (drag + delta / height.coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    val handle = Modifier.draggable(
        state = dragState, orientation = Orientation.Vertical, enabled = canDismiss && !motion.closing,
        onDragStopped = { velocity ->
            if (drag > .32f || velocity > with(density) { 800.dp.toPx() }) motion.dismiss()
            else {
                slide.snapTo(drag)
                drag = 0f
                slide.animateTo(0f, tween(180))
            }
        },
    )
    LaunchedEffect(Unit) { slide.animateTo(0f, tween(240)) }
    motion.DismissEffect(!canDismiss, onDismiss) { slide.animateTo(1f, tween(220)) }
    val sides = WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility).only(WindowInsetsSides.Horizontal)
    Box(Modifier.fillMaxSize().windowInsetsPadding(sides).padding(start = paneStart).clipToBounds(),
        contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.matchParentSize().drawBehind {
            drawRect(ChannelDetailScrim, alpha = (1f - slide.value) * (1f - drag))
        }.clickable(interactionSource = null, indication = null, enabled = canDismiss,
            onClick = motion::dismiss).clearAndSetSemantics {})
        Surface(
            modifier = Modifier.statusBarsPadding().padding(top = homeHeaderHeight)
                .windowInsetsPadding(navigationInsets.only(WindowInsetsSides.Bottom))
                .padding(start = 8.dp, end = 8.dp, bottom = bottomGap)
                .onSizeChanged { height = it.height }
                .graphicsLayer { translationY = (size.height + bottomGap.toPx() + bottomInset) * (slide.value + drag * (1f - slide.value)) },
            shape = RoundedCornerShape(sheetCornerRadius), color = palette.background, contentColor = palette.text,
        ) { body(handle) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ChannelDialog(
    channel: Channel,
    ui: SessionUiState,
    onDismiss: () -> Unit,
    onPrivateChat: suspend (Member, ServerConnectionTarget, ChannelSheetFrame?) -> Unit,
    homeSheet: SheetMotion? = null,
    paneStart: Dp? = null,
    onLock: (Boolean) -> Unit = {},
) {
    var passwordPrompt by retain(ui.snapshot.serverConnectionTarget, channel.conversation) { mutableStateOf(false) }
    var password by retain(ui.snapshot.serverConnectionTarget, channel.conversation) { mutableStateOf("") }
    var editing by retain(ui.snapshot.serverConnectionTarget, channel.conversation) { mutableStateOf<ChannelEditSelection?>(null) }
    var creating by retain(ui.snapshot.serverConnectionTarget, channel.conversation) { mutableStateOf<ChannelEditSelection?>(null) }
    var moving by retain(ui.snapshot.serverConnectionTarget, channel.conversation) { mutableStateOf<ChannelEditSelection?>(null) }
    var deleting by retain(ui.snapshot.serverConnectionTarget, channel.conversation) { mutableStateOf<ChannelEditSelection?>(null) }
    var deleteRequest by retain(ui.snapshot.serverConnectionTarget, channel.conversation) { mutableStateOf<String?>(null) }
    var deleteError by retain(ui.snapshot.serverConnectionTarget, channel.conversation) { mutableStateOf<ChannelCommandResult?>(null) }
    var menu by remember(channel.conversation) { mutableStateOf(false) }
    var saving by retain(ui.snapshot.serverConnectionTarget, channel.conversation) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sheetLayer = rememberGraphicsLayer()
    var sheetTopLeft by remember { mutableStateOf(IntOffset.Zero) }
    var openingPrivateChat by remember { mutableStateOf(false) }
    val current = ui.snapshot.channels.firstOrNull { it.id == channel.id && it.key == channel.key }
    if (current == null) {
        LaunchedEffect(channel.conversation) { onDismiss() }
        return
    }
    val ownChannel = ui.snapshot.clients.firstOrNull { it.id == ui.snapshot.ownClient }?.channel
    val members = ui.snapshot.clients.filter { it.channel == channel.id }
    val hasMembersOrChildren = members.isNotEmpty() || ui.snapshot.channels.any { it.parent == current.id }
    val target = ui.snapshot.serverConnectionTarget
    var poke by retain(target, channel.conversation) { mutableStateOf<MemberTarget?>(null) }
    var report by retain(target, channel.conversation) { mutableStateOf<MemberTarget?>(null) }
    val motion = homeSheet ?: rememberSheetMotion()
    fun joinChannel(password: String) {
        if (motion.closing || deleteRequest != null) return
        val snapshot = ClientSession.state.value.snapshot
        val live = snapshot.channels.firstOrNull { it.id == channel.id && it.key == channel.key }
        if (target != null && snapshot.serverConnectionTarget == target && live != null) {
            ClientSession.join(live, password)
        }
        passwordPrompt = false
        motion.dismiss()
    }
    // Home owns the backdrop during the handoff to private chat.
    if (homeSheet == null) {
        Canvas(Modifier.fillMaxSize()) { drawRect(ChannelDetailScrim, alpha = motion.progress) }
    }
    val deleteResult = ui.channelCommandResults["delete"]
    LaunchedEffect(deleteResult) {
        if (deleteResult != null && deleteResult.requestId == deleteRequest) {
            deleteRequest = null
            if (deleteResult.error == null) motion.dismiss() else deleteError = deleteResult
        }
    }
    val requested = retain(target, channel.conversation) { mutableStateOf(false) }
    LaunchedEffect(target, current.conversation, current.description == null) {
        if (target != null && current.description == null && !requested.value) {
            requested.value = true
            ClientSession.channelCommand("description", target, current.id, UUID.randomUUID().toString())
        }
    }
    val canDismiss = deleteRequest == null && !openingPrivateChat
    val inline = paneStart != null
    if (inline) SideEffect { onLock(!canDismiss) }
    val sheetCornerRadius = if (palette.material) 28.dp else 40.dp
    val sheetBackground = palette.background
    // Large windows keep the navigation inset inside the card and a small gap outside it.
    val navigationInsets = if (palette.material || Build.VERSION.SDK_INT < 29) {
        WindowInsets.navigationBarsIgnoringVisibility
    } else WindowInsets.tappableElementIgnoringVisibility
    // A larger gap exposes the bottom strokes of the Expressive tab labels.
    val docked = LocalWindowLayout.current?.largeWindow == true
    val bottomGap = if (palette.material && !docked) 4.dp else 8.dp
    val lightNavigationBar = !palette.dark &&
        (docked || (!palette.material && navigationInsets.getBottom(LocalDensity.current) == 0))
    val body: @Composable (Modifier) -> Unit = { handle ->
        if (homeSheet != null) PokeSheetBanner(ui)
        BackHandler(enabled = !canDismiss) {}
        BoxWithConstraints(Modifier.fillMaxWidth()
            .onGloballyPositioned { sheetTopLeft = it.positionOnScreen().round() }
            .drawWithContent {
                sheetLayer.setRoundRectOutline(cornerRadius = sheetCornerRadius.toPx())
                sheetLayer.clip = true
                sheetLayer.record {
                    drawRect(sheetBackground)
                    this@drawWithContent.drawContent()
                }
                drawLayer(sheetLayer)
            }
            .then(if (inline) Modifier else Modifier.windowInsetsPadding(BottomSheetDefaults.modalWindowInsets))) {
            val contentPadding = 20.dp
            val spacing = 16.dp
            val headerMinimum = 44.dp
            val listMinimum = 52.dp
            val joinMinimum = 68.dp
            val minimumSheetHeight = headerMinimum + listMinimum + joinMinimum + (contentPadding + spacing) * 2
            // The inline container already excluded the chat header and system bars.
            val sheetMaximum = if (inline) maxHeight else (maxHeight * .78f).coerceAtLeast(minimumSheetHeight)
            Column(Modifier.heightIn(max = sheetMaximum).padding(contentPadding), verticalArrangement = Arrangement.spacedBy(spacing)) {
                Row(handle.heightIn(min = headerMinimum), verticalAlignment = Alignment.CenterVertically) {
                    ChannelIcon(current, 28)
                    Spacer(Modifier.width(8.dp))
                    Text(current.name, Modifier.weight(1f), fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (deleteRequest != null) {
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = palette.accent, strokeWidth = 2.dp)
                        }
                    } else if (target != null) {
                        Box {
                            PressFeedback(ToolbarPressFeedback) { source, feedback, _ ->
                                IconButton(onClick = { menu = true }, enabled = !motion.closing, interactionSource = source, modifier = feedback.size(44.dp)) {
                                    Icon(UiIcons.More, stringResource(R.string.channel_manage), Modifier.size(24.dp), tint = palette.accent)
                                }
                            }
                            AppMenu(menu, { menu = false }) {
                                AppMenuItem(R.string.channel_create_child, UiIcons.Plus) {
                                    menu = false
                                    creating = ChannelEditSelection(current, target)
                                }
                                if (current.canEdit != false) {
                                    AppMenuItem(R.string.channel_edit_title, UiIcons.Pencil) {
                                        menu = false
                                        editing = ChannelEditSelection(current, target)
                                    }
                                }
                                AppMenuItem(R.string.channel_move_title, UiIcons.Sort) {
                                    menu = false
                                    moving = ChannelEditSelection(current, target)
                                }
                                if (current.canDelete != false) {
                                    AppMenuItem(R.string.channel_delete_title, UiIcons.Trash, destructive = true) {
                                        menu = false
                                        if (hasMembersOrChildren) {
                                            deleteError = ChannelCommandResult("", "channel_delete_not_empty")
                                        } else deleting = ChannelEditSelection(current, target)
                                    }
                                }
                            }
                        }
                    }
                    PressFeedback(ToolbarPressFeedback) { source, feedback, _ ->
                        TextButton(interactionSource = source, modifier = feedback, onClick = motion::dismiss, enabled = deleteRequest == null && !motion.closing) { Text(stringResource(R.string.action_close), style = AppTypography.body) }
                    }
                }
                // Reserve the measured header and button heights before sizing the scrolling area.
                val memberScroll = key(channel.conversation) { rememberScrollState() }
                Column(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = listMinimum).verticalScroll(memberScroll),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    current.description?.takeIf { it.isNotBlank() }?.let { description ->
                        Text(description, modifier = Modifier.fillMaxWidth(), fontSize = 15.sp, lineHeight = 20.sp, color = palette.muted)
                    }
                    if (members.isEmpty()) {
                        val alignment = if (inline) Modifier.align(Alignment.CenterHorizontally) else Modifier
                        Text(stringResource(R.string.channel_no_members), alignment.padding(vertical = 16.dp), color = palette.muted)
                    }
                    members.forEach { member ->
                        key(target, member.id, member.uid) {
                            val openChat: (() -> Unit)? =
                                if (target != null && member.id != ui.snapshot.ownClient && member.conversation != null && deleteRequest == null) {
                                    {
                                        if (deleteRequest == null && !openingPrivateChat && !motion.closing) {
                                            openingPrivateChat = true
                                            scope.launch {
                                                try {
                                                    val origin = sheetTopLeft
                                                    val frame = if (!inline && sheetLayer.size != IntSize.Zero) {
                                                        ChannelSheetFrame(sheetLayer.toImageBitmap(), origin)
                                                    } else null
                                                    onPrivateChat(member, target, frame)
                                                } finally {
                                                    openingPrivateChat = false
                                                }
                                            }
                                        }
                                    }
                                } else null
                            MemberRow(member, ui, onChat = openChat, onPoke = { poke = it }, onReport = if (deleteRequest == null) ({ report = it }) else null)
                        }
                    }
                }
                Button(onClick = {
                    if (current.password) passwordPrompt = true
                    else joinChannel("")
                }, enabled = ui.snapshot.status == "connected" && ownChannel != current.id && deleteRequest == null && !motion.closing,
                    modifier = Modifier.fillMaxWidth().heightIn(min = joinMinimum), shape = palette.cardShape,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.fill, contentColor = palette.onFill,
                        disabledContainerColor = if (palette.original) Color(0xFF050608) else palette.disabled,
                        disabledContentColor = if (palette.original) palette.card else palette.onDisabled)) {
                    Text(stringResource(R.string.channel_join), style = AppTypography.headline)
                }
            }
        }
    }
    if (paneStart == null) {
        motion.DismissEffect(!canDismiss, onDismiss)
        ModalBottomSheet(onDismissRequest = onDismiss, sheetState = motion.state, containerColor = palette.background, contentColor = palette.text,
            sheetMaxWidth = sheetWidth,
            modifier = Modifier.avoidHinge().windowInsetsPadding(navigationInsets.only(if (docked) WindowInsetsSides.Horizontal else WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(start = 8.dp, end = 8.dp, bottom = bottomGap).then(motion.measure),
            shape = RoundedCornerShape(sheetCornerRadius), dragHandle = null, scrimColor = Color.Transparent,
            // Include the sheet's content insets in the recorded layer.
            contentWindowInsets = { WindowInsets(0) },
            sheetGesturesEnabled = canDismiss,
            properties = ModalBottomSheetProperties(
                isAppearanceLightStatusBars = !palette.dark,
                isAppearanceLightNavigationBars = lightNavigationBar,
                shouldDismissOnClickOutside = canDismiss,
            )) {
            DialogBarColors(lightNavigationBar)
            body(Modifier)
        }
    } else {
        ChannelPaneSheet(paneStart, navigationInsets, bottomGap, sheetCornerRadius, motion, canDismiss, onDismiss, body)
    }
    editing?.let { selection ->
        AppSheet(saving, { editing = null }) { dismiss ->
            ChannelEditor(selection, current, ui.channelCommandResults, onSaving = { saving = it }, onClose = dismiss)
        }
    }
    creating?.let { selection ->
        AppSheet(saving, { creating = null }) { dismiss ->
            ChannelCreator(selection.target, selection.channel, ui.channelCommandResults["create"], { saving = it },
                dismiss) { creating = null; motion.dismiss() }
        }
    }
    moving?.let { selection ->
        AppSheet(saving, { moving = null }, swipeToClose = false) { dismiss ->
            ChannelMover(selection, ui.snapshot.channels, ui.channelCommandResults["move"], { saving = it }, dismiss)
        }
    }
    deleting?.let { selection ->
        AlertDialog(onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.channel_delete_title)) },
            text = { Text(stringResource(R.string.channel_delete_message, selection.channel.name)) },
            confirmButton = { TextButton(onClick = {
                if (deleteRequest != null || deleting != selection) return@TextButton
                deleting = null
                val snapshot = ClientSession.state.value.snapshot
                if (snapshot.serverConnectionTarget != selection.target ||
                    snapshot.channels.none { it.id == current.id && it.conversation == current.conversation && it.canDelete != false }
                ) return@TextButton
                if (snapshot.clients.any { it.channel == current.id } || snapshot.channels.any { it.parent == current.id }) {
                    deleteError = ChannelCommandResult("", "channel_delete_not_empty")
                } else {
                    val request = UUID.randomUUID().toString()
                    deleteRequest = request
                    ClientSession.channelCommand("delete", selection.target, selection.channel.id, request)
                }
            }) { Text(stringResource(R.string.action_delete), color = palette.disconnect) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } })
    }
    deleteError?.let { error ->
        AlertDialog(onDismissRequest = { deleteError = null }, title = { Text(stringResource(R.string.error_channel_delete_failed)) },
            text = { Text(LocalContext.current.localizedCoreError(error.error, error.detail)) },
            confirmButton = { TextButton(onClick = { deleteError = null }) { Text(stringResource(R.string.action_close)) } })
    }
    report?.let { ReportForm(it, ui) { report = null } }
    poke?.let { PokeDialog(it, ui) { poke = null } }
    if (passwordPrompt) AlertDialog(onDismissRequest = { passwordPrompt = false }, title = { Text(stringResource(R.string.channel_password)) }, text = {
        OutlinedTextField(password, { password = it }, singleLine = true, visualTransformation = PasswordVisualTransformation(), label = { Text(stringResource(R.string.password)) })
    }, confirmButton = { TextButton(onClick = { joinChannel(password) }) { Text(stringResource(R.string.action_join)) } },
        dismissButton = { TextButton(onClick = { passwordPrompt = false }) { Text(stringResource(R.string.action_cancel)) } })
}

// The same target and form survive a capacity change even if the list
// that opened them is no longer mounted.
internal class MemberDialogs {
    var poke by mutableStateOf<MemberTarget?>(null)
    var report by mutableStateOf<MemberTarget?>(null)

    @Composable fun Show(ui: SessionUiState) {
        report?.let { ReportForm(it, ui) { report = null } }
        poke?.let { PokeDialog(it, ui) { poke = null } }
    }
}

@Composable
internal fun MemberScreen(
    ui: SessionUiState, onBrowse: () -> Unit = {},
    dialogs: MemberDialogs? = null, onChat: (Member) -> Unit,
) {
    val members = rememberHomeListState()
    LaunchedEffect(members) {
        members.interactionSource.interactions.collect {
            if (it is androidx.compose.foundation.interaction.DragInteraction.Start) onBrowse()
        }
    }
    val actions = dialogs ?: retain(ui.snapshot.serverConnectionTarget) { MemberDialogs() }
    if (dialogs == null) actions.Show(ui)
    MemberList(ui, ui.snapshot.clients, members, { actions.poke = it }, { actions.report = it }, onChat)
}

@Composable
private fun MemberList(
    ui: SessionUiState, list: List<Member>, members: LazyListState,
    onPoke: (MemberTarget) -> Unit, onReport: (MemberTarget) -> Unit, onChat: (Member) -> Unit,
) {
    val landscape = LocalWindowLayout.current?.compactLandscape == true
    val padding = PaddingValues(top = pageTitleInset, bottom = 16.dp + palette.drawerOverlap)
    LazyColumn(Modifier.fillMaxSize(), state = members, contentPadding = padding,
        verticalArrangement = Arrangement.spacedBy(if (palette.material) ListItemDefaults.SegmentedGap else if (landscape) 6.dp else 16.dp)) {
        item { PageTitle(stringResource(R.string.tab_members), Modifier.padding(horizontal = pageTitleInset)) }
        itemsIndexed(list, key = { _, member -> member.id }) { index, member ->
            val isSelf = member.id == ui.snapshot.ownClient
            MemberRow(member, ui,
                Modifier.padding(horizontal = 16.dp).then(if (palette.material)
                    Modifier.clip(ListItemDefaults.segmentedShapes(index, list.size).shape)
                        .background(palette.card).padding(horizontal = 12.dp, vertical = 5.dp)
                    else Modifier),
                unread = if (isSelf) 0 else ui.unread.privateCounts[member.uid] ?: 0,
                isSelf = isSelf, onPoke = onPoke, onReport = onReport,
                onChat = if (isSelf) null else ({ onChat(member) }))
        }
    }
}

@Composable
internal fun BlockedAvatar(size: Int, accessible: Boolean = false) {
    Box(Modifier.size(size.dp).background(palette.blocked, CircleShape), contentAlignment = Alignment.Center) {
        Icon(UiIcons.MemberBlock, if (accessible) stringResource(R.string.blocked_user) else null,
            Modifier.size(if (size == 24) 16.dp else 22.dp), tint = palette.disconnect)
    }
}

@Composable
private fun MemberRow(
    member: Member, ui: SessionUiState, modifier: Modifier = Modifier, unread: Int = 0, isSelf: Boolean = false,
    onPoke: (MemberTarget) -> Unit, onReport: ((MemberTarget) -> Unit)?, onChat: (() -> Unit)? = null,
) {
    val badges = member.badges.filter { it.iconPath != null }.take(4)
    val group = member.channelGroupIcon?.takeIf { it.iconPath != null || it.iconId in listOf(100L, 300L) }
    val groups = member.serverGroupIcons.filter { it.iconPath != null || it.iconId in listOf(100L, 300L) }.take((5 - badges.size - if (group == null) 0 else 1).coerceAtLeast(0))
    val connection = ui.snapshot.serverConnectionTarget
    val blocked = member.id != ui.snapshot.ownClient && ui.isBlocked(member.uid)
    val eligible = member.id != ui.snapshot.ownClient && onReport != null && connection != null
    var menu by remember(connection, member.volumeToken, member.id, member.uid, member.databaseId, blocked, eligible) { mutableStateOf(false) }
    val interaction = when {
        eligible -> Modifier.combinedClickable(interactionSource = null, indication = RowPressFeedback,
            role = Role.Button, onLongClick = { menu = true },
            onClick = { if (member.conversation != null) onChat?.invoke() })
        onChat != null -> Modifier.clickable(enabled = member.conversation != null, interactionSource = null,
            indication = RowPressFeedback, role = Role.Button, onClick = onChat)
        else -> Modifier
    }
    Box(modifier) {
        if (menu && connection != null) {
            val target = MemberTarget(connection, member)
            fun valid(): Boolean {
                val live = ClientSession.state.value
                return target.matches(live.snapshot) && live.isBlocked(member.uid) == blocked
            }
            AppMenu(true, { menu = false }) {
                // Balance the light outline icons against the denser labels without changing menu width.
                val rowPadding = PaddingValues(start = 24.dp, end = 32.dp)
                AppMenuItem(R.string.poke, UiIcons.Poke, iconColor = palette.text,
                    contentPadding = rowPadding, enabled = !blocked && member.conversation != null && member.volumeToken != null) {
                    menu = false
                    if (valid()) onPoke(target)
                }
                AppMenuItem(
                    if (blocked) R.string.member_unblock else R.string.member_block,
                    if (blocked) UiIcons.MemberUnblock else UiIcons.MemberBlock,
                    contentPadding = rowPadding,
                    enabled = member.conversation != null && member.volumeToken != null,
                    destructive = true,
                ) {
                    menu = false
                    if (valid()) {
                        if (blocked) member.uid?.let { ClientSession.unblock(connection.serverId, it) }
                        else ClientSession.block(target)
                    }
                }
                AppMenuItem(R.string.member_report, UiIcons.MemberReport, iconColor = palette.warning,
                    contentPadding = rowPadding,
                    enabled = (member.databaseId ?: 0) > 0 && member.volumeToken != null) {
                    menu = false
                    if (valid()) onReport?.invoke(target)
                }
            }
        }
        Row(interaction.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (blocked) {
                BlockedAvatar(34)
                Text(stringResource(R.string.blocked_user), Modifier.weight(1f), color = palette.disconnect,
                    fontSize = 17.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                return@Row
            }
            Box {
                Avatar(member.name, member.avatarPath, member.speaking, 34, member, accessible = false)
                UnreadBadge(unread, Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp))
            }
            MemberName(member, isSelf, Modifier.weight(1f))
            if (groups.isNotEmpty() || badges.isNotEmpty() || group != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    groups.forEach { GroupIconView(it) }
                    badges.forEach { BadgeView(it) }
                    group?.let { GroupIconView(it) }
                }
            }
        }
    }
}

@Composable
private fun MemberName(member: Member, isSelf: Boolean, modifier: Modifier) {
    val description = member.accessibilityLabel(LocalContext.current)
    if (isSelf) {
        val suffix = stringResource(R.string.member_self_suffix)
        Row(modifier.clearAndSetSemantics { contentDescription = description + suffix }) {
            Text(member.name, Modifier.weight(1f, fill = false).alignByBaseline(), fontSize = 17.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(suffix, Modifier.alignByBaseline(), color = palette.muted, fontSize = 17.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        Text(member.name, modifier.clearAndSetSemantics { contentDescription = description }, fontSize = 17.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun ProfileCard(ui: SessionUiState, edit: () -> Unit) {
    val editLabel = stringResource(R.string.profile_edit_nickname, ui.profile.nickname)
    Row(Modifier.fillMaxWidth().clip(palette.cardShape).background(palette.card).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(palette.selected), contentAlignment = Alignment.Center) {
            if (ui.avatarPreviewPath == null) Icon(UiIcons.Person, stringResource(R.string.avatar_preview), Modifier.size(28.dp), tint = palette.muted)
            else LocalImage(ui.avatarPreviewPath, Modifier.fillMaxSize(), stringResource(R.string.avatar_preview), ui.avatarRevision)
        }
        Column(Modifier.weight(1f).heightIn(min = 64.dp).semantics { contentDescription = editLabel }
            .clickable(interactionSource = null, indication = RowPressFeedback, role = Role.Button, onClick = edit),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
            Row(Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(ui.profile.nickname, Modifier.weight(1f, fill = false), fontSize = 17.sp, lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(UiIcons.Pencil, null, Modifier.size(17.dp), tint = palette.accent)
            }
            Text(stringResource(if (ui.avatarIntent == "clear") R.string.avatar_cleared_local else if (ui.avatarPreviewPath == null) R.string.avatar_none else R.string.avatar_local),
                fontSize = 13.sp, lineHeight = 17.sp, color = palette.muted)
        }
    }
}

@Composable
internal fun NicknameDialog(ui: SessionUiState, onDismiss: () -> Unit) {
    var draft by retain { mutableStateOf(ui.profile.nickname) }
    var submitted by retain { mutableStateOf<Long?>(null) }
    LaunchedEffect(ui.nicknameSaving, ui.profile.requestId) {
        if (submitted != null && ui.profile.requestId == submitted && !ui.nicknameSaving && ui.nicknameSaveError == null) onDismiss()
    }
    AppSheet(false, onDismiss) { dismiss ->
        AppForm(R.string.profile_nickname_edit, dismiss) {
            AppFormSection {
                AppFormField(draft, { draft = it }, R.string.nickname, autoCorrect = false)
            }
            AppFormAction(stringResource(R.string.action_save), !ui.nicknameSaving, ui.nicknameSaving,
                ui.nicknameSaveError.takeIf { submitted != null }) {
                submitted = ClientSession.saveNickname(draft)
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun SettingsScreen(
    ui: SessionUiState, requestPermissions: () -> Unit, onPage: (String) -> Unit, onModal: (Boolean) -> Unit = {},
    current: String? = null, onBrowse: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    var nicknamePresented by retain { mutableStateOf(false) }
    if (nicknamePresented) NicknameDialog(ui) { nicknamePresented = false }
    var avatarClearPresented by retain { mutableStateOf(false) }
    var avatarUri by retain { mutableStateOf<String?>(null) }
    var avatarSelection by retain { mutableStateOf(0L) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && ClientSession.isCurrentAvatarSelection(avatarSelection)) avatarUri = uri.toString()
        else ClientSession.cancelAvatarSelection(avatarSelection)
    }
    avatarUri?.let { uri ->
        AvatarCropDialog(uri, avatarSelection) {
            ClientSession.cancelAvatarSelection(avatarSelection)
            avatarUri = null
        }
    }
    if (avatarClearPresented) AlertDialog(
        onDismissRequest = { avatarClearPresented = false },
        title = { Text(stringResource(R.string.avatar_remove)) },
        text = { Text(stringResource(if (ui.snapshot.status == "connected") R.string.avatar_clear_confirm_connected else R.string.avatar_clear_confirm_offline)) },
        confirmButton = { TextButton(onClick = { avatarClearPresented = false; ClientSession.clearAvatar() }) { Text(stringResource(R.string.avatar_remove), color = palette.disconnect) } },
        dismissButton = { TextButton(onClick = { avatarClearPresented = false }) { Text(stringResource(R.string.action_cancel)) } },
        containerColor = palette.card, titleContentColor = palette.text, textContentColor = palette.text,
    )
    DisposableEffect(nicknamePresented, avatarClearPresented, avatarUri) {
        onModal(nicknamePresented || avatarClearPresented || avatarUri != null)
        onDispose { onModal(false) }
    }
    val selectedLanguage = AppLanguage.selected()
    Column(Modifier.fillMaxSize().trackPane(onBrowse).verticalScroll(rememberScrollState())
        .padding(top = pageTitleInset, bottom = 20.dp + palette.drawerOverlap), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        PageTitle(stringResource(R.string.tab_settings), Modifier.padding(horizontal = pageTitleInset))
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.profile_title), fontSize = 13.sp, lineHeight = 17.sp, color = palette.muted)
                ProfileCard(ui) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    nicknamePresented = true
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PressFeedback(RowPressFeedback) { source, feedback, _ ->
                        TextButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            avatarClearPresented = true
                        }, enabled = !ui.avatarClearingLocally && ui.avatarStatus != "clearing",
                            interactionSource = source, modifier = Modifier.padding(end = 8.dp).heightIn(min = 48.dp).then(feedback),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.disconnect,
                                disabledContentColor = palette.disconnect.copy(alpha = 0.38f))) {
                            Text(stringResource(R.string.avatar_remove), style = AppTypography.form)
                        }
                    }
                    PressFeedback(RowPressFeedback) { source, feedback, _ ->
                        TextButton(interactionSource = source, modifier = Modifier.heightIn(min = 48.dp).then(feedback),
                            contentPadding = PaddingValues(0.dp), onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            avatarSelection = ClientSession.beginAvatarSelection(); avatarPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }) { Text(stringResource(if (ui.avatarPreviewPath == null) R.string.avatar_choose else R.string.avatar_change),
                            style = AppTypography.form) }
                    }
                }
                ui.avatarCleanupDetail?.let { Text(it, fontSize = 13.sp, color = palette.disconnect) }
                if (ui.avatarStatus in listOf("checking", "uploading", "clearing", "failed", "clear_failed", "clear_save_failed")) {
                    val status = when (ui.avatarStatus) {
                        "checking" -> R.string.avatar_checking
                        "uploading" -> R.string.avatar_uploading
                        "failed" -> R.string.avatar_failed
                        "clearing" -> R.string.avatar_clearing
                        "clear_failed" -> R.string.avatar_clear_failed
                        else -> R.string.avatar_clear_save_failed
                    }
                    Text(stringResource(status) + (if (ui.avatarStatus in listOf("failed", "clear_failed", "clear_save_failed") && ui.avatarDetail != null) ": ${ui.avatarDetail}" else ""),
                        fontSize = 13.sp, lineHeight = 17.sp, color = if (ui.avatarStatus in listOf("failed", "clear_failed", "clear_save_failed")) palette.disconnect else palette.muted)
                }
            }
            SettingSwitch(stringResource(R.string.settings_microphone), !ui.microphoneMuted, !ui.deafened) { enabled ->
                if (enabled && !ClientSession.microphonePermission) requestPermissions()
                else ClientSession.setAudio(inputMuted = !enabled)
            }
            SettingSwitch(stringResource(R.string.settings_listening), !ui.deafened) { ClientSession.setAudio(deafened = !it) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SettingSwitch(stringResource(R.string.settings_receive_agc), ui.receiveAgc, onChange = ClientSession::setReceiveAgc)
                Text(stringResource(R.string.settings_receive_agc_help), fontSize = 13.sp, lineHeight = 16.sp, color = palette.muted)
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.settings_speech_mode), fontSize = 17.sp, lineHeight = 20.sp)
                SettingsChoices(
                    listOf("automatic" to R.string.settings_speech_automatic, "push_to_talk" to R.string.settings_speech_push_to_talk),
                    title = { it.second }, selected = { it.first == ui.speech.mode },
                    classicIndicator = { SelectionCircle(it) },
                ) { (mode, _) ->
                    if (mode != ui.speech.mode) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        ClientSession.setSpeechMode(mode)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.settings_noise_suppression), fontSize = 17.sp, lineHeight = 20.sp)
                SettingsChoices(
                    listOf("dpdfnet2" to R.string.settings_noise_enhanced, "rnnoise" to R.string.settings_noise_standard, "none" to R.string.settings_noise_none),
                    title = { it.second }, selected = { it.first == ui.noiseSuppression },
                    classicIndicator = { SelectionCircle(it) },
                ) { (mode, _) ->
                    if (mode != ui.noiseSuppression) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        ClientSession.setNoiseSuppression(mode)
                    }
                }
                if (ui.audioProcessingStatus == "switching") Text(stringResource(R.string.settings_audio_switching), color = palette.muted)
                ui.audioProcessingError?.let { Text(it, fontSize = 13.sp, color = palette.disconnect,
                    modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }) }
            }
            SettingsEntry(stringResource(R.string.settings_appearance),
                stringResource((LocalAppearance.current?.theme ?: AppTheme.Classic).title),
                current = current?.equals("appearance")) { onPage("appearance") }
            SettingsEntry(stringResource(R.string.settings_language), stringResource(selectedLanguage.title),
                stringResource(R.string.accessibility_choose_language), current = current?.equals("language")) { onPage("language") }
            SettingsEntry(stringResource(R.string.members_blocked), current = current?.equals("blocked")) { onPage("blocked") }
            FileCacheSettings(ui)
            SettingsEntry(stringResource(R.string.settings_about), current = current?.equals("about")) { onPage("about") }

        }
    }
}

@Composable
private fun SelectionCircle(selected: Boolean) {
    val color = if (selected) palette.accent else palette.muted
    Canvas(Modifier.size(22.dp)) {
        drawCircle(color, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.8.dp.toPx()))
        if (selected) drawCircle(color, radius = size.minDimension / 2 - 4.dp.toPx())
    }
}

@Composable
private fun SettingSwitch(title: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val position by animateFloatAsState(if (checked) 1f else 0f, label = "switch")
    Row(Modifier.fillMaxWidth().heightIn(min = 28.dp).toggleable(checked, interactionSource = null, indication = null, enabled = enabled, role = Role.Switch) {
        haptic.performHapticFeedback(toggleHapticType(it))
        onChange(it)
    }, verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).padding(end = 8.dp), style = AppTypography.body)
        val track = if (checked) palette.fill else palette.switchOff
        if (palette.material) Switch(checked, onCheckedChange = null, enabled = enabled)
        else Canvas(Modifier.size(63.dp, 28.dp).alpha(if (enabled) 1f else 0.5f)) {
            drawRoundRect(track, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
            val inset = 2.dp.toPx()
            val width = 37.dp.toPx()
            drawRoundRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(inset + position * (size.width - width - inset * 2), inset),
                size = androidx.compose.ui.geometry.Size(width, size.height - inset * 2), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
        }
    }
}

private fun toggleHapticType(enabled: Boolean) = when {
    enabled -> HapticFeedbackType.ToggleOn
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> HapticFeedbackType.ToggleOff
    else -> HapticFeedbackType.ToggleOn
}

internal fun detailNavigationTransition(entering: Boolean): ContentTransform {
    val timing = tween<IntOffset>(350, easing = FastOutSlowInEasing)
    return if (entering) {
        (slideInHorizontally(timing) { it } togetherWith
            slideOutHorizontally(timing) { -(it * .28f).toInt() }).apply { targetContentZIndex = 1f }
    } else {
        (slideInHorizontally(timing) { -(it * .28f).toInt() } togetherWith
            slideOutHorizontally(timing) { it }).apply { targetContentZIndex = 0f }
    }
}

private val AppPalette.voiceDrawerHeaderHeight: Dp get() = if (material) 64.dp else 56.dp
private val AppPalette.drawerOverlap: Dp get() = if (material) voiceDrawerHeaderHeight else 0.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VoiceDrawer(
    ui: SessionUiState, requestPermissions: () -> Unit, expanded: Boolean, onExpandedChange: (Boolean) -> Unit,
    availableHeight: Dp, availableWidth: Dp, modifier: Modifier = Modifier,
    browser: ChannelFileBrowser? = null, split: Boolean = false,
    onFiles: () -> Unit = { ClientSession.openChannelFiles() },
    onVolumes: () -> Unit = ClientSession::openUserVolumes,
    volumeScroll: LazyListState? = null,
) {
    val density = LocalDensity.current
    val connected = ui.snapshot.status == "connected"
    val headerHeight = palette.voiceDrawerHeaderHeight
    val headerPx = with(density) { headerHeight.toPx() }
    val window = LocalWindowLayout.current
    var toolsHeight by remember { mutableIntStateOf(0) }
    val travel = with(density) {
        voiceDrawerTravel(availableHeight.toPx(), headerPx, window?.tabletDrawer == true,
            window?.compactLandscape == true, toolsHeight.toFloat())
    }
    val limit = with(density) { minOf(16.dp.toPx(), (availableHeight.toPx() - headerPx - travel).coerceAtLeast(0f)) }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val geometry = remember(availableHeight, availableWidth, headerHeight, density.density) { Any() }
    val session = remember(connected, geometry) { Any() }
    val currentSession by rememberUpdatedState(session)
    val currentExpanded by rememberUpdatedState(expanded)
    val changeExpanded by rememberUpdatedState(onExpandedChange)
    var height by remember { mutableFloatStateOf(if (connected && expanded) travel else 0f) }
    var held by remember { mutableStateOf(false) }
    var releaseVelocity by remember { mutableFloatStateOf(0f) }
    var settleRequest by remember { mutableIntStateOf(0) }
    var automaticallyClosing by remember { mutableStateOf(false) }
    val currentAutomaticClose by rememberUpdatedState(automaticallyClosing)
    var filesHeaderHeight by remember { mutableIntStateOf(0) }
    val containerOffset = with(density) { (availableHeight.toPx() - headerPx).coerceAtLeast(0f) }
    // A resized expansion anchor must not clip an automatic close or the user's next gesture.
    val maximumOffset = maxOf(travel + limit, height).coerceAtMost(containerOffset)
    var configuredSession by remember { mutableStateOf<Any?>(null) }
    var configuredGeometry by remember { mutableStateOf<Any?>(null) }
    val drawerMotion = if (palette.material) MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow,
            visibilityThreshold = with(density) { .5.dp.toPx() })
    LaunchedEffect(session, expanded, held, settleRequest, travel) {
        if (configuredSession !== session) {
            val resized = configuredGeometry !== geometry
            val initial = configuredGeometry == null
            configuredSession = session
            configuredGeometry = geometry
            held = false
            releaseVelocity = 0f
            if (initial || (resized && connected && !automaticallyClosing)) {
                automaticallyClosing = false
                height = if (connected && expanded) travel else 0f
                return@LaunchedEffect
            }
            // A connection change invalidates gestures, but keeps the visible position for closing.
            automaticallyClosing = !connected || automaticallyClosing
        }
        if (!held) {
            if (connected && expanded) automaticallyClosing = false
            height = height.coerceIn(-limit, maximumOffset)
            val target = if (connected && expanded) travel else 0f
            if (abs(target - height) <= with(density) { .5.dp.toPx() }) {
                height = target
                automaticallyClosing = false
                return@LaunchedEffect
            }
            val maxVelocity = minOf(with(density) { 1500.dp.toPx() }, maxOf(with(density) { 80.dp.toPx() }, abs(target - height) * 8f))
            AnimationState(height, initialVelocity = (-releaseVelocity).coerceIn(-maxVelocity, maxVelocity)).animateTo(target, drawerMotion) {
                if (currentSession === session && currentExpanded == expanded && !held) height = value.coerceIn(-limit, maximumOffset)
            }
            if (currentSession === session && currentExpanded == expanded && !held) {
                releaseVelocity = 0f
                automaticallyClosing = false
            }
        }
    }
    // Natural tool height can arrive while a finger is down. Freeze the
    // current drag range, then pick up the latest anchors on the next press.
    val anchors by rememberUpdatedState(travel to limit)
    val drag = Modifier.pointerInput(session) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val (travel, limit) = anchors
            // Measure through the file toolbar divider; content below it keeps its own scrolling.
            if (!connected || travel == 0f || (down.position.y >= headerPx + filesHeaderHeight)) return@awaitEachGesture
            val closingOnPress = currentAutomaticClose
            if (!closingOnPress) {
                held = true
                releaseVelocity = 0f
                settleRequest++
            }
            val tracker = VelocityTracker()
            var position = Offset.Zero
            tracker.addPosition(down.uptimeMillis, position)
            if (!closingOnPress) height = height.coerceIn(-limit, containerOffset)
            var dragTravel = if (height > travel + limit) height else travel
            var raw = voiceDrawerRawOffset(height, dragTravel, limit)
            var dragging = false
            var released = false
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    val delta = change.positionChange()
                    position += delta
                    // Accumulated deltas keep the velocity tracker independent of the moving drawer's local origin.
                    tracker.addPosition(change.uptimeMillis, position)
                    if (!dragging) {
                        if (abs(position.x) > touchSlop && abs(position.x) > abs(position.y)) break
                        if (abs(position.y) > touchSlop) {
                            if (closingOnPress) {
                                held = true
                                automaticallyClosing = false
                                dragTravel = maxOf(travel, height)
                                raw = voiceDrawerRawOffset(height, dragTravel, limit)
                            }
                            dragging = true
                            raw -= position.y
                        }
                    } else raw -= delta.y
                    if (dragging) {
                        height = voiceDrawerOffset(raw, dragTravel, limit)
                        change.consume() // Initial pass cancels a child button's press before it can click.
                    }
                    if (!change.pressed) { released = true; break }
                }
            } finally {
                if (currentSession === session && (!closingOnPress || dragging)) {
                    releaseVelocity = if (dragging && released) tracker.calculateVelocity().y else 0f
                    if (dragging && released) changeExpanded(voiceDrawerShouldExpand(height, travel, releaseVelocity))
                    held = false
                    settleRequest++ // Also settle taps/cancellations or drags returning to the same anchor.
                }
            }
        }
    }
    val label = stringResource(if (expanded && connected) R.string.voice_drawer_collapse else R.string.voice_drawer_expand)
    val state = stringResource(if (expanded && connected) R.string.voice_drawer_expanded else R.string.voice_drawer_collapsed)
    val visibleOffset = height.coerceIn(-limit, maximumOffset)
    // Also clip overscroll to the available container, so it cannot cover or capture navigation.
    Box(modifier.fillMaxWidth().height(availableHeight).clipToBounds()) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .offset { IntOffset(0, (-minOf(0f, visibleOffset)).roundToInt()) }
            .height((headerHeight + with(density) { maxOf(0f, visibleOffset).toDp() }).coerceAtMost(availableHeight))
            .then(if (palette.material) Modifier.clip(BottomSheetDefaults.ExpandedShape) else Modifier.clipToBounds())
            .background(palette.bottom).testTag("voice-drawer").then(drag)) {
            Box(Modifier.fillMaxWidth().height(headerHeight)) {
                Column {
                    Spacer(Modifier.height(headerHeight - 48.dp))
                    VoiceBar(ui, requestPermissions)
                }
                Box(Modifier.align(Alignment.TopCenter).size(48.dp)
                    .clickable(interactionSource = null, indication = RowPressFeedback, enabled = connected && travel > 0f, role = Role.Button, onClickLabel = label) { changeExpanded(!currentExpanded) }
                    .semantics { contentDescription = label; stateDescription = state }
                    .padding(top = if (palette.material) 8.dp else 5.dp), contentAlignment = Alignment.TopCenter) {
                    if (palette.material) {
                        Spacer(Modifier.size(32.dp, 4.dp).background(palette.muted.copy(alpha = if (connected) .65f else .38f), CircleShape))
                    } else {
                        Icon(UiIcons.DrawerHandle, null, Modifier.size(36.dp, 3.dp), tint = if (connected) palette.text else palette.muted)
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                if (visibleOffset > 0f) {
                    ChannelFileTools(ui, Modifier.onSizeChanged { filesHeaderHeight = it.height }, browser,
                        split, travel, onFiles, onVolumes, volumeScroll) { toolsHeight = it }
                }
            }
        }
    }
}

internal fun voiceDrawerTravel(
    availableHeight: Float, collapsedHeight: Float, tablet: Boolean = false,
    landscape: Boolean = false, tools: Float = 0f,
): Float {
    val limit = (availableHeight - collapsedHeight).coerceAtLeast(0f)
    return when {
        landscape -> limit
        tablet -> maxOf(availableHeight / 2 - collapsedHeight, tools).coerceIn(0f, limit)
        else -> (availableHeight * .7f - collapsedHeight).coerceAtLeast(0f)
    }
}

internal fun voiceDrawerShouldExpand(height: Float, travel: Float, velocity: Float): Boolean =
    travel > 0f && height.coerceIn(0f, travel) - velocity * .2f > travel / 2f

internal fun voiceDrawerOffset(raw: Float, travel: Float, limit: Float): Float {
    val clamped = raw.coerceIn(0f, travel)
    val overflow = raw - clamped
    return if (limit > 0f) clamped + overflow * .35f / (1f + abs(overflow) * .35f / limit) else clamped
}

internal fun voiceDrawerRawOffset(offset: Float, travel: Float, limit: Float): Float {
    val clamped = offset.coerceIn(0f, travel)
    val overflow = offset - clamped
    return if (limit > 0f) clamped + overflow / (.35f * (1f - minOf(.999f, abs(overflow) / limit))) else clamped
}

@Composable
private fun VoiceBar(ui: SessionUiState, requestPermissions: () -> Unit) {
    val connected = ui.snapshot.status == "connected"
    val channel = ui.snapshot.clients.firstOrNull { it.id == ui.snapshot.ownClient }?.channel
    val material = palette.material
    val quality = if (connected) ui.snapshot.networkQuality?.iconGrade.networkColor(palette) else palette.muted
    val status = when {
        connected -> stringResource(R.string.status_connected_to_channel, ui.snapshot.channels.firstOrNull { it.id == channel }?.name.orEmpty())
        ui.snapshot.status in listOf("connecting", "reconnecting") -> stringResource(R.string.status_connecting)
        else -> stringResource(R.string.status_disconnected)
    }
    Row(Modifier.fillMaxWidth().padding(end = 8.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f).height(48.dp).padding(start = if (material) 16.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (material) 12.dp else 8.dp)) {
            val wave = if (material) Modifier.size(36.dp).background(quality.copy(alpha = .12f), CircleShape).padding(9.dp).scale(1.20f)
                else Modifier.size(18.dp).scale(1.21f)
            Icon(UiIcons.Wave, null, wave, tint = quality)
            val landscape = LocalWindowLayout.current?.compactLandscape == true
            Text(status, Modifier.weight(1f), color = palette.text,
                style = AppTypography.connection, maxLines = if (landscape) 2 else 1,
                // Keep the channel name visible when the translated connection prefix fills the row.
                overflow = if (!landscape && material && connected) TextOverflow.MiddleEllipsis else TextOverflow.Ellipsis)
        }
        AudioButtons(ui, requestPermissions)
    }
}

@Composable
private fun AudioButtons(ui: SessionUiState, requestPermissions: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val connected = ui.snapshot.status == "connected"
    val ownClient = ui.snapshot.clients.firstOrNull { it.id == ui.snapshot.ownClient }
    val muted = ui.microphoneMuted || ui.deafened
    val material = palette.material
    // Compensate for padding in the 24-unit classic and 960-unit Material viewports.
    // Only scale the artwork, leaving button bounds and the Material circle unchanged.
    val micScale = when {
        material -> if (muted) 1.12f else 1.24f
        else -> if (muted) 1.23f else 1.33f
    }
    val speakerScale = when {
        material -> if (ui.deafened) 1.10f else 1.33f
        else -> if (ui.deafened) 1.18f else 1.25f
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PressFeedback(AudioPressFeedback(palette.text)) { source, feedback, _ ->
            IconButton(onClick = {
                haptic.performHapticFeedback(toggleHapticType(ui.microphoneMuted))
                if (ui.microphoneMuted && !ClientSession.microphonePermission) requestPermissions()
                else ClientSession.setAudio(inputMuted = !ui.microphoneMuted)
            }, enabled = !ui.deafened, interactionSource = source, modifier = Modifier.size(if (palette.material) 48.dp else 44.dp, 48.dp).then(feedback)) {
                Icon(if (muted) UiIcons.MicOff else UiIcons.Mic, stringResource(if (muted) R.string.voice_enable_microphone else R.string.voice_mute), Modifier.size(22.dp).scale(micScale).alpha(if (ui.deafened) 0.5f else 1f), tint = if (muted) palette.muted else if (connected && ownClient?.speaking == true) palette.green else palette.text)
            }
        }
        PressFeedback(AudioPressFeedback(palette.text)) { source, feedback, _ ->
            IconButton(onClick = {
                haptic.performHapticFeedback(toggleHapticType(ui.deafened))
                ClientSession.setAudio(deafened = !ui.deafened)
            }, interactionSource = source, modifier = Modifier.size(if (palette.material) 48.dp else 44.dp, 48.dp).then(feedback)) {
                Icon(if (ui.deafened) UiIcons.SpeakerOff else UiIcons.Speaker, stringResource(if (ui.deafened) R.string.voice_enable_listening else R.string.voice_disable_listening), Modifier.size(22.dp).scale(speakerScale), tint = if (ui.deafened) palette.muted else palette.text)
            }
        }
    }
}

@Composable
internal fun ServerEventsScreen(
    target: ServerConnectionTarget, ui: SessionUiState, active: Boolean, scroll: LazyListState = rememberLazyListState(),
    embedded: Boolean = false, onBack: () -> Unit,
) {
    val context = LocalContext.current
    val connected = target == ui.snapshot.serverConnectionTarget
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, target, active) {
        if (!active) return@LaunchedEffect
        // Recheck the session on every start, even if the UI missed a reconnect in the background.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val token = UUID.randomUUID().toString()
            try {
                ClientSession.state.map { it.snapshot.serverConnectionTarget == target }
                    .distinctUntilChanged()
                    .collect { visible ->
                        ClientSession.setChatVisible(target.serverId, target.eventsVisibility, token, visible, target.connectionId)
                    }
            } finally {
                ClientSession.setChatVisible(target.serverId, target.eventsVisibility, token, false, target.connectionId)
            }
        }
    }

    val entries = ui.serverEventLog.entries.takeIf { ui.serverEventLog.serverId == target.serverId } ?: emptyList()
    val locale = context.languageContext().resources.configuration.locales[0]
    val dateFormat = remember(locale) {
        java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.MEDIUM, locale)
    }
    Column(Modifier.fillMaxSize().background(palette.background)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .navigationBarsPadding()) {
        if (!embedded) Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).size(44.dp)) {
                Icon(UiIcons.Back, stringResource(R.string.action_back), Modifier.size(24.dp), tint = palette.text)
            }
            Text(stringResource(R.string.server_events_title),
                Modifier.align(Alignment.Center).padding(horizontal = 52.dp),
                color = palette.text, fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center)
        }
        if (!connected) {
            Text(stringResource(if (ui.snapshot.status == "reconnecting") R.string.status_reconnecting else R.string.status_disconnected),
                Modifier.fillMaxWidth().background(palette.card).padding(horizontal = 14.dp, vertical = 8.dp),
                color = palette.muted, fontSize = 12.sp, lineHeight = 14.sp)
        }
        if (entries.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.server_events_empty), color = palette.muted,
                    fontSize = 17.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = scroll, contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(entries, key = { it.id }) { entry ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(dateFormat.format(java.util.Date(entry.timestamp)), color = palette.muted,
                            fontSize = 12.sp, lineHeight = 14.sp)
                        SelectionContainer {
                            Text(entry.localizedBody(context), color = palette.text, fontSize = 17.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }
        }
    }
}

private suspend fun LazyListState.jumpToEnd(last: Int) {
    if (!canScrollForward && layoutInfo.visibleItemsInfo.lastOrNull()?.index == last &&
        !canScrollBackward) return
    scrollToItem(last)
    // A single rich text bubble can be taller than the viewport.
    if (canScrollForward) scrollBy((layoutInfo.visibleItemsInfo.lastOrNull()?.size ?: 0).toFloat() + layoutInfo.afterContentPadding)
}

@Composable
private fun JumpToLatest(count: Long, modifier: Modifier, onClick: () -> Unit) {
    val action = stringResource(R.string.chat_jump_latest)
    val label = if (count > 0) stringResource(R.string.chat_new_count, count) else null
    val material = palette.material
    val foreground = if (material) palette.onSelected else palette.text
    val background = if (material) palette.selected else palette.card
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(modifier.alpha(if (!material && pressed) .25f else 1f)
        .shadow(4.dp, CircleShape).background(background, CircleShape)
        .clickable(interactionSource = source, indication = if (material) ripple() else null,
            role = Role.Button, onClickLabel = action, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(UiIcons.ArrowDown, if (label == null) action else null, Modifier.size(20.dp), tint = foreground)
        if (label != null) Text(label, color = foreground, style = AppTypography.footnote.copy(fontWeight = FontWeight.SemiBold))
    }
}

// Retain only the reading intent. The list, keyboard, visibility token and
// editor registration belong to one composition and must never be reused.
internal class ChatReading {
    data class Anchor(val id: String, val fraction: Float)
    var anchor: Anchor? = null
    var follow = true
    var lastId: String? = null
    val positioned get() = lastId != null
    val openingDivider = mutableStateOf<String?>(null)
    // Only an editor which previously opened online may preview its saved text offline.
    var opened = false
    val actions = mutableStateOf(false)
    var selection: TextRange? = null
    var editing = false

    fun capture(list: LazyListState) {
        val info = list.layoutInfo
        if (info.viewportSize.height <= 0 || info.visibleItemsInfo.lastOrNull() == null) return
        val first = info.visibleItemsInfo.firstOrNull { it.index == list.firstVisibleItemIndex } ?: return
        val key = first.key as? String ?: return
        anchor = Anchor(key, list.firstVisibleItemScrollOffset.toFloat() / first.size.coerceAtLeast(1))
        follow = !list.canScrollForward
    }

    suspend fun restore(list: LazyListState, messages: List<ChatMessage>) {
        val saved = anchor
        if (follow && messages.last().id == lastId) {
            list.jumpToEnd(messages.lastIndex)
        } else if (saved != null) {
            val index = messages.indexOfFirst { it.id == saved.id }
            if (index < 0) return
            list.scrollToItem(index)
            val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == saved.id } ?: return
            val offset = (row.size * saved.fraction).roundToInt()
            if (offset > 0) list.scrollToItem(index, offset)
        }
    }
}

@Composable
private fun ChatPeerTitle(member: Member?, livePeer: Member?, fallback: String) {
    val context = LocalContext.current
    val peer = livePeer ?: member
    peer?.let { Avatar(it.name, livePeer?.avatarPath ?: member?.avatarPath, livePeer?.speaking == true, 30, livePeer, accessible = false) }
    val title = peer?.name ?: fallback
    val description = livePeer?.accessibilityLabel(context) ?: title
    Text(title, Modifier.clearAndSetSemantics { contentDescription = description }, fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

// Observe user input before a scrollable consumes it, without cancelling a tap or drag.
@Composable
private fun Modifier.trackPane(onTouch: () -> Unit): Modifier {
    val latest by rememberUpdatedState(onTouch)
    return pointerInput(Unit) {
        awaitEachGesture { awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial); latest() }
    }
}

@Composable
private fun PanelButton(
    hidden: Boolean, settings: Boolean, toggle: () -> Unit,
) {
    val panelState = stringResource(if (hidden) R.string.voice_drawer_collapsed else R.string.voice_drawer_expanded)
    val label = when {
        settings -> if (hidden) R.string.settings_panel_open else R.string.settings_panel_close
        hidden -> R.string.channel_panel_open
        else -> R.string.channel_panel_close
    }
    val icon = when {
        hidden -> UiIcons.LeftPanelOpen
        else -> UiIcons.LeftPanelClose
    }
    val description = stringResource(label)
    Box(Modifier.size(48.dp).semantics {
        contentDescription = description
        selected = !hidden
        stateDescription = panelState
    }
        .clickable(interactionSource = null, indication = ToolbarPressFeedback, role = Role.Button, onClick = toggle),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(24.dp),
            tint = if (palette.material || hidden) palette.text else palette.selectionMark)
    }
}

@Composable
private fun ChannelPaneHeader(
    title: String, hidden: Boolean, toggle: () -> Unit, member: Member?, livePeer: Member?, back: (() -> Unit)?,
    animateChat: Boolean = false, settings: Boolean = false, hasVoice: Boolean = true, keyboardFocus: Boolean = false,
    controls: @Composable RowScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        val showBack = back != null
        val paneLayout = LocalWindowLayout.current?.usesPaneLayout == true
        val leading = when {
            paneLayout && !showBack -> 0.dp
            !paneLayout && showBack -> 100.dp
            else -> 52.dp
        }
        // A focused conversation can still be bounded by a fold. Move the
        // voice shortcuts below the title instead of squeezing tap targets.
        val voice = !paneLayout && hidden && hasVoice
        val stacked = voice && maxWidth - leading < 280.dp
        val end = if (paneLayout) 52.dp else if (voice && !stacked) 160.dp else 0.dp
        val symmetric = maxOf(leading, end)
        val center = paneLayout || maxWidth >= symmetric * 2 + 120.dp
        Column {
            Box(Modifier.fillMaxWidth().heightIn(min = if (keyboardFocus) 48.dp else homeHeaderHeight)) {
                Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                    if (!paneLayout) PanelButton(hidden, settings, toggle)
                    val backButton: @Composable () -> Unit = {
                        Box(Modifier.size(48.dp)
                            .clickable(enabled = back != null, interactionSource = null, indication = ToolbarPressFeedback,
                                role = Role.Button) { back?.invoke() }
                            .then(if (paneLayout) Modifier else Modifier.padding(2.dp).background(palette.selected, CircleShape)), contentAlignment = Alignment.Center) {
                            Icon(UiIcons.Back, stringResource(R.string.action_back), Modifier.size(24.dp), tint = palette.text)
                        }
                    }
                    if (animateChat) {
                        AnimatedVisibility(showBack, enter = fadeIn(tween(180)) + slideInHorizontally(tween(180)) { -it / 6 },
                            exit = fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 6 }) { backButton() }
                    } else if (showBack) backButton()
                }
                val inset = Modifier.align(Alignment.Center).padding(
                    start = if (center) symmetric else leading, end = if (center) symmetric else end)
                val heading: @Composable (Member?, Member?, String, Modifier) -> Unit = { peer, live, name, modifier ->
                    if (peer != null) {
                        Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChatPeerTitle(peer, live, name)
                        }
                    } else {
                        Text(name, modifier, style = if (settings && !paneLayout) AppTypography.navigationTitle else AppTypography.headline,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (animateChat) {
                    AnimatedContent(Triple(member, livePeer, title), modifier = inset, contentAlignment = Alignment.Center,
                        contentKey = { it.first?.conversation ?: it.third }, label = "Chat title",
                        transitionSpec = {
                            val direction = if (targetState.first == null) -1 else 1
                            ((fadeIn(tween(130, delayMillis = 85)) + slideInHorizontally(tween(200)) { direction * it / 8 }) togetherWith
                                (fadeOut(tween(100)) + slideOutHorizontally(tween(130)) { -direction * it / 8 })).using(null)
                        }) { (peer, live, name) -> heading(peer, live, name, Modifier) }
                } else heading(member, livePeer, title, inset)
                Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                    if (voice && !stacked) controls()
                    if (paneLayout) PanelButton(hidden, settings, toggle)
                }
            }
            if (stacked) Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, content = controls)
        }
    }
    HorizontalDivider(color = palette.border, thickness = headerDividerThickness)
}

private data class PaneRoute(val name: String, val tool: Boolean = false, val depth: Int = 0) {
    fun directionFrom(old: PaneRoute): Int = when {
        tool != old.tool -> if (tool) 1 else -1
        name == old.name -> depth.compareTo(old.depth)
        else -> 0
    }
}

// Swap recording layers at navigation boundaries. Only the new route owns
// composition, input, read receipts and accessibility during the animation.
@Composable
private fun paneChange(route: PaneRoute): Modifier {
    val first = rememberGraphicsLayer()
    val second = rememberGraphicsLayer()
    var last by remember { mutableStateOf(route) }
    var lastLayer by remember { mutableStateOf(first) }
    val old = remember(route) { last }
    val current = remember(route) { if (lastLayer === first) second else first }
    val outgoing = if (current === first) second else first
    val direction = route.directionFrom(old)
    val progress = remember(route) { Animatable(if (route == old) 1f else 0f) }
    SideEffect {
        last = route
        lastLayer = current
    }
    LaunchedEffect(progress) {
        if (progress.value < 1f) {
            val duration = if (direction == 0) 180 else if (direction > 0) 320 else 280
            progress.animateTo(1f, tween(duration, easing = CubicBezierEasing(.2f, 0f, 0f, 1f)))
        }
    }
    val top = WindowInsets.statusBars.getTop(LocalDensity.current)
    val header = homeHeaderHeight + headerDividerThickness
    val background = palette.background
    return Modifier.clipToBounds().drawWithContent {
        current.alpha = 1f
        current.record {
            drawRect(background)
            this@drawWithContent.drawContent()
        }
        val fraction = progress.value
        if (fraction >= 1f || current.size != outgoing.size) {
            drawLayer(current)
            return@drawWithContent
        }
        val edge = (top + header.toPx()).coerceAtMost(size.height)
        // Keep the sidebar toggle fixed. Fade the old heading out before
        // revealing the new one, without changing the body's layer alpha.
        val toggleStart = (size.width - 66.dp.toPx()).coerceAtLeast(0f)
        clipRect(left = toggleStart, bottom = edge) { drawLayer(current) }
        clipRect(right = toggleStart, bottom = edge) {
            if (old.name == route.name) drawLayer(current)
            else {
                val leaving = fraction < .45f
                val fade = if (leaving) fraction / .45f else (1f - fraction) / .55f
                translate(left = 12.dp.toPx() * direction * fade * (if (leaving) -1 else 1)) {
                    drawLayer(if (leaving) outgoing else current)
                }
                drawRect(background, alpha = fade)
            }
        }
        clipRect(top = edge) {
            val width = size.width
            when {
                direction > 0 -> {
                    outgoing.alpha = 1f - .35f * fraction
                    translate(left = -.22f * width * fraction) { drawLayer(outgoing) }
                    translate(left = width * (1f - fraction)) { drawLayer(current) }
                }
                direction < 0 -> {
                    outgoing.alpha = 1f
                    translate(left = -.22f * width * (1f - fraction)) { drawLayer(current) }
                    translate(left = width * fraction) { drawLayer(outgoing) }
                }
                else -> {
                    drawLayer(current)
                    outgoing.alpha = 1f - fraction
                    drawLayer(outgoing)
                }
            }
        }
    }
}

internal class PaneChatFrame(val list: LazyListState, val history: Modifier, val privateAmount: Float)

@Composable
private fun TabletChat(
    target: ChatTarget, ui: SessionUiState, active: Boolean, permissions: () -> Unit,
    readingFor: (ChatTarget) -> ChatReading, focused: Boolean, motion: TalkMotion?, onInteraction: () -> Unit,
) {
    // Only keep the immediately preceding history. A keyed editor is always
    // disposed on selection, even when the user reverses a transition.
    var last by remember { mutableStateOf(target) }
    val from = remember(target.conversation) { last }
    val sameLevel = (from.member == null) == (target.member == null)
    val entering = target.member != null
    val progress = remember(target.conversation) {
        Animatable(if (from.conversation == target.conversation) 1f else 0f)
    }
    LaunchedEffect(progress) {
        last = target
        if (progress.value < 1f) {
            val duration = if (sameLevel) 180 else if (entering) 320 else 280
            progress.animateTo(1f, tween(duration, easing = CubicBezierEasing(.2f, 0f, 0f, 1f)))
        }
    }
    val fraction = progress.value
    val amount = if (sameLevel) { if (entering) 1f else 0f } else if (entering) fraction else 1f - fraction
    Box(Modifier.fillMaxSize().clipToBounds()) {
        val pages = if (fraction < 1f) listOf(from, target) else listOf(target)
        for (page in pages) key(page.conversation) {
            val current = page.conversation == target.conversation
            val reading = readingFor(page)
            val list = remember { LazyListState() }
            var height by remember { mutableIntStateOf(0) }
            val history = Modifier.graphicsLayer {
                translationX = size.width * if (page.member == null) -.22f * amount else 1f - amount
                alpha = when {
                    sameLevel -> if (current) fraction else 1f - fraction
                    page.member == null -> 1f - .35f * amount
                    else -> 1f
                }
            }.background(palette.background)
            if (current) {
                ChatScreen(target, ui, active, permissions, reading, showPTT = focused, talkMotion = motion, onInteraction = onInteraction,
                    pane = PaneChatFrame(list, history.onSizeChanged { height = it.height }, amount), onBack = {})
            } else {
                val range = ui.unread.ranges[page.conversation]
                val layer = if (!sameLevel && !entering) 1f else 0f
                Column(Modifier.fillMaxWidth().height(with(LocalDensity.current) { height.toDp() })
                    .zIndex(layer).clipToBounds().clearAndSetSemantics { }.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }) {
                    ChatHistory(page, ui, chatRows(ui, page), list, range?.first ?: reading.openingDivider.value,
                        range != null, true, Modifier, history) {}
                }
            }
        }
    }
}

@Composable
private fun chatRows(ui: SessionUiState, target: ChatTarget) =
    remember(ui.messages, target.conversation) { ui.messages.filter { it.conversation == target.conversation } }

@Composable
private fun ColumnScope.ChatHistory(
    target: ChatTarget, ui: SessionUiState, messages: List<ChatMessage>, listState: LazyListState, first: String?, hasRange: Boolean,
    embedded: Boolean, messageModifier: Modifier, modifier: Modifier, gestures: Modifier = Modifier,
    overlay: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val showsSenderName = target.channel != null
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().then(modifier)) {
        val bubbleWidth = (maxWidth - 28.dp - 38.dp - 46.dp).coerceIn(40.dp, 560.dp)
        if (embedded && messages.isEmpty() && !hasRange &&
            (LocalWindowLayout.current?.compactLandscape != true || maxHeight >= 32.dp)) {
            Text(stringResource(R.string.chat_no_messages), Modifier.align(Alignment.Center),
                style = AppTypography.footnote, color = palette.muted)
        }
        val dates = rememberChatDates()
        LazyColumn(Modifier.fillMaxSize().then(gestures), state = listState, contentPadding = PaddingValues(14.dp)) {
            itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
                val previous = messages.getOrNull(index - 1)
                val newDay = previous == null || dates.day(previous.timestamp) != dates.day(message.timestamp)
                val continuation = message.id != first && dates.follows(message, previous)
                val next = messages.getOrNull(index + 1)
                val last = next?.id == first || !dates.follows(next, message)
                val gap = when {
                    index == 0 -> 2.dp
                    newDay -> 16.dp
                    continuation -> 4.dp
                    else -> 12.dp
                }
                Column(Modifier.fillMaxWidth().padding(top = gap)) messageItem@{
                    if (newDay) {
                        Text(dates.heading(context, message.timestamp), Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp),
                            style = AppTypography.footnote.copy(fontWeight = FontWeight.Medium), color = palette.muted)
                    }
                    if (message.id == first) {
                        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(Modifier.weight(1f), color = palette.border)
                            Text(stringResource(R.string.chat_unread_divider), color = palette.muted,
                                style = AppTypography.footnote.copy(fontWeight = FontWeight.Medium))
                            HorizontalDivider(Modifier.weight(1f), color = palette.border)
                        }
                    }
                    if (message.poke) {
                        PokeHistory(message)
                        return@messageItem
                    }
                    val sender = ui.snapshot.onlineMember(message.senderUid)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.own) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Bottom) {
                        if (!message.own) {
                            if (!last) Spacer(Modifier.size(30.dp)) else Avatar(message.senderName, sender?.avatarPath ?: message.avatarPath, sender?.speaking == true, 30, sender, accessible = !showsSenderName)
                            Spacer(Modifier.width(8.dp))
                        }
                        Column(Modifier.widthIn(max = bubbleWidth).then(messageModifier), horizontalAlignment = if (message.own) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (showsSenderName && !message.own && !continuation) {
                                val description = sender?.accessibilityLabel(context) ?: message.senderName
                                Text(message.senderName, Modifier.clearAndSetSemantics { contentDescription = description }, fontSize = 12.sp, lineHeight = 14.sp, color = palette.muted)
                            }
                            ChatMessageBody(message, dates)
                            if (message.own && message.status == "pending") CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.dp, color = palette.muted)
                            if (message.own && message.status == "failed") Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                val error = message.error
                                Icon(UiIcons.Error, stringResource(R.string.chat_send_failed), Modifier.size(12.dp), tint = palette.disconnect)
                                Text(error?.let { context.localizedCoreError(it, "") } ?: stringResource(R.string.chat_send_failed), fontSize = 11.sp, lineHeight = 13.sp, color = palette.disconnect)
                            }
                        }
                        if (message.own) {
                            Spacer(Modifier.width(8.dp))
                            if (!last) Spacer(Modifier.size(30.dp)) else Avatar(message.senderName, sender?.avatarPath ?: message.avatarPath, sender?.speaking == true, 30, sender)
                        }
                    }
                }
            }
        }
        overlay()
    }
}

@Composable
private fun ChatBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(48.dp)
            .clickable(interactionSource = null, indication = ToolbarPressFeedback, role = Role.Button, onClick = onBack)
            .padding(2.dp).background(palette.selected, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(UiIcons.Back, stringResource(R.string.action_back), Modifier.size(24.dp), tint = palette.text)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatScreen(
    target: ChatTarget, ui: SessionUiState, active: Boolean, requestPermissions: () -> Unit = {},
    channelReading: ChatReading? = null, paneHeader: (@Composable () -> Unit)? = null,
    showPTT: Boolean = true, talkMotion: TalkMotion? = null, onInteraction: () -> Unit = {}, pane: PaneChatFrame? = null, onBack: () -> Unit,
) {
    val messages = chatRows(ui, target)
    val reading = channelReading ?: retain(target.draftServer, target.conversation) { ChatReading() }
    val token = remember(target.draftServer, target.conversation) { UUID.randomUUID().toString() }
    // A departing page can stay composed. Never reuse its token when it becomes active again.
    val draft = remember(target.draftServer, target.conversation, active) {
        target.draftServer?.let { ChatDrafts.Editor(UUID.randomUUID().toString(), it, target.conversation) }
    }
    var draftOpened by remember(draft) { mutableStateOf(false) }
    var editor by remember(target.draftServer, target.conversation, reading) {
        val saved = if (draft != null && reading.opened) ClientSession.savedChatDraft(draft) else ""
        mutableStateOf(TextFieldValue(saved, reading.selection ?: TextRange(saved.length)))
    }
    val input = editor.text
    var marks by remember(draft) { mutableStateOf(emptyList<DraftMention>()) }
    var editing by remember(draft) { mutableStateOf(false) }
    DisposableEffect(draft) {
        onDispose {
            draftOpened = false
            if (draft != null) ClientSession.closeChatDraft(draft.token)
        }
    }
    val listState = pane?.list ?: remember(reading) { LazyListState() }
    val showsSenderName = target.channel != null
    val livePeer = target.conversation.takeIf { it.startsWith("client:") }
        ?.let { ui.snapshot.onlineMember(it.removePrefix("client:")) }
        ?.takeUnless { it.id == ui.snapshot.ownClient }
    val available = ui.snapshot.status == "connected" &&
        (target.draftServer == null || target.draftServer == ui.snapshot.serverConnectionTarget) && when {
        target.channel != null -> ui.snapshot.currentChannelConversation == target.conversation
        else -> livePeer != null
    }
    if (draft != null && active && available && !draftOpened && draft.server == ui.snapshot.serverConnectionTarget) {
        // The peer can leave before registration. Keep the same page eligible to retry when they return.
        SideEffect {
            ClientSession.openChatDraft(draft)?.let { saved ->
                editor = TextFieldValue(saved, reading.selection ?: TextRange(saved.length))
                marks = ClientSession.chatMentions(draft.token)
                reading.opened = true
                draftOpened = true
            }
        }
    }
    val valid = active && available && (draft == null || draftOpened) && input.trim().isNotEmpty() && input.toByteArray().size <= 8192
    val unread = ui.unread.takeIf { it.serverId == ui.snapshot.serverId }
    val count = unread?.count(target.conversation) ?: 0L
    val range = unread?.ranges?.get(target.conversation)
    // An opening batch can fit entirely and clear before the user sees its boundary.
    var openingDivider by reading.openingDivider
    val first = range?.first ?: openingDivider
    LaunchedEffect(range?.first) {
        if (range != null && range.first != openingDivider) openingDivider = null
    }
    val ready = range == null || messages.asReversed().any { it.id == range.last }
    val positioned = reading.positioned
    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(token) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    val keyboard = rememberChatKeyboard(active)
    var expanded by reading.actions
    val blockedPeer = !showsSenderName && ui.isBlocked(target.conversation.removePrefix("client:"))
    val landscape = LocalWindowLayout.current?.compactLandscape == true
    val typing = landscape && WindowInsets.isImeVisible
    // Below the two-pane threshold even a header and an editor may not
    // fit above the IME. Keep Back and the recipient beside the field.
    val inlineHeader = typing && pane == null && paneHeader == null && !blockedPeer
    LaunchedEffect(blockedPeer) { if (blockedPeer) expanded = false }
    var poke by retain(target.conversation, ui.snapshot.serverConnectionTarget) { mutableStateOf<MemberTarget?>(null) }
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val restoreFocus = remember(reading) { reading.editing }
    LaunchedEffect(restoreFocus, draftOpened, resumed, active, blockedPeer) {
        if (restoreFocus && draftOpened && resumed && active && !blockedPeer && reading.editing) {
            requester.requestFocus()
        }
    }
    SideEffect { keyboard.dismissChatActions = { expanded = false } }
    BackHandler(enabled = active && expanded && poke == null) { expanded = false }
    poke?.let { PokeDialog(it, ui) { sent ->
        poke = null
        if (sent) expanded = false
    } }
    val latest = messages.lastOrNull()
    val connection = ui.snapshot.serverConnectionTarget
    val visible = active && resumed && LocalWindowInfo.current.isWindowFocused && poke == null &&
        connection != null && (target.draftServer == null || target.draftServer == connection) &&
        (available || target.channel == null)
    val options = if (active && available && editing && draft != null && draftOpened && target.channel != null) {
        mentionOptions(editor, marks, ui, target.channel)
    } else null
    val picker = updateTransition(options, label = "mention candidates")
    val covered = options != null || picker.currentState != null
    val atEnd = !listState.canScrollForward
    val scope = rememberCoroutineScope()
    val ids = unread?.mentionIds?.get(target.conversation).orEmpty()
    suspend fun jumpMention(id: String) {
        val index = messages.indexOfFirst { it.id == id }
        if (!visible || index < 0) return
        listState.scrollToItem(index)
        reading.capture(listState)
        if (picker.targetState == null && listState.layoutInfo.visibleItemsInfo.any { it.key == id }) {
            ClientSession.readMention(connection, target.conversation, token, id)
        }
    }
    val pending by Mentions.jump.collectAsStateWithLifecycle()
    LaunchedEffect(pending, visible, positioned, ready, latest?.id, covered) {
        if (covered) return@LaunchedEffect
        val route = pending ?: return@LaunchedEffect
        if (visible && positioned && ready && route.connection == connection &&
            route.conversation == target.conversation && messages.any { it.id == route.id }) {
            jumpMention(route.id)
            Mentions.jump.compareAndSet(route, null)
        }
    }
    val viewport by remember(listState) { derivedStateOf { listState.layoutInfo.viewportSize } }
    var measured by remember(reading) { mutableStateOf<androidx.compose.ui.unit.IntSize?>(null) }
    var laidOutId by remember(reading) { mutableStateOf<String?>(null) }
    val settled = !listState.isScrollInProgress && !keyboard.controlling && !keyboard.touching
    LaunchedEffect(listState, reading) {
        snapshotFlow { listState.layoutInfo }.collect { info ->
            // Never replace the last good anchor with the first measurement of a new size.
            if (measured == info.viewportSize && laidOutId != null &&
                laidOutId == reading.lastId && info.totalItemsCount > 0 &&
                (listState.isScrollInProgress || keyboard.touching)) reading.capture(listState)
        }
    }
    LaunchedEffect(latest, ready, visible, viewport, settled, range) {
        if (!visible || !ready || latest == null || viewport.height <= 0 || viewport.width <= 0) return@LaunchedEffect
        if (!settled) return@LaunchedEffect
        val inserted = latest.id != reading.lastId
        val resized = measured != viewport
        val wasFollowing = reading.follow
        // Re-entering after following the tail is a fresh opening for
        // unread messages received while the pane was absent.
        val returningToUnread = measured == null && wasFollowing && range != null
        if (!reading.positioned || returningToUnread) {
            openingDivider = range?.first
            val start = messages.indexOfFirst { it.id == first }
            if (start >= 0) listState.scrollToItem(start) else listState.jumpToEnd(messages.lastIndex)
        } else if (inserted && latest.own) {
            openingDivider = null
            listState.jumpToEnd(messages.lastIndex)
        } else if (wasFollowing && count == 0L && (resized || inserted || !atEnd)) {
            listState.jumpToEnd(messages.lastIndex)
        } else if (resized) {
            reading.restore(listState, messages)
        }
        if (viewport != listState.layoutInfo.viewportSize) return@LaunchedEffect
        reading.lastId = latest.id
        measured = viewport
        laidOutId = latest.id
        reading.capture(listState)
    }
    DisposableEffect(visible, connection, token) {
        onDispose {
            if (visible) ClientSession.setChatVisible(
                connection.serverId, target.conversation, token, false, connection.connectionId)
        }
    }
    // Invalidate the old viewport immediately, but send just one update per unread batch
    // while a drag or IME animation produces successive unplaced frames.
    var reported by remember(visible, connection, token) { mutableStateOf<Pair<Boolean, String?>?>(null) }
    val placed = measured == viewport && latest != null && laidOutId == latest.id
    LaunchedEffect(visible, connection, token, placed, ready, range, atEnd, settled, latest, viewport, covered) {
        if (!visible) return@LaunchedEffect
        fun report(end: Boolean) {
            val next = end to range?.last
            if (reported == next) return
            reported = next
            ClientSession.setChatVisible(connection.serverId, target.conversation,
                token, true, connection.connectionId, end, range?.last)
        }
        // Occlusion affects read acknowledgement only, never the list anchor.
        if (covered || !ready || !placed || !atEnd || !settled || viewport.height <= 0) {
            report(false)
            return@LaunchedEffect
        }
        // A restored LazyListState may claim it is at the end before its first real layout.
        repeat(2) { withFrameNanos { } }
        val info = listState.layoutInfo
        val row = info.visibleItemsInfo.lastOrNull()
        val end = info.viewportSize == viewport && viewport.width > 0 && !listState.canScrollForward &&
            !listState.isScrollInProgress && row != null && row.size > 0 && row.key == latest.id &&
            row.offset + row.size <= info.viewportEndOffset && row.offset + row.size > info.viewportStartOffset
        if (end) reading.capture(listState)
        report(end)
    }
    Column(Modifier.fillMaxSize().then(if (pane == null) Modifier.background(palette.background) else Modifier)
        .pointerInput(paneHeader != null || pane != null) {
            if (paneHeader != null || pane != null) awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                onInteraction()
            }
        }
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .imePadding()) {
        if (paneHeader != null) paneHeader() else if (pane == null && !inlineHeader) Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp)) {
            ChatBackButton(onBack, Modifier.align(Alignment.CenterStart))
            Row(Modifier.align(Alignment.Center).padding(horizontal = 52.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChatPeerTitle(target.member, livePeer, target.title)
            }
        }
        ChatHistory(target, ui, messages, listState, first, range != null, paneHeader != null || pane != null,
            keyboard.message, pane?.history ?: Modifier, if (active) keyboard.historyModifier() else Modifier) {
            if (positioned && !atEnd && !covered) {
                Column(Modifier.align(if (ids.isEmpty()) Alignment.BottomCenter else Alignment.BottomEnd).padding(12.dp),
                    horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (ids.isNotEmpty()) {
                        val label = stringResource(R.string.mention_next)
                        Box(Modifier.clip(CircleShape).background(palette.fill)
                            .clickable(interactionSource = null, indication = if (palette.material) ripple() else ToolbarPressFeedback,
                                role = Role.Button, onClickLabel = label) { scope.launch { jumpMention(ids.first()) } }
                            .heightIn(min = 48.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text("@ " + ids.size, color = palette.onFill, style = AppTypography.footnote.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }
                    JumpToLatest(count, Modifier) {
                        if (active && messages.isNotEmpty()) scope.launch {
                            listState.jumpToEnd(messages.lastIndex)
                            reading.capture(listState)
                        }
                    }
                }
            }
            if (draft != null && target.channel != null) {
                Box(Modifier.align(Alignment.BottomCenter)) {
                    MentionPicker(editor, picker) { next, mark ->
                        if (ClientSession.editChatDraft(draft.token, next.text, mark)) {
                            onInteraction()
                            editor = next
                            marks = ClientSession.chatMentions(draft.token)
                            reading.selection = next.selection
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = palette.border, thickness = .5.dp)
        if (!typing && (showPTT || talkMotion != null)) {
            PushToTalkBar(ui, requestPermissions, active = active, motion = talkMotion,
                showTarget = paneHeader == null && pane == null && !palette.material)
        }
        // Extend the composer surface behind the gesture handle, keeping its content above it.
        Column(Modifier.fillMaxWidth().background(palette.bottom).navigationBarsPadding()) {
            val compact = !showsSenderName && !palette.material && !blockedPeer
            val actionsProgress by animateFloatAsState(
                if (expanded && !showsSenderName && !blockedPeer) 1f else 0f,
                tween(250, easing = CubicBezierEasing(.42f, 0f, .58f, 1f)), label = "chat actions"
            )
            val amount = if (blockedPeer) 0f else pane?.privateAmount ?: if (showsSenderName) 0f else 1f
            val start = if (palette.material) 10.dp else 10.dp * (1f - amount)
            val vertical = when {
                typing && pane != null -> 0.dp
                typing -> 4.dp
                compact -> 5.dp
                else -> 10.dp
            }
            val composer = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 760.dp).fillMaxWidth().padding(start = start,
                end = if (compact) 8.dp else 10.dp).padding(vertical = vertical)
            if (blockedPeer) {
                Text(stringResource(R.string.error_member_blocked), composer.heightIn(min = 38.dp).wrapContentHeight(), color = palette.muted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            } else Row(composer, verticalAlignment = Alignment.Bottom) {
                val material = palette.material
                val sendSize = if (material || compact || typing) 48.dp else 38.dp
                if (inlineHeader) {
                    Row(Modifier.align(Alignment.CenterVertically).widthIn(max = 200.dp).padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChatBackButton(onBack)
                        ChatPeerTitle(target.member, livePeer, target.title)
                    }
                }
                if (!showsSenderName || amount > 0f) {
                    val motion = if (pane == null) Modifier else Modifier.layout { measurable, constraints ->
                        val button = measurable.measure(constraints)
                        val slot = button.width + if (material) 10.dp.roundToPx() else 0
                        layout((slot * amount).roundToInt(), button.height) { button.placeRelative(0, 0) }
                    }.clipToBounds().alpha(amount).scale(.75f + .25f * amount)
                    Box(motion.size(48.dp)
                        .then(if (showsSenderName) Modifier.clearAndSetSemantics {} else Modifier)
                        .clickable(enabled = !showsSenderName, interactionSource = null, indication = ToolbarPressFeedback,
                            role = Role.Button) { focus.clearFocus(); expanded = !expanded }, contentAlignment = Alignment.Center) {
                        Icon(UiIcons.Plus, stringResource(if (expanded) R.string.action_close else R.string.chat_actions),
                            Modifier.size(24.dp).rotate(45f * actionsProgress), tint = palette.text)
                    }
                }
                if (pane == null && !showsSenderName && material) Spacer(Modifier.width(10.dp))
                BasicTextField(editor, { changed ->
                    val value = changed.deleteMention(editor, marks)
                    if (active && (draft == null || draftOpened) && (value.text == input || draft == null || ClientSession.editChatDraft(draft.token, value.text))) {
                        onInteraction()
                        editor = value
                        if (draft != null) marks = ClientSession.chatMentions(draft.token)
                        reading.selection = value.selection
                    }
                }, Modifier.weight(1f).padding(vertical = if (compact) 7.dp else 0.dp)
                    .focusRequester(requester).onFocusChanged {
                        if (it.isFocused || (keyboard.focused && resumed)) reading.editing = it.isFocused
                        editing = it.isFocused
                        keyboard.focused = it.isFocused
                        if (it.isFocused) expanded = false
                    }.heightIn(min = if (material) sendSize else 34.dp).clip(palette.inputShape).background(palette.input)
                    .then(if (input.toByteArray().size > 8192) Modifier.border(1.dp, palette.disconnect, palette.inputShape) else Modifier)
                    // In a short viewport include the insets in the field constraints,
                    // so the scrollable text ends above the keyboard.
                    .then(if (material && !landscape) Modifier else Modifier.padding(horizontal = if (material) 14.dp else 7.dp, vertical = 6.dp)),
                    textStyle = androidx.compose.ui.text.TextStyle(color = palette.text, fontSize = 17.sp, lineHeight = 20.sp), cursorBrush = SolidColor(palette.accent),
                    maxLines = if (landscape) 2 else 6, visualTransformation = mentionStyle(marks),
                    decorationBox = { field -> Box(
                        modifier = if (material && !landscape) Modifier.padding(horizontal = 14.dp, vertical = 6.dp) else Modifier,
                        contentAlignment = if (material) Alignment.CenterStart else Alignment.TopStart,
                    ) {
                        if (input.isEmpty()) Text(stringResource(R.string.chat_input_placeholder),
                            modifier = Modifier.matchParentSize().wrapContentHeight(unbounded = true),
                            color = palette.placeholder, fontSize = 17.sp, lineHeight = 20.sp, maxLines = 1)
                        field()
                    } })
                Spacer(Modifier.width(10.dp))
                PressFeedback(ToolbarPressFeedback) { source, feedback, _ ->
                    IconButton(interactionSource = source, enabled = valid, onClick = {
                        if (draft != null && ClientSession.sendChatDraft(draft)) {
                            editor = TextFieldValue()
                            marks = emptyList()
                            reading.selection = null
                        }
                    }, modifier = Modifier.size(sendSize)
                        .then(if (material && valid) Modifier.background(palette.fill, CircleShape) else Modifier).then(feedback)) {
                        // The right-pointing Rounded glyph carries more visual weight on its left.
                        Icon(
                            UiIcons.Send, stringResource(R.string.action_send),
                            Modifier.size(22.dp).then(if (material) Modifier.absoluteOffset(x = 1.5.dp) else Modifier),
                            tint = if (valid) { if (material) palette.onFill else palette.text } else palette.muted,
                        )
                    }
                }
            }
            if (actionsProgress > 0f && !showsSenderName && !blockedPeer) {
                // Lay out the full row against the composer, clipping only at the bottom.
                Row(Modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
                    val row = measurable.measure(constraints)
                    layout(row.width, (row.height * actionsProgress).roundToInt()) { row.placeRelative(0, 0) }
                }.padding(vertical = 20.dp)) {
                    val enabled = livePeer?.volumeToken != null && available
                    Column(Modifier.fillMaxWidth(.25f).alpha(if (enabled) 1f else .45f)
                        .clickable(enabled = expanded && enabled, interactionSource = null, indication = ToolbarPressFeedback,
                            role = Role.Button) {
                            val connection = ui.snapshot.serverConnectionTarget
                            if (connection != null && livePeer != null) poke = MemberTarget(connection, livePeer)
                        }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(Modifier.size(56.dp).background(palette.card, RoundedCornerShape(if (palette.material) 22.dp else 16.dp)),
                            contentAlignment = Alignment.Center) {
                            Icon(UiIcons.Poke, null, Modifier.size(28.dp), tint = palette.text)
                        }
                        Text(stringResource(R.string.poke), color = palette.text, fontSize = 12.sp, lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
internal fun RowScope.NavigationItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, unread: Int, onClick: () -> Unit) {
    if (palette.material) {
        PressFeedback(ToolbarPressFeedback) { source, feedback, _ ->
            NavigationBarItem(
                modifier = Modifier.padding(top = materialTabTopPadding).heightIn(min = materialTabHeight).then(feedback),
                interactionSource = source, selected = selected, onClick = onClick,
                label = { MaterialTabLabel(label) },
                icon = {
                    BadgedBox(badge = { if (unread > 0) UnreadBadge(unread) }) {
                        Icon(icon, null, Modifier.size(24.dp))
                    }
                },
            )
        }
        return
    }
    val color = if (selected) palette.accent else palette.muted
    Column(Modifier.weight(1f).heightIn(min = if (LocalWindowLayout.current?.compactLandscape == true) 48.dp else 44.dp).selectable(selected, interactionSource = null, indication = ToolbarPressFeedback, role = Role.Tab, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box {
            Icon(icon, null, Modifier.size(22.dp), tint = color)
            UnreadBadge(unread, Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-7).dp))
        }
        Text(label, style = AppTypography.tab, color = color)
    }
}

@Composable
private fun MaterialTabLabel(label: String) {
    // NavigationBarItem centers the whole icon/label stack. Preserve its native
    // baseline and descent, including fallback fonts taller than the nominal line.
    val slot = rememberTextMeasurer().measure(label, style = LocalTextStyle.current, maxLines = 1)
    val padding = with(LocalDensity.current) {
        Modifier.paddingFromBaseline(
            top = slot.firstBaseline.toDp(),
            bottom = (slot.size.height - slot.lastBaseline).toDp(),
        )
    }
    Text(label, padding, style = AppTypography.tab)
}

@Composable
internal fun Avatar(name: String, path: String?, speaking: Boolean, size: Int, member: Member? = null, accessible: Boolean = true) {
    val description = member?.accessibilityLabel(LocalContext.current) ?: name
    val away = member?.away == true
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .clearAndSetSemantics { if (accessible) contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().then(if (away) Modifier.drawWithCache {
            val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
            onDrawWithContent {
                drawContext.canvas.saveLayer(Rect(Offset.Zero, this.size), paint)
                drawContent()
                drawContext.canvas.restore()
                drawRect(Color.Black.copy(alpha = .75f))
            }
        } else Modifier).background(palette.fill), contentAlignment = Alignment.Center) {
            if (member?.statusIcon == null) Text(name.take(2).uppercase(), color = palette.onFill, fontWeight = FontWeight.Bold,
                fontSize = with(LocalDensity.current) { (size * .36).dp.toSp() },
                lineHeight = with(LocalDensity.current) { (size * .36).dp.toSp() })
            LocalImage(path, Modifier.fillMaxSize())
        }
        member?.statusIcon?.let { icon ->
            Icon(when (icon) { "afk" -> UiIcons.Afk; "speaker-off" -> UiIcons.SpeakerOff; else -> UiIcons.MicOff }, null,
                Modifier.size((if (size <= 24) 14 else if (size <= 30) 18 else 20).dp)
                    .then(if (!palette.original && !away && path != null) Modifier.background(Color.Black.copy(alpha = .58f), CircleShape) else Modifier),
                tint = if (away) palette.badge else if (path == null && palette.material) palette.onFill else Color(0xFFF2F3F5))
        }
        if (speaking) Box(Modifier.matchParentSize().border(3.dp, palette.green, CircleShape))
    }
}

@Composable
internal fun ChannelIcon(channel: Channel, size: Int = 21, tint: Color = palette.text) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (channel.password) UiIcons.Lock else UiIcons.Number, null, Modifier.fillMaxSize(), tint = tint)
        LocalImage(channel.iconPath, Modifier.fillMaxSize())
    }
}

@Composable
private fun GroupIconView(icon: GroupIcon) {
    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        val label = when (icon.iconId) { 100L -> "C"; 300L -> "S"; else -> null }
        if (label != null && icon.iconPath == null) {
            Icon(UiIcons.Person, icon.name, Modifier.size(17.dp), tint = palette.muted)
            Text(label, Modifier.align(Alignment.BottomEnd), fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Black, color = palette.disconnect)
        }
        LocalImage(icon.iconPath, Modifier.fillMaxSize())
    }
}

@Composable
private fun BadgeView(badge: Badge) {
    LocalImage(badge.iconPath, Modifier.size(18.dp), badge.name)
}

@Composable
private fun LocalImage(path: String?, modifier: Modifier, description: String? = null, revision: Long = 0) {
    if (path == null) return
    val bitmap by produceState<ImageBitmap?>(null, path, revision) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(path)?.asImageBitmap().also {
                if (it == null) runCatching { File(path).delete() }
            }
        }
    }
    bitmap?.let { Image(it, description, modifier, contentScale = ContentScale.Crop) }
}

@Composable
private fun UnreadBadge(count: Int, modifier: Modifier = Modifier, mentioned: Boolean = false) {
    if (count <= 0) return
    Box(
        modifier.defaultMinSize(minWidth = 18.dp, minHeight = 18.dp).clip(CircleShape).background(palette.badge)
            .padding(horizontal = if (mentioned || count > 9) 5.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text((if (mentioned) "@ " else "") + (if (count > 99) "99+" else count.toString()), color = if (palette.original) palette.text else Color.White, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
    }
}

internal fun channelSpacer(channel: Channel): String? {
    if (!channel.permanent || channel.parent != 0L || !channel.name.startsWith('[')) return null
    val end = channel.name.indexOf(']')
    if (end < 0) return null
    val marker = channel.name.substring(1, end).lowercase()
    if (!marker.startsWith("spacer") && !marker.startsWith("cspacer") &&
        !marker.startsWith("lspacer") && !marker.startsWith("rspacer") && !marker.startsWith("*spacer")) return null
    return channel.name.substring(end + 1)
}

internal fun channelSpacerDisplayText(channel: Channel, text: String): String =
    if (channel.name.startsWith("[*") && text.isNotEmpty()) text.repeat((48 / text.length).coerceAtLeast(1)) else text

@Composable
private fun ReportForm(target: MemberTarget, ui: SessionUiState, close: () -> Unit) {
    var reason by retain(target) { mutableStateOf("") }
    val request = retain(target) { UUID.randomUUID().toString() }
    var submitted by retain(target) { mutableStateOf(false) }
    var failed by retain(target) { mutableStateOf(false) }
    val result = ui.reportResult?.takeIf { it.request == request }
    val waiting = submitted && result == null
    val matches = target.matches(ui.snapshot)
    LaunchedEffect(matches) { if (!matches && !submitted) close() }
    AppSheet(waiting, close) { dismiss ->
        AppForm(R.string.member_report, dismiss, waiting, if (result == null) R.string.action_cancel else R.string.action_close) {
            AppFormSection {
                AppFormText(target.member.name, bold = true)
                AppFormDivider()
                AppFormText(stringResource(R.string.report_admin), muted = true)
                AppFormDivider()
                if (result != null) {
                    AppFormText(stringResource(when (result.status) {
                        "sent" -> R.string.report_sent
                        "permission" -> R.string.report_denied
                        "timeout", "unconfirmed" -> R.string.report_timeout
                        "changed" -> R.string.error_user_connection_changed
                        "send", "busy" -> R.string.error_operation_submit
                        else -> R.string.report_failed
                    }))
                    if (result.status == "rejected") result.detail?.let {
                        AppFormText(if (it == "DatabaseDuplicateEntry") stringResource(R.string.report_duplicate) else it, muted = true)
                    }
                } else {
                    AppFormText(stringResource(R.string.report_reason))
                    AppFormDivider()
                    AppFormField(reason, { reason = it }, R.string.report_reason, !waiting, multiline = true,
                        showPlaceholder = false)
                }
            }
            if (result == null) {
                AppFormAction(stringResource(R.string.action_send),
                    matches && reason.isNotBlank() && '\u0000' !in reason && reason.toByteArray().size <= 8192, waiting,
                    if (failed) stringResource(R.string.error_operation_submit) else null) {
                    if (!submitted) {
                        submitted = ClientSession.report(target, request, reason)
                        failed = !submitted
                    }
                }
            }
        }
    }
}

// Override both native minimums while allowing taller labels and room for unread badges.
private val materialTabHeight = 58.dp
private val materialTabTopPadding: Dp
    @Composable get() = if (LocalWindowLayout.current?.compactLandscape == true) 0.dp else 8.dp

private val homeHeaderHeight: Dp
    @Composable get() = if (LocalWindowLayout.current?.compactLandscape == true) 52.dp else 64.dp

@Composable
private fun HomeBottomBar(
    modifier: Modifier, inlineTalk: Boolean, talk: @Composable () -> Unit, tabs: @Composable RowScope.() -> Unit,
) {
    if (inlineTalk) {
        // The single-pane fallback has room beside the tabs, but little height above them.
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { talk() }
            Box(Modifier.weight(1f)) { AppNavigationBar(tabs) }
        }
    } else {
        Column(modifier) {
            talk()
            AppNavigationBar(tabs)
        }
    }
}

@Composable
private fun AppNavigationBar(items: @Composable RowScope.() -> Unit) {
    if (palette.material) {
        NavigationBar(
            modifier = Modifier.heightIn(min = materialTabHeight + materialTabTopPadding),
            windowInsets = WindowInsets(0), containerColor = palette.bottom, content = items,
        )
    } else {
        // Classic leaves about 4.5 dp less space below its glyphs than the native Material tabs.
        val padding = if (LocalWindowLayout.current?.compactLandscape == true) Modifier.padding(vertical = 4.dp)
        else Modifier.padding(top = 10.dp, bottom = 4.5.dp)
        Row(padding, content = items)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerAppBar(
    ui: SessionUiState, onCreateChannel: (() -> Unit)?, onServerEvents: (ServerConnectionTarget) -> Unit,
) {
    val target = ui.snapshot.serverConnectionTarget
    val name = ui.snapshot.server ?: "MobileSpeak"
    val action = stringResource(R.string.server_events_open, name)
    TopAppBar(
        expandedHeight = if (LocalWindowLayout.current?.compactLandscape == true) homeHeaderHeight else TopAppBarDefaults.TopAppBarExpandedHeight,
        // Match the classic header's total height without drawing its divider.
        modifier = Modifier.padding(bottom = headerDividerThickness),
        windowInsets = WindowInsets(0),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background),
        title = {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .then(if (target != null) Modifier.clickable(interactionSource = null, indication = RowPressFeedback,
                    role = Role.Button, onClickLabel = action) {
                    onServerEvents(target)
                } else Modifier), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    target != null -> Icon(UiIcons.ServerEvents, null, Modifier.size(28.dp), tint = palette.accent)
                    ui.snapshot.server != null -> Avatar(name, null, false, 34, accessible = false)
                    else -> Image(painterResource(R.mipmap.ic_launcher), null, Modifier.size(34.dp).clip(MaterialTheme.shapes.small))
                }
                Text(name, style = AppTypography.server,
                    overflow = TextOverflow.Ellipsis, maxLines = 1)
            }
        },
        actions = {
            if (onCreateChannel != null) {
                IconButton(onClick = onCreateChannel) {
                    Icon(UiIcons.Plus, stringResource(R.string.channel_create_title), Modifier.size(22.dp), tint = palette.accent)
                }
            }
            if (ui.snapshot.status != "disconnected") {
                PressFeedback(RowPressFeedback) { source, feedback, _ ->
                    IconButton(onClick = ClientSession::disconnect, interactionSource = source, modifier = feedback) {
                        Image(painterResource(R.drawable.ic_off), stringResource(R.string.action_disconnect), Modifier.size(34.dp))
                    }
                }
            }
        },
    )
}
