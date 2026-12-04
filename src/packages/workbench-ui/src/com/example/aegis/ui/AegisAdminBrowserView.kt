package com.example.aegis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.runtime.AdminAreaDefinition
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel

/**
 * Independent Aegis Admin Table & Instance Browser + GCP Material Design 3 Unified API & MCP Console.
 * Eliminates per-DB-table imperative loops in favour of one polymorphic Piumarta `send` over [AegisEventBus].
 */
@Composable
fun AegisAdminBrowserView(
    studioState: StudioUiState,
    studioViewModel: StudioViewModel,
) {
    val palette = LocalAegisPalette.current
    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    val areas = studioState.adminAreas
    val currentArea: AdminAreaDefinition? = areas.firstOrNull { it.id == studioState.selectedAdminAreaId }
        ?: areas.firstOrNull()
    val currentInstance = currentArea?.instances?.firstOrNull { it.recordId == studioState.selectedTableInstanceId }
        ?: currentArea?.instances?.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // GCP Console M3 Summary Banner
        AegisHairlinePanel(
            header = "unified codebase api · aegis table catalog & @aegis/mcp-server",
            headerRight = "eventbus: ${studioState.eventBusLog.size} recent · ${studioState.nativeTodos.size} todos",
        ) {
            Text(
                text = "all persistence tables (postgresql, sqlite, lmdb, gemstone/s), vtables, metacompiler grammars, dsl compilers, and bpmn workflows share one polymorphic send() message loop dispatched through AegisEventBus.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AegisInlineMarker("single send() loop", palette.accent)
                AegisInlineMarker("mcp stdio: @aegis/mcp-server", palette.pass)
                AegisInlineMarker("http: /api/v1/dispatch", palette.m2Color)
                AegisInlineMarker("ws: unified.dispatch", palette.m0Color)
            }
            if (studioState.lastUnifiedDispatchOutput.isNotBlank()) {
                AegisCodeBlock(code = "last dispatch receipt: ${studioState.lastUnifiedDispatchOutput}")
            }
        }

        // Sub-tab bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "1 · admin tables & single send",
                "2 · meta-compiler, dsl & api",
                "3 · eventbus stream (${studioState.eventBusLog.size})",
                "4 · native todo audit (${studioState.nativeTodos.size})",
                "5 · circular binary tower & truffle ide",
            ).forEachIndexed { idx, label ->
                AegisSelectableTab(
                    label = label,
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    testTag = "admin_browser_tab_$idx",
                )
            }
        }

        when (activeTab) {
            0 -> AdminTablesAndSendTab(
                areas = areas,
                currentArea = currentArea,
                currentInstance = currentInstance,
                studioViewModel = studioViewModel,
            )
            1 -> ContinuousDevDslAndMcpTab(
                studioState = studioState,
                studioViewModel = studioViewModel,
                onOpenCircularTower = { activeTab = 4 },
            )
            2 -> EventBusAuditTab(studioState = studioState)
            3 -> NativeTodoAuditTab(studioState = studioState)
            else -> AegisCircularTowerIdeView(
                studioState = studioState,
                studioViewModel = studioViewModel,
            )
        }
    }
}

@Composable
private fun AdminTablesAndSendTab(
    areas: List<AdminAreaDefinition>,
    currentArea: AdminAreaDefinition?,
    currentInstance: com.example.runtime.AdminTableRecord?,
    studioViewModel: StudioViewModel,
) {
    val palette = LocalAegisPalette.current
    var selectorText by remember(currentInstance?.vtableRef) { mutableStateOf("status") }
    var argText by remember { mutableStateOf("") }

    // Admin Area Table Switcher
    AegisHairlinePanel(
        header = "admin areas (metadata tables)",
        headerRight = "${areas.size} tables",
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            areas.forEach { area ->
                AegisSelectableTab(
                    label = "${area.tableName} (${area.instances.size})",
                    selected = area.id == currentArea?.id,
                    onClick = { studioViewModel.selectAdminArea(area.id) },
                    testTag = "admin_table_tab_${area.id}",
                )
            }
        }
        if (currentArea != null) {
            Text(
                text = currentArea.description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
            )
        }
    }

    // Active Table Rows
    if (currentArea != null) {
        AegisHairlinePanel(
            header = "table: ${currentArea.tableName}",
            headerRight = "${currentArea.instances.size} exposed instances",
        ) {
            currentArea.instances.forEachIndexed { idx, rec ->
                val selected = rec.recordId == currentInstance?.recordId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .background(
                            color = if (selected) palette.accentSubtle else palette.surface,
                            shape = AegisCardShape,
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) palette.accent else palette.hairline,
                            shape = AegisCardShape,
                        )
                        .clickable {
                            studioViewModel.selectAdminTableInstance(currentArea.id, rec.recordId)
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("admin_instance_row_${rec.recordId}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rec.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) palette.accent else palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${rec.recordId} · ${rec.summary}",
                            style = AegisMonoSmallStyle,
                            color = palette.inkMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AegisInlineMarker(
                        text = rec.stateBadge,
                        accent = if (selected) palette.accent else palette.pass,
                    )
                }
                if (idx < currentArea.instances.lastIndex) {
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }

    // Selected Instance Inspector + Unified Single `send` Console
    if (currentInstance != null) {
        AegisHairlinePanel(
            header = "instance record: ${currentInstance.recordId}",
            headerRight = "vt: ${currentInstance.vtableRef}",
        ) {
            AegisKeyValueRow("table", currentInstance.tableName)
            AegisKeyValueRow("title", currentInstance.title)
            AegisKeyValueRow("target vtable", currentInstance.vtableRef, palette.accent)
            AegisKeyValueRow("summary", currentInstance.summary)

            HorizontalDivider(thickness = 1.dp, color = palette.hairline)

            Text(
                text = "polymorphic unified send (dispatched over AegisEventBus)",
                style = AegisMonoSmallStyle,
                color = palette.inkSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = selectorText,
                    onValueChange = { selectorText = it },
                    label = { Text("selector") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = argText,
                    onValueChange = { argText = it },
                    label = { Text("arg (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AegisActionButton(
                    label = "send(${currentInstance.vtableRef})",
                    onClick = {
                        studioViewModel.unifiedDispatch(
                            module = "kernel",
                            selector = "send",
                            paramsJson = """{"receiver":"${currentInstance.vtableRef}","selector":"$selectorText","arg":"$argText"}""",
                        )
                    },
                    testTag = "admin_unified_send_button",
                    emphasized = true,
                )
                AegisActionButton(
                    label = "inspect(${currentInstance.vtableRef})",
                    onClick = {
                        studioViewModel.unifiedDispatch(
                            module = "kernel",
                            selector = "inspect",
                            paramsJson = """{"receiver":"${currentInstance.vtableRef}"}""",
                        )
                    },
                    testTag = "admin_unified_inspect_button",
                )
                if (currentInstance.adminAreaId == "area_persistence" || currentInstance.tableName == "ledger_stores") {
                    val adapterId = currentInstance.recordId.removePrefix("adapter-")
                    AegisActionButton(
                        label = "verify prov round-trip",
                        onClick = {
                            studioViewModel.unifiedDispatch(
                                module = "persistence",
                                selector = "adapter_roundtrip",
                                paramsJson = """{"adapter":"$adapterId"}""",
                            )
                        },
                        testTag = "admin_unified_adapter_roundtrip_button",
                    )
                }
            }
        }
    }

    // User-Chosen VTable & Admin Table Naming Panel
    var newVTableName by rememberSaveable { mutableStateOf("SovereignOrders_vt") }
    var newVTableParent by rememberSaveable { mutableStateOf("object_vt") }
    var renameTargetName by remember(currentInstance?.vtableRef) {
        mutableStateOf(currentInstance?.vtableRef ?: "")
    }
    var customAreaTableName by remember(currentArea?.id, currentArea?.tableName) {
        mutableStateOf(currentArea?.tableName ?: "kernel_vtables")
    }
    var customAreaVTableName by remember(currentArea?.id, currentArea?.targetVTable) {
        mutableStateOf(currentArea?.targetVTable ?: "vtable_vt")
    }

    AegisHairlinePanel(
        header = "vtable & table naming (choose your own platform names)",
        headerRight = currentArea?.tableName ?: "kernel_vtables",
    ) {
        Text(
            text = "name your own vtables and admin tables cleanly without external platform conventions.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = newVTableName,
                onValueChange = { newVTableName = it },
                label = { Text("new vtable name") },
                singleLine = true,
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("admin_custom_vtable_name_input"),
            )
            OutlinedTextField(
                value = newVTableParent,
                onValueChange = { newVTableParent = it },
                label = { Text("parent vtable") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        AegisActionButton(
            label = "create custom vtable",
            onClick = { studioViewModel.createUserVTable(newVTableName, newVTableParent) },
            testTag = "admin_create_vtable_button",
            emphasized = true,
        )

        if (currentInstance != null) {
            HorizontalDivider(thickness = 1.dp, color = palette.hairline)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = renameTargetName,
                    onValueChange = { renameTargetName = it },
                    label = { Text("rename ${currentInstance.vtableRef} to") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_rename_vtable_input"),
                )
                AegisActionButton(
                    label = "rename vtable",
                    onClick = {
                        studioViewModel.renameUserVTable(currentInstance.vtableRef, renameTargetName)
                    },
                    testTag = "admin_rename_vtable_button",
                )
            }
        }

        if (currentArea != null) {
            HorizontalDivider(thickness = 1.dp, color = palette.hairline)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = customAreaTableName,
                    onValueChange = { customAreaTableName = it },
                    label = { Text("${currentArea.id} table name") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_area_table_name_input"),
                )
                OutlinedTextField(
                    value = customAreaVTableName,
                    onValueChange = { customAreaVTableName = it },
                    label = { Text("backing vtable") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_area_target_vt_input"),
                )
            }
            AegisActionButton(
                label = "apply chosen area table & vtable",
                onClick = {
                    studioViewModel.configureAdminAreaTableAndVTable(
                        areaId = currentArea.id,
                        tableName = customAreaTableName,
                        targetVTable = customAreaVTableName,
                    )
                },
                testTag = "admin_configure_table_button",
            )
        }
    }
}

@Composable
private fun ContinuousDevDslAndMcpTab(
    studioState: StudioUiState,
    studioViewModel: StudioViewModel,
    onOpenCircularTower: () -> Unit = {},
) {
    val palette = LocalAegisPalette.current
    var grammarId by rememberSaveable { mutableStateOf("custom-dsl-meta") }
    var grammarSource by rememberSaveable {
        mutableStateOf(".SYNTAX PROG\nSTMT = 'emit' .STRING .OUT('EMIT=' *) ;\nPROG = '.LANG' \$ STMT '.END' ;\n.END")
    }
    var colaSource by rememberSaveable {
        mutableStateOf(".COLA\nvtable LiveMcp_vt : object_vt [\n  method ping \"PONG_FROM_DSL\"\n]\nsend LiveMcp_vt ping (\"mcp\")\n.END")
    }
    var routePath by rememberSaveable { mutableStateOf("/api/v1/custom/live-mcp") }
    var workflowId by rememberSaveable { mutableStateOf("wf-live-dsl-gate") }

    AegisHairlinePanel(
        header = "continuous development via unified api & @aegis/mcp-server",
        headerRight = "${studioState.dslCompilers.size} compilers · ${studioState.dynamicApiRoutes.size} routes",
    ) {
        Text(
            text = "edit meta-compiler grammars, compile .COLA dsl definitions into live vtables, create bpmn governance pipelines, and expose new dsl-backed api endpoints in a single unified flow.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )
        AegisActionButton(
            label = "open self-circular binary tower & truffle ide",
            onClick = onOpenCircularTower,
            testTag = "open_circular_tower_ide_button",
            emphasized = true,
        )

        OutlinedTextField(
            value = grammarId,
            onValueChange = { grammarId = it },
            label = { Text("metacompiler grammar id") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = grammarSource,
            onValueChange = { grammarSource = it },
            label = { Text("META II grammar definition") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        AegisActionButton(
            label = "update meta-compiler & verify fixpoint",
            onClick = {
                val escaped = grammarSource.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
                studioViewModel.unifiedDispatch(
                    module = "metacompiler",
                    selector = "update_grammar",
                    paramsJson = """{"id":"$grammarId","name":"$grammarId","grammar":"$escaped"}""",
                )
            },
            testTag = "admin_update_metacompiler_button",
            emphasized = true,
        )

        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        OutlinedTextField(
            value = colaSource,
            onValueChange = { colaSource = it },
            label = { Text(".COLA dsl compiler & method source") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AegisActionButton(
                label = "compile & mount .COLA dsl",
                onClick = {
                    val escaped = colaSource.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
                    studioViewModel.unifiedDispatch(
                        module = "compiler",
                        selector = "eval_cola_dsl",
                        paramsJson = """{"compilerId":"ui-cola-compiler","source":"$escaped"}""",
                    )
                },
                testTag = "admin_eval_cola_dsl_button",
                emphasized = true,
            )
            AegisActionButton(
                label = "register api route ($routePath)",
                onClick = {
                    studioViewModel.unifiedDispatch(
                        module = "api",
                        selector = "register_route",
                        paramsJson = """{"path":"$routePath","module":"kernel","selector":"send","receiver":"LiveMcp_vt","vtableSelector":"ping","defaultArg":"api"}""",
                    )
                },
                testTag = "admin_register_api_route_button",
            )
            AegisActionButton(
                label = "create bpmn workflow ($workflowId)",
                onClick = {
                    studioViewModel.unifiedDispatch(
                        module = "workflows",
                        selector = "create_bpmn",
                        paramsJson = """{"id":"$workflowId","name":"DSL Continuous Governance","approverRole":"Kernel Architect","targetVTable":"MetaCompiler_vt","targetSelector":"verify","autoStart":true}""",
                    )
                },
                testTag = "admin_create_bpmn_workflow_button",
            )
        }
    }
}

@Composable
private fun EventBusAuditTab(studioState: StudioUiState) {
    val palette = LocalAegisPalette.current
    AegisHairlinePanel(
        header = "pure EventBus dispatch stream",
        headerRight = "${studioState.eventBusLog.size} captured",
    ) {
        if (studioState.eventBusLog.isEmpty()) {
            Text(
                text = "dispatch any message to observe the pure EventBus trace.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
            )
        } else {
            studioState.eventBusLog.take(25).forEach { evt ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surfaceSubtle, AegisCardShape)
                        .border(1.dp, palette.hairline, AegisCardShape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${evt.id} · ${evt.module}.${evt.selector} -> ${evt.receiver}",
                            style = AegisMonoSmallStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = if (evt.ok) palette.accent else palette.fail,
                        )
                        AegisInlineMarker(
                            text = "epoch ${evt.epoch} · ${evt.source}",
                            accent = if (evt.ok) palette.pass else palette.fail,
                        )
                    }
                    Text(
                        text = evt.output,
                        style = AegisMonoStyle,
                        color = palette.inkPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun NativeTodoAuditTab(studioState: StudioUiState) {
    val palette = LocalAegisPalette.current
    AegisHairlinePanel(
        header = "TODO(aegis-pure-dispatch) native escape audit",
        headerRight = "${studioState.nativeTodos.size} targets",
    ) {
        Text(
            text = "host jvm constructs annotated for progressive migration into self-hosted META II / COLA vtables and EventBus channels:",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )
        studioState.nativeTodos.forEach { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle, AegisCardShape)
                    .border(1.dp, palette.hairline, AegisCardShape)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${item.id} · ${item.packageScope}",
                        style = AegisMonoSmallStyle,
                        fontWeight = FontWeight.Bold,
                        color = palette.warn,
                    )
                    AegisInlineMarker(item.tag, palette.warn)
                }
                Text(
                    text = item.filePath,
                    style = AegisMonoSmallStyle,
                    color = palette.inkMuted,
                )
                AegisKeyValueRow("native construct", item.nativeConstruct)
                AegisKeyValueRow("target vtable", item.targetVTable, palette.accent)
                Text(
                    text = "plan: ${item.remediationPlan}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
            }
        }
    }
}
