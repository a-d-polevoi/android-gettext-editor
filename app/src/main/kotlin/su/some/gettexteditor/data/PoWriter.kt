package su.some.gettexteditor.data

object PoWriter {
    fun write(entries: List<PoEntry>): String = buildString {
        entries.forEachIndexed { index, entry ->
            entry.comments.forEach { appendLine(it) }
            if (entry.isCommentOnly) return@forEachIndexed

            val prefix = if (entry.isObsolete) "#~ " else ""
            entry.msgctxt?.let { writeField(prefix, "msgctxt", it) }
            writeField(prefix, "msgid", entry.msgid)
            if (entry.msgidPlural == null) {
                writeField(prefix, "msgstr", entry.msgstr)
            } else {
                writeField(prefix, "msgid_plural", entry.msgidPlural)
                entry.msgstrPlurals.ifEmpty { listOf("") }.forEachIndexed { i, form ->
                    writeField(prefix, "msgstr[$i]", form)
                }
            }

            if (index < entries.lastIndex) appendLine()
        }
    }

    private fun StringBuilder.writeField(prefix: String, keyword: String, value: String) {
        append(prefix).append(keyword).append(' ')
        if ('\n' in value) appendLine("\"\"").append(prefix)
        append('"')
        value.forEachIndexed { index, ch ->
            when (ch) {
                '\n' -> {
                    append("\\n")
                    if (index < value.lastIndex) appendLine('"').append(prefix).append('"')
                }
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\t' -> append("\\t")
                '\r' -> append("\\r")
                '\u0007' -> append("\\a")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\u000B' -> append("\\v")
                else -> append(ch)
            }
        }
        appendLine('"')
    }
}
