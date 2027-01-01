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
@Config(sdk = [35], qualifiers = "en-rUS")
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
        compose.onNodeWithText("Apply").performClick()
        compose.runOnIdle { assertEquals("Hallo", vm.uiState.value.entries.single().msgstr) }
        compose.onNodeWithText("Edit Translation").assertDoesNotExist()
    }

    @Test fun nulInPluralDraftCannotCorruptSavedCatalog() {
        load("msgid \"one\"\nmsgid_plural \"many\"\nmsgstr[0] \"x\"\nmsgstr[1] \"y\"".toByteArray())
        compose.runOnIdle {
            vm.beginEdit(0)
            vm.changeDraft(vm.uiState.value.draft!!.entry.copy(msgstrPlurals = listOf("x", "y\u0000")))
        }
        compose.onNodeWithText("Apply").performClick()
        compose.onNodeWithText("The file contains a NUL character.").assertExists()
        assertEquals("y", vm.uiState.value.entries.single().msgstrPlurals[1])
        compose.onNodeWithContentDescription("Save").assertIsNotEnabled()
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
        compose.onNodeWithText("Line 1 — Invalid or unsupported PO syntax.").assertIsDisplayed()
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

    @Test fun searchAndReviewFilterSurviveRotationAndExcludeObsoleteMessages() {
        load("""
            #, fuzzy
            msgid "Menu"
            msgstr "Меню"

            msgid "Menu bar"
            msgstr "Панель"

            #, fuzzy
            msgid "File"
            msgstr "Файл"

            #, fuzzy
            #~ msgid "Old menu"
            #~ msgstr "Старое меню"
        """.trimIndent().toByteArray())
        compose.onNodeWithText("Fuzzy").performClick()
        compose.onNodeWithText("Fuzzy").assertIsSelected()
        compose.onNodeWithContentDescription("Search").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("menu")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Fuzzy").assertIsSelected()
        compose.onNode(hasSetTextAction()).assertTextContains("menu")
        compose.onNodeWithText("Menu").assertIsDisplayed()
        for (excluded in listOf("Old menu", "File", "Menu bar")) {
            compose.onNodeWithText(excluded).assertDoesNotExist()
        }
    }

    @Test fun nextUnfinishedRevealsMessageHiddenBySearchAndFilter() {
        load("msgid \"File\"\nmsgstr \"\"\n#, fuzzy\nmsgid \"Edit\"\nmsgstr \"Правка\"".toByteArray())
        compose.onNodeWithText("Fuzzy").performClick()
        compose.onNodeWithContentDescription("Search").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("edit")
        compose.onNodeWithContentDescription("Next unfinished").performClick()
        compose.onNodeWithText("Edit Translation").assertIsDisplayed()
        assertEquals("File", vm.uiState.value.draft?.entry?.msgid)
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("All").assertIsSelected()
        assertEquals("", vm.uiState.value.searchQuery)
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
        compose.onNodeWithText("Apply").performClick()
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
        compose.onNodeWithText("Apply").performClick()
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
        compose.onNodeWithText("Apply").performClick()
        compose.onNodeWithContentDescription("Save").performClick()
        awaitFileOperation()
        assertTrue(vm.uiState.value.isDirty)
        assertEquals("New", vm.uiState.value.entries.single().msgstr)
        compose.onNodeWithText("Could not save the file", substring = true).assertExists()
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

    @Test
    @Config(qualifiers = "ru-rRU-w320dp-h640dp-xhdpi")
    fun russianReviewAndSaveOnSmallScreen() {
        compose.onNodeWithText("Открыть файл").assertIsDisplayed()
        load("""
            #, fuzzy
            msgctxt "menu"
            msgid "File"
            msgstr "Файл"
        """.trimIndent().toByteArray())
        compose.onNodeWithText("Контекст — menu").assertIsDisplayed()
        compose.onNodeWithText("Переведено 0 из 1  ·  1 строка на проверку").assertIsDisplayed()
        compose.onNodeWithContentDescription("К следующей правке").performClick()
        compose.onNodeWithText("Проверено").performScrollTo().performClick()
        compose.onNodeWithText("Применить").performClick()
        compose.onNodeWithText("Переведено 1 из 1").assertIsDisplayed()
        compose.onNodeWithContentDescription("Сохранить").performClick()
        awaitFileOperation()
        assertEquals("msgctxt \"menu\"\nmsgid \"File\"\nmsgstr \"Файл\"\n", output.toString("UTF-8"))
    }

    @Test
    @Config(qualifiers = "ru-rRU")
    fun russianProgressUsesCorrectWordForms() {
        val resources = compose.activity.resources
        for ((count, noun) in mapOf(1 to "строка", 2 to "строки", 5 to "строк", 11 to "строк", 21 to "строка")) {
            assertEquals(
                "$count $noun на проверку",
                resources.getQuantityString(R.plurals.progress_fuzzy, count, count)
            )
        }
    }

    @Test
    @Config(qualifiers = "ru-rRU")
    fun russianDialogEditsThirdFormFromCatalogHeader() {
        load("""
            msgid ""
            msgstr "Plural-Forms: nplurals=3;\n"

            msgid "%d book"
            msgid_plural "%d books"
            msgstr[0] "%d книга"
            msgstr[1] "%d книги"
        """.trimIndent().toByteArray())
        compose.onNodeWithText("(заголовок)").assertIsDisplayed()
        compose.onNodeWithText("Без перевода").performClick()
        compose.onNodeWithText("%d book").performClick()
        compose.onNodeWithText("Правка перевода").assertIsDisplayed()
        compose.onAllNodes(hasSetTextAction())[2].performScrollTo().performTextInput("%d книг")
        compose.onNodeWithText("Применить").performClick()
        assertEquals(listOf("%d книга", "%d книги", "%d книг"), vm.uiState.value.entries.last().msgstrPlurals)
        compose.onNodeWithText("Переведено 1 из 1").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ru-rRU")
    fun russianErrorsIncludeLineNumberAndEncodingAdvice() {
        load("# comment\nnot a catalog".toByteArray())
        compose.onNodeWithText("Строка 2 — Неверный или неподдерживаемый синтаксис PO.").assertIsDisplayed()
        load(byteArrayOf(0xff.toByte()))
        compose.onNodeWithText("Преобразуйте файл в UTF-8", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ru-rRU")
    fun invalidHeaderKeepsDraftAndShowsRussianError() {
        load("msgid \"\"\nmsgstr \"Language: ru\"".toByteArray())
        compose.onNodeWithText("(заголовок)").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Plural-Forms: nplurals=0;")
        compose.onNodeWithText("Применить").performClick()
        compose.onNodeWithText("Число форм множественного числа должно быть от 1 до 32.").assertExists()
        assertEquals("Language: ru", vm.uiState.value.entries.single().msgstr)
    }
}
