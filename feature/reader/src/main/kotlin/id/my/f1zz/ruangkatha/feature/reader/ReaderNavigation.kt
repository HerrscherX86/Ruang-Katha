package id.my.f1zz.ruangkatha.feature.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBook
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingLocation
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingMode
import id.my.f1zz.ruangkatha.core.domain.reader.chapterLabel
import id.my.f1zz.ruangkatha.core.ui.glass.GlassAction
import id.my.f1zz.ruangkatha.core.ui.glass.GlassNavigationSlider
import id.my.f1zz.ruangkatha.core.ui.glass.GlassProgress
import kotlin.math.roundToInt

// A rounded estimate must never advertise completion before the end of the last readable chapter.
internal fun ReaderBook.percent(current: Int, progress: ViewportProgress): Int {
    if (progress.atEnd && isLastChapter(current)) return 100
    val ratio = if (progress.atEnd) 1f else progress.page.toFloat() / progress.count
    return ((current + ratio) * 100 / chapters.size).roundToInt().coerceIn(0, 99)
}

@Composable
internal fun ReaderNavigation(
    book: ReaderBook,
    state: ReaderUiState,
    progress: ViewportProgress,
    onIntent: (ReaderIntent) -> Unit,
) {
    val current = state.location.chapter
    var chapter by remember(current) { mutableIntStateOf(current) }
    var page by remember(current, progress.page, progress.pageStarts) { mutableIntStateOf(progress.page) }
    val previous = book.adjacentChapter(chapter, -1)
    val next = book.adjacentChapter(chapter, 1)
    val overall = book.percent(current, progress)
    val fraction = overall / 100f
    val usePages = chapter == current && progress.pageStarts.isNotEmpty()
    val position = if (usePages) page.coerceIn(progress.pageStarts.indices) else 0
    val destination = if (usePages) progress.pageStarts[position] else ReadingLocation(chapter)

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Reading now · Chapter ${current + 1} · $overall%", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            GlassProgress(fraction, Modifier.padding(top = 6.dp))
        }
        item {
            Text("Destination", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(book.chapterLabel(chapter), style = MaterialTheme.typography.titleMedium)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = previous != null, onClick = {
                    previous?.let { chapter = it; page = if (it == current) progress.page else 0 }
                }) { Text("Previous chapter") }
                TextButton(enabled = next != null, onClick = {
                    next?.let { chapter = it; page = if (it == current) progress.page else 0 }
                }) { Text("Next chapter") }
            }
        }
        if (usePages) {
            item {
                val label = if (state.preferences.mode == ReadingMode.PAGED) "Page" else "Section"
                Text("$label ${position + 1} of ${progress.pageStarts.size}")
                GlassNavigationSlider(
                    position, progress.pageStarts.lastIndex,
                    onChange = { page = it }, modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            item { Text("Start of chapter", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        item {
            GlassAction(
                onClick = { onIntent(ReaderIntent.JumpToPassage(destination)) },
                enabled = chapter != current || (usePages && position != progress.page),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) {
                val target = if (state.preferences.mode == ReadingMode.PAGED) "page" else "section"
                Text(if (usePages) "Go to $target ${position + 1}" else "Go to chapter ${chapter + 1}")
            }
        }
        if (!state.preview && !state.finished && !state.completing) {
            item {
                TextButton(onClick = { onIntent(ReaderIntent.Panel(ReaderPanel.FINISH_CONFIRM)) }) {
                    Text("Finish book")
                }
            }
        }
        item {
            TextButton(onClick = { onIntent(ReaderIntent.Panel(ReaderPanel.CONTENTS)) },
                modifier = Modifier.fillMaxWidth()) { Text("All chapters") }
        }
    }
}
