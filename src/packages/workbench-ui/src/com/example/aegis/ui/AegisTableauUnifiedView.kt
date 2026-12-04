package com.example.aegis.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.runtime.TableauAggregation
import com.example.runtime.TableauClientPlatform
import com.example.runtime.TableauMarkType
import com.example.runtime.TableauSeriesPoint
import com.example.runtime.TableauWorkbookSpec
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel

/**
 * Single Unified Tableau BI Interface rendered natively in Jetpack Compose M3 on Android,
 * driven by the exact same [TableauWorkbookSpec] & VizQL queries served to Web (`/tableau`,
 * `/v1/tableau`) and iOS (`/api/v1/tableau?platform=ios`) over [AegisEventBus].
 */
@Composable
fun AegisTableauUnifiedView(
    studioState: StudioUiState,
    studioViewModel: StudioViewModel,
) {
    val palette = LocalAegisPalette.current
    val workbook = studioState.tableauWorkbook
        ?: studioViewModel.unifiedApi.tableauEngine.executeQuery(
            studioState.tableauQuery,
            studioState.tableauPlatform,
        )
    val chartColors = listOf(
        palette.accent,
        palette.pass,
        palette.m1Color,
        palette.m0Color,
        palette.m2Color,
        palette.fail,
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("tableau_unified_root"),
    ) {
        // Unified Cross-Platform Header & Surface Parity Selector
        AegisHairlinePanel(
            header = "tableau · single unified interface across web, android & ios",
            headerRight = "parity=${workbook.surfaceDescriptor.parityHash} · epoch #${workbook.epoch}",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "one declarative TableauWorkbookSpec & VizQL query engine shared over AegisEventBus across Android Compose, zero-CDN Web SVG SPA, and iOS SwiftUI.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { studioViewModel.refreshTableauWorkbook() },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("tableau_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_tableau_refresh),
                        tint = palette.accent,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TableauClientPlatform.entries.forEach { platform ->
                    AegisSelectableTab(
                        label = "${platform.displayName} (${platform.uiFramework.substringBefore(" ")})",
                        selected = studioState.tableauPlatform == platform,
                        onClick = { studioViewModel.selectTableauPlatform(platform) },
                        testTag = "tableau_platform_tab_${platform.id}",
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AegisInlineMarker("android: compose m3", palette.pass)
                AegisInlineMarker("web: /tableau & /v1/tableau", palette.accent)
                AegisInlineMarker("ios: /api/v1/tableau?platform=ios", palette.m0Color)
                AegisInlineMarker("mcp: aegis_tableau_viz", palette.m1Color)
            }
        }

        // KPI Summary Strip (Responsive Grid)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    workbook.kpis.forEach { kpi ->
                        TableauKpiTile(
                            label = kpi.label,
                            value = kpi.value,
                            delta = kpi.delta,
                            tone = kpi.tone,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    workbook.kpis.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { kpi ->
                                TableauKpiTile(
                                    label = kpi.label,
                                    value = kpi.value,
                                    delta = kpi.delta,
                                    tone = kpi.tone,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Interactive VizQL Shelves (Data Source, Mark Type, Aggregation, Filter)
        AegisHairlinePanel(
            header = "vizql shelves · live table & telemetry query builder",
            headerRight = "${workbook.activeSheet.points.size} marks · ${workbook.activeSheet.yMeasure}",
        ) {
            Text(
                text = "data source (Aegis platform tables & EventBus)",
                style = AegisMonoSmallStyle,
                color = palette.inkMuted,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                workbook.availableDataSources.forEach { ds ->
                    AegisSelectableTab(
                        label = ds,
                        selected = studioState.tableauQuery.dataSource == ds,
                        onClick = { studioViewModel.updateTableauQuery(dataSource = ds, clearCrossFilter = true) },
                        testTag = "tableau_ds_$ds",
                    )
                }
            }

            Text(
                text = "mark type & aggregation",
                style = AegisMonoSmallStyle,
                color = palette.inkMuted,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TableauMarkType.entries.forEach { mark ->
                    AegisSelectableTab(
                        label = mark.label.lowercase(),
                        selected = studioState.tableauQuery.markType == mark,
                        onClick = { studioViewModel.updateTableauQuery(markType = mark) },
                        testTag = "tableau_mark_${mark.id}",
                    )
                }
                TableauAggregation.entries.forEach { agg ->
                    AegisSelectableTab(
                        label = agg.label,
                        selected = studioState.tableauQuery.aggregation == agg,
                        onClick = { studioViewModel.updateTableauQuery(aggregation = agg) },
                        testTag = "tableau_agg_${agg.id}",
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = studioState.tableauQuery.searchFilter,
                    onValueChange = { studioViewModel.updateTableauQuery(searchFilter = it) },
                    label = { Text("dimension filter") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tableau_filter_input"),
                )
                val activeCross = studioState.tableauQuery.crossFilterKey
                if (!activeCross.isNullOrBlank()) {
                    AegisActionButton(
                        label = "clear: $activeCross",
                        onClick = { studioViewModel.updateTableauQuery(clearCrossFilter = true) },
                        testTag = "tableau_clear_crossfilter_button",
                        emphasized = true,
                    )
                }
            }
        }

        // Main Interactive Chart Panel
        AegisHairlinePanel(
            header = workbook.activeSheet.title.lowercase(),
            headerRight = "${workbook.activeSheet.markType.label.lowercase()} · tap mark to cross-filter",
        ) {
            val pts = workbook.activeSheet.points
            if (pts.isEmpty()) {
                Text(
                    text = "no marks match the current filter criteria.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkMuted,
                )
            } else {
                when (workbook.activeSheet.markType) {
                    TableauMarkType.BAR -> TableauBarChartCanvas(
                        points = pts,
                        colors = chartColors,
                        selectedKey = studioState.tableauQuery.crossFilterKey,
                        onSelectPoint = { studioViewModel.toggleTableauCrossFilter(it) },
                    )
                    TableauMarkType.TREND_LINE -> TableauTrendChartCanvas(
                        points = pts,
                        lineColor = palette.accent,
                        gridColor = palette.hairline,
                        selectedKey = studioState.tableauQuery.crossFilterKey,
                        onSelectPoint = { studioViewModel.toggleTableauCrossFilter(it) },
                    )
                    TableauMarkType.DISTRIBUTION_RING -> TableauRingChartCanvas(
                        points = pts,
                        colors = chartColors,
                        selectedKey = studioState.tableauQuery.crossFilterKey,
                        onSelectPoint = { studioViewModel.toggleTableauCrossFilter(it) },
                    )
                    TableauMarkType.CROSSTAB -> TableauCrosstabTable(
                        points = pts,
                        selectedKey = studioState.tableauQuery.crossFilterKey,
                        onSelectPoint = { studioViewModel.toggleTableauCrossFilter(it) },
                    )
                }
            }
        }

        // Cross-Platform Client Spec Parity Panel (Android · Web · iOS)
        AegisHairlinePanel(
            header = "cross-platform client manifest (${workbook.surfaceDescriptor.platform.displayName.lowercase()})",
            headerRight = workbook.surfaceDescriptor.liveEndpoint,
        ) {
            AegisKeyValueRow("ui framework", workbook.surfaceDescriptor.uiFramework, palette.accent)
            AegisKeyValueRow("workbook id", workbook.workbookId)
            AegisKeyValueRow("parity hash", workbook.surfaceDescriptor.parityHash, palette.pass)
            AegisKeyValueRow("live endpoint", workbook.surfaceDescriptor.liveEndpoint)

            HorizontalDivider(thickness = 1.dp, color = palette.hairline)

            Text(
                text = "declarative view specification (identical dataset across web, android & ios):",
                style = AegisMonoSmallStyle,
                color = palette.inkMuted,
            )
            AegisCodeBlock(code = workbook.surfaceDescriptor.declarativeRootSpec)

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AegisActionButton(
                    label = "export cross-platform bundle via EventBus",
                    onClick = {
                        studioViewModel.unifiedDispatch(
                            module = "tableau",
                            selector = "export_client_bundle",
                            paramsJson = """{"platform":"${studioState.tableauPlatform.id}"}""",
                        )
                    },
                    testTag = "tableau_export_bundle_button",
                    emphasized = true,
                )
            }
        }
    }
}

@Composable
private fun TableauKpiTile(
    label: String,
    value: String,
    delta: String,
    tone: String,
    modifier: Modifier = Modifier,
) {
    val p = LocalAegisPalette.current
    val accentColor = when (tone) {
        "pass" -> p.pass
        "warn" -> p.warn
        "fail" -> p.fail
        else -> p.accent
    }
    Column(
        modifier = modifier
            .background(p.surface, AegisCardShape)
            .border(1.dp, p.hairline, AegisCardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = label.lowercase(), style = AegisMonoSmallStyle, color = p.inkMuted, maxLines = 1)
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = p.inkPrimary,
            maxLines = 1,
        )
        Text(text = delta, style = AegisMonoSmallStyle, color = accentColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TableauBarChartCanvas(
    points: List<TableauSeriesPoint>,
    colors: List<Color>,
    selectedKey: String?,
    onSelectPoint: (String) -> Unit,
) {
    val p = LocalAegisPalette.current
    val maxVal = points.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
    val barHeightDp = (points.size * 34 + 16).coerceIn(140, 360).dp

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(barHeightDp)
            .background(p.surfaceSubtle, AegisCardShape)
            .border(1.dp, p.hairline, AegisCardShape)
            .padding(10.dp),
    ) {
        val rowH = size.height / points.size.coerceAtLeast(1)
        val barH = (rowH * 0.62f).coerceAtLeast(10f)
        points.forEachIndexed { idx, pt ->
            val ratio = (pt.value / maxVal).toFloat().coerceIn(0.03f, 1f)
            val y = idx * rowH + (rowH - barH) / 2f
            val baseColor = colors[idx % colors.size]
            val alpha = if (selectedKey == null || selectedKey == pt.key) 1f else 0.35f
            drawRoundRect(
                color = baseColor.copy(alpha = alpha),
                topLeft = Offset(0f, y),
                size = Size(size.width * ratio, barH),
                cornerRadius = CornerRadius(6f, 6f),
            )
        }
    }

    TableauInteractiveMarkList(points, colors, selectedKey, onSelectPoint)
}

@Composable
private fun TableauTrendChartCanvas(
    points: List<TableauSeriesPoint>,
    lineColor: Color,
    gridColor: Color,
    selectedKey: String?,
    onSelectPoint: (String) -> Unit,
) {
    val p = LocalAegisPalette.current
    val maxVal = points.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
    val colors = listOf(p.accent, p.pass, p.m1Color, p.m0Color)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .background(p.surfaceSubtle, AegisCardShape)
            .border(1.dp, p.hairline, AegisCardShape)
            .padding(16.dp),
    ) {
        for (g in 0..3) {
            val gy = size.height * (g / 3f)
            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.5f)
        }
        val coords = points.mapIndexed { idx, pt ->
            val x = if (points.size <= 1) size.width / 2f else (idx.toFloat() / (points.size - 1)) * size.width
            val y = size.height - ((pt.value / maxVal).toFloat().coerceIn(0f, 1f) * (size.height * 0.85f)) - 8f
            Offset(x, y)
        }
        if (coords.size >= 2) {
            val fillPath = Path().apply {
                moveTo(coords.first().x, size.height)
                coords.forEach { lineTo(it.x, it.y) }
                lineTo(coords.last().x, size.height)
                close()
            }
            drawPath(fillPath, color = lineColor.copy(alpha = 0.14f))

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    lineTo(coords[i].x, coords[i].y)
                }
            }
            drawPath(linePath, color = lineColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
        }
        coords.forEachIndexed { idx, c ->
            val selected = selectedKey == points[idx].key
            drawCircle(
                color = if (selected) p.pass else lineColor,
                radius = if (selected) 10f else 6f,
                center = c,
            )
        }
    }

    TableauInteractiveMarkList(points, colors, selectedKey, onSelectPoint)
}

@Composable
private fun TableauRingChartCanvas(
    points: List<TableauSeriesPoint>,
    colors: List<Color>,
    selectedKey: String?,
    onSelectPoint: (String) -> Unit,
) {
    val p = LocalAegisPalette.current
    val total = points.sumOf { it.value }.coerceAtLeast(1.0)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.surfaceSubtle, AegisCardShape)
            .border(1.dp, p.hairline, AegisCardShape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Canvas(modifier = Modifier.size(136.dp)) {
            var startAngle = -90f
            points.forEachIndexed { idx, pt ->
                val sweep = ((pt.value / total) * 360.0).toFloat().coerceAtLeast(3f)
                val alpha = if (selectedKey == null || selectedKey == pt.key) 1f else 0.3f
                drawArc(
                    color = colors[idx % colors.size].copy(alpha = alpha),
                    startAngle = startAngle,
                    sweepAngle = sweep - 2f,
                    useCenter = false,
                    style = Stroke(width = 28f, cap = StrokeCap.Butt),
                )
                startAngle += sweep
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "total measure: ${total.toInt()}",
                style = MaterialTheme.typography.titleSmall,
                color = p.inkPrimary,
            )
            Text(
                text = "${points.size} active categories · tap row below to cross-filter",
                style = AegisMonoSmallStyle,
                color = p.inkMuted,
            )
        }
    }

    TableauInteractiveMarkList(points, colors, selectedKey, onSelectPoint)
}

@Composable
private fun TableauCrosstabTable(
    points: List<TableauSeriesPoint>,
    selectedKey: String?,
    onSelectPoint: (String) -> Unit,
) {
    val p = LocalAegisPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surfaceSubtle, AegisCardShape)
                .border(1.dp, p.hairline, AegisCardShape)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("dimension", style = AegisMonoSmallStyle, color = p.inkMuted, modifier = Modifier.weight(1.4f))
            Text("category", style = AegisMonoSmallStyle, color = p.inkMuted, modifier = Modifier.weight(0.9f))
            Text("measure", style = AegisMonoSmallStyle, color = p.inkMuted)
        }
        points.forEach { pt ->
            val selected = selectedKey == pt.key
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .background(if (selected) p.accentSubtle else p.surface, AegisCardShape)
                    .border(1.dp, if (selected) p.accent else p.hairline, AegisCardShape)
                    .clickable { onSelectPoint(pt.key) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("tableau_mark_row_${pt.key}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1.4f)) {
                    Text(pt.label, style = MaterialTheme.typography.titleSmall, color = p.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(pt.detail, style = AegisMonoSmallStyle, color = p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(modifier = Modifier.weight(0.9f)) {
                    AegisInlineMarker(pt.colorCategory, if (selected) p.accent else p.pass)
                }
                Text(
                    text = "${pt.value}",
                    style = AegisMonoSmallStyle,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) p.accent else p.inkPrimary,
                )
            }
        }
    }
}

@Composable
private fun TableauInteractiveMarkList(
    points: List<TableauSeriesPoint>,
    colors: List<Color>,
    selectedKey: String?,
    onSelectPoint: (String) -> Unit,
) {
    val p = LocalAegisPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        points.forEachIndexed { idx, pt ->
            val selected = selectedKey == pt.key
            val swatch = colors[idx % colors.size]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .background(if (selected) p.accentSubtle else p.surface, AegisCardShape)
                    .border(1.dp, if (selected) p.accent else p.hairline, AegisCardShape)
                    .clickable { onSelectPoint(pt.key) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("tableau_mark_row_${pt.key}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(swatch),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pt.label,
                        style = AegisMonoSmallStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) p.accent else p.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pt.detail,
                        style = AegisMonoSmallStyle,
                        color = p.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AegisInlineMarker("${pt.value}", if (selected) p.accent else swatch)
            }
        }
    }
}
