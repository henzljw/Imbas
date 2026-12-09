package com.example.qrscanner.data.library

import com.example.qrscanner.R
import android.content.Context
import android.net.Uri
import com.example.qrscanner.imaging.PageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DocRepository(
    private val context: Context,
    private val dao: DocumentDao,
    private val temporary: TemporaryItems,
) {

    fun observeAll() = dao.observeAll()
    fun observe(id: Long) = dao.observe(id)
    suspend fun get(id: Long) = dao.get(id)

    private fun docDir(docId: Long) = File(context.filesDir, "docs/$docId")

    /**
     * Creates a document from scanned or picked images. Returns its id, or null if nothing could be read.
     * [keep] = false ("Save scanned documents" is off): it's deleted by [deleteTemporary] once the user leaves it.
     */
    suspend fun create(uris: List<Uri>, keep: Boolean = true): Long? = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext null
        val name = context.getString(
            R.string.doc_default_name,
            SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
        )
        val id = dao.insert(DocumentEntity(name = name))
        val added = addPagesInternal(id, uris, startAt = 0)
        if (added == 0) { dao.delete(id); null } else id.also { if (!keep) temporary.add(TemporaryItems.Kind.DOC, it) }
    }

    /** Deletes documents made while saving was off. Call when the user is back on the documents list. */
    suspend fun deleteTemporary() {
        temporary.takeAll(TemporaryItems.Kind.DOC).forEach { delete(it) }
    }

    fun keepTemporary() = temporary.forget(TemporaryItems.Kind.DOC)

    suspend fun addPages(docId: Long, uris: List<Uri>) = withContext(Dispatchers.IO) {
        val start = dao.get(docId)?.pages?.maxOfOrNull { it.position + 1 } ?: 0
        addPagesInternal(docId, uris, start)
        dao.touch(docId, System.currentTimeMillis())
    }

    private suspend fun addPagesInternal(docId: Long, uris: List<Uri>, startAt: Int): Int {
        val pages = uris.mapIndexedNotNull { i, uri ->
            val file = File(docDir(docId), "page_${System.nanoTime()}.jpg")
            if (PageRenderer.importImage(context, uri, file)) {
                PageEntity(docId = docId, position = startAt + i, imagePath = file.absolutePath)
            } else null
        }
        dao.insertPages(pages)
        return pages.size
    }

    suspend fun updatePage(page: PageEntity) {
        dao.updatePage(page)
        dao.touch(page.docId, System.currentTimeMillis())
    }

    suspend fun deletePage(page: PageEntity) = withContext(Dispatchers.IO) {
        dao.deletePage(page.id)
        File(page.imagePath).delete()
        dao.touch(page.docId, System.currentTimeMillis())
    }

    suspend fun setFavourite(id: Long, favourite: Boolean) = dao.setFavourite(id, favourite)

    suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim().ifEmpty { context.getString(R.string.doc_untitled) }, System.currentTimeMillis())

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        dao.delete(id)
        docDir(id).deleteRecursively()
    }
}
