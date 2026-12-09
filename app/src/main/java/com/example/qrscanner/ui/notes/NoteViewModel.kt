package com.example.qrscanner.ui.notes

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.qrscanner.QrScannerApp
import com.example.qrscanner.data.library.NoteEntity
import com.example.qrscanner.export.ExportFormat
import com.example.qrscanner.export.Exporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Shared by the review, view and edit screens of one note. */
class NoteViewModel(application: Application, handle: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as QrScannerApp
    private val repo = app.noteRepository
    val noteId: Long = checkNotNull(handle["noteId"])

    val note = repo.observeOne(noteId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val folders = repo.folders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val busy = MutableStateFlow(false)

    fun save(note: NoteEntity, then: () -> Unit = {}) {
        viewModelScope.launch { repo.update(note); then() }
    }

    fun toggleCheck(line: Int) {
        val n = note.value ?: return
        save(n.copy(body = Markup.toggleCheck(n.body, line)))
    }

    fun toggleFavourite() {
        val n = note.value ?: return
        viewModelScope.launch { repo.setFavourite(n.id, !n.favourite) }
    }

    fun delete(then: () -> Unit) {
        viewModelScope.launch { repo.delete(noteId); then() }
    }

    fun retake(uri: Uri) {
        viewModelScope.launch {
            busy.value = true
            repo.replacePhoto(noteId, uri)
            busy.value = false
        }
    }

    /** What to export: the typed text, or the cleaned-up handwriting image. */
    enum class Content { TEXT, IMAGE }

    fun buildFile(content: Content, format: ExportFormat, then: (File) -> Unit) {
        val n = note.value ?: return
        viewModelScope.launch {
            busy.value = true
            val file = withContext(Dispatchers.IO) {
                val dir = Exporter.exportDir(app).also { d -> d.listFiles()?.forEach { it.delete() } }
                val out = File(dir, "${Exporter.safeName(n.title)}.${format.ext}")
                when {
                    content == Content.TEXT && format == ExportFormat.PDF -> Exporter.noteTextToPdf(n.title, n.body, out)
                    content == Content.TEXT -> Exporter.noteTextToPng(n.title, n.body, out)
                    format == ExportFormat.PDF -> Exporter.imagesToPdf(
                        listOf { com.example.qrscanner.imaging.PageRenderer.decode(n.cleanImagePath, 2480) }, out
                    )
                    else -> {
                        val bmp = com.example.qrscanner.imaging.PageRenderer.decode(n.cleanImagePath, 2480)
                        if (bmp != null) Exporter.bitmapToPng(bmp, out).also { bmp.recycle() } else out
                    }
                }
            }
            busy.value = false
            then(file)
        }
    }

    fun copyOut(file: File, target: Uri, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            done(withContext(Dispatchers.IO) { Exporter.copyToUri(app, file, target) })
        }
    }
}
