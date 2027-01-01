package su.some.gettexteditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import su.some.gettexteditor.data.PoEntry
import su.some.gettexteditor.data.PoParser
import su.some.gettexteditor.data.PoWriter

class PoWriterTest {

    @Test
    fun `single-line entry round-trips correctly`() {
        val entries = listOf(PoEntry(msgid = "Hello", msgstr = "Hola"))
        val written = PoWriter.write(entries)
        val reparsed = PoParser.parse(written)
        assertEquals(1, reparsed.size)
        assertEquals("Hello", reparsed[0].msgid)
        assertEquals("Hola", reparsed[0].msgstr)
    }

    @Test
    fun `multi-line msgstr round-trips correctly`() {
        val entries = listOf(PoEntry(msgid = "key", msgstr = "line one\nline two\n"))
        val written = PoWriter.write(entries)
        val reparsed = PoParser.parse(written)
        assertEquals("line one\nline two\n", reparsed[0].msgstr)
    }

    @Test
    fun `empty msgstr writes msgstr empty string`() {
        val entries = listOf(PoEntry(msgid = "Source", msgstr = ""))
        val written = PoWriter.write(entries)
        assertTrue(written.contains("msgstr \"\""))
    }

    @Test
    fun `comments are preserved in output`() {
        val entries = listOf(
            PoEntry(
                comments = listOf("# Translator note", "#, fuzzy"),
                msgid = "Source",
                msgstr = "Target"
            )
        )
        val written = PoWriter.write(entries)
        assertTrue(written.contains("# Translator note"))
        assertTrue(written.contains("#, fuzzy"))
    }

    @Test
    fun `file output ends with newline`() {
        val entries = listOf(PoEntry(msgid = "A", msgstr = "B"))
        val written = PoWriter.write(entries)
        assertTrue(written.endsWith("\n"))
    }

    @Test
    fun `single-line translations stay on the msgstr line`() {
        val entry = PoEntry(msgid = "Hello", msgstr = "Hello world")
        assertEquals("msgid \"Hello\"\nmsgstr \"Hello world\"\n", PoWriter.write(listOf(entry)))
    }

    @Test
    fun `multiline translations preserve blank lines and obsolete prefixes`() {
        val entry = PoEntry(msgid = "old", msgstr = "one\n\ntwo\n", isObsolete = true)
        val expected = """
            #~ msgid "old"
            #~ msgstr ""
            #~ "one\n"
            #~ "\n"
            #~ "two\n"
        """.trimIndent() + "\n"
        assertEquals(expected, PoWriter.write(listOf(entry)))
        assertEquals(entry, PoParser.parse(expected).single())
    }

    @Test
    fun `quotes backslashes and whitespace are escaped in output`() {
        val entry = PoEntry(msgid = "x", msgstr = "a\\b\t\"c\"\nnext\r")
        val expected = """
            msgid "x"
            msgstr ""
            "a\\b\t\"c\"\n"
            "next\r"
        """.trimIndent() + "\n"
        assertEquals(expected, PoWriter.write(listOf(entry)))
        assertEquals(entry, PoParser.parse(expected).single())
    }

    @Test
    fun `full file round-trip preserves all entries`() {
        val original = """
            # Header comment
            msgid ""
            msgstr ""
            "Content-Type: text/plain; charset=UTF-8\n"

            # Simple entry
            msgid "Hello"
            msgstr "Hola"

            msgid "Goodbye"
            msgstr ""
        """.trimIndent()
        val parsed = PoParser.parse(original)
        val written = PoWriter.write(parsed)
        val reparsed = PoParser.parse(written)
        assertEquals(parsed, reparsed)
    }

    // --- msgctxt ---

    @Test
    fun `msgctxt is written before msgid`() {
        val entries = listOf(PoEntry(msgctxt = "menu", msgid = "Open", msgstr = "Öffnen"))
        val written = PoWriter.write(entries)
        val ctxPos = written.indexOf("msgctxt")
        val idPos = written.indexOf("msgid")
        assertTrue(ctxPos >= 0)
        assertTrue(ctxPos < idPos)
    }

    @Test
    fun `msgctxt entry round-trips correctly`() {
        val entries = listOf(PoEntry(msgctxt = "ctx", msgid = "src", msgstr = "tgt"))
        val reparsed = PoParser.parse(PoWriter.write(entries))
        assertEquals("ctx", reparsed[0].msgctxt)
        assertEquals("src", reparsed[0].msgid)
        assertEquals("tgt", reparsed[0].msgstr)
    }

    // --- plural forms ---

    @Test
    fun `plural entry writes msgid_plural and msgstr indices`() {
        val entry = PoEntry(
            msgid = "One item",
            msgidPlural = "%d items",
            msgstrPlurals = listOf("Ein Eintrag", "%d Einträge")
        )
        val written = PoWriter.write(listOf(entry))
        assertTrue(written.contains("msgid_plural \"%d items\""))
        assertTrue(written.contains("msgstr[0] \"Ein Eintrag\""))
        assertTrue(written.contains("msgstr[1] \"%d Einträge\""))
        assertFalse(written.contains("\nmsgstr \""))
    }

    @Test
    fun `plural entry round-trips correctly`() {
        val input = """
            msgid "One item"
            msgid_plural "%d items"
            msgstr[0] "Ein Eintrag"
            msgstr[1] "%d Einträge"
        """.trimIndent()
        val reparsed = PoParser.parse(PoWriter.write(PoParser.parse(input)))
        assertEquals(1, reparsed.size)
        assertTrue(reparsed[0].isPlural)
        assertEquals("%d items", reparsed[0].msgidPlural)
        assertEquals("Ein Eintrag", reparsed[0].msgstrPlurals[0])
        assertEquals("%d Einträge", reparsed[0].msgstrPlurals[1])
    }

    // --- obsolete entries ---

    @Test
    fun `obsolete entry lines are prefixed with hash-tilde`() {
        val entry = PoEntry(msgid = "Old", msgstr = "Alt", isObsolete = true)
        val written = PoWriter.write(listOf(entry))
        assertTrue(written.contains("#~ msgid \"Old\""))
        assertTrue(written.contains("#~ msgstr \"Alt\""))
        assertFalse(written.contains("\nmsgid "))
        assertFalse(written.contains("\nmsgstr "))
    }

    @Test
    fun `obsolete entry round-trips correctly`() {
        val input = """
            #~ msgid "OldKey"
            #~ msgstr "OldVal"
        """.trimIndent()
        val reparsed = PoParser.parse(PoWriter.write(PoParser.parse(input)))
        assertEquals(1, reparsed.size)
        assertTrue(reparsed[0].isObsolete)
        assertEquals("OldKey", reparsed[0].msgid)
        assertEquals("OldVal", reparsed[0].msgstr)
    }

    // --- fuzzy flag round-trip ---

    @Test
    fun `removing fuzzy from comments means no fuzzy in output`() {
        val original = PoEntry(
            comments = listOf("#, fuzzy"),
            msgid = "src",
            msgstr = "tgt"
        )
        assertTrue(original.isFuzzy)
        val cleared = original.withoutFuzzy()
        assertFalse(cleared.isFuzzy)
        val written = PoWriter.write(listOf(cleared))
        assertFalse(written.contains("#, fuzzy"))
    }

    // --- extended escape sequences ---

    @Test
    fun `a b f v escapes round-trip correctly`() {
        val original = PoEntry(msgid = "esc", msgstr = "\u0007\b\u000C\u000B")
        val written = PoWriter.write(listOf(original))
        assertTrue(written.contains("\\a"))
        assertTrue(written.contains("\\b"))
        assertTrue(written.contains("\\f"))
        assertTrue(written.contains("\\v"))
        val reparsed = PoParser.parse(written)
        assertEquals("\u0007\b\u000C\u000B", reparsed[0].msgstr)
    }
}
