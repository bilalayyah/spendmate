package com.spendmate.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// SpendMate brand: deep money green + warm amber accent on clean neutrals.
private val GreenPrimary = Color(0xFF2E7D32)
private val GreenDark = Color(0xFF1B5E20)
private val GreenLight = Color(0xFFA5D6A7)
private val AmberAccent = Color(0xFFFF8F00)
private val OrangeWarn = Color(0xFFEF6C00)
private val RedOver = Color(0xFFC62828)
private val DarkRedOver = Color(0xFF7F0000)

private val LightScheme = lightColorScheme(
    primary = GreenPrimary,
    onPrimary = Color.White,
    primaryContainer = GreenLight,
    secondary = AmberAccent,
    tertiary = GreenDark,
    surface = Color(0xFFFAFAF7),
    onSurface = Color(0xFF1C1B1F)
)

private val DarkScheme = darkColorScheme(
    primary = GreenLight,
    onPrimary = Color(0xFF0B2E0D),
    primaryContainer = GreenDark,
    secondary = AmberAccent,
    tertiary = GreenLight,
    surface = Color(0xFF121212),
    onSurface = Color(0xFFEDEDEA)
)

@Composable
fun SpendMateTheme(
    themeMode: String = "SYSTEM",
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        content = content
    )
}

fun statusColor(status: com.spendmate.app.domain.BudgetStatus): Color = when (status) {
    com.spendmate.app.domain.BudgetStatus.GREEN -> Color(0xFF2E7D32)
    com.spendmate.app.domain.BudgetStatus.ORANGE -> OrangeWarn
    com.spendmate.app.domain.BudgetStatus.RED -> RedOver
    com.spendmate.app.domain.BudgetStatus.DARK_RED -> DarkRedOver
}
