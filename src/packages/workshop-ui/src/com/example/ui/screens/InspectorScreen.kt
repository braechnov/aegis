package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.runtime.GraphNode
import com.example.runtime.NodeKind
import com.example.ui.InspectorTargetDetails
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.PanelBg
import com.example.ui.theme.ParentViolet
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.SlotEmeraldDark
import com.example.ui.theme.SurfaceBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan
import com.example.ui.theme.VTableCyanDark

@Composable
fun InspectorScreen(
    nodes: List<GraphNode>,
    details: InspectorTargetDetails?,
    onSelectObject: (Int) -> Unit,
    onUpdateSlot: (Int, String, String) -> Unit,
    onSwizzleMethod: (Int, String, String) -> Unit,
    onReparentVTable: (Int, Int?) -> Unit,
    onAllocateInstance: (Int, String) -> Unit,
    onSendMessage: (Int, String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CanvasBg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Quick object/vtable selector strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            nodes.forEach { node ->
                val isSelected = details?.id == node.id
                val accent = if (node.kind == NodeKind.VTABLE) VTableCyan else SlotEmerald
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectObject(node.id) },
                    label = {
                        Text(
                            text = "${node.label} #${node.id}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.22f),
                        selectedLabelColor = TextPrimary,
                        containerColor = PanelBg,
                        labelColor = TextMuted,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = BorderSlate,
                        selectedBorderColor = accent,
                    ),
                )
            }
        }

        if (details == null) {
            Surface(
                color = PanelBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Select any VTable or Instance above (or tap a node in the Graph) to inspect its META.VTABLE, slots, and methods.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    modifier = Modifier.padding(16.dp),
                )
            }
            return
        }

        // Object / VTable Header Card
        Surface(
            color = SurfaceBg,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSlate),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${details.label} #${details.id}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (details.isVTable) VTableCyanDark else SlotEmeraldDark)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (details.isVTable) "VTable" else "Instance",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "META.VTABLE: ${details.vtableLabel}#${details.vtableId ?: "null"}",
                    style = CodeTextStyle,
                    color = VTableCyan,
                )
                Spacer(modifier = Modifier.height(4.dp))
                val chain = if (details.delegationChain.isEmpty()) "null"
                else details.delegationChain.joinToString(" -> ")
                Text(
                    text = "Delegation chain: $chain",
                    style = CodeTextStyle,
                    color = ParentViolet,
                )
            }
        }

        // Send Live Message Card
        var msgSelector by remember(details.id) { mutableStateOf("") }
        var msgArgs by remember(details.id) { mutableStateOf("") }

        Surface(
            color = PanelBg,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSlate),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Live Message Send",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = msgSelector,
                        onValueChange = { msgSelector = it },
                        label = { Text("selector") },
                        singleLine = true,
                        textStyle = CodeTextStyle,
                        colors = inspectorFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("send_selector_input"),
                    )
                    OutlinedTextField(
                        value = msgArgs,
                        onValueChange = { msgArgs = it },
                        label = { Text("args (csv)") },
                        singleLine = true,
                        textStyle = CodeTextStyle,
                        colors = inspectorFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("send_args_input"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onSendMessage(details.id, msgSelector, msgArgs) },
                    colors = ButtonDefaults.buttonColors(containerColor = VTableCyanDark, contentColor = TextPrimary),
                    modifier = Modifier.testTag("send_message_button"),
                ) {
                    Text("Dispatch Message")
                }
            }
        }

        // Slots Section
        var newSlotKey by remember(details.id) { mutableStateOf("") }
        var newSlotVal by remember(details.id) { mutableStateOf("") }

        Surface(
            color = PanelBg,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSlate),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "META.SLOTS (${details.slots.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = SlotEmerald,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (details.slots.isEmpty()) {
                    Text(
                        text = "No slots defined on this object.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                } else {
                    details.slots.forEach { slot ->
                        var editVal by remember(details.id, slot.key, slot.displayValue) {
                            mutableStateOf(slot.displayValue)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = slot.key,
                                style = CodeTextStyle,
                                color = SlotEmerald,
                                modifier = Modifier.width(84.dp),
                            )
                            OutlinedTextField(
                                value = editVal,
                                onValueChange = { editVal = it },
                                singleLine = true,
                                textStyle = CodeTextStyle,
                                colors = inspectorFieldColors(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = { onUpdateSlot(details.id, slot.key, editVal) },
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { onUpdateSlot(details.id, slot.key, editVal) },
                            ) {
                                Text("Set", color = VTableCyan)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BorderSlate)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newSlotKey,
                        onValueChange = { newSlotKey = it },
                        label = { Text("key") },
                        singleLine = true,
                        textStyle = CodeTextStyle,
                        colors = inspectorFieldColors(),
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("new_slot_key_input"),
                    )
                    OutlinedTextField(
                        value = newSlotVal,
                        onValueChange = { newSlotVal = it },
                        label = { Text("value or #id") },
                        singleLine = true,
                        textStyle = CodeTextStyle,
                        colors = inspectorFieldColors(),
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("new_slot_val_input"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (newSlotKey.isNotBlank()) {
                            onUpdateSlot(details.id, newSlotKey.trim(), newSlotVal)
                            newSlotKey = ""
                            newSlotVal = ""
                        }
                    },
                    modifier = Modifier.testTag("add_slot_button"),
                ) {
                    Text("Add / Set Slot", color = SlotEmerald)
                }
            }
        }

        // VTable-only sections: Re-parent, Allocate, Methods & Live Swizzling
        if (details.isVTable) {
            var allocLabel by remember(details.id) { mutableStateOf("") }
            var methodSelector by remember(details.id) { mutableStateOf("") }
            var methodBody by remember(details.id) { mutableStateOf("(self) => self") }

            Surface(
                color = PanelBg,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSlate),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "VTable Operations (allocate / setParent)",
                        style = MaterialTheme.typography.titleSmall,
                        color = VTableCyan,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = allocLabel,
                            onValueChange = { allocLabel = it },
                            label = { Text("instance label") },
                            singleLine = true,
                            textStyle = CodeTextStyle,
                            colors = inspectorFieldColors(),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                onAllocateInstance(details.id, allocLabel)
                                allocLabel = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlotEmeraldDark,
                                contentColor = TextPrimary,
                            ),
                            modifier = Modifier.testTag("allocate_instance_button"),
                        ) {
                            Text("Allocate")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Re-parent VTable (bumps Epoch):",
                        style = MaterialTheme.typography.labelMedium,
                        color = ParentViolet,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = details.parentId == null,
                            onClick = { onReparentVTable(details.id, null) },
                            label = { Text("null") },
                        )
                        details.availableVTables
                            .filter { (vtId, _) -> vtId != details.id }
                            .forEach { (vtId, vtLabel) ->
                                FilterChip(
                                    selected = details.parentId == vtId,
                                    onClick = { onReparentVTable(details.id, vtId) },
                                    label = { Text("$vtLabel#$vtId") },
                                )
                            }
                    }
                }
            }

            // Methods & Swizzle Form
            Surface(
                color = PanelBg,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSlate),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "META.STATE.methods (${details.methods.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = VTableCyan,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (details.methods.isEmpty()) {
                        Text(
                            text = "No owned methods on this vtable.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    } else {
                        details.methods.forEach { method ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CanvasDeep)
                                    .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "#${method.name}",
                                        style = CodeTextStyle,
                                        color = VTableCyan,
                                    )
                                    TextButton(
                                        onClick = {
                                            methodSelector = method.name
                                            methodBody = method.source
                                        },
                                    ) {
                                        Text("Load to Swizzle", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                Text(
                                    text = method.source,
                                    style = CodeTextStyle,
                                    color = TextMuted,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = BorderSlate)
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Add / Swizzle Method (live Epoch invalidation)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = methodSelector,
                        onValueChange = { methodSelector = it },
                        label = { Text("selector (e.g. normSq)") },
                        singleLine = true,
                        textStyle = CodeTextStyle,
                        colors = inspectorFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("swizzle_selector_input"),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = methodBody,
                        onValueChange = { methodBody = it },
                        label = { Text("lambda body e.g. (self) => 42") },
                        minLines = 2,
                        maxLines = 5,
                        textStyle = CodeTextStyle,
                        colors = inspectorFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("swizzle_body_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { onSwizzleMethod(details.id, methodSelector, methodBody) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VTableCyanDark,
                            contentColor = TextPrimary,
                        ),
                        modifier = Modifier.testTag("swizzle_method_button"),
                    ) {
                        Text("Add / Swizzle Method")
                    }
                }
            }
        }
    }
}

@Composable
private fun inspectorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VTableCyan,
    unfocusedBorderColor = BorderSlate,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = VTableCyan,
    unfocusedLabelColor = TextMuted,
    focusedContainerColor = CanvasDeep,
    unfocusedContainerColor = CanvasDeep,
)
