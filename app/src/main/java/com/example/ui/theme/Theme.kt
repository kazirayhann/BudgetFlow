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
data class FinanceColors(
    val income: Color,
    val expense: Color,
    val warning: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val cardElevated: Color
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceColors(
        income = IncomeGreenLight,
        expense = ExpenseRedLight,
        warning = WarningAmberLight,
        heroStart = HeroEmeraldStart,
        heroMid = HeroEmeraldMid,
        heroEnd = HeroEmeraldEnd,
        cardElevated = WarmCardWhite
    )
}

private val LightColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = PureIvory,
    primaryContainer = SoftMintContainer,
    onPrimaryContainer = DeepForestText,
    secondary = TerracottaCoral,
    onSecondary = PureIvory,
    secondaryContainer = WarmSandContainer,
    onSecondaryContainer = DeepTerracottaText,
    tertiary = WarmAmber,
    onTertiary = PureIvory,
    tertiaryContainer = SoftGoldContainer,
    onTertiaryContainer = DeepGoldText,
    background = AlabasterCanvas,
    onBackground = InkCharcoal,
    surface = WarmCardWhite,
    onSurface = InkCharcoal,
    surfaceVariant = WarmParchmentSurface,
    onSurfaceVariant = SlateSage,
    surfaceContainerLowest = WarmCardWhite,
    surfaceContainerLow = WarmParchmentLow,
    surfaceContainer = WarmParchmentSurface,
    surfaceContainerHigh = WarmParchmentHigh,
    outline = MistBorder,
    outlineVariant = SubtleOutline,
    error = TerracottaCoral,
    onError = PureIvory,
    errorContainer = WarmSandContainer,
    onErrorContainer = DeepTerracottaText
)

private val DarkColorScheme = darkColorScheme(
    primary = LuminousMint,
    onPrimary = DarkPineOnPrimary,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = SoftMintOnContainer,
    secondary = SoftCoral,
    onSecondary = DarkTerracottaOnSecondary,
    secondaryContainer = DarkCoralContainer,
    onSecondaryContainer = PaleCoralOnContainer,
    tertiary = ChampagneGold,
    onTertiary = DarkAmberOnTertiary,
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = PaleGoldOnContainer,
    background = ObsidianPineCanvas,
    onBackground = FrostWhiteText,
    surface = DeepSpruceLow,
    onSurface = FrostWhiteText,
    surfaceVariant = DeepSpruceSurface,
    onSurfaceVariant = MutedSageText,
    surfaceContainerLowest = ObsidianPineCanvas,
    surfaceContainerLow = DeepSpruceLow,
    surfaceContainer = DeepSpruceSurface,
    surfaceContainerHigh = DeepSpruceHigh,
    outline = DarkMistBorder,
    outlineVariant = DarkSubtleOutline,
    error = SoftCoral,
    onError = DarkTerracottaOnSecondary,
    errorContainer = DarkCoralContainer,
    onErrorContainer = PaleCoralOnContainer
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BudgetFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val financeColors = if (darkTheme) {
        FinanceColors(
            income = IncomeGreenDark,
            expense = ExpenseRedDark,
            warning = WarningAmberDark,
            heroStart = Color(0xFF0A3327),
            heroMid = Color(0xFF104938),
            heroEnd = Color(0xFF175C47),
            cardElevated = DeepSpruceSurface
        )
    } else {
        FinanceColors(
            income = IncomeGreenLight,
            expense = ExpenseRedLight,
            warning = WarningAmberLight,
            heroStart = HeroEmeraldStart,
            heroMid = HeroEmeraldMid,
            heroEnd = HeroEmeraldEnd,
            cardElevated = WarmCardWhite
        )
    }

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
