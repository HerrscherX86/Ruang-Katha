package id.my.f1zz.ruangkatha.core.epub

/**
 * A fully parsed EPUB publication.
 *
 * This is the parser's output contract: the rest of the app depends on these models, not on
 * zip entries or XML documents. Everything is framework-free so the parser stays a plain
 * Kotlin/JVM module.
 *
 * @param version EPUB package version as declared by the OPF (`2.0`, `3.0`, …).
 * @param metadata Dublin Core metadata plus the bits the library/reader need.
 * @param manifest Every OPF manifest item, with `href`s resolved to archive paths.
 * @param chapters Spine order. Non-linear items are included and flagged; content lives in
 *   [EpubChapter.document]. A chapter whose XHTML could not be parsed still appears with a
 *   `null` document so reading order and progress are not silently damaged.
 * @param toc Navigation tree from NAV (preferred), NCX, or synthesized from the spine.
 * @param cover Resolved cover image, or `null` when the publication has none.
 */
data class EpubPublication(
    val version: String,
    val metadata: EpubMetadata,
    val manifest: List<EpubManifestItem>,
    val chapters: List<EpubChapter>,
    val toc: List<EpubTocEntry>,
    val cover: EpubCover?,
)

/** Dublin Core metadata, extracted by namespace rather than by assumed prefix. */
data class EpubMetadata(
    val title: String?,
    val authors: List<String>,
    val publisher: String?,
    val description: String?,
    val language: String?,
    val identifier: String?,
    val published: String?,
    val rights: String?,
    val subjects: List<String>,
)

/**
 * One OPF manifest item.
 *
 * [href] is normalized and relative to the archive root, so consumers never have to resolve
 * paths against the OPF directory themselves.
 */
data class EpubManifestItem(
    val id: String,
    val href: String,
    val mediaType: String?,
    val properties: Set<String> = emptySet(),
    val fallback: String? = null,
)

/**
 * One spine entry, in reading order.
 *
 * @param linear `false` for auxiliary content (notes, answer keys) marked `linear="no"`.
 * @param document Parsed content, or `null` if the item is not XHTML or failed to parse.
 */
data class EpubChapter(
    val manifestId: String,
    val href: String,
    val mediaType: String?,
    val linear: Boolean,
    val document: EpubContentDocument?,
)

/** A parsed XHTML content document, reduced to blocks the reader can lay out. */
data class EpubContentDocument(
    val href: String,
    val title: String?,
    val blocks: List<EpubBlock>,
    val images: List<EpubResourceRef>,
    val stylesheets: List<EpubResourceRef>,
    val anchors: Map<String, Int> = emptyMap(),
)

/** A resource referenced from a content document, resolved to an archive path. */
data class EpubResourceRef(
    val href: String,
    val mediaType: String?,
    val id: String? = null,
)

/** One node in the table of contents. [href] is an archive path, not a document-relative one. */
data class EpubTocEntry(
    val title: String,
    val href: String?,
    val fragment: String?,
    val children: List<EpubTocEntry> = emptyList(),
)

/**
 * Cover image and (optionally) its bytes.
 *
 * [bytes] is `null` when the image is missing or exceeds the parser's size cap; the reader can
 * still show a placeholder and the library can fall back to a generated cover.
 */
data class EpubCover(
    val href: String,
    val mediaType: String?,
    val bytes: ByteArray?,
)

/** A block-level unit of rendered content. */
sealed interface EpubBlock {

    /** Fragment identifier this block can be jumped to, when the source declared one. */
    val id: String?

    data class Paragraph(
        override val id: String?,
        val inlines: List<EpubInline>,
        val quote: Boolean = false,
    ) : EpubBlock

    data class Heading(
        override val id: String?,
        val level: Int,
        val inlines: List<EpubInline>,
    ) : EpubBlock

    data class ListItem(
        override val id: String?,
        val ordered: Boolean,
        val index: Int,
        val inlines: List<EpubInline>,
    ) : EpubBlock

    data class Image(
        override val id: String?,
        val href: String,
        val alt: String?,
    ) : EpubBlock

    data class Preformatted(
        override val id: String?,
        val text: String,
    ) : EpubBlock

    data class Separator(override val id: String?) : EpubBlock
}

/** Inline content inside a paragraph, heading, or list item. */
sealed interface EpubInline {

    data class Text(
        val text: String,
        val style: EpubTextStyle = EpubTextStyle(),
    ) : EpubInline

    data object LineBreak : EpubInline

    data class Image(
        val href: String,
        val alt: String?,
    ) : EpubInline
}

/** Inline styling carried by one [EpubInline.Text] run. */
data class EpubTextStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val code: Boolean = false,
    val superscript: Boolean = false,
    val subscript: Boolean = false,
    val href: String? = null,
)
