package com.example.aegis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.aegis.kernel.AdapterKind
import com.example.aegis.kernel.LoweringTarget
import com.example.aegis.kernel.PolyglotLang
import com.example.aegis.kernel.SealedAssertionResult
import com.example.aegis.peg.AegisMetaCompiler
import com.example.aegis.peg.PegMode
import com.example.aegis.viewmodel.AegisUiState
import com.example.aegis.viewmodel.AegisViewModel
import com.example.aegis.viewmodel.SpotLensTab
import com.example.aegis.viewmodel.WorkshopSubTab

/**
 * View 1: META II Genesis Workshop & SPOT (all 4 interactive sub-tabs).
 */
@Composable
fun AegisWorkshopAndSpotView(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Sub-tab selector rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WorkshopSubTab.entries.forEach { tab ->
                AegisSelectableTab(
                    label = tab.label,
                    selected = state.activeWorkshopTab == tab,
                    onClick = { viewModel.selectWorkshopTab(tab) },
                    testTag = "workshop_tab_${tab.id}",
                )
            }
        }

        if (state.statusNotice.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.accentSubtle, AegisCardShape)
                    .border(1.dp, palette.accent.copy(alpha = 0.4f), AegisCardShape)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Text(
                    text = state.statusNotice,
                    style = AegisMonoSmallStyle,
                    color = palette.accent,
                )
            }
        }

        when (state.activeWorkshopTab) {
            WorkshopSubTab.GENESIS_ADAPTERS_POLYGLOT -> GenesisAdaptersPolyglotTab(state, viewModel)
            WorkshopSubTab.PEG_AST_LOOKUPS -> PegAstLookupsTab(state, viewModel)
            WorkshopSubTab.LIVE_META_II -> LiveMetaIiWorkshopTab(state, viewModel)
            WorkshopSubTab.NAMESPACE_SPOT -> NamespaceSpotTab(state, viewModel)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenesisAdaptersPolyglotTab(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current
    val genesis = state.genesisResult

    // 1. 21-Object Epoch 0 Genesis & Circular Knot
    AegisHairlinePanel(
        header = "epoch 0 genesis compiler (21 M3 objects · GEN-001 / ADR-003)",
        headerRight = if (genesis?.fixpointVerified == true) "stage1===stage2===stage3 ✓" else "pending",
    ) {
        Text(
            text = "zero host nulls · terminal pointers target sys:Nil (reflexive s_parent -> sys:Nil). " +
                "circular knot enforces O01_Object.vt = O03_Type, O02_Behavior.vt = O03_Type, O03_Type.vt = O03_Type.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )
        if (genesis != null) {
            AegisKeyValueRow("bootstrapped M3 objects", "${genesis.objectCount} (O00_Nil .. O20_Boolean_False)")
            AegisKeyValueRow("stage1 fnv1a64 hash", genesis.stage1Hash, palette.pass)
            AegisKeyValueRow("stage2 fnv1a64 hash", genesis.stage2Hash, palette.pass)
            AegisKeyValueRow("stage3 fnv1a64 hash", genesis.stage3Hash, palette.pass)
            AegisKeyValueRow("canonical image size", "${genesis.imageBytes} bytes")
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AegisActionButton(
                label = "run s_compileToImage()",
                onClick = { viewModel.recompileEpoch0Genesis() },
                testTag = "run_genesis_compile_button",
                emphasized = true,
            )
            AegisActionButton(
                label = "test all 4 prov adapters",
                onClick = { viewModel.runAllAdapters() },
                testTag = "run_all_adapters_button",
            )
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        var showAllEpoch0 by remember { mutableStateOf(false) }
        val displayedEpoch0 = if (showAllEpoch0) state.epoch0Objects else state.epoch0Objects.take(8)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "epoch 0 circular knot & kernel object table (${displayedEpoch0.size}/${state.epoch0Objects.size})",
                style = AegisMonoSmallStyle,
                color = palette.inkMuted,
            )
            AegisActionButton(
                label = if (showAllEpoch0) "compact view" else "show all 21 objects",
                onClick = { showAllEpoch0 = !showAllEpoch0 },
                testTag = "toggle_all_epoch0_button",
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            displayedEpoch0.forEach { obj ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surfaceSubtle, AegisCardShape)
                        .border(1.dp, palette.hairline, AegisCardShape)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${obj.id} (${obj.curie})",
                        style = AegisMonoSmallStyle,
                        color = palette.inkPrimary,
                    )
                    Text(
                        text = "vt=${obj.vtId} · s_parent=${obj.parentId}",
                        style = AegisMonoSmallStyle,
                        color = palette.inkMuted,
                    )
                }
            }
        }
    }

    // 2. Dual-Ledger W3C PROV Persistence across 4 Storage Adapters (ADR-028)
    AegisHairlinePanel(
        header = "dual-ledger W3C PROV persistence · 4 adapters (ADR-028)",
        headerRight = "append-only L1 prov + materialised snapshot",
    ) {
        Text(
            text = "each adapter commits an append-only L1 W3C PROV-O lineage entry alongside a materialised " +
                "current-epoch snapshot, verified by bit-identical hydration equivalence (plus optional s3 write-through mirror).",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )
        AdapterKind.entries.forEach { kind ->
            val report = state.adapterReports[kind]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle, AegisCardShape)
                    .border(1.dp, palette.hairline, AegisCardShape)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = kind.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.inkPrimary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (report != null) {
                            AegisInlineMarker(
                                text = if (report.roundTripEquivalent) "hydrated == source ✓" else "mismatch",
                                accent = if (report.roundTripEquivalent) palette.pass else palette.fail,
                            )
                        }
                        AegisActionButton(
                            label = "verify",
                            onClick = { viewModel.runAdapterTest(kind) },
                            testTag = "adapter_verify_${kind.name.lowercase()}",
                        )
                    }
                }
                Text(
                    text = kind.engineSpec,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                )
                if (report != null) {
                    Text(
                        text = "prov_entries=${report.provLedgerCount} | objects=${report.snapshotObjectCount} | " +
                            "hash=${report.hydratedImageHash} | ${report.latencyMicros}µs",
                        style = AegisMonoSmallStyle,
                        color = palette.inkSecondary,
                    )
                }
                val provEntries = state.adapterProvLogs[kind].orEmpty()
                provEntries.lastOrNull()?.let { latest ->
                    Text(
                        text = "l1 prov #${latest.seq}: ${latest.entity} <- ${latest.wasDerivedFrom}",
                        style = AegisMonoSmallStyle,
                        color = palette.inkMuted,
                    )
                }
            }
        }
    }

    // 3. Unified Polyglot addMethod Dispatcher (ADR-029)
    AegisHairlinePanel(
        header = "unified polyglot addMethod dispatcher (ADR-029)",
        headerRight = "5 languages -> Truffle/WASM/ES6/SQL",
    ) {
        Text(
            text = "registers a polyglot closure on a live kernel namespace, projects homoiconic s_toAST, and lowers to target runtime.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )
        Text("receiver namespace:", style = AegisMonoSmallStyle, color = palette.inkMuted)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            viewModel.canonicalSpots.forEach { spot ->
                AegisSelectableTab(
                    label = spot,
                    selected = state.polyglotReceiver == spot,
                    onClick = { viewModel.updatePolyglotDraft(receiver = spot) },
                    testTag = "polyglot_receiver_${spot.replace(':', '_')}",
                )
            }
        }
        Text("source language:", style = AegisMonoSmallStyle, color = palette.inkMuted)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PolyglotLang.entries.forEach { lang ->
                AegisSelectableTab(
                    label = lang.label,
                    selected = state.polyglotLang == lang,
                    onClick = { viewModel.updatePolyglotDraft(lang = lang) },
                    testTag = "polyglot_lang_${lang.id}",
                )
            }
        }
        Text("lowering target:", style = AegisMonoSmallStyle, color = palette.inkMuted)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LoweringTarget.entries.forEach { target ->
                AegisSelectableTab(
                    label = target.label,
                    selected = state.polyglotTarget == target,
                    onClick = { viewModel.updatePolyglotDraft(target = target) },
                    testTag = "polyglot_target_${target.id}",
                )
            }
        }
        OutlinedTextField(
            value = state.polyglotSelector,
            onValueChange = { viewModel.updatePolyglotDraft(selector = it) },
            label = { Text("selector name", style = AegisMonoSmallStyle) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("polyglot_selector_input"),
        )
        OutlinedTextField(
            value = state.polyglotSource,
            onValueChange = { viewModel.updatePolyglotDraft(source = it) },
            label = { Text("method body (${state.polyglotLang.label})", style = AegisMonoSmallStyle) },
            modifier = Modifier.fillMaxWidth().testTag("polyglot_source_input"),
        )
        AegisActionButton(
            label = "addMethod & dispatch (${state.polyglotReceiver})",
            onClick = { viewModel.dispatchPolyglotMethod() },
            testTag = "polyglot_dispatch_button",
            emphasized = true,
        )
        state.polyglotReceipts.take(3).forEach { receipt ->
            AegisCodeBlock(
                code = "// ${receipt.receiverCurie}.${receipt.selector} [${receipt.lang.id} -> ${receipt.loweringTarget.id}]\n" +
                    "s_toAST: ${receipt.astProjection}\n" +
                    "lowered: ${receipt.loweredOutput}\n" +
                    "result : ${receipt.dispatchResult}",
            )
        }
    }

    // 4. 43-Assertion Sealed BDD/TDD Readout (VTS-46..48)
    SealedSuiteReadoutPanel(
        title = "sealed bdd/tdd readout · VTS-46..48 (43 assertions)",
        assertions = state.vts46To48Results,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PegAstLookupsTab(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current

    // 1. Live Dual-Mode Packrat / Pika PEG Parser & MemoTable Inspector
    AegisHairlinePanel(
        header = "dual-mode packrat / pika peg parser & sys.peg:MemoTable",
        headerRight = state.pegMode.label,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PegMode.entries.forEach { mode ->
                AegisSelectableTab(
                    label = mode.label,
                    selected = state.pegMode == mode,
                    onClick = { viewModel.setPegMode(mode) },
                    testTag = "peg_mode_${mode.name.lowercase()}",
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("3 + 4 * 2", "10 - 3 - 2", "(2 + 3) * (8 - 5)", "100 - 20 - 15 - 5").forEach { presetExpr ->
                AegisActionButton(
                    label = presetExpr,
                    onClick = { viewModel.applyPegPreset(presetExpr) },
                    testTag = "peg_preset_${presetExpr.hashCode()}",
                )
            }
        }
        OutlinedTextField(
            value = state.pegInput,
            onValueChange = { viewModel.setPegInput(it) },
            label = { Text("arithmetic peg expression", style = AegisMonoSmallStyle) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("peg_expression_input"),
        )
        AegisActionButton(
            label = "parse & inspect sys.peg:MemoTable",
            onClick = { viewModel.runPegParse() },
            testTag = "peg_parse_button",
            emphasized = true,
        )
        state.pegComparison?.let { cmp ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle, AegisCardShape)
                    .border(1.dp, palette.hairline, AegisCardShape)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "packrat vs pika parity check",
                    style = AegisMonoSmallStyle,
                    color = palette.accent,
                )
                Text(
                    text = cmp.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (cmp.valuesAgree) palette.pass else palette.fail,
                )
            }
        }
        state.pegResult?.let { res ->
            AegisKeyValueRow("matched", res.matched.toString(), if (res.matched) palette.pass else palette.fail)
            AegisKeyValueRow("evaluated value", res.evaluatedValue, palette.accent)
            AegisKeyValueRow("left recursion resolved", res.leftRecursionHandled.toString())
            AegisCodeBlock("ast: ${res.astTree}")
            Text(
                text = "sys.peg:MemoTable (${res.memoEntries.size} entries)",
                style = AegisMonoSmallStyle,
                color = palette.inkMuted,
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                res.memoEntries.take(8).forEach { entry ->
                    Text(
                        text = "[${entry.ruleName}@${entry.position}..${entry.endPos}] match=${entry.matched} val=${entry.value}",
                        style = AegisMonoSmallStyle,
                        color = palette.inkSecondary,
                    )
                }
            }
        }
    }

    // 2. Homoiconic s_toAST & W3C PROV-O Lineage
    AegisHairlinePanel(
        header = "homoiconic s_toAST(source) ≡ s_toAST(liveNamespace) & W3C PROV-O",
        headerRight = if (state.homoiconicResult?.equivalent == true) "equivalent ✓" else "pending",
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            viewModel.canonicalSpots.forEach { curie ->
                AegisSelectableTab(
                    label = curie,
                    selected = state.homoiconicTarget == curie,
                    onClick = { viewModel.runHomoiconicVerification(curie) },
                    testTag = "homoiconic_target_${curie.replace(':', '_')}",
                )
            }
        }
        state.homoiconicResult?.let { h ->
            AegisKeyValueRow("s_toAST(source) digest", h.sourceAstDigest, palette.pass)
            AegisKeyValueRow("s_toAST(liveNamespace)", h.liveAstDigest, palette.pass)
            AegisKeyValueRow("prov:entity", h.provRecord.entity)
            AegisKeyValueRow("prov:wasGeneratedBy", h.provRecord.wasGeneratedBy)
            AegisKeyValueRow("prov:wasAttributedTo", h.provRecord.wasAttributedTo)
            AegisCodeBlock(h.sourceAst)
        }
    }

    // 3. Live 5-Lookup Chain Tracer (LOOKUP-001)
    AegisHairlinePanel(
        header = "decoupled visitor + TopologyMediator · 5 lookup mechanisms (LOOKUP-001)",
        headerRight = "${state.fiveLookups.count { it.resolved }} / 5 resolved",
    ) {
        Text("receiver & selector:", style = AegisMonoSmallStyle, color = palette.inkMuted)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("itsm:Incident", "cmdb:ConfigurationItemRole", "sys.meta:TreeMetaCompiler", "sys.core:Namespace").forEach { curie ->
                AegisSelectableTab(
                    label = curie,
                    selected = state.lookupReceiver == curie,
                    onClick = { viewModel.updateLookupInputs(receiver = curie) },
                    testTag = "lookup_receiver_${curie.replace(':', '_')}",
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("s_toAST", "getSlot", "s_compileToImage", "escalate", "resolveDependencies").forEach { sel ->
                AegisSelectableTab(
                    label = "#$sel",
                    selected = state.lookupSelector == sel,
                    onClick = { viewModel.updateLookupInputs(selector = sel) },
                    testTag = "lookup_selector_$sel",
                )
            }
            listOf("Expr", "Term", "Factor").forEach { rule ->
                AegisSelectableTab(
                    label = "memo:$rule@0",
                    selected = state.lookupRule == rule,
                    onClick = { viewModel.updateLookupInputs(memoRule = rule) },
                    testTag = "lookup_memo_$rule",
                )
            }
        }
        state.fiveLookups.forEachIndexed { index, step ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle, AegisCardShape)
                    .border(1.dp, palette.hairline, AegisCardShape)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${index + 1}. ${step.mechanism}",
                        style = AegisMonoSmallStyle,
                        color = palette.accent,
                    )
                    Text(
                        text = if (step.resolved) "resolved ✓" else "miss",
                        style = AegisMonoSmallStyle,
                        color = if (step.resolved) palette.pass else palette.fail,
                    )
                }
                Text(
                    text = "path: ${step.path.joinToString(" -> ")}",
                    style = AegisMonoSmallStyle,
                    color = palette.inkPrimary,
                )
                Text(
                    text = "result: ${step.value}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
            }
        }
    }

    // 4. 41-Assertion Sealed Readout (VTS-01..45)
    SealedSuiteReadoutPanel(
        title = "sealed bdd/tdd readout · VTS-01..45 (41 assertions)",
        assertions = state.vts01To45Results,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveMetaIiWorkshopTab(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current
    val fixpoint = state.metaFixpoint

    AegisHairlinePanel(
        header = "live bayfront meta ii -> es6 genesis workshop",
        headerRight = "c21js.js -> c_interim.js -> c_genesis.js",
    ) {
        Text(
            text = "select a preset .meta grammar or edit rules live to compile es6 output and verify self-compilation fixpoint equivalence.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AegisMetaCompiler.presets.forEach { preset ->
                AegisSelectableTab(
                    label = preset.name,
                    selected = state.selectedMetaPresetId == preset.id,
                    onClick = { viewModel.selectMetaPreset(preset.id) },
                    testTag = "meta_preset_${preset.id}",
                )
            }
        }
        OutlinedTextField(
            value = state.metaGrammarText,
            onValueChange = { viewModel.updateMetaGrammar(it) },
            label = { Text("meta ii / tree-meta grammar editor (.meta)", style = AegisMonoSmallStyle) },
            minLines = 5,
            maxLines = 10,
            textStyle = AegisMonoStyle,
            modifier = Modifier.fillMaxWidth().testTag("meta_grammar_editor"),
        )
        OutlinedTextField(
            value = state.metaSampleInput,
            onValueChange = { viewModel.updateMetaSampleInput(it) },
            label = { Text("sample input stream", style = AegisMonoSmallStyle) },
            minLines = 2,
            textStyle = AegisMonoStyle,
            modifier = Modifier.fillMaxWidth().testTag("meta_input_editor"),
        )
        AegisActionButton(
            label = "compile c21js.js -> c_interim.js -> c_genesis.js",
            onClick = { viewModel.compileLiveMetaGrammar() },
            testTag = "meta_compile_button",
            emphasized = true,
        )
    }

    state.metaExecution?.let { exec ->
        AegisHairlinePanel(
            header = "live execution output pane (sample input -> TREE-META AST)",
            headerRight = "${exec.ruleCount} rules · ${exec.tokenCount} tokens · ${if (exec.succeeded) "accepted" else "rejected"}",
        ) {
            AegisCodeBlock(exec.astOutput)
        }
    }

    if (fixpoint != null) {
        AegisHairlinePanel(
            header = "self-compilation fixpoint diff",
            headerRight = if (fixpoint.fixpointReached) "fixpoint reached ✓" else "diverged",
        ) {
            AegisKeyValueRow("c21js.js seed hash", fixpoint.stage1SeedHash)
            AegisKeyValueRow("c_interim.js hash", fixpoint.interimHash, palette.pass)
            AegisKeyValueRow("c_genesis.js hash", fixpoint.genesisHash, palette.pass)
            AegisCodeBlock(fixpoint.diffLines.joinToString("\n"))
        }
    }

    AegisHairlinePanel(
        header = "emitted es6 compiler output (c_genesis.js)",
        headerRight = "${state.metaCompiledEs6.lines().size} lines",
    ) {
        AegisCodeBlock(state.metaCompiledEs6)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NamespaceSpotTab(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current
    val selectedNode = viewModel.kernel.findByCurieOrId(state.selectedSpotCurie)
    val parentChain = viewModel.parentChainForSelectedSpot()

    // 1. 5 Canonical SPOT Selector Cards
    AegisHairlinePanel(
        header = "5 canonical namespace SPOT selectors",
        headerRight = "synchronised with ontology graph & 3 SPOT lenses",
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            viewModel.canonicalSpots.forEach { curie ->
                val node = viewModel.kernel.findByCurieOrId(curie)
                val selected = state.selectedSpotCurie == curie
                Column(
                    modifier = Modifier
                        .border(
                            width = 1.dp,
                            color = if (selected) palette.accent else palette.hairlineStrong,
                            shape = AegisCardShape,
                        )
                        .background(if (selected) palette.accentSubtle else palette.surface, AegisCardShape)
                        .clickable { viewModel.selectSpotNode(curie) }
                        .padding(10.dp)
                        .testTag("spot_card_${curie.replace(':', '_')}"),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = node.curie,
                        style = AegisMonoStyle,
                        color = if (selected) palette.accent else palette.inkPrimary,
                    )
                    Text(
                        text = "${node.metaLevel.code} · ${node.layer} · ${node.temporal}",
                        style = AegisMonoSmallStyle,
                        color = palette.inkMuted,
                    )
                }
            }
        }
    }

    // 2. Interactive Ontology Hierarchy Graph (Tree + Force, Drag, Pan/Zoom, M3/M2/M1 Filters, Breadcrumbs)
    AegisOntologyGraph(
        allObjects = state.allKernelObjects,
        selectedCurie = state.selectedSpotCurie,
        parentChain = parentChain,
        layoutMode = state.graphLayoutMode,
        activeMetaFilters = state.graphFilterLevels,
        onSelectNode = { viewModel.selectSpotNode(it) },
        onChangeLayoutMode = { viewModel.setOntologyLayoutMode(it) },
        onToggleMetaFilter = { viewModel.toggleOntologyFilterLevel(it) },
    )

    // 3. 3 Live SPOT Lenses
    AegisHairlinePanel(
        header = "live SPOT lenses · ${selectedNode.curie}",
        headerRight = "${selectedNode.metaLevel.code} · ${selectedNode.layer} · ${selectedNode.temporal}",
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SpotLensTab.entries.forEach { lens ->
                AegisSelectableTab(
                    label = lens.label,
                    selected = state.activeSpotLens == lens,
                    onClick = { viewModel.selectSpotLens(lens) },
                    testTag = "spot_lens_${lens.name.lowercase()}",
                )
            }
        }

        when (state.activeSpotLens) {
            SpotLensTab.VIRTUAL_DICTIONARY -> {
                AegisKeyValueRow("curie", selectedNode.curie, palette.accent)
                AegisKeyValueRow("kernel id", selectedNode.id)
                AegisKeyValueRow("3-axis coordinates", "${selectedNode.metaLevel.code} × ${selectedNode.layer} × ${selectedNode.temporal}")
                AegisKeyValueRow("s_parent", selectedNode.parentId)
                AegisKeyValueRow("vtable (vt)", selectedNode.vtId)
                AegisKeyValueRow("classification (s_ns)", selectedNode.nsId)
                AegisKeyValueRow("iso 42010 viewpoint", selectedNode.iso42010View.ifBlank { selectedNode.label })
                HorizontalDivider(thickness = 1.dp, color = palette.hairline)
                Text("slots (${selectedNode.slots.size}):", style = AegisMonoSmallStyle, color = palette.inkMuted)
                selectedNode.slots.forEach { (k, v) ->
                    AegisKeyValueRow("  $k", v)
                }
                Text("methods (${selectedNode.methods.size}):", style = AegisMonoSmallStyle, color = palette.inkMuted)
                Text(
                    text = selectedNode.methods.joinToString(", "),
                    style = AegisMonoSmallStyle,
                    color = palette.inkPrimary,
                )
            }

            SpotLensTab.AEGIS_DSL_AST -> {
                AegisCodeBlock(
                    code = "// aegis-dsl migration source\n" +
                        viewModel.kernel.exportSpotDslSource(selectedNode.curie) + "\n\n" +
                        "// tree-meta homoiconic s_toAST projection\n" +
                        viewModel.kernel.projectLiveNamespaceToAst(selectedNode.curie),
                )
            }

            SpotLensTab.RAW_MEDIATOR_EDGES -> {
                val edges = viewModel.mediatorEdgesForSpot(selectedNode.curie)
                Text(
                    text = "TopologyMediator directed edges incident to ${selectedNode.curie} (${edges.size} edges)",
                    style = AegisMonoSmallStyle,
                    color = palette.inkMuted,
                )
                edges.forEach { edge ->
                    val rel = edge.first
                    val target = edge.second
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surfaceSubtle, AegisCardShape)
                            .border(1.dp, palette.hairline, AegisCardShape)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${selectedNode.curie} --[$rel]-->", style = AegisMonoSmallStyle, color = palette.inkSecondary)
                        Text(target, style = AegisMonoSmallStyle, color = palette.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun SealedSuiteReadoutPanel(
    title: String,
    assertions: List<SealedAssertionResult>,
) {
    val palette = LocalAegisPalette.current
    val passCount = assertions.count { it.passed }
    AegisHairlinePanel(
        header = title,
        headerRight = "$passCount / ${assertions.size} passing",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            assertions.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surfaceSubtle, AegisCardShape)
                        .border(1.dp, palette.hairline, AegisCardShape)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "${item.id} · ${item.suite} · ${item.description}",
                            style = AegisMonoSmallStyle,
                            color = palette.inkPrimary,
                        )
                        Text(
                            text = item.evidence,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                        )
                    }
                    Text(
                        text = if (item.passed) "pass" else "fail",
                        style = AegisMonoSmallStyle,
                        color = if (item.passed) palette.pass else palette.fail,
                    )
                }
            }
        }
    }
}
