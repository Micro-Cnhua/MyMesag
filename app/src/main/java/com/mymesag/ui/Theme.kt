package com.mymesag.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 元数据（包名、地址、时间、版本号）统一走等宽，正文仍用无衬线。 */
val AppMono = FontFamily.Monospace

/**
 * 状态色。整体黑白，但「已连接」与「有风险」必须留颜色，
 * 否则用户读不出这两个关键信号。
 */
data class StatusColors(
    val ok: Color,
    val warn: Color,
    val warnContainer: Color,
    val onWarnContainer: Color
)

private val LightStatus = StatusColors(
    ok = Color(0xFF116B3F),
    warn = Color(0xFF7A5200),
    warnContainer = Color(0xFFFBF7EE),
    onWarnContainer = Color(0xFF7A5200)
)

private val DarkStatus = StatusColors(
    ok = Color(0xFF3ECF8E),
    warn = Color(0xFFE3B341),
    warnContainer = Color(0xFF1C1710),
    onWarnContainer = Color(0xFFE3B341)
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

private val LightColors = lightColorScheme(
    primary = Color(0xFF0A0A0A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF0F0F0),
    onPrimaryContainer = Color(0xFF0A0A0A),
    inversePrimary = Color(0xFFEDEDED),
    secondary = Color(0xFF0A0A0A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF7F7F7),
    onSecondaryContainer = Color(0xFF0A0A0A),
    tertiary = Color(0xFF116B3F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEAF6EF),
    onTertiaryContainer = Color(0xFF0B4A2C),
    error = Color(0xFFA11A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBEDED),
    onErrorContainer = Color(0xFFA11A1A),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0A0A0A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0A0A0A),
    surfaceVariant = Color(0xFFF7F7F7),
    onSurfaceVariant = Color(0xFF6B6B6B),
    surfaceTint = Color(0xFF0A0A0A),
    inverseSurface = Color(0xFF0A0A0A),
    inverseOnSurface = Color(0xFFFFFFFF),
    outline = Color(0xFFE5E5E5),
    outlineVariant = Color(0xFFEFEFEF),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFF0F0F0),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFF7F7F7),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFEDEDED),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF1C1C1C),
    onPrimaryContainer = Color(0xFFEDEDED),
    inversePrimary = Color(0xFF0A0A0A),
    secondary = Color(0xFFEDEDED),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF141414),
    onSecondaryContainer = Color(0xFFEDEDED),
    tertiary = Color(0xFF3ECF8E),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF10281D),
    onTertiaryContainer = Color(0xFF3ECF8E),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF000000),
    errorContainer = Color(0xFF2A1414),
    onErrorContainer = Color(0xFFFF6B6B),
    background = Color(0xFF000000),
    onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF0A0A0A),
    onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF141414),
    onSurfaceVariant = Color(0xFF8F8F8F),
    surfaceTint = Color(0xFFEDEDED),
    inverseSurface = Color(0xFFEDEDED),
    inverseOnSurface = Color(0xFF000000),
    outline = Color(0xFF262626),
    outlineVariant = Color(0xFF1C1C1C),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF141414),
    surfaceDim = Color(0xFF000000),
    surfaceContainer = Color(0xFF0A0A0A),
    surfaceContainerHigh = Color(0xFF0A0A0A),
    surfaceContainerHighest = Color(0xFF141414),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainerLowest = Color(0xFF000000)
)

private val FShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(6.dp)
)

private val FTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 19.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(
        fontSize = 11.sp, fontWeight = FontWeight.Medium,
        fontFamily = AppMono, letterSpacing = 0.6.sp
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp, fontWeight = FontWeight.Normal, fontFamily = AppMono
    )
)

@Composable
fun MyMesagTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalStatusColors provides if (dark) DarkStatus else LightStatus
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            shapes = FShapes,
            typography = FTypography,
            content = content
        )
    }
}