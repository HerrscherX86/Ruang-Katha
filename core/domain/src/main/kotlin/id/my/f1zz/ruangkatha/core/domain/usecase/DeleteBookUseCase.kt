package id.my.f1zz.ruangkatha.core.domain.usecase

import id.my.f1zz.ruangkatha.core.domain.repository.LibraryEdits
import javax.inject.Inject

class DeleteBookUseCase @Inject constructor(private val library: LibraryEdits) {
    suspend operator fun invoke(id: String) = library.deleteBook(id)
}
