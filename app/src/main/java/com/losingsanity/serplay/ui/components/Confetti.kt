package com.losingsanity.serplay.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class Piece(random: Random) {
    val x = random.nextFloat()
    val delay = random.nextFloat() * 0.35f
    val sway = random.nextFloat() * 2 * PI.toFloat()
    val spin = random.nextInt(-540, 540).toFloat()
    val width = random.nextInt(5, 11)
    val height = random.nextInt(4, 9)
    val color = listOf(0xFF7DB586, 0xFFC1E1C1, 0xFFFFF59D, 0xFFF8BBD0, 0xFFFFA597).random(random)
}

@Composable
fun Confetti(onFinished: () -> Unit) {
    val pieces = remember { List(140) { Piece(Random) } }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        time.animateTo(1f, tween(3500, easing = LinearEasing))
        onFinished()
    }
    Canvas(Modifier.fillMaxSize()) {
        pieces.forEach { p ->
            val t = ((time.value - p.delay) / (1 - p.delay)).coerceAtLeast(0f)
            if (t == 0f) return@forEach
            val piece = Size(p.width.dp.toPx(), p.height.dp.toPx())
            val centre = Offset(
                p.x * size.width + sin(t * 8 + p.sway) * 16.dp.toPx(),
                t * t * 0.4f * size.height + t * 0.75f * size.height - 20.dp.toPx(),
            )
            rotate(p.spin * t, centre) {
                drawRect(
                    Color(p.color),
                    centre - Offset(piece.width / 2, piece.height / 2),
                    piece,
                    alpha = ((1 - t) * 4).coerceIn(0f, 1f),
                )
            }
        }
    }
}
