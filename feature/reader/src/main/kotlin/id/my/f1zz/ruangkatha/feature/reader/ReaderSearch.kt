package id.my.f1zz.ruangkatha.feature.reader

import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBlock
import id.my.f1zz.ruangkatha.core.domain.reader.readingText
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderAnnotation
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBook
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderContentsEntry
import id.my.f1zz.ruangkatha.core.domain.reader.bookmarkExcerpt
import id.my.f1zz.ruangkatha.core.domain.reader.chapterLabel
import id.my.f1zz.ruangkatha.core.domain.reader.quotedText
import id.my.f1zz.ruangkatha.core.ui.AppGlyph
import id.my.f1zz.ruangkatha.core.ui.AppIcon

@Composable
internal fun PanelSearch(label: String, query: String, onIntent: (ReaderIntent) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = { onIntent(ReaderIntent.PanelSearch(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        leadingIcon = { AppIcon(AppGlyph.Search) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onIntent(ReaderIntent.PanelSearch("")) }) {
                    AppIcon(AppGlyph.Close, description = "Clear search")
                }
            }
        },
        singleLine = true,
    )
}

internal data class ContentsRow(val entry: ReaderContentsEntry, val depth: Int)

internal fun ReaderBook.contentsMatching(query: String): List<ContentsRow> {
    val term = query.trim()
    val rows = mutableListOf<ContentsRow>()
    val readable = chapters.filter { it.blocks.isNotEmpty() }.mapTo(hashSetOf()) { it.path }
    fun usable(entry: ReaderContentsEntry): Boolean =
        entry.path in readable || entry.children.any(::usable)

    // Spine items include split chapters and illustration files. Only synthesize
    // a contents list when the publisher supplied no reachable destination.
    val authored = contents.any(::usable)
    fun append(entry: ReaderContentsEntry, depth: Int) {
        val index = rows.size
        rows.add(ContentsRow(entry, depth))
        entry.children.forEach { append(it, depth + 1) }
        // Preserve the parent chain for matching subsections.
        if (rows.size == index + 1 && !entry.title.contains(term, ignoreCase = true)) rows.removeAt(index)
    }
    if (authored) {
        contents.forEach { append(it, 0) }
        return rows
    }
    val counts = chapters.groupingBy { it.title }.eachCount()
    chapters.forEachIndexed { index, chapter ->
        if (chapter.blocks.isNotEmpty()) {
            val heading = chapter.blocks.filterIsInstance<ReaderBlock.Text>()
                .firstOrNull { it.kind == ReaderBlock.Text.Kind.HEADING }?.readingText()
            val label = chapter.title?.takeIf { it.isNotBlank() && counts[it] == 1 }
                ?: heading?.takeIf { it.isNotBlank() } ?: "Chapter ${index + 1}"
            append(ReaderContentsEntry(label, chapter.path, null, emptyList()), 0)
        }
    }
    return rows
}

internal fun ReaderBook.annotationsMatching(
    annotations: List<ReaderAnnotation>,
    query: String,
): List<ReaderAnnotation> {
    val term = query.trim()
    if (term.isEmpty()) return annotations
    fun String.matchesTerm() = contains(term, ignoreCase = true)
    return annotations.filter { mark ->
        chapterLabel(mark.location.chapter).matchesTerm() || when (mark) {
            is ReaderAnnotation.Bookmark -> bookmarkExcerpt(mark.location).matchesTerm()
            is ReaderAnnotation.Highlight -> mark.note.matchesTerm() || quotedText(mark.range).matchesTerm()
        }
    }
}
