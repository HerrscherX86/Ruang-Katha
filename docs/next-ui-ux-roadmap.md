# Ruang Katha UI/UX roadmap after Phase 8B

Phases 9A through 9C implemented, pending device checks · 20 December 2026

[UI recommendations after 9C](ui-after-9c.md) · [Interactive reader study](reader-panel-study.html)

[Previous roadmap](reading-experience-roadmap.md) · [Product contract](../epub-reader-prd.md) · [PrismalAGSL reference](../PrismalAGSL.md)

The library already has a cohesive visual identity, a resume card, book details, and a consistent set of reading controls. Further work is worthwhile when it improves a common reading action, makes navigation clearer, or demonstrates a distinct visual contribution from PrismalAGSL. Keep the book artwork prominent and the page comfortable for long reading sessions.

## Priorities

| Phase | Outcome | Value | Effort |
| --- | --- | --- | --- |
| 9A | Reliable bookmark toggle and easier reader navigation | Very high | Medium |
| 9B | Liquid glass controls and a more tactile appearance panel | High | Medium |
| 9B.1 | Four app-wide glass styles with an animated preview | Medium | Small |
| 9C | Easier shelf browsing and reading comfort | Medium–high | Medium |
| 10 | Tablet layouts and larger-screen refinement | Conditional | Large |

Decide whether to proceed with Phase 10 after reviewing the app on a real phone. Phase 10 would require revisiting the PRD's deferred tablet two-pane decision.

## 9A · Reader interaction and navigation

### Bookmark toggle (reported issue, highest priority)

The reported issue was caused by disabling the filled ribbon. Phase 9A implements both add and remove through the reader toggle.

- Tap the outline ribbon to save a bookmark. Tap the filled ribbon to remove that bookmark immediately.
- Use one toggle intent in the reader ViewModel. Resolve the existing bookmark using the content location and its actual stored ID. Handle restored annotations with legacy IDs and any duplicates at that location.
- Serialize add and remove operations with the existing write queue. Disable the action only while the operation is pending. Report the saved state after Room confirms the write. A failed removal retains the filled ribbon and offers Retry. Retrying must target the original bookmark even if the reader has moved.
- Retain the fill animation and system-respecting haptic on successful changes. Apply an accessible action label of Add bookmark or Remove bookmark and expose whether the passage is bookmarked.
- Keep bookmarks anchored to content offsets. In paginated mode, identify a bookmark whose location falls within the current page, including after font-size changes. In continuous scroll, define the action against the current reading anchor. If a page has several bookmarks, remove the relevant saved anchor first and leave unrelated annotations intact. Make the resulting button state match the remaining bookmarks.
- Keep the existing annotation panel's independent removal action and highlight deletion confirmation. Consider Undo for direct removal once the toggle is reliable. Preserve the ID and original timestamp if Undo is adopted.

**Pass when** tapping twice saves and removes one bookmark, reopening shows the correct state, rapid taps cannot enqueue conflicting writes, and failed add/remove can retry at their original locations. Test font resizing, restored EPUB backups, navigation to a bookmark, and removal from the annotation panel.

### Progress and quick navigation

- Keep the slim, stable reading progress line in focus mode.
- Make the progress area with controls visible open a compact glass navigation sheet. Show the current chapter, page indication where appropriate and an honest whole-book progress estimate.
- Add a chapter selector with previous/next chapter actions. Prototype a draggable Prismal progress slider for navigation within the chapter. Preview the destination and commit one jump on release or an explicit Go action. Use the existing Return to previous passage history.
- Keep progress content-based. Existing chapter/page percentages are approximations, and EPUB page numbers depend on the viewport and font. Do not persist a new position format or parse the full book again during a drag.
- Maintain center-tap show/hide behavior, stable page geometry, existing edge taps and swipes. At narrow widths and large system font sizes, make Finish book a separate full-width action so it cannot crowd the toolbar or shrink touch targets.

**Pass when** opening and dismissing navigation leaves the passage unchanged, committed jumps reach the intended content and can be reversed, and a chapter with one page, an image-only chapter and the last chapter behave correctly.

## 9B · More of PrismalAGSL

### Implemented choices

- Import, Resume, Read, Go, Finish book and Return to library use the shared Prismal button. A disabled Material button preserves disabled semantics because Prismal 1.0.3 keeps its click handler even with press effects switched off.
- Both appearance panels use a fixed pair of radio options with a glass selected segment. This keeps both labels visible and directly selectable at once. The Prismal horizontal selector uses scrolling and snapping.
- The three typography controls use Prismal glass thumbs on Material sliders. Material supplies snapping, range actions and the release callback missing from Prismal 1.0.3. The chapter slider keeps Prismal input and explicit Go, with keyboard adjustment and a one-based spoken position.
- Navigation shows a glass progress bar for the current reading location. A preview leaves that estimate unchanged until Go. Import remains indeterminate. Focus mode and the OLED page background are unchanged.
- Device checks remain open. Compare 9A and 9B under the same conditions before adding any extra decorative layers. Run the core UI and app connected suites, then review the acceptance criteria below.

### Component evaluation

Ruang Katha currently pins PrismalAGSL **1.0.3**. Its existing `GlassSurface` wrapper supplies backdrop blur, refraction, tint and rounded shapes. The cached 1.0.3 AAR also exposes the following component APIs. Their presence has been checked in the artifact, while interaction behavior, accessibility and render cost still need a small Compose spike.

| Component | Proposed Ruang Katha use | Priority |
| --- | --- | --- |
| `PrismalGlassButton` | Import, Resume and Finish book actions. Try a spring-press response and a subtle highlight on the primary action. | High |
| `PrismalGlassSlider` | Font size, line spacing, margins and the chapter navigation preview. | High |
| `PrismalHorizontalSelector` | Compact Pages / Continuous scroll selector and optionally Grid / List. | High |
| `PrismalGlassProgressBar` | Progress in the navigation sheet and, when determinate progress is available, import feedback. | Medium |
| `PrismalRulerSelector` | Optional precise font-size ruler with discrete values. Retain the simpler slider if the ruler is harder to use. | Medium |
| `PrismalGlassToggle` | Keep screen on or another actual Boolean preference in Reading comfort. | When needed |
| `PrismalGradientGlassPanel` | A cover-inspired backdrop on Continue reading or a decorative strip within a details sheet. | Conditional |
| Adaptive luminance, specular highlights and depth effects | Calibrate one prominent glass action or panel and compare it in each theme. | Conditional |
| `PrismalGlassBottomTabs` | Revisit only if the app later gains several peer destinations. Two existing screens do not justify a persistent navigation bar. | Defer |

### Implementation order

1. Build reusable controlled wrappers in `:core:ui` for the selected button, slider and selector. Keep all Prismal types and version-specific parameters inside this module. Expose ordinary values, events, modifiers, labels and enabled states to feature code.
2. Apply a primary liquid glass action to the library and reading sheets. Reuse the theme accent, pressed-state feedback and soft shape. Maintain one primary action per context and a clear disabled state.
3. Refine the shared Appearance controls with a compact segmented mode selector, readable numeric values, and glass slider thumbs. Keep the pinned preview. Adjust the local draft while dragging and apply persisted settings once the user completes the edit. Check the actual slider API, since the 1.0.3 signature does not expose an explicit completion callback. If reliable gesture completion or TalkBack range actions cannot be provided by the component, retain the existing accessible Compose slider.
4. Add a small glass progress control in the navigation sheet. The focus-mode progress line remains compact. Avoid adding a second refracting surface over every book cover or an additional full-screen blur pass.
5. Compare a subtle gradient, specular highlight or depth treatment on one hero card or primary button. Adopt it only if it preserves contrast and smooth scrolling. OLED should retain a true-black reading background.

### Acceptance criteria

- All four themes use consistent surface roles and selected states. Contrast remains at least 4.5:1 for ordinary text, and interactive targets are at least 48 dp.
- Each slider exposes its label, range and value to TalkBack. Keyboard/accessibility adjustments and touch gestures produce the same valid values. The selector announces its current choice and supports direct taps.
- Dragging a typography or navigation control does not repeatedly write Room/DataStore or cause a full repagination. Preserve the existing content anchor and backup format.
- Check disabled animation scale and haptics. Ensure springs and transitions settle, and rapid taps never trigger multiple actions.
- Compare before/after smoothness on the same API 33+ phone with a 50+ book library and a representative long EPUB. Record frame times, missed frames, opening latency and retained memory. Keep only effects that earn their rendering cost.

## 9B.1 · Glass presets

Settings → Glass style offers four choices below Reading defaults. Each tap saves a device-local preference. Liquid is the initial style and the fallback for an unknown saved value. Reading preferences and backup contents stay unchanged.

| Preset | Appearance |
| --- | --- |
| Minimal | Nearly opaque panels with blur, refraction and button lift turned off |
| Frosted | Soft blur, muted edges and gentle lift |
| Liquid | The original theme blur and refraction with spring feedback |
| Crystal | Clearer panels, brighter edges, dispersion and stronger lift |

The preview uses a Prismal gradient glass panel over local artwork. Switching styles animates the blur, refraction and tint. Primary actions use preset-specific Prismal highlights and press feedback. Import and backup operations use indeterminate glass progress. The reading page keeps its theme color and controls retain the reader contrast floor.

**Device review** — Try every preset at normal and large font scales, switch themes including OLED, then reopen the app and a book with custom typography. Check that the last choice persists, page geometry stays stable and button labels remain legible. Check animation scale zero and compare frame pacing with Phase 9B during scrolling and imports.

## 9C · Shelf browsing and reading comfort

Implemented with device checks pending.

- **Shelf** — The status menu shows matching counts for All, Reading, Unread and Finished. Clearing a filter retains the search and order. Recently read lists up to five other matching active titles by timestamp. Search and status are temporary. Settings shares the saved grid/list and sort controls with the shelf.
- **Find a passage** — Contents search retains matching entries and ancestors, including chapter fallbacks for missing navigation. Annotation search covers chapter labels, bookmark excerpts, quoted highlights and notes. Filtering leaves exports and the return location intact.
- **Reading comfort** — Appearance offers a Prismal Keep screen on switch and a brightness slider from 5% to 100%. Use system removes the window override. Both controls are scoped to this reader session and survive rotation.
- **Font selection** — The font chips, preview and page measurement share bundled Liberation Serif, Sans and Mono families with regular, bold, italic and bold italic faces. Code stays monospaced. The SIL Open Font License is packaged in `assets/Liberation-LICENSE.txt`. A book with custom appearance keeps its settings until Use library defaults is selected.

**Phone checks** — Try a one-book library, a long title, zero matches and a completed book. Change layout in Settings and reopen the library. Search a nested chapter and a note, then jump and return. Compare the same paragraph in each family in both reading modes, reopen it, then reset the override. Rotate with comfort controls active and confirm the library returns to system brightness when leaving the reader.

## Phase 10 · Conditional wide-screen work

If the real-device review shows significant tablet or landscape use, explore a split library and book details pane, a centered reading column with a sensible maximum line length, and an optional adjacent contents or annotations pane. Maintain a single-pane phone layout and reuse existing state and components. This is a separate product decision after the smaller improvements are verified.

## Testing and performance

The previous phases compiled and passed JVM checks, with full device visual and frame-pacing review still pending. Establish the current APK as the comparison baseline during a real-device pass. Use the existing [Phase 6 verification guide](phase-6-checks.md), including large-library and theme checks.

The development machine must continue to use CPU-only builds and tests because of the GPU cooling issue. AGSL appearance and real frame pacing require an Android device review. Keep the version pin, library isolation, local data ownership and content-offset architecture. The phase checklist in AGENTS.md records implementation and verification status. Phase 10 remains a proposal.
