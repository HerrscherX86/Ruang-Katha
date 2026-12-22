package id.my.f1zz.ruangkatha.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun Ribbon(modifier: Modifier = Modifier, description: String? = null, color: Color = MaterialTheme.colorScheme.primary) {
    val body = remember { PathParser().parsePathString("M4 1H16L20 5V23L12 17L4 23Z").toPath() }
    val fold = remember { PathParser().parsePathString("M16 1L20 5H16Z").toPath() }
    val label = if (description == null) Modifier else Modifier.semantics { contentDescription = description }
    Canvas(modifier.size(24.dp).then(label)) {
        scale(size.minDimension / 24f, pivot = Offset.Zero) {
            drawPath(body, color)
            drawPath(fold, Color.Black.copy(alpha = 0.35f))
        }
    }
}
