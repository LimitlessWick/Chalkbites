package app.macrolog.ui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.macrolog.R
import kotlin.random.Random

@Immutable
data class Palette(
    val bg: Color, val card: Color, val line: Color, val soft: Color, val mute: Color,
    val ink: Color, val photo: Color, val photoInk: Color, val chip: Color, val chipInk: Color,
    val btn: Color, val btnInk: Color,
)

// Chalk colors for the three macros
val ProteinColor = Color(0xFF8EC5FF)
val CarbsColor = Color(0xFFFFDF7E)
val FatColor = Color(0xFFFF9C88)
val DangerColor = Color(0xFFE5574C)

/** A dark green chalkboard; the same in light and dark mode. */
private val Chalkboard = Palette(
    bg = Color(0xFF233D31), card = Color(0xFF284536), line = Color(0x73F2EFE6), soft = Color(0xFF305241),
    mute = Color(0xFFB4C5B9), ink = Color(0xFFF2EFE6), photo = Color(0xFF284536), photoInk = Color(0xFFCBD8CE),
    chip = Color(0xFF3A5F4C), chipInk = Color(0xFFFFDF7E), btn = Color(0xFFF2EFE6), btnInk = Color(0xFF1E3529),
)

/** Handwritten chalk lettering for text, sketchy capitals for titles. */
val ChalkFont = FontFamily(Font(R.font.patrick_hand))
val ChalkTitleFont = FontFamily(Font(R.font.cabin_sketch_bold, FontWeight.Bold))

val LocalPalette = staticCompositionLocalOf { Chalkboard }

private val ChalkTypography = Typography().let { t ->
    fun TextStyle.chalk() = copy(fontFamily = ChalkFont)
    Typography(
        displayLarge = t.displayLarge.chalk(), displayMedium = t.displayMedium.chalk(), displaySmall = t.displaySmall.chalk(),
        headlineLarge = t.headlineLarge.chalk(), headlineMedium = t.headlineMedium.chalk(), headlineSmall = t.headlineSmall.chalk(),
        titleLarge = t.titleLarge.chalk(), titleMedium = t.titleMedium.chalk(), titleSmall = t.titleSmall.chalk(),
        bodyLarge = t.bodyLarge.chalk(), bodyMedium = t.bodyMedium.chalk(), bodySmall = t.bodySmall.chalk(),
        labelLarge = t.labelLarge.chalk(), labelMedium = t.labelMedium.chalk(), labelSmall = t.labelSmall.chalk(),
    )
}

@Composable
fun MacroTheme(content: @Composable () -> Unit) {
    val p = Chalkboard
    val scheme = darkColorScheme(
        primary = p.ink, onPrimary = p.btnInk, background = p.bg, surface = p.card,
        onBackground = p.ink, onSurface = p.ink, surfaceVariant = p.soft, onSurfaceVariant = p.mute,
        outline = p.line, inverseSurface = p.ink, inverseOnSurface = p.btnInk, inversePrimary = p.bg,
        secondaryContainer = p.soft, onSecondaryContainer = p.ink,
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = ChalkTypography, content = content)
    }
}

// Faint chalk dust: fixed so it doesn't shimmer as the screen redraws.
private val dust: List<Triple<Float, Float, Float>> = Random(7).let { r ->
    List(260) { Triple(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 1.6f) }
}
private val smudges: List<Triple<Float, Float, Float>> = Random(11).let { r ->
    List(7) { Triple(r.nextFloat(), r.nextFloat(), 0.12f + r.nextFloat() * 0.22f) }
}

private val grain: List<Pair<Float, Float>> = Random(23).let { r -> List(2600) { r.nextFloat() to r.nextFloat() } }

/** Punches tiny gaps into a drawing so its strokes look like chalk on a rough board. */
fun Modifier.chalkGrain(): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithCache {
        val pts = grain.map { (x, y) -> Offset(x * size.width, y * size.height) }
        val dot = 1.3f * density
        onDrawWithContent {
            drawContent()
            drawPoints(pts, PointMode.Points, Color.Black, strokeWidth = dot, cap = StrokeCap.Round, alpha = 0.6f, blendMode = BlendMode.DstOut)
        }
    }

/** The board itself: green, with a few soft eraser smudges and light chalk dust. */
fun Modifier.chalkboard(p: Palette): Modifier = background(p.bg).drawBehind {
    smudges.forEach { (x, y, r) ->
        drawCircle(Color.White.copy(alpha = 0.025f), radius = size.minDimension * r, center = Offset(x * size.width, y * size.height))
    }
    dust.forEachIndexed { i, (x, y, r) ->
        drawCircle(Color.White.copy(alpha = if (i % 5 == 0) 0.16f else 0.08f), radius = r * density, center = Offset(x * size.width, y * size.height))
    }
}
