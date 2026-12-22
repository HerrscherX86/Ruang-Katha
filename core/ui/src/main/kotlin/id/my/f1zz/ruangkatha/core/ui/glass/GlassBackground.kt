package id.my.f1zz.ruangkatha.core.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.sources.PrismalGlassLayer
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import id.my.f1zz.ruangkatha.core.ui.theme.LightBackgroundGradient

/**
 * The backdrop current-screen glass surfaces refract.
 *
 * Provided by [GlassBackground]. Reading it outside a [GlassBackground] is a programming error,
 * so the default throws rather than silently rendering non-refracting glass.
 */
val LocalGlassBackdrop = staticCompositionLocalOf<PrismalBackdrop> {
    error("No glass backdrop in scope. Wrap the screen in `GlassBackground { ... }` from :core:ui.")
}

/** Background gradient the active theme's [GlassTokens] were calibrated against. */
val LocalAppBackgroundGradient = staticCompositionLocalOf { LightBackgroundGradient }

/** Remembers a layer that records drawn content so glass surfaces can sample it. */
@Composable
fun rememberGlassLayer(): PrismalGlassLayer = rememberPrismalGlassLayer()

/** Records the decorated composable subtree into [layer] for glass sampling. */
fun Modifier.glassLayer(layer: PrismalGlassLayer): Modifier = prismalGlassLayer(layer)

/**
 * Screen-level host for glassmorphism.
 *
 * Draws the themed background gradient into a glass layer and publishes it via
 * [LocalGlassBackdrop], so [GlassSurface] / [GlassTopBar] on this screen refract that gradient
 * or a supplied content layer behind the foreground controls.
 *
 * @param gradient Overrides the theme gradient; defaults to [LocalAppBackgroundGradient].
 */
@Composable
fun GlassBackground(
    modifier: Modifier = Modifier,
    gradient: Brush? = null,
    backdropContent: @Composable BoxScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val backdropLayer = rememberGlassLayer()
    val resolvedGradient = gradient ?: LocalAppBackgroundGradient.current

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(resolvedGradient)
                .glassLayer(backdropLayer),
            content = backdropContent,
        )
        CompositionLocalProvider(LocalGlassBackdrop provides backdropLayer) {
            content()
        }
    }
}
