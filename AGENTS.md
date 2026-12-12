# BacaWok — agent guide

BacaWok is a local-only EPUB reader for Android (phone + tablet), built as a portfolio
project. The product contract is [`epub-reader-prd.md`](epub-reader-prd.md); read it before
changing scope. It uses MVI + Clean Architecture, a hand-written EPUB parser, custom Compose
pagination, TTS, and a glassmorphism design system built on PrismalAGSL.

## Current status

**Phase 1 — Custom EPUB parser is in progress; the engine and its corpus tests are green.**

- Phase 0 is complete (verified on-device 2026-12-12).
- `:core:epub-parser` now parses zip → `container.xml` → OPF (Dublin Core metadata, manifest,
  spine, cover cascade) → chapter XHTML → NAV/NCX, and exposes a framework-free publication
  model (metadata, manifest, spine-ordered chapters, block/inline content, TOC tree, cover).
- 51 JVM tests pass, including 11 committed real-world books (EPUB 2 + NCX, EPUB 3 + NAV,
  three producers) and a generated messy archive. See `core/epub-parser/README.md` and
  `core/epub-parser/src/test/resources/corpus/README.md`.
- Remaining Phase 1 work: settle the app-facing domain/data seam the import use case will use
  (the parser contract is already Android-free), then wire it in Phase 2. The reader/TTS/
  settings screens and library repository are still placeholders.

Phase checklist (update when a gate is met):

| Phase | Scope | Status |
|---|---|---|
| 0 | Foundation: modules, Hilt, glass theme, CI | Complete — verified on API 36 |
| 1 | Custom EPUB parser (container/OPF/spine/TOC/XHTML) | In progress — engine + corpus green |
| 2 | Library: import (SAF + share), list/grid, Room | Not started |
| 3 | Core reader: pagination, TOC, themes, position | Not started |
| 4 | Bookmarks, highlights, annotations, export | Not started |
| 5 | TTS + foreground service | Not started |
| 6 | Settings + local export/import | Not started |
| 7 | Polish, accessibility, 50+ book hardening | Not started |

## Commands

Run from the repository root:

```sh
./gradlew test                 # JVM unit tests in every module
./gradlew :core:epub-parser:test   # parser engine + real-world corpus
./gradlew lint                 # Android lint (CI gate)
./gradlew assembleDebug        # debug APK + instrumentation APK compilation
./gradlew :core:ui:connectedDebugAndroidTest   # glass + Prismal tier proof (API 33+ device)
./gradlew :app:connectedDebugAndroidTest       # app launch / Hilt smoke test (API 33+ device)
```

CI (`.github/workflows/ci.yml`) runs lint and unit tests only; connected tests are local.
The build uses Gradle 9.4.1 and expects JDK 21 (CI installs Temurin 21). The Android SDK must
provide `platforms;android-37.0` and `build-tools;37.0.0`.

## Module layout

```text
:app                  Application, MainActivity, Hilt root, navigation host (when added)
:core:common          Injectable dispatchers / shared utilities (plain Kotlin/JVM)
:core:domain          Framework-free models, repository interfaces, use cases (plain Kotlin/JVM)
:core:data            Room/DataStore and repository implementations (Android library)
:core:epub-parser     In-house EPUB parser: archive/container/OPF/spine/NAV-NCX/XHTML
                      → framework-free publication model (plain Kotlin/JVM)
:core:ui              Theme + glassmorphism design system (only module that sees PrismalAGSL)
:feature:library      Library screen (MVI ViewModel + stateless screen)
:feature:reader       Reader screen
:feature:tts          TTS screen / service integration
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
  `BacaWokTheme`.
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

_Last updated: 2026-12-13 (Phase 1 parser engine + corpus tests green)._
