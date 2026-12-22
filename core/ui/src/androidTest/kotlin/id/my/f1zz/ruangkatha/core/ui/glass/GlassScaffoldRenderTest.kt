package id.my.f1zz.ruangkatha.core.ui.glass

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import id.my.f1zz.ruangkatha.core.ui.theme.RuangKathaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Renders the reusable glass wrappers on real hardware (PRD §4: the effect must be applied
 * through shared `:core:ui` components, "functional and reused, not one-off").
 *
 * Scope is deliberately narrow: this proves [GlassSurface] / [GlassTopBar] / [GlassScaffold]
 * compose, lay out and draw on the device's Liquid tier without throwing. It does **not** judge
 * whether the glass *looks* right — per-theme visual tuning is a Phase 7 concern.
 *
 * Both themes are exercised because [GlassDefaults.Light] and [GlassDefaults.Dark] are genuinely
 * different recipes (tint alpha, blur radius, brightness/saturation), so dark is a distinct
 * path through Prismal rather than a recolour.
 *
 * Run with `./gradlew :core:ui:connectedDebugAndroidTest` on a connected API 33+ device.
 */
@RunWith(AndroidJUnit4::class)
class GlassScaffoldRenderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun glassScaffoldRendersOnLightTheme() {
        renderGlassScaffold(darkTheme = false)
        assertGlassIsOnScreen()
    }

    @Test
    fun glassScaffoldRendersOnDarkTheme() {
        renderGlassScaffold(darkTheme = true)
        assertGlassIsOnScreen()
    }

    private fun renderGlassScaffold(darkTheme: Boolean) {
        composeTestRule.setContent {
            RuangKathaTheme(darkTheme = darkTheme) {
                GlassScaffold(title = "Glass") {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(GLASS_SURFACE_TAG)
                    ) {
                        Text(text = "frosted", modifier = Modifier.padding(16.dp))
                    }
                }
            }
        }
    }

    private fun assertGlassIsOnScreen() {
        // GlassTopBar is itself a GlassSurface, so this covers the bar as well as the panel.
        composeTestRule.onNodeWithText("Glass").assertIsDisplayed()
        composeTestRule.onNodeWithText("frosted").assertIsDisplayed()
        // Asserts the panel occupies space, not merely that its child text exists — a glass
        // surface that composes but lays out to nothing would still pass the checks above.
        composeTestRule.onNodeWithTag(GLASS_SURFACE_TAG).assertIsDisplayed()
    }

    private companion object {
        const val GLASS_SURFACE_TAG = "glass-surface"
    }
}
