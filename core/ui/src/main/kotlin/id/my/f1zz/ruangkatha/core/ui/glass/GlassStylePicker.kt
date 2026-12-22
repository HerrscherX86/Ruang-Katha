package id.my.f1zz.ruangkatha.core.ui.glass

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.components.PrismalGradientGlassPanel
import id.my.f1zz.ruangkatha.core.domain.settings.GlassStyle

@Composable
fun GlassStylePicker(selected: GlassStyle, onSelect: (GlassStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Glass style", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        GlassSample()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 332.dp * LocalDensity.current.fontScale) 4 else 2
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GlassStyle.entries.chunked(columns).forEach { styles ->
                    GlassChoice(
                        labels = styles.map { style ->
                            when (style) {
                                GlassStyle.MINIMAL -> "Minimal"
                                GlassStyle.FROSTED -> "Frosted"
                                GlassStyle.LIQUID -> "Liquid"
                                GlassStyle.CRYSTAL -> "Crystal"
                            }
                        },
                        selectedIndex = styles.indexOf(selected),
                        onSelected = { onSelect(styles[it]) },
                    )
                }
            }
        }
        Crossfade(selected, animationSpec = tween(180), label = "Glass description") { style ->
            Text(
                when (style) {
                    GlassStyle.MINIMAL -> "Solid panels with quiet edges."
                    GlassStyle.FROSTED -> "Soft blur with a milky finish."
                    GlassStyle.LIQUID -> "Curved edges and a springy press."
                    GlassStyle.CRYSTAL -> "Clear glass with bright, prismatic edges."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A small local backdrop gives the lens detail to refract even on pure black. */
@Composable
private fun GlassSample() {
    val tokens = LocalGlassTokens.current
    val layer = rememberGlassLayer()
    val blur by animateDpAsState(tokens.blurRadius, tween(280), label = "Glass softness")
    val lens by animateDpAsState(tokens.refractionHeight, tween(280), label = "Lens height")
    val bend by animateDpAsState(tokens.refractionAmount, tween(280), label = "Lens displacement")
    val tint by animateFloatAsState(tokens.tintAlpha, tween(280), label = "Glass opacity")
    val accent = MaterialTheme.colorScheme.primary
    val gold = MaterialTheme.colorScheme.secondary
    val paper = MaterialTheme.colorScheme.surface
    Box(Modifier.fillMaxWidth().height(92.dp).clip(GlassDefaults.Shape)) {
        Canvas(Modifier.matchParentSize().glassLayer(layer)) {
            drawRect(Brush.horizontalGradient(listOf(accent, paper, gold)))
            drawCircle(Color(0xFFFFD493), size.height * 0.35f, Offset(size.width * 0.7f, size.height * 0.46f))
            for (index in 0..2) {
                drawCircle(
                    accent.copy(alpha = 0.6f),
                    size.width * 0.36f,
                    Offset(size.width * (0.16f + index * 0.36f), size.width * 0.36f + size.height * (0.26f + index * 0.16f)),
                )
            }
        }
        PrismalGradientGlassPanel(
            backdrop = layer,
            modifier = Modifier.fillMaxWidth(),
            height = 92.dp,
            blurRadiusDp = blur,
            refractionHeightDp = lens,
            refractionAmountDp = bend,
            chromaticAberration = tokens.dispersion,
            tint = tokens.tint.copy(alpha = tint),
        )
    }
}
