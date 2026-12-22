package id.my.f1zz.ruangkatha.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import id.my.f1zz.ruangkatha.core.ui.AppGlyph
import id.my.f1zz.ruangkatha.core.ui.AppIcon
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import id.my.f1zz.ruangkatha.core.ui.glass.GlassAction
import id.my.f1zz.ruangkatha.core.ui.glass.GlassBusyIndicator
import id.my.f1zz.ruangkatha.core.ui.glass.GlassStylePicker
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.my.f1zz.ruangkatha.core.ui.glass.GlassScaffold
import id.my.f1zz.ruangkatha.core.ui.glass.GlassSurface
import id.my.f1zz.ruangkatha.core.ui.theme.readingControls

@Composable
fun SettingsRoute(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
    bookshelf: String,
    bookCount: Int,
    libraryPreferences: @Composable () -> Unit,
    onClose: () -> Unit,
) {
    val resolver = LocalContext.current.applicationContext.contentResolver
    val export = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) onIntent(SettingsIntent.Export { checkNotNull(resolver.openOutputStream(uri, "wt")) })
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onIntent(SettingsIntent.Import { checkNotNull(resolver.openInputStream(uri)) })
    }
    LaunchedEffect(Unit) { onIntent(SettingsIntent.Refresh) }
    SettingsScreen(
        state, onIntent, onClose, libraryPreferences = libraryPreferences, bookshelf = bookshelf, bookCount = bookCount,
        onExport = { export.launch("RuangKatha-${System.currentTimeMillis()}.ruangkatha") },
        onImport = { restore.launch(arrayOf("*/*")) },
    )
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
    onClose: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    libraryPreferences: @Composable () -> Unit = {},
    bookshelf: String = "",
    bookCount: Int = 0,
) {
    var section by rememberSaveable { mutableStateOf<Section?>(null) }
    val back = { if (section == null) onClose() else section = null }
    BackHandler(section != null, onBack = back)
    val context = LocalContext.current
    GlassScaffold(
        title = section?.label ?: "Settings",
        titleIcon = {
            IconButton(onClick = back) { AppIcon(AppGlyph.Back, description = "Back") }
        },
        actions = { TextButton(onClick = onClose) { Text("Done") } },
    ) {
        var preview by remember(state.defaults) { mutableStateOf(state.defaults) }
        Column(Modifier.align(Alignment.TopCenter).widthIn(max = 640.dp)) {
            if (state.busy) GlassBusyIndicator()
            LazyColumn(
                state = key(section) { rememberLazyListState() },
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (section) {
                    null -> {
                        val defaults = state.defaults
                        val usage = state.usage
                        item { GroupLabel("READING") }
                        item {
                            DirectoryRow(Section.READING,
                                "${defaults.font.display()} · ${defaults.fontSize} sp · ${defaults.theme.display()}",
                            ) { section = it }
                        }
                        item { DirectoryRow(Section.GLASS, state.glassStyle.display()) { section = it } }
                        item { GroupLabel("LIBRARY") }
                        item { DirectoryRow(Section.SHELF, bookshelf) { section = it } }
                        item {
                            DirectoryRow(Section.BACKUP, "Local file · $bookCount ${if (bookCount == 1) "book" else "books"}") {
                                section = it
                            }
                        }
                        item {
                            val sizes = if (usage == null) "Library and cache" else
                                "Library ${Formatter.formatFileSize(context, usage.libraryBytes)} · Cache ${Formatter.formatFileSize(context, usage.cacheBytes)}"
                            DirectoryRow(Section.STORAGE, sizes) { section = it }
                        }
                        item {
                            Text("Settings stay on this device. A book can have its own appearance.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Section.READING -> {
                        item {
                            Text(
                                "Books with custom appearance keep their font and theme. Choose Use library defaults in a book to follow these settings.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        readingControls(state.defaults, preview, { preview = it }) { onIntent(SettingsIntent.Change(it)) }
                    }
                    Section.GLASS -> item {
                        GlassStylePicker(state.glassStyle) { onIntent(SettingsIntent.ChooseGlass(it)) }
                    }
                    Section.SHELF -> item { libraryPreferences() }
                    Section.BACKUP -> item {
                        SettingsCard("Library backup") {
                            Text(
                                "Export books, progress, appearance and annotations to an unencrypted file. Keep it private.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Import .ruangkatha or older .bacawok files. Matching books keep the latest progress and existing notes.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassAction(onClick = onExport, enabled = !state.busy) { Text("Export backup") }
                                OutlinedButton(onClick = onImport, enabled = !state.busy) { Text("Import backup") }
                            }
                        }
                    }
                    Section.STORAGE -> item {
                        SettingsCard("Storage") {
                            state.usage?.let {
                                Text("Library · ${Formatter.formatFileSize(context, it.libraryBytes)}")
                                Text("Cache · ${Formatter.formatFileSize(context, it.cacheBytes)}")
                            }
                            Row {
                                TextButton(
                                    onClick = { onIntent(SettingsIntent.ClearCache) },
                                    enabled = !state.busy,
                                ) { Text("Clear cache") }
                                TextButton(onClick = { onIntent(SettingsIntent.Refresh) }) { Text("Refresh") }
                            }
                        }
                    }
                }
            }
        }
    }
    state.message?.let { message ->
        val dismiss = { onIntent(SettingsIntent.Dismiss) }
        AlertDialog(
            onDismissRequest = dismiss,
            text = { Text(message) },
            confirmButton = { TextButton(onClick = dismiss) { Text("OK") } },
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    GlassSurface(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

private enum class Section(val label: String) {
    READING("Reading defaults"), GLASS("Glass style"), SHELF("Bookshelf"),
    BACKUP("Backup & restore"), STORAGE("Storage"),
}

private fun Enum<*>.display() = if (name == "OLED") name else name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

@Composable
private fun GroupLabel(label: String) {
    Text(label, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun DirectoryRow(section: Section, value: String, open: (Section) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { open(section) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(section.label, style = MaterialTheme.typography.titleSmall)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppIcon(AppGlyph.Next)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
}
