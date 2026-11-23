package com.example.aegis.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.aegis.kernel.AegisObjectNode
import com.example.aegis.kernel.MetaLevel
import com.example.aegis.viewmodel.OntologyLayoutMode
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Interactive Ontology Hierarchy Graph supporting Tree layout (stratified from sys:Nil) and
 * Force-Directed spring layout with node dragging, pan/zoom, toolbar controls, ancestor-preserving
 * M3/M2/M1 filters, s_parent chain highlighting back to sys:Nil, tooltips, and clickable ancestor breadcrumbs.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AegisOntologyGraph(
    allObjects: List<AegisObjectNode>,
    selectedCurie: String,
    parentChain: List<AegisObjectNode>,
    layoutMode: OntologyLayoutMode,
    activeMetaFilters: Set<MetaLevel>,
    onSelectNode: (String) -> Unit,
    onChangeLayoutMode: (OntologyLayoutMode) -> Unit,
    onToggleMetaFilter: (MetaLevel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAegisPalette.current
    val textMeasurer = rememberTextMeasurer()

    // Compute ancestor-preserving visible node set across M3/M2/M1 (excluding M0 runtime clutter unless selected)
    val idToNode = remember(allObjects) { allObjects.associateBy { it.id } }
    val visibleNodes = remember(allObjects, activeMetaFilters, selectedCurie) {
        val coreHierarchy = allObjects.filter { it.metaLevel != MetaLevel.M0 }
        val directlyMatched = coreHierarchy.filter { it.metaLevel in activeMetaFilters }
        val keepIds = linkedSetOf<String>()
        for (node in directlyMatched) {
            var cur: AegisObjectNode? = node
            var guard = 0
            while (cur != null && guard < 20) {
                keepIds.add(cur.id)
                if (cur.id == "O00_Nil") break
                cur = idToNode[cur.parentId]
                guard++
            }
        }
        // Always retain selected node's ancestor chain
        val selected = allObjects.firstOrNull { it.curie == selectedCurie }
        if (selected != null) {
            var cur: AegisObjectNode? = selected
            var guard = 0
            while (cur != null && guard < 20) {
                keepIds.add(cur.id)
                if (cur.id == "O00_Nil") break
                cur = idToNode[cur.parentId]
                guard++
            }
        }
        allObjects.filter { it.id in keepIds }
    }

    val chainIds = remember(parentChain) { parentChain.map { it.id }.toSet() }
    val selectedNode = remember(allObjects, selectedCurie) {
        allObjects.firstOrNull { it.curie == selectedCurie } ?: allObjects.firstOrNull()
    }

    // Pan, zoom, hover, and interactive node positions
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var draggedNodeId by remember { mutableStateOf<String?>(null) }
    var hoveredNodeId by remember { mutableStateOf<String?>(null) }
    val nodePositions = remember { mutableStateMapOf<String, Offset>() }

    // Compute deterministic stratified tree positions from sys:Nil
    val treePositions = remember(visibleNodes) {
        val depthMap = mutableMapOf<String, Int>()
        fun depthOf(id: String): Int {
            depthMap[id]?.let { return it }
            if (id == "O00_Nil") {
                depthMap[id] = 0
                return 0
            }
            val pId = idToNode[id]?.parentId ?: "O00_Nil"
            val d = if (pId == id) 0 else (depthOf(pId) + 1).coerceAtMost(8)
            depthMap[id] = d
            return d
        }
        visibleNodes.forEach { depthOf(it.id) }
        val byDepth = visibleNodes.groupBy { depthMap[it.id] ?: 0 }
        val result = mutableMapOf<String, Offset>()
        val rowHeight = 96f
        val colSpacing = 175f
        for ((depth, rowNodes) in byDepth.toSortedMap()) {
            val totalW = (rowNodes.size - 1) * colSpacing
            rowNodes.sortedBy { it.curie }.forEachIndexed { idx, node ->
                val x = 420f - totalW / 2f + idx * colSpacing
                val y = 56f + depth * rowHeight
                result[node.id] = Offset(x, y)
            }
        }
        result
    }

    // Seed / update positions when switching layout or node set
    LaunchedEffect(visibleNodes, layoutMode) {
        if (layoutMode == OntologyLayoutMode.TREE) {
            nodePositions.clear()
            nodePositions.putAll(treePositions)
        } else {
            // Initialise from tree positions then run force-directed spring-repulsion relaxation
            visibleNodes.forEach { n ->
                if (n.id !in nodePositions) {
                    nodePositions[n.id] = treePositions[n.id] ?: Offset(420f, 220f)
                }
            }
            repeat(28) {
                val ids = visibleNodes.map { it.id }
                val disp = ids.associateWith { Offset.Zero }.toMutableMap()
                // Repulsion between all visible node pairs
                for (i in ids.indices) {
                    for (j in i + 1 until ids.size) {
                        val a = ids[i]
                        val b = ids[j]
                        val pa = nodePositions[a] ?: continue
                        val pb = nodePositions[b] ?: continue
                        val dx = pa.x - pb.x
                        val dy = pa.y - pb.y
                        val dist = max(24f, hypot(dx, dy))
                        val force = 6200f / (dist * dist)
                        val fx = (dx / dist) * force
                        val fy = (dy / dist) * force
                        disp[a] = disp.getValue(a) + Offset(fx, fy)
                        disp[b] = disp.getValue(b) - Offset(fx, fy)
                    }
                }
                // Spring attraction along s_parent edges
                for (n in visibleNodes) {
                    if (n.id == "O00_Nil" || n.parentId == n.id) continue
                    val pChild = nodePositions[n.id] ?: continue
                    val pParent = nodePositions[n.parentId] ?: continue
                    val dx = pParent.x - pChild.x
                    val dy = pParent.y - pChild.y
                    val dist = max(1f, hypot(dx, dy))
                    val targetLen = 120f
                    val spring = (dist - targetLen) * 0.045f
                    val fx = (dx / dist) * spring
                    val fy = (dy / dist) * spring
                    disp[n.id] = disp.getValue(n.id) + Offset(fx, fy)
                    if (n.parentId in disp) {
                        disp[n.parentId] = disp.getValue(n.parentId) - Offset(fx * 0.35f, fy * 0.35f)
                    }
                }
                // Apply damped displacement (keep sys:Nil anchored near top-centre)
                for (id in ids) {
                    if (id == draggedNodeId) continue
                    if (id == "O00_Nil") {
                        nodePositions[id] = Offset(420f, 64f)
                        continue
                    }
                    val cur = nodePositions[id] ?: continue
                    val d = disp.getValue(id)
                    nodePositions[id] = Offset(
                        x = (cur.x + d.x.coerceIn(-18f, 18f)).coerceIn(80f, 1080f),
                        y = (cur.y + d.y.coerceIn(-18f, 18f)).coerceIn(60f, 680f),
                    )
                }
                delay(16L)
            }
        }
    }

    AegisHairlinePanel(
        modifier = modifier,
        header = "ontology hierarchy graph (s_parent -> sys:Nil)",
        headerRight = "${visibleNodes.size} nodes · ${layoutMode.label} · ${(zoom * 100).toInt()}%",
    ) {
        // Toolbar: layout mode + ancestor-preserving M3/M2/M1 filters + zoom controls
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OntologyLayoutMode.entries.forEach { mode ->
                AegisSelectableTab(
                    label = mode.label,
                    selected = layoutMode == mode,
                    onClick = { onChangeLayoutMode(mode) },
                    testTag = "ontology_mode_${mode.name.lowercase()}",
                )
            }
            listOf(MetaLevel.M3, MetaLevel.M2, MetaLevel.M1).forEach { level ->
                val enabled = level in activeMetaFilters
                AegisSelectableTab(
                    label = "${level.code} ${if (enabled) "✓" else "○"}",
                    selected = enabled,
                    onClick = { onToggleMetaFilter(level) },
                    testTag = "ontology_filter_${level.code.lowercase()}",
                )
            }
            AegisActionButton(
                label = "zoom +",
                onClick = { zoom = min(2.4f, zoom + 0.2f) },
                testTag = "ontology_zoom_in",
            )
            AegisActionButton(
                label = "zoom −",
                onClick = { zoom = max(0.45f, zoom - 0.2f) },
                testTag = "ontology_zoom_out",
            )
            AegisActionButton(
                label = "fit view",
                onClick = {
                    zoom = 0.78f
                    pan = Offset(24f, 12f)
                },
                testTag = "ontology_fit_view",
            )
            AegisActionButton(
                label = "reset",
                onClick = {
                    zoom = 1f
                    pan = Offset.Zero
                },
                testTag = "ontology_zoom_reset",
            )
        }

        // Clickable ancestor breadcrumb bar (sys:Nil -> ... -> selected)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .background(palette.surfaceSubtle, AegisCardShape)
                .border(1.dp, palette.hairline, AegisCardShape)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "s_parent chain:",
                style = AegisMonoSmallStyle,
                color = palette.inkMuted,
            )
            val orderedAncestors = parentChain.reversed()
            orderedAncestors.forEachIndexed { idx, anc ->
                val isSelected = anc.curie == selectedCurie
                Text(
                    text = anc.curie,
                    style = AegisMonoSmallStyle,
                    color = if (isSelected) palette.accent else palette.inkPrimary,
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (isSelected) palette.accent else palette.hairlineStrong,
                            AegisCardShape,
                        )
                        .background(if (isSelected) palette.accentSubtle else palette.surface, AegisCardShape)
                        .clickable { onSelectNode(anc.curie) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("breadcrumb_${anc.id}"),
                )
                if (idx < orderedAncestors.lastIndex) {
                    Text(
                        text = "→",
                        style = AegisMonoSmallStyle,
                        color = palette.inkMuted,
                    )
                }
            }
        }

        // Interactive Graph Canvas (pan/zoom, tap-to-select, force-mode node drag)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(palette.canvasBg, AegisCardShape)
                .border(1.dp, palette.hairline, AegisCardShape)
                .testTag("ontology_graph_canvas"),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(visibleNodes, zoom, pan) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                when (event.type) {
                                    PointerEventType.Move, PointerEventType.Enter -> {
                                        val pos = event.changes.firstOrNull()?.position
                                        if (pos != null) {
                                            val world = (pos - pan) / zoom
                                            val nearest = visibleNodes.minByOrNull { n ->
                                                val np = nodePositions[n.id] ?: Offset.Zero
                                                hypot(np.x - world.x, np.y - world.y)
                                            }
                                            hoveredNodeId = nearest?.takeIf { n ->
                                                val np = nodePositions[n.id] ?: Offset.Zero
                                                hypot(np.x - world.x, np.y - world.y) <= 68f
                                            }?.id
                                        }
                                    }
                                    PointerEventType.Exit -> hoveredNodeId = null
                                    else -> Unit
                                }
                            }
                        }
                    }
                    .pointerInput(visibleNodes, zoom, pan) {
                        detectTapGestures { tapOffset ->
                            val worldTap = (tapOffset - pan) / zoom
                            val hit = visibleNodes.minByOrNull { n ->
                                val pos = nodePositions[n.id] ?: Offset.Zero
                                hypot(pos.x - worldTap.x, pos.y - worldTap.y)
                            }
                            if (hit != null) {
                                val pos = nodePositions[hit.id] ?: Offset.Zero
                                if (hypot(pos.x - worldTap.x, pos.y - worldTap.y) <= 68f) {
                                    onSelectNode(hit.curie)
                                }
                            }
                        }
                    }
                    .pointerInput(layoutMode, visibleNodes, zoom, pan) {
                        if (layoutMode == OntologyLayoutMode.FORCE) {
                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    val world = (startOffset - pan) / zoom
                                    val nearest = visibleNodes.minByOrNull { n ->
                                        val p = nodePositions[n.id] ?: Offset.Zero
                                        hypot(p.x - world.x, p.y - world.y)
                                    }
                                    draggedNodeId = if (nearest != null) {
                                        val p = nodePositions[nearest.id] ?: Offset.Zero
                                        if (hypot(p.x - world.x, p.y - world.y) <= 64f) nearest.id else null
                                    } else {
                                        null
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val targetId = draggedNodeId
                                    if (targetId != null) {
                                        val cur = nodePositions[targetId] ?: Offset.Zero
                                        nodePositions[targetId] = cur + (dragAmount / zoom)
                                    } else {
                                        pan += dragAmount
                                    }
                                },
                                onDragEnd = { draggedNodeId = null },
                                onDragCancel = { draggedNodeId = null },
                            )
                        } else {
                            detectTransformGestures { _, panChange, zoomChange, _ ->
                                zoom = (zoom * zoomChange).coerceIn(0.45f, 2.4f)
                                pan += panChange
                            }
                        }
                    },
            ) {
                // Draw subtle architectural drafting grid
                val gridStep = 48f * zoom
                if (gridStep >= 16f) {
                    var gx = pan.x % gridStep
                    while (gx < size.width) {
                        drawLine(
                            color = palette.hairline.copy(alpha = 0.45f),
                            start = Offset(gx, 0f),
                            end = Offset(gx, size.height),
                            strokeWidth = 1f,
                        )
                        gx += gridStep
                    }
                    var gy = pan.y % gridStep
                    while (gy < size.height) {
                        drawLine(
                            color = palette.hairline.copy(alpha = 0.45f),
                            start = Offset(0f, gy),
                            end = Offset(size.width, gy),
                            strokeWidth = 1f,
                        )
                        gy += gridStep
                    }
                }

                // 1. Draw s_parent edges (highlight active s_parent chain back to sys:Nil)
                for (node in visibleNodes) {
                    val childPos = nodePositions[node.id] ?: continue
                    val parentPos = nodePositions[node.parentId] ?: continue
                    val sc = childPos * zoom + pan
                    val sp = parentPos * zoom + pan
                    val onActiveChain = node.id in chainIds && node.parentId in chainIds

                    if (node.id == "O00_Nil") {
                        // Reflexive self-loop on sys:Nil
                        drawArc(
                            color = if (onActiveChain) palette.accent else palette.hairlineStrong,
                            startAngle = 180f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = Offset(sc.x - 28f * zoom, sc.y - 34f * zoom),
                            size = Size(32f * zoom, 32f * zoom),
                            style = Stroke(
                                width = if (onActiveChain) 2.5f else 1.2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
                            ),
                        )
                    } else {
                        val edgeColor = if (onActiveChain) palette.accent else palette.hairlineStrong
                        drawLine(
                            color = edgeColor,
                            start = sc,
                            end = sp,
                            strokeWidth = if (onActiveChain) 3.2f else 1.2f,
                        )
                        // Directional arrowhead along s_parent pointing toward parent -> sys:Nil
                        val angle = atan2(sp.y - sc.y, sp.x - sc.x)
                        val tip = Offset(
                            x = sp.x - cos(angle) * (24f * zoom),
                            y = sp.y - sin(angle) * (24f * zoom),
                        )
                        val arrowLen = 8f * zoom
                        val p1 = Offset(
                            x = tip.x - arrowLen * cos(angle - 0.45f),
                            y = tip.y - arrowLen * sin(angle - 0.45f),
                        )
                        val p2 = Offset(
                            x = tip.x - arrowLen * cos(angle + 0.45f),
                            y = tip.y - arrowLen * sin(angle + 0.45f),
                        )
                        val arrowPath = Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo(p1.x, p1.y)
                            lineTo(p2.x, p2.y)
                            close()
                        }
                        drawPath(arrowPath, color = edgeColor)
                    }
                }

                // 2. Draw ontology node boxes
                for (node in visibleNodes) {
                    val pos = nodePositions[node.id] ?: continue
                    val screenPos = pos * zoom + pan
                    val isSelected = node.curie == selectedCurie
                    val isHovered = node.id == hoveredNodeId
                    val isOnChain = node.id in chainIds
                    val levelColor = when (node.metaLevel) {
                        MetaLevel.M3 -> palette.m3Color
                        MetaLevel.M2 -> palette.m2Color
                        MetaLevel.M1 -> palette.m1Color
                        MetaLevel.M0 -> palette.m0Color
                    }

                    val boxW = 136f * zoom
                    val boxH = 38f * zoom
                    val topLeft = Offset(screenPos.x - boxW / 2f, screenPos.y - boxH / 2f)

                    drawRoundRect(
                        color = when {
                            isSelected || isHovered -> palette.accentSubtle
                            isOnChain -> palette.surface
                            else -> palette.surface
                        },
                        topLeft = topLeft,
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(4f * zoom, 4f * zoom),
                    )
                    drawRoundRect(
                        color = when {
                            isSelected || isHovered -> palette.accent
                            isOnChain -> levelColor
                            else -> palette.hairlineStrong
                        },
                        topLeft = topLeft,
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(4f * zoom, 4f * zoom),
                        style = Stroke(width = if (isSelected || isHovered || isOnChain) 2.4f else 1.1f),
                    )
                    // Left level indicator stripe
                    drawRect(
                        color = levelColor,
                        topLeft = Offset(topLeft.x + 1f, topLeft.y + 1f),
                        size = Size(4f * zoom, boxH - 2f),
                    )

                    val shortLabel = "${node.metaLevel.code} · ${node.curie}"
                    val measured = textMeasurer.measure(
                        text = shortLabel,
                        style = AegisMonoSmallStyle.copy(
                            color = if (isSelected) palette.accent else palette.inkPrimary,
                        ),
                    )
                    if (measured.size.width <= boxW - 10f) {
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(
                                topLeft.x + 9f * zoom,
                                topLeft.y + (boxH - measured.size.height) / 2f,
                            ),
                        )
                    } else {
                        val compact = node.curie.substringAfter(":")
                        val mCompact = textMeasurer.measure(
                            text = compact,
                            style = AegisMonoSmallStyle.copy(
                                color = if (isSelected) palette.accent else palette.inkPrimary,
                            ),
                        )
                        drawText(
                            textLayoutResult = mCompact,
                            topLeft = Offset(
                                topLeft.x + 8f * zoom,
                                topLeft.y + (boxH - mCompact.size.height) / 2f,
                            ),
                        )
                    }
                }
            }

            // Legend overlay top-right
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .background(palette.surface.copy(alpha = 0.92f), AegisCardShape)
                    .border(1.dp, palette.hairline, AegisCardShape)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("M3", style = AegisMonoSmallStyle, color = palette.m3Color)
                Text("M2", style = AegisMonoSmallStyle, color = palette.m2Color)
                Text("M1", style = AegisMonoSmallStyle, color = palette.m1Color)
                Text(
                    text = if (layoutMode == OntologyLayoutMode.FORCE) "drag nodes" else "pinch/pan",
                    style = AegisMonoSmallStyle,
                    color = palette.inkMuted,
                )
            }
        }

        // Hover / focused node inspector tooltip
        val inspectedNode = hoveredNodeId?.let { idToNode[it] } ?: selectedNode
        if (inspectedNode != null) {
            HorizontalDivider(thickness = 1.dp, color = palette.hairline)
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
                        text = "${if (hoveredNodeId != null) "hovered" else "focused"} node · ${inspectedNode.curie}",
                        style = AegisMonoStyle,
                        color = palette.accent,
                    )
                    AegisInlineMarker(
                        text = "${inspectedNode.metaLevel.code} · ${inspectedNode.layer} · ${inspectedNode.temporal}",
                        accent = palette.accent,
                    )
                }
                Text(
                    text = inspectedNode.iso42010View.ifBlank { inspectedNode.label },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
                Text(
                    text = "id=${inspectedNode.id} | s_parent=${inspectedNode.parentId} | vt=${inspectedNode.vtId} | s_ns=${inspectedNode.nsId}",
                    style = AegisMonoSmallStyle,
                    color = palette.inkMuted,
                )
            }
        }
    }
}
