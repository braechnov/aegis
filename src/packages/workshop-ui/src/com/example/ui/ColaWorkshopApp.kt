package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.WorkshopTopBar
import com.example.ui.screens.CachesScreen
import com.example.ui.screens.GeminiAssistantSheet
import com.example.ui.screens.GraphScreen
import com.example.ui.screens.InspectorScreen
import com.example.ui.screens.MetaIIScreen
import com.example.ui.screens.ScratchpadScreen
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.SurfaceBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan
import com.example.ui.theme.VTableCyanDark

private data class NavDestination(
    val tab: WorkshopTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(WorkshopTab.GRAPH, "Graph", Icons.Filled.AccountTree, Icons.Outlined.AccountTree, "nav_graph"),
    NavDestination(WorkshopTab.INSPECT, "Inspect", Icons.Filled.Memory, Icons.Outlined.Memory, "nav_inspect"),
    NavDestination(WorkshopTab.CACHES, "Caches", Icons.Filled.Speed, Icons.Outlined.Speed, "nav_caches"),
    NavDestination(WorkshopTab.CODE, "Code", Icons.Filled.Code, Icons.Outlined.Code, "nav_code"),
    NavDestination(WorkshopTab.META_II, "META II", Icons.Filled.Terminal, Icons.Outlined.Terminal, "nav_meta"),
)

@Composable
fun ColaWorkshopApp(
    viewModel: WorkshopViewModel = viewModel(),
    aiViewModel: AiViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val aiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showGeminiSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    if (state.activeTab != WorkshopTab.GRAPH) {
        BackHandler {
            viewModel.selectTab(WorkshopTab.GRAPH)
        }
    }

    if (showGeminiSheet) {
        GeminiAssistantSheet(
            aiState = aiState,
            snapshot = state.snapshot,
            telemetry = state.sendSiteTelemetry,
            onDismiss = { showGeminiSheet = false },
            onExplainRuntime = { q ->
                aiViewModel.explainRuntime(state.snapshot, state.sendSiteTelemetry, q)
            },
            onGenerateScratchpad = { req ->
                aiViewModel.generateStructuredArtifact(AiTargetMode.SCRATCHPAD, req)
            },
            onGenerateColaDsl = { req ->
                aiViewModel.generateStructuredArtifact(AiTargetMode.COLA_DSL, req)
            },
            onLoadAndRunScratchpad = { code ->
                viewModel.loadScratchpadPreset(code)
                viewModel.selectTab(WorkshopTab.CODE)
                viewModel.runScratchpad()
            },
            onLoadIntoMetaII = { dsl ->
                viewModel.updateMetaInput(dsl)
                viewModel.selectTab(WorkshopTab.META_II)
                viewModel.compileMetaII()
            },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(CanvasBg)) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            containerColor = CanvasBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding(),
                )
            },
            topBar = {
                WorkshopTopBar(
                    epoch = state.epoch,
                    onOpenGemini = { showGeminiSheet = true },
                    onResetRuntime = viewModel::resetRuntime,
                )
            },
            bottomBar = {
                if (!isExpanded) {
                    Column {
                        HorizontalDivider(color = BorderSlate)
                        NavigationBar(
                            containerColor = SurfaceBg,
                            tonalElevation = 0.dp,
                        ) {
                            NAV_DESTINATIONS.forEach { dest ->
                                val selected = state.activeTab == dest.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = VTableCyan,
                                        selectedTextColor = TextPrimary,
                                        indicatorColor = VTableCyanDark.copy(alpha = 0.35f),
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding(),
                ) {
                    NavigationRail(
                        containerColor = SurfaceBg,
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = state.activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = VTableCyan,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = VTableCyanDark.copy(alpha = 0.35f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                    VerticalDivider(color = BorderSlate)
                    // Split-pane: active tool on left, live Graph + Inspector companion on right
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            TabScreenContent(state, viewModel)
                        }
                        if (state.activeTab != WorkshopTab.GRAPH) {
                            VerticalDivider(color = BorderSlate)
                            Box(modifier = Modifier.width(420.dp).fillMaxHeight()) {
                                GraphScreen(
                                    snapshot = state.snapshot,
                                    selectedId = state.selectedObjectId,
                                    selectedDetails = state.selectedDetails,
                                    onSelectNode = viewModel::selectObject,
                                    onInspectNode = viewModel::openInspectorFor,
                                    onRunDemo = viewModel::runPoint3DDemo,
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    TabScreenContent(state, viewModel)
                }
            }
        }
    }
}

@Composable
private fun TabScreenContent(
    state: WorkshopUiState,
    viewModel: WorkshopViewModel,
) {
    when (state.activeTab) {
        WorkshopTab.GRAPH -> GraphScreen(
            snapshot = state.snapshot,
            selectedId = state.selectedObjectId,
            selectedDetails = state.selectedDetails,
            onSelectNode = viewModel::selectObject,
            onInspectNode = viewModel::openInspectorFor,
            onRunDemo = viewModel::runPoint3DDemo,
        )

        WorkshopTab.INSPECT -> InspectorScreen(
            nodes = state.snapshot.nodes,
            details = state.selectedDetails,
            onSelectObject = viewModel::selectObject,
            onUpdateSlot = viewModel::updateSlot,
            onSwizzleMethod = viewModel::swizzleMethod,
            onReparentVTable = viewModel::reparentVTable,
            onAllocateInstance = viewModel::allocateInstance,
            onSendMessage = viewModel::sendInspectMessage,
        )

        WorkshopTab.CACHES -> CachesScreen(
            currentEpoch = state.epoch,
            telemetry = state.sendSiteTelemetry,
            mutations = state.mutationLog,
            dispatches = state.dispatchLog,
        )

        WorkshopTab.CODE -> ScratchpadScreen(
            code = state.scratchpadCode,
            consoleOutput = state.consoleOutput,
            onCodeChange = viewModel::updateScratchpadCode,
            onLoadPreset = viewModel::loadScratchpadPreset,
            onRun = viewModel::runScratchpad,
        )

        WorkshopTab.META_II -> MetaIIScreen(
            grammar = state.metaGrammar,
            input = state.metaInput,
            output = state.metaOutput,
            assembly = state.metaAssembly,
            status = state.metaStatus,
            success = state.metaSuccess,
            fixedPointVerified = state.metaFixedPointVerified,
            onGrammarChange = viewModel::updateMetaGrammar,
            onInputChange = viewModel::updateMetaInput,
            onLoadColaDsl = viewModel::loadColaDslPreset,
            onLoadSelfHosting = viewModel::loadSelfHostingPreset,
            onCompile = viewModel::compileMetaII,
            onInject = viewModel::injectMetaOutputIntoRuntime,
        )
    }
}
