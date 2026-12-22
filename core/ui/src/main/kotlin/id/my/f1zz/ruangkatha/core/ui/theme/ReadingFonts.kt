package id.my.f1zz.ruangkatha.core.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingFont
import id.my.f1zz.ruangkatha.core.ui.R

// Use the same offline faces for the picker, preview and measured book text.
internal val serif = FontFamily(
    Font(R.font.liberation_serif_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.liberation_serif_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.liberation_serif_bold, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.liberation_serif_bolditalic, FontWeight.Bold, FontStyle.Italic),
)

private val sans = FontFamily(
    Font(R.font.liberation_sans_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.liberation_sans_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.liberation_sans_bold, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.liberation_sans_bolditalic, FontWeight.Bold, FontStyle.Italic),
)

private val mono = FontFamily(
    Font(R.font.liberation_mono_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.liberation_mono_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.liberation_mono_bold, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.liberation_mono_bolditalic, FontWeight.Bold, FontStyle.Italic),
)

val ReadingFont.family: FontFamily
    get() = when (this) {
        ReadingFont.SERIF -> serif
        ReadingFont.SANS_SERIF -> sans
        ReadingFont.MONOSPACE -> mono
    }
