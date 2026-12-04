package com.example.aegis.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.aegis.viewmodel.AegisPrimaryView
import com.example.aegis.viewmodel.AegisUiState
import com.example.aegis.viewmodel.AegisViewModel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.navigation.AegisAdminAreaNavItem
import com.example.navigation.AegisCollapsedSidebarRail
import com.example.navigation.AegisDomainSubBar
import com.example.navigation.AegisNavDestination
import com.example.navigation.AegisNavDomain
import com.example.navigation.AegisNavModule
import com.example.navigation.AegisNavigationCatalog
import com.example.navigation.AegisNavigationColors
import com.example.navigation.AegisSharedNavigationSidebar
import com.example.runtime.AdminAreaDefinition
import com.example.studio.ui.EmbeddedCopilotPane
import com.example.studio.ui.EmbeddedStudioPane
import com.example.studio.ui.FullScreenTvStudioOverlay
import com.example.studio.ui.StudioView
import com.example.studio.ui.TvBroadcastControlDialog
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import kotlinx.coroutines.launch

/**
 * Unified root responsive workbench hosting all 16 primary Aegis modules organized
 * into 4 logical domains (Kernel, Storage, Workflows, SDLC) via [AegisSharedNavigationSidebar],
 * with sidebar collapsed state, expanded domain accordions, and scroll position persisted
 * across view switches and restarts.
 */
@Composable
fun AegisWorkbenchApp(
    onThemeChanged: (Boolean) -> Unit = {},
    viewModel: AegisViewModel = viewModel(),
    studioViewModel: StudioViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val studioState by studioViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.darkTheme, studioState.isTvMode) {
        onThemeChanged(state.darkTheme || studioState.isTvMode)
    }

    if (studioState.isTvMode) {
        FullScreenTvStudioOverlay(
            state = studioState,
            viewModel = studioViewModel,
        )
        return
    }

    val activeStudioSubTab = studioState.activeSubTabByView[studioState.activeView] ?: 0
    val activeModuleId = AegisNavigationCatalog.resolveActiveModuleId(
        primaryViewId = state.activeView.id,
        studioRouteId = studioState.activeView.routeId,
        studioSubTabIndex = activeStudioSubTab,
    )
    val activeModule = AegisNavigationCatalog.findById(activeModuleId)
        ?: AegisNavigationCatalog.primaryModules.first()
    val activeDomain = activeModule.domain

    val canHandleBack = (state.activeView == AegisPrimaryView.STUDIO && studioState.navigationHistory.isNotEmpty()) ||
        state.isCopilotDocked ||
        state.activeView != AegisPrimaryView.WORKSHOP_SPOT

    BackHandler(enabled = canHandleBack) {
        when {
            state.activeView == AegisPrimaryView.STUDIO && studioState.navigationHistory.isNotEmpty() -> {
                studioViewModel.navigateBack()
            }
            state.isCopilotDocked -> {
                viewModel.setCopilotDocked(false)
            }
            state.activeView != AegisPrimaryView.WORKSHOP_SPOT -> {
                viewModel.selectPrimaryView(AegisPrimaryView.WORKSHOP_SPOT)
            }
        }
    }

    val navigateToModule: (AegisNavModule) -> Unit = { module ->
        viewModel.recordModuleVisit(module.domain, module.id)
        when (val dest = module.destination) {
            is AegisNavDestination.Workbench -> {
                val targetView = AegisPrimaryView.entries.firstOrNull { it.id == dest.primaryViewId }
                    ?: AegisPrimaryView.WORKSHOP_SPOT
                viewModel.selectPrimaryView(targetView)
            }
            is AegisNavDestination.Studio -> {
                val targetStudio = StudioView.entries.firstOrNull { it.routeId == dest.routeId }
                    ?: StudioView.OVERVIEW
                studioViewModel.selectView(targetStudio, subTabIndex = dest.subTabIndex)
                if (targetStudio == StudioView.COPILOT) {
                    viewModel.selectPrimaryView(AegisPrimaryView.COPILOT)
                } else {
                    viewModel.selectPrimaryView(AegisPrimaryView.STUDIO)
                }
            }
        }
    }

    val navigateToDomain: (AegisNavDomain) -> Unit = { domain ->
        val domainModules = AegisNavigationCatalog.modulesForDomain(domain)
        val rememberedId = state.lastModuleByDomain[domain]
        val target = domainModules.firstOrNull { it.id == rememberedId }
            ?: domainModules.first()
        navigateToModule(target)
    }

    AegisTheme(darkTheme = state.darkTheme) {
        val palette = LocalAegisPalette.current
        val navColors = AegisNavigationColors(
            surface = palette.surface,
            surfaceSubtle = palette.surfaceSubtle,
            activeContainer = palette.accentSubtle,
            activeAccent = palette.accent,
            primaryText = palette.inkPrimary,
            mutedText = palette.inkMuted,
            hairline = palette.hairline,
            itemShape = AegisCardShape,
            monoFontFamily = RobotoMonoFontFamily,
        )
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val sidebarScrollState = rememberScrollState(initial = state.sidebarState.scrollOffsetPx)
        val scope = rememberCoroutineScope()
        val adminAreaNavItems = remember(studioState.adminAreas) {
            studioState.adminAreas.map { area ->
                AegisAdminAreaNavItem(
                    areaId = area.id,
                    tableName = area.tableName,
                    label = area.label,
                    instanceCount = area.instances.size,
                )
            }
        }
        val onSelectAdminAreaFromNav: (String) -> Unit = { areaId ->
            studioViewModel.selectAdminArea(areaId)
            viewModel.selectPrimaryView(AegisPrimaryView.ADMIN_BROWSER)
        }

        val dynamicSubtitleFor: (AegisNavModule) -> String = { mod ->
            if (mod.id == "copilot") {
                "${studioState.selectedRole.label.lowercase()} · ${studioState.threads.size} threads"
            } else {
                mod.subtitle
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvasBg)
                .displayCutoutPadding(),
        ) {
            val isExpanded = maxWidth >= 840.dp
            val supportsDockedCopilot = maxWidth >= 1080.dp

            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    if (state.sidebarState.isCollapsed) {
                        AegisCollapsedSidebarRail(
                            activeDomain = activeDomain,
                            colors = navColors,
                            onExpandSidebar = { viewModel.setSidebarCollapsed(false) },
                            onSelectDomain = navigateToDomain,
                            modifier = Modifier
                                .width(64.dp)
                                .fillMaxHeight(),
                        )
                    } else {
                        AegisSharedNavigationSidebar(
                            title = "aegis cloud console",
                            subtitle = "gcp m3 · aegis admin tables & vtables",
                            modules = AegisNavigationCatalog.primaryModules,
                            activeModuleId = activeModuleId,
                            sidebarState = state.sidebarState,
                            colors = navColors,
                            onSelectModule = navigateToModule,
                            onToggleDomain = { viewModel.toggleSidebarDomain(it) },
                            onScrollOffsetChanged = { viewModel.updateSidebarScrollOffset(it) },
                            scrollState = sidebarScrollState,
                            showCollapseButton = true,
                            onToggleCollapse = { viewModel.toggleSidebarCollapsed() },
                            dynamicSubtitleFor = dynamicSubtitleFor,
                            adminAreas = adminAreaNavItems,
                            selectedAdminAreaId = studioState.selectedAdminAreaId,
                            onSelectAdminArea = onSelectAdminAreaFromNav,
                            footerContent = { AegisSidebarTelemetryFooter(state) },
                            modifier = Modifier
                                .width(284.dp)
                                .fillMaxHeight(),
                        )
                    }
                    VerticalDivider(thickness = 1.dp, color = palette.hairline)
                    AegisMainPane(
                        state = state,
                        studioState = studioState,
                        activeModule = activeModule,
                        navColors = navColors,
                        viewModel = viewModel,
                        studioViewModel = studioViewModel,
                        showMenuIcon = false,
                        showBottomNav = false,
                        supportsDockedCopilot = supportsDockedCopilot,
                        onOpenDrawer = {},
                        onSelectModule = navigateToModule,
                        onSelectDomain = navigateToDomain,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = palette.surface,
                            modifier = Modifier.width(300.dp),
                        ) {
                            AegisSharedNavigationSidebar(
                                title = "aegis cloud console",
                                subtitle = "gcp m3 · aegis admin tables & vtables",
                                modules = AegisNavigationCatalog.primaryModules,
                                activeModuleId = activeModuleId,
                                sidebarState = state.sidebarState,
                                colors = navColors,
                                onSelectModule = { mod ->
                                    navigateToModule(mod)
                                    scope.launch { drawerState.close() }
                                },
                                onToggleDomain = { viewModel.toggleSidebarDomain(it) },
                                onScrollOffsetChanged = { viewModel.updateSidebarScrollOffset(it) },
                                scrollState = sidebarScrollState,
                                showCollapseButton = false,
                                dynamicSubtitleFor = dynamicSubtitleFor,
                                adminAreas = adminAreaNavItems,
                                selectedAdminAreaId = studioState.selectedAdminAreaId,
                                onSelectAdminArea = { areaId ->
                                    onSelectAdminAreaFromNav(areaId)
                                    scope.launch { drawerState.close() }
                                },
                                footerContent = { AegisSidebarTelemetryFooter(state) },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding(),
                            )
                        }
                    },
                ) {
                    AegisMainPane(
                        state = state,
                        studioState = studioState,
                        activeModule = activeModule,
                        navColors = navColors,
                        viewModel = viewModel,
                        studioViewModel = studioViewModel,
                        showMenuIcon = true,
                        showBottomNav = true,
                        supportsDockedCopilot = false,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onSelectModule = navigateToModule,
                        onSelectDomain = navigateToDomain,
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    )
                }
            }

            if (studioState.showTvBroadcastModal) {
                TvBroadcastControlDialog(
                    state = studioState,
                    viewModel = studioViewModel,
                    onDismiss = { studioViewModel.setTvBroadcastModalVisible(false) },
                )
            }
        }
    }
}

@Composable
private fun AegisSidebarTelemetryFooter(state: AegisUiState) {
    val palette = LocalAegisPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "kernel & s3 status",
            style = AegisMonoSmallStyle,
            color = palette.inkMuted,
        )
        AegisKeyValueRow(
            key = "VTS-46..48",
            value = "${state.vts46To48Results.count { it.passed }}/${state.vts46To48Results.size} pass",
            valueColor = palette.pass,
        )
        AegisKeyValueRow(
            key = "VTS-01..45",
            value = "${state.vts01To45Results.count { it.passed }}/${state.vts01To45Results.size} pass",
            valueColor = palette.pass,
        )
        AegisKeyValueRow(
            key = "s3 bucket",
            value = if (state.s3Config.isConfigured) state.s3Config.bucket else "local mirror",
        )
        AegisKeyValueRow(
            key = "sovereign os",
            value = state.sovereignBridge?.let { "${it.vfsMountPath} (${it.mountedVTables.size} vts)" } ?: "mounting",
            valueColor = palette.pass,
        )
        AegisKeyValueRow(
            key = "sdlc P0..P5",
            value = "${state.buildPhases.count { it.status == "verified" }}/${state.buildPhases.size} verified",
            valueColor = palette.pass,
        )
    }
}

@Composable
private fun AegisMainPane(
    state: AegisUiState,
    studioState: StudioUiState,
    activeModule: AegisNavModule,
    navColors: AegisNavigationColors,
    viewModel: AegisViewModel,
    studioViewModel: StudioViewModel,
    showMenuIcon: Boolean,
    showBottomNav: Boolean,
    supportsDockedCopilot: Boolean,
    onOpenDrawer: () -> Unit,
    onSelectModule: (AegisNavModule) -> Unit,
    onSelectDomain: (AegisNavDomain) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAegisPalette.current
    val headerTitle = activeModule.title.lowercase()
    val headerSubtitle = when (state.activeView) {
        AegisPrimaryView.STUDIO ->
            "${activeModule.domain.label.lowercase()} · ch ${studioState.activeView.channel.toString().padStart(2, '0')} · aegis studio"
        AegisPrimaryView.COPILOT ->
            "workflows · ${studioState.selectedRole.label.lowercase()} · ${studioState.selectedModel.displayName.lowercase()}"
        else ->
            "${activeModule.domain.label.lowercase()} · RULES-001 · ${state.genesisResult?.stage1Hash ?: "epoch0"}"
    }
    val copilotHighlighted = state.activeView == AegisPrimaryView.COPILOT ||
        (supportsDockedCopilot && state.isCopilotDocked)

    Column(modifier = modifier.background(palette.canvasBg)) {
        // Unified hairline top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (showMenuIcon) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("aegis_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = stringResource(R.string.cd_nav_menu),
                            tint = palette.inkPrimary,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = headerSubtitle,
                        style = AegisMonoSmallStyle,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val activeAdminArea: AdminAreaDefinition? = studioState.adminAreas.firstOrNull {
                    it.id == studioState.selectedAdminAreaId
                } ?: studioState.adminAreas.firstOrNull()
                var showAdminAreaMenu by remember { mutableStateOf(false) }

                if (activeAdminArea != null) {
                    Box {
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .background(palette.accentSubtle, AegisCardShape)
                                .border(1.dp, palette.accent.copy(alpha = 0.45f), AegisCardShape)
                                .clickable { showAdminAreaMenu = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("appbar_admin_area_picker"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TableChart,
                                contentDescription = stringResource(R.string.cd_admin_area_picker),
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = activeAdminArea.tableName,
                                style = AegisMonoSmallStyle,
                                color = palette.accent,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = showAdminAreaMenu,
                            onDismissRequest = { showAdminAreaMenu = false },
                        ) {
                            studioState.adminAreas.forEach { area ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${area.label} · ${area.tableName} (${area.instances.size})")
                                    },
                                    onClick = {
                                        showAdminAreaMenu = false
                                        studioViewModel.selectAdminArea(area.id)
                                        if (area.id == "area_tableau") {
                                            viewModel.selectPrimaryView(AegisPrimaryView.TABLEAU_BI)
                                        } else {
                                            viewModel.selectPrimaryView(AegisPrimaryView.ADMIN_BROWSER)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = { viewModel.selectPrimaryView(AegisPrimaryView.TABLEAU_BI) },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("aegis_tableau_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = stringResource(R.string.cd_nav_tableau),
                        tint = if (state.activeView == AegisPrimaryView.TABLEAU_BI) palette.accent else palette.inkSecondary,
                    )
                }
                IconButton(
                    onClick = { studioViewModel.setTvBroadcastModalVisible(true) },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("aegis_tv_hub_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tv,
                        contentDescription = stringResource(R.string.cd_tv_hub),
                        tint = if (studioState.tvServerStatus.isRunning) palette.pass else palette.accent,
                    )
                }
                IconButton(
                    onClick = {
                        if (supportsDockedCopilot && state.activeView != AegisPrimaryView.COPILOT) {
                            viewModel.toggleCopilotDock()
                        } else {
                            viewModel.toggleCopilotFullView()
                        }
                    },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("aegis_copilot_toggle_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = stringResource(R.string.cd_toggle_copilot),
                        tint = if (copilotHighlighted) palette.accent else palette.inkSecondary,
                    )
                }
                IconButton(
                    onClick = { viewModel.syncDualLedgerToS3() },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("aegis_s3_sync_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = stringResource(R.string.cd_s3_sync),
                        tint = if (state.s3Config.isConfigured) palette.accent else palette.inkSecondary,
                    )
                }
                IconButton(
                    onClick = { viewModel.toggleDarkTheme() },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("aegis_theme_toggle_button"),
                ) {
                    Icon(
                        imageVector = if (state.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = stringResource(R.string.cd_theme_toggle),
                        tint = palette.inkPrimary,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        // Exposed Table Instances App Bar Strip (Aegis admin table instances surfaced directly in App Bar)
        val exposedArea = studioState.adminAreas.firstOrNull { it.id == studioState.selectedAdminAreaId }
            ?: studioState.adminAreas.firstOrNull()
        if (exposedArea != null && exposedArea.instances.isNotEmpty()) {
            AegisAdminInstancesAppBarStrip(
                area = exposedArea,
                selectedInstanceId = studioState.selectedTableInstanceId,
                onSelectInstance = { instId ->
                    studioViewModel.selectAdminTableInstance(exposedArea.id, instId)
                    if (exposedArea.id == "area_tableau") {
                        val platId = instId.removePrefix("tableau-")
                        studioViewModel.selectTableauPlatform(com.example.runtime.TableauClientPlatform.parse(platId))
                        viewModel.selectPrimaryView(AegisPrimaryView.TABLEAU_BI)
                    } else {
                        viewModel.selectPrimaryView(AegisPrimaryView.ADMIN_BROWSER)
                    }
                },
            )
        }

        // Shared 1-tap domain sibling switcher bar across all 4 domains
        AegisDomainSubBar(
            domain = activeModule.domain,
            modules = AegisNavigationCatalog.modulesForDomain(activeModule.domain),
            activeModuleId = activeModule.id,
            colors = navColors,
            onSelectModule = onSelectModule,
        )

        // Main workspace content (optionally split with docked Copilot on wide screens)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                when (state.activeView) {
                    AegisPrimaryView.COPILOT -> {
                        EmbeddedCopilotPane(
                            state = studioState,
                            viewModel = studioViewModel,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    AegisPrimaryView.STUDIO -> {
                        EmbeddedStudioPane(
                            state = studioState,
                            viewModel = studioViewModel,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 980.dp),
                            ) {
                                when (state.activeView) {
                                    AegisPrimaryView.WORKSHOP_SPOT -> AegisWorkshopAndSpotView(state, viewModel)
                                    AegisPrimaryView.ADMIN_BROWSER -> AegisAdminBrowserView(studioState, studioViewModel)
                                    AegisPrimaryView.TABLEAU_BI -> AegisTableauUnifiedView(studioState, studioViewModel)
                                    AegisPrimaryView.DOC_STORE -> AegisDocStoreTreeView(state, viewModel)
                                    AegisPrimaryView.STANDARDS -> AegisStandardsLibraryView(state, viewModel)
                                    AegisPrimaryView.ADR_REGISTRY -> AegisAdrRegistryView(state, viewModel)
                                    AegisPrimaryView.GENESIS_ROUTE_MAP -> AegisGenesisRouteMapView(state, viewModel)
                                    AegisPrimaryView.RIPPLE_AUDIT -> AegisRippleAuditLogView(state, viewModel)
                                    AegisPrimaryView.COPILOT, AegisPrimaryView.STUDIO -> Unit
                                }
                                Spacer(Modifier.height(24.dp))
                            }
                        }
                    }
                }
            }

            if (supportsDockedCopilot && state.isCopilotDocked && state.activeView != AegisPrimaryView.COPILOT) {
                VerticalDivider(thickness = 1.dp, color = palette.hairline)
                EmbeddedCopilotPane(
                    state = studioState,
                    viewModel = studioViewModel,
                    showDockedHeader = true,
                    onCloseDock = { viewModel.setCopilotDocked(false) },
                    modifier = Modifier
                        .width(380.dp)
                        .fillMaxHeight()
                        .testTag("aegis_docked_copilot_pane"),
                )
            }
        }

        // Compact mobile bottom bar aligned 1-to-1 with the 4 domains (Kernel, Storage, Workflows, SDLC)
        if (showBottomNav) {
            AegisDomainBottomBar(
                activeDomain = activeModule.domain,
                onSelectDomain = onSelectDomain,
            )
        }
    }
}

@Composable
private fun AegisDomainBottomBar(
    activeDomain: AegisNavDomain,
    onSelectDomain: (AegisNavDomain) -> Unit,
) {
    val palette = LocalAegisPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AegisNavDomain.entries.forEach { domain ->
                val selected = domain == activeDomain
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                        .background(if (selected) palette.accentSubtle else palette.surface, AegisCardShape)
                        .border(
                            width = 1.dp,
                            color = if (selected) palette.accent else palette.surface,
                            shape = AegisCardShape,
                        )
                        .clickable { onSelectDomain(domain) }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag("bottom_nav_${domain.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = domain.icon,
                        contentDescription = domain.label,
                        tint = if (selected) palette.accent else palette.inkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = domain.shortLabel.lowercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) palette.accent else palette.inkMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun AegisAdminInstancesAppBarStrip(
    area: AdminAreaDefinition,
    selectedInstanceId: String,
    onSelectInstance: (String) -> Unit,
) {
    val palette = LocalAegisPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface)
            .testTag("appbar_table_instances_strip"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${area.tableName} instances:",
                style = AegisMonoSmallStyle,
                color = palette.inkMuted,
                modifier = Modifier.padding(end = 2.dp),
            )
            area.instances.forEach { inst ->
                val selected = inst.recordId == selectedInstanceId
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .background(
                            color = if (selected) palette.accentSubtle else palette.surfaceSubtle,
                            shape = AegisCardShape,
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) palette.accent else palette.hairline,
                            shape = AegisCardShape,
                        )
                        .clickable { onSelectInstance(inst.recordId) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("appbar_instance_${inst.recordId}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = inst.title,
                        style = AegisMonoSmallStyle,
                        color = if (selected) palette.accent else palette.inkPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = inst.stateBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) palette.accent else palette.inkMuted,
                        maxLines = 1,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
    }
}

