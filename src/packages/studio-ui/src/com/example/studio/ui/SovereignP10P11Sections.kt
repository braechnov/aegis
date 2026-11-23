package com.example.studio.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.interop.InteropExportFormat
import com.example.studio.kernel.TernaryState
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.ConsoleCyan
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ParentViolet
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan

/**
 * P10 Live IPFS Kubo HTTP RPC & Deterministic CIDv1 Pinner Card.
 */
@Composable
fun IpfsRpcPinningCard(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val ipfs = state.ipfsNodeStatus
    var endpoint by remember(ipfs.endpointUrl) { mutableStateOf(ipfs.endpointUrl) }
    var pinName by remember { mutableStateOf("epoch0-aegis-snapshot.json") }
    var pinPayload by remember {
        mutableStateOf("""{"schema":"aegis.cas/v1","epoch":${state.kernelSnapshot.epoch},"vtables":${state.kernelSnapshot.totalVTables}}""")
    }

    StudioCard(accentColor = if (ipfs.reachable) SlotEmerald.copy(alpha = 0.55f) else VTableCyan.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("IPFS HTTP RPC & CIDv1 CAS Pinner (P10)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            StatusPill(
                text = if (ipfs.reachable) "KUBO RPC LIVE" else "CIDv1 LOCAL",
                color = if (ipfs.reachable) SlotEmerald else AmberWarn,
            )
        }
        Spacer(Modifier.height(6.dp))
        MonoCodeBlock(
            """
            RPC Endpoint: ${ipfs.endpointUrl}
            Agent:        ${ipfs.agentVersion}
            Remote Pins:  ${ipfs.pinnedCount} • Last probe: ${ipfs.lastChecked}
            """.trimIndent(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = endpoint,
            onValueChange = { endpoint = it },
            label = { Text("IPFS Kubo RPC URL (e.g. http://127.0.0.1:5001)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ipfs_rpc_endpoint_input"),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = pinName,
            onValueChange = { pinName = it },
            label = { Text("Artifact Filename") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = pinPayload,
            onValueChange = { pinPayload = it },
            label = { Text("Content to Address & Pin (CIDv1 raw SHA-256)") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            OutlinedButton(
                onClick = { viewModel.probeIpfsNode(endpoint) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ipfs_probe_button"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Probe IPFS node", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Probe /api/v0/version")
            }
            Button(
                onClick = { viewModel.pinToIpfsRpc(endpoint, pinName, pinPayload) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ipfs_pin_button"),
                colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
            ) {
                Icon(Icons.Rounded.Upload, contentDescription = "Pin CIDv1 to IPFS", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pin CIDv1")
            }
        }
        if (state.ipfsPinReceipts.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            state.ipfsPinReceipts.take(3).forEach { rec ->
                MonoCodeBlock("${rec.cidV1}\n${rec.name} (${rec.bytes} B) · ${if (rec.pinnedRemotely) "PINNED REMOTE" else "LOCAL CIDv1"} · ${rec.message}")
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

/**
 * P10 Live Tor Onion v3 Identity + SOCKS5 Probe & P11 Multi-Node Epistemic Federation Cards.
 */
@Composable
fun TorAndFederationCards(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val tor = state.torDaemonStatus
    val clipboard = LocalClipboardManager.current
    var socksHost by remember(tor.socksHost) { mutableStateOf(tor.socksHost) }
    var socksPort by remember(tor.socksPort) { mutableStateOf(tor.socksPort.toString()) }
    var newPeerOnion by remember { mutableStateOf("") }
    var newPeerLabel by remember { mutableStateOf("edge-node-02") }
    var incomingDeltaJson by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Real Tor Onion v3 + SOCKS5 Probe Card
        StudioCard(accentColor = ParentViolet.copy(alpha = 0.55f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sovereign Tor Onion v3 Identity & SOCKS5 Probe", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                StatusPill(
                    text = if (tor.socksProxyReachable) "SOCKS5 LIVE" else "ZERO-IP READY",
                    color = if (tor.socksProxyReachable) SlotEmerald else ParentViolet,
                )
            }
            Spacer(Modifier.height(6.dp))
            MonoCodeBlock(
                """
                onionV3:  ${tor.localOnionAddress}
                daemon:   ${tor.socksHost}:${tor.socksPort} (${if (tor.socksProxyReachable) "CONNECTED" else "NOT RUNNING"})
                circuit:  #${tor.circuitEpoch} • ${tor.detail}
                """.trimIndent(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = socksHost,
                    onValueChange = { socksHost = it },
                    label = { Text("SOCKS5 Host") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = socksPort,
                    onValueChange = { socksPort = it },
                    label = { Text("Port") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                Button(
                    onClick = { viewModel.probeTorSocks5(socksHost, socksPort.toIntOrNull() ?: 9050) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("tor_probe_socks5_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ParentViolet, contentColor = CanvasDeep),
                ) {
                    Text("Probe Orbot / Arti SOCKS5")
                }
                OutlinedButton(
                    onClick = { viewModel.rotateTorCircuit() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("tor_rotate_circuit_button"),
                ) {
                    Text("Rotate v3 Guard Circuit")
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = newPeerLabel,
                    onValueChange = { newPeerLabel = it },
                    label = { Text("Peer Label") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f),
                )
                OutlinedTextField(
                    value = newPeerOnion,
                    onValueChange = { newPeerOnion = it },
                    label = { Text("56-char .onion v3 Address") },
                    singleLine = true,
                    modifier = Modifier.weight(1.6f),
                )
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    if (newPeerOnion.isNotBlank()) {
                        viewModel.addTorOnionPeer(newPeerOnion, newPeerLabel)
                        newPeerOnion = ""
                    }
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("tor_add_peer_button"),
            ) {
                Text("Validate v3 Checksum & Add Kademlia Peer")
            }
        }

        // P11 Multi-Node /obj/aegis Epistemic Federation Card
        StudioCard(accentColor = VTableCyan.copy(alpha = 0.55f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Multi-Node /obj/aegis Epistemic Federation (P11)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                StatusPill("${state.federationPeers.size} Peer(s)", VTableCyan)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Deterministic Freddie 4-state CRDT join-semilattice (U < 0 < +1 < -1 veto). Export local epoch deltas or merge a remote peer delta into live vtables.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                Button(
                    onClick = { viewModel.exportFederationDelta() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("federation_export_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = VTableCyan, contentColor = CanvasDeep),
                ) {
                    Icon(Icons.Rounded.Hub, contentDescription = "Export local federation delta", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Local Delta")
                }
                OutlinedButton(
                    onClick = { viewModel.simulateRemotePeerFederationMerge() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("federation_sync_sample_button"),
                ) {
                    Text("Converge Remote Peer Delta")
                }
                OutlinedButton(
                    onClick = { viewModel.broadcastFederationDeltaToBroker() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("federation_broadcast_ws_button"),
                ) {
                    Text("Broadcast via WSS")
                }
                state.federationDeltaPreview?.let { delta ->
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(delta)) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy delta JSON", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Delta")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = incomingDeltaJson,
                onValueChange = { incomingDeltaJson = it },
                label = { Text("Paste Remote Node Delta JSON (aegis.federation.delta/v1)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("federation_import_input"),
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    if (incomingDeltaJson.isNotBlank()) {
                        viewModel.mergeFederationDelta(incomingDeltaJson, "external-peer")
                        incomingDeltaJson = ""
                    }
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("federation_merge_button"),
            ) {
                Text("Merge & Converge CRDT Lattice")
            }
            state.lastFederationReport?.let { rep ->
                Spacer(Modifier.height(8.dp))
                MonoCodeBlock("${rep.summary}\nSource: ${rep.sourceNodeId} • Converged Epoch: ${rep.convergedEpoch} • Veto Conflicts: ${rep.vetoConflicts}")
            }
            if (state.federationPeers.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                state.federationPeers.forEach { peer ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(peer.nodeId, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = ConsoleCyan)
                            Text("epoch ${peer.epoch} · ${peer.slotCount} slots · ${peer.lastSyncedAt}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                        TernaryBadge(peer.convergedState)
                    }
                }
            }
        }
    }
}

/**
 * P10 Open-Standard JSON-LD / W3C PROV-O / ServiceNow / Foundry Export & Import Card.
 */
@Composable
fun OpenInteropInterchangeCard(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val clipboard = LocalClipboardManager.current
    var selectedFormat by remember { mutableStateOf(InteropExportFormat.JSON_LD_PROV_O) }
    var importPayload by remember { mutableStateOf("") }

    StudioCard(accentColor = SlotEmerald.copy(alpha = 0.5f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Open-Standard Interchange (JSON-LD / PROV-O / ITSM)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            StatusPill("ZERO LOCK-IN", SlotEmerald)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Export live /obj/aegis vtables, Freddie epistemic slots, and BPMN approval receipts in open W3C JSON-LD/PROV-O, ServiceNow Table JSON, or Foundry ObjectSet JSON — or import external payloads directly into PiumartaKernel.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            InteropExportFormat.entries.forEach { fmt ->
                FilterChip(
                    selected = selectedFormat == fmt,
                    onClick = { selectedFormat = fmt },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    label = { Text(fmt.label, fontSize = 11.sp) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            Button(
                onClick = { viewModel.exportOpenInterop(selectedFormat) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("interop_export_button"),
                colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
            ) {
                Icon(Icons.Rounded.Download, contentDescription = "Export open-standard payload", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export ${selectedFormat.extension}")
            }
            state.interopExportPreview?.let { preview ->
                OutlinedButton(
                    onClick = { clipboard.setText(AnnotatedString(preview)) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("interop_copy_button"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy exported JSON", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
                OutlinedButton(
                    onClick = { importPayload = preview },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Load Into Import")
                }
            }
        }
        state.interopExportPreview?.let { preview ->
            Spacer(Modifier.height(8.dp))
            MonoCodeBlock(preview.take(900) + if (preview.length > 900) "\n... (${preview.length} chars total)" else "")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = importPayload,
            onValueChange = { importPayload = it },
            label = { Text("Import JSON-LD / ServiceNow / Foundry Payload") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("interop_import_input"),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                if (importPayload.isNotBlank()) {
                    viewModel.importOpenInterop(importPayload)
                }
            },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("interop_import_button"),
        ) {
            Text("Import & Hydrate Into PiumartaKernel")
        }
        state.lastInteropImportReceipt?.let { rec ->
            Spacer(Modifier.height(6.dp))
            MonoCodeBlock("${rec.summary}\nPROV URI: ${rec.provActivityUri} • ${rec.timestampIso}")
        }
    }
}

/**
 * P11 Hardware-Backed Android Keystore Attestation, Key Rotation & CRL Card.
 */
@Composable
fun HardwareAttestationCard(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val att = state.hardwareAttestation
    StudioCard(accentColor = if (att.activeKey.hardwareBacked) SlotEmerald.copy(alpha = 0.6f) else AmberWarn.copy(alpha = 0.55f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Hardware Key Attestation & Revocation (P11)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            StatusPill(
                text = att.activeKey.backing.replace("ANDROID_KEYSTORE_", "KS "),
                color = if (att.activeKey.hardwareBacked) SlotEmerald else AmberWarn,
            )
        }
        Spacer(Modifier.height(6.dp))
        MonoCodeBlock(
            """
            Active Key: ${att.activeKey.keyId} (${att.activeKey.algorithm})
            Backing:    ${att.activeKey.backing} (hw=${att.activeKey.hardwareBacked})
            Rotations:  ${att.rotationCount} • Revoked CRL: ${att.revokedKeyIds.size} key(s)
            PubKey:     ${att.activeKey.publicKeyBase64.take(44)}...
            """.trimIndent(),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            Button(
                onClick = { viewModel.rotateHardwareAttestationKey() },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("hw_rotate_key_button"),
                colors = ButtonDefaults.buttonColors(containerColor = AmberWarn, contentColor = CanvasDeep),
            ) {
                Icon(Icons.Rounded.Key, contentDescription = "Rotate hardware signing key", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Rotate Key & Revoke Prior")
            }
            OutlinedButton(
                onClick = { viewModel.verifyHardwareAttestationAndRevocation() },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("hw_verify_crl_button"),
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = "Sign and verify attestation", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sign & Verify Envelope")
            }
        }
        state.lastHardwareAttestationDetail?.let { detail ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = detail,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = if (detail.contains("VERIFIED") || detail.contains("PASS")) SlotEmerald else CoralDanger,
            )
        }
        Spacer(Modifier.height(6.dp))
        MonoCodeBlock(att.manifestRevocationJson)
    }
}
