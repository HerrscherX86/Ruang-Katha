package id.my.f1zz.ruangkatha.core.epub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubPackageParserTest {

    @Test
    fun `reads Dublin Core metadata by namespace, not by prefix`() {
        val metadata = """
            <x:title xmlns:x="http://purl.org/dc/elements/1.1/">The Book</x:title>
            <x:creator xmlns:x="http://purl.org/dc/elements/1.1/">A. Author</x:creator>
            <x:publisher xmlns:x="http://purl.org/dc/elements/1.1/">Publisher</x:publisher>
            <x:description xmlns:x="http://purl.org/dc/elements/1.1/">A description.</x:description>
            <x:language xmlns:x="http://purl.org/dc/elements/1.1/">en</x:language>
            <x:identifier xmlns:x="http://purl.org/dc/elements/1.1/" id="uid">book-id</x:identifier>
            <x:subject xmlns:x="http://purl.org/dc/elements/1.1/">Fiction</x:subject>
            <x:date xmlns:x="http://purl.org/dc/elements/1.1/">2020-01-01</x:date>
        """.trimIndent()

        val packageDocument = parse(packageWith(metadata = metadata))

        assertEquals("The Book", packageDocument.metadata.title)
        assertEquals(listOf("A. Author"), packageDocument.metadata.authors)
        assertEquals("Publisher", packageDocument.metadata.publisher)
        assertEquals("A description.", packageDocument.metadata.description)
        assertEquals("en", packageDocument.metadata.language)
        assertEquals("book-id", packageDocument.metadata.identifier)
        assertEquals(listOf("Fiction"), packageDocument.metadata.subjects)
        assertEquals("2020-01-01", packageDocument.metadata.published)
    }

    @Test
    fun `manifest hrefs resolve relative to the opf directory`() {
        val opfPath = "OEBPS/package/content.opf"
        val packageDocument = parse(
            opf = TestEpub.opf(
                manifest = """
                    <item id="ch1" href="../text/ch1.xhtml"
                        media-type="application/xhtml+xml"/>
                """.trimIndent(),
                spine = """<itemref idref="ch1"/>""",
            ),
            opfPath = opfPath,
            files = mapOf("OEBPS/text/ch1.xhtml" to TestEpub.chapter()),
        )

        assertEquals("OEBPS/text/ch1.xhtml", packageDocument.manifest.single().href)
    }

    @Test
    fun `spine preserves order and linear flags`() {
        val packageDocument = parse(
            TestEpub.opf(
                manifest = """
                    <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="c2" href="c2.xhtml" media-type="application/xhtml+xml"/>
                    <item id="c3" href="c3.xhtml" media-type="application/xhtml+xml"/>
                """.trimIndent(),
                spine = """
                    <itemref idref="c2" linear="no"/>
                    <itemref idref="c1"/>
                    <itemref idref="c3" linear="yes"/>
                """.trimIndent(),
            ),
            files = mapOf(
                "OEBPS/c1.xhtml" to TestEpub.chapter(),
                "OEBPS/c2.xhtml" to TestEpub.chapter(),
                "OEBPS/c3.xhtml" to TestEpub.chapter(),
            ),
        )

        assertEquals(listOf("c2", "c1", "c3"), packageDocument.spine.map { it.idref })
        assertEquals(listOf(false, true, true), packageDocument.spine.map { it.linear })
    }

    @Test
    fun `unknown spine idref is a warning, not a failure`() {
        val packageDocument = parse(
            TestEpub.opf(
                manifest = """<item id="c1" href="c1.xhtml"
                    media-type="application/xhtml+xml"/>""",
                spine = """
                    <itemref idref="missing"/>
                    <itemref idref="c1"/>
                """.trimIndent(),
            ),
            files = mapOf("OEBPS/c1.xhtml" to TestEpub.chapter()),
        )

        assertEquals(listOf("c1"), packageDocument.spine.map { it.idref })
        assertTrue(packageDocument.warnings.any { it.stage == EpubStage.SPINE })
    }

    @Test
    fun `empty spine is fatal`() {
        val bytes = TestEpub.build(
            opf = TestEpub.opf(
                manifest = """<item id="c1" href="c1.xhtml"
                    media-type="application/xhtml+xml"/>""",
                spine = "",
            ),
            files = mapOf("OEBPS/c1.xhtml" to TestEpub.chapter()),
        )
        val archive = EpubArchive.open(bytes)

        val error = assertThrows(EpubParseException::class.java) {
            EpubPackageParser.parse(archive, TestEpub.DEFAULT_OPF_PATH)
        }
        assertEquals(EpubStage.SPINE, error.stage)
    }

    @Test
    fun `cover cascade prefers cover-image over meta, heuristic and first image`() {
        val packageDocument = parse(
            coverBook(
                manifestExtra = """
                    <item id="cover-image" href="cover-image.jpg" media-type="image/jpeg"
                        properties="cover-image"/>
                    <item id="meta-cover" href="meta-cover.jpg" media-type="image/jpeg"/>
                    <item id="cover-heuristic" href="cover-heuristic.jpg"
                        media-type="image/jpeg"/>
                    <item id="first-image" href="first-image.jpg" media-type="image/jpeg"/>
                """.trimIndent(),
                metaCoverId = "meta-cover",
            ),
            binaryFiles = allCoverImages(),
        )

        assertEquals("cover-image", packageDocument.cover?.id)
    }

    @Test
    fun `cover cascade falls back to the EPUB 2 meta cover`() {
        val packageDocument = parse(
            coverBook(
                manifestExtra = """
                    <item id="meta-cover" href="meta-cover.jpg" media-type="image/jpeg"/>
                    <item id="first-image" href="first-image.jpg" media-type="image/jpeg"/>
                """.trimIndent(),
                metaCoverId = "meta-cover",
            ),
            binaryFiles = allCoverImages(),
        )

        assertEquals("meta-cover", packageDocument.cover?.id)
    }

    @Test
    fun `cover cascade falls back to a filename heuristic`() {
        val packageDocument = parse(
            coverBook(
                manifestExtra = """
                    <item id="img7" href="my-cover.jpg" media-type="image/jpeg"/>
                    <item id="first-image" href="first-image.jpg" media-type="image/jpeg"/>
                """.trimIndent(),
            ),
            binaryFiles = allCoverImages(),
        )

        assertEquals("img7", packageDocument.cover?.id)
    }

    @Test
    fun `cover cascade falls back to the first image`() {
        val packageDocument = parse(
            coverBook(
                manifestExtra = """
                    <item id="first-image" href="first-image.jpg" media-type="image/jpeg"/>
                """.trimIndent(),
            ),
            binaryFiles = allCoverImages(),
        )

        assertEquals("first-image", packageDocument.cover?.id)
    }

    @Test
    fun `cover cascade skips a declared candidate with a missing file`() {
        val packageDocument = parse(
            coverBook(
                manifestExtra = """
                    <item id="missing-cover" href="missing.jpg" media-type="image/jpeg"
                        properties="cover-image"/>
                    <item id="real" href="first-image.jpg" media-type="image/jpeg"/>
                """.trimIndent(),
            ),
            binaryFiles = allCoverImages(),
        )

        assertEquals("real", packageDocument.cover?.id)
        assertTrue(packageDocument.warnings.any { it.stage == EpubStage.COVER })
    }

    @Test
    fun `finds nav and ncx pointers`() {
        val packageDocument = parse(
            TestEpub.opf(
                manifest = """
                    <item id="ch1" href="ch1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml"
                        properties="nav"/>
                    <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                """.trimIndent(),
                spine = """<itemref idref="ch1"/>""",
                spineAttributes = "toc=\"ncx\"",
            ),
            files = mapOf(
                "OEBPS/ch1.xhtml" to TestEpub.chapter(),
                "OEBPS/nav.xhtml" to TestEpub.chapter(),
                "OEBPS/toc.ncx" to "<ncx/>",
            ),
        )

        assertEquals("OEBPS/nav.xhtml", packageDocument.navHref)
        assertEquals("OEBPS/toc.ncx", packageDocument.ncxHref)
    }

    @Test
    fun `duplicate manifest ids and missing files warn`() {
        val packageDocument = parse(
            TestEpub.opf(
                manifest = """
                    <item id="ch1" href="ch1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="ch1" href="duplicate.xhtml" media-type="application/xhtml+xml"/>
                    <item id="missing" href="missing.xhtml" media-type="application/xhtml+xml"/>
                """.trimIndent(),
                spine = """<itemref idref="ch1"/>""",
            ),
            files = mapOf("OEBPS/ch1.xhtml" to TestEpub.chapter()),
        )

        assertEquals(2, packageDocument.manifest.size)
        assertTrue(packageDocument.warnings.any {
            it.stage == EpubStage.MANIFEST && "Duplicate" in it.message
        })
        assertTrue(packageDocument.warnings.any {
            it.stage == EpubStage.MANIFEST && "missing file" in it.message
        })
    }

    @Test
    fun `metadata without a namespace still yields a title`() {
        val opf = """
            <?xml version="1.0" encoding="UTF-8"?>
            <package version="2.0" unique-identifier="uid">
              <metadata>
                <title>Bare Title</title>
                <creator>Bare Author</creator>
                <identifier id="uid">bare-id</identifier>
              </metadata>
              <manifest>
                <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>
              </manifest>
              <spine><itemref idref="c1"/></spine>
            </package>
        """.trimIndent()

        val packageDocument = parse(opf, files = mapOf("OEBPS/c1.xhtml" to TestEpub.chapter()))

        assertEquals("Bare Title", packageDocument.metadata.title)
        assertEquals(listOf("Bare Author"), packageDocument.metadata.authors)
    }

    private fun parse(
        opf: String,
        opfPath: String = TestEpub.DEFAULT_OPF_PATH,
        files: Map<String, String> = emptyMap(),
        binaryFiles: Map<String, ByteArray> = emptyMap(),
    ): EpubPackage {
        val bytes = TestEpub.build(
            opf = opf,
            opfPath = opfPath,
            files = files,
            binaryFiles = binaryFiles,
        )
        return EpubPackageParser.parse(EpubArchive.open(bytes), opfPath)
    }

    private fun packageWith(metadata: String): String = TestEpub.opf(
        metadata = metadata,
        manifest = """<item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
        spine = """<itemref idref="c1"/>""",
    )

    private fun coverBook(manifestExtra: String, metaCoverId: String? = null): String {
        val meta = metaCoverId?.let { """<meta name="cover" content="$it"/>""" }.orEmpty()
        return TestEpub.opf(
            metadata = TestEpub.DEFAULT_METADATA + meta,
            manifest = """
                <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>
                $manifestExtra
            """.trimIndent(),
            spine = """<itemref idref="c1"/>""",
        )
    }

    private fun allCoverImages(): Map<String, ByteArray> = mapOf(
        "OEBPS/cover-image.jpg" to byteArrayOf(1),
        "OEBPS/meta-cover.jpg" to byteArrayOf(2),
        "OEBPS/cover-heuristic.jpg" to byteArrayOf(3),
        "OEBPS/my-cover.jpg" to byteArrayOf(4),
        "OEBPS/first-image.jpg" to byteArrayOf(5),
        "OEBPS/c1.xhtml" to ByteArray(0),
    )
}
