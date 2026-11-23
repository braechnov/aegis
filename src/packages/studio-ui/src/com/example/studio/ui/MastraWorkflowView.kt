package com.example.studio.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.ConsoleCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTvMode
import com.example.ui.theme.PanelBg
import com.example.ui.theme.ParentViolet
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan

@Composable
fun MastraWorkflowView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    var contextInput by remember { mutableStateOf("""{"target":"authoritative-seed","strictGates":true}""") }
    var modelTab by remember { mutableIntStateOf(0) }
    val tabTitles = listOf("Phases", "Gates", "Transitions", "ArchiMate C4")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (isTv) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Embedded Mastra Workflow Engine",
                subtitle = "Verified @aegis/* monorepo packages (${state.modelSync.linkedPackages.size}), recursive ArchiMate C4 model sync, and live step receipts.",
                badge = "Synced ${state.modelSync.scannedFiles} docs",
                badgeColor = SlotEmerald,
            )
        }

        // Action Bar: Sync from Model + Execute Workflow Run
        item {
            StudioCard(accentColor = VTableCyan.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { viewModel.syncMastraFromModel() },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mastra_sync_model_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Sync,
                            contentDescription = stringResource(R.string.cd_sync_model),
                            modifier = Modifier.size(18.dp),
                            tint = VTableCyan,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Sync from Model", color = VTableCyan)
                    }

                    Button(
                        onClick = { viewModel.executeSelectedMastraWorkflow(contextInput) },
                        enabled = !state.isMastraRunning,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mastra_execute_run_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                    ) {
                        if (state.isMastraRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CanvasDeep)
                        } else {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_run_workflow),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Execute Workflow Run")
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = contextInput,
                    onValueChange = { contextInput = it },
                    label = { Text("Initial Run Context JSON", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        }

        // Registered & Auto-Imported Workflows Selector
        item {
            Text(
                text = "Registered & Auto-Imported Workflows (${state.mastraWorkflows.size})",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
        }

        items(state.mastraWorkflows, key = { it.id }) { wf ->
            val selected = wf.id == state.selectedMastraWorkflowId
            StudioCard(
                onClick = { viewModel.selectMastraWorkflow(wf.id) },
                accentColor = if (selected) VTableCyan else com.example.ui.theme.BorderSlate,
                elevated = selected,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mastra_workflow_${wf.id}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = wf.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) VTableCyan else TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPill(
                        text = if (wf.source == "runtime") "RUNTIME" else "MODEL-SYNC",
                        color = if (wf.source == "runtime") ParentViolet else SlotEmerald,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(wf.description, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Steps (${wf.steps.size}): ${wf.steps.joinToString(" -> ")} • Target: ${wf.targetGate}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = ConsoleCyan,
                )
            }
        }

        // Active & Historical Execution Runs
        item {
            Text(
                text = "Execution Runs & Step Receipts (${state.mastraRuns.size})",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
        }

        items(state.mastraRuns.take(4), key = { it.runId }) { run ->
            StudioCard(accentColor = if (run.status == "running") AmberWarn else SlotEmerald.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${run.runId} • ${run.workflowName}", style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                    StatusPill(
                        text = run.status.uppercase(),
                        color = if (run.status == "completed") SlotEmerald else AmberWarn,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text("Started: ${run.startedAt} • Context: ${run.initialContext}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    run.steps.forEach { step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${step.stepId} (${step.durationMs}ms)",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ConsoleCyan,
                                )
                                Text(step.output, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            StatusPill(
                                text = step.status.uppercase(),
                                color = when (step.status) {
                                    "completed" -> SlotEmerald
                                    "running" -> AmberWarn
                                    else -> TextMuted
                                },
                            )
                        }
                    }
                }
            }
        }

        // Tabbed Architecture Model State Definitions Inspector (.sdlc-model-sync.json)
        item {
            StudioCard(accentColor = ParentViolet.copy(alpha = 0.45f)) {
                Text(
                    text = "Architecture Model State Definitions (.sdlc-model-sync.json)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "Last sync: ${state.modelSync.syncedAt} • ADRs indexed: ${state.modelSync.adrIndexCount} • Source: src/sdlc/docs/02-architecture/",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
                Spacer(Modifier.height(8.dp))
                TabRow(
                    selectedTabIndex = modelTab,
                    containerColor = PanelBg,
                    contentColor = VTableCyan,
                ) {
                    tabTitles.forEachIndexed { idx, title ->
                        Tab(
                            selected = modelTab == idx,
                            onClick = { modelTab = idx },
                            text = { Text(title, fontSize = 12.sp) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                when (modelTab) {
                    0 -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.modelSync.phases.forEach { p ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text("${p.stepId}: ${p.name}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = ConsoleCyan)
                                    Text("Owner: ${p.owner} • Artifact: ${p.artifact}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                }
                                StatusPill(p.gateRef.uppercase(), AmberWarn)
                            }
                        }
                    }
                    1 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.modelSync.gates.forEach { g ->
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(g.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                    StatusPill(if (g.mandatory) "MANDATORY" else "OPTIONAL", SlotEmerald)
                                }
                                Text(g.criteria, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                        }
                    }
                    2 -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.modelSync.transitions.forEach { t ->
                            MonoCodeBlock("${t.fromStep} ==> ${t.toStep}  [guard: ${t.guard}]  (onFail: ${t.onFail})")
                        }
                    }
                    3 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.modelSync.archiElements.forEach { el ->
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(el.name, style = MaterialTheme.typography.titleSmall, color = VTableCyan, modifier = Modifier.weight(1f))
                                    StatusPill("${el.layer} • ${el.type}", ParentViolet)
                                }
                                Text("${el.id}: ${el.documentation}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
