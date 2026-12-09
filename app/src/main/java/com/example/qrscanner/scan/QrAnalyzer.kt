package com.example.qrscanner.scan

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.atomic.AtomicBoolean

private fun qrOnlyScanner() = BarcodeScanning.getClient(
    BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .build()
)

/**
 * Where a code was found, in the upright camera image (pixels), plus that image's size.
 * Lets the UI move the viewfinder onto the real code.
 */
data class QrBox(val left: Float, val top: Float, val right: Float, val bottom: Float, val imageWidth: Float, val imageHeight: Float)

/**
 * Reads camera frames and reports the first QR code found (and where it is).
 * After a hit it pauses itself until [resume] is called, so one code isn't reported many times.
 */
class QrAnalyzer(private val onFound: (String, QrBox?) -> Unit) : ImageAnalysis.Analyzer {

    private val scanner = qrOnlyScanner()
    private val paused = AtomicBoolean(false)

    // The code just handled is ignored until it has been out of view for a moment,
    // so closing the sheet (or returning from the browser) doesn't instantly re-trigger it.
    @Volatile private var lastValue: String? = null
    @Volatile private var lastSeenAt = 0L

    fun resume() = paused.set(false)

    fun close() = scanner.close()

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (paused.get() || mediaImage == null) {
            imageProxy.close()
            return
        }
        val rotation = imageProxy.imageInfo.rotationDegrees
        // ML Kit reports boxes in the upright image, so swap width/height for portrait frames
        val sideways = rotation == 90 || rotation == 270
        val uprightW = (if (sideways) imageProxy.height else imageProxy.width).toFloat()
        val uprightH = (if (sideways) imageProxy.width else imageProxy.height).toFloat()
        val image = InputImage.fromMediaImage(mediaImage, rotation)
        scanner.process(image)
            .addOnSuccessListener { codes ->
                val code = codes.firstOrNull { !it.rawValue.isNullOrEmpty() } ?: return@addOnSuccessListener
                val value = code.rawValue!!
                val box = code.boundingBox?.let {
                    QrBox(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat(), uprightW, uprightH)
                }
                val now = System.currentTimeMillis()
                val repeat = value == lastValue && now - lastSeenAt < REPEAT_GAP_MS
                lastValue = value
                lastSeenAt = now
                if (!repeat && paused.compareAndSet(false, true)) onFound(value, box)
            }
            .addOnCompleteListener { imageProxy.close() }
    }

    private companion object {
        const val REPEAT_GAP_MS = 2_000L
    }
}

/** Decodes a QR code from a picture the user picked. Calls back with null if none is found. */
object ImageQrReader {
    fun read(context: Context, uri: Uri, onResult: (String?) -> Unit) {
        val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrElse {
            onResult(null); return
        }
        val scanner = qrOnlyScanner()
        scanner.process(image)
            .addOnSuccessListener { codes ->
                onResult(codes.firstNotNullOfOrNull { it.rawValue?.takeIf(String::isNotEmpty) })
            }
            .addOnFailureListener { onResult(null) }
            .addOnCompleteListener { scanner.close() }
    }
}
