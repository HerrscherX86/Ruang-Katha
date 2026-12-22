package id.my.f1zz.ruangkatha.core.epub

/**
 * Outcome of a parse attempt.
 *
 * Malformed input is a value, not an exception: the engine is expected to hit a broad range of
 * real-world files (Gutenberg, Calibre, Sigil, publisher exports), so unsupported structures
 * degrade to [Malformed] instead of crashing the caller. Recoverable damage inside an otherwise
 * usable book is reported through [Success.warnings] rather than failing the whole publication.
 */
sealed interface EpubParseResult {

    /** The publication was understood. [warnings] lists recoverable problems. */
    data class Success(
        val publication: EpubPublication,
        val warnings: List<EpubWarning> = emptyList(),
    ) : EpubParseResult

    /** The input could not be parsed; [reason] is safe to surface in logs. */
    data class Malformed(val reason: String, val cause: Throwable? = null) : EpubParseResult
}

/** Parser stage a [EpubWarning] came from. */
enum class EpubStage {
    ARCHIVE,
    CONTAINER,
    PACKAGE,
    MANIFEST,
    SPINE,
    TOC,
    CONTENT,
    COVER,
}

/**
 * A recoverable parsing problem.
 *
 * Warnings are deliberately part of the success value: a missing NCX, one broken manifest
 * reference, or a single unparseable chapter must not make an otherwise readable book unusable.
 */
data class EpubWarning(
    val stage: EpubStage,
    val message: String,
    val cause: Throwable? = null,
)
