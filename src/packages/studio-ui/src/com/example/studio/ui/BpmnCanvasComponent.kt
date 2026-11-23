package com.example.studio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.bpmn.BpmnExecutionInstance
import com.example.studio.bpmn.BpmnFlowCondition
import com.example.studio.bpmn.BpmnNode
import com.example.studio.bpmn.BpmnNodeType
import com.example.studio.bpmn.BpmnWorkflowDefinition
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val NODE_TASK_HALF_W = 64f
private const val NODE_TASK_HALF_H = 28f
private const val NODE_EVENT_RADIUS = 22f
private const val NODE_GATEWAY_RADIUS = 26f

private fun hitTestNode(nodes: List<BpmnNode>, worldPt: Offset): BpmnNode? {
    for (node in nodes.asReversed()) {
        val hit = when (node.type) {
            BpmnNodeType.START_EVENT, BpmnNodeType.END_EVENT ->
                hypot(worldPt.x - node.x, worldPt.y - node.y) <= NODE_EVENT_RADIUS + 14f
            BpmnNodeType.EXCLUSIVE_GATEWAY, BpmnNodeType.PARALLEL_GATEWAY ->
                hypot(worldPt.x - node.x, worldPt.y - node.y) <= NODE_GATEWAY_RADIUS + 12f
            BpmnNodeType.SERVICE_TASK, BpmnNodeType.APPROVAL_TASK ->
                worldPt.x in (node.x - NODE_TASK_HALF_W - 8f)..(node.x + NODE_TASK_HALF_W + 8f) &&
                    worldPt.y in (node.y - NODE_TASK_HALF_H - 8f)..(node.y + NODE_TASK_HALF_H + 8f)
        }
        if (hit) return node
    }
    return null
}

private fun edgeAnchorOffset(node: BpmnNode, angleRad: Float): Offset {
    return when (node.type) {
        BpmnNodeType.START_EVENT, BpmnNodeType.END_EVENT ->
            Offset(node.x + cos(angleRad) * (NODE_EVENT_RADIUS + 2f), node.y + sin(angleRad) * (NODE_EVENT_RADIUS + 2f))
        BpmnNodeType.EXCLUSIVE_GATEWAY, BpmnNodeType.PARALLEL_GATEWAY ->
            Offset(node.x + cos(angleRad) * (NODE_GATEWAY_RADIUS + 2f), node.y + sin(angleRad) * (NODE_GATEWAY_RADIUS + 2f))
        BpmnNodeType.SERVICE_TASK, BpmnNodeType.APPROVAL_TASK -> {
            val dx = cos(angleRad)
            val dy = sin(angleRad)
            val tx = if (kotlin.math.abs(dx) > 0.001f) NODE_TASK_HALF_W / kotlin.math.abs(dx) else Float.MAX_VALUE
            val ty = if (kotlin.math.abs(dy) > 0.001f) NODE_TASK_HALF_H / kotlin.math.abs(dy) else Float.MAX_VALUE
            val t = minOf(tx, ty) + 2f
            Offset(node.x + dx * t, node.y + dy * t)
        }
    }
}

@Composable
fun BpmnDesignerCanvas(
    workflow: BpmnWorkflowDefinition,
    activeInstance: BpmnExecutionInstance?,
    selectedNodeId: String?,
    connectMode: Boolean,
    connectSourceId: String?,
    onNodeTapped: (String?) -> Unit,
    onNodeDragged: (String, Float, Float) -> Unit,
    onAutoLayout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    var scale by remember(workflow.id) { mutableFloatStateOf(0.86f) }
    var pan by remember(workflow.id) { mutableStateOf(Offset(12f, 22f)) }
    var draggingNodeId by remember { mutableStateOf<String?>(null) }

    val latestWorkflow by rememberUpdatedState(workflow)
    val latestScale by rememberUpdatedState(scale)
    val latestPan by rememberUpdatedState(pan)
    val latestOnNodeTapped by rememberUpdatedState(onNodeTapped)
    val latestOnNodeDragged by rememberUpdatedState(onNodeDragged)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CanvasDeep)
            .border(
                width = 1.dp,
                color = if (connectMode) AmberWarn.copy(alpha = 0.75f) else BorderSlate,
                shape = RoundedCornerShape(12.dp),
            )
            .testTag("bpmn_designer_canvas"),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(workflow.id) {
                    detectTapGestures { tapOffset ->
                        val world = Offset(
                            x = (tapOffset.x - latestPan.x) / latestScale,
                            y = (tapOffset.y - latestPan.y) / latestScale,
                        )
                        val hit = hitTestNode(latestWorkflow.nodes, world)
                        latestOnNodeTapped(hit?.id)
                    }
                }
                .pointerInput(workflow.id) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val world = Offset(
                                x = (startOffset.x - latestPan.x) / latestScale,
                                y = (startOffset.y - latestPan.y) / latestScale,
                            )
                            draggingNodeId = hitTestNode(latestWorkflow.nodes, world)?.id
                        },
                        onDragEnd = { draggingNodeId = null },
                        onDragCancel = { draggingNodeId = null },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val activeDrag = draggingNodeId
                            if (activeDrag != null) {
                                val current = latestWorkflow.nodes.firstOrNull { it.id == activeDrag }
                                if (current != null) {
                                    val nx = (current.x + dragAmount.x / latestScale).coerceIn(36f, 1280f)
                                    val ny = (current.y + dragAmount.y / latestScale).coerceIn(36f, 440f)
                                    latestOnNodeDragged(activeDrag, nx, ny)
                                }
                            } else {
                                pan = Offset(
                                    x = (pan.x + dragAmount.x).coerceIn(-760f, 320f),
                                    y = (pan.y + dragAmount.y).coerceIn(-220f, 220f),
                                )
                            }
                        },
                    )
                },
        ) {
            // Subtle blueprint dot grid
            val step = (28f * scale).coerceAtLeast(14f)
            val startX = ((pan.x % step) + step) % step
            val startY = ((pan.y % step) + step) % step
            var gx = startX
            while (gx < size.width) {
                var gy = startY
                while (gy < size.height) {
                    drawCircle(
                        color = BorderSlate.copy(alpha = 0.35f),
                        radius = 1.2f,
                        center = Offset(gx, gy),
                    )
                    gy += step
                }
                gx += step
            }

            val nodeById = workflow.nodes.associateBy { it.id }

            // Draw sequence flows with directional arrowheads & condition tags
            workflow.flows.forEach { flow ->
                val src = nodeById[flow.sourceId] ?: return@forEach
                val dst = nodeById[flow.targetId] ?: return@forEach
                val angle = atan2(dst.y - src.y, dst.x - src.x)
                val p1World = edgeAnchorOffset(src, angle)
                val p2World = edgeAnchorOffset(dst, angle + Math.PI.toFloat())
                val p1 = Offset(p1World.x * scale + pan.x, p1World.y * scale + pan.y)
                val p2 = Offset(p2World.x * scale + pan.x, p2World.y * scale + pan.y)

                val edgeColor = when (flow.condition) {
                    BpmnFlowCondition.APPROVED -> SlotEmerald
                    BpmnFlowCondition.REJECTED -> CoralDanger
                    BpmnFlowCondition.ALWAYS -> TextMuted.copy(alpha = 0.85f)
                }
                val isCompletedEdge = activeInstance != null &&
                    flow.sourceId in activeInstance.completedNodeIds &&
                    (flow.targetId in activeInstance.completedNodeIds || flow.targetId in activeInstance.activeNodeIds)

                drawLine(
                    color = if (isCompletedEdge) edgeColor else edgeColor.copy(alpha = 0.7f),
                    start = p1,
                    end = p2,
                    strokeWidth = if (isCompletedEdge) 2.8f else 2f,
                    cap = StrokeCap.Round,
                )

                // Arrowhead at p2
                val arrowLen = 10f * scale.coerceAtLeast(0.75f)
                val arrowAngle = 0.48f
                val tipPath = Path().apply {
                    moveTo(p2.x, p2.y)
                    lineTo(
                        p2.x - arrowLen * cos(angle - arrowAngle),
                        p2.y - arrowLen * sin(angle - arrowAngle),
                    )
                    lineTo(
                        p2.x - arrowLen * cos(angle + arrowAngle),
                        p2.y - arrowLen * sin(angle + arrowAngle),
                    )
                    close()
                }
                drawPath(path = tipPath, color = edgeColor)

                val tagText = flow.label.ifBlank {
                    if (flow.condition != BpmnFlowCondition.ALWAYS) flow.condition.label else ""
                }
                if (tagText.isNotBlank()) {
                    val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f - 10f)
                    drawCompactLabel(textMeasurer, tagText, mid, edgeColor, 9.sp)
                }
            }

            // Draw BPMN nodes
            workflow.nodes.forEach { node ->
                val center = Offset(node.x * scale + pan.x, node.y * scale + pan.y)
                val isSelected = node.id == selectedNodeId
                val isConnectSrc = connectMode && node.id == connectSourceId
                val isActiveToken = activeInstance != null && node.id in activeInstance.activeNodeIds
                val isCompleted = activeInstance != null && node.id in activeInstance.completedNodeIds
                val isRejected = activeInstance != null && node.id in activeInstance.rejectedNodeIds
                val approvalCount = activeInstance?.approvalCounts?.get(node.id) ?: 0

                drawBpmnNode(
                    textMeasurer = textMeasurer,
                    node = node,
                    center = center,
                    scale = scale,
                    isSelected = isSelected,
                    isConnectSrc = isConnectSrc,
                    isActiveToken = isActiveToken,
                    isCompleted = isCompleted,
                    isRejected = isRejected,
                    approvalCount = approvalCount,
                )
            }
        }

        // Top-left live mode hint pill
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            shape = RoundedCornerShape(6.dp),
            color = PanelElevated.copy(alpha = 0.92f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (connectMode) AmberWarn else BorderSlate,
            ),
        ) {
            Text(
                text = when {
                    connectMode && connectSourceId == null -> "CONNECT: Tap source node"
                    connectMode -> "CONNECT: Tap target from '$connectSourceId'"
                    else -> "Drag nodes · Drag empty space to pan · Tap to inspect"
                },
                fontSize = 10.sp,
                fontFamily = JetBrainsMonoFontFamily,
                color = if (connectMode) AmberWarn else TextMuted,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        // Top-right Zoom / Fit / Auto-Layout controls
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(PanelElevated.copy(alpha = 0.92f))
                .border(1.dp, BorderSlate, RoundedCornerShape(8.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { scale = (scale - 0.14f).coerceAtLeast(0.55f) },
                modifier = Modifier.defaultMinSize(minWidth = 40.dp, minHeight = 40.dp).testTag("bpmn_zoom_out"),
            ) {
                Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out BPMN canvas", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { scale = (scale + 0.14f).coerceAtMost(1.45f) },
                modifier = Modifier.defaultMinSize(minWidth = 40.dp, minHeight = 40.dp).testTag("bpmn_zoom_in"),
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in BPMN canvas", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    scale = 0.86f
                    pan = Offset(12f, 22f)
                },
                modifier = Modifier.defaultMinSize(minWidth = 40.dp, minHeight = 40.dp).testTag("bpmn_reset_view"),
            ) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Reset BPMN viewport", tint = VTableCyan, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onAutoLayout,
                modifier = Modifier.defaultMinSize(minWidth = 40.dp, minHeight = 40.dp).testTag("bpmn_auto_layout"),
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Auto-layout BPMN diagram", tint = SlotEmerald, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun DrawScope.drawBpmnNode(
    textMeasurer: TextMeasurer,
    node: BpmnNode,
    center: Offset,
    scale: Float,
    isSelected: Boolean,
    isConnectSrc: Boolean,
    isActiveToken: Boolean,
    isCompleted: Boolean,
    isRejected: Boolean,
    approvalCount: Int,
) {
    val accent = when {
        isConnectSrc -> AmberWarn
        isRejected -> CoralDanger
        isActiveToken -> AmberWarn
        isCompleted -> SlotEmerald
        node.type == BpmnNodeType.START_EVENT -> SlotEmerald
        node.type == BpmnNodeType.END_EVENT -> if (node.label.contains("reject", true) || node.label.contains("block", true)) CoralDanger else SlotEmerald
        node.type == BpmnNodeType.APPROVAL_TASK -> AmberWarn
        node.type == BpmnNodeType.SERVICE_TASK -> VTableCyan
        node.type == BpmnNodeType.EXCLUSIVE_GATEWAY -> Color(0xFFA78BFA)
        else -> VTableCyan
    }

    val strokeWidth = when {
        isActiveToken -> 4f
        isSelected || isConnectSrc -> 3.2f
        node.type == BpmnNodeType.END_EVENT -> 3.6f
        else -> 2f
    }

    when (node.type) {
        BpmnNodeType.START_EVENT, BpmnNodeType.END_EVENT -> {
            val r = NODE_EVENT_RADIUS * scale
            if (isActiveToken || isSelected) {
                drawCircle(color = accent.copy(alpha = 0.22f), radius = r + 7f, center = center)
            }
            drawCircle(color = PanelElevated, radius = r, center = center)
            drawCircle(color = accent, radius = r, center = center, style = Stroke(width = strokeWidth))
            drawCompactLabel(
                textMeasurer,
                if (node.type == BpmnNodeType.START_EVENT) "▶" else "■",
                center,
                accent,
                11.sp,
            )
            drawCompactLabel(
                textMeasurer,
                node.label,
                Offset(center.x, center.y + r + 13f),
                TextPrimary,
                10.sp,
            )
        }

        BpmnNodeType.EXCLUSIVE_GATEWAY, BpmnNodeType.PARALLEL_GATEWAY -> {
            val r = NODE_GATEWAY_RADIUS * scale
            val diamond = Path().apply {
                moveTo(center.x, center.y - r)
                lineTo(center.x + r, center.y)
                lineTo(center.x, center.y + r)
                lineTo(center.x - r, center.y)
                close()
            }
            if (isActiveToken || isSelected) {
                drawCircle(color = accent.copy(alpha = 0.2f), radius = r + 8f, center = center)
            }
            drawPath(diamond, color = PanelElevated)
            drawPath(diamond, color = accent, style = Stroke(width = strokeWidth))
            val glyph = if (node.type == BpmnNodeType.EXCLUSIVE_GATEWAY) "×" else "+"
            drawCompactLabel(textMeasurer, glyph, center, accent, 15.sp, FontWeight.Bold)
            drawCompactLabel(textMeasurer, node.label, Offset(center.x, center.y + r + 13f), TextMuted, 9.sp)
        }

        BpmnNodeType.SERVICE_TASK, BpmnNodeType.APPROVAL_TASK -> {
            val w = NODE_TASK_HALF_W * 2f * scale
            val h = NODE_TASK_HALF_H * 2f * scale
            val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)
            if (isActiveToken || isSelected) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.2f),
                    topLeft = Offset(topLeft.x - 5f, topLeft.y - 5f),
                    size = Size(w + 10f, h + 10f),
                    cornerRadius = CornerRadius(12f, 12f),
                )
            }
            drawRoundRect(
                color = PanelElevated,
                topLeft = topLeft,
                size = Size(w, h),
                cornerRadius = CornerRadius(9f, 9f),
            )
            drawRoundRect(
                color = accent,
                topLeft = topLeft,
                size = Size(w, h),
                cornerRadius = CornerRadius(9f, 9f),
                style = Stroke(width = strokeWidth),
            )

            // Top badge line: role/quorum for ApprovalTask or vtable for ServiceTask
            val metaText = if (node.type == BpmnNodeType.APPROVAL_TASK) {
                val epistemic = when {
                    isRejected -> "-1"
                    isCompleted -> "1"
                    isActiveToken -> "0"
                    else -> "U"
                }
                "APR $approvalCount/${node.requiredApprovals} · [$epistemic]"
            } else {
                "SVC · ${node.selector}"
            }
            drawCompactLabel(
                textMeasurer,
                metaText,
                Offset(center.x, center.y - h * 0.24f),
                accent,
                8.5.sp,
                FontWeight.Bold,
                maxWidthPx = (w - 10f).toInt().coerceAtLeast(32),
            )
            drawCompactLabel(
                textMeasurer,
                node.label,
                Offset(center.x, center.y + h * 0.16f),
                TextPrimary,
                10.sp,
                FontWeight.SemiBold,
                maxWidthPx = (w - 10f).toInt().coerceAtLeast(32),
            )
        }
    }
}

private fun DrawScope.drawCompactLabel(
    textMeasurer: TextMeasurer,
    text: String,
    center: Offset,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight = FontWeight.Medium,
    maxWidthPx: Int = 180,
) {
    val result = textMeasurer.measure(
        text = text,
        style = TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = JetBrainsMonoFontFamily,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        constraints = Constraints(maxWidth = maxWidthPx),
    )
    drawText(
        textLayoutResult = result,
        topLeft = Offset(
            x = center.x - result.size.width / 2f,
            y = center.y - result.size.height / 2f,
        ),
    )
}
