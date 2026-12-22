# Bookplate · A second direction for Ruang Katha

21 December 2026 · Design and Android implementation · [Try the prototype](bookplate.html) · [Open the overview](bookplate-overview.png) · [Earlier proposal](ui-after-9c.md)

![Books, Notebook, reading a saved passage and Settings](bookplate-overview.png)

**Implemented in Android, slices A–D.** Ruang Katha now opens on Books. Notebook is a second index for saved passages across the library. The browser study below is still available for comparison. Manual checks of the Android build and frame pacing remain open.

### Moving from BacaWok

Ruang Katha uses the application ID `id.my.f1zz.ruangkatha`. Android installs it alongside BacaWok with separate private storage.

1. Keep BacaWok installed. In **Settings → Backup & restore**, choose **Export backup**. Save the unencrypted file somewhere private outside the app.
2. In Ruang Katha, open **Settings → Backup & restore → Import backup** and select the `.bacawok` file.
3. Check the restored books, reading positions, per-book settings and Notebook before removing the original installation. Set device preferences such as glass style again.

New exports use `.ruangkatha` with the same v1 format. Saved illustrations go to `Pictures/Ruang Katha`. Existing images remain in their original folder.

[View the launcher artwork](ruang-katha.svg)

### Android behavior to verify

- Open a saved item in Notebook, turn a page and leave. The shelf should keep its previous resume book and position. Search results should stay in place. Repeat and tap **Read from here** to adopt the new position. A failed save leaves the preview open for retry.
- Reach the final readable page in paged mode or settle at the bottom in scroll mode. The reader should show 100% and save Finished automatically. The check opens the finished panel with highlight review. **Finish book** in reading navigation still asks for confirmation when used early. Reopening a book already at the end corrects its old status when the reader measures the page.
- Compare Contents with a publisher's navigation. Unlisted split files and illustrations still appear during normal reading. They no longer extend the contents list. If navigation is unavailable, repeated document titles fall back to headings or numbered sections.
- Check the reading dock with increased font scale. Tool labels collapse to accessible icons on narrow layouts. Opening a sheet or hiding the controls should leave the page boundaries in place.
- Try the five Settings editors. Back returns to the directory and Done closes Settings. The four glass presets, Sepia and OLED remain available.

## Take a two-minute tour

1. In **Books**, open the three dots on a cover. Return, scroll the shelf, then use the bottom **Continue reading** strip. Check whether the book is easier to reach and whether the strip covers too much of the shelf.
2. Open **Notebook**, search for *key* and tap the note. Go back. The query and result should still be there. Reopen the note, choose **Read from here**, go back and resume. You should land in chapter two.
3. In the reader, tap the page to hide the controls. Bring them back, save a bookmark, open **Saved**, or change the type. Compare **This book** with **Settings → Reading defaults**.
4. In **Settings**, find the backup actions without scrolling past the typography controls.

The prototype is a local HTML study with fictional books, original sample covers and short excerpts. The numbered links outside the handset are shortcuts for comparing screens. Reloading clears the sample state. File operations, finishing a book and cache clearing are demonstrations. The browser approximates glass, type and page layout. It does not run the EPUB engine or simulate every Android gesture.

## The trade

| Decision | Phase 9C | Bookplate | Cost to watch |
| --- | --- | --- | --- |
| Resume | A large featured card above the shelf | A small glass strip pinned within thumb reach | Less room at the bottom and less prominence for one favourite cover |
| Browse | Search and filter rows above the shelf, sort and view below the featured book | Search opens on demand. Status, sort and view share one row | Searching adds one tap |
| Revisit | Open a book, then find its annotations | Notebook searches across books and opens a temporary passage preview | A new route and a second kind of reader entry |
| Read | Icon dock with a separate navigation sheet | Label Contents, Type and Saved, keep page controls at the edges | Labels must fit narrow screens and large text |
| Configure | One long page of controls | Five summary rows open focused editors | A setting takes an extra tap, current values are visible sooner |

## A common visual language

- **Start with a printed page.** Use a restrained warm sheet, ink text and a ribbon-red accent. The sample light palette uses `#FAF6ED`, `#242824` and `#97372E`. Dark uses `#1C2322`, `#F4ECDC` and `#F8AE99`. Preserve the current Sepia and true-black OLED options. Keep the page background independent of cover art.
- **Give each typeface a job.** Use bundled Liberation Serif for book titles and section headings, system sans for actions and metadata, and the reader's selected family for prose. Use actual EPUB headings when available. The study's chapter ornaments stand in for authored headings. Never inject headings into measured book content.
- **Spend glass on controls.** Use existing Prismal wrappers for the compact app bar, expanded search, resume strip, reader dock and transient panels. Leave book jackets, status text and note rows directly on the page with thin separators. Preserve all four glass presets, theme contrast limits and reduced-motion behavior.
- **Let artwork carry the color.** Keep original covers intact and use the sample geometric designs as inspiration for deterministic missing-cover jackets. Avoid synthetic shelves, page curls, scrolling blur and animated backgrounds.
- **Motion explains a change.** The search field expands from its icon, the ribbon fills after a successful write and sheets rise from their controls. Keep short fades as the fallback. Never animate the dimensions used for pagination.

## Screen and state plan

### Books, search and import

Keep Search, Import and Settings in a predictable order. The plus button opens the existing system picker directly. Preserve share-intent import, duplicate handling, failure explanations and **Open** after import. Search keeps the active status filter, shows a visible clear action and uses the existing title and author matching.

In the default view, reserve the latest in-progress book for the bottom strip. Keep it out of the grid and list. The strip's menu offers details and the other active titles. Hide it during searches or status filtering and return the book to the matching results. Keep sort order independent of recency. Reserve enough scroll padding to bring the final row fully above the strip, keyboard and snackbar.

- **Empty library** — Show one short introduction and an Import EPUB action. Avoid empty shelves or a fake sample book.
- **One active book** — Keep the current larger resume treatment when there would otherwise be an empty shelf. No duplicate strip.
- **No current book** — Use all available space for the shelf. A completed book stays accessible through Finished.
- **Details** — Tapping the cover opens the book directly. The three dots open a sheet with cover, selectable title and author, status, description, Read or Resume, and a separated, confirmed Remove action.
- **Large text and narrow layouts** — Allow the control row to wrap, switch to the compact list presentation when two useful columns will not fit, and preserve the user's preferred layout for wider windows. Restore the first visible book by ID, including after its status changes.

### Notebook and the reader

Start with a chronological list of saved items from all books. Show the source title, author, chapter number and kind. Display the user's note if present. For a plain highlight show its color name and location. Search stored titles, authors and notes. An empty Notebook explains how to save a ribbon or highlight. Surface it only inside its own tab, away from the shelf where private notes might be exposed.

**The key behavior is a temporary visit.** A Notebook tap opens the annotation in the reader and displays **Notebook preview · Read from here**. Back returns to the same list, search and scroll offset. Browsing during a preview must leave the previous position, reading status, completion flag and last-read timestamp untouched. Explicit annotation edits still save. **Read from here** commits the visible anchor once and begins a normal reading session. For finished books, preserve the finished state unless the user explicitly chooses to restart. If the item no longer exists, keep the list and explain why.

Keep the ordinary reader's center tap, edge turns, scroll mode, text selection, image hold and save, accessible focus controls and slim progress line. Preserve geometry while chrome is hidden. Use **Contents** for the chapter tree and page preview, **Type** for this book's appearance and session comfort, and **Saved** for the current book's annotations and exports. Maintain the one-step Return action within the reader, distinct from Back to Notebook. During selection replace the middle tools with Highlight and Cancel. Keep the finish confirmation and highlight review.

The prototype simplifies these interactions to sample chapters. Production retains searchable contents, the ribbon toggle, note editing, all export formats and the existing image confirmation. Carry forward the earlier proposal's explicit **Export all** scope and clearly labelled jump destination.

### Settings and wide screens

Use five rows with current values. **Reading defaults** and **Glass style** show the active family, size, theme and preset. **Bookshelf** shares the library's stored sort and grid choice. **Backup & restore** keeps the unencrypted-file warning and restore summary visible before any file action. **Storage** separates library size from disposable cache. Retain the pinned preview inside the appearance editor and the clear distinction between a book override and global defaults.

Keep reader-only brightness and Keep screen on in the in-book editor. On wider windows, add shelf columns, constrain sheet widths and preserve the existing centered reading column. The [PRD](../epub-reader-prd.md) defers two-pane layouts. A permanent side pane remains a separate decision.

## Implementation slices and device checks

| Slice | Compose and data work | Acceptance gate |
| --- | --- | --- |
| A · Shelf | Reuse `:core:ui` theme tokens and existing library state. Adapt `LibraryShelf.indexFor` and grid keys because the featured book leaves the grid. Preserve a baseline build for comparison. | Resume is one tap. The active book appears exactly once. The last item and menu remain reachable. A 50+ book shelf restores after search, reading, rotation and Settings. |
| B · Settings and reader | Reuse `readingControls`, current intents and settings repositories. Move editors into focused panels. Test the dock with text labels and an accessible compact fallback. | Reach Backup without scrolling the typography controls. Verify font scope, focus-mode bounds, tap zones, highlight and image holds, and Return. Keep the current dock if labels crowd it. |
| C · Notebook | Add a read-only Room projection joining `reader_annotations` and `books` on book ID, a framework-free model and use case, and library MVI state for the index. Key rows by book ID plus annotation ID. Keep per-book edits and export in the reader. | Opening Notebook performs zero EPUB parses. Search works offline. Deletion, backup restore, blank notes and duplicate annotation IDs across books behave correctly. |
| D · Preview, required with C | Pass book ID and annotation ID to the reader. Validate against the opened book. Model preview explicitly in reader state. Guard the initial location write, subsequent navigation and scroll writes, and finish behavior. Keep preview state across recreation. | Opening a note, navigating, rotating and exiting causes zero progress writes. Confirming commits once. Failed writes keep the preview recoverable. Ship C and D together. |

The current [annotation table](../core/data/src/main/java/id/my/f1zz/ruangkatha/core/data/local/AnnotationDao.kt) stores offsets and note text. It does not contain the highlighted quote. Loading passages only after the user selects a result keeps this proposal compatible with existing backups and avoids parsing the entire library. The [reader ViewModel](../feature/reader/src/main/kotlin/id/my/f1zz/ruangkatha/feature/reader/ReaderViewModel.kt) records ordinary reading position on open and navigation. Preview suppresses both writes and the scroll updates.

## How I would decide

Use the current APK and a candidate on the same phone, with the same collection. Time four tasks over several attempts and record errors. Resume the last book, find a different unread title, find a note with only a remembered word, and locate backup. Reject a change that loses reading position, makes the active book harder to find, or causes unintended writes. If a repeated task is slower, keep the current flow unless another frequent task clearly benefits.

Check 48 dp touch targets, 4.5:1 normal text contrast on rendered surfaces, large fonts, TalkBack, keyboard access, reduced motion, all four themes and short landscape windows. Use the [existing device checks](phase-6-checks.md) for frame pacing and large libraries. The browser mockup cannot establish Android rendering performance. Keep development builds and browser checks CPU-only.
