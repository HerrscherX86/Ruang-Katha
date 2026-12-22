package id.my.f1zz.ruangkatha.core.ui.glass

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.text.rememberTextMeasurer
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingFont
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingPreferences
import id.my.f1zz.ruangkatha.core.ui.theme.bodyStyle
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingTheme
import id.my.f1zz.ruangkatha.core.domain.settings.GlassStyle
import id.my.f1zz.ruangkatha.core.ui.theme.ReaderTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import id.my.f1zz.ruangkatha.core.ui.theme.RuangKathaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GlassControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun readingFamiliesProduceDistinctTextMeasurements() {
        compose.setContent {
            val measurer = rememberTextMeasurer()
            val widths = ReadingFont.entries.map { family ->
                measurer.measure(
                    "The last ferry crossed the bay. iii WWW",
                    style = ReadingPreferences(font = family).bodyStyle(),
                ).size.width
            }
            assertEquals(3, widths.distinct().size)
        }
    }

    @Test fun keepAwakeControlExposesOneToggleAction() {
        var enabled by mutableStateOf(false)
        compose.setContent {
            RuangKathaTheme {
                GlassBackground { GlassSwitch("Keep screen on", enabled) { enabled = it } }
            }
        }
        val toggle = compose.onNodeWithText("Keep screen on")
        toggle.assertIsOff().performClick().assertIsOn().performClick().assertIsOff()
    }

    @Test fun narrowPickerSelectsEveryPresetWithReaderContrast() {
        var selected by mutableStateOf(GlassStyle.LIQUID)
        compose.setContent {
            ReaderTheme(ReadingTheme.OLED, glassStyle = selected) {
                GlassBackground(Modifier.width(280.dp)) {
                    val tokens = LocalGlassTokens.current
                    check(tokens.style == selected && tokens.tintAlpha >= 0.88f)
                    GlassStylePicker(selected) { selected = it }
                }
            }
        }
        compose.onNodeWithText("Liquid").assertIsSelected()
        for (name in listOf("Minimal", "Frosted", "Crystal", "Liquid")) {
            compose.onNodeWithText(name).performClick().assertIsSelected()
        }
    }

    @Test fun selectionAndDisabledActionFollowState() {
        var mode by mutableIntStateOf(0)
        var clicks = 0
        compose.setContent {
            RuangKathaTheme {
                GlassBackground {
                    Column {
                        GlassChoice(listOf("Pages", "Continuous scroll"), mode, { mode = it })
                        GlassAction({ clicks++ }, enabled = mode == 1) { Text("Go") }
                    }
                }
            }
        }
        compose.onNodeWithText("Go").assertIsNotEnabled()
        compose.onNodeWithText("Pages").assertIsSelected()
        compose.onNodeWithText("Continuous scroll").performClick().assertIsSelected()
        compose.onNodeWithText("Go").performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test fun sliderCommitsOncePerAccessibilityEditOrDrag() {
        var draft by mutableFloatStateOf(12f)
        val commits = mutableListOf<Float>()
        compose.setContent {
            RuangKathaTheme {
                GlassBackground {
                    GlassValueSlider(
                        "Font size", "$draft sp", draft, 12f..32f, 19,
                        onPreview = { draft = it }, onFinished = { commits.add(draft) },
                    )
                }
            }
        }
        val slider = compose.onNodeWithContentDescription("Font size")
        slider.assertRangeInfoEquals(ProgressBarRangeInfo(12f, 12f..32f, 19))
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(16f) }
        compose.runOnIdle { assertEquals(listOf(16f), commits) }
        slider.performTouchInput { swipeRight() }
        compose.runOnIdle { assertEquals(listOf(16f, 32f), commits) }
    }
}
