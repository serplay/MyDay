package com.losingsanity.serplay.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.losingsanity.serplay.R

val Mint = Color(0xFFC1E1C1)
val Leaf = Color(0xFF7DB586)
val GoalPink = Color(0xFFE3B5DB)
private val DarkInk = Color(0xFF222222)

// Roles shared by every drawing, so both themes come from the colour schemes below.
val EmptyCell: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
val IconGrey: Color @Composable get() = MaterialTheme.colorScheme.outline
val Ink: Color @Composable get() = MaterialTheme.colorScheme.onSurface
val MutedInk: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val FaintLine: Color @Composable get() = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
val isDark: Boolean @Composable get() = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/** Lightens the few near-black category colours that would vanish on dark cards. */
fun Color.visibleOn(dark: Boolean): Color = if (dark && luminance() < 0.02f) lerp(this, Color.White, 0.4f) else this

/** Text colour for a day number drawn on [fill]. */
fun inkOn(fill: Color): Color = if (fill.luminance() < 0.18f) Color.White else DarkInk

/** Colours offered for categories. */
val Palette: List<Long> = listOf(
    0xFF7DB586, 0xFFC1E8C4, 0xFFCBFFB0, 0xFFB9FFEC, 0xFFB5F5EC, 0xFF4DB6AC,
    0xFFFFF7A1, 0xFFFFE066, 0xFFFFC45E, 0xFFFFBC91, 0xFFFF9F6B, 0xFFC49A7A,
    0xFFFFA597, 0xFFFF8577, 0xFFFF4560, 0xFFFF5C93, 0xFFFFB8CC, 0xFFFFDCE3,
    0xFFFFA0FA, 0xFFFFB3FF, 0xFFF0A3FF, 0xFFD66BFF, 0xFFB400FF, 0xFF7E6BD9,
    0xFFB8AEFF, 0xFFD0C9FF, 0xFF849BFF, 0xFF8FD0FF, 0xFFC7E4FF, 0xFF1B0A24,
)

@OptIn(ExperimentalTextApi::class)
private fun nunito(weight: FontWeight) = Font(
    R.font.nunito_sans,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val NunitoSans = FontFamily(
    nunito(FontWeight.Normal),
    nunito(FontWeight.Medium),
    nunito(FontWeight.SemiBold),
    nunito(FontWeight.Bold),
)

val LightColors = lightColorScheme(
    primary = Color(0xFF3A7348),
    onPrimary = Color.White,
    primaryContainer = Mint,
    onPrimaryContainer = Color(0xFF14351D),
    secondary = Color(0xFF4F6B54),
    secondaryContainer = Color(0xFFE2F1E2),
    onSecondaryContainer = Color(0xFF14351D),
    background = Color(0xFFF8F8F8),
    onBackground = DarkInk,
    surface = Color.White,
    onSurface = DarkInk,
    surfaceVariant = Color(0xFFF1F1F1),
    onSurfaceVariant = Color(0xFF5C5C5C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF1F1F1),
    outline = Color(0xFF7A7A7A),
    outlineVariant = Color(0xFFE4E4E4),
    inverseSurface = DarkInk,
    inverseOnSurface = Color.White,
)

val DarkColors = darkColorScheme(
    primary = Color(0xFF9AD3A4),
    onPrimary = Color(0xFF0E2B16),
    primaryContainer = Color(0xFF2F5439),
    onPrimaryContainer = Color(0xFFD3EFD6),
    secondary = Color(0xFFB3CCB7),
    secondaryContainer = Color(0xFF334A38),
    onSecondaryContainer = Color(0xFFD3EFD6),
    background = Color(0xFF111311),
    onBackground = Color(0xFFE7EAE6),
    surface = Color(0xFF1B1E1B),
    onSurface = Color(0xFFE7EAE6),
    surfaceVariant = Color(0xFF2A2E2A),
    onSurfaceVariant = Color(0xFFB3B9B3),
    surfaceContainerLowest = Color(0xFF151815),
    surfaceContainerLow = Color(0xFF1F231F),
    surfaceContainer = Color(0xFF242824),
    surfaceContainerHigh = Color(0xFF2A2F2A),
    surfaceContainerHighest = Color(0xFF343A34),
    outline = Color(0xFF949B94),
    outlineVariant = Color(0xFF353A35),
    inverseSurface = Color(0xFFE7EAE6),
    inverseOnSurface = Color(0xFF1B1E1B),
    inversePrimary = Color(0xFF3A7348),
)

/** Blend of both schemes, for a soft change instead of a flash when the theme is switched. */
private fun blend(a: ColorScheme, b: ColorScheme, t: Float): ColorScheme {
    fun mix(role: (ColorScheme) -> Color) = lerp(role(a), role(b), t)
    return (if (t < 0.5f) a else b).copy(
        primary = mix { it.primary },
        onPrimary = mix { it.onPrimary },
        primaryContainer = mix { it.primaryContainer },
        onPrimaryContainer = mix { it.onPrimaryContainer },
        secondaryContainer = mix { it.secondaryContainer },
        onSecondaryContainer = mix { it.onSecondaryContainer },
        background = mix { it.background },
        onBackground = mix { it.onBackground },
        surface = mix { it.surface },
        onSurface = mix { it.onSurface },
        onSurfaceVariant = mix { it.onSurfaceVariant },
        surfaceContainerHighest = mix { it.surfaceContainerHighest },
        outline = mix { it.outline },
        outlineVariant = mix { it.outlineVariant },
    )
}

private fun Typography.withFont(font: FontFamily): Typography {
    fun TextStyle.f() = copy(fontFamily = font)
    return Typography(
        displayLarge.f(), displayMedium.f(), displaySmall.f(),
        headlineLarge.f(), headlineMedium.f(), headlineSmall.f(),
        titleLarge.f(), titleMedium.f(), titleSmall.f(),
        bodyLarge.f(), bodyMedium.f(), bodySmall.f(),
        labelLarge.f(), labelMedium.f(), labelSmall.f(),
    )
}

@Composable
fun MyDayTheme(dark: Boolean, content: @Composable () -> Unit) {
    val mix by animateFloatAsState(if (dark) 1f else 0f, tween(350), label = "theme")
    MaterialTheme(
        colorScheme = when (mix) {
            0f -> LightColors
            1f -> DarkColors
            else -> blend(LightColors, DarkColors, mix)
        },
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

private val AppTypography = Typography().withFont(NunitoSans)
private val AppShapes = Shapes(medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp))
