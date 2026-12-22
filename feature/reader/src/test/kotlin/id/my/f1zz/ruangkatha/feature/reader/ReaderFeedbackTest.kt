package id.my.f1zz.ruangkatha.feature.reader

import androidx.lifecycle.SavedStateHandle
import id.my.f1zz.ruangkatha.core.domain.reader.*
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderFeedbackTest {
    @get:Rule val main = MainDispatcherRule()

    private val images = mutableListOf<ByteArray>()
    private val saved = mutableListOf<ReaderAnnotation>()
    private val finished = mutableListOf<ReadingLocation>()
    private val positions = mutableListOf<Pair<ReadingLocation, Boolean>>()
    private var existing = emptyList<ReaderAnnotation>()
    private var previouslyFinished = false
    private var fail = true

    private val repository = object : ReaderRepository {
        override suspend fun open(id: String) = OpenReaderBook(
            ReaderBook(
                "Book",
                List(2) { index ->
                    ReaderChapter("$index.xhtml", "Chapter", true,
                        listOf(ReaderBlock.Text(listOf(ReaderInline.Text("Text")))), emptyMap())
                },
                emptyList(),
            ), ReadingLocation(0), ReadingPreferences(), previouslyFinished,
        )
        override suspend fun readImages(id: String, paths: Set<String>) =
            mapOf("plate.png" to byteArrayOf(1, 2, 3)).filterKeys { it in paths }
        override suspend fun savePreferences(id: String, preferences: ReadingPreferences) = Unit
        override suspend fun resetPreferences(id: String) = ReadingPreferences()
        override suspend fun saveLocation(id: String, location: ReadingLocation, finished: Boolean) {
            if (finished) {
                if (fail) throw IOException()
                this@ReaderFeedbackTest.finished.add(location)
            }
            positions.add(location to finished)
        }
    }

    private val annotations = object : ReaderAnnotationsRepository {
        override fun observe(bookId: String) = flowOf(existing)
        override suspend fun delete(bookId: String, annotationId: String) = Unit
        override suspend fun deleteBookmarksAt(bookId: String, location: ReadingLocation) {
            if (fail) throw IOException()
            saved.removeAll { it is ReaderAnnotation.Bookmark && it.location == location }
        }
        override suspend fun save(bookId: String, annotation: ReaderAnnotation) {
            if (fail) throw IOException()
            saved.add(annotation)
        }
    }

    private fun reader(preview: String? = null) = ReaderViewModel(
        SavedStateHandle(mapOf(READER_BOOK_ID to "book", READER_ANNOTATION_ID to preview)),
        OpenBookUseCase(repository), ReadBookImagesUseCase(repository),
        SaveReadingLocationUseCase(repository), ResetReadingPreferencesUseCase(repository),
        SaveReadingPreferencesUseCase(repository), ReaderAnnotationsUseCase(annotations),
        SaveBookImageUseCase(repository) { bytes ->
            if (fail) throw IOException()
            images.add(bytes)
        },
    )

    @Test fun imageSaveRequiresConfirmationAndRetriesWithoutMoving() = runTest(main.testDispatcher) {
        val model = reader()
        advanceUntilIdle()
        val before = model.uiState.value
        model.onIntent(ReaderIntent.ImageOptions("plate.png"))
        model.onIntent(ReaderIntent.Back)
        model.onIntent(ReaderIntent.SaveImage)
        advanceUntilIdle()
        assertEquals(before, model.uiState.value)
        model.onIntent(ReaderIntent.ImageOptions("plate.png"))
        model.onIntent(ReaderIntent.SaveImage)
        advanceUntilIdle()
        assertFalse(model.uiState.value.savingImage)
        assertTrue(model.uiState.value.annotationMessage!!.contains("Could not save image"))
        fail = false
        model.onIntent(ReaderIntent.ImageOptions("plate.png"))
        repeat(2) { model.onIntent(ReaderIntent.SaveImage) }
        advanceUntilIdle()
        assertArrayEquals(byteArrayOf(1, 2, 3), images.single())
        assertEquals(before.location, model.uiState.value.location)
        assertEquals(before.selection, model.uiState.value.selection)
        assertNull(model.uiState.value.imageToSave)
    }

    @Test fun retryPreservesOriginalBookmarkAndCoalescesTaps() = runTest(main.testDispatcher) {
        val model = reader()
        advanceUntilIdle()
        repeat(3) { model.onIntent(ReaderIntent.ToggleBookmark(ReadingLocation(0), ReadingLocation(0), null)) }
        assertNull(model.uiState.value.savedBookmark)
        advanceUntilIdle()
        val failed = checkNotNull(model.uiState.value.failedBookmark)
        assertTrue(model.uiState.value.annotations.isEmpty())
        model.onIntent(ReaderIntent.ReadAt(ReadingLocation(0, 4)))
        fail = false
        repeat(3) { model.onIntent(ReaderIntent.RetryBookmark) }
        advanceUntilIdle()
        assertEquals(listOf(failed.bookmark), saved)
        assertEquals(ReadingLocation(0), saved.single().location)
        assertEquals(failed, model.uiState.value.savedBookmark)
        assertNull(model.uiState.value.failedBookmark)
    }

    @Test fun removeRetriesAtOriginalLocationAndLeavesOtherBookmarks() = runTest(main.testDispatcher) {
        val model = reader()
        advanceUntilIdle()
        fail = false
        val start = ReadingLocation(0)
        val end = ReadingLocation(1)
        val toggle = ReaderIntent.ToggleBookmark(start, start, end)
        model.onIntent(toggle)
        advanceUntilIdle()
        assertEquals(1, saved.size)
        fail = true
        repeat(3) { model.onIntent(toggle) }
        advanceUntilIdle()
        assertTrue(model.uiState.value.failedBookmark!!.remove)
        assertEquals(1, saved.size)
        model.onIntent(ReaderIntent.ReadAt(ReadingLocation(0, 1)))
        fail = false
        model.onIntent(ReaderIntent.RetryBookmark)
        advanceUntilIdle()
        assertTrue(saved.isEmpty())
        assertTrue(model.uiState.value.annotations.isEmpty())
        assertTrue(model.uiState.value.savedBookmark!!.remove)
    }

    @Test fun bookmarkLookupPrefersExactAnchorThenVisibleRange() {
        val start = ReadingLocation(0, 0, 10)
        val end = ReadingLocation(0, 0, 30)
        val first = ReaderAnnotation.Bookmark("legacy", 0, ReadingLocation(0, 0, 15))
        val second = ReaderAnnotation.Bookmark("second", 1, ReadingLocation(0, 0, 20))
        val boundary = ReaderAnnotation.Bookmark("boundary", 2, end)
        val state = ReaderUiState(annotations = listOf(boundary, second, first))
        assertEquals(first, state.bookmarkIn(start, start, end))
        assertEquals(second, state.bookmarkIn(second.location, start, end))
        assertNull(state.copy(annotations = listOf(boundary)).bookmarkIn(start, start, end))
        assertNull(state.bookmarkIn(start, start, null))
    }

    @Test fun navigationPreviewDoesNotMoveAndCommittedJumpCanReturn() = runTest(main.testDispatcher) {
        val model = reader()
        advanceUntilIdle()
        model.onIntent(ReaderIntent.Panel(ReaderPanel.NAVIGATION))
        model.onIntent(ReaderIntent.Panel(null))
        assertEquals(ReadingLocation(0), model.uiState.value.location)
        assertNull(model.uiState.value.previousPassage)
        val second = ReadingLocation(1)
        model.onIntent(ReaderIntent.JumpToPassage(second))
        assertEquals(second, model.uiState.value.location)
        assertEquals(ReadingLocation(0), model.uiState.value.previousPassage)
        model.onIntent(ReaderIntent.ReturnToPassage)
        assertEquals(ReadingLocation(0), model.uiState.value.location)
        assertNull(model.uiState.value.previousPassage)
        advanceUntilIdle()
    }

    @Test fun completionRequiresSuccessfulWriteAndCanBeRetried() = runTest(main.testDispatcher) {
        val model = reader()
        advanceUntilIdle()
        model.onIntent(ReaderIntent.FinishBook)
        assertFalse(model.uiState.value.finished)
        advanceUntilIdle()
        assertFalse(model.uiState.value.finished)
        assertNull(model.uiState.value.panel)
        assertNotNull(model.uiState.value.annotationMessage)
        fail = false
        repeat(3) { model.onIntent(ReaderIntent.FinishBook) }
        advanceUntilIdle()
        assertEquals(listOf(ReadingLocation(0)), finished)
        assertTrue(model.uiState.value.finished)
        assertEquals(ReaderPanel.FINISHED, model.uiState.value.panel)
    }

    @Test fun sessionComfortDoesNotOverrideTypographyOrLocation() = runTest(main.testDispatcher) {
        val model = reader()
        advanceUntilIdle()
        val original = model.uiState.value
        model.onIntent(ReaderIntent.KeepScreenOn(true))
        model.onIntent(ReaderIntent.Brightness(-2))
        assertEquals(original.copy(keepScreenOn = true, brightness = 5), model.uiState.value)
        model.onIntent(ReaderIntent.Brightness(105))
        assertEquals(100, model.uiState.value.brightness)
        model.onIntent(ReaderIntent.Brightness(null))
        model.onIntent(ReaderIntent.KeepScreenOn(false))
        assertEquals(original, model.uiState.value)
        model.onIntent(ReaderIntent.Preferences(original.preferences.copy(font = ReadingFont.MONOSPACE)))
        assertTrue(model.uiState.value.customAppearance)
        assertEquals(ReadingFont.MONOSPACE, model.uiState.value.preferences.font)
        model.onIntent(ReaderIntent.ResetPreferences)
        advanceUntilIdle()
        assertEquals(original, model.uiState.value)
    }

    @Test fun searchRetainsAncestorsAndJumpsCanReturn() = runTest(main.testDispatcher) {
        val model = reader()
        advanceUntilIdle()
        val child = ReaderContentsEntry("Hidden Bay", "1.xhtml", null, emptyList())
        val parent = ReaderContentsEntry("Part I", null, null, listOf(child))
        val book = model.uiState.value.book!!.copy(contents = listOf(parent))
        assertEquals(listOf(ContentsRow(parent, 0), ContentsRow(child, 1)), book.contentsMatching(" BAY "))
        assertTrue(book.contentsMatching("Chapter").isEmpty())
        assertTrue(book.contentsMatching("missing").isEmpty())
        model.onIntent(ReaderIntent.Panel(ReaderPanel.CONTENTS))
        model.onIntent(ReaderIntent.PanelSearch("bay"))
        model.onIntent(ReaderIntent.Follow("1.xhtml", null))
        assertEquals("", model.uiState.value.panelQuery)
        assertEquals(ReadingLocation(1), model.uiState.value.location)
        model.onIntent(ReaderIntent.ReturnToPassage)
        assertEquals(ReadingLocation(0), model.uiState.value.location)
    }

    @Test fun annotationsMatchNotesQuotesExcerptsAndChapterLabels() = runTest(main.testDispatcher) {
        val model = reader()
        advanceUntilIdle()
        val book = model.uiState.value.book!!
        val bookmark = ReaderAnnotation.Bookmark("a", 1, ReadingLocation(0))
        val highlight = ReaderAnnotation.Highlight("b", 2,
            ReadingRange(ReadingLocation(1), ReadingLocation(1, 0, 4)), HighlightColor.BLUE, "A reminder")
        val marks = listOf(bookmark, highlight)
        assertEquals(marks, book.annotationsMatching(marks, "TEXT"))
        assertEquals(listOf(highlight), book.annotationsMatching(marks, " reminder "))
        assertEquals(listOf(bookmark), book.annotationsMatching(marks, "Chapter 1"))
        assertTrue(book.annotationsMatching(marks, "absent").isEmpty())
    }

    @Test fun publisherContentsDoNotExpandSplitFilesAndBrokenLinksGetFallbacks() = runTest(main.testDispatcher) {
        val base = repository.open("book").book
        val chapters = List(38) { base.chapters.first().copy(path = "$it.xhtml", title = "Book") }
        val entries = List(15) {
            ReaderContentsEntry(if (it == 14) "Copyright" else "Part $it", "$it.xhtml", "start", emptyList())
        }
        val book = base.copy(chapters = chapters, contents = entries)
        assertEquals(entries, book.contentsMatching("").map { it.entry })
        assertTrue(book.contentsMatching("Book").isEmpty())
        val damaged = book.copy(contents = listOf(entries.first().copy(path = "missing")))
        assertEquals(chapters.map { it.path }, damaged.contentsMatching("").map { it.entry.path })
        assertEquals("Chapter 38", damaged.contentsMatching("").last().entry.title)
    }

    @Test fun completionRequiresLastReadablePageAndNeverRoundsUpEarly() = runTest(main.testDispatcher) {
        fail = false
        val model = reader()
        advanceUntilIdle()
        val book = model.uiState.value.book!!
        val auxiliary = book.chapters.first().copy(linear = false)
        val withExtras = book.copy(chapters = book.chapters + auxiliary + auxiliary.copy(linear = true, blocks = emptyList()))
        assertEquals(99, book.percent(1, ViewportProgress(199, 200)))
        assertEquals(100, withExtras.percent(1, ViewportProgress(atEnd = true)))
        assertTrue(withExtras.percent(2, ViewportProgress(atEnd = true)) < 100)
        model.onIntent(ReaderIntent.ReachedEnd(ReadingLocation(0)))
        model.onIntent(ReaderIntent.ReachedEnd(ReadingLocation(1)))
        advanceUntilIdle()
        assertTrue(finished.isEmpty())
        model.onIntent(ReaderIntent.MoveChapter(1))
        repeat(3) { model.onIntent(ReaderIntent.ReachedEnd(ReadingLocation(1))) }
        model.onIntent(ReaderIntent.Back)
        advanceUntilIdle()
        assertTrue(model.uiState.value.finished)
        assertTrue(model.uiState.value.exitReady)
        assertNull(model.uiState.value.panel)
        assertEquals(listOf(ReadingLocation(1)), finished)
    }

    @Test fun previewCanNavigateAndEditBookmarksWithoutAnyProgressWrites() = runTest(main.testDispatcher) {
        existing = listOf(ReaderAnnotation.Bookmark("visit", 7, ReadingLocation(1)))
        fail = false
        val model = reader("visit")
        advanceUntilIdle()
        assertTrue(model.uiState.value.preview)
        assertEquals(ReadingLocation(1), model.uiState.value.location)
        model.onIntent(ReaderIntent.FinishBook)
        model.onIntent(ReaderIntent.ReachedEnd(ReadingLocation(1)))
        model.onIntent(ReaderIntent.ReadAt(ReadingLocation(1, 0, 2)))
        model.onIntent(ReaderIntent.Follow("0.xhtml", null))
        model.onIntent(ReaderIntent.ToggleBookmark(ReadingLocation(0), ReadingLocation(0), null))
        model.onIntent(ReaderIntent.ReturnToPassage)
        model.onIntent(ReaderIntent.Back)
        advanceUntilIdle()
        assertTrue(positions.isEmpty())
        assertEquals(ReadingLocation(0), saved.single().location)
        assertTrue(model.uiState.value.exitReady)
    }

    @Test fun previewAdoptsOnceAndFailedSaveStaysRecoverable() = runTest(main.testDispatcher) {
        previouslyFinished = true
        existing = listOf(ReaderAnnotation.Bookmark("visit", 7, ReadingLocation(1)))
        val model = reader("visit")
        advanceUntilIdle()
        model.onIntent(ReaderIntent.Follow("0.xhtml", null))
        val anchor = ReadingLocation(0, 0, 2)
        val commit = ReaderIntent.ReadFromHere(anchor, false)
        model.onIntent(commit)
        advanceUntilIdle()
        assertTrue(model.uiState.value.preview)
        assertFalse(model.uiState.value.adopting)
        assertTrue(positions.isEmpty())
        fail = false
        repeat(2) { model.onIntent(commit) }
        advanceUntilIdle()
        assertFalse(model.uiState.value.preview)
        assertEquals(listOf(anchor to true), positions)
        assertEquals(anchor, model.uiState.value.location)
        assertTrue(model.uiState.value.finished)
    }

    @Test fun adoptingLastPageCommitsPositionAndCompletionTogether() = runTest(main.testDispatcher) {
        fail = false
        val end = ReadingLocation(1)
        existing = listOf(ReaderAnnotation.Bookmark("visit", 7, end))
        val model = reader("visit")
        advanceUntilIdle()
        model.onIntent(ReaderIntent.ReadFromHere(end, true))
        advanceUntilIdle()
        assertEquals(listOf(end to true), positions)
        assertTrue(model.uiState.value.finished)
    }

    @Test fun unavailableNotebookItemNeverOpensAsNormalReading() = runTest(main.testDispatcher) {
        existing = listOf(ReaderAnnotation.Bookmark("bad", 7, ReadingLocation(14)))
        for (id in listOf("missing", "bad")) {
            val model = reader(id)
            advanceUntilIdle()
            assertFalse(model.uiState.value.loading)
            assertNull(model.uiState.value.book)
            assertTrue(positions.isEmpty())
        }
    }
}
