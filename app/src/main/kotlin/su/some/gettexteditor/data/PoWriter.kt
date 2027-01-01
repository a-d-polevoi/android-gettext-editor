package su.some.gettexteditor.data

object PoWriter {

    fun write(entries: List<PoEntry>): String {
        val sb = StringBuilder()
        entries.forEachIndexed { index, entry ->
            // Comments are always written as-is (they already carry their own prefix: #, #., #:, #,, #~)
            entry.comments.forEach { comment -> sb.appendLine(comment) }
            if (entry.isCommentOnly) return@forEachIndexed

            val p = if (entry.isObsolete) "#~ " else ""

            entry.msgctxt?.let { writeField(sb, "msgctxt", it, p) }
            writeField(sb, "msgid", entry.msgid, p)
            entry.msgidPlural?.let { writeField(sb, "msgid_plural", it, p) }

            if (entry.isPlural) {
                if (entry.msgstrPlurals.isEmpty()) {
                    sb.appendLine("${p}msgstr[0] \"\"")
                } else {
                    entry.msgstrPlurals.forEachIndexed { i, form ->
                        writeField(sb, "msgstr[$i]", form, p)
                    }
                }
            } else {
                writeField(sb, "msgstr", entry.msgstr, p)
            }

            if (index < entries.size - 1) sb.appendLine()
        }
        return sb.toString()
    }

    private fun writeField(sb: StringBuilder, keyword: String, value: String, prefix: String) {
        val encoded = encodeValue(value)
        sb.appendLine("$prefix$keyword ${encoded[0]}")
        encoded.drop(1).forEach { sb.appendLine("$prefix$it") }
    }

    internal fun encodeValue(value: String): List<String> {
        if (!value.contains('\n')) {
            return listOf("\"${escapeString(value)}\"")
        }
        val lines = mutableListOf<String>()
        lines += "\"\""
        val parts = value.split('\n')
        parts.forEachIndexed { index, part ->
            // the split produces an empty trailing segment after a final \n — skip it
            if (index == parts.size - 1 && part.isEmpty()) return@forEachIndexed
            val segment = if (index < parts.size - 1) "$part\n" else part
            lines += "\"${escapeString(segment)}\""
        }
        return lines
    }

    internal fun escapeString(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw) {
            when (ch) {
                '\\'     -> sb.append("\\\\")
                '"'      -> sb.append("\\\"")
                '\n'     -> sb.append("\\n")
                '\t'     -> sb.append("\\t")
                '\r'     -> sb.append("\\r")
                '\u0007' -> sb.append("\\a")
                '\b'     -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\u000B' -> sb.append("\\v")
                else     -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
