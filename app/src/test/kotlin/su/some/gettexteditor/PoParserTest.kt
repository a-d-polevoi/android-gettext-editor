package su.some.gettexteditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    // --- obsolete entries ---

    @Test
    fun `obsolete block is parsed as isObsolete=true entry`() {
        val input = """
            #~ msgid "Old"
            #~ msgstr "Alt"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(1, entries.size)
        assertTrue(entries[0].isObsolete)
        assertEquals("Old", entries[0].msgid)
        assertEquals("Alt", entries[0].msgstr)
    }

    @Test
    fun `obsolete entry has isHeader false even with empty msgid`() {
        val input = """
            #~ msgid ""
            #~ msgstr "something"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(1, entries.size)
        assertTrue(entries[0].isObsolete)
        assertFalse(entries[0].isHeader)
    }

    @Test
    fun `obsolete block followed by real entry parses both`() {
        val input = """
            #~ msgid "Old"
            #~ msgstr "Alt"

            msgid "New"
            msgstr "Neu"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(2, entries.size)
        assertTrue(entries[0].isObsolete)
        assertEquals("Old", entries[0].msgid)
        assertFalse(entries[1].isObsolete)
        assertEquals("New", entries[1].msgid)
        assertEquals("Neu", entries[1].msgstr)
    }

    // --- msgctxt ---

    @Test
    fun `msgctxt is parsed and stored`() {
        val input = """
            msgctxt "menu"
            msgid "Open"
            msgstr "Ouvrir"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(1, entries.size)
        assertEquals("menu", entries[0].msgctxt)
        assertEquals("Open", entries[0].msgid)
        assertEquals("Ouvrir", entries[0].msgstr)
    }

    @Test
    fun `two entries with same msgid but different msgctxt are distinct`() {
        val input = """
            msgctxt "menu"
            msgid "Open"
            msgstr "Ouvrir (menu)"

            msgctxt "dialog"
            msgid "Open"
            msgstr "Ouvrir (dialog)"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(2, entries.size)
        assertEquals("menu", entries[0].msgctxt)
        assertEquals("dialog", entries[1].msgctxt)
    }

    @Test
    fun `entry without msgctxt has null msgctxt`() {
        val input = "msgid \"src\"\nmsgstr \"tgt\""
        val entries = PoParser.parse(input)
        assertNull(entries[0].msgctxt)
    }

    // --- plural forms ---

    @Test
    fun `plural entry parses msgidPlural and msgstrPlurals`() {
        val input = """
            msgid "One item"
            msgid_plural "%d items"
            msgstr[0] "Ein Eintrag"
            msgstr[1] "%d Einträge"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(1, entries.size)
        assertTrue(entries[0].isPlural)
        assertEquals("One item", entries[0].msgid)
        assertEquals("%d items", entries[0].msgidPlural)
        assertEquals("", entries[0].msgstr)
        assertEquals(2, entries[0].msgstrPlurals.size)
        assertEquals("Ein Eintrag", entries[0].msgstrPlurals[0])
        assertEquals("%d Einträge", entries[0].msgstrPlurals[1])
    }

    @Test
    fun `plural entry with multiline forms concatenates correctly`() {
        val input = """
            msgid "key"
            msgid_plural "keys"
            msgstr[0] ""
            "form zero\n"
            msgstr[1] ""
            "form one\n"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(1, entries.size)
        assertEquals("form zero\n", entries[0].msgstrPlurals[0])
        assertEquals("form one\n", entries[0].msgstrPlurals[1])
    }

    @Test
    fun `non-plural entry has null msgidPlural and empty msgstrPlurals`() {
        val input = "msgid \"src\"\nmsgstr \"tgt\""
        val entries = PoParser.parse(input)
        assertNull(entries[0].msgidPlural)
        assertTrue(entries[0].msgstrPlurals.isEmpty())
        assertFalse(entries[0].isPlural)
    }

    // --- fuzzy flag ---

    @Test
    fun `isFuzzy is true when comment contains fuzzy flag`() {
        val input = """
            #, fuzzy
            msgid "Source"
            msgstr "Target"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertTrue(entries[0].isFuzzy)
    }

    @Test
    fun `isFuzzy is false for entry without fuzzy flag`() {
        val input = "msgid \"src\"\nmsgstr \"tgt\""
        val entries = PoParser.parse(input)
        assertFalse(entries[0].isFuzzy)
    }

    @Test
    fun `isFuzzy is true when fuzzy mixed with other flags`() {
        val input = """
            #, fuzzy, c-format
            msgid "Source"
            msgstr "Target"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertTrue(entries[0].isFuzzy)
        // full original comment line is preserved
        assertEquals("#, fuzzy, c-format", entries[0].comments[0])
    }

    // --- CRLF line endings ---

    @Test
    fun `CRLF line endings parse identically to LF`() {
        val lf   = "msgid \"Hello\"\nmsgstr \"Hola\""
        val crlf = "msgid \"Hello\"\r\nmsgstr \"Hola\""
        val lfResult   = PoParser.parse(lf)
        val crlfResult = PoParser.parse(crlf)
        assertEquals(lfResult.size, crlfResult.size)
        assertEquals(lfResult[0].msgid,  crlfResult[0].msgid)
        assertEquals(lfResult[0].msgstr, crlfResult[0].msgstr)
    }

    // --- extractPluralCount ---

    @Test
    fun `extractPluralCount returns nplurals from Plural-Forms header`() {
        val input = """
            msgid ""
            msgstr ""
            "Plural-Forms: nplurals=3; plural=(n%10==1 && n%100!=11 ? 0 : 1);\n"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(3, PoParser.extractPluralCount(entries))
    }

    @Test
    fun `extractPluralCount defaults to 2 when no header entry`() {
        val input = "msgid \"Hello\"\nmsgstr \"Hola\""
        val entries = PoParser.parse(input)
        assertEquals(2, PoParser.extractPluralCount(entries))
    }

    @Test
    fun `extractPluralCount defaults to 2 when header lacks Plural-Forms`() {
        val input = """
            msgid ""
            msgstr ""
            "Content-Type: text/plain; charset=UTF-8\n"
        """.trimIndent()
        val entries = PoParser.parse(input)
        assertEquals(2, PoParser.extractPluralCount(entries))
    }

    // --- extended escape sequences ---

    @Test
    fun `decodeString handles a b f v escapes`() {
        assertEquals("\u0007", PoParser.decodeString("\"\\a\""))
        assertEquals("\b",     PoParser.decodeString("\"\\b\""))
        assertEquals("\u000C", PoParser.decodeString("\"\\f\""))
        assertEquals("\u000B", PoParser.decodeString("\"\\v\""))
    }
}
