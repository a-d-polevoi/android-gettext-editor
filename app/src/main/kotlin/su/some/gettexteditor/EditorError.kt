package su.some.gettexteditor

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import su.some.gettexteditor.data.CatalogException
import su.some.gettexteditor.data.CatalogProblem

// Keep errors language-independent until displayed, including after a locale change.
data class EditorError(@StringRes val message: Int, val line: Int? = null) {
    @Composable
    fun text(): String {
        val detail = stringResource(message)
        return if (line == null) detail else stringResource(R.string.error_line, line, detail)
    }
}

internal fun CatalogException.toEditorError(): EditorError {
    val message = when (problem) {
        CatalogProblem.FILE_TOO_LARGE -> R.string.error_file_too_large
        CatalogProblem.EDIT_TOO_LARGE -> R.string.error_edit_too_large
        CatalogProblem.ENCODING -> R.string.error_encoding
        CatalogProblem.EMPTY_CATALOG -> R.string.error_empty_catalog
        CatalogProblem.TOO_MANY_ENTRIES -> R.string.error_too_many_entries
        CatalogProblem.TOO_MANY_COMMENTS -> R.string.error_too_many_comments
        CatalogProblem.MISSING_ID -> R.string.error_missing_id
        CatalogProblem.EXPECTED_TRANSLATION -> R.string.error_expected_translation
        CatalogProblem.EXPECTED_FORMS -> R.string.error_expected_forms
        CatalogProblem.PLURAL_COUNT -> R.string.error_plural_count
        CatalogProblem.NUL_CHARACTER -> R.string.error_nul_character
        CatalogProblem.SYNTAX -> R.string.error_syntax
        CatalogProblem.QUOTED_STRING -> R.string.error_quoted_string
        CatalogProblem.UNESCAPED_QUOTE -> R.string.error_unescaped_quote
        CatalogProblem.INCOMPLETE_ESCAPE -> R.string.error_incomplete_escape
        CatalogProblem.UNSUPPORTED_ESCAPE -> R.string.error_unsupported_escape
    }
    return EditorError(message, line)
}
