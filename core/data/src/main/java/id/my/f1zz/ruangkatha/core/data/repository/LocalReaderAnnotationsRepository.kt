package id.my.f1zz.ruangkatha.core.data.repository

import id.my.f1zz.ruangkatha.core.domain.reader.NotebookRepository
import id.my.f1zz.ruangkatha.core.data.local.AnnotationEntity
import id.my.f1zz.ruangkatha.core.data.local.LibraryDatabase
import id.my.f1zz.ruangkatha.core.domain.reader.HighlightColor
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderAnnotation
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderAnnotationsRepository
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingLocation
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingRange
import javax.inject.Inject
import kotlinx.coroutines.flow.map

internal class LocalReaderAnnotationsRepository @Inject constructor(
    database: LibraryDatabase,
) : ReaderAnnotationsRepository, NotebookRepository {
    private val annotations = database.annotations()

    override fun observeNotebook() = annotations.observeNotebook()

    override fun observe(bookId: String) =
        annotations.observe(bookId).map { rows -> rows.mapNotNull(AnnotationEntity::toDomain) }

    override suspend fun save(bookId: String, annotation: ReaderAnnotation) {
        val highlight = annotation as? ReaderAnnotation.Highlight
        annotations.save(
            AnnotationEntity(
                bookId = bookId,
                id = annotation.id,
                createdAt = annotation.createdAt,
                chapter = annotation.location.chapter,
                block = annotation.location.block,
                offset = annotation.location.offset,
                endBlock = highlight?.range?.end?.block,
                endOffset = highlight?.range?.end?.offset,
                color = highlight?.color?.name,
                note = highlight?.note.orEmpty().take(ReaderAnnotation.Highlight.MAX_NOTE_LENGTH),
            ),
        )
    }

    override suspend fun deleteBookmarksAt(bookId: String, location: ReadingLocation) {
        annotations.deleteBookmarksAt(bookId, location.chapter, location.block, location.offset)
    }

    override suspend fun delete(bookId: String, annotationId: String) {
        annotations.delete(bookId, annotationId)
    }
}

private fun AnnotationEntity.toDomain(): ReaderAnnotation? {
    val start = ReadingLocation(chapter, block, offset)
    if (endBlock == null || endOffset == null) return ReaderAnnotation.Bookmark(id, createdAt, start)
    val end = ReadingLocation(chapter, endBlock, endOffset)
    if (end <= start) return null
    val highlightColor = HighlightColor.entries.firstOrNull { it.name == color } ?: HighlightColor.YELLOW
    return ReaderAnnotation.Highlight(id, createdAt, ReadingRange(start, end), highlightColor, note)
}
