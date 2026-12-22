package id.my.f1zz.ruangkatha.core.domain.repository

import id.my.f1zz.ruangkatha.core.domain.model.Book
import kotlinx.coroutines.flow.Flow

/**
 * Read access to the on-device library.
 *
 * There is no remote counterpart by design: all data is local-only (see PRD §5.5).
 */
interface LibraryRepository {

    /** Emits the full library, re-emitted whenever it changes. */
    fun observeLibrary(): Flow<List<Book>>
}
