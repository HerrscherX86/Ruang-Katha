package id.my.f1zz.ruangkatha.core.domain.settings

import id.my.f1zz.ruangkatha.core.domain.reader.ReadingPreferences
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

data class StorageUsage(val libraryBytes: Long, val cacheBytes: Long)
data class RestoreResult(val added: Int, val matched: Int)

enum class GlassStyle {
    MINIMAL, FROSTED, LIQUID, CRYSTAL;

    companion object {
        fun fromStored(value: String?) = entries.firstOrNull { it.name == value } ?: LIQUID
    }
}

interface SettingsRepository {
    val glassStyle: Flow<GlassStyle>
    suspend fun saveGlassStyle(style: GlassStyle)
    val defaults: Flow<ReadingPreferences>
    suspend fun save(defaults: ReadingPreferences)
    suspend fun storage(): StorageUsage
    suspend fun clearCache()
}

interface LibraryBackup {
    suspend fun export(destination: () -> OutputStream): Int
    suspend fun restore(source: () -> InputStream): RestoreResult
}

class SettingsUseCase @Inject constructor(private val settings: SettingsRepository) {
    val glassStyle = settings.glassStyle
    suspend fun saveGlassStyle(style: GlassStyle) = settings.saveGlassStyle(style)
    val defaults = settings.defaults
    suspend fun save(defaults: ReadingPreferences) = settings.save(defaults.constrained())
    suspend fun storage() = settings.storage()
    suspend fun clearCache() = settings.clearCache()
}

class ExportLibraryDataUseCase @Inject constructor(private val backup: LibraryBackup) {
    suspend operator fun invoke(destination: () -> OutputStream) = backup.export(destination)
}

class ImportLibraryDataUseCase @Inject constructor(private val backup: LibraryBackup) {
    suspend operator fun invoke(source: () -> InputStream) = backup.restore(source)
}

enum class ShelfOrder { DATE_ADDED, TITLE, AUTHOR, RECENTLY_READ }

data class ShelfPreferences(val order: ShelfOrder = ShelfOrder.DATE_ADDED, val grid: Boolean = true)

interface ShelfPreferencesRepository {
    suspend fun loadShelf(): ShelfPreferences
    suspend fun saveShelf(value: ShelfPreferences)
}

class ShelfPreferencesUseCase @Inject constructor(private val repository: ShelfPreferencesRepository) {
    suspend fun load() = repository.loadShelf()
    suspend fun save(value: ShelfPreferences) = repository.saveShelf(value)
}
