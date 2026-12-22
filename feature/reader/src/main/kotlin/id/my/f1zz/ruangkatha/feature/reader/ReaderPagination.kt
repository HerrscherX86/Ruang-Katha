package id.my.f1zz.ruangkatha.feature.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingFont
import id.my.f1zz.ruangkatha.core.ui.theme.family
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import id.my.f1zz.ruangkatha.core.domain.reader.INLINE_IMAGE_CHARACTER
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBlock
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderChapter
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderInline
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingLocation
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingPreferences
import id.my.f1zz.ruangkatha.core.ui.theme.bodyStyle
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal sealed interface ReaderVisual {
    data class Text(
        val layout: TextLayoutResult,
        val images: List<ReaderInline.Image>,
        val isHeading: Boolean,
    ) : ReaderVisual
    data class Picture(val path: String, val alt: String?) : ReaderVisual
    data object Separator : ReaderVisual
}

internal data class ReaderPiece(
    val block: Int,
    val visual: ReaderVisual,
    val height: Int,
    val gap: Int = 0,
    val firstLine: Int = 0,
    val lastLine: Int = 0,
) {
    val textTop: Int
        get() = (visual as? ReaderVisual.Text)?.let { floor(it.layout.getLineTop(firstLine)).toInt() } ?: 0

    fun offsetAt(y: Int): Int {
        val text = visual as? ReaderVisual.Text ?: return 0
        val line = text.layout.getLineForVerticalPosition(textTop + (y - gap).coerceAtLeast(0).toFloat())
            .coerceIn(firstLine, lastLine)
        return text.layout.getLineStart(line)
    }

    fun yFor(offset: Int): Int {
        val text = visual as? ReaderVisual.Text ?: return gap
        val line = text.layout.getLineForOffset(offset.coerceIn(0, text.layout.layoutInput.text.length))
            .coerceIn(firstLine, lastLine)
        return gap + floor(text.layout.getLineTop(line)).toInt() - textTop
    }

    fun linkAt(x: Float, y: Float): String? {
        val text = visual as? ReaderVisual.Text ?: return null
        if (y < gap) return null
        val point = Offset(x, y - gap + textTop)
        val layout = text.layout
        val line = layout.getLineForVerticalPosition(point.y)
        if (line !in firstLine..lastLine ||
            x < layout.getLineLeft(line) || x >= layout.getLineRight(line) ||
            point.y >= layout.getLineBottom(line)
        ) return null
        val content = layout.layoutInput.text
        val offset = layout.getOffsetForPosition(point)
        if (offset >= content.length) return null
        return content.getStringAnnotations(READER_LINK, offset, offset + 1).firstOrNull()?.item
    }
}

internal data class ReaderPage(val pieces: List<ReaderPiece>) {
    fun offsetFor(location: ReadingLocation): Int {
        var top = 0
        for (piece in pieces) {
            if (piece.block == location.block) return top + piece.yFor(location.offset)
            if (piece.block > location.block) break
            top += piece.gap + piece.height
        }
        return 0
    }

    fun locationAt(chapter: Int, y: Int): ReadingLocation {
        var remaining = y
        for (piece in pieces) {
            val height = piece.gap + piece.height
            if (remaining < height) return ReadingLocation(chapter, piece.block, piece.offsetAt(remaining))
            remaining -= height
        }
        val last = pieces.lastOrNull() ?: return ReadingLocation(chapter)
        return ReadingLocation(chapter, last.block, last.offsetAt(last.gap + last.height - 1))
    }

    fun linkAt(x: Float, y: Float): String? {
        var remaining = y
        for (piece in pieces) {
            val height = piece.gap + piece.height
            if (remaining < height) return piece.linkAt(x, remaining)
            remaining -= height
        }
        return null
    }
}

internal class ChapterPagination(val pages: List<ReaderPage>) {
    fun pageFor(location: ReadingLocation): Int {
        var low = 0
        var high = pages.lastIndex
        while (low < high) {
            val middle = (low + high + 1) / 2
            val start = pages[middle].locationAt(location.chapter, 0)
            if (start.block < location.block || (start.block == location.block && start.offset <= location.offset)) {
                low = middle
            } else {
                high = middle - 1
            }
        }
        return low
    }
}

internal suspend fun paginateChapter(
    chapter: ReaderChapter,
    measurer: TextMeasurer,
    width: Int,
    height: Int,
    density: Density,
    preferences: ReadingPreferences,
    foreground: Color,
    linkColor: Color,
    images: Map<String, ImageBitmap>,
): ChapterPagination {
    val gap = with(density) { (preferences.fontSize * 0.55f).sp.roundToPx() }
    val bodyFont = preferences.bodyStyle().fontFamily
    val pages = mutableListOf<ReaderPage>()
    var pieces = mutableListOf<ReaderPiece>()
    var used = 0

    fun nextPage() {
        if (pieces.isEmpty()) return
        pages += ReaderPage(pieces)
        pieces = mutableListOf()
        used = 0
    }

    fun append(piece: ReaderPiece) {
        pieces += piece
        used += piece.height + piece.gap
    }

    fun appendPicture(blockIndex: Int, path: String, alt: String?) {
        val image = images[path]
        val pictureHeight = if (image == null) {
            with(density) { (preferences.fontSize * 2).sp.roundToPx() }.coerceAtMost(height)
        } else {
            ceil(width.toDouble() * image.height / image.width).toInt().coerceIn(1, height)
        }
        if (used + gap + pictureHeight > height) nextPage()
        append(ReaderPiece(blockIndex, ReaderVisual.Picture(path, alt), pictureHeight, if (used > 0) gap else 0))
    }

    chapter.blocks.forEachIndexed { blockIndex, block ->
        currentCoroutineContext().ensureActive()
        when (block) {
            is ReaderBlock.Image -> appendPicture(blockIndex, block.path, block.alt)
            ReaderBlock.Separator -> {
                val ruleHeight = (gap * 2).coerceIn(1, height)
                if (used + ruleHeight > height) nextPage()
                append(ReaderPiece(blockIndex, ReaderVisual.Separator, ruleHeight))
            }
            is ReaderBlock.Text -> {
                val onlyImage = block.runs.singleOrNull() as? ReaderInline.Image
                if (onlyImage != null) {
                    appendPicture(blockIndex, onlyImage.path, onlyImage.alt)
                    return@forEachIndexed
                }

                val placeholders = mutableListOf<AnnotatedString.Range<Placeholder>>()
                val inlineImages = mutableListOf<ReaderInline.Image>()
                val text = buildAnnotatedString {
                    for (run in block.runs) {
                        when (run) {
                            ReaderInline.Break -> append('\n')
                            is ReaderInline.Text -> {
                                val link = run.link
                                if (link != null) pushStringAnnotation(READER_LINK, link)
                                pushStyle(run.spanStyle(linkColor))
                                append(run.value)
                                pop()
                                if (link != null) pop()
                            }
                            is ReaderInline.Image -> {
                                val image = images[run.path]
                                val ratio = if (image != null) image.width.toFloat() / image.height else 1f
                                val imageHeight = (preferences.fontSize * 1.5f).sp
                                val maxWidth = with(density) { (width / 2f).toSp() }
                                val imageWidth = (imageHeight.value * ratio).coerceIn(1f, maxWidth.value.coerceAtLeast(1f)).sp
                                placeholders += AnnotatedString.Range(
                                    Placeholder(imageWidth, imageHeight, PlaceholderVerticalAlign.TextCenter),
                                    length,
                                    length + 1,
                                )
                                inlineImages += run
                                append(INLINE_IMAGE_CHARACTER)
                            }
                        }
                    }
                }
                if (text.isEmpty()) return@forEachIndexed
                val fontSize = if (block.kind == ReaderBlock.Text.Kind.HEADING) {
                    preferences.fontSize + (10 - block.headingLevel * 2).coerceAtLeast(2)
                } else preferences.fontSize
                val layout = measurer.measure(
                    text = text,
                    placeholders = placeholders,
                    constraints = Constraints(maxWidth = width),
                    style = preferences.bodyStyle(fontSize).copy(
                        color = foreground,
                        fontFamily = if (block.kind == ReaderBlock.Text.Kind.PREFORMATTED) ReadingFont.MONOSPACE.family else bodyFont,
                        fontWeight = if (block.kind == ReaderBlock.Text.Kind.HEADING) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (block.kind == ReaderBlock.Text.Kind.QUOTE) FontStyle.Italic else FontStyle.Normal,
                        textDirection = TextDirection.Content,
                    ),
                )
                val visual = ReaderVisual.Text(layout, inlineImages, block.kind == ReaderBlock.Text.Kind.HEADING)
                // Keep a complete heading and up to two opening lines together when they fit.
                val previous = pieces.lastOrNull()
                if (visual.isHeading) {
                    if (used + gap * 2 + layout.size.height > height) nextPage()
                } else if (previous != null && (previous.visual as? ReaderVisual.Text)?.isHeading == true &&
                    previous.firstLine == 0 && pieces.size > 1
                ) {
                    val opening = ceil(layout.getLineBottom(minOf(1, layout.lineCount - 1))).toInt()
                    val room = height - previous.height - gap
                    val keep = if (opening <= room) opening else ceil(layout.getLineBottom(0)).toInt()
                    if (keep <= room && used + gap + keep > height) {
                        pieces.removeAt(pieces.lastIndex)
                        nextPage()
                        append(previous.copy(gap = 0))
                    }
                }
                var first = 0
                while (first < layout.lineCount) {
                    val top = floor(layout.getLineTop(first)).toInt()
                    val spacing = when {
                        first != 0 || used == 0 -> 0
                        visual.isHeading -> gap * 2
                        else -> gap
                    }
                    var last = first
                    val firstHeight = ceil(layout.getLineBottom(first)).toInt() - top
                    if (used > 0 && used + spacing + firstHeight > height) {
                        nextPage()
                        continue
                    }
                    while (last + 1 < layout.lineCount &&
                        used + spacing + ceil(layout.getLineBottom(last + 1)).toInt() - top <= height
                    ) {
                        last++
                    }
                    val textHeight = (ceil(layout.getLineBottom(last)).toInt() - top).coerceAtLeast(1)
                    append(ReaderPiece(blockIndex, visual, textHeight, spacing, first, last))
                    first = last + 1
                    if (first < layout.lineCount) nextPage()
                }
            }
        }
    }

    nextPage()
    return ChapterPagination(pages.ifEmpty { listOf(ReaderPage(emptyList())) })
}

private fun ReaderInline.Text.spanStyle(linkColor: Color): SpanStyle {
    val decorations = buildList {
        if (underline || link != null) add(TextDecoration.Underline)
        if (strikethrough) add(TextDecoration.LineThrough)
    }
    return SpanStyle(
        color = if (link != null) linkColor else Color.Unspecified,
        fontWeight = if (bold) FontWeight.Bold else null,
        fontStyle = if (italic) FontStyle.Italic else null,
        fontFamily = if (code) ReadingFont.MONOSPACE.family else null,
        textDecoration = if (decorations.isEmpty()) null else TextDecoration.combine(decorations),
        baselineShift = when {
            superscript -> BaselineShift.Superscript
            subscript -> BaselineShift.Subscript
            else -> null
        },
    )
}

private const val READER_LINK = "epub-link"

/** Coordinates are relative to this page, including any leading gap before a piece. */
internal fun ReaderPage.imageAt(point: Offset, width: Int, images: Map<String, ImageBitmap>): String? {
    var y = point.y
    for (piece in pieces) {
        y -= piece.gap
        if (y < 0f) return null
        if (y < piece.height) {
            return when (val visual = piece.visual) {
                is ReaderVisual.Picture -> {
                    val bitmap = images[visual.path] ?: return null
                    // ContentScale.Fit centers a tall picture with blank space at the sides.
                    val scale = minOf(width.toFloat() / bitmap.width, piece.height.toFloat() / bitmap.height)
                    val left = (width - bitmap.width * scale) / 2
                    val top = (piece.height - bitmap.height * scale) / 2
                    visual.path.takeIf { point.x in left..(width - left) && y in top..(piece.height - top) }
                }
                is ReaderVisual.Text -> {
                    val local = Offset(point.x, y + piece.textTop)
                    val index = visual.layout.placeholderRects.indexOfFirst { it?.contains(local) == true }
                    visual.images.getOrNull(index)?.path?.takeIf { it in images }
                }
                ReaderVisual.Separator -> null
            }
        }
        y -= piece.height
    }
    return null
}
