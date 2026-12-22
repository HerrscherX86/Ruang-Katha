package id.my.f1zz.ruangkatha.core.ui.glass

import id.my.f1zz.ruangkatha.core.domain.settings.GlassStyle
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle

/**
 * Per-theme glass tuning.
 *
 * Translucency reads very differently on a bright vs. a true-black backdrop, so these values
 * are theme-specific rather than global constants (PRD §4: "light/dark/sepia/OLED all need
 * their own glass tuning").
 *
 * @param shape Clip shape of the panel.
 * @param tint Colour washed over the refracted backdrop.
 * @param tintAlpha Strength of [tint]; keeps the glass see-through in both directions.
 * @param outlineColor Soft border colour defining the glass edge.
 * @param outlineWidth Border width — 1dp keeps edges from reading as hard lines.
 * @param blurRadius Backdrop blur radius.
 * @param refractionHeight Edge lens zone height.
 * @param refractionAmount Edge lens displacement.
 * @param brightness Colour-matrix brightness applied to the refracted backdrop.
 * @param saturation Colour-matrix saturation applied to the refracted backdrop.
 */
@Immutable
data class GlassTokens(
    val shape: Shape,
    val tint: Color,
    val tintAlpha: Float,
    val outlineColor: Color,
    val outlineWidth: Dp,
    val blurRadius: Dp,
    val refractionHeight: Dp,
    val refractionAmount: Dp,
    val brightness: Float,
    val saturation: Float,
    val style: GlassStyle = GlassStyle.LIQUID,
    val dispersion: Float = 0f,
    val pressLift: Dp = 1.dp,
)

/** Calibrated glass recipes and the shapes shared by every screen. */
object GlassDefaults {

    /** Panels, cards, bottom sheets. */
    val Shape: Shape = PrismalRoundedRectangle(cornerRadius = 18.dp)

    /** Bars and drawers that touch a screen edge — rounder, so the edges read as intentional. */
    val BarShape: Shape = PrismalRoundedRectangle(cornerRadius = 20.dp)

    /** Light backgrounds need a stronger white wash; dark ones a lighter hand and more blur. */
    val Light = GlassTokens(
        shape = Shape,
        tint = Color.White,
        tintAlpha = 0.22f,
        outlineColor = Color(0x59FFFFFF),
        outlineWidth = 1.dp,
        blurRadius = 12.dp,
        refractionHeight = 18.dp,
        refractionAmount = 32.dp,
        brightness = 0.04f,
        saturation = 1.35f,
    )

    val Dark = GlassTokens(
        shape = Shape,
        tint = Color(0xFF1C2322),
        tintAlpha = 0.30f,
        outlineColor = Color(0x22FFFFFF),
        outlineWidth = 1.dp,
        blurRadius = 16.dp,
        refractionHeight = 20.dp,
        refractionAmount = 38.dp,
        brightness = -0.05f,
        saturation = 1.5f,
    )

    val Sepia = Light.copy(
        tint = Color(0xFFE7CC9E),
        tintAlpha = 0.46f,
        outlineColor = Color(0x36785327),
    )

    val Oled = Dark.copy(
        tint = Color(0xFF1B1E23),
        tintAlpha = 0.83f,
        outlineColor = Color(0x20FFFFFF),
        brightness = 0f,
        saturation = 1f,
    )

    fun applyStyle(base: GlassTokens, style: GlassStyle, reading: Boolean): GlassTokens {
        val preset = when (style) {
            GlassStyle.MINIMAL -> base.copy(
                tintAlpha = 0.96f, blurRadius = 0.dp, refractionHeight = 0.dp,
                refractionAmount = 0.dp, saturation = 1f, pressLift = 0.dp,
            )
            GlassStyle.FROSTED -> base.copy(
                tintAlpha = base.tintAlpha.coerceAtLeast(0.66f), blurRadius = 24.dp,
                refractionHeight = 8.dp, refractionAmount = 6.dp, saturation = 1.08f,
                pressLift = 0.5.dp,
            )
            GlassStyle.LIQUID -> base
            GlassStyle.CRYSTAL -> base.copy(
                tintAlpha = base.tintAlpha * 0.65f, blurRadius = 4.dp,
                refractionHeight = 12.dp, refractionAmount = 42.dp,
                outlineColor = base.outlineColor.copy(alpha = 0.48f),
                dispersion = 0.18f, pressLift = 2.dp,
            )
        }
        return preset.copy(
            style = style,
            tintAlpha = if (reading) preset.tintAlpha.coerceAtLeast(0.88f) else preset.tintAlpha,
        )
    }

    fun tokensFor(darkTheme: Boolean): GlassTokens = when (darkTheme) {
        true -> Dark
        false -> Light
    }
}

/**
 * Glass tuning for the current theme.
 *
 * Provided by `RuangKathaTheme`; read by [GlassSurface] and [GlassTopBar] so screens never have to
 * pass tuning values around.
 */
val LocalGlassTokens = staticCompositionLocalOf { GlassDefaults.Light }
