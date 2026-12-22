package id.my.f1zz.ruangkatha

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.my.f1zz.ruangkatha.feature.settings.SettingsViewModel
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import dagger.hilt.android.AndroidEntryPoint
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingTheme
import id.my.f1zz.ruangkatha.feature.reader.ReaderRoute
import id.my.f1zz.ruangkatha.feature.reader.ReaderViewModel

@AndroidEntryPoint
class ReaderActivity : ComponentActivity() {
    private val settings: SettingsViewModel by viewModels()
    private val reader: ReaderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val preferences by settings.uiState.collectAsStateWithLifecycle()
            ReaderRoute(
                glassStyle = preferences.glassStyle,
                viewModel = reader,
                onClose = ::finish,
                onThemeChanged = { theme ->
                    val light = theme == ReadingTheme.LIGHT || theme == ReadingTheme.SEPIA
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = light
                        isAppearanceLightNavigationBars = light
                    }
                },
            )
        }
    }
}
