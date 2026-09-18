package id.my.f1zz.bacawok.core.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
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
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    GlassBackground(modifier = modifier, gradient = gradient) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassTopBar(title = title, actions = actions)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                content()
            }
        }
    }
}
