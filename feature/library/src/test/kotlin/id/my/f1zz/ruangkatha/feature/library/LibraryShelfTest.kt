package id.my.f1zz.ruangkatha.feature.library

import id.my.f1zz.ruangkatha.core.domain.model.Book
import id.my.f1zz.ruangkatha.core.domain.model.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryShelfTest {
    private val first = Book("a", "First", "Mira", ReadingStatus.IN_PROGRESS, lastReadAt = 10)
    private val recent = Book("b", "Second", "Sela", ReadingStatus.IN_PROGRESS, lastReadAt = 20)
    private val done = Book("c", "Third", null, ReadingStatus.FINISHED, lastReadAt = 30)

    @Test fun featuresOneBookAndPreservesShelfOrder() {
        val shelf = listOf(done, recent, first).shelf(" ")
        assertEquals(recent, shelf.featured)
        assertEquals(listOf(done, first), shelf.remaining)
        assertEquals(emptyList<Book>(), listOf(recent).shelf("").remaining)
    }

    @Test fun searchIncludesTheFeaturedTitleAndAuthor() {
        val books = listOf(first, recent)
        assertEquals(LibraryShelf(null, listOf(recent)), books.shelf("SEC"))
        assertEquals(LibraryShelf(null, listOf(recent)), books.shelf(" sela "))
        assertEquals(LibraryShelf(null, emptyList()), books.shelf("absent"))
    }

    @Test fun tiesAreStableAcrossSorts() {
        val tied = first.copy(lastReadAt = recent.lastReadAt)
        val books = listOf(recent, tied)
        assertEquals(recent, books.shelf("").featured)
        assertEquals(recent, books.reversed().shelf("").featured)
    }

    @Test fun removalOrCompletionPromotesTheNextEligibleBook() {
        assertEquals(first, listOf(done, first).shelf("").featured)
        assertEquals(first, listOf(first, recent.copy(readingStatus = ReadingStatus.FINISHED)).shelf("").featured)
        val inactive = listOf(done, first.copy(lastReadAt = null), recent.copy(readingStatus = ReadingStatus.UNREAD))
        assertEquals(LibraryShelf(null, inactive), inactive.shelf(""))
        assertNull(emptyList<Book>().shelf("").featured)
    }

    @Test fun restoresByIdAfterPromotionAndClampsWhenTheBookDisappears() {
        val anchor = ShelfAnchor(first.id, index = 3, offset = 28)
        val promoted = first.copy(lastReadAt = 50)
        val shelf = listOf(promoted, done, recent).shelf("")
        assertEquals(0, shelf.indexFor(anchor))
        assertEquals(1, shelf.indexFor(ShelfAnchor(recent.id, 0, 0)))
        assertEquals(0, listOf(done).shelf("").indexFor(anchor))
        assertEquals(0, listOf(recent).shelf("").indexFor(anchor))
    }
}
