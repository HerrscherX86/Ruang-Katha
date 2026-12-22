package id.my.f1zz.ruangkatha.feature.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import id.my.f1zz.ruangkatha.core.domain.reader.INLINE_IMAGE_CHARACTER
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingLocation
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingRange
import kotlin.math.abs

private sealed interface ReaderGesture {
    data class Tap(val point: Offset) : ReaderGesture
    data class Swipe(val pointer: PointerInputChange) : ReaderGesture
    data object Cancel : ReaderGesture
}

/** Long-press selection takes precedence over page swipes only after the press is held. */
internal suspend fun PointerInputScope.detectReaderGestures(
    onTap: (Offset) -> Unit,
    onImageHold: (Offset) -> Boolean,
    onSelect: (Offset) -> Boolean,
    onExtend: (Offset) -> Unit,
    onTurn: ((Int) -> Unit)? = null,
    swipeThreshold: Float = 0f,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val gesture = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var result: ReaderGesture? = null
            while (result == null) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                result = when {
                    change == null || change.isConsumed || event.changes.count { it.pressed } > 1 ->
                        ReaderGesture.Cancel
                    change.changedToUp() -> {
                        change.consume()
                        ReaderGesture.Tap(change.position)
                    }
                    (change.position - down.position).getDistance() >= viewConfiguration.touchSlop -> {
                        val delta = change.position - down.position
                        if (onTurn != null && abs(delta.x) > abs(delta.y)) ReaderGesture.Swipe(change)
                        else ReaderGesture.Cancel
                    }
                    else -> null
                }
            }
            result
        }
        when (gesture) {
            null -> {
                val image = onImageHold(down.position)
                if (!image && !onSelect(down.position)) return@awaitEachGesture
                if (drag(down.id) { change ->
                        if (!image) onExtend(change.position)
                        change.consume()
                    }
                ) {
                    currentEvent.changes.filter { it.changedToUp() }.forEach { it.consume() }
                }
            }
            is ReaderGesture.Tap -> onTap(gesture.point)
            is ReaderGesture.Swipe -> {
                var distance = gesture.pointer.position.x - down.position.x
                gesture.pointer.consume()
                if (horizontalDrag(gesture.pointer.id) { change ->
                        distance = change.position.x - down.position.x
                        change.consume()
                    } && abs(distance) >= swipeThreshold
                ) {
                    onTurn?.invoke(if (distance < 0f) 1 else -1)
                }
            }
            ReaderGesture.Cancel -> Unit
        }
    }
}

internal fun ReaderPage.wordAt(chapter: Int, point: Offset, extend: Boolean = false): ReadingRange? {
    var y = point.y
    var nearest: Pair<Float, ReadingRange>? = null
    for (piece in pieces) {
        val visual = piece.visual as? ReaderVisual.Text
        if (visual != null) {
            val top = piece.gap.toFloat()
            val bottom = top + piece.height
            val distance = if (y < top) top - y else (y - bottom).coerceAtLeast(0f)
            if (y in top..<bottom || extend && (nearest == null || distance < nearest.first)) {
                val layout = visual.layout
                val textTop = layout.getLineTop(piece.firstLine)
                val textBottom = layout.getLineBottom(piece.lastLine)
                val localY = (y - top + piece.textTop).coerceIn(textTop, (textBottom - 0.01f).coerceAtLeast(textTop))
                val line = layout.getLineForVerticalPosition(localY).coerceIn(piece.firstLine, piece.lastLine)
                val left = layout.getLineLeft(line)
                val right = layout.getLineRight(line)
                val first = layout.getLineStart(line)
                val last = layout.getLineEnd(line, visibleEnd = true)
                if (last > first && (extend || point.x in left..right)) {
                    val x = point.x.coerceIn(left, right)
                    val offset = layout.getOffsetForPosition(Offset(x, localY)).coerceIn(first, last - 1)
                    val word = layout.getWordBoundary(offset)
                    if ((word.start until word.end).any {
                            val character = layout.layoutInput.text[it]
                            !character.isWhitespace() && character != INLINE_IMAGE_CHARACTER
                        }
                    ) {
                        val range = ReadingRange(
                            ReadingLocation(chapter, piece.block, word.start),
                            ReadingLocation(chapter, piece.block, word.end),
                        )
                        if (y in top..<bottom) return range
                        nearest = distance to range
                    }
                }
            }
        }
        y -= piece.gap + piece.height
    }
    return nearest?.second
}
