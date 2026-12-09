package com.example.qrscanner.imaging

import com.example.qrscanner.util.Perf
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.example.qrscanner.data.library.PageEntity
import java.io.File
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** A point in 0..1 image coordinates. */
data class NPoint(val x: Float, val y: Float)

object Quad {
    val FULL = listOf(NPoint(0f, 0f), NPoint(1f, 0f), NPoint(1f, 1f), NPoint(0f, 1f))

    fun parse(s: String): List<NPoint> = runCatching {
        s.split(';').map { p -> p.split(',').let { NPoint(it[0].toFloat(), it[1].toFloat()) } }
            .takeIf { it.size == 4 }
    }.getOrNull() ?: FULL

    fun format(q: List<NPoint>): String = q.joinToString(";") { "${it.x},${it.y}" }

    fun isFull(q: List<NPoint>) = q.zip(FULL).all { (a, b) ->
        kotlin.math.abs(a.x - b.x) < 0.002f && kotlin.math.abs(a.y - b.y) < 0.002f
    }

    /** Re-maps a crop when the page is turned 90° (TL, TR, BR, BL order is kept). */
    fun rotate(q: List<NPoint>, clockwise: Boolean): List<NPoint> =
        if (clockwise) {
            listOf(q[3], q[0], q[1], q[2]).map { NPoint(1f - it.y, it.x) }
        } else {
            listOf(q[1], q[2], q[3], q[0]).map { NPoint(it.y, 1f - it.x) }
        }
}

object PageRenderer {

    /**
     * Decodes an image so its longest side is at most [maxSide] px.
     * Thumbnails ([lowColour]) use 16-bit colour: half the memory, no visible difference at that size.
     */
    fun decode(path: String, maxSide: Int, lowColour: Boolean = false): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0) return null
        // Cheap step first: skip whole pixels while decoding (powers of two)...
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val decoded = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
            inSampleSize = sample
            if (lowColour) inPreferredConfig = Bitmap.Config.RGB_565
        }) ?: return null
        // ...then scale the rest of the way, so a 4000 px photo asked for at 2400 px isn't kept at 4000 px
        val longest = max(decoded.width, decoded.height)
        if (longest <= maxSide) return decoded
        val scale = maxSide.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            decoded, (decoded.width * scale).roundToInt().coerceAtLeast(1), (decoded.height * scale).roundToInt().coerceAtLeast(1), true
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    fun rotate(src: Bitmap, degrees: Int): Bitmap {
        val d = ((degrees % 360) + 360) % 360
        if (d == 0) return src
        val m = Matrix().apply { postRotate(d.toFloat()) }
        // The original isn't needed afterwards: free it straight away (matters for big photos)
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true).also { if (it !== src) src.recycle() }
    }

    /** Perspective-corrects the area inside [quad] into a flat rectangle. */
    fun warp(src: Bitmap, quad: List<NPoint>): Bitmap {
        if (Quad.isFull(quad)) return src
        val p = quad.map { NPoint(it.x * src.width, it.y * src.height) }
        fun dist(a: NPoint, b: NPoint) = hypot(a.x - b.x, a.y - b.y)
        val w = ((dist(p[0], p[1]) + dist(p[3], p[2])) / 2).roundToInt().coerceAtLeast(1)
        val h = ((dist(p[0], p[3]) + dist(p[1], p[2])) / 2).roundToInt().coerceAtLeast(1)

        val srcPts = floatArrayOf(p[0].x, p[0].y, p[1].x, p[1].y, p[2].x, p[2].y, p[3].x, p[3].y)
        val dstPts = floatArrayOf(0f, 0f, w.toFloat(), 0f, w.toFloat(), h.toFloat(), 0f, h.toFloat())
        val m = Matrix()
        if (!m.setPolyToPoly(srcPts, 0, dstPts, 0, 4)) return src

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).apply {
            drawColor(android.graphics.Color.WHITE)
            drawBitmap(src, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        src.recycle()
        return out
    }

    /** The page as it will be exported: turned, then cropped. */
    fun render(page: PageEntity, maxSide: Int = 2480, lowColour: Boolean = false): Bitmap? {
        val src = decode(page.imagePath, maxSide, lowColour) ?: return null
        return warp(rotate(src, page.rotation), Quad.parse(page.quad))
    }

    /** Copies a picked/scanned image into app storage, upright (EXIF applied) and as JPEG. */
    fun importImage(context: Context, uri: Uri, dest: File, maxSide: Int = Perf.importMaxSide(context)): Boolean = runCatching {
        val tmp = File.createTempFile("import", ".img", context.cacheDir)
        context.contentResolver.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
        val orientation = ExifInterface(tmp.absolutePath)
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
        val bmp = rotate(decode(tmp.absolutePath, maxSide)!!, degrees)
        dest.parentFile?.mkdirs()
        dest.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        bmp.recycle()
        tmp.delete()
        true
    }.getOrDefault(false)
}
