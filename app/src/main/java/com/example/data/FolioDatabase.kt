package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.PdfDocumentMeta
import com.example.model.ReadMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "documents")
data class PdfDocumentEntity(
    @PrimaryKey val id: String,
    val uriString: String,
    val name: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val downloadedAt: Long,
    val lastOpenedAt: Long,
    val pinned: Boolean,
    val lastPage: Int,
    val lastMode: String,
    val folderName: String?,
    val processed: Boolean = false,
    val sortOrder: Int = 0
)

fun PdfDocumentEntity.toMeta(): PdfDocumentMeta = PdfDocumentMeta(
    id = id,
    uriString = uriString,
    name = name,
    sizeBytes = sizeBytes,
    pageCount = pageCount,
    downloadedAt = downloadedAt,
    lastOpenedAt = lastOpenedAt,
    pinned = pinned,
    lastPage = lastPage,
    lastMode = runCatching { ReadMode.valueOf(lastMode) }.getOrDefault(ReadMode.LIQUID),
    folderName = folderName,
    processed = processed,
    sortOrder = sortOrder
)

@Dao
interface PdfDocumentDao {
    @Query("SELECT * FROM documents ORDER BY sortOrder ASC, downloadedAt DESC")
    fun observeAll(): Flow<List<PdfDocumentEntity>>

    @Query("SELECT * FROM documents WHERE uriString = :uriString LIMIT 1")
    suspend fun findByUri(uriString: String): PdfDocumentEntity?

    @Query("SELECT MIN(sortOrder) FROM documents")
    suspend fun getMinSortOrder(): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(doc: PdfDocumentEntity)

    @Query("UPDATE documents SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE documents SET processed = :processed WHERE id = :id")
    suspend fun setProcessed(id: String, processed: Boolean)

    @Query("UPDATE documents SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setSortOrder(id: String, sortOrder: Int)

    @Transaction
    suspend fun updateSortOrders(orderedIds: List<String>) {
        orderedIds.forEachIndexed { index, id ->
            setSortOrder(id, index)
        }
    }

    @Query("UPDATE documents SET lastPage = :page, lastMode = :mode, lastOpenedAt = :openedAt WHERE id = :id")
    suspend fun updateProgress(id: String, page: Int, mode: String, openedAt: Long)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [PdfDocumentEntity::class], version = 2, exportSchema = false)
abstract class FolioDatabase : RoomDatabase() {
    abstract fun documentDao(): PdfDocumentDao

    companion object {
        @Volatile
        private var instance: FolioDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN processed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE documents ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): FolioDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FolioDatabase::class.java,
                    "folio_pdf_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}

class DocumentRepository(private val dao: PdfDocumentDao) {
    val allDocuments: Flow<List<PdfDocumentMeta>> =
        dao.observeAll().map { entities -> entities.map { it.toMeta() } }

    suspend fun findByUri(uriString: String): PdfDocumentEntity? = dao.findByUri(uriString)

    suspend fun getNextTopSortOrder(): Int = (dao.getMinSortOrder() ?: 0) - 1

    suspend fun upsert(entity: PdfDocumentEntity) = dao.upsert(entity)

    suspend fun setPinned(id: String, pinned: Boolean) = dao.setPinned(id, pinned)

    suspend fun setProcessed(id: String, processed: Boolean) = dao.setProcessed(id, processed)

    suspend fun updateSortOrders(orderedIds: List<String>) = dao.updateSortOrders(orderedIds)

    suspend fun updateProgress(id: String, page: Int, mode: ReadMode, openedAt: Long) =
        dao.updateProgress(id, page, mode.name, openedAt)

    suspend fun deleteById(id: String) = dao.deleteById(id)
}
