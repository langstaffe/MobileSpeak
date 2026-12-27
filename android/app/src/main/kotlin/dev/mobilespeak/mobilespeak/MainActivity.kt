package dev.mobilespeak.mobilespeak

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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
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
        openAbout = savedInstanceState == null && intent.getBooleanExtra("show_about", false)
        AppUpdates.initialize(applicationContext)
        ClientSession.initialize(applicationContext)
        Pokes.fromIntent(intent)
        ClientSession.refreshLanguage()
        AppUpdates.refreshLanguage()
        ClientSession.setMicrophonePermission(
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
        setContent {
            MobileSpeakTheme {
                Surface(Modifier.fillMaxSize(), color = palette.background, contentColor = palette.text) {
                    MobileSpeakApp({ requestVoicePermissions() }, openAbout, requestPushToTalkPermission = { requestVoicePermissions(false) }) { openAbout = false; intent.removeExtra("show_about") }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ClientSession.setAppActive(true)
    }

    override fun onStop() {
        ClientSession.setAppActive(false)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        AppUpdates.onForeground()
        val granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        ClientSession.setMicrophonePermission(granted, enableMicrophone = false)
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

private data class PageTarget(
    val chat: ChatTarget?,
    val settings: String?,
    val serverEvents: ServerConnectionTarget?,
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
    val draftEditor = draftServer?.let { ChatDrafts.Editor(UUID.randomUUID().toString(), it, conversation) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MobileSpeakApp(requestPermissions: () -> Unit, openAbout: Boolean = false, requestPushToTalkPermission: () -> Unit = requestPermissions, consumedAbout: () -> Unit = {}) {
    val ui by ClientSession.state.collectAsStateWithLifecycle()
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    var drawerExpanded by rememberSaveable { mutableStateOf(false) }
    val connected = ui.snapshot.status == "connected"
    val drawerHaptic = LocalHapticFeedback.current
    val setDrawerExpanded: (Boolean) -> Unit = { expanded ->
        if (connected && expanded != drawerExpanded) {
            drawerHaptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
            drawerExpanded = expanded
        }
    }
    var editingBookmark by remember { mutableStateOf<Bookmark?>(null) }
    var showNewBookmark by remember { mutableStateOf(false) }
    var deletingBookmark by remember { mutableStateOf<Bookmark?>(null) }
    var selectedChannel by remember(ui.snapshot.serverConnectionTarget) { mutableStateOf<Channel?>(null) }
    val channelSheet = if (selectedChannel != null) rememberSheetMotion() else null
    var channelChatSource by remember(ui.snapshot.serverConnectionTarget) { mutableStateOf<ChannelChatSource?>(null) }
    var pageOrigin by remember { mutableStateOf(IntOffset.Zero) }
    val homeView = LocalView.current
    val activityWindow = LocalActivity.current?.window
    val channelOverlay = selectedChannel != null || channelChatSource != null
    if (activityWindow != null && channelOverlay) {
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
    var chat by androidx.compose.runtime.saveable.rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.listSaver<ChatTarget?, String>(
            save = { target -> target?.let {
                val saved = listOf(it.conversation, it.title)
                it.draftServer?.let { server -> saved + listOf(server.serverId, server.connectionId) } ?: saved
            } ?: emptyList() },
            restore = { saved -> saved.firstOrNull()?.takeIf { it.startsWith("client:") || it.startsWith("channel:") }?.let { conversation ->
                val server = if (saved.size == 4) ServerConnectionTarget(saved[2], saved[3]) else null
                ChatTarget(conversation, saved[1],
                    channel = ui.snapshot.channels.firstOrNull { it.conversation == conversation },
                    member = ui.snapshot.clients.firstOrNull { it.conversation == conversation },
                    draftServer = server)
            } },
        ),
    ) { mutableStateOf<ChatTarget?>(null) }

    var settingsPage by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsModal by remember { mutableStateOf(false) }
    var serverEvents by rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.listSaver<ServerConnectionTarget?, String>(
            save = { it?.let { listOf(it.serverId, it.connectionId) } ?: emptyList() },
            restore = { if (it.size == 2) ServerConnectionTarget(it[0], it[1]) else null },
        ),
    ) { mutableStateOf<ServerConnectionTarget?>(null) }
    val page = PageTarget(chat, settingsPage, serverEvents)
    val navigation = updateTransition(page, label = "Page navigation")
    val homeState = rememberSaveableStateHolder()
    // Track connection changes even while home is removed for chat or settings details.
    val connectionKey = rememberSaveable(ui.snapshot.status == "connected", ui.snapshot.serverId) { UUID.randomUUID().toString() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val closeChat = {
        if (chat != null) {
            chat?.draftEditor?.let { ClientSession.closeChatDraft(it.token) }
            focusManager.clearFocus()
            keyboard?.hide()
            channelChatSource = null
            chat = null
        }
    }
    fun openPrivateChat(member: Member, connection: ServerConnectionTarget? = null): Boolean {
        if (chat != null || settingsPage != null || serverEvents != null || navigation.isRunning) return false
        val snapshot = ClientSession.state.value.snapshot
        if (connection != null && snapshot.serverConnectionTarget != connection) return false
        val peer = snapshot.privateChatPeer(member) ?: return false
        val conversation = peer.conversation ?: return false
        chat = ChatTarget(conversation, peer.name, member = peer, draftServer = snapshot.serverConnectionTarget)
        return true
    }

    LaunchedEffect(openAbout) {
        if (openAbout) { closeChat(); serverEvents = null; tab = 2; settingsPage = "about"; consumedAbout() }
    }

    LaunchedEffect(tab) { ClientSession.cancelPushToTalk() }

    BackHandler(enabled = navigation.isRunning || settingsPage != null || chat != null || serverEvents != null || selectedChannel != null || editingBookmark != null || showNewBookmark || drawerExpanded) {
        when {
            settingsPage != null -> settingsPage = null
            chat != null -> closeChat()
            serverEvents != null -> serverEvents = null
            navigation.isRunning -> Unit
            selectedChannel != null -> channelSheet?.dismiss()
            editingBookmark != null -> editingBookmark = null
            showNewBookmark -> showNewBookmark = false
            else -> setDrawerExpanded(false)
        }
    }

    val currentChannelConversation = ui.snapshot.currentChannelConversation
    LaunchedEffect(navigation.currentState, page) {
        if (navigation.currentState == page) channelChatSource = null
    }
    LaunchedEffect(ui.snapshot.status, ui.snapshot.serverConnectionTarget, currentChannelConversation) {
        if (ui.snapshot.status != "connected") {
            drawerExpanded = false
            selectedChannel = null
            closeChat()
        } else if (chat?.conversation?.let { it.startsWith("channel:") && it != currentChannelConversation } == true ||
            chat?.draftServer?.let { it != ui.snapshot.serverConnectionTarget } == true) {
            closeChat()
        }
    }

    LaunchedEffect(serverEvents, ui.snapshot.connectionId, ui.serverEventLog.serverId) {
        serverEvents?.let {
            if (it.connectionId != ui.snapshot.connectionId || it.serverId != ui.serverEventLog.serverId) serverEvents = null
        }
    }

    navigation.AnimatedContent(
        modifier = Modifier.fillMaxSize().background(palette.background)
            .onGloballyPositioned { pageOrigin = it.positionOnScreen().round() }
            .pointerInput(navigation.isRunning) {
                if (navigation.isRunning) awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            },
        contentKey = { it.key },
        transitionSpec = {
            detailNavigationTransition(targetState.key != "home").using(null)
        },
    ) { target ->
        Box(Modifier.fillMaxSize().then(
            if (target.key != page.key) Modifier.clearAndSetSemantics {} else Modifier,
        )) {
            if (target.settings != null) {
                SettingsDetailPage(target.settings, onBack = { settingsPage = null }, onModal = { settingsModal = it })
            } else if (target.chat != null) {
                ChatScreen(target.chat, ui, active = chat?.conversation == target.chat.conversation && !navigation.isRunning, onBack = closeChat, requestPermissions = requestPushToTalkPermission)
            } else if (target.serverEvents != null) {
                ServerEventsScreen(target.serverEvents, ui, active = serverEvents == target.serverEvents && !navigation.isRunning,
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
                    ui.snapshot.status in setOf("connecting", "reconnecting") -> "busy:${ui.snapshot.status}"
                    ui.snapshot.status != "connected" -> "bookmarks"
                    tab == 0 -> "channels:$connectionKey"
                    else -> "members:$connectionKey"
                }
                Scaffold(
                    containerColor = palette.background,
                    contentColor = palette.text,
                    contentWindowInsets = WindowInsets(0),
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    ),
                    topBar = {
                        Header(ui) { target ->
                            if (serverEvents == null && chat == null && !navigation.isRunning) serverEvents = target
                        }
                    },
                    bottomBar = {
                        // Share the same baseline, moving both themes up together above taller system bars.
                        val navigationInsets = WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets(bottom = 24.dp))
                        Column(Modifier.background(palette.bottom).windowInsetsPadding(navigationInsets)) {
                            PushToTalkBar(ui, requestPushToTalkPermission,
                                active = page.key == "home" && !navigation.isRunning && !settingsModal &&
                                    editingBookmark == null && !showNewBookmark && deletingBookmark == null && selectedChannel == null)
                            AppNavigationBar {
                                NavigationItem(stringResource(R.string.tab_channels), UiIcons.Number, tab == 0,
                                    minOf(ui.unread.channelUnreadTotal(ui.snapshot), 100L).toInt()) { tab = 0 }
                                NavigationItem(stringResource(R.string.tab_members), UiIcons.People, tab == 1, ui.unread.privateUnreadTotal(ui.snapshot)) { tab = 1 }
                                NavigationItem(stringResource(R.string.tab_settings), UiIcons.Gear, tab == 2, 0) { tab = 2 }
                            }
                        }
                    },
                ) { padding ->
                    Column(Modifier.padding(padding).fillMaxSize()) {
                        HomeErrorBanner(ui.error, ClientSession::clearError)
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                            // Let scrolling content show through the rounded corners. Reserve the
                            // same space at the end of the scroll range, independent of expansion.
                            Box(Modifier.fillMaxSize().padding(bottom = palette.voiceDrawerHeaderHeight - palette.drawerOverlap)) {
                                tabState.SaveableStateProvider(tabPageKey) { when {
                                    tab == 2 -> SettingsScreen(ui, requestPermissions, onPage = { settingsPage = it }, onModal = { settingsModal = it })
                                    ui.snapshot.status in setOf("connecting", "reconnecting") -> BusyScreen(ui.snapshot.status)
                                    ui.snapshot.status != "connected" -> BookmarkScreen(
                                        ui,
                                        onAdd = { showNewBookmark = true },
                                        onEdit = { editingBookmark = it },
                                        onDelete = { deletingBookmark = it },
                                        onConnect = {
                                            ClientSession.connect(it)
                                            requestPermissions()
                                        },
                                    )
                                    tab == 0 -> ChannelScreen(
                                        ui,
                                        onSelect = { if (chat == null && !navigation.isRunning) selectedChannel = it },
                                        onChat = {
                                            if (chat == null && !navigation.isRunning) {
                                                chat = ChatTarget(it.conversation, it.name, channel = it, draftServer = ui.snapshot.serverConnectionTarget)
                                            }
                                        },
                                    )
                                    else -> MemberScreen(ui) { openPrivateChat(it) }
                                } }
                            }
                            VoiceDrawer(ui, requestPermissions, drawerExpanded, setDrawerExpanded, maxHeight, maxWidth, Modifier.align(Alignment.BottomCenter))
                        }
                    }
                }
            }
            if (target.key == "home" && channelOverlay) {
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
    if (selectedChannel == null) PokeBanner(ui, chat?.conversation)
    val pokeRoute by Pokes.route.collectAsStateWithLifecycle()
    val pokeContext = LocalContext.current
    LaunchedEffect(pokeRoute, navigation.isRunning) {
        val notice = pokeRoute ?: return@LaunchedEffect
        if (navigation.isRunning) return@LaunchedEffect
        Pokes.route.compareAndSet(notice, null)
        val peer = ui.snapshot.onlineMember(notice.uid)
        if (notice.connection == ui.snapshot.serverConnectionTarget && peer != null && !ui.isBlocked(notice.uid)) {
            selectedChannel = null
            serverEvents = null
            settingsPage = null
            if (chat?.conversation != peer.conversation) {
                closeChat()
                openPrivateChat(peer, notice.connection)
            }
        } else android.widget.Toast.makeText(pokeContext, R.string.error_user_connection_changed, android.widget.Toast.LENGTH_SHORT).show()
    }

    UpdatePrompt(suitable = !settingsModal && chat == null && !navigation.isRunning && editingBookmark == null && !showNewBookmark && deletingBookmark == null && selectedChannel == null && (tab != 2 || settingsPage == "about"), manualSuitable = settingsPage == "about")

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
    val channel = selectedChannel
    if (channel != null && channelSheet != null) {
        ChannelDialog(
            channel,
            ui,
            onDismiss = { selectedChannel = null },
            onPrivateChat = { member, connection, frame ->
                if (selectedChannel === channel) {
                    channelChatSource = ChannelChatSource(frame, channelSheet.progress)
                    try {
                        // Render the same sheet in Home before removing the dialog window.
                        homeView.awaitChannelSourceFrame()
                        if (selectedChannel === channel && openPrivateChat(member, connection)) selectedChannel = null
                    } finally {
                        if (chat == null) channelChatSource = null
                    }
                }
            },
            homeSheet = channelSheet,
        )
    }
}

private val headerDividerThickness = .5.dp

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
    val container = if (material) Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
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
            modifier = Modifier.weight(1f).padding(vertical = if (material) 12.dp else 0.dp)
                .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
            transitionSpec = {
                (fadeIn(bannerTween()) togetherWith fadeOut(bannerTween()))
                    .using(SizeTransform { _, _ -> bannerTween() })
            },
            label = "Error message",
        ) { text ->
            Text(text, if (text == message) Modifier else Modifier.clearAndSetSemantics { },
                color = palette.onErrorBackground, style = AppTypography.footnote)
        }
        PressFeedback(ToolbarPressFeedback) { source, feedback, _ ->
            if (material) {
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
internal fun Header(ui: SessionUiState, onServerEvents: (ServerConnectionTarget) -> Unit = {}) {
    if (palette.material) {
        ServerAppBar(ui, onServerEvents)
        return
    }
    val disconnectLabel = stringResource(R.string.action_disconnect)
    Column {
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 14.dp),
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
        if (palette.material) CircularWavyProgressIndicator() else CircularProgressIndicator()
        Spacer(Modifier.height(18.dp))
        Text(stringResource(if (status == "reconnecting") R.string.status_reconnecting else R.string.status_connecting_server))
    }
}

@Composable
internal fun BookmarkScreen(
    ui: SessionUiState,
    onAdd: () -> Unit,
    onEdit: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
    onConnect: (Bookmark) -> Unit,
) {
    if (ui.bookmarks.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(bottom = palette.drawerOverlap).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(UiIcons.Headphones, null, Modifier.size(52.dp), tint = palette.muted)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.empty_title), style = AppTypography.pageTitle)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.empty_message), color = palette.muted, textAlign = TextAlign.Center, style = AppTypography.subheadline)
            PressFeedback(RowPressFeedback) { source, feedback, pressed ->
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
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = pageTitleInset, bottom = 16.dp + palette.drawerOverlap), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PageTitle(stringResource(R.string.bookmarks_title), Modifier.padding(horizontal = pageTitleInset)) }
        items(ui.bookmarks, key = { it.id }) { bookmark ->
            var menu by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(palette.cardShape).background(palette.card).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).heightIn(min = 64.dp).clickable(interactionSource = null, indication = RowPressFeedback) { onConnect(bookmark) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(bookmark.title, null, false, 34, accessible = false)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(bookmark.title, fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(bookmark.address, fontSize = 12.sp, lineHeight = 14.sp, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box {
                    PressFeedback(null) { source, _, _ ->
                        IconButton(interactionSource = source, onClick = { menu = true }, modifier = Modifier.size(44.dp)) { Icon(UiIcons.More, stringResource(R.string.bookmark_manage, bookmark.title), tint = palette.text) }
                    }
                    AppMenu(menu, { menu = false }) {
                        AppMenuItem(R.string.action_edit, UiIcons.Pencil) { menu = false; onEdit(bookmark) }
                        AppMenuItem(R.string.action_delete, UiIcons.Trash, destructive = true) { menu = false; onDelete(bookmark) }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp).clickable(interactionSource = null, indication = ToolbarPressFeedback, onClick = onAdd).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(UiIcons.Plus, null, Modifier.size(18.dp))
                Text(stringResource(R.string.bookmark_add_server), fontSize = 17.sp, lineHeight = 20.sp)
            }
        }
    }
}

@Composable
private fun BookmarkDialog(existing: Bookmark?, onDismiss: () -> Unit, onSaved: (Bookmark) -> Unit) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var host by remember(existing) { mutableStateOf(existing?.host.orEmpty()) }
    var port by remember(existing) { mutableStateOf(existing?.port?.toString() ?: "9987") }
    var password by remember(existing) { mutableStateOf(existing?.password.orEmpty()) }
    var saveError by remember(existing) { mutableStateOf<LocalizedMessage?>(null) }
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
                enabled = true, saving = false, error = formError) {
                ClientSession.saveBookmark(existing?.id, title, host, port, password, onError = { saveError = it })
                    ?.let(onSaved)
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
internal fun ChannelScreen(ui: SessionUiState, onSelect: (Channel) -> Unit, onChat: (Channel) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val ownChannel = ui.snapshot.clients.firstOrNull { it.id == ui.snapshot.ownClient }?.channel
    val target = ui.snapshot.serverConnectionTarget
    val listState = rememberLazyListState()
    val tree = remember(ui.snapshot.channels) { orderedChannels(ui.snapshot.channels) }
    val blockedIDs = remember(ui.snapshot.clients, ui.snapshot.ownClient, ui.snapshot.serverId, ui.blocked) {
        ui.snapshot.clients.filter { it.id != ui.snapshot.ownClient && ui.isBlocked(it.uid) }.mapTo(mutableSetOf()) { it.id }
    }
    var creating by remember(target) { mutableStateOf(false) }
    var saving by remember(target) { mutableStateOf(false) }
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
    val titlePaddingDifference = with(LocalDensity.current) { pageTitleInset.roundToPx() - pageTitleBottomSpacing.roundToPx() }
    LazyColumn(Modifier.fillMaxSize(), state = listState,
        contentPadding = PaddingValues(start = pageTitleInset, end = pageTitleInset, bottom = pageTitleInset + palette.drawerOverlap),
        verticalArrangement = Arrangement.spacedBy(if (palette.material) ListItemDefaults.SegmentedGap else 9.dp)) {
        item {
            Row(Modifier.padding(bottom = if (palette.material) 6.dp else 0.dp)) {
                // Align the button with the text inside the title's asymmetric padding.
                PageTitle(stringResource(R.string.tab_channels), Modifier.weight(1f).padding(top = pageTitleInset)
                    .alignBy { (it.measuredHeight + titlePaddingDifference) / 2 })
                if (target != null) {
                    Row(Modifier.heightIn(min = if (palette.material) 48.dp else 44.dp).alignBy { it.measuredHeight / 2 }
                        .clickable(interactionSource = null, indication = ToolbarPressFeedback, role = Role.Button) {
                        ClientSession.cancelPushToTalk(); creating = true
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
        itemsIndexed(tree, key = { _, item -> item.first.id }) { index, (channel, depth) ->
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
                Text(text, card.padding(10.dp).padding(start = 4.dp).heightIn(min = 48.dp), style = AppTypography.channel, maxLines = 1,
                    textAlign = when { marker.startsWith("[c") -> TextAlign.Center; marker.startsWith("[r") -> TextAlign.End; else -> TextAlign.Start })
            } else {
                val unread = ui.unread.channelUnread(ui.snapshot, channel, selected)
                val unreadLabel = if (unread > 0) stringResource(R.string.chat_unread, unread) else null
                val showsChat = selected || unread > 0
                val outline = if (material) Modifier else Modifier.border(if (selected) 2.dp else 1.dp,
                    if (selected) palette.accent else palette.border, shape)
                Box(card.then(outline).padding(horizontal = 10.dp, vertical = if (material) 8.dp else 10.dp).padding(start = 4.dp)) {
                    Column(Modifier.fillMaxWidth().clickable(interactionSource = null, indication = RowPressFeedback) {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onSelect(channel)
                    }.semantics {
                        if (!selected && unreadLabel != null) stateDescription = unreadLabel
                    }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth().padding(end = if (showsChat) 56.dp else 0.dp).heightIn(min = 48.dp),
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
                    if (showsChat) {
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
                                .clearAndSetSemantics {})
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ChannelDialog(
    channel: Channel,
    ui: SessionUiState,
    onDismiss: () -> Unit,
    onPrivateChat: suspend (Member, ServerConnectionTarget, ChannelSheetFrame?) -> Unit,
    homeSheet: SheetMotion? = null,
) {
    var passwordPrompt by remember(channel.id) { mutableStateOf(false) }
    var password by remember(channel.id) { mutableStateOf("") }
    var editing by remember(channel.id) { mutableStateOf<ChannelEditSelection?>(null) }
    var creating by remember(channel.id) { mutableStateOf<ChannelEditSelection?>(null) }
    var moving by remember(channel.id) { mutableStateOf<ChannelEditSelection?>(null) }
    var deleting by remember(channel.id) { mutableStateOf<ChannelEditSelection?>(null) }
    var deleteRequest by remember(channel.id) { mutableStateOf<String?>(null) }
    var deleteError by remember(channel.id) { mutableStateOf<ChannelCommandResult?>(null) }
    var menu by remember(channel.id) { mutableStateOf(false) }
    var saving by remember(channel.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sheetLayer = rememberGraphicsLayer()
    var sheetTopLeft by remember { mutableStateOf(IntOffset.Zero) }
    var openingPrivateChat by remember { mutableStateOf(false) }
    val current = ui.snapshot.channels.firstOrNull { it.id == channel.id } ?: channel
    val ownChannel = ui.snapshot.clients.firstOrNull { it.id == ui.snapshot.ownClient }?.channel
    val members = ui.snapshot.clients.filter { it.channel == channel.id }
    val hasMembersOrChildren = members.isNotEmpty() || ui.snapshot.channels.any { it.parent == current.id }
    val target = ui.snapshot.serverConnectionTarget
    var poke by remember(target, channel.id) { mutableStateOf<MemberTarget?>(null) }
    var report by remember(target, channel.id) { mutableStateOf<MemberTarget?>(null) }
    val motion = homeSheet ?: rememberSheetMotion()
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
    LaunchedEffect(target, current.id, current.description == null) {
        if (target != null && current.description == null) {
            ClientSession.channelCommand("description", target, current.id, UUID.randomUUID().toString())
        }
    }
    LaunchedEffect(ui.snapshot.channels.any { it.id == channel.id }) {
        if (ui.snapshot.channels.none { it.id == channel.id }) onDismiss()
    }
    val canDismiss = deleteRequest == null && !openingPrivateChat
    motion.DismissEffect(!canDismiss, onDismiss)
    val sheetCornerRadius = if (palette.material) 28.dp else 40.dp
    val sheetBackground = palette.background
    // A gesture handle has no tappable inset. Keep the Expressive card above the
    // entire navigation area and let the dimmed home surface show beneath it.
    val navigationInsets = if (palette.material || Build.VERSION.SDK_INT < 29) {
        WindowInsets.navigationBarsIgnoringVisibility
    } else WindowInsets.tappableElementIgnoringVisibility
    // A larger gap exposes the bottom strokes of the Expressive tab labels.
    val bottomGap = if (palette.material) 4.dp else 8.dp
    // Only the classic gesture handle sits over the card. Buttons sit over the dimmed home.
    val lightNavigationBar = !palette.material && !palette.dark && navigationInsets.getBottom(LocalDensity.current) == 0
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = motion.state, containerColor = palette.background, contentColor = palette.text,
        modifier = Modifier.windowInsetsPadding(navigationInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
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
            .windowInsetsPadding(BottomSheetDefaults.modalWindowInsets)) {
            val contentPadding = 20.dp
            val spacing = 16.dp
            val headerMinimum = 44.dp
            val listMinimum = 52.dp
            val joinMinimum = 68.dp
            val minimumSheetHeight = headerMinimum + listMinimum + joinMinimum + (contentPadding + spacing) * 2
            val sheetMaximum = (maxHeight * .78f).coerceAtLeast(minimumSheetHeight)
            Column(Modifier.heightIn(max = sheetMaximum).padding(contentPadding), verticalArrangement = Arrangement.spacedBy(spacing)) {
                Row(Modifier.heightIn(min = headerMinimum), verticalAlignment = Alignment.CenterVertically) {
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
                Column(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = listMinimum).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    current.description?.takeIf { it.isNotBlank() }?.let { description ->
                        Text(description, modifier = Modifier.fillMaxWidth(), fontSize = 15.sp, lineHeight = 20.sp, color = palette.muted)
                    }
                    if (members.isEmpty()) Text(stringResource(R.string.channel_no_members), Modifier.padding(vertical = 16.dp), color = palette.muted)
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
                                                    val frame = if (sheetLayer.size != IntSize.Zero) {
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
                    else { ClientSession.join(current, ""); motion.dismiss() }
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
                deleting = null
                if (hasMembersOrChildren) {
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
    }, confirmButton = { TextButton(onClick = { ClientSession.join(current, password); passwordPrompt = false; motion.dismiss() }) { Text(stringResource(R.string.action_join)) } },
        dismissButton = { TextButton(onClick = { passwordPrompt = false }) { Text(stringResource(R.string.action_cancel)) } })
}

@Composable
internal fun MemberScreen(ui: SessionUiState, onChat: (Member) -> Unit) {
    var poke by remember(ui.snapshot.serverConnectionTarget) { mutableStateOf<MemberTarget?>(null) }
    var report by remember(ui.snapshot.serverConnectionTarget) { mutableStateOf<MemberTarget?>(null) }
    report?.let { ReportForm(it, ui) { report = null } }
    poke?.let { PokeDialog(it, ui) { poke = null } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = pageTitleInset, bottom = 16.dp + palette.drawerOverlap), verticalArrangement = Arrangement.spacedBy(if (palette.material) ListItemDefaults.SegmentedGap else 16.dp)) {
        item { PageTitle(stringResource(R.string.tab_members), Modifier.padding(horizontal = pageTitleInset)) }
        itemsIndexed(ui.snapshot.clients, key = { _, member -> member.id }) { index, member ->
            val isSelf = member.id == ui.snapshot.ownClient
            MemberRow(member, ui,
                Modifier.padding(horizontal = 16.dp).then(if (palette.material)
                    Modifier.clip(ListItemDefaults.segmentedShapes(index, ui.snapshot.clients.size).shape)
                        .background(palette.card).padding(horizontal = 12.dp, vertical = 5.dp)
                    else Modifier),
                unread = if (isSelf) 0 else ui.unread.privateCounts[member.uid] ?: 0,
                isSelf = isSelf, onPoke = { poke = it }, onReport = { report = it },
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
private fun MemberRow(member: Member, ui: SessionUiState, modifier: Modifier = Modifier, unread: Int = 0, isSelf: Boolean = false, onPoke: (MemberTarget) -> Unit, onReport: ((MemberTarget) -> Unit)?, onChat: (() -> Unit)? = null) {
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
            AppMenu(true, { menu = false }) {
                // Balance the light outline icons against the denser labels without changing menu width.
                val rowPadding = PaddingValues(start = 24.dp, end = 32.dp)
                AppMenuItem(R.string.poke, UiIcons.Poke, iconColor = palette.text,
                    contentPadding = rowPadding, enabled = !blocked && member.conversation != null && member.volumeToken != null) {
                    menu = false
                    onPoke(target)
                }
                AppMenuItem(
                    if (blocked) R.string.member_unblock else R.string.member_block,
                    if (blocked) UiIcons.MemberUnblock else UiIcons.MemberBlock,
                    contentPadding = rowPadding,
                    enabled = member.conversation != null && member.volumeToken != null,
                    destructive = true,
                ) {
                    menu = false
                    if (blocked) member.uid?.let { ClientSession.unblock(connection.serverId, it) }
                    else ClientSession.block(target)
                }
                AppMenuItem(R.string.member_report, UiIcons.MemberReport, iconColor = palette.warning,
                    contentPadding = rowPadding,
                    enabled = (member.databaseId ?: 0) > 0 && member.volumeToken != null) {
                    menu = false
                    onReport?.invoke(target)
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
            val description = member.accessibilityLabel(LocalContext.current)
            if (isSelf) {
                val suffix = stringResource(R.string.member_self_suffix)
                Row(Modifier.weight(1f).clearAndSetSemantics { contentDescription = description + suffix }) {
                    Text(member.name, Modifier.weight(1f, fill = false).alignByBaseline(), fontSize = 17.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(suffix, Modifier.alignByBaseline(), color = palette.muted, fontSize = 17.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Text(member.name, Modifier.weight(1f).clearAndSetSemantics { contentDescription = description }, fontSize = 17.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (groups.isNotEmpty() || badges.isNotEmpty() || group != null) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                groups.forEach { GroupIconView(it) }
                badges.forEach { BadgeView(it) }
                group?.let { GroupIconView(it) }
            }
        }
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
    var draft by rememberSaveable { mutableStateOf(ui.profile.nickname) }
    var submitted by rememberSaveable { mutableStateOf<Long?>(null) }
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
internal fun SettingsScreen(ui: SessionUiState, requestPermissions: () -> Unit, onPage: (String) -> Unit, onModal: (Boolean) -> Unit = {}) {
    val haptic = LocalHapticFeedback.current
    var nicknamePresented by rememberSaveable { mutableStateOf(false) }
    if (nicknamePresented) NicknameDialog(ui) { nicknamePresented = false }
    var avatarClearPresented by rememberSaveable { mutableStateOf(false) }
    var avatarUri by rememberSaveable { mutableStateOf<String?>(null) }
    var avatarSelection by rememberSaveable { mutableStateOf(0L) }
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = pageTitleInset, bottom = 20.dp + palette.drawerOverlap), verticalArrangement = Arrangement.spacedBy(24.dp)) {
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
                stringResource((LocalAppearance.current?.theme ?: AppTheme.Classic).title)) { onPage("appearance") }
            SettingsEntry(stringResource(R.string.settings_language), stringResource(selectedLanguage.title), stringResource(R.string.accessibility_choose_language)) { onPage("language") }
            SettingsEntry(stringResource(R.string.members_blocked)) { onPage("blocked") }
            FileCacheSettings(ui)
            SettingsEntry(stringResource(R.string.settings_about)) { onPage("about") }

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
internal fun VoiceDrawer(ui: SessionUiState, requestPermissions: () -> Unit, expanded: Boolean, onExpandedChange: (Boolean) -> Unit, availableHeight: Dp, availableWidth: Dp, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val connected = ui.snapshot.status == "connected"
    val headerHeight = palette.voiceDrawerHeaderHeight
    val headerPx = with(density) { headerHeight.toPx() }
    val travel = with(density) { voiceDrawerTravel(availableHeight.toPx(), headerPx) }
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
    LaunchedEffect(session, expanded, held, settleRequest) {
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
    val drag = Modifier.pointerInput(session) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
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
                    ChannelFileTools(ui, Modifier.onSizeChanged { filesHeaderHeight = it.height })
                }
            }
        }
    }
}

internal fun voiceDrawerTravel(availableHeight: Float, collapsedHeight: Float): Float =
    (availableHeight * 7f / 10f - collapsedHeight).coerceAtLeast(0f)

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
    val haptic = LocalHapticFeedback.current
    val connected = ui.snapshot.status == "connected"
    val ownClient = ui.snapshot.clients.firstOrNull { it.id == ui.snapshot.ownClient }
    val channel = ownClient?.channel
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
            Text(status, Modifier.weight(1f), color = palette.text,
                style = AppTypography.connection, maxLines = 1,
                // Keep the channel name visible when the translated connection prefix fills the row.
                overflow = if (material && connected) TextOverflow.MiddleEllipsis else TextOverflow.Ellipsis)
        }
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
internal fun ServerEventsScreen(target: ServerConnectionTarget, ui: SessionUiState, active: Boolean, onBack: () -> Unit) {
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
        Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp)) {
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
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(14.dp),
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

@Composable
internal fun ChatScreen(target: ChatTarget, ui: SessionUiState, active: Boolean, requestPermissions: () -> Unit = {}, onBack: () -> Unit) {
    val context = LocalContext.current
    val messages = ui.messages.filter { it.conversation == target.conversation }
    val token = remember(target.conversation) { UUID.randomUUID().toString() }
    val draft = target.draftEditor
    var draftOpened by remember(draft) { mutableStateOf(false) }
    var input by remember(target.conversation, draft) { mutableStateOf("") }
    DisposableEffect(draft) {
        onDispose { if (draft != null) ClientSession.closeChatDraft(draft.token) }
    }
    val listState = rememberLazyListState()
    val showsSenderName = target.channel != null
    val livePeer = target.conversation.takeIf { it.startsWith("client:") }
        ?.let { ui.snapshot.onlineMember(it.removePrefix("client:")) }
        ?.takeUnless { it.id == ui.snapshot.ownClient }
    val available = ui.snapshot.status == "connected" && when {
        target.channel != null -> ui.snapshot.currentChannelConversation == target.conversation
        else -> livePeer != null
    }
    if (draft != null && active && available && !draftOpened && draft.server == ui.snapshot.serverConnectionTarget) {
        // The peer can leave before registration. Keep the same page eligible to retry when they return.
        SideEffect {
            ClientSession.openChatDraft(draft)?.let { saved ->
                input = saved
                draftOpened = true
            }
        }
    }
    val valid = active && available && input.trim().isNotEmpty() && input.toByteArray().size <= 8192
    val atEnd = target.channel != null || !listState.canScrollForward
    val visibleServer = if (active && atEnd && (available || target.channel == null)) ui.snapshot.serverId else null
    val visibleConnection = ui.snapshot.connectionId
    DisposableEffect(target, visibleServer, visibleConnection) {
        if (visibleServer != null) ClientSession.setChatVisible(visibleServer, target.conversation, token, true, visibleConnection)
        onDispose { if (visibleServer != null) ClientSession.setChatVisible(visibleServer, target.conversation, token, false, visibleConnection) }
    }
    val keyboard = rememberChatKeyboard(active, listState)
    var expanded by rememberSaveable(target.conversation) { mutableStateOf(false) }
    val blockedPeer = !showsSenderName && ui.isBlocked(target.conversation.removePrefix("client:"))
    LaunchedEffect(blockedPeer) { if (blockedPeer) expanded = false }
    var poke by remember(target.conversation, ui.snapshot.serverConnectionTarget) { mutableStateOf<MemberTarget?>(null) }
    val focus = LocalFocusManager.current
    SideEffect { keyboard.dismissChatActions = { expanded = false } }
    BackHandler(enabled = active && expanded && poke == null) { expanded = false }
    poke?.let { PokeDialog(it, ui) { sent ->
        poke = null
        if (sent) expanded = false
    } }
    val latest = messages.lastOrNull()
    val wasAtEnd = !listState.canScrollForward
    var previousId by remember(target.conversation) { mutableStateOf<String?>(null) }
    LaunchedEffect(latest) {
        // Pending and failed versions of a send share an ID but can have different heights.
        val newSend = latest?.own == true && previousId != latest.id
        previousId = latest?.id
        if (latest != null && (wasAtEnd || newSend) && !keyboard.touching &&
            !keyboard.controlling && !listState.isScrollInProgress) {
            listState.scrollToItem(messages.lastIndex)
        }
    }
    val peer = livePeer ?: target.member
    Column(Modifier.fillMaxSize().background(palette.background)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .imePadding()) {
        Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp)) {
            Box(
                Modifier.align(Alignment.CenterStart).size(48.dp)
                    .clickable(interactionSource = null, indication = ToolbarPressFeedback, role = Role.Button, onClick = onBack)
                    .padding(2.dp).background(palette.selected, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(UiIcons.Back, stringResource(R.string.action_back), Modifier.size(24.dp), tint = palette.text)
            }
            Row(Modifier.align(Alignment.Center).padding(horizontal = 52.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                peer?.let { Avatar(it.name, livePeer?.avatarPath ?: target.member?.avatarPath, livePeer?.speaking == true, 30, livePeer, accessible = false) }
                val title = peer?.name ?: target.title
                val description = livePeer?.accessibilityLabel(context) ?: title
                Text(title, Modifier.clearAndSetSemantics { contentDescription = description }, fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().then(if (active) keyboard.historyModifier() else Modifier)) {
            val bubbleWidth = (maxWidth - 28.dp - 38.dp - 46.dp).coerceAtLeast(40.dp)
            val dates = rememberChatDates()
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(14.dp)) {
                itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
                    val previous = messages.getOrNull(index - 1)
                    val newDay = previous == null || dates.day(previous.timestamp) != dates.day(message.timestamp)
                    val continuation = dates.follows(message, previous)
                    val last = !dates.follows(messages.getOrNull(index + 1), message)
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
                            Column(Modifier.widthIn(max = bubbleWidth).then(keyboard.message), horizontalAlignment = if (message.own) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
        }
        HorizontalDivider(color = palette.border, thickness = .5.dp)
        PushToTalkBar(ui, requestPermissions, active = active, showTarget = !palette.material)
        // Extend the composer surface behind the gesture handle, keeping its content above it.
        Column(Modifier.fillMaxWidth().background(palette.bottom).navigationBarsPadding()) {
            val compact = !showsSenderName && !palette.material && !blockedPeer
            val actionsProgress by animateFloatAsState(
                if (expanded && !showsSenderName && !blockedPeer) 1f else 0f,
                tween(250, easing = CubicBezierEasing(.42f, 0f, .58f, 1f)), label = "chat actions"
            )
            val composer = Modifier.fillMaxWidth().padding(start = if (compact) 0.dp else 10.dp,
                end = if (compact) 8.dp else 10.dp).padding(vertical = if (compact) 5.dp else 10.dp)
            if (blockedPeer) {
                Text(stringResource(R.string.error_member_blocked), composer.heightIn(min = 38.dp).wrapContentHeight(), color = palette.muted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            } else Row(composer, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 10.dp)) {
                val material = palette.material
                val sendSize = if (material || compact) 48.dp else 38.dp
                if (!showsSenderName) {
                    Box(Modifier.size(48.dp).clickable(interactionSource = null, indication = ToolbarPressFeedback,
                        role = Role.Button) { focus.clearFocus(); expanded = !expanded }, contentAlignment = Alignment.Center) {
                        Icon(UiIcons.Plus, stringResource(if (expanded) R.string.action_close else R.string.chat_actions),
                            Modifier.size(24.dp).rotate(45f * actionsProgress), tint = palette.text)
                    }
                }
                BasicTextField(input, { value ->
                    if (draft == null || ClientSession.editChatDraft(draft.token, value)) input = value
                }, Modifier.weight(1f).padding(vertical = if (compact) 7.dp else 0.dp).onFocusChanged { keyboard.focused = it.isFocused; if (it.isFocused) expanded = false }.heightIn(min = if (material) sendSize else 34.dp).clip(palette.inputShape).background(palette.input)
                    .then(if (input.toByteArray().size > 8192) Modifier.border(1.dp, palette.disconnect, palette.inputShape) else Modifier)
                    .then(if (material) Modifier else Modifier.padding(horizontal = 7.dp, vertical = 6.dp)),
                    textStyle = androidx.compose.ui.text.TextStyle(color = palette.text, fontSize = 17.sp, lineHeight = 20.sp), cursorBrush = SolidColor(palette.accent),
                    maxLines = 6,
                    decorationBox = { field -> Box(
                        modifier = if (material) Modifier.padding(horizontal = 14.dp, vertical = 6.dp) else Modifier,
                        contentAlignment = if (material) Alignment.CenterStart else Alignment.TopStart,
                    ) {
                        if (input.isEmpty()) Text(stringResource(R.string.chat_input_placeholder),
                            modifier = Modifier.matchParentSize().wrapContentHeight(unbounded = true),
                            color = palette.placeholder, fontSize = 17.sp, lineHeight = 20.sp, maxLines = 1)
                        field()
                    } })
                if (compact) Spacer(Modifier.width(10.dp))
                PressFeedback(ToolbarPressFeedback) { source, feedback, _ ->
                    IconButton(interactionSource = source, enabled = valid, onClick = {
                        if (draft != null && ClientSession.sendChatDraft(draft)) input = ""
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
    Column(Modifier.weight(1f).heightIn(min = 44.dp).selectable(selected, interactionSource = null, indication = ToolbarPressFeedback, role = Role.Tab, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
private fun UnreadBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        modifier.defaultMinSize(minWidth = 18.dp, minHeight = 18.dp).clip(CircleShape).background(palette.badge)
            .padding(horizontal = if (count > 9) 5.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (count > 99) "99+" else count.toString(), color = if (palette.original) palette.text else Color.White, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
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
    var reason by remember(target) { mutableStateOf("") }
    val request = remember(target) { UUID.randomUUID().toString() }
    var submitted by remember(target) { mutableStateOf(false) }
    var failed by remember(target) { mutableStateOf(false) }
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
private val materialTabTopPadding = 8.dp

@Composable
private fun AppNavigationBar(items: @Composable RowScope.() -> Unit) {
    if (palette.material) {
        NavigationBar(
            modifier = Modifier.heightIn(min = materialTabHeight + materialTabTopPadding),
            windowInsets = WindowInsets(0), containerColor = palette.bottom, content = items,
        )
    } else {
        // Classic leaves about 4.5 dp less space below its glyphs than the native Material tabs.
        Row(Modifier.padding(top = 10.dp, bottom = 4.5.dp), content = items)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerAppBar(ui: SessionUiState, onServerEvents: (ServerConnectionTarget) -> Unit) {
    val target = ui.snapshot.serverConnectionTarget
    val name = ui.snapshot.server ?: "MobileSpeak"
    val action = stringResource(R.string.server_events_open, name)
    TopAppBar(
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
