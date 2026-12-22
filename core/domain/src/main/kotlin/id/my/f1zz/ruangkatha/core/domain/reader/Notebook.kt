package id.my.f1zz.ruangkatha.core.domain.reader

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** Metadata only. Opening the index never needs to load a publication. */
data class NotebookEntry(
    val bookId: String,
    val id: String,
    val title: String,
    val author: String?,
    val chapter: Int,
    val color: HighlightColor?,
    val note: String,
)

fun interface NotebookRepository {
    fun observeNotebook(): Flow<List<NotebookEntry>>
}

class ObserveNotebookUseCase @Inject constructor(private val repository: NotebookRepository) {
    operator fun invoke() = repository.observeNotebook()
}
