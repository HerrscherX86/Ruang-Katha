package id.my.f1zz.bacawok.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import id.my.f1zz.bacawok.core.ui.glass.GlassDefaults
import id.my.f1zz.bacawok.core.ui.glass.LocalAppBackgroundGradient
import id.my.f1zz.bacawok.core.ui.glass.LocalGlassTokens

/**
 * Base BacaWok theme.
 *
 * Dynamic color is deliberately not used: the glassmorphism tuning (tint, outline, blur,
 * refraction) is calibrated for a known backdrop per theme, and Material You would make the
 * backdrop unpredictable. Light/dark are the Phase 0 scaffold; the reading themes
 * (sepia + true-black OLED) are added in Phase 3 with their own [GlassTokens].
 */
@Composable
fun BacaWokTheme(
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
            typography = BacaWokTypography,
            content = content,
        )
    }
}
