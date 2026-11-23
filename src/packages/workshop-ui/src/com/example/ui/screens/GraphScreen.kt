package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.runtime.EdgeType
import com.example.runtime.GraphNode
import com.example.runtime.GraphSnapshot
import com.example.runtime.NodeKind
import com.example.ui.InspectorTargetDetails
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PanelBg
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.ParentViolet
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.SlotEmeraldDark
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.SurfaceBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan
import com.example.ui.theme.VTableCyanDark
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val NODE_W = 290f
private const val NODE_H = 112f

@Composable
fun GraphScreen(
    snapshot: GraphSnapshot,
    selectedId: Int?,
    selectedDetails: InspectorTargetDetails?,
    onSelectNode: (Int) -> Unit,
    onInspectNode: (Int) -> Unit,
    onRunDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nodePositions = remember { mutableStateMapOf<Int, Offset>() }
    var panOffset by remember { mutableStateOf(Offset(60f, 110f)) }
    var zoom by remember { mutableFloatStateOf(0.95f) }
    var draggedNodeId by remember { mutableStateOf<Int?>(null) }

    fun ensureDefaultLayout(forceReset: Boolean = false) {
        if (forceReset) {
            nodePositions.clear()
            panOffset = Offset(60f, 110f)
            zoom = 0.95f
        }
        val vtables = snapshot.nodes.filter { it.kind == NodeKind.VTABLE }
        val objects = snapshot.nodes.filter { it.kind == NodeKind.OBJECT }

        vtables.forEachIndexed { idx, node ->
            if (!nodePositions.containsKey(node.id)) {
                val col = idx % 2
                val row = idx / 2
                nodePositions[node.id] = Offset(
                    x = 200f + col * 370f,
                    y = 140f + row * 210f,
                )
            }
        }
        val vtRows = (vtables.size + 1) / 2
        val objStartY = 180f + vtRows * 210f
        objects.forEachIndexed { idx, node ->
            if (!nodePositions.containsKey(node.id)) {
                val col = idx % 2
                val row = idx / 2
                nodePositions[node.id] = Offset(
                    x = 200f + col * 370f,
                    y = objStartY + row * 190f,
                )
            }
        }
        // Prune removed nodes
        val liveIds = snapshot.nodes.map { it.id }.toSet()
        nodePositions.keys.toList().forEach { id ->
            if (id !in liveIds) nodePositions.remove(id)
        }
    }

    LaunchedEffect(snapshot.nodes.map { it.id }) {
        ensureDefaultLayout(forceReset = false)
    }

    val textMeasurer = rememberTextMeasurer()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CanvasBg),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("object_graph_canvas")
                .pointerInput(snapshot.nodes) {
                    detectTapGestures { tap ->
                        val worldTap = (tap - panOffset) / zoom
                        val hit = snapshot.nodes.lastOrNull { node ->
                            val pos = nodePositions[node.id] ?: return@lastOrNull false
                            worldTap.x in (pos.x - NODE_W / 2f)..(pos.x + NODE_W / 2f) &&
                                worldTap.y in (pos.y - NODE_H / 2f)..(pos.y + NODE_H / 2f)
                        }
                        if (hit != null) {
                            onSelectNode(hit.id)
                        }
                    }
                }
                .pointerInput(snapshot.nodes) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val world = (start - panOffset) / zoom
                            val hit = snapshot.nodes.lastOrNull { node ->
                                val pos = nodePositions[node.id] ?: return@lastOrNull false
                                world.x in (pos.x - NODE_W / 2f)..(pos.x + NODE_W / 2f) &&
                                    world.y in (pos.y - NODE_H / 2f)..(pos.y + NODE_H / 2f)
                            }
                            draggedNodeId = hit?.id
                            if (hit != null) onSelectNode(hit.id)
                        },
                        onDragEnd = { draggedNodeId = null },
                        onDragCancel = { draggedNodeId = null },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val activeId = draggedNodeId
                            if (activeId != null) {
                                val current = nodePositions[activeId] ?: Offset.Zero
                                nodePositions[activeId] = current + (dragAmount / zoom)
                            } else {
                                panOffset += dragAmount
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        if (draggedNodeId == null) {
                            zoom = (zoom * gestureZoom).coerceIn(0.45f, 2.2f)
                            panOffset += pan
                        }
                    }
                },
        ) {
            // Subtle architectural blueprint grid
            drawGrid(panOffset, zoom)

            // Draw edges
            for (edge in snapshot.edges) {
                val fromPos = nodePositions[edge.from] ?: continue
                val toPos = nodePositions[edge.to] ?: continue
                val pFrom = fromPos * zoom + panOffset
                val pTo = toPos * zoom + panOffset

                val edgeColor = when (edge.type) {
                    EdgeType.VTABLE -> VTableCyan
                    EdgeType.PARENT -> ParentViolet
                    EdgeType.SLOT -> SlotEmerald
                }

                if (edge.from == edge.to) {
                    drawSelfLoop(pFrom, zoom, edgeColor)
                } else {
                    drawGraphEdge(
                        from = pFrom,
                        to = pTo,
                        zoom = zoom,
                        type = edge.type,
                        color = edgeColor,
                        label = edge.label,
                        textMeasurer = textMeasurer,
                    )
                }
            }

            // Draw nodes
            for (node in snapshot.nodes) {
                val worldPos = nodePositions[node.id] ?: continue
                val screenPos = worldPos * zoom + panOffset
                drawGraphNode(
                    node = node,
                    center = screenPos,
                    zoom = zoom,
                    selected = node.id == selectedId,
                    textMeasurer = textMeasurer,
                )
            }
        }

        // Top floating graph controls
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = SurfaceBg.copy(alpha = 0.92f),
                shape = RoundedCornerShape(999.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSlate),
            ) {
                Text(
                    text = "${snapshot.nodes.size} nodes · ${snapshot.edges.size} edges",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onRunDemo,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = VTableCyanDark,
                        contentColor = TextPrimary,
                    ),
                    modifier = Modifier.testTag("run_demo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Run Point3D", style = MaterialTheme.typography.labelLarge)
                }

                Surface(
                    color = PanelBg.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSlate),
                ) {
                    IconButton(
                        onClick = { ensureDefaultLayout(forceReset = true) },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("reset_layout_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CenterFocusWeak,
                            contentDescription = stringResource(R.string.cd_reset_layout),
                            tint = TextPrimary,
                        )
                    }
                }
            }
        }

        // Bottom quick summary card for selected node
        AnimatedVisibility(
            visible = selectedDetails != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp),
        ) {
            selectedDetails?.let { details ->
                Surface(
                    color = PanelBg.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (details.isVTable) VTableCyan.copy(alpha = 0.6f) else SlotEmerald.copy(alpha = 0.6f),
                    ),
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${details.label} #${details.id}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (details.isVTable) VTableCyanDark else SlotEmeraldDark)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = if (details.isVTable) "VTable" else "Instance",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            val chainText = if (details.delegationChain.isEmpty()) "root (null)"
                            else details.delegationChain.joinToString(" -> ")
                            Text(
                                text = "META.VTABLE: ${details.vtableLabel}#${details.vtableId ?: "?"} · $chainText",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onInspectNode(details.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VTableCyanDark,
                                contentColor = TextPrimary,
                            ),
                            modifier = Modifier.testTag("inspect_selected_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Inspect")
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawGrid(panOffset: Offset, zoom: Float) {
    val step = (60f * zoom).coerceAtLeast(18f)
    val startX = ((panOffset.x % step) + step) % step
    val startY = ((panOffset.y % step) + step) % step
    val gridColor = Color(0xFF152036)

    var x = startX
    while (x < size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = startY
    while (y < size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}

private fun DrawScope.drawSelfLoop(
    center: Offset,
    zoom: Float,
    color: Color,
) {
    val w = NODE_W * zoom
    val h = NODE_H * zoom
    val startX = center.x + w * 0.16f
    val topY = center.y - h * 0.5f
    val endX = center.x + w * 0.42f
    val loopHeight = 82f * zoom

    val path = Path().apply {
        moveTo(startX, topY)
        cubicTo(
            startX - 18f * zoom,
            topY - loopHeight,
            endX + 26f * zoom,
            topY - loopHeight,
            endX,
            topY - 4f * zoom,
        )
    }
    drawPath(path, color = color, style = Stroke(width = 3.2f * zoom))
    drawArrowHead(
        tip = Offset(endX, topY - 2f * zoom),
        angle = (Math.PI / 2.2).toFloat(),
        color = color,
        size = 13f * zoom,
    )
}

private fun DrawScope.drawGraphEdge(
    from: Offset,
    to: Offset,
    zoom: Float,
    type: EdgeType,
    color: Color,
    label: String?,
    textMeasurer: TextMeasurer,
) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val dist = hypot(dx, dy).coerceAtLeast(1f)
    val ux = dx / dist
    val uy = dy / dist

    val w = NODE_W * zoom
    val h = NODE_H * zoom

    val perpOffset = when (type) {
        EdgeType.PARENT -> 11f * zoom
        EdgeType.VTABLE -> -11f * zoom
        EdgeType.SLOT -> 0f
    }
    val perpX = -uy * perpOffset
    val perpY = ux * perpOffset

    val start = Offset(
        from.x + ux * (w * 0.36f) + perpX,
        from.y + uy * (h * 0.48f) + perpY,
    )
    val end = Offset(
        to.x - ux * (w * 0.44f) + perpX,
        to.y - uy * (h * 0.52f) + perpY,
    )

    val pathEffect = if (type == EdgeType.PARENT) {
        PathEffect.dashPathEffect(floatArrayOf(12f * zoom, 8f * zoom))
    } else null

    drawLine(
        color = color,
        start = start,
        end = end,
        strokeWidth = 3f * zoom,
        pathEffect = pathEffect,
    )

    val angle = atan2(end.y - start.y, end.x - start.x)
    drawArrowHead(tip = end, angle = angle, color = color, size = 13f * zoom)

    if (!label.isNullOrBlank()) {
        val mid = Offset((start.x + end.x) / 2f, (start.y + end.y) / 2f)
        val measured = textMeasurer.measure(
            text = label,
            style = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = (11f * zoom).coerceIn(8f, 15f).sp,
                color = SlotEmerald,
            ),
        )
        drawRoundRect(
            color = CanvasBg.copy(alpha = 0.88f),
            topLeft = Offset(mid.x - measured.size.width / 2f - 6f, mid.y - measured.size.height / 2f - 2f),
            size = Size(measured.size.width + 12f, measured.size.height + 4f),
            cornerRadius = CornerRadius(6f, 6f),
        )
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(mid.x - measured.size.width / 2f, mid.y - measured.size.height / 2f),
        )
    }
}

private fun DrawScope.drawArrowHead(
    tip: Offset,
    angle: Float,
    color: Color,
    size: Float,
) {
    val spread = 0.45f
    val p1 = Offset(
        tip.x - size * cos(angle - spread),
        tip.y - size * sin(angle - spread),
    )
    val p2 = Offset(
        tip.x - size * cos(angle + spread),
        tip.y - size * sin(angle + spread),
    )
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawGraphNode(
    node: GraphNode,
    center: Offset,
    zoom: Float,
    selected: Boolean,
    textMeasurer: TextMeasurer,
) {
    val w = NODE_W * zoom
    val h = NODE_H * zoom
    val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)
    val corner = if (node.kind == NodeKind.VTABLE) 14f * zoom else 36f * zoom
    val borderColor = if (node.kind == NodeKind.VTABLE) VTableCyan else SlotEmerald
    val fillColor = if (selected) Color(0xFF1E3A5F) else PanelBg

    if (selected) {
        drawRoundRect(
            color = borderColor.copy(alpha = 0.22f),
            topLeft = Offset(topLeft.x - 6f * zoom, topLeft.y - 6f * zoom),
            size = Size(w + 12f * zoom, h + 12f * zoom),
            cornerRadius = CornerRadius(corner + 6f * zoom, corner + 6f * zoom),
        )
    }

    drawRoundRect(
        color = fillColor,
        topLeft = topLeft,
        size = Size(w, h),
        cornerRadius = CornerRadius(corner, corner),
    )
    drawRoundRect(
        color = borderColor,
        topLeft = topLeft,
        size = Size(w, h),
        cornerRadius = CornerRadius(corner, corner),
        style = Stroke(width = (if (selected) 4.5f else 2.4f) * zoom),
    )

    val titleResult = textMeasurer.measure(
        text = "${node.label} #${node.id}",
        style = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14.5f * zoom).coerceIn(9f, 20f).sp,
            color = TextPrimary,
        ),
        maxLines = 1,
    )
    drawText(
        textLayoutResult = titleResult,
        topLeft = Offset(
            center.x - titleResult.size.width / 2f,
            topLeft.y + h * 0.22f,
        ),
    )

    val subLabel = if (node.kind == NodeKind.VTABLE) {
        "vtable (${node.methods.size} methods)"
    } else {
        "instance (${node.slots.size} slots)"
    }
    val subResult = textMeasurer.measure(
        text = subLabel,
        style = TextStyle(
            fontFamily = InterFontFamily,
            fontSize = (11.5f * zoom).coerceIn(7f, 16f).sp,
            color = TextMuted,
        ),
        maxLines = 1,
    )
    drawText(
        textLayoutResult = subResult,
        topLeft = Offset(
            center.x - subResult.size.width / 2f,
            topLeft.y + h * 0.57f,
        ),
    )
}
