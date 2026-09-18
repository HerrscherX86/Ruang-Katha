package id.my.f1zz.bacawok.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Restrained palettes: neutral glass panels plus a single accent per theme.
 *
 * Sepia and true-black (OLED) get their own glass tuning in Phase 3/7; light and dark are the
 * base scaffold required by Phase 0.
 */
private val ReadingBlue = Color(0xFF2C5F8A)
private val ReadingBlueDark = Color(0xFF9EC5E8)
private val WarmAccent = Color(0xFF8A6A3C)
private val WarmAccentDark = Color(0xFFD8B87E)

internal val LightColorScheme = lightColorScheme(
    primary = ReadingBlue,
    onPrimary = Color.White,
    secondary = WarmAccent,
    onSecondary = Color.White,
    background = Color(0xFFEFF2F8),
    onBackground = Color(0xFF1A1C22),
    surface = Color(0xFFF7F8FC),
    onSurface = Color(0xFF1A1C22),
    surfaceVariant = Color(0xFFE2E6EF),
    onSurfaceVariant = Color(0xFF44474F),
)

internal val DarkColorScheme = darkColorScheme(
    primary = ReadingBlueDark,
    onPrimary = Color(0xFF0B2537),
    secondary = WarmAccentDark,
    onSecondary = Color(0xFF2B1F06),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFE6E8EE),
    surface = Color(0xFF161A21),
    onSurface = Color(0xFFE6E8EE),
    surfaceVariant = Color(0xFF2A2F39),
    onSurfaceVariant = Color(0xFFC4C8D2),
)

/**
 * Soft, colourful backdrops for glass to refract.
 *
 * A glass surface has nothing to show over a flat fill, so every screen is expected to sit on
 * one of these gradients (see `GlassBackground`).
 */
internal val LightBackgroundGradient = Brush.linearGradient(
    listOf(Color(0xFFDCE7F5), Color(0xFFF6F0E7), Color(0xFFD5E3EE)),
)

internal val DarkBackgroundGradient = Brush.linearGradient(
    listOf(Color(0xFF0A0E13), Color(0xFF1B2433), Color(0xFF0D1A21)),
)
