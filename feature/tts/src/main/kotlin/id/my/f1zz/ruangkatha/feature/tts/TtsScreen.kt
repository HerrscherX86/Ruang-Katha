package id.my.f1zz.ruangkatha.feature.tts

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
import id.my.f1zz.ruangkatha.core.ui.glass.GlassScaffold

/**
 * Placeholder for text-to-speech.
 *
 * Phase 5 fills this in: chapter playback ordered by paragraph/sentence boundaries, playback
 * controls, spoken-sentence highlighting kept in sync with paginated content, and a foreground
 * service so playback survives the app being backgrounded. There is intentionally no
 * `:feature:sync` counterpart — sync is out of scope for v1.
 */
@Composable
fun TtsScreen(modifier: Modifier = Modifier) {
    GlassScaffold(title = "Read aloud", modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Text-to-speech is not implemented yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}
