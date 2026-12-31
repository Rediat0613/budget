@file:OptIn(ExperimentalTextApi::class)

package app.budget.et

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ThemeChoice(val label: String) { SYSTEM("Same as phone"), LIGHT("Light"), DARK("Dark") }

/**
 * Green means something to tap, red means a problem, and the other colours belong to the categories
 * (see Dye.kt). Everything else is black on white, or white on black in the dark theme.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B5D45), onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EADF), onPrimaryContainer = Color(0xFF0A3B2C),
    secondary = Color(0xFF4A5A52), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5EADF), onSecondaryContainer = Color(0xFF0A3B2C),
    tertiary = Color(0xFF0B5D45), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5EADF), onTertiaryContainer = Color(0xFF0A3B2C),
    background = Color(0xFFF4F6F4), onBackground = Color(0xFF17201C),
    surface = Color(0xFFF4F6F4), onSurface = Color(0xFF17201C), surfaceTint = Color(0xFF0B5D45),
    surfaceVariant = Color(0xFFE4E9E5), onSurfaceVariant = Color(0xFF56625B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE4E9E5),
    outline = Color(0xFF7C8881), outlineVariant = Color(0xFFCBD3CD),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDB), onErrorContainer = Color(0xFF7A1710),
    inverseSurface = Color(0xFF17201C), inverseOnSurface = Color.White, inversePrimary = Color(0xFF8AD7B8),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AD7B8), onPrimary = Color(0xFF06301F),
    primaryContainer = Color(0xFF274638), onPrimaryContainer = Color(0xFFD5EADF),
    secondary = Color(0xFFB5C2BA), onSecondary = Color(0xFF101412),
    secondaryContainer = Color(0xFF274638), onSecondaryContainer = Color(0xFFD5EADF),
    tertiary = Color(0xFF8AD7B8), onTertiary = Color(0xFF06301F),
    tertiaryContainer = Color(0xFF274638), onTertiaryContainer = Color(0xFFD5EADF),
    background = Color(0xFF101412), onBackground = Color(0xFFE8EDE9),
    surface = Color(0xFF101412), onSurface = Color(0xFFE8EDE9), surfaceTint = Color(0xFF8AD7B8),
    surfaceVariant = Color(0xFF313A35), onSurfaceVariant = Color(0xFFA6B2AB),
    surfaceContainerLowest = Color(0xFF1B211E), surfaceContainerLow = Color(0xFF1B211E),
    surfaceContainer = Color(0xFF171C19), surfaceContainerHigh = Color(0xFF232A26),
    surfaceContainerHighest = Color(0xFF313A35),
    outline = Color(0xFF7F8C85), outlineVariant = Color(0xFF3B4540),
    error = Color(0xFFFF9184), onError = Color(0xFF4A0D08),
    errorContainer = Color(0xFF5C1D17), onErrorContainer = Color(0xFFFFDAD5),
    inverseSurface = Color(0xFFE8EDE9), inverseOnSurface = Color(0xFF101412), inversePrimary = Color(0xFF0B5D45),
)

/** The card with the month's total. White text on it, in both themes. */
internal val TotalCard = Color(0xFF0B5D45)
internal val TotalCardOver = Color(0xFF96281C)

private fun face(weight: Int) =
    Font(R.font.familjen_grotesk, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

private val Grotesk = FontFamily(face(400), face(500), face(600), face(700))

private fun style(size: Int, line: Int, weight: Int, spacing: Float = 0f) = TextStyle(
    fontFamily = Grotesk, fontSize = size.sp, lineHeight = line.sp,
    fontWeight = FontWeight(weight), letterSpacing = spacing.sp,
)

private val Type = Typography(
    displayLarge = style(56, 60, 700, -1.5f), displayMedium = style(44, 48, 700, -1f), displaySmall = style(34, 40, 700, -.5f),
    headlineLarge = style(30, 36, 700, -.3f), headlineMedium = style(26, 32, 700, -.2f), headlineSmall = style(22, 28, 600),
    titleLarge = style(20, 26, 600), titleMedium = style(17, 24, 600), titleSmall = style(15, 20, 600),
    bodyLarge = style(17, 24, 400), bodyMedium = style(15, 22, 400), bodySmall = style(14, 19, 400),
    labelLarge = style(16, 20, 600), labelMedium = style(14, 18, 500), labelSmall = style(12, 16, 500),
)

@Composable
fun BudgetTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
    typography = Type,
    shapes = Shapes(
        extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(18.dp), extraLarge = RoundedCornerShape(24.dp),
    ),
    content = content,
)
