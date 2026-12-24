package app.macrolog.ui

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
import kotlin.random.Random

private data class ChalkParticle(
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val colorIndex: Int,
)

/** Lightweight chalk-dust confetti burst triggered when hitting a daily protein or calorie goal. */
@Composable
fun ChalkConfetti(
    burstKey: Int,
    modifier: Modifier = Modifier,
) {
    if (burstKey <= 0) return
    val p = LocalPalette.current
    val progress = remember(burstKey) { Animatable(0f) }
    val particles = remember(burstKey) {
        val r = Random(burstKey * 97 + 13)
        List(44) {
            ChalkParticle(
                vx = (r.nextFloat() - 0.5f) * 520f,
                vy = -r.nextFloat() * 440f - 140f,
                radius = 3f + r.nextFloat() * 4.5f,
                colorIndex = r.nextInt(4),
            )
        }
    }
    LaunchedEffect(burstKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1250, easing = LinearEasing))
    }
    val t = progress.value
    if (t >= 1f) return
    val colors = listOf(p.carbs, p.protein, p.fat, p.ink)
    Canvas(modifier.fillMaxSize()) {
        val ox = size.width * 0.72f
        val oy = size.height * 0.18f
        val alpha = (1f - t).coerceIn(0f, 1f)
        particles.forEach { pt ->
            val x = ox + pt.vx * t
            val y = oy + pt.vy * t + 560f * t * t
            drawCircle(
                color = colors[pt.colorIndex].copy(alpha = alpha),
                radius = pt.radius * density * (0.65f + 0.35f * alpha),
                center = Offset(x, y),
            )
        }
    }
}
