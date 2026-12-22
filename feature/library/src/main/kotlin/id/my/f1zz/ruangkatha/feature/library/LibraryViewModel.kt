package id.my.f1zz.ruangkatha.feature.library

import id.my.f1zz.ruangkatha.core.domain.reader.ObserveNotebookUseCase
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.my.f1zz.ruangkatha.core.domain.repository.EpubImportSource
import id.my.f1zz.ruangkatha.core.domain.repository.ImportBookResult
import id.my.f1zz.ruangkatha.core.domain.settings.ShelfPreferences
import id.my.f1zz.ruangkatha.core.domain.settings.ShelfPreferencesUseCase
import id.my.f1zz.ruangkatha.core.domain.usecase.DeleteBookUseCase
import id.my.f1zz.ruangkatha.core.domain.usecase.GetLibraryUseCase
import id.my.f1zz.ruangkatha.core.domain.usecase.ImportBookUseCase
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val preferences: ShelfPreferencesUseCase,
    private val getLibrary: GetLibraryUseCase,
    private val importBook: ImportBookUseCase,
    private val deleteBook: DeleteBookUseCase,
    private val observeNotebook: ObserveNotebookUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    private var nextMessageId = 0L
    private var collectJob: Job? = null

    private val changes = Channel<ShelfPreferences>(Channel.CONFLATED)

    init {
        viewModelScope.launch {
            try {
                val saved = preferences.load()
                _uiState.update { it.copy(sort = saved.order, showGrid = saved.grid) }
            } catch (_: IOException) {
                showMessage("Could not load library preferences.")
            }
            reload()
            for (change in changes) {
                try {
                    preferences.save(change)
                } catch (_: IOException) {
                    showMessage("Could not save library preferences.")
                }
            }
        }
    }

    fun onIntent(intent: LibraryIntent) {
        when (intent) {
            LibraryIntent.Reload -> reload()
            is LibraryIntent.Import -> importEpub(intent.source)
            is LibraryIntent.Filter -> _uiState.update { it.copy(filter = intent.value, anchor = null) }
            is LibraryIntent.Notebook -> _uiState.update { it.copy(notebook = intent.selected) }
            LibraryIntent.ToggleSearch -> _uiState.update {
                if (it.notebook) it.copy(notebookSearching = !it.notebookSearching, notebookQuery = "")
                else it.copy(searching = !it.searching, query = "")
            }
            is LibraryIntent.Search -> _uiState.update {
                if (it.notebook) it.copy(notebookQuery = intent.query)
                else it.copy(query = intent.query)
            }
            is LibraryIntent.RememberShelf -> _uiState.update { it.copy(anchor = intent.anchor) }
            is LibraryIntent.Details -> _uiState.update { it.copy(detailsId = intent.bookId) }
            is LibraryIntent.Sort, LibraryIntent.ToggleLayout -> {
                _uiState.update {
                    if (intent is LibraryIntent.Sort) it.copy(sort = intent.order, anchor = null)
                    else it.copy(showGrid = !it.showGrid, anchor = null)
                }
                val state = _uiState.value
                changes.trySend(ShelfPreferences(state.sort, state.showGrid))
            }
            is LibraryIntent.RequestDelete -> _uiState.update { state ->
                state.copy(bookToDelete = state.books.find { it.id == intent.bookId })
            }
            LibraryIntent.CancelDelete -> _uiState.update { it.copy(bookToDelete = null) }
            LibraryIntent.ConfirmDelete -> removeBook()
            is LibraryIntent.DismissMessage -> _uiState.update { state ->
                if (state.messages.firstOrNull()?.id == intent.id) {
                    state.copy(messages = state.messages.drop(1))
                } else {
                    state
                }
            }
        }
    }

    private fun reload() {
        collectJob?.cancel()
        _uiState.update { it.copy(isLoading = true, loadFailed = false) }
        collectJob = viewModelScope.launch {
            launch {
                observeNotebook()
                    .catch { _uiState.update { it.copy(notebookFailed = true) } }
                    .collect { entries -> _uiState.update { it.copy(entries = entries, notebookFailed = false) } }
            }
            getLibrary()
                .catch { _uiState.update { it.copy(isLoading = false, loadFailed = true) } }
                .collect { books ->
                    _uiState.update { state ->
                        val details = state.detailsId?.takeIf { id -> books.any { it.id == id } }
                        state.copy(isLoading = false, books = books, detailsId = details)
                    }
                }
        }
    }

    private fun importEpub(source: EpubImportSource) {
        _uiState.update { it.copy(pendingImports = it.pendingImports + 1) }
        viewModelScope.launch {
            try {
                when (val result = importBook(source)) {
                    is ImportBookResult.Imported -> showMessage("Imported “${result.title}”", result.id)
                    is ImportBookResult.AlreadyInLibrary -> showMessage("Already in library · ${result.title}", result.id)
                    ImportBookResult.Malformed -> showMessage("This file could not be read as an EPUB.")
                    ImportBookResult.TooLarge -> showMessage("Choose an EPUB no larger than 32 MiB.")
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                showMessage("Could not import the book. Check file access and available storage.")
            } finally {
                _uiState.update { it.copy(pendingImports = it.pendingImports - 1) }
            }
        }
    }

    private fun removeBook() {
        val book = _uiState.value.bookToDelete ?: return
        _uiState.update { it.copy(bookToDelete = null, messages = it.messages.filterNot { message -> message.bookId == book.id }) }
        viewModelScope.launch {
            try {
                deleteBook(book.id)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                showMessage("Could not finish removing the book.")
            }
        }
    }

    private fun showMessage(message: String, bookId: String? = null) {
        val entry = LibraryMessage(nextMessageId++, message, bookId)
        _uiState.update { it.copy(messages = it.messages + entry) }
    }
}
