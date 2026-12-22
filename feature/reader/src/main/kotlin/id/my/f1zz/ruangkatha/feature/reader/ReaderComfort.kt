package id.my.f1zz.ruangkatha.feature.reader

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import id.my.f1zz.ruangkatha.core.ui.glass.GlassSwitch
import id.my.f1zz.ruangkatha.core.ui.glass.GlassValueSlider
import kotlin.math.roundToInt

@Composable
internal fun ReaderWindow(keepOn: Boolean, percent: Int?) {
    val window = LocalActivity.current?.window ?: return
    val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
    DisposableEffect(window) {
        val original = window.attributes.screenBrightness
        val wasKeptOn = window.attributes.flags and flag != 0
        onDispose {
            if (wasKeptOn) window.addFlags(flag) else window.clearFlags(flag)
            window.attributes = window.attributes.apply { screenBrightness = original }
        }
    }
    LaunchedEffect(window, keepOn) {
        if (keepOn) window.addFlags(flag) else window.clearFlags(flag)
    }
    LaunchedEffect(window, percent) {
        window.attributes = window.attributes.apply {
            screenBrightness = percent?.div(100f) ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }
}

@Composable
internal fun ReaderComfort(state: ReaderUiState, onIntent: (ReaderIntent) -> Unit) {
    Column {
        Text("Reading comfort", style = MaterialTheme.typography.titleMedium)
        Text("Only for this reading session.", style = MaterialTheme.typography.bodySmall)
        GlassSwitch("Keep screen on", state.keepScreenOn) { onIntent(ReaderIntent.KeepScreenOn(it)) }
        val value = state.brightness
        val label = value?.let { "$it%" } ?: "System"
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Brightness · $label", Modifier.weight(1f))
            TextButton(enabled = value != null, onClick = { onIntent(ReaderIntent.Brightness(null)) }) {
                Text("Use system")
            }
        }
        GlassValueSlider(
            title = "Brightness", valueLabel = label, value = (value ?: 50).toFloat(),
            range = 5f..100f, steps = 0,
            onPreview = { onIntent(ReaderIntent.Brightness(it.roundToInt())) },
            onFinished = {},
        )
    }
}
