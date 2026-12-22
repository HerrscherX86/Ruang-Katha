package id.my.f1zz.ruangkatha.feature.reader

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.AlertDialog
import id.my.f1zz.ruangkatha.core.domain.settings.GlassStyle
import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.my.f1zz.ruangkatha.core.domain.reader.AnnotationFormat
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingLocation
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBook
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingMode
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingTheme
import id.my.f1zz.ruangkatha.core.ui.AppGlyph
import id.my.f1zz.ruangkatha.core.ui.AppIcon
import id.my.f1zz.ruangkatha.core.ui.Ribbon
import id.my.f1zz.ruangkatha.core.ui.glass.GlassBackground
import id.my.f1zz.ruangkatha.core.ui.glass.GlassDefaults
import id.my.f1zz.ruangkatha.core.ui.glass.GlassSurface
import id.my.f1zz.ruangkatha.core.ui.theme.ReaderTheme
import java.io.IOException

@Composable
fun ReaderRoute(
    viewModel: ReaderViewModel,
    onClose: () -> Unit,
    glassStyle: GlassStyle = GlassStyle.LIQUID,
    onThemeChanged: (ReadingTheme) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReaderWindow(state.keepScreenOn, state.brightness)
    BackHandler { viewModel.onIntent(ReaderIntent.Back) }
    LaunchedEffect(state.exitReady) {
        if (state.exitReady) onClose()
    }
    LaunchedEffect(state.preferences.theme) { onThemeChanged(state.preferences.theme) }

    val resolver = LocalContext.current.applicationContext.contentResolver
    fun export(uri: Uri?, format: AnnotationFormat) {
        if (uri == null) return
        viewModel.onIntent(ReaderIntent.ExportAnnotations(format) {
            resolver.openOutputStream(uri, "wt") ?: throw IOException("Could not open export file")
        })
    }

    val textExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AnnotationFormat.TEXT.mimeType),
    ) { export(it, AnnotationFormat.TEXT) }
    val markdownExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AnnotationFormat.MARKDOWN.mimeType),
    ) { export(it, AnnotationFormat.MARKDOWN) }

    ReaderTheme(state.preferences.theme, glassStyle = glassStyle) {
        ReaderScreen(state, viewModel::images, viewModel::onIntent) { format ->
            val title = state.book?.title.orEmpty()
                .replace(Regex("[^\\p{L}\\p{N} ._-]"), "_")
                .take(80)
                .trim(' ', '.')
                .ifBlank { "Ruang Katha" }
            val filename = "$title-annotations.${format.extension}"
            when (format) {
                AnnotationFormat.TEXT -> textExport.launch(filename)
                AnnotationFormat.MARKDOWN -> markdownExport.launch(filename)
            }
        }
    }
}

private val dockHeight = 56.dp
private val dockInset = 8.dp

@Composable
private fun ReaderScreen(
    state: ReaderUiState,
    loadImages: suspend (Set<String>) -> Map<String, ByteArray>,
    onIntent: (ReaderIntent) -> Unit,
    onExport: (AnnotationFormat) -> Unit,
) {
    val book = state.book
    val colors = MaterialTheme.colorScheme
    var progress by remember(state.location.chapter, state.navigation, state.preferences) {
        mutableStateOf(ViewportProgress())
    }

    val end = progress.atEnd && book?.isLastChapter(state.location.chapter) == true
    LaunchedEffect(end, state.preview, state.navigation) {
        if (end && !state.preview && !state.finished) {
            onIntent(ReaderIntent.ReachedEnd(progress.anchor ?: state.location))
        }
    }

    GlassBackground(
        gradient = Brush.verticalGradient(listOf(colors.background, colors.background)),
        backdropContent = {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                    .semantics { if (state.panel != null) hideFromAccessibility() },
            ) {
                if (book == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (state.loading) {
                            CircularProgressIndicator()
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (state.preview) "This saved passage is unavailable." else "Could not open this book.", color = colors.onBackground)
                                TextButton(onClick = { onIntent(ReaderIntent.Retry) }) { Text("Retry") }
                                TextButton(onClick = { onIntent(ReaderIntent.Back) }) { Text("Library") }
                            }
                        }
                    }
                } else {
                    ReaderHeader(book, state, progress, onIntent)
                    ReaderViewport(
                        chapter = book.chapters[state.location.chapter],
                        state = state,
                        loadImages = loadImages,
                        onIntent = onIntent,
                        onProgress = { progress = it },
                        modifier = Modifier.weight(1f).testTag("Reader viewport").semantics {
                            if (!state.showControls) {
                                contentDescription = "Show controls"
                                onClick(label = "Show controls") {
                                    onIntent(ReaderIntent.ToggleControls)
                                    true
                                }
                            }
                        },
                    )
                    // Keep page boundaries and scroll coordinates stable when controls disappear.
                    Spacer(Modifier.height(dockHeight + dockInset * 2))
                }
            }
        },
    ) {
        if (book != null) {
            AnimatedVisibility(
                visible = state.showControls && state.panel == null,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = dockInset)
                    .widthIn(max = 480.dp),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
            ) {
                ReaderToolbar(book, state, progress, onIntent)
            }

            Crossfade(targetState = state.panel, animationSpec = tween(180), label = "Reader panel") { panel ->
                if (panel != null) {
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(colors.scrim.copy(alpha = 0.28f))
                                .clickable(
                                    onClickLabel = "Close reader panel",
                                    onClick = { onIntent(ReaderIntent.Panel(null)) },
                                ),
                        )
                        ReaderPanelContent(
                            panel, book, state, progress, onIntent, onExport,
                            Modifier.align(Alignment.BottomCenter)
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(12.dp),
                        )
                    }
                }
            }
        }

        val message = when {
            state.failedBookmark != null -> if (state.failedBookmark.remove) "Could not remove bookmark." else "Could not save bookmark."
            state.annotationMessage != null -> state.annotationMessage
            state.saveFailed -> "Could not save reading changes."
            else -> null
        }
        if (message != null) {
            GlassSurface(
                Modifier.align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 56.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(message, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                    if (state.failedBookmark != null) {
                        TextButton(onClick = { onIntent(ReaderIntent.RetryBookmark) }) { Text("Retry") }
                    }
                    TextButton(onClick = {
                        onIntent(when {
                            state.failedBookmark != null -> ReaderIntent.DismissBookmarkError
                            state.annotationMessage != null -> ReaderIntent.DismissAnnotationMessage
                            else -> ReaderIntent.ClearSaveError
                        })
                    }) { Text("Dismiss") }
                }
            }
        }
    }
    if (book != null) {
        if (state.imageToSave != null) {
            val dismiss = { onIntent(ReaderIntent.ImageOptions(null)) }
            AlertDialog(
                onDismissRequest = dismiss,
                title = { Text("Save image?") },
                text = { Text("Save the original image to Pictures/Ruang Katha on this phone.") },
                confirmButton = {
                    TextButton(onClick = { onIntent(ReaderIntent.SaveImage) }) { Text("Save image") }
                },
                dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
            )
        }
        state.highlightDraft?.let { HighlightEditor(book, it, state.savingHighlight, onIntent) }
        state.annotationToRemove?.let { RemoveAnnotationDialog(it, onIntent) }
    }
}

@Composable
private fun ReaderHeader(
    book: ReaderBook,
    state: ReaderUiState,
    progress: ViewportProgress,
    onIntent: (ReaderIntent) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val overall = book.percent(state.location.chapter, progress)
    Column(
        Modifier.fillMaxWidth()
            // Measure the same header in either mode. Hidden controls are never placed.
            .layout { measurable, constraints ->
                val header = measurable.measure(constraints)
                layout(header.width, header.height) {
                    if (state.showControls) header.placeRelative(0, 0)
                }
            }
            .then(if (state.showControls) Modifier else Modifier.clearAndSetSemantics {})
    ) {
        HeaderActions(book, state, progress, overall, onIntent)
        if (state.preview) PreviewBar(state, progress, onIntent)
    }
    LinearProgressIndicator(
        progress = { overall / 100f },
        modifier = Modifier.fillMaxWidth().height(2.dp).clearAndSetSemantics {},
        trackColor = colors.primary.copy(alpha = 0.12f),
        drawStopIndicator = {},
    )
}

@Composable
private fun HeaderActions(
    book: ReaderBook,
    state: ReaderUiState,
    progress: ViewportProgress,
    overall: Int,
    onIntent: (ReaderIntent) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onIntent(ReaderIntent.Back) }) {
            AppIcon(AppGlyph.Back, description = "Library")
        }
        Column(
            Modifier.weight(1f).heightIn(min = 48.dp)
                .clickable(onClickLabel = "Open reading navigation") { onIntent(ReaderIntent.Panel(ReaderPanel.NAVIGATION)) },
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                if (state.selection == null) book.title else "Tap a word to extend",
                color = colors.onBackground,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val page = if (state.preferences.mode == ReadingMode.PAGED) {
                " · Page ${progress.page + 1}/${progress.count}"
            } else ""
            Text(
                "Chapter ${state.location.chapter + 1}/${book.chapters.size}$page · $overall% ▾",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (state.previousPassage != null) {
            IconButton(onClick = { onIntent(ReaderIntent.ReturnToPassage) }) {
                AppIcon(AppGlyph.Return, description = "Return to previous passage")
            }
        }
        val paged = state.preferences.mode == ReadingMode.PAGED
        val anchor = progress.anchor ?: state.location
        val start = if (paged) progress.pageStarts.getOrNull(progress.page) ?: anchor else anchor
        val end = if (paged && progress.pageStarts.isNotEmpty()) {
            progress.next ?: ReadingLocation(state.location.chapter + 1)
        } else null
        val bookmarked = state.bookmarkIn(anchor, start, end) != null
        BookmarkButton(bookmarked, state, onIntent) {
            onIntent(ReaderIntent.ToggleBookmark(anchor, start, end))
        }
        IconButton(onClick = { onIntent(ReaderIntent.ToggleControls) }) {
            AppIcon(AppGlyph.Expand, description = "Hide controls")
        }
    }
}

@Composable
private fun BookmarkButton(bookmarked: Boolean, state: ReaderUiState, onIntent: (ReaderIntent) -> Unit, onToggle: () -> Unit) {
    val view = LocalView.current
    val fill = remember { Animatable(1f) }
    LaunchedEffect(state.savedBookmark) {
        val saved = state.savedBookmark ?: return@LaunchedEffect
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        if (!saved.remove && bookmarked) {
            fill.snapTo(0f)
            fill.animateTo(1f, tween(190))
        }
        onIntent(ReaderIntent.BookmarkFeedbackShown)
    }
    IconButton(
        enabled = !state.savingBookmark,
        onClick = onToggle,
        modifier = Modifier.semantics {
            stateDescription = if (bookmarked) "Bookmarked" else "Not bookmarked"
            contentDescription = when {
                state.savingBookmark -> "Saving bookmark"
                bookmarked -> "Remove bookmark"
                else -> "Add bookmark"
            }
        },
    ) {
        Crossfade(bookmarked, animationSpec = tween(150), label = "Bookmark") { selected ->
            if (selected) {
                Ribbon(
                    modifier = Modifier.drawWithContent {
                        clipRect(bottom = size.height * fill.value) { this@drawWithContent.drawContent() }
                    },
                )
            } else {
                AppIcon(AppGlyph.Bookmark)
            }
        }
    }
}

@Composable
private fun ReaderToolbar(
    book: ReaderBook,
    state: ReaderUiState,
    progress: ViewportProgress,
    onIntent: (ReaderIntent) -> Unit,
) {
    val previousChapter = book.adjacentChapter(state.location.chapter, -1)
    val nextChapter = book.adjacentChapter(state.location.chapter, 1)
    val paged = state.preferences.mode == ReadingMode.PAGED
    GlassSurface(Modifier.fillMaxWidth().testTag("Reader toolbar"), shape = GlassDefaults.BarShape) {
        BoxWithConstraints {
            val scale = LocalDensity.current.fontScale
            val labels = scale <= 1.25f && maxWidth >= 96.dp + 177.dp * scale
            Row(
                Modifier.fillMaxWidth().height(dockHeight),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    enabled = progress.previous != null || previousChapter != null,
                    onClick = {
                        onIntent(progress.previous?.let { ReaderIntent.ReadAt(it) } ?: ReaderIntent.MoveChapter(-1))
                    },
                ) { AppIcon(AppGlyph.Previous, description = if (paged) "Previous page" else "Previous chapter") }
                if (state.selection != null) {
                    IconButton(onClick = { onIntent(ReaderIntent.ClearSelection) }) {
                        AppIcon(AppGlyph.Close, description = "Cancel selection")
                    }
                    TextButton(onClick = { onIntent(ReaderIntent.NewHighlight) }) { Text("Highlight") }
                } else {
                    DockTool("Contents", "Contents", AppGlyph.Contents, labels) {
                        onIntent(ReaderIntent.Panel(ReaderPanel.CONTENTS))
                    }
                    DockTool("Type", "Appearance", null, labels) {
                        onIntent(ReaderIntent.Panel(ReaderPanel.APPEARANCE))
                    }
                    DockTool("Saved", "Annotations", AppGlyph.Notes, labels) {
                        onIntent(ReaderIntent.Panel(ReaderPanel.ANNOTATIONS))
                    }
                }
                if (nextChapter == null && progress.atEnd && state.selection == null && !state.preview) {
                    IconButton(
                        enabled = !state.completing && !state.finishing,
                        onClick = {
                            onIntent(ReaderIntent.Panel(if (state.finished) ReaderPanel.FINISHED else ReaderPanel.FINISH_CONFIRM))
                        },
                    ) {
                        AppIcon(AppGlyph.Check, description = if (state.finished) "Finished" else "Finish book")
                    }
                } else {
                    IconButton(
                        enabled = progress.next != null || nextChapter != null,
                        onClick = {
                            onIntent(progress.next?.let { ReaderIntent.ReadAt(it) } ?: ReaderIntent.MoveChapter(1))
                        },
                    ) { AppIcon(AppGlyph.Next, description = if (paged) "Next page" else "Next chapter") }
                }
            }
        }
    }
}

@Composable
private fun RowScope.DockTool(label: String, description: String, glyph: AppGlyph?, labels: Boolean, click: () -> Unit) {
    Column(
        Modifier.weight(1f).height(dockHeight).clickable(role = Role.Button, onClick = click)
            .semantics { contentDescription = description },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (glyph != null) AppIcon(glyph)
        else Text("Aa", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        if (labels) {
            Text(label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun PreviewBar(state: ReaderUiState, progress: ViewportProgress, onIntent: (ReaderIntent) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Notebook preview", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary)
        TextButton(
            enabled = !state.adopting && progress.pageStarts.isNotEmpty(),
            onClick = {
                onIntent(ReaderIntent.ReadFromHere(progress.anchor ?: state.location, progress.atEnd))
            },
        ) { Text(if (state.adopting) "Saving…" else "Read from here") }
    }
}
