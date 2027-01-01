package su.some.gettexteditor.data

data class PoEntry(
    val comments: List<String> = emptyList(),
    val msgctxt: String? = null,
    val msgid: String = "",
    val msgidPlural: String? = null,
    val msgstr: String = "",
    val msgstrPlurals: List<String> = emptyList(),
    val isObsolete: Boolean = false,
    val isCommentOnly: Boolean = false
) {
    val isHeader: Boolean get() = msgid.isEmpty() && msgctxt == null && !isObsolete && !isCommentOnly
    val isPlural: Boolean get() = msgidPlural != null
    val isFuzzy: Boolean get() = comments.any { line ->
        line.startsWith("#,") &&
            line.removePrefix("#,").split(",").any { it.trim() == "fuzzy" }
    }

    fun withoutFuzzy(): PoEntry = copy(comments = comments.mapNotNull { line ->
        if (!line.startsWith("#,")) return@mapNotNull line
        val flags = line.removePrefix("#,").split(",").map { it.trim() }
        if ("fuzzy" !in flags) return@mapNotNull line
        val kept = flags.filter { it.isNotEmpty() && it != "fuzzy" }
        if (kept.isEmpty()) null else "#, " + kept.joinToString(", ")
    })

    val isTranslatable: Boolean get() = !isHeader && !isObsolete && !isCommentOnly

    fun isUntranslated(pluralCount: Int): Boolean = isTranslatable && if (isPlural) {
        msgstrPlurals.size < pluralCount || msgstrPlurals.any { it.isEmpty() }
    } else {
        msgstr.isEmpty()
    }
}

// After confirming an edit, Compose still has the previous snapshot. Never reopen
// the just-confirmed entry, even if it used to be the last untranslated message.
fun List<PoEntry>.nextUntranslated(pluralCount: Int, after: Int? = null): Int? {
    val start = (after ?: -1) + 1
    val count = if (after == null) size else size - 1
    for (offset in 0 until count) {
        val index = (start + offset) % size
        val entry = this[index]
        if (entry.isTranslatable && (entry.isFuzzy || entry.isUntranslated(pluralCount))) return index
    }
    return null
}
