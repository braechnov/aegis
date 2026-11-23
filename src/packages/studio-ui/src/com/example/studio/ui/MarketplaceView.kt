package com.example.studio.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aegis.boot.ItsmPluginDefinition
import com.example.aegis.boot.ItsmPluginTier
import com.example.aegis.boot.PluginVersionRelease
import com.example.studio.kernel.VTableHotSwapReceipt
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.ConsoleCyan
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTvMode
import com.example.ui.theme.ParentViolet
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan

private enum class MarketplaceFilter(val label: String) {
    ALL("All Packs"),
    COMMUNITY("Community"),
    PRO("Pro"),
    ENTERPRISE("Enterprise"),
    INSTALLED("Mounted Live"),
}

/**
 * Channel 19: ServiceNow-Rival Plugin Marketplace & Live VTable Hot-Swap.
 * Lists signed `@aegis-itsm` plugin packs with expandable semver release histories and
 * one-click atomic VTable hot-swap / rollback in the live `PiumartaKernel` runtime.
 */
@Composable
fun MarketplaceView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(MarketplaceFilter.ALL) }
    var enforceLicenceGate by rememberSaveable { mutableStateOf(false) }
    val expandedHistory = remember { mutableStateMapOf<String, Boolean>() }

    val filteredPlugins = remember(state.itsmPlugins, searchQuery, activeFilter, state.installedPluginVersions) {
        val q = searchQuery.trim().lowercase()
        state.itsmPlugins.filter { plugin ->
            val matchesFilter = when (activeFilter) {
                MarketplaceFilter.ALL -> true
                MarketplaceFilter.COMMUNITY -> plugin.tier == ItsmPluginTier.COMMUNITY
                MarketplaceFilter.PRO -> plugin.tier == ItsmPluginTier.PRO
                MarketplaceFilter.ENTERPRISE -> plugin.tier == ItsmPluginTier.ENTERPRISE
                MarketplaceFilter.INSTALLED -> plugin.pluginId in state.installedPluginVersions
            }
            val matchesQuery = q.isEmpty() ||
                plugin.pluginId.lowercase().contains(q) ||
                plugin.displayName.lowercase().contains(q) ||
                plugin.targetVTableName.lowercase().contains(q) ||
                plugin.summary.lowercase().contains(q) ||
                plugin.spotNamespaces.any { it.lowercase().contains(q) }
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("marketplace_view"),
        contentPadding = PaddingValues(if (isTv) 20.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Plugin Marketplace & Live VTable Hot-Swap",
                subtitle = "Install, upgrade, or roll back signed @aegis-itsm packs via zero-downtime PiumartaKernel vtable pointer swaps",
                badge = "EPOCH #${state.kernelSnapshot.epoch}",
                badgeColor = SlotEmerald,
            )
        }

        // Live runtime telemetry strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile(
                    label = "Kernel Epoch",
                    value = "#${state.kernelSnapshot.epoch}",
                    accent = VTableCyan,
                    modifier = Modifier.width(136.dp),
                )
                MetricTile(
                    label = "Mounted Packs",
                    value = "${state.installedPluginVersions.size}/${state.itsmPlugins.size}",
                    accent = SlotEmerald,
                    modifier = Modifier.width(148.dp),
                )
                MetricTile(
                    label = "Live Hot-Swaps",
                    value = "${state.hotSwapReceipts.size}",
                    accent = ParentViolet,
                    modifier = Modifier.width(142.dp),
                )
                MetricTile(
                    label = "Total VTables",
                    value = "${state.kernelSnapshot.totalVTables}",
                    accent = AmberWarn,
                    modifier = Modifier.width(142.dp),
                )
            }
        }

        // P10 Open-Standard Export/Import Interchange (JSON-LD / W3C PROV-O / ServiceNow / Foundry)
        item {
            OpenInteropInterchangeCard(state = state, viewModel = viewModel)
        }

        // Search, filter chips, and licence-gate toggle
        item {
            StudioCard(accentColor = VTableCyan.copy(alpha = 0.4f)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("marketplace_search_input"),
                    singleLine = true,
                    label = { Text("Search plugins, SPOT namespaces, or VTables...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search marketplace plugins",
                            tint = VTableCyan,
                        )
                    },
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MarketplaceFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("marketplace_filter_${filter.name.lowercase()}"),
                            label = { Text(filter.label) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enforce Ed25519 Licence Gate",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (enforceLicenceGate) {
                                val lic = state.activeCustomerLicence
                                if (lic != null) "Active licence: ${lic.orgName} (${lic.tier.label})"
                                else "No active org licence selected — mint one in Channel 17"
                            } else {
                                "Founder direct hot-swap enabled (instant one-click install & rollback)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (enforceLicenceGate && state.activeCustomerLicence == null) AmberWarn else TextMuted,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Switch(
                            checked = enforceLicenceGate,
                            onCheckedChange = { enforceLicenceGate = it },
                            modifier = Modifier.testTag("marketplace_licence_gate_switch"),
                        )
                        OutlinedButton(
                            onClick = { viewModel.selectView(StudioView.ECOSYSTEM, subTabIndex = 1) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("marketplace_open_licence_minter"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Licences", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Plugin cards
        if (filteredPlugins.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        text = "No plugins match \"$searchQuery\" under ${activeFilter.label}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                    )
                }
            }
        } else {
            items(filteredPlugins, key = { it.pluginId }) { plugin ->
                val mountedVersion = state.installedPluginVersions[plugin.pluginId]
                val isHistoryOpen = expandedHistory[plugin.pluginId] ?: false
                MarketplacePluginCard(
                    plugin = plugin,
                    mountedVersion = mountedVersion,
                    isHistoryOpen = isHistoryOpen,
                    onToggleHistory = { expandedHistory[plugin.pluginId] = !isHistoryOpen },
                    onInstallLatest = {
                        viewModel.hotSwapMarketplacePlugin(
                            pluginId = plugin.pluginId,
                            targetVersion = plugin.version,
                            requireLicenceCheck = enforceLicenceGate,
                        )
                    },
                    onHotSwapVersion = { targetVer ->
                        viewModel.hotSwapMarketplacePlugin(
                            pluginId = plugin.pluginId,
                            targetVersion = targetVer,
                            requireLicenceCheck = enforceLicenceGate,
                        )
                    },
                    onProbeLive = { viewModel.probeInstalledPluginVTable(plugin.pluginId) },
                    onInspectVTable = {
                        viewModel.selectVTable(plugin.targetVTableName)
                        viewModel.selectView(StudioView.KERNEL_CONTROL, subTabIndex = 0)
                    },
                )
            }
        }

        // Live dispatch probe output (if available)
        state.lastPluginProbeOutput?.let { probeOut ->
            item {
                StudioCard(accentColor = SlotEmerald.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Latest Live VTable Dispatch Output",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        StatusPill("LIVE SEND", SlotEmerald)
                    }
                    Spacer(Modifier.height(8.dp))
                    MonoCodeBlock(text = probeOut, textColor = SlotEmerald)
                }
            }
        }

        // Live VTable Hot-Swap Audit Feed
        item {
            HotSwapAuditFeedCard(
                receipts = state.hotSwapReceipts,
                lastDetail = state.lastLicenceCheckDetail,
                onInspectVTable = { vtName ->
                    viewModel.selectVTable(vtName)
                    viewModel.selectView(StudioView.KERNEL_CONTROL, subTabIndex = 0)
                },
            )
        }
    }
}

@Composable
private fun MarketplacePluginCard(
    plugin: ItsmPluginDefinition,
    mountedVersion: String?,
    isHistoryOpen: Boolean,
    onToggleHistory: () -> Unit,
    onInstallLatest: () -> Unit,
    onHotSwapVersion: (String) -> Unit,
    onProbeLive: () -> Unit,
    onInspectVTable: () -> Unit,
) {
    val tierColor = when (plugin.tier) {
        ItsmPluginTier.COMMUNITY -> SlotEmerald
        ItsmPluginTier.PRO -> VTableCyan
        ItsmPluginTier.ENTERPRISE -> ParentViolet
    }
    val isMounted = mountedVersion != null
    val hasUpgrade = isMounted && mountedVersion != plugin.version
    val cardAccent = when {
        hasUpgrade -> AmberWarn.copy(alpha = 0.65f)
        isMounted -> SlotEmerald.copy(alpha = 0.55f)
        else -> BorderSlate
    }

    StudioCard(
        accentColor = cardAccent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("marketplace_card_${plugin.slug}"),
    ) {
        // Header row: Plugin Name + Tier & Live status badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plugin.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "${plugin.pluginId}  ·  latest v${plugin.version}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = ConsoleCyan,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StatusPill(
                    text = if (plugin.annualUsd == 0) "FREE" else "$${plugin.annualUsd}/yr",
                    color = tierColor,
                )
                StatusPill(
                    text = when {
                        hasUpgrade -> "LIVE v$mountedVersion -> v${plugin.version}"
                        isMounted -> "LIVE v$mountedVersion"
                        else -> "NOT MOUNTED"
                    },
                    color = when {
                        hasUpgrade -> AmberWarn
                        isMounted -> SlotEmerald
                        else -> TextMuted
                    },
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = plugin.summary,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )

        Spacer(Modifier.height(8.dp))

        // Target VTable + SPOT namespaces + workflows metadata pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill("vt: ${plugin.targetVTableName}", VTableCyan)
            plugin.spotNamespaces.forEach { spot ->
                StatusPill(spot, ParentViolet)
            }
            StatusPill("${plugin.workflows.size} workflows", TextMuted)
            StatusPill("${plugin.versionHistory.size} releases", TextMuted)
        }

        Spacer(Modifier.height(12.dp))

        // Primary one-click Install / Upgrade / Hot-Swap action bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val ctaLabel = when {
                !isMounted -> "Install & Hot-Swap v${plugin.version}"
                hasUpgrade -> "Upgrade VTable -> v${plugin.version}"
                else -> "Re-Swap v${plugin.version}"
            }
            val ctaColor = when {
                !isMounted -> VTableCyan
                hasUpgrade -> AmberWarn
                else -> SlotEmerald
            }

            Button(
                onClick = onInstallLatest,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("marketplace_install_${plugin.slug}"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ctaColor,
                    contentColor = CanvasDeep,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(ctaLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }

            if (isMounted) {
                OutlinedButton(
                    onClick = onProbeLive,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("marketplace_probe_${plugin.slug}"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = SlotEmerald,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Probe #execute", fontSize = 12.sp, color = TextPrimary)
                }

                OutlinedButton(
                    onClick = onInspectVTable,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("marketplace_inspect_${plugin.slug}"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = VTableCyan,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Inspect VTable", fontSize = 12.sp, color = TextPrimary)
                }
            }

            TextButton(
                onClick = onToggleHistory,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("marketplace_history_${plugin.slug}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = VTableCyan,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isHistoryOpen) "Hide History" else "Version History (${plugin.versionHistory.size})",
                    fontSize = 12.sp,
                    color = VTableCyan,
                )
                Icon(
                    imageVector = if (isHistoryOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = VTableCyan,
                )
            }
        }

        // Expandable semver release history with per-version hot-swap & rollback
        AnimatedVisibility(visible = isHistoryOpen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "SIGNED RELEASE HISTORY · ${plugin.targetVTableName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    fontFamily = JetBrainsMonoFontFamily,
                )
                plugin.versionHistory.forEachIndexed { idx, release ->
                    VersionReleaseRow(
                        pluginSlug = plugin.slug,
                        release = release,
                        isLatest = idx == 0,
                        isActive = mountedVersion == release.version,
                        isRollback = mountedVersion != null && mountedVersion != release.version &&
                            compareSemver(release.version, mountedVersion) < 0,
                        onSwapClick = { onHotSwapVersion(release.version) },
                    )
                }
            }
        }
    }
}

@Composable
private fun VersionReleaseRow(
    pluginSlug: String,
    release: PluginVersionRelease,
    isLatest: Boolean,
    isActive: Boolean,
    isRollback: Boolean,
    onSwapClick: () -> Unit,
) {
    val borderColor = if (isActive) SlotEmerald.copy(alpha = 0.6f) else BorderSlate
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CanvasDeep)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "v${release.version}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (isActive) SlotEmerald else TextPrimary,
                    )
                    Text(
                        text = release.releasedAt,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TextMuted,
                    )
                    if (isActive) StatusPill("MOUNTED", SlotEmerald)
                    if (isLatest) StatusPill("LATEST", VTableCyan)
                    if (release.breakingChange) StatusPill("BREAKING", CoralDanger)
                }

                OutlinedButton(
                    onClick = onSwapClick,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("marketplace_swap_${pluginSlug}_${release.version}"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.Verified else Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = when {
                            isActive -> SlotEmerald
                            isRollback -> AmberWarn
                            else -> VTableCyan
                        },
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            isActive -> "Re-Swap"
                            isRollback -> "Rollback"
                            else -> "Hot-Swap"
                        },
                        fontSize = 11.sp,
                        color = TextPrimary,
                    )
                }
            }

            Text(
                text = release.changelog,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
            )

            Text(
                text = "Selectors: ${release.vtableSelectors.joinToString(" · ") { "#$it" }}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = ConsoleCyan,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HotSwapAuditFeedCard(
    receipts: List<VTableHotSwapReceipt>,
    lastDetail: String?,
    onInspectVTable: (String) -> Unit,
) {
    StudioCard(accentColor = ParentViolet.copy(alpha = 0.5f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live Runtime VTable Hot-Swap Audit Feed",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "In-place PiumartaVTable selector rebinding · pointer identity preserved · epoch cache invalidation",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
            StatusPill("${receipts.size} SWAPS", ParentViolet)
        }

        if (!lastDetail.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            MonoCodeBlock(
                text = lastDetail,
                textColor = if (lastDetail.startsWith("BLOCKED")) CoralDanger else ConsoleCyan,
            )
        }

        Spacer(Modifier.height(10.dp))

        if (receipts.isEmpty()) {
            Text(
                text = "Click Install on any plugin above to trigger an atomic VTable hot-swap.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                receipts.take(6).forEach { r ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CanvasDeep)
                            .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${r.vtableName}  (${r.previousVersion ?: "cold"} -> v${r.newVersion})",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = SlotEmerald,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { onInspectVTable(r.vtableName) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Inspect", fontSize = 11.sp, color = VTableCyan)
                                }
                            }
                            Text(
                                text = "${r.pluginId} · epoch ${r.previousEpoch} -> ${r.newEpoch} · selectors=${r.boundSelectors.joinToString(",") { "#$it" }}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = TextMuted,
                            )
                            Text(
                                text = "probe: ${r.liveProbeOutput}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = ConsoleCyan,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun compareSemver(a: String, b: String): Int {
    val pa = a.split(".").map { it.toIntOrNull() ?: 0 }
    val pb = b.split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(pa.size, pb.size)) {
        val diff = pa.getOrElse(i) { 0 } - pb.getOrElse(i) { 0 }
        if (diff != 0) return diff
    }
    return 0
}
