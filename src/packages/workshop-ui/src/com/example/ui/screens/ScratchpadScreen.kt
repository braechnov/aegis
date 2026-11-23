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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.DEFAULT_SCRATCHPAD
import com.example.ui.MIC_VS_PIC_SCRATCHPAD
import com.example.ui.REPARENT_SCRATCHPAD
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.ConsoleCyan
import com.example.ui.theme.PanelBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan
import com.example.ui.theme.VTableCyanDark

@Composable
fun ScratchpadScreen(
    code: String,
    consoleOutput: String,
    onCodeChange: (String) -> Unit,
    onLoadPreset: (String) -> Unit,
    onRun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CanvasBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Presets + Run button bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onRun,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VTableCyanDark,
                    contentColor = TextPrimary,
                ),
                modifier = Modifier.testTag("run_scratchpad_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Run in Live Runtime")
            }

            AssistChip(
                onClick = { onLoadPreset(DEFAULT_SCRATCHPAD) },
                label = { Text("Point3D & Super") },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = PanelBg,
                    labelColor = TextPrimary,
                ),
                border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = BorderSlate),
            )

            AssistChip(
                onClick = { onLoadPreset(MIC_VS_PIC_SCRATCHPAD) },
                label = { Text("MIC vs PIC") },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = PanelBg,
                    labelColor = TextPrimary,
                ),
                border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = BorderSlate),
            )

            AssistChip(
                onClick = { onLoadPreset(REPARENT_SCRATCHPAD) },
                label = { Text("setParent") },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = PanelBg,
                    labelColor = TextPrimary,
                ),
                border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = BorderSlate),
            )
        }

        // Scratchpad Editor
        OutlinedTextField(
            value = code,
            onValueChange = onCodeChange,
            textStyle = CodeTextStyle.copy(color = TextPrimary),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = VTableCyan,
                unfocusedBorderColor = BorderSlate,
                focusedContainerColor = CanvasDeep,
                unfocusedContainerColor = CanvasDeep,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("scratchpad_editor"),
        )

        // Console Output
        Surface(
            color = CanvasDeep,
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSlate),
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp),
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = "RUNTIME CONSOLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = consoleOutput,
                    style = CodeTextStyle,
                    color = ConsoleCyan,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(4.dp))
                        .verticalScroll(rememberScrollState())
                        .testTag("console_output"),
                )
            }
        }
    }
}
