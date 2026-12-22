package id.my.f1zz.ruangkatha

import android.util.Log
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import id.my.f1zz.ruangkatha.core.domain.repository.EpubImportSource
import id.my.f1zz.ruangkatha.feature.library.LibraryIntent
import id.my.f1zz.ruangkatha.feature.library.LibraryViewModel
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class LibraryHardeningTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun libraryActionsHaveAccessibleTargetsAndSearchRecovers() {
        fun checkTarget(label: String) {
            // Material buttons expand their hit area beyond the painted shape.
            val bounds = compose.onNode(hasText(label) or hasContentDescription(label)).assertHasClickAction().fetchSemanticsNode().touchBoundsInRoot
            val minSize = with(compose.density) { 48.dp.roundToPx() }
            check(bounds.width >= minSize && bounds.height >= minSize) { "$label touch bounds: $bounds" }
        }
        compose.waitUntil(20_000) { compose.onAllNodesWithContentDescription("Settings").fetchSemanticsNodes(false).isNotEmpty() }
        listOf("Settings", "Search").forEach(::checkTarget)
        compose.onNodeWithContentDescription("Import EPUB").assertHasClickAction()
        compose.onNodeWithContentDescription("Search").performClick()
        compose.onNodeWithContentDescription("List view").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextReplacement("no matches")
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Backup & restore"))
        compose.onNodeWithText("Backup & restore").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Export backup"))
        checkTarget("Export backup")
        checkTarget("Import backup")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Reading defaults").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("Font size"))
        compose.onNodeWithContentDescription("Font size").assertIsDisplayed()
    }

    // Opt in only on a disposable emulator. Inputs are private and never bundled with the APK.
    @Test
    fun localCorpusImportsScrollsSearchesAndOpens() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("localCorpus") == "true")
        val inputs = File(compose.activity.cacheDir, "corpus").listFiles().orEmpty()
            .filter { it.extension == "epub" }.sortedBy { it.name }
        check(inputs.size >= 50)
        val model = compose.runOnIdle { ViewModelProvider(compose.activity)[LibraryViewModel::class.java] }
        compose.waitUntil(20_000) { !model.uiState.value.isLoading }
        check(model.uiState.value.isEmpty)
        compose.runOnIdle {
            inputs.forEach { file ->
                model.onIntent(LibraryIntent.Import(EpubImportSource(open = { file.inputStream() })))
            }
        }
        compose.waitUntil(900_000) { model.uiState.value.pendingImports == 0 }
        compose.waitUntil(20_000) { model.uiState.value.books.size == inputs.size }
        compose.runOnIdle {
            model.uiState.value.messages.forEach { model.onIntent(LibraryIntent.DismissMessage(it.id)) }
        }
        val books = model.uiState.value.visibleBooks
        assertEquals(inputs.size, books.size)
        Log.i("RuangKathaTest", "Imported ${books.size} books")
        val grid = compose.onNode(hasScrollToIndexAction())
        grid.performTouchInput { swipeUp() }
        for (index in listOf(books.lastIndex, books.size / 2, 0)) {
            grid.performScrollToIndex(index)
            compose.onAllNodesWithText(books[index].title)[0].assertIsDisplayed()
        }
        grid.performScrollToIndex(0)
        if (model.uiState.value.showGrid) compose.onNodeWithContentDescription("List view").performClick()
        compose.onNodeWithContentDescription("Grid view").assertIsDisplayed()
        grid.performScrollToIndex(books.lastIndex)
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Done").performClick()
        compose.onAllNodesWithText(books.last().title)[0].assertIsDisplayed()
        compose.onNodeWithContentDescription("Search").performClick()
        val query = compose.onNode(hasSetTextAction())
        query.performTextReplacement("nonexistent-8741")
        compose.onNodeWithText("No matching books.").assertIsDisplayed()
        val target = books.first { book -> books.count { it.title.contains(book.title, true) } == 1 }
        query.performTextReplacement(target.title)
        compose.onNodeWithContentDescription("More options for ${target.title}").assertHasClickAction()
        val start = android.os.SystemClock.elapsedRealtime()
        compose.onAllNodesWithText(target.title).let { it[it.fetchSemanticsNodes().lastIndex].performClick() }
        compose.waitUntil(60_000) {
            compose.onAllNodesWithContentDescription("Hide controls").fetchSemanticsNodes(false).isNotEmpty()
        }
        Log.i("RuangKathaTest", "Reader header visible in ${android.os.SystemClock.elapsedRealtime() - start} ms")
        compose.onNodeWithContentDescription("Library").performClick()
        compose.waitUntil(20_000) { model.uiState.value.books.any { it.lastReadAt != null } }
    }
}
