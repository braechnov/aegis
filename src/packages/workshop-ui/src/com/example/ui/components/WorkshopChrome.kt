package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.runtime.ICState
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CoralDark
import com.example.ui.theme.EpochPurple
import com.example.ui.theme.PanelBg
import com.example.ui.theme.ParentViolet
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.SlotEmeraldDark
import com.example.ui.theme.SurfaceBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan
import kotlinx.coroutines.delay

@Composable
fun WorkshopTopBar(
    epoch: Int,
    onOpenGemini: () -> Unit,
    onResetRuntime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var lastEpoch by remember { mutableIntStateOf(epoch) }
    var flashActive by remember { mutableStateOf(false) }

    LaunchedEffect(epoch) {
        if (epoch != lastEpoch) {
            lastEpoch = epoch
            flashActive = true
            delay(500)
            flashActive = false
        }
    }

    val badgeColor by animateColorAsState(
        targetValue = if (flashActive) AmberWarn else EpochPurple,
        animationSpec = tween(durationMillis = 350),
        label = "epoch_flash",
    )

    Surface(
        color = SurfaceBg,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(VTableCyan),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "COLA / META II",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = onOpenGemini,
                        color = PanelBg,
                        shape = RoundedCornerShape(999.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, VTableCyan.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("open_gemini_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Open Gemini Copilot",
                                tint = VTableCyan,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Gemini",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = VTableCyan,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(badgeColor)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("epoch_badge"),
                    ) {
                        Text(
                            text = "Epoch $epoch",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (flashActive) Color.Black else TextPrimary,
                        )
                    }

                    IconButton(
                        onClick = onResetRuntime,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("reset_runtime_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = stringResource(R.string.cd_reset_runtime),
                            tint = TextMuted,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EdgeLegendItem(color = VTableCyan, label = "vtable", dashed = false)
                EdgeLegendItem(color = ParentViolet, label = "parent", dashed = true)
                EdgeLegendItem(color = SlotEmerald, label = "slot", dashed = false)
            }
        }
    }
}

@Composable
private fun EdgeLegendItem(
    color: Color,
    label: String,
    dashed: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (dashed) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(modifier = Modifier.width(6.dp).height(2.5.dp).background(color))
                Box(modifier = Modifier.width(6.dp).height(2.5.dp).background(color))
            }
        } else {
            Box(modifier = Modifier.width(14.dp).height(2.5.dp).background(color))
        }
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted,
        )
    }
}

@Composable
fun ICStateBadge(state: ICState, modifier: Modifier = Modifier) {
    val (bg, text) = when (state) {
        ICState.UNINITIALIZED -> PanelBg to "UNINIT"
        ICState.MONOMORPHIC -> SlotEmeraldDark to "MONOMORPHIC"
        ICState.POLYMORPHIC -> AmberDark to "POLYMORPHIC"
        ICState.MEGAMORPHIC -> CoralDark to "MEGAMORPHIC"
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(0.5.dp, BorderSlate, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
        )
    }
}
