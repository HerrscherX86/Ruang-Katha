package id.my.f1zz.ruangkatha.core.data.repository

import android.content.Context
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import id.my.f1zz.ruangkatha.core.common.AppDispatchers
import id.my.f1zz.ruangkatha.core.data.local.LibraryDatabase
import id.my.f1zz.ruangkatha.core.data.local.ReadingPositionEntity
import id.my.f1zz.ruangkatha.core.data.local.ReadingPreferencesEntity
import id.my.f1zz.ruangkatha.core.domain.model.ReadingStatus
import id.my.f1zz.ruangkatha.core.domain.reader.OpenReaderBook
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBlock
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderBook
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderChapter
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderContentsEntry
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderInline
import id.my.f1zz.ruangkatha.core.domain.reader.ReaderRepository
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingFont
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingLocation
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingMode
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingPreferences
import id.my.f1zz.ruangkatha.core.domain.reader.ReadingTheme
import id.my.f1zz.ruangkatha.core.domain.settings.SettingsRepository
import id.my.f1zz.ruangkatha.core.epub.EpubBlock
import id.my.f1zz.ruangkatha.core.epub.EpubImages
import id.my.f1zz.ruangkatha.core.epub.EpubInline
import id.my.f1zz.ruangkatha.core.epub.EpubParseResult
import id.my.f1zz.ruangkatha.core.epub.EpubParser
import id.my.f1zz.ruangkatha.core.epub.EpubTocEntry
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal class LocalReaderRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val database: LibraryDatabase,
    private val defaults: SettingsRepository,
    private val parser: EpubParser,
    private val dispatchers: AppDispatchers,
) : ReaderRepository {
    private val root = bookStorage(context)
    private val reader = database.reader()

    override suspend fun open(id: String): OpenReaderBook? = withContext(dispatchers.io) {
        val row = database.books().find(id) ?: return@withContext null
        val archive = file(id)
        val book = withContext(dispatchers.default) parse@{
            val result = parser.parse(archive, loadCover = false) as? EpubParseResult.Success ?: return@parse null
            ReaderBook(
                title = row.title,
                chapters = result.publication.chapters.map { chapter ->
                    ReaderChapter(
                        path = chapter.href,
                        title = chapter.document?.title,
                        linear = chapter.linear,
                        blocks = chapter.document?.blocks.orEmpty().map(EpubBlock::toReaderBlock),
                        anchors = chapter.document?.anchors.orEmpty(),
                    )
                },
                contents = result.publication.toc.map(EpubTocEntry::toReaderEntry),
            )
        } ?: return@withContext null
        val firstReadable = book.chapters.indexOfFirst { it.linear && it.blocks.isNotEmpty() }
            .takeIf { it >= 0 } ?: book.chapters.indexOfFirst { it.blocks.isNotEmpty() }
        if (firstReadable < 0) return@withContext null
        val position = reader.position(id)
        val location = if (position != null && book.chapters.getOrNull(position.chapter)?.blocks?.isNotEmpty() == true) {
            ReadingLocation(position.chapter, position.block, position.offset)
        } else {
            ReadingLocation(firstReadable)
        }
        val custom = reader.preferences(id)?.toDomain()
        OpenReaderBook(
            book = book,
            location = location,
            preferences = custom ?: defaults.defaults.first(),
            customAppearance = custom != null,
            finished = row.readingStatus == ReadingStatus.FINISHED.name,
        )
    }

    override suspend fun readImages(id: String, paths: Set<String>) = withContext(dispatchers.io) {
        EpubImages.read(file(id), paths)
    }

    override suspend fun saveLocation(id: String, location: ReadingLocation, finished: Boolean) {
        database.withTransaction {
            checkNotNull(database.books().find(id))
            reader.savePosition(ReadingPositionEntity(id, location.chapter, location.block, location.offset))
            reader.recordReading(id, System.currentTimeMillis(), finished)
        }
    }

    override suspend fun resetPreferences(id: String): ReadingPreferences {
        val preferences = defaults.defaults.first()
        reader.clearPreferences(id)
        return preferences
    }

    override suspend fun savePreferences(id: String, preferences: ReadingPreferences) {
        database.withTransaction {
            if (database.books().find(id) == null) return@withTransaction
            val settings = preferences.constrained()
            reader.savePreferences(
                ReadingPreferencesEntity(
                    id, settings.theme.name, settings.font.name, settings.fontSize,
                    settings.lineSpacing, settings.margin, settings.mode.name,
                ),
            )
        }
    }

    private fun file(id: String): File {
        require(UUID.fromString(id).toString() == id)
        return root.resolve(id).resolve(EPUB_FILENAME)
    }
}

private fun ReadingPreferencesEntity.toDomain() = ReadingPreferences(
    theme = ReadingTheme.entries.firstOrNull { it.name == theme } ?: ReadingTheme.LIGHT,
    font = ReadingFont.entries.firstOrNull { it.name == font } ?: ReadingFont.SERIF,
    fontSize = fontSize,
    lineSpacing = lineSpacing,
    margin = margin,
    mode = ReadingMode.entries.firstOrNull { it.name == mode } ?: ReadingMode.PAGED,
).constrained()

private fun EpubTocEntry.toReaderEntry(): ReaderContentsEntry =
    ReaderContentsEntry(title, href, fragment, children.map(EpubTocEntry::toReaderEntry))

internal fun EpubBlock.toReaderBlock(): ReaderBlock = when (this) {
    is EpubBlock.Paragraph -> ReaderBlock.Text(
        inlines.map(EpubInline::toReaderInline),
        if (quote) ReaderBlock.Text.Kind.QUOTE else ReaderBlock.Text.Kind.PARAGRAPH,
    )
    is EpubBlock.Heading -> ReaderBlock.Text(
        inlines.map(EpubInline::toReaderInline),
        ReaderBlock.Text.Kind.HEADING,
        level,
    )
    is EpubBlock.ListItem -> ReaderBlock.Text(
        listOf(ReaderInline.Text(if (ordered) "$index. " else "• ")) + inlines.map(EpubInline::toReaderInline),
        ReaderBlock.Text.Kind.LIST_ITEM,
    )
    is EpubBlock.Preformatted -> ReaderBlock.Text(
        listOf(ReaderInline.Text(text)),
        ReaderBlock.Text.Kind.PREFORMATTED,
    )
    is EpubBlock.Image -> ReaderBlock.Image(href, alt)
    is EpubBlock.Separator -> ReaderBlock.Separator
}

private fun EpubInline.toReaderInline(): ReaderInline = when (this) {
    is EpubInline.LineBreak -> ReaderInline.Break
    is EpubInline.Image -> ReaderInline.Image(href, alt)
    is EpubInline.Text -> ReaderInline.Text(
        value = text,
        bold = style.bold,
        italic = style.italic,
        underline = style.underline,
        strikethrough = style.strikethrough,
        code = style.code,
        superscript = style.superscript,
        subscript = style.subscript,
        link = style.href,
    )
}
