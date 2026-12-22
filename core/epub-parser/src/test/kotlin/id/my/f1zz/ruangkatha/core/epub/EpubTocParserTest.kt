package id.my.f1zz.ruangkatha.core.epub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubTocParserTest {

    private val parser = DefaultEpubParser()

    @Test
    fun `builds a nested NAV tree and resolves links relative to the nav document`() {
        val nav = navDocument(
            """
            <ol>
              <li>
                <a href="../text/ch1.xhtml#start">One</a>
                <ol><li><a href="../text/ch2.xhtml">Two</a></li></ol>
              </li>
            </ol>
            """.trimIndent(),
        )
        val result = parseBook(navHref = "OEBPS/nav/nav.xhtml", navContent = nav).publication

        assertEquals(1, result.toc.size)
        val one = result.toc.single()
        assertEquals("One", one.title)
        assertEquals("OEBPS/text/ch1.xhtml", one.href)
        assertEquals("start", one.fragment)
        assertEquals("Two", one.children.single().title)
        assertEquals("OEBPS/text/ch2.xhtml", one.children.single().href)
    }

    @Test
    fun `NAV wins over NCX when both exist`() {
        val nav = navDocument(
            """<ol><li><a href="../text/ch1.xhtml">From NAV</a></li></ol>""",
        )
        val ncx = ncxDocument(
            """<navPoint><navLabel><text>From NCX</text></navLabel>
               <content src="../text/ch1.xhtml"/></navPoint>""",
        )
        val result = parseBook(
            navHref = "OEBPS/nav/nav.xhtml",
            navContent = nav,
            ncxHref = "OEBPS/nav/toc.ncx",
            ncxContent = ncx,
        ).publication

        assertEquals("From NAV", result.toc.single().title)
    }

    @Test
    fun `falls back to NCX when the NAV is malformed`() {
        val ncx = ncxDocument(
            """
            <navPoint>
              <navLabel><text>One</text></navLabel>
              <content src="../text/ch1.xhtml#c1"/>
              <navPoint>
                <navLabel><text>Two</text></navLabel>
                <content src="../text/ch2.xhtml"/>
              </navPoint>
            </navPoint>
            """.trimIndent(),
        )
        val success = parseBook(
            navHref = "OEBPS/nav/nav.xhtml",
            navContent = "<nav>",
            ncxHref = "OEBPS/nav/toc.ncx",
            ncxContent = ncx,
        )
        val result = success.publication

        val one = result.toc.single()
        assertEquals("One", one.title)
        assertEquals("OEBPS/text/ch1.xhtml", one.href)
        assertEquals("c1", one.fragment)
        assertEquals("Two", one.children.single().title)
        assertTrue(success.warnings.any { it.stage == EpubStage.TOC })
    }

    @Test
    fun `synthesizes a TOC from chapter titles when NAV and NCX are absent`() {
        val success = parseBook()
        val result = success.publication

        assertEquals(listOf("Chapter One", "Chapter Two"), result.toc.map { it.title })
        assertEquals(
            listOf("OEBPS/text/ch1.xhtml", "OEBPS/text/ch2.xhtml"),
            result.toc.map { it.href },
        )
        assertTrue(success.warnings.any { it.stage == EpubStage.TOC })
    }

    @Test
    fun `uses headings and numbered sections for repeated document titles without navigation`() {
        val result = parseBook(
            first = TestEpub.chapter(title = "A shared title", body = "<h1>The beginning</h1>"),
            second = TestEpub.chapter(title = "A shared title"),
        )
        assertEquals(listOf("The beginning", "Section 2"), result.publication.toc.map { it.title })
    }

    private fun parseBook(
        navHref: String? = null,
        navContent: String? = null,
        ncxHref: String? = null,
        ncxContent: String? = null,
        first: String = TestEpub.chapter(title = "Chapter One"),
        second: String = TestEpub.chapter(title = "Chapter Two"),
    ): EpubParseResult.Success {
        val manifest = buildString {
            append("""<item id="ch1" href="text/ch1.xhtml" media-type="application/xhtml+xml"/>""")
            append("""<item id="ch2" href="text/ch2.xhtml" media-type="application/xhtml+xml"/>""")
            if (navHref != null) {
                append(
                    """<item id="nav" href="${navHref.removePrefix("OEBPS/")}"
                        media-type="application/xhtml+xml" properties="nav"/>""",
                )
            }
            if (ncxHref != null) {
                append(
                    """<item id="ncx" href="${ncxHref.removePrefix("OEBPS/")}"
                        media-type="application/x-dtbncx+xml"/>""",
                )
            }
        }
        val spineAttributes = if (ncxHref != null) "toc=\"ncx\"" else ""
        val opf = TestEpub.opf(
            manifest = manifest,
            spine = """
                <itemref idref="ch1"/>
                <itemref idref="ch2"/>
            """.trimIndent(),
            spineAttributes = spineAttributes,
        )
        val files = buildMap {
            put("OEBPS/text/ch1.xhtml", first)
            put("OEBPS/text/ch2.xhtml", second)
            if (navHref != null && navContent != null) put(navHref, navContent)
            if (ncxHref != null && ncxContent != null) put(ncxHref, ncxContent)
        }
        return parser.parse(TestEpub.build(opf = opf, files = files)) as EpubParseResult.Success
    }

    private fun navDocument(list: String): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<html xmlns=\"http://www.w3.org/1999/xhtml\"\n")
        append("      xmlns:epub=\"http://www.idpf.org/2007/ops\">\n")
        append("  <head><title>Contents</title></head>\n")
        append("  <body><nav epub:type=\"toc\">$list</nav></body>\n")
        append("</html>")
    }

    private fun ncxDocument(navPoints: String): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<ncx xmlns=\"http://www.daisy.org/z3986/2005/ncx/\" version=\"2005-1\">\n")
        append("  <navMap>$navPoints</navMap>\n")
        append("</ncx>")
    }
}
