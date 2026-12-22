package id.my.f1zz.ruangkatha.core.epub

import org.w3c.dom.Element

/** Parsed OPF package, before chapter content and TOC are attached. */
internal data class EpubPackage(
    val version: String,
    val metadata: EpubMetadata,
    val manifest: List<EpubManifestItem>,
    val spine: List<EpubSpineRef>,
    val cover: EpubManifestItem?,
    val navHref: String?,
    val ncxHref: String?,
    val warnings: List<EpubWarning>,
)

internal data class EpubSpineRef(val idref: String, val linear: Boolean)

/**
 * Parses the OPF package document: metadata, manifest, spine and cover/navigation pointers.
 *
 * Element matching is namespace-aware where it matters (Dublin Core metadata must be found by
 * its real namespace, not by an assumed `dc:` prefix) and local-name-based for the OPF structure,
 * because some real files omit the package namespace entirely.
 */
internal object EpubPackageParser {

    private const val DC_NS = "http://purl.org/dc/elements/1.1/"
    private const val OPF_NS = "http://www.idpf.org/2007/opf"
    private const val NCX_MEDIA_TYPE = "application/x-dtbncx+xml"

    fun parse(archive: EpubArchive, opfPath: String): EpubPackage {
        val opfBytes = archive.read(opfPath)
            ?: throw EpubParseException(EpubStage.PACKAGE, "OPF file is unreadable: $opfPath")
        val document = EpubXml.parse(opfBytes, EpubStage.PACKAGE, opfPath)
        val packageElement = document.documentElement
            ?: throw EpubParseException(EpubStage.PACKAGE, "OPF has no document element")
        if (packageElement.localNameOrTag != "package") {
            throw EpubParseException(
                EpubStage.PACKAGE,
                "OPF root element is <${packageElement.tagName}>, expected <package>",
            )
        }

        val warnings = mutableListOf<EpubWarning>()
        val metadataElement = packageElement.firstChildElement("metadata")
        val metadata = parseMetadata(metadataElement, packageElement)
        val manifest = parseManifest(archive, opfPath, packageElement, warnings)
        val byId = manifest.associateBy { it.id }
        val spine = parseSpine(packageElement, byId, warnings)

        val navItems = manifest.filter { "nav" in it.properties }
        if (navItems.size > 1) {
            warnings += EpubWarning(
                EpubStage.MANIFEST,
                "Multiple manifest items declare properties=\"nav\"; using ${navItems.first().href}",
            )
        }
        val navHref = navItems.firstOrNull()?.href

        val spineTocId = packageElement.firstChildElement("spine")
            ?.getAttribute("toc")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val ncxItem = spineTocId?.let(byId::get)
            ?: manifest.firstOrNull { it.mediaType == NCX_MEDIA_TYPE }
            ?: manifest.firstOrNull { EpubPath.fileNameOf(it.href).equals("toc.ncx", ignoreCase = true) }
        val ncxHref = ncxItem?.href

        val cover = resolveCover(archive, manifest, metadataElement, byId, warnings)

        val declaredVersion = packageElement.getAttribute("version").trim()
        val version = declaredVersion.ifEmpty {
            warnings += EpubWarning(
                EpubStage.PACKAGE,
                "OPF declares no version; inferring ${if (navHref != null) "3.0" else "2.0"}",
            )
            if (navHref != null) "3.0" else "2.0"
        }

        return EpubPackage(
            version = version,
            metadata = metadata,
            manifest = manifest,
            spine = spine,
            cover = cover,
            navHref = navHref,
            ncxHref = ncxHref,
            warnings = warnings,
        )
    }

    private fun parseMetadata(metadataElement: Element?, packageElement: Element): EpubMetadata {
        if (metadataElement == null) {
            return EpubMetadata(
                title = null,
                authors = emptyList(),
                publisher = null,
                description = null,
                language = null,
                identifier = null,
                published = null,
                rights = null,
                subjects = emptyList(),
            )
        }

        val titles = dcElements(metadataElement, "title")
        val creators = dcElements(metadataElement, "creator")
        val dates = dcElements(metadataElement, "date")
        val identifiers = dcElements(metadataElement, "identifier")
        val uniqueId = packageElement.getAttribute("unique-identifier").trim()

        val identifier = identifiers.firstOrNull { it.getAttribute("id") == uniqueId }
            ?: identifiers.firstOrNull()

        val publicationDate = dates.firstOrNull { date ->
            date.getAttributeNS(OPF_NS, "event") == "publication" ||
                date.getAttribute("opf:event") == "publication"
        } ?: dates.firstOrNull()

        return EpubMetadata(
            title = titles.firstOrNull()?.textValue(),
            authors = creators.mapNotNull { it.textValue() }.distinct(),
            publisher = dcElements(metadataElement, "publisher").firstOrNull()?.textValue(),
            description = dcElements(metadataElement, "description").firstOrNull()?.textValue(),
            language = dcElements(metadataElement, "language").firstOrNull()?.textValue(),
            identifier = identifier?.textValue(),
            published = publicationDate?.textValue(),
            rights = dcElements(metadataElement, "rights").firstOrNull()?.textValue(),
            subjects = dcElements(metadataElement, "subject").mapNotNull { it.textValue() }.distinct(),
        )
    }

    /**
     * Reads a Dublin Core element by namespace. Prefixes are arbitrary in XML, so matching on
     * `dc:title` as a string would be wrong; the local-name fallback keeps unnamespaced exports
     * readable without pretending they are standards-compliant.
     */
    private fun dcElements(metadata: Element, localName: String): List<Element> {
        val namespaced = metadata.getElementsByTagNameNS(DC_NS, localName)
        val result = ArrayList<Element>(namespaced.length)
        for (index in 0 until namespaced.length) {
            val node = namespaced.item(index)
            if (node is Element) result += node
        }
        if (result.isNotEmpty()) return result
        return metadata.elements(localName)
    }

    private fun Element.textValue(): String? =
        textContent?.collapseWhitespace()?.takeIf { it.isNotEmpty() }

    private fun parseManifest(
        archive: EpubArchive,
        opfPath: String,
        packageElement: Element,
        warnings: MutableList<EpubWarning>,
    ): List<EpubManifestItem> {
        val manifestElement = packageElement.firstChildElement("manifest")
            ?: throw EpubParseException(EpubStage.PACKAGE, "OPF has no <manifest>")
        val items = LinkedHashMap<String, EpubManifestItem>()

        for (itemElement in manifestElement.childElements("item")) {
            val id = itemElement.getAttribute("id").trim()
            if (id.isEmpty()) {
                warnings += EpubWarning(EpubStage.MANIFEST, "Manifest item without an id ignored")
                continue
            }
            val hrefAttribute = itemElement.getAttribute("href").trim()
            if (hrefAttribute.isEmpty()) {
                warnings += EpubWarning(EpubStage.MANIFEST, "Manifest item $id has no href")
                continue
            }
            val resolved = EpubPath.resolve(opfPath, hrefAttribute)
            if (resolved == null || resolved is Href.External) {
                warnings += EpubWarning(
                    EpubStage.MANIFEST,
                    "Manifest item $id has an unsupported href: $hrefAttribute",
                )
                continue
            }
            if (items.containsKey(id)) {
                warnings += EpubWarning(EpubStage.MANIFEST, "Duplicate manifest id $id ignored")
                continue
            }

            val path = (resolved as Href.Internal).path
            val actual = archive.find(path)
            val item = EpubManifestItem(
                id = id,
                href = actual ?: path,
                mediaType = itemElement.getAttribute("media-type").trim().takeIf { it.isNotEmpty() },
                properties = itemElement.getAttribute("properties")
                    .split(WHITESPACE)
                    .filter { it.isNotBlank() }
                    .toSet(),
                fallback = itemElement.getAttribute("fallback").trim().takeIf { it.isNotEmpty() },
            )
            items[id] = item
            if (actual == null) {
                warnings += EpubWarning(
                    EpubStage.MANIFEST,
                    "Manifest item $id points to a missing file: ${item.href}",
                )
            }
        }

        if (items.isEmpty()) {
            throw EpubParseException(EpubStage.MANIFEST, "OPF manifest has no usable items")
        }
        return items.values.toList()
    }

    private fun parseSpine(
        packageElement: Element,
        byId: Map<String, EpubManifestItem>,
        warnings: MutableList<EpubWarning>,
    ): List<EpubSpineRef> {
        val spineElement = packageElement.firstChildElement("spine")
            ?: throw EpubParseException(EpubStage.PACKAGE, "OPF has no <spine>")
        val references = mutableListOf<EpubSpineRef>()

        for (itemref in spineElement.childElements("itemref")) {
            val idref = itemref.getAttribute("idref").trim()
            if (idref.isEmpty()) {
                warnings += EpubWarning(EpubStage.SPINE, "Spine itemref without idref ignored")
                continue
            }
            if (!byId.containsKey(idref)) {
                warnings += EpubWarning(
                    EpubStage.SPINE,
                    "Spine references unknown manifest id: $idref",
                )
                continue
            }
            references += EpubSpineRef(
                idref = idref,
                linear = !itemref.getAttribute("linear").equals("no", ignoreCase = true),
            )
        }

        if (references.isEmpty()) {
            throw EpubParseException(EpubStage.SPINE, "EPUB spine has no resolvable items")
        }
        return references
    }

    /**
     * Cover resolution follows the cascade real-world EPUBs require:
     * 1. manifest `properties="cover-image"` (EPUB 3),
     * 2. `<meta name="cover" content="id">` (EPUB 2),
     * 3. id/filename heuristic,
     * 4. first image in the manifest.
     *
     * A declared candidate whose file is missing is skipped rather than aborting the book.
     */
    private fun resolveCover(
        archive: EpubArchive,
        manifest: List<EpubManifestItem>,
        metadataElement: Element?,
        byId: Map<String, EpubManifestItem>,
        warnings: MutableList<EpubWarning>,
    ): EpubManifestItem? {
        val candidates = LinkedHashMap<String, EpubManifestItem>()

        manifest.filter { "cover-image" in it.properties }
            .forEach { candidates[it.id] = it }

        val metaCoverId = metadataElement
            ?.childElements("meta")
            ?.firstOrNull { it.getAttribute("name").equals("cover", ignoreCase = true) }
            ?.getAttribute("content")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (metaCoverId != null) {
            val item = byId[metaCoverId]
            if (item != null) {
                candidates[item.id] = item
            } else {
                warnings += EpubWarning(
                    EpubStage.COVER,
                    "<meta name=\"cover\"> references unknown manifest id: $metaCoverId",
                )
            }
        }

        manifest.filter { it.isImage() && it.looksLikeCover() }
            .forEach { candidates[it.id] = it }

        // Add every image as a last-resort candidate, in manifest order: a broken "first image"
        // must not shadow a later image that is actually present.
        manifest.filter { it.isImage() }.forEach { candidates.putIfAbsent(it.id, it) }

        for (candidate in candidates.values) {
            if (archive.exists(candidate.href)) return candidate
            warnings += EpubWarning(
                EpubStage.COVER,
                "Cover candidate ${candidate.id} points to a missing file: ${candidate.href}",
            )
        }
        return null
    }

    private fun EpubManifestItem.isImage(): Boolean =
        mediaType?.startsWith("image/", ignoreCase = true) == true

    private fun EpubManifestItem.looksLikeCover(): Boolean =
        id.contains("cover", ignoreCase = true) ||
            EpubPath.fileNameOf(href).contains("cover", ignoreCase = true)

    private val WHITESPACE = Regex("\\s+")
}
