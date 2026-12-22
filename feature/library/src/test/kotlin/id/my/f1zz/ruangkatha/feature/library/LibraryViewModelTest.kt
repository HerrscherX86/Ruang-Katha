package id.my.f1zz.ruangkatha.feature.library

import id.my.f1zz.ruangkatha.core.domain.reader.NotebookEntry
import id.my.f1zz.ruangkatha.core.domain.reader.HighlightColor
import id.my.f1zz.ruangkatha.core.domain.reader.ObserveNotebookUseCase
import id.my.f1zz.ruangkatha.core.domain.model.Book
import id.my.f1zz.ruangkatha.core.domain.model.ReadingStatus
import id.my.f1zz.ruangkatha.core.domain.repository.EpubImportSource
import id.my.f1zz.ruangkatha.core.domain.repository.ImportBookResult
import id.my.f1zz.ruangkatha.core.domain.repository.LibraryEdits
import id.my.f1zz.ruangkatha.core.domain.repository.LibraryRepository
import id.my.f1zz.ruangkatha.core.domain.settings.ShelfPreferences
import id.my.f1zz.ruangkatha.core.domain.settings.ShelfPreferencesRepository
import id.my.f1zz.ruangkatha.core.domain.settings.ShelfPreferencesUseCase
import id.my.f1zz.ruangkatha.core.domain.usecase.DeleteBookUseCase
import id.my.f1zz.ruangkatha.core.domain.usecase.GetLibraryUseCase
import id.my.f1zz.ruangkatha.core.domain.usecase.ImportBookUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeLibraryRepository(private val books: List<Book>) : LibraryRepository, LibraryEdits {
        override fun observeLibrary(): Flow<List<Book>> = flowOf(books)
        override suspend fun importBook(source: EpubImportSource): ImportBookResult {
            source.open().use { it.read() }
            return ImportBookResult.Imported("1", "Dune")
        }
        override suspend fun deleteBook(id: String) = Unit
    }

    private val shelf = object : ShelfPreferencesRepository {
        var value = ShelfPreferences()
        override suspend fun loadShelf() = value
        override suspend fun saveShelf(value: ShelfPreferences) {
            this.value = value
        }
    }

    @Test fun failedImportClearsBusyStateAndOffersNoOpenAction() = runTest(mainDispatcherRule.testDispatcher) {
        val model = viewModelWith(emptyList())
        model.onIntent(LibraryIntent.Import(EpubImportSource(open = { throw java.io.IOException() })))
        advanceUntilIdle()
        val state = model.uiState.value
        assertEquals(0, state.pendingImports)
        assertEquals(null, state.messages.single().bookId)
        assertTrue(state.messages.single().text.contains("Could not import"))
    }

    @Test fun layoutAndSortSurviveReopeningWhileSearchIsTemporary() = runTest(mainDispatcherRule.testDispatcher) {
        val first = viewModelWith(emptyList())
        advanceUntilIdle()
        first.onIntent(LibraryIntent.Sort(LibrarySort.AUTHOR))
        first.onIntent(LibraryIntent.ToggleLayout)
        first.onIntent(LibraryIntent.Search("book"))
        advanceUntilIdle()
        val next = viewModelWith(emptyList())
        advanceUntilIdle()
        assertEquals(LibrarySort.AUTHOR, next.uiState.value.sort)
        assertFalse(next.uiState.value.showGrid)
        assertEquals("", next.uiState.value.query)
    }

    private fun viewModelWith(books: List<Book>, entries: List<NotebookEntry> = emptyList()): LibraryViewModel {
        val repository = FakeLibraryRepository(books)
        return LibraryViewModel(
            ShelfPreferencesUseCase(shelf),
            GetLibraryUseCase(repository),
            ImportBookUseCase(repository),
            DeleteBookUseCase(repository),
            ObserveNotebookUseCase { flowOf(entries) },
        )
    }

    @Test
    fun `searching a large library preserves each order and restores the full list`() {
        val books = List(512) { index ->
            Book(
                id = index.toString(),
                title = "Volume $index",
                author = if (index % 3 == 0) "Writer" else null,
                addedAt = (index % 7).toLong(),
                lastReadAt = if (index % 2 == 0) index.toLong() else null,
            )
        }
        for (sort in LibrarySort.entries) {
            val ordered = LibraryUiState(books = books, sort = sort).sortedBooks()
            assertEquals(books.size, ordered.size)
            assertEquals(ordered.filter { it.author == "Writer" }, ordered.matching(" WRITER "))
            assertEquals(ordered.filter { it.title.startsWith("Volume 4") }, ordered.matching("volume 4"))
            assertTrue(ordered.matching("missing").isEmpty())
            assertTrue(ordered === ordered.matching("  "))
        }
    }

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

    @Test
    fun `search and sort compose without replacing the observed books`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val books = listOf(
                Book(id = "1", title = "Dune Messiah", author = "Frank Herbert", addedAt = 2),
                Book(id = "2", title = "Dune", author = "Frank Herbert", addedAt = 1, lastReadAt = 1),
                Book(id = "3", title = "Piranesi", author = "Susanna Clarke", addedAt = 3),
            )
            val viewModel = viewModelWith(books)
            advanceUntilIdle()

            viewModel.onIntent(LibraryIntent.Search(" HERBERT "))
            assertEquals(listOf("1", "2"), viewModel.uiState.value.visibleBooks.map(Book::id))

            viewModel.onIntent(LibraryIntent.Sort(LibrarySort.RECENTLY_READ))
            assertEquals(listOf("2", "1"), viewModel.uiState.value.visibleBooks.map(Book::id))
            assertEquals(books, viewModel.uiState.value.books)

            viewModel.onIntent(LibraryIntent.ToggleLayout)
            assertFalse(viewModel.uiState.value.showGrid)
        }

    @Test fun filterCombinesWithAuthorSearchAndClearsWithoutLosingSort() = runTest(mainDispatcherRule.testDispatcher) {
        val reading = Book("reading", "Long title ".repeat(50), "Jules", ReadingStatus.IN_PROGRESS, lastReadAt = 2)
        val done = Book("done", "Done", "Jules", ReadingStatus.FINISHED, lastReadAt = 4)
        val unread = Book("new", "New", null)
        val model = viewModelWith(listOf(reading, done, unread))
        advanceUntilIdle()
        model.onIntent(LibraryIntent.Sort(LibrarySort.TITLE))
        model.onIntent(LibraryIntent.Search("jULes"))
        model.onIntent(LibraryIntent.Filter(ShelfFilter.UNREAD))
        assertTrue(model.uiState.value.visibleBooks.isEmpty())
        model.onIntent(LibraryIntent.Filter(ShelfFilter.READING))
        assertEquals(listOf(reading), model.uiState.value.visibleBooks)
        model.onIntent(LibraryIntent.Filter(ShelfFilter.FINISHED))
        assertEquals(listOf(done), model.uiState.value.visibleBooks)
        model.onIntent(LibraryIntent.Filter(ShelfFilter.ALL))
        assertEquals(listOf(done, reading), model.uiState.value.visibleBooks)
        assertEquals(LibrarySort.TITLE, model.uiState.value.sort)
    }

    @Test fun recentShortcutExcludesFeaturedAndCompletedBooks() {
        val books = (1..8).map { Book("$it", "Title", null, ReadingStatus.IN_PROGRESS, lastReadAt = it.toLong()) }
        val completed = Book("done", "Finished", null, ReadingStatus.FINISHED, lastReadAt = 12)
        val shelf = (books + completed).shelf("")
        assertEquals("8", shelf.featured?.id)
        assertEquals(listOf("7", "6", "5", "4", "3"), shelf.recentBooks().map { it.id })
        assertTrue(books.take(1).shelf("").recentBooks().isEmpty())
    }

    @Test fun notebookSearchIsIndependentAndDoesNotCollapseEqualAnnotationIds() = runTest(mainDispatcherRule.testDispatcher) {
        val note = NotebookEntry("a", "1", "River", "Ada", 0, HighlightColor.BLUE, "Spare key")
        val ribbon = NotebookEntry("b", "1", "Valley", null, 0, null, "")
        val model = viewModelWith(emptyList(), listOf(note, ribbon))
        advanceUntilIdle()
        model.onIntent(LibraryIntent.ToggleSearch)
        model.onIntent(LibraryIntent.Search("shelf"))
        model.onIntent(LibraryIntent.Notebook(true))
        model.onIntent(LibraryIntent.ToggleSearch)
        assertEquals(listOf(note, ribbon), model.uiState.value.visibleEntries)
        for (query in listOf("  KEY ", "ada", "River")) {
            model.onIntent(LibraryIntent.Search(query))
            assertEquals(listOf(note), model.uiState.value.visibleEntries)
        }
        model.onIntent(LibraryIntent.Search("valley"))
        assertEquals(listOf(ribbon), model.uiState.value.visibleEntries)
        model.onIntent(LibraryIntent.Notebook(false))
        assertEquals("shelf", model.uiState.value.searchText)
        model.onIntent(LibraryIntent.Notebook(true))
        assertEquals("valley", model.uiState.value.searchText)
        model.onIntent(LibraryIntent.ToggleSearch)
        assertEquals(2, model.uiState.value.visibleEntries.size)
    }
}
