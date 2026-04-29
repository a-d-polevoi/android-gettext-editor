package su.some.gettexteditor.data

object PoParser {

    fun parse(text: String): List<PoEntry> {
        val entries = mutableListOf<PoEntry>()
        val lines = text.lines()

        var comments = mutableListOf<String>()
        var msgidLines = mutableListOf<String>()
        var msgstrLines = mutableListOf<String>()
        var inMsgid = false
        var inMsgstr = false

        fun flush() {
            if (msgidLines.isNotEmpty() || msgstrLines.isNotEmpty() || comments.isNotEmpty()) {
                val msgid = decodeMultilineValue(msgidLines)
                val msgstr = decodeMultilineValue(msgstrLines)
                entries += PoEntry(
                    comments = comments.toList(),
                    msgid = msgid,
                    msgstr = msgstr,
                    isHeader = msgid.isEmpty()
                )
                comments = mutableListOf()
                msgidLines = mutableListOf()
                msgstrLines = mutableListOf()
                inMsgid = false
                inMsgstr = false
            }
        }

        for (line in lines) {
            val trimmed = line.trimEnd()
            when {
                trimmed.isBlank() -> flush()
                trimmed.startsWith("#") -> {
                    // treat obsolete entries (#~ msgid/msgstr) as comment lines too
                    comments += trimmed
                }
                trimmed.startsWith("msgid ") -> {
                    inMsgid = true
                    inMsgstr = false
                    msgidLines += trimmed.removePrefix("msgid ")
                }
                trimmed.startsWith("msgstr ") -> {
                    inMsgstr = true
                    inMsgid = false
                    msgstrLines += trimmed.removePrefix("msgstr ")
                }
                trimmed.startsWith("\"") -> {
                    when {
                        inMsgstr -> msgstrLines += trimmed
                        inMsgid -> msgidLines += trimmed
                    }
                }
                // ignore unrecognised lines (msgid_plural, msgstr[n], msgctxt, etc.)
            }
        }
        flush()
        return entries
    }

    internal fun decodeMultilineValue(lines: List<String>): String {
        if (lines.isEmpty()) return ""
        return lines.joinToString("") { decodeString(it) }
    }

    internal fun decodeString(raw: String): String {
        val s = raw.trim()
        if (!s.startsWith("\"") || !s.endsWith("\"")) return s
        val inner = s.substring(1, s.length - 1)
        val sb = StringBuilder()
        var i = 0
        while (i < inner.length) {
            if (inner[i] == '\\' && i + 1 < inner.length) {
                when (inner[i + 1]) {
                    '\\' -> { sb.append('\\'); i += 2 }
                    '"'  -> { sb.append('"');  i += 2 }
                    'n'  -> { sb.append('\n'); i += 2 }
                    't'  -> { sb.append('\t'); i += 2 }
                    'r'  -> { sb.append('\r'); i += 2 }
                    else -> { sb.append(inner[i]); i++ }
                }
            } else {
                sb.append(inner[i])
                i++
            }
        }
        return sb.toString()
    }
}
