package id.my.f1zz.ruangkatha.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Restrained palettes: neutral glass panels plus a single accent per theme.
 *
 * Sepia and true-black (OLED) get their own glass tuning in the reader theme; light and dark are the
 * base scaffold required by Phase 0.
 */
private val RibbonRed = Color(0xFF97372E)
private val RibbonRedDark = Color(0xFFF8AE99)
private val WarmAccent = Color(0xFF8A6A3C)
private val WarmAccentDark = Color(0xFFD8B87E)

internal val LightColorScheme = lightColorScheme(
    primary = RibbonRed,
    onPrimary = Color.White,
    secondary = WarmAccent,
    onSecondary = Color.White,
    background = Color(0xFFFAF6ED),
    onBackground = Color(0xFF242824),
    surface = Color(0xFFFFFBF3),
    onSurface = Color(0xFF242824),
    surfaceContainerHigh = Color(0xFFF1EADF),
    surfaceVariant = Color(0xFFECE5D9),
    onSurfaceVariant = Color(0xFF56564F),
)

internal val DarkColorScheme = darkColorScheme(
    primary = RibbonRedDark,
    onPrimary = Color(0xFF431911),
    secondary = WarmAccentDark,
    onSecondary = Color(0xFF2B1F06),
    background = Color(0xFF1C2322),
    onBackground = Color(0xFFF4ECDC),
    surface = Color(0xFF232B29),
    onSurface = Color(0xFFF4ECDC),
    surfaceContainerHigh = Color(0xFF2B3331),
    surfaceVariant = Color(0xFF313A38),
    onSurfaceVariant = Color(0xFFD2CABE),
)

/**
 * Soft, colourful backdrops for glass to refract.
 *
 * A glass surface has nothing to show over a flat fill, so every screen is expected to sit on
 * one of these gradients (see `GlassBackground`).
 */
internal val LightBackgroundGradient = Brush.linearGradient(
    listOf(Color(0xFFFAF6ED), Color(0xFFFBF7EF), Color(0xFFF2EADA)),
)

internal val DarkBackgroundGradient = Brush.linearGradient(
    listOf(Color(0xFF1C2322), Color(0xFF202926), Color(0xFF19201F)),
)
