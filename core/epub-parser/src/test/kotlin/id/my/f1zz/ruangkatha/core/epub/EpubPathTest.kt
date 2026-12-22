package id.my.f1zz.ruangkatha.core.epub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubPathTest {

    @Test
    fun `resolves relative to the containing document`() {
        val resolved = EpubPath.resolve(
            baseDocument = "OEBPS/text/chapter1.xhtml",
            rawHref = "../images/plate%201.png",
        )

        assertEquals(
            Href.Internal("OEBPS/images/plate 1.png", null),
            resolved,
        )
    }

    @Test
    fun `keeps fragments and ignores queries`() {
        assertEquals(
            Href.Internal("OEBPS/chapter1.xhtml", "note-1"),
            EpubPath.resolve("OEBPS/chapter1.xhtml", "chapter1.xhtml?x=1#note-1"),
        )
        assertEquals(
            Href.Internal("OEBPS/chapter1.xhtml", "note-1"),
            EpubPath.resolve("OEBPS/chapter1.xhtml", "#note-1"),
        )
    }

    @Test
    fun `treats schemes and protocol-relative URLs as external`() {
        assertTrue(EpubPath.resolve("a.xhtml", "https://example.com/x") is Href.External)
        assertTrue(EpubPath.resolve("a.xhtml", "mailto:a@example.com") is Href.External)
        assertTrue(EpubPath.resolve("a.xhtml", "//cdn.example.com/x.png") is Href.External)
    }

    @Test
    fun `refuses to climb above the archive root`() {
        assertNull(EpubPath.resolve("OEBPS/a.xhtml", "../../../etc/passwd"))
        assertNull(EpubPath.normalizeEntry("../outside.xml"))
    }

    @Test
    fun `normalizes duplicate separators and dot segments`() {
        assertEquals(
            "OEBPS/images/a.png",
            EpubPath.normalizeEntry("./OEBPS//images/./a.png"),
        )
        assertEquals(
            "OEBPS/a.xhtml",
            EpubPath.resolve("OEBPS/text/chapter.xhtml", "../a.xhtml")?.let {
                (it as Href.Internal).path
            },
        )
    }

    @Test
    fun `keeps a fragment on an NCX-style source`() {
        assertEquals(
            Href.Internal("OEBPS/8620333367427747180_11-h-1.htm.html", "pgepubid00003"),
            EpubPath.resolve(
                "OEBPS/toc.ncx",
                "8620333367427747180_11-h-1.htm.html#pgepubid00003",
            ),
        )
    }

    @Test
    fun `folds case and unicode form for archive lookups`() {
        assertEquals(EpubPath.fold("OEBPS/ÉCLAIR.XHTML"), EpubPath.fold("oebps/éclair.xhtml"))
    }
}
