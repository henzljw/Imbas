package com.example.qrscanner.export

import com.example.qrscanner.R
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.DocumentsContract
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream

enum class ExportFormat(val mime: String, val ext: String) {
    PDF("application/pdf", "pdf"),
    PNG("image/png", "png"),
}

/** Builds PDF/PNG files and hands them to other apps, storage or the printer. */
object Exporter {

    const val WHATSAPP = "com.whatsapp"
    const val KEEP = "com.google.android.keep"

    // A4 at 72 dpi, the unit PdfDocument uses
    private const val PAGE_W = 595
    private const val PAGE_H = 842

    fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun safeName(name: String) =
        name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifEmpty { "scan" }.take(80)

    // ---- Images → files ---------------------------------------------------------------------

    /** One PDF page per image, each page sized to the image's shape at A4 width. */
    fun imagesToPdf(pages: List<() -> Bitmap?>, out: File): File {
        val pdf = PdfDocument()
        try {
            pages.forEachIndexed { i, load ->
                val bmp = load() ?: return@forEachIndexed
                val h = (PAGE_W * bmp.height.toFloat() / bmp.width).toInt().coerceAtLeast(1)
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, h, i + 1).create())
                page.canvas.drawBitmap(
                    bmp, null, RectF(0f, 0f, PAGE_W.toFloat(), h.toFloat()),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
                pdf.finishPage(page)
                bmp.recycle()
            }
            out.outputStream().use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
        return out
    }

    fun bitmapToPng(bmp: Bitmap, out: File): File {
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return out
    }

    // ---- Notes text → files -----------------------------------------------------------------

    /** Turns note markup into styled text: headings, bullets and tick boxes. */
    fun noteToStyledText(title: String, body: String): CharSequence {
        val sb = SpannableStringBuilder()
        fun styled(text: String, size: Float, bold: Boolean) {
            val start = sb.length
            sb.append(text).append('\n')
            sb.setSpan(RelativeSizeSpan(size), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (bold) sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        styled(title, 1.6f, true)
        sb.append('\n')
        body.lines().forEach { line ->
            when {
                line.startsWith("# ") -> styled(line.removePrefix("# "), 1.25f, true)
                line.startsWith("- ") -> sb.append("•  ").append(line.removePrefix("- ")).append('\n')
                line.startsWith("[ ] ") -> sb.append("☐  ").append(line.removePrefix("[ ] ")).append('\n')
                line.startsWith("[x] ") -> sb.append("☑  ").append(line.removePrefix("[x] ")).append('\n')
                else -> sb.append(line).append('\n')
            }
        }
        return sb
    }

    fun notePlainText(title: String, body: String): String =
        noteToStyledText(title, body).toString().trimEnd()

    private fun layout(text: CharSequence, width: Int, textSize: Float): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            this.textSize = textSize
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.25f)
            .build()
    }

    /** Typed note as a paginated A4 PDF. */
    fun noteTextToPdf(title: String, body: String, out: File): File {
        val margin = 56
        val text = layout(noteToStyledText(title, body), PAGE_W - margin * 2, 12f)
        val usable = PAGE_H - margin * 2
        val pdf = PdfDocument()
        try {
            var line = 0
            var pageNo = 1
            while (line < text.lineCount) {
                val top = text.getLineTop(line)
                var last = line
                while (last + 1 < text.lineCount && text.getLineBottom(last + 1) - top <= usable) last++
                val bottom = text.getLineBottom(last)
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo++).create())
                page.canvas.apply {
                    save()
                    translate(margin.toFloat(), (margin - top).toFloat())
                    clipRect(0, top, PAGE_W, bottom)
                    text.draw(this)
                    restore()
                }
                pdf.finishPage(page)
                line = last + 1
            }
            out.outputStream().use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
        return out
    }

    /** Typed note rendered as one tall PNG. */
    fun noteTextToPng(title: String, body: String, out: File): File {
        val width = 1240
        val margin = 96
        val text = layout(noteToStyledText(title, body), width - margin * 2, 36f)
        val bmp = Bitmap.createBitmap(width, text.height + margin * 2, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply {
            drawColor(Color.WHITE)
            translate(margin.toFloat(), margin.toFloat())
            text.draw(this)
        }
        bitmapToPng(bmp, out)
        bmp.recycle()
        return out
    }

    // ---- Hand-off ---------------------------------------------------------------------------

    fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    /** Share files (and optional text) to any app, or straight to [targetPackage] if given. */
    fun share(
        context: Context,
        files: List<File>,
        mime: String,
        text: String? = null,
        subject: String? = null,
        targetPackage: String? = null,
    ) {
        val uris = ArrayList(files.map { uriFor(context, it) })
        val intent = when {
            uris.isEmpty() -> Intent(Intent.ACTION_SEND).setType("text/plain")
            uris.size == 1 -> Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uris[0])
            else -> Intent(Intent.ACTION_SEND_MULTIPLE).setType(mime)
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }.apply {
            text?.let { putExtra(Intent.EXTRA_TEXT, it) }
            subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
            if (uris.isNotEmpty()) {
                clipData = ClipData.newRawUri(null, uris[0]).also { clip ->
                    uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        try {
            if (targetPackage != null) {
                context.startActivity(intent.setPackage(targetPackage))
            } else {
                context.startActivity(Intent.createChooser(intent, null))
            }
        } catch (e: ActivityNotFoundException) {
            val appName = when (targetPackage) {
                WHATSAPP -> context.getString(R.string.export_whatsapp)
                KEEP -> context.getString(R.string.note_keep)
                else -> context.getString(R.string.app_an_app)
            }
            Toast.makeText(context, context.getString(R.string.msg_app_not_installed, appName), Toast.LENGTH_SHORT).show()
        }
    }

    /** Opens the system print dialog for a PDF. */
    fun print(context: Context, pdf: File, jobName: String) {
        val pm = context.getSystemService(PrintManager::class.java)
        pm.print(jobName, PdfPrintAdapter(pdf, jobName), PrintAttributes.Builder().build())
    }

    /** Writes [file] to a location the user picked with the system file picker. */
    fun copyToUri(context: Context, file: File, target: Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(target, "w")!!.use { out ->
            file.inputStream().use { it.copyTo(out) }
        }
        true
    }.getOrDefault(false)

    /** Writes several files into a folder the user picked (for multi-page PNG exports). */
    fun copyToTree(context: Context, files: List<File>, mime: String, tree: Uri): Int {
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return files.count { f ->
            runCatching {
                val doc = DocumentsContract.createDocument(context.contentResolver, parent, mime, f.name)!!
                copyToUri(context, f, doc)
            }.getOrDefault(false)
        }
    }
}

/** Feeds an existing PDF file to the Android print framework. */
private class PdfPrintAdapter(private val file: File, private val name: String) : PrintDocumentAdapter() {

    override fun onLayout(
        oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) { callback.onLayoutCancelled(); return }
        val info = PrintDocumentInfo.Builder(name)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .build()
        callback.onLayoutFinished(info, oldAttributes != newAttributes)
    }

    override fun onWrite(
        pages: Array<out PageRange>?, destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?, callback: WriteResultCallback,
    ) {
        runCatching {
            FileInputStream(file).use { input ->
                java.io.FileOutputStream(destination.fileDescriptor).use { input.copyTo(it) }
            }
        }.onSuccess {
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        }.onFailure {
            callback.onWriteFailed(it.message)
        }
    }
}
