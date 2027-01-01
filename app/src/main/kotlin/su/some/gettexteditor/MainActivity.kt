package su.some.gettexteditor

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import su.some.gettexteditor.ui.EntryListScreen
import su.some.gettexteditor.ui.FilePickerScreen
import su.some.gettexteditor.ui.theme.GettextEditorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val viewIntentUri = if (intent?.action == Intent.ACTION_VIEW) intent.data else null

        setContent {
            GettextEditorTheme {
                GettextEditorApp(initialUri = viewIntentUri?.toString())
            }
        }
    }
}

@Composable
fun GettextEditorApp(
    vm: FileViewModel = viewModel(),
    initialUri: String? = null
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()

    // Open file passed via ACTION_VIEW intent on first composition
    var handled by rememberSaveable(initialUri) { mutableStateOf(false) }
    LaunchedEffect(initialUri) {
        if (!handled && initialUri != null && uiState.fileUri == null) {
            handled = true
            vm.loadFile(android.net.Uri.parse(initialUri))
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { vm.loadFile(it) }
    }

    if (uiState.fileUri == null && !uiState.isLoading) {
        FilePickerScreen(
            error = uiState.errorMessage?.text(),
            onPickFile = { openDocumentLauncher.launch(arrayOf("*/*")) }
        )
    } else {
        EntryListScreen(
            uiState = uiState,
            onSearch = vm::setSearchQuery,
            onFilter = vm::setStatusFilter,
            onBeginEdit = vm::beginEdit,
            onChangeDraft = vm::changeDraft,
            onConfirmEdit = vm::confirmEdit,
            onCancelEdit = vm::cancelEdit,
            onSave = vm::saveFile,
            onOpenNewFile = { openDocumentLauncher.launch(arrayOf("*/*")) },
            onNavigateBack = vm::clearFile,
            onClearError = vm::clearError,
            onClearSaveSuccess = vm::clearSaveSuccess
        )
    }
}
