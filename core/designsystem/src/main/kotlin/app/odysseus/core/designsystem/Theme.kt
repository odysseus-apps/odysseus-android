package app.odysseus.core.designsystem

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Monochrome: black, white, greys. Interventions invert (white screen). No accent colour. */
object Palette {
    val Void = Color(0xFF000000)
    val Hull = Color(0xFF111214)
    val Rope = Color(0xFF2F3336)
    val Fog = Color(0xFF71767B)
    val Mist = Color(0xFFA6ABB0)
    val Foam = Color(0xFFFFFFFF)
}

@OptIn(ExperimentalTextApi::class)
private fun inter(weight: Int) = Font(R.font.inter_variable, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

@OptIn(ExperimentalTextApi::class)
val Inter = FontFamily(inter(400), inter(500), inter(600), inter(800))
val PlexArabic = FontFamily(Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal), Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold))

private fun typography(f: FontFamily) = Typography(
    displaySmall = TextStyle(fontFamily = f, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.02).em),
    headlineMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.02).em),
    titleMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = f, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = f, fontWeight = FontWeight.Bold, fontSize = 15.sp),
    labelSmall = TextStyle(fontFamily = f, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.28.em),
)

/** True when the app runs in Arabic (RTL, IBM Plex Sans Arabic). */
val LocalArabic = staticCompositionLocalOf { false }

@Composable
fun OdysseusTheme(arabic: Boolean = false, inverted: Boolean = false, content: @Composable () -> Unit) {
    val bg = if (inverted) Palette.Foam else Palette.Void
    val fg = if (inverted) Palette.Void else Palette.Foam
    val colors = darkColorScheme(
        primary = fg, onPrimary = bg, background = bg, onBackground = fg, surface = if (inverted) Palette.Foam else Palette.Hull,
        onSurface = fg, outline = Palette.Rope, onSurfaceVariant = Palette.Fog, secondary = Palette.Mist, error = fg, onError = bg,
    )
    CompositionLocalProvider(LocalArabic provides arabic) {
        MaterialTheme(colorScheme = colors, typography = typography(if (arabic) PlexArabic else Inter)) {
            // Text without an explicit colour must be readable on our background (it defaulted to black on black).
            CompositionLocalProvider(LocalContentColor provides fg, content = content)
        }
    }
}
