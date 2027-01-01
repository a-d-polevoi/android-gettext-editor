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
}
