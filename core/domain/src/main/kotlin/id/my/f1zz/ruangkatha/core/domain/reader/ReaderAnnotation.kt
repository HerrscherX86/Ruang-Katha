package id.my.f1zz.ruangkatha.core.domain.reader

/** An end-exclusive UTF-16 range in the text rendered from one chapter. */
data class ReadingRange(val start: ReadingLocation, val end: ReadingLocation) {
    init {
        require(start.chapter == end.chapter && start < end)
    }

    fun including(other: ReadingRange): ReadingRange {
        require(start.chapter == other.start.chapter)
        return ReadingRange(minOf(start, other.start), maxOf(end, other.end))
    }
}

enum class HighlightColor(val label: String) {
    YELLOW("Yellow"),
    GREEN("Green"),
    BLUE("Blue"),
    PINK("Pink"),
    PURPLE("Purple"),
}

sealed interface ReaderAnnotation {
    val id: String
    val createdAt: Long
    val location: ReadingLocation

    data class Bookmark(
        override val id: String,
        override val createdAt: Long,
        override val location: ReadingLocation,
    ) : ReaderAnnotation

    data class Highlight(
        override val id: String,
        override val createdAt: Long,
        val range: ReadingRange,
        val color: HighlightColor,
        val note: String,
    ) : ReaderAnnotation {
        override val location: ReadingLocation get() = range.start

        companion object {
            const val MAX_NOTE_LENGTH = 4096
        }
    }
}

enum class AnnotationFormat(val extension: String, val mimeType: String) {
    TEXT("txt", "text/plain"),
    MARKDOWN("md", "text/markdown"),
}

/** The same offsets the reader's measured text uses, including inline object slots. */
fun ReaderBlock.Text.readingText(): String = buildString {
    for (run in runs) {
        when (run) {
            is ReaderInline.Text -> append(run.value)
            is ReaderInline.Image -> append(INLINE_IMAGE_CHARACTER)
            ReaderInline.Break -> append('\n')
        }
    }
}

const val INLINE_IMAGE_CHARACTER = '\uFFFC'

fun ReaderBook.chapterLabel(index: Int): String {
    val number = "Chapter ${index + 1}"
    val name = chapters.getOrNull(index)?.title?.trim()
    return if (name.isNullOrBlank() || name.equals(title, ignoreCase = true) || name.equals(number, ignoreCase = true)) {
        number
    } else {
        "$number · $name"
    }
}

fun ReaderBook.bookmarkExcerpt(location: ReadingLocation): String {
    val block = chapters.getOrNull(location.chapter)?.blocks?.getOrNull(location.block)
    return when (block) {
        is ReaderBlock.Text -> block.readingText().let {
            val offset = location.offset.coerceIn(0, it.length)
            it.substring(offset, (offset + 160).coerceAtMost(it.length))
                .replace(INLINE_IMAGE_CHARACTER.toString(), "").trim()
        }
        is ReaderBlock.Image -> block.alt.orEmpty()
        else -> ""
    }
}

fun ReaderBook.quotedText(range: ReadingRange, limit: Int = Int.MAX_VALUE): String {
    val blocks = chapters.getOrNull(range.start.chapter)?.blocks ?: return ""
    return buildString {
        for (index in range.start.block.coerceAtLeast(0)..range.end.block.coerceAtMost(blocks.lastIndex)) {
            if (length >= limit) break
            val text = (blocks[index] as? ReaderBlock.Text)?.readingText() ?: continue
            val start = if (index == range.start.block) range.start.offset.coerceIn(0, text.length) else 0
            val end = if (index == range.end.block) range.end.offset.coerceIn(start, text.length) else text.length
            if (start == end) continue
            if (isNotEmpty()) append('\n')
            // Image slots count toward the range but do not belong in the quoted text.
            for (offset in start until end) {
                if (length >= limit) break
                if (text[offset] != INLINE_IMAGE_CHARACTER) append(text[offset])
            }
        }
    }.trim()
}
