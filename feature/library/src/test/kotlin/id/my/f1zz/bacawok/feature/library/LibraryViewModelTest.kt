package id.my.f1zz.bacawok.feature.library

import id.my.f1zz.bacawok.core.domain.model.Book
import id.my.f1zz.bacawok.core.domain.model.ReadingStatus
import id.my.f1zz.bacawok.core.domain.repository.LibraryRepository
import id.my.f1zz.bacawok.core.domain.usecase.GetLibraryUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeLibraryRepository(private val books: List<Book>) : LibraryRepository {
        override fun observeLibrary(): Flow<List<Book>> = flowOf(books)
    }

    private fun viewModelWith(books: List<Book>) = LibraryViewModel(
        GetLibraryUseCase(FakeLibraryRepository(books)),
    )

    @Test
    fun `starts in loading state`() {
        val viewModel = viewModelWith(emptyList())

        assertTrue(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `publishes the library from the use case`() = runTest(mainDispatcherRule.testDispatcher) {
        val books = listOf(
            Book(id = "1", title = "Dune", author = "Frank Herbert"),
            Book(id = "2", title = "Piranesi", author = "Susanna Clarke", readingStatus = ReadingStatus.IN_PROGRESS),
        )

        val viewModel = viewModelWith(books)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(books, viewModel.uiState.value.books)
    }

    @Test
    fun `reports an empty library once loading finishes`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModelWith(emptyList())
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isEmpty)
    }
}
