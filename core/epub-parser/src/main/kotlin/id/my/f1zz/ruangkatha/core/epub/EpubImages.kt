package id.my.f1zz.ruangkatha.core.epub

import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

/** Reads only requested, normalized archive resources without extracting them onto disk. */
object EpubImages {
    fun read(file: File, paths: Set<String>): Map<String, ByteArray> {
        if (paths.isEmpty()) return emptyMap()
        return ZipFile(file).use { zip ->
            val names = HashMap<String, java.util.zip.ZipEntry>()
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (!entry.isDirectory) {
                    EpubPath.normalizeEntry(entry.name)?.let {
                        names.putIfAbsent(EpubPath.fold(it), entry)
                    }
                }
            }
            var remaining = MAX_CHAPTER_BYTES
            buildMap {
                for (path in paths) {
                    val entry = names[EpubPath.fold(path)] ?: continue
                    val limit = minOf(remaining, MAX_IMAGE_BYTES)
                    if (limit == 0 || entry.size > limit) continue
                    val bytes = try {
                        zip.getInputStream(entry).use { it.readNBytes(limit + 1) }
                    } catch (_: IOException) {
                        continue
                    }
                    if (bytes.size <= limit) {
                        put(path, bytes)
                        remaining -= bytes.size
                    }
                }
            }
        }
    }

    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
    private const val MAX_CHAPTER_BYTES = 32 * 1024 * 1024
}
