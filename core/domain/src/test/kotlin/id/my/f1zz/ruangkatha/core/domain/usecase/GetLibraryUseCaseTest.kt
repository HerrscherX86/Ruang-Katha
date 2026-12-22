package id.my.f1zz.ruangkatha.core.domain.usecase

import id.my.f1zz.ruangkatha.core.domain.model.Book
import id.my.f1zz.ruangkatha.core.domain.model.ReadingStatus
import id.my.f1zz.ruangkatha.core.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class GetLibraryUseCaseTest {

    private val books = listOf(
        Book(id = "1", title = "Dune", author = "Frank Herbert"),
        Book(id = "2", title = "Piranesi", author = "Susanna Clarke", readingStatus = ReadingStatus.FINISHED),
    )

    private class FakeLibraryRepository(private val books: List<Book>) : LibraryRepository {
        override fun observeLibrary(): Flow<List<Book>> = flowOf(books)
    }

    @Test
    fun `invoke returns whatever the repository emits`() = runBlocking {
        val useCase = GetLibraryUseCase(FakeLibraryRepository(books))

        assertEquals(books, useCase().first())
    }
}
