# Ruang Katha after 9C · UI recommendations

21 December 2026 · Proposal only · [Interactive reader study](reader-panel-study.html) · [Previous roadmap](next-ui-ux-roadmap.md) · [Product contract](../epub-reader-prd.md)

**Keep the current design.** The reader already has a distinctive glass toolbar, quiet reading surface, and cover-led library. The strongest remaining opportunities occur when the user is about to leave a passage or export personal notes. Both can be addressed through wording and layout in existing panels.

This review uses the current Compose screens and the owner's positive feedback. The screenshots in `docs/Screenshot` predate 9C. They are unsuitable as a current visual baseline. The issues below are observations from code and hypotheses to test on a phone. No new phase is committed.

## Recommended order

| Decision | Change | Effort | Reason |
| --- | --- | --- | --- |
| First | Make annotation export scope explicit | Small | A search can leave one visible note while export includes the whole book's annotations. |
| Next | Clarify where a jump will land | Small | Current progress and the tentative destination share one sheet. The chapter number can appear twice. |
| Test first | Improve the shelf on short or narrow screens | Medium | A persistent search field and filter row compete with the resume card and shelf when space is scarce. |
| Test first | Shorten the route to frequently used settings | Small | Session comfort and backup controls sit below the typography controls. |
| Defer | Redesign for wide screens | Large | Phase 10 depends on real use and a separate decision about two panes. |

Stop after the first two changes if the remaining workflows feel comfortable. Each change can ship independently.

## 1 · Know what leaves the app

In [ReaderAnnotationsPanel.kt](../feature/reader/src/main/kotlin/id/my/f1zz/ruangkatha/feature/reader/ReaderAnnotationsPanel.kt), the query filters the list while the export action receives the book and format. Exporting a private note unintentionally is more consequential than a crowded row.

- Show **1 of 12 annotations** below search. Preserve bookmark and highlight groups, the empty state and a clear-search action.
- Pair a **Text / Markdown** format selector with **Export all 12**. Open the existing document picker only after the explicit export action. Keep the row close to the count in long lists so it stays reachable with the keyboard open. Let it wrap on narrow screens.
- Use the total for the button even when no matches are visible. Announce the scope to TalkBack. Keep export disabled while writing. Leave the existing exported content and file formats intact.
- If people actually want filtered exports, scope that separately. Never silently change the meaning of an existing export.

**Pass when** the reader can predict exactly which notes will leave the app before opening the file picker. Test zero, one and many matches, canceled export, failure and retry. Verify the exported file against the complete set and preserve the query and passage.

## 2 · Make a jump predictable

[ReaderScreen.kt](../feature/reader/src/main/kotlin/id/my/f1zz/ruangkatha/feature/reader/ReaderScreen.kt) already makes the header tappable. [ReaderNavigation.kt](../feature/reader/src/main/kotlin/id/my/f1zz/ruangkatha/feature/reader/ReaderNavigation.kt) already previews without moving. Keep the interaction and make its two states easy to distinguish.

- Add a small downward chevron inside the existing progress target. When space is tight, retain chapter and page or section context and move the estimated percentage into the sheet. Keep the full spoken description. Preserve the title and the Return, Bookmark and Hide controls.
- Group the existing progress bar and approximate percentage under **Reading now**. Keep this part fixed as the reader previews a jump.
- Under **Destination**, show a single chapter label, with a number fallback for untitled chapters. Use **Go to page 8**, **Go to section 8**, or **Go to start of chapter 3** as appropriate. Keep **All chapters**. For an unchanged destination, disable Go.
- Use **Cancel** for this preview. Back and tapping outside also discard it. Keep the one-step Return action after a committed jump.

**Pass when** trying a page or a different chapter leaves the viewport and saved location alone until Go. Check one-page and image-only chapters, long titles, continuous scrolling, rotation and Return. Showing and hiding controls must preserve the same lines and tap zones.

### Try the two flows

Open the [offline HTML study](reader-panel-study.html). Preview another chapter and cancel. Repeat and commit, then return. Search for *tide* and inspect the export preview. The study uses sample text and a local preview in place of the Android file picker. It illustrates hierarchy and interaction, with a simplified toolbar and one excerpt per chapter. The app would keep its existing navigation controls, themes and Prismal surfaces.

## 3 · Only if the phone review reveals friction

| Check on the current app | Smallest change worth trying | Keep it only if |
| --- | --- | --- |
| On a short screen, find a different book while Continue reading is present. Try a long title and large system text. | Give the resume cover a smaller maximum height on short windows. If the filter row still crowds the shelf, let it scroll with the books while keeping an active filter visible and clearable. | Another book becomes easier to identify, Resume remains one tap, and returning from a book restores the correct shelf item. |
| At large text sizes, open Recently read with a filter active. | Allow the row to wrap or shorten the visible label to **Recent** with a full spoken label. Use a clear chevron icon. | The recent menu, status count and clear action stay legible with 48 dp targets. |
| Adjust brightness during a session, then find backup in Settings. | If scrolling causes repeated hunting, add a **Comfort** jump within Appearance and a **Backup** jump within Settings. Keep both on their current screens. | The shortcuts save effort and never obscure the pinned font sample or push current primary controls out of reach. |

## Decision on a larger redesign

Keep the ribbon, generated jackets, four glass styles, reading themes, and familiar five-position reader dock. Avoid a new home dashboard, persistent tabs or more blur layers while there is no demonstrated need. The app's value is getting back to a book quickly.

Revisit **Phase 10** if repeated landscape or tablet use shows that a sheet hides needed context. First try limiting sheet widths and centering the existing single-pane layout. The reader already caps text width at 760 dp. If readers still repeatedly switch between a passage and its notes, prototype a temporary side pane that preserves the content anchor when resized. The [PRD](../epub-reader-prd.md) defers two-pane layouts beyond v1, so that change needs a separate scope decision.

## Review before implementation

Compare the current APK and each candidate on the same phone with the same book. Record wrong turns, extra taps, clipped controls and lost positions for the tasks above. Keep a change only when it resolves a concrete ambiguity or makes a repeated task easier without regressing the others.

- Check a narrow portrait window, landscape, large text, TalkBack, keyboard focus, reduced motion and the on-screen keyboard. Keep 48 dp touch targets and 4.5:1 normal text contrast.
- Check Light, Sepia, Dark and OLED with the strongest and weakest glass treatments. Use the [Phase 6 checks](phase-6-checks.md) for the large shelf and frame pacing. Continue CPU-only work on the development computer. Review AGSL and scrolling on a physical phone.
- Keep Prismal behind `:core:ui`, use current intents and content anchors, and preserve local-only storage. The first two proposals need no schema migration, new permissions or dependency changes.
