package id.my.f1zz.ruangkatha.core.data.repository

import id.my.f1zz.ruangkatha.core.domain.settings.GlassStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import id.my.f1zz.ruangkatha.core.common.AppDispatchers
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingFont
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingMode
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingPreferences
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingTheme
import id.my.f1zz.ruangkatha.core.domain.settings.SettingsRepository
import id.my.f1zz.ruangkatha.core.domain.settings.StorageUsage
import java.io.File
import javax.inject.Inject
import id.my.f1zz.ruangkatha.core.domain.settings.ShelfOrder
import id.my.f1zz.ruangkatha.core.domain.settings.ShelfPreferences
import id.my.f1zz.ruangkatha.core.domain.settings.ShelfPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.settings by preferencesDataStore("reading_defaults")

internal class LocalSettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers,
) : SettingsRepository, ShelfPreferencesRepository {
    private val styleKey = stringPreferencesKey("glass_style")
    override val glassStyle = context.settings.data.map { GlassStyle.fromStored(it[styleKey]) }.distinctUntilChanged()

    override suspend fun saveGlassStyle(style: GlassStyle) {
        context.settings.edit { it[styleKey] = style.name }
    }

    private val order = stringPreferencesKey("shelf_order")
    private val grid = booleanPreferencesKey("shelf_grid")

    override suspend fun loadShelf(): ShelfPreferences {
        val values = context.settings.data.first()
        return ShelfPreferences(
            ShelfOrder.entries.firstOrNull { it.name == values[order] } ?: ShelfOrder.DATE_ADDED,
            values[grid] ?: true,
        )
    }

    override suspend fun saveShelf(value: ShelfPreferences) {
        context.settings.edit {
            it[order] = value.order.name
            it[grid] = value.grid
        }
    }

    private val theme = stringPreferencesKey("theme")
    private val font = stringPreferencesKey("font")
    private val size = intPreferencesKey("size")
    private val spacing = floatPreferencesKey("spacing")
    private val margin = intPreferencesKey("margin")
    private val mode = stringPreferencesKey("mode")

    override val defaults = context.settings.data.map { values ->
        val base = ReadingPreferences()
        ReadingPreferences(
            theme = ReadingTheme.entries.find { it.name == values[theme] } ?: base.theme,
            font = ReadingFont.entries.find { it.name == values[font] } ?: base.font,
            fontSize = values[size] ?: base.fontSize,
            lineSpacing = values[spacing] ?: base.lineSpacing,
            margin = values[margin] ?: base.margin,
            mode = ReadingMode.entries.find { it.name == values[mode] } ?: base.mode,
        ).constrained()
    }.distinctUntilChanged()

    override suspend fun save(defaults: ReadingPreferences) {
        context.settings.edit {
            it[theme] = defaults.theme.name
            it[font] = defaults.font.name
            it[size] = defaults.fontSize
            it[spacing] = defaults.lineSpacing
            it[margin] = defaults.margin
            it[mode] = defaults.mode.name
        }
    }

    override suspend fun storage() = withContext(dispatchers.io) {
        val db = context.getDatabasePath("library.db")
        val dbBytes = listOf("", "-wal", "-shm", "-journal").sumOf { File(db.path + it).length() }
        StorageUsage(bookStorage(context).bytesUsed() + dbBytes, context.cacheDir.bytesUsed())
    }

    override suspend fun clearCache() = withContext(dispatchers.io) {
        context.cacheDir.listFiles().orEmpty().forEach { check(it.deleteRecursively() || !it.exists()) }
    }

    private fun File.bytesUsed() = walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
