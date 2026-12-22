package id.my.f1zz.ruangkatha.core.domain.reader

import java.io.StringWriter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderAnnotationsTest {
    private val book = ReaderBook(
        "A [Book]",
        listOf(
            ReaderChapter(
                "chapter.xhtml",
                "Arrival",
                true,
                listOf(
                    ReaderBlock.Text(
                        listOf(
                            ReaderInline.Text("The "),
                            ReaderInline.Image("picture.png", "Map"),
                            ReaderInline.Text("first passage"),
                        ),
                    ),
                    ReaderBlock.Text(listOf(ReaderInline.Text("The second passage"))),
                ),
                emptyMap(),
            ),
        ),
        emptyList(),
    )

    @Test
    fun `selection extends backward across blocks and keeps inline-image offsets`() {
        val anchor = ReadingRange(ReadingLocation(0, 1, 4), ReadingLocation(0, 1, 10))
        val focus = ReadingRange(ReadingLocation(0, 0, 5), ReadingLocation(0, 0, 10))

        assertEquals("first passage\nThe second", book.quotedText(anchor.including(focus)))
    }

    @Test
    fun `exports annotations and notes with literal Markdown punctuation escaped`() = runBlocking {
        val bookmark = ReaderAnnotation.Bookmark("bookmark", 1, ReadingLocation(0))
        val highlight = ReaderAnnotation.Highlight(
            "highlight", 2, ReadingRange(ReadingLocation(0, 0, 5), ReadingLocation(0, 1, 10)),
            HighlightColor.BLUE, "[A note](https://example.org)",
        )
        val useCase = ReaderAnnotationsUseCase(object : ReaderAnnotationsRepository {
            override fun observe(bookId: String) = flowOf(listOf(bookmark, highlight))
            override suspend fun save(bookId: String, annotation: ReaderAnnotation) = Unit
            override suspend fun delete(bookId: String, annotationId: String) = Unit
            override suspend fun deleteBookmarksAt(bookId: String, location: ReadingLocation) = Unit
        })

        val markdown = StringWriter()
        useCase.export("book", book, AnnotationFormat.MARKDOWN, markdown)
        assertTrue(markdown.toString().contains("# A \\[Book\\] — Annotations"))
        assertTrue(markdown.toString().contains("> first passage\n> The second"))
        assertTrue(markdown.toString().contains("\\[A note\\]\\(https://example\\.org\\)"))
        assertTrue(markdown.toString().contains("· Blue"))

        val plain = StringWriter()
        useCase.export("book", book, AnnotationFormat.TEXT, plain)
        assertTrue(plain.toString().contains("first passage\nThe second"))
        assertTrue(plain.toString().contains("[A note](https://example.org)"))
        assertTrue(plain.toString().contains("Chapter 1 · Arrival"))
    }
}
