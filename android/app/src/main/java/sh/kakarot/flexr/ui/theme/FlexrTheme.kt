package sh.kakarot.flexr.ui.theme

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
import sh.kakarot.flexr.R

object FlexrColors {
    val Ground = Color(0xFF0E1014)
    val Surface = Color(0xFF16191E)
    val SurfaceNested = Color(0xFF1E2229)
    val Hairline = Color(0xFF26292E)
    val Ink = Color(0xFFF2F3F5)
    val InkSecondary = Color(0xFF9EA3AB)
    val InkMuted = Color(0xFF6E747E)
    val Mint = Color(0xFF0D946C)
    val MintBright = Color(0xFF2CB386)
    val MintTint = Color(0x240D946C)
    val Coral = Color(0xFFD9484D)
    val CoralTint = Color(0x26D9484D)
    val Amber = Color(0xFFD9822B)
    val AmberTint = Color(0x24D9822B)
}

val SchibstedFont = FontFamily(
    Font(R.font.schibsted_grotesk, FontWeight.Normal),
    Font(R.font.schibsted_grotesk, FontWeight.Medium),
    Font(R.font.schibsted_grotesk, FontWeight.SemiBold),
    Font(R.font.schibsted_grotesk, FontWeight.Bold),
)

val JetBrainsMonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

private val FlexrColorScheme = darkColorScheme(
    primary = FlexrColors.Mint,
    onPrimary = FlexrColors.Ink,
    secondary = FlexrColors.SurfaceNested,
    onSecondary = FlexrColors.Ink,
    background = FlexrColors.Ground,
    onBackground = FlexrColors.Ink,
    surface = FlexrColors.Surface,
    onSurface = FlexrColors.Ink,
    surfaceVariant = FlexrColors.SurfaceNested,
    onSurfaceVariant = FlexrColors.InkSecondary,
    outline = FlexrColors.Hairline,
    error = FlexrColors.Coral,
    onError = FlexrColors.Ink,
)

private val FlexrTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = SchibstedFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum",
    ),
    titleLarge = TextStyle(
        fontFamily = SchibstedFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontFamily = SchibstedFont,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
    ),
    bodyLarge = TextStyle(
        fontFamily = SchibstedFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
    ),
    bodyMedium = TextStyle(
        fontFamily = SchibstedFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum",
    ),
    bodySmall = TextStyle(
        fontFamily = SchibstedFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
    labelLarge = TextStyle(
        fontFamily = SchibstedFont,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun FlexrTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FlexrColorScheme,
        typography = FlexrTypography,
        content = content,
    )
}
