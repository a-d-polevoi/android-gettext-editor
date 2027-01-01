package su.some.gettexteditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import su.some.gettexteditor.data.PoParser
import su.some.gettexteditor.data.PoWriter

class CatalogRegressionTest {
    @Test
    fun adjacentEntriesKeepTheirOwnCommentsAndContext() {
        val entries = PoParser.parse("""
            msgid "First"
            msgstr "Eins"
            #, fuzzy
            msgctxt "menu"
            msgid "Second"
            msgstr "Zwei"
            msgid "Third"
            msgstr "Drei"
            #~| msgid "Previous"
            #~ msgid "Removed"
            #~ msgstr "Alt"
        """.trimIndent())
        assertEquals(listOf("First", "Second", "Third", "Removed"), entries.map { it.msgid })
        assertEquals("menu", entries[1].msgctxt)
        assertEquals(listOf(false, true, false, false), entries.map { it.isFuzzy })
        assertEquals(listOf("#~| msgid \"Previous\""), entries.last().comments)
        assertEquals(entries, PoParser.parse(PoWriter.write(entries)))
    }

    @Test
    fun sparseOutOfOrderFormsSurviveSave() {
        val input = """
            msgid "file"
            msgid_plural "files"
            msgstr[2] "many"
            msgstr[0] "one"
        """.trimIndent()
        val saved = PoWriter.write(PoParser.parse(input))
        assertEquals(listOf("one", "", "many"), PoParser.parse(saved).single().msgstrPlurals)
    }

    @Test
    fun tabSeparatorsAndBomAreAccepted() {
        val entry = PoParser.parse("\uFEFFmsgid\t\"Hello\"\r\nmsgstr\t\"Hallo\"").single()
        assertEquals("Hello", entry.msgid)
        assertEquals("Hallo", entry.msgstr)
    }

    @Test
    fun detachedCommentsDoNotCreateFakeHeaders() {
        val saved = PoWriter.write(PoParser.parse("# note\n\nmsgid \"a\"\nmsgstr \"b\"\n\n# end"))
        assertEquals("# note\nmsgid \"a\"\nmsgstr \"b\"\n\n# end\n", saved)
    }

    @Test
    fun malformedCatalogsCannotBePartiallyRewritten() {
        val valid = "msgid \"a\"\nmsgstr \"b\"\n"
        for (bad in listOf("unsupported \"x\"", "msgid \"missing\"", "msgstr \"duplicate\"", "\"unfinished")) {
            assertThrows(IllegalArgumentException::class.java) { PoParser.parse(valid + bad) }
        }
    }

    @Test
    fun unsafePluralSizesAreRejectedBeforeAllocation() {
        val header = PoParser.parse("msgid \"\"\nmsgstr \"Plural-Forms: nplurals=2147483647;\"")
        assertThrows(IllegalArgumentException::class.java) { PoParser.extractPluralCount(header) }
        assertThrows(IllegalArgumentException::class.java) {
            PoParser.parse("msgid \"x\"\nmsgid_plural \"xs\"\nmsgstr[2147483647] \"x\"")
        }
    }

    @Test
    fun invalidPluralCountsDoNotSilentlyChooseTheWrongNumberOfFields() {
        fun count(value: String) = PoParser.extractPluralCount(
            PoParser.parse("msgid \"\"\nmsgstr \"Plural-Forms: nplurals=$value; plural=n;\"")
        )
        for (bad in listOf("-1", "3oops", "2.5", "", "33")) {
            assertThrows(IllegalArgumentException::class.java) { count(bad) }
        }
        assertEquals(2, count("INTEGER")) // gettext POT placeholder
        assertEquals(3, count(" 3 "))
    }
}
