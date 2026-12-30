package com.myday.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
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
import com.myday.app.R

val Mint = Color(0xFFC1E1C1)
val Leaf = Color(0xFF7DB586)
val EmptyCell = Color(0xFFE4E4E4)
val GoalPink = Color(0xFFE3B5DB)
val IconGrey = Color(0xFF7A7A7A)
val Ink = Color(0xFF222222)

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

private val Colors = lightColorScheme(
    primary = Color(0xFF3A7348),
    onPrimary = Color.White,
    primaryContainer = Mint,
    onPrimaryContainer = Color(0xFF14351D),
    secondary = Color(0xFF4F6B54),
    secondaryContainer = Color(0xFFE2F1E2),
    onSecondaryContainer = Color(0xFF14351D),
    background = Color(0xFFF8F8F8),
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF1F1F1),
    onSurfaceVariant = Color(0xFF5C5C5C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF1F1F1),
    outline = Color(0xFF8A8A8A),
    outlineVariant = Color(0xFFE4E4E4),
)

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
fun MyDayTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = Colors,
    typography = Typography().withFont(NunitoSans),
    shapes = Shapes(medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp)),
    content = content,
)
