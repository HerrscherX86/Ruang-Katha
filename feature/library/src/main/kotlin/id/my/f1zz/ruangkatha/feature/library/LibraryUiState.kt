package id.my.f1zz.ruangkatha.feature.library

import id.my.f1zz.ruangkatha.core.domain.reader.NotebookEntry
import id.my.f1zz.ruangkatha.core.domain.model.Book
import id.my.f1zz.ruangkatha.core.domain.model.ReadingStatus

typealias LibrarySort = id.my.f1zz.ruangkatha.core.domain.settings.ShelfOrder

val LibrarySort.label: String
    get() = when (this) {
        LibrarySort.DATE_ADDED -> "Date added"
        LibrarySort.TITLE -> "Title"
        LibrarySort.AUTHOR -> "Author"
        LibrarySort.RECENTLY_READ -> "Recently read"
    }

enum class ShelfFilter(val label: String, val status: ReadingStatus?) {
    ALL("All", null),
    READING("Reading", ReadingStatus.IN_PROGRESS),
    UNREAD("Unread", ReadingStatus.UNREAD),
    FINISHED("Finished", ReadingStatus.FINISHED),
}

internal fun List<Book>.filteredBy(filter: ShelfFilter): List<Book> =
    if (filter == ShelfFilter.ALL) this else filter { it.readingStatus == filter.status }

internal fun LibraryShelf.recentBooks() = remaining
    .filter { it.readingStatus == ReadingStatus.IN_PROGRESS && it.lastReadAt != null }
    .sortedWith(compareByDescending<Book> { it.lastReadAt }.thenByDescending { it.id })
    .take(5)

data class ShelfAnchor(val bookId: String?, val index: Int, val offset: Int)

data class LibraryMessage(val id: Long, val text: String, val bookId: String? = null)

data class LibraryUiState(
    val isLoading: Boolean = true,
    val books: List<Book> = emptyList(),
    val filter: ShelfFilter = ShelfFilter.ALL,
    val notebook: Boolean = false,
    val entries: List<NotebookEntry> = emptyList(),
    val notebookFailed: Boolean = false,
    val notebookQuery: String = "",
    val notebookSearching: Boolean = false,
    val searching: Boolean = false,
    val query: String = "",
    val sort: LibrarySort = LibrarySort.DATE_ADDED,
    val showGrid: Boolean = true,
    val anchor: ShelfAnchor? = null,
    val detailsId: String? = null,
    val pendingImports: Int = 0,
    val bookToDelete: Book? = null,
    val loadFailed: Boolean = false,
    val messages: List<LibraryMessage> = emptyList(),
) {
    val searchOpen get() = if (notebook) notebookSearching else searching
    val searchText get() = if (notebook) notebookQuery else query

    val visibleEntries: List<NotebookEntry> get() {
        val text = notebookQuery.trim()
        if (text.isEmpty()) return entries
        return entries.filter {
            it.title.contains(text, ignoreCase = true) || it.author?.contains(text, ignoreCase = true) == true ||
                it.note.contains(text, ignoreCase = true)
        }
    }

    val isEmpty: Boolean get() = !isLoading && books.isEmpty()

    val visibleBooks: List<Book> get() = sortedBooks().matching(query).filteredBy(filter)

    internal fun sortedBooks(): List<Book> {
        val byTitle = compareBy(String.CASE_INSENSITIVE_ORDER, Book::title)
        val byDateAdded = compareByDescending(Book::addedAt)
        return when (sort) {
            LibrarySort.DATE_ADDED -> books.sortedWith(byDateAdded.then(byTitle))
            LibrarySort.TITLE -> books.sortedWith(byTitle)
            LibrarySort.AUTHOR -> books.sortedWith(
                compareBy(nullsLast(String.CASE_INSENSITIVE_ORDER), Book::author).then(byTitle),
            )
            LibrarySort.RECENTLY_READ -> books.sortedWith(
                compareByDescending(Book::lastReadAt).then(byDateAdded).then(byTitle),
            )
        }
    }
}

internal fun List<Book>.matching(query: String): List<Book> {
    val search = query.trim()
    if (search.isEmpty()) return this
    return filter { book ->
        book.title.contains(search, ignoreCase = true) ||
            book.author?.contains(search, ignoreCase = true) == true
    }
}

internal data class LibraryShelf(val featured: Book?, val remaining: List<Book>)

internal fun List<Book>.shelf(query: String): LibraryShelf {
    if (query.isNotBlank()) return LibraryShelf(null, matching(query))
    val current = asSequence()
        .filter { it.readingStatus == ReadingStatus.IN_PROGRESS && it.lastReadAt != null }
        .maxWithOrNull(compareBy<Book> { it.lastReadAt }.thenBy { it.id })
    return LibraryShelf(current, if (current == null) this else filterNot { it.id == current.id })
}

internal fun LibraryShelf.indexFor(anchor: ShelfAnchor): Int {
    if (anchor.index == 0 && anchor.bookId == null) return 0
    if (featured != null && featured.id == anchor.bookId) return 0
    val index = remaining.indexOfFirst { it.id == anchor.bookId }
    if (index >= 0) return index
    if (remaining.isEmpty()) return 0
    return anchor.index.coerceAtMost(remaining.lastIndex)
}
