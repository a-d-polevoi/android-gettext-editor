package su.some.gettexteditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import su.some.gettexteditor.data.CatalogIO
import su.some.gettexteditor.data.CatalogException
import su.some.gettexteditor.data.CatalogProblem
import su.some.gettexteditor.data.PoEntry

class CatalogIOTest {
    @Test
    fun rejectsInvalidTextAndNonCatalogInput() {
        for (text in listOf("", "# comments", "msgid \"a\"\nmsgstr \"a\u0000b\"")) {
            assertThrows(IllegalArgumentException::class.java) { CatalogIO.read(text.byteInputStream()) }
        }
    }

    @Test
    fun rejectsOversizeStream() {
        val bytes = ByteArray(8 * 1024 * 1024 + 1)
        val error = assertThrows(CatalogException::class.java) { CatalogIO.read(bytes.inputStream()) }
        assertEquals(CatalogProblem.FILE_TOO_LARGE, error.problem)
    }

    @Test
    fun refusesLegacyCharsetEvenIfAllCurrentMessagesAreAscii() {
        val header = "msgid \"\"\nmsgstr \"Content-Type: text/plain; charset=ISO-8859-1\""
        assertThrows(IllegalArgumentException::class.java) { CatalogIO.read(header.byteInputStream()) }
    }

    @Test
    fun templateHeaderAndUnicodeSurviveRoundTrip() {
        val entries = listOf(
            PoEntry(msgstr = "Content-Type: text/plain; charset=CHARSET\n"),
            PoEntry(msgid = "Hello!", msgstr = "Привет!")
        )
        assertEquals(entries, CatalogIO.read(CatalogIO.encode(entries).inputStream()))
    }

    @Test
    fun reviewedTranslationKeepsOtherFlagsAndComments() {
        val entry = PoEntry(comments = listOf("#, fuzzy", "#. note", "#, c-format, fuzzy, fuzzy-more"))
        assertEquals(listOf("#. note", "#, c-format, fuzzy-more"), entry.withoutFuzzy().comments)
    }

    @Test
    fun rejectsEmbeddedNulBeforeWritingAnyTranslation() {
        for (entry in listOf(
            PoEntry(msgstr = "Language: ru\u0000"),
            PoEntry(msgid = "Hello", msgstr = "Прив\u0000ет"),
            PoEntry(msgid = "one", msgidPlural = "many", msgstrPlurals = listOf("a", "b\u0000"))
        )) {
            val error = assertThrows(CatalogException::class.java) { CatalogIO.encode(listOf(entry)) }
            assertEquals(CatalogProblem.NUL_CHARACTER, error.problem)
        }
    }

    @Test
    fun preservesUnicodeLineAndParagraphSeparatorsInsideTranslations() {
        val entries = listOf(PoEntry(msgid = "text", msgstr = "first\u2028second\u2029third\u0085"))
        assertEquals(entries, CatalogIO.read(CatalogIO.encode(entries).inputStream()))
    }
}
