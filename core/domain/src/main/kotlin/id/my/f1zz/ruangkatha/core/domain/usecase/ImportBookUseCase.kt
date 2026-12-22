package id.my.f1zz.ruangkatha.core.domain.usecase

import id.my.f1zz.ruangkatha.core.domain.repository.EpubImportSource
import id.my.f1zz.ruangkatha.core.domain.repository.LibraryEdits
import javax.inject.Inject

class ImportBookUseCase @Inject constructor(private val library: LibraryEdits) {
    suspend operator fun invoke(source: EpubImportSource) = library.importBook(source)
}
