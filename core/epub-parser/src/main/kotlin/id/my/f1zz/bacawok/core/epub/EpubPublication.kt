package id.my.f1zz.bacawok.core.epub

/**
 * Metadata of a parsed EPUB publication.
 *
 * Intentionally limited to what the parser contract needs today: spine order, the TOC tree
 * and per-chapter content documents are added in Phase 1 alongside their parsing.
 */
data class EpubPublication(
    val title: String?,
    val authors: List<String>,
)
