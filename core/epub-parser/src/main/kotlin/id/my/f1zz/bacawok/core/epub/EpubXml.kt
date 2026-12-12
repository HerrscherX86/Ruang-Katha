package id.my.f1zz.bacawok.core.epub

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.ErrorHandler
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.SAXParseException
import java.io.IOException
import java.io.StringReader
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Locale
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.parsers.ParserConfigurationException

/**
 * Defensive XML entry point for every EPUB document.
 *
 * External DTDs and entities are never loaded: an EPUB is untrusted input, and a content
 * document's DOCTYPE commonly points at `xhtml11.dtd` over the network. Named HTML entities are
 * rewritten to numeric references first (see [HtmlEntities]) because those declarations live in
 * the DTD we refuse to fetch.
 */
internal object EpubXml {

    private val XML_DECLARATION_ENCODING =
        Regex("""encoding\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    fun parse(bytes: ByteArray, stage: EpubStage, sourceLabel: String): Document {
        val source = rewriteNamedEntities(decode(bytes))
        if (source.isBlank()) {
            throw EpubParseException(stage, "Empty XML document: $sourceLabel")
        }
        val builder = try {
            newDocumentBuilder()
        } catch (exception: ParserConfigurationException) {
            throw EpubParseException(stage, "XML parser is unavailable", exception)
        }
        builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
        builder.setErrorHandler(StrictErrorHandler)
        return try {
            builder.parse(InputSource(StringReader(source)))
        } catch (exception: SAXException) {
            throw EpubParseException(
                stage,
                "Malformed XML in $sourceLabel: ${exception.message ?: "parse error"}",
                exception,
            )
        } catch (exception: IOException) {
            throw EpubParseException(stage, "Could not read XML in $sourceLabel", exception)
        }
    }

    fun decode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val (charset, offset) = detectCharset(bytes)
        val decoded = String(bytes, offset, bytes.size - offset, charset)
        return decoded.removePrefix("\uFEFF")
    }

    private fun detectCharset(bytes: ByteArray): Pair<Charset, Int> = when {
        bytes.startsWith(0x00, 0x00, 0xFE, 0xFF) -> utf32("UTF-32BE") to 4
        bytes.startsWith(0xFF, 0xFE, 0x00, 0x00) -> utf32("UTF-32LE") to 4
        bytes.startsWith(0xEF, 0xBB, 0xBF) -> StandardCharsets.UTF_8 to 3
        bytes.startsWith(0xFF, 0xFE) -> StandardCharsets.UTF_16LE to 2
        bytes.startsWith(0xFE, 0xFF) -> StandardCharsets.UTF_16BE to 2
        else -> {
            val sniff = String(bytes, 0, minOf(bytes.size, 256), StandardCharsets.ISO_8859_1)
            val declared = XML_DECLARATION_ENCODING.find(sniff)?.groupValues?.get(1)
            val charset = declared?.let {
                runCatching { Charset.forName(it) }.getOrNull()
            } ?: StandardCharsets.UTF_8
            charset to 0
        }
    }

    /**
     * Rewrites HTML named entities to numeric references, leaving CDATA and comments untouched.
     *
     * Numeric references and XML's predefined entities are passed through unchanged.
     */
    private fun rewriteNamedEntities(source: String): String {
        if ('&' !in source) return source
        val out = StringBuilder(source.length)
        var index = 0
        while (index < source.length) {
            when {
                source.startsWith("<![CDATA[", index) -> {
                    val end = source.indexOf("]]>", index + 9)
                    val stop = if (end < 0) source.length else end + 3
                    out.append(source, index, stop)
                    index = stop
                }

                source.startsWith("<!--", index) -> {
                    val end = source.indexOf("-->", index + 4)
                    val stop = if (end < 0) source.length else end + 3
                    out.append(source, index, stop)
                    index = stop
                }

                source[index] == '&' -> {
                    val semicolon = source.indexOf(';', index + 1)
                    val name = if (semicolon in (index + 2)..(index + 32)) {
                        source.substring(index + 1, semicolon)
                    } else {
                        null
                    }
                    if (name != null && name.all { it.isLetterOrDigit() } && name !in PREDEFINED) {
                        val codepoint = HtmlEntities.codepoint(name)
                        if (codepoint != null) {
                            out.append("&#").append(codepoint).append(';')
                            index = semicolon + 1
                            continue
                        }
                    }
                    out.append(source[index])
                    index++
                }

                else -> {
                    out.append(source[index])
                    index++
                }
            }
        }
        return out.toString()
    }

    private val PREDEFINED = setOf("amp", "lt", "gt", "quot", "apos")

    /** UTF-32 is not in [StandardCharsets], and it is vanishingly rare in EPUBs. */
    private fun utf32(name: String): Charset =
        runCatching { Charset.forName(name) }.getOrDefault(StandardCharsets.UTF_8)

    private fun ByteArray.startsWith(vararg prefix: Int): Boolean {
        if (size < prefix.size) return false
        return prefix.indices.all { (this[it].toInt() and 0xFF) == prefix[it] }
    }

    private fun newDocumentBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isXIncludeAware = false
        isExpandEntityReferences = true
        // FEATURE_SECURE_PROCESSING is mandatory. The remaining features are best-effort: some
        // Android parser implementations omit one or another, but they are all safe to skip.
        setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        configure("http://apache.org/xml/features/disallow-doctype-decl", false)
        configure("http://xml.org/sax/features/external-general-entities", false)
        configure("http://xml.org/sax/features/external-parameter-entities", false)
        configure("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        runCatching { setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "") }
        runCatching { setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "") }
    }.newDocumentBuilder()

    private fun DocumentBuilderFactory.configure(feature: String, value: Boolean) {
        runCatching { setFeature(feature, value) }
    }

    private object StrictErrorHandler : ErrorHandler {
        override fun warning(exception: SAXParseException) = Unit

        override fun error(exception: SAXParseException) {
            throw exception
        }

        override fun fatalError(exception: SAXParseException) {
            throw exception
        }
    }
}

internal val Element.localNameOrTag: String
    get() = (localName ?: tagName).substringAfter(':').lowercase(Locale.ROOT)

internal fun Element.childElements(): List<Element> {
    val result = ArrayList<Element>()
    var child = firstChild
    while (child != null) {
        if (child.nodeType == Node.ELEMENT_NODE) result += child as Element
        child = child.nextSibling
    }
    return result
}

internal fun Element.childElements(name: String): List<Element> {
    val wanted = name.lowercase(Locale.ROOT)
    return childElements().filter { it.localNameOrTag == wanted }
}

internal fun Element.firstChildElement(name: String): Element? =
    childElements(name).firstOrNull()

/**
 * Case-insensitive descendant lookup.
 *
 * XML is case-sensitive, but real EPUBs mix conventions: NCX uses camelCase (`navPoint`),
 * XHTML uses lower-case tags, and malformed exports sometimes upper-case HTML. Normalizing both
 * sides keeps one traversal helper safe for all three.
 */
internal fun Document.elementsNamed(name: String): List<Element> {
    val wanted = name.lowercase(Locale.ROOT)
    val result = ArrayList<Element>()
    fun visit(node: Node) {
        var child = node.firstChild
        while (child != null) {
            if (child.nodeType == Node.ELEMENT_NODE) {
                val element = child as Element
                if (element.localNameOrTag == wanted) result += element
                visit(element)
            }
            child = child.nextSibling
        }
    }
    documentElement?.let { root ->
        if (root.localNameOrTag == wanted) result += root
        visit(root)
    }
    return result
}

internal fun String.collapseWhitespace(): String =
    replace(WHITESPACE, " ").trim()

internal fun String.normalizePreformatted(): String =
    replace("\r\n", "\n").replace('\r', '\n').trim('\n')

private val WHITESPACE = Regex("[\\s\\u00A0]+")
