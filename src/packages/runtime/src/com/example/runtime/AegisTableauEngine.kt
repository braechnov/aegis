package com.example.runtime

import com.example.aegis.kernel.AegisEventBus
import com.example.aegis.kernel.fnv1a64Hex
import com.example.studio.kernel.PiumartaKernel
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class TableauClientPlatform(
    val id: String,
    val displayName: String,
    val uiFramework: String,
    val rendererEndpoint: String,
) {
    ANDROID("android", "Android", "Jetpack Compose (M3)", "native://AegisTableauUnifiedView"),
    WEB("web", "Web", "Self-Contained ES5 + SVG SPA", "/tableau"),
    IOS("ios", "iOS", "SwiftUI + Charts Declarative Spec", "/api/v1/tableau?platform=ios");

    companion object {
        fun parse(raw: String?): TableauClientPlatform {
            val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.id == clean } ?: ANDROID
        }
    }
}

enum class TableauMarkType(val id: String, val label: String) {
    BAR("bar", "Bar"),
    TREND_LINE("trend_line", "Trend Line"),
    DISTRIBUTION_RING("distribution_ring", "Ring"),
    CROSSTAB("crosstab", "Crosstab");

    companion object {
        fun parse(raw: String?): TableauMarkType {
            val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.id == clean } ?: BAR
        }
    }
}

enum class TableauAggregation(val id: String, val label: String) {
    SUM("sum", "SUM"),
    COUNT("count", "COUNT"),
    AVG("avg", "AVG");

    companion object {
        fun parse(raw: String?): TableauAggregation {
            val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.id == clean } ?: SUM
        }
    }
}

data class TableauQueryRequest(
    val dataSource: String = "kernel_vtables",
    val markType: TableauMarkType = TableauMarkType.BAR,
    val aggregation: TableauAggregation = TableauAggregation.SUM,
    val colorDimension: String = "domain",
    val searchFilter: String = "",
    val crossFilterKey: String? = null,
    val activeSheetId: String = "sheet_vtable_sends",
)

data class TableauSeriesPoint(
    val key: String,
    val label: String,
    val value: Double,
    val count: Int,
    val colorCategory: String,
    val detail: String,
)

data class TableauKpiCard(
    val id: String,
    val label: String,
    val value: String,
    val delta: String,
    val tone: String,
)

data class TableauSheetSpec(
    val id: String,
    val title: String,
    val dataSource: String,
    val markType: TableauMarkType,
    val xDimension: String,
    val yMeasure: String,
    val aggregation: TableauAggregation,
    val points: List<TableauSeriesPoint>,
)

data class TableauPlatformSurfaceDescriptor(
    val platform: TableauClientPlatform,
    val uiFramework: String,
    val declarativeRootSpec: String,
    val liveEndpoint: String,
    val parityHash: String,
)

data class TableauWorkbookSpec(
    val workbookId: String = "aegis-unified-tableau",
    val title: String = "Tableau Unified BI · Web · Android · iOS",
    val schemaVersion: String = "aegis.tableau.workbook/v1",
    val targetPlatform: TableauClientPlatform,
    val epoch: Int,
    val activeQuery: TableauQueryRequest,
    val availableDataSources: List<String>,
    val kpis: List<TableauKpiCard>,
    val sheets: List<TableauSheetSpec>,
    val activeSheet: TableauSheetSpec,
    val surfaceDescriptor: TableauPlatformSurfaceDescriptor,
    val allPlatformDescriptors: List<TableauPlatformSurfaceDescriptor>,
    val timestampIso: String,
)

/**
 * Shared Cross-Platform Tableau & VizQL Analytics Engine for `@aegis` runtime.
 *
 * Compiles live [PiumartaKernel], [AegisEventBus], and independent Aegis admin table state
 * into a single canonical [TableauWorkbookSpec] rendered consistently across:
 * - Android: native Jetpack Compose [AegisTableauUnifiedView]
 * - Web: embedded zero-CDN interactive SVG SPA at `/tableau` and `/v1/tableau`
 * - iOS: declarative SwiftUI + Swift Charts view specification at `/api/v1/tableau?platform=ios`
 */
class AegisTableauEngine(
    private val piumartaKernel: PiumartaKernel,
    private val eventBus: AegisEventBus,
    private val areasProvider: () -> List<AdminAreaDefinition>,
) {
    private val defaultSources = listOf(
        "kernel_vtables",
        "metacompiler_grammars",
        "workflow_pipelines",
        "ledger_stores",
        "gateway_routes",
        "eventbus_stream",
    )

    fun buildWorkbook(
        platform: TableauClientPlatform = TableauClientPlatform.ANDROID,
        query: TableauQueryRequest = TableauQueryRequest(),
    ): TableauWorkbookSpec = executeQuery(query, platform)

    fun executeQuery(
        query: TableauQueryRequest,
        platform: TableauClientPlatform = TableauClientPlatform.ANDROID,
    ): TableauWorkbookSpec {
        val kSnap = piumartaKernel.snapshot()
        val areas = areasProvider()
        val recentEvents = eventBus.recentEvents(120)
        val availableSources = (defaultSources + areas.map { it.tableName }).distinct()

        val primarySheet = computeSheet(
            id = "sheet_active_viz",
            title = "VizQL: ${query.dataSource} · ${query.aggregation.label}(measure)",
            query = query,
            areas = areas,
        )
        val vtableSheet = computeSheet(
            id = "sheet_vtable_sends",
            title = "Piumarta _vt Send Telemetry",
            query = TableauQueryRequest(
                dataSource = areas.firstOrNull { it.id == "area_kernel" }?.tableName ?: "kernel_vtables",
                markType = TableauMarkType.BAR,
                aggregation = TableauAggregation.SUM,
            ),
            areas = areas,
        )
        val eventTrendSheet = computeSheet(
            id = "sheet_eventbus_trend",
            title = "AegisEventBus Pure Dispatch Velocity",
            query = TableauQueryRequest(
                dataSource = "eventbus_stream",
                markType = TableauMarkType.TREND_LINE,
                aggregation = TableauAggregation.COUNT,
            ),
            areas = areas,
        )
        val sheets = listOf(primarySheet, vtableSheet, eventTrendSheet)
            .distinctBy { it.id }

        val totalRecords = areas.sumOf { it.instances.size }
        val totalSends = kSnap.vtables.sumOf { it.sendCount }
        val resolvedRatioPct = if (kSnap.vtables.isEmpty()) 100 else {
            val resolvedCount = kSnap.vtables.count { vt ->
                vt.slots.isEmpty() || vt.slots.any { it.state.name == "RESOLVED" }
            }
            ((resolvedCount * 100.0) / kSnap.vtables.size).roundToInt()
        }
        val kpis = listOf(
            TableauKpiCard(
                id = "kpi_epoch",
                label = "Piumarta Epoch",
                value = "#${kSnap.epoch}",
                delta = "${kSnap.vtables.size} _vt nodes",
                tone = "accent",
            ),
            TableauKpiCard(
                id = "kpi_sends",
                label = "Total _vt Sends",
                value = "$totalSends",
                delta = "${eventBus.totalCount()} EventBus msgs",
                tone = "pass",
            ),
            TableauKpiCard(
                id = "kpi_tables",
                label = "Admin Instances",
                value = "$totalRecords",
                delta = "${areas.size} admin tables",
                tone = "accent",
            ),
            TableauKpiCard(
                id = "kpi_epistemic",
                label = "Freddie +1 Health",
                value = "$resolvedRatioPct%",
                delta = "${recentEvents.count { it.ok }}/${recentEvents.size.coerceAtLeast(1)} ok",
                tone = if (resolvedRatioPct >= 80) "pass" else "warn",
            ),
        )

        val canonicalParityInput = buildString {
            append(query.dataSource).append('|')
            append(query.markType.id).append('|')
            append(query.aggregation.id).append('|')
            append(query.searchFilter).append('|')
            append(query.crossFilterKey.orEmpty()).append('|')
            append(kSnap.epoch).append('|')
            primarySheet.points.forEach { pt ->
                append(pt.key).append(':').append(pt.value).append(';')
            }
        }
        val parityHash = fnv1a64Hex(canonicalParityInput).take(12)

        val allDescriptors = TableauClientPlatform.entries.map { client ->
            buildSurfaceDescriptor(client, query, primarySheet, parityHash)
        }
        val selectedDescriptor = allDescriptors.first { it.platform == platform }
        val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())

        return TableauWorkbookSpec(
            targetPlatform = platform,
            epoch = kSnap.epoch,
            activeQuery = query,
            availableDataSources = availableSources,
            kpis = kpis,
            sheets = sheets,
            activeSheet = primarySheet,
            surfaceDescriptor = selectedDescriptor,
            allPlatformDescriptors = allDescriptors,
            timestampIso = timestamp,
        )
    }

    private fun computeSheet(
        id: String,
        title: String,
        query: TableauQueryRequest,
        areas: List<AdminAreaDefinition>,
    ): TableauSheetSpec {
        val kSnap = piumartaKernel.snapshot()
        val filterLower = query.searchFilter.trim().lowercase(Locale.US)
        val crossKey = query.crossFilterKey?.trim()?.takeIf { it.isNotEmpty() }

        val kernelTableName = areas.firstOrNull { it.id == "area_kernel" }?.tableName ?: "kernel_vtables"
        val isKernelVtableSource = query.dataSource.equals("kernel_vtables", ignoreCase = true) ||
            query.dataSource.equals(kernelTableName, ignoreCase = true)

        val rawPoints: List<TableauSeriesPoint> = when {
            isKernelVtableSource -> {
                kSnap.vtables
                    .filter { vt ->
                        (filterLower.isEmpty() || vt.name.lowercase(Locale.US).contains(filterLower) || vt.domain.lowercase(Locale.US).contains(filterLower)) &&
                            (crossKey == null || vt.name == crossKey || vt.domain == crossKey)
                    }
                    .take(10)
                    .map { vt ->
                        val baseMetric = when (query.aggregation) {
                            TableauAggregation.SUM -> vt.sendCount.toDouble()
                            TableauAggregation.COUNT -> (vt.methods.size + vt.slots.size).toDouble()
                            TableauAggregation.AVG -> (vt.sendCount.toDouble() / vt.methods.size.coerceAtLeast(1))
                        }
                        TableauSeriesPoint(
                            key = vt.name,
                            label = vt.name.removeSuffix("_vt"),
                            value = (baseMetric * 10.0).roundToInt() / 10.0,
                            count = vt.sendCount.toInt(),
                            colorCategory = if (vt.isBootstrapKnot) "Knot" else vt.domain,
                            detail = "parent=${vt.parentName ?: "nil"} · methods=${vt.methods.size} · slots=${vt.slots.size}",
                        )
                    }
            }
            query.dataSource.equals("eventbus_stream", ignoreCase = true) -> {
                val events = eventBus.recentEvents(100)
                val byModule = events.groupBy { it.module.ifBlank { "kernel" } }
                byModule.entries
                    .filter { (mod, _) ->
                        (filterLower.isEmpty() || mod.lowercase(Locale.US).contains(filterLower)) &&
                            (crossKey == null || mod == crossKey)
                    }
                    .map { (mod, list) ->
                        val okCount = list.count { it.ok }
                        val metric = when (query.aggregation) {
                            TableauAggregation.SUM -> list.size.toDouble()
                            TableauAggregation.COUNT -> okCount.toDouble()
                            TableauAggregation.AVG -> ((okCount * 100.0) / list.size.coerceAtLeast(1)).roundToInt().toDouble()
                        }
                        TableauSeriesPoint(
                            key = mod,
                            label = mod,
                            value = metric,
                            count = list.size,
                            colorCategory = mod,
                            detail = "${list.size} dispatches · $okCount ok · latest=${list.firstOrNull()?.selector ?: "-"}",
                        )
                    }
                    .ifEmpty {
                        listOf(
                            TableauSeriesPoint(
                                key = "kernel",
                                label = "kernel",
                                value = 1.0,
                                count = 1,
                                colorCategory = "kernel",
                                detail = "bootstrap EventBus seed",
                            ),
                        )
                    }
            }
            else -> {
                val matchedArea = areas.firstOrNull { it.tableName.equals(query.dataSource, ignoreCase = true) }
                val matchingRecords = if (matchedArea != null) {
                    matchedArea.instances
                } else {
                    areas.flatMap { it.instances }.filter { rec ->
                        rec.tableName.equals(query.dataSource, ignoreCase = true)
                    }
                }.filter { rec ->
                    (filterLower.isEmpty() || rec.title.lowercase(Locale.US).contains(filterLower) || rec.recordId.lowercase(Locale.US).contains(filterLower)) &&
                        (crossKey == null || rec.recordId == crossKey || rec.stateBadge == crossKey)
                }
                matchingRecords.take(10).mapIndexed { idx, rec ->
                    val metric = when (query.aggregation) {
                        TableauAggregation.SUM -> (rec.summary.length / 4.0).coerceAtLeast(3.0) + idx
                        TableauAggregation.COUNT -> 1.0 + rec.attributes.size
                        TableauAggregation.AVG -> ((rec.title.length + rec.summary.length) / 8.0)
                    }
                    TableauSeriesPoint(
                        key = rec.recordId,
                        label = rec.title.take(18),
                        value = (metric * 10.0).roundToInt() / 10.0,
                        count = 1 + rec.attributes.size,
                        colorCategory = rec.stateBadge,
                        detail = "${rec.tableName} · ${rec.summary}",
                    )
                }
            }
        }

        val yMeasure = when {
            isKernelVtableSource -> "${query.aggregation.label}(sendCount)"
            query.dataSource.equals("eventbus_stream", ignoreCase = true) -> "${query.aggregation.label}(dispatches)"
            else -> "${query.aggregation.label}(records)"
        }
        return TableauSheetSpec(
            id = id,
            title = title,
            dataSource = query.dataSource,
            markType = query.markType,
            xDimension = query.colorDimension,
            yMeasure = yMeasure,
            aggregation = query.aggregation,
            points = rawPoints,
        )
    }

    private fun buildSurfaceDescriptor(
        platform: TableauClientPlatform,
        query: TableauQueryRequest,
        activeSheet: TableauSheetSpec,
        parityHash: String,
    ): TableauPlatformSurfaceDescriptor {
        val specCode = when (platform) {
            TableauClientPlatform.ANDROID ->
                "AegisTableauUnifiedView(workbookId=\"aegis-unified-tableau\", dataSource=\"${query.dataSource}\", mark=${query.markType.id}, points=${activeSheet.points.size})"
            TableauClientPlatform.WEB ->
                "<div data-tableau-workbook=\"aegis-unified-tableau\" data-source=\"${query.dataSource}\" data-mark=\"${query.markType.id}\"><svg class=\"vizql-canvas\" /></div>"
            TableauClientPlatform.IOS ->
                """
                NavigationSplitView {
                  TableauShelfSidebar(dataSource: "${query.dataSource}", mark: .${query.markType.id}, aggregation: .${query.aggregation.id})
                } detail: {
                  TableauUnifiedWorkbookView(workbookId: "aegis-unified-tableau", sheet: "${activeSheet.id}", parityHash: "$parityHash") {
                    Chart(sheet.points) { pt in BarMark(x: .value("Dim", pt.label), y: .value("Val", pt.value)) }
                  }
                }
                """.trimIndent()
        }
        return TableauPlatformSurfaceDescriptor(
            platform = platform,
            uiFramework = platform.uiFramework,
            declarativeRootSpec = specCode,
            liveEndpoint = platform.rendererEndpoint,
            parityHash = parityHash,
        )
    }

    fun exportWorkbookJson(
        platform: TableauClientPlatform = TableauClientPlatform.WEB,
        query: TableauQueryRequest = TableauQueryRequest(),
    ): String {
        val wb = buildWorkbook(platform, query)
        return workbookToJsonObject(wb).toString()
    }

    fun exportClientBundleJson(
        platform: TableauClientPlatform = TableauClientPlatform.IOS,
        query: TableauQueryRequest = TableauQueryRequest(),
    ): String {
        val wb = buildWorkbook(platform, query)
        val iosDesc = wb.allPlatformDescriptors.first { it.platform == TableauClientPlatform.IOS }
        return buildJsonObject {
            put("workbookId", wb.workbookId)
            put("schemaVersion", wb.schemaVersion)
            put("parityHash", wb.surfaceDescriptor.parityHash)
            put("swiftUiViewManifest", iosDesc.declarativeRootSpec)
            put("platforms", buildJsonArray {
                wb.allPlatformDescriptors.forEach { d ->
                    add(buildJsonObject {
                        put("platform", d.platform.id)
                        put("displayName", d.platform.displayName)
                        put("uiFramework", d.uiFramework)
                        put("liveEndpoint", d.liveEndpoint)
                        put("parityHash", d.parityHash)
                        put("declarativeRootSpec", d.declarativeRootSpec)
                    })
                }
            })
            put("workbook", workbookToJsonObject(wb))
        }.toString()
    }

    private fun workbookToJsonObject(wb: TableauWorkbookSpec): JsonObject = buildJsonObject {
        put("workbookId", wb.workbookId)
        put("title", wb.title)
        put("schemaVersion", wb.schemaVersion)
        put("targetPlatform", wb.targetPlatform.id)
        put("epoch", wb.epoch)
        put("timestampIso", wb.timestampIso)
        put("availableDataSources", buildJsonArray { wb.availableDataSources.forEach { add(JsonPrimitive(it)) } })
        put("activeQuery", buildJsonObject {
            put("dataSource", wb.activeQuery.dataSource)
            put("markType", wb.activeQuery.markType.id)
            put("aggregation", wb.activeQuery.aggregation.id)
            put("colorDimension", wb.activeQuery.colorDimension)
            put("searchFilter", wb.activeQuery.searchFilter)
            put("crossFilterKey", wb.activeQuery.crossFilterKey ?: "")
        })
        put("kpis", buildJsonArray {
            wb.kpis.forEach { k ->
                add(buildJsonObject {
                    put("id", k.id)
                    put("label", k.label)
                    put("value", k.value)
                    put("delta", k.delta)
                    put("tone", k.tone)
                })
            }
        })
        put("activeSheet", sheetToJsonObject(wb.activeSheet))
        put("sheets", buildJsonArray { wb.sheets.forEach { add(sheetToJsonObject(it)) } })
        put("surfaceDescriptor", descriptorToJsonObject(wb.surfaceDescriptor))
        put("allPlatformDescriptors", buildJsonArray {
            wb.allPlatformDescriptors.forEach { add(descriptorToJsonObject(it)) }
        })
    }

    private fun sheetToJsonObject(sheet: TableauSheetSpec): JsonObject = buildJsonObject {
        put("id", sheet.id)
        put("title", sheet.title)
        put("dataSource", sheet.dataSource)
        put("markType", sheet.markType.id)
        put("xDimension", sheet.xDimension)
        put("yMeasure", sheet.yMeasure)
        put("aggregation", sheet.aggregation.id)
        put("points", buildJsonArray {
            sheet.points.forEach { pt ->
                add(buildJsonObject {
                    put("key", pt.key)
                    put("label", pt.label)
                    put("value", pt.value)
                    put("count", pt.count)
                    put("colorCategory", pt.colorCategory)
                    put("detail", pt.detail)
                })
            }
        })
    }

    private fun descriptorToJsonObject(desc: TableauPlatformSurfaceDescriptor): JsonObject = buildJsonObject {
        put("platform", desc.platform.id)
        put("displayName", desc.platform.displayName)
        put("uiFramework", desc.uiFramework)
        put("liveEndpoint", desc.liveEndpoint)
        put("parityHash", desc.parityHash)
        put("declarativeRootSpec", desc.declarativeRootSpec)
    }

    /**
     * Zero-CDN, self-contained HTML5 + ES5 + inline SVG Tableau Unified BI Web Application
     * served at `GET /tableau`, dispatching live VizQL queries via `POST /api/v1/dispatch`.
     */
    fun renderTableauWebHtml(workbook: TableauWorkbookSpec): String {
        val embeddedJson = workbookToJsonObject(workbook).toString()
        val kpiHtml = workbook.kpis.joinToString("") { k ->
            "<div class=\"kpi-card\"><div class=\"kpi-lbl\">${AegisTvWallboardRenderer.escapeHtml(k.label)}</div>" +
                "<div class=\"kpi-val\">${AegisTvWallboardRenderer.escapeHtml(k.value)}</div>" +
                "<div class=\"kpi-delta\">${AegisTvWallboardRenderer.escapeHtml(k.delta)}</div></div>"
        }
        val maxVal = workbook.activeSheet.points.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
        val initialSvgBars = buildString {
            val pts = workbook.activeSheet.points
            val width = 760
            val barH = 26
            val gap = 10
            val height = (pts.size * (barH + gap) + 24).coerceAtLeast(120)
            append("<svg id=\"viz-svg\" viewBox=\"0 0 $width $height\" width=\"100%\" style=\"display:block;\">")
            pts.forEachIndexed { i, pt ->
                val y = 12 + i * (barH + gap)
                val w = ((pt.value / maxVal) * 460.0).toInt().coerceAtLeast(8)
                append("<text x=\"8\" y=\"${y + 18}\" fill=\"#3c4043\" font-size=\"12\" font-family=\"monospace\">${AegisTvWallboardRenderer.escapeHtml(pt.label)}</text>")
                append("<rect x=\"180\" y=\"$y\" width=\"$w\" height=\"$barH\" rx=\"4\" fill=\"#1a73e8\" onclick=\"window.__tableauCrossFilter('${AegisTvWallboardRenderer.escapeHtml(pt.key)}')\"></rect>")
                append("<text x=\"${188 + w}\" y=\"${y + 18}\" fill=\"#174ea6\" font-size=\"12\" font-family=\"monospace\">${pt.value}</text>")
            }
            append("</svg>")
        }
        return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>Tableau Unified BI · Web · Android · iOS</title>
<style>
  body { margin:0; font-family: Roboto, Arial, sans-serif; background:#f8f9fa; color:#202124; }
  .topbar { background:#ffffff; border-bottom:1px solid #dadce0; padding:12px 20px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; }
  .brand { font-size:18px; font-weight:600; color:#1a73e8; }
  .sub { font-size:12px; color:#5f6368; font-family:monospace; }
  .platform-bar { display:flex; gap:8px; }
  .chip { border:1px solid #dadce0; background:#ffffff; color:#3c4043; padding:8px 12px; border-radius:8px; cursor:pointer; font-size:12px; font-family:monospace; }
  .chip.active { border-color:#1a73e8; background:#e8f0fe; color:#174ea6; font-weight:600; }
  .wrap { max-width:1120px; margin:16px auto; padding:0 16px 40px 16px; }
  .kpis { display:grid; grid-template-columns:repeat(auto-fit,minmax(180px,1fr)); gap:12px; margin-bottom:16px; }
  .kpi-card { background:#ffffff; border:1px solid #dadce0; border-radius:10px; padding:12px; }
  .kpi-lbl { font-size:11px; color:#5f6368; font-family:monospace; }
  .kpi-val { font-size:22px; font-weight:600; color:#202124; margin:4px 0; }
  .kpi-delta { font-size:12px; color:#1e8e3e; font-family:monospace; }
  .panel { background:#ffffff; border:1px solid #dadce0; border-radius:10px; padding:14px; margin-bottom:14px; }
  .shelves { display:flex; flex-wrap:wrap; gap:10px; align-items:center; margin-bottom:12px; }
  select, input { border:1px solid #bdc1c6; border-radius:8px; padding:8px 10px; font-size:13px; background:#fff; }
  pre { background:#f1f3f4; border:1px solid #dadce0; border-radius:8px; padding:10px; overflow:auto; font-size:12px; }
</style>
</head>
<body>
<div class="topbar">
  <div>
    <div class="brand">Tableau · Single Unified Interface</div>
    <div class="sub" id="parity-line">Web · Android · iOS | parity=${workbook.surfaceDescriptor.parityHash} | epoch #${workbook.epoch}</div>
  </div>
  <div class="platform-bar">
    <button class="chip active" id="plat-web" onclick="window.__switchPlatform('web')">Web</button>
    <button class="chip" id="plat-android" onclick="window.__switchPlatform('android')">Android</button>
    <button class="chip" id="plat-ios" onclick="window.__switchPlatform('ios')">iOS</button>
  </div>
</div>
<div class="wrap">
  <div class="kpis" id="kpi-grid">$kpiHtml</div>
  <div class="panel">
    <div class="shelves">
      <select id="ds-select" onchange="window.__runVizQuery()">
        ${workbook.availableDataSources.joinToString("\n        ") { ds ->
            val esc = AegisTvWallboardRenderer.escapeHtml(ds)
            "<option value=\"$esc\">$esc</option>"
        }}
      </select>
      <select id="mark-select" onchange="window.__runVizQuery()">
        <option value="bar">Bar</option>
        <option value="trend_line">Trend Line</option>
        <option value="distribution_ring">Ring</option>
        <option value="crosstab">Crosstab</option>
      </select>
      <select id="agg-select" onchange="window.__runVizQuery()">
        <option value="sum">SUM</option>
        <option value="count">COUNT</option>
        <option value="avg">AVG</option>
      </select>
      <input id="filter-input" type="text" placeholder="Filter dimension..." onkeyup="window.__runVizQuery()">
      <button class="chip" onclick="window.__tableauCrossFilter('')">Clear Cross-Filter</button>
    </div>
    <div id="viz-container">$initialSvgBars</div>
  </div>
  <div class="panel">
    <div class="sub">Declarative Surface Descriptor (Synced across Web, Android, iOS)</div>
    <pre id="surface-spec">${AegisTvWallboardRenderer.escapeHtml(workbook.surfaceDescriptor.declarativeRootSpec)}</pre>
  </div>
</div>
<script>
(function() {
  var wb = $embeddedJson;
  var curPlatform = "web";
  var crossKey = "";
  function renderWorkbook(data) {
    wb = data;
    document.getElementById("parity-line").textContent =
      "Web · Android · iOS | parity=" + data.surfaceDescriptor.parityHash + " | epoch #" + data.epoch + " | active=" + data.targetPlatform;
    document.getElementById("surface-spec").textContent = data.surfaceDescriptor.declarativeRootSpec;
    var pts = (data.activeSheet && data.activeSheet.points) ? data.activeSheet.points : [];
    var maxV = 1;
    for (var i = 0; i < pts.length; i++) { if (pts[i].value > maxV) maxV = pts[i].value; }
    var h = Math.max(120, pts.length * 36 + 24);
    var svg = '<svg id="viz-svg" viewBox="0 0 760 ' + h + '" width="100%" style="display:block;">';
    for (var j = 0; j < pts.length; j++) {
      var pt = pts[j];
      var y = 12 + j * 36;
      var w = Math.max(8, Math.round((pt.value / maxV) * 460));
      svg += '<text x="8" y="' + (y + 18) + '" fill="#3c4043" font-size="12" font-family="monospace">' + pt.label + '</text>';
      svg += '<rect x="180" y="' + y + '" width="' + w + '" height="26" rx="4" fill="#1a73e8" onclick="window.__tableauCrossFilter(\'' + pt.key + '\')"></rect>';
      svg += '<text x="' + (188 + w) + '" y="' + (y + 18) + '" fill="#174ea6" font-size="12" font-family="monospace">' + pt.value + '</text>';
    }
    svg += '</svg>';
    document.getElementById("viz-container").innerHTML = svg;
  }
  window.__switchPlatform = function(p) {
    curPlatform = p;
    var ids = ["web", "android", "ios"];
    for (var i = 0; i < ids.length; i++) {
      var el = document.getElementById("plat-" + ids[i]);
      if (el) el.className = (ids[i] === p) ? "chip active" : "chip";
    }
    window.__runVizQuery();
  };
  window.__tableauCrossFilter = function(key) {
    crossKey = (crossKey === key) ? "" : key;
    window.__runVizQuery();
  };
  window.__runVizQuery = function() {
    var xhr = new XMLHttpRequest();
    xhr.open("POST", "/api/v1/dispatch", true);
    xhr.setRequestHeader("Content-Type", "application/json");
    xhr.onreadystatechange = function() {
      if (xhr.readyState === 4 && xhr.status === 200) {
        try {
          var res = JSON.parse(xhr.responseText);
          if (res && res.data && res.data.workbookId) renderWorkbook(res.data);
        } catch (e) {}
      }
    };
    xhr.send(JSON.stringify({
      module: "tableau",
      selector: "query_viz",
      source: "tableau-web-spa",
      params: {
        platform: curPlatform,
        dataSource: document.getElementById("ds-select").value,
        markType: document.getElementById("mark-select").value,
        aggregation: document.getElementById("agg-select").value,
        searchFilter: document.getElementById("filter-input").value,
        crossFilterKey: crossKey
      }
    }));
  };
})();
</script>
</body>
</html>"""
    }
}
