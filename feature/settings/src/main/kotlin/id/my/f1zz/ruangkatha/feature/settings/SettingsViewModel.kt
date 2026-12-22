package id.my.f1zz.ruangkatha.feature.settings

import id.my.f1zz.ruangkatha.core.domain.settings.GlassStyle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingPreferences
import id.my.f1zz.ruangkatha.core.domain.settings.ExportLibraryDataUseCase
import id.my.f1zz.ruangkatha.core.domain.settings.ImportLibraryDataUseCase
import id.my.f1zz.ruangkatha.core.domain.settings.SettingsUseCase
import id.my.f1zz.ruangkatha.core.domain.settings.StorageUsage
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val glassStyle: GlassStyle = GlassStyle.LIQUID,
    val defaults: ReadingPreferences = ReadingPreferences(),
    val usage: StorageUsage? = null,
    val busy: Boolean = false,
    val message: String? = null,
)

sealed interface SettingsIntent {
    data class ChooseGlass(val style: GlassStyle) : SettingsIntent
    data class Change(val preferences: ReadingPreferences) : SettingsIntent
    data class Export(val destination: () -> OutputStream) : SettingsIntent
    data class Import(val source: () -> InputStream) : SettingsIntent
    data object Refresh : SettingsIntent
    data object ClearCache : SettingsIntent
    data object Dismiss : SettingsIntent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsUseCase,
    private val export: ExportLibraryDataUseCase,
    private val restore: ImportLibraryDataUseCase,
) : ViewModel() {
    private val state = MutableStateFlow(SettingsUiState())
    val uiState = state.asStateFlow()

    init {
        viewModelScope.launch {
            settings.glassStyle.catch {
                state.update { it.copy(message = "Could not load the glass style.") }
            }.collect { style -> state.update { it.copy(glassStyle = style) } }
        }
        viewModelScope.launch {
            settings.defaults.catch {
                state.update { it.copy(message = "Could not load reading defaults.") }
            }.collect { defaults -> state.update { it.copy(defaults = defaults) } }
        }
    }

    fun onIntent(intent: SettingsIntent) {
        when (intent) {
            SettingsIntent.Dismiss -> state.update { it.copy(message = null) }
            SettingsIntent.Refresh -> refresh()
            is SettingsIntent.ChooseGlass -> viewModelScope.launch {
                try {
                    settings.saveGlassStyle(intent.style)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    state.update { it.copy(message = "Could not save the glass style.") }
                }
            }
            is SettingsIntent.Change -> viewModelScope.launch {
                try {
                    settings.save(intent.preferences)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    state.update { it.copy(message = "Could not save reading defaults.") }
                }
            }
            SettingsIntent.ClearCache -> runTask("Could not clear all cached files.") {
                settings.clearCache()
                "Cache cleared."
            }
            is SettingsIntent.Export -> runTask("Could not write the backup. Check free space and try again.") {
                val count = export(intent.destination)
                if (count == 1) "Backup saved · 1 book" else "Backup saved · $count books"
            }
            is SettingsIntent.Import -> runTask("Could not restore this backup. Check the file and free space.") {
                val result = restore(intent.source)
                "Restored ${result.added} · Matched ${result.matched}"
            }
        }
    }

    private fun refresh() = viewModelScope.launch {
        try {
            val usage = settings.storage()
            state.update { it.copy(usage = usage) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            state.update { it.copy(usage = null, message = "Could not measure storage.") }
        }
    }

    private fun runTask(failure: String, task: suspend () -> String) {
        if (state.value.busy) return
        state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val message = try {
                task()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failure
            }
            state.update { it.copy(busy = false, message = message) }
            refresh()
        }
    }
}
