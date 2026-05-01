package su.some.gettexteditor.data

object PoParser {

    private enum class ParseField { NONE, MSGCTXT, MSGID, MSGID_PLURAL, MSGSTR, MSGSTR_N }

    private val MSGSTR_N_RE = Regex("""^msgstr\[(\d+)] (.*)""")
    private val PLURAL_COUNT_RE = Regex("""nplurals\s*=\s*(\d+)""")

    fun parse(text: String): List<PoEntry> {
        val entries = mutableListOf<PoEntry>()
        val lines = text.lines()

        var comments = mutableListOf<String>()
        var msgctxtLines = mutableListOf<String>()
        var msgidLines = mutableListOf<String>()
        var msgidPluralLines = mutableListOf<String>()
        var msgstrLines = mutableListOf<String>()
        val msgstrPluralLines = mutableMapOf<Int, MutableList<String>>()
        var currentField = ParseField.NONE
        var currentPluralIndex = 0
        var isObsolete = false

        fun flush() {
            val hasContent = msgctxtLines.isNotEmpty() || msgidLines.isNotEmpty() ||
                msgstrLines.isNotEmpty() || msgstrPluralLines.isNotEmpty() || comments.isNotEmpty()
            if (!hasContent) return

            val msgctxt = if (msgctxtLines.isEmpty()) null else decodeMultilineValue(msgctxtLines)
            val msgid = decodeMultilineValue(msgidLines)
            val msgidPlural = if (msgidPluralLines.isEmpty()) null else decodeMultilineValue(msgidPluralLines)

            val entry = if (msgidPluralLines.isNotEmpty()) {
                val plurals = (0 until msgstrPluralLines.size)
                    .map { i -> decodeMultilineValue(msgstrPluralLines[i] ?: mutableListOf()) }
                PoEntry(
                    comments = comments.toList(),
                    msgctxt = msgctxt,
                    msgid = msgid,
                    msgidPlural = msgidPlural,
                    msgstr = "",
                    msgstrPlurals = plurals,
                    isObsolete = isObsolete
                )
            } else {
                PoEntry(
                    comments = comments.toList(),
                    msgctxt = msgctxt,
                    msgid = msgid,
                    msgstr = decodeMultilineValue(msgstrLines),
                    isObsolete = isObsolete
                )
            }
            entries += entry

            comments = mutableListOf()
            msgctxtLines = mutableListOf()
            msgidLines = mutableListOf()
            msgidPluralLines = mutableListOf()
            msgstrLines = mutableListOf()
            msgstrPluralLines.clear()
            currentField = ParseField.NONE
            currentPluralIndex = 0
            isObsolete = false
        }

        fun dispatchContentLine(line: String) {
            when {
                line.startsWith("msgctxt ") -> {
                    currentField = ParseField.MSGCTXT
                    msgctxtLines += line.removePrefix("msgctxt ")
                }
                line.startsWith("msgid_plural ") -> {
                    currentField = ParseField.MSGID_PLURAL
                    msgidPluralLines += line.removePrefix("msgid_plural ")
                }
                line.startsWith("msgid ") -> {
                    currentField = ParseField.MSGID
                    msgidLines += line.removePrefix("msgid ")
                }
                line.startsWith("msgstr ") -> {
                    currentField = ParseField.MSGSTR
                    msgstrLines += line.removePrefix("msgstr ")
                }
                line.startsWith("\"") -> when (currentField) {
                    ParseField.MSGCTXT      -> msgctxtLines += line
                    ParseField.MSGID        -> msgidLines += line
                    ParseField.MSGID_PLURAL -> msgidPluralLines += line
                    ParseField.MSGSTR       -> msgstrLines += line
                    ParseField.MSGSTR_N     -> msgstrPluralLines.getOrPut(currentPluralIndex) { mutableListOf() } += line
                    ParseField.NONE         -> {}
                }
                else -> {
                    val m = MSGSTR_N_RE.matchEntire(line)
                    if (m != null) {
                        currentPluralIndex = m.groupValues[1].toInt()
                        currentField = ParseField.MSGSTR_N
                        msgstrPluralLines.getOrPut(currentPluralIndex) { mutableListOf() } += m.groupValues[2]
                    }
                    // else: unknown keyword — silently ignore
                }
            }
        }

        for (line in lines) {
            val trimmed = line.trimEnd()
            when {
                trimmed.isBlank() -> flush()

                trimmed.startsWith("#~") -> {
                    // Strip the "#~ " (or "#~") prefix and dispatch the inner content.
                    // This makes msgid/msgstr/continuation lines inside an obsolete block
                    // parse into real PoEntry fields rather than getting swallowed as comments.
                    isObsolete = true
                    val inner = when {
                        trimmed.length > 3 && trimmed[2] == ' ' -> trimmed.substring(3)
                        trimmed.length > 2 -> trimmed.substring(2)
                        else -> ""
                    }
                    if (inner.isNotEmpty()) dispatchContentLine(inner)
                }

                trimmed.startsWith("#") -> comments += trimmed

                else -> dispatchContentLine(trimmed)
            }
        }
        flush()
        return entries
    }

    internal fun decodeMultilineValue(lines: List<String>): String {
        if (lines.isEmpty()) return ""
        return lines.joinToString("") { decodeString(it) }
    }

    internal fun extractPluralCount(entries: List<PoEntry>): Int {
        val headerMsgstr = entries.firstOrNull { it.isHeader }?.msgstr ?: return 2
        val line = headerMsgstr.lines().firstOrNull { it.startsWith("Plural-Forms:") } ?: return 2
        return PLURAL_COUNT_RE.find(line)?.groupValues?.get(1)?.toIntOrNull() ?: 2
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
                    '\\' -> { sb.append('\\');       i += 2 }
                    '"'  -> { sb.append('"');         i += 2 }
                    'n'  -> { sb.append('\n');        i += 2 }
                    't'  -> { sb.append('\t');        i += 2 }
                    'r'  -> { sb.append('\r');        i += 2 }
                    'a'  -> { sb.append('\u0007');    i += 2 }
                    'b'  -> { sb.append('\b');        i += 2 }
                    'f'  -> { sb.append('\u000C');    i += 2 }
                    'v'  -> { sb.append('\u000B');    i += 2 }
                    else -> { sb.append(inner[i]);   i++ }
                }
            } else {
                sb.append(inner[i])
                i++
            }
        }
        return sb.toString()
    }
}
