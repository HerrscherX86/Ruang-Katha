package id.my.f1zz.ruangkatha.feature.reader

import androidx.compose.runtime.key
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.my.f1zz.ruangkatha.core.domain.reader.AnnotationFormat
import id.my.f1zz.ruangkatha.core.domain.reader.HighlightColor
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderAnnotation
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBook
import id.my.f1zz.ruangkatha.core.domain.reader.bookmarkExcerpt
import id.my.f1zz.ruangkatha.core.domain.reader.chapterLabel
import id.my.f1zz.ruangkatha.core.domain.reader.quotedText
import id.my.f1zz.ruangkatha.core.ui.Ribbon

@Composable
internal fun HighlightReview(
    book: ReaderBook,
    state: ReaderUiState,
    onIntent: (ReaderIntent) -> Unit,
) {
    val highlights = remember(state.annotations) { state.annotations.filterIsInstance<ReaderAnnotation.Highlight>() }
    if (highlights.isEmpty()) {
        Text("No highlights in this book.", Modifier.padding(vertical = 16.dp))
    } else {
        LazyColumn {
            items(highlights, key = { it.id }) { highlight ->
                AnnotationRow(book, highlight, onIntent)
            }
        }
    }
}

@Composable
internal fun ReaderAnnotationsPanel(
    book: ReaderBook,
    state: ReaderUiState,
    onIntent: (ReaderIntent) -> Unit,
    onExport: (AnnotationFormat) -> Unit,
) {
    if (state.annotations.isEmpty()) {
        Text("Your bookmarks and highlights will appear here.", Modifier.padding(vertical = 16.dp))
        return
    }

    Column {
        PanelSearch("Search annotations", state.panelQuery, onIntent)
        Text("Export all · ${state.annotations.size} saved in this book", style = MaterialTheme.typography.labelMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(
                enabled = !state.exportingAnnotations,
                onClick = { onExport(AnnotationFormat.TEXT) },
            ) { Text("Export text") }
            TextButton(
                enabled = !state.exportingAnnotations,
                onClick = { onExport(AnnotationFormat.MARKDOWN) },
            ) { Text("Export Markdown") }
            if (state.exportingAnnotations) {
                Text("Exporting…", Modifier.align(Alignment.CenterVertically))
            }
        }
        val matches = remember(book, state.annotations, state.panelQuery) {
            book.annotationsMatching(state.annotations, state.panelQuery)
        }
        val bookmarks = remember(matches) { matches.filterIsInstance<ReaderAnnotation.Bookmark>() }
        val highlights = remember(matches) { matches.filterIsInstance<ReaderAnnotation.Highlight>() }
        val list = key(state.panelQuery) { rememberLazyListState() }
        LazyColumn(Modifier.weight(1f, fill = false), state = list) {
            if (matches.isEmpty()) item { Text("No matching annotations.", Modifier.padding(vertical = 12.dp)) }
            if (bookmarks.isNotEmpty()) {
                item { AnnotationSectionTitle("Bookmarks") }
                items(bookmarks, key = { it.id }) { bookmark ->
                    AnnotationRow(book, bookmark, onIntent)
                }
            }
            if (highlights.isNotEmpty()) {
                item { AnnotationSectionTitle("Highlights") }
                items(highlights, key = { it.id }) { highlight ->
                    AnnotationRow(book, highlight, onIntent)
                }
            }
        }
    }
}

@Composable
private fun AnnotationSectionTitle(title: String) {
    Text(
        title,
        Modifier.padding(top = 8.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun AnnotationRow(
    book: ReaderBook,
    annotation: ReaderAnnotation,
    onIntent: (ReaderIntent) -> Unit,
) {
    val description = when (annotation) {
        is ReaderAnnotation.Bookmark -> "Bookmark"
        is ReaderAnnotation.Highlight -> "${annotation.color.label} highlight"
    } + " in " + book.chapterLabel(annotation.location.chapter)
    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { stateDescription = description }
                .clickable(role = Role.Button, onClickLabel = "Jump to passage") {
                    onIntent(ReaderIntent.JumpToAnnotation(annotation))
                }
                .padding(top = 10.dp, bottom = 4.dp),
        ) {
            val chapter = annotation.location.chapter
            val label = book.chapterLabel(chapter)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (annotation is ReaderAnnotation.Bookmark) Ribbon(Modifier.size(16.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (annotation is ReaderAnnotation.Highlight) {
                val quote = remember(book, annotation.range) { book.quotedText(annotation.range, limit = 240) }
                Row(
                    Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.padding(top = 5.dp).size(12.dp).background(annotation.color.swatch(), CircleShape))
                    Text(quote, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                if (annotation.note.isNotBlank()) {
                    Text(
                        annotation.note,
                        Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                val excerpt = remember(book, annotation.location) { book.bookmarkExcerpt(annotation.location) }
                if (excerpt.isNotBlank()) {
                    Text(
                        excerpt,
                        Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (annotation is ReaderAnnotation.Highlight) {
                TextButton(
                    modifier = Modifier.semantics { contentDescription = "Edit $description" },
                    onClick = { onIntent(ReaderIntent.EditHighlight(annotation)) },
                ) { Text("Edit") }
            }
            TextButton(
                modifier = Modifier.semantics { contentDescription = "Remove $description" },
                onClick = { onIntent(ReaderIntent.RemoveAnnotation(annotation)) },
            ) { Text("Remove") }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HighlightEditor(
    book: ReaderBook,
    draft: ReaderAnnotation.Highlight,
    saving: Boolean,
    onIntent: (ReaderIntent) -> Unit,
) {
    val quote = remember(book, draft.range) { book.quotedText(draft.range, limit = 320) }
    AlertDialog(
        onDismissRequest = { onIntent(ReaderIntent.CancelHighlight) },
        title = { Text("Highlight") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(quote, maxLines = 4, overflow = TextOverflow.Ellipsis)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HighlightColor.entries.forEach { color ->
                        FilterChip(
                            selected = draft.color == color,
                            onClick = { onIntent(ReaderIntent.HighlightColorChanged(color)) },
                            enabled = !saving,
                            label = { Text(color.label) },
                            leadingIcon = { Box(Modifier.size(12.dp).background(color.swatch(), CircleShape)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = draft.note,
                    onValueChange = { onIntent(ReaderIntent.NoteChanged(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                    label = { Text("Note (optional)") },
                    maxLines = 5,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = { onIntent(ReaderIntent.SaveHighlight) }) {
                Text("Save highlight")
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = { onIntent(ReaderIntent.CancelHighlight) }) { Text("Cancel") }
        },
    )
}

@Composable
internal fun RemoveAnnotationDialog(annotation: ReaderAnnotation, onIntent: (ReaderIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onIntent(ReaderIntent.RemoveAnnotation(null)) },
        title = { Text(if (annotation is ReaderAnnotation.Bookmark) "Remove bookmark?" else "Remove highlight?") },
        confirmButton = {
            TextButton(onClick = { onIntent(ReaderIntent.ConfirmRemoveAnnotation) }) { Text("Remove annotation") }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(ReaderIntent.RemoveAnnotation(null)) }) { Text("Cancel") }
        },
    )
}

internal fun HighlightColor.swatch(): Color = when (this) {
    HighlightColor.YELLOW -> Color(0xFFF0C449)
    HighlightColor.GREEN -> Color(0xFF77C877)
    HighlightColor.BLUE -> Color(0xFF72B8F5)
    HighlightColor.PINK -> Color(0xFFF082AD)
    HighlightColor.PURPLE -> Color(0xFFA88BED)
}
