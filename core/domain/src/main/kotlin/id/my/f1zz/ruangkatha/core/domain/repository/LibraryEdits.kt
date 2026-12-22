package id.my.f1zz.ruangkatha.core.domain.repository

import java.io.InputStream

/** The data layer opens the source on its IO dispatcher and owns closing the stream. */
class EpubImportSource(
    val open: () -> InputStream,
    val displayName: () -> String? = { null },
)

sealed interface ImportBookResult {
    data class Imported(val id: String, val title: String) : ImportBookResult
    data class AlreadyInLibrary(val id: String, val title: String) : ImportBookResult
    data object Malformed : ImportBookResult
    data object TooLarge : ImportBookResult
}

interface LibraryEdits {
    suspend fun importBook(source: EpubImportSource): ImportBookResult
    suspend fun deleteBook(id: String)
}
