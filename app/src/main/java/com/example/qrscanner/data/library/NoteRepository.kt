package com.example.qrscanner.data.library

import com.example.qrscanner.util.Perf
import com.example.qrscanner.R
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.qrscanner.imaging.NoteCleaner
import com.example.qrscanner.imaging.NoteOcr
import com.example.qrscanner.imaging.PageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NoteRepository(
    private val context: Context,
    private val dao: NoteDao,
    private val temporary: TemporaryItems,
) {

    /** Starter folders, in the phone's language. */
    private val defaultFolders: List<String>
        get() = listOf(
            context.getString(R.string.folder_work),
            context.getString(R.string.folder_study),
            context.getString(R.string.folder_personal),
        )

    fun observe(query: String, folder: String?) = dao.observe(query.trim(), folder)
    fun observeOne(id: Long) = dao.observeOne(id)
    suspend fun get(id: Long) = dao.get(id)

    /** Default folders first, then any the user made. */
    val folders: Flow<List<String>> = dao.observeFolders().map { used ->
        (defaultFolders + used.filter { it.isNotBlank() }).distinct()
    }

    private val dir get() = File(context.filesDir, "notes").apply { mkdirs() }

    /**
     * Cleans up the photo, reads the handwriting and stores a new note. Returns its id.
     * [keep] = false ("Save snapped notes" is off): it's deleted by [deleteTemporary] once the user leaves it.
     */
    suspend fun createFromPhoto(uri: Uri, keep: Boolean = true): Long? = withContext(Dispatchers.Default) {
        val processed = process(uri) ?: return@withContext null
        val id = dao.insert(
            NoteEntity(
                title = processed.title,
                body = processed.body,
                folder = context.getString(R.string.folder_personal),
                cleanImagePath = processed.clean.absolutePath,
                originalImagePath = processed.original.absolutePath,
                uncertainWords = processed.uncertain.joinToString("\n"),
            )
        )
        if (!keep) temporary.add(TemporaryItems.Kind.NOTE, id)
        id
    }

    /** Deletes notes made while saving was off. Call when the user is back on the notes list. */
    suspend fun deleteTemporary() {
        temporary.takeAll(TemporaryItems.Kind.NOTE).forEach { delete(it) }
    }

    fun keepTemporary() = temporary.forget(TemporaryItems.Kind.NOTE)

    /** "Retake": replaces the photo and text of an existing note. */
    suspend fun replacePhoto(id: Long, uri: Uri) = withContext(Dispatchers.Default) {
        val note = dao.get(id) ?: return@withContext
        val processed = process(uri) ?: return@withContext
        deleteFiles(note)
        dao.update(
            note.copy(
                title = processed.title, body = processed.body,
                cleanImagePath = processed.clean.absolutePath,
                originalImagePath = processed.original.absolutePath,
                uncertainWords = processed.uncertain.joinToString("\n"),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    private class Processed(val title: String, val body: String, val original: File, val clean: File, val uncertain: List<String>)

    private suspend fun process(uri: Uri): Processed? {
        val stamp = System.currentTimeMillis()
        val original = File(dir, "note_${stamp}_original.jpg")
        // Smaller working size on budget phones: cleaning and reading a 2400 px photo needs ~70 MB
        val side = Perf.noteMaxSide(context)
        if (!PageRenderer.importImage(context, uri, original, maxSide = side)) return null
        val photo = PageRenderer.decode(original.absolutePath, side) ?: return null
        val cleaned = NoteCleaner.clean(photo)
        val clean = File(dir, "note_${stamp}_clean.jpg")
        clean.outputStream().use { cleaned.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val ocr = NoteOcr.read(cleaned)
        photo.recycle(); cleaned.recycle()
        val fallbackTitle = context.getString(
            R.string.note_fallback_title,
            SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(stamp))
        )
        return Processed(ocr.title ?: fallbackTitle, ocr.body, original, clean, ocr.uncertainWords)
    }

    suspend fun setFavourite(id: Long, favourite: Boolean) = dao.setFavourite(id, favourite)

    suspend fun update(note: NoteEntity) = dao.update(note.copy(updatedAt = System.currentTimeMillis()))

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        dao.get(id)?.let { deleteFiles(it) }
        dao.delete(id)
    }

    private fun deleteFiles(note: NoteEntity) {
        File(note.cleanImagePath).delete()
        File(note.originalImagePath).delete()
    }
}
