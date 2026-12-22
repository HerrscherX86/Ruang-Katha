package id.my.f1zz.ruangkatha.feature.reader

import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import android.graphics.ImageDecoder
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.my.f1zz.ruangkatha.core.domain.reader.INLINE_IMAGE_CHARACTER
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderAnnotation
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBlock
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderChapter
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderInline
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingLocation
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingMode
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingRange
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal data class ViewportProgress(
    val page: Int = 0,
    val count: Int = 1,
    val atEnd: Boolean = false,
    val previous: ReadingLocation? = null,
    val next: ReadingLocation? = null,
    val pageStarts: List<ReadingLocation> = emptyList(),
    val anchor: ReadingLocation? = null,
)

@Composable
internal fun ReaderViewport(
    chapter: ReaderChapter,
    state: ReaderUiState,
    loadImages: suspend (Set<String>) -> Map<String, ByteArray>,
    onIntent: (ReaderIntent) -> Unit,
    onProgress: (ViewportProgress) -> Unit,
    modifier: Modifier = Modifier,
) {
    key(state.location.chapter) {
        val paths = remember(chapter) {
            buildSet {
                for (block in chapter.blocks) {
                    when (block) {
                        is ReaderBlock.Image -> add(block.path)
                        is ReaderBlock.Text -> block.runs.filterIsInstance<ReaderInline.Image>().forEach { add(it.path) }
                        ReaderBlock.Separator -> Unit
                    }
                }
            }
        }
        val images by produceState<Map<String, ImageBitmap>?>(if (paths.isEmpty()) emptyMap() else null, paths) {
            if (paths.isNotEmpty()) {
                val bytes = try {
                    loadImages(paths)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: IllegalArgumentException) {
                    emptyMap()
                } catch (_: IOException) {
                    emptyMap()
                }
                value = withContext(Dispatchers.Default) { decodeChapterImages(bytes) }
            }
        }
        val pictures = images
        if (pictures == null) {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            MeasuredViewport(
                chapter, state, pictures, onIntent, onProgress, modifier,
            )
        }
    }
}

@Composable
private fun MeasuredViewport(
    chapter: ReaderChapter,
    state: ReaderUiState,
    pictures: Map<String, ImageBitmap>,
    onIntent: (ReaderIntent) -> Unit,
    onProgress: (ViewportProgress) -> Unit,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val foreground = MaterialTheme.colorScheme.onBackground
    val linkColor = MaterialTheme.colorScheme.primary
    val chapterIndex = state.location.chapter
    val marks = remember(state.annotations, state.selection, chapterIndex, linkColor) {
        buildList {
            state.annotations.filterIsInstance<ReaderAnnotation.Highlight>()
                .filter { it.location.chapter == chapterIndex }
                .forEach { add(ReaderMark(it.range, it.color.swatch().copy(alpha = 0.30f), it)) }
            state.selection?.range?.let { add(ReaderMark(it, linkColor.copy(alpha = 0.28f))) }
        }
    }
    val maxLineWidth = 760.dp
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val margin = state.preferences.margin.dp.coerceAtMost(maxWidth / 4)
        val lineWidth = (maxWidth - margin * 2).coerceIn(1.dp, maxLineWidth)
        val verticalMargin = (state.preferences.margin.dp / 2).coerceAtMost(maxHeight / 4)
        val contentHeight = (maxHeight - verticalMargin * 2).coerceAtLeast(1.dp)
        val horizontalPadding = (maxWidth - lineWidth) / 2
        val width = with(density) { lineWidth.roundToPx() }.coerceAtLeast(1)
        val height = with(density) { contentHeight.roundToPx() }.coerceAtLeast(1)
        // A long chapter can contain thousands of text layouts. Never block the UI while
        // measuring, or publish a stale layout after a resize or preference change.
        val preferences = state.preferences
        val pagination by key(chapter, width, density, measurer, preferences, foreground, linkColor, pictures) {
            // Keep the last layout on screen while the bars change the available height.
            produceState<ChapterPagination?>(null, height) {
                value = withContext(Dispatchers.Default) {
                    paginateChapter(chapter, measurer, width, height, density, preferences, foreground, linkColor, pictures)
                }
            }
        }
        val layout = pagination
        if (layout == null) {
            CircularProgressIndicator()
            return@BoxWithConstraints
        }
        Box(
            Modifier
                .padding(vertical = verticalMargin)
                .clipToBounds()
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding)
            key(layout, state.navigation, state.preferences.mode) {
                when (state.preferences.mode) {
                    ReadingMode.PAGED -> PagedViewport(layout, height, state, pictures, marks, onIntent, onProgress, contentModifier)
                    ReadingMode.SCROLL -> ScrollingViewport(layout, state, pictures, marks, onIntent, onProgress, contentModifier)
                }
            }
        }
    }
}

@Composable
private fun PagedViewport(
    layout: ChapterPagination,
    viewportHeight: Int,
    state: ReaderUiState,
    pictures: Map<String, ImageBitmap>,
    marks: List<ReaderMark>,
    onIntent: (ReaderIntent) -> Unit,
    onProgress: (ViewportProgress) -> Unit,
    modifier: Modifier,
) {
    val location = state.location
    val index = layout.pageFor(location)
    val page = layout.pages[index]
    val count = layout.pages.size
    val scroll = key(index) { rememberScrollState() }
    val pageStarts = remember(layout, location.chapter) { layout.pages.map { it.locationAt(location.chapter, 0) } }
    // Oversized lines can still scroll inside the last paged viewport.
    val atEnd = index == count - 1 && !scroll.canScrollForward && !scroll.isScrollInProgress
    LaunchedEffect(layout, index, state.navigation, atEnd) {
        onProgress(
            ViewportProgress(
                pageStarts = pageStarts,
                page = index,
                count = count,
                atEnd = atEnd,
                previous = layout.pages.getOrNull(index - 1)?.locationAt(location.chapter, 0),
                next = layout.pages.getOrNull(index + 1)?.locationAt(location.chapter, 0),
            ),
        )
    }

    val turn: (Int) -> Unit = { direction ->
        val next = layout.pages.getOrNull(index + direction)
        if (next != null) onIntent(ReaderIntent.ReadAt(next.locationAt(location.chapter, 0)))
        else onIntent(ReaderIntent.MoveChapter(direction))
    }
    val currentTurn by rememberUpdatedState(turn)
    val currentAction by rememberUpdatedState(onIntent)
    val currentPage by rememberUpdatedState(page)
    val selection by rememberUpdatedState(state.selection)
    val currentMarks by rememberUpdatedState(marks)
    val density = LocalDensity.current
    val threshold = with(density) { 48.dp.toPx() }

    Box(
        modifier.pointerInput(scroll, threshold, location.chapter) {
            fun onPage(point: Offset) = point.copy(y = point.y + scroll.value)
            detectReaderGestures(
                onTap = { point ->
                    val target = onPage(point)
                    if (selection != null) {
                        currentPage.wordAt(location.chapter, target)?.let { currentAction(ReaderIntent.ExtendSelection(it)) }
                    } else {
                        val link = currentPage.linkAt(target.x, target.y)
                        val highlight = currentPage.highlightAt(location.chapter, target, currentMarks)
                        when {
                            link != null -> followPageLink(link, currentAction)
                            highlight != null -> currentAction(ReaderIntent.EditHighlight(highlight))
                            point.x < size.width * 0.21f -> currentTurn(-1)
                            point.x > size.width * 0.79f -> currentTurn(1)
                            else -> currentAction(ReaderIntent.ToggleControls)
                        }
                    }
                },
                onImageHold = { point ->
                    val path = currentPage.imageAt(onPage(point), size.width, pictures)
                    if (path != null) currentAction(ReaderIntent.ImageOptions(path))
                    path != null
                },
                onSelect = { point ->
                    val word = currentPage.wordAt(location.chapter, onPage(point))
                    if (word != null) currentAction(ReaderIntent.StartSelection(word))
                    word != null
                },
                onExtend = { point ->
                    currentPage.wordAt(location.chapter, onPage(point), extend = true)
                        ?.let { currentAction(ReaderIntent.ExtendSelection(it)) }
                },
                onTurn = { currentTurn(it) },
                swipeThreshold = threshold,
            )
        },
    ) {
        Column(
            // A single line can exceed a very short viewport on large accessibility font scales.
            Modifier.fillMaxSize().verticalScroll(
                scroll,
                enabled = page.pieces.sumOf { it.height + it.gap } > viewportHeight,
            ),
        ) {
            PageContents(page, location.chapter, pictures, marks, onIntent)
        }
    }
}

@Composable
private fun ScrollingViewport(
    layout: ChapterPagination,
    state: ReaderUiState,
    pictures: Map<String, ImageBitmap>,
    marks: List<ReaderMark>,
    onIntent: (ReaderIntent) -> Unit,
    onProgress: (ViewportProgress) -> Unit,
    modifier: Modifier,
) {
    val location = state.location
    val initialPage = remember { layout.pageFor(location) }
    val initialOffset = remember { layout.pages[initialPage].offsetFor(location) }
    // A saved list index can point at different text after rotation. Restore the content anchor.
    val list = remember { LazyListState(initialPage, initialOffset) }
    val latestIntent by rememberUpdatedState(onIntent)
    val selection by rememberUpdatedState(state.selection)
    val currentMarks by rememberUpdatedState(marks)
    val latestProgress by rememberUpdatedState(onProgress)
    val pageStarts = remember(layout, location.chapter) { layout.pages.map { it.locationAt(location.chapter, 0) } }
    LaunchedEffect(list, layout) {
        var wasScrolling = false
        snapshotFlow {
            ScrollViewport(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset, list.isScrollInProgress,
                list.layoutInfo.totalItemsCount > 0 && !list.isScrollInProgress && !list.canScrollForward,
            )
        }.collect { position ->
            val anchor = layout.pages[position.page].locationAt(location.chapter, position.offset)
            latestProgress(ViewportProgress(position.page, layout.pages.size, position.atEnd, pageStarts = pageStarts, anchor = anchor))
            if (wasScrolling && !position.scrolling) {
                val next = layout.pages[position.page].locationAt(location.chapter, position.offset)
                latestIntent(ReaderIntent.ReadAt(next))
            }
            wasScrolling = position.scrolling
        }
    }
    LazyColumn(
        state = list,
        modifier = modifier.pointerInput(list, layout, location.chapter) {
            fun wordAt(point: Offset, extend: Boolean): ReadingRange? {
                val items = list.layoutInfo.visibleItemsInfo
                val item = items.itemAt(point, extend) ?: return null
                return layout.pages[item.index].wordAt(
                    location.chapter, point.copy(y = point.y - item.offset), extend,
                )
            }
            detectReaderGestures(
                onTap = { point ->
                    if (selection != null) {
                        wordAt(point, extend = false)?.let { latestIntent(ReaderIntent.ExtendSelection(it)) }
                    } else {
                        val item = list.layoutInfo.visibleItemsInfo.itemAt(point)
                        val page = item?.let { layout.pages[it.index] }
                        val target = point.copy(y = point.y - (item?.offset ?: 0))
                        val link = page?.linkAt(target.x, target.y)
                        val highlight = page?.highlightAt(location.chapter, target, currentMarks)
                        when {
                            link != null -> followPageLink(link, latestIntent)
                            highlight != null -> latestIntent(ReaderIntent.EditHighlight(highlight))
                            else -> latestIntent(ReaderIntent.ToggleControls)
                        }
                    }
                },
                onImageHold = { point ->
                    val item = list.layoutInfo.visibleItemsInfo.itemAt(point)
                    val path = item?.let {
                        layout.pages[it.index].imageAt(point.copy(y = point.y - it.offset), size.width, pictures)
                    }
                    if (path != null) latestIntent(ReaderIntent.ImageOptions(path))
                    path != null
                },
                onSelect = { point ->
                    val word = wordAt(point, extend = false)
                    if (word != null) latestIntent(ReaderIntent.StartSelection(word))
                    word != null
                },
                onExtend = { point ->
                    wordAt(point, extend = true)?.let { latestIntent(ReaderIntent.ExtendSelection(it)) }
                },
            )
        },
    ) {
        items(layout.pages.size) { index ->
            Column(Modifier.fillMaxWidth()) {
                PageContents(layout.pages[index], location.chapter, pictures, marks, onIntent)
            }
        }
    }
}

private fun List<LazyListItemInfo>.itemAt(
    point: Offset,
    extend: Boolean = false,
): LazyListItemInfo? {
    val hit = firstOrNull { point.y >= it.offset && point.y < it.offset + it.size }
    if (hit != null || !extend) return hit
    return if (point.y < (firstOrNull()?.offset ?: 0)) firstOrNull() else lastOrNull()
}

private data class ScrollViewport(val page: Int, val offset: Int, val scrolling: Boolean, val atEnd: Boolean)

private fun followPageLink(link: String, onIntent: (ReaderIntent) -> Unit) {
    onIntent(ReaderIntent.Follow(link.substringBefore('#'), link.substringAfter('#', "").ifEmpty { null }))
}

private data class ReaderMark(
    val range: ReadingRange,
    val color: Color,
    val annotation: ReaderAnnotation.Highlight? = null,
)

private fun ReaderPage.highlightAt(
    chapter: Int,
    point: Offset,
    marks: List<ReaderMark>,
): ReaderAnnotation.Highlight? {
    if (marks.isEmpty()) return null
    val word = wordAt(chapter, point) ?: return null
    return marks.lastOrNull { it.annotation != null && it.range.start < word.end && word.start < it.range.end }
        ?.annotation
}

@Composable
private fun PageContents(
    page: ReaderPage,
    chapter: Int,
    images: Map<String, ImageBitmap>,
    marks: List<ReaderMark>,
    onIntent: (ReaderIntent) -> Unit,
) {
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    for (piece in page.pieces) {
        val gap = with(density) { piece.gap.toDp() }
        val height = with(density) { piece.height.toDp() }
        Box(Modifier.fillMaxWidth().padding(top = gap).height(height)) {
            when (val visual = piece.visual) {
                is ReaderVisual.Text -> {
                    val painted = visual.layout
                    val start = painted.getLineStart(piece.firstLine)
                    val end = painted.getLineEnd(piece.lastLine)
                    val spoken = remember(visual, start, end) {
                        val content = painted.layoutInput.text.text
                        var imageIndex = content.take(start).count { it == INLINE_IMAGE_CHARACTER }
                        buildString {
                            for (index in start until end) {
                                if (content[index] == INLINE_IMAGE_CHARACTER) {
                                    append(visual.images.getOrNull(imageIndex++)?.alt ?: "Image")
                                } else append(content[index])
                            }
                        }
                    }
                    val highlights = remember(visual, piece.block, marks, start, end) {
                        marks.mapNotNull { mark ->
                            if (piece.block !in mark.range.start.block..mark.range.end.block) return@mapNotNull null
                            val from = if (piece.block == mark.range.start.block) maxOf(start, mark.range.start.offset) else start
                            val to = if (piece.block == mark.range.end.block) minOf(end, mark.range.end.offset) else end
                            if (from < to) painted.getPathForRange(from, to) to mark.color else null
                        }
                    }
                    Canvas(
                        Modifier.fillMaxSize().semantics {
                            text = AnnotatedString(spoken)
                            if (visual.images.isNotEmpty()) {
                                customActions = visual.images.mapIndexedNotNull { index, image ->
                                    val rect = painted.placeholderRects[index] ?: return@mapIndexedNotNull null
                                    if (image.path !in images || rect.bottom <= piece.textTop ||
                                        rect.top >= piece.textTop + piece.height
                                    ) return@mapIndexedNotNull null
                                    CustomAccessibilityAction("Save image ${index + 1} ${image.alt.orEmpty()}".trim()) {
                                        onIntent(ReaderIntent.ImageOptions(image.path))
                                        true
                                    }
                                }
                            }
                            if (visual.isHeading) heading()
                            if (start < end && spoken.isNotBlank()) {
                                onLongClick(label = "Select passage") {
                                    onIntent(
                                        ReaderIntent.StartSelection(
                                            ReadingRange(
                                                ReadingLocation(chapter, piece.block, start),
                                                ReadingLocation(chapter, piece.block, end),
                                            ),
                                        ),
                                    )
                                    true
                                }
                            }
                        },
                    ) {
                        clipRect {
                            translate(top = -piece.textTop.toFloat()) {
                                highlights.forEach { (path, color) -> drawPath(path, color) }
                            }
                            drawText(painted, topLeft = Offset(0f, -piece.textTop.toFloat()))
                            visual.layout.placeholderRects.forEachIndexed { index, rect ->
                                if (rect != null) {
                                    val image = images[visual.images[index].path]
                                    val translated = rect.translate(0f, -piece.textTop.toFloat())
                                    if (translated.bottom > 0 && translated.top < size.height) {
                                        if (image != null) {
                                            val scale = minOf(translated.width / image.width, translated.height / image.height)
                                            val imageWidth = (image.width * scale).roundToInt().coerceAtLeast(1)
                                            val imageHeight = (image.height * scale).roundToInt().coerceAtLeast(1)
                                            drawImage(
                                                image,
                                                dstOffset = IntOffset(
                                                    (translated.center.x - imageWidth / 2f).roundToInt(),
                                                    (translated.center.y - imageHeight / 2f).roundToInt(),
                                                ),
                                                dstSize = IntSize(imageWidth, imageHeight),
                                            )
                                        } else {
                                            drawRect(colors.surfaceVariant, translated.topLeft, translated.size)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                is ReaderVisual.Picture -> {
                    val bitmap = images[visual.path]
                    if (bitmap != null) {
                        Image(
                            bitmap, visual.alt?.takeIf(String::isNotBlank) ?: "Book illustration",
                            Modifier.fillMaxSize().semantics {
                                onLongClick(label = "Save image") {
                                    onIntent(ReaderIntent.ImageOptions(visual.path))
                                    true
                                }
                            },
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Text(visual.alt?.takeIf(String::isNotBlank) ?: "Image unavailable", Modifier.align(Alignment.Center))
                    }
                }
                ReaderVisual.Separator -> Canvas(Modifier.fillMaxSize()) {
                    drawLine(
                        colors.outlineVariant,
                        Offset(size.width * 0.3f, center.y),
                        Offset(size.width * 0.7f, center.y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }
        }
    }
}

private suspend fun decodeChapterImages(resources: Map<String, ByteArray>): Map<String, ImageBitmap> {
    if (resources.isEmpty()) return emptyMap()
    val maxSide = sqrt(12_000_000.0 / resources.size).toInt().coerceIn(1, 1024)
    return buildMap {
        for ((path, bytes) in resources) {
            currentCoroutineContext().ensureActive()
            try {
                val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val side = maxOf(info.size.width, info.size.height)
                    decoder.setTargetSampleSize(((side.toLong() + maxSide - 1) / maxSide).toInt().coerceAtLeast(1))
                }
                put(path, bitmap.asImageBitmap())
            } catch (_: IllegalArgumentException) {
                // Invalid dimensions in a damaged illustration.
            } catch (_: IOException) {
                // Keep the alt text when the raster image cannot be decoded.
            }
        }
    }
}
