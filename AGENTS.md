# Ruang Katha — agent guide

Ruang Katha is a local-only EPUB reader for Android (phone + tablet), built as a portfolio
project. The product contract is [`epub-reader-prd.md`](epub-reader-prd.md); read it before
changing scope. It uses MVI + Clean Architecture, a hand-written EPUB parser, custom Compose
pagination, local backups, and a glassmorphism design system built on PrismalAGSL.

## Current status

**Ruang Katha rename and Bookplate A–D implemented. Device review and frame pacing remain open.**

- Application ID and package root are `id.my.f1zz.ruangkatha`. BacaWok installs
  separately. Transfer a library through Settings → Backup & restore. New exports
  use `.ruangkatha` and retain the v1 wire format for older `.bacawok` files.
- [Bookplate](docs/bookplate.md) pairs Books with a searchable Notebook. The active
  book has a pinned resume strip or a single-book card. Search and status filters
  include the active book. Settings opens five focused editors.
- ObserveNotebookUseCase reads a Room projection of books and annotations. A preview
  passes both IDs to the reader. Opening, scrolling and navigating in preview never
  save progress. Read from here adopts the visible anchor after a successful write.
  Annotation edits still save. The Room schema and backup format are unchanged.
- Only the end of the last readable chapter displays 100%. Reaching it during ordinary
  reading saves Finished automatically. Navigation retains manual finish and the
  finished check opens highlight review. Contents respects reachable publisher navigation
  without appending unlisted spine files.

- Holding a displayed illustration opens Save image in paged and scroll modes.
  `SaveBookImageUseCase` reads the original bytes and `BookImageGallery` publishes
  them through MediaStore to Pictures/Ruang Katha after confirmation.

- Status filters and search are temporary. Recently read offers up to five other
  in-progress titles. Settings shares layout and order with the library. Contents and
  annotation searches retain passage navigation. Keep screen on and brightness are
  scoped to the reader session. The preview and paginator share bundled Liberation
  fonts in `:core:ui`. OpenReaderBook reports whether the book has a saved override.

- Settings offers Minimal, Frosted, Liquid (default) and Crystal. The device-local
  DataStore key `glass_style` is separate from book preferences and backups.
  `GlassDefaults.applyStyle` tunes the library, Settings and reader controls while
  keeping the reader tint at or above 88%.

- Shared glass actions and navigation progress wrap Prismal in `:core:ui`. Appearance
  and Settings use fixed selectable segments and Material sliders with Prismal glass
  thumbs. Dragging previews locally and commits on completion.

- The reader toggles bookmarks by content location, including restored IDs and duplicate
  bookmarks at that anchor. Failed removals retry the original location. The header
  opens a navigation sheet with a Prismal slider and an explicit Go action. Finish
  book uses a full-width action in a confirmation panel. See the
  [next UI/UX roadmap](docs/next-ui-ux-roadmap.md).

- ImportBookResult carries the saved ID and title for Open. Matching EPUBs (same length
  and SHA-256) open the existing entry. Bookmark retry preserves the original location.
  Finish book confirms after the position and status commit and offers highlight review.

- Book menus open a selectable details sheet. `ShelfPreferencesUseCase` persists layout
  and ordering in local DataStore. The library retains the visible book and offset
  across Settings and reading. Search stays in memory. The reader keeps one return
  location for contents, annotation and internal link jumps until used or closed.

- Center taps toggle both reader bars in paged and scroll modes. Back restores hidden
  controls before leaving. Settings and Appearance share a live typography preview.
  `ResetReadingPreferencesUseCase` removes the book override so future opens follow
  library defaults. The Room schema and backup format are unchanged.

- [Phase 7A](docs/reading-experience-roadmap.md) features the most recently read
  in-progress book once. Search includes the entire library. Cover thumbnails cache
  a decorative tint and missing art uses a generated jacket. The launcher, library
  and saved bookmark share the ribbon motif.

- Phase 0 was verified on-device on 2026-12-12.
- Phase 1 delivers the in-house Kotlin/JVM EPUB parser, with EPUB 2/3 container, OPF,
  spine, XHTML, cover, and NAV/NCX support. Only `:core:data` depends on the parser.
  Imports stream into private storage. Import and reader use `EpubParser.parse(File)`
  for random access. Reader opens skip cover extraction with `loadCover = false`.
  Backup restore uses the byte-array overload.
  See `core/epub-parser/README.md` for the test corpus and parser contract.
- The library imports EPUBs from the system file picker and Android share sheet. Room stores
  metadata and reading status, and app-private storage holds the EPUB and its cover. The
  library supports grid/list layouts, title/author search, sorting, and confirmed removal.
  Import accepts EPUBs up to 32 MiB.
- The reader uses Compose text measurement for pagination and chapter scrolling. TOC links
  navigate by chapter and fragment. The reader stores content positions and per-book appearance
  settings in Room and updates the library's reading status and Recently read timestamps.
- The reader supports bookmarks, long-press text selection, colored highlights with notes,
  and a per-book annotations panel with jump, edit, removal, and text/Markdown export.
  The annotation ranges use chapter/block/text offsets so they survive repagination.
- Settings saves global theme and reading defaults in Preferences DataStore 1.3.0.
  Per-book Room overrides take priority. Storage counts EPUBs, covers and Room files
  separately from the app cache. Clearing cache preserves the library.
- Local `.ruangkatha` v1 backups include EPUBs, library metadata, positions, per-book
  appearance and annotations. The file is checksummed and unencrypted. Restore matches
  EPUBs by SHA-256, keeps newer progress and preserves existing annotations by ID.
  Device-wide defaults stay local. TTS is outside the revised phase plan.

Phase checklist (update when a gate is met):

| Phase | Scope | Status |
|---|---|---|
| 0 | Foundation: modules, Hilt, glass theme, CI | Complete — verified on API 36 |
| 1 | Custom EPUB parser (container/OPF/spine/TOC/XHTML) | Complete |
| 2 | Library: import (SAF + share), list/grid, Room | Complete — verified on API 33 |
| 3 | Core reader: pagination, TOC, themes, position | Automated checks passed on API 33 — manual corpus review pending |
| 4 | Bookmarks, highlights, annotations, export | Complete — verified on API 33 |
| 5 | Data portability and settings | Complete — verified on API 33 |
| 6 | Polish, accessibility, 50+ book hardening | API 33 workflows passed with 61 books. Smooth scrolling still needs verification |
| 7A | Personal library, resume card, cover styling and ribbon | Implemented — device checks pending |
| 7B | Focus mode, heading pagination, appearance preview and reset | Implemented — device checks pending |
| 8A | Book details, shelf restoration and return to passage | Implemented — device checks pending |
| 8B | Import feedback, bookmark retry, panel fades and finish flow | Implemented — device checks pending |
| 9A | Bookmark toggle and quick reader navigation | Implemented — device checks pending |
| 9B | Glass actions, navigation progress and shared appearance controls | Implemented — device checks pending |
| 9B.1 | Glass presets, Prismal preview and press effects | Implemented — device checks pending |
| 9C | Shelf filters, recent books, reader search, comfort and bundled fonts | Implemented — device checks pending |
| Bookplate A–D | Books, settings directory, reader controls, Notebook and temporary previews | Implemented — device checks pending |

## Commands

Run from the repository root:

```sh
./gradlew test                 # JVM unit tests in every module
./gradlew :core:epub-parser:test   # parser engine + real-world corpus
./gradlew lint                 # Android lint (CI gate)
./gradlew assembleDebug        # debug APK
./gradlew :core:ui:connectedDebugAndroidTest   # glass + Prismal tier proof (API 33+ device)
./gradlew :app:connectedDebugAndroidTest       # app launch, EPUB import, reader, annotations, and library backup tests (API 33+ device)
```

See [Phase 6 checks](docs/phase-6-checks.md) for the opt-in theme and local corpus runs.

CI (`.github/workflows/ci.yml`) runs lint and unit tests only; connected tests are local.
The build uses Gradle 9.4.1 and expects JDK 21 (CI installs Temurin 21). The Android SDK must
provide `platforms;android-37.0` and `build-tools;37.0.0`.

## Module layout

```text
:app                  Application, library and reader activities, Hilt root, EPUB share-intent entry point
:core:common          Injectable dispatchers / shared utilities (plain Kotlin/JVM)
:core:domain          Framework-free models, repository interfaces, use cases (plain Kotlin/JVM)
:core:data            Room library, app-private files, DataStore defaults and local backup
:core:epub-parser     In-house EPUB parser: archive/container/OPF/spine/NAV-NCX/XHTML
                      → framework-free publication model (plain Kotlin/JVM)
:core:ui              Theme + glassmorphism design system (only module that sees PrismalAGSL)
:feature:library      Books and Notebook (MVI ViewModel + stateless screen)
:feature:reader       Reader MVI state, Compose pagination and scrolling, TOC and appearance
:feature:tts          Unused placeholder outside the current phase plan
:feature:settings     Settings, storage management, data export/import
```

Every feature follows the same MVI shape:

- `XxxIntent` — sealed user actions.
- `XxxUiState` — immutable state rendered by the screen.
- `XxxViewModel` — one `StateFlow<UiState>` out, intents in; constructed with use cases only.
- `XxxRoute` — stateful entry point binding the ViewModel; `XxxScreen` stays stateless and
  previewable/testable.

## Hard constraints

- **No Android framework types in `:core:domain` or `:core:epub-parser`.** They are plain
  Kotlin/JVM modules on purpose; the build enforces this. Domain models are mapped in
  `:core:data`, and only `:core:data` may depend on `:core:epub-parser` — do not add the parser
  to `:app` or a feature module.
- **PrismalAGSL is a dependency of `:core:ui` only.** Other modules consume `GlassSurface`,
  `GlassTopBar`, `GlassScaffold`, and `GlassBackground`; never reference
  `com.styropyr0.prismal.*` elsewhere. Per-theme tuning belongs in `GlassDefaults` /
  `RuangKathaTheme`.
- **Local-only data.** No backend, no network data source, no sync module, no account. Do not
  add Retrofit/OkHttp or a `:feature:sync` module. Portability is an explicit file
  export/import in settings.
- **Custom EPUB parser only.** Do not add Readium or another EPUB library. The parser must
  return `Malformed` rather than throw on bad input, and must remain testable on the JVM.
- **Parser damage is a warning, not a failure.** Structural stages (archive, container, OPF,
  manifest, spine) can fail the book; a missing NCX/NAV, broken manifest item, or unparseable
  chapter must degrade to an `EpubWarning` and keep the rest readable. Never load external
  DTDs/entities: EPUBs are untrusted input.
- **minSdk 33 / compileSdk 37 are load-bearing.** minSdk 33 guarantees Prismal's Liquid glass
  tier (no fallback path); compileSdk 37 is required by Prismal and current androidx
  artifacts. Do not lower either without revisiting the PRD and the glass tests.
- **Kotlin 2.2+ and the Compose compiler plugin** are required by PrismalAGSL. Prismal is
  pinned in `gradle/libs.versions.toml`; bump it deliberately and re-run the tier tests.
- **MVI one-way flow.** UI emits intents; reducers/view models own state. Do not mutate state
  from composables or expose mutable state publicly.

## Build gotchas

- `org.gradle.configuration-cache=false` is deliberate: AGP 9.2.1 fails while serializing
  task state. Re-enable only after verifying an AGP fix.
- `android.disallowKotlinSourceSets=false` is required because KSP still uses
  `kotlin.sourceSets`, which AGP 9's built-in Kotlin rejects. Remove when KSP supports AGP 9.
- JitPack is configured only for `com.github.styropyr0:PrismalAGSL`; it is an `implementation`
  dependency of `:core:ui` so its API does not leak to other modules.
- Android library modules use `compileSdk { version = release(37) }` (AGP 9 DSL), not the old
  `compileSdk = 37` form.
- The Android Gradle plugin's built-in Kotlin is in use; do not add the standalone Kotlin
  Android plugin.

## Testing conventions

- JUnit 4 for JVM tests. ViewModel tests use `MainDispatcherRule` + `kotlinx-coroutines-test`.
- Compose UI tests live in `androidTest` and run on an API 33+ device/emulator. Keep them
  stateless (`createComposeRule`) unless the test is specifically exercising the real activity
  (`createAndroidComposeRule`).
- The parser's real-world corpus lives in `core/epub-parser/src/test/resources/corpus` (checked
  in, offline). Keep additions redistributable and update its README. Every parsing stage needs
  a graceful-failure test; `DefaultEpubParser.parse` must never throw.
- Prefer testing behavior over implementation details; keep state-driven screens renderable
  from a plain `UiState` so previews and tests do not need Hilt.

## Keeping this file current

Update `AGENTS.md` in the same change that:

- advances a phase or completes a gate (update the status line and checklist),
- adds/removes a module or changes a public architectural seam,
- changes required commands, SDK levels, or dependency pins,
- adopts or removes a workaround listed under "Build gotchas".

Keep it short and factual: this file is the first thing the next agent (or future you) reads.

_Last updated: 2026-12-22 (Ruang Katha)._
