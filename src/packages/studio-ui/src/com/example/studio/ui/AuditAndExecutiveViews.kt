package com.example.studio.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.data.LldCatalog
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.AmberWarn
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
import kotlin.math.roundToInt

/**
 * View 12: monetization (SovereignPricingEngine)
 */
@Composable
fun SovereignPricingEngineView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    var bareMetalNodes by remember { mutableFloatStateOf(4f) }
    var operatorSeats by remember { mutableFloatStateOf(8f) }
    var gcpBurstHours by remember { mutableFloatStateOf(40f) }

    val nodes = bareMetalNodes.roundToInt()
    val seats = operatorSeats.roundToInt()
    val burst = gcpBurstHours.roundToInt()
    val licenseMonthly = nodes * 49 + seats * 19
    val burstCost = (burst * 0.85).roundToInt()
    val vendorInfraCost = 14 // Zero-capital BYOC overhead
    val grossMarginPct = (((licenseMonthly - vendorInfraCost).coerceAtLeast(1).toFloat() / licenseMonthly.coerceAtLeast(1)) * 100f).roundToInt()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "ServiceNow-Rival Plugin Repository & BYOC Ed25519 Licensing",
                subtitle = "Sign & publish @aegis-itsm/* plugin packs to eu-north-1 S3, mint offline-verifiable B2B org licences, and model BYOC margins (ADR-026 / LLD-31).",
                badge = "${grossMarginPct}% Margin",
                badgeColor = SlotEmerald,
            )
        }

        item {
            ItsmPluginRegistryFounderPanel(state = state, viewModel = viewModel)
        }

        item {
            HardwareAttestationCard(state = state, viewModel = viewModel)
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile("BYOC License", "$$licenseMonthly/mo", SlotEmerald, Modifier.width(150.dp))
                MetricTile("GCP Burst Est.", "$$burstCost/mo", VTableCyan, Modifier.width(142.dp))
                MetricTile("Vendor Infra", "$$vendorInfraCost/mo", ParentViolet, Modifier.width(142.dp))
                MetricTile("Gross Margin", "$grossMarginPct%", AmberWarn, Modifier.width(136.dp))
            }
        }

        item {
            StudioCard(accentColor = VTableCyan.copy(alpha = 0.4f)) {
                Text("Sovereign Bare-Metal Nodes: $nodes", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Slider(value = bareMetalNodes, onValueChange = { bareMetalNodes = it }, valueRange = 1f..64f)

                Text("Studio Operator Seats: $seats", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Slider(value = operatorSeats, onValueChange = { operatorSeats = it }, valueRange = 1f..100f)

                Text("GCP Burst Compute Hours / mo: $burst h", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Slider(value = gcpBurstHours, onValueChange = { gcpBurstHours = it }, valueRange = 0f..400f)

                Spacer(Modifier.height(8.dp))
                MonoCodeBlock(
                    """
                    ED25519_OFFLINE_ENTITLEMENT_V1 {
                      tenant: "aegis-byoc",
                      nodes: $nodes, seats: $seats, burstCapHours: $burst,
                      verifyInKernel: "Ed25519License_vt (0.2ms offline)",
                      sig: "ed25519:7a9f22c8e1b4d0...f41c"
                    }
                    """.trimIndent(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.pinCasObjectToS3(
                            "byoc-license-quote",
                            """{"nodes":$nodes,"seats":$seats,"licenseMonthlyUsd":$licenseMonthly,"marginPct":$grossMarginPct}""",
                        )
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                ) {
                    Text("Pin License Quote to S3")
                }
            }
        }
    }
}

/**
 * View 14: thing-next (ThingNextAudit) — Token Leak Audit & Gemini 4h TTL Context Cache Verification
 */
@Composable
fun ThingNextAuditView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Token Leak DLP Audit & Gemini 4h TTL Cache",
                subtitle = "Verifies zero credential egress, App Check attestation, and 4-hour TTL context cache efficiency for ADR-001..039 prompts (ADR-024 / ADR-025).",
                badge = "${state.auditLeakFindings} Leaks",
                badgeColor = SlotEmerald,
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile("Leak Findings", "${state.auditLeakFindings}", SlotEmerald, Modifier.width(136.dp))
                MetricTile("Cache Hit Ratio", "${state.cacheHitRatioPct}%", VTableCyan, Modifier.width(142.dp))
                MetricTile("4h TTL Left", "${state.cacheTtlRemainingMin}m", ParentViolet, Modifier.width(136.dp))
                MetricTile("App Check", "ACTIVE", SlotEmerald, Modifier.width(130.dp))
            }
        }

        item {
            StudioCard(accentColor = SlotEmerald.copy(alpha = 0.45f)) {
                Text("Live Audit Report", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                MonoCodeBlock(state.lastAuditReport)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.runTokenLeakAudit() },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("audit_run_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                ) {
                    Text("Run DLP & 4h Cache Audit")
                }
            }
        }
    }
}

/**
 * View 15: summary (ExecutiveSummary) — Executive Synthesis with Quick Links
 */
@Composable
fun ExecutiveSummaryView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    val approvedGates = state.sdlcSnapshot.gateApprovals.values.count { it }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Executive Synthesis — Aegis Sovereign OS",
                subtitle = "Unified status across Piumarta meta-circular kernel, SDLC governance, Mastra workflow engine, S3 persistence, and Gemini Copilot.",
                badge = "authoritative-seed",
                badgeColor = VTableCyan,
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile("ADRs / LLDs", "39 / 36", VTableCyan, Modifier.width(132.dp))
                MetricTile("VTables", "${state.kernelSnapshot.totalVTables}", ParentViolet, Modifier.width(116.dp))
                MetricTile("SDLC Gates", "$approvedGates/9", SlotEmerald, Modifier.width(126.dp))
                MetricTile("S3 Objects", "${state.persistenceStatus.syncedObjectCount}", AmberWarn, Modifier.width(126.dp))
            }
        }

        item {
            StudioCard(accentColor = VTableCyan.copy(alpha = 0.45f)) {
                Text("Quick Navigation to Verification Pillars", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { viewModel.selectView(StudioView.DELIVERY_SPECS, subTabIndex = 2) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VTableCyan, contentColor = CanvasDeep),
                    ) {
                        Text("Open Spec Gap Matrix")
                    }
                    Button(
                        onClick = { viewModel.selectView(StudioView.QUALITY_SECURITY, subTabIndex = 0) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                    ) {
                        Text("Open Gate Simulator")
                    }
                    OutlinedButton(
                        onClick = { viewModel.selectView(StudioView.OVERVIEW, subTabIndex = 1) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Open Hybrid Blueprint")
                    }
                    OutlinedButton(
                        onClick = { viewModel.selectView(StudioView.STORAGE_MESH, subTabIndex = 0) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Open S3 CAS Adapter")
                    }
                }
            }
        }

        item {
            StudioCard {
                Text("Sovereign Posture Summary", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "• Active SDLC Phase: ${state.sdlcSnapshot.currentPhase.id} (${state.sdlcSnapshot.currentPhase.gateLabel})\n" +
                        "• Mastra Workflows: ${state.mastraWorkflows.size} registered (${state.mastraRuns.size} runs logged)\n" +
                        "• Feature Workflow Instances: ${state.featureInstances.size} persisted (.sdlc-workflows.json)\n" +
                        "• Persistence Adapter: ${state.persistenceStatus.mode.name} (bucket=${state.persistenceStatus.bucketDisplay})\n" +
                        "• Deterministic Probe Count: ${state.sdlcSnapshot.probeCount} (canonical answer = 42)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ConsoleCyan,
                )
            }
        }
    }
}

/**
 * View 16: matrix (InteractiveMatrix) — Spec Gap Matrix & ADR-001..039 Traceability Checklist
 */
@Composable
fun InteractiveMatrixView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    var query by remember { mutableStateOf("") }
    var domainFilter by remember { mutableStateOf("All") }
    val domains = remember { listOf("All") + LldCatalog.adrs.map { it.domain }.distinct() }

    val filtered = remember(query, domainFilter) {
        LldCatalog.adrs.filter { adr ->
            val okDom = domainFilter == "All" || adr.domain == domainFilter
            val q = query.trim().lowercase()
            val okQ = q.isEmpty() || adr.id.lowercase().contains(q) ||
                adr.title.lowercase().contains(q) ||
                adr.decision.lowercase().contains(q) ||
                adr.vtableRef.lowercase().contains(q)
            okDom && okQ
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SectionHeader(
                title = "Spec Gap Matrix & ADR-001..039 Checklist",
                subtitle = "Bidirectional traceability from Architecture Decision Records to live Piumarta vtables and LLD verification gates (ADR-036).",
                badge = "${filtered.size}/39 ADRs",
                badgeColor = SlotEmerald,
            )
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search ADR-001..039, domain, or vtable") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                domains.forEach { d ->
                    FilterChip(selected = domainFilter == d, onClick = { domainFilter = d }, label = { Text(d, fontSize = 11.sp) })
                }
            }
        }

        items(filtered, key = { it.id }) { adr ->
            val linkedLlds = LldCatalog.llds.filter { adr.id in it.adrRefs }
            StudioCard(
                onClick = {
                    viewModel.selectVTable(adr.vtableRef)
                    viewModel.selectView(StudioView.KERNEL_CONTROL, subTabIndex = 0)
                },
                accentColor = if (linkedLlds.isNotEmpty()) SlotEmerald.copy(alpha = 0.4f) else AmberWarn.copy(alpha = 0.4f),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${adr.id} • ${adr.title}", style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                    StatusPill(adr.domain.uppercase(), VTableCyan)
                }
                Spacer(Modifier.height(4.dp))
                Text(adr.decision, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "VTable: ${adr.vtableRef} • Linked LLDs: ${linkedLlds.joinToString(", ") { it.id }.ifEmpty { "Core Policy" }}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = ConsoleCyan,
                )
            }
        }
    }
}

/**
 * View 17: simulator (WorkflowSimulator) — Multi-Stage Quality Gate & Mutation Test Simulator
 */
@Composable
fun WorkflowSimulatorView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Multi-Stage Quality Gate & Mutation Simulator",
                subtitle = "Simulates Gate 3a TDD Red -> Gate 3 Green -> Gate 3.5 AST Mutation Kill Score -> Gate 4 Maude Proof (ADR-029 / LLD-34).",
                badge = "Threshold >=${state.mutationThresholdPct}%",
                badgeColor = VTableCyan,
            )
        }

        item {
            StudioCard(accentColor = VTableCyan.copy(alpha = 0.45f)) {
                Text("Mutation Kill Score Gate Threshold: ${state.mutationThresholdPct}%", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Slider(
                    value = state.mutationThresholdPct.toFloat(),
                    onValueChange = { viewModel.setMutationThreshold(it.roundToInt()) },
                    valueRange = 60f..98f,
                )
                Button(
                    onClick = { viewModel.runQualityGateSimulation() },
                    enabled = !state.isSimulating,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("simulator_run_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                ) {
                    if (state.isSimulating) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CanvasDeep)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Run 5-Stage Gate & Mutation Simulation")
                }
            }
        }

        items(state.simulatorStages, key = { it.stage }) { st ->
            val stColor = when (st.status) {
                "passed" -> SlotEmerald
                "failed" -> CoralDanger
                "running" -> AmberWarn
                else -> TextMuted
            }
            StudioCard(accentColor = stColor.copy(alpha = 0.5f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(st.stage, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(st.gate, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = ConsoleCyan)
                    }
                    StatusPill("${st.status.uppercase()} (${st.score})", stColor)
                }
                Spacer(Modifier.height(4.dp))
                Text(st.detail, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        }
    }
}

/**
 * View 18: blueprint (HybridBlueprint) — Google Cloud + Bare-Metal Sovereign Hybrid Topology
 */
@Composable
fun HybridBlueprintView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    var selectedPlane by remember { mutableStateOf("Sovereign Bare Metal") }

    val planes = listOf(
        Triple(
            "Sovereign Bare Metal",
            "OpenNebula + Firecracker + LFS 12.4 UKI + /obj VFS + Ed25519 Root Keys",
            "Root signing keys, Piumarta kernel state, and Clean-Room vaults remain strictly on sovereign bare-metal nodes with zero public IP exposure.",
        ),
        Triple(
            "Encrypted Mesh Bridge",
            "Tor Onion v3 + Kademlia DHT + S3 SigV4 Write-Through CAS Mirror",
            "Zero-IP peer routing over authenticated Tor v3 circuits with encrypted write-through replication to S3 bucket (${state.persistenceStatus.bucketDisplay}).",
        ),
        Triple(
            "Google Cloud Burst Plane",
            "Firebase AI Logic (Gemini 3.8 Flash / 4 Argon) + Stateless CI Workers",
            "Stateless Gemini Copilot inference via App Check attestation (no API keys shipped) and burst mutation-testing runners in europe-west1.",
        ),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Hybrid Google Cloud + Bare-Metal Topology",
                subtitle = "Split-horizon sovereign architecture anchoring keys on bare metal while bursting AI & CI cleanly to Google Cloud (ADR-030 / LLD-35).",
                badge = "3 Trust Planes",
                badgeColor = VTableCyan,
            )
        }

        items(planes, key = { it.first }) { (plane, stack, desc) ->
            val selected = selectedPlane == plane
            StudioCard(
                onClick = { selectedPlane = plane },
                accentColor = if (selected) VTableCyan else com.example.ui.theme.BorderSlate,
                elevated = selected,
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(plane, style = MaterialTheme.typography.titleMedium, color = if (selected) VTableCyan else TextPrimary)
                    StatusPill(if (selected) "INSPECTING" else "ONLINE", SlotEmerald)
                }
                Spacer(Modifier.height(4.dp))
                Text(stack, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = ConsoleCyan)
                Spacer(Modifier.height(6.dp))
                Text(desc, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        }
    }
}
