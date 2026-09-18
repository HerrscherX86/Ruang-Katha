package id.my.f1zz.bacawok.core.epub

/**
 * TEMPORARY: stand-in [EpubParser] until the Phase 1 engine lands.
 *
 * It exists so the module has an executable, testable failure path from day one: it returns
 * [EpubParseResult.Malformed] instead of throwing, which is the contract every real
 * implementation must honour. Delete it in Phase 1.
 */
object PlaceholderEpubParser : EpubParser {

    const val NOT_IMPLEMENTED_REASON = "EPUB parsing is not implemented yet (Phase 1)."

    override fun parse(epub: ByteArray): EpubParseResult =
        EpubParseResult.Malformed(NOT_IMPLEMENTED_REASON)
}
