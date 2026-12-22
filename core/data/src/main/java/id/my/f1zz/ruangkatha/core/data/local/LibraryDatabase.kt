package id.my.f1zz.ruangkatha.core.data.local

import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "books")
internal data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String?,
    val description: String?,
    val hasCover: Boolean,
    val readingStatus: String,
    val addedAt: Long,
    val lastReadAt: Long?,
)

@Dao
internal interface BookDao {
    @Query("SELECT * FROM books ORDER BY addedAt DESC, id")
    fun observeBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun find(id: String): BookEntity?

    @Query("SELECT id FROM books")
    suspend fun bookIds(): List<String>

    @Insert
    suspend fun insert(book: BookEntity)

    @androidx.room.Update
    suspend fun update(book: BookEntity)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun delete(id: String)
}

@Entity(
    tableName = "reading_positions",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
internal data class ReadingPositionEntity(
    @PrimaryKey val bookId: String,
    val chapter: Int,
    val block: Int,
    val offset: Int,
)

@Entity(
    tableName = "reading_preferences",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
internal data class ReadingPreferencesEntity(
    @PrimaryKey val bookId: String,
    val theme: String,
    val font: String,
    val fontSize: Int,
    val lineSpacing: Float,
    val margin: Int,
    val mode: String,
)

@Dao
internal interface ReaderDao {
    @Query("SELECT * FROM reading_positions WHERE bookId = :id")
    suspend fun position(id: String): ReadingPositionEntity?

    @Query("SELECT * FROM reading_preferences WHERE bookId = :id")
    suspend fun preferences(id: String): ReadingPreferencesEntity?

    @Upsert
    suspend fun savePosition(entity: ReadingPositionEntity)

    @Query("DELETE FROM reading_preferences WHERE bookId = :id")
    suspend fun clearPreferences(id: String)

    @Upsert
    suspend fun savePreferences(entity: ReadingPreferencesEntity)

    @Query("""
        UPDATE books SET lastReadAt = :timestamp,
            readingStatus = CASE
                WHEN :finished THEN 'FINISHED'
                WHEN readingStatus = 'UNREAD' THEN 'IN_PROGRESS'
                ELSE readingStatus
            END
        WHERE id = :id
    """)
    suspend fun recordReading(id: String, timestamp: Long, finished: Boolean)
}

@Database(
    entities = [BookEntity::class, ReadingPositionEntity::class, ReadingPreferencesEntity::class, AnnotationEntity::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
internal abstract class LibraryDatabase : RoomDatabase() {
    abstract fun books(): BookDao
    abstract fun reader(): ReaderDao
    abstract fun annotations(): AnnotationDao
}
