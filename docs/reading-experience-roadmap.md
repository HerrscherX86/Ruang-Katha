# Ruang Katha after Phase 6

Proposed roadmap · 18 December 2026 · [Interactive design study](reading-concept.html) · [Product contract](../epub-reader-prd.md) · [Phase 6 checks](phase-6-checks.md)

**Make the library feel personal and the page feel quiet.** On launch, the book you were reading should be the first thing you recognize. One tap should bring back the exact passage. Once you start reading, the typography and the book’s own artwork should hold your attention.

The design study shows the intended hierarchy, sample covers and original sample prose. Switch themes and toggle focus mode to compare them. The app controls inside the illustrations are static. Android will use the existing Prismal components and the reader’s actual measurements. The older screenshots in this directory predate the icon and toolbar refresh.

## Proposed sequence

Phases 7A through 8B are implemented pending device checks. The proposed [next UI/UX roadmap](next-ui-ux-roadmap.md) covers the bookmark toggle, more PrismalAGSL controls and reader navigation.

| Order | Outcome | Main work | Relative effort |
| --- | --- | --- | --- |
| 7A | Recognize and resume your current book | Library composition, covers, visual identity | Medium |
| 7B | Read without losing your place | Focus mode, typography, appearance preview | Large |
| 8A | Browse and return with confidence | Book details, saved shelf preferences, return navigation | Medium |
| 8B | Make the last interactions feel deliberate | Feedback, motion, finish and recovery states | Small to medium |

## 7A · A personal library

**Build the first screen with real data before adding motion.** Today every title gets a similar glass card. The first screen should have one clear focal point, even with a single book.

1. **Derive the shelf in LibraryUiState.** Pick the most recently read in-progress title with a saved last-read time. Break ties by stable ID. Use the existing open-book action and saved location. The library model has status and timestamps, so leave page counts and percentages in the reader. Opening the library should never require parsing an EPUB.
2. **Give that book a full-width Continue reading card.** Use a portrait cover, serif title, author, Resume and the existing overflow menu. Make the whole card one accessible resume action, with a separate menu target. Place it in the scrolling grid as a full-span item. Keep search within reach. The count under the card describes the remaining books.
3. **Let the art carry the shelf.** Try a 16 dp outer margin, 12 dp gaps, restrained cover shadows and a slim spine detail on generated covers. Remove the repeated outer glass frame from grid tiles. Keep glass on the bar, search, resume card and sheets. In list mode, align smaller covers, author and status text. Reserve space for volume numbers and long translated titles.
4. **Create a recognizable ribbon.** Replace the template launcher artwork with a folded bookmark and reuse its silhouette for saved bookmarks and the library heading. Use the current theme accent first. Add an optional warm, cool or neutral wash behind the featured cover based on a small cached thumbnail. Compute it off the UI thread, once per cover, with a fixed fallback. Keep text and buttons on tested theme colors. Keep OLED black outside the card.
5. **Design the missing-cover case.** Use the title and author inside a typographic jacket with a small ribbon, a thin rule and a stable color chosen from the book ID. Follow the same layout for missing or damaged art. Keep real artwork uncropped.

| Library state | Expected behavior |
| --- | --- |
| Empty | One concise invitation to import. Hide empty sorting controls. |
| Only one active book | Show its resume card and omit the empty shelf heading. |
| No eligible book | Start with the complete sorted shelf. |
| Active search | Hide the card and search the entire collection, including that book. |
| Multiple active books | Feature one. Sort the remainder normally. Every title appears once. |
| Featured book finished or removed | Choose the next eligible title or show the complete shelf. Retain deletion confirmation. |

**Acceptance.** Unit-test selection, ties, counts, search and removal. Update Compose tests for the full-span item and empty state. Verify one-tap resume after relaunch, grid/list switching, missing covers, a long series title and the 61-book workflow. Cover loading must leave title and action positions stable. Compare the library against Phase 6 before keeping adaptive tint.

## 7B · A quieter page

- **Focus mode.** A center tap toggles both bars, leaving a narrow progress line while reading in focus mode. Restore controls with a center tap, an accessible Show controls action or Back before exiting. Keep selection, links and panel dismissal ahead of general tap handling. Leave a way to exit on image-only pages.
- **Stable reading position.** Anchor the visible passage by chapter, block and offset. Recalculate the viewport once per settled size change. Never animate the measured page height frame by frame. Keep the current page visible while replacement layout is prepared where possible. Toggling reader controls keeps the measured viewport, page number and visible passage stable. The hidden bars leave their space as reading margins. Font changes and rotation can still change page boundaries.
- **Typography.** Give actual EPUB headings deliberate spacing and keep them with the first lines where space permits. Preserve artwork, inline styling, preformatted text and scripts that need fallback fonts. Avoid inserting chapter labels when a book already supplies a title image. Use one font and spacing calculation for both measurement and rendering.
- **Appearance.** Put a short sample above the existing shared controls. Preview slider drags locally, apply on release and label the scope as This book or Reading defaults. Add Use library defaults by clearing the book’s Room override through a use case. A later global change must then reach that book. Retain backup compatibility.

**Acceptance.** In pages and continuous scroll, toggle focus twice, change type size, rotate, reopen and jump to a highlight. Verify the same passage, intact annotation ranges and no toolbar overlap. Include a long paragraph, a picture-only chapter, oversized text and a chapter boundary. Test override removal across a restart and backup round trip.

## 8A · A shelf that remembers

- Add **Book details** to the existing overflow menu. Show the full cover, selectable title and author, available description, reading status, and Read or Resume in a glass sheet. Omit absent fields. Keep tapping the cover a direct route to reading.
- Persist layout and sort in local DataStore. Restore the visible book by ID and offset after Settings or the reader, accounting for the featured card changing. Keep searches temporary.
- Add a single **Return to previous passage** action after a TOC, annotation or internal-link jump. Clear it when used or when the book closes. Keep normal page turns out of this history.

**Acceptance.** Test Back, rotation, a newly promoted title, a removed anchor book and a missing description. Check a narrow phone, landscape and tablet widths using the same single-pane flow.

## 8B · Feedback and finishing touches

- Confirm a saved bookmark with a brief ribbon fill and optional system-respecting haptic after success. Provide a clear retry on failure. Use the same language in the annotations panel.
- Start with 150–220 ms opacity changes for panels. Respect disabled motion. Avoid extra full-screen blur, looping effects and page curls. The library and reader use separate activities, so defer shared-cover transitions until their value and frame cost can be demonstrated.
- Give imports a clear success state with the title and an Open action. This requires the import result to carry the saved book ID. Handle malformed files, duplicates according to the import contract, and unavailable storage without claiming success.
- Make **Finish book** explicit at the last page. Offer a quiet confirmation with Return to library and Review highlights. Reopening a finished book should respect the saved location.

**Acceptance.** Exercise interrupted imports, failed saves, rapid repeated taps, empty annotations and disabled animations. No false confirmations, duplicate writes or lost progress.

## Release checks for every milestone

- Record a fresh baseline from the current build before implementation. The previous 61-book run verified workflows. Frame pacing and TalkBack remain open. Compare the same library, device, build type and cold/warm runs for scrolling, opening and returning. Record time to first readable page and missed frames. Drop optional effects that cause repeatable regressions.
- Review Light, Dark, Sepia and OLED with normal and enlarged text. Aim for at least 4.5:1 body text contrast, 48 dp touch targets, clear selected states and a predictable TalkBack order. Check very bright and very dark covers.
- Run JVM tests, lint and debug app and test APK builds. Keep development checks CPU-only on the current machine. Reserve Android interaction, TalkBack and frame checks for a later device pass. Use the procedures in [Phase 6 checks](phase-6-checks.md).
- Keep all data local. Retain the custom parser, MVI and the existing glass boundary in core UI. No new account, TTS, sync or two-pane work in this proposal.
