package su.some.gettexteditor.data

object PoParser {
    // Limit both sparse indices and editor fields allocated from untrusted input.
    private const val MAX_FORMS = 32
    private val FIELD = Regex("""(msgctxt|msgid_plural|msgid|msgstr(?:\[(\d+)])?)\s+(.+)""")
    private val PLURAL_COUNT_RE = Regex("""\bnplurals\s*=\s*(\d+)""")

    fun parse(text: String): List<PoEntry> {
        val entries = mutableListOf<PoEntry>()
        val comments = mutableListOf<String>()
        val fields = mutableMapOf<String, StringBuilder>()
        val forms = mutableMapOf<Int, StringBuilder>()
        var current: StringBuilder? = null
        var obsolete = false

        fun flush() {
            if (fields.isEmpty() && forms.isEmpty()) return
            val id = requireNotNull(fields["msgid"]) { "Missing msgid" }
            val plural = fields["msgid_plural"]
            if (plural == null) {
                require("msgstr" in fields && forms.isEmpty()) { "Expected a single msgstr" }
            } else {
                require("msgstr" !in fields && forms.isNotEmpty()) { "Expected indexed plural forms" }
            }
            require(entries.size < 50000) { "Catalog exceeds 50,000 entries" }
            entries += PoEntry(
                comments = comments.toList(),
                msgctxt = fields["msgctxt"]?.toString(),
                msgid = id.toString(),
                msgidPlural = plural?.toString(),
                msgstr = fields["msgstr"]?.toString().orEmpty(),
                msgstrPlurals = List((forms.keys.maxOrNull() ?: -1) + 1) { forms[it]?.toString().orEmpty() },
                isObsolete = obsolete
            )
            fields.clear()
            forms.clear()
            comments.clear()
            current = null
        }

        require('\u0000' !in text) { "Invalid NUL in gettext file" }
        for ((index, raw) in text.removePrefix("\uFEFF").lineSequence().withIndex()) {
            val line = raw.trim()
            if (line.isEmpty()) {
                flush()
                continue
            }
            if (line.startsWith("#") && (!line.startsWith("#~") || line.startsWith("#~|"))) {
                flush()
                require(comments.size < 10000) { "Too many comments for one message" }
                comments += line
                continue
            }

            val archived = line.startsWith("#~")
            val content = line.removePrefix("#~").trimStart()
            val error = "Invalid or unsupported PO syntax on line " + (index + 1)
            if (content.startsWith('"')) {
                require(archived == obsolete) { error }
                requireNotNull(current) { error }.append(decodeString(content))
                continue
            }

            val match = requireNotNull(FIELD.matchEntire(content)) { error }
            val (key, number, value) = match.destructured
            // Blank lines between translated messages are optional.
            if (key == "msgctxt" || (key == "msgid" && "msgid" in fields)) flush()
            if (current == null) obsolete = archived
            require(obsolete == archived) { error }
            val target = StringBuilder()
            if (number.isEmpty()) {
                require(fields.put(key, target) == null) { error }
            } else {
                val n = requireNotNull(number.toIntOrNull()) { error }
                require(n in 0 until MAX_FORMS && forms.put(n, target) == null) { error }
            }
            current = target.append(decodeString(value))
        }
        flush()
        if (comments.isNotEmpty()) entries += PoEntry(comments = comments.toList(), isCommentOnly = true)
        return entries
    }

    internal fun extractPluralCount(entries: List<PoEntry>): Int {
        val header = entries.firstOrNull { it.isHeader }?.msgstr ?: return 2
        val line = header.lineSequence().firstOrNull { it.startsWith("Plural-Forms:", ignoreCase = true) }
            ?: return 2
        val digits = PLURAL_COUNT_RE.find(line)?.groupValues?.get(1) ?: return 2
        return requireNotNull(digits.toIntOrNull()?.takeIf { it in 1..MAX_FORMS }) {
            "Unsupported number of plural forms"
        }
    }

    internal fun decodeString(raw: String): String {
        val s = raw.trim()
        require(s.length >= 2 && s.first() == '"' && s.last() == '"') { "Expected a quoted PO string" }
        val inner = s.substring(1, s.length - 1)
        val sb = StringBuilder()
        var i = 0
        while (i < inner.length) {
            require(inner[i] != '"') { "Unescaped quote in PO string" }
            if (inner[i] == '\\') {
                require(i + 1 < inner.length) { "Incomplete PO escape" }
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
                    else -> throw IllegalArgumentException("Unsupported PO escape sequence")
                }
            } else {
                sb.append(inner[i])
                i++
            }
        }
        return sb.toString()
    }
}
