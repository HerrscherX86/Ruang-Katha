package id.my.f1zz.ruangkatha.core.domain.reader

data class ReaderBook(
    val title: String,
    val chapters: List<ReaderChapter>,
    val contents: List<ReaderContentsEntry>,
)

data class ReaderChapter(
    val path: String,
    val title: String?,
    val linear: Boolean,
    val blocks: List<ReaderBlock>,
    val anchors: Map<String, Int>,
)

data class ReaderContentsEntry(
    val title: String,
    val path: String?,
    val fragment: String?,
    val children: List<ReaderContentsEntry>,
)

sealed interface ReaderBlock {
    data class Text(
        val runs: List<ReaderInline>,
        val kind: Kind = Kind.PARAGRAPH,
        val headingLevel: Int = 0,
    ) : ReaderBlock {
        enum class Kind { PARAGRAPH, HEADING, LIST_ITEM, QUOTE, PREFORMATTED }
    }

    data class Image(val path: String, val alt: String?) : ReaderBlock
    data object Separator : ReaderBlock
}

sealed interface ReaderInline {
    data class Text(
        val value: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val strikethrough: Boolean = false,
        val code: Boolean = false,
        val superscript: Boolean = false,
        val subscript: Boolean = false,
        val link: String? = null,
    ) : ReaderInline

    data class Image(val path: String, val alt: String?) : ReaderInline
    data object Break : ReaderInline
}

/** A location in the book's content, independent of the viewport and typography. */
data class ReadingLocation(
    val chapter: Int,
    val block: Int = 0,
    val offset: Int = 0,
) : Comparable<ReadingLocation> {
    override fun compareTo(other: ReadingLocation): Int =
        compareValuesBy(this, other, ReadingLocation::chapter, ReadingLocation::block, ReadingLocation::offset)
}

enum class ReadingTheme { LIGHT, DARK, SEPIA, OLED }
enum class ReadingFont { SERIF, SANS_SERIF, MONOSPACE }
enum class ReadingMode { PAGED, SCROLL }

data class ReadingPreferences(
    val theme: ReadingTheme = ReadingTheme.LIGHT,
    val font: ReadingFont = ReadingFont.SERIF,
    val fontSize: Int = 18,
    val lineSpacing: Float = 1.5f,
    val margin: Int = 24,
    val mode: ReadingMode = ReadingMode.PAGED,
) {
    fun constrained() = copy(
        fontSize = fontSize.coerceIn(FONT_SIZES),
        lineSpacing = if (lineSpacing.isFinite()) lineSpacing.coerceIn(MIN_SPACING, MAX_SPACING) else 1.5f,
        margin = margin.coerceIn(MARGINS),
    )

    companion object {
        val FONT_SIZES = 12..32
        val MARGINS = 8..48
        const val MIN_SPACING = 1.15f
        const val MAX_SPACING = 2.0f
    }
}

data class OpenReaderBook(
    val book: ReaderBook,
    val location: ReadingLocation,
    val preferences: ReadingPreferences,
    val finished: Boolean,
    val customAppearance: Boolean = false,
)
