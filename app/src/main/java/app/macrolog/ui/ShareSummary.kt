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
    figureStyle: String = "lifter",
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

    // Rounded Chalk Figure tile on right (matching Today's live HeroSummaryCard)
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
    drawChalkFigureOnCanvas(
        c = c,
        left = badgeRect.left + 16f,
        top = badgeRect.top + 16f,
        sizePx = badgeRect.width() - 32f,
        style = figureStyle,
        training = training,
        progressPct = rawPct,
        strokeColor = p.ink.toArgb(),
        accentColor = accent,
        carbsColor = p.carbs.toArgb(),
        proteinColor = p.protein.toArgb(),
    )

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

/**
 * Software Canvas mirror of [ChalkFigure] so the Android Share today card shows the user's
 * exact active Chalk Figure style and progress mood reaction.
 */
private fun drawChalkFigureOnCanvas(
    c: Canvas,
    left: Float,
    top: Float,
    sizePx: Float,
    style: String,
    training: Boolean,
    progressPct: Int,
    strokeColor: Int,
    accentColor: Int,
    carbsColor: Int,
    proteinColor: Int,
) {
    val s = sizePx / 64f
    fun x(v: Float) = left + v * s
    fun y(v: Float) = top + v * s

    val main = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor; this.style = Paint.Style.STROKE; strokeWidth = 2.6f * s
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    val thin = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor; this.style = Paint.Style.STROKE; strokeWidth = 2.0f * s
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    val accentStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor; this.style = Paint.Style.STROKE; strokeWidth = 3.0f * s
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    val accentThin = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor; this.style = Paint.Style.STROKE; strokeWidth = 2.2f * s
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    val accentFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor; this.style = Paint.Style.FILL
    }
    val softFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor; alpha = 36; this.style = Paint.Style.FILL
    }

    // Goal-nailed sparkles
    if (progressPct in 90..105) {
        val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = carbsColor }
        c.drawCircle(x(11f), y(12f), 2.2f * s, sp)
        c.drawCircle(x(53f), y(12f), 2.0f * s, sp)
        c.drawCircle(x(32f), y(5f), 2.4f * s, sp)
    }
    // Slightly-over sweat drop
    if (progressPct > 105) {
        val drop = android.graphics.Path().apply {
            moveTo(x(46f), y(13f))
            quadTo(x(50f), y(19f), x(46f), y(22f))
            quadTo(x(42f), y(19f), x(46f), y(13f))
            close()
        }
        c.drawPath(drop, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = proteinColor })
    }

    // Hungry/ready universal pose below 30%
    if (progressPct < 30 && style != "badge") {
        c.drawCircle(x(32f), y(19f), 5.5f * s, main)
        c.drawLine(x(32f), y(25f), x(32f), y(42f), main)
        c.drawLine(x(21f), y(33f), x(32f), y(30f), main)
        c.drawLine(x(32f), y(30f), x(43f), y(33f), main)
        c.drawLine(x(32f), y(42f), x(25f), y(56f), main)
        c.drawLine(x(32f), y(42f), x(39f), y(56f), main)
        val rumble = android.graphics.Path().apply {
            moveTo(x(18f), y(44f))
            quadTo(x(32f), y(39f), x(46f), y(44f))
        }
        c.drawPath(rumble, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor; this.style = Paint.Style.STROKE; strokeWidth = 2.0f * s
            strokeCap = Paint.Cap.ROUND; pathEffect = DashPathEffect(floatArrayOf(3f * s, 3f * s), 0f)
        })
        return
    }

    // Goal-nailed celebratory flex
    if (progressPct in 90..105 && style != "badge") {
        c.drawCircle(x(32f), y(19f), 5.5f * s, main)
        val torso = android.graphics.Path().apply {
            moveTo(x(22f), y(29f))
            quadTo(x(32f), y(26f), x(42f), y(29f))
            lineTo(x(39f), y(44f)); lineTo(x(25f), y(44f)); close()
        }
        c.drawPath(torso, softFill); c.drawPath(torso, main)
        val lArm = android.graphics.Path().apply {
            moveTo(x(22f), y(29f)); cubicTo(x(12f), y(24f), x(10f), y(15f), x(16f), y(12f))
        }
        val rArm = android.graphics.Path().apply {
            moveTo(x(42f), y(29f)); cubicTo(x(52f), y(24f), x(54f), y(15f), x(48f), y(12f))
        }
        c.drawPath(lArm, accentStroke); c.drawPath(rArm, accentStroke)
        c.drawLine(x(27f), y(44f), x(23f), y(56f), main)
        c.drawLine(x(37f), y(44f), x(41f), y(56f), main)
        return
    }

    when (style) {
        "buff" -> {
            c.drawCircle(x(32f), y(18f), 6f * s, main)
            val torso = android.graphics.Path().apply {
                moveTo(x(20f), y(28f)); quadTo(x(32f), y(24f), x(44f), y(28f))
                lineTo(x(40f), y(44f)); lineTo(x(24f), y(44f)); close()
            }
            c.drawPath(torso, softFill); c.drawPath(torso, main)
            if (training) {
                val lArm = android.graphics.Path().apply {
                    moveTo(x(20f), y(28f)); cubicTo(x(12f), y(24f), x(10f), y(18f), x(16f), y(14f))
                }
                val rArm = android.graphics.Path().apply {
                    moveTo(x(44f), y(28f)); cubicTo(x(52f), y(24f), x(54f), y(18f), x(48f), y(14f))
                }
                c.drawPath(lArm, accentStroke); c.drawPath(rArm, accentStroke)
            } else {
                c.drawLine(x(21f), y(31f), x(14f), y(40f), main)
                c.drawLine(x(43f), y(31f), x(50f), y(40f), main)
                c.drawLine(x(44f), y(12f), x(50f), y(8f), accentThin)
                c.drawLine(x(48f), y(16f), x(54f), y(14f), accentThin)
            }
            c.drawLine(x(26f), y(44f), x(22f), y(56f), main)
            c.drawLine(x(38f), y(44f), x(42f), y(56f), main)
        }
        "chef" -> {
            c.drawCircle(x(32f), y(24f), 6f * s, main)
            val hat = android.graphics.Path().apply {
                moveTo(x(24f), y(19f)); cubicTo(x(22f), y(10f), x(42f), y(10f), x(40f), y(19f))
            }
            c.drawPath(hat, Paint(main).apply { color = accentColor })
            c.drawLine(x(32f), y(30f), x(32f), y(46f), main)
            c.drawLine(x(32f), y(34f), x(20f), y(38f), main)
            c.drawLine(x(32f), y(34f), x(46f), y(36f), main)
            val bowl = android.graphics.Path().apply {
                moveTo(x(12f), y(39f)); quadTo(x(20f), y(48f), x(28f), y(39f)); close()
            }
            c.drawPath(bowl, accentFill); c.drawPath(bowl, thin)
            c.drawLine(x(46f), y(28f), x(46f), y(42f), accentThin)
            c.drawLine(x(32f), y(46f), x(25f), y(56f), main)
            c.drawLine(x(32f), y(46f), x(39f), y(56f), main)
        }
        "badge" -> {
            c.drawCircle(x(32f), y(32f), 22f * s, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor; this.style = Paint.Style.STROKE; strokeWidth = 2.8f * s
                pathEffect = DashPathEffect(floatArrayOf(6f * s, 4f * s), 0f)
            })
            if (training) {
                c.drawLine(x(16f), y(32f), x(48f), y(32f), Paint(main).apply { strokeWidth = 3f * s })
                c.drawRoundRect(RectF(x(12f), y(24f), x(18f), y(40f)), 2f * s, 2f * s, accentFill)
                c.drawRoundRect(RectF(x(46f), y(24f), x(52f), y(40f)), 2f * s, 2f * s, accentFill)
            } else {
                val leaf = android.graphics.Path().apply {
                    moveTo(x(22f), y(38f))
                    cubicTo(x(22f), y(22f), x(42f), y(18f), x(44f), y(22f))
                    cubicTo(x(44f), y(36f), x(30f), y(42f), x(22f), y(38f))
                    close()
                }
                c.drawPath(leaf, softFill); c.drawPath(leaf, main)
                c.drawLine(x(24f), y(37f), x(38f), y(25f), accentThin)
            }
        }
        else -> { // "lifter"
            if (training) {
                c.drawLine(x(8f), y(18f), x(56f), y(18f), accentStroke)
                c.drawRoundRect(RectF(x(5f), y(12f), x(10f), y(24f)), 1.5f * s, 1.5f * s, accentFill)
                c.drawRoundRect(RectF(x(54f), y(12f), x(59f), y(24f)), 1.5f * s, 1.5f * s, accentFill)
                c.drawCircle(x(32f), y(24f), 5f * s, main)
                val arms = android.graphics.Path().apply {
                    moveTo(x(20f), y(18f)); lineTo(x(24f), y(31f)); lineTo(x(40f), y(31f)); lineTo(x(44f), y(18f))
                }
                c.drawPath(arms, main)
                c.drawLine(x(32f), y(31f), x(32f), y(44f), main)
                c.drawLine(x(32f), y(44f), x(24f), y(56f), main)
                c.drawLine(x(32f), y(44f), x(40f), y(56f), main)
            } else {
                c.drawCircle(x(30f), y(18f), 5f * s, main)
                c.drawLine(x(30f), y(23f), x(30f), y(40f), main)
                val stretch = android.graphics.Path().apply {
                    moveTo(x(30f), y(28f)); cubicTo(x(20f), y(26f), x(17f), y(20f), x(20f), y(14f))
                }
                c.drawPath(stretch, Paint(main).apply { color = accentColor })
                c.drawLine(x(30f), y(28f), x(42f), y(33f), main)
                c.drawLine(x(30f), y(40f), x(20f), y(54f), main)
                c.drawLine(x(30f), y(40f), x(42f), y(54f), main)
                c.drawRoundRect(RectF(x(44f), y(29f), x(52f), y(37f)), 2f * s, 2f * s, Paint(thin).apply { color = accentColor })
                val steam = android.graphics.Path().apply {
                    moveTo(x(47f), y(25f)); cubicTo(x(48f), y(21f), x(50f), y(21f), x(50f), y(17f))
                }
                c.drawPath(steam, Paint(thin).apply { color = accentColor; alpha = 216 })
            }
        }
    }
}

