package id.my.f1zz.ruangkatha

import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import id.my.f1zz.ruangkatha.feature.library.label
import id.my.f1zz.ruangkatha.feature.reader.READER_ANNOTATION_ID
import id.my.f1zz.ruangkatha.feature.library.LibraryPreferences
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import id.my.f1zz.ruangkatha.core.domain.model.Book
import id.my.f1zz.ruangkatha.core.domain.model.ReadingStatus
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingTheme
import id.my.f1zz.ruangkatha.core.ui.theme.RuangKathaTheme
import id.my.f1zz.ruangkatha.core.ui.theme.ReaderTheme
import id.my.f1zz.ruangkatha.feature.library.EPUB_MIME_TYPE
import id.my.f1zz.ruangkatha.feature.library.LibraryIntent
import id.my.f1zz.ruangkatha.feature.library.LibraryRoute
import id.my.f1zz.ruangkatha.feature.library.LibraryScreen
import id.my.f1zz.ruangkatha.feature.library.LibraryUiState
import id.my.f1zz.ruangkatha.feature.library.LibraryViewModel
import id.my.f1zz.ruangkatha.feature.library.epubDocument
import id.my.f1zz.ruangkatha.feature.reader.READER_BOOK_ID
import id.my.f1zz.ruangkatha.feature.settings.SettingsRoute
import id.my.f1zz.ruangkatha.feature.settings.SettingsViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val settings: SettingsViewModel by viewModels()
    private val libraryViewModel: LibraryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) importSharedBook(intent)
        setContent {
            val state by settings.uiState.collectAsStateWithLifecycle()
            var showSettings by rememberSaveable { mutableStateOf(false) }
            BackHandler(showSettings) { showSettings = false }
            val theme = state.defaults.theme
            SideEffect {
                val light = theme == ReadingTheme.LIGHT || theme == ReadingTheme.SEPIA
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = light
                    isAppearanceLightNavigationBars = light
                }
            }
            ReaderTheme(theme, reading = false, glassStyle = state.glassStyle) {
                val screens = rememberSaveableStateHolder()
                if (showSettings) {
                    val shelf by libraryViewModel.uiState.collectAsStateWithLifecycle()
                    SettingsRoute(
                        state, settings::onIntent,
                        bookshelf = "${if (shelf.showGrid) "Grid" else "List"} · ${shelf.sort.label}",
                        bookCount = shelf.books.size,
                        libraryPreferences = { LibraryPreferences(shelf, libraryViewModel::onIntent) },
                    ) { showSettings = false }
                } else {
                    screens.SaveableStateProvider("library") {
                        LibraryRoute(
                            viewModel = libraryViewModel,
                            onSettings = { showSettings = true },
                            onOpenNote = { bookId, annotationId ->
                                startActivity(Intent(this, ReaderActivity::class.java)
                                    .putExtra(READER_BOOK_ID, bookId)
                                    .putExtra(READER_ANNOTATION_ID, annotationId))
                            },
                            onOpenBook = { id ->
                                startActivity(Intent(this, ReaderActivity::class.java).putExtra(READER_BOOK_ID, id))
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        importSharedBook(intent)
    }

    private fun importSharedBook(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND || intent.type != EPUB_MIME_TYPE) return
        val uri = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            ?: return
        libraryViewModel.onIntent(LibraryIntent.Import(epubDocument(contentResolver, uri)))
    }
}

@Preview(showBackground = true)
@Composable
private fun LibraryScreenPreview() {
    RuangKathaTheme {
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
