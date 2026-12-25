package com.mato0115.smartcashbook.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val PrimaryGreen = Color(0xFF1B6B45)
val PrimaryGreenLight = Color(0xFFD7F2E2)
val BackgroundCream = Color(0xFFFBF8F2)
val ExpenseRed = Color(0xFFB3261E)
val IncomeBlue = Color(0xFF1B5E9E)
val MutedText = Color(0xFF5B5F5A)
val CardSurface = Color(0xFFFFFFFF)
val SoftGray = Color(0xFFEDEAE2)

private val LightColors = lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = Color.White,
    primaryContainer = PrimaryGreenLight,
    onPrimaryContainer = Color(0xFF07341F),
    secondary = Color(0xFF4D6357),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E8DA),
    onSecondaryContainer = Color(0xFF0E1F16),
    background = BackgroundCream,
    onBackground = Color(0xFF1C1C18),
    surface = CardSurface,
    onSurface = Color(0xFF1C1C18),
    surfaceVariant = SoftGray,
    onSurfaceVariant = Color(0xFF3F423E),
    error = ExpenseRed,
    onError = Color.White,
    outline = Color(0xFF72776F)
)

private val AppTypography = Typography(
    displaySmall = TextStyle(fontSize = 31.sp, fontWeight = FontWeight.Bold, lineHeight = 39.sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 33.sp),
    titleLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp),
    titleMedium = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.SemiBold, lineHeight = 29.sp),
    titleSmall = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
    bodyLarge = TextStyle(fontSize = 19.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodySmall = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    labelMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
    labelSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
)

@Composable
fun SmartCashbookTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content
    )
}
