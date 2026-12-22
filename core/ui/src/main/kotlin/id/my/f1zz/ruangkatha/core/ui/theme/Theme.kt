package id.my.f1zz.ruangkatha.core.ui.theme

import id.my.f1zz.ruangkatha.core.domain.settings.GlassStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingTheme
import id.my.f1zz.ruangkatha.core.ui.glass.GlassDefaults
import id.my.f1zz.ruangkatha.core.ui.glass.LocalAppBackgroundGradient
import id.my.f1zz.ruangkatha.core.ui.glass.LocalGlassTokens

/**
 * Base Ruang Katha theme.
 *
 * Dynamic color is deliberately not used: the glassmorphism tuning (tint, outline, blur,
 * refraction) is calibrated for a known backdrop per theme, and Material You would make the
 * backdrop unpredictable. Light/dark are the Phase 0 scaffold; the reading themes
 * (sepia + true-black OLED) are added in Phase 3 with their own [GlassTokens].
 */
@Composable
fun RuangKathaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalGlassTokens provides GlassDefaults.tokensFor(darkTheme),
        LocalAppBackgroundGradient provides when (darkTheme) {
            true -> DarkBackgroundGradient
            false -> LightBackgroundGradient
        },
    ) {
        MaterialTheme(
            colorScheme = when (darkTheme) {
                true -> DarkColorScheme
                false -> LightColorScheme
            },
            typography = RuangKathaTypography,
            content = content,
        )
    }
}

@Composable
fun ReaderTheme(
    theme: ReadingTheme,
    reading: Boolean = true,
    glassStyle: GlassStyle = GlassStyle.LIQUID,
    content: @Composable () -> Unit,
) {
    val dark = theme == ReadingTheme.DARK || theme == ReadingTheme.OLED
    RuangKathaTheme(darkTheme = dark) {
        val base = MaterialTheme.colorScheme
        val background = theme.pageColor()
        val text = theme.inkColor()
        val tokens = when (theme) {
            ReadingTheme.SEPIA -> GlassDefaults.Sepia
            ReadingTheme.OLED -> GlassDefaults.Oled
            else -> GlassDefaults.tokensFor(dark)
        }
        val styled = GlassDefaults.applyStyle(tokens, glassStyle, reading)
        val link = if (theme == ReadingTheme.SEPIA) Color(0xFF603710) else base.primary
        val gradient = when (theme) {
            ReadingTheme.SEPIA -> Brush.linearGradient(listOf(background, Color(0xFFE6CFA7)))
            ReadingTheme.OLED -> Brush.linearGradient(listOf(Color.Black, Color.Black))
            else -> LocalAppBackgroundGradient.current
        }
        CompositionLocalProvider(
            LocalAppBackgroundGradient provides gradient,
            LocalContentColor provides text,
            LocalGlassTokens provides styled,
        ) {
            MaterialTheme(
                colorScheme = base.copy(
                    background = background,
                    onBackground = text,
                    surface = background,
                    onSurface = text,
                    onSurfaceVariant = text.copy(alpha = 0.86f),
                    surfaceContainerHigh = when (theme) {
                        ReadingTheme.SEPIA -> Color(0xFFFFF0D6)
                        ReadingTheme.OLED -> Color(0xFF161616)
                        else -> base.surfaceContainerHigh
                    },
                    primary = link,
                    secondaryContainer = link,
                    onSecondaryContainer = base.onPrimary,
                    outlineVariant = text.copy(alpha = 0.62f),
                    inverseSurface = text,
                    inverseOnSurface = background,
                ),
                content = content,
            )
        }
    }
}

internal fun ReadingTheme.pageColor() = when (this) {
    ReadingTheme.LIGHT -> Color(0xFFFAF6ED)
    ReadingTheme.DARK -> Color(0xFF1C2322)
    ReadingTheme.SEPIA -> Color(0xFFF5E7CB)
    ReadingTheme.OLED -> Color.Black
}

internal fun ReadingTheme.inkColor() = when (this) {
    ReadingTheme.LIGHT -> Color(0xFF242824)
    ReadingTheme.DARK -> Color(0xFFF4ECDC)
    ReadingTheme.SEPIA -> Color(0xFF402E1F)
    ReadingTheme.OLED -> Color(0xFFF0F0F0)
}
