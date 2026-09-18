package id.my.f1zz.bacawok.core.data.repository

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLibraryRepositoryTest {

    @Test
    fun `library is empty until Phase 2 persistence lands`() = runBlocking {
        val repository = LocalLibraryRepository()

        assertTrue(repository.observeLibrary().first().isEmpty())
    }
}
