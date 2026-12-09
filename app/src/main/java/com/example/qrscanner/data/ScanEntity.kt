package com.example.qrscanner.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.qrscanner.scan.ContentType

@Entity(tableName = "scans")
data class ScanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** The exact text decoded from the QR code. Everything else is derived from it. */
    val rawValue: String,
    /** Stored so history can be filtered by type in SQL. */
    val type: ContentType,
    /** Short label shown in lists (domain, network name, contact name…). */
    val title: String,
    val scannedAt: Long = System.currentTimeMillis(),
    /** Starred by the user; shown in the Favourites section. Added in database version 2. */
    @ColumnInfo(defaultValue = "0") val favourite: Boolean = false,
)
