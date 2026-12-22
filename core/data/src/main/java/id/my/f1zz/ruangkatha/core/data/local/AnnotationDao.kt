package id.my.f1zz.ruangkatha.core.data.local

import id.my.f1zz.ruangkatha.core.domain.reader.NotebookEntry
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "reader_annotations",
    primaryKeys = ["bookId", "id"],
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
internal data class AnnotationEntity(
    val bookId: String,
    val id: String,
    val createdAt: Long,
    val chapter: Int,
    val block: Int,
    val offset: Int,
    val endBlock: Int?,
    val endOffset: Int?,
    val color: String?,
    val note: String,
)

@Dao
internal interface AnnotationDao {
    @Query("""
        SELECT a.bookId, a.id, b.title, b.author, a.chapter, a.color, a.note
        FROM reader_annotations AS a JOIN books AS b ON a.bookId = b.id
        ORDER BY a.createdAt DESC, a.bookId, a.id
    """)
    fun observeNotebook(): Flow<List<NotebookEntry>>

    @Query("""
        SELECT * FROM reader_annotations WHERE bookId = :id
        ORDER BY chapter, block, offset, createdAt, id
    """)
    fun observe(id: String): Flow<List<AnnotationEntity>>

    @Query("SELECT * FROM reader_annotations WHERE bookId = :id")
    suspend fun list(id: String): List<AnnotationEntity>

    @androidx.room.Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun insertMissing(annotation: AnnotationEntity)

    @Upsert
    suspend fun save(entity: AnnotationEntity)

    @Query("DELETE FROM reader_annotations WHERE bookId = :bookId AND id = :annotationId")
    suspend fun delete(bookId: String, annotationId: String)

    @Query("DELETE FROM reader_annotations WHERE bookId = :bookId AND chapter = :chapter AND block = :block AND offset = :offset AND (endBlock IS NULL OR endOffset IS NULL)")
    suspend fun deleteBookmarksAt(bookId: String, chapter: Int, block: Int, offset: Int)
}
