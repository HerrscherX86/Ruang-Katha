package id.my.f1zz.bacawok.core.epub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class EpubContentParserTest {

    @Test
    fun `extracts block structure and inline styling`() {
        val result = parseChapter(
            body = """
                <h1 id="top">Title</h1>
                <p>First <b>bold</b> and <i>italic</i>.</p>
                <blockquote><p>Quoted.</p></blockquote>
                <ul>
                  <li>One</li>
                  <li>Two<ol><li>Nested</li></ol></li>
                </ul>
                <pre>line 1
line 2</pre>
                <hr/>
            """.trimIndent(),
        )

        val blocks = result.document.blocks
        val heading = blocks.filterIsInstance<EpubBlock.Heading>().single()
        assertEquals(1, heading.level)
        assertEquals("top", heading.id)
        assertEquals("Title", heading.inlines.text())

        val paragraph = blocks.filterIsInstance<EpubBlock.Paragraph>()
            .first { it.inlines.text().startsWith("First") }
        assertEquals("First bold and italic.", paragraph.inlines.text())
        assertTrue(paragraph.inlines.any { it is EpubInline.Text && it.style.bold })
        assertTrue(paragraph.inlines.any { it is EpubInline.Text && it.style.italic })

        assertTrue(blocks.filterIsInstance<EpubBlock.Paragraph>().any { it.quote })
        assertTrue(blocks.filterIsInstance<EpubBlock.Preformatted>().single().text.contains("\n"))
        assertTrue(blocks.any { it is EpubBlock.Separator })

        val items = blocks.filterIsInstance<EpubBlock.ListItem>()
        assertEquals(listOf(false, false, true), items.map { it.ordered })
        assertEquals(listOf(1, 2, 1), items.map { it.index })
        assertEquals(listOf("One", "Two", "Nested"), items.map { it.inlines.text() })
    }

    @Test
    fun `lifts a container id onto the first produced block`() {
        val result = parseChapter(
            body = """
                <div class="chapter" id="chapter-1">
                  <h2>Heading</h2>
                  <p>Text</p>
                </div>
            """.trimIndent(),
        )

        val heading = result.document.blocks.first() as EpubBlock.Heading
        assertEquals("chapter-1", heading.id)
        assertEquals("Heading", heading.inlines.text())
    }

    @Test
    fun `resolves links, images and stylesheets relative to the chapter`() {
        val result = parseChapter(
            body = """
                <p><a href="../other/ch2.xhtml#note">Next</a>
                   <a href="https://example.com">Web</a></p>
                <p><img src="../images/pic.png" alt="A picture"/></p>
            """.trimIndent(),
            head = """<link rel="stylesheet" href="../styles/main.css"/>""",
        )

        val links = result.document.blocks
            .filterIsInstance<EpubBlock.Paragraph>()
            .flatMap { it.inlines }
            .filterIsInstance<EpubInline.Text>()
            .mapNotNull { it.style.href }
        assertTrue(links.contains("OEBPS/other/ch2.xhtml#note"))
        assertTrue(links.contains("https://example.com"))

        val image = result.document.blocks
            .filterIsInstance<EpubBlock.Paragraph>()
            .flatMap { it.inlines }
            .filterIsInstance<EpubInline.Image>()
            .single()
        assertEquals("OEBPS/images/pic.png", image.href)
        assertEquals("A picture", image.alt)
        assertEquals("OEBPS/images/pic.png", result.document.images.single().href)
        assertEquals("OEBPS/styles/main.css", result.document.stylesheets.single().href)
    }

    @Test
    fun `decodes named HTML entities without loading the XHTML DTD`() {
        val result = parseChapter(
            body = """<p>Tom&nbsp;&amp;&nbsp;Jerry&mdash;fine &#8212; too</p>""",
        )

        val text = result.document.blocks.filterIsInstance<EpubBlock.Paragraph>().single().inlines.text()
        assertEquals("Tom & Jerry—fine — too", text)
    }

    @Test
    fun `decodes a UTF-16 document with a BOM`() {
        val source = """<?xml version="1.0" encoding="UTF-16"?><root>héllo</root>"""
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            source.toByteArray(StandardCharsets.UTF_16LE)

        assertEquals(source, EpubXml.decode(bytes))
    }

    @Test
    fun `malformed XHTML is reported as a content failure`() {
        val error = assertThrows(EpubParseException::class.java) {
            parseChapter(body = "<p>unclosed")
        }

        assertEquals(EpubStage.CONTENT, error.stage)
    }

    @Test
    fun `missing images and stylesheets are warnings`() {
        val result = parseChapter(
            body = """<p><img src="../images/pic.png" alt="Missing"/></p>""",
            head = """<link rel="stylesheet" href="../styles/missing.css"/>""",
            includeResources = false,
        )

        assertTrue(result.warnings.any { "Image is missing" in it.message })
        assertTrue(result.warnings.any { "Resource is missing" in it.message })
        assertTrue(result.document.images.single().href.endsWith("pic.png"))
    }

    @Test
    fun `external images are skipped with a warning`() {
        val result = parseChapter(
            body = """<p><img src="https://example.com/pic.png" alt="Remote"/></p>""",
        )

        assertTrue(result.document.blocks.none { it is EpubBlock.Image })
        assertTrue(result.document.images.isEmpty())
        assertTrue(result.warnings.any { "External image" in it.message })
    }

    @Test
    fun `table rows become readable paragraphs`() {
        val result = parseChapter(
            body = """
                <table>
                  <tr><th>Name</th><th>Value</th></tr>
                  <tr><td>A</td><td>1</td></tr>
                </table>
            """.trimIndent(),
        )

        val rows = result.document.blocks.filterIsInstance<EpubBlock.Paragraph>()
            .map { it.inlines.text() }
        assertEquals(listOf("Name | Value", "A | 1"), rows)
    }

    @Test
    fun `unknown inline elements keep their text`() {
        val result = parseChapter(
            body = """<p>a <span class="dropcap">b</span> <ruby>漢<rt>kan</rt></ruby> c</p>""",
        )

        val text = result.document.blocks.filterIsInstance<EpubBlock.Paragraph>().single().inlines.text()
        assertEquals("a b 漢 c", text)
        assertFalse(text.contains("kan"))
    }

    private fun parseChapter(
        body: String,
        head: String = "",
        includeResources: Boolean = true,
    ): ContentResult {
        val extraFiles = if (includeResources) {
            mapOf(
                "OEBPS/styles/main.css" to "body {}",
                "OEBPS/other/ch2.xhtml" to TestEpub.chapter(title = "Two"),
            )
        } else {
            emptyMap()
        }
        val binary = if (includeResources) {
            mapOf("OEBPS/images/pic.png" to byteArrayOf(1, 2, 3))
        } else {
            emptyMap()
        }
        val opf = TestEpub.opf(
            manifest = """
                <item id="ch1" href="text/ch1.xhtml" media-type="application/xhtml+xml"/>
                <item id="img" href="images/pic.png" media-type="image/png"/>
                <item id="css" href="styles/main.css" media-type="text/css"/>
            """.trimIndent(),
            spine = """<itemref idref="ch1"/>""",
        )
        val chapter = TestEpub.chapter(title = "Test Chapter", body = body, head = head)
        val bytes = TestEpub.build(
            opf = opf,
            files = mapOf("OEBPS/text/ch1.xhtml" to chapter) + extraFiles,
            binaryFiles = binary,
        )
        return EpubContentParser.parse(
            archive = EpubArchive.open(bytes),
            chapterHref = "OEBPS/text/ch1.xhtml",
            mediaType = "application/xhtml+xml",
            manifest = listOf(
                EpubManifestItem(
                    id = "ch1",
                    href = "OEBPS/text/ch1.xhtml",
                    mediaType = "application/xhtml+xml",
                ),
                EpubManifestItem(
                    id = "img",
                    href = "OEBPS/images/pic.png",
                    mediaType = "image/png",
                ),
                EpubManifestItem(
                    id = "css",
                    href = "OEBPS/styles/main.css",
                    mediaType = "text/css",
                ),
            ),
        )
    }

    private fun List<EpubInline>.text(): String = joinToString("") {
        when (it) {
            is EpubInline.Text -> it.text
            EpubInline.LineBreak -> "\n"
            is EpubInline.Image -> ""
        }
    }
}
