package su.some.gettexteditor

import android.content.Intent
import android.net.Uri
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
                GettextEditorApp(initialUri = viewIntentUri)
            }
        }
    }
}

@Composable
fun GettextEditorApp(
    vm: FileViewModel = viewModel(),
    initialUri: Uri? = null
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()

    var handled by rememberSaveable(initialUri) { mutableStateOf(false) }
    LaunchedEffect(initialUri) {
        if (!handled && initialUri != null && uiState.fileUri == null) {
            handled = true
            vm.loadFile(initialUri)
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(vm::loadFile) }
    val pickFile = { openDocumentLauncher.launch(arrayOf("*/*")) }

    if (uiState.fileUri == null && !uiState.isLoading) {
        FilePickerScreen(
            error = uiState.errorMessage?.text(),
            onPickFile = pickFile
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
            onOpenNewFile = pickFile,
            onNavigateBack = vm::clearFile,
            onClearError = vm::clearError,
            onClearSaveSuccess = vm::clearSaveSuccess
        )
    }
}
