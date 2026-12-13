package org.hatirlatici.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.hatirlatici.R

/** "Gece" design: true black ground, one orange accent. Always dark, whatever the phone's setting. */
object Gece {
    val Black = Color(0xFF0B0B0C)
    val Surface = Color(0xFF17171A)
    val SurfaceHigh = Color(0xFF1F1F23)
    val Pill = Color(0xFF26262B)
    val Line = Color(0xFF2A2A30)
    val Line2 = Color(0xFF3A3A42)
    val Text = Color(0xFFF4F4F5)
    val Muted = Color(0xFFA1A1AA)
    val Orange = Color(0xFFFF8A1F)
    val OnOrange = Black
    val NavBg = Color(0xFF111113)
    val Danger = Color(0xFFFF6B6B)
}

val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private val Scheme = darkColorScheme(
    primary = Gece.Orange,
    onPrimary = Gece.OnOrange,
    primaryContainer = Color(0xFF3A2208),
    onPrimaryContainer = Color(0xFFFFD2A8),
    secondary = Gece.Orange,
    onSecondary = Gece.OnOrange,
    secondaryContainer = Gece.Orange,
    onSecondaryContainer = Gece.OnOrange,
    tertiary = Gece.Orange,
    onTertiary = Gece.OnOrange,
    background = Gece.Black,
    onBackground = Gece.Text,
    surface = Gece.Black,
    onSurface = Gece.Text,
    surfaceVariant = Gece.Surface,
    onSurfaceVariant = Gece.Muted,
    surfaceContainerLowest = Gece.Black,
    surfaceContainerLow = Gece.Surface,
    surfaceContainer = Gece.Surface,
    surfaceContainerHigh = Gece.SurfaceHigh,
    surfaceContainerHighest = Gece.Pill,
    surfaceBright = Gece.Pill,
    outline = Gece.Line2,
    outlineVariant = Gece.Line,
    error = Gece.Danger,
    onError = Gece.Black,
    errorContainer = Color(0xFF3A1414),
    onErrorContainer = Color(0xFFFFD6D6),
    inverseSurface = Gece.Text,
    inverseOnSurface = Gece.Black,
    inversePrimary = Color(0xFF8A4300),
)

private fun TextStyle.inter() = copy(fontFamily = Inter)
private fun TextStyle.grotesk() = copy(fontFamily = SpaceGrotesk)

private val Base = Typography()
private val Type = Typography(
    displayLarge = Base.displayLarge.grotesk().copy(fontWeight = FontWeight.Bold),
    displayMedium = Base.displayMedium.grotesk().copy(fontWeight = FontWeight.Bold),
    displaySmall = Base.displaySmall.grotesk().copy(fontWeight = FontWeight.Bold),
    headlineLarge = Base.headlineLarge.grotesk().copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em),
    headlineMedium = Base.headlineMedium.grotesk().copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em),
    headlineSmall = Base.headlineSmall.grotesk().copy(fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.grotesk().copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.inter().copy(fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.inter().copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.inter(),
    bodyMedium = Base.bodyMedium.inter(),
    bodySmall = Base.bodySmall.inter(),
    labelLarge = Base.labelLarge.inter().copy(fontWeight = FontWeight.SemiBold),
    labelMedium = Base.labelMedium.inter().copy(fontWeight = FontWeight.SemiBold),
    labelSmall = Base.labelSmall.inter(),
)

/** Big screen title, as in the design ("Bugün", "Hatırlatmalar"). */
val ScreenTitle = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 34.sp, letterSpacing = (-0.02).em)

private val GeceShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HatirlaticiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Type, shapes = GeceShapes, content = content)
}
