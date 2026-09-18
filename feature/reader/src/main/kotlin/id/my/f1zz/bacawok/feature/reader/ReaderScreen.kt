package id.my.f1zz.bacawok.feature.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.my.f1zz.bacawok.core.ui.glass.GlassScaffold

/**
 * Placeholder for the core reader.
 *
 * Phase 3 fills this in: custom Compose pagination over the parsed spine, TOC navigation, the
 * four reading themes, reading-position restore and the floating glass control overlay. It is
 * scaffolded now so `:feature:reader` compiles and its Compose setup is exercised.
 */
@Composable
fun ReaderScreen(modifier: Modifier = Modifier) {
    GlassScaffold(title = "Reader", modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "The reading surface is not implemented yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}
