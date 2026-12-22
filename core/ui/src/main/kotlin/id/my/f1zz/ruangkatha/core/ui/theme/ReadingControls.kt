package id.my.f1zz.ruangkatha.core.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingFont
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingMode
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingPreferences
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingTheme
import id.my.f1zz.ruangkatha.core.ui.AppGlyph
import id.my.f1zz.ruangkatha.core.ui.AppIcon
import id.my.f1zz.ruangkatha.core.ui.glass.GlassChoice
import id.my.f1zz.ruangkatha.core.ui.glass.GlassValueSlider
import kotlin.math.roundToInt

fun ReadingPreferences.bodyStyle(size: Int = fontSize) = TextStyle(
    fontFamily = font.family,
    fontSize = size.sp,
    lineHeight = (lineSpacing * size).sp,
)

fun LazyListScope.readingControls(
    preferences: ReadingPreferences,
    preview: ReadingPreferences,
    onPreview: (ReadingPreferences) -> Unit,
    onChange: (ReadingPreferences) -> Unit,
) {
    stickyHeader {
        Text(
            "The last ferry crossed the bay. A small light shone on the far shore.",
            Modifier.fillMaxWidth().height(84.dp).background(preview.theme.pageColor())
                .padding(horizontal = preview.margin.dp, vertical = 6.dp),
            style = preview.bodyStyle(),
            color = preview.theme.inkColor(),
            maxLines = 3,
        )
    }
    item {
        Text("Reading mode", Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge)
        GlassChoice(
            labels = ReadingMode.entries.map {
                when (it) {
                    ReadingMode.PAGED -> "Pages"
                    ReadingMode.SCROLL -> "Continuous scroll"
                }
            },
            selectedIndex = preferences.mode.ordinal,
            onSelected = { onChange(preferences.copy(mode = ReadingMode.entries[it])) },
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    item {
        ThemeOptions(preferences.theme) { onChange(preferences.copy(theme = it)) }
    }
    item {
        PreferenceOptions("Font", ReadingFont.entries, preferences.font, {
            when (it) {
                ReadingFont.SERIF -> "Serif"
                ReadingFont.SANS_SERIF -> "Sans serif"
                ReadingFont.MONOSPACE -> "Monospace"
            }
        }) { onChange(preferences.copy(font = it)) }
    }
    item {
        PreferenceSlider(
            "Font size", preferences.fontSize.toFloat(), 12f..32f, 19,
            label = { "${it.roundToInt()} sp" },
            onPreview = { onPreview(preferences.copy(fontSize = it.roundToInt())) },
            onChange = { onChange(preferences.copy(fontSize = it.roundToInt())) },
        )
    }
    item {
        PreferenceSlider(
            "Line spacing", preferences.lineSpacing,
            ReadingPreferences.MIN_SPACING..ReadingPreferences.MAX_SPACING, 16,
            label = { "${(it * 100).roundToInt()}%" },
            onPreview = { onPreview(preferences.copy(lineSpacing = it)) },
            onChange = { onChange(preferences.copy(lineSpacing = it)) },
        )
    }
    item {
        PreferenceSlider(
            "Margins", preferences.margin.toFloat(), 8f..48f, 19,
            label = { "${it.roundToInt()} dp" },
            onPreview = { onPreview(preferences.copy(margin = it.roundToInt())) },
            onChange = { onChange(preferences.copy(margin = it.roundToInt())) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreferenceOptions(
    title: String,
    values: List<ReadingFont>,
    current: ReadingFont,
    label: (ReadingFont) -> String,
    onSelect: (ReadingFont) -> Unit,
) {
    Column {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (value in values) {
                FilterChip(
                    selected = current == value,
                    label = {
                        Text(label(value), fontFamily = value.family)
                    },
                    onClick = { onSelect(value) },
                )
            }
        }
    }
}

@Composable
private fun ThemeOptions(current: ReadingTheme, onSelect: (ReadingTheme) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Text("Theme", Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge)
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (theme in ReadingTheme.entries) {
            val selected = theme == current
            val label = when (theme) {
                ReadingTheme.LIGHT -> "Light"
                ReadingTheme.DARK -> "Dark"
                ReadingTheme.SEPIA -> "Sepia"
                ReadingTheme.OLED -> "OLED"
            }
            Column(
                Modifier.weight(1f).clip(shape).background(theme.pageColor())
                    .border(
                        if (selected) 3.dp else 1.dp,
                        if (selected) colors.primary else colors.onSurface.copy(alpha = 0.22f),
                        shape,
                    )
                    .selectable(selected, role = Role.RadioButton) { onSelect(theme) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (selected) {
                    CompositionLocalProvider(
                        LocalContentColor provides theme.inkColor(),
                    ) { AppIcon(AppGlyph.Check, modifier = Modifier.size(27.dp)) }
                } else {
                    Text(
                        "Aa", Modifier.clearAndSetSemantics {}, color = theme.inkColor(),
                        fontFamily = FontFamily.Serif, style = MaterialTheme.typography.titleLarge,
                    )
                }
                Text(label, color = theme.inkColor(), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun PreferenceSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    label: (Float) -> String,
    onPreview: (Float) -> Unit,
    onChange: (Float) -> Unit,
) {
    var selection by remember(value) { mutableFloatStateOf(value) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Text(label(selection), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
    GlassValueSlider(
        title = title,
        valueLabel = label(selection),
        value = selection,
        range = range,
        steps = steps,
        onPreview = {
            selection = it
            onPreview(it)
        },
        onFinished = { if (selection != value) onChange(selection) },
    )
}
