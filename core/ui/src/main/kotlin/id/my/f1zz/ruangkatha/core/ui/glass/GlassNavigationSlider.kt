package id.my.f1zz.ruangkatha.core.ui.glass

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.components.PrismalGlassSlider
import kotlin.math.roundToInt

/** A draft, discrete position. The caller decides when to commit navigation. */
@Composable
fun GlassNavigationSlider(
    position: Int,
    lastIndex: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (lastIndex <= 0) return
    val range = 0f..lastIndex.toFloat()
    val right = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    fun select(target: Int): Boolean {
        val next = target.coerceIn(0, lastIndex)
        if (next == position) return false
        onChange(next)
        return true
    }
    PrismalGlassSlider(
        value = { position.toFloat() },
        onValueChange = { select(it.roundToInt()) },
        valueRange = range,
        visibilityThreshold = 0.1f,
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier.heightIn(min = 48.dp)
            .onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (it.key) {
                    Key.DirectionLeft -> select(position - right)
                    Key.DirectionRight -> select(position + right)
                    Key.DirectionUp -> select(position + 1)
                    Key.DirectionDown -> select(position - 1)
                    Key.MoveHome -> select(0)
                    Key.MoveEnd -> select(lastIndex)
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            .focusable()
            .clearAndSetSemantics {
                contentDescription = "Position in chapter"
                stateDescription = "${position + 1} of ${lastIndex + 1}"
                progressBarRangeInfo = ProgressBarRangeInfo(position.toFloat(), range, lastIndex - 1)
                setProgress { select(it.roundToInt()) }
            },
    )
}
