package su.some.gettexteditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import su.some.gettexteditor.data.PoParser

class PoParserTest {

    @Test
    fun `simple entry is parsed correctly`() {
        val input = """
            msgid "Hello"
            msgstr "Hola"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(1, entries.size)
        assertEquals("Hello", entries[0].msgid)
        assertEquals("Hola", entries[0].msgstr)
    }

    @Test
    fun `multi-line msgstr is concatenated`() {
        val input = """
            msgid "key"
            msgstr ""
            "line one\n"
            "line two\n"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(1, entries.size)
        assertEquals("line one\nline two\n", entries[0].msgstr)
    }

    @Test
    fun `header entry has empty msgid and isHeader true`() {
        val input = """
            msgid ""
            msgstr ""
            "Content-Type: text/plain; charset=UTF-8\n"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(1, entries.size)
        assertTrue(entries[0].isHeader)
        assertEquals("", entries[0].msgid)
    }

    @Test
    fun `comments are preserved`() {
        val input = """
            # Translator comment
            #. Extracted comment
            #: src/file.py:42
            #, fuzzy
            msgid "Source"
            msgstr "Target"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(1, entries.size)
        assertEquals(4, entries[0].comments.size)
        assertEquals("# Translator comment", entries[0].comments[0])
        assertEquals("#, fuzzy", entries[0].comments[3])
    }

    @Test
    fun `empty file returns empty list`() {
        assertTrue(PoParser.parse("").isEmpty())
        assertTrue(PoParser.parse("   \n\n   ").isEmpty())
    }

    @Test
    fun `file without trailing blank line still parses last entry`() {
        val input = "msgid \"Last\"\nmsgstr \"Ende\""
        val entries = PoParser.parse(input)
        assertEquals(1, entries.size)
        assertEquals("Last", entries[0].msgid)
    }

    @Test
    fun `multiple entries are all parsed`() {
        val input = """
            msgid "One"
            msgstr "Eins"

            msgid "Two"
            msgstr "Zwei"

            msgid "Three"
            msgstr "Drei"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(3, entries.size)
        assertEquals("One", entries[0].msgid)
        assertEquals("Two", entries[1].msgid)
        assertEquals("Three", entries[2].msgid)
    }

    @Test
    fun `escape sequences are decoded`() {
        val input = """
            msgid "tab\there"
            msgstr "quote\"here"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals("tab\there", entries[0].msgid)
        assertEquals("quote\"here", entries[0].msgstr)
    }

    @Test
    fun `decodeString handles backslash escapes`() {
        assertEquals("a\\b", PoParser.decodeString("\"a\\\\b\""))
        assertEquals("a\nb", PoParser.decodeString("\"a\\nb\""))
        assertEquals("a\tb", PoParser.decodeString("\"a\\tb\""))
        assertEquals("a\"b", PoParser.decodeString("\"a\\\"b\""))
    }

    @Test
    fun `obsolete entries treated as comments`() {
        val input = """
            #~ msgid "Old"
            #~ msgstr "Alt"

            msgid "New"
            msgstr "Neu"
        """.trimIndent()
        val entries = PoParser.parse(input)
        // obsolete block becomes a comment on the next real entry, or a standalone entry with no msgid
        // Either way, "New"/"Neu" entry must be present
        val newEntry = entries.find { it.msgid == "New" }
        assertEquals("Neu", newEntry?.msgstr)
    }
}
