package id.my.f1zz.ruangkatha.feature.library

import id.my.f1zz.ruangkatha.core.domain.repository.EpubImportSource

sealed interface LibraryIntent {
    data class Notebook(val selected: Boolean) : LibraryIntent
    data object ToggleSearch : LibraryIntent
    data object Reload : LibraryIntent
    data class Import(val source: EpubImportSource) : LibraryIntent
    data class Filter(val value: ShelfFilter) : LibraryIntent
    data class Search(val query: String) : LibraryIntent
    data class Sort(val order: LibrarySort) : LibraryIntent
    data class Details(val bookId: String?) : LibraryIntent
    data class RememberShelf(val anchor: ShelfAnchor?) : LibraryIntent
    data object ToggleLayout : LibraryIntent
    data class RequestDelete(val bookId: String) : LibraryIntent
    data object CancelDelete : LibraryIntent
    data object ConfirmDelete : LibraryIntent
    data class DismissMessage(val id: Long) : LibraryIntent
}
