package id.my.f1zz.ruangkatha.core.epub

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Builds small, deterministic EPUB archives for unit tests. */
internal object TestEpub {

    const val DEFAULT_OPF_PATH = "OEBPS/content.opf"

    const val DEFAULT_METADATA = """
        <dc:title>Test Book</dc:title>
        <dc:creator>Test Author</dc:creator>
        <dc:identifier id="uid">test-id</dc:identifier>
        <dc:language>en</dc:language>
    """

    fun build(
        opf: String,
        opfPath: String = DEFAULT_OPF_PATH,
        containerXml: String = container(opfPath),
        files: Map<String, String> = emptyMap(),
        binaryFiles: Map<String, ByteArray> = emptyMap(),
        includeMimetype: Boolean = true,
        includeContainer: Boolean = true,
        extraEntries: Map<String, ByteArray> = emptyMap(),
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            if (includeMimetype) {
                zip.putNextEntry(ZipEntry("mimetype").apply { method = ZipEntry.STORED }.also {
                    val bytes = "application/epub+zip".toByteArray()
                    it.size = bytes.size.toLong()
                    it.compressedSize = bytes.size.toLong()
                    it.crc = java.util.zip.CRC32().also { crc -> crc.update(bytes) }.value
                })
                zip.write("application/epub+zip".toByteArray())
                zip.closeEntry()
            }
            if (includeContainer) {
                write(zip, "META-INF/container.xml", containerXml.toByteArray())
            }
            write(zip, opfPath, opf.toByteArray())
            files.forEach { (path, text) -> write(zip, path, text.toByteArray()) }
            binaryFiles.forEach { (path, bytes) -> write(zip, path, bytes) }
            extraEntries.forEach { (path, bytes) -> write(zip, path, bytes) }
        }
        return out.toByteArray()
    }

    fun container(opfPath: String = DEFAULT_OPF_PATH): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<container version=\"1.0\"\n")
        append("    xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\">\n")
        append("  <rootfiles>\n")
        append("    <rootfile full-path=\"$opfPath\"")
        append(" media-type=\"application/oebps-package+xml\"/>\n")
        append("  </rootfiles>\n")
        append("</container>")
    }

    /** A one-chapter book; enough for container, spine and content tests. */
    fun simpleBook(
        version: String = "3.0",
        chapterTitle: String = "Chapter One",
        chapterBody: String = "<p>Hello world.</p>",
        chapterPath: String = "ch1.xhtml",
        extraManifest: String = "",
        extraSpine: String = "",
        metadata: String = DEFAULT_METADATA,
        files: Map<String, String> = emptyMap(),
        binaryFiles: Map<String, ByteArray> = emptyMap(),
    ): ByteArray {
        val opf = opf(
            version = version,
            metadata = metadata,
            manifest = """
                <item id="ch1" href="$chapterPath" media-type="application/xhtml+xml"/>
                $extraManifest
            """.trimIndent(),
            spine = """
                <itemref idref="ch1"/>
                $extraSpine
            """.trimIndent(),
        )
        val chapter = chapter(title = chapterTitle, body = chapterBody)
        return build(
            opf = opf,
            files = mapOf("OEBPS/$chapterPath" to chapter) + files,
            binaryFiles = binaryFiles,
        )
    }

    fun simpleOpf(): String = opf(
        manifest = """<item id="ch1" href="ch1.xhtml" media-type="application/xhtml+xml"/>""",
        spine = """<itemref idref="ch1"/>""",
    )

    fun opf(
        version: String = "3.0",
        metadata: String = """
            <dc:title>Test Book</dc:title>
            <dc:creator>Test Author</dc:creator>
            <dc:identifier id="uid">test-id</dc:identifier>
            <dc:language>en</dc:language>
        """.trimIndent(),
        manifest: String,
        spine: String,
        uniqueIdentifier: String = "uid",
        spineAttributes: String = "",
    ): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<package xmlns=\"http://www.idpf.org/2007/opf\"\n")
        append("    xmlns:dc=\"http://purl.org/dc/elements/1.1/\"\n")
        append("    version=\"$version\" unique-identifier=\"$uniqueIdentifier\">\n")
        append("  <metadata>$metadata</metadata>\n")
        append("  <manifest>$manifest</manifest>\n")
        append("  <spine $spineAttributes>$spine</spine>\n")
        append("</package>")
    }

    fun chapter(
        title: String = "Chapter",
        body: String = "<p>Hello world.</p>",
        head: String = "",
    ): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<html xmlns=\"http://www.w3.org/1999/xhtml\">\n")
        append("  <head><title>$title</title>$head</head>\n")
        append("  <body>$body</body>\n")
        append("</html>")
    }

    private fun write(zip: ZipOutputStream, path: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(bytes)
        zip.closeEntry()
    }
}
