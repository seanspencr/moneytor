package com.diggeysoft.moneytor.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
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
import com.diggeysoft.moneytor.domain.model.ThemeMode

@Immutable
data class MoneytorSemanticColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val budgetSafe: Color,
    val budgetWarning: Color,
    val budgetOver: Color,
    val cardBorder: Color,
    val mutedText: Color,
    val elevatedSurface: Color,
)

private val LightSemanticColors = MoneytorSemanticColors(
    income = Color(0xFF059669),
    incomeContainer = Color(0xFFD1FAE5),
    expense = Color(0xFFDC2626),
    expenseContainer = Color(0xFFFEE2E2),
    budgetSafe = Color(0xFF059669),
    budgetWarning = Color(0xFFD97706),
    budgetOver = Color(0xFFDC2626),
    cardBorder = Color(0xFFE2E8F0),
    mutedText = Color(0xFF64748B),
    elevatedSurface = Color(0xFFFFFFFF),
)

private val DarkSemanticColors = MoneytorSemanticColors(
    income = Color(0xFF34D399),
    incomeContainer = Color(0xFF064E3B),
    expense = Color(0xFFF87171),
    expenseContainer = Color(0xFF450A0A),
    budgetSafe = Color(0xFF34D399),
    budgetWarning = Color(0xFFFBBF24),
    budgetOver = Color(0xFFF87171),
    cardBorder = Color(0xFF1F2D2A),
    mutedText = Color(0xFF94A3B8),
    elevatedSurface = Color(0xFF131D1B),
)

val LocalMoneytorColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFF0D9488),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = Color(0xFFD97706),
    onTertiary = Color(0xFFFFFFFF),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    background = Color(0xFFF6F8F7),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF022C22),
    primaryContainer = Color(0xFF065F46),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    background = Color(0xFF0B1110),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF131D1B),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1B2825),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF2D3F3B),
)

private val MoneytorTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontFeatureSettings = "tnum",
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = "tnum",
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum",
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun MoneytorTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val semanticColors = if (isDark) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalMoneytorColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MoneytorTypography,
            content = content,
        )
    }
}

object MoneytorThemeTokens {
    val colors: MoneytorSemanticColors
        @Composable get() = LocalMoneytorColors.current
}

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")
