# :core:epub-parser

The in-house EPUB engine. Plain Kotlin/JVM: no Android framework types, so the whole engine and
its real-world corpus run as fast JVM unit tests.

```kotlin
val result: EpubParseResult = DefaultEpubParser().parse(epubBytes)

when (result) {
    is EpubParseResult.Success -> {
        val book = result.publication
        book.metadata.title
        book.chapters.filter { it.linear }.forEach { chapter ->
            chapter.document?.blocks // headings, paragraphs, lists, quotes, images, …
        }
        book.toc                   // NAV (preferred) → NCX → synthesized from spine
        book.cover?.bytes          // null when absent or over the size cap
        result.warnings            // recoverable damage, never thrown
    }
    is EpubParseResult.Malformed -> log(result.reason)
}
```

For app-owned files, call `DefaultEpubParser().parse(file)`. It indexes the central directory
with `ZipFile`, reads only requested entries and closes the archive before returning.
Library import uses the default cover extraction. The reader calls
`parse(file, loadCover = false)` to skip loading the cover into memory. Cover images
referenced in chapter content still resolve through `EpubImages`. The byte-array overload handles in-memory sources such as backup records. The corpus test checks
that both paths return the same metadata, chapters, navigation and cover bytes.

## Pipeline

1. **Archive** — `EpubArchive` indexes the zip, normalizes entry names, caches small text
   resources for in-memory archives, and caps every read (zip-bomb defence).
2. **Container** — `META-INF/container.xml` → OPF path. Case/percent-encoding tolerant.
3. **Package** — OPF: Dublin Core metadata (namespace-aware), manifest, spine order/linear
   flags, NAV/NCX pointers, and the cover cascade (EPUB 3 `cover-image` → EPUB 2
   `<meta name="cover">` → filename heuristic → first image).
4. **Content** — each spine XHTML document → `EpubContentDocument` with block-level structure
   and inline styling. Links, images and stylesheets resolve relative to the chapter.
5. **Navigation** — NAV preferred, NCX fallback, otherwise synthesized from chapter titles.

## Guarantees

- `parse` never throws for malformed input; structural failures become
  `EpubParseResult.Malformed`, recoverable ones become `EpubWarning`s.
- XML never loads external DTDs or entities. Named HTML entities are rewritten to numeric
  references first, so XHTML 1.1 documents with `&nbsp;`/`&mdash;` still parse offline.
- Every resource read is size-capped; a zip bomb or oversized cover degrades instead of
  exhausting memory.
- Paths exposed by the model are archive-root-relative and normalized, so consumers never
  re-implement OPF-directory or NAV-directory resolution.

## Tests

```sh
./gradlew :core:epub-parser:test
```

- Unit tests per stage, including malformed input at each one.
- Eleven committed real-world books (EPUB 2 + NCX, EPUB 3 + NAV, multiple producers) in
  `src/test/resources/corpus/`; see its README for provenance and licensing.
- A generated messy archive covering case mismatches, percent-encoded paths, missing files,
  unknown spine ids, and no NAV/NCX.

## Known limitations (by design for v1)

- No DRM/encrypted content.
- No fixed-layout/CFI rendering; the model targets reflowable reading.
- CSS is referenced but not interpreted; the reader applies its own typography.
- `text/html` documents that are not well-formed XML are reported as content warnings rather
  than parsed with an HTML5 recovery algorithm.
- `xml:base` is not applied.
