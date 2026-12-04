package com.example.aegis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.metacompiler.AegisCircularTowerCompiler
import com.example.metacompiler.BinaryCompilationStageResult
import com.example.metacompiler.NativeBinaryTarget
import com.example.metacompiler.TrufflePolyglotLanguage
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel

/**
 * Interactive Workbench Console for the 5-Layer Self-Circular Meta-Compiler -> Native ELF64 Tower,
 * the `.AEGIS` DSL-driven IDE & Unified API, and GraalVM Truffle Polyglot Modules.
 */
@Composable
fun AegisCircularTowerIdeView(
    studioState: StudioUiState,
    studioViewModel: StudioViewModel,
) {
    val palette = LocalAegisPalette.current
    val tower = studioState.circularTower ?: studioViewModel.unifiedApi.getCircularTowerReport()

    val allStages = remember(tower) {
        listOf(
            tower.topLevelMetaStage,
            tower.dslInMetaStage,
        ) + tower.moduleBinaries + listOf(
            tower.apiBinary,
            tower.ideBinary,
        )
    }
    var selectedStageIdx by rememberSaveable { mutableIntStateOf(0) }
    val activeStage: BinaryCompilationStageResult = allStages.getOrElse(selectedStageIdx) { tower.topLevelMetaStage }

    var dslModuleSource by rememberSaveable {
        mutableStateOf(AegisCircularTowerCompiler.META_COMPILER_IN_AEGIS_DSL_SOURCE)
    }
    var apiDslSource by rememberSaveable {
        mutableStateOf(AegisCircularTowerCompiler.AEGIS_UNIFIED_API_IN_DSL)
    }
    var ideDslSource by rememberSaveable {
        mutableStateOf(tower.ideSpec.source)
    }

    var truffleModuleName by rememberSaveable { mutableStateOf("custom_scorer") }
    var truffleSampleArg by rememberSaveable { mutableStateOf("P1") }
    var truffleSource by remember(studioState.selectedTruffleLanguage) {
        mutableStateOf(studioState.selectedTruffleLanguage.defaultSampleModule(truffleModuleName))
    }

    // 1. Tower Overview & Native Binary Target Switcher
    AegisHairlinePanel(
        header = "self-circular meta-compiler -> native elf64 binary tower",
        headerRight = if (tower.allStagesVerified) "fixpoint verified (+1)" else "verification pending",
    ) {
        Text(
            text = "top-level meta ii compiles to native elf64, compiles .aegis dsl grammar to elf64, re-implements itself inside .aegis dsl with bit-identical circular fixpoint, and lowers runtime modules, unified api, ide, and truffle polyglot nodes to binary.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NativeBinaryTarget.entries.forEach { target ->
                AegisSelectableTab(
                    label = target.label,
                    selected = studioState.circularTarget == target,
                    onClick = { studioViewModel.runCircularTower(target) },
                    testTag = "tower_target_${target.id}",
                )
            }
            AegisActionButton(
                label = "rebuild circular tower",
                onClick = { studioViewModel.runCircularTower(studioState.circularTarget) },
                testTag = "tower_rebuild_button",
                emphasized = true,
            )
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AegisInlineMarker(
                text = if (tower.circularProof.circularFixpointReached) "gen1 === gen2 sha256" else "fixpoint mismatch",
                accent = if (tower.circularProof.circularFixpointReached) palette.pass else palette.fail,
            )
            AegisInlineMarker("target: ${tower.target.id}", palette.accent)
            AegisInlineMarker("${tower.moduleBinaries.size} module binaries", palette.m2Color)
            AegisInlineMarker("${tower.apiRoutes.size} dsl api routes", palette.m0Color)
            AegisInlineMarker("${tower.truffleModules.size} truffle modules", palette.pass)
        }
        AegisCodeBlock(code = tower.circularProof.summary)
    }

    // 2. Compiled ELF64 Binary Stages & Inspector
    AegisHairlinePanel(
        header = "compiled elf64 binary stages (${allStages.size})",
        headerRight = "${activeStage.artifact.elfBytes.size} B",
    ) {
        allStages.forEachIndexed { idx, st ->
            val selected = idx == selectedStageIdx
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .background(
                        color = if (selected) palette.accentSubtle else palette.surface,
                        shape = AegisCardShape,
                    )
                    .border(
                        width = 1.dp,
                        color = if (selected) palette.accent else palette.hairline,
                        shape = AegisCardShape,
                    )
                    .clickable { selectedStageIdx = idx }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("tower_stage_row_$idx"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = st.stageName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) palette.accent else palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${st.artifact.name} · sha256=${st.artifact.sha256Hex.take(16)} · ${st.artifact.elfBytes.size} B",
                        style = AegisMonoSmallStyle,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AegisInlineMarker(
                    text = if (st.artifact.isValidElf64) "ELF64" else "ERR",
                    accent = if (st.artifact.isValidElf64) palette.pass else palette.fail,
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        AegisKeyValueRow("binary name", activeStage.artifact.name, palette.accent)
        AegisKeyValueRow("arch / machine", "${activeStage.artifact.target.label} (${activeStage.artifact.target.archNote})")
        AegisKeyValueRow("entry address", activeStage.artifact.entryAddressHex)
        AegisKeyValueRow("sha-256", activeStage.artifact.sha256Hex.take(32))
        AegisKeyValueRow("elf64 hex", activeStage.artifact.hexHeaderPreview(16))
        AegisCodeBlock(
            code = activeStage.artifact.disassemblyPreview.joinToString("\n"),
        )
    }

    // 3. Live IDE Rendered From `.AEGIS` DSL
    AegisHairlinePanel(
        header = "ide in .aegis dsl: ${tower.ideSpec.title.lowercase()}",
        headerRight = "${tower.ideSpec.panels.size} panels",
    ) {
        Text(
            text = tower.ideSpec.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )
        tower.ideSpec.panels.forEach { panel ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .background(palette.surfaceSubtle, AegisCardShape)
                    .border(1.dp, palette.hairline, AegisCardShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = panel.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary,
                        )
                        AegisInlineMarker(panel.badge, palette.accent)
                    }
                    Text(
                        text = "${panel.targetModule}.${panel.actionSelector} @ ${panel.exposedApiPath}",
                        style = AegisMonoSmallStyle,
                        color = palette.inkMuted,
                    )
                }
                AegisActionButton(
                    label = "invoke",
                    onClick = { studioViewModel.invokeDslRoute(panel.exposedApiPath) },
                    testTag = "dsl_ide_panel_invoke_${panel.id}",
                    emphasized = true,
                )
            }
        }
    }

    // 4. Truffle Polyglot Language Lab (Any Module/API in Any Truffle Language)
    AegisHairlinePanel(
        header = "truffle polyglot runtime (${tower.truffleModules.size} mounted)",
        headerRight = studioState.selectedTruffleLanguage.runtimeEngine,
    ) {
        Text(
            text = "implement any module or ide extension in aegis dsl or any truffle polyglot language (js, python, ruby, wasm, llvm) and bind it straight into the kernel & api.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TrufflePolyglotLanguage.entries.forEach { lang ->
                AegisSelectableTab(
                    label = lang.label,
                    selected = studioState.selectedTruffleLanguage == lang,
                    onClick = { studioViewModel.selectTruffleLanguage(lang) },
                    testTag = "truffle_lang_tab_${lang.id}",
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = truffleModuleName,
                onValueChange = { truffleModuleName = it },
                label = { Text("module name") },
                singleLine = true,
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("truffle_module_name_input"),
            )
            OutlinedTextField(
                value = truffleSampleArg,
                onValueChange = { truffleSampleArg = it },
                label = { Text("sample arg") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = truffleSource,
            onValueChange = { truffleSource = it },
            label = { Text("${studioState.selectedTruffleLanguage.label} source") },
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("truffle_source_input"),
        )
        AegisActionButton(
            label = "compile truffle ast & mount module",
            onClick = {
                studioViewModel.registerTruffleModule(
                    moduleName = truffleModuleName,
                    language = studioState.selectedTruffleLanguage,
                    source = truffleSource,
                    sampleArg = truffleSampleArg,
                )
            },
            testTag = "truffle_register_button",
            emphasized = true,
        )
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        tower.truffleModules.forEach { tm ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface, AegisCardShape)
                    .border(1.dp, palette.hairline, AegisCardShape)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${tm.moduleName} [${tm.language.label}] -> ${tm.binaryArtifact.elfBytes.size} B",
                        style = AegisMonoSmallStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent,
                    )
                    Text(
                        text = "${tm.truffleAst}\nout: ${tm.loweredSampleOutput}",
                        style = AegisMonoSmallStyle,
                        color = palette.inkSecondary,
                    )
                }
                AegisActionButton(
                    label = "run",
                    onClick = { studioViewModel.executeTruffleModule(tm.moduleName, truffleSampleArg) },
                    testTag = "truffle_execute_${tm.moduleName}",
                )
            }
        }
    }

    // 5. Editable `.AEGIS` DSL Module, Unified API & IDE Authoring Studio
    AegisHairlinePanel(
        header = "edit .aegis dsl module, api & ide -> compile to binary",
        headerRight = "self-hosted compiler",
    ) {
        OutlinedTextField(
            value = dslModuleSource,
            onValueChange = { dslModuleSource = it },
            label = { Text(".AEGIS module definition (e.g. re-implemented metacompiler)") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        AegisActionButton(
            label = "compile .aegis module to elf64",
            onClick = { studioViewModel.compileDslModuleToBinary(dslModuleSource) },
            testTag = "tower_compile_dsl_module_button",
        )
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        OutlinedTextField(
            value = apiDslSource,
            onValueChange = { apiDslSource = it },
            label = { Text(".AEGIS unified api routes") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        AegisActionButton(
            label = "compile api dsl & mount routes",
            onClick = { studioViewModel.compileApiDslToBinary(apiDslSource) },
            testTag = "tower_compile_api_dsl_button",
        )
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        OutlinedTextField(
            value = ideDslSource,
            onValueChange = { ideDslSource = it },
            label = { Text(".AEGIS declarative ide specification") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        AegisActionButton(
            label = "compile ide dsl to elf64 & re-render",
            onClick = { studioViewModel.compileIdeDslToBinary(ideDslSource) },
            testTag = "tower_compile_ide_dsl_button",
            emphasized = true,
        )
    }
}
