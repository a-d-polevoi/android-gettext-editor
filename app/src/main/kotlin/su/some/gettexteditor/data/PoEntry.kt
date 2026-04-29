package su.some.gettexteditor.data

data class PoEntry(
    val comments: List<String> = emptyList(),
    val msgid: String = "",
    val msgstr: String = "",
    val isHeader: Boolean = msgid.isEmpty()
)
