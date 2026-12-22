package id.my.f1zz.ruangkatha.feature.library

import id.my.f1zz.ruangkatha.core.ui.glass.sheetEntrance
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import android.graphics.ImageDecoder
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import id.my.f1zz.ruangkatha.core.ui.glass.GlassBusyIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.my.f1zz.ruangkatha.core.domain.model.Book
import id.my.f1zz.ruangkatha.core.domain.model.ReadingStatus
import id.my.f1zz.ruangkatha.core.ui.glass.GlassAction
import id.my.f1zz.ruangkatha.core.ui.glass.GlassChoice
import id.my.f1zz.ruangkatha.core.ui.AppGlyph
import id.my.f1zz.ruangkatha.core.ui.AppIcon
import id.my.f1zz.ruangkatha.core.ui.Ribbon
import id.my.f1zz.ruangkatha.core.ui.glass.GlassScaffold
import id.my.f1zz.ruangkatha.core.ui.glass.GlassSurface
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LibraryRoute(
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
    onOpenBook: (String) -> Unit = {},
    onOpenNote: (String, String) -> Unit = { _, _ -> },
    onSettings: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.applicationContext.contentResolver
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.onIntent(LibraryIntent.Import(epubDocument(resolver, uri)))
    }

    LibraryScreen(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        onPickBook = { picker.launch(arrayOf(EPUB_MIME_TYPE, "application/octet-stream")) },
        onOpenBook = onOpenBook,
        onOpenNote = onOpenNote,
        onSettings = onSettings,
    )
}

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onIntent: (LibraryIntent) -> Unit,
    modifier: Modifier = Modifier,
    onPickBook: () -> Unit = {},
    onOpenBook: (String) -> Unit = {},
    onOpenNote: (String, String) -> Unit = { _, _ -> },
    onSettings: () -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    val message = uiState.messages.firstOrNull()
    val sortedBooks = remember(uiState.books, uiState.sort) { uiState.sortedBooks() }
    val matches = remember(sortedBooks, uiState.query) { sortedBooks.matching(uiState.query) }
    val shelf = remember(matches, uiState.filter, uiState.searching, uiState.query) {
        val filtered = matches.filteredBy(uiState.filter)
        if (uiState.filter == ShelfFilter.ALL && !uiState.searching) filtered.shelf(uiState.query) else LibraryShelf(null, filtered)
    }

    val grid = rememberLazyGridState()
    val notebookList = rememberLazyListState()
    val focus = remember { FocusRequester() }
    var requestSearch by remember { mutableStateOf(false) }
    BackHandler(uiState.searchOpen && uiState.detailsId == null) { onIntent(LibraryIntent.ToggleSearch) }
    var previousNoteQuery by remember { mutableStateOf(uiState.notebookQuery) }
    LaunchedEffect(uiState.notebookQuery) {
        if (previousNoteQuery != uiState.notebookQuery) {
            previousNoteQuery = uiState.notebookQuery
            notebookList.scrollToItem(0)
        }
    }
    val details = uiState.detailsId?.let { id -> uiState.books.find { it.id == id } }
    fun rememberPosition() {
        if (uiState.notebook || uiState.searching) return
        val index = grid.firstVisibleItemIndex
        val id = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.key as? String
        onIntent(LibraryIntent.RememberShelf(ShelfAnchor(id, index, grid.firstVisibleItemScrollOffset)))
    }
    fun openBook(id: String) {
        rememberPosition()
        onOpenBook(id)
    }

    LaunchedEffect(message) {
        if (message != null) {
            val result = snackbar.showSnackbar(
                message = message.text,
                actionLabel = message.bookId?.let { "Open" },
                duration = SnackbarDuration.Long,
            )
            onIntent(LibraryIntent.DismissMessage(message.id))
            if (result == SnackbarResult.ActionPerformed) message.bookId?.let { openBook(it) }
        }
    }

    // Reset only when the user changes the results, not on re-entry or book promotion.
    var lastFilter by remember { mutableStateOf(Triple(uiState.query, uiState.sort, uiState.filter)) }
    LaunchedEffect(uiState.query, uiState.sort, uiState.filter) {
        val filter = Triple(uiState.query, uiState.sort, uiState.filter)
        if (lastFilter != filter) {
            lastFilter = filter
            grid.scrollToItem(0)
        }
    }
    LaunchedEffect(shelf, uiState.anchor, uiState.notebook, uiState.searching) {
        if (uiState.notebook || uiState.searching) return@LaunchedEffect
        val anchor = uiState.anchor ?: return@LaunchedEffect
        if (shelf.remaining.isEmpty() && shelf.featured == null) return@LaunchedEffect
        grid.scrollToItem(shelf.indexFor(anchor), anchor.offset)
        // A reader update can arrive after the activity resumes. Retain the anchor
        // through subsequent library emissions until the user scrolls again.
        snapshotFlow { grid.isScrollInProgress }.collect { scrolling ->
            if (scrolling) onIntent(LibraryIntent.RememberShelf(null))
        }
    }

    GlassScaffold(
        title = "Ruang Katha",
        titleIcon = { Ribbon() },
        modal = if (details == null) null else {
            {
                val dismiss = { onIntent(LibraryIntent.Details(null)) }
                BookDetailsSheet(details, onDismiss = dismiss, onRemove = {
                    dismiss()
                    onIntent(LibraryIntent.RequestDelete(details.id))
                }, onOpen = {
                    dismiss()
                    openBook(details.id)
                })
            }
        },
        modifier = modifier,
        actions = {
            IconButton(onClick = {
                if (!uiState.searchOpen) {
                    rememberPosition()
                    requestSearch = true
                }
                onIntent(LibraryIntent.ToggleSearch)
            }) {
                if (uiState.searchOpen) AppIcon(AppGlyph.Close, description = "Close search")
                else AppIcon(AppGlyph.Search, description = "Search")
            }
            IconButton(onClick = onPickBook, enabled = uiState.pendingImports == 0) {
                AppIcon(AppGlyph.Add, description = "Import EPUB")
            }
            IconButton(onClick = {
                rememberPosition()
                onSettings()
            }) { AppIcon(AppGlyph.Settings, description = "Settings") }
        },
    ) {
        Column(Modifier.fillMaxSize().imePadding()) {
            if (uiState.pendingImports > 0) GlassBusyIndicator()
            IndexTabs(uiState) { selected ->
                rememberPosition()
                onIntent(LibraryIntent.Notebook(selected))
            }
            AnimatedVisibility(
                visible = uiState.searchOpen,
                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
            ) {
                LibrarySearch(uiState, focus, onIntent)
                LaunchedEffect(requestSearch) {
                    if (requestSearch) {
                        focus.requestFocus()
                        requestSearch = false
                    }
                }
            }
            if (!uiState.notebook && uiState.books.isNotEmpty()) {
                FilterBar(uiState, matches, onIntent)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val showGrid = uiState.showGrid && maxWidth >= 344.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
                when {
                    uiState.notebook -> Notebook(uiState, notebookList, onOpenNote, onIntent)
                    uiState.isLoading -> LibraryStatus { CircularProgressIndicator() }
                    uiState.loadFailed -> LibraryStatus {
                        Text("Could not load your library.")
                        TextButton(onClick = { onIntent(LibraryIntent.Reload) }) { Text("Retry") }
                    }
                    uiState.isEmpty -> LibraryStatus {
                        AppIcon(AppGlyph.Book, modifier = Modifier.padding(bottom = 16.dp).size(48.dp))
                        Text("Your library is empty.", style = MaterialTheme.typography.titleLarge)
                        Text("Import an EPUB to start reading.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        GlassAction(onClick = onPickBook, enabled = uiState.pendingImports == 0,
                            modifier = Modifier.padding(top = 16.dp)) { Text("Import EPUB") }
                    }
                    shelf.featured == null && shelf.remaining.isEmpty() -> LibraryStatus {
                        Text("No matching books.")
                        if (uiState.filter != ShelfFilter.ALL) {
                            TextButton(onClick = { onIntent(LibraryIntent.Filter(ShelfFilter.ALL)) }) { Text("Show all") }
                        }
                    }
                    else -> LazyVerticalGrid(
                        state = grid,
                        columns = if (showGrid) GridCells.Adaptive(150.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)) else GridCells.Fixed(1),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        shelf.featured?.takeIf { shelf.remaining.isEmpty() }?.let { book ->
                            item(key = book.id, span = { GridItemSpan(maxLineSpan) }) {
                                ResumeCard(
                                    book,
                                    onOpen = { openBook(book.id) },
                                    onDetails = { onIntent(LibraryIntent.Details(book.id)) },
                                )
                            }
                        }
                        items(shelf.remaining, key = { it.id }) { book ->
                            BookCard(
                                book,
                                showGrid,
                                onOpen = { openBook(book.id) },
                                onDetails = { onIntent(LibraryIntent.Details(book.id)) },
                            )
                        }
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.CenterHorizontally))
            if (!uiState.notebook && shelf.featured != null && shelf.remaining.isNotEmpty()) {
                ResumeStrip(shelf.featured, shelf.recentBooks(), ::openBook) {
                    onIntent(LibraryIntent.Details(shelf.featured.id))
                }
            }
        }
    }

    uiState.bookToDelete?.let { book ->
        AlertDialog(
            onDismissRequest = { onIntent(LibraryIntent.CancelDelete) },
            title = { Text("Remove book?") },
            text = { Text("Remove “${book.title}” and its files from your library?") },
            confirmButton = {
                TextButton(onClick = { onIntent(LibraryIntent.ConfirmDelete) }) { Text("Remove book") }
            },
            dismissButton = {
                TextButton(onClick = { onIntent(LibraryIntent.CancelDelete) }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun LibrarySearch(uiState: LibraryUiState, focus: FocusRequester, onIntent: (LibraryIntent) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        GlassSurface(Modifier.fillMaxWidth()) {
            TextField(
                value = uiState.searchText,
                onValueChange = { onIntent(LibraryIntent.Search(it)) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics {
                    contentDescription = if (uiState.notebook) "Search Notebook" else "Search books"
                },
                placeholder = { Text(if (uiState.notebook) "Search titles, authors and notes" else "Search by title or author") },
                leadingIcon = { AppIcon(AppGlyph.Search) },
                trailingIcon = {
                    if (uiState.searchText.isNotEmpty()) {
                        IconButton(onClick = { onIntent(LibraryIntent.Search("")) }) {
                            AppIcon(AppGlyph.Close, description = "Clear search")
                        }
                    }
                },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
        }
    }
}

@Composable
private fun LibraryStatus(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            content()
        }
    }
}

@Composable
private fun ResumeCard(book: Book, onOpen: () -> Unit, onDetails: () -> Unit) {
    val cover = rememberCover(book.coverPath)
    val colors = MaterialTheme.colorScheme
    val wash = cover?.wash ?: colors.primary
    GlassSurface(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(wash.copy(alpha = 0.19f), Color.Transparent)))
                .clickable(role = Role.Button, onClickLabel = "Resume reading", onClick = onOpen)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BookCover(book, Modifier.fillMaxWidth(0.38f).wrapContentWidth().widthIn(max = 140.dp).fillMaxWidth().aspectRatio(2f / 3f), cover)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Continue reading", Modifier.weight(1f), color = colors.primary, style = MaterialTheme.typography.labelMedium)
                    BookMenu(book, onDetails)
                }
                Text(
                    book.title, style = MaterialTheme.typography.titleLarge,
                    maxLines = 4, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    book.author ?: "Unknown author", Modifier.padding(top = 4.dp, bottom = 14.dp),
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                GlassAction(onClick = onOpen) { Text("Resume  →") }
            }
        }
    }
}

@Composable
private fun BookCard(book: Book, showGrid: Boolean, onOpen: () -> Unit, onDetails: () -> Unit) {
    val open = Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Open book", onClick = onOpen)
    if (showGrid) {
        Column(open) {
            BookCover(book, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
            BookDetails(book, Modifier.padding(top = 10.dp), onDetails)
        }
    } else {
        Row(open.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            BookCover(book, Modifier.width(80.dp).height(120.dp))
            BookDetails(book, Modifier.weight(1f), onDetails)
        }
    }
}

@Composable
private fun BookDetails(book: Book, modifier: Modifier, onDetails: () -> Unit) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Text(book.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                maxLines = 3, overflow = TextOverflow.Ellipsis)
            BookMenu(book, onDetails)
        }
        Text(book.author ?: "Unknown author", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(book.readingStatus.label, Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun BookMenu(book: Book, onDetails: () -> Unit) {
    IconButton(onClick = onDetails) { AppIcon(AppGlyph.More, description = "More options for ${book.title}") }
}

private val ReadingStatus.label: String
    get() = when (this) {
        ReadingStatus.UNREAD -> "Unread"
        ReadingStatus.IN_PROGRESS -> "In progress"
        ReadingStatus.FINISHED -> "Finished"
    }

@Composable
private fun BookDetailsSheet(book: Book, onDismiss: () -> Unit, onRemove: () -> Unit, onOpen: () -> Unit) {
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                .clickable(onClickLabel = "Dismiss book details", onClick = onDismiss),
        )
        GlassSurface(
            Modifier.padding(12.dp).widthIn(max = 540.dp).fillMaxWidth().sheetEntrance()
                .semantics { paneTitle = "Book details" },
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Book details", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onDismiss) { AppIcon(AppGlyph.Close, description = "Close details") }
                }
                Column(
                    Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BookCover(book, Modifier.width(160.dp).aspectRatio(2f / 3f))
                    SelectionContainer {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(book.title, style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center)
                            book.author?.takeIf { it.isNotBlank() }?.let {
                                Text(it, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Text(book.readingStatus.label, color = MaterialTheme.colorScheme.primary)
                    book.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                GlassAction(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Text(if (book.readingStatus == ReadingStatus.IN_PROGRESS) "Resume" else "Read")
                }
                HorizontalDivider(Modifier.padding(top = 12.dp))
                TextButton(onClick = onRemove, modifier = Modifier.fillMaxWidth()) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

// UUID-based cover paths are immutable. Limit both concurrent decodes and retained pixels.
private val coverWorkers = Dispatchers.IO.limitedParallelism(2)
private data class Cover(val image: ImageBitmap, val wash: Color)

private val covers = object : LruCache<String, Cover>(12 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Cover) = value.image.width * value.image.height * 4
}

private suspend fun loadCover(path: String) = withContext(coverWorkers) {
    covers.get(path) ?: try {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(File(path))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val side = maxOf(info.size.width, info.size.height)
            decoder.setTargetSampleSize(((side.toLong() + 599) / 600).toInt().coerceAtLeast(1))
        }
        // Sample a fixed grid once, off the main thread. Only the decorative wash uses this color.
        var warmth = 0
        for (y in 0..7) for (x in 0..7) {
            val pixel = bitmap.getPixel(bitmap.width * x / 8, bitmap.height * y / 8)
            warmth += android.graphics.Color.red(pixel) - android.graphics.Color.blue(pixel)
        }
        val wash = when {
            warmth > 64 * 12 -> Color(0xFFE58C49)
            warmth < -64 * 12 -> Color(0xFF529AD2)
            else -> Color(0xFF93887C)
        }
        Cover(bitmap.asImageBitmap(), wash).also { covers.put(path, it) }
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

@Composable
private fun rememberCover(path: String?): Cover? {
    val cover by produceState(path?.let(covers::get), path) {
        value = path?.let { loadCover(it) }
    }
    return cover
}

private val jacketColors = listOf(Color(0xFF254E56), Color(0xFF763E32), Color(0xFF403956), Color(0xFF345276))

@Composable
private fun BookCover(book: Book, modifier: Modifier, cover: Cover? = rememberCover(book.coverPath), compact: Boolean = false) {
    val shape = RoundedCornerShape(4.dp, 10.dp, 10.dp, 4.dp)
    val frame = modifier.shadow(3.dp, shape).clip(shape)
    if (cover != null) {
        Image(cover.image, contentDescription = null, frame.background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Fit)
    } else {
        val seed = (book.title + book.author.orEmpty()).hashCode()
        val paper = jacketColors[Math.floorMod(seed, jacketColors.size)]
        Box(frame.background(paper).clearAndSetSemantics {}) {
            Canvas(Modifier.fillMaxSize()) {
                val gold = Color(0xFFFFD19C)
                val radius = size.minDimension
                val x = size.width * (0.2f + Math.floorMod(seed, 7) * 0.1f)
                drawCircle(gold.copy(alpha = 0.8f), radius * 0.16f, Offset(x, size.height * 0.13f))
                repeat(10) { i ->
                    drawCircle(gold.copy(alpha = 0.58f), radius * (0.25f + i * 0.035f),
                        Offset(size.width - x + i * radius * 0.016f, size.height * 1.1f), style = Stroke(radius * 0.006f))
                }
            }
            Box(Modifier.width(5.dp).fillMaxHeight().background(Color.Black.copy(alpha = 0.18f)))
            if (compact) {
                Ribbon(Modifier.align(Alignment.Center).size(16.dp), color = Color(0xFFFFD19C))
                return@Box
            }
            Column(
                Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Ribbon(Modifier.size(16.dp), color = Color(0xFFFFD19C))
                Text(
                    book.title, Modifier.padding(vertical = 5.dp),
                    textAlign = TextAlign.Center, color = Color.White, style = MaterialTheme.typography.titleSmall,
                    maxLines = 4, overflow = TextOverflow.Ellipsis,
                )
                book.author?.let {
                    Box(Modifier.width(24.dp).height(1.dp).background(Color(0xFFFFD19C)))
                    Text(it, Modifier.padding(top = 4.dp), color = Color.White, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SortMenu(uiState: LibraryUiState, onIntent: (LibraryIntent) -> Unit) {
    var showSort by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { showSort = true }) {
            AppIcon(AppGlyph.Sort, description = "Sort by", modifier = Modifier.size(18.dp))
            Text(uiState.sort.label, Modifier.padding(start = 6.dp))
        }
        DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
            LibrarySort.entries.forEach { order ->
                DropdownMenuItem(
                    text = { Text(order.label) },
                    trailingIcon = { if (order == uiState.sort) AppIcon(AppGlyph.Check, description = "Selected") },
                    onClick = {
                        onIntent(LibraryIntent.Sort(order))
                        showSort = false
                    },
                )
            }
        }
    }
}

@Composable
fun LibraryPreferences(state: LibraryUiState, onIntent: (LibraryIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Library preferences", style = MaterialTheme.typography.titleMedium)
        Text("Layout and order are saved on this device.", style = MaterialTheme.typography.bodyMedium)
        GlassChoice(
            labels = listOf("Grid", "List"),
            selectedIndex = if (state.showGrid) 0 else 1,
            onSelected = { onIntent(LibraryIntent.ToggleLayout) },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sort by", Modifier.weight(1f))
            SortMenu(state, onIntent)
        }
    }
}

@Composable
private fun FilterBar(uiState: LibraryUiState, matches: List<Book>, onIntent: (LibraryIntent) -> Unit) {
    val filter = uiState.filter
    val counts = remember(matches) { matches.groupingBy { it.readingStatus }.eachCount() }
    fun label(value: ShelfFilter): String {
        val count = if (value == ShelfFilter.ALL) matches.size else counts[value.status] ?: 0
        return "${value.label} · $count"
    }
    var filtersOpen by remember { mutableStateOf(false) }
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Row {
            Box {
                TextButton(onClick = { filtersOpen = true }) {
                    Text("${label(filter)} ▾")
                }
                DropdownMenu(expanded = filtersOpen, onDismissRequest = { filtersOpen = false }) {
                    ShelfFilter.entries.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(label(item)) },
                            trailingIcon = { if (item == filter) AppIcon(AppGlyph.Check, description = "Selected") },
                            onClick = {
                                filtersOpen = false
                                onIntent(LibraryIntent.Filter(item))
                            },
                        )
                    }
                }
            }
            if (filter != ShelfFilter.ALL) {
                IconButton(onClick = { onIntent(LibraryIntent.Filter(ShelfFilter.ALL)) }) {
                    AppIcon(AppGlyph.Close, description = "Clear filter")
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SortMenu(uiState, onIntent)
            IconButton(onClick = { onIntent(LibraryIntent.ToggleLayout) }) {
                if (uiState.showGrid) AppIcon(AppGlyph.List, description = "List view")
                else AppIcon(AppGlyph.Grid, description = "Grid view")
            }
        }
    }
}

@Composable
private fun ResumeStrip(book: Book, recent: List<Book>, open: (String) -> Unit, details: () -> Unit) {
    var expanded by remember(book.id) { mutableStateOf(false) }
    GlassSurface(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Resume reading") { open(book.id) }
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookCover(book, Modifier.size(36.dp, 54.dp), compact = true)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text("Continue reading", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) { AppIcon(AppGlyph.Next) }
            }
            Box {
                BookMenu(book) { if (recent.isEmpty()) details() else expanded = true }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(text = { Text("Book details") }, onClick = {
                        expanded = false
                        details()
                    })
                    HorizontalDivider()
                    Text("Recently read", Modifier.padding(16.dp), style = MaterialTheme.typography.labelMedium)
                    recent.forEach { other ->
                        DropdownMenuItem(
                            text = { Text(other.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                expanded = false
                                open(other.id)
                            },
                        )
                    }
                }
            }
        }
    }
}
