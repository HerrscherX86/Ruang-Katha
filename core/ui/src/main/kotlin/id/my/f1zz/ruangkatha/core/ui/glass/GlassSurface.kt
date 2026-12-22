package id.my.f1zz.ruangkatha.core.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import id.my.f1zz.ruangkatha.core.domain.settings.GlassStyle
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlassSurface

/**
 * Frosted glass panel — the app's one way of drawing a translucent surface.
 *
 * Wraps PrismalAGSL's `PrismalGlassSurface` with the design system's defaults (theme tint,
 * 1dp soft outline, blur / refraction tuning for the active theme) so individual screens never
 * hand-roll glass parameters.
 *
 * @param modifier Applied to the glass container; also where callers set size/padding.
 * @param backdrop Sampled backdrop; defaults to the enclosing [GlassBackground].
 * @param shape Clip shape for the panel.
 * @param onClick When non-null the panel becomes clickable and gets spring press feedback.
 * @param contentAlignment Alignment of [content] inside the panel.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    backdrop: PrismalBackdrop = LocalGlassBackdrop.current,
    shape: Shape = LocalGlassTokens.current.shape,
    onClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val density = LocalDensity.current
    // Prismal takes the shape as a provider so it can skip re-reading it every frame.
    val shapeProvider = remember(shape) { { shape } }

    PrismalGlassSurface(
        backdrop = backdrop,
        modifier = modifier.border(tokens.outlineWidth, tokens.outlineColor, shape),
        shape = shapeProvider,
        onClick = onClick,
        blurRadius = tokens.blurRadius,
        tint = tokens.tint,
        tintAlpha = tokens.tintAlpha,
        chromaticAberration = tokens.dispersion,
        depthEffect = tokens.style == GlassStyle.CRYSTAL,
        brightness = tokens.brightness,
        saturation = tokens.saturation,
        refractionHeightPx = with(density) { tokens.refractionHeight.toPx() },
        refractionAmountPx = with(density) { tokens.refractionAmount.toPx() },
        content = {
            Box(contentAlignment = contentAlignment) {
                content()
            }
        },
    )
}

/** Animate the overlay independently so opening a panel never resizes the reading area. */
@Composable
fun Modifier.sheetEntrance(): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(180)) }
    return graphicsLayer { translationY = (1f - progress.value) * 16.dp.toPx() }
}
