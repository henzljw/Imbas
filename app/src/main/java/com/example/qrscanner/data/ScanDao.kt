package com.example.qrscanner.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.qrscanner.scan.ContentType
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDao {

    @Query(
        """
        SELECT * FROM scans
        WHERE (:type IS NULL OR type = :type)
          AND (:query = '' OR rawValue LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%')
        ORDER BY scannedAt DESC
        """
    )
    fun observe(query: String, type: ContentType?): Flow<List<ScanEntity>>

    @Insert
    suspend fun insert(scan: ScanEntity): Long

    @Query("DELETE FROM scans WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE scans SET favourite = :favourite WHERE id IN (:ids)")
    suspend fun setFavourite(ids: List<Long>, favourite: Boolean)

    @Query("DELETE FROM scans WHERE id IN (:ids)")
    suspend fun deleteMany(ids: List<Long>)

    @Query("DELETE FROM scans")
    suspend fun clear()
}
