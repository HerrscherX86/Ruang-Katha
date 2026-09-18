package id.my.f1zz.bacawok.core.data.repository

import id.my.f1zz.bacawok.core.domain.model.Book
import id.my.f1zz.bacawok.core.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/**
 * Placeholder local-only [LibraryRepository].
 *
 * All app data is local-only (PRD §5.5) — there is no remote data source to fall back to and
 * none will be added. This stub returns an empty library; Room-backed persistence and cached
 * EPUB/cover assets arrive with Phase 2 (`:core:data` in PRD §6.1).
 */
class LocalLibraryRepository @Inject constructor() : LibraryRepository {

    override fun observeLibrary(): Flow<List<Book>> = flowOf(emptyList())
}
