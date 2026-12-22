package id.my.f1zz.ruangkatha.core.epub

import java.text.Normalizer
import java.util.Locale

/** Internal failure that carries the stage it belongs to; [DefaultEpubParser] converts it. */
internal class EpubParseException(
    val stage: EpubStage,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** Result of resolving an EPUB `href` against the document that contains it. */
internal sealed interface Href {

    /** A path inside the archive, with an optional fragment. */
    data class Internal(val path: String, val fragment: String?) : Href

    /** An `http(s)`, `mailto:`, or other scheme the app cannot open offline. */
    data class External(val url: String) : Href
}

/**
 * EPUB path rules.
 *
 * Real archives are inconsistent: some paths are percent-encoded, some use backslashes, some
 * differ only by case, and `href`s are resolved relative to the *document that contains them*
 * (the OPF for manifest items, the NAV/NCX for navigation links, the chapter for images), never
 * the archive root. All archive paths exposed by the parser are normalized so consumers never
 * repeat these rules.
 */
internal object EpubPath {

    private val SCHEME = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

    fun directoryOf(path: String): String {
        val slash = path.lastIndexOf('/')
        return if (slash < 0) "" else path.substring(0, slash)
    }

    fun fileNameOf(path: String): String = path.substringAfterLast('/')

    /** Normalizes an archive entry name, rejecting anything that escapes the archive root. */
    fun normalizeEntry(raw: String): String? = normalize(raw, baseDir = "")

    /**
     * Resolves [rawHref] relative to [baseDocument] (a full archive path).
     *
     * Returns `null` for empty/blank hrefs and for paths that climb above the archive root.
     */
    fun resolve(baseDocument: String, rawHref: String): Href? {
        val href = rawHref.trim()
        if (href.isEmpty()) return null

        if (href.startsWith("#")) {
            return Href.Internal(
                path = baseDocument,
                fragment = decodePercent(href.removePrefix("#")).takeIf { it.isNotEmpty() },
            )
        }
        if (SCHEME.containsMatchIn(href) || href.startsWith("//")) {
            return Href.External(href)
        }

        val beforeFragment = href.substringBefore('#')
        val fragment = href.substringAfter('#', "").takeIf { href.contains('#') }
            ?.let(::decodePercent)
            ?.takeIf { it.isNotEmpty() }
        val pathPart = beforeFragment.substringBefore('?')
        val decoded = decodePercent(pathPart).replace('\\', '/')
        if (decoded.isEmpty()) {
            return Href.Internal(baseDocument, fragment)
        }

        val rootRelative = decoded.startsWith('/')
        val baseDir = if (rootRelative) "" else directoryOf(baseDocument)
        val path = normalize(decoded, baseDir) ?: return null
        return Href.Internal(path, fragment)
    }

    /**
     * Applies NFC and lower-casing so lookups survive the case and Unicode-form mismatches that
     * are common in hand-built or Windows-produced archives.
     */
    fun fold(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFC).lowercase(Locale.ROOT)

    /** Decodes `%XX` escapes without treating `+` as a space (it is literal in paths). */
    fun decodePercent(value: String): String {
        if ('%' !in value) return value
        val out = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '%' && index + 2 < value.length) {
                val high = Character.digit(value[index + 1], 16)
                val low = Character.digit(value[index + 2], 16)
                if (high >= 0 && low >= 0) {
                    out.append(((high shl 4) or low).toChar())
                    index += 3
                    continue
                }
            }
            out.append(char)
            index++
        }
        return out.toString()
    }

    private fun normalize(path: String, baseDir: String): String? {
        val combined = when {
            baseDir.isEmpty() -> path
            path.isEmpty() -> baseDir
            else -> "$baseDir/$path"
        }
        val segments = ArrayDeque<String>()
        for (segment in combined.replace('\\', '/').split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (segments.isEmpty()) return null else segments.removeLast()
                else -> segments.addLast(segment)
            }
        }
        return segments.joinToString("/").ifEmpty { null }
    }
}
