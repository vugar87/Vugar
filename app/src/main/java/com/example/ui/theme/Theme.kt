package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LedgerExtendedColors(
    val cellLevel1: Color,
    val onCellLevel1: Color,
    val cellLevel2: Color,
    val onCellLevel2: Color,
    val cellLevel3: Color,
    val onCellLevel3: Color,
    val weekendColumnTint: Color,
    val todayHeaderBg: Color,
    val onTodayHeader: Color,
    val todayColumnTint: Color,
    val rowTotalBg: Color,
    val onRowTotal: Color,
    val rowStripe: Color,
    val gridLine: Color,
)

private val LightExtendedColors = LedgerExtendedColors(
    cellLevel1 = Color(0xFFD5EDE7),
    onCellLevel1 = Color(0xFF0A493E),
    cellLevel2 = Color(0xFF6BBFAF),
    onCellLevel2 = Color(0xFF042D26),
    cellLevel3 = Color(0xFF0F6B5C),
    onCellLevel3 = Color(0xFFFFFFFF),
    weekendColumnTint = Color(0xFFF3EFE6),
    todayHeaderBg = Color(0xFFC86D3B),
    onTodayHeader = Color(0xFFFFFFFF),
    todayColumnTint = Color(0xFFFFF3EC),
    rowTotalBg = Color(0xFFF8E7DD),
    onRowTotal = Color(0xFF7D3411),
    rowStripe = Color(0xFFFAF8F3),
    gridLine = Color(0xFFE5E0D5),
)

private val DarkExtendedColors = LedgerExtendedColors(
    cellLevel1 = Color(0xFF17453C),
    onCellLevel1 = Color(0xFFA5E9DB),
    cellLevel2 = Color(0xFF287364),
    onCellLevel2 = Color(0xFFE4FAF5),
    cellLevel3 = Color(0xFF5FD1BA),
    onCellLevel3 = Color(0xFF042E26),
    weekendColumnTint = Color(0xFF1A2220),
    todayHeaderBg = Color(0xFFE28B56),
    onTodayHeader = Color(0xFF331504),
    todayColumnTint = Color(0xFF2B1F18),
    rowTotalBg = Color(0xFF3A2417),
    onRowTotal = Color(0xFFFFCBA8),
    rowStripe = Color(0xFF141B1A),
    gridLine = Color(0xFF25312E),
)

val LocalLedgerColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = PinePrimaryLight,
    onPrimary = OnPineLight,
    primaryContainer = PineContainerLight,
    onPrimaryContainer = OnPineContainerLight,
    secondary = TerracottaSecondaryLight,
    onSecondary = OnTerracottaLight,
    secondaryContainer = TerracottaContainerLight,
    onSecondaryContainer = OnTerracottaContainerLight,
    tertiary = OchreTertiaryLight,
    onTertiary = OnOchreLight,
    tertiaryContainer = OchreContainerLight,
    onTertiaryContainer = OnOchreContainerLight,
    background = ParchmentBackgroundLight,
    onBackground = InkOnSurfaceLight,
    surface = CrispSurfaceLight,
    onSurface = InkOnSurfaceLight,
    surfaceVariant = SandSurfaceVariantLight,
    onSurfaceVariant = MutedOnSurfaceLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = SubtleOutlineLight,
    outlineVariant = HairlineOutlineLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = SeaTealPrimaryDark,
    onPrimary = OnSeaTealDark,
    primaryContainer = SpruceContainerDark,
    onPrimaryContainer = OnSpruceContainerDark,
    secondary = AmberSecondaryDark,
    onSecondary = OnAmberDark,
    secondaryContainer = EmberContainerDark,
    onSecondaryContainer = OnEmberContainerDark,
    tertiary = GoldTertiaryDark,
    onTertiary = OnGoldDark,
    tertiaryContainer = GoldContainerDark,
    onTertiaryContainer = OnGoldContainerDark,
    background = PineNightBackgroundDark,
    onBackground = IvoryOnSurfaceDark,
    surface = SlateSurfaceDark,
    onSurface = IvoryOnSurfaceDark,
    surfaceVariant = SlateSurfaceVariantDark,
    onSurfaceVariant = MutedOnSurfaceDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = SubtleOutlineDark,
    outlineVariant = HairlineOutlineDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KadroSayimTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalLedgerColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
