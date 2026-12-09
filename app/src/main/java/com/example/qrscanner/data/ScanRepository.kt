package com.example.qrscanner.data

import com.example.qrscanner.scan.ContentType
import com.example.qrscanner.scan.QrParser
import kotlinx.coroutines.flow.Flow

class ScanRepository(private val dao: ScanDao) {

    fun observe(query: String, type: ContentType?): Flow<List<ScanEntity>> =
        dao.observe(query.trim(), type)

    suspend fun save(rawValue: String): Long {
        val content = QrParser.parse(rawValue)
        return dao.insert(
            ScanEntity(rawValue = rawValue, type = content.type, title = content.title)
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun deleteMany(ids: Collection<Long>) {
        // SQLite limits how many values one query can take, so delete in batches
        ids.chunked(500).forEach { dao.deleteMany(it) }
    }

    suspend fun setFavourite(ids: Collection<Long>, favourite: Boolean) {
        ids.chunked(500).forEach { dao.setFavourite(it, favourite) }
    }

    suspend fun clear() = dao.clear()
}
