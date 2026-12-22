package id.my.f1zz.ruangkatha.core.epub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class EpubContainerParserTest {

    @Test
    fun `reads the package path from container xml`() {
        val archive = EpubArchive.open(TestEpub.simpleBook())

        val container = EpubContainerParser.parse(archive)

        assertEquals(TestEpub.DEFAULT_OPF_PATH, container.opfPath)
        assertTrue(container.warnings.isEmpty())
    }

    @Test
    fun `missing container is fatal`() {
        val bytes = TestEpub.build(
            opf = TestEpub.simpleOpf(),
            includeContainer = false,
        )

        val error = assertThrows(EpubParseException::class.java) {
            EpubContainerParser.parse(EpubArchive.open(bytes))
        }
        assertEquals(EpubStage.CONTAINER, error.stage)
    }

    @Test
    fun `malformed container xml is reported as a container failure`() {
        val bytes = TestEpub.build(
            opf = TestEpub.simpleOpf(),
            containerXml = "<container><rootfiles>",
        )

        val error = assertThrows(EpubParseException::class.java) {
            EpubContainerParser.parse(EpubArchive.open(bytes))
        }
        assertEquals(EpubStage.CONTAINER, error.stage)
    }

    @Test
    fun `missing opf file is fatal`() {
        val bytes = TestEpub.build(
            opf = TestEpub.simpleOpf(),
            containerXml = TestEpub.container("OEBPS/does-not-exist.opf"),
        )

        val error = assertThrows(EpubParseException::class.java) {
            EpubContainerParser.parse(EpubArchive.open(bytes))
        }
        assertEquals(EpubStage.CONTAINER, error.stage)
        assertTrue(error.message.orEmpty().contains("does-not-exist.opf"))
    }

    @Test
    fun `opf lookup tolerates case mismatches`() {
        val bytes = TestEpub.build(
            opf = TestEpub.simpleOpf(),
            containerXml = TestEpub.container("oebps/CONTENT.opf"),
        )

        val container = EpubContainerParser.parse(EpubArchive.open(bytes))

        assertEquals("OEBPS/content.opf", container.opfPath)
    }

    @Test
    fun `multiple rootfiles warn but pick the opf media type`() {
        val containerXml = """
            <?xml version="1.0"?>
            <container version="1.0"
                xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
              <rootfiles>
                <rootfile full-path="OEBPS/other.xml" media-type="application/xml"/>
                <rootfile full-path="OEBPS/content.opf"
                    media-type="application/oebps-package+xml"/>
              </rootfiles>
            </container>
        """.trimIndent()
        val bytes = TestEpub.build(
            opf = TestEpub.simpleOpf(),
            containerXml = containerXml,
            files = mapOf("OEBPS/other.xml" to "<other/>"),
        )

        val container = EpubContainerParser.parse(EpubArchive.open(bytes))

        assertEquals("OEBPS/content.opf", container.opfPath)
        assertTrue(container.warnings.any { it.stage == EpubStage.CONTAINER })
    }
}
