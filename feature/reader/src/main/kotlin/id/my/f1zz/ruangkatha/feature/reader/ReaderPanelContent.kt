package id.my.f1zz.ruangkatha.feature.reader

import id.my.f1zz.ruangkatha.core.ui.glass.sheetEntrance
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.my.f1zz.ruangkatha.core.domain.reader.AnnotationFormat
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBook
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderContentsEntry
import id.my.f1zz.ruangkatha.core.ui.glass.GlassAction
import id.my.f1zz.ruangkatha.core.ui.glass.GlassSurface
import id.my.f1zz.ruangkatha.core.ui.theme.readingControls

@Composable
internal fun ReaderPanelContent(
    panel: ReaderPanel,
    book: ReaderBook,
    state: ReaderUiState,
    progress: ViewportProgress,
    onIntent: (ReaderIntent) -> Unit,
    onExport: (AnnotationFormat) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.widthIn(max = 620.dp).fillMaxWidth()) {
        val title = when (panel) {
            ReaderPanel.NAVIGATION -> "Reading navigation"
            ReaderPanel.FINISH_CONFIRM -> "Finish reading?"
            ReaderPanel.HIGHLIGHTS -> "Highlights"
            ReaderPanel.FINISHED -> "Book finished"
            ReaderPanel.CONTENTS -> "Contents"
            ReaderPanel.APPEARANCE -> "Appearance"
            ReaderPanel.ANNOTATIONS -> "Bookmarks & highlights"
        }
        GlassSurface(Modifier.fillMaxWidth().heightIn(max = maxHeight * 0.85f).sheetEntrance().semantics { paneTitle = title }) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    TextButton(onClick = { onIntent(ReaderIntent.Panel(null)) }) { Text("Done") }
                }
                when (panel) {
                    ReaderPanel.NAVIGATION -> ReaderNavigation(book, state, progress, onIntent)
                    ReaderPanel.FINISH_CONFIRM -> {
                        Text("Mark this book as finished?", Modifier.padding(vertical = 12.dp))
                        GlassAction(
                            onClick = { onIntent(ReaderIntent.FinishBook) },
                            enabled = !state.finishing && !state.finished,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (state.finishing) "Saving…" else "Finish book") }
                    }
                    ReaderPanel.HIGHLIGHTS -> HighlightReview(book, state, onIntent)
                    ReaderPanel.FINISHED -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Text(book.title, style = MaterialTheme.typography.titleMedium) }
                        item {
                            GlassAction(
                                onClick = { onIntent(ReaderIntent.ReturnToLibrary) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Return to library") }
                        }
                        item {
                            TextButton(
                                onClick = { onIntent(ReaderIntent.Panel(ReaderPanel.HIGHLIGHTS)) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Review highlights") }
                        }
                    }
                    ReaderPanel.CONTENTS -> ReaderContents(book, state.location.chapter, state.panelQuery, onIntent)
                    ReaderPanel.ANNOTATIONS -> ReaderAnnotationsPanel(book, state, onIntent, onExport)
                    ReaderPanel.APPEARANCE -> {
                        var preview by remember(state.preferences) { mutableStateOf(state.preferences) }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (state.customAppearance) "Custom for this book" else "Using library defaults", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                                    TextButton(enabled = state.customAppearance, onClick = { onIntent(ReaderIntent.ResetPreferences) }) {
                                        Text("Use library defaults")
                                    }
                                }
                            }
                            readingControls(state.preferences, preview, { preview = it }) {
                                onIntent(ReaderIntent.Preferences(it))
                            }
                            stickyHeader { Spacer(Modifier.height(1.dp)) }
                            item { ReaderComfort(state, onIntent) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderContents(book: ReaderBook, chapterIndex: Int, query: String, onIntent: (ReaderIntent) -> Unit) {
    val entries = remember(book, query) { book.contentsMatching(query) }
    PanelSearch("Search contents", query, onIntent)
    if (entries.isEmpty()) Text("No matching chapters.", Modifier.padding(vertical = 12.dp))
    key(query) {
        LazyColumn {
            items(entries) { row ->
                val entry = row.entry
                val location = entry.path?.let { book.linkLocation(it, entry.fragment) }
                val currentChapter = location?.chapter == chapterIndex
                val indentation = (row.depth.coerceAtMost(4) * 16).dp
                if (location == null) {
                    Text(
                        entry.title,
                        Modifier.padding(start = 12.dp + indentation, top = 12.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                } else {
                    TextButton(
                        onClick = { onIntent(ReaderIntent.Follow(checkNotNull(entry.path), entry.fragment)) },
                        modifier = Modifier.fillMaxWidth().padding(start = indentation),
                    ) {
                        Text(
                            entry.title,
                            Modifier.fillMaxWidth(),
                            style = if (currentChapter) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}
