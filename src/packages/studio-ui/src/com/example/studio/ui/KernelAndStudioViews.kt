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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.sp
import com.example.studio.data.LldCatalog
import com.example.studio.kernel.TernaryState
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
import com.example.ui.theme.UnobservedSlate
import com.example.ui.theme.VTableCyan

/**
 * View 5: os-appliance (OsApplianceInstaller)
 */
@Composable
fun OsApplianceInstallerView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    var format by remember { mutableStateOf("ISO + UKI (EFI)") }
    var targetArch by remember { mutableStateOf("x86_64-sovereign") }
    var verifyResult by remember { mutableStateOf("Ready to verify dm-verity Merkle root hash.") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "LFS 12.4 Turnkey Sovereign OS Appliance",
                subtitle = "Reproducible 80MB read-only ISO/RAW image built on Linux From Scratch 12.4 + dm-verity + signed Unified Kernel Image (ADR-006 / ADR-007).",
                badge = "78.4 MB / 80 MB",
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
                MetricTile("Image Size", "78.4 MB", SlotEmerald, Modifier.width(142.dp))
                MetricTile("Rootfs FS", "SquashFS+zstd", VTableCyan, Modifier.width(152.dp))
                MetricTile("Integrity", "dm-verity", ParentViolet, Modifier.width(142.dp))
                MetricTile("Boot Chain", "Signed UKI", AmberWarn, Modifier.width(142.dp))
            }
        }

        item {
            StudioCard(accentColor = VTableCyan.copy(alpha = 0.4f)) {
                Text("Appliance Artifact Profile", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("ISO + UKI (EFI)", "RAW Cloud Image", "Firecracker Rootfs").forEach { f ->
                        FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f, fontSize = 11.sp) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("x86_64-sovereign", "aarch64-edge").forEach { a ->
                        FilterChip(selected = targetArch == a, onClick = { targetArch = a }, label = { Text(a, fontSize = 11.sp) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Partition Footprint Budget (78.4 / 80.0 MB)", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(progress = { 78.4f / 80.0f }, modifier = Modifier.fillMaxWidth(), color = SlotEmerald)
                Spacer(Modifier.height(8.dp))
                MonoCodeBlock(
                    """
                    profile: $format ($targetArch)
                    kernel:  linux-6.12-lts-sovereign (11.2 MB)
                    initrd:  musl + busybox + dm-verity-init (4.6 MB)
                    rootfs:  LFS 12.4 + Piumarta /obj + Firecracker + Tor v3 (62.6 MB)
                    roothash: sha256:9f82c1e4a0b7d39f5c66e118ab2140fe88c1e74d
                    """.trimIndent(),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            verifyResult = viewModel.kernel.send("DmVerityUki_vt", "verify")
                            viewModel.sendPiumartaMessage("LfsAppliance_vt", "status", null)
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("appliance_verify_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                    ) {
                        Text("Verify UKI & dm-verity")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.pinCasObjectToS3(
                                "lfs-12-4-uki-manifest",
                                """{"format":"$format","arch":"$targetArch","sizeMb":78.4,"verity":"sha256:9f82c1e4"}""",
                            )
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Pin Manifest to S3")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(verifyResult, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = SlotEmerald)
            }
        }
    }
}

/**
 * View 6: control-plane (AgenticControlPlane) — Live Piumarta VTable Kernel + SDLC Gates Sandbox
 */
@Composable
fun AgenticControlPlaneView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    val snap = state.kernelSnapshot
    val selectedVt = snap.vtables.firstOrNull { it.name == state.selectedVTableName } ?: snap.vtables.first()
    var selectorInput by remember { mutableStateOf("inspect") }
    var argInput by remember { mutableStateOf("") }
    var slotKeyInput by remember { mutableStateOf("audit_probe") }
    var slotValInput by remember { mutableStateOf("verified_live") }
    var slotState by remember { mutableStateOf(TernaryState.RESOLVED) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Agentic Meta-Circular Control Plane",
                subtitle = "Live Piumarta _vt kernel (5-point cyclic knot + ${snap.totalVTables - 5} domain vtables, zero host Map/Set inside kernel) & Freddie 4-state ternary slots.",
                badge = "Epoch #${snap.epoch}",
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
                MetricTile("VTables", "${snap.totalVTables}", VTableCyan, Modifier.width(112.dp))
                MetricTile("Sends", "${snap.totalSends}", ParentViolet, Modifier.width(106.dp))
                MetricTile("+1 Resolved", "${snap.resolvedSlots}", SlotEmerald, Modifier.width(122.dp))
                MetricTile("0 Unbound", "${snap.unboundSlots}", AmberWarn, Modifier.width(116.dp))
                MetricTile("-1 Rejected", "${snap.rejectedSlots}", CoralDanger, Modifier.width(118.dp))
                MetricTile("U Unobs.", "${snap.unobservedSlots}", UnobservedSlate, Modifier.width(112.dp))
            }
        }

        item {
            MonoCodeBlock("LAST DISPATCH: ${snap.lastDispatchLog}")
        }

        // VTable Selector Strip
        item {
            Text("Live VTable Ring (${snap.vtables.size}) — Tap to Inspect:", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                snap.vtables.forEach { vt ->
                    FilterChip(
                        selected = vt.name == selectedVt.name,
                        onClick = { viewModel.selectVTable(vt.name) },
                        label = { Text(if (vt.isBootstrapKnot) "* ${vt.name}" else vt.name, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VTableCyan.copy(alpha = 0.22f),
                            selectedLabelColor = VTableCyan,
                        ),
                    )
                }
            }
        }

        // Selected VTable Inspector + Live Send + Ternary Slot Mutator
        item {
            StudioCard(accentColor = VTableCyan.copy(alpha = 0.5f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(selectedVt.name, style = MaterialTheme.typography.titleMedium, color = VTableCyan)
                    StatusPill("${selectedVt.adrRef} / ${selectedVt.lldRef}", ParentViolet)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "_vt -> ${selectedVt.vtPointer}  |  parent -> ${selectedVt.parentName ?: "nil"}  |  domain: ${selectedVt.domain}  |  sends: ${selectedVt.sendCount}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = ConsoleCyan,
                )
                Spacer(Modifier.height(8.dp))
                Text("Ternary Slots:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    selectedVt.slots.forEach { slot ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${slot.key} = \"${slot.value}\"",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            TernaryBadge(slot.state)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Execute piumarta_send(${selectedVt.name}, #selector, arg1)", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectorInput,
                        onValueChange = { selectorInput = it },
                        label = { Text("Selector") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = argInput,
                        onValueChange = { argInput = it },
                        label = { Text("arg1 (optional)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Button(
                        onClick = { viewModel.sendPiumartaMessage(selectedVt.name, selectorInput, argInput) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("control_plane_send_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = VTableCyan, contentColor = CanvasDeep),
                    ) {
                        Text("Send Message")
                    }
                    listOf("inspect", "status", "verify", "ping").forEach { quick ->
                        OutlinedButton(
                            onClick = {
                                selectorInput = quick
                                viewModel.sendPiumartaMessage(selectedVt.name, quick, argInput)
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("#$quick", fontSize = 11.sp)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Mutate Freddie Ternary Slot", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = slotKeyInput, onValueChange = { slotKeyInput = it }, label = { Text("Slot Key") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = slotValInput, onValueChange = { slotValInput = it }, label = { Text("Value") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    TernaryState.entries.forEach { st ->
                        FilterChip(
                            selected = slotState == st,
                            onClick = { slotState = st },
                            label = { Text("${st.symbol} ${st.label}", fontSize = 11.sp) },
                        )
                    }
                    Button(
                        onClick = { viewModel.mutateTernarySlot(selectedVt.name, slotKeyInput, slotValInput, slotState) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                    ) {
                        Text("Set Slot")
                    }
                }
            }
        }

        // SDLC Governance Gate Ledger (interactive approval toggle)
        item {
            StudioCard(accentColor = AmberWarn.copy(alpha = 0.45f)) {
                Text("SDLC Gate Approval Ledger (Gates 0..5)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.sdlcSnapshot.allPhases.forEach { phase ->
                        val approved = state.sdlcSnapshot.gateApprovals[phase.gateId] == true
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${phase.gateLabel}: ${phase.title}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text(phase.id, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextMuted)
                            }
                            OutlinedButton(
                                onClick = { viewModel.toggleGateApproval(phase.gateId) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(if (approved) "APPROVED" else "APPROVE", color = if (approved) SlotEmerald else AmberWarn, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * View 13: thing-studio (ThingNextStudio) — Interactive Piumarta Subsystems & 36 LLD Catalog
 */
@Composable
fun ThingNextLldStudioView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    var search by remember { mutableStateOf("") }
    var subsystemFilter by remember { mutableStateOf("All") }
    val subsystems = remember { listOf("All") + LldCatalog.llds.map { it.subsystem }.distinct() }

    val filtered = remember(search, subsystemFilter) {
        LldCatalog.llds.filter { lld ->
            val matchSub = subsystemFilter == "All" || lld.subsystem == subsystemFilter
            val q = search.trim().lowercase()
            val matchQ = q.isEmpty() || lld.id.lowercase().contains(q) ||
                lld.title.lowercase().contains(q) ||
                lld.specSummary.lowercase().contains(q) ||
                lld.vtableRef.lowercase().contains(q)
            matchSub && matchQ
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SectionHeader(
                title = "Aegis Subsystems & 36 LLD Studio",
                subtitle = "Full low-level design catalog (LLD-01..LLD-36) bound to live Piumarta vtables (@aegis/kernel) and ADR traceability.",
                badge = "${filtered.size}/36 LLDs",
                badgeColor = VTableCyan,
            )
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Filter LLD-01..36 by ID, subsystem, or vtable") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lld_studio_search_input"),
                singleLine = true,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                subsystems.forEach { sub ->
                    FilterChip(selected = subsystemFilter == sub, onClick = { subsystemFilter = sub }, label = { Text(sub, fontSize = 11.sp) })
                }
            }
        }

        items(filtered, key = { it.id }) { lld ->
            StudioCard(
                onClick = {
                    viewModel.selectVTable(lld.vtableRef)
                    viewModel.selectView(StudioView.KERNEL_CONTROL, subTabIndex = 0)
                },
                accentColor = if (lld.readiness == "Verified") SlotEmerald.copy(alpha = 0.4f) else AmberWarn.copy(alpha = 0.45f),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${lld.id} • ${lld.title}", style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                    StatusPill(lld.readiness.uppercase(), if (lld.readiness == "Verified") SlotEmerald else AmberWarn)
                }
                Spacer(Modifier.height(4.dp))
                Text(lld.specSummary, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Subsystem: ${lld.subsystem} • VTable: ${lld.vtableRef} • Gate: ${lld.verificationGate} • Refs: ${lld.adrRefs.joinToString(", ")}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = ConsoleCyan,
                )
            }
        }
    }
}
