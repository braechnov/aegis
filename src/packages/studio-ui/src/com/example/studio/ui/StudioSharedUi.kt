package com.example.studio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.kernel.TernaryState
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.ConsoleCyan
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTvMode
import com.example.ui.theme.PanelBg
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TvFocusCyan
import com.example.ui.theme.UnobservedSlate
import com.example.ui.theme.VTableCyan

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accentColor: Color = BorderSlate,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isTv = LocalTvMode.current
    var isFocused by remember { mutableStateOf(false) }

    val borderStroke = when {
        isFocused -> BorderStroke(if (isTv) 4.dp else 2.dp, TvFocusCyan)
        else -> BorderStroke(1.dp, accentColor)
    }

    val shape = RoundedCornerShape(if (isTv) 16.dp else 12.dp)
    val baseModifier = modifier
        .clip(shape)
        .onFocusChanged { isFocused = it.isFocused }
        .then(
            if (onClick != null) {
                Modifier
                    .focusable()
                    .clickable(onClick = onClick)
                    .defaultMinSize(minHeight = 48.dp)
            } else {
                Modifier
            },
        )

    Surface(
        modifier = baseModifier,
        shape = shape,
        color = if (isFocused && isTv) PanelElevated else if (elevated) PanelElevated else PanelBg,
        border = borderStroke,
        tonalElevation = if (elevated) 3.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(if (isTv) 18.dp else 14.dp),
            content = content,
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalTvMode.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = if (isTv) 10.dp else 7.dp, vertical = if (isTv) 4.dp else 2.dp),
    ) {
        Text(
            text = text,
            color = color,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = if (isTv) 12.sp else 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TernaryBadge(
    state: TernaryState,
    modifier: Modifier = Modifier,
) {
    val color = when (state) {
        TernaryState.RESOLVED -> SlotEmerald
        TernaryState.UNBOUND -> AmberWarn
        TernaryState.REJECTED -> CoralDanger
        TernaryState.UNOBSERVED -> UnobservedSlate
    }
    StatusPill(
        text = "${state.symbol} ${state.label}",
        color = color,
        modifier = modifier,
    )
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String,
    badge: String? = null,
    badgeColor: Color = VTableCyan,
) {
    val isTv = LocalTvMode.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = if (isTv) MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp)
                else MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (badge != null) {
                StatusPill(text = badge, color = badgeColor)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = if (isTv) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            color = TextMuted,
        )
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    accent: Color = VTableCyan,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalTvMode.current
    StudioCard(
        modifier = modifier,
        accentColor = accent.copy(alpha = 0.35f),
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = if (isTv) 22.sp else 18.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MonoCodeBlock(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = ConsoleCyan,
) {
    val isTv = LocalTvMode.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CanvasDeep)
            .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
            .padding(if (isTv) 14.dp else 10.dp),
    ) {
        Text(
            text = text,
            color = textColor,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = if (isTv) 13.sp else 11.sp,
            lineHeight = if (isTv) 20.sp else 16.sp,
        )
    }
}
