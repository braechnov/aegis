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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.kernel.TernaryState
import com.example.studio.persistence.PersistenceMode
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

/**
 * View 7: thin-host (ThinHostMultiplexerView)
 */
@Composable
fun ThinHostMultiplexerView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    var activeDomain by remember { mutableStateOf("vm-kernel-dev") }
    val domains = listOf(
        Triple("vm-kernel-dev", "/dev/pts/0 • Firecracker 125ms", "CYAN_TRUSTED"),
        Triple("vm-cleanroom", "/dev/pts/2 • systemd-nspawn", "EMERALD_CLEAN"),
        Triple("vm-tor-relay", "/dev/pts/4 • Onion v3 isolated", "VIOLET_MESH"),
        Triple("vm-untrusted-web", "/dev/pts/7 • Zero clipboard", "CORAL_SANDBOX"),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Thin-Host Multi-VM Display & PTY Multiplexer",
                subtitle = "Zero-trust Wayland surface isolation and systemd-nspawn / pts multiplexer across guest domains (ADR-013 / ADR-014).",
                badge = "4 Active Domains",
                badgeColor = VTableCyan,
            )
        }

        items(domains, key = { it.first }) { (name, pts, trust) ->
            val selected = activeDomain == name
            StudioCard(
                onClick = {
                    activeDomain = name
                    viewModel.mutateTernarySlot("ThinHostMux_vt", "focused_surface", name, TernaryState.RESOLVED)
                },
                accentColor = if (selected) VTableCyan else com.example.ui.theme.BorderSlate,
                elevated = selected,
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.titleSmall, color = if (selected) VTableCyan else TextPrimary)
                    StatusPill(trust, if (trust.contains("CORAL")) CoralDanger else SlotEmerald)
                }
                Spacer(Modifier.height(4.dp))
                Text(pts, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = ConsoleCyan)
            }
        }

        item {
            StudioCard(accentColor = ParentViolet.copy(alpha = 0.45f)) {
                Text("Focused PTY Stream — $activeDomain", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                MonoCodeBlock(
                    """
                    [thin-host-mux] attaching $activeDomain via virtio-vsock:4096
                    [nspawn] overlayfs lowerdir=/ro/lfs-12.4 upperdir=tmpfs
                    [wayland] border-trust-frame=LOCKED clipboard-bridge=DENY
                    root@$activeDomain:~# ls /obj/ThinHostMux_vt
                    active_surfaces  focused_surface=$activeDomain  pty_channels
                    """.trimIndent(),
                )
            }
        }
    }
}

/**
 * View 8: cleanroom (CleanRoomPipelineView) — Contract Ingestion & Freddie 4-State Ternary Evaluator
 */
@Composable
fun CleanRoomPipelineView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    var lhs by remember { mutableStateOf(TernaryState.RESOLVED) }
    var rhs by remember { mutableStateOf(TernaryState.UNOBSERVED) }
    var liveEval by remember { mutableStateOf("Tap Evaluate to invoke send(ternary_vt, #evaluateTernary)") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Clean-Room Pipeline & Freddie 4-State Ternary Logic",
                subtitle = "Two-room behavioral contract ingestion verified with epistemic states {-1 REJECTED, 0 UNBOUND, +1 RESOLVED, U UNOBSERVED} (ADR-002 / ADR-027).",
                badge = "Clean Barrier +1",
                badgeColor = SlotEmerald,
            )
        }

        item {
            StudioCard(accentColor = ParentViolet.copy(alpha = 0.5f)) {
                Text("Interactive Freddie Ternary Evaluator (Live ternary_vt)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Text("Operand A:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TernaryState.entries.forEach { st ->
                        FilterChip(selected = lhs == st, onClick = { lhs = st }, label = { Text("${st.symbol} ${st.label}", fontSize = 11.sp) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Operand B:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TernaryState.entries.forEach { st ->
                        FilterChip(selected = rhs == st, onClick = { rhs = st }, label = { Text("${st.symbol} ${st.label}", fontSize = 11.sp) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("A AND B:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    TernaryBadge(lhs.and(rhs))
                    Text("A OR B:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    TernaryBadge(lhs.or(rhs))
                    Text("NOT A:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    TernaryBadge(lhs.not())
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        liveEval = viewModel.kernel.send("ternary_vt", "evaluateTernary", "${lhs.symbol},${rhs.symbol}")
                        viewModel.sendPiumartaMessage("ternary_vt", "evaluateTernary", "${lhs.symbol},${rhs.symbol}")
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("cleanroom_eval_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = VTableCyan, contentColor = CanvasDeep),
                ) {
                    Text("Invoke Kernel ternary_vt")
                }
                Spacer(Modifier.height(8.dp))
                MonoCodeBlock(liveEval)
            }
        }

        item {
            StudioCard {
                Text("Two-Room Contract Clauses", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                val clauses = listOf(
                    Triple("CR-01: Zero host Map/Set inside Piumarta kernel", "ADR-001", TernaryState.RESOLVED),
                    Triple("CR-02: META II self-hosting bootstrap equivalence", "ADR-004", TernaryState.RESOLVED),
                    Triple("CR-03: Thin-Host Wayland clipboard isolation", "ADR-013", TernaryState.UNBOUND),
                    Triple("CR-04: Ambient root privilege escalation", "ADR-033", TernaryState.REJECTED),
                    Triple("CR-05: External third-party hardware attestation", "ADR-037", TernaryState.UNOBSERVED),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    clauses.forEach { (desc, adr, st) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                Text(adr, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextMuted)
                            }
                            TernaryBadge(st)
                        }
                    }
                }
            }
        }
    }
}

/**
 * View 9: storage-cas (DecentralizedStorageView) — LIVE S3 Bucket Persistence Adapter + IPFS + Kademlia DHT CAS
 */
@Composable
fun DecentralizedStorageView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    val s3 = state.persistenceStatus
    var artifactName by remember { mutableStateOf("seed-snapshot-v1") }
    var artifactPayload by remember { mutableStateOf("""{"project":"thing-next","epoch":${state.kernelSnapshot.epoch},"vtables":${state.kernelSnapshot.totalVTables}}""") }

    val modeColor = when (s3.mode) {
        PersistenceMode.S3_WRITE_THROUGH -> SlotEmerald
        PersistenceMode.LOCAL_FALLBACK_UNCONFIGURED -> AmberWarn
        PersistenceMode.S3_DEGRADED_LOCAL_FALLBACK -> CoralDanger
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "S3 Bucket Persistence & Decentralized CAS",
                subtitle = "AWS SigV4 S3 write-through persistence adapter (.sdlc-workflows.json, .sdlc-model-sync.json, .copilot-vault.json, CAS objects) paired with IPFS CIDv1 & Kademlia DHT (ADR-012).",
                badge = s3.mode.name,
                badgeColor = modeColor,
            )
        }

        // S3 Adapter Telemetry & Read-Only Configuration Summary (Secrets configured via AI Studio Secrets panel)
        item {
            StudioCard(accentColor = modeColor.copy(alpha = 0.55f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Composite S3 Persistence Adapter", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    StatusPill(
                        text = if (s3.credentialsConfigured) "S3 SIGV4 READY" else "LOCAL FALLBACK",
                        color = modeColor,
                    )
                }
                Spacer(Modifier.height(6.dp))
                MonoCodeBlock(
                    """
                    Bucket:   ${s3.bucketDisplay}
                    Region:   ${s3.region}
                    Endpoint: ${s3.endpoint}
                    Prefix:   ${s3.keyPrefix}
                    Synced:   ${s3.syncedObjectCount} S3 PUT(s) • Last sync: ${s3.lastSyncTime}
                    Keys:     .sdlc-workflows.json | .sdlc-model-sync.json | .copilot-vault.json | cas/*
                    """.trimIndent(),
                )
                if (!s3.credentialsConfigured) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Configure S3_BUCKET_NAME, S3_REGION, S3_ENDPOINT, S3_ACCESS_KEY_ID, and S3_SECRET_ACCESS_KEY in the AI Studio Secrets panel to activate live S3 bucket replication.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberWarn,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    Button(
                        onClick = { viewModel.syncAllToS3Bucket() },
                        enabled = !state.isS3Syncing,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("s3_push_all_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                    ) {
                        if (state.isS3Syncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CanvasDeep)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Push All State to S3")
                    }
                    OutlinedButton(
                        onClick = { viewModel.pullAllFromS3Bucket() },
                        enabled = !state.isS3Syncing,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("s3_pull_list_button"),
                    ) {
                        Text("Pull & List S3 Bucket")
                    }
                }
            }
        }

        // Pin New CAS Object to S3
        item {
            StudioCard(accentColor = VTableCyan.copy(alpha = 0.4f)) {
                Text("Pin Content-Addressed Object (CAS -> S3 + Local)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = artifactName,
                    onValueChange = { artifactName = it },
                    label = { Text("Artifact Key Name (stored under cas/<name>.json)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cas_artifact_name_input"),
                    singleLine = true,
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = artifactPayload,
                    onValueChange = { artifactPayload = it },
                    label = { Text("JSON Payload") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.pinCasObjectToS3(artifactName, artifactPayload) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("cas_pin_s3_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = VTableCyan, contentColor = CanvasDeep),
                ) {
                    Text("Write SHA-256 CAS Object to S3")
                }
            }
        }

        // P10 Live IPFS Kubo HTTP RPC & Deterministic CIDv1 Pinner
        item {
            IpfsRpcPinningCard(state = state, viewModel = viewModel)
        }

        if (state.s3RemoteKeys.isNotEmpty()) {
            item {
                StudioCard(accentColor = SlotEmerald.copy(alpha = 0.45f)) {
                    Text("Remote S3 Bucket Objects (${state.s3RemoteKeys.size})", style = MaterialTheme.typography.titleSmall, color = SlotEmerald)
                    Spacer(Modifier.height(6.dp))
                    MonoCodeBlock(state.s3RemoteKeys.joinToString("\n"))
                }
            }
        }

        // Recent Persistence Receipts
        item {
            Text("Persistence Write Receipts (${s3.recentReceipts.size})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        }

        items(s3.recentReceipts.take(8)) { rec ->
            StudioCard(accentColor = if (rec.backend == "S3+LOCAL") SlotEmerald.copy(alpha = 0.5f) else AmberWarn.copy(alpha = 0.35f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(rec.key, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = ConsoleCyan, modifier = Modifier.weight(1f))
                    StatusPill(rec.backend, if (rec.backend == "S3+LOCAL") SlotEmerald else AmberWarn)
                }
                Spacer(Modifier.height(4.dp))
                Text(rec.message, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                Text(
                    text = "sha256=${rec.sha256Hex.take(18)}... • ${rec.bytes} B • ${rec.timestamp}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = TextMuted,
                )
            }
        }
    }
}

/**
 * View 10: tor-mesh (TorMeshGatewayView)
 */
@Composable
fun TorMeshGatewayView(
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
                title = "Tor Onion v3 Mesh & /obj/aegis Epistemic Federation",
                subtitle = "RFC-validated Ed25519 Onion v3 hidden services, Kademlia XOR routing, Orbot/Arti SOCKS5 probe, and Freddie 4-state CRDT fleet convergence (ADR-010 / ADR-011).",
                badge = "Circuit #${state.torDaemonStatus.circuitEpoch}",
                badgeColor = ParentViolet,
            )
        }

        item {
            TorAndFederationCards(state = state, viewModel = viewModel)
        }

        item {
            Text(
                text = "Kademlia XOR Routing Table (${state.torPeers.size} v3 Peers)",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
        }

        items(state.torPeers, key = { it.onionAddress }) { peer ->
            StudioCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${peer.label} · ${peer.onionAddress.take(22)}...onion", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = ConsoleCyan, modifier = Modifier.weight(1f))
                    StatusPill(peer.epistemicStatus, if (peer.validV3Format) SlotEmerald else CoralDanger)
                }
                Text(
                    text = "XOR dist ${peer.xorDistanceHex} • v3 checksum=${if (peer.validV3Format) "VALID" else "INVALID"} • SOCKS5=${if (peer.reachableViaSocks) "LIVE" else "STANDBY"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }
    }
}

/**
 * View 11: dual-workflow (DualWorkflowEngineView) — Interactive BPMN 2.0 Approval Engine,
 * Visual Designer & Maude Deadlock-Free Rewriting Verifier.
 */
@Composable
fun DualWorkflowEngineView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    BpmnApprovalDesignerView(state = state, viewModel = viewModel)
}
