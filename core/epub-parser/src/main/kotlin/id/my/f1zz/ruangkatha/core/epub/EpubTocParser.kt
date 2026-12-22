package id.my.f1zz.ruangkatha.core.epub

import org.w3c.dom.Element

internal data class TocResult(
    val entries: List<EpubTocEntry>,
    val warnings: List<EpubWarning>,
)

/**
 * Builds the navigation tree.
 *
 * EPUB 3 NAV is preferred when it produces entries, because it is the modern, structured
 * document. NCX is the EPUB 2 fallback, and a spine-derived TOC is the last resort so a book
 * with broken navigation still has a usable chapter list. Links resolve relative to the NAV/NCX
 * document itself, not the OPF.
 */
internal object EpubTocParser {

    private const val OPS_NS = "http://www.idpf.org/2007/ops"

    fun parse(
        archive: EpubArchive,
        epubPackage: EpubPackage,
        chapters: List<EpubChapter>,
    ): TocResult {
        val warnings = mutableListOf<EpubWarning>()

        val navEntries = epubPackage.navHref?.let { navHref ->
            try {
                parseNav(archive, navHref)
            } catch (exception: EpubParseException) {
                warnings += EpubWarning(
                    EpubStage.TOC,
                    "Could not parse navigation document $navHref; trying NCX",
                    exception,
                )
                emptyList()
            }
        }.orEmpty()

        if (navEntries.isNotEmpty()) {
            return TocResult(navEntries, warnings)
        }
        if (epubPackage.navHref != null) {
            warnings += EpubWarning(
                EpubStage.TOC,
                "Navigation document ${epubPackage.navHref} produced no entries",
            )
        }

        val ncxEntries = epubPackage.ncxHref?.let { ncxHref ->
            try {
                parseNcx(archive, ncxHref)
            } catch (exception: EpubParseException) {
                warnings += EpubWarning(
                    EpubStage.TOC,
                    "Could not parse NCX $ncxHref; synthesizing TOC from spine",
                    exception,
                )
                emptyList()
            }
        }.orEmpty()

        if (ncxEntries.isNotEmpty()) {
            return TocResult(ncxEntries, warnings)
        }
        if (epubPackage.ncxHref != null) {
            warnings += EpubWarning(
                EpubStage.TOC,
                "NCX ${epubPackage.ncxHref} produced no entries",
            )
        }

        warnings += EpubWarning(
            EpubStage.TOC,
            "No usable NAV or NCX; synthesized TOC from the spine",
        )
        return TocResult(synthesize(chapters), warnings)
    }

    private fun parseNav(archive: EpubArchive, navHref: String): List<EpubTocEntry> {
        val bytes = archive.read(navHref)
            ?: throw EpubParseException(EpubStage.TOC, "Navigation document is unreadable: $navHref")
        val document = EpubXml.parse(bytes, EpubStage.TOC, navHref)
        val navElements = document.elementsNamed("nav")
        if (navElements.isEmpty()) return emptyList()

        val tocNav = navElements.firstOrNull { nav -> nav.navTypes().contains("toc") }
            ?: navElements.firstOrNull { it.getAttribute("role") == "doc-toc" }
            ?: navElements.first()

        val list = tocNav.firstChildElement("ol") ?: return emptyList()
        return parseNavList(archive, list, navHref)
    }

    private fun parseNavList(archive: EpubArchive, list: Element, baseDocument: String): List<EpubTocEntry> {
        val entries = mutableListOf<EpubTocEntry>()
        for (item in list.childElements("li")) {
            val anchor = item.firstChildElement("a") ?: item.descendantAnchor()
            val span = item.firstChildElement("span")
            val title = (anchor?.textContent ?: span?.textContent ?: "")
                .collapseWhitespace()
                .ifEmpty { "Untitled" }

            val hrefValue = anchor?.getAttribute("href")?.trim().orEmpty()
            val target = if (hrefValue.isEmpty()) null else EpubPath.resolve(baseDocument, hrefValue)
            val internal = target as? Href.Internal

            val children = item.firstChildElement("ol")?.let { parseNavList(archive, it, baseDocument) }
                ?: emptyList()

            // External TOC links cannot be navigated offline. Keep the entry only when it acts
            // as a grouping node with children; otherwise it would be a dead row in the drawer.
            if (target is Href.External && children.isEmpty()) continue

            entries += EpubTocEntry(
                title = title,
                href = internal?.path?.let { archive.find(it) ?: it },
                fragment = internal?.fragment,
                children = children,
            )
        }
        return entries
    }

    private fun Element.descendantAnchor(): Element? {
        val anchors = getElementsByTagNameNS("*", "a")
        for (index in 0 until anchors.length) {
            val anchor = anchors.item(index) as? Element ?: continue
            // Skip anchors that belong to a nested list; those are child entries, not this label.
            var parent = anchor.parentNode
            var nested = false
            while (parent != null && parent !== this) {
                if (parent is Element && parent.localNameOrTag == "ol") {
                    nested = true
                    break
                }
                parent = parent.parentNode
            }
            if (!nested) return anchor
        }
        return null
    }

    private fun Element.navTypes(): Set<String> =
        sequenceOf(
            getAttributeNS(OPS_NS, "type"),
            getAttribute("epub:type"),
            getAttribute("type"),
        )
            .flatMap { it.split(WHITESPACE).asSequence() }
            .filter { it.isNotBlank() }
            .toSet()

    private fun parseNcx(archive: EpubArchive, ncxHref: String): List<EpubTocEntry> {
        val bytes = archive.read(ncxHref)
            ?: throw EpubParseException(EpubStage.TOC, "NCX is unreadable: $ncxHref")
        val document = EpubXml.parse(bytes, EpubStage.TOC, ncxHref)
        val navMap = document.elementsNamed("navMap").firstOrNull() ?: return emptyList()
        return parseNavPoints(archive, navMap, ncxHref)
    }

    private fun parseNavPoints(archive: EpubArchive, parent: Element, baseDocument: String): List<EpubTocEntry> {
        val entries = mutableListOf<EpubTocEntry>()
        for (navPoint in parent.childElements("navPoint")) {
            val title = navPoint.firstChildElement("navLabel")
                ?.firstChildElement("text")
                ?.textContent
                ?.collapseWhitespace()
                ?.ifEmpty { null }
                ?: "Untitled"
            val src = navPoint.firstChildElement("content")
                ?.getAttribute("src")
                ?.trim()
                .orEmpty()
            val internal = if (src.isEmpty()) {
                null
            } else {
                EpubPath.resolve(baseDocument, src) as? Href.Internal
            }
            val children = parseNavPoints(archive, navPoint, baseDocument)
            entries += EpubTocEntry(
                title = title,
                href = internal?.path?.let { archive.find(it) ?: it },
                fragment = internal?.fragment,
                children = children,
            )
        }
        return entries
    }

    private fun synthesize(chapters: List<EpubChapter>): List<EpubTocEntry> {
        val readingOrder = chapters.filter { it.linear }.ifEmpty { chapters }
        val titleCounts = readingOrder.groupingBy { it.document?.title?.trim() }.eachCount()
        return readingOrder.mapIndexed { index, chapter ->
            // Split files commonly repeat the publication title in every XHTML head.
            val uniqueTitle = chapter.document?.title?.trim()?.takeIf { it.isNotEmpty() && titleCounts[it] == 1 }
            EpubTocEntry(
                title = uniqueTitle ?: chapter.firstHeading() ?: "Section ${index + 1}",
                href = chapter.href,
                fragment = null,
            )
        }
    }

    private fun EpubChapter.firstHeading(): String? {
        val heading = document?.blocks?.filterIsInstance<EpubBlock.Heading>()?.firstOrNull()
        return heading?.inlines?.joinToString("") { inline ->
            if (inline is EpubInline.Text) inline.text else ""
        }?.collapseWhitespace()?.takeIf { it.isNotBlank() }
    }

    private val WHITESPACE = Regex("\\s+")
}
