package com.example.studio.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.studio.ai.CopilotMessage
import com.example.studio.ai.CopilotModelOption
import com.example.studio.ai.CopilotRole
import com.example.studio.ai.ToolCallReceipt
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.ConsoleCyan
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTvMode
import com.example.ui.theme.PanelBg
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.ParentViolet
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan

@Composable
fun SelfHostedCopilotView(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val isTv = LocalTvMode.current
    val activeThread = state.threads.firstOrNull { it.id == state.activeThreadId } ?: state.threads.first()
    var composerText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(activeThread.messages.size) {
        if (activeThread.messages.isNotEmpty()) {
            listState.animateScrollToItem(activeThread.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isTv) 4.dp else 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Thread Vault Strip + Role & Model Selector
        StudioCard(accentColor = VTableCyan.copy(alpha = 0.35f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Self-Hosted Copilot Vault",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = state.selectedRole.shortDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.sendCopilotPrompt("helloworld") },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("copilot_probe_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        border = BorderStroke(1.dp, SlotEmerald.copy(alpha = 0.6f)),
                    ) {
                        Icon(Icons.Rounded.Science, contentDescription = null, tint = SlotEmerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Probe 42", color = SlotEmerald, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { viewModel.createNewThread() },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("copilot_new_thread_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_new_thread),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("New", fontSize = 11.sp)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Thread tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.threads.forEach { thread ->
                    val selected = thread.id == activeThread.id
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectThread(thread.id) },
                        label = {
                            Text(
                                text = thread.title.take(28),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 11.sp,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VTableCyan.copy(alpha = 0.2f),
                            selectedLabelColor = VTableCyan,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Role selector + Model selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("ROLE:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                CopilotRole.entries.forEach { role ->
                    FilterChip(
                        selected = state.selectedRole == role,
                        onClick = { viewModel.selectCopilotRole(role) },
                        label = { Text(role.label, fontSize = 11.sp) },
                        modifier = Modifier.testTag("copilot_role_${role.id}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ParentViolet.copy(alpha = 0.25f),
                            selectedLabelColor = ParentViolet,
                        ),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text("MODEL:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                CopilotModelOption.entries.forEach { m ->
                    FilterChip(
                        selected = state.selectedModel == m,
                        onClick = { viewModel.selectCopilotModel(m) },
                        label = { Text(m.displayName, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SlotEmerald.copy(alpha = 0.2f),
                            selectedLabelColor = SlotEmerald,
                        ),
                    )
                }
            }

            // Live SDLC Phase Switcher (suppressed in General mode per spec)
            if (state.selectedRole != CopilotRole.GENERAL) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill("SDLC PHASE", AmberWarn)
                    state.sdlcSnapshot.allPhases.forEach { phase ->
                        val active = phase.id == state.sdlcSnapshot.currentPhase.id
                        FilterChip(
                            selected = active,
                            onClick = { viewModel.transitionSdlcPhase(phase.id) },
                            label = { Text("${phase.shortLabel} (${phase.gateLabel})", fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberWarn.copy(alpha = 0.22f),
                                selectedLabelColor = AmberWarn,
                            ),
                        )
                    }
                }
            }
        }

        // 2. Chat Message Stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            if (activeThread.messages.isEmpty()) {
                item {
                    StudioCard(accentColor = BorderSlate) {
                        Text(
                            text = "Ready — 8 Live Function-Calling Tools Bound",
                            style = MaterialTheme.typography.titleSmall,
                            color = VTableCyan,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Ask Gemini to inspect any vtable, invoke piumarta_send, mutate a Freddie ternary slot (-1/0/1/U), query ADR-001..039 & LLD-01..36, transition SDLC phases, read/write workspace files, or run terminal diagnostics. Send \"helloworld\" for the deterministic \"42\" probe receipt.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "Inspect SdlcKernel_vt and query ADR-001",
                                "Run npm test and verify ternary slots",
                                "helloworld",
                            ).forEach { suggestion ->
                                OutlinedButton(
                                    onClick = { viewModel.sendCopilotPrompt(suggestion) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text(suggestion, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }

            items(activeThread.messages, key = { it.id }) { msg ->
                CopilotMessageCard(message = msg)
            }

            if (state.isCopilotSending) {
                item {
                    StudioCard(accentColor = VTableCyan.copy(alpha = 0.5f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = VTableCyan,
                            )
                            Text(
                                text = "Executing Gemini multi-turn tool loop (${state.selectedModel.displayName})...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ConsoleCyan,
                            )
                        }
                    }
                }
            }

            if (state.copilotError != null) {
                item {
                    StudioCard(accentColor = CoralDanger) {
                        Text(
                            text = "Copilot Error: ${state.copilotError}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoralDanger,
                        )
                    }
                }
            }
        }

        // 3. Expandable Multi-Line Composer (Enter sends, Shift+Enter newline)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = composerText,
                onValueChange = { composerText = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("copilot_composer_input")
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown &&
                            (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) &&
                            !keyEvent.isShiftPressed
                        ) {
                            if (composerText.isNotBlank() && !state.isCopilotSending) {
                                viewModel.sendCopilotPrompt(composerText)
                                composerText = ""
                            }
                            true
                        } else {
                            false
                        }
                    },
                placeholder = {
                    Text(
                        "Message ${state.selectedRole.label} Copilot (Enter sends, Shift+Enter newline; try 'helloworld')",
                        fontSize = 12.sp,
                        color = TextMuted,
                    )
                },
                minLines = 1,
                maxLines = 5,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VTableCyan,
                    unfocusedBorderColor = BorderSlate,
                    focusedContainerColor = PanelBg,
                    unfocusedContainerColor = PanelBg,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
            )
            Button(
                onClick = {
                    if (composerText.isNotBlank()) {
                        viewModel.sendCopilotPrompt(composerText)
                        composerText = ""
                    }
                },
                enabled = composerText.isNotBlank() && !state.isCopilotSending,
                modifier = Modifier
                    .defaultMinSize(minWidth = 54.dp, minHeight = 54.dp)
                    .testTag("copilot_send_button"),
                colors = ButtonDefaults.buttonColors(containerColor = VTableCyan, contentColor = CanvasDeep),
                contentPadding = PaddingValues(12.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.cd_send_message),
                )
            }
        }
    }
}

@Composable
private fun CopilotMessageCard(message: CopilotMessage) {
    val accent = when {
        message.isUser -> ParentViolet.copy(alpha = 0.45f)
        message.isProbeReceipt -> SlotEmerald.copy(alpha = 0.65f)
        else -> VTableCyan.copy(alpha = 0.4f)
    }

    StudioCard(
        accentColor = accent,
        elevated = !message.isUser,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill(
                text = message.roleLabel,
                color = if (message.isUser) ParentViolet else if (message.isProbeReceipt) SlotEmerald else VTableCyan,
            )
            Text(
                text = message.timestamp,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
        )

        if (message.receipts.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                message.receipts.forEach { receipt ->
                    CollapsibleReceiptCard(receipt)
                }
            }
        }
    }
}

@Composable
private fun CollapsibleReceiptCard(receipt: ToolCallReceipt) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CanvasDeep)
            .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
            .clickable { expanded = !expanded }
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Build, contentDescription = null, tint = SlotEmerald, modifier = Modifier.size(14.dp))
                Text(
                    text = "${receipt.toolName}(${receipt.argsSummary})",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = ConsoleCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${receipt.durationMs}ms", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(R.string.cd_expand_receipt),
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        AnimatedVisibility(visible = expanded) {
            Text(
                text = receipt.result,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = SlotEmerald,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
