package su.some.gettexteditor.data

internal enum class CatalogProblem {
    FILE_TOO_LARGE, EDIT_TOO_LARGE, ENCODING, EMPTY_CATALOG, TOO_MANY_ENTRIES,
    TOO_MANY_COMMENTS, MISSING_ID, EXPECTED_TRANSLATION, EXPECTED_FORMS,
    PLURAL_COUNT, NUL_CHARACTER, SYNTAX, QUOTED_STRING, UNESCAPED_QUOTE,
    INCOMPLETE_ESCAPE, UNSUPPORTED_ESCAPE
}

internal class CatalogException(val problem: CatalogProblem, val line: Int? = null) :
    IllegalArgumentException(problem.name)
