package com.example.dailycalculator.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dailycalculator.R

/** Large areas use the pale tone; the deeper one is for small things such as keys and selected chips. */
private val PaleSun = Color(0xFFF6E4B5)
private val Sun = Color(0xFFF0D595)
/** Dimmer than [Sun], which would glow against the dark background. */
private val NightSun = Color(0xFFDFC385)
private val Ink = Color(0xFF2B3452)
private val Sky = Color(0xFFF1F4FA)
private val Hibiscus = Color(0xFFB4485B)
private val Ravinala = Color(0xFF33775E)

/** Colours with a meaning in this app that Material has no role for. */
@Immutable
data class BalanceColors(
    /** Top of the main screen while the allowance is above / below the line. */
    val fieldAbove: Color, val fieldBelow: Color, val onField: Color,
    val figureAbove: Color, val figureBelow: Color,
    val stripAbove: Color, val stripBelow: Color,
    /** Strip columns for days before today. */
    val stripAbovePast: Color, val stripBelowPast: Color,
    val income: Color, val spending: Color, val overspending: Color
)

private val lightBalance = BalanceColors(
    fieldAbove = PaleSun, fieldBelow = Color(0xFFF5D0D3), onField = Ink, figureAbove = Ink, figureBelow = Ink,
    stripAbove = Ink, stripBelow = Hibiscus, stripAbovePast = Ink.copy(alpha = .55f), stripBelowPast = Hibiscus.copy(alpha = .55f),
    income = Ravinala, spending = Color(0xFF5C74BD), overspending = Hibiscus
)
private val darkBalance = BalanceColors(
    fieldAbove = Color(0xFF252E4A), fieldBelow = Color(0xFF3D2A3C), onField = Color(0xFFE9ECF6), figureAbove = NightSun, figureBelow = Color(0xFFEFB3BB),
    stripAbove = NightSun, stripBelow = Color(0xFFDE8894), stripAbovePast = Color(0xFFA08C5C), stripBelowPast = Color(0xFFB06C78),
    income = Color(0xFF8CC9AF), spending = Color(0xFF7D92D6), overspending = Color(0xFFD56F80)
)
private val LocalBalanceColors = staticCompositionLocalOf { lightBalance }
val balanceColors: BalanceColors @Composable @ReadOnlyComposable get() = LocalBalanceColors.current

private val lightColors = lightColorScheme(
    primary = Ink, onPrimary = Color.White, primaryContainer = Color(0xFFDCE3F5), onPrimaryContainer = Ink,
    secondary = Color(0xFF7A5700), onSecondary = Color.White, secondaryContainer = Sun, onSecondaryContainer = Ink,
    tertiary = Ravinala, onTertiary = Color.White, tertiaryContainer = Color(0xFFCDEBDF), onTertiaryContainer = Color(0xFF0B3B2A),
    error = Hibiscus, onError = Color.White,
    background = Sky, onBackground = Ink, surface = Sky, onSurface = Ink, surfaceVariant = Color(0xFFE2E7F2), onSurfaceVariant = Color(0xFF56607C),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8FAFD), surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE2E7F2),
    outline = Color(0xFF7B859F), outlineVariant = Color(0xFFCBD3E4), inverseSurface = Ink, inverseOnSurface = Sky, inversePrimary = Sun
)
private val darkColors = darkColorScheme(
    primary = NightSun, onPrimary = Ink, primaryContainer = Color(0xFF35416A), onPrimaryContainer = Color(0xFFE9ECF6),
    secondary = NightSun, onSecondary = Ink, secondaryContainer = Color(0xFF3A4873), onSecondaryContainer = Color(0xFFEBD5A2),
    tertiary = Color(0xFF8CC9AF), onTertiary = Color(0xFF07301F), tertiaryContainer = Color(0xFF1E4C3B), onTertiaryContainer = Color(0xFFCDEBDF),
    error = Color(0xFFEB9AA6), onError = Color(0xFF4A0717),
    background = Color(0xFF141A2E), onBackground = Color(0xFFE9ECF6), surface = Color(0xFF141A2E), onSurface = Color(0xFFE9ECF6),
    surfaceVariant = Color(0xFF2B3557), onSurfaceVariant = Color(0xFFAAB4D0),
    surfaceContainerLowest = Color(0xFF0F1424), surfaceContainerLow = Color(0xFF19203A), surfaceContainer = Color(0xFF1D2542),
    surfaceContainerHigh = Color(0xFF232C4D), surfaceContainerHighest = Color(0xFF2B3557),
    outline = Color(0xFF7F8AAB), outlineVariant = Color(0xFF38436A), inverseSurface = Color(0xFFE9ECF6), inverseOnSurface = Ink, inversePrimary = Ink
)

@OptIn(ExperimentalTextApi::class)
private fun family(font: Int, vararg weights: Int) = FontFamily(weights.map {
    Font(font, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
})
private val textFamily = family(R.font.sofia_sans_semi_condensed, 400, 500, 600, 700)
private val figureFamily = family(R.font.sofia_sans_extra_condensed, 800)

/** Ariary amounts are long, so money uses the extra condensed cut to stay large on one line. */
val figureStyle = TextStyle(fontFamily = figureFamily, fontWeight = FontWeight.ExtraBold)

private fun text(size: Int, line: Int, weight: Int) =
    TextStyle(fontFamily = textFamily, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight))
private val typography = Typography(
    displayLarge = text(57, 60, 700), displayMedium = text(45, 48, 700), displaySmall = text(36, 40, 700),
    headlineLarge = text(34, 38, 700), headlineMedium = text(30, 34, 700), headlineSmall = text(25, 30, 700),
    titleLarge = text(22, 27, 700), titleMedium = text(18, 23, 600), titleSmall = text(16, 20, 600),
    bodyLarge = text(18, 25, 400), bodyMedium = text(16, 22, 400), bodySmall = text(15, 20, 400),
    labelLarge = text(16, 20, 600), labelMedium = text(14, 17, 600), labelSmall = text(13, 16, 500)
)

@Composable
fun DailyBalanceTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBalanceColors provides if (dark) darkBalance else lightBalance) {
        MaterialTheme(
            colorScheme = if (dark) darkColors else lightColors, typography = typography,
            shapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(20.dp)),
            content = content
        )
    }
}
