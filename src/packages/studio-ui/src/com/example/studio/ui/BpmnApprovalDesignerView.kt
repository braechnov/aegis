package com.example.studio.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.bpmn.ApprovalDecision
import com.example.studio.bpmn.BpmnFlowCondition
import com.example.studio.bpmn.BpmnInstanceStatus
import com.example.studio.bpmn.BpmnNode
import com.example.studio.bpmn.BpmnNodeType
import com.example.studio.bpmn.BpmnPresets
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTvMode
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan

@Composable
fun BpmnApprovalDesignerView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    val clipboard = LocalClipboardManager.current
    val workflow = state.bpmnWorkflow
    val validation = state.bpmnValidation
    val activeInstance = state.bpmnInstances.firstOrNull { it.id == state.activeBpmnInstanceId }
        ?: state.bpmnInstances.firstOrNull()
    val selectedNode = workflow.nodes.firstOrNull { it.id == state.bpmnSelectedNodeId }

    var connectMode by remember { mutableStateOf(false) }
    var connectSourceId by remember { mutableStateOf<String?>(null) }
    var connectCondition by remember { mutableStateOf(BpmnFlowCondition.ALWAYS) }
    var actorInput by remember { mutableStateOf("Freddie") }
    var commentInput by remember { mutableStateOf("") }
    var copiedXml by remember { mutableStateOf(false) }

    val pendingApprovalNodes = remember(activeInstance, workflow) {
        if (activeInstance == null) {
            emptyList()
        } else {
            activeInstance.activeNodeIds.mapNotNull { id ->
                workflow.nodes.firstOrNull { it.id == id && it.type == BpmnNodeType.APPROVAL_TASK }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "BPMN 2.0 Approval Engine & Visual Designer",
                subtitle = "Design executable approval flows (XOR/AND gateways, quorum sign-offs, Freddie 4-state ternary slots), run live tokens, verify deadlock freedom, and export standard BPMN 2.0 XML.",
                badge = if (validation.isDeadlockFree) "0 Deadlocks" else "Check Graph",
                badgeColor = if (validation.isDeadlockFree) SlotEmerald else CoralDanger,
            )
        }

        // 1. Preset Switcher & Top Execution Actions
        item {
            StudioCard(accentColor = VTableCyan.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("PRESETS:", fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily, color = TextMuted)
                    BpmnPresets.all.forEachIndexed { idx, (label, _) ->
                        val selected = workflow.name.contains(label.substringBefore(" "), ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                connectMode = false
                                connectSourceId = null
                                viewModel.loadBpmnPreset(idx)
                            },
                            label = { Text(label, fontSize = 12.sp) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("bpmn_preset_$idx"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VTableCyan.copy(alpha = 0.22f),
                                selectedLabelColor = VTableCyan,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { viewModel.startBpmnInstance() },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("bpmn_run_workflow_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run Approval Flow")
                    }
                    OutlinedButton(
                        onClick = { viewModel.validateBpmnWorkflow() },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("bpmn_validate_button"),
                    ) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Verify Deadlocks")
                    }
                    OutlinedButton(
                        onClick = { viewModel.saveBpmnWorkflow() },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("bpmn_save_s3_button"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save S3")
                    }
                    OutlinedButton(
                        onClick = {
                            copiedXml = false
                            viewModel.exportBpmnXml()
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("bpmn_export_xml_button"),
                    ) {
                        Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("BPMN 2.0 XML")
                    }
                }
            }
        }

        // 2. Visual Designer Palette + Interactive Canvas
        item {
            StudioCard(accentColor = if (connectMode) AmberWarn else BorderSlate) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${workflow.name} (${workflow.nodes.size} nodes · ${workflow.flows.size} flows)",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (activeInstance != null) {
                        val stColor = when (activeInstance.status) {
                            BpmnInstanceStatus.COMPLETED -> SlotEmerald
                            BpmnInstanceStatus.AWAITING_APPROVAL -> AmberWarn
                            BpmnInstanceStatus.REJECTED_END, BpmnInstanceStatus.HALTED -> CoralDanger
                            BpmnInstanceStatus.RUNNING -> VTableCyan
                        }
                        StatusPill(activeInstance.status.label.uppercase(), stColor)
                    }
                }
                Spacer(Modifier.height(8.dp))

                // Palette bar: Add BPMN nodes & toggle Connect Edge mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(
                        BpmnNodeType.APPROVAL_TASK to "+ Approval",
                        BpmnNodeType.SERVICE_TASK to "+ Service",
                        BpmnNodeType.EXCLUSIVE_GATEWAY to "+ XOR",
                        BpmnNodeType.PARALLEL_GATEWAY to "+ AND",
                        BpmnNodeType.END_EVENT to "+ End",
                    ).forEach { (nodeType, label) ->
                        OutlinedButton(
                            onClick = { viewModel.addBpmnNode(nodeType) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("bpmn_add_${nodeType.name.lowercase()}"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(label, fontSize = 11.sp)
                        }
                    }

                    FilterChip(
                        selected = connectMode,
                        onClick = {
                            connectMode = !connectMode
                            connectSourceId = null
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = { Text(if (connectMode) "Connecting..." else "Connect Flow", fontSize = 11.sp) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("bpmn_connect_mode_toggle"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberWarn.copy(alpha = 0.24f),
                            selectedLabelColor = AmberWarn,
                        ),
                    )
                }

                AnimatedVisibility(
                    visible = connectMode,
                    enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Flow Condition:", fontSize = 11.sp, color = AmberWarn, fontFamily = JetBrainsMonoFontFamily)
                        BpmnFlowCondition.entries.forEach { cond ->
                            FilterChip(
                                selected = connectCondition == cond,
                                onClick = { connectCondition = cond },
                                label = { Text(cond.label, fontSize = 11.sp) },
                                modifier = Modifier.testTag("bpmn_cond_${cond.label}"),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                BpmnDesignerCanvas(
                    workflow = workflow,
                    activeInstance = activeInstance,
                    selectedNodeId = state.bpmnSelectedNodeId,
                    connectMode = connectMode,
                    connectSourceId = connectSourceId,
                    onNodeTapped = { tappedId ->
                        if (connectMode) {
                            if (tappedId == null) {
                                connectSourceId = null
                            } else if (connectSourceId == null) {
                                connectSourceId = tappedId
                            } else if (connectSourceId != tappedId) {
                                viewModel.connectBpmnNodes(connectSourceId!!, tappedId, connectCondition)
                                connectSourceId = null
                            }
                        } else {
                            viewModel.selectBpmnNode(tappedId)
                        }
                    },
                    onNodeDragged = { id, x, y -> viewModel.moveBpmnNode(id, x, y) },
                    onAutoLayout = { viewModel.autoLayoutBpmnWorkflow() },
                )
            }
        }

        // 3. Selected Node Property Inspector
        item {
            AnimatedVisibility(
                visible = selectedNode != null,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                selectedNode?.let { node ->
                    BpmnNodeInspectorCard(
                        node = node,
                        outgoingFlows = workflow.flows.filter { it.sourceId == node.id },
                        nodeLabels = workflow.nodes.associate { it.id to it.label },
                        onUpdate = { viewModel.updateBpmnNode(it) },
                        onDeleteFlow = { viewModel.deleteBpmnFlow(it) },
                        onDeleteNode = { viewModel.deleteBpmnNode(node.id) },
                        onClose = { viewModel.selectBpmnNode(null) },
                    )
                }
            }
        }

        // 4. Live Approval Inbox & Execution Timeline
        item {
            StudioCard(
                accentColor = if (pendingApprovalNodes.isNotEmpty()) AmberWarn.copy(alpha = 0.7f) else SlotEmerald.copy(alpha = 0.45f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Live Approval Inbox & Token Execution",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                    StatusPill(
                        text = "${pendingApprovalNodes.size} PENDING",
                        color = if (pendingApprovalNodes.isNotEmpty()) AmberWarn else SlotEmerald,
                    )
                }
                Spacer(Modifier.height(8.dp))

                if (activeInstance == null) {
                    Text(
                        text = "No active BPMN instance yet. Tap 'Run Approval Flow' above to spawn a token, step through automated Service Tasks, and test live human approval sign-offs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                } else {
                    if (pendingApprovalNodes.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = actorInput,
                                onValueChange = { actorInput = it },
                                label = { Text("Approver Name", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("bpmn_approver_name_input"),
                            )
                            OutlinedTextField(
                                value = commentInput,
                                onValueChange = { commentInput = it },
                                label = { Text("Rationale / Audit Note", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("bpmn_approver_comment_input"),
                            )
                        }
                        Spacer(Modifier.height(10.dp))

                        pendingApprovalNodes.forEach { apprNode ->
                            val count = activeInstance.approvalCounts[apprNode.id] ?: 0
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = CanvasDeep,
                                border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.55f)),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = apprNode.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary,
                                            )
                                            Text(
                                                text = "Role: ${apprNode.approverRole} · Quorum: $count/${apprNode.requiredApprovals} · SLA: ${apprNode.slaMinutes}m · Epistemic: [0 UNBOUND]",
                                                fontSize = 11.sp,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = AmberWarn,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.submitBpmnApproval(
                                                    instanceId = activeInstance.id,
                                                    nodeId = apprNode.id,
                                                    actorName = actorInput,
                                                    decision = ApprovalDecision.APPROVED,
                                                    comment = commentInput,
                                                )
                                                commentInput = ""
                                            },
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("bpmn_approve_${apprNode.id}"),
                                            colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Approve")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.submitBpmnApproval(
                                                    instanceId = activeInstance.id,
                                                    nodeId = apprNode.id,
                                                    actorName = actorInput,
                                                    decision = ApprovalDecision.REQUEST_CHANGES,
                                                    comment = commentInput,
                                                )
                                                commentInput = ""
                                            },
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("bpmn_changes_${apprNode.id}"),
                                        ) {
                                            Text("Changes")
                                        }
                                        Button(
                                            onClick = {
                                                viewModel.submitBpmnApproval(
                                                    instanceId = activeInstance.id,
                                                    nodeId = apprNode.id,
                                                    actorName = actorInput,
                                                    decision = ApprovalDecision.REJECTED,
                                                    comment = commentInput,
                                                )
                                                commentInput = ""
                                            },
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("bpmn_reject_${apprNode.id}"),
                                            colors = ButtonDefaults.buttonColors(containerColor = CoralDanger, contentColor = CanvasDeep),
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Reject")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Approval Audit Receipts + Execution Log
                    if (activeInstance.approvalReceipts.isNotEmpty()) {
                        Text(
                            text = "W3C PROV-O Approval Receipts (${activeInstance.approvalReceipts.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = VTableCyan,
                        )
                        Spacer(Modifier.height(4.dp))
                        activeInstance.approvalReceipts.asReversed().forEach { rcpt ->
                            val c = if (rcpt.decision == ApprovalDecision.APPROVED) SlotEmerald else CoralDanger
                            Text(
                                text = "[${rcpt.timestampIso}] ${rcpt.nodeLabel} · ${rcpt.decision.label} by ${rcpt.actorName} (${rcpt.role}) [${rcpt.epistemicState}] — ${rcpt.comment}",
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = c,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    Text(
                        text = "Token Trace (${activeInstance.id} · ${activeInstance.status.label})",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextMuted,
                    )
                    Spacer(Modifier.height(4.dp))
                    MonoCodeBlock(activeInstance.executionLog.takeLast(8).joinToString("\n"))
                }
            }
        }

        // 5. Formal Maude Deadlock Proof & Optional BPMN 2.0 XML Export
        item {
            StudioCard(accentColor = if (validation.isDeadlockFree) SlotEmerald.copy(alpha = 0.45f) else CoralDanger.copy(alpha = 0.6f)) {
                Text(
                    text = "Graph Liveness Proof & Synthesized Maude Specification",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(6.dp))
                validation.findings.forEach { f ->
                    val col = when (f.severity) {
                        "ERROR" -> CoralDanger
                        "WARN" -> AmberWarn
                        else -> SlotEmerald
                    }
                    Text(
                        text = "[${f.severity}] ${f.message}",
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = col,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                MonoCodeBlock(validation.maudeSpecPreview)

                state.bpmnXmlPreview?.let { xml ->
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = BorderSlate)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Standard BPMN 2.0 XML (bpmn.io / Camunda compatible)",
                            style = MaterialTheme.typography.labelLarge,
                            color = VTableCyan,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(xml))
                                copiedXml = true
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("bpmn_copy_xml_button"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (copiedXml) "Copied XML!" else "Copy XML", fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    MonoCodeBlock(xml)
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = BorderSlate)
                Spacer(Modifier.height(8.dp))
                var importXmlText by remember { mutableStateOf("") }
                Text(
                    text = "Import BPMN 2.0 XML (Camunda / bpmn.io / Aegis)",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = importXmlText,
                    onValueChange = { importXmlText = it },
                    label = { Text("Paste <bpmn:definitions>...</bpmn:definitions> XML") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bpmn_import_xml_input"),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        if (importXmlText.isNotBlank()) {
                            viewModel.importBpmnXml(importXmlText)
                            importXmlText = ""
                        }
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("bpmn_import_xml_button"),
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import BPMN 2.0 XML to Canvas", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun BpmnNodeInspectorCard(
    node: BpmnNode,
    outgoingFlows: List<com.example.studio.bpmn.BpmnSequenceFlow>,
    nodeLabels: Map<String, String>,
    onUpdate: (BpmnNode) -> Unit,
    onDeleteFlow: (String) -> Unit,
    onDeleteNode: () -> Unit,
    onClose: () -> Unit,
) {
    StudioCard(accentColor = VTableCyan.copy(alpha = 0.65f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Inspector · ${node.type.displayName} (${node.id})",
                style = MaterialTheme.typography.titleSmall,
                color = VTableCyan,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onClose,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
            ) {
                Text("Done", fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = node.label,
            onValueChange = { onUpdate(node.copy(label = it)) },
            label = { Text("Node Label", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bpmn_inspector_label_input"),
        )

        if (node.type == BpmnNodeType.APPROVAL_TASK) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = node.approverRole,
                    onValueChange = { onUpdate(node.copy(approverRole = it)) },
                    label = { Text("Approver Role", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bpmn_inspector_role_input"),
                )
                OutlinedButton(
                    onClick = { onUpdate(node.copy(requiredApprovals = (node.requiredApprovals - 1).coerceAtLeast(1))) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("-")
                }
                Text(
                    text = "Quorum ${node.requiredApprovals}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AmberWarn,
                )
                OutlinedButton(
                    onClick = { onUpdate(node.copy(requiredApprovals = (node.requiredApprovals + 1).coerceAtMost(5))) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("+")
                }
            }
        }

        if (node.type == BpmnNodeType.SERVICE_TASK) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = node.vtableName,
                    onValueChange = { onUpdate(node.copy(vtableName = it)) },
                    label = { Text("Piumarta VTable", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = node.selector,
                    onValueChange = { onUpdate(node.copy(selector = it)) },
                    label = { Text("Selector", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (outgoingFlows.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Outgoing Sequence Flows:", fontSize = 11.sp, color = TextMuted, fontFamily = JetBrainsMonoFontFamily)
            outgoingFlows.forEach { flow ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "-> ${nodeLabels[flow.targetId] ?: flow.targetId} [${flow.condition.label}]",
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = { onDeleteFlow(flow.id) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                    ) {
                        Text("Remove", fontSize = 11.sp, color = CoralDanger)
                    }
                }
            }
        }

        if (node.type != BpmnNodeType.START_EVENT) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onDeleteNode,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("bpmn_inspector_delete_node"),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, tint = CoralDanger, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Delete Node", color = CoralDanger)
            }
        }
    }
}
