package id.my.f1zz.ruangkatha.core.epub

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.NodeList
import java.util.Locale

/** Parsed content document plus any resource problems encountered while walking it. */
internal data class ContentResult(
    val document: EpubContentDocument,
    val warnings: List<EpubWarning>,
)

/**
 * Converts an XHTML content document into the reader's block model.
 *
 * The parser owns XHTML structure so the reader never has to. Unknown elements are traversed
 * rather than dropped, inline styling is carried as flags, and every `href`/`src` is resolved
 * relative to the chapter so downstream code does not repeat path rules.
 */
internal object EpubContentParser {

    private const val XHTML_MEDIA_TYPE = "application/xhtml+xml"
    private const val HTML_MEDIA_TYPE = "text/html"
    private const val XLINK_NS = "http://www.w3.org/1999/xlink"

    fun parse(
        archive: EpubArchive,
        chapterHref: String,
        mediaType: String?,
        mediaTypesByHref: Map<String, String>,
    ): ContentResult {
        if (mediaType != null &&
            mediaType != XHTML_MEDIA_TYPE &&
            mediaType != HTML_MEDIA_TYPE
        ) {
            throw EpubParseException(
                EpubStage.CONTENT,
                "Unsupported content media type '$mediaType' for $chapterHref",
            )
        }

        val bytes = archive.read(chapterHref)
            ?: throw EpubParseException(
                EpubStage.CONTENT,
                "Content document is unreadable: $chapterHref",
            )
        val document = EpubXml.parse(bytes, EpubStage.CONTENT, chapterHref)

        val collector = Collector(
            archive = archive,
            chapterHref = chapterHref,
            mediaTypesByHref = mediaTypesByHref,
        )

        val body = document.elementsNamed("body").firstOrNull() ?: document.documentElement
            ?: throw EpubParseException(EpubStage.CONTENT, "Content document has no body: $chapterHref")

        collector.collectStylesheets(document)
        val blocks = collector.collectBlocks(body)
        val title = document.documentTitle() ?: blocks.firstHeadingText()

        return ContentResult(
            document = EpubContentDocument(
                href = chapterHref,
                title = title,
                blocks = blocks,
                images = collector.images.values.toList(),
                stylesheets = collector.stylesheets.values.toList(),
                anchors = collector.anchors.toMap(),
            ),
            warnings = collector.warnings,
        )
    }

    private class Collector(
        private val archive: EpubArchive,
        private val chapterHref: String,
        private val mediaTypesByHref: Map<String, String>,
    ) {
        val warnings = mutableListOf<EpubWarning>()
        val images = LinkedHashMap<String, EpubResourceRef>()
        val stylesheets = LinkedHashMap<String, EpubResourceRef>()
        val anchors = LinkedHashMap<String, Int>()

        fun collectStylesheets(document: Document) {
            for (link in document.elementsNamed("link")) {
                val rel = link.getAttribute("rel").lowercase(Locale.ROOT)
                    .split(WHITESPACE)
                    .filter { it.isNotBlank() }
                if ("stylesheet" !in rel) continue
                val href = resolveResource(link.getAttribute("href")) ?: continue
                stylesheets.putIfAbsent(href.href, href)
            }
        }

        fun collectBlocks(container: Element): List<EpubBlock> {
            val blocks = mutableListOf<EpubBlock>()
            recordAnchor(container, 0)
            for (child in container.childNodes.toList()) {
                walk(child, blocks, quoteDepth = 0)
            }
            return blocks
        }

        private fun walk(node: Node, blocks: MutableList<EpubBlock>, quoteDepth: Int) {
            when (node.nodeType) {
                Node.TEXT_NODE -> {
                    val text = node.textContent.collapseWhitespace()
                    if (text.isNotEmpty()) {
                        blocks += EpubBlock.Paragraph(
                            id = null,
                            inlines = listOf(EpubInline.Text(text)),
                            quote = quoteDepth > 0,
                        )
                    }
                }

                Node.ELEMENT_NODE -> walkElement(node as Element, blocks, quoteDepth)
            }
        }

        private fun walkElement(element: Element, blocks: MutableList<EpubBlock>, quoteDepth: Int) {
            recordAnchor(element, blocks.size)
            when (val name = element.localNameOrTag) {
                "h1", "h2", "h3", "h4", "h5", "h6" -> blocks += EpubBlock.Heading(
                    id = element.idOrNull(),
                    level = name.substring(1).toInt(),
                    inlines = collectInlines(element, blockIndex = blocks.size),
                )

                "p" -> blocks += EpubBlock.Paragraph(
                    id = element.idOrNull(),
                    inlines = collectInlines(element, blockIndex = blocks.size),
                    quote = quoteDepth > 0,
                )

                "pre" -> blocks += EpubBlock.Preformatted(
                    id = element.idOrNull(),
                    text = element.textContent.normalizePreformatted(),
                )

                "hr" -> blocks += EpubBlock.Separator(element.idOrNull())

                "img" -> imageBlock(element)?.let(blocks::add)

                "svg" -> svgImage(element)?.let { (href, alt) ->
                    blocks += EpubBlock.Image(element.idOrNull(), href, alt)
                }

                "ul" -> collectList(element, ordered = false, blocks)
                "ol" -> collectList(element, ordered = true, blocks)
                "table" -> collectTable(element, blocks)
                "blockquote" -> walkContainer(element, blocks, quoteDepth + 1)

                "script", "style", "head", "title", "meta", "link", "base" -> Unit

                "dt" -> blocks += EpubBlock.Paragraph(
                    id = element.idOrNull(),
                    inlines = collectInlines(element, blockIndex = blocks.size, initialStyle = EpubTextStyle(bold = true)),
                    quote = quoteDepth > 0,
                )

                "dd", "li", "figcaption", "caption" -> {
                    val inlines = collectInlines(element, blockIndex = blocks.size)
                    if (inlines.isNotEmpty()) {
                        blocks += EpubBlock.Paragraph(element.idOrNull(), inlines, quoteDepth > 0)
                    }
                }

                else -> {
                    if (element.hasBlockChild()) {
                        walkContainer(element, blocks, quoteDepth)
                    } else {
                        val inlines = collectInlines(element, blockIndex = blocks.size)
                        if (inlines.isNotEmpty()) {
                            blocks += EpubBlock.Paragraph(element.idOrNull(), inlines, quoteDepth > 0)
                        }
                    }
                }
            }
        }

        private fun walkChildren(
            element: Element,
            blocks: MutableList<EpubBlock>,
            quoteDepth: Int,
        ) {
            for (child in element.childNodes.toList()) {
                walk(child, blocks, quoteDepth)
            }
        }

        /**
         * Walks a structural container and lifts its `id` onto the first block it produced.
         *
         * Chapter anchors are frequently on `<div class="chapter" id="…">` while the heading
         * inside has no id; without this, TOC fragments and internal links would point at an
         * identifier no block carries.
         */
        private fun walkContainer(
            element: Element,
            blocks: MutableList<EpubBlock>,
            quoteDepth: Int,
        ) {
            val start = blocks.size
            walkChildren(element, blocks, quoteDepth)
            val containerId = element.idOrNull() ?: return
            if (blocks.size > start && blocks[start].id == null) {
                blocks[start] = blocks[start].withId(containerId)
            }
        }

        private fun collectList(list: Element, ordered: Boolean, blocks: MutableList<EpubBlock>) {
            recordAnchor(list, blocks.size)
            var index = 1
            for (item in list.childElements("li")) {
                recordAnchor(item, blocks.size)
                val inlines = collectInlines(item, blockIndex = blocks.size, skipNestedLists = true)
                if (inlines.isNotEmpty()) {
                    blocks += EpubBlock.ListItem(
                        id = item.idOrNull(),
                        ordered = ordered,
                        index = index,
                        inlines = inlines,
                    )
                }
                for (nested in item.childElements()) {
                    when (nested.localNameOrTag) {
                        "ul" -> collectList(nested, ordered = false, blocks)
                        "ol" -> collectList(nested, ordered = true, blocks)
                    }
                }
                index++
            }
        }

        private fun collectTable(table: Element, blocks: MutableList<EpubBlock>) {
            val rows = table.getElementsByTagNameNS("*", "tr")
            for (index in 0 until rows.length) {
                val row = rows.item(index) as? Element ?: continue
                recordAnchor(row, blocks.size)
                val cells = row.childElements().filter {
                    it.localNameOrTag == "td" || it.localNameOrTag == "th"
                }
                val text = cells.joinToString(" | ") { it.textContent.collapseWhitespace() }
                    .takeIf { it.isNotBlank() }
                    ?: continue
                blocks += EpubBlock.Paragraph(
                    id = row.idOrNull(),
                    inlines = listOf(EpubInline.Text(text)),
                )
            }
        }

        private fun imageBlock(element: Element): EpubBlock.Image? {
            val (href, alt) = imageTarget(element) ?: return null
            return EpubBlock.Image(element.idOrNull(), href, alt)
        }

        private fun svgImage(element: Element): Pair<String, String?>? {
            val images = element.getElementsByTagNameNS("*", "image")
            for (index in 0 until images.length) {
                val image = images.item(index) as? Element ?: continue
                imageTarget(image)?.let { return it }
            }
            return null
        }

        private fun imageTarget(element: Element): Pair<String, String?>? {
            val raw = imageHref(element) ?: return null
            val alt = element.getAttribute("alt")
                .takeIf { it.isNotBlank() }
                ?: element.getAttribute("title").takeIf { it.isNotBlank() }

            return when (val target = EpubPath.resolve(chapterHref, raw)) {
                null -> null
                is Href.External -> {
                    warn("External image is not available offline: $raw")
                    null
                }

                is Href.Internal -> {
                    val actual = archive.find(target.path) ?: run {
                        warn("Image is missing from the archive: ${target.path}")
                        target.path
                    }
                    val ref = EpubResourceRef(actual, mediaTypeFor(actual))
                    images.putIfAbsent(actual, ref)
                    actual to alt
                }
            }
        }

        private fun resolveResource(rawHref: String): EpubResourceRef? {
            if (rawHref.isBlank()) return null
            return when (val target = EpubPath.resolve(chapterHref, rawHref)) {
                null -> null
                is Href.External -> {
                    warn("External resource is not available offline: $rawHref")
                    null
                }

                is Href.Internal -> {
                    val actual = archive.find(target.path) ?: run {
                        warn("Resource is missing from the archive: ${target.path}")
                        target.path
                    }
                    EpubResourceRef(actual, mediaTypeFor(actual))
                }
            }
        }

        private fun mediaTypeFor(href: String): String? =
            mediaTypesByHref[href] ?: extensionMediaTypes[href.substringAfterLast('.', "").lowercase()]

        private fun warn(message: String) {
            warnings += EpubWarning(EpubStage.CONTENT, message)
        }

        private fun recordAnchor(element: Element, blockIndex: Int) {
            element.idOrNull()?.let { anchors.putIfAbsent(it, blockIndex) }
            if (element.localNameOrTag == "a") {
                element.getAttribute("name").trim().takeIf { it.isNotEmpty() }
                    ?.let { anchors.putIfAbsent(it, blockIndex) }
            }
        }

        private fun collectInlines(
            element: Element,
            blockIndex: Int,
            initialStyle: EpubTextStyle = EpubTextStyle(),
            skipNestedLists: Boolean = false,
        ): List<EpubInline> {
            val out = mutableListOf<EpubInline>()

            fun visit(node: Node, style: EpubTextStyle) {
                when (node.nodeType) {
                    Node.TEXT_NODE -> appendText(out, node.textContent, style)

                    Node.ELEMENT_NODE -> {
                        val child = node as Element
                        val name = child.localNameOrTag
                        if (skipNestedLists && (name == "ul" || name == "ol")) return
                        recordAnchor(child, blockIndex)

                        val childStyle = style.withElement(child)
                        when (name) {
                            "br" -> out += EpubInline.LineBreak
                            "img" -> imageInline(child)?.let { out += it }
                            "svg" -> {
                                val svgImages = child.getElementsByTagNameNS("*", "image")
                                for (index in 0 until svgImages.length) {
                                    val image = svgImages.item(index) as? Element ?: continue
                                    imageInline(image)?.let {
                                        out += it
                                        break
                                    }
                                }
                            }

                            "script", "style", "rt", "rp", "head", "title", "meta", "link" -> Unit
                            else -> for (grandchild in child.childNodes.toList()) {
                                visit(grandchild, childStyle)
                            }
                        }
                    }
                }
            }

            for (child in element.childNodes.toList()) {
                visit(child, initialStyle)
            }
            return cleanInlines(out)
        }

        private fun EpubTextStyle.withElement(element: Element): EpubTextStyle {
            val name = element.localNameOrTag
            val href = if (name == "a") resolveLink(element.getAttribute("href")) ?: href else href
            return copy(
                bold = bold || name in BOLD_ELEMENTS,
                italic = italic || name in ITALIC_ELEMENTS,
                underline = underline || name == "u",
                strikethrough = strikethrough || name in STRIKE_ELEMENTS,
                code = code || name in CODE_ELEMENTS,
                superscript = superscript || name == "sup",
                subscript = subscript || name == "sub",
                href = href,
            )
        }

        private fun resolveLink(rawHref: String): String? {
            if (rawHref.isBlank()) return null
            return when (val target = EpubPath.resolve(chapterHref, rawHref)) {
                null -> null
                is Href.External -> target.url
                is Href.Internal -> buildString {
                    append(archive.find(target.path) ?: target.path)
                    target.fragment?.let { append('#').append(it) }
                }
            }
        }

        private fun imageInline(element: Element): EpubInline.Image? {
            val (href, alt) = imageTarget(element) ?: return null
            return EpubInline.Image(href = href, alt = alt)
        }

        private fun imageHref(element: Element): String? = sequenceOf(
            element.getAttributeNS(XLINK_NS, "href"),
            element.getAttribute("xlink:href"),
            element.getAttribute("src"),
            element.getAttribute("href"),
        ).firstOrNull { it.isNotBlank() }
    }

    private fun appendText(out: MutableList<EpubInline>, raw: String, style: EpubTextStyle) {
        if (raw.isEmpty()) return
        val text = raw.replace(WHITESPACE, " ")
        if (text.isEmpty()) return
        val last = out.lastOrNull()
        if (last is EpubInline.Text && last.style == style) {
            out[out.lastIndex] = last.copy(text = last.text + text)
        } else {
            out += EpubInline.Text(text, style)
        }
    }

    private fun cleanInlines(inlines: List<EpubInline>): List<EpubInline> {
        val cleaned = mutableListOf<EpubInline>()
        for (inline in inlines) {
            when (inline) {
                is EpubInline.Text -> {
                    if (inline.text.isEmpty()) continue
                    val last = cleaned.lastOrNull()
                    if (last is EpubInline.Text && last.style == inline.style) {
                        cleaned[cleaned.lastIndex] = last.copy(text = last.text + inline.text)
                    } else {
                        cleaned += inline
                    }
                }

                else -> cleaned += inline
            }
        }

        while (cleaned.isNotEmpty()) {
            when (val first = cleaned.first()) {
                is EpubInline.Text -> {
                    val trimmed = first.text.trimStart()
                    if (trimmed.isEmpty()) cleaned.removeAt(0)
                    else {
                        cleaned[0] = first.copy(text = trimmed)
                        break
                    }
                }

                EpubInline.LineBreak -> cleaned.removeAt(0)
                else -> break
            }
        }
        while (cleaned.isNotEmpty()) {
            when (val last = cleaned.last()) {
                is EpubInline.Text -> {
                    val trimmed = last.text.trimEnd()
                    if (trimmed.isEmpty()) cleaned.removeAt(cleaned.lastIndex)
                    else {
                        cleaned[cleaned.lastIndex] = last.copy(text = trimmed)
                        break
                    }
                }

                EpubInline.LineBreak -> cleaned.removeAt(cleaned.lastIndex)
                else -> break
            }
        }
        return cleaned
    }

    private fun Element.idOrNull(): String? =
        getAttribute("id").trim().takeIf { it.isNotEmpty() }

    private fun Element.hasBlockChild(): Boolean =
        childElements().any { it.localNameOrTag in BLOCK_ELEMENTS }

    private fun Document.documentTitle(): String? =
        elementsNamed("title").firstOrNull()
            ?.textContent
            ?.collapseWhitespace()
            ?.takeIf { it.isNotEmpty() }

    private fun List<EpubBlock>.firstHeadingText(): String? =
        filterIsInstance<EpubBlock.Heading>()
            .firstOrNull()
            ?.inlines
            ?.joinToString("") { if (it is EpubInline.Text) it.text else "" }
            ?.collapseWhitespace()
            ?.takeIf { it.isNotEmpty() }

    private val BOLD_ELEMENTS = setOf("b", "strong")
    private val ITALIC_ELEMENTS = setOf("i", "em", "cite")
    private val STRIKE_ELEMENTS = setOf("s", "strike", "del")
    private val CODE_ELEMENTS = setOf("code", "kbd", "samp", "tt")
    private val BLOCK_ELEMENTS = setOf(
        "p", "div", "section", "article", "header", "footer", "main", "aside", "nav",
        "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "li", "pre", "blockquote",
        "table", "figure", "figcaption", "dl", "dt", "dd", "hr", "center", "address",
    )
    private val WHITESPACE = Regex("[\\s\\u00A0]+")

    private val extensionMediaTypes = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "avif" to "image/avif",
        "svg" to "image/svg+xml",
        "css" to "text/css",
    )
}

private fun EpubBlock.withId(id: String): EpubBlock = when (this) {
    is EpubBlock.Paragraph -> copy(id = this.id ?: id)
    is EpubBlock.Heading -> copy(id = this.id ?: id)
    is EpubBlock.ListItem -> copy(id = this.id ?: id)
    is EpubBlock.Image -> copy(id = this.id ?: id)
    is EpubBlock.Preformatted -> copy(id = this.id ?: id)
    is EpubBlock.Separator -> copy(id = this.id ?: id)
}

private fun NodeList.toList(): List<Node> =
    (0 until length).map { item(it) }
