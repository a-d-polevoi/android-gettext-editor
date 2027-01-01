package su.some.gettexteditor

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import su.some.gettexteditor.data.CatalogException
import su.some.gettexteditor.data.CatalogIO
import su.some.gettexteditor.data.PoEntry
import su.some.gettexteditor.data.PoParser

data class EditDraft(val index: Int, val entry: PoEntry, val error: EditorError? = null)

enum class StatusFilter { ALL, UNTRANSLATED, FUZZY }

data class EditorUiState(
    val searchQuery: String? = null, // null when the search field is closed
    val statusFilter: StatusFilter = StatusFilter.ALL,
    val draft: EditDraft? = null,
    val fileUri: Uri? = null,
    val fileName: String = "",
    val entries: List<PoEntry> = emptyList(),
    val isDirty: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: EditorError? = null,
    val saveSuccess: Boolean = false,
    val pluralCount: Int = 2
)

class FileViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    fun loadFile(uri: Uri) {
        if (_uiState.value.isLoading) return
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            _uiState.update { it.copy(errorMessage = EditorError(R.string.error_provider)) }
            return
        }
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val entries = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.use(CatalogIO::read) ?: throw java.io.IOException()
                }
                // Content URIs have lastPathSegment like "primary:Downloads/file.po"; take the part after the last '/'
                val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: uri.toString()
                val pluralCount = PoParser.extractPluralCount(entries)
                _uiState.update {
                    EditorUiState(
                        fileUri = uri,
                        fileName = fileName,
                        entries = entries,
                        isDirty = false,
                        isLoading = false,
                        pluralCount = pluralCount
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = when (e) {
                    is CatalogException -> e.toEditorError()
                    is SecurityException -> EditorError(R.string.error_loading_access)
                    else -> EditorError(R.string.error_loading)
                }
                _uiState.update { it.copy(isLoading = false, errorMessage = message) }
            }
        }
    }

    fun setSearchQuery(query: String?) = _uiState.update { it.copy(searchQuery = query) }

    fun setStatusFilter(filter: StatusFilter) = _uiState.update { it.copy(statusFilter = filter) }

    fun beginEdit(index: Int) {
        _uiState.update { state ->
            val entry = state.entries.getOrNull(index) ?: return@update state
            if (state.isLoading || entry.isCommentOnly || entry.isObsolete) return@update state
            val padded = if (entry.isPlural && entry.msgstrPlurals.size < state.pluralCount) {
                entry.copy(msgstrPlurals = List(state.pluralCount) { entry.msgstrPlurals.getOrNull(it).orEmpty() })
            } else entry
            state.copy(draft = EditDraft(index, padded))
        }
    }

    fun changeDraft(entry: PoEntry) {
        _uiState.update { it.copy(draft = it.draft?.copy(entry = entry, error = null)) }
    }

    fun cancelEdit() = _uiState.update { it.copy(draft = null) }

    fun confirmEdit(): Boolean {
        val state = _uiState.value
        val draft = state.draft ?: return false
        val count = try {
            CatalogIO.validateTranslation(draft.entry)
            if (draft.entry.isHeader) {
                CatalogIO.validateHeader(draft.entry.msgstr)
                PoParser.extractPluralCount(listOf(draft.entry))
            } else state.pluralCount
        } catch (e: CatalogException) {
            _uiState.value = state.copy(draft = draft.copy(error = e.toEditorError()))
            return false
        }
        val updated = state.entries.toMutableList()
        val previous = updated.set(draft.index, draft.entry)
        _uiState.value = state.copy(
            entries = updated, draft = null, pluralCount = count,
            isDirty = state.isDirty || previous != draft.entry
        )
        return true
    }

    fun saveFile() {
        val state = _uiState.value
        val uri = state.fileUri ?: return
        if (state.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.Default) { CatalogIO.encode(state.entries) }
                withContext(Dispatchers.IO) {
                    // "wt" = write + truncate; critical to avoid stale bytes at end of file
                    getApplication<Application>().contentResolver
                        .openOutputStream(uri, "wt")
                        ?.use { it.write(bytes) }
                        ?: throw java.io.IOException()
                }
                _uiState.update { it.copy(isLoading = false, isDirty = false, saveSuccess = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = when (e) {
                    is CatalogException -> e.toEditorError()
                    is SecurityException -> EditorError(R.string.error_saving_access)
                    else -> EditorError(R.string.error_saving)
                }
                _uiState.update { it.copy(isLoading = false, errorMessage = message) }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(errorMessage = null) }

    fun clearSaveSuccess() = _uiState.update { it.copy(saveSuccess = false) }

    fun clearFile() = _uiState.update { EditorUiState() }

}
