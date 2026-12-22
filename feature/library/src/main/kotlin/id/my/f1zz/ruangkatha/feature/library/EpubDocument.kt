package id.my.f1zz.ruangkatha.feature.library

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import id.my.f1zz.ruangkatha.core.domain.repository.EpubImportSource
import java.io.IOException

const val EPUB_MIME_TYPE = "application/epub+zip"

fun epubDocument(resolver: ContentResolver, uri: Uri): EpubImportSource = EpubImportSource(
    open = {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw IOException("Expected a content URI")
        resolver.openInputStream(uri) ?: throw IOException("Could not open the EPUB")
    },
    displayName = {
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (_: RuntimeException) {
            null
        }
    },
)
