package id.my.f1zz.bacawok.core.ui.glass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.PrismalBackdrop

/**
 * Frosted top app bar.
 *
 * The glass panel covers the status-bar inset so the bar reads as a floating sheet pinned to
 * the top edge, while its content stays clear of the inset.
 *
 * @param title Bar title; single-line with ellipsis.
 * @param modifier Applied to the glass panel.
 * @param backdrop Sampled backdrop; defaults to the enclosing [GlassBackground].
 * @param navigationIcon Leading slot (back / menu), optional.
 * @param actions Trailing slot for bar actions.
 */
@Composable
fun GlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    backdrop: PrismalBackdrop = LocalGlassBackdrop.current,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    GlassSurface(
        backdrop = backdrop,
        shape = GlassDefaults.BarShape,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            navigationIcon?.invoke()
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            actions()
        }
    }
}
