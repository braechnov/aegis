package com.example.aegis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.aegis.data.AegisCorpus
import com.example.aegis.viewmodel.AegisUiState
import com.example.aegis.viewmodel.AegisViewModel

/**
 * View 4: ADR Registry (29 Architecture Decision Records: ADR-001 through ADR-029).
 */
@Composable
fun AegisAdrRegistryView(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current
    val filteredAdrs = remember(state.adrSearch) { viewModel.filteredAdrs() }
    val selectedAdr = remember(state.selectedAdrId, filteredAdrs) {
        AegisCorpus.adrs.firstOrNull { it.id == state.selectedAdrId } ?: filteredAdrs.firstOrNull()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AegisHairlinePanel(
            header = "adr registry · 29 architecture decision records (ADR-001 .. ADR-029)",
            headerRight = "${filteredAdrs.size} / ${AegisCorpus.adrs.size}",
        ) {
            Text(
                text = "immutable decision ledger including ADR-003 (zero host nulls & sys:Nil), ADR-028 (dual-ledger W3C PROV persistence), and ADR-029 (unified polyglot addMethod).",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
            )
            OutlinedTextField(
                value = state.adrSearch,
                onValueChange = { viewModel.updateAdrSearch(it) },
                label = { Text("search ADRs by id, title, or decision", style = AegisMonoSmallStyle) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("adr_search_input"),
            )
        }

        if (selectedAdr != null) {
            AegisHairlinePanel(
                header = "${selectedAdr.id} · ${selectedAdr.title}",
                headerRight = "${selectedAdr.status} · ${selectedAdr.metaLevel}",
            ) {
                AegisKeyValueRow("status", selectedAdr.status, palette.pass)
                AegisKeyValueRow("meta-axis", selectedAdr.metaLevel, palette.accent)
                HorizontalDivider(thickness = 1.dp, color = palette.hairline)
                Text("context:", style = AegisMonoSmallStyle, color = palette.inkMuted)
                Text(selectedAdr.context, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                Text("decision:", style = AegisMonoSmallStyle, color = palette.inkMuted)
                Text(selectedAdr.decision, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                Text("consequences:", style = AegisMonoSmallStyle, color = palette.inkMuted)
                Text(selectedAdr.consequences, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            }
        }

        AegisHairlinePanel(
            header = "all architecture decision records",
            headerRight = "tap to inspect",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                filteredAdrs.forEach { adr ->
                    val isSelected = adr.id == selectedAdr?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) palette.accentSubtle else palette.surfaceSubtle, AegisCardShape)
                            .border(
                                1.dp,
                                if (isSelected) palette.accent else palette.hairline,
                                AegisCardShape,
                            )
                            .clickable { viewModel.selectAdr(adr.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("adr_row_${adr.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "${adr.id} · ${adr.title}",
                                style = AegisMonoSmallStyle,
                                color = if (isSelected) palette.accent else palette.inkPrimary,
                            )
                            Text(
                                text = adr.decision,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkMuted,
                            )
                        }
                        AegisInlineMarker(adr.metaLevel, palette.m3Color)
                    }
                }
            }
        }
    }
}

/**
 * View 5: Genesis & Route Map (Technical build phases P0-P5, GEN-001 architecture, and Sovereign OS /obj/aegis bridge).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AegisGenesisRouteMapView(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AegisHairlinePanel(
            header = "GEN-001 · 3-axis orthogonal object model architecture",
            headerRight = "M3->M0 × L1->L3 × T1->T3",
        ) {
            Text(
                text = "aegis unifies self-hosting object mechanics, bfo/gufo ontological rigor, and temporal provenance along three orthogonal axes without host nulls.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
            )
            AegisKeyValueRow("axis 1 · meta-levels", "M3 kernel -> M2 BFO/gUFO -> M1 domain SPOT -> M0 ground instances")
            AegisKeyValueRow("axis 2 · structural layers", "L1 physical PROV ledger -> L2 logical ontology -> L3 enterprise service")
            AegisKeyValueRow("axis 3 · temporal dimension", "T1 atemporal structural -> T2 relational roles -> T3 temporal events")
            AegisKeyValueRow("epoch 0 knot invariant", "O01_Object.vt = O02_Behavior.vt = O03_Type.vt = O03_Type")
            AegisKeyValueRow("epoch 0 parent chain", "O03_Type -> O02_Behavior -> O01_Object -> O00_Nil -> O00_Nil")
            AegisKeyValueRow("verification seal", "VTS-01..45 (41 pass) · VTS-46..48 (43 pass) · bridge & extended specs pass", palette.pass)
        }

        // Live Sovereign OS /obj/aegis Piumarta Kernel Bridge
        state.sovereignBridge?.let { bridge ->
            AegisHairlinePanel(
                header = "aegis sovereign os · ${bridge.vfsMountPath} piumarta _vt bridge (@aegis/kernel)",
                headerRight = "${bridge.mountedVTables.size} mounted · ${bridge.totalPiumartaVTables} total vtables · epoch ${bridge.piumartaEpoch}",
            ) {
                Text(
                    text = "aegis SPOT namespaces are mounted directly onto the shared Aegis Sovereign OS Piumarta _vt kernel under /obj/aegis with Freddie 4-state ternary slots, live Gemini Copilot tools (@aegis/copilot), and Mastra workflow binding (@aegis/workflows).",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
                AegisKeyValueRow("vfs mount point", bridge.vfsMountPath, palette.accent)
                AegisKeyValueRow("epoch 0 fnv1a64 hash", bridge.epoch0Hash, palette.pass)
                AegisKeyValueRow("copilot & mastra", "aegis_compile_genesis · aegis_inspect_spot · aegis_run_prov_adapters · wf-aegis-sovereign-os-bridge")

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AegisActionButton(
                        label = "send(#s_compileToImage)",
                        onClick = { viewModel.dispatchSovereignBridge("s_compileToImage") },
                        testTag = "bridge_send_compile",
                        emphasized = true,
                    )
                    AegisActionButton(
                        label = "send(#s_toAST, itsm:Incident)",
                        onClick = { viewModel.dispatchSovereignBridge("s_toAST", "itsm:Incident") },
                        testTag = "bridge_send_ast",
                    )
                    AegisActionButton(
                        label = "send(#trace_lookups)",
                        onClick = { viewModel.dispatchSovereignBridge("trace_lookups", "itsm:Incident") },
                        testTag = "bridge_send_lookups",
                    )
                    AegisActionButton(
                        label = "send(#verify_adapters)",
                        onClick = { viewModel.dispatchSovereignBridge("verify_adapters") },
                        testTag = "bridge_send_adapters",
                    )
                    AegisActionButton(
                        label = "re-sync /obj/aegis",
                        onClick = { viewModel.syncSovereignVfsBridge() },
                        testTag = "bridge_resync_vfs",
                    )
                }

                AegisCodeBlock(bridge.lastDispatchReceipt)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    bridge.mountedVTables.forEach { mounted ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.surfaceSubtle, AegisCardShape)
                                .border(1.dp, palette.hairline, AegisCardShape)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${mounted.vtableName} (${mounted.curie})",
                                    style = AegisMonoSmallStyle,
                                    color = palette.accent,
                                )
                                Text(
                                    text = "${mounted.vfsPath} · parent=${mounted.parentVTable}",
                                    style = AegisMonoSmallStyle,
                                    color = palette.inkMuted,
                                )
                            }
                            val slotLine = mounted.ternarySlots.take(4).joinToString(" | ") {
                                "${it.key}=${it.value}[${it.state.symbol}]"
                            }
                            Text(
                                text = "freddie slots: $slotLine",
                                style = AegisMonoSmallStyle,
                                color = palette.inkSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Single-Config Sovereign OS Packager & Cryptographically Verified Remote-Seed Cold Booter
        AegisSystemPackagerPanel(state = state, viewModel = viewModel)

        AegisHairlinePanel(
            header = "aegis monorepo packages · src/packages/* (@aegis/*)",
            headerRight = "12 packages",
        ) {
            Text(
                text = "all monorepo source and unit tests reside under src/packages/* with every package scoped under @aegis/[package].",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
            )
            val packages = listOf(
                "@aegis/app" to "src/packages/app · MainActivity entrypoint",
                "@aegis/kernel" to "src/packages/kernel · M3->M0 genesis + Piumarta _vt + /obj/aegis bridge",
                "@aegis/metacompiler" to "src/packages/metacompiler · Packrat/Pika PEG + Bayfront META II -> ES6",
                "@aegis/boot" to "src/packages/boot · system.aegis.json packager + Ed25519 remote-seed booter",
                "@aegis/persistence" to "src/packages/persistence · AWS SigV4 S3 + local write-through adapter",
                "@aegis/governance" to "src/packages/governance · 137 docs, 72 standards, 29 ADRs, 36 LLDs, SDLC",
                "@aegis/workflows" to "src/packages/workflows · Mastra workflow engine + ArchiMate C4 sync",
                "@aegis/copilot" to "src/packages/copilot · Firebase AI Logic Gemini Copilot (11 tools)",
                "@aegis/runtime" to "src/packages/runtime · COLA meta-circular object runtime",
                "@aegis/workbench-ui" to "src/packages/workbench-ui · 6-view Aegis Architecture & SDLC workbench",
                "@aegis/studio-ui" to "src/packages/studio-ui · 18-view Aegis Studio + 10-ft TV console",
                "@aegis/workshop-ui" to "src/packages/workshop-ui · interactive object graph & shared theme tokens",
            )
            packages.forEach { (pkg, desc) ->
                AegisKeyValueRow(pkg, desc, palette.accent)
            }
        }

        AegisHairlinePanel(
            header = "technical build route map (P0 .. P5)",
            headerRight = "${state.buildPhases.size} phases",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.buildPhases.forEach { phase ->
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
                                text = "${phase.code} · ${phase.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.inkPrimary,
                            )
                            AegisInlineMarker(
                                text = phase.status,
                                accent = if (phase.status == "verified") palette.pass else palette.accent,
                            )
                        }
                        Text(
                            text = phase.objective,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                        )
                        Text(
                            text = "exit gate: ${phase.gate}",
                            style = AegisMonoSmallStyle,
                            color = palette.accent,
                        )
                        Text(
                            text = "deliverables: ${phase.deliverables.joinToString(" · ")}",
                            style = AegisMonoSmallStyle,
                            color = palette.inkMuted,
                        )
                    }
                }
            }
        }
    }
}

/**
 * View 6: Ripple Audit Log (interactive change-impact audit log tracking upstream-to-downstream updates).
 */
@Composable
fun AegisRippleAuditLogView(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current
    var upstreamInput by remember { mutableStateOf("02-architecture-and-design/adr-028-dual-ledger.md") }
    var summaryInput by remember { mutableStateOf("") }
    var impactedInput by remember { mutableStateOf("04-verification-and-validation/vts-46-48-genesis.md, 06-deployment-and-release/s3-dual-ledger-sync.md") }

    val reconciledCount = state.rippleEvents.count { it.reconciled }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AegisHairlinePanel(
            header = "record upstream change-impact ripple",
            headerRight = "$reconciledCount / ${state.rippleEvents.size} reconciled",
        ) {
            Text(
                text = "under RULES-001, every upstream ontology, ADR, or grammar modification must trace impacted downstream documents until reconciled.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
            )
            OutlinedTextField(
                value = upstreamInput,
                onValueChange = { upstreamInput = it },
                label = { Text("upstream document path", style = AegisMonoSmallStyle) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ripple_upstream_input"),
            )
            OutlinedTextField(
                value = summaryInput,
                onValueChange = { summaryInput = it },
                label = { Text("change summary (lowercase british english)", style = AegisMonoSmallStyle) },
                modifier = Modifier.fillMaxWidth().testTag("ripple_summary_input"),
            )
            OutlinedTextField(
                value = impactedInput,
                onValueChange = { impactedInput = it },
                label = { Text("impacted downstream docs (comma-separated)", style = AegisMonoSmallStyle) },
                modifier = Modifier.fillMaxWidth().testTag("ripple_impacted_input"),
            )
            AegisActionButton(
                label = "log ripple audit event",
                onClick = {
                    if (summaryInput.isNotBlank()) {
                        viewModel.addRippleEvent(upstreamInput, summaryInput, impactedInput)
                        summaryInput = ""
                    }
                },
                testTag = "ripple_log_button",
                emphasized = true,
            )
        }

        AegisHairlinePanel(
            header = "upstream -> downstream ripple ledger",
            headerRight = "${state.rippleEvents.size} events",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.rippleEvents.forEach { ev ->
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
                                text = "${ev.id} · ${ev.timestamp}",
                                style = AegisMonoSmallStyle,
                                color = palette.accent,
                            )
                            AegisActionButton(
                                label = if (ev.reconciled) "reconciled ✓" else "mark reconciled",
                                onClick = { viewModel.toggleRippleReconciled(ev.id) },
                                testTag = "ripple_toggle_${ev.id}",
                            )
                        }
                        Text(
                            text = "upstream: ${ev.upstreamDoc}",
                            style = AegisMonoSmallStyle,
                            color = palette.inkPrimary,
                        )
                        Text(
                            text = ev.changeSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary,
                        )
                        Text(
                            text = "downstream (${ev.downstreamImpacts.size}): ${ev.downstreamImpacts.joinToString(" -> ")}",
                            style = AegisMonoSmallStyle,
                            color = palette.inkMuted,
                        )
                    }
                }
            }
        }
    }
}
