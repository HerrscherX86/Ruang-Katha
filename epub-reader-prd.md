# Product Requirements Document: EPUB Reader for Android

**Status:** Draft v1
**Owner:** Solo developer (portfolio project)
**Platform:** Android (phone + tablet)
**UI Toolkit:** Jetpack Compose
**Architecture:** MVI + Clean Architecture

---

## 1. Overview

A modern, full-featured EPUB reader for Android, built entirely with Jetpack Compose, showcasing clean architecture, reactive state management (MVI), and thoughtful UX around long-form reading. This is a personal/portfolio project intended to demonstrate strong Android engineering practices as much as it is a usable reading app.

## 2. Goals

- Build a polished, production-quality reading experience for EPUB files.
- Demonstrate MVI + Clean Architecture done well, at a scale that's non-trivial (parsing, rendering, background sync, TTS).
- Produce something portfolio-worthy: clean code, tests, and a genuinely nice UI.

### Non-Goals (v1)
- Supporting formats other than EPUB (no PDF, MOBI, CBZ, etc.)
- Social/community features (reviews, shared libraries, sharing highlights publicly)
- Monetization (no ads, no IAP) — can be reconsidered later
- iOS or desktop clients

## 3. Target User

Primarily the developer's own use case: someone who reads a personal collection of EPUBs (not tied to a specific store like Kindle/Play Books) and wants a clean, ad-free, customizable reading experience, potentially across more than one device.

## 4. Design Language: Glassmorphism

The app's visual identity is built around **glassmorphism** — translucent, frosted-glass surfaces with soft blur, subtle borders, and layered depth over a colorful or blurred background.

**Core visual principles:**
- Frosted/blurred translucent surfaces for cards, top bars, bottom sheets, and the reader's control overlay, implemented via **PrismalAGSL** (`com.github.styropyr0:Prismal`), a Jetpack Compose liquid-glass library, rather than hand-rolled `Modifier.blur`/`RenderEffect` code.
- Soft, low-opacity borders (1dp, ~white/light at low alpha) to define glass edges without hard lines.
- Subtle drop shadows for depth, avoiding harsh Material elevation shadows.
- Vibrant, softly blurred background gradients or artwork (e.g., blurred book cover as the reader background) behind glass panels, so the blur effect has something to refract.
- Restrained color palette: neutral glass panels + one or two accent colors per theme (light/dark/sepia/OLED all need their own glass tuning, since translucency reads very differently on black vs. white).
- Motion: gentle scale/opacity transitions when glass panels appear (e.g., reader controls, TOC drawer, bottom sheets) rather than hard cuts.

**Where it applies:**
- Library screen: glass app bar, glass search field, book cards can have a subtle glass hover/selection state.
- Reader: floating glass toolbar/overlay for TOC, TTS controls, and settings, over a blurred backdrop of the page or cover.
- Bottom sheets (chapter list, highlight color picker, TTS controls) as frosted glass panels.

**Engineering note:** The glassmorphism effect is implemented with **PrismalAGSL** (`com.github.styropyr0:Prismal`, not to be confused with the older View-system/OpenGL ES `styropyr0/Prismal`) — a Compose-native liquid-glass library that samples live content behind a surface and refracts it at the edges with spring-physics touch response, degrading automatically across API levels (Legacy 25–30, Standard 31–32, Liquid 33+). With **minSdk set to Android 13 (API 33)**, the app always runs on the **Liquid** tier: full AGSL refraction, dispersion, and gradient glass — no legacy/standard fallback path needs to be built or tested. This requires **Kotlin 2.2+** (hard requirement of the library, incompatible Kotlin metadata otherwise) and the `org.jetbrains.kotlin.plugin.compose` plugin applied at the app-module level. Build a small set of reusable Compose wrapper components in `:core:ui` (e.g., `GlassSurface`, `GlassTopBar`) around Prismal's APIs so the effect is applied consistently rather than per-screen.

## 5. Feature Set (v1 — Full-Featured)

### 5.1 Library Management
- Import EPUB files from device storage (SAF file picker) or shared-to-app (share sheet intent).
- Auto-extract and cache metadata: title, author, cover image, description.
- Library grid/list view with sorting (title, author, date added, recently read) and search.
- Delete / remove from library.
- Reading status per book: Unread, In Progress, Finished.

### 5.2 Reading Experience
- Paginated and continuous-scroll reading modes.
- Font family, size, line spacing, and margin controls.
- Light, dark, sepia, and true-black (OLED) themes; optional custom theme.
- Table of contents navigation (from EPUB nav/spine).
- Chapter progress and whole-book progress indicators.
- Brightness control within the reader (independent of system brightness, optional).
- Tap zones / gestures for page turn and menu toggle.
- Screen-orientation and keep-screen-on options while reading.

### 5.3 Bookmarks & Annotations
- Bookmark any page/position.
- Text selection → highlight (with color choice) and inline notes.
- Annotation list view per book, exportable as plain text/Markdown.
- Jump back to any highlight/bookmark from a dedicated panel.

### 5.4 Text-to-Speech (TTS)
- Read current chapter aloud using Android's TTS engine.
- Playback controls: play/pause, skip sentence/paragraph, speed adjustment.
- Auto-scroll/highlight of the sentence being read.
- Continue TTS in background via a foreground service + media notification controls.

### 5.5 Data Storage (Local-Only, No Backend Sync)
- All app data — library metadata, reading position, bookmarks, highlights/annotations, and settings — is stored **locally on-device only** (Room + DataStore). No network sync, no account/sign-in.
- No server, no cloud backend, no cross-device sync in v1. The app must work fully offline, always.
- Manual portability instead of sync: user can export/import their annotations/bookmarks/reading-progress as a local file (e.g., JSON) via the system file picker, so they can manually move data between devices if they want to — this is a deliberate, explicit action, not automatic sync.

### 5.6 Settings
- Theme and reading defaults.
- TTS voice/engine selection.
- Export/import of library data (bookmarks, highlights, progress) to/from a local file.
- Storage management (clear cache, view space used by library).

## 6. Architecture

### 6.1 Pattern: MVI + Clean Architecture

**Layers:**
- **Presentation (Compose UI + ViewModels):** Each screen has a `ViewModel` exposing a single `StateFlow<UiState>` and accepting `Intent`/`Action` sealed classes. One-way data flow: `View → Intent → ViewModel → Reducer → State → View`.
- **Domain:** Use cases (interactors) encapsulating business logic (e.g., `ImportBookUseCase`, `GetLibraryUseCase`, `ExportLibraryDataUseCase`), plus domain models independent of Android framework classes.
- **Data:** Repositories implementing domain interfaces, backed by:
  - Local: Room database (library metadata, bookmarks, highlights, reading progress) + file storage for EPUB/cover assets. This is the *only* persistence layer — no remote/network data source in v1.
  - EPUB parsing: a **custom-built parser module** (own EPUB/OPF/OPS/XHTML parsing, no third-party EPUB library) behind a domain-friendly interface, so the rest of the app depends on domain models, not the parser's internals.

**Modularization (proposed):**
```
:app
:core:ui          (Compose theme, glassmorphism design system components)
:core:domain      (use cases, domain models, repository interfaces)
:core:data        (Room, DataStore, repository implementations)
:core:common      (shared utils, dispatchers, result types)
:core:epub-parser (custom EPUB parsing engine — container/OPF/spine/nav/XHTML parsing)
:feature:library
:feature:reader
:feature:tts
:feature:settings
```
This keeps feature modules independently testable and keeps the reader/TTS/parsing logic — the most complex parts — cleanly separated. Note there's no `:feature:sync` module: sync is intentionally out of scope, and export/import is a small piece of `:feature:settings` rather than its own module.

### 6.2 Key Technical Components
- **EPUB parsing/rendering:** Custom parser, built in-house. Responsibilities: unzip the EPUB container, parse `container.xml` → OPF (manifest/spine) → NAV/NCX (table of contents) → individual XHTML content documents, and expose a clean domain model (chapters, spine order, TOC tree, resource references for images/fonts/CSS). This is the highest-effort, highest-risk part of the project — see Risks.
- **Local persistence:** Room for structured data (library, bookmarks, highlights, progress); DataStore for preferences.
- **Background work:** `Foreground Service` for TTS playback (so reading-aloud survives navigating away/screen off). No `WorkManager` sync jobs needed given no backend.
- **DI:** Hilt.
- **Async:** Kotlin Coroutines + Flow throughout.
- **UI / glass effects:** `PrismalAGSL` (`com.github.styropyr0:Prismal`) for all glassmorphism surfaces. Requires **Kotlin 2.2+** and the `org.jetbrains.kotlin.plugin.compose` plugin — this is now a hard baseline for the whole project, not just `:core:ui`.
- **Rendering approach for reader:** Since the parser is custom, the reader also needs a custom text-layout/pagination approach in Compose (rather than relying on a library's built-in renderer) — likely built on Compose's `Text`/`AnnotatedString` with custom pagination logic based on measured layout.
- **Testing:** JUnit + Turbine (Flow testing) for ViewModels/use cases; Compose UI testing for critical screens; a solid unit-test suite specifically around the EPUB parser given it's bespoke and easy to get subtly wrong (encoding edge cases, malformed manifests, missing NCX, etc.).

## 7. Success Metrics (portfolio context)

Since this isn't a commercial app, "success" is measured by:
- Clean, well-tested, well-documented codebase suitable for a portfolio/GitHub showcase.
- App handles a real personal library (50+ books, various EPUB producers/tools) without crashing or mis-rendering.
- The custom parser correctly handles a broad sample of real-world EPUB 2 and EPUB 3 files, not just clean/simple test files.
- All features work fully offline, since there's no backend to depend on.

## 8. Development Phases

Each phase has a concrete target and explicit **passing conditions** — the phase isn't "done" until its passing conditions are met, so scope doesn't quietly slide forward.

### Phase 0 — Project Foundation
**Target:** Project skeleton with all modules wired together, empty but building, with CI running.
**Passing conditions:**
- All modules in the proposed structure (`:core:*`, `:feature:*`) exist and compile.
- Kotlin 2.2+ and `org.jetbrains.kotlin.plugin.compose` applied at the app-module level; `PrismalAGSL` dependency added and verified working on a minSdk-33 device/emulator.
- Hilt DI graph builds with at least a placeholder binding per layer.
- Base Compose theme scaffolded, including the glassmorphism `GlassSurface`/`GlassTopBar` components built on PrismalAGSL (can be visually rough, but functional and reused, not one-off).
- CI pipeline runs lint + unit tests on push.

### Phase 1 — Custom EPUB Parser (Core Engine)
**Target:** A working parser that can take an arbitrary `.epub` file and produce a domain model (metadata, spine order, TOC tree, chapter content, resource references).
**Passing conditions:**
- Successfully parses a curated test set of at least 10 real-world EPUB files (mix of EPUB 2 and EPUB 3, from different producers: Calibre, Sigil, publisher-exported, etc.), including at least one deliberately messy/non-standard file.
- Unit tests cover: container/OPF parsing, spine ordering, NAV/NCX → TOC tree construction, and at least one malformed-input case per stage (missing NCX, broken manifest reference, etc.) that fails gracefully rather than crashing.
- Parser is fully decoupled behind a domain interface — no Android framework dependency inside `:core:epub-parser`.

### Phase 2 — Library (Import + List)
**Target:** User can import EPUBs into the app and see them in a library screen, in the glassmorphism design.
**Passing conditions:**
- Import via SAF file picker and via share-sheet both work end-to-end and persist to Room.
- Library grid/list renders with cover, title, author, and reading status; sorting and search work.
- Delete removes the book and its cached assets from local storage.
- Glass-styled app bar/search field implemented and visually consistent with the design language.

### Phase 3 — Core Reader
**Target:** User can open a book and read it, page by page, with working navigation.
**Passing conditions:**
- Custom pagination renders chapter content correctly for the Phase 1 test EPUB set, including embedded images and basic inline styling.
- TOC navigation jumps to the correct chapter/section.
- Font size/family, line spacing, margins, and all four themes (light/dark/sepia/OLED) are switchable and persist per-book or globally (decide during implementation).
- Reading position (page/scroll offset) is saved and restored on reopen.
- Glass floating toolbar/overlay for reader controls implemented.

### Phase 4 — Bookmarks & Annotations
**Target:** User can bookmark, highlight, and annotate while reading, and review these later.
**Passing conditions:**
- Text selection → highlight (with color choice) works reliably across the custom-rendered text.
- Bookmarks and highlights persist in Room and survive app restarts.
- A dedicated panel lists all bookmarks/highlights per book and jumping to one navigates correctly.
- Export of annotations to a plain text/Markdown file works.

### Phase 5 — Text-to-Speech
**Target:** User can have the current chapter read aloud, with controls and background playback.
**Passing conditions:**
- TTS reads chapter content in correct order, respecting paragraph/sentence boundaries.
- Play/pause/skip/speed controls work and reflect state accurately.
- Auto-highlighting of the currently-spoken sentence stays in sync with paginated content.
- Playback continues via foreground service with working media notification when the app is backgrounded.

### Phase 6 — Data Portability & Settings
**Target:** Settings screen complete, including manual export/import of library data.
**Passing conditions:**
- Export produces a single file containing library metadata, bookmarks, highlights, and reading progress.
- Import correctly restores that data on a fresh install/device without duplicating existing entries.
- Storage management (cache clearing, space usage) is accurate.

### Phase 7 — Polish & Hardening
**Target:** Release-quality pass across the whole app.
**Passing conditions:**
- Glassmorphism styling is visually consistent across every screen and all four themes (verified blur/contrast is legible in each theme, not just default).
- App handles a 50+ book personal library without noticeable jank (scroll, search, open).
- Accessibility pass done: TalkBack labels on key controls, minimum touch targets, sufficient contrast on glass surfaces.
- No crashes across the full Phase 1 EPUB test set plus at least 10 additional "found in the wild" files.
- Test coverage in place for all use cases and the parser; critical screens have Compose UI tests.

## 9. Risks

- **Custom EPUB parser** is the single biggest risk — building a correct, robust EPUB/OPF/XHTML parser from scratch (rather than using an existing library) means owning a lot of edge-case handling (encodings, malformed markup, EPUB2 vs EPUB3 differences). This justifies giving it its own dedicated phase (Phase 1) with a real-world test corpus before anything else is built on top of it.
- **Custom pagination + TTS sync** (highlighting the currently-spoken sentence while paginated, on top of a custom-rendered text layout) is non-trivial and may need its own spike/prototype.
- **Glassmorphism on all themes** — even with PrismalAGSL handling the refraction/blur pipeline, translucency needs separate visual tuning per theme (especially OLED true-black and sepia), or it risks looking broken or illegible rather than intentional; budget real design time for this, not just implementation time.
- **Third-party glass library dependency** — PrismalAGSL is a young/niche library; pin a specific version, and have a fallback plan (e.g., a manual `RenderEffect`-based glass component) in case of bugs, abandonment, or Kotlin-version conflicts with other dependencies, since it hard-requires Kotlin 2.2+.
- **No sync = single point of data loss** — since all data is local-only, losing/wiping the device loses everything unless the user manually exports. Worth making export easy to discover, even though it's a manual step by design.

## 10. Reference Material

**`epub-metadata.ts`** (existing personal implementation, Node/TypeScript, uses `adm-zip` + `fast-xml-parser`) is available as a reference for the custom parser's design — **not** as portable code, since the target platform is Kotlin/Android.

**What it's useful for:**
- Correct EPUB traversal order: `META-INF/container.xml` → OPF path → manifest.
- Cover image resolution fallback cascade, in priority order: (1) manifest item with `properties="cover-image"` (EPUB3), (2) `<meta name="cover" content="ID">` pointing at a manifest id (EPUB2), (3) heuristic match on id/href containing "cover", (4) first image item in the manifest. Real-world EPUBs are inconsistent about which convention they use, so this cascade should be replicated rather than re-derived.
- Resolving `href` values relative to the **OPF file's directory**, not the archive root.
- Path normalization + case-insensitive zip entry lookup, to avoid "file not found" bugs from encoded/mismatched-case paths.
- Defensive error handling that returns a safe partial/empty result instead of throwing, appropriate for a parser that will hit malformed files.
- A size cap on embedded cover images before loading them into memory.

**⚠️ Incomplete — does not cover most of what Phase 1 needs:**
- Only extracts metadata (title/author/publisher/date/cover) — no spine/reading-order extraction, no chapter content extraction, no TOC parsing.
- No handling of `toc.ncx` (EPUB2) or `nav.xhtml` (EPUB3) for the table of contents.
- Reads `dc:title`/`dc:creator` etc. as flattened string keys via a loosely-configured XML parser; the Kotlin implementation will need to resolve the Dublin Core namespace (`http://purl.org/dc/elements/1.1/`) properly rather than assume the `dc:` prefix string, since XML namespace prefixes are technically arbitrary.

This should be treated as the starting point for the metadata/cover-extraction slice of the custom parser only. The spine, chapter content, and TOC extraction — the bulk of Phase 1 — still need to be designed and built from scratch.

## 11. Resolved Decisions

These were open questions in the previous draft and are now settled:

1. **Sync:** No backend sync. Local-only storage; manual export/import file for portability across devices.
2. **EPUB parsing:** Custom-built parser (no Readium or other third-party EPUB library).
3. **DRM:** Explicitly out of scope — DRM-protected EPUBs are not supported.
4. **minSdk:** Android 13 (API 33) — raised from the original Android 12 to guarantee PrismalAGSL's "Liquid" tier (full AGSL refraction) on every supported device, with no legacy/standard glass fallback path.
5. **Tablet two-pane layout:** Deferred — not in v1, revisit in a later version.
