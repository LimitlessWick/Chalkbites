package app.macrolog.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.UUID
import kotlin.math.max

/** Copies a picked or captured photo into app storage, upright and at most [maxSide] px. */
object Photos {
    fun import(context: Context, uri: Uri, maxSide: Int = 1280, into: File? = null): File {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unsupported image" }

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Couldn't decode image")

        val rotation = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        }.getOrDefault(0)

        val scale = minOf(1f, maxSide.toFloat() / max(decoded.width, decoded.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        val out = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

        val dir = (into ?: File(context.filesDir, "photos")).apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        file.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        if (out !== decoded) decoded.recycle()
        out.recycle()
        return file
    }

    /** A private copy of a drawing, so a favorite or re-logged meal keeps it after the original is deleted. */
    fun copy(context: Context, path: String?): String? {
        val src = path?.let(::File)?.takeIf { it.exists() } ?: return null
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        val out = File(dir, "${UUID.randomUUID()}.${src.extension.ifBlank { "svg" }}")
        return runCatching { src.copyTo(out); out.absolutePath }.getOrNull()
    }
}
