package id.my.f1zz.bacawok

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dagger.hilt.android.AndroidEntryPoint
import id.my.f1zz.bacawok.core.domain.model.Book
import id.my.f1zz.bacawok.core.domain.model.ReadingStatus
import id.my.f1zz.bacawok.core.ui.theme.BacaWokTheme
import id.my.f1zz.bacawok.feature.library.LibraryRoute
import id.my.f1zz.bacawok.feature.library.LibraryScreen
import id.my.f1zz.bacawok.feature.library.LibraryUiState

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BacaWokTheme {
                // Navigation between features arrives with Phase 2/3; the library is the only
                // screen with a real implementation today.
                LibraryRoute()
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LibraryScreenPreview() {
    BacaWokTheme {
        LibraryScreen(
            uiState = LibraryUiState(
                isLoading = false,
                books = listOf(
                    Book(id = "1", title = "Dune", author = "Frank Herbert"),
                    Book(
                        id = "2",
                        title = "Piranesi",
                        author = "Susanna Clarke",
                        readingStatus = ReadingStatus.IN_PROGRESS,
                    ),
                ),
            ),
            onIntent = {},
        )
    }
}
