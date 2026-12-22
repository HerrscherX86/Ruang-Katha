package id.my.f1zz.ruangkatha.core.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import dagger.hilt.android.qualifiers.ApplicationContext
import id.my.f1zz.ruangkatha.core.common.AppDispatchers
import id.my.f1zz.ruangkatha.core.domain.reader.BookImageGallery
import javax.inject.Inject
import kotlinx.coroutines.withContext

internal class LocalBookImageGallery @Inject constructor(
    @ApplicationContext context: Context,
    private val dispatchers: AppDispatchers,
) : BookImageGallery {
    private val resolver = context.contentResolver

    override suspend fun save(bytes: ByteArray) = withContext(dispatchers.io) {
        // Use the actual image format, never a filename or extension supplied by the EPUB.
        val header = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, header)
        val mime = checkNotNull(header.outMimeType)
        check(mime.startsWith("image/") && header.outWidth > 0 && header.outHeight > 0)
        val extension = checkNotNull(MimeTypeMap.getSingleton().getExtensionFromMimeType(mime))
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "RuangKatha-${System.currentTimeMillis()}.$extension")
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Ruang Katha")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = checkNotNull(resolver.insert(collection, values))
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { it.write(bytes) }
            val publish = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            check(resolver.update(uri, publish, null, null) == 1)
        } catch (failure: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw failure
        }
    }
}
