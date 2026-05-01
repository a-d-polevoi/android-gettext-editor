package su.some.gettexteditor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import su.some.gettexteditor.data.PoEntry

class PoEntryTest {

    // --- isHeader ---

    @Test
    fun `isHeader is true when msgid is empty and not obsolete`() {
        assertTrue(PoEntry(msgid = "", msgstr = "Content-Type: text/plain\n").isHeader)
    }

    @Test
    fun `isHeader is false when msgid is non-empty`() {
        assertFalse(PoEntry(msgid = "Hello", msgstr = "Hola").isHeader)
    }

    @Test
    fun `isHeader is false for obsolete entry even with empty msgid`() {
        assertFalse(PoEntry(msgid = "", msgstr = "something", isObsolete = true).isHeader)
    }

    // --- isPlural ---

    @Test
    fun `isPlural is true when msgidPlural is non-null`() {
        assertTrue(PoEntry(msgid = "One item", msgidPlural = "%d items").isPlural)
    }

    @Test
    fun `isPlural is false when msgidPlural is null`() {
        assertFalse(PoEntry(msgid = "One item").isPlural)
    }

    // --- isFuzzy ---

    @Test
    fun `isFuzzy is true for lone fuzzy token`() {
        assertTrue(PoEntry(comments = listOf("#, fuzzy"), msgid = "x").isFuzzy)
    }

    @Test
    fun `isFuzzy is true when fuzzy is mixed with other flags`() {
        assertTrue(PoEntry(comments = listOf("#, c-format, fuzzy"), msgid = "x").isFuzzy)
    }

    @Test
    fun `isFuzzy is false with no hash-comma comment`() {
        assertFalse(PoEntry(comments = listOf("# regular comment"), msgid = "x").isFuzzy)
    }

    @Test
    fun `isFuzzy is false when hash-comma flags contain no fuzzy token`() {
        assertFalse(PoEntry(comments = listOf("#, c-format"), msgid = "x").isFuzzy)
    }

    @Test
    fun `isFuzzy is false when entry has no comments`() {
        assertFalse(PoEntry(msgid = "x").isFuzzy)
    }

    @Test
    fun `isFuzzy does not match partial token fuzzy-more`() {
        assertFalse(PoEntry(comments = listOf("#, fuzzy-more"), msgid = "x").isFuzzy)
    }
}
