package id.my.f1zz.ruangkatha.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Line icons on a shared 24-unit grid. */
enum class AppGlyph(internal val path: String) {
    Settings("M3 7H7 M11 7H21 M3 17H13 M17 17H21 M7 5H11V9H7Z M13 15H17V19H13Z"),
    Add("M5 12H19 M12 5V19"),
    Search("M17 10A7 7 0 1 1 3 10A7 7 0 1 1 17 10 M15 15L21 21"),
    Close("M6 6L18 18 M18 6L6 18"),
    Sort("M3 6H14 M3 12H11 M3 18H8 M18 5V19 M14 15L18 19L22 15"),
    Grid("M4 4H10V10H4Z M14 4H20V10H14Z M4 14H10V20H4Z M14 14H20V20H14Z"),
    List("M3 5H6V8H3Z M10 6.5H21 M3 16H6V19H3Z M10 17.5H21"),
    More("M5 12H6 M11.5 12H12.5 M18 12H19"),
    Check("M4 12L9 17L20 6"),
    Return("M9 4L3 10L9 16 M3 10H15Q21 10 21 16V20"),
    Back("M20 12H4 M11 5L4 12L11 19"),
    Previous("M15 5L8 12L15 19"),
    Next("M9 5L16 12L9 19"),
    Bookmark("M5 21V5Q5 3 7 3H17Q19 3 19 5V21L12 16Z"),
    Contents("M4 5H5 M4 12H5 M4 19H5 M10 5H21 M10 12H21 M10 19H21"),
    Notes("M20 13V19Q20 21 18 21H5Q3 21 3 19V6Q3 4 5 4H11 M9 15L10 11L19 2L22 5L13 14Z"),
    Expand("M4 9V4H9 M15 4H20V9 M4 15V20H9 M15 20H20V15"),
    Collapse("M4 9H9V4 M15 4V9H20 M4 15H9V20 M15 20V15H20"),
    Book("M12 6Q7 3 2 5V19Q7 17 12 20Q17 17 22 19V5Q17 3 12 6V20"),
}

@Composable
fun AppIcon(glyph: AppGlyph, modifier: Modifier = Modifier, description: String? = null) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    val tint = LocalContentColor.current
    val semantics = if (description == null) Modifier else Modifier.semantics { contentDescription = description }
    Canvas(modifier.size(22.dp).then(semantics)) {
        scale(size.minDimension / 24f, pivot = Offset.Zero) {
            drawPath(path, tint, style = Stroke(width = 1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
