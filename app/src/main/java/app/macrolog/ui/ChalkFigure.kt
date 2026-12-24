package app.macrolog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val FIGURE_STYLES: List<Pair<String, String>> = listOf(
    "lifter" to "Lifter",
    "buff" to "Buff",
    "chef" to "Buddy",
    "badge" to "Emblem",
)

/**
 * Hand-drawn chalk figure that reacts to Training vs. Rest day AND daily progress percentage:
 * <30% ready/hungry · 30-89% fueling/lifting · 90-105% goal nailed (sparkles) · >105% slightly over (sweat drop).
 */
@Composable
fun ChalkFigure(
    style: String,
    training: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    progressPct: Int = 55,
) {
    val p = LocalPalette.current
    val strokeColor = p.ink
    val accent = when {
        progressPct > 105 -> p.fat
        progressPct >= 90 -> p.carbs
        training -> p.carbs
        else -> p.protein
    }

    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 64f
        val mainStroke = Stroke(width = 2.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thinStroke = Stroke(width = 2.0f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val accentStroke = Stroke(width = 3.0f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Goal-nailed sparkles overlay
        if (progressPct in 90..105) {
            drawCircle(p.carbs, radius = 2.2f * s, center = Offset(11f * s, 12f * s))
            drawCircle(p.carbs, radius = 2.0f * s, center = Offset(53f * s, 12f * s))
            drawCircle(p.carbs, radius = 2.4f * s, center = Offset(32f * s, 5f * s))
        }
        // Slightly-over sweat drop
        if (progressPct > 105) {
            val drop = Path().apply {
                moveTo(46f * s, 13f * s)
                quadraticTo(50f * s, 19f * s, 46f * s, 22f * s)
                quadraticTo(42f * s, 19f * s, 46f * s, 13f * s)
                close()
            }
            drawPath(drop, color = p.protein)
        }

        // Hungry/ready universal pose for human figures when below 30%
        if (progressPct < 30 && style != "badge") {
            drawCircle(strokeColor, radius = 5.5f * s, center = Offset(32f * s, 19f * s), style = mainStroke)
            drawLine(strokeColor, Offset(32f * s, 25f * s), Offset(32f * s, 42f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
            drawLine(strokeColor, Offset(21f * s, 33f * s), Offset(32f * s, 30f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
            drawLine(strokeColor, Offset(32f * s, 30f * s), Offset(43f * s, 33f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
            drawLine(strokeColor, Offset(32f * s, 42f * s), Offset(25f * s, 56f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
            drawLine(strokeColor, Offset(32f * s, 42f * s), Offset(39f * s, 56f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
            val rumble = Path().apply {
                moveTo(18f * s, 44f * s)
                quadraticTo(32f * s, 39f * s, 46f * s, 44f * s)
            }
            drawPath(
                rumble,
                color = accent,
                style = Stroke(width = 2.0f * s, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * s, 3f * s))),
            )
            return@Canvas
        }

        // Goal-nailed celebratory flex for human figures
        if (progressPct in 90..105 && style != "badge") {
            drawCircle(strokeColor, radius = 5.5f * s, center = Offset(32f * s, 19f * s), style = mainStroke)
            val torso = Path().apply {
                moveTo(22f * s, 29f * s)
                quadraticTo(32f * s, 26f * s, 42f * s, 29f * s)
                lineTo(39f * s, 44f * s)
                lineTo(25f * s, 44f * s)
                close()
            }
            drawPath(torso, color = strokeColor.copy(alpha = 0.14f))
            drawPath(torso, color = strokeColor, style = mainStroke)
            val leftArm = Path().apply {
                moveTo(22f * s, 29f * s)
                cubicTo(12f * s, 24f * s, 10f * s, 15f * s, 16f * s, 12f * s)
            }
            val rightArm = Path().apply {
                moveTo(42f * s, 29f * s)
                cubicTo(52f * s, 24f * s, 54f * s, 15f * s, 48f * s, 12f * s)
            }
            drawPath(leftArm, color = accent, style = accentStroke)
            drawPath(rightArm, color = accent, style = accentStroke)
            drawLine(strokeColor, Offset(27f * s, 44f * s), Offset(23f * s, 56f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
            drawLine(strokeColor, Offset(37f * s, 44f * s), Offset(41f * s, 56f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
            return@Canvas
        }

        when (style) {
            "buff" -> {
                drawCircle(strokeColor, radius = 6f * s, center = Offset(32f * s, 18f * s), style = mainStroke)
                val torso = Path().apply {
                    moveTo(20f * s, 28f * s)
                    quadraticTo(32f * s, 24f * s, 44f * s, 28f * s)
                    lineTo(40f * s, 44f * s)
                    lineTo(24f * s, 44f * s)
                    close()
                }
                drawPath(torso, color = strokeColor.copy(alpha = 0.12f))
                drawPath(torso, color = strokeColor, style = mainStroke)
                if (training) {
                    val leftArm = Path().apply {
                        moveTo(20f * s, 28f * s)
                        cubicTo(12f * s, 24f * s, 10f * s, 18f * s, 16f * s, 14f * s)
                    }
                    val rightArm = Path().apply {
                        moveTo(44f * s, 28f * s)
                        cubicTo(52f * s, 24f * s, 54f * s, 18f * s, 48f * s, 14f * s)
                    }
                    drawPath(leftArm, color = accent, style = accentStroke)
                    drawPath(rightArm, color = accent, style = accentStroke)
                } else {
                    drawLine(strokeColor, Offset(21f * s, 31f * s), Offset(14f * s, 40f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    drawLine(strokeColor, Offset(43f * s, 31f * s), Offset(50f * s, 40f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    drawLine(accent, Offset(44f * s, 12f * s), Offset(50f * s, 8f * s), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
                    drawLine(accent, Offset(48f * s, 16f * s), Offset(54f * s, 14f * s), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
                }
                drawLine(strokeColor, Offset(26f * s, 44f * s), Offset(22f * s, 56f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(38f * s, 44f * s), Offset(42f * s, 56f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
            }
            "chef" -> {
                drawCircle(strokeColor, radius = 6f * s, center = Offset(32f * s, 24f * s), style = mainStroke)
                val hat = Path().apply {
                    moveTo(24f * s, 19f * s)
                    cubicTo(22f * s, 10f * s, 42f * s, 10f * s, 40f * s, 19f * s)
                }
                drawPath(hat, color = accent, style = mainStroke)
                drawLine(strokeColor, Offset(32f * s, 30f * s), Offset(32f * s, 46f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(32f * s, 34f * s), Offset(20f * s, 38f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(32f * s, 34f * s), Offset(46f * s, 36f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                val bowl = Path().apply {
                    moveTo(12f * s, 39f * s)
                    quadraticTo(20f * s, 48f * s, 28f * s, 39f * s)
                    close()
                }
                drawPath(bowl, color = accent)
                drawPath(bowl, color = strokeColor, style = thinStroke)
                drawLine(accent, Offset(46f * s, 28f * s), Offset(46f * s, 42f * s), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(32f * s, 46f * s), Offset(25f * s, 56f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(32f * s, 46f * s), Offset(39f * s, 56f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
            }
            "badge" -> {
                drawCircle(
                    accent,
                    radius = 22f * s,
                    center = Offset(32f * s, 32f * s),
                    style = Stroke(width = 2.8f * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * s, 4f * s))),
                )
                if (training) {
                    drawLine(strokeColor, Offset(16f * s, 32f * s), Offset(48f * s, 32f * s), strokeWidth = 3f * s, cap = StrokeCap.Round)
                    drawRoundRect(accent, Offset(12f * s, 24f * s), Size(6f * s, 16f * s), CornerRadius(2f * s, 2f * s))
                    drawRoundRect(accent, Offset(46f * s, 24f * s), Size(6f * s, 16f * s), CornerRadius(2f * s, 2f * s))
                } else {
                    val leaf = Path().apply {
                        moveTo(22f * s, 38f * s)
                        cubicTo(22f * s, 22f * s, 42f * s, 18f * s, 44f * s, 22f * s)
                        cubicTo(44f * s, 36f * s, 30f * s, 42f * s, 22f * s, 38f * s)
                        close()
                    }
                    drawPath(leaf, color = strokeColor.copy(alpha = 0.14f))
                    drawPath(leaf, color = strokeColor, style = mainStroke)
                    drawLine(accent, Offset(24f * s, 37f * s), Offset(38f * s, 25f * s), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
                }
            }
            else -> { // "lifter"
                if (training) {
                    drawLine(accent, Offset(8f * s, 18f * s), Offset(56f * s, 18f * s), strokeWidth = 3f * s, cap = StrokeCap.Round)
                    drawRoundRect(accent, Offset(5f * s, 12f * s), Size(5f * s, 12f * s), CornerRadius(1.5f * s, 1.5f * s))
                    drawRoundRect(accent, Offset(54f * s, 12f * s), Size(5f * s, 12f * s), CornerRadius(1.5f * s, 1.5f * s))
                    drawCircle(strokeColor, radius = 5f * s, center = Offset(32f * s, 24f * s), style = mainStroke)
                    val arms = Path().apply {
                        moveTo(20f * s, 18f * s)
                        lineTo(24f * s, 31f * s)
                        lineTo(40f * s, 31f * s)
                        lineTo(44f * s, 18f * s)
                    }
                    drawPath(arms, color = strokeColor, style = mainStroke)
                    drawLine(strokeColor, Offset(32f * s, 31f * s), Offset(32f * s, 44f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    drawLine(strokeColor, Offset(32f * s, 44f * s), Offset(24f * s, 56f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    drawLine(strokeColor, Offset(32f * s, 44f * s), Offset(40f * s, 56f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                } else {
                    drawCircle(strokeColor, radius = 5f * s, center = Offset(30f * s, 18f * s), style = mainStroke)
                    drawLine(strokeColor, Offset(30f * s, 23f * s), Offset(30f * s, 40f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    val stretch = Path().apply {
                        moveTo(30f * s, 28f * s)
                        cubicTo(20f * s, 26f * s, 17f * s, 20f * s, 20f * s, 14f * s)
                    }
                    drawPath(stretch, color = accent, style = mainStroke)
                    drawLine(strokeColor, Offset(30f * s, 28f * s), Offset(42f * s, 33f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    drawLine(strokeColor, Offset(30f * s, 40f * s), Offset(20f * s, 54f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    drawLine(strokeColor, Offset(30f * s, 40f * s), Offset(42f * s, 54f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    drawRoundRect(accent, Offset(44f * s, 29f * s), Size(8f * s, 8f * s), CornerRadius(2f * s, 2f * s), style = thinStroke)
                    val steam = Path().apply {
                        moveTo(47f * s, 25f * s)
                        cubicTo(48f * s, 21f * s, 50f * s, 21f * s, 50f * s, 17f * s)
                    }
                    drawPath(steam, color = accent.copy(alpha = 0.85f), style = thinStroke)
                }
            }
        }
    }
}
