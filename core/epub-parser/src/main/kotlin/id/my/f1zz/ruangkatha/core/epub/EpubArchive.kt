package id.my.f1zz.ruangkatha.core.epub

import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import java.util.zip.ZipFile
import java.util.zip.ZipEntry

/**
 * Read-only view over an EPUB zip.
 *
 * Entry names are normalized and indexed case-insensitively. Small XML/HTML/CSS entries are
 * cached at open time because the parser reads each chapter and navigation document; binary
 * resources (cover images, fonts) are read on demand so opening a 50-book library does not pin
 * every image in memory. All reads are size-capped: an EPUB is untrusted input and zip bombs
 * should degrade to a warning, not an OOM.
 */
internal class EpubArchive private constructor(
    private val source: ByteArray?,
    private val zipFile: ZipFile?,
    private val indexed: Map<String, ZipEntry>,
    private val lookup: Map<String, String>,
    private val cachedText: MutableMap<String, ByteArray>,
    val warnings: MutableList<EpubWarning>,
) {


    fun find(path: String): String? {
        val raw = path.trim().replace('\\', '/')
        if (raw.isEmpty()) return null
        val candidates = listOf(raw, EpubPath.decodePercent(raw), raw.trimStart('/'))
        for (candidate in candidates) {
            EpubPath.normalizeEntry(candidate)?.let { normalized ->
                lookup[EpubPath.fold(normalized)]?.let { return it }
            }
            lookup[EpubPath.fold(candidate)]?.let { return it }
        }
        return null
    }

    fun exists(path: String): Boolean = find(path) != null

    /** Reads a resource, capped at [maxBytes]. Returns `null` and records a warning on failure. */
    fun read(path: String, maxBytes: Int = MAX_RESOURCE_BYTES): ByteArray? {
        val actual = find(path) ?: return null
        cachedText[actual]?.let { return it.takeIf { bytes -> bytes.size <= maxBytes } }
        if (zipFile != null) {
            val entry = indexed[actual] ?: return null
            return try {
                if (entry.size > maxBytes) {
                    warn(EpubStage.ARCHIVE, "Resource exceeds size limit: $actual")
                    null
                } else {
                    zipFile.getInputStream(entry).use { it.readCapped(maxBytes) }
                }
            } catch (exception: IOException) {
                warn(EpubStage.ARCHIVE, "Could not read $actual", exception)
                null
            }
        }

        return try {
            ZipInputStream(BufferedInputStream(ByteArrayInputStream(checkNotNull(source)))).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val normalized = EpubPath.normalizeEntry(entry.name)
                    if (normalized == actual) {
                        if (entry.size > maxBytes && entry.size >= 0) {
                            warn(
                                EpubStage.ARCHIVE,
                                "Resource $actual is ${entry.size} bytes, over the $maxBytes byte cap",
                            )
                            return null
                        }
                        val bytes = zip.readCapped(maxBytes)
                        if (bytes == null) {
                            warn(
                                EpubStage.ARCHIVE,
                                "Resource $actual exceeded the $maxBytes byte cap while inflating",
                            )
                        }
                        return bytes
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
                null
            }
        } catch (exception: IOException) {
            warn(EpubStage.ARCHIVE, "Could not read $actual", exception)
            null
        }
    }

    fun readText(path: String): String? = read(path, MAX_TEXT_ENTRY_BYTES)?.let(EpubXml::decode)

    private fun warn(stage: EpubStage, message: String, cause: Throwable? = null) {
        warnings += EpubWarning(stage, message, cause)
    }

    companion object {

        private const val MAX_TEXT_ENTRY_BYTES = 8 * 1024 * 1024
        private const val MAX_CACHED_TEXT_BYTES = 64 * 1024 * 1024
        private const val MAX_RESOURCE_BYTES = 32 * 1024 * 1024
        private const val MAX_ENTRY_COUNT = 10_000

        private val TEXT_EXTENSIONS = setOf(
            "xml", "opf", "ncx", "xhtml", "html", "htm", "css", "smil", "svg",
        )

        fun open(source: ByteArray): EpubArchive {
            val entries = HashSet<String>()
            val lookup = HashMap<String, String>()
            val cached = LinkedHashMap<String, ByteArray>()
            val warnings = mutableListOf<EpubWarning>()
            var cachedBytes = 0L

            try {
                ZipInputStream(BufferedInputStream(ByteArrayInputStream(source))).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        val normalized = EpubPath.normalizeEntry(entry.name)
                        if (normalized == null || entry.isDirectory) {
                            if (normalized == null) {
                                warnings += EpubWarning(
                                    EpubStage.ARCHIVE,
                                    "Ignoring archive entry outside the root: ${entry.name}",
                                )
                            }
                            entry = zip.nextEntry
                            continue
                        }
                        if (entries.size >= MAX_ENTRY_COUNT) {
                            throw EpubParseException(
                                EpubStage.ARCHIVE,
                                "EPUB has more than $MAX_ENTRY_COUNT entries",
                            )
                        }
                        if (!entries.add(normalized)) {
                            warnings += EpubWarning(
                                EpubStage.ARCHIVE,
                                "Duplicate archive entry ignored: $normalized",
                            )
                            zip.closeEntry()
                            entry = zip.nextEntry
                            continue
                        }
                        lookup.putIfAbsent(EpubPath.fold(normalized), normalized)

                        val isText = isTextEntry(normalized) || normalized == "mimetype"
                        if (!isText) {
                            zip.closeEntry()
                            entry = zip.nextEntry
                            continue
                        }

                        if (entry.size > MAX_TEXT_ENTRY_BYTES && entry.size >= 0) {
                            warnings += EpubWarning(
                                EpubStage.ARCHIVE,
                                "Text entry $normalized is ${entry.size} bytes; not cached",
                            )
                            zip.closeEntry()
                            entry = zip.nextEntry
                            continue
                        }
                        val bytes = zip.readCapped(MAX_TEXT_ENTRY_BYTES)
                        if (bytes == null) {
                            warnings += EpubWarning(
                                EpubStage.ARCHIVE,
                                "Text entry $normalized exceeded the inflation cap; not cached",
                            )
                        } else if (cachedBytes + bytes.size <= MAX_CACHED_TEXT_BYTES) {
                            cached[normalized] = bytes
                            cachedBytes += bytes.size
                        } else {
                            warnings += EpubWarning(
                                EpubStage.ARCHIVE,
                                "Text cache full; $normalized will be re-read on demand",
                            )
                        }
                        entry = zip.nextEntry
                    }
                }
            } catch (exception: IOException) {
                throw EpubParseException(
                    EpubStage.ARCHIVE,
                    "Not a readable EPUB archive: ${exception.message}",
                    exception,
                )
            }

            return EpubArchive(source, null, emptyMap(), lookup, cached, warnings).checked()
        }

        // The ZipFile stays open only for the lifetime of DefaultEpubParser.parse(file).
        fun open(zip: ZipFile): EpubArchive {
            val index = HashMap<String, ZipEntry>()
            val lookup = HashMap<String, String>()
            val warnings = mutableListOf<EpubWarning>()
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                val name = EpubPath.normalizeEntry(entry.name)
                when {
                    name == null -> warnings += EpubWarning(EpubStage.ARCHIVE, "Ignoring invalid path")
                    index.size >= MAX_ENTRY_COUNT -> throw EpubParseException(EpubStage.ARCHIVE, "Too many entries")
                    index.putIfAbsent(name, entry) != null ->
                        warnings += EpubWarning(EpubStage.ARCHIVE, "Duplicate archive entry ignored: $name")
                    else -> lookup.putIfAbsent(EpubPath.fold(name), name)
                }
            }
            return EpubArchive(null, zip, index, lookup, mutableMapOf(), warnings).checked()
        }

        private fun EpubArchive.checked(): EpubArchive {
            if (lookup.isEmpty()) {
                throw EpubParseException(EpubStage.ARCHIVE, "EPUB archive has no entries")
            }

            val mime = read("mimetype", 256)?.let(EpubXml::decode)?.trim()
            when (mime) {
                null -> warnings += EpubWarning(
                    EpubStage.ARCHIVE,
                    "Missing mimetype entry; continuing with an inferred EPUB",
                )
                "application/epub+zip" -> Unit
                else -> warnings += EpubWarning(
                    EpubStage.ARCHIVE,
                    "Unexpected mimetype '$mime'; continuing",
                )
            }

            return this
        }

        private fun isTextEntry(name: String): Boolean {
            val extension = name.substringAfterLast('.', "").lowercase()
            return extension in TEXT_EXTENSIONS
        }
    }
}

private fun java.io.InputStream.readCapped(maxBytes: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) return null
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
