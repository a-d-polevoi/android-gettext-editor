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
import su.some.gettexteditor.data.CatalogIO
import su.some.gettexteditor.data.PoEntry
import su.some.gettexteditor.data.PoParser

data class EditorUiState(
    val fileUri: Uri? = null,
    val fileName: String = "",
    val entries: List<PoEntry> = emptyList(),
    val isDirty: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val saveSuccess: Boolean = false,
    val pluralCount: Int = 2
)

class FileViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    fun loadFile(uri: Uri) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                require(uri.scheme == ContentResolver.SCHEME_CONTENT) { "Select a document from a file provider" }
                val entries = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.use(CatalogIO::read) ?: error("Cannot open file")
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
                val message = getApplication<Application>().getString(
                    R.string.error_loading, e.message ?: "Unknown error"
                )
                _uiState.update { it.copy(isLoading = false, errorMessage = message) }
            }
        }
    }

    fun updateEntry(index: Int, newMsgstr: String) {
        _uiState.update { state ->
            val updated = state.entries.toMutableList()
            if (index !in updated.indices) return@update state
            updated[index] = updated[index].copy(msgstr = newMsgstr)
            state.copy(entries = updated, isDirty = true)
        }
    }

    fun updateEntryPlurals(index: Int, newMsgstrPlurals: List<String>) {
        _uiState.update { state ->
            val updated = state.entries.toMutableList()
            if (index !in updated.indices) return@update state
            updated[index] = updated[index].copy(msgstrPlurals = newMsgstrPlurals)
            state.copy(entries = updated, isDirty = true)
        }
    }

    fun clearFuzzy(index: Int) {
        _uiState.update { state ->
            val updated = state.entries.toMutableList()
            if (index !in updated.indices) return@update state
            val entry = updated[index]
            val newComments = entry.comments.mapNotNull { line ->
                if (line.startsWith("#,")) {
                    val tokens = line.removePrefix("#,").split(",")
                        .map { it.trim() }.filter { it.isNotEmpty() && it != "fuzzy" }
                    if (tokens.isEmpty()) null else "#, ${tokens.joinToString(", ")}"
                } else line
            }
            updated[index] = entry.copy(comments = newComments)
            state.copy(entries = updated, isDirty = true)
        }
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
                        ?: error("Cannot open file for writing")
                }
                _uiState.update { it.copy(isLoading = false, isDirty = false, saveSuccess = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = getApplication<Application>().getString(
                    R.string.error_saving, e.message ?: "Unknown error"
                )
                _uiState.update { it.copy(isLoading = false, errorMessage = message) }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(errorMessage = null) }

    fun clearSaveSuccess() = _uiState.update { it.copy(saveSuccess = false) }

    fun clearFile() = _uiState.update { EditorUiState() }

}
