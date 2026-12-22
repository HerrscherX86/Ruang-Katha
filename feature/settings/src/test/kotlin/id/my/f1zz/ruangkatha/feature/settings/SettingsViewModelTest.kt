package id.my.f1zz.ruangkatha.feature.settings

import id.my.f1zz.ruangkatha.core.domain.reader.ReadingPreferences
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingTheme
import id.my.f1zz.ruangkatha.core.domain.settings.ExportLibraryDataUseCase
import id.my.f1zz.ruangkatha.core.domain.settings.GlassStyle
import id.my.f1zz.ruangkatha.core.domain.settings.ImportLibraryDataUseCase
import id.my.f1zz.ruangkatha.core.domain.settings.LibraryBackup
import id.my.f1zz.ruangkatha.core.domain.settings.RestoreResult
import id.my.f1zz.ruangkatha.core.domain.settings.SettingsRepository
import id.my.f1zz.ruangkatha.core.domain.settings.SettingsUseCase
import id.my.f1zz.ruangkatha.core.domain.settings.StorageUsage
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val local = object : SettingsRepository, LibraryBackup {
        override val glassStyle = MutableStateFlow(GlassStyle.LIQUID)
        var failStyle = false
        override suspend fun saveGlassStyle(style: GlassStyle) {
            if (failStyle) throw IOException()
            glassStyle.value = style
        }
        override val defaults = MutableStateFlow(ReadingPreferences())
        var usage = StorageUsage(500, 42)
        override suspend fun storage() = usage
        override suspend fun clearCache() {
            usage = usage.copy(cacheBytes = 0)
        }
        override suspend fun save(defaults: ReadingPreferences) {
            this.defaults.value = defaults
        }
        override suspend fun export(destination: () -> OutputStream) = 1
        override suspend fun restore(source: () -> InputStream): RestoreResult = throw IOException()
    }

    private fun model() = SettingsViewModel(
        SettingsUseCase(local), ExportLibraryDataUseCase(local), ImportLibraryDataUseCase(local),
    )

    @Test
    fun presetsRoundTripAndUnknownValuesKeepLiquid() {
        assertEquals(GlassStyle.LIQUID, GlassStyle.fromStored(null))
        assertEquals(GlassStyle.LIQUID, GlassStyle.fromStored("future"))
        GlassStyle.entries.forEach { assertEquals(it, GlassStyle.fromStored(it.name)) }
    }

    @Test
    fun styleSurvivesRecreationIndependentlyOfReadingDefaults() = runTest(main.testDispatcher) {
        val settings = model()
        settings.onIntent(SettingsIntent.Change(ReadingPreferences(theme = ReadingTheme.OLED)))
        settings.onIntent(SettingsIntent.ChooseGlass(GlassStyle.FROSTED))
        settings.onIntent(SettingsIntent.ChooseGlass(GlassStyle.CRYSTAL))
        advanceUntilIdle()
        val reopened = model()
        advanceUntilIdle()
        assertEquals(GlassStyle.CRYSTAL, reopened.uiState.value.glassStyle)
        assertEquals(ReadingTheme.OLED, reopened.uiState.value.defaults.theme)
        local.failStyle = true
        reopened.onIntent(SettingsIntent.ChooseGlass(GlassStyle.MINIMAL))
        advanceUntilIdle()
        assertEquals(GlassStyle.CRYSTAL, reopened.uiState.value.glassStyle)
        assertEquals("Could not save the glass style.", reopened.uiState.value.message)
    }

    @Test
    fun defaultsSurviveRecreationAndRespectReaderLimits() = runTest(main.testDispatcher) {
        model().onIntent(SettingsIntent.Change(ReadingPreferences(theme = ReadingTheme.OLED, fontSize = 60)))
        advanceUntilIdle()
        val reopened = model()
        advanceUntilIdle()
        assertEquals(ReadingTheme.OLED, reopened.uiState.value.defaults.theme)
        assertEquals(32, reopened.uiState.value.defaults.fontSize)
    }

    @Test
    fun overlappingTasksAreIgnoredAndFailuresAllowRetry() = runTest(main.testDispatcher) {
        val model = model()
        model.onIntent(SettingsIntent.Import { error("unavailable") })
        model.onIntent(SettingsIntent.ClearCache)
        assertTrue(model.uiState.value.busy)
        advanceUntilIdle()
        assertFalse(model.uiState.value.busy)
        assertTrue(model.uiState.value.message!!.contains("Could not restore"))
        assertEquals(StorageUsage(500, 42), model.uiState.value.usage)
        model.onIntent(SettingsIntent.ClearCache)
        advanceUntilIdle()
        assertEquals(StorageUsage(500, 0), model.uiState.value.usage)
        model.onIntent(SettingsIntent.Dismiss)
        assertNull(model.uiState.value.message)
    }
}
