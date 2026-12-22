package id.my.f1zz.ruangkatha

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import id.my.f1zz.ruangkatha.core.domain.model.Book
import id.my.f1zz.ruangkatha.core.domain.model.ReadingStatus
import id.my.f1zz.ruangkatha.core.ui.theme.RuangKathaTheme
import id.my.f1zz.ruangkatha.feature.library.LibraryIntent
import id.my.f1zz.ruangkatha.feature.library.LibraryScreen
import id.my.f1zz.ruangkatha.feature.library.LibraryUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LibraryShelfTest {
    @get:Rule val compose = createComposeRule()

    @Test fun resumeAndSearchShareOneBookAndRemovalIsSeparate() {
        val current = Book("a", "The Last Ferry", "Mira Sela", ReadingStatus.IN_PROGRESS, lastReadAt = 42)
        val other = Book("b", "Letters from Home", null)
        var state by mutableStateOf(LibraryUiState(isLoading = false, books = listOf(current, other)))
        val opened = mutableListOf<String>()
        compose.setContent {
            RuangKathaTheme {
                LibraryScreen(
                    uiState = state,
                    onOpenBook = { opened.add(it) },
                    onIntent = {
                        when (it) {
                            is LibraryIntent.Details -> state = state.copy(detailsId = it.bookId)
                            is LibraryIntent.Filter -> state = state.copy(filter = it.value)
                            is LibraryIntent.Search -> state = state.copy(query = it.query)
                            LibraryIntent.ToggleSearch -> state = state.copy(searching = !state.searching)
                            LibraryIntent.ToggleLayout -> state = state.copy(showGrid = !state.showGrid)
                            is LibraryIntent.RequestDelete -> state = state.copy(bookToDelete = current)
                            else -> Unit
                        }
                    },
                )
            }
        }
        compose.onNodeWithText("All · 2 ▾").performClick()
        compose.onNodeWithText("Finished · 0").performClick()
        compose.onNodeWithText("No matching books.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear filter").performClick()
        compose.onNodeWithText("Continue reading").assertHasClickAction().performClick()
        compose.onAllNodesWithText(current.title).assertCountEquals(1)
        compose.onNodeWithText(other.title).assertIsDisplayed()
        compose.onNodeWithContentDescription("List view").performClick()
        compose.onNodeWithContentDescription("Grid view").assertIsDisplayed()
        compose.onNodeWithContentDescription("Search").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Mira")
        compose.onNodeWithText("Continue reading").assertDoesNotExist()
        compose.onNodeWithText(current.title).assertHasClickAction()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithContentDescription("Close search").performClick()
        compose.onNodeWithContentDescription("More options for ${current.title}").performClick()
        compose.onNodeWithText("Book details").assertIsDisplayed()
        compose.onNodeWithText("Resume").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close details").performClick()
        compose.onNodeWithContentDescription("More options for ${current.title}").performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Remove book?").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(current.id), opened) }
    }
}
