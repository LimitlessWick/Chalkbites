package app.macrolog.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.macrolog.R
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a crisp 1080x1080 chalkboard summary image matched to the active Chalked theme
 * and opens Android's native share sheet via FileProvider.
 */
fun shareWeeklySummary(
    context: Context,
    title: String,
    avgKcal: Int,
    onTarget: String,
    streakDays: Int,
    avgProtein: Int,
    avgCarbs: Int,
    avgFat: Int,
    trainingDays: Int,
    totalDays: Int,
    themeId: String = "classic",
    oledBlack: Boolean = false,
) {
    val spec = themeById(themeId)
    val p = paletteFor(spec, oledBlack)
    renderAndShareChalkCard(
        context = context,
        subtitle = "$title Summary · $trainingDays of $totalDays training days",
        tiles = listOf(
            Triple("AVG KCAL", if (avgKcal > 0) "%,d".format(avgKcal) else "–", p.ink.toArgb()),
            Triple("ON TARGET", onTarget, p.carbs.toArgb()),
            Triple("STREAK", "$streakDays d", p.protein.toArgb()),
        ),
        macrosTitle = "AVERAGE DAILY MACROS",
        macros = listOf(
            Triple("Protein", "${avgProtein}g", p.protein.toArgb()),
            Triple("Carbs", "${avgCarbs}g", p.carbs.toArgb()),
            Triple("Fat", "${avgFat}g", p.fat.toArgb()),
        ),
        fileName = "chalkbites-summary.png",
        shareText = "My Chalkbites $title summary — avg $avgKcal kcal · $onTarget on target · $streakDays day streak",
        chooserTitle = "Share weekly summary",
        themeId = themeId,
        oledBlack = oledBlack,
    )
}

fun shareDailySummary(
    context: Context,
    dayLabel: String,
    training: Boolean,
    eatenKcal: Int,
    goalKcal: Int,
    protein: Int,
    goalProtein: Int,
    carbs: Int,
    goalCarbs: Int,
    fat: Int,
    goalFat: Int,
    streakDays: Int,
    themeId: String = "classic",
    oledBlack: Boolean = false,
) {
    val spec = themeById(themeId)
    val p = paletteFor(spec, oledBlack)
    val left = goalKcal - eatenKcal
    val leftLabel = if (left >= 0) "LEFT" else "OVER"
    val leftValue = "%,d".format(kotlin.math.abs(left))
    val leftColor = if (left >= 0) p.carbs.toArgb() else p.fat.toArgb()
    val dayType = if (training) "Training day" else "Rest day"
    renderAndShareChalkCard(
        context = context,
        subtitle = "$dayLabel · $dayType",
        tiles = listOf(
            Triple("KCAL", "%,d".format(eatenKcal), p.ink.toArgb()),
            Triple(leftLabel, leftValue, leftColor),
            Triple("STREAK", "$streakDays d", p.protein.toArgb()),
        ),
        macrosTitle = "DAILY MACROS (GOAL: ${"%,d".format(goalKcal)} KCAL)",
        macros = listOf(
            Triple("Protein / ${goalProtein}g", "${protein}g", p.protein.toArgb()),
            Triple("Carbs / ${goalCarbs}g", "${carbs}g", p.carbs.toArgb()),
            Triple("Fat / ${goalFat}g", "${fat}g", p.fat.toArgb()),
        ),
        fileName = "chalkbites-today.png",
        shareText = "My Chalkbites $dayLabel ($dayType) — $eatenKcal / $goalKcal kcal · ${protein}g P · ${carbs}g C · ${fat}g F · $streakDays day streak",
        chooserTitle = "Share today",
        themeId = themeId,
        oledBlack = oledBlack,
    )
}

/**
 * Renders an exact 1080×690 Chalked-themed snapshot of Today's HeroSummaryCard directly onto
 * a software ARGB_8888 Canvas (zero GPU/HARDWARE bitmap quirks, zero stale/mid-animation frames).
 */
fun shareTodayMacroCard(
    context: Context,
    dayLabel: String,
    training: Boolean,
    eatenKcal: Int,
    goalKcal: Int,
    protein: Int,
    goalProtein: Int,
    carbs: Int,
    goalCarbs: Int,
    fat: Int,
    goalFat: Int,
    streakDays: Int,
    themeId: String = "classic",
    oledBlack: Boolean = false,
) {
    val spec = themeById(themeId)
    val p = paletteFor(spec, oledBlack)
    val titleFace = runCatching { ResourcesCompat.getFont(context, R.font.caveat_brush) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    val bodyFace = runCatching { ResourcesCompat.getFont(context, R.font.schoolbell) }.getOrNull() ?: Typeface.DEFAULT

    val left = goalKcal - eatenKcal
    val rawPct = if (goalKcal > 0) ((eatenKcal.toDouble() / goalKcal) * 100.0).toInt() else 0
    val pct = rawPct.coerceIn(0, 100)
    val accent = when {
        left < 0 -> p.fat.toArgb()
        training -> p.carbs.toArgb()
        else -> p.protein.toArgb()
    }
    val mood = when {
        rawPct < 30 -> "READY TO FUEL"
        rawPct in 90..105 -> "GOAL NAILED!"
        rawPct > 105 -> "A BIT OVER"
        training -> "FUELING UP"
        else -> "RECOVERING"
    }
    val dayType = if (training) "Training day" else "Rest day"

    val w = 1080
    val h = 690
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(p.bg.toArgb())

    // Subtle radial glows matching Chalked's board lighting
    c.drawCircle(170f, 80f, 380f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.glow1.toArgb() })
    c.drawCircle(930f, 620f, 400f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.glow2.toArgb() })

    // Outer dashed card frame
    val outer = RectF(28f, 28f, w - 28f, h - 28f)
    c.drawRoundRect(outer, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.bg.toArgb()
        style = Paint.Style.FILL
    })
    c.drawRoundRect(outer, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.line.toArgb()
        style = Paint.Style.STROKE
        strokeWidth = 4f
        pathEffect = DashPathEffect(floatArrayOf(18f, 10f), 0f)
    })

    // Top section: mood + big left/over number
    val moodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.mute.toArgb()
        typeface = bodyFace
        textSize = 26f
        textAlign = Paint.Align.LEFT
    }
    c.drawText("$mood · ${dayType.uppercase()}", 76f, 106f, moodPaint)

    val bigNum = "%,d".format(kotlin.math.abs(left))
    val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (left >= 0) p.ink.toArgb() else p.fat.toArgb()
        typeface = titleFace
        textSize = 124f
        textAlign = Paint.Align.LEFT
    }
    c.drawText(bigNum, 76f, 224f, numPaint)
    val numW = numPaint.measureText(bigNum)

    val suffixPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        typeface = titleFace
        textSize = 50f
        textAlign = Paint.Align.LEFT
    }
    c.drawText(if (left >= 0) "left" else "over", 92f + numW, 218f, suffixPaint)

    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.mute.toArgb()
        typeface = bodyFace
        textSize = 32f
        textAlign = Paint.Align.LEFT
    }
    c.drawText("%,d / %,d kcal".format(eatenKcal, goalKcal) + " · $rawPct%", 76f, 276f, subPaint)

    // Simple chalk status badge on right (matching Today's rounded Chalk Figure tile)
    val badgeRect = RectF(w - 246f, 76f, w - 76f, 246f)
    c.drawRoundRect(badgeRect, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.panel.toArgb()
        style = Paint.Style.FILL
    })
    c.drawRoundRect(badgeRect, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.line.toArgb()
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    })
    val badgePct = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        typeface = titleFace
        textSize = 58f
        textAlign = Paint.Align.CENTER
    }
    val badgeSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.mute.toArgb()
        typeface = bodyFace
        textSize = 22f
        textAlign = Paint.Align.CENTER
    }
    c.drawText("$rawPct%", badgeRect.centerX(), badgeRect.centerY() + 8f, badgePct)
    c.drawText(if (training) "TRAINING" else "REST", badgeRect.centerX(), badgeRect.centerY() + 44f, badgeSub)

    // Calorie progress bar
    val barRect = RectF(76f, 316f, w - 76f, 342f)
    c.drawRoundRect(barRect, 13f, 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.panel.toArgb() })
    c.drawRoundRect(barRect, 13f, 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.line.toArgb()
        style = Paint.Style.STROKE
        strokeWidth = 2f
    })
    if (pct > 0) {
        val fillW = (barRect.width() * (pct / 100f)).coerceAtLeast(26f)
        c.drawRoundRect(
            RectF(barRect.left, barRect.top, barRect.left + fillW, barRect.bottom),
            13f, 13f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent },
        )
    }

    // 3 Macro pills matching HeroSummaryCard
    val pills = listOf(
        Triple("PROTEIN", protein to goalProtein, p.protein.toArgb()),
        Triple("CARBS", carbs to goalCarbs, p.carbs.toArgb()),
        Triple("FAT", fat to goalFat, p.fat.toArgb()),
    )
    val gap = 22f
    val pW = (w - 152f - gap * 2f) / 3f
    val pY = 374f
    val pH = 166f
    pills.forEachIndexed { i, (label, pair, col) ->
        val (value, goal) = pair
        val px = 76f + i * (pW + gap)
        val mp = if (goal > 0) ((value.toDouble() / goal) * 100.0).toInt().coerceIn(0, 100) else 0
        val pRect = RectF(px, pY, px + pW, pY + pH)
        c.drawRoundRect(pRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.panel.toArgb() })
        c.drawRoundRect(pRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = col
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            pathEffect = DashPathEffect(floatArrayOf(14f, 8f), 0f)
        })

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = col
            typeface = bodyFace
            textSize = 24f
            textAlign = Paint.Align.LEFT
        }
        c.drawText(label, px + 24f, pY + 42f, lblPaint)
        lblPaint.textAlign = Paint.Align.RIGHT
        c.drawText("$mp%", px + pW - 24f, pY + 42f, lblPaint)

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.ink.toArgb()
            typeface = titleFace
            textSize = 48f
            textAlign = Paint.Align.LEFT
        }
        val valText = "${value}g"
        c.drawText(valText, px + 24f, pY + 102f, valPaint)
        val vw = valPaint.measureText(valText)

        val goalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.mute.toArgb()
            typeface = bodyFace
            textSize = 26f
            textAlign = Paint.Align.LEFT
        }
        c.drawText("/ ${goal}g", px + 34f + vw, pY + 100f, goalPaint)

        val mBar = RectF(px + 24f, pY + 128f, px + pW - 24f, pY + 140f)
        c.drawRoundRect(mBar, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.line.toArgb() })
        if (mp > 0) {
            val mw = (mBar.width() * (mp / 100f)).coerceAtLeast(12f)
            c.drawRoundRect(
                RectF(mBar.left, mBar.top, mBar.left + mw, mBar.bottom),
                6f, 6f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col },
            )
        }
    }

    // Subtle dashed divider + watermark footer
    val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.line.toArgb()
        strokeWidth = 2.5f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
    }
    c.drawLine(76f, 578f, w - 76f, 578f, divPaint)

    val footLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.mute.toArgb()
        typeface = bodyFace
        textSize = 28f
        textAlign = Paint.Align.LEFT
    }
    val footRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.ink.toArgb()
        typeface = titleFace
        textSize = 34f
        textAlign = Paint.Align.RIGHT
    }
    c.drawText("$dayLabel · $dayType · ${streakDays}d streak", 76f, 628f, footLeft)
    c.drawText("Chalkbites", w - 76f, 628f, footRight)

    val dir = File(context.cacheDir, "shares").apply { mkdirs() }
    val now = System.currentTimeMillis()
    dir.listFiles()?.forEach { f ->
        if (f.name.endsWith(".png") && now - f.lastModified() > 5 * 60_000L) f.delete()
    }
    val outFile = File(dir, "chalkbites-macros-$now.png")
    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
    bmp.recycle()

    val shareText = "My Chalkbites $dayLabel ($dayType) — $eatenKcal / $goalKcal kcal · ${protein}g P · ${carbs}g C · ${fat}g F · $streakDays day streak"
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, shareText)
        clipData = android.content.ClipData.newRawUri("Chalkbites Today", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, "Share today").apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(chooser) }
}

private fun renderAndShareChalkCard(
    context: Context,
    subtitle: String,
    tiles: List<Triple<String, String, Int>>,
    macrosTitle: String,
    macros: List<Triple<String, String, Int>>,
    fileName: String,
    shareText: String,
    chooserTitle: String,
    themeId: String,
    oledBlack: Boolean,
) {
    val size = 1080
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val spec = themeById(themeId)
    val p = paletteFor(spec, oledBlack)

    val titleFace = runCatching { ResourcesCompat.getFont(context, R.font.caveat_brush) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    val bodyFace = runCatching { ResourcesCompat.getFont(context, R.font.schoolbell) }.getOrNull() ?: Typeface.DEFAULT

    c.drawColor(p.bg.toArgb())

    // Subtle radial glows matching Chalked's board lighting
    val g1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.glow1.toArgb() }
    val g2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.glow2.toArgb() }
    c.drawCircle(size * 0.18f, size * 0.08f, size * 0.45f, g1)
    c.drawCircle(size * 0.85f, size * 0.90f, size * 0.48f, g2)

    // Dashed chalk border frame
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = p.carbs.copy(alpha = 0.72f).toArgb()
        pathEffect = DashPathEffect(floatArrayOf(24f, 14f), 0f)
    }
    c.drawRoundRect(RectF(48f, 48f, size - 48f, size - 48f), 40f, 40f, borderPaint)

    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.ink.toArgb()
        typeface = titleFace
        textAlign = Paint.Align.CENTER
    }
    val mute = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.mute.toArgb()
        typeface = bodyFace
        textAlign = Paint.Align.CENTER
    }
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.panel.toArgb()
        style = Paint.Style.FILL
    }
    val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = p.line.toArgb()
        style = Paint.Style.STROKE
        strokeWidth = 4f
        pathEffect = DashPathEffect(floatArrayOf(18f, 10f), 0f)
    }

    ink.textSize = 98f
    c.drawText("Chalkbites", size / 2f, 190f, ink)
    mute.textSize = 40f
    c.drawText(subtitle, size / 2f, 255f, mute)

    val tileW = 290f
    val tileH = 210f
    val gap = 30f
    val startX = (size - (tileW * 3 + gap * 2)) / 2f
    val topY = 330f

    tiles.forEachIndexed { i, (label, value, colorInt) ->
        val left = startX + i * (tileW + gap)
        val rect = RectF(left, topY, left + tileW, topY + tileH)
        c.drawRoundRect(rect, 28f, 28f, cardPaint)
        c.drawRoundRect(rect, 28f, 28f, cardStroke)
        mute.textSize = 30f
        c.drawText(label, rect.centerX(), rect.top + 68f, mute)
        ink.color = colorInt
        ink.textSize = 68f
        c.drawText(value, rect.centerX(), rect.top + 152f, ink)
    }

    val mRect = RectF(90f, 610f, size - 90f, 890f)
    c.drawRoundRect(mRect, 32f, 32f, cardPaint)
    c.drawRoundRect(mRect, 32f, 32f, cardStroke)
    mute.textSize = 34f
    c.drawText(macrosTitle, size / 2f, 675f, mute)

    macros.forEachIndexed { i, (label, value, colorInt) ->
        val cx = mRect.left + (mRect.width() / 3f) * (i + 0.5f)
        ink.color = colorInt
        ink.textSize = 74f
        c.drawText(value, cx, 785f, ink)
        mute.textSize = 30f
        c.drawText(label, cx, 840f, mute)
    }

    mute.textSize = 30f
    c.drawText("${spec.name} Board · Chalkbites", size / 2f, 975f, mute)

    val dir = File(context.cacheDir, "shares").apply { mkdirs() }
    val outFile = File(dir, fileName)
    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
    bmp.recycle()

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, shareText)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, chooserTitle)) }
}
