# Phase 6 verification

Run `./gradlew test lint :app:assembleDebug :app:assembleDebugAndroidTest` first.
Use a disposable API 33+ emulator with an empty library and enough space for two
copies of the collection. The corpus test leaves imported books in the app for
profiling. Discard the emulator after testing. Keep private EPUBs outside the repo.

## Results through 2026-12-15

- The software-rendered API 33 run imported all 61 books, exercised grid and list
  navigation, found a matching title and opened it. It showed substantial frame
  delays. The accelerated repeat was interrupted. Smooth scrolling remains open.
- The API 33 theme run covered the library, settings, reader and appearance panel
  in Light, Dark, Sepia and OLED. The activity tests passed for button touch
  bounds, slider semantics, annotations and backup restore.
- The subsequent CPU-only changes skip cover extraction when opening a book,
  reuse a manifest lookup across chapters and reuse the sorted library across
  search edits. JVM tests cover these changes. A local JVM check read 61/61 books
  with one recoverable content warning. It measured a 0.81 ms 95th percentile
  for 4,096 title-prefix filters after warmup. This excludes Compose rendering,
  Room and Android input latency.
- The latest build still needs an on-device frame pacing and TalkBack check.
  The previous API 33 runs predate the CPU-only optimizations and the UI refresh.

## Theme and accessibility review

Set `serial` to the test emulator's ADB serial. The theme review uses only the generated
share fixture. Run it before staging private books, since the backup test clears cache.

```sh
adb -s "$serial" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$serial" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s "$serial" shell am instrument -w -e themeReview true \
  id.my.f1zz.ruangkatha.test/androidx.test.runner.AndroidJUnitRunner
adb -s "$serial" exec-out run-as id.my.f1zz.ruangkatha cat files/Sepia-panel.png > /tmp/Sepia-panel.png
```

Inspect `{Light,Dark,Sepia,OLED}-{library,settings,reader,panel}.png` in the app's
files directory. Check that the last line sits above the toolbar in both reading modes. Check search, sort, progress
labels, settings cards and theme swatches. Compose tests verify key button touch
bounds and slider labels. For a manual TalkBack pass, navigate between book cards
and their More options menus, adjust reading preferences, open and dismiss reader panels,
select a passage and revisit its annotation.

## Large local library

Stage 50 or more EPUBs in the debug app's private `cache/corpus` directory, with
no nested directories. Set `books` to the source directory. Include the 11 checked-in
fixtures as well to exercise both EPUB versions.

```sh
adb -s "$serial" shell run-as id.my.f1zz.ruangkatha mkdir -p cache/corpus
n=0
for file in core/epub-parser/src/test/resources/corpus/*.epub "$books"/*.epub; do
  n=$((n + 1))
  adb -s "$serial" shell -T run-as id.my.f1zz.ruangkatha tee "cache/corpus/$n.epub" < "$file" >/dev/null
done
adb -s "$serial" shell am instrument -w -e localCorpus true \
  -e class 'id.my.f1zz.ruangkatha.LibraryHardeningTest#localCorpusImportsScrollsSearchesAndOpens' \
  id.my.f1zz.ruangkatha.test/androidx.test.runner.AndroidJUnitRunner
```

The test waits for the real import queue and Room observation, exercises both
layouts, scrolls to the beginning, middle and end, searches, opens a matching
book and checks that the library records the visit. A functional pass alone
does not measure frame pacing. For a performance check on hardware, record a
system trace during repeated scrolls, searches and book opens with warm and
cold cover caches. Inspect missed frames and main-thread stalls.
