package com.example.aegis.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val RobotoFontFamily = FontFamily(
    Font(R.font.roboto, FontWeight.Normal),
    Font(R.font.roboto, FontWeight.Medium),
    Font(R.font.roboto, FontWeight.SemiBold),
    Font(R.font.roboto, FontWeight.Bold),
)

val RobotoMonoFontFamily = FontFamily(
    Font(R.font.roboto_mono, FontWeight.Normal),
    Font(R.font.roboto_mono, FontWeight.Medium),
    Font(R.font.roboto_mono, FontWeight.Bold),
)

val PublicSansFamily = FontFamily(
    Font(R.font.public_sans, FontWeight.Normal),
    Font(R.font.public_sans, FontWeight.Medium),
    Font(R.font.public_sans, FontWeight.SemiBold),
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

@Immutable
data class AegisSemanticPalette(
    val isDark: Boolean,
    val canvasBg: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accent: Color,
    val accentSubtle: Color,
    val pass: Color,
    val passSubtle: Color,
    val warn: Color,
    val warnSubtle: Color,
    val fail: Color,
    val failSubtle: Color,
    val m3Color: Color,
    val m2Color: Color,
    val m1Color: Color,
    val m0Color: Color,
)

private val AegisLightPalette = AegisSemanticPalette(
    isDark = false,
    canvasBg = Color(0xFFF8F9FA),
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFF1F3F4),
    hairline = Color(0xFFDADCE0),
    hairlineStrong = Color(0xFFBDC1C6),
    inkPrimary = Color(0xFF202124),
    inkSecondary = Color(0xFF3C4043),
    inkMuted = Color(0xFF5F6368),
    accent = Color(0xFF1A73E8),
    accentSubtle = Color(0xFFE8F0FE),
    pass = Color(0xFF1E8E3E),
    passSubtle = Color(0xFFE6F4EA),
    warn = Color(0xFFB06000),
    warnSubtle = Color(0xFFFEF7E0),
    fail = Color(0xFFD93025),
    failSubtle = Color(0xFFFCE8E6),
    m3Color = Color(0xFF1A73E8),
    m2Color = Color(0xFF137333),
    m1Color = Color(0xFFB06000),
    m0Color = Color(0xFF8430CE),
)

private val AegisDarkPalette = AegisSemanticPalette(
    isDark = true,
    canvasBg = Color(0xFF0E131A),
    surface = Color(0xFF18202C),
    surfaceSubtle = Color(0xFF202938),
    hairline = Color(0xFF333D4B),
    hairlineStrong = Color(0xFF4B586B),
    inkPrimary = Color(0xFFE8EAED),
    inkSecondary = Color(0xFFBDC1C6),
    inkMuted = Color(0xFF9AA0A6),
    accent = Color(0xFF8AB4F8),
    accentSubtle = Color(0xFF1D3557),
    pass = Color(0xFF81C995),
    passSubtle = Color(0xFF143822),
    warn = Color(0xFFFDD663),
    warnSubtle = Color(0xFF3F2E07),
    fail = Color(0xFFF28B82),
    failSubtle = Color(0xFF471B17),
    m3Color = Color(0xFF8AB4F8),
    m2Color = Color(0xFF78D9EC),
    m1Color = Color(0xFFFDD663),
    m0Color = Color(0xFFC58AF9),
)

val LocalAegisPalette = staticCompositionLocalOf { AegisLightPalette }

private val AegisLightColorScheme = lightColorScheme(
    primary = AegisLightPalette.accent,
    onPrimary = Color.White,
    primaryContainer = AegisLightPalette.accentSubtle,
    onPrimaryContainer = Color(0xFF174EA6),
    secondary = AegisLightPalette.m2Color,
    onSecondary = Color.White,
    tertiary = AegisLightPalette.m1Color,
    background = AegisLightPalette.canvasBg,
    onBackground = AegisLightPalette.inkPrimary,
    surface = AegisLightPalette.surface,
    onSurface = AegisLightPalette.inkPrimary,
    surfaceVariant = AegisLightPalette.surfaceSubtle,
    onSurfaceVariant = AegisLightPalette.inkSecondary,
    outline = AegisLightPalette.hairline,
    outlineVariant = AegisLightPalette.hairlineStrong,
    error = AegisLightPalette.fail,
    onError = Color.White,
)

private val AegisDarkColorScheme = darkColorScheme(
    primary = AegisDarkPalette.accent,
    onPrimary = Color(0xFF0E131A),
    primaryContainer = AegisDarkPalette.accentSubtle,
    onPrimaryContainer = Color(0xFFD2E3FC),
    secondary = AegisDarkPalette.m2Color,
    onSecondary = Color(0xFF0E131A),
    tertiary = AegisDarkPalette.m1Color,
    background = AegisDarkPalette.canvasBg,
    onBackground = AegisDarkPalette.inkPrimary,
    surface = AegisDarkPalette.surface,
    onSurface = AegisDarkPalette.inkPrimary,
    surfaceVariant = AegisDarkPalette.surfaceSubtle,
    onSurfaceVariant = AegisDarkPalette.inkSecondary,
    outline = AegisDarkPalette.hairline,
    outlineVariant = AegisDarkPalette.hairlineStrong,
    error = AegisDarkPalette.fail,
    onError = Color(0xFF0E131A),
)

val AegisTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = RobotoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = RobotoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = RobotoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = RobotoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = RobotoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = RobotoMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontFamily = RobotoMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    ),
)

val AegisMonoStyle = TextStyle(
    fontFamily = RobotoMonoFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 17.sp,
    fontFeatureSettings = "tnum",
)

val AegisMonoSmallStyle = TextStyle(
    fontFamily = RobotoMonoFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 15.sp,
    fontFeatureSettings = "tnum",
)

val AegisCardShape = RoundedCornerShape(10.dp)

@Composable
fun AegisTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) AegisDarkPalette else AegisLightPalette
    val colorScheme = if (darkTheme) AegisDarkColorScheme else AegisLightColorScheme
    CompositionLocalProvider(LocalAegisPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AegisTypography,
            content = content,
        )
    }
}

/**
 * Single-elevation 1dp hairline panel adhering to RULES-001 (no heavy elevation, crisp architectural borders).
 */
@Composable
fun AegisHairlinePanel(
    modifier: Modifier = Modifier,
    header: String? = null,
    headerRight: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalAegisPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AegisCardShape,
        color = p.surface,
        border = BorderStroke(1.dp, p.hairline),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (header != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.surfaceSubtle)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = header,
                        style = MaterialTheme.typography.titleSmall,
                        color = p.inkPrimary,
                    )
                    if (headerRight != null) {
                        Text(
                            text = headerRight,
                            style = AegisMonoSmallStyle,
                            color = p.inkMuted,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = p.hairline)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

/**
 * Crisp inline monospace metadata marker — strictly square/2dp architectural hairline, NEVER a pill capsule.
 */
@Composable
fun AegisInlineMarker(
    text: String,
    accent: Color? = null,
    modifier: Modifier = Modifier,
) {
    val p = LocalAegisPalette.current
    val fg = accent ?: p.inkSecondary
    Box(
        modifier = modifier
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
            .background(fg.copy(alpha = 0.08f), RoundedCornerShape(2.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = AegisMonoSmallStyle,
            color = fg,
        )
    }
}

/**
 * Architectural hairline action button with >=48dp touch height for accessibility.
 */
@Composable
fun AegisActionButton(
    label: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    val p = LocalAegisPalette.current
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag),
        shape = AegisCardShape,
        border = BorderStroke(1.dp, if (emphasized) p.accent else p.hairlineStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (emphasized) p.accentSubtle else p.surface,
            contentColor = if (emphasized) p.accent else p.inkPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = AegisMonoSmallStyle,
            color = if (emphasized) p.accent else p.inkPrimary,
        )
    }
}

/**
 * Hairline segmented tab button (>=48dp touch target, zero pill capsules).
 */
@Composable
fun AegisSelectableTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val p = LocalAegisPalette.current
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .border(
                width = 1.dp,
                color = if (selected) p.accent else p.hairline,
                shape = AegisCardShape,
            )
            .background(
                color = if (selected) p.accentSubtle else p.surface,
                shape = AegisCardShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AegisMonoSmallStyle,
            color = if (selected) p.accent else p.inkSecondary,
        )
    }
}

@Composable
fun AegisKeyValueRow(
    key: String,
    value: String,
    valueColor: Color? = null,
) {
    val p = LocalAegisPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = key,
            style = AegisMonoSmallStyle,
            color = p.inkMuted,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = value,
            style = AegisMonoSmallStyle,
            color = valueColor ?: p.inkPrimary,
        )
    }
}

@Composable
fun AegisCodeBlock(
    code: String,
    modifier: Modifier = Modifier,
) {
    val p = LocalAegisPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(p.surfaceSubtle, AegisCardShape)
            .border(1.dp, p.hairline, AegisCardShape)
            .padding(10.dp),
    ) {
        Text(
            text = code,
            style = AegisMonoStyle,
            color = p.inkPrimary,
        )
    }
}
