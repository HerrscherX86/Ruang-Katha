package id.my.f1zz.ruangkatha.core.domain.usecase

import id.my.f1zz.ruangkatha.core.domain.reader.*
import id.my.f1zz.ruangkatha.core.domain.repository.EpubImportSource
import id.my.f1zz.ruangkatha.core.domain.repository.ImportBookResult
import id.my.f1zz.ruangkatha.core.domain.repository.LibraryEdits
import id.my.f1zz.ruangkatha.core.domain.settings.*
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ReaderAndLibraryUseCasesTest {
    @Test
    fun libraryPropagatesImportResultAndDeletesRequestedBook() = runBlocking {
        val ids = mutableSetOf("existing")
        val edits = object : LibraryEdits {
            override suspend fun importBook(source: EpubImportSource): ImportBookResult {
                ids.add(checkNotNull(source.displayName()))
                return ImportBookResult.Imported("id", "new")
            }
            override suspend fun deleteBook(id: String) {
                ids.remove(id)
            }
        }
        val source = EpubImportSource({ InputStream.nullInputStream() }) { "new" }
        assertEquals(ImportBookResult.Imported("id", "new"), ImportBookUseCase(edits)(source))
        DeleteBookUseCase(edits)("existing")
        assertEquals(setOf("new"), ids)
    }

    @Test
    fun readerReopensAtSavedLocationWithPreferencesAndRequestedImages() = runBlocking {
        val repository = object : ReaderRepository {
            var current = OpenReaderBook(
                ReaderBook("A", emptyList(), emptyList()), ReadingLocation(0), ReadingPreferences(), false,
            )
            override suspend fun open(id: String) = current.takeIf { id == "a" }
            override suspend fun saveLocation(id: String, location: ReadingLocation, finished: Boolean) {
                if (id == "a") current = current.copy(location = location, finished = finished)
            }
            override suspend fun resetPreferences(id: String): ReadingPreferences {
                if (id == "a") current = current.copy(preferences = ReadingPreferences())
                return current.preferences
            }
            override suspend fun savePreferences(id: String, preferences: ReadingPreferences) {
                if (id == "a") current = current.copy(preferences = preferences)
            }
            override suspend fun readImages(id: String, paths: Set<String>) =
                paths.associateWith { id.toByteArray() }
        }
        val position = ReadingLocation(2, 6, 7)
        val prefs = ReadingPreferences(theme = ReadingTheme.SEPIA)
        SaveReadingLocationUseCase(repository)("a", position, true)
        SaveReadingPreferencesUseCase(repository)("a", prefs)
        val opened = checkNotNull(OpenBookUseCase(repository)("a"))
        assertEquals(position, opened.location)
        assertEquals(prefs, opened.preferences)
        assertTrue(opened.finished)
        assertEquals(ReadingPreferences(), ResetReadingPreferencesUseCase(repository)("a"))
        assertEquals(opened.copy(preferences = ReadingPreferences()), OpenBookUseCase(repository)("a"))
        val images = ReadBookImagesUseCase(repository)("a", setOf("map"))
        assertArrayEquals("a".toByteArray(), images["map"])
    }

    @Test
    fun annotationsAreScopedToBookAndId() = runBlocking {
        val rows = mutableMapOf<String, MutableStateFlow<List<ReaderAnnotation>>>()
        val annotations = ReaderAnnotationsUseCase(object : ReaderAnnotationsRepository {
            override fun observe(bookId: String) = rows.getOrPut(bookId) { MutableStateFlow(emptyList()) }
            override suspend fun save(bookId: String, annotation: ReaderAnnotation) {
                observe(bookId).value += annotation
            }
            override suspend fun deleteBookmarksAt(bookId: String, location: ReadingLocation) {
                observe(bookId).value = observe(bookId).value.filterNot {
                    it is ReaderAnnotation.Bookmark && it.location == location
                }
            }
            override suspend fun delete(bookId: String, annotationId: String) {
                observe(bookId).value = observe(bookId).value.filterNot { it.id == annotationId }
            }
        })
        val mark = ReaderAnnotation.Bookmark("mark", 0, ReadingLocation(0))
        annotations.save("a", mark)
        annotations.save("b", mark)
        annotations.delete("b", mark.id)
        assertEquals(mark, annotations.observe("a").first().single())
        assertTrue(annotations.observe("b").first().isEmpty())
        val duplicate = mark.copy(id = "restored")
        val other = mark.copy(id = "other", location = ReadingLocation(0, 1))
        val highlight = ReaderAnnotation.Highlight(
            "highlight", 0, ReadingRange(ReadingLocation(0), ReadingLocation(0, 0, 1)),
            HighlightColor.YELLOW, "",
        )
        annotations.save("a", duplicate)
        annotations.save("a", other)
        annotations.save("a", highlight)
        annotations.save("b", mark)
        annotations.deleteBookmarksAt("a", mark.location)
        assertEquals(listOf(other, highlight), annotations.observe("a").first())
        assertEquals(listOf(mark), annotations.observe("b").first())
    }

    @Test
    fun libraryBackupRoundTripsThroughCallerSelectedStreams() = runBlocking {
        val bytes = byteArrayOf(3, 5, 8)
        val repository = object : LibraryBackup {
            override suspend fun export(destination: () -> OutputStream): Int {
                destination().use { it.write(bytes) }
                return 1
            }
            override suspend fun restore(source: () -> InputStream): RestoreResult {
                source().use { assertArrayEquals(bytes, it.readBytes()) }
                return RestoreResult(0, 1)
            }
        }
        val output = ByteArrayOutputStream()
        assertEquals(1, ExportLibraryDataUseCase(repository).invoke { output })
        val result = ImportLibraryDataUseCase(repository).invoke { output.toByteArray().inputStream() }
        assertEquals(RestoreResult(0, 1), result)
    }
}
