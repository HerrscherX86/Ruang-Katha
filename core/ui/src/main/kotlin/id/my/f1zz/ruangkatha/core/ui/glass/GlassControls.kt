package id.my.f1zz.ruangkatha.core.ui.glass

import id.my.f1zz.ruangkatha.core.domain.settings.GlassStyle
import com.styropyr0.prismal.specular.PrismalSpecular
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.styropyr0.prismal.components.PrismalGlassToggle
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.components.PrismalGlassButton
import com.styropyr0.prismal.components.PrismalGlassProgressBar

@Composable
fun GlassAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val bounds = modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
    val padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    // Prismal 1.0.3 still installs clickable when isInteractive is false.
    if (!enabled) {
        Button({}, bounds, enabled = false, contentPadding = padding, content = content)
        return
    }
    val colors = MaterialTheme.colorScheme
    val tokens = LocalGlassTokens.current
    var lastTap by remember { mutableLongStateOf(-300L) }
    PrismalGlassButton(
        onClick = {
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastTap >= 300L) {
                lastTap = now
                onClick()
            }
        },
        backdrop = LocalGlassBackdrop.current,
        modifier = bounds,
        isInteractive = tokens.style != GlassStyle.MINIMAL,
        height = null,
        shape = { CircleShape },
        adaptiveLuminance = false,
        surfaceColor = colors.primary.copy(alpha = 0.94f),
        blurRadius = tokens.blurRadius * 0.45f,
        refractionHeight = tokens.refractionHeight * 0.5f,
        refractionAmount = tokens.refractionAmount * 0.45f,
        chromaticAberration = tokens.dispersion,
        specular = when (tokens.style) {
            GlassStyle.MINIMAL -> null
            GlassStyle.FROSTED -> { { PrismalSpecular.Plain } }
            GlassStyle.LIQUID -> { { PrismalSpecular.Default } }
            GlassStyle.CRYSTAL -> { { PrismalSpecular.Ambient } }
        },
        pressLift = tokens.pressLift,
        contentPadding = padding,
        horizontalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.onPrimary) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

@Composable
fun GlassProgress(fraction: Float, modifier: Modifier = Modifier) {
    val progress = fraction.coerceIn(0f, 1f)
    PrismalGlassProgressBar(
        progress = { progress },
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier.fillMaxWidth().height(10.dp).progressSemantics(progress),
        indeterminate = false,
        trackTint = MaterialTheme.colorScheme.primary,
    )
}

@Composable
fun GlassBusyIndicator(modifier: Modifier = Modifier) {
    PrismalGlassProgressBar(
        progress = { 0f },
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier.fillMaxWidth().height(8.dp).progressSemantics(),
        indeterminate = true,
        trackTint = MaterialTheme.colorScheme.primary,
    )
}

// Smaller lenses need much less displacement than a sheet.
@Composable
private fun AccentLens(modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val base = LocalGlassTokens.current
    val tokens = base.copy(
        tint = accent, tintAlpha = 0.94f, blurRadius = base.blurRadius * 0.3f,
        refractionHeight = base.refractionHeight * 0.25f, refractionAmount = base.refractionAmount * 0.15f,
    )
    CompositionLocalProvider(LocalGlassTokens provides tokens) {
        GlassSurface(modifier, shape = RoundedCornerShape(16.dp)) {}
    }
}

/** Keep choices visible, including when the longer label wraps. */
@Composable
fun GlassChoice(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup()
            .background(colors.primary.copy(alpha = 0.09f), RoundedCornerShape(20.dp)).padding(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).fillMaxHeight().clip(shape)
                    .selectable(selected, role = Role.RadioButton) { if (!selected) onSelected(index) },
                contentAlignment = Alignment.Center,
            ) {
                val scale by animateFloatAsState(
                    if (selected) 1f else 0.88f,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 550f),
                    label = "Selected glass segment",
                )
                if (selected) AccentLens(Modifier.matchParentSize().graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                })
                Text(
                    label, Modifier.padding(8.dp), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) colors.onPrimary else colors.onSurface,
                )
            }
        }
    }
}

/** Material owns gesture completion, snapping, keyboard input and range actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassValueSlider(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onPreview: (Float) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    Slider(
        modifier = modifier.heightIn(min = 48.dp).semantics {
            contentDescription = title
            stateDescription = valueLabel
        },
        value = value,
        onValueChange = onPreview,
        onValueChangeFinished = onFinished,
        valueRange = range,
        steps = steps,
        thumb = { AccentLens(Modifier.size(32.dp)) },
        track = {
            SliderDefaults.Track(
                sliderState = it,
                colors = SliderDefaults.colors(
                    inactiveTrackColor = accent.copy(alpha = 0.18f),
                    inactiveTickColor = accent,
                ),
            )
        },
    )
}

@Composable
fun GlassSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        PrismalGlassToggle(
            selected = { checked },
            onSelect = onChange,
            backdrop = LocalGlassBackdrop.current,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
