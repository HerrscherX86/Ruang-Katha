package id.my.f1zz.bacawok.core.epub

/**
 * Outcome of a parse attempt.
 *
 * Malformed input is a value, not an exception: the engine is expected to hit a broad range of
 * real-world files (`epub-metadata.ts` fans out to Calibre, Sigil and publisher exports), so
 * unsupported structures degrade to [Malformed] instead of crashing the caller.
 */
sealed interface EpubParseResult {

    /** The container was understood and produced a publication. */
    data class Success(val publication: EpubPublication) : EpubParseResult

    /** The input could not be parsed; [reason] is safe to surface in logs. */
    data class Malformed(val reason: String, val cause: Throwable? = null) : EpubParseResult
}
