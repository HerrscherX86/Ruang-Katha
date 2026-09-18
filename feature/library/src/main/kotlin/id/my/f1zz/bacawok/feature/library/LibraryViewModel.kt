package id.my.f1zz.bacawok.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.my.f1zz.bacawok.core.domain.usecase.GetLibraryUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * MVI view model for the library screen: a single [StateFlow] out, [LibraryIntent] in.
 */
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val getLibrary: GetLibraryUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var collectJob: Job? = null

    init {
        onIntent(LibraryIntent.Reload)
    }

    fun onIntent(intent: LibraryIntent) {
        when (intent) {
            LibraryIntent.Reload -> reload()
        }
    }

    private fun reload() {
        collectJob?.cancel()
        collectJob = viewModelScope.launch {
            getLibrary().collect { books ->
                _uiState.update { LibraryUiState(isLoading = false, books = books) }
            }
        }
    }
}
