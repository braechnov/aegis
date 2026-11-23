package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.PanelBg
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.SlotEmeraldDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan
import com.example.ui.theme.VTableCyanDark

@Composable
fun MetaIIScreen(
    grammar: String,
    input: String,
    output: String,
    assembly: String,
    status: String,
    success: Boolean,
    fixedPointVerified: Boolean,
    onGrammarChange: (String) -> Unit,
    onInputChange: (String) -> Unit,
    onLoadColaDsl: () -> Unit,
    onLoadSelfHosting: () -> Unit,
    onCompile: () -> Unit,
    onInject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activePane by remember { mutableIntStateOf(0) } // 0 = Grammar+Input, 1 = Target Output, 2 = VM Assembly

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CanvasBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Preset & Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistChip(
                onClick = onLoadColaDsl,
                label = { Text("Preset: COLA-DSL") },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = PanelBg,
                    labelColor = TextPrimary,
                ),
                border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = BorderSlate),
                modifier = Modifier.testTag("preset_cola_dsl_button"),
            )
            AssistChip(
                onClick = onLoadSelfHosting,
                label = { Text("Preset: Self-Hosting META II") },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = PanelBg,
                    labelColor = TextPrimary,
                ),
                border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = BorderSlate),
                modifier = Modifier.testTag("preset_self_hosting_button"),
            )
            OutlinedButton(
                onClick = onCompile,
                modifier = Modifier.testTag("compile_meta_button"),
            ) {
                Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Compile")
            }
            Button(
                onClick = onInject,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VTableCyanDark,
                    contentColor = TextPrimary,
                ),
                modifier = Modifier.testTag("inject_meta_button"),
            ) {
                Icon(Icons.Filled.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Compile & Inject")
            }
        }

        // Status Banner
        Surface(
            color = if (success) SlotEmeraldDark.copy(alpha = 0.25f) else CoralDanger.copy(alpha = 0.2f),
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (success) SlotEmerald.copy(alpha = 0.6f) else CoralDanger.copy(alpha = 0.6f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (success) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = if (success) SlotEmerald else CoralDanger,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (success) SlotEmerald else CoralDanger,
                    modifier = Modifier.weight(1f).testTag("meta_status_text"),
                )
                if (fixedPointVerified) {
                    Text(
                        text = "FIXED POINT",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlotEmerald,
                        modifier = Modifier
                            .border(1.dp, SlotEmerald, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }

        // Sub-pane Switcher
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilterChip(
                selected = activePane == 0,
                onClick = { activePane = 0 },
                label = { Text("Grammar & Input") },
            )
            FilterChip(
                selected = activePane == 1,
                onClick = { activePane = 1 },
                label = { Text("Target Output") },
            )
            FilterChip(
                selected = activePane == 2,
                onClick = { activePane = 2 },
                label = { Text("VM Assembly") },
            )
        }

        // Active Editor / Output View
        when (activePane) {
            0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "META II GRAMMAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                    OutlinedTextField(
                        value = grammar,
                        onValueChange = onGrammarChange,
                        textStyle = CodeTextStyle.copy(color = TextPrimary),
                        minLines = 7,
                        maxLines = 12,
                        colors = metaFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meta_grammar_editor"),
                    )
                    Text(
                        text = "SOURCE INPUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = onInputChange,
                        textStyle = CodeTextStyle.copy(color = TextPrimary),
                        minLines = 6,
                        maxLines = 11,
                        colors = metaFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meta_input_editor"),
                    )
                }
            }

            1 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    Text(
                        text = "GENERATED TARGET OUTPUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = output,
                        onValueChange = {},
                        readOnly = true,
                        textStyle = CodeTextStyle.copy(color = VTableCyan),
                        colors = metaFieldColors(),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("meta_output_viewer"),
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    Text(
                        text = "STAGE 1 COMPILED META II VM ASSEMBLY",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = assembly,
                        onValueChange = {},
                        readOnly = true,
                        textStyle = CodeTextStyle.copy(color = TextPrimary),
                        colors = metaFieldColors(),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("meta_assembly_viewer"),
                    )
                }
            }
        }
    }
}

@Composable
private fun metaFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VTableCyan,
    unfocusedBorderColor = BorderSlate,
    focusedContainerColor = CanvasDeep,
    unfocusedContainerColor = CanvasDeep,
)
