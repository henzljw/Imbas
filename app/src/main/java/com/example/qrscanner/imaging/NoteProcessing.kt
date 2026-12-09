package com.example.qrscanner.imaging

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.pow

/**
 * Makes a photo of a handwritten page look like a clean scan:
 * evens out shadows (divides by an estimated paper brightness), turns the paper white
 * and the ink dark, in greyscale.
 */
object NoteCleaner {

    fun clean(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)

        // Paper brightness map: shrink hard, then scale back up with filtering (a cheap wide blur).
        val small = Bitmap.createScaledBitmap(src, (w / 24).coerceAtLeast(4), (h / 24).coerceAtLeast(4), true)
        val bgBmp = Bitmap.createScaledBitmap(small, w, h, true)
        val bg = IntArray(w * h)
        bgBmp.getPixels(bg, 0, w, 0, 0, w, h)
        small.recycle(); bgBmp.recycle()

        for (i in px.indices) {
            val l = luma(px[i])
            val b = luma(bg[i]).coerceAtLeast(1f)
            val ratio = (l / b).coerceIn(0f, 1.2f)
            // ratio ~1 = paper → white; well below 1 = ink → dark
            var v = ((ratio - 0.62f) / (0.93f - 0.62f)).coerceIn(0f, 1f)
            v = v.pow(1.6f) // deepen the ink
            val g = (v * 255).toInt()
            px[i] = (0xFF shl 24) or (g shl 16) or (g shl 8) or g
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun luma(c: Int): Float {
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        return 0.299f * r + 0.587f * g + 0.114f * b
    }
}

/** What the text reader found, already arranged as note markup. */
data class OcrResult(val title: String?, val body: String, val uncertainWords: List<String>)

/**
 * On-device text recognition (ML Kit, bundled model — no download, works offline).
 * Neat printed handwriting reads well; joined-up writing is hit and miss, so words the
 * reader wasn't sure about are reported for the user to check.
 */
object NoteOcr {

    private const val UNSURE_BELOW = 0.55f

    suspend fun read(bitmap: Bitmap): OcrResult {
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val text = suspendCancellableCoroutine<Text?> { cont ->
                client.process(InputImage.fromBitmap(bitmap, 0))
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resume(null) }
            } ?: return OcrResult(null, "", emptyList())
            return structure(text)
        } finally {
            client.close()
        }
    }

    private fun structure(text: Text): OcrResult {
        val unsure = mutableListOf<String>()
        val blocks = text.textBlocks
            .sortedBy { it.boundingBox?.top ?: 0 }
            .map { block ->
                block.lines.map { line ->
                    line.elements.forEach { el ->
                        val conf = el.confidence
                        if (conf in 0f..UNSURE_BELOW && el.text.any { it.isLetterOrDigit() }) unsure += el.text
                    }
                    toMarkup(line.text.trim())
                }.filter { it.isNotBlank() }
            }
            .filter { it.isNotEmpty() }

        val lines = blocks.flatMapIndexed { i, b -> if (i == 0) b else listOf("") + b }.toMutableList()
        // A short first line is almost always the note's title
        val title = lines.firstOrNull()
            ?.takeIf { it.length in 1..60 && !it.startsWith("- ") && !it.startsWith("[") }
            ?.removePrefix("# ")
        if (title != null) {
            lines.removeAt(0)
            while (lines.firstOrNull()?.isBlank() == true) lines.removeAt(0)
        }
        return OcrResult(title, lines.joinToString("\n"), unsure.distinct())
    }

    private val bullet = Regex("""^[-•*·–>]\s*""")
    private val unchecked = Regex("""^(\[\s?]|☐|□|❏)\s*""")
    private val checked = Regex("""^(\[[xX✓✔]]|☑|☒|✓|✔)\s*""")

    private fun toMarkup(line: String): String = when {
        checked.containsMatchIn(line) -> "[x] " + line.replace(checked, "")
        unchecked.containsMatchIn(line) -> "[ ] " + line.replace(unchecked, "")
        bullet.containsMatchIn(line) -> "- " + line.replace(bullet, "")
        line.endsWith(":") && line.length <= 40 -> "# " + line.dropLast(1)
        else -> line
    }
}
