package id.my.f1zz.bacawok.core.epub

/**
 * Entry point of the in-house EPUB parsing engine.
 *
 * Phase 0 ships this contract only. The container / OPF / spine / NAV-NCX / XHTML
 * implementation — the bulk of the work — is Phase 1 (see PRD §4 "Reference Material" for the
 * traversal order and cover-resolution cascade the implementation must follow).
 */
interface EpubParser {

    /**
     * Parses one EPUB archive.
     *
     * Implementations must never throw for malformed input; return [EpubParseResult.Malformed].
     */
    fun parse(epub: ByteArray): EpubParseResult
}
