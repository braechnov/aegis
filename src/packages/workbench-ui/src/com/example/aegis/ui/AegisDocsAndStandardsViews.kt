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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.aegis.data.AegisCorpus
import com.example.aegis.viewmodel.AegisUiState
import com.example.aegis.viewmodel.AegisViewModel

/**
 * View 2: Doc Store Tree (137 documents across 11 numbered SDLC folders 00-governance..10-maintenance-and-archival).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AegisDocStoreTreeView(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current
    val clipboard = LocalClipboardManager.current
    val filteredDocs = remember(
        state.docFolderFilter,
        state.docDomainFilter,
        state.docRoleFilter,
        state.docMetaFilter,
        state.docLayerFilter,
        state.docPhaseFilter,
        state.docSearch,
    ) {
        viewModel.filteredDocs()
    }
    val selectedDoc = remember(state.selectedDocId, filteredDocs) {
        AegisCorpus.documents.firstOrNull { it.id == state.selectedDocId } ?: filteredDocs.firstOrNull()
    }

    val domains = remember { listOf("all") + AegisCorpus.documents.map { it.domain }.distinct().sorted() }
    val roles = remember { listOf("all") + AegisCorpus.documents.map { it.role }.distinct().sorted() }
    val metas = listOf("all", "M3", "M2", "M1", "M0")
    val layers = listOf("all", "L1", "L2", "L3")
    val phases = listOf("all", "P0", "P1", "P2", "P3", "P4", "P5")

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AegisHairlinePanel(
            header = "doc store tree · 137 living documents across 11 sdlc folders",
            headerRight = "${filteredDocs.size} / ${AegisCorpus.documents.size} shown",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "filter by numbered folder, domain, role, meta-level, layer, or build phase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                AegisActionButton(
                    label = "export .md suite",
                    onClick = { viewModel.openMarkdownSuiteExport() },
                    testTag = "export_md_suite_button",
                    emphasized = true,
                )
            }

            OutlinedTextField(
                value = state.docSearch,
                onValueChange = { viewModel.updateDocFilters(search = it) },
                label = { Text("search 137 documents by id, title, or summary", style = AegisMonoSmallStyle) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("doc_search_input"),
            )

            // 11 numbered SDLC folders bar
            Text("11 numbered sdlc folders (00..10):", style = AegisMonoSmallStyle, color = palette.inkMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AegisSelectableTab(
                    label = "all (137)",
                    selected = state.docFolderFilter == "all",
                    onClick = { viewModel.updateDocFilters(folder = "all") },
                    testTag = "folder_filter_all",
                )
                AegisCorpus.folders.forEach { folder ->
                    val count = AegisCorpus.documents.count { it.folderId == folder.id }
                    AegisSelectableTab(
                        label = "${folder.name} ($count)",
                        selected = state.docFolderFilter == folder.id,
                        onClick = { viewModel.updateDocFilters(folder = folder.id) },
                        testTag = "folder_filter_${folder.id}",
                    )
                }
            }

            // Multi-axis filter strips
            Text("domain:", style = AegisMonoSmallStyle, color = palette.inkMuted)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                domains.forEach { dom ->
                    AegisSelectableTab(
                        label = dom,
                        selected = state.docDomainFilter == dom,
                        onClick = { viewModel.updateDocFilters(domain = dom) },
                        testTag = "doc_domain_$dom",
                    )
                }
            }

            Text("meta-level · layer · phase · role:", style = AegisMonoSmallStyle, color = palette.inkMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                metas.forEach { m ->
                    AegisSelectableTab(
                        label = if (m == "all") "meta:all" else m,
                        selected = state.docMetaFilter == m,
                        onClick = { viewModel.updateDocFilters(meta = m) },
                        testTag = "doc_meta_$m",
                    )
                }
                layers.forEach { l ->
                    AegisSelectableTab(
                        label = if (l == "all") "layer:all" else l,
                        selected = state.docLayerFilter == l,
                        onClick = { viewModel.updateDocFilters(layer = l) },
                        testTag = "doc_layer_$l",
                    )
                }
                phases.forEach { ph ->
                    AegisSelectableTab(
                        label = if (ph == "all") "phase:all" else ph,
                        selected = state.docPhaseFilter == ph,
                        onClick = { viewModel.updateDocFilters(phase = ph) },
                        testTag = "doc_phase_$ph",
                    )
                }
                roles.forEach { r ->
                    AegisSelectableTab(
                        label = if (r == "all") "role:all" else r,
                        selected = state.docRoleFilter == r,
                        onClick = { viewModel.updateDocFilters(role = r) },
                        testTag = "doc_role_$r",
                    )
                }
            }
        }

        // Full Markdown Reader for selected document
        if (selectedDoc != null) {
            AegisHairlinePanel(
                header = "${selectedDoc.id} · ${selectedDoc.title}",
                headerRight = "${selectedDoc.folderId} · ${selectedDoc.metaLevel}/${selectedDoc.layer}/${selectedDoc.phase}",
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AegisInlineMarker(selectedDoc.domain, palette.accent)
                    AegisInlineMarker(selectedDoc.role, palette.m2Color)
                    AegisInlineMarker("${selectedDoc.metaLevel}·${selectedDoc.layer}·${selectedDoc.phase}", palette.m1Color)
                }
                AegisCodeBlock(selectedDoc.markdownBody)
            }
        }

        // Grouped document tree list
        val grouped = remember(filteredDocs) { filteredDocs.groupBy { it.folderId } }
        grouped.forEach { (folder, docs) ->
            AegisHairlinePanel(
                header = folder,
                headerRight = "${docs.size} docs",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    docs.forEach { doc ->
                        val isSelected = doc.id == selectedDoc?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) palette.accentSubtle else palette.surfaceSubtle, AegisCardShape)
                                .border(
                                    1.dp,
                                    if (isSelected) palette.accent else palette.hairline,
                                    AegisCardShape,
                                )
                                .clickable { viewModel.selectDoc(doc.id) }
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                                .testTag("doc_row_${doc.id}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "${doc.id} · ${doc.title}",
                                    style = AegisMonoSmallStyle,
                                    color = if (isSelected) palette.accent else palette.inkPrimary,
                                )
                                Text(
                                    text = "${doc.domain} · role=${doc.role} · status=${doc.status}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkMuted,
                                )
                            }
                            Text(
                                text = "${doc.metaLevel}·${doc.layer}·${doc.phase}",
                                style = AegisMonoSmallStyle,
                                color = palette.inkSecondary,
                            )
                        }
                    }
                }
            }
        }
    }

    // Export .md Suite Dialog
    if (state.showExportSuiteDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissMarkdownSuiteExport() },
            title = {
                Text(
                    text = "aegis 137-document markdown suite export",
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "staged to local persistence & s3 mirror (`aegis-suite-export/aegis-137-docs-suite.md`). preview (first 4,000 chars):",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                    )
                    AegisCodeBlock(state.exportSuiteMarkdown.take(4000))
                }
            },
            confirmButton = {
                AegisActionButton(
                    label = "copy full .md",
                    onClick = {
                        clipboard.setText(AnnotatedString(state.exportSuiteMarkdown))
                        viewModel.dismissMarkdownSuiteExport()
                    },
                    testTag = "copy_md_suite_button",
                    emphasized = true,
                )
            },
            dismissButton = {
                AegisActionButton(
                    label = "close",
                    onClick = { viewModel.dismissMarkdownSuiteExport() },
                    testTag = "close_md_suite_button",
                )
            },
        )
    }
}

/**
 * View 3: Standards Library (72 normative standards crosswalk).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AegisStandardsLibraryView(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current
    val categories = remember { listOf("all") + AegisCorpus.standards.map { it.category }.distinct() }
    val filtered = remember(state.standardCategoryFilter, state.standardSearch) {
        viewModel.filteredStandards()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AegisHairlinePanel(
            header = "standards library · 72 normative standards crosswalk",
            headerRight = "${filtered.size} / ${AegisCorpus.standards.size} shown",
        ) {
            Text(
                text = "normative traceability across ontology, ISO/IEC 11179 value domains, BFO/gUFO, ITSM/ISO 20000, SQuaRE, ISO/IEC/IEEE 29119, security, and safety.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
            )
            OutlinedTextField(
                value = state.standardSearch,
                onValueChange = { viewModel.updateStandardFilters(search = it) },
                label = { Text("search standard code, title, or aegis mapping", style = AegisMonoSmallStyle) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("standards_search_input"),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                categories.forEach { cat ->
                    AegisSelectableTab(
                        label = cat,
                        selected = state.standardCategoryFilter == cat,
                        onClick = { viewModel.updateStandardFilters(category = cat) },
                        testTag = "standard_cat_${cat.replace('/', '_').replace(' ', '_')}",
                    )
                }
            }
        }

        AegisHairlinePanel(
            header = "normative crosswalk register",
            headerRight = "${filtered.size} standards",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                filtered.forEach { std ->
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
                                text = "${std.id} · ${std.code}",
                                style = AegisMonoStyle,
                                color = palette.accent,
                            )
                            AegisInlineMarker(std.category, palette.m2Color)
                        }
                        Text(
                            text = std.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary,
                        )
                        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
                        Text(
                            text = "aegis binding: ${std.binding} · ${std.summary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                        )
                    }
                }
            }
        }
    }
}
