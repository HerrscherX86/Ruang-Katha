package id.my.f1zz.ruangkatha

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end smoke test of the app's real launch path on hardware.
 *
 * Where `:core:ui`'s androidTest checks the glass layer in isolation, this one starts the
 * actual [MainActivity] and asserts the first screen renders. That transitively covers the
 * pieces Phase 0 claims are wired together:
 *
 * - the Hilt graph resolves at runtime (`MainActivity` obtains the library ViewModel, which walks `SingletonComponent` → `LocalLibraryRepository` →
 *   `GetLibraryUseCase`; a missing or broken binding throws here);
 * - `RuangKathaTheme` + `GlassScaffold` render inside a real `@AndroidEntryPoint` activity;
 * - PrismalAGSL survives being attached to a real window (a broken AGSL pipeline fails during
 *   draw, not during composition, so only an on-device run catches it).
 *
 * Run with `./gradlew :app:connectedDebugAndroidTest` on a connected API 33+ device/emulator.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityGlassSmokeTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appLaunchesAndRendersTheGlassLibraryScreen() {
        composeTestRule.waitUntil(timeoutMillis = SETTLE_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText("Ruang Katha").fetchSemanticsNodes(false).isNotEmpty()
        }
        composeTestRule.onNodeWithText("Ruang Katha").assertIsDisplayed()

        // Wait for the terminal state rather than asserting on a loading frame: the UI settles
        // once the view model has collected from the repository.
        composeTestRule.waitUntil(timeoutMillis = SETTLE_TIMEOUT_MILLIS) {
            composeTestRule
                .onAllNodesWithText("Your library is empty.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private companion object {
        const val SETTLE_TIMEOUT_MILLIS = 5_000L
    }
}
