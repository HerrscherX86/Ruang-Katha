package id.my.f1zz.ruangkatha.feature.reader

import kotlinx.coroutines.flow.first
import id.my.f1zz.ruangkatha.core.domain.reader.SaveBookImageUseCase
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.my.f1zz.ruangkatha.core.domain.reader.AnnotationFormat
import id.my.f1zz.ruangkatha.core.domain.reader.HighlightColor
import id.my.f1zz.ruangkatha.core.domain.reader.OpenBookUseCase
import id.my.f1zz.ruangkatha.core.domain.reader.ReadBookImagesUseCase
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderAnnotation
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderAnnotationsUseCase
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBook
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBlock
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingLocation
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingPreferences
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingRange
import id.my.f1zz.ruangkatha.core.domain.reader.ResetReadingPreferencesUseCase
import id.my.f1zz.ruangkatha.core.domain.reader.SaveReadingLocationUseCase
import id.my.f1zz.ruangkatha.core.domain.reader.SaveReadingPreferencesUseCase
import id.my.f1zz.ruangkatha.core.domain.reader.quotedText
import id.my.f1zz.ruangkatha.core.domain.reader.readingText
import java.io.OutputStream
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val READER_BOOK_ID = "readerBookId"

const val READER_ANNOTATION_ID = "readerAnnotationId"

internal enum class ReaderPanel { CONTENTS, APPEARANCE, ANNOTATIONS, FINISHED, HIGHLIGHTS, NAVIGATION, FINISH_CONFIRM }

internal data class BookmarkEdit(val bookmark: ReaderAnnotation.Bookmark, val remove: Boolean)

internal data class TextSelection(val anchor: ReadingRange, val range: ReadingRange = anchor)

internal sealed interface ReaderIntent {
    data class ImageOptions(val path: String?) : ReaderIntent
    data object SaveImage : ReaderIntent
    data object Retry : ReaderIntent
    data object ReturnToPassage : ReaderIntent
    data object ToggleControls : ReaderIntent
    data class PanelSearch(val query: String) : ReaderIntent
    data class KeepScreenOn(val enabled: Boolean) : ReaderIntent
    data class Brightness(val percent: Int?) : ReaderIntent
    data class Panel(val panel: ReaderPanel?) : ReaderIntent
    data class MoveChapter(val direction: Int) : ReaderIntent
    data class Follow(val path: String, val fragment: String?) : ReaderIntent
    data class ReadAt(val location: ReadingLocation) : ReaderIntent
    data class Preferences(val value: ReadingPreferences) : ReaderIntent
    data object ResetPreferences : ReaderIntent
    data class ReadFromHere(val anchor: ReadingLocation, val atEnd: Boolean) : ReaderIntent
    data class ReachedEnd(val anchor: ReadingLocation) : ReaderIntent
    data object FinishBook : ReaderIntent
    data class ToggleBookmark(val anchor: ReadingLocation, val pageStart: ReadingLocation, val pageEnd: ReadingLocation?) : ReaderIntent
    data class JumpToPassage(val location: ReadingLocation) : ReaderIntent
    data object RetryBookmark : ReaderIntent
    data object DismissBookmarkError : ReaderIntent
    data object BookmarkFeedbackShown : ReaderIntent
    data object ReturnToLibrary : ReaderIntent
    data class StartSelection(val word: ReadingRange) : ReaderIntent
    data class ExtendSelection(val word: ReadingRange) : ReaderIntent
    data object ClearSelection : ReaderIntent
    data object NewHighlight : ReaderIntent
    data class EditHighlight(val highlight: ReaderAnnotation.Highlight) : ReaderIntent
    data class HighlightColorChanged(val color: HighlightColor) : ReaderIntent
    data class NoteChanged(val note: String) : ReaderIntent
    data object SaveHighlight : ReaderIntent
    data object CancelHighlight : ReaderIntent
    data class JumpToAnnotation(val annotation: ReaderAnnotation) : ReaderIntent
    data class RemoveAnnotation(val annotation: ReaderAnnotation?) : ReaderIntent
    data object ConfirmRemoveAnnotation : ReaderIntent
    data class ExportAnnotations(val format: AnnotationFormat, val open: () -> OutputStream) : ReaderIntent
    data object DismissAnnotationMessage : ReaderIntent
    data object Back : ReaderIntent
    data object ClearSaveError : ReaderIntent
}

internal data class ReaderUiState(
    val book: ReaderBook? = null,
    val location: ReadingLocation = ReadingLocation(0),
    val previousPassage: ReadingLocation? = null,
    val navigation: Int = 0,
    val preferences: ReadingPreferences = ReadingPreferences(),
    val customAppearance: Boolean = false,
    val panelQuery: String = "",
    val keepScreenOn: Boolean = false,
    val brightness: Int? = null,
    val loading: Boolean = true,
    val showControls: Boolean = true,
    val panel: ReaderPanel? = null,
    val preview: Boolean = false,
    val adopting: Boolean = false,
    val completing: Boolean = false,
    val finished: Boolean = false,
    val finishing: Boolean = false,
    val imageToSave: String? = null,
    val savingImage: Boolean = false,
    val savingBookmark: Boolean = false,
    val failedBookmark: BookmarkEdit? = null,
    val savedBookmark: BookmarkEdit? = null,
    val isExiting: Boolean = false,
    val exitReady: Boolean = false,
    val saveFailed: Boolean = false,
    val annotations: List<ReaderAnnotation> = emptyList(),
    val selection: TextSelection? = null,
    val highlightDraft: ReaderAnnotation.Highlight? = null,
    val savingHighlight: Boolean = false,
    val annotationToRemove: ReaderAnnotation? = null,
    val exportingAnnotations: Boolean = false,
    val annotationMessage: String? = null,
)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val handle: SavedStateHandle,
    private val openBook: OpenBookUseCase,
    private val readImages: ReadBookImagesUseCase,
    private val saveLocation: SaveReadingLocationUseCase,
    private val resetPreferences: ResetReadingPreferencesUseCase,
    private val savePreferences: SaveReadingPreferencesUseCase,
    private val annotations: ReaderAnnotationsUseCase,
    private val saveImage: SaveBookImageUseCase,
) : ViewModel() {
    private val bookId = handle.get<String>(READER_BOOK_ID).orEmpty()
    private val previewId get() = handle.get<String>(READER_ANNOTATION_ID)
    private val state = MutableStateFlow(ReaderUiState(preview = previewId != null))
    internal val uiState = state.asStateFlow()

    private var preferenceRevision = 0L

    private sealed interface Write {
        data class ResetPreferences(val revision: Long) : Write
        data class Image(val path: String) : Write
        data class Finish(val location: ReadingLocation, val automatic: Boolean = false) : Write
        data class Adopt(val location: ReadingLocation, val finished: Boolean) : Write
        data class Location(val location: ReadingLocation, val finished: Boolean) : Write
        data class Preferences(val preferences: ReadingPreferences) : Write
        data class Bookmark(val edit: BookmarkEdit) : Write
        data class Annotation(val value: ReaderAnnotation) : Write
        data class RemoveAnnotation(val id: String) : Write
        data class Export(
            val book: ReaderBook,
            val format: AnnotationFormat,
            val open: () -> OutputStream,
        ) : Write
        data object Exit : Write
    }

    // Keep writes in user action order and wait for them before closing the reader.
    private val writes = Channel<Write>(Channel.UNLIMITED)

    init {
        viewModelScope.launch {
            for (write in writes) {
                try {
                    when (write) {
                        is Write.Image -> {
                            saveImage(bookId, write.path)
                            state.update { it.copy(savingImage = false, annotationMessage = "Image saved to Pictures/Ruang Katha.") }
                        }
                        is Write.Finish -> {
                            saveLocation(bookId, write.location, true)
                            state.update {
                                it.copy(
                                    finished = true, finishing = false, completing = false,
                                    panel = if (write.automatic) it.panel else ReaderPanel.FINISHED,
                                )
                            }
                        }
                        is Write.Adopt -> {
                            saveLocation(bookId, write.location, write.finished)
                            handle.set<String?>(READER_ANNOTATION_ID, null)
                            state.update {
                                it.copy(preview = false, adopting = false, finished = write.finished, location = write.location)
                            }
                        }
                        is Write.Location -> saveLocation(bookId, write.location, write.finished)
                        is Write.ResetPreferences -> {
                            val defaults = resetPreferences(bookId)
                            // A newer slider or theme edit may already be queued.
                            if (write.revision == preferenceRevision) {
                                state.update { it.copy(preferences = defaults, customAppearance = false) }
                            }
                        }
                        is Write.Preferences -> savePreferences(bookId, write.preferences)
                        is Write.Bookmark -> {
                            val edit = write.edit
                            val bookmark = edit.bookmark
                            if (edit.remove) annotations.deleteBookmarksAt(bookId, bookmark.location)
                            else annotations.save(bookId, bookmark)
                            state.update { current ->
                                val entries = current.annotations.filterNot {
                                    it is ReaderAnnotation.Bookmark && it.location == bookmark.location
                                }
                                current.copy(
                                    annotations = if (edit.remove) entries else entries + bookmark,
                                    savingBookmark = false,
                                    savedBookmark = edit,
                                )
                            }
                        }
                        is Write.Annotation -> {
                            annotations.save(bookId, write.value)
                            state.update { it.copy(highlightDraft = null, selection = null, savingHighlight = false) }
                        }
                        is Write.RemoveAnnotation -> annotations.delete(bookId, write.id)
                        is Write.Export -> {
                            withContext(Dispatchers.IO) {
                                write.open().bufferedWriter(Charsets.UTF_8).use { output ->
                                    annotations.export(bookId, write.book, write.format, output)
                                }
                            }
                            state.update { it.copy(exportingAnnotations = false, annotationMessage = "Annotations exported.") }
                        }
                        Write.Exit -> state.update { it.copy(exitReady = true) }
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    state.update {
                        when (write) {
                            is Write.Image -> it.copy(savingImage = false, annotationMessage = "Could not save image. Check available storage and try again.")
                            is Write.Adopt -> it.copy(adopting = false, annotationMessage = "Could not save your position. Try Read from here again.")
                            is Write.Finish -> it.copy(finishing = false, completing = false, annotationMessage = "Could not mark the book finished. Tap Finish book to retry.")
                            is Write.Bookmark -> it.copy(savingBookmark = false, failedBookmark = write.edit)
                            is Write.Annotation -> it.copy(savingHighlight = false, annotationMessage = "Could not save the highlight.")
                            is Write.RemoveAnnotation -> it.copy(annotationMessage = "Could not remove the annotation.")
                            is Write.Export -> it.copy(exportingAnnotations = false, annotationMessage = "Could not export annotations.")
                            else -> it.copy(saveFailed = true)
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            annotations.observe(bookId)
                .catch { state.update { it.copy(annotationMessage = "Could not load annotations.") } }
                .collect { items -> state.update { it.copy(annotations = items) } }
        }
        load()
    }

    internal suspend fun images(paths: Set<String>): Map<String, ByteArray> =
        if (paths.isEmpty()) emptyMap() else readImages(bookId, paths)

    internal fun onIntent(intent: ReaderIntent) {
        val current = state.value
        if (current.isExiting || current.adopting || (current.finishing && intent != ReaderIntent.BookmarkFeedbackShown)) return
        when (intent) {
            is ReaderIntent.ImageOptions -> if (!current.savingImage && current.book != null) {
                state.update { it.copy(imageToSave = intent.path) }
            }
            ReaderIntent.SaveImage -> {
                val path = current.imageToSave ?: return
                state.update { it.copy(imageToSave = null, savingImage = true) }
                writes.trySend(Write.Image(path))
            }
            ReaderIntent.Retry -> if (!current.loading) load()
            ReaderIntent.ToggleControls -> if (current.selection == null && current.panel == null) {
                state.update { it.copy(showControls = !it.showControls) }
            }
            is ReaderIntent.PanelSearch -> state.update { it.copy(panelQuery = intent.query) }
            is ReaderIntent.KeepScreenOn -> state.update { it.copy(keepScreenOn = intent.enabled) }
            is ReaderIntent.Brightness -> state.update { it.copy(brightness = intent.percent?.coerceIn(5, 100)) }
            is ReaderIntent.Panel -> state.update { it.copy(panel = intent.panel, panelQuery = "", selection = null) }
            is ReaderIntent.MoveChapter -> {
                val book = current.book ?: return
                val index = book.adjacentChapter(current.location.chapter, intent.direction) ?: return
                val location = if (intent.direction > 0) ReadingLocation(index) else book.endOf(index)
                navigate(location)
            }
            ReaderIntent.ReturnToPassage -> current.previousPassage?.let { navigate(it, previous = null) }
            is ReaderIntent.Follow -> {
                val location = current.book?.linkLocation(intent.path, intent.fragment) ?: return
                jumpTo(location)
            }
            is ReaderIntent.ReadAt -> {
                if (current.book == null || current.location == intent.location) return
                state.update { it.copy(location = intent.location) }
                if (!current.preview) writes.trySend(Write.Location(intent.location, current.finished))
            }
            ReaderIntent.ResetPreferences -> writes.trySend(Write.ResetPreferences(++preferenceRevision))
            is ReaderIntent.Preferences -> {
                preferenceRevision++
                val preferences = intent.value.constrained()
                state.update { it.copy(preferences = preferences, customAppearance = true) }
                writes.trySend(Write.Preferences(preferences))
            }
            is ReaderIntent.ReadFromHere -> {
                val book = current.book ?: return
                if (!current.preview || intent.anchor.chapter != current.location.chapter) return
                val finished = current.finished || (intent.atEnd && book.isLastChapter(intent.anchor.chapter))
                state.update { it.copy(adopting = true, annotationMessage = null) }
                writes.trySend(Write.Adopt(intent.anchor, finished))
            }
            is ReaderIntent.ReachedEnd -> {
                if (current.preview || current.finished || current.completing ||
                    intent.anchor.chapter != current.location.chapter ||
                    current.book?.isLastChapter(intent.anchor.chapter) != true
                ) return
                state.update { it.copy(completing = true) }
                writes.trySend(Write.Finish(intent.anchor, automatic = true))
            }
            ReaderIntent.FinishBook -> {
                if (current.book == null || current.preview || current.finished || current.completing) return
                state.update { it.copy(finishing = true, annotationMessage = null) }
                writes.trySend(Write.Finish(current.location))
            }
            ReaderIntent.ClearSaveError -> state.update { it.copy(saveFailed = false) }
            is ReaderIntent.ToggleBookmark -> {
                if (current.savingBookmark || current.book == null) return
                val existing = current.bookmarkIn(intent.anchor, intent.pageStart, intent.pageEnd)
                val location = intent.anchor
                val (chapter, block, offset) = location
                val bookmark = existing ?: ReaderAnnotation.Bookmark(
                    "bookmark-$chapter-$block-$offset", System.currentTimeMillis(), location,
                )
                saveBookmark(BookmarkEdit(bookmark, remove = existing != null))
            }
            is ReaderIntent.JumpToPassage -> {
                val chapter = current.book?.chapters?.getOrNull(intent.location.chapter) ?: return
                if (chapter.blocks.isNotEmpty()) jumpTo(intent.location)
            }
            ReaderIntent.RetryBookmark -> current.failedBookmark?.let { saveBookmark(it) }
            ReaderIntent.DismissBookmarkError -> state.update { it.copy(failedBookmark = null) }
            ReaderIntent.BookmarkFeedbackShown -> state.update { it.copy(savedBookmark = null) }
            ReaderIntent.ReturnToLibrary -> {
                state.update { it.copy(isExiting = true) }
                writes.trySend(Write.Exit)
            }
            is ReaderIntent.StartSelection -> if (intent.word.start.chapter == current.location.chapter) {
                state.update { it.copy(selection = TextSelection(intent.word), showControls = true) }
            }
            is ReaderIntent.ExtendSelection -> {
                val selection = current.selection ?: return
                if (selection.anchor.start.chapter == intent.word.start.chapter) {
                    state.update { it.copy(selection = selection.copy(range = selection.anchor.including(intent.word))) }
                }
            }
            ReaderIntent.ClearSelection -> state.update { it.copy(selection = null) }
            ReaderIntent.NewHighlight -> {
                val range = current.selection?.range ?: return
                if (current.book?.quotedText(range, limit = 256).isNullOrBlank()) return
                state.update {
                    it.copy(
                        highlightDraft = ReaderAnnotation.Highlight(
                            UUID.randomUUID().toString(), System.currentTimeMillis(), range, HighlightColor.YELLOW, "",
                        ),
                    )
                }
            }
            is ReaderIntent.EditHighlight -> state.update { it.copy(highlightDraft = intent.highlight) }
            is ReaderIntent.HighlightColorChanged -> updateDraft { it.copy(color = intent.color) }
            is ReaderIntent.NoteChanged -> updateDraft {
                it.copy(note = intent.note.take(ReaderAnnotation.Highlight.MAX_NOTE_LENGTH))
            }
            ReaderIntent.SaveHighlight -> {
                val draft = current.highlightDraft ?: return
                if (current.savingHighlight) return
                state.update { it.copy(savingHighlight = true) }
                writes.trySend(Write.Annotation(draft.copy(note = draft.note.trim())))
            }
            ReaderIntent.CancelHighlight -> if (!current.savingHighlight) state.update { it.copy(highlightDraft = null) }
            is ReaderIntent.RemoveAnnotation -> state.update { it.copy(annotationToRemove = intent.annotation) }
            ReaderIntent.ConfirmRemoveAnnotation -> {
                val annotation = current.annotationToRemove ?: return
                writes.trySend(Write.RemoveAnnotation(annotation.id))
                state.update { it.copy(annotationToRemove = null) }
            }
            is ReaderIntent.JumpToAnnotation -> jumpTo(intent.annotation.location)
            is ReaderIntent.ExportAnnotations -> {
                val book = current.book ?: return
                if (current.exportingAnnotations || current.annotations.isEmpty()) return
                state.update { it.copy(exportingAnnotations = true, annotationMessage = null) }
                writes.trySend(Write.Export(book, intent.format, intent.open))
            }
            ReaderIntent.DismissAnnotationMessage -> state.update { it.copy(annotationMessage = null) }
            ReaderIntent.Back -> when {
                current.imageToSave != null -> onIntent(ReaderIntent.ImageOptions(null))
                current.highlightDraft != null -> onIntent(ReaderIntent.CancelHighlight)
                current.annotationToRemove != null -> onIntent(ReaderIntent.RemoveAnnotation(null))
                current.panel != null -> state.update { it.copy(panel = null, panelQuery = "") }
                current.selection != null -> state.update { it.copy(selection = null) }
                !current.showControls -> state.update { it.copy(showControls = true) }
                else -> onIntent(ReaderIntent.ReturnToLibrary)
            }
        }
    }

    private fun saveBookmark(edit: BookmarkEdit) {
        val current = state.value
        if (current.book == null || current.savingBookmark) return
        state.update { it.copy(savingBookmark = true, failedBookmark = null) }
        writes.trySend(Write.Bookmark(edit))
    }

    private fun updateDraft(update: (ReaderAnnotation.Highlight) -> ReaderAnnotation.Highlight) {
        state.update { if (it.savingHighlight) it else it.copy(highlightDraft = it.highlightDraft?.let(update)) }
    }

    private fun jumpTo(location: ReadingLocation) {
        val current = state.value
        navigate(location, if (location == current.location) current.previousPassage else current.location)
    }

    private fun navigate(location: ReadingLocation, previous: ReadingLocation? = state.value.previousPassage) {
        state.update {
            it.copy(
                location = location,
                previousPassage = previous,
                navigation = it.navigation + 1,
                panel = null,
                panelQuery = "",
                selection = null,
            )
        }
        if (!state.value.preview) writes.trySend(Write.Location(location, state.value.finished))
    }

    private fun load() {
        state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val opened = try {
                openBook(bookId)?.let { opened ->
                    val id = previewId ?: return@let opened
                    val mark = annotations.observe(bookId).first().find { it.id == id } ?: return@let null
                    if (!opened.book.containsLocation(mark.location)) return@let null
                    if (mark is ReaderAnnotation.Highlight && !opened.book.containsLocation(mark.range.end)) return@let null
                    opened.copy(location = mark.location)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                null
            }
            if (state.value.isExiting) return@launch
            if (opened == null) {
                state.update { it.copy(loading = false) }
            } else {
                state.update {
                    it.copy(
                        book = opened.book,
                        location = opened.location,
                        preferences = opened.preferences,
                        customAppearance = opened.customAppearance,
                        finished = opened.finished,
                        loading = false,
                    )
                }
                if (!state.value.preview) writes.trySend(Write.Location(opened.location, opened.finished))
            }
        }
    }
}

private fun ReaderBook.containsLocation(location: ReadingLocation): Boolean {
    val block = chapters.getOrNull(location.chapter)?.blocks?.getOrNull(location.block) ?: return false
    val length = (block as? ReaderBlock.Text)?.readingText()?.length ?: 0
    return location.offset in 0..length
}

internal fun ReaderBook.isLastChapter(index: Int): Boolean =
    index == adjacentChapter(chapters.size, -1)

internal fun ReaderBook.adjacentChapter(current: Int, direction: Int): Int? {
    val indices = if (direction > 0) (current + 1)..chapters.lastIndex else (current - 1) downTo 0
    val hasLinearContent = chapters.any { it.linear && it.blocks.isNotEmpty() }
    return indices.firstOrNull { chapters[it].blocks.isNotEmpty() && (chapters[it].linear || !hasLinearContent) }
}

internal fun ReaderBook.endOf(chapter: Int): ReadingLocation {
    val index = chapters[chapter].blocks.lastIndex
    val block = chapters[chapter].blocks[index]
    val end = (block as? ReaderBlock.Text)?.readingText()?.length ?: 0
    return ReadingLocation(chapter, index, end)
}

internal fun ReaderBook.linkLocation(path: String, fragment: String?): ReadingLocation? {
    val index = chapters.indexOfFirst { it.path == path && it.blocks.isNotEmpty() }
    if (index < 0) return null
    val chapter = chapters[index]
    val block = chapter.anchors[fragment]?.coerceIn(0, chapter.blocks.lastIndex) ?: 0
    return ReadingLocation(index, block)
}

internal fun ReaderUiState.bookmarkIn(anchor: ReadingLocation, start: ReadingLocation, end: ReadingLocation?): ReaderAnnotation.Bookmark? {
    val bookmarks = annotations.filterIsInstance<ReaderAnnotation.Bookmark>()
    return bookmarks.firstOrNull { it.location == anchor }
        ?: if (end == null) null else bookmarks.asSequence()
            .filter { it.location >= start && it.location < end }
            .minWithOrNull(compareBy<ReaderAnnotation.Bookmark> { it.location }.thenBy { it.id })
}
