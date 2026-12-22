package id.my.f1zz.ruangkatha.core.epub

/**
 * The production EPUB parser.
 *
 * Stages, in order: zip archive → `META-INF/container.xml` → OPF (metadata/manifest/spine) →
 * chapter XHTML → NAV/NCX. The first three are structural and fail the book when broken;
 * chapter and navigation problems degrade to [EpubWarning]s so one bad file cannot make an
 * otherwise readable publication unusable.
 *
 * This class is stateless and safe to share; each call builds its own archive view.
 */
class DefaultEpubParser : EpubParser {

    override fun parse(epub: ByteArray): EpubParseResult {
        if (epub.isEmpty()) {
            return EpubParseResult.Malformed("EPUB input is empty")
        }
        return safely { parsePublication(EpubArchive.open(epub)) }
    }

    override fun parse(file: java.io.File, loadCover: Boolean): EpubParseResult = safely {
        java.util.zip.ZipFile(file).use { parsePublication(EpubArchive.open(it), loadCover) }
    }

    private inline fun safely(parse: () -> EpubParseResult): EpubParseResult {
        return try {
            parse()
        } catch (exception: EpubParseException) {
            EpubParseResult.Malformed(
                reason = "${exception.stage.name.lowercase()} stage failed: ${exception.message}",
                cause = exception.cause ?: exception,
            )
        } catch (exception: Exception) {
            EpubParseResult.Malformed(
                reason = "Unexpected EPUB parse failure: ${exception.message}",
                cause = exception,
            )
        }
    }

    private fun parsePublication(archive: EpubArchive, loadCover: Boolean = true): EpubParseResult {
        val warnings = archive.warnings.toMutableList()

        val container = EpubContainerParser.parse(archive)
        warnings += container.warnings

        val packageDocument = EpubPackageParser.parse(archive, container.opfPath)
        warnings += packageDocument.warnings
        val manifestById = packageDocument.manifest.associateBy { it.id }

        // Each chapter resolves links against the same manifest.
        val mediaTypesByHref = buildMap {
            for (item in packageDocument.manifest) {
                item.mediaType?.let { put(item.href, it) }
            }
        }
        val chapters = packageDocument.spine.map { reference ->
            val item = manifestById.getValue(reference.idref)
            val document = if (item.isContentDocument()) {
                try {
                    EpubContentParser.parse(
                        archive = archive,
                        chapterHref = item.href,
                        mediaType = item.mediaType,
                        mediaTypesByHref = mediaTypesByHref,
                    ).also { result ->
                        warnings += result.warnings
                    }.document
                } catch (exception: EpubParseException) {
                    warnings += EpubWarning(
                        stage = EpubStage.CONTENT,
                        message = "Skipping unparseable chapter ${item.href}: ${exception.message}",
                        cause = exception.cause ?: exception,
                    )
                    null
                }
            } else {
                warnings += EpubWarning(
                    stage = EpubStage.CONTENT,
                    message = "Skipping non-XHTML spine item ${item.href} " +
                        "(media type ${item.mediaType ?: "unknown"})",
                )
                null
            }

            EpubChapter(
                manifestId = item.id,
                href = item.href,
                mediaType = item.mediaType,
                linear = reference.linear,
                document = document,
            )
        }

        val toc = EpubTocParser.parse(archive, packageDocument, chapters)
        warnings += toc.warnings

        val cover = packageDocument.cover?.takeIf { loadCover }?.let { item ->
            val bytes = archive.read(item.href, MAX_COVER_BYTES)
            if (bytes == null) {
                warnings += EpubWarning(
                    EpubStage.COVER,
                    "Cover image ${item.href} could not be read within the $MAX_COVER_BYTES byte cap",
                )
            }
            EpubCover(href = item.href, mediaType = item.mediaType, bytes = bytes)
        }

        return EpubParseResult.Success(
            publication = EpubPublication(
                version = packageDocument.version,
                metadata = packageDocument.metadata,
                manifest = packageDocument.manifest,
                chapters = chapters,
                toc = toc.entries,
                cover = cover,
            ),
            warnings = warnings,
        )
    }

    private fun EpubManifestItem.isContentDocument(): Boolean {
        if (mediaType == MEDIA_TYPE_XHTML || mediaType == MEDIA_TYPE_HTML) return true
        if (mediaType != null) return false
        // Missing media types are a common malformed-export wart; fall back to the extension.
        return href.substringAfterLast('.', "").lowercase() in setOf("xhtml", "html", "htm")
    }

    private companion object {
        const val MEDIA_TYPE_XHTML = "application/xhtml+xml"
        const val MEDIA_TYPE_HTML = "text/html"
        const val MAX_COVER_BYTES = 4 * 1024 * 1024
    }
}
