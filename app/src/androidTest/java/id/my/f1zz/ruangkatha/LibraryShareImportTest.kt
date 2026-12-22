package id.my.f1zz.ruangkatha

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import java.util.zip.ZipFile
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryShareImportTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun sharedEpubRestoresReadingPositionAndAnnotationsAfterReopening() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = context.contentResolver
        val assets = File(context.filesDir, "books")
        val previousDirectories = assets.listFiles().orEmpty().toSet()
        val mime = "application/epub+zip"
        val title = "Share import ${UUID.randomUUID().toString().take(8)}"
        val metadata = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "$title.epub")
            put(MediaStore.Downloads.MIME_TYPE, mime)
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, metadata))
        var sourceExists = true

        try {
            ZipOutputStream(checkNotNull(resolver.openOutputStream(uri))).use { zip ->
                zip.putNextEntry(ZipEntry("mimetype"))
                zip.write(mime.toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("META-INF/container.xml"))
                zip.write(
                    """<container><rootfiles><rootfile full-path="book.opf"/></rootfiles></container>"""
                        .toByteArray(),
                )
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("book.opf"))
                zip.write(
                    """
                    <package version="3.0" xmlns:dc="http://purl.org/dc/elements/1.1/">
                      <metadata><dc:title>$title</dc:title><dc:creator>Fixture Author</dc:creator></metadata>
                      <manifest>
                        <item id="chapter" href="chapter.xhtml" media-type="application/xhtml+xml"/>
                        <item id="end" href="end.xhtml" media-type="application/xhtml+xml"/>
                        <item id="plate" href="plate.xhtml" media-type="application/xhtml+xml"/>
                        <item id="nav" href="nav.xhtml" properties="nav" media-type="application/xhtml+xml"/>
                        <item id="cover" href="cover.png" media-type="image/png" properties="cover-image"/>
                      </manifest>
                      <spine><itemref idref="chapter"/><itemref idref="plate"/><itemref idref="end"/></spine>
                    </package>
                    """.trimIndent().toByteArray(),
                )
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("chapter.xhtml"))
                val longParagraph = "This line of text wraps across the page and keeps its place after repagination. ".repeat(100)
                zip.write(
                    """
                    <html><body>
                      <h1>Opening page</h1>
                      <img src="cover.png" alt="Fixture illustration"/>
                      <p>Testing <em>import</em>.</p>
                      <p>$longParagraph</p>
                      <section id="nested"><h2 id="heading">Target section</h2><p><img src="cover.png" alt="Inline plate"/> End.</p></section>
                    </body></html>
                    """.trimIndent().toByteArray(),
                )
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("end.xhtml"))
                zip.write("""<html><body><p>End of fixture</p></body></html>""".toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("plate.xhtml"))
                zip.write("""<html><body><img src="cover.png" alt="Full plate"/></body></html>""".toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("nav.xhtml"))
                zip.write(
                    """
                    <html xmlns:epub="http://www.idpf.org/2007/ops"><body>
                      <nav epub:type="toc"><ol>
                        <li><a href="chapter.xhtml">Start of chapter</a><ol>
                          <li><a href="chapter.xhtml#nested">Nested section</a></li>
                        </ol></li>
                        <li><a href="plate.xhtml">Illustration</a></li>
                        <li><a href="end.xhtml">Copyright</a></li>
                      </ol></nav>
                    </body></html>
                    """.trimIndent().toByteArray(),
                )
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("cover.png"))
                val cover = Bitmap.createBitmap(8, 2, Bitmap.Config.ARGB_8888)
                cover.eraseColor(title.hashCode() or 0xff000000.toInt())
                cover.compress(Bitmap.CompressFormat.PNG, 100, zip)
                cover.recycle()
                zip.closeEntry()
            }

            val share = Intent(Intent.ACTION_SEND)
                .setType(mime)
                .setPackage(context.packageName)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            ActivityScenario.launch<MainActivity>(share).use {
                awaitTitle("Imported “$title”")
                compose.onNodeWithText("Open").assertHasClickAction()
                awaitTitle(title)
                compose.onNodeWithText("Fixture Author").assertIsDisplayed()
                compose.onNodeWithText("Unread").assertIsDisplayed()
                if (InstrumentationRegistry.getArguments().getString("themeReview") == "true") {
                    reviewThemes(title)
                }
                setDefaultTheme("Dark")
            }

            ActivityScenario.launch<MainActivity>(share).use {
                awaitTitle("Already in library · $title")
                compose.onNodeWithText("Open").performClick()
                awaitTitle("Opening page")
                compose.onNodeWithContentDescription("Annotations").performClick()
                awaitTitle("Your bookmarks and highlights will appear here.")
                compose.onNodeWithText("Done").performClick()
                compose.onNodeWithContentDescription("Library").performClick()
                awaitTitle("Continue reading")
            }

            val bookDirectory = (assets.listFiles().orEmpty().toSet() - previousDirectories).single()
            assertTrue(File(bookDirectory, "book.epub").isFile)
            assertTrue(File(bookDirectory, "cover").isFile)
            assertEquals(1, resolver.delete(uri, null, null))
            sourceExists = false

            ActivityScenario.launch(MainActivity::class.java).use {
                awaitTitle(title)
                compose.onNodeWithContentDescription("More options for $title").performClick()
                awaitTitle("Book details")
                compose.onNodeWithText("Resume").performClick()
                awaitTitle("Opening page")
                compose.onNodeWithContentDescription("Fixture illustration").assertIsDisplayed()
                saveIllustration(bookDirectory)
                awaitTitle("Opening page")

                val viewport = compose.onNodeWithTag("Reader viewport")
                val toolbar = compose.onNodeWithTag("Reader toolbar")
                val pageBounds = viewport.fetchSemanticsNode().boundsInRoot
                assertTrue(pageBounds.bottom <= toolbar.fetchSemanticsNode().boundsInRoot.top)
                viewport.performTouchInput { click(center) }
                awaitIcon("Show controls")
                toolbar.assertDoesNotExist()
                compose.onNodeWithContentDescription("Library").assertDoesNotExist()
                viewport.performTouchInput { click(center) }
                awaitIcon("Hide controls")
                compose.onNodeWithContentDescription("Hide controls").performClick()
                awaitIcon("Show controls")
                assertEquals(pageBounds, viewport.fetchSemanticsNode().boundsInRoot)
                compose.onNodeWithContentDescription("Show controls").performClick()
                awaitTitle("Opening page")
                val opening = compose.onNodeWithText("Opening page")
                opening.performTouchInput { longClick(Offset(12f, centerY)) }
                awaitTitle("Highlight")
                opening.performSemanticsAction(SemanticsActions.OnLongClick) { it() }
                compose.onNodeWithText("Highlight").performClick()
                compose.onNodeWithText("Blue").performClick()
                compose.onNode(hasSetTextAction()).performTextInput("Source [note]")
                compose.onNodeWithText("Save highlight").performClick()
                awaitIcon("Add bookmark")
                compose.onNodeWithContentDescription("Add bookmark").performClick()
                awaitIcon("Remove bookmark")
                compose.onNodeWithContentDescription("Remove bookmark").performClick()
                awaitIcon("Add bookmark")
                compose.onNodeWithContentDescription("Add bookmark").performClick()
                awaitIcon("Remove bookmark")

                opening.performTouchInput { swipeLeft() }
                awaitTitle("Page 2/", substring = true)
                compose.onNodeWithContentDescription("Return to previous passage").assertDoesNotExist()
                compose.onNodeWithText("Page 2/", substring = true).performClick()
                awaitTitle("Reading navigation")
                compose.onNodeWithText("Done").performClick()
                awaitTitle("Page 2/", substring = true)
                compose.onNodeWithText("Page 2/", substring = true).performClick()
                awaitTitle("Reading navigation")
                compose.onNodeWithText("Next chapter").performClick()
                compose.onNodeWithText("Go to chapter 2").performClick()
                awaitIcon("Full plate")
                compose.onNodeWithContentDescription("Return to previous passage").performClick()
                awaitTitle("Page 2/", substring = true)
                val secondPage = compose.onNodeWithText("Page 2/", substring = true)
                    .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text]
                val passage = compose.onAllNodes(hasText("This line of text", substring = true))
                    .fetchSemanticsNodes().map { it.config[androidx.compose.ui.semantics.SemanticsProperties.Text] }
                assertTrue(passage.isNotEmpty())
                repeat(2) {
                    viewport.performTouchInput { click(center) }
                    awaitIcon("Show controls")
                    assertEquals(pageBounds, viewport.fetchSemanticsNode().boundsInRoot)
                    assertEquals(passage, compose.onAllNodes(hasText("This line of text", substring = true))
                        .fetchSemanticsNodes().map { it.config[androidx.compose.ui.semantics.SemanticsProperties.Text] })
                    viewport.performTouchInput { click(center) }
                    awaitIcon("Hide controls")
                    assertEquals(secondPage, compose.onNodeWithText("Page 2/", substring = true)
                        .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text])
                }
                compose.onNodeWithContentDescription("Contents").performClick()
                compose.onNodeWithText("Nested section").performClick()
                awaitTitle("Target section")
                compose.onNodeWithContentDescription("Return to previous passage").performClick()
                awaitTitle("Page 2/", substring = true)
                compose.onNodeWithContentDescription("Return to previous passage").assertDoesNotExist()
                compose.onNodeWithContentDescription("Contents").performClick()
                compose.onNodeWithText("Nested section").performClick()
                awaitTitle("Target section")
                compose.onNodeWithContentDescription("Appearance").performClick()
                compose.onNodeWithText("Dark").assertIsSelected()
                compose.onNodeWithText("Sepia").performClick()
                compose.onNodeWithText("Done").performClick()

                compose.onNodeWithContentDescription("Library").performClick()
                awaitTitle("Continue reading")
                setDefaultTheme("Light")
                roundTripLibrary(title, bookDirectory)
                awaitTitle("Continue reading")
                compose.onNodeWithText("Notebook").performClick()
                compose.onNodeWithContentDescription("Search").performClick()
                compose.onNode(hasSetTextAction()).performTextInput("Source")
                compose.onNodeWithText("Source [note]").performClick()
                awaitTitle("Notebook preview")
                awaitTitle("Opening page")
                compose.onNodeWithContentDescription("Library").performClick()
                awaitTitle("Source [note]")
                compose.onNodeWithContentDescription("Close search").performClick()
                compose.onNodeWithText("Books").performClick()
                awaitTitle("Continue reading")
                compose.onNodeWithText(title).performClick()
                awaitTitle("Target section")
                compose.onNodeWithContentDescription("Appearance").performClick()
                compose.onNodeWithText("Sepia").assertIsSelected()
                compose.onNodeWithText("Continuous scroll").performClick()
                compose.onNodeWithText("Done").performClick()
                awaitTitle("Target section")
                awaitTitle("Inline plate", substring = true)
                compose.onNodeWithText("Inline plate", substring = true).performTouchInput {
                    longClick(Offset(width * 0.12f, centerY))
                }
                awaitTitle("Save image?")
                compose.onNodeWithText("Cancel").performClick()
                awaitTitle("Target section")
                viewport.performTouchInput { click(center) }
                awaitIcon("Show controls")
                viewport.performTouchInput { click(center) }
                awaitIcon("Hide controls")
                awaitTitle("Target section")
                compose.onNodeWithContentDescription("Annotations").performClick()
                awaitTitle("Bookmarks")
                compose.onNodeWithText("Highlights").assertIsDisplayed()
                compose.onNodeWithText("Source [note]").assertIsDisplayed()
                val markdown = exportAnnotations(title, "Export Markdown", "text/markdown", "md")
                assertTrue(markdown.contains("> Opening page"))
                assertTrue(markdown.contains("""Source \[note\]"""))
                val plain = exportAnnotations(title, "Export text", "text/plain", "txt")
                assertTrue(plain.contains("Opening page"))
                assertTrue(plain.contains("Source [note]"))
                compose.onNodeWithText("Source [note]").performClick()
                awaitTitle("Chapter 1/3", substring = true)
                awaitIcon("Library")
                compose.onNodeWithContentDescription("Return to previous passage").assertHasClickAction()
                compose.onNodeWithText("Opening page").performTouchInput { click(Offset(12f, centerY)) }
                awaitTitle("Save highlight")
                compose.onNodeWithText("Source [note]").assertIsDisplayed()
                compose.onNodeWithText("Blue").assertIsSelected()
                compose.onNodeWithText("Cancel").performClick()
                compose.onNodeWithContentDescription("Library").performClick()
                awaitTitle("Continue reading")

                compose.onNodeWithText(title).performClick()
                awaitTitle("Opening page")
                compose.onNodeWithContentDescription("Appearance").performClick()
                compose.onNodeWithText("Use library defaults").performClick()
                compose.waitUntil(10_000) {
                    compose.onAllNodes(hasText("Light") and androidx.compose.ui.test.isSelected())
                        .fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText("Done").performClick()
                compose.onNodeWithContentDescription("Library").performClick()
                awaitTitle("Continue reading")
                setDefaultTheme("Dark")
                compose.onNodeWithText(title).performClick()
                awaitTitle("Opening page")
                compose.onNodeWithContentDescription("Appearance").performClick()
                compose.onNodeWithText("Dark").assertIsSelected()
                compose.onNodeWithText("Pages").assertIsSelected()
                compose.onNodeWithText("Done").performClick()
                compose.onNodeWithContentDescription("Contents").performClick()
                compose.onNodeWithText("Illustration").performClick()
                awaitIcon("Full plate")
                compose.onNodeWithContentDescription("Full plate").performTouchInput { longClick(center) }
                awaitTitle("Save image?")
                compose.onNodeWithText("Cancel").performClick()
                awaitIcon("Full plate")
                viewport.performTouchInput { click(center) }
                awaitIcon("Show controls")
                InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                awaitIcon("Hide controls")
                compose.onNodeWithContentDescription("Next page").performClick()
                awaitTitle("End of fixture")
                awaitIcon("Finished")
                compose.onNodeWithContentDescription("Finished").performClick()
                awaitTitle("Book finished")
                compose.onNodeWithText("Return to library").assertHasClickAction()
                compose.onNodeWithText("Review highlights").performClick()
                awaitTitle("Source [note]")
                compose.onNodeWithText("Done").performClick()
                compose.onNodeWithContentDescription("Library").performClick()
                awaitTitle("Finished")
                awaitIcon("More options for $title")
                compose.onNodeWithText(title).performClick()
                awaitTitle("End of fixture")
                awaitIcon("Finished")
                compose.onNodeWithContentDescription("Library").performClick()
                awaitIcon("More options for $title")
                removeBook(title)
                compose.waitUntil(timeoutMillis = 10_000) {
                    !bookDirectory.exists() && compose.onAllNodesWithText(title).fetchSemanticsNodes().isEmpty()
                }
            }
        } finally {
            if (sourceExists) resolver.delete(uri, null, null)
        }
    }

    private fun saveIllustration(directory: File) {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val expected = ZipFile(File(directory, "book.epub")).use { zip ->
            zip.getInputStream(zip.getEntry("cover.png")).use { it.readBytes() }
        }
        fun savedIds(): Set<Long> = buildSet {
            checkNotNull(resolver.query(
                collection, arrayOf(MediaStore.Images.Media._ID),
                "${MediaStore.Images.Media.RELATIVE_PATH} = ? AND ${MediaStore.Images.Media.IS_PENDING} = 0",
                arrayOf("Pictures/Ruang Katha/"), null,
            )).use { cursor ->
                while (cursor.moveToNext()) add(cursor.getLong(0))
            }
        }
        val previous = savedIds()
        compose.onNodeWithContentDescription("Fixture illustration").performTouchInput { longClick(center) }
        awaitTitle("Save image?")
        compose.onNodeWithText("Save image").performClick()
        awaitTitle("Image saved to Pictures/Ruang Katha.")
        val uri = ContentUris.withAppendedId(collection, (savedIds() - previous).single())
        val bytes = checkNotNull(resolver.openInputStream(uri)).use { it.readBytes() }
        assertTrue(expected.contentEquals(bytes))
        assertEquals(1, resolver.delete(uri, null, null))
        compose.onNodeWithText("Dismiss").performClick()
    }

    private fun removeBook(title: String) {
        compose.onNodeWithContentDescription("More options for $title").performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Remove book").performClick()
    }

    private fun reviewThemes(title: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        fun capture(name: String) {
            compose.waitForIdle()
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            File(instrumentation.targetContext.filesDir, "$name.png").outputStream().use {
                image.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        for (theme in listOf("Light", "Sepia", "OLED", "Dark")) {
            setDefaultTheme(theme)
            awaitTitle(title)
            capture("$theme-library")
            compose.onNodeWithContentDescription("Settings").performClick()
            awaitTitle("Reading defaults")
            capture("$theme-settings")
            compose.onNodeWithText("Done").performClick()
            compose.onNodeWithText(title).performClick()
            awaitTitle("Opening page")
            capture("$theme-reader")
            compose.onNodeWithContentDescription("Appearance").performClick()
            compose.onNodeWithText(theme).assertIsSelected()
            capture("$theme-panel")
            compose.onNodeWithText("Done").performClick()
            compose.onNodeWithContentDescription("Library").performClick()
            awaitTitle(title)
        }
    }

    private fun setDefaultTheme(theme: String) {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Reading defaults").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(theme))
        compose.onNodeWithText(theme).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText(theme) and androidx.compose.ui.test.isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Done").performClick()
    }

    private fun roundTripLibrary(title: String, directory: File) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val resolver = context.contentResolver
        val mime = "application/octet-stream"
        val metadata = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "$title.ruangkatha")
            put(MediaStore.Downloads.MIME_TYPE, mime)
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, metadata))
        fun picker(export: Boolean, expected: String) {
            val filter = IntentFilter(if (export) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                addDataType(if (export) mime else "*/*")
            }
            val monitor = instrumentation.addMonitor(
                filter, ActivityResult(Activity.RESULT_OK, Intent().setData(uri)), true,
            )
            try {
                val action = if (export) "Export backup" else "Import backup"
                compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(action))
                compose.onNodeWithText(action).performClick()
                awaitTitle(expected, substring = true)
                assertEquals(1, monitor.hits)
                compose.onNodeWithText("OK").performClick()
            } finally {
                instrumentation.removeMonitor(monitor)
            }
        }
        val cache = File(context.cacheDir, "phase-five.tmp")
        try {
            cache.writeBytes(ByteArray(2048))
            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Storage"))
            compose.onNodeWithText("Storage").performClick()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Clear cache"))
            awaitTitle("Cache ·", substring = true)
            compose.onNodeWithText("Clear cache").performScrollTo().performClick()
            awaitTitle("Cache cleared.")
            compose.onNodeWithText("OK").performClick()
            assertTrue(!cache.exists())
            assertTrue(directory.resolve("book.epub").exists())
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Backup & restore"))
            compose.onNodeWithText("Backup & restore").performClick()
            picker(true, "Backup saved")
            val bytes = checkNotNull(resolver.openInputStream(uri)).use { it.readBytes() }
            // The filename changed, but original v1 readers must still recognize the archive.
            java.io.DataInputStream(bytes.inputStream()).use { input ->
                assertEquals("BacaWok/1", input.readUTF())
                assertEquals(1, input.readInt())
            }
            compose.onNodeWithText("Done").performClick()
            removeBook(title)
            awaitTitle("Your library is empty.")
            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Backup & restore"))
            compose.onNodeWithText("Backup & restore").performClick()
            checkNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes, 0, bytes.size - 1) }
            picker(false, "Could not restore")
            assertTrue(directory.parentFile!!.listFiles().orEmpty().isEmpty())
            checkNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
            picker(false, "Restored 1 · Matched 0")
            picker(false, "Restored 0 · Matched 1")
            val restored = directory.parentFile!!.listFiles().orEmpty().single()
            assertTrue(restored.resolve("cover").isFile)
            compose.onNodeWithText("Done").performClick()
            awaitTitle(title)
            assertEquals(1, compose.onAllNodesWithText(title).fetchSemanticsNodes().size)
        } finally {
            cache.delete()
            resolver.delete(uri, null, null)
        }
    }

    private fun exportAnnotations(title: String, button: String, mimeType: String, extension: String): String {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val resolver = instrumentation.targetContext.contentResolver
        val metadata = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "$title-annotations.$extension")
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
        }
        val destination = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, metadata))
        val filter = IntentFilter(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            addDataType(mimeType)
        }
        val monitor = instrumentation.addMonitor(
            filter,
            ActivityResult(Activity.RESULT_OK, Intent().setData(destination)),
            true,
        )
        return try {
            compose.onNodeWithText(button).performClick()
            awaitTitle("Annotations exported.")
            assertEquals(1, monitor.hits)
            checkNotNull(resolver.openInputStream(destination)).bufferedReader().use { it.readText() }
                .also { compose.onNodeWithText("Dismiss").performClick() }
        } finally {
            instrumentation.removeMonitor(monitor)
            resolver.delete(destination, null, null)
        }
    }

    private fun awaitIcon(description: String) {
        compose.waitUntil(timeoutMillis = 20_000) {
            compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes(false).isNotEmpty()
        }
    }

    private fun awaitTitle(title: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 20_000) {
            // There may be no Compose root between the reader and library activities.
            compose.onAllNodesWithText(title, substring = substring).fetchSemanticsNodes(false).isNotEmpty()
        }
    }
}
