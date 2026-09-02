package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

enum class AppTheme(val displayName: String, val isDark: Boolean) {
    SANDSTONE("Sandstone (Default Light)", false),
    CHAMPAGNE("Champagne", false),
    SAGE("Sage", false),
    ROSE_GOLD("Rose Gold (Aesthetic)", false),
    ESPRESSO("Espresso (Dark)", true),
    OBSIDIAN("Obsidian (Dark)", true),
    ROYAL_EMERALD("Royal Emerald (Premium Dark)", true),
    CLASSIC_NAVY("Classic Navy (Premium Dark)", true),
    COSMIC_SLATE("Cosmic Slate (Classic Dark)", true)
}

enum class AppFont(val displayName: String, val fontFamily: androidx.compose.ui.text.font.FontFamily) {
    DEFAULT("Modern Sans", androidx.compose.ui.text.font.FontFamily.SansSerif),
    SERIF("Classic Serif", androidx.compose.ui.text.font.FontFamily.Serif),
    MONOSPACE("Premium Monospace", androidx.compose.ui.text.font.FontFamily.Monospace),
    CURSIVE("Elegant Cursive", androidx.compose.ui.text.font.FontFamily.Cursive)
}

fun getTypography(fontFamily: androidx.compose.ui.text.font.FontFamily): androidx.compose.material3.Typography {
    return androidx.compose.material3.Typography(
        bodyLarge = androidx.compose.ui.text.TextStyle(
            fontFamily = fontFamily,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.5.sp,
        ),
        titleLarge = androidx.compose.ui.text.TextStyle(
            fontFamily = fontFamily,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = 0.sp
        ),
        labelSmall = androidx.compose.ui.text.TextStyle(
            fontFamily = fontFamily,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp
        )
    )
}


data class SolioColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val card: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val divider: Color,
    val chartIncome: Color,
    val chartExpense: Color,
    val chartSavings: Color,
    val chartBudget: Color
)

val LocalSolioColors = staticCompositionLocalOf {
    SolioColors(
        isDark = false,
        background = SandstoneBg,
        surface = SandstoneSurface,
        card = SandstoneCard,
        primaryText = SandstonePrimaryText,
        secondaryText = SandstoneSecondaryText,
        accent = SandstoneAccent,
        success = SandstoneSuccess,
        warning = SandstoneWarning,
        error = SandstoneError,
        divider = SandstoneDivider,
        chartIncome = SandstoneIncome,
        chartExpense = SandstoneExpense,
        chartSavings = SandstoneSavings,
        chartBudget = SandstoneBudget
    )
}

object SolioTheme {
    val colors: SolioColors
        @Composable
        get() = LocalSolioColors.current
}

@Composable
fun MyApplicationTheme(
    theme: AppTheme = AppTheme.SANDSTONE,
    font: AppFont = AppFont.DEFAULT,
    content: @Composable () -> Unit,
) {
    val colors = when (theme) {
        AppTheme.SANDSTONE -> SolioColors(
            isDark = false,
            background = SandstoneBg,
            surface = SandstoneSurface,
            card = SandstoneCard,
            primaryText = SandstonePrimaryText,
            secondaryText = SandstoneSecondaryText,
            accent = SandstoneAccent,
            success = SandstoneSuccess,
            warning = SandstoneWarning,
            error = SandstoneError,
            divider = SandstoneDivider,
            chartIncome = SandstoneIncome,
            chartExpense = SandstoneExpense,
            chartSavings = SandstoneSavings,
            chartBudget = SandstoneBudget
        )
        AppTheme.CHAMPAGNE -> SolioColors(
            isDark = false,
            background = ChampagneBg,
            surface = ChampagneSurface,
            card = ChampagneCard,
            primaryText = ChampagnePrimaryText,
            secondaryText = ChampagneSecondaryText,
            accent = ChampagneAccent,
            success = ChampagneSuccess,
            warning = ChampagneWarning,
            error = ChampagneError,
            divider = ChampagneDivider,
            chartIncome = ChampagneSuccess,
            chartExpense = ChampagneError,
            chartSavings = ChampagneAccent,
            chartBudget = Color(0xFF6B8CA7)
        )
        AppTheme.SAGE -> SolioColors(
            isDark = false,
            background = SageBg,
            surface = SageSurface,
            card = SageCard,
            primaryText = SagePrimaryText,
            secondaryText = SageSecondaryText,
            accent = SageAccent,
            success = SageSuccess,
            warning = SageWarning,
            error = SageError,
            divider = SageDivider,
            chartIncome = SageSuccess,
            chartExpense = SageError,
            chartSavings = SageAccent,
            chartBudget = Color(0xFF6B8CA7)
        )
        AppTheme.ESPRESSO -> SolioColors(
            isDark = true,
            background = EspressoBg,
            surface = EspressoSurface,
            card = EspressoCard,
            primaryText = EspressoPrimaryText,
            secondaryText = EspressoSecondaryText,
            accent = EspressoAccent,
            success = EspressoSuccess,
            warning = EspressoWarning,
            error = EspressoError,
            divider = EspressoDivider,
            chartIncome = EspressoSuccess,
            chartExpense = EspressoError,
            chartSavings = EspressoAccent,
            chartBudget = Color(0xFF6B8CA7)
        )
        AppTheme.OBSIDIAN -> SolioColors(
            isDark = true,
            background = ObsidianBg,
            surface = ObsidianSurface,
            card = ObsidianCard,
            primaryText = ObsidianPrimaryText,
            secondaryText = ObsidianSecondaryText,
            accent = ObsidianAccent,
            success = ObsidianSuccess,
            warning = ObsidianWarning,
            error = ObsidianError,
            divider = ObsidianDivider,
            chartIncome = ObsidianSuccess,
            chartExpense = ObsidianError,
            chartSavings = ObsidianAccent,
            chartBudget = Color(0xFF6B8CA7)
        )
        AppTheme.ROSE_GOLD -> SolioColors(
            isDark = false,
            background = RoseGoldBg,
            surface = RoseGoldSurface,
            card = RoseGoldCard,
            primaryText = RoseGoldPrimaryText,
            secondaryText = RoseGoldSecondaryText,
            accent = RoseGoldAccent,
            success = RoseGoldSuccess,
            warning = RoseGoldWarning,
            error = RoseGoldError,
            divider = RoseGoldDivider,
            chartIncome = RoseGoldSuccess,
            chartExpense = RoseGoldError,
            chartSavings = RoseGoldAccent,
            chartBudget = Color(0xFFD49E9E)
        )
        AppTheme.ROYAL_EMERALD -> SolioColors(
            isDark = true,
            background = EmeraldBg,
            surface = EmeraldSurface,
            card = EmeraldCard,
            primaryText = EmeraldPrimaryText,
            secondaryText = EmeraldSecondaryText,
            accent = EmeraldAccent,
            success = EmeraldSuccess,
            warning = EmeraldWarning,
            error = EmeraldError,
            divider = EmeraldDivider,
            chartIncome = EmeraldSuccess,
            chartExpense = EmeraldError,
            chartSavings = EmeraldAccent,
            chartBudget = Color(0xFFD4AF37)
        )
        AppTheme.CLASSIC_NAVY -> SolioColors(
            isDark = true,
            background = NavyBg,
            surface = NavySurface,
            card = NavyCard,
            primaryText = NavyPrimaryText,
            secondaryText = NavySecondaryText,
            accent = NavyAccent,
            success = NavySuccess,
            warning = NavyWarning,
            error = NavyError,
            divider = NavyDivider,
            chartIncome = NavySuccess,
            chartExpense = NavyError,
            chartSavings = NavyAccent,
            chartBudget = Color(0xFFE5A93B)
        )
        AppTheme.COSMIC_SLATE -> SolioColors(
            isDark = true,
            background = SlateBg,
            surface = SlateSurface,
            card = SlateCard,
            primaryText = SlatePrimaryText,
            secondaryText = SlateSecondaryText,
            accent = SlateAccent,
            success = SlateSuccess,
            warning = SlateWarning,
            error = SlateError,
            divider = SlateDivider,
            chartIncome = SlateSuccess,
            chartExpense = SlateError,
            chartSavings = SlateAccent,
            chartBudget = Color(0xFF3B82F6)
        )
    }

    val materialColorScheme = if (colors.isDark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.background,
            secondary = colors.success,
            onSecondary = colors.background,
            tertiary = colors.chartBudget,
            background = colors.background,
            onBackground = colors.primaryText,
            surface = colors.surface,
            onSurface = colors.primaryText,
            surfaceVariant = colors.card,
            onSurfaceVariant = colors.secondaryText,
            outline = colors.divider,
            error = colors.error,
            onError = colors.background
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            secondary = colors.success,
            onSecondary = Color.White,
            tertiary = colors.chartBudget,
            background = colors.background,
            onBackground = colors.primaryText,
            surface = colors.surface,
            onSurface = colors.primaryText,
            surfaceVariant = colors.card,
            onSurfaceVariant = colors.secondaryText,
            outline = colors.divider,
            error = colors.error,
            onError = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.background.toArgb()
            
            val windowInsetsController = WindowCompat.getInsetsController(window, view)
            windowInsetsController.isAppearanceLightStatusBars = !colors.isDark
            windowInsetsController.isAppearanceLightNavigationBars = !colors.isDark
        }
    }

    CompositionLocalProvider(LocalSolioColors provides colors) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = getTypography(font.fontFamily),
            content = content
        )
    }
}
