package com.example.studio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.runtime.KernelRemoteCommand
import com.example.studio.kernel.TernaryState
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.ConsoleCyan
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PanelBg
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.SurfaceBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TvFocusCyan
import com.example.ui.theme.VTableCyan

/**
 * Maps numeric keys 1..9 to direct 10-ft TV channel selection.
 */
internal fun studioViewForDigitKey(key: Key): StudioView? {
    val ch = when (key) {
        Key.One, Key.NumPad1 -> 1
        Key.Two, Key.NumPad2 -> 2
        Key.Three, Key.NumPad3 -> 3
        Key.Four, Key.NumPad4 -> 4
        Key.Five, Key.NumPad5 -> 5
        Key.Six, Key.NumPad6 -> 6
        Key.Seven, Key.NumPad7 -> 7
        Key.Eight, Key.NumPad8 -> 8
        Key.Nine, Key.NumPad9 -> 9
        else -> null
    } ?: return null
    return StudioView.entries.firstOrNull { it.channel == ch }
}

/**
 * Always-visible 10-ft TV Quick Kernel Ribbon right beneath the channel bar so operators can
 * send live messages to the Piumarta kernel or open the full D-Pad Kernel Command Deck from any channel.
 */
@Composable
internal fun TvQuickKernelRibbon(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val activeVt = state.selectedVTableName.ifBlank { "vtable_vt" }
    val latestReply = state.tvKernelLog.firstOrNull()
        ?: "Kernel ready · Epoch #${state.kernelSnapshot.epoch} · ${state.kernelSnapshot.vtables.size} VTables mounted"

    Surface(
        color = PanelBg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPill(
                    text = "KERNEL EP #${state.kernelSnapshot.epoch}",
                    color = SlotEmerald,
                )
                Text(
                    text = "$activeVt · $latestReply",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = ConsoleCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                TvActionChip(
                    label = "#status",
                    accent = VTableCyan,
                    testTag = "tv_quick_status_btn",
                    onClick = { viewModel.sendPiumartaMessage(activeVt, "#status", null) },
                )
                TvActionChip(
                    label = "Verify Knot",
                    accent = SlotEmerald,
                    testTag = "tv_quick_verify_btn",
                    onClick = {
                        viewModel.executeRemoteKernelCommand(
                            KernelRemoteCommand(action = "verify_all", vt = activeVt, selector = "#verify"),
                        )
                    },
                )
                Button(
                    onClick = { viewModel.setTvKernelDeckVisible(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = TvFocusCyan, contentColor = CanvasDeep),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("tv_open_kernel_deck_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = "Open 10-ft Kernel Command Deck",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Kernel Deck [K]", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            HorizontalDivider(color = BorderSlate)
        }
    }
}

@Composable
private fun TvActionChip(
    label: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) accent.copy(alpha = 0.28f) else PanelElevated)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) TvFocusCyan else accent.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (focused) TextPrimary else accent,
            maxLines = 1,
        )
    }
}

/**
 * Full-screen D-Pad friendly 10-ft TV Interactive Kernel Command Deck.
 * Organised in 3 clear steps:
 *  1. Pick a target VTable
 *  2. Fire one-tap Piumarta kernel messages or custom selector
 *  3. Flip Freddie 4-state epistemic slots (+1 / 0 / -1 / U)
 * with a live high-contrast Kernel Transcript below.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TvKernelCommandDeckDialog(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onDismiss: () -> Unit,
) {
    val allVTables = remember(state.kernelSnapshot.vtables) {
        val preferred = listOf(
            "vtable_vt", "object_vt", "ternary_vt", "ObjVfs_vt", "AegisBridge_vt",
            "SdlcKernel_vt", "BpmnEngine_vt", "S3Mirror_vt", "Federation_vt", "CapGuard_vt",
        )
        val existingNames = state.kernelSnapshot.vtables.map { it.name }
        (preferred.filter { it in existingNames } + existingNames.filterNot { it in preferred }).take(14)
    }
    val selectedVt = state.selectedVTableName.takeIf { it in allVTables } ?: allVTables.firstOrNull() ?: "vtable_vt"
    val selectedVtInfo = state.kernelSnapshot.vtables.firstOrNull { it.name == selectedVt }

    var customSelector by remember { mutableStateOf("#inspect") }
    var customArg by remember { mutableStateOf("") }
    var slotKey by remember { mutableStateOf("tv_probe") }
    var slotValue by remember { mutableStateOf("verified") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = CanvasDeep,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, TvFocusCyan),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(16.dp)
                .testTag("tv_kernel_command_deck_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = TvFocusCyan,
                        modifier = Modifier.size(28.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "10-FT KERNEL COMMAND DECK",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Target: $selectedVt  ·  Epoch #${state.kernelSnapshot.epoch}  ·  ${state.kernelSnapshot.vtables.size} VTables mounted",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
                            color = ConsoleCyan,
                        )
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(2.dp, TvFocusCyan),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("tv_kernel_deck_close_btn"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Kernel Deck", tint = TvFocusCyan)
                        Spacer(Modifier.width(6.dp))
                        Text("Close [Esc]", color = TvFocusCyan, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = BorderSlate)

                // Step 1: Pick Target VTable
                Text(
                    text = "1. SELECT TARGET VTABLE",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TvFocusCyan,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(allVTables, key = { it }) { vtName ->
                        val vtObj = state.kernelSnapshot.vtables.firstOrNull { it.name == vtName }
                        val isSelected = vtName == selectedVt
                        var focused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) TvFocusCyan.copy(alpha = 0.24f) else PanelBg)
                                .border(
                                    width = if (focused) 4.dp else if (isSelected) 2.dp else 1.dp,
                                    color = if (focused) TvFocusCyan else if (isSelected) SlotEmerald else BorderSlate,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .onFocusChanged { focused = it.isFocused }
                                .focusable()
                                .clickable { viewModel.selectVTable(vtName) }
                                .defaultMinSize(minHeight = 52.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("tv_deck_vt_$vtName"),
                        ) {
                            Column {
                                Text(
                                    text = vtName,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isSelected || focused) TextPrimary else ConsoleCyan,
                                )
                                Text(
                                    text = "${vtObj?.slots?.size ?: 0} slots · ${vtObj?.sendCount ?: 0} sends",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextMuted,
                                )
                            }
                        }
                    }
                }

                // Step 2: One-Tap Kernel Messages
                Text(
                    text = "2. SEND PIUMARTA MESSAGE TO $selectedVt",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TvFocusCyan,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val quickCommands = listOf(
                        Triple("#status", "Status", VTableCyan),
                        Triple("#inspect", "Inspect Slots", VTableCyan),
                        Triple("#verify", "Verify Knot", SlotEmerald),
                        Triple("#ping", "Ping", SlotEmerald),
                        Triple("#evaluateTernary", "Freddie Eval", AmberWarn),
                    )
                    quickCommands.forEach { (sel, label, tint) ->
                        TvActionChip(
                            label = "$sel · $label",
                            accent = tint,
                            testTag = "tv_deck_send_${sel.removePrefix("#")}",
                            onClick = { viewModel.sendPiumartaMessage(selectedVt, sel, null) },
                        )
                    }
                    TvActionChip(
                        label = "Verify All 5-Knot",
                        accent = SlotEmerald,
                        testTag = "tv_deck_verify_all",
                        onClick = {
                            viewModel.executeRemoteKernelCommand(
                                KernelRemoteCommand(action = "verify_all", vt = selectedVt, selector = "#verify"),
                            )
                        },
                    )
                    TvActionChip(
                        label = "Compile 3-Stage Image",
                        accent = TvFocusCyan,
                        testTag = "tv_deck_compile_image",
                        onClick = {
                            viewModel.executeRemoteKernelCommand(
                                KernelRemoteCommand(action = "compile_image", vt = "AegisBridge_vt", selector = "#s_compileToImage"),
                            )
                        },
                    )
                }

                // Custom selector row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = customSelector,
                        onValueChange = { customSelector = it },
                        label = { Text("Selector (e.g. #lookup)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = customArg,
                        onValueChange = { customArg = it },
                        label = { Text("Optional Arg") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val sel = customSelector.trim().ifEmpty { "#status" }
                            viewModel.sendPiumartaMessage(selectedVt, sel, customArg.trim().ifEmpty { null })
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TvFocusCyan, contentColor = CanvasDeep),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("tv_deck_custom_send_btn"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Send custom message")
                        Spacer(Modifier.width(4.dp))
                        Text("SEND", fontWeight = FontWeight.Bold)
                    }
                }

                // Step 3: Flip Freddie 4-State Slot
                Text(
                    text = "3. SET FREDDIE 4-STATE EPISTEMIC SLOT ON $selectedVt",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TvFocusCyan,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = slotKey,
                        onValueChange = { slotKey = it },
                        label = { Text("Slot Key") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = slotValue,
                        onValueChange = { slotValue = it },
                        label = { Text("Slot Value") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val states = listOf(
                        Triple(TernaryState.RESOLVED, "+1 RESOLVED", SlotEmerald),
                        Triple(TernaryState.UNBOUND, "0 UNBOUND", AmberWarn),
                        Triple(TernaryState.REJECTED, "-1 REJECTED (VETO)", CoralDanger),
                        Triple(TernaryState.UNOBSERVED, "U UNOBSERVED", TextMuted),
                    )
                    states.forEach { (tState, label, tint) ->
                        TvActionChip(
                            label = label,
                            accent = tint,
                            testTag = "tv_deck_slot_${tState.name.lowercase()}",
                            onClick = {
                                viewModel.mutateTernarySlot(
                                    vtName = selectedVt,
                                    slotKey = slotKey.trim().ifEmpty { "tv_probe" },
                                    value = slotValue.trim().ifEmpty { "active" },
                                    state = tState,
                                )
                            },
                        )
                    }
                }

                // Live Kernel Transcript
                Surface(
                    color = SurfaceBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderSlate),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 200.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = SlotEmerald, modifier = Modifier.size(16.dp))
                            Text(
                                text = "LIVE KERNEL TRANSCRIPT (${selectedVtInfo?.parentName?.let { "parent=$it" } ?: "root"} · ${selectedVtInfo?.sendCount ?: 0} sends)",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlotEmerald,
                            )
                        }
                        if (state.tvKernelLog.isEmpty()) {
                            Text(
                                text = "Tap any message or Freddie state tile above to interact directly with the live Piumarta kernel.",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = TextMuted,
                            )
                        } else {
                            state.tvKernelLog.take(8).forEach { line ->
                                Text(
                                    text = line,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = TextPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
