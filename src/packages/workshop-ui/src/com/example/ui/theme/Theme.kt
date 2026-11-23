package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf

private val StudioDarkScheme = darkColorScheme(
    primary = VTableCyan,
    onPrimary = CanvasDeep,
    primaryContainer = VTableCyanDark,
    onPrimaryContainer = TextPrimary,
    secondary = ParentViolet,
    onSecondary = CanvasDeep,
    secondaryContainer = EpochPurple,
    onSecondaryContainer = TextPrimary,
    tertiary = SlotEmerald,
    onTertiary = CanvasDeep,
    tertiaryContainer = SlotEmeraldDark,
    onTertiaryContainer = TextPrimary,
    background = CanvasBg,
    onBackground = TextPrimary,
    surface = SurfaceBg,
    onSurface = TextPrimary,
    surfaceVariant = PanelBg,
    onSurfaceVariant = TextMuted,
    surfaceContainerLow = CanvasDeep,
    surfaceContainer = PanelBg,
    surfaceContainerHigh = PanelElevated,
    outline = BorderSlate,
    outlineVariant = BorderBright,
    error = CoralDanger,
    onError = CanvasDeep,
    errorContainer = CoralDark,
    onErrorContainer = TextPrimary,
)

val LocalTvMode = compositionLocalOf { false }

@Composable
fun ThingNextStudioTheme(
    isTvMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalTvMode provides isTvMode) {
        MaterialTheme(
            colorScheme = StudioDarkScheme,
            typography = ColaTypography,
            content = content,
        )
    }
}

@Composable
fun ColaWorkshopTheme(
    content: @Composable () -> Unit,
) {
    ThingNextStudioTheme(isTvMode = false, content = content)
}
