package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.runtime.GraphSnapshot
import com.example.runtime.SendSiteTelemetry
import com.example.ui.AiTargetMode
import com.example.ui.AiUiState
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralDark
import com.example.ui.theme.PanelBg
import com.example.ui.theme.ParentViolet
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.SlotEmeraldDark
import com.example.ui.theme.SurfaceBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan
import com.example.ui.theme.VTableCyanDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiAssistantSheet(
    aiState: AiUiState,
    snapshot: GraphSnapshot,
    telemetry: List<SendSiteTelemetry>,
    onDismiss: () -> Unit,
    onExplainRuntime: (String?) -> Unit,
    onGenerateScratchpad: (String) -> Unit,
    onGenerateColaDsl: (String) -> Unit,
    onLoadAndRunScratchpad: (String) -> Unit,
    onLoadIntoMetaII: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var promptText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceBg,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = VTableCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Gemini Reflective Copilot",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                }
                Text(
                    text = "Epoch ${snapshot.epoch} · ${snapshot.nodes.size} nodes",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParentViolet,
                )
            }

            // Quick Action Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = { onExplainRuntime(null) },
                    label = { Text("Explain Graph & ICs") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = PanelBg,
                        labelColor = VTableCyan,
                    ),
                    border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = BorderSlate),
                    modifier = Modifier.testTag("gemini_explain_chip"),
                )
                AssistChip(
                    onClick = {
                        val req = promptText.ifBlank {
                            "Shape hierarchy with Circle and Square vtables, area method, and a PIC send site"
                        }
                        onGenerateScratchpad(req)
                    },
                    label = { Text("Generate COLA Script") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = PanelBg,
                        labelColor = SlotEmerald,
                    ),
                    border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = BorderSlate),
                    modifier = Modifier.testTag("gemini_gen_script_chip"),
                )
                AssistChip(
                    onClick = {
                        val req = promptText.ifBlank {
                            "BankAccount vtable with init and deposit methods and an instance acct1"
                        }
                        onGenerateColaDsl(req)
                    },
                    label = { Text("Generate COLA-DSL") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = PanelBg,
                        labelColor = ParentViolet,
                    ),
                    border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = BorderSlate),
                    modifier = Modifier.testTag("gemini_gen_dsl_chip"),
                )
            }

            // Prompt input row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = {
                        Text("Ask about runtime state or describe a vtable/DSL...", color = TextMuted)
                    },
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VTableCyan,
                        unfocusedBorderColor = BorderSlate,
                        focusedContainerColor = CanvasDeep,
                        unfocusedContainerColor = CanvasDeep,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gemini_prompt_input"),
                )
                IconButton(
                    onClick = {
                        val q = promptText.trim()
                        if (q.isNotEmpty()) {
                            onExplainRuntime(q)
                        }
                    },
                    enabled = aiState !is AiUiState.Loading,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(VTableCyanDark)
                        .testTag("gemini_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Send,
                        contentDescription = "Ask Gemini",
                        tint = TextPrimary,
                    )
                }
            }

            // Response Panel
            Surface(
                color = CanvasDeep,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSlate),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 320.dp),
            ) {
                Column(
                    modifier = Modifier
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (aiState) {
                        is AiUiState.Idle -> {
                            Text(
                                text = "Ask Gemini to analyze the live object graph & inline cache telemetry, or generate executable COLA scripts and META II COLA-DSL programs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }

                        is AiUiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = VTableCyan,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Thinking with Gemini...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VTableCyan,
                                )
                            }
                        }

                        is AiUiState.Streaming -> {
                            Text(
                                text = aiState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                            )
                        }

                        is AiUiState.Success -> {
                            Text(
                                text = aiState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                            )
                            val code = aiState.generatedCode
                            if (!code.isNullOrBlank()) {
                                Text(
                                    text = code,
                                    style = CodeTextStyle,
                                    color = VTableCyan,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(PanelBg)
                                        .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                )
                                Button(
                                    onClick = {
                                        if (aiState.mode == AiTargetMode.COLA_DSL) {
                                            onLoadIntoMetaII(code)
                                        } else {
                                            onLoadAndRunScratchpad(code)
                                        }
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SlotEmeraldDark,
                                        contentColor = TextPrimary,
                                    ),
                                    modifier = Modifier.testTag("gemini_apply_code_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (aiState.mode == AiTargetMode.COLA_DSL) {
                                            "Load & Compile in META II"
                                        } else {
                                            "Load & Run in Scratchpad"
                                        }
                                    )
                                }
                            }
                        }

                        is AiUiState.Error -> {
                            Surface(
                                color = CoralDark.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CoralDanger.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = aiState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoralDanger,
                                    modifier = Modifier.padding(10.dp).testTag("gemini_error_text"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
