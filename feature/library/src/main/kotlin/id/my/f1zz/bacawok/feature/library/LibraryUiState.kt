package id.my.f1zz.bacawok.feature.library

import id.my.f1zz.bacawok.core.domain.model.Book

/** State rendered by the library screen. */
data class LibraryUiState(
    val isLoading: Boolean = true,
    val books: List<Book> = emptyList(),
) {
    val isEmpty: Boolean get() = !isLoading && books.isEmpty()
}
