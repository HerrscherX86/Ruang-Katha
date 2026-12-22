package id.my.f1zz.ruangkatha.core.domain.usecase

import id.my.f1zz.ruangkatha.core.domain.model.Book
import id.my.f1zz.ruangkatha.core.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Streams the user's library, newest state first. */
class GetLibraryUseCase @Inject constructor(
    private val libraryRepository: LibraryRepository,
) {
    operator fun invoke(): Flow<List<Book>> = libraryRepository.observeLibrary()
}
