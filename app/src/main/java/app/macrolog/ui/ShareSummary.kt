package app.macrolog.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.macrolog.R
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a crisp 1080x1080 chalkboard summary image of the user's week/month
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
) {
    val size = 1080
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)

    val titleFace = runCatching { ResourcesCompat.getFont(context, R.font.cabin_sketch_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    val bodyFace = runCatching { ResourcesCompat.getFont(context, R.font.patrick_hand) }.getOrNull() ?: Typeface.DEFAULT

    // Board background
    c.drawColor(Color.parseColor("#233D31"))

    // Faint chalk border frame
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = Color.parseColor("#73F2EFE6")
    }
    c.drawRoundRect(RectF(48f, 48f, size - 48f, size - 48f), 40f, 40f, borderPaint)

    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F2EFE6")
        typeface = titleFace
        textAlign = Paint.Align.CENTER
    }
    val mute = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B4C5B9")
        typeface = bodyFace
        textAlign = Paint.Align.CENTER
    }
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#284536")
        style = Paint.Style.FILL
    }
    val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#73F2EFE6")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    // Header
    ink.textSize = 96f
    c.drawText("Chalkbites", size / 2f, 190f, ink)
    mute.textSize = 44f
    c.drawText("$title Summary · $trainingDays of $totalDays training days", size / 2f, 255f, mute)

    // 3 Stat tiles
    val tiles = listOf(
        Triple("AVG KCAL", if (avgKcal > 0) "%,d".format(avgKcal) else "–", "#F2EFE6"),
        Triple("ON TARGET", onTarget, "#FFDF7E"),
        Triple("STREAK", "$streakDays d", "#8EC5FF"),
    )
    val tileW = 290f
    val tileH = 210f
    val gap = 30f
    val startX = (size - (tileW * 3 + gap * 2)) / 2f
    val topY = 330f

    tiles.forEachIndexed { i, (label, value, colorHex) ->
        val left = startX + i * (tileW + gap)
        val rect = RectF(left, topY, left + tileW, topY + tileH)
        c.drawRoundRect(rect, 28f, 28f, cardPaint)
        c.drawRoundRect(rect, 28f, 28f, cardStroke)
        mute.textSize = 30f
        c.drawText(label, rect.centerX(), rect.top + 68f, mute)
        ink.color = Color.parseColor(colorHex)
        ink.textSize = 68f
        c.drawText(value, rect.centerX(), rect.top + 152f, ink)
    }

    // Average Macros card
    val mRect = RectF(90f, 610f, size - 90f, 890f)
    c.drawRoundRect(mRect, 32f, 32f, cardPaint)
    c.drawRoundRect(mRect, 32f, 32f, cardStroke)
    mute.textSize = 36f
    c.drawText("AVERAGE DAILY MACROS", size / 2f, 675f, mute)

    val macros = listOf(
        Triple("Protein", "${avgProtein}g", "#8EC5FF"),
        Triple("Carbs", "${avgCarbs}g", "#FFDF7E"),
        Triple("Fat", "${avgFat}g", "#FF9C88"),
    )
    macros.forEachIndexed { i, (label, value, colorHex) ->
        val cx = mRect.left + (mRect.width() / 3f) * (i + 0.5f)
        ink.color = Color.parseColor(colorHex)
        ink.textSize = 72f
        c.drawText(value, cx, 785f, ink)
        mute.textSize = 34f
        c.drawText(label, cx, 840f, mute)
    }

    // Footer
    mute.textSize = 32f
    c.drawText("Tracked on the board with Chalkbites", size / 2f, 975f, mute)

    val dir = File(context.cacheDir, "shares").apply { mkdirs() }
    val outFile = File(dir, "chalkbites-summary.png")
    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
    bmp.recycle()

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "My Chalkbites $title summary — avg $avgKcal kcal · $onTarget on target · $streakDays day streak")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Share weekly summary")) }
}
