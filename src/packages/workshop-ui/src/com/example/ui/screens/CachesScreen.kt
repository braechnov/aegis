package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.runtime.DispatchEvent
import com.example.runtime.MutationEvent
import com.example.runtime.SendSiteTelemetry
import com.example.ui.components.ICStateBadge
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.PanelBg
import com.example.ui.theme.ParentViolet
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.SurfaceBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan

@Composable
fun CachesScreen(
    currentEpoch: Int,
    telemetry: List<SendSiteTelemetry>,
    mutations: List<MutationEvent>,
    dispatches: List<DispatchEvent>,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CanvasBg)
            .padding(14.dp)
            .testTag("caches_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = "Inline Cache Telemetry (${telemetry.size} SendSites)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tracks Monomorphic (MIC) and Polymorphic (PIC) dispatch sites against Epoch $currentEpoch.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }

        if (telemetry.isEmpty()) {
            item {
                Surface(
                    color = PanelBg,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSlate),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No SendSites created yet. Run the Point3D or MIC vs PIC preset in the Code tab to observe live cache transitions and hit rates.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(telemetry, key = { it.id }) { site ->
                SendSiteCard(site = site, currentEpoch = currentEpoch)
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Recent Runtime Mutations (${mutations.size})",
                style = MaterialTheme.typography.titleSmall,
                color = ParentViolet,
            )
        }

        if (mutations.isEmpty()) {
            item {
                Text(
                    text = "No structural mutations recorded since last reset.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        } else {
            items(mutations.take(15)) { evt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceBg)
                        .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = evt.detail,
                        style = CodeTextStyle,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "e${evt.epoch}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParentViolet,
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Recent Message Dispatches (${dispatches.size})",
                style = MaterialTheme.typography.titleSmall,
                color = VTableCyan,
            )
        }

        if (dispatches.isEmpty()) {
            item {
                Text(
                    text = "No message dispatches logged yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        } else {
            items(dispatches.take(15)) { evt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CanvasDeep)
                        .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${if (evt.superSend) "super " else ""}#${evt.selector} -> recv#${evt.receiverId ?: "?"} (vt#${evt.vtableId ?: "?"})",
                        style = CodeTextStyle,
                        color = if (evt.superSend) AmberWarn else SlotEmerald,
                    )
                }
            }
        }
    }
}

@Composable
private fun SendSiteCard(
    site: SendSiteTelemetry,
    currentEpoch: Int,
) {
    val total = site.hits + site.misses
    val hitRatio = if (total > 0) site.hits.toFloat() / total.toFloat() else 0f
    val pct = if (total > 0) "${(hitRatio * 100).toInt()}%" else "—"
    val stale = site.lastEpoch != 0 && site.lastEpoch < currentEpoch

    Surface(
        color = PanelBg,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (stale) AmberWarn.copy(alpha = 0.65f) else BorderSlate,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (stale) 0.78f else 1f),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "#${site.id} (${site.kind.name})",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextMuted,
                    )
                    Text(
                        text = "#${site.selector}",
                        style = CodeTextStyle,
                        color = VTableCyan,
                    )
                }
                ICStateBadge(state = site.state)
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { hitRatio },
                color = SlotEmerald,
                trackColor = CanvasDeep,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Hits/Miss: ${site.hits}/${site.misses} ($pct)",
                    style = CodeTextStyle,
                    color = TextPrimary,
                )
                Text(
                    text = "Transitions: ${site.transitions}",
                    style = CodeTextStyle,
                    color = TextMuted,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val lastVt = site.lastVtableLabel?.let { "$it#${site.lastVtableId}" } ?: "—"
                Text(
                    text = "Last VTable: $lastVt",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
                Box {
                    Text(
                        text = if (stale) "Stale (e${site.lastEpoch})" else "Epoch e${site.lastEpoch}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (stale) AmberWarn else SlotEmerald,
                    )
                }
            }
        }
    }
}
