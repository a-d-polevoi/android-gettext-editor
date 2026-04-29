package su.some.gettexteditor

import org.junit.Assert.assertEquals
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
    fun `encodeValue single-line returns one element`() {
        val result = PoWriter.encodeValue("Hello world")
        assertEquals(1, result.size)
        assertEquals("\"Hello world\"", result[0])
    }

    @Test
    fun `encodeValue multi-line starts with empty string`() {
        val result = PoWriter.encodeValue("line1\nline2\n")
        assertEquals("\"\"", result[0])
        assertEquals("\"line1\\n\"", result[1])
        assertEquals("\"line2\\n\"", result[2])
    }

    @Test
    fun `escapeString handles all special characters`() {
        assertEquals("\\\\", PoWriter.escapeString("\\"))
        assertEquals("\\\"", PoWriter.escapeString("\""))
        assertEquals("\\n", PoWriter.escapeString("\n"))
        assertEquals("\\t", PoWriter.escapeString("\t"))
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
        assertEquals(parsed.size, reparsed.size)
        parsed.zip(reparsed).forEach { (orig, rep) ->
            assertEquals(orig.msgid, rep.msgid)
            assertEquals(orig.msgstr, rep.msgstr)
        }
    }
}
