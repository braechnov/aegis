package com.example.studio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.navigation.AegisCollapsedSidebarRail
import com.example.navigation.AegisNavDestination
import com.example.navigation.AegisNavModule
import com.example.navigation.AegisNavigationCatalog
import com.example.navigation.AegisNavigationColors
import com.example.navigation.AegisSharedNavigationSidebar
import com.example.studio.persistence.PersistenceMode
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.ConsoleCyan
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PanelBg
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.SurfaceBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ThingNextStudioTheme
import com.example.ui.theme.TvFocusCyan
import com.example.ui.theme.VTableCyan
import kotlinx.coroutines.launch

@Composable
fun ThingNextStudioApp(
    viewModel: StudioViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val sidebarScrollState = rememberScrollState(initial = state.sidebarState.scrollOffsetPx)
    val scope = rememberCoroutineScope()
    val tvChannelBarFocus = remember { FocusRequester() }

    val studioNavModules = remember {
        AegisNavigationCatalog.primaryModules.filter { it.destination is AegisNavDestination.Studio }
    }
    val activeSubTab = state.activeSubTabByView[state.activeView] ?: 0
    val activeModuleId = AegisNavigationCatalog.resolveActiveModuleId(
        primaryViewId = if (state.activeView == StudioView.COPILOT) "copilot" else "studio",
        studioRouteId = state.activeView.routeId,
        studioSubTabIndex = activeSubTab,
    )
    val activeDomain = state.activeView.category.domain
    val studioNavColors = AegisNavigationColors(
        surface = SurfaceBg,
        surfaceSubtle = PanelBg,
        activeContainer = VTableCyan.copy(alpha = 0.16f),
        activeAccent = VTableCyan,
        primaryText = TextPrimary,
        mutedText = TextMuted,
        hairline = BorderSlate,
        itemShape = RoundedCornerShape(8.dp),
        monoFontFamily = JetBrainsMonoFontFamily,
    )
    val selectStudioNavModule: (AegisNavModule) -> Unit = { mod ->
        val dest = mod.destination as? AegisNavDestination.Studio
        if (dest != null) {
            val target = StudioView.entries.firstOrNull { it.routeId == dest.routeId } ?: StudioView.OVERVIEW
            viewModel.selectView(target, subTabIndex = dest.subTabIndex)
        }
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    // Handle system Back button for secondary views
    BackHandler(enabled = state.navigationHistory.isNotEmpty()) {
        viewModel.navigateBack()
    }

    ThingNextStudioTheme(isTvMode = state.isTvMode) {
        val rootKeyModifier = Modifier.onPreviewKeyEvent { ev ->
            if (!state.isTvMode || ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val directView = studioViewForDigitKey(ev.key)
            if (directView != null && !state.showTvKernelDeck) {
                viewModel.selectView(directView)
                return@onPreviewKeyEvent true
            }
            when (ev.key) {
                Key.K -> {
                    viewModel.setTvKernelDeckVisible(!state.showTvKernelDeck)
                    true
                }
                Key.PageUp, Key.LeftBracket -> {
                    viewModel.cycleView(forward = false)
                    true
                }
                Key.PageDown, Key.RightBracket -> {
                    viewModel.cycleView(forward = true)
                    true
                }
                Key.Escape, Key.Backspace -> {
                    if (state.showTvKernelDeck) {
                        viewModel.setTvKernelDeckVisible(false)
                    } else {
                        runCatching { tvChannelBarFocus.requestFocus() }
                    }
                    true
                }
                else -> false
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(CanvasBg)
                .then(rootKeyModifier),
        ) {
            val isExpandedScreen = maxWidth >= 840.dp

            if (state.isTvMode) {
                // 10-Foot TV Console Layout (overscan-safe, channel bar + quick kernel ribbon top, key-legend bottom)
                Scaffold(
                    containerColor = CanvasDeep,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        Column {
                            TvChannelBar(
                                state = state,
                                focusRequester = tvChannelBarFocus,
                                onSelectView = { viewModel.selectView(it) },
                                onPrevChannel = { viewModel.cycleView(forward = false) },
                                onNextChannel = { viewModel.cycleView(forward = true) },
                                onOpenBroadcast = { viewModel.setTvBroadcastModalVisible(true) },
                                onOpenKernelDeck = { viewModel.setTvKernelDeckVisible(true) },
                                onExitTvMode = { viewModel.toggleTvMode() },
                            )
                            TvQuickKernelRibbon(state = state, viewModel = viewModel)
                        }
                    },
                    bottomBar = {
                        TvKeyLegendBar(activeView = state.activeView)
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                    ) {
                        ActiveStudioViewContent(state = state, viewModel = viewModel)
                    }
                }
            } else if (isExpandedScreen) {
                // Tablet / Desktop Split Layout with Collapsible Shared Navigation Sidebar
                Scaffold(
                    containerColor = CanvasBg,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        StudioTopHeader(
                            state = state,
                            onMenuClick = { viewModel.toggleSidebarCollapsed() },
                            onExportClick = { viewModel.setAdrExportModalVisible(true) },
                            onTvToggle = { viewModel.toggleTvMode() },
                            onS3BadgeClick = { viewModel.selectView(StudioView.STORAGE_MESH, subTabIndex = 0) },
                        )
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (state.sidebarState.isCollapsed) {
                            AegisCollapsedSidebarRail(
                                activeDomain = activeDomain,
                                colors = studioNavColors,
                                onExpandSidebar = { viewModel.toggleSidebarCollapsed() },
                                onSelectDomain = { dom ->
                                    val first = studioNavModules.firstOrNull { it.domain == dom }
                                    if (first != null) selectStudioNavModule(first)
                                },
                                modifier = Modifier
                                    .width(64.dp)
                                    .fillMaxHeight()
                                    .border(1.dp, BorderSlate),
                            )
                        } else {
                            AegisSharedNavigationSidebar(
                                title = "AEGIS STUDIO",
                                subtitle = "${studioNavModules.size} Modules · 4 Domains · Piumarta + S3",
                                modules = studioNavModules,
                                activeModuleId = activeModuleId,
                                sidebarState = state.sidebarState,
                                colors = studioNavColors,
                                onSelectModule = selectStudioNavModule,
                                onToggleDomain = { viewModel.toggleSidebarDomain(it) },
                                onScrollOffsetChanged = { viewModel.updateSidebarScrollOffset(it) },
                                scrollState = sidebarScrollState,
                                showCollapseButton = true,
                                onToggleCollapse = { viewModel.toggleSidebarCollapsed() },
                                modifier = Modifier
                                    .width(268.dp)
                                    .fillMaxHeight()
                                    .border(1.dp, BorderSlate),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            ActiveStudioViewContent(state = state, viewModel = viewModel)
                        }
                    }
                }
            } else {
                // Mobile-First Layout with ModalNavigationDrawer using the shared sidebar
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = SurfaceBg,
                            modifier = Modifier.width(292.dp),
                        ) {
                            AegisSharedNavigationSidebar(
                                title = "AEGIS STUDIO",
                                subtitle = "${studioNavModules.size} Modules · 4 Domains · Piumarta + S3",
                                modules = studioNavModules,
                                activeModuleId = activeModuleId,
                                sidebarState = state.sidebarState,
                                colors = studioNavColors,
                                onSelectModule = { mod ->
                                    selectStudioNavModule(mod)
                                    scope.launch { drawerState.close() }
                                },
                                onToggleDomain = { viewModel.toggleSidebarDomain(it) },
                                onScrollOffsetChanged = { viewModel.updateSidebarScrollOffset(it) },
                                scrollState = sidebarScrollState,
                                showCollapseButton = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    },
                ) {
                    Scaffold(
                        containerColor = CanvasBg,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        topBar = {
                            StudioTopHeader(
                                state = state,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onExportClick = { viewModel.setAdrExportModalVisible(true) },
                                onTvToggle = { viewModel.toggleTvMode() },
                                onS3BadgeClick = { viewModel.selectView(StudioView.STORAGE_MESH, subTabIndex = 0) },
                            )
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            ActiveStudioViewContent(state = state, viewModel = viewModel)
                        }
                    }
                }
            }

            if (state.showTvKernelDeck) {
                TvKernelCommandDeckDialog(
                    state = state,
                    viewModel = viewModel,
                    onDismiss = { viewModel.setTvKernelDeckVisible(false) },
                )
            }

            if (state.showAdrExportModal) {
                AdrExportModal(
                    markdown = viewModel.exportAdrBundleMarkdown(),
                    onDismiss = { viewModel.setAdrExportModalVisible(false) },
                    onPinToS3 = { md ->
                        viewModel.pinCasObjectToS3("adr-lld-authoritative-bundle", md)
                    },
                )
            }
        }
    }
}

@Composable
private fun StudioTopHeader(
    state: StudioUiState,
    onMenuClick: () -> Unit,
    onExportClick: () -> Unit,
    onTvToggle: () -> Unit,
    onS3BadgeClick: () -> Unit,
) {
    val s3Color = when (state.persistenceStatus.mode) {
        PersistenceMode.S3_WRITE_THROUGH -> SlotEmerald
        PersistenceMode.LOCAL_FALLBACK_UNCONFIGURED -> AmberWarn
        PersistenceMode.S3_DEGRADED_LOCAL_FALLBACK -> CoralDanger
    }

    Surface(
        color = SurfaceBg,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("header_menu_button"),
                ) {
                    Icon(
                        Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.cd_open_drawer),
                        tint = TextPrimary,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.activeView.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.project_breadcrumb),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = ConsoleCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Live S3 Adapter Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onS3BadgeClick)
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    StatusPill(
                        text = if (state.persistenceStatus.credentialsConfigured) "S3 ON" else "S3 CFG",
                        color = s3Color,
                    )
                }

                IconButton(
                    onClick = onExportClick,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("header_export_adr_button"),
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = stringResource(R.string.cd_export_adr),
                        tint = VTableCyan,
                    )
                }

                OutlinedButton(
                    onClick = onTvToggle,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("header_tv_toggle_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    border = BorderStroke(1.dp, VTableCyan.copy(alpha = 0.6f)),
                ) {
                    Icon(
                        Icons.Rounded.Tv,
                        contentDescription = stringResource(R.string.cd_toggle_tv_mode),
                        tint = VTableCyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("10-ft TV", color = VTableCyan, fontSize = 11.sp)
                }
            }
            HorizontalDivider(color = BorderSlate)
        }
    }
}


@Composable
internal fun TvChannelBar(
    state: StudioUiState,
    focusRequester: FocusRequester,
    onSelectView: (StudioView) -> Unit,
    onExitTvMode: () -> Unit,
    onPrevChannel: () -> Unit = {},
    onNextChannel: () -> Unit = {},
    onOpenBroadcast: (() -> Unit)? = null,
    onOpenKernelDeck: (() -> Unit)? = null,
) {
    val channelListState = rememberLazyListState()
    val activeIdx = StudioView.entries.indexOf(state.activeView).coerceAtLeast(0)

    LaunchedEffect(activeIdx) {
        channelListState.animateScrollToItem(activeIdx)
    }

    Surface(
        color = SurfaceBg,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusPill("10-FT TV", TvFocusCyan)
                    Text(
                        text = "CH ${state.activeView.channel.toString().padStart(2, '0')} · ${state.activeView.title}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                IconButton(
                    onClick = onPrevChannel,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("tv_prev_channel_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = stringResource(R.string.cd_tv_prev_channel),
                        tint = TvFocusCyan,
                    )
                }

                IconButton(
                    onClick = onNextChannel,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("tv_next_channel_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.cd_tv_next_channel),
                        tint = TvFocusCyan,
                    )
                }

                if (onOpenKernelDeck != null) {
                    OutlinedButton(
                        onClick = onOpenKernelDeck,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("tv_bar_kernel_deck_btn"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        border = BorderStroke(2.dp, SlotEmerald),
                    ) {
                        Text("Kernel [K]", color = SlotEmerald, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                if (onOpenBroadcast != null) {
                    IconButton(
                        onClick = onOpenBroadcast,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("tv_overlay_broadcast_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cast,
                            contentDescription = stringResource(R.string.cd_tv_broadcast_modal),
                            tint = if (state.tvServerStatus.isRunning) SlotEmerald else TvFocusCyan,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onExitTvMode,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("tv_exit_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    border = BorderStroke(2.dp, TvFocusCyan),
                ) {
                    Text("Exit TV", color = TvFocusCyan, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(
                state = channelListState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(StudioView.entries, key = { _, v -> v.routeId }) { idx, view ->
                    var focused by remember { mutableStateOf(false) }
                    val selected = view == state.activeView
                    val mod = if (idx == 0) Modifier.focusRequester(focusRequester) else Modifier
                    Box(
                        modifier = mod
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) TvFocusCyan.copy(alpha = 0.24f) else PanelBg)
                            .border(
                                width = if (focused) 4.dp else 1.dp,
                                color = if (focused) TvFocusCyan else if (selected) TvFocusCyan.copy(alpha = 0.7f) else BorderSlate,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .onFocusChanged { focused = it.isFocused }
                            .focusable()
                            .clickable { onSelectView(view) }
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("tv_ch_${view.channel}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${view.channel.toString().padStart(2, '0')} ${view.shortLabel}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected || focused) TvFocusCyan else TextPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvKeyLegendBar(activeView: StudioView) {
    Surface(
        color = SurfaceBg,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "[1-9] Jump Channel  •  [K] Kernel Deck  •  [Arrows / D-Pad] Focus  •  [PgUp/PgDn] Prev/Next  •  [Esc] Close / Channel Bar",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                color = ConsoleCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StatusPill("${activeView.channel}/${StudioView.entries.size}", SlotEmerald)
        }
    }
}

@Composable
internal fun ActiveStudioViewContent(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val activeView = state.activeView
    val subTabs = activeView.subTabs
    val selectedSubTab = (state.activeSubTabByView[activeView] ?: 0)
        .coerceIn(0, (subTabs.size - 1).coerceAtLeast(0))

    Column(modifier = Modifier.fillMaxSize()) {
        if (subTabs.size > 1) {
            StudioHubSubTabBar(
                view = activeView,
                tabs = subTabs,
                selectedIndex = selectedSubTab,
                onSelectTab = { idx -> viewModel.selectSubTab(activeView, idx) },
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when (activeView) {
                StudioView.OVERVIEW -> when (selectedSubTab) {
                    1 -> HybridBlueprintView(state, viewModel)
                    else -> ExecutiveSummaryView(state, viewModel)
                }
                StudioView.COPILOT -> SelfHostedCopilotView(state, viewModel)
                StudioView.WORKFLOW_STUDIO -> when (selectedSubTab) {
                    1 -> SdlcWorkflowInstancesView(state, viewModel)
                    2 -> DualWorkflowEngineView(state, viewModel)
                    else -> MastraWorkflowView(state, viewModel)
                }
                StudioView.DELIVERY_SPECS -> when (selectedSubTab) {
                    1 -> ThingNextLldStudioView(state, viewModel)
                    2 -> InteractiveMatrixView(state, viewModel)
                    else -> KanbanDeliveryBoardView(state, viewModel)
                }
                StudioView.KERNEL_CONTROL -> when (selectedSubTab) {
                    1 -> CleanRoomPipelineView(state, viewModel)
                    else -> AgenticControlPlaneView(state, viewModel)
                }
                StudioView.OS_RUNTIME -> when (selectedSubTab) {
                    1 -> ThinHostMultiplexerView(state, viewModel)
                    else -> OsApplianceInstallerView(state, viewModel)
                }
                StudioView.STORAGE_MESH -> when (selectedSubTab) {
                    1 -> TorMeshGatewayView(state, viewModel)
                    else -> DecentralizedStorageView(state, viewModel)
                }
                StudioView.QUALITY_SECURITY -> when (selectedSubTab) {
                    1 -> ThingNextAuditView(state, viewModel)
                    else -> WorkflowSimulatorView(state, viewModel)
                }
                StudioView.ECOSYSTEM -> when (selectedSubTab) {
                    1 -> SovereignPricingEngineView(state, viewModel)
                    else -> MarketplaceView(state, viewModel)
                }
            }
        }
    }
}

@Composable
private fun StudioHubSubTabBar(
    view: StudioView,
    tabs: List<String>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CanvasDeep),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) VTableCyan.copy(alpha = 0.2f) else PanelBg)
                        .border(
                            width = 1.dp,
                            color = if (selected) VTableCyan else BorderSlate,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .clickable { onSelectTab(idx) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("studio_subtab_${view.routeId}_$idx"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) VTableCyan else TextMuted,
                        maxLines = 1,
                    )
                }
            }
        }
        HorizontalDivider(color = BorderSlate)
    }
}

@Composable
internal fun AdrExportModal(
    markdown: String,
    onDismiss: () -> Unit,
    onPinToS3: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            shape = RoundedCornerShape(16.dp),
            color = PanelElevated,
            border = BorderStroke(1.dp, VTableCyan.copy(alpha = 0.5f)),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ADR-001..039 & LLD-01..36 Export", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Authoritative Markdown specification bundle", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close_modal), tint = TextPrimary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(markdown))
                            copied = true
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VTableCyan, contentColor = CanvasDeep),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (copied) "Copied!" else "Copy Markdown")
                    }
                    OutlinedButton(
                        onClick = { onPinToS3(markdown) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp), tint = SlotEmerald)
                        Spacer(Modifier.width(6.dp))
                        Text("Pin Bundle to S3", color = SlotEmerald)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CanvasDeep)
                        .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(
                        text = markdown,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = ConsoleCyan,
                    )
                }
            }
        }
    }
}
