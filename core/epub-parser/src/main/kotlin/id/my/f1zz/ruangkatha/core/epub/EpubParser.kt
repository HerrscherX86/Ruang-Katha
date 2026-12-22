package id.my.f1zz.ruangkatha.core.epub

/**
 * Entry point of the in-house EPUB parsing engine.
 *
 * Implementations must never throw for malformed input; return [EpubParseResult.Malformed]
 * instead. Recoverable damage inside a readable publication is reported through
 * [EpubParseResult.Success.warnings].
 *
 * The parser is a plain Kotlin/JVM module: it has no Android framework dependency, so the whole
 * engine (including its real-world corpus) runs as fast JVM unit tests.
 */
interface EpubParser {
    /** Set [loadCover] to false when the caller only needs the reading content. */
    fun parse(file: java.io.File, loadCover: Boolean = true): EpubParseResult

    /**
     * Parses one EPUB archive held in memory.
     *
     * The caller owns the bytes; the parser copies only the text resources it needs and reads
     * binary resources (covers) on demand.
     */
    fun parse(epub: ByteArray): EpubParseResult
}
