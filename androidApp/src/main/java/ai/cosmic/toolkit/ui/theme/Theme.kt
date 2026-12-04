package ai.cosmic.toolkit.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object CosmicColors {
    val Background = Color(0xFF050914)
    val DeepNavy = Color(0xFF0B1322)
    val Surface = Color(0xFF0F192B)
    val CharcoalCard = Color(0xFF131F33)
    val CardElevated = Color(0xFF182740)
    val Border = Color(0xFF1E314E)
    val BorderFocused = Color(0xFF2B7CE6)

    val ElectricBlue = Color(0xFF168BFF)
    val ElectricBlueDim = Color(0xFF0E4585)
    val CyanHighlight = Color(0xFF24C8FF)
    val CyanSoft = Color(0xFF11354D)
    val VioletAccent = Color(0xFF8465FF)
    val VioletSoft = Color(0xFF231C4A)

    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFF8E9FB8)
    val TextTertiary = Color(0xFF637692)

    val Success = Color(0xFF20D878)
    val SuccessSoft = Color(0xFF0F2D27)
    val Warning = Color(0xFFF5B74F)
    val WarningSoft = Color(0xFF312612)
    val Error = Color(0xFFF26D7D)
    val ErrorSoft = Color(0xFF341822)
}

object CosmicSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
}

private val CosmicDarkColorScheme = darkColorScheme(
    primary = CosmicColors.ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = CosmicColors.ElectricBlueDim,
    onPrimaryContainer = CosmicColors.TextPrimary,
    secondary = CosmicColors.CyanHighlight,
    onSecondary = CosmicColors.Background,
    secondaryContainer = CosmicColors.CyanSoft,
    onSecondaryContainer = CosmicColors.TextPrimary,
    tertiary = CosmicColors.VioletAccent,
    onTertiary = Color.White,
    background = CosmicColors.Background,
    onBackground = CosmicColors.TextPrimary,
    surface = CosmicColors.Surface,
    onSurface = CosmicColors.TextPrimary,
    surfaceVariant = CosmicColors.CharcoalCard,
    onSurfaceVariant = CosmicColors.TextSecondary,
    outline = CosmicColors.Border,
    outlineVariant = Color(0xFF17263D),
    error = CosmicColors.Error,
    onError = Color.White,
    errorContainer = CosmicColors.ErrorSoft,
    onErrorContainer = Color(0xFFFFD9DE)
)

private val CosmicTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp
    )
)

private val CosmicShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CosmicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CosmicDarkColorScheme,
        typography = CosmicTypography,
        shapes = CosmicShapes,
        content = content
    )
}
