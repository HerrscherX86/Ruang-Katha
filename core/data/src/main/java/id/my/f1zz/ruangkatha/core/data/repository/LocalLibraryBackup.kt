package id.my.f1zz.ruangkatha.core.data.repository

import androidx.room.withTransaction
import id.my.f1zz.ruangkatha.core.data.local.AnnotationEntity
import id.my.f1zz.ruangkatha.core.data.local.BookEntity
import id.my.f1zz.ruangkatha.core.data.local.LibraryDatabase
import id.my.f1zz.ruangkatha.core.data.local.ReadingPositionEntity
import id.my.f1zz.ruangkatha.core.data.local.ReadingPreferencesEntity
import id.my.f1zz.ruangkatha.core.data.repository.LocalLibraryRepository.Companion.MAX_DESCRIPTION_LENGTH
import id.my.f1zz.ruangkatha.core.data.repository.LocalLibraryRepository.Companion.MAX_EPUB_BYTES
import id.my.f1zz.ruangkatha.core.data.repository.LocalLibraryRepository.Companion.MAX_LABEL_LENGTH
import id.my.f1zz.ruangkatha.core.domain.model.ReadingStatus
import id.my.f1zz.ruangkatha.core.domain.reader.HighlightColor
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderAnnotation
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBlock
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingFont
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingLocation
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingMode
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingPreferences
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingTheme
import id.my.f1zz.ruangkatha.core.domain.reader.readingText
import id.my.f1zz.ruangkatha.core.domain.settings.LibraryBackup
import id.my.f1zz.ruangkatha.core.domain.settings.RestoreResult
import id.my.f1zz.ruangkatha.core.epub.EpubParseResult
import id.my.f1zz.ruangkatha.core.epub.EpubParser
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestInputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

// v1: header, book count, length-prefixed EPUB + metadata + reader records per book,
// then a SHA-256 checksum of everything preceding it. No device paths or Room IDs.
// Keep the v1 wire identifier stable so either app can read exports from the other.
private const val HEADER = "BacaWok/1"
private fun sha256() = MessageDigest.getInstance("SHA-256")

internal suspend fun File.epubDigest(): ByteArray {
    val hash = sha256()
    inputStream().use { stream ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            currentCoroutineContext().ensureActive()
            val length = stream.read(buffer)
            if (length < 0) break
            hash.update(buffer, 0, length)
        }
    }
    return hash.digest()
}

internal class LocalLibraryBackup @Inject constructor(
    private val library: LocalLibraryRepository,
    private val database: LibraryDatabase,
    private val parser: EpubParser,
) : LibraryBackup {
    private val books = database.books()
    private val reader = database.reader()
    private val annotations = database.annotations()

    override suspend fun export(destination: () -> OutputStream) = library.withAssets { root ->
        val ids = books.bookIds()
        val digest = sha256()
        DataOutputStream(DigestOutputStream(destination().buffered(), digest)).use { out ->
            out.writeUTF(HEADER)
            out.writeInt(ids.size)
            for (id in ids) {
                currentCoroutineContext().ensureActive()
                val file = root.resolve(id).resolve(EPUB_FILENAME)
                val size = file.length()
                require(size in 1L..MAX_EPUB_BYTES.toLong())
                out.writeInt(size.toInt())
                file.inputStream().use { check(it.copyTo(out) == size) }
                val record = database.withTransaction {
                    BookRecord(
                        checkNotNull(books.find(id)), reader.position(id),
                        reader.preferences(id), annotations.list(id),
                    )
                }
                record.write(out)
            }
            out.write(digest.digest())
        }
        ids.size
    }

    override suspend fun restore(source: () -> InputStream) = library.withAssets { root ->
        val created = mutableListOf<File>()
        val digest = sha256()
        DataInputStream(DigestInputStream(source().buffered(), digest)).use { input ->
            require(input.readUTF() == HEADER)
            val count = input.readInt().also { require(it >= 0) }
            val known = mutableMapOf<String, String>()
            for (id in books.bookIds()) {
                val file = root.resolve(id).resolve(EPUB_FILENAME)
                known[file.epubDigest().contentToString()] = id
            }
            val caller = currentCoroutineContext()
            caller.ensureActive()
            // Keep rollback and directory cleanup together even if the screen closes at commit.
            withContext(NonCancellable) {
                try {
                    database.withTransaction {
                        repeat(count) {
                            caller.ensureActive()
                            val size = input.readInt().also { require(it in 1..MAX_EPUB_BYTES) }
                            val bytes = ByteArray(size).also { input.readFully(it) }
                            val hash = sha256().digest(bytes).contentToString()
                            val existing = known[hash]?.let { books.find(it) }
                            val id = existing?.id ?: UUID.randomUUID().toString()
                            val epub = (parser.parse(bytes) as? EpubParseResult.Success)?.publication
                                ?: error("Invalid EPUB")
                            fun validate(location: ReadingLocation) {
                                val block = epub.chapters.getOrNull(location.chapter)?.document
                                    ?.blocks?.getOrNull(location.block)?.toReaderBlock()
                                require(block != null)
                                require(location.offset in 0..((block as? ReaderBlock.Text)?.readingText()?.length ?: 0))
                            }
                            val record = input.readRecord(id, epub.cover?.bytes != null, ::validate)
                            if (existing == null) {
                                val directory = root.resolve(id)
                                check(directory.mkdirs())
                                created.add(directory)
                                directory.resolve(EPUB_FILENAME).writeBytes(bytes)
                                epub.cover?.bytes?.let { directory.resolve("cover").writeBytes(it) }
                                known[hash] = id
                            }
                            merge(existing, record)
                            val annotationCount = input.readInt().also { require(it >= 0) }
                            repeat(annotationCount) {
                                caller.ensureActive()
                                annotations.insertMissing(input.readAnnotation(id, ::validate))
                            }
                        }
                        val expected = digest.digest()
                        val checksum = ByteArray(expected.size).also { input.readFully(it) }
                        require(checksum.contentEquals(expected) && input.read() == -1)
                    }
                } catch (failure: Throwable) {
                    created.forEach { it.deleteRecursively() }
                    throw failure
                }
            }
            RestoreResult(created.size, count - created.size)
        }
    }

    private suspend fun merge(existing: BookEntity?, record: BookRecord) {
        val row = record.book
        val newer = (row.lastReadAt ?: -1L) > (existing?.lastReadAt ?: -1L)
        if (existing == null) {
            books.insert(row)
        } else if (newer) {
            books.update(existing.copy(lastReadAt = row.lastReadAt, readingStatus = row.readingStatus))
        }
        if (existing == null || newer) record.position?.let { reader.savePosition(it) }
        if (reader.preferences(row.id) == null) record.preferences?.let { reader.savePreferences(it) }
    }
}

private data class BookRecord(
    val book: BookEntity,
    val position: ReadingPositionEntity?,
    val preferences: ReadingPreferencesEntity?,
    val annotations: List<AnnotationEntity> = emptyList(),
) {
    fun write(out: DataOutputStream) = with(out) {
        writeUTF(book.title)
        writeUTF(book.author.orEmpty())
        val description = book.description.orEmpty().toByteArray()
        writeInt(description.size)
        write(description)
        writeUTF(book.readingStatus)
        writeLong(book.addedAt)
        writeLong(book.lastReadAt ?: -1L)
        writeBoolean(position != null)
        position?.let {
            writeInt(it.chapter)
            writeInt(it.block)
            writeInt(it.offset)
        }
        writeBoolean(preferences != null)
        preferences?.let {
            writeUTF(it.theme)
            writeUTF(it.font)
            writeInt(it.fontSize)
            writeFloat(it.lineSpacing)
            writeInt(it.margin)
            writeUTF(it.mode)
        }
        writeInt(annotations.size)
        for (item in annotations) {
            writeUTF(item.id)
            writeLong(item.createdAt)
            writeInt(item.chapter)
            writeInt(item.block)
            writeInt(item.offset)
            writeBoolean(item.color != null)
            if (item.color != null) {
                writeInt(checkNotNull(item.endBlock))
                writeInt(checkNotNull(item.endOffset))
                writeUTF(item.color)
                writeUTF(item.note)
            }
        }
    }
}

private fun DataInputStream.readRecord(
    id: String,
    hasCover: Boolean,
    validate: (ReadingLocation) -> Unit,
): BookRecord {
    val title = readUTF().also { require(it.isNotBlank() && it.length <= MAX_LABEL_LENGTH) }
    val author = readUTF().also { require(it.length <= MAX_LABEL_LENGTH) }.ifEmpty { null }
    val size = readInt().also { require(it in 0..MAX_DESCRIPTION_LENGTH * 4) }
    val description = ByteArray(size).also { readFully(it) }.decodeToString(throwOnInvalidSequence = true)
    require(description.length <= MAX_DESCRIPTION_LENGTH)
    val book = BookEntity(
        id, title, author, description.ifEmpty { null }, hasCover, ReadingStatus.valueOf(readUTF()).name,
        readLong(), readLong().takeUnless { it == -1L },
    )
    fun location() = ReadingLocation(readInt(), readInt(), readInt()).also(validate)
    val position = if (readBoolean()) location().let {
        ReadingPositionEntity(id, it.chapter, it.block, it.offset)
    } else null
    val preferences = if (readBoolean()) {
        val prefs = ReadingPreferences(
            ReadingTheme.valueOf(readUTF()), ReadingFont.valueOf(readUTF()), readInt(),
            readFloat(), readInt(), ReadingMode.valueOf(readUTF()),
        )
        require(prefs == prefs.constrained())
        ReadingPreferencesEntity(
            id, prefs.theme.name, prefs.font.name, prefs.fontSize, prefs.lineSpacing, prefs.margin, prefs.mode.name,
        )
    } else null
    return BookRecord(book, position, preferences)
}

private fun DataInputStream.readAnnotation(id: String, validate: (ReadingLocation) -> Unit): AnnotationEntity {
    val key = readUTF()
    val created = readLong()
    val start = ReadingLocation(readInt(), readInt(), readInt()).also(validate)
    val end = if (readBoolean()) ReadingLocation(start.chapter, readInt(), readInt()).also(validate) else null
    if (end != null) {
        require(end > start && UUID.fromString(key).toString() == key)
    } else {
        require(key == "bookmark-${start.chapter}-${start.block}-${start.offset}")
    }
    val color = if (end == null) null else HighlightColor.valueOf(readUTF()).name
    val note = if (end == null) "" else readUTF()
    require(note.length <= ReaderAnnotation.Highlight.MAX_NOTE_LENGTH)
    return AnnotationEntity(
        id, key, created, start.chapter, start.block, start.offset, end?.block, end?.offset, color, note,
    )
}
