package id.my.f1zz.ruangkatha.core.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import id.my.f1zz.ruangkatha.core.common.AppDispatchers
import id.my.f1zz.ruangkatha.core.data.local.BookEntity
import id.my.f1zz.ruangkatha.core.data.local.LibraryDatabase
import id.my.f1zz.ruangkatha.core.domain.model.Book
import id.my.f1zz.ruangkatha.core.domain.model.ReadingStatus
import id.my.f1zz.ruangkatha.core.domain.repository.EpubImportSource
import id.my.f1zz.ruangkatha.core.domain.repository.ImportBookResult
import id.my.f1zz.ruangkatha.core.domain.repository.LibraryEdits
import id.my.f1zz.ruangkatha.core.domain.repository.LibraryRepository
import id.my.f1zz.ruangkatha.core.epub.EpubParseResult
import id.my.f1zz.ruangkatha.core.epub.EpubParser
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
internal class LocalLibraryRepository @Inject constructor(
    @ApplicationContext context: Context,
    database: LibraryDatabase,
    private val parser: EpubParser,
    private val dispatchers: AppDispatchers,
) : LibraryRepository, LibraryEdits {

    private val books = database.books()
    private val assets = bookStorage(context)
    private val edits = Mutex()
    private var recovered = false

    suspend fun <T> withAssets(action: suspend (File) -> T): T = withContext(dispatchers.io) {
        edits.withLock {
            recoverAssets()
            action(assets)
        }
    }

    override fun observeLibrary() = flow {
        edits.withLock { recoverAssets() }
        emitAll(books.observeBooks().map { rows ->
            rows.map { row ->
                Book(
                    id = row.id,
                    title = row.title,
                    author = row.author,
                    readingStatus = ReadingStatus.valueOf(row.readingStatus),
                    description = row.description,
                    coverPath = if (row.hasCover) File(File(assets, row.id), "cover").absolutePath else null,
                    addedAt = row.addedAt,
                    lastReadAt = row.lastReadAt,
                )
            }
        })
    }.flowOn(dispatchers.io)

    override suspend fun importBook(source: EpubImportSource): ImportBookResult =
        withContext(dispatchers.io) {
            edits.withLock {
                recoverAssets()
                val id = UUID.randomUUID().toString()
                val directory = File(assets, id)
                if (!directory.mkdirs()) throw IOException("Could not create book storage")
                var committed = false
                try {
                    val archive = File(directory, EPUB_FILENAME)
                    source.open().use { input ->
                        archive.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var remaining = MAX_EPUB_BYTES
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                remaining -= count
                                if (remaining < 0) return@withLock ImportBookResult.TooLarge
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                    // Use the backup identity rule under the same lock as insert and restore.
                    var digest: ByteArray? = null
                    for (existingId in books.bookIds()) {
                        val file = assets.resolve(existingId).resolve(EPUB_FILENAME)
                        if (!file.isFile || file.length() != archive.length()) continue
                        if (digest == null) digest = archive.epubDigest()
                        if (file.epubDigest().contentEquals(digest)) {
                            val existing = books.find(existingId) ?: continue
                            return@withLock ImportBookResult.AlreadyInLibrary(existing.id, existing.title)
                        }
                    }
                    val result = parser.parse(archive)
                    if (result !is EpubParseResult.Success) return@withLock ImportBookResult.Malformed

                    val publication = result.publication
                    val title = publication.metadata.title?.takeIf { it.isNotBlank() }
                        ?: source.displayName()?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                        ?: "Untitled"
                    val cover = publication.cover?.bytes
                    val row = BookEntity(
                        id = id,
                        title = title.take(MAX_LABEL_LENGTH),
                        author = publication.metadata.authors.joinToString(", ").take(MAX_LABEL_LENGTH).ifBlank { null },
                        description = publication.metadata.description?.take(MAX_DESCRIPTION_LENGTH),
                        hasCover = cover != null,
                        readingStatus = ReadingStatus.UNREAD.name,
                        addedAt = System.currentTimeMillis(),
                        lastReadAt = null,
                    )
                    if (cover != null) File(directory, "cover").writeBytes(cover)
                    currentCoroutineContext().ensureActive()
                    withContext(NonCancellable) {
                        books.insert(row)
                        committed = true
                    }
                    ImportBookResult.Imported(row.id, row.title)
                } finally {
                    if (!committed && !directory.deleteRecursively()) recovered = false
                }
            }
        }

    override suspend fun deleteBook(id: String) = withContext(dispatchers.io) {
        // Only IDs generated at import can name an asset directory.
        require(UUID.fromString(id).toString() == id)
        edits.withLock {
            recoverAssets()
            currentCoroutineContext().ensureActive()
            withContext(NonCancellable) {
                books.delete(id)
                if (!File(assets, id).deleteRecursively()) {
                    recovered = false
                    throw IOException("Could not remove book files")
                }
            }
        }
    }

    // Room is the source of truth after a process dies between a file operation and a DB write.
    private suspend fun recoverAssets() {
        if (recovered) return
        val directories = assets.listFiles().orEmpty()
        val bookIds = if (directories.isEmpty()) emptySet() else books.bookIds().toSet()
        recovered = directories.filter { it.name !in bookIds }.map { it.deleteRecursively() }.all { it }
    }

    companion object {
        const val MAX_EPUB_BYTES = 32 * 1024 * 1024
        // Keep metadata from large OPF documents within Android's SQLite cursor window.
        const val MAX_LABEL_LENGTH = 1_024
        const val MAX_DESCRIPTION_LENGTH = 32_768
    }
}

internal const val EPUB_FILENAME = "book.epub"

internal fun bookStorage(context: Context): File = File(context.filesDir, "books")
