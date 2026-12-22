package id.my.f1zz.ruangkatha.core.epub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Real-world corpus test: every file here was produced by a different toolchain and is checked
 * in (not downloaded at test time) so CI stays offline and deterministic.
 *
 * The corpus is intentionally mixed: EPUB 2 with NCX, EPUB 3 with NAV, a NAV+NCX compatibility
 * pair, image-heavy books, and a minimal sample with no cover or NCX.
 */
class DefaultEpubParserTest {

    private val parser = DefaultEpubParser()

    @Test
    fun `parses the curated real-world corpus`() {
        val failures = mutableListOf<String>()
        for (book in CORPUS) {
            val bytes = resource(book.file)
            when (val result = parser.parse(bytes)) {
                is EpubParseResult.Malformed -> failures += "${book.file}: ${result.reason}"
                is EpubParseResult.Success -> {
                    val publication = result.publication
                    if (publication.metadata.title != book.title) {
                        failures += "${book.file}: title was '${publication.metadata.title}', " +
                            "expected '${book.title}'"
                    }
                    if (publication.version != book.version) {
                        failures += "${book.file}: version was '${publication.version}', " +
                            "expected '${book.version}'"
                    }
                    if (publication.chapters.none { it.linear }) {
                        failures += "${book.file}: no linear chapters"
                    }
                    if (publication.toc.isEmpty()) {
                        failures += "${book.file}: empty TOC"
                    }
                    if (book.expectAuthors && publication.metadata.authors.isEmpty()) {
                        failures += "${book.file}: no authors"
                    }
                    val unparsed = publication.chapters
                        .filter { it.linear && it.document == null }
                        .map { it.href }
                    if (unparsed.isNotEmpty()) {
                        failures += "${book.file}: unparsed linear chapters: $unparsed"
                    }
                    val structuralWarnings = result.warnings.filter {
                        it.stage in STRUCTURAL_STAGES
                    }
                    if (structuralWarnings.isNotEmpty()) {
                        failures += "${book.file}: structural warnings: " +
                            structuralWarnings.joinToString { "${it.stage}: ${it.message}" }
                    }
                }
            }
        }

        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `resolves EPUB 2 NCX fragments and EPUB 3 NAV entries`() {
        val epub2 = parser.parse(resource("alice-epub2.epub")) as EpubParseResult.Success
        val epub3 = parser.parse(resource("alice-epub3.epub")) as EpubParseResult.Success
        val tocWarnings = epub2.warnings.filter { it.stage == EpubStage.TOC }
        assertTrue(tocWarnings.joinToString { it.message }, tocWarnings.isEmpty())

        val epub2Chapter = epub2.publication.toc.first { "CHAPTER I." in it.title }
        assertEquals("OEBPS/8620333367427747180_11-h-1.htm.html", epub2Chapter.href)
        assertEquals("pgepubid00003", epub2Chapter.fragment)

        val epub3Chapter = epub3.publication.toc.first { "CHAPTER I." in it.title }
        assertEquals("OEBPS/8620333367427747180_11-h-1.htm.xhtml", epub3Chapter.href)
        assertEquals("pgepubid00003", epub3Chapter.fragment)
    }

    @Test
    fun `applies the EPUB 3 cover-image property before the EPUB 2 meta fallback`() {
        val alice = parser.parse(resource("alice-epub3.epub")) as EpubParseResult.Success
        val cover = alice.publication.cover
        assertNotNull(cover)
        assertTrue(cover!!.href.endsWith(".jpg"))
        assertTrue(cover.bytes != null && cover.bytes!!.isNotEmpty())
    }

    @Test
    fun `minimal EPUB 3 with no NCX still gets navigation`() {
        val result = parser.parse(resource("hefty-water-epub3.epub")) as EpubParseResult.Success

        assertTrue(result.publication.toc.isNotEmpty())
        assertTrue(result.warnings.none { it.stage == EpubStage.TOC && "NCX" in it.message })
    }

    @Test
    fun `rejects empty and non-zip input as values, not exceptions`() {
        assertTrue(parser.parse(ByteArray(0)) is EpubParseResult.Malformed)
        assertTrue(parser.parse("not an epub".toByteArray()) is EpubParseResult.Malformed)
    }

    @Test
    fun `malformed opf reports the package stage`() {
        val result = parser.parse(
            TestEpub.build(opf = "<package>"),
        )

        val malformed = result as EpubParseResult.Malformed
        assertTrue(malformed.reason.contains("package"))
        assertTrue(malformed.cause != null)
    }

    @Test
    fun `a broken chapter degrades to a warning and keeps the book readable`() {
        val result = parser.parse(
            TestEpub.simpleBook(chapterBody = "<p>unclosed"),
        ) as EpubParseResult.Success

        val chapter = result.publication.chapters.single()
        assertNull(chapter.document)
        assertTrue(result.warnings.any {
            it.stage == EpubStage.CONTENT && "unparseable chapter" in it.message
        })
        assertTrue(result.publication.toc.isNotEmpty())
    }

    @Test
    fun `parses a deliberately messy non-standard epub`() {
        val metadata = """
            <x:title xmlns:x="http://purl.org/dc/elements/1.1/">Messy Book</x:title>
            <x:creator xmlns:x="http://purl.org/dc/elements/1.1/">Messy Author</x:creator>
            <x:identifier xmlns:x="http://purl.org/dc/elements/1.1/" id="uid">messy</x:identifier>
        """.trimIndent()
        val opf = TestEpub.opf(
            version = "3.0",
            metadata = metadata,
            manifest = """
                <item id="ch1" href="text/ch%201.xhtml" media-type="application/xhtml+xml"/>
                <item id="missing" href="missing.xhtml" media-type="application/xhtml+xml"/>
                <item id="cover" href="images/cover.jpg" media-type="image/jpeg"/>
            """.trimIndent(),
            spine = """
                <itemref idref="ch1"/>
                <itemref idref="missing"/>
                <itemref idref="ghost"/>
            """.trimIndent(),
        )
        val bytes = TestEpub.build(
            opf = opf,
            containerXml = TestEpub.container("oebps/CONTENT.opf"),
            files = mapOf(
                "OEBPS/text/ch 1.xhtml" to TestEpub.chapter(
                    title = "Messy Chapter",
                    body = "<p>Body &amp; soul.</p>",
                ),
            ),
            binaryFiles = mapOf("OEBPS/images/cover.jpg" to byteArrayOf(1, 2, 3)),
        )

        val result = parser.parse(bytes) as EpubParseResult.Success
        val publication = result.publication

        assertEquals("Messy Book", publication.metadata.title)
        assertEquals("Messy Author", publication.metadata.authors.single())
        // The spine slot for the missing file is preserved with a null document, so reading
        // position does not silently shift; the readable chapter still parses normally.
        assertEquals(2, publication.chapters.size)
        assertEquals("OEBPS/text/ch 1.xhtml", publication.chapters.first().href)
        assertNotNull(publication.chapters.first().document)
        assertNull(publication.chapters.last().document)
        assertNotNull(publication.cover)
        assertTrue(result.warnings.any { it.stage == EpubStage.MANIFEST })
        assertTrue(result.warnings.any { it.stage == EpubStage.SPINE })
        assertTrue(result.warnings.any { it.stage == EpubStage.CONTENT })
        assertTrue(result.warnings.any { it.stage == EpubStage.TOC })
    }

    @Test
    fun `truncated archives never throw`() {
        for (book in CORPUS) {
            val bytes = resource(book.file)
            val cuts = setOf(0, 1, 16, bytes.size / 2, bytes.size - 1)
                .filter { it in 0..bytes.size }
            for (cut in cuts) {
                // The contract is "always a value"; whether a truncated zip still parses is not
                // important, only that no exception escapes.
                parser.parse(bytes.copyOf(cut))
            }
        }
    }

    @Test
    fun `parsing is repeatable and does not retain cross-book state`() {
        val bytes = resource("alice-epub3.epub")
        val first = parser.parse(bytes) as EpubParseResult.Success
        val second = parser.parse(bytes) as EpubParseResult.Success

        assertEquals(first.publication.metadata.title, second.publication.metadata.title)
        assertEquals(first.publication.chapters.size, second.publication.chapters.size)
        assertEquals(first.publication.toc.map { it.title }, second.publication.toc.map { it.title })
    }

    @Test
    fun `corpus content references resolve to real archive entries`() {
        val reports = CORPUS.mapNotNull { book ->
            val success = parser.parse(resource(book.file)) as EpubParseResult.Success
            val warnings = success.warnings.filter { it.stage == EpubStage.CONTENT }
            if (warnings.isEmpty()) {
                null
            } else {
                "${book.file}: ${warnings.joinToString { it.message }}"
            }
        }

        assertTrue(reports.joinToString("\n"), reports.isEmpty())
    }

    @Test
    fun fileBackedParserMatchesCorpusAndHandlesTruncatedInput() {
        val archive = java.io.File.createTempFile("corpus-", ".epub")
        try {
            for (book in CORPUS) {
                val bytes = resource(book.file)
                archive.writeBytes(bytes)
                val expected = (parser.parse(bytes) as EpubParseResult.Success).publication
                val actual = (parser.parse(archive) as EpubParseResult.Success).publication
                assertEquals(expected.metadata, actual.metadata)
                assertEquals(expected.chapters, actual.chapters)
                assertEquals(expected.toc, actual.toc)
                org.junit.Assert.assertArrayEquals(expected.cover?.bytes, actual.cover?.bytes)
            }
            archive.writeBytes(byteArrayOf(80, 75, 3, 4))
            assertTrue(parser.parse(archive) is EpubParseResult.Malformed)
        } finally {
            archive.delete()
        }
    }

    @Test
    fun readerCanSkipCoverBytesWithoutChangingTheReadingContent() {
        val archive = java.io.File.createTempFile("reader-", ".epub")
        try {
            archive.writeBytes(resource("frankenstein-epub3.epub"))
            val imported = parser.parse(archive) as EpubParseResult.Success
            val reading = parser.parse(archive, loadCover = false) as EpubParseResult.Success
            assertNotNull(imported.publication.cover?.bytes)
            assertNull(reading.publication.cover)
            assertEquals(imported.publication.copy(cover = null), reading.publication)
            assertEquals(imported.warnings, reading.warnings)
        } finally {
            archive.delete()
        }
    }

    private fun resource(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/corpus/$name")) {
            "Missing test corpus resource: $name"
        }.use { it.readBytes() }

    private data class CorpusBook(
        val file: String,
        val title: String,
        val version: String,
        val expectAuthors: Boolean = true,
    )

    private companion object {
        val STRUCTURAL_STAGES = setOf(
            EpubStage.ARCHIVE,
            EpubStage.CONTAINER,
            EpubStage.PACKAGE,
            EpubStage.MANIFEST,
            EpubStage.SPINE,
        )

        val CORPUS = listOf(
            CorpusBook(
                "alice-epub2.epub",
                "Alice's Adventures in Wonderland",
                "2.0",
            ),
            CorpusBook("time-machine-epub2.epub", "The Time Machine", "2.0"),
            CorpusBook(
                "jekyll-hyde-epub2.epub",
                "The strange case of Dr. Jekyll and Mr. Hyde",
                "2.0",
            ),
            CorpusBook(
                "christmas-carol-epub2.epub",
                "A Christmas Carol in Prose; Being a Ghost Story of Christmas",
                "2.0",
            ),
            CorpusBook("art-of-war-epub2.epub", "The Art of War", "2.0"),
            CorpusBook("yellow-wallpaper-epub2.epub", "The Yellow Wallpaper", "2.0"),
            CorpusBook(
                "alice-epub3.epub",
                "Alice's Adventures in Wonderland",
                "3.0",
            ),
            CorpusBook(
                "frankenstein-epub3.epub",
                "Frankenstein; or, The modern Prometheus",
                "3.0",
            ),
            CorpusBook("childrens-literature-epub3.epub", "Children's Literature", "3.0"),
            CorpusBook("wasteland-epub3.epub", "The Waste Land", "3.0"),
            CorpusBook("hefty-water-epub3.epub", "Hefty Water", "3.0", expectAuthors = false),
        )
    }
}
