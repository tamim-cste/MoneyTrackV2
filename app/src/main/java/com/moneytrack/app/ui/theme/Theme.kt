package com.moneytrack.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ExpenseRed = Color(0xFFDC2626)
val CreditGreen = Color(0xFF16A34A)
val WarnAmber = Color(0xFFF59E0B)

private val Light = lightColorScheme(
    primary = Color(0xFF0F766E), onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1), onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF475569), background = Color(0xFFF6F8FA),
    surface = Color.White, surfaceVariant = Color(0xFFE5E9EE), error = ExpenseRed
)
private val Dark = darkColorScheme(
    primary = Color(0xFF5EEAD4), onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A), onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFFCBD5E1), background = Color(0xFF0F1417),
    surface = Color(0xFF181E22), surfaceVariant = Color(0xFF2A3238), error = Color(0xFFF87171)
)

@Composable
fun MoneyTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Typography(), content = content)
}
