package id.my.f1zz.ruangkatha.feature.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.my.f1zz.ruangkatha.core.domain.reader.NotebookEntry

@Composable
internal fun IndexTabs(state: LibraryUiState, select: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (notebook in listOf(false, true)) {
                val active = state.notebook == notebook
                val ink = if (active) colors.onSurface else colors.onSurfaceVariant
                Column(Modifier.width(IntrinsicSize.Max).selectable(active, role = Role.Tab) { select(notebook) }) {
                    Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (notebook) "Notebook" else "Books",
                            color = ink, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text((if (notebook) state.entries.size else state.books.size).toString(),
                            Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelSmall, color = ink)
                    }
                    if (active) Box(Modifier.fillMaxWidth().height(3.dp).background(colors.primary))
                }
            }
        }
        HorizontalDivider(color = colors.onSurface.copy(alpha = 0.16f))
    }
}

@Composable
internal fun Notebook(
    state: LibraryUiState,
    list: LazyListState,
    open: (String, String) -> Unit,
    onIntent: (LibraryIntent) -> Unit,
) {
    val entries = remember(state.entries, state.notebookQuery) { state.visibleEntries }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 680.dp).fillMaxWidth(), state = list, contentPadding = PaddingValues(20.dp)) {
            item {
                val message = when {
                    state.notebookFailed -> "Could not load Notebook."
                    state.entries.isEmpty() -> "Tap the ribbon in a book to save your place, or hold a word to highlight it."
                    entries.isEmpty() -> "No matching saved items."
                    else -> "Notes, highlights and bookmarks across your books"
                }
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.notebookFailed) {
                    TextButton(onClick = { onIntent(LibraryIntent.Reload) }) { Text("Retry") }
                }
            }
            items(entries, key = { "${it.bookId}:${it.id}" }) { entry ->
                NotebookRow(entry) { open(entry.bookId, entry.id) }
            }
        }
    }
}

@Composable
private fun NotebookRow(entry: NotebookEntry, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val color = entry.color
    val kind = when {
        color == null -> "Bookmark"
        entry.note.isNotBlank() -> "Note"
        else -> "${color.label} highlight"
    }
    Column(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Preview passage", onClick = open)
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(entry.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${entry.author ?: "Unknown author"} · Chapter ${entry.chapter + 1} · $kind",
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        if (entry.note.isNotBlank()) {
            Text(entry.note, Modifier.padding(top = 6.dp).drawBehind {
                drawLine(colors.primary, Offset.Zero, Offset(0f, size.height), strokeWidth = 3.dp.toPx())
            }.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium,
                maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
    HorizontalDivider(color = colors.onSurface.copy(alpha = 0.16f))
}
