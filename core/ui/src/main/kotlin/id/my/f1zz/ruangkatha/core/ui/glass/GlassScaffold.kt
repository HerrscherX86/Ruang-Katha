package id.my.f1zz.ruangkatha.core.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush

/**
 * Standard glass screen frame: themed backdrop + [GlassTopBar] + content area.
 *
 * Each screen owns its backdrop because the refracted content differs per screen — the reader,
 * for instance, refracts a blurred book cover rather than the app gradient (PRD §4).
 *
 * @param title Passed through to [GlassTopBar].
 * @param gradient Overrides the theme backdrop gradient.
 * @param actions Trailing actions for [GlassTopBar].
 * @param content Screen body, already inset by the navigation-bar insets.
 */
@Composable
fun GlassScaffold(
    title: String,
    modifier: Modifier = Modifier,
    gradient: Brush? = null,
    titleIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    modal: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    GlassBackground(modifier = modifier, gradient = gradient) {
        Column(modifier = Modifier.fillMaxSize().semantics { if (modal != null) hideFromAccessibility() }) {
            GlassTopBar(title = title, navigationIcon = titleIcon, actions = actions)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                content()
            }
        }
        if (modal != null) {
            val tokens = LocalGlassTokens.current
            CompositionLocalProvider(LocalGlassTokens provides tokens.copy(tintAlpha = 0.94f)) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    modal()
                }
            }
        }
    }
}
