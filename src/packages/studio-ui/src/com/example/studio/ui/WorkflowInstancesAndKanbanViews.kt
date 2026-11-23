package com.example.studio.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.studio.viewmodel.KanbanColumn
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

@Composable
fun SdlcWorkflowInstancesView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    var title by remember { mutableStateOf("") }
    var epic by remember { mutableStateOf("EPIC-SOVEREIGN") }
    var assignee by remember { mutableStateOf("kernel-eng") }
    var branch by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Per-Feature SDLC Workflow Instances",
                subtitle = "Persisted to .sdlc-workflows.json with write-through S3 bucket sync (${state.persistenceStatus.mode.name}).",
                badge = "${state.featureInstances.size} Active",
                badgeColor = VTableCyan,
            )
        }

        // Create Feature Instance Card
        item {
            StudioCard(accentColor = VTableCyan.copy(alpha = 0.4f)) {
                Text("Spawn Feature Workflow Instance", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Feature Title") },
                    placeholder = { Text("e.g., Ed25519 Offline License Guard") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workflow_title_input"),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = epic,
                        onValueChange = { epic = it },
                        label = { Text("Epic") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = assignee,
                        onValueChange = { assignee = it },
                        label = { Text("Assignee") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = branch,
                        onValueChange = { branch = it },
                        label = { Text("Git Branch (optional)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                viewModel.createFeatureWorkflow(title, epic, assignee, branch)
                                title = ""
                                branch = ""
                            }
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("workflow_create_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = VTableCyan, contentColor = CanvasDeep),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_create_instance))
                        Spacer(Modifier.width(4.dp))
                        Text("Create")
                    }
                }
            }
        }

        // Feature Instance List
        items(state.featureInstances, key = { it.id }) { inst ->
            val phaseIndex = state.sdlcSnapshot.allPhases.indexOfFirst { it.id == inst.currentPhaseId }.coerceAtLeast(0)
            val progress = (phaseIndex + 1).toFloat() / state.sdlcSnapshot.allPhases.size.toFloat()
            val isFinal = phaseIndex >= state.sdlcSnapshot.allPhases.lastIndex

            StudioCard(accentColor = if (isFinal) SlotEmerald else ParentViolet.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${inst.id} • ${inst.title}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            text = "${inst.epic} • ${inst.assignee} • ${inst.branch}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = ConsoleCyan,
                        )
                    }
                    StatusPill(inst.gateStatus, if (isFinal) SlotEmerald else AmberWarn)
                }

                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (isFinal) SlotEmerald else VTableCyan,
                )
                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Phase: ${inst.currentPhaseId} • Tests: ${inst.testsPassing}/${inst.testsTotal}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = TextMuted,
                        )
                        Text(
                            text = "Artifacts: ${inst.artifacts.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                    Button(
                        onClick = { viewModel.advanceFeatureWorkflow(inst.id) },
                        enabled = !isFinal,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("workflow_advance_${inst.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                    ) {
                        Icon(Icons.Rounded.FastForward, contentDescription = stringResource(R.string.cd_advance_phase))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isFinal) "Released" else "Advance")
                    }
                }
            }
        }
    }
}

@Composable
fun KanbanDeliveryBoardView(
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
                title = "Kanban Delivery Board",
                subtitle = "Strict per-column WIP ceilings & Definition-of-Done checklist gate enforcement (ADR-028 / LLD-33).",
                badge = "${state.kanbanCards.size} Work Items",
                badgeColor = ParentViolet,
            )
        }

        if (state.kanbanWarning != null) {
            item {
                StudioCard(accentColor = CoralDanger) {
                    Text(state.kanbanWarning, style = MaterialTheme.typography.bodyMedium, color = CoralDanger)
                }
            }
        }

        // WIP Summary Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KanbanColumn.entries.forEach { col ->
                    val count = state.kanbanCards.count { it.column == col }
                    val atCap = count >= col.wipLimit
                    MetricTile(
                        label = "${col.label} WIP",
                        value = "$count/${col.wipLimit}",
                        accent = if (atCap) CoralDanger else VTableCyan,
                        modifier = Modifier.width(136.dp),
                    )
                }
            }
        }

        // Columns
        KanbanColumn.entries.forEach { col ->
            val colCards = state.kanbanCards.filter { it.column == col }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${col.label} (${colCards.size}/${col.wipLimit})",
                        style = MaterialTheme.typography.titleMedium,
                        color = VTableCyan,
                    )
                    StatusPill(
                        text = if (colCards.size >= col.wipLimit) "WIP CAP REACHED" else "CAPACITY OK",
                        color = if (colCards.size >= col.wipLimit) CoralDanger else SlotEmerald,
                    )
                }
            }
            items(colCards, key = { it.id }) { card ->
                StudioCard(accentColor = if (col == KanbanColumn.DONE) SlotEmerald.copy(alpha = 0.5f) else com.example.ui.theme.BorderSlate) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${card.id} • ${card.title}", style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                        StatusPill("${card.lldRef} • ${card.owner}", ParentViolet)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Definition of Done:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    card.dodChecks.forEachIndexed { idx, (label, checked) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleKanbanDod(card.id, idx) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { viewModel.toggleKanbanDod(card.id, idx) },
                                colors = CheckboxDefaults.colors(checkedColor = SlotEmerald),
                            )
                            Text(label, style = MaterialTheme.typography.bodySmall, color = if (checked) SlotEmerald else TextPrimary)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        KanbanColumn.entries.filter { it != col }.forEach { target ->
                            OutlinedButton(
                                onClick = { viewModel.moveKanbanCard(card.id, target) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text("Move -> ${target.label}", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
