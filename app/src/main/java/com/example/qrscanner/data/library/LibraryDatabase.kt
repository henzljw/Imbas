package com.example.qrscanner.data.library

import androidx.room.ColumnInfo
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

// ---- Scanned documents --------------------------------------------------------------------

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** Starred by the user; shown in the Favourites section. Added in database version 2. */
    @ColumnInfo(defaultValue = "0") val favourite: Boolean = false,
)

/**
 * One page photo. Edits are stored, never baked in, so they can always be changed again:
 * [rotation] is 0/90/180/270 clockwise, [quad] is the crop as four normalised corners
 * (TL, TR, BR, BL) in the rotated image, written "x,y;x,y;x,y;x,y".
 */
@Entity(
    tableName = "pages",
    foreignKeys = [ForeignKey(
        entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["docId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("docId")]
)
data class PageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val docId: Long,
    val position: Int,
    val imagePath: String,
    val rotation: Int = 0,
    val quad: String = FULL_QUAD,
) {
    companion object {
        const val FULL_QUAD = "0,0;1,0;1,1;0,1"
    }
}

data class DocumentWithPages(
    @Embedded val doc: DocumentEntity,
    @Relation(parentColumn = "id", entityColumn = "docId")
    val pages: List<PageEntity>,
) {
    val sortedPages get() = pages.sortedBy { it.position }
}

@Dao
interface DocumentDao {
    @Transaction
    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DocumentWithPages>>

    @Transaction
    @Query("SELECT * FROM documents WHERE id = :id")
    fun observe(id: Long): Flow<DocumentWithPages?>

    @Transaction
    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun get(id: Long): DocumentWithPages?

    @Insert suspend fun insert(doc: DocumentEntity): Long
    @Insert suspend fun insertPages(pages: List<PageEntity>)
    @Update suspend fun updatePage(page: PageEntity)

    @Query("UPDATE documents SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, name: String, now: Long)

    @Query("UPDATE documents SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Query("UPDATE documents SET favourite = :favourite WHERE id = :id")
    suspend fun setFavourite(id: Long, favourite: Boolean)

    @Query("DELETE FROM pages WHERE id = :pageId")
    suspend fun deletePage(pageId: Long)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: Long)
}

// ---- Snapped notes ------------------------------------------------------------------------

/**
 * [body] uses a tiny line-based markup: "# " heading, "- " bullet, "[ ] " / "[x] " checklist.
 * [uncertainWords] are words the text reader wasn't sure about, separated by "\n".
 */
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val folder: String,
    val cleanImagePath: String,
    val originalImagePath: String,
    val uncertainWords: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** Starred by the user; shown in the Favourites section. Added in database version 2. */
    @ColumnInfo(defaultValue = "0") val favourite: Boolean = false,
)

@Dao
interface NoteDao {
    @Query(
        """
        SELECT * FROM notes
        WHERE (:folder IS NULL OR folder = :folder)
          AND (:query = '' OR title LIKE '%' || :query || '%' OR body LIKE '%' || :query || '%')
        ORDER BY updatedAt DESC
        """
    )
    fun observe(query: String, folder: String?): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    fun observeOne(id: Long): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: Long): NoteEntity?

    @Query("SELECT DISTINCT folder FROM notes ORDER BY folder")
    fun observeFolders(): Flow<List<String>>

    @Insert suspend fun insert(note: NoteEntity): Long
    @Update suspend fun update(note: NoteEntity)

    @Query("UPDATE notes SET favourite = :favourite WHERE id = :id")
    suspend fun setFavourite(id: Long, favourite: Boolean)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(
    entities = [DocumentEntity::class, PageEntity::class, NoteEntity::class],
    version = 2,
    exportSchema = true
)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun noteDao(): NoteDao

    companion object {
        /** Version 2 adds favourites to documents and notes. Existing items are kept. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN favourite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notes ADD COLUMN favourite INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile private var instance: LibraryDatabase? = null

        fun get(context: Context): LibraryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext, LibraryDatabase::class.java, "library.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
