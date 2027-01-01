package su.some.gettexteditor

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EditorTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun start() {
        compose.onNodeWithText("Open File").assertIsDisplayed()
    }

    private val uri = android.net.Uri.parse("content://sample/review.po")
    private val vm by lazy { androidx.lifecycle.ViewModelProvider(compose.activity)[FileViewModel::class.java] }
    private val output = java.io.ByteArrayOutputStream()

    private fun load(data: ByteArray) {
        compose.runOnIdle {
            val resolver = Shadows.shadowOf(compose.activity.contentResolver)
            resolver.registerInputStream(uri, data.inputStream())
            resolver.registerOutputStream(uri, output)
            vm.loadFile(uri)
        }
        awaitFileOperation()
    }

    private fun awaitFileOperation() {
        compose.waitUntil(10000) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            !vm.uiState.value.isLoading
        }
        compose.waitForIdle()
    }

    @Test fun pluralNeedsAllForms() {
        load("msgid \"file\"\nmsgid_plural \"files\"\nmsgstr[0] \"one\"\nmsgstr[1] \"\"".toByteArray())
        compose.onNodeWithText("file").assertExists()
        compose.onNodeWithText("plural").assertIsDisplayed()
        compose.onNodeWithText("0 / 1 translated").assertExists()
    }

    @Test fun confirmLastTranslationClosesDialog() {
        load("msgid \"Test\"\nmsgstr \"\"".toByteArray())
        compose.onNodeWithText("Test").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Hallo")
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle { assertEquals("Hallo", vm.uiState.value.entries.single().msgstr) }
        compose.onNodeWithText("Edit Translation").assertDoesNotExist()
    }

    @Test fun cancelPreservesFuzzy() {
        load("#, fuzzy\nmsgid \"Test\"\nmsgstr \"Hallo\"".toByteArray())
        compose.onNodeWithText("Test").performClick()
        compose.onNodeWithText("Mark reviewed").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertTrue("Fuzzy flag lost", vm.uiState.value.entries.single().isFuzzy) }
    }

    @Test fun firstErrorIsVisible() {
        load("not a catalog".toByteArray())
        val error = requireNotNull(vm.uiState.value.errorMessage)
        compose.onNodeWithText(error, substring = true).assertExists()
    }

    @Test fun nonUtf8IsNotSilentlyCorrupted() {
        load("msgid \"Café\"\nmsgstr \"Hallo\"".toByteArray(Charsets.ISO_8859_1))
        assertNull(vm.uiState.value.entries.firstOrNull()?.msgid)
    }

    @Test fun saveValidTranslation() {
        load("msgid \"Test\"\nmsgstr \"Hallo\"".toByteArray())
        compose.runOnIdle {
            vm.beginEdit(0)
            vm.changeDraft(vm.uiState.value.entries.single().copy(msgstr = "Привет"))
            vm.confirmEdit()
            vm.saveFile()
        }
        awaitFileOperation()
        assertEquals("msgid \"Test\"\nmsgstr \"Привет\"\n", output.toString("UTF-8"))
    }

    @Test fun trailingCommentIsNotAnEditableHeader() {
        load("msgid \"Test\"\nmsgstr \"Hallo\"\n\n# note".toByteArray())
        compose.onNodeWithText("Test").assertExists()
        compose.onNodeWithText("(header)").assertDoesNotExist()
    }

    @Test fun draftSurvivesRecreation() {
        load("msgid \"Test\"\nmsgstr \"Hallo\"".toByteArray())
        compose.onNodeWithText("Test").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Draft")
        compose.onNodeWithText("Draft").assertExists()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Draft").assertExists()
    }

    @Test fun confirmReviewKeepsDraftAndOtherFlags() {
        load("#, fuzzy, c-format\nmsgid \"Test\"\nmsgstr \"Hallo\"".toByteArray())
        compose.onNodeWithText("Test").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Привет")
        compose.onNodeWithText("Mark reviewed").performClick()
        compose.onNodeWithText("Save").performClick()
        val entry = vm.uiState.value.entries.single()
        assertEquals("Привет", entry.msgstr)
        assertEquals(listOf("#, c-format"), entry.comments)
    }

    @Test fun pluralDraftSurvivesRecreation() {
        load("msgid \"file\"\nmsgid_plural \"files\"\nmsgstr[0] \"one\"\nmsgstr[1] \"\"".toByteArray())
        compose.onNodeWithText("file").performClick()
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("many")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("many").assertExists()
        compose.onNodeWithText("Save").performClick()
        assertEquals(listOf("one", "many"), vm.uiState.value.entries.single().msgstrPlurals)
        compose.onNodeWithText("1 / 1 translated").assertExists()
    }

    @Test fun failedWriteKeepsChangesForRetry() {
        load("msgid \"Test\"\nmsgstr \"Hallo\"".toByteArray())
        compose.runOnIdle {
            val resolver = Shadows.shadowOf(compose.activity.contentResolver)
            resolver.registerOutputStream(uri, object : java.io.OutputStream() {
                override fun write(b: Int) = throw java.io.IOException("No storage")
            })
        }
        compose.onNodeWithText("Test").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("New")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithContentDescription("Save").performClick()
        awaitFileOperation()
        assertTrue(vm.uiState.value.isDirty)
        assertEquals("New", vm.uiState.value.entries.single().msgstr)
        compose.onNodeWithText("No storage", substring = true).assertExists()
    }

    @Test fun unsupportedUriIsRejected() {
        compose.runOnIdle { vm.loadFile(android.net.Uri.parse("file:///example.po")) }
        awaitFileOperation()
        assertNull(vm.uiState.value.fileUri)
        compose.onNodeWithText("Select a document", substring = true).assertExists()
    }

    @Test
    @Config(qualifiers = "en-rUS-w412dp-h824dp-xxhdpi")
    fun openPluralFromSearchResultsOnWideScreen() {
        load("msgid \"One book\"\nmsgid_plural \"Books\"\nmsgstr[0] \"Un libro\"\nmsgstr[1] \"Libros\"".toByteArray())
        compose.onNodeWithContentDescription("Search").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("books")
        compose.onNodeWithText("One book").performClick()
        compose.onNodeWithText("Edit Translation").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Edit Translation").assertDoesNotExist()
    }
}
