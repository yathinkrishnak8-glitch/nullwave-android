package dev.nullwave.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.nullwave.app.R

val PlusJakartaDisplay = FontFamily(
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

val InterBody = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_regular, FontWeight.Medium)
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium)
)

object NullwaveColors {
    val AmoledBlack = Color(0xFF000000)
    // Gemini-style inverted tonal depth for modal sheets
    val SheetBackdrop = Color(0xFF151619)
    val CardDeep = Color(0xFF0B0C0E)
    val SurfaceCard = Color(0xFF131417)
    val SurfaceElevated = Color(0xFF1C1E23)
    val SurfacePill = Color(0xFF18191E)
    val BorderSubtle = Color(0xFF272A32)
    val Hairline = Color(0x14FFFFFF)
    val TextPrimary = Color(0xFFF2F3F5)
    val TextSecondary = Color(0xFF989DA8)
    val TextMuted = Color(0xFF626773)
    val AccentIndigo = Color(0xFF7480FF)
    val AccentViolet = Color(0xFF9B7BF7)
    val AccentCyan = Color(0xFF4CC2FF)
    val AccentIndigoContainer = Color(0xFF24284D)
    val ErrorRed = Color(0xFFF87171)
    val SuccessGreen = Color(0xFF34D399)
    val WarningAmber = Color(0xFFFBBF24)
}

private val NullwaveDarkColorScheme = darkColorScheme(
    primary = NullwaveColors.AccentIndigo,
    onPrimary = Color(0xFF0B0C14),
    primaryContainer = NullwaveColors.AccentIndigoContainer,
    onPrimaryContainer = NullwaveColors.TextPrimary,
    secondary = NullwaveColors.TextSecondary,
    onSecondary = Color(0xFF101218),
    background = NullwaveColors.AmoledBlack,
    onBackground = NullwaveColors.TextPrimary,
    surface = NullwaveColors.CardDeep,
    onSurface = NullwaveColors.TextPrimary,
    surfaceVariant = NullwaveColors.SurfaceElevated,
    onSurfaceVariant = NullwaveColors.TextSecondary,
    outline = NullwaveColors.BorderSubtle,
    error = NullwaveColors.ErrorRed,
    onError = Color(0xFF1A0707)
)

val NullwaveTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterBody,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterBody,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterBody,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Normal,
        fontSize = 10.5.sp,
        lineHeight = 14.sp
    )
)

fun parseHexColor(hex: String, fallback: Color = NullwaveColors.AccentIndigo): Color {
    return try {
        val cleaned = hex.removePrefix("#")
        val value = cleaned.toLong(16)
        Color((0xFF000000L or value).toInt())
    } catch (_: Exception) {
        fallback
    }
}

@Composable
fun NullwaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NullwaveDarkColorScheme,
        typography = NullwaveTypography,
        content = content
    )
}
