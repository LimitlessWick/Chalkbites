package app.macrolog.ui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.macrolog.R
import kotlin.random.Random

@Immutable
data class ChalkThemeSpec(
    val id: String,
    val name: String,
    val group: String,
    val board: Color,
    val panel: Color,
    val chalk: Color,
    val yellow: Color,
    val blue: Color,
    val pink: Color,
    val ledge1: Color,
    val ledge2: Color,
    val glow1: Color,
    val glow2: Color,
    val isLight: Boolean = false,
)

/** Chalked's signature theme catalog — shared between Android UI, Widget, and Share Summary. */
val CHALK_THEMES: List<ChalkThemeSpec> = listOf(
    ChalkThemeSpec("classic", "Classic Green", "Classic", Color(0xFF0B2316), Color(0xFF081810), Color(0xFFF3F4EF), Color(0xFFF6E05E), Color(0xFF90CDF4), Color(0xFFFEB2B2), Color(0xFF6B4423), Color(0xFF3B2411), Color(0x18F6E05E), Color(0x1290CDF4)),
    ChalkThemeSpec("midnight", "Midnight", "Classic", Color(0xFF0B1630), Color(0xFF0A1226), Color(0xFFE6ECFB), Color(0xFFFFCF70), Color(0xFF7FB2FF), Color(0xFFFF9EC7), Color(0xFF3A4A78), Color(0xFF1F2A4D), Color(0x1F7FB2FF), Color(0x17FFCF70)),
    ChalkThemeSpec("slate", "Slate", "Classic", Color(0xFF222326), Color(0xFF16171A), Color(0xFFF2F2F0), Color(0xFFFF8A3D), Color(0xFF5AD1C6), Color(0xFFFF6F91), Color(0xFF6B6F78), Color(0xFF3C3F46), Color(0x1AFF8A3D), Color(0x145AD1C6)),
    ChalkThemeSpec("barn", "Barn", "Classic", Color(0xFF3A1014), Color(0xFF280A0D), Color(0xFFF7ECD9), Color(0xFFF2C14E), Color(0xFFE8A07A), Color(0xFFFFB3A7), Color(0xFF7A4A2A), Color(0xFF4A2A14), Color(0x1CF2C14E), Color(0x17E8A07A)),
    ChalkThemeSpec("neon", "Neon", "Classic", Color(0xFF170B30), Color(0xFF0E0620), Color(0xFFF5EAFF), Color(0xFFFF4FD8), Color(0xFF34E1FF), Color(0xFFB6FF5C), Color(0xFF7A35E8), Color(0xFF3B1690), Color(0x29FF4FD8), Color(0x2434E1FF)),
    ChalkThemeSpec("whiteboard", "Whiteboard", "Light", Color(0xFFF5F6F2), Color(0xFFE4E7E0), Color(0xFF1F2933), Color(0xFF1D4ED8), Color(0xFF0F766E), Color(0xFFC2410C), Color(0xFFCFD3D9), Color(0xFF9AA1AB), Color(0x0F1D4ED8), Color(0x0D0F766E), isLight = true),
    ChalkThemeSpec("kraft", "Kraft", "Light", Color(0xFFD8C19C), Color(0xFFC4AA80), Color(0xFF3A2817), Color(0xFF8B2E16), Color(0xFF1F5D50), Color(0xFF7A3B8F), Color(0xFF6B4423), Color(0xFF42280F), Color(0x38FFF6E3), Color(0x148B2E16), isLight = true),
    ChalkThemeSpec("ironman", "Ironman", "Hero", Color(0xFF1B0A0E), Color(0xFF120609), Color(0xFFFDF2F2), Color(0xFFF6D55C), Color(0xFF63E6FF), Color(0xFFFF4D5A), Color(0xFF7A232B), Color(0xFF3D1015), Color(0x2963E6FF), Color(0x2EFF4D5A)),
    ChalkThemeSpec("thor", "Thor", "Hero", Color(0xFF0D1426), Color(0xFF080D1A), Color(0xFFF1F5FF), Color(0xFFFBBF24), Color(0xFF7DD3FC), Color(0xFFF87171), Color(0xFF3B4B6B), Color(0xFF1C2538), Color(0x2E7DD3FC), Color(0x21F87171)),
    ChalkThemeSpec("hulk", "Hulk", "Hero", Color(0xFF0B1B11), Color(0xFF06120A), Color(0xFFECFDF3), Color(0xFF4ADE80), Color(0xFFC084FC), Color(0xFFBEF264), Color(0xFF2F4F38), Color(0xFF172A1D), Color(0x2E4ADE80), Color(0x29C084FC)),
    ChalkThemeSpec("spidey", "Spidey", "Hero", Color(0xFF111528), Color(0xFF090C19), Color(0xFFF8FAFC), Color(0xFFFF4B5C), Color(0xFF60A5FA), Color(0xFFF8FAFC), Color(0xFF6E1F2C), Color(0xFF381018), Color(0x2EFF4B5C), Color(0x2E60A5FA)),
    ChalkThemeSpec("viking", "Viking", "Hero", Color(0xFF070D14), Color(0xFF05090F), Color(0xFFEEF5FA), Color(0xFFF5B942), Color(0xFF7DD3FC), Color(0xFFFB7185), Color(0xFF3D2B1F), Color(0xFF1B120C), Color(0x2E5EEAD4), Color(0x26F5B942)),
    ChalkThemeSpec("panther", "Panther", "Hero", Color(0xFF090611), Color(0xFF06040B), Color(0xFFF3ECFF), Color(0xFFA855F7), Color(0xFFD8B4FE), Color(0xFFE2E8F0), Color(0xFF4C1D95), Color(0xFF2E1065), Color(0x33A855F7), Color(0x1FD8B4FE)),
    ChalkThemeSpec("sovereign", "Sovereign", "Hero", Color(0xFF07140E), Color(0xFF050E0A), Color(0xFFE8F5EE), Color(0xFF22C55E), Color(0xFFCBD5E1), Color(0xFFEAB308), Color(0xFF14532D), Color(0xFF052E16), Color(0x2E22C55E), Color(0x24EAB308)),
    ChalkThemeSpec("samurai", "Samurai", "Hero", Color(0xFF100912), Color(0xFF0A060C), Color(0xFFFBF3F4), Color(0xFFF6C959), Color(0xFFF9A8D4), Color(0xFFFB7185), Color(0xFF5E2230), Color(0xFF2B0E16), Color(0x2EF9A8D4), Color(0x24FB7185)),
    ChalkThemeSpec("christmas", "Christmas", "Holiday", Color(0xFF092216), Color(0xFF071A11), Color(0xFFF6F8F5), Color(0xFFF6E05E), Color(0xFFA3D9FF), Color(0xFFFC8181), Color(0xFF8A5A32), Color(0xFF5B3A1E), Color(0x24FC8181), Color(0x1CF6E05E)),
)

fun themeById(id: String): ChalkThemeSpec = CHALK_THEMES.firstOrNull { it.id == id } ?: CHALK_THEMES.first()

@Immutable
data class Palette(
    val bg: Color,
    val card: Color,
    val panel: Color,
    val line: Color,
    val soft: Color,
    val mute: Color,
    val ink: Color,
    val photo: Color,
    val photoInk: Color,
    val chip: Color,
    val chipInk: Color,
    val btn: Color,
    val btnInk: Color,
    val protein: Color,
    val carbs: Color,
    val fat: Color,
    val ok: Color,
    val danger: Color,
    val ledge1: Color,
    val ledge2: Color,
    val glow1: Color,
    val glow2: Color,
    val isLight: Boolean,
    val oled: Boolean,
)

fun paletteFor(spec: ChalkThemeSpec, oledBlack: Boolean = false): Palette {
    val useOled = oledBlack && !spec.isLight
    val bg = if (useOled) Color.Black else spec.board
    val panel = if (useOled) Color(0xFF050505) else spec.panel
    val card = if (spec.isLight) Color.White.copy(alpha = 0.72f) else Color(0xFF080E0C).copy(alpha = 0.48f)
    val line = spec.chalk.copy(alpha = if (spec.isLight) 0.30f else 0.28f)
    val soft = spec.chalk.copy(alpha = if (spec.isLight) 0.08f else 0.11f)
    val mute = spec.chalk.copy(alpha = if (spec.isLight) 0.78f else 0.74f)
    val btnInk = if (spec.isLight) Color.White else spec.board
    val ok = if (spec.isLight) Color(0xFF15803D) else Color(0xFF8BC497)
    val danger = if (spec.isLight) Color(0xFFB91C1C) else Color(0xFFFF7A70)
    return Palette(
        bg = bg,
        card = card,
        panel = panel,
        line = line,
        soft = soft,
        mute = mute,
        ink = spec.chalk,
        photo = panel,
        photoInk = spec.chalk.copy(alpha = 0.80f),
        chip = spec.chalk.copy(alpha = 0.14f),
        chipInk = spec.yellow,
        btn = spec.yellow,
        btnInk = btnInk,
        protein = spec.blue,
        carbs = spec.yellow,
        fat = spec.pink,
        ok = ok,
        danger = danger,
        ledge1 = spec.ledge1,
        ledge2 = spec.ledge2,
        glow1 = spec.glow1,
        glow2 = spec.glow2,
        isLight = spec.isLight,
        oled = useOled,
    )
}

// Default macro colors kept for backward compatibility in static references.
val ProteinColor = Color(0xFF90CDF4)
val CarbsColor = Color(0xFFF6E05E)
val FatColor = Color(0xFFFEB2B2)
val DangerColor = Color(0xFFE5574C)

/** Chalked's exact bundled fonts: Caveat Brush for titles, Schoolbell for body copy. */
val ChalkFont = FontFamily(Font(R.font.schoolbell))
val ChalkTitleFont = FontFamily(Font(R.font.caveat_brush, FontWeight.Bold))

val LocalPalette = staticCompositionLocalOf { paletteFor(CHALK_THEMES.first()) }
val LocalChalkTheme = staticCompositionLocalOf { CHALK_THEMES.first() }
val LocalFigureStyle = staticCompositionLocalOf { "lifter" }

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
fun MacroTheme(
    themeId: String = "classic",
    oledBlack: Boolean = false,
    figureStyle: String = "lifter",
    content: @Composable () -> Unit,
) {
    val spec = themeById(themeId)
    val p = paletteFor(spec, oledBlack)
    val scheme = if (p.isLight) {
        lightColorScheme(
            primary = p.btn, onPrimary = p.btnInk, background = p.bg, surface = p.card,
            onBackground = p.ink, onSurface = p.ink, surfaceVariant = p.soft, onSurfaceVariant = p.mute,
            outline = p.line, inverseSurface = p.ink, inverseOnSurface = p.btnInk, inversePrimary = p.bg,
            secondaryContainer = p.soft, onSecondaryContainer = p.ink,
        )
    } else {
        darkColorScheme(
            primary = p.btn, onPrimary = p.btnInk, background = p.bg, surface = p.card,
            onBackground = p.ink, onSurface = p.ink, surfaceVariant = p.soft, onSurfaceVariant = p.mute,
            outline = p.line, inverseSurface = p.ink, inverseOnSurface = p.btnInk, inversePrimary = p.bg,
            secondaryContainer = p.soft, onSecondaryContainer = p.ink,
        )
    }
    CompositionLocalProvider(
        LocalPalette provides p,
        LocalChalkTheme provides spec,
        LocalFigureStyle provides figureStyle,
    ) {
        MaterialTheme(colorScheme = scheme, typography = ChalkTypography, content = content)
    }
}

// Faint chalk dust: fixed so it doesn't shimmer as the screen redraws.
private val dust: List<Triple<Float, Float, Float>> = Random(7).let { r ->
    List(180) { Triple(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 1.4f) }
}
private val grain: List<Pair<Float, Float>> = Random(23).let { r -> List(2200) { r.nextFloat() to r.nextFloat() } }

/** Punches tiny gaps into a drawing so its strokes look like chalk on a rough board. */
fun Modifier.chalkGrain(): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithCache {
        val pts = grain.map { (x, y) -> Offset(x * size.width, y * size.height) }
        val dot = 1.3f * density
        onDrawWithContent {
            drawContent()
            drawPoints(pts, PointMode.Points, Color.Black, strokeWidth = dot, cap = StrokeCap.Round, alpha = 0.55f, blendMode = BlendMode.DstOut)
        }
    }

/** Chalked's board surface: deep base color with themed radial glow lighting and light chalk dust. */
fun Modifier.chalkboard(p: Palette): Modifier = background(p.bg).drawBehind {
    drawCircle(
        color = p.glow1,
        radius = size.maxDimension * 0.52f,
        center = Offset(size.width * 0.18f, size.height * 0.06f),
    )
    drawCircle(
        color = p.glow2,
        radius = size.maxDimension * 0.55f,
        center = Offset(size.width * 0.86f, size.height * 0.90f),
    )
    if (!p.oled) {
        val dustAlpha = if (p.isLight) 0.05f else 0.11f
        dust.forEachIndexed { i, (x, y, r) ->
            drawCircle(
                p.ink.copy(alpha = if (i % 5 == 0) dustAlpha else dustAlpha * 0.5f),
                radius = r * density,
                center = Offset(x * size.width, y * size.height),
            )
        }
    }
}
