package su.some.gettexteditor.data

object PoWriter {

    fun write(entries: List<PoEntry>): String {
        val sb = StringBuilder()
        entries.forEachIndexed { index, entry ->
            entry.comments.forEach { comment -> sb.appendLine(comment) }

            val msgidEncoded = encodeValue(entry.msgid)
            if (msgidEncoded.size == 1) {
                sb.appendLine("msgid ${msgidEncoded[0]}")
            } else {
                sb.appendLine("msgid ${msgidEncoded[0]}")
                msgidEncoded.drop(1).forEach { sb.appendLine(it) }
            }

            val msgstrEncoded = encodeValue(entry.msgstr)
            if (msgstrEncoded.size == 1) {
                sb.appendLine("msgstr ${msgstrEncoded[0]}")
            } else {
                sb.appendLine("msgstr ${msgstrEncoded[0]}")
                msgstrEncoded.drop(1).forEach { sb.appendLine(it) }
            }

            if (index < entries.size - 1) sb.appendLine()
        }
        return sb.toString()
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
                '\\'  -> sb.append("\\\\")
                '"'   -> sb.append("\\\"")
                '\n'  -> sb.append("\\n")
                '\t'  -> sb.append("\\t")
                '\r'  -> sb.append("\\r")
                else  -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
