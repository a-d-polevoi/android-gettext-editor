package su.some.gettexteditor.data

object PoParser {
    // Limit both sparse indices and editor fields allocated from untrusted input.
    private const val MAX_FORMS = 32
    private val FIELD = Regex("""(msgctxt|msgid_plural|msgid|msgstr(?:\[(\d+)])?)\s+(.+)""", RegexOption.DOT_MATCHES_ALL)
    private val PLURAL_COUNT_RE = Regex("""\bnplurals\s*=([^;]*)""")

    fun parse(text: String): List<PoEntry> {
        val entries = mutableListOf<PoEntry>()
        val comments = mutableListOf<String>()
        val fields = mutableMapOf<String, StringBuilder>()
        val forms = mutableMapOf<Int, StringBuilder>()
        var current: StringBuilder? = null
        var obsolete = false

        fun flush() {
            if (fields.isEmpty() && forms.isEmpty()) return
            val id = fields["msgid"] ?: throw CatalogException(CatalogProblem.MISSING_ID)
            val plural = fields["msgid_plural"]
            if (plural == null) {
                if ("msgstr" !in fields || forms.isNotEmpty()) throw CatalogException(CatalogProblem.EXPECTED_TRANSLATION)
            } else {
                if ("msgstr" in fields || forms.isEmpty()) throw CatalogException(CatalogProblem.EXPECTED_FORMS)
            }
            if (entries.size >= 50000) throw CatalogException(CatalogProblem.TOO_MANY_ENTRIES)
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

        if ('\u0000' in text) throw CatalogException(CatalogProblem.NUL_CHARACTER)
        for ((index, raw) in text.removePrefix("\uFEFF").lineSequence().withIndex()) {
            val line = raw.trim()
            if (line.isEmpty()) {
                flush()
                continue
            }
            if (line.startsWith("#") && (!line.startsWith("#~") || line.startsWith("#~|"))) {
                flush()
                if (comments.size >= 10000) throw CatalogException(CatalogProblem.TOO_MANY_COMMENTS, index + 1)
                comments += line
                continue
            }

            val archived = line.startsWith("#~")
            val content = line.removePrefix("#~").trimStart()
            fun syntaxError(): Nothing = throw CatalogException(CatalogProblem.SYNTAX, index + 1)
            if (content.startsWith('"')) {
                if (archived != obsolete) syntaxError()
                (current ?: syntaxError()).append(decodeString(content, index + 1))
                continue
            }

            val match = FIELD.matchEntire(content) ?: syntaxError()
            val (key, number, value) = match.destructured
            // Blank lines between translated messages are optional.
            if (key == "msgctxt" || (key == "msgid" && "msgid" in fields)) flush()
            if (current == null) obsolete = archived
            if (obsolete != archived) syntaxError()
            val target = StringBuilder()
            if (number.isEmpty()) {
                if (fields.put(key, target) != null) syntaxError()
            } else {
                val n = number.toIntOrNull() ?: syntaxError()
                if (n !in 0 until MAX_FORMS || forms.put(n, target) != null) syntaxError()
            }
            current = target.append(decodeString(value, index + 1))
        }
        flush()
        if (comments.isNotEmpty()) entries += PoEntry(comments = comments.toList(), isCommentOnly = true)
        return entries
    }

    internal fun extractPluralCount(entries: List<PoEntry>): Int {
        val header = entries.firstOrNull { it.isHeader }?.msgstr ?: return 2
        val line = header.lineSequence().firstOrNull { it.startsWith("Plural-Forms:", ignoreCase = true) }
            ?: return 2
        val digits = PLURAL_COUNT_RE.find(line)?.groupValues?.get(1)?.trim() ?: return 2
        // Untranslated gettext templates may still have the literal placeholder.
        if (digits == "INTEGER") return 2
        return digits.toIntOrNull()?.takeIf { it in 1..MAX_FORMS }
            ?: throw CatalogException(CatalogProblem.PLURAL_COUNT)
    }

    internal fun decodeString(raw: String, line: Int? = null): String {
        val s = raw.trim()
        if (s.length < 2 || s.first() != '"' || s.last() != '"') {
            throw CatalogException(CatalogProblem.QUOTED_STRING, line)
        }
        val inner = s.substring(1, s.length - 1)
        val sb = StringBuilder()
        var i = 0
        while (i < inner.length) {
            if (inner[i] == '"') throw CatalogException(CatalogProblem.UNESCAPED_QUOTE, line)
            if (inner[i] == '\\') {
                if (i + 1 >= inner.length) throw CatalogException(CatalogProblem.INCOMPLETE_ESCAPE, line)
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
                    else -> throw CatalogException(CatalogProblem.UNSUPPORTED_ESCAPE, line)
                }
            } else {
                sb.append(inner[i])
                i++
            }
        }
        return sb.toString()
    }
}
