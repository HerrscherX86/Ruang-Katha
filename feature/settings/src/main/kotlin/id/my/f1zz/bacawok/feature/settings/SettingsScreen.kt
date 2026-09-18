package id.my.f1zz.bacawok.feature.settings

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
 * Placeholder for settings and data portability.
 *
 * Phase 6 fills this in: theme/reading defaults, TTS voice selection, storage management, and
 * manual export/import of library data to a local file (the deliberate stand-in for sync).
 */
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    GlassScaffold(title = "Settings", modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Settings are not implemented yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}
