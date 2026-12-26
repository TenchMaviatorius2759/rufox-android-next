package org.rufox.next.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.rufox.next.core.model.ThemeMode

@Immutable
data class RufoxExtendedColors(
    val urlMuted: Color,
    val ok: Color,
    val okSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val primarySoft: Color,
    val chromeBackdrop: Color,
    val scrim: Color
)

private val DarkProtonScheme = darkColorScheme(
    primary = Color(0xFFC5B8FF),
    onPrimary = Color(0xFF23175C),
    primaryContainer = Color(0xFF392B75),
    onPrimaryContainer = Color(0xFFE7E0FF),
    surface = Color(0xFF15141A),
    surfaceContainerLowest = Color(0xFF100F14),
    surfaceContainerLow = Color(0xFF1C1B22),
    surfaceContainer = Color(0xFF23222B),
    surfaceContainerHigh = Color(0xFF2B2A33),
    surfaceContainerHighest = Color(0xFF383742),
    onSurface = Color(0xFFFBFBFE),
    onSurfaceVariant = Color(0xFF9B9AA2),
    outline = Color(0x29FBFBFE),
    outlineVariant = Color(0x17FBFBFE),
    error = Color(0xFFF28B82),
    onError = Color(0xFF490E0A)
)

private val AmoledScheme = DarkProtonScheme.copy(
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0D0D11),
    surfaceContainer = Color(0xFF16161C),
    surfaceContainerHigh = Color(0xFF1D1D24),
    surfaceContainerHighest = Color(0xFF292933)
)

private val IncognitoScheme = DarkProtonScheme.copy(
    primary = Color(0xFFD5B8FF),
    onPrimary = Color(0xFF2A1354),
    surface = Color(0xFF14111A),
    surfaceContainerLow = Color(0xFF1B1624),
    surfaceContainer = Color(0xFF211B2D),
    surfaceContainerHigh = Color(0xFF2A2238),
    surfaceContainerHighest = Color(0xFF362B47),
    onSurface = Color(0xFFF2ECFA),
    onSurfaceVariant = Color(0xFFB5A9C9),
    outlineVariant = Color(0x26D5B8FF)
)

private val LightProtonScheme = lightColorScheme(
    primary = Color(0xFF5346B8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7E0FF),
    onPrimaryContainer = Color(0xFF1F1457),
    surface = Color(0xFFF7F7FA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFEFF5),
    surfaceContainer = Color(0xFFE8E8F0),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFDCDCE6),
    onSurface = Color(0xFF16171C),
    onSurfaceVariant = Color(0xFF5C5E6B),
    outline = Color(0x29111216),
    outlineVariant = Color(0x17111216),
    error = Color(0xFFC53929),
    onError = Color(0xFFFFFFFF)
)

private val DarkExtended = RufoxExtendedColors(
    urlMuted = Color(0xFF87868A),
    ok = Color(0xFF38C96B),
    okSoft = Color(0x2938C96B),
    warn = Color(0xFFF4A938),
    warnSoft = Color(0x29F4A938),
    danger = Color(0xFFF28B82),
    dangerSoft = Color(0x24F28B82),
    primarySoft = Color(0x29C5B8FF),
    chromeBackdrop = Color(0xE82B2A33),
    scrim = Color(0xA308070C)
)

private val AmoledExtended = DarkExtended.copy(
    chromeBackdrop = Color(0xF00C0C10)
)

private val IncognitoExtended = DarkExtended.copy(
    primarySoft = Color(0x2ED5B8FF),
    chromeBackdrop = Color(0xEB1C1628)
)

private val LightExtended = RufoxExtendedColors(
    urlMuted = Color(0xFF767887),
    ok = Color(0xFF1E8E3E),
    okSoft = Color(0x1F1E8E3E),
    warn = Color(0xFFB86E00),
    warnSoft = Color(0x1FB86E00),
    danger = Color(0xFFC53929),
    dangerSoft = Color(0x1CC53929),
    primarySoft = Color(0x1F5346B8),
    chromeBackdrop = Color(0xEBF7F7FA),
    scrim = Color(0x5C10121C)
)

val LocalRufoxColors = staticCompositionLocalOf { DarkExtended }

private val RufoxTypography = Typography(
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun RufoxTheme(
    themeMode: ThemeMode,
    isIncognito: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = when {
        isIncognito -> IncognitoScheme
        themeMode == ThemeMode.LIGHT -> LightProtonScheme
        themeMode == ThemeMode.AMOLED -> AmoledScheme
        else -> DarkProtonScheme
    }
    val extended = when {
        isIncognito -> IncognitoExtended
        themeMode == ThemeMode.LIGHT -> LightExtended
        themeMode == ThemeMode.AMOLED -> AmoledExtended
        else -> DarkExtended
    }
    CompositionLocalProvider(LocalRufoxColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = RufoxTypography,
            content = content
        )
    }
}
