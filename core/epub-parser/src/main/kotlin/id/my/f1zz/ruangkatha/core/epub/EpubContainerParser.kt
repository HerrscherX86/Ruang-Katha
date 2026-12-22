package id.my.f1zz.ruangkatha.core.epub

import org.w3c.dom.Element

/** Resolved OPF location plus any non-fatal container problems. */
internal data class EpubContainer(
    val opfPath: String,
    val warnings: List<EpubWarning>,
)

/**
 * Parses `META-INF/container.xml` to find the package document.
 *
 * The container is the one entry point that must exist: without it there is no way to know
 * which rootfile is the publication, so failures here are fatal rather than warnings.
 */
internal object EpubContainerParser {

    private const val CONTAINER_PATH = "META-INF/container.xml"

    fun parse(archive: EpubArchive): EpubContainer {
        val bytes = archive.read(CONTAINER_PATH)
            ?: throw EpubParseException(
                EpubStage.CONTAINER,
                "Missing $CONTAINER_PATH",
            )

        val document = EpubXml.parse(bytes, EpubStage.CONTAINER, CONTAINER_PATH)
        val rootfiles = document.elementsNamed("rootfile")
            .filter { it.getAttribute("full-path").isNotBlank() }
        if (rootfiles.isEmpty()) {
            throw EpubParseException(
                EpubStage.CONTAINER,
                "container.xml has no rootfile with a full-path",
            )
        }

        val selected = rootfiles.firstOrNull {
            it.getAttribute("media-type") == OEBPS_PACKAGE_MEDIA_TYPE
        } ?: rootfiles.first()

        val declaredPath = selected.getAttribute("full-path")
        val actualPath = archive.find(declaredPath)
            ?: throw EpubParseException(
                EpubStage.CONTAINER,
                "OPF file not found in archive: $declaredPath",
            )

        val warnings = buildList {
            if (rootfiles.size > 1) {
                add(
                    EpubWarning(
                        EpubStage.CONTAINER,
                        "container.xml declares ${rootfiles.size} rootfiles; using $actualPath",
                    ),
                )
            }
            if (selected.getAttribute("media-type") != OEBPS_PACKAGE_MEDIA_TYPE) {
                add(
                    EpubWarning(
                        EpubStage.CONTAINER,
                        "Rootfile $actualPath has no OEBPS package media type; using it anyway",
                    ),
                )
            }
        }

        return EpubContainer(opfPath = actualPath, warnings = warnings)
    }

    private const val OEBPS_PACKAGE_MEDIA_TYPE = "application/oebps-package+xml"
}

/** Local-name lookup that tolerates missing namespaces while preferring the real DC element. */
internal fun Element.elements(localName: String): List<Element> =
    childElements().filter { it.localNameOrTag == localName }
