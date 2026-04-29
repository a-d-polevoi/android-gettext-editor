package su.some.gettexteditor.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import su.some.gettexteditor.EditorUiState
import su.some.gettexteditor.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryListScreen(
    uiState: EditorUiState,
    onUpdateEntry: (index: Int, newMsgstr: String) -> Unit,
    onSave: () -> Unit,
    onOpenNewFile: () -> Unit,
    onClearError: () -> Unit,
    onClearSaveSuccess: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearError()
        }
    }

    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            snackbarHostState.showSnackbar("File saved")
            onClearSaveSuccess()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.fileName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    IconButton(onClick = onSave, enabled = uiState.isDirty && !uiState.isLoading) {
                        Icon(
                            painter = painterResource(R.drawable.ic_save),
                            contentDescription = stringResource(R.string.save_file)
                        )
                    }
                    IconButton(onClick = onOpenNewFile) {
                        Icon(
                            painter = painterResource(R.drawable.ic_folder_open),
                            contentDescription = stringResource(R.string.open_another_file)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(contentPadding = paddingValues) {
                itemsIndexed(uiState.entries) { index, entry ->
                    val isUntranslated = entry.msgstr.isEmpty() && !entry.isHeader
                    ListItem(
                        headlineContent = {
                            Text(
                                text = entry.msgid.ifEmpty { "(header)" },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = {
                            if (entry.msgstr.isNotEmpty()) {
                                Text(
                                    text = entry.msgstr,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.not_translated),
                                    fontStyle = FontStyle.Italic,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.edit_translation)
                            )
                        },
                        colors = if (isUntranslated) {
                            ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                            )
                        } else {
                            ListItemDefaults.colors()
                        },
                        modifier = Modifier.clickable { editingIndex = index }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    editingIndex?.let { idx ->
        val entry = uiState.entries.getOrNull(idx)
        if (entry != null) {
            EntryEditDialog(
                entry = entry,
                onConfirm = { newMsgstr ->
                    onUpdateEntry(idx, newMsgstr)
                    editingIndex = null
                },
                onDismiss = { editingIndex = null }
            )
        }
    }
}
