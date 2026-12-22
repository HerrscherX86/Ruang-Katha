package id.my.f1zz.ruangkatha.core.domain.reader

import java.io.Writer
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

interface ReaderAnnotationsRepository {
    fun observe(bookId: String): Flow<List<ReaderAnnotation>>
    suspend fun save(bookId: String, annotation: ReaderAnnotation)
    suspend fun delete(bookId: String, annotationId: String)
    suspend fun deleteBookmarksAt(bookId: String, location: ReadingLocation)
}

class ReaderAnnotationsUseCase @Inject constructor(private val repository: ReaderAnnotationsRepository) {
    fun observe(bookId: String) = repository.observe(bookId)

    suspend fun save(bookId: String, annotation: ReaderAnnotation) = repository.save(bookId, annotation)

    suspend fun delete(bookId: String, annotationId: String) = repository.delete(bookId, annotationId)

    suspend fun deleteBookmarksAt(bookId: String, location: ReadingLocation) =
        repository.deleteBookmarksAt(bookId, location)

    suspend fun export(bookId: String, book: ReaderBook, format: AnnotationFormat, output: Writer) {
        val annotations = repository.observe(bookId).first()
        val markdown = format == AnnotationFormat.MARKDOWN

        fun heading(text: String, level: Int) {
            if (markdown) output.append("#".repeat(level)).append(' ')
            output.appendLine(if (markdown) text.singleLine().escapeMarkdown() else text.singleLine())
        }

        heading("${book.title} — Annotations", 1)
        output.appendLine()
        heading("Bookmarks", 2)
        for (bookmark in annotations.filterIsInstance<ReaderAnnotation.Bookmark>()) {
            val position = bookmark.location
            val excerpt = book.bookmarkExcerpt(position)
            val entry = book.chapterLabel(position.chapter) + if (excerpt.isNotBlank()) " · $excerpt" else ""
            output.append("- ").appendLine(if (markdown) entry.singleLine().escapeMarkdown() else entry.singleLine())
        }

        output.appendLine()
        heading("Highlights", 2)
        for (highlight in annotations.filterIsInstance<ReaderAnnotation.Highlight>()) {
            output.appendLine()
            val chapter = highlight.location.chapter
            heading("${book.chapterLabel(chapter)} · ${highlight.color.label}", 3)
            book.quotedText(highlight.range).lineSequence().forEach { line ->
                if (markdown) output.append("> ")
                output.appendLine(if (markdown) line.escapeMarkdown() else line)
            }
            if (highlight.note.isNotBlank()) {
                output.appendLine()
                output.appendLine(if (markdown) "**Note**" else "Note")
                highlight.note.lineSequence().forEach { line ->
                    output.appendLine(if (markdown) line.escapeMarkdown() else line)
                }
            }
        }
    }
}

private fun String.singleLine(): String = lineSequence().joinToString(" ")

private fun String.escapeMarkdown(): String = buildString {
    for (character in this@escapeMarkdown) {
        if (character in "\\`*_{}[]<>()#+-.!|>") append('\\')
        append(character)
    }
}
