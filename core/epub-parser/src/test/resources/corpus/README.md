# EPUB parser test corpus

These files are committed so `:core:epub-parser:test` runs offline, deterministically, and
against real publications rather than only hand-built fixtures. Do not replace them with
network downloads at test time.

| File | Source | Format | What it covers |
|---|---|---|---|
| `alice-epub2.epub` | [Gutenberg #11](https://www.gutenberg.org/ebooks/11) | EPUB 2 + NCX | NCX tree, XHTML 1.1 DOCTYPE, fragments |
| `time-machine-epub2.epub` | [Gutenberg #35](https://www.gutenberg.org/ebooks/35) | EPUB 2 + NCX | second producer output, cover meta |
| `jekyll-hyde-epub2.epub` | [Gutenberg #43](https://www.gutenberg.org/ebooks/43) | EPUB 2 + NCX | lowercase title metadata |
| `christmas-carol-epub2.epub` | [Gutenberg #46](https://www.gutenberg.org/ebooks/46) | EPUB 2 + NCX | long title/subtitle |
| `art-of-war-epub2.epub` | [Gutenberg #132](https://www.gutenberg.org/ebooks/132) | EPUB 2 + NCX | non-Latin author metadata |
| `yellow-wallpaper-epub2.epub` | [Gutenberg #1952](https://www.gutenberg.org/ebooks/1952) | EPUB 2 + NCX | short story structure |
| `alice-epub3.epub` | [Gutenberg #11](https://www.gutenberg.org/ebooks/11) | EPUB 3 + NAV + NCX | NAV preferred over NCX, cover-image property |
| `frankenstein-epub3.epub` | [Gutenberg #84](https://www.gutenberg.org/ebooks/84) | EPUB 3 + NAV + NCX | many chapters, embedded cover |
| `childrens-literature-epub3.epub` | [IDPF EPUB 3 sample](https://github.com/IDPF/epub3-samples/tree/main/30/childrens-literature) | EPUB 3 + NAV + NCX | multiple DC titles/creators, CSS/images |
| `wasteland-epub3.epub` | [IDPF EPUB 3 sample](https://github.com/IDPF/epub3-samples/tree/main/30/wasteland) | EPUB 3 + NAV + NCX | poetry markup, CC license metadata |
| `hefty-water-epub3.epub` | [IDPF EPUB 3 sample](https://github.com/IDPF/epub3-samples/tree/main/30/hefty-water) | EPUB 3 + NAV, no NCX | minimal package, no cover, no creator |

A deliberately messy archive is generated in `DefaultEpubParserTest` rather than checked in:
case-mismatched container/OPF paths, a percent-encoded chapter href, a missing manifest file,
an unknown spine idref, and no NAV/NCX.

## Licensing

- Project Gutenberg files are public domain in the United States. Their embedded license
  metadata is preserved in the archives.
- IDPF EPUB 3 samples are licensed under
  [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) unless the sample table says
  otherwise. They were repackaged from the repository source with `mimetype` stored first.

## Updating the corpus

Keep the set mixed (EPUB 2 and 3, NAV and NCX, at least three toolchains) and keep the total
size small. Every file must remain redistributable. Add a row above when adding a file, and
assert the publication's structural expectations in `DefaultEpubParserTest`.
