package su.some.gettexteditor.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import su.some.gettexteditor.EditorUiState
import su.some.gettexteditor.R
import su.some.gettexteditor.data.PoEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryListScreen(
    uiState: EditorUiState,
    onUpdateEntry: (index: Int, newMsgstr: String) -> Unit,
    onUpdateEntryPlurals: (index: Int, newMsgstrPlurals: List<String>) -> Unit,
    onClearFuzzy: (index: Int) -> Unit,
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
                item {
                    TranslationProgressHeader(entries = uiState.entries)
                    HorizontalDivider()
                }
                itemsIndexed(uiState.entries) { index, entry ->
                    val isUntranslated = !entry.isHeader && !entry.isObsolete && when {
                        entry.isPlural -> entry.msgstrPlurals.isEmpty() ||
                            entry.msgstrPlurals.all { it.isEmpty() }
                        else -> entry.msgstr.isEmpty()
                    }
                    val translationPreview = when {
                        entry.isPlural -> entry.msgstrPlurals.firstOrNull { it.isNotEmpty() }
                        else -> entry.msgstr.ifEmpty { null }
                    }
                    val statusIcon: (@Composable () -> Unit)? = when {
                        entry.isHeader || entry.isObsolete -> null
                        entry.isFuzzy -> ({
                            Icon(
                                painter = painterResource(R.drawable.ic_warning),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        })
                        isUntranslated -> ({
                            Icon(
                                painter = painterResource(R.drawable.ic_radio_button_unchecked),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        })
                        else -> ({
                            Icon(
                                painter = painterResource(R.drawable.ic_check_circle),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        })
                    }
                    ListItem(
                        headlineContent = {
                            Text(
                                text = entry.msgid.ifEmpty { "(header)" },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingContent = statusIcon,
                        supportingContent = {
                            EntryListSupportingContent(
                                entry = entry,
                                translationPreview = translationPreview,
                                isUntranslated = isUntranslated
                            )
                        },
                        trailingContent = if (!entry.isObsolete) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = stringResource(R.string.edit_translation)
                                )
                            }
                        } else null,
                        colors = if (isUntranslated) {
                            ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                            )
                        } else {
                            ListItemDefaults.colors()
                        },
                        modifier = Modifier.clickable(enabled = !entry.isObsolete) {
                            editingIndex = index
                        }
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
                pluralCount = uiState.pluralCount,
                onConfirmSingular = { newMsgstr ->
                    onUpdateEntry(idx, newMsgstr)
                    editingIndex = null
                },
                onConfirmPlural = { newPlurals ->
                    onUpdateEntryPlurals(idx, newPlurals)
                    editingIndex = null
                },
                onClearFuzzy = { onClearFuzzy(idx) },
                onDismiss = { editingIndex = null }
            )
        }
    }
}

@Composable
private fun TranslationProgressHeader(entries: List<PoEntry>) {
    val translatableEntries = entries.filter { !it.isHeader && !it.isObsolete }
    val total = translatableEntries.size
    val translated = translatableEntries.count { entry ->
        if (entry.isPlural) entry.msgstrPlurals.any { it.isNotEmpty() }
        else entry.msgstr.isNotEmpty()
    }
    val fuzzyCount = translatableEntries.count { it.isFuzzy }
    val progress = if (total > 0) translated.toFloat() / total else 0f

    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val summary = buildString {
            append("$translated / $total translated")
            if (fuzzyCount > 0) append("  ·  $fuzzyCount fuzzy")
        }
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EntryListSupportingContent(
    entry: PoEntry,
    translationPreview: String?,
    isUntranslated: Boolean
) {
    val badges = buildList {
        if (entry.isFuzzy) add(Pair(stringResource(R.string.badge_fuzzy), 0))   // 0 = fuzzy
        if (entry.isPlural) add(Pair(stringResource(R.string.badge_plural), 1))
        if (entry.isObsolete) add(Pair(stringResource(R.string.badge_obsolete), 2))
        entry.msgctxt?.let { add(Pair("ctx: ${it.take(20)}", 3)) }
    }

    if (translationPreview != null) {
        Text(
            text = translationPreview,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall
        )
    } else if (isUntranslated) {
        Text(
            text = stringResource(R.string.not_translated),
            fontStyle = FontStyle.Italic,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (badges.isNotEmpty()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.paddingFromBaseline(top = 8.dp)
        ) {
            badges.forEach { (label, type) ->
                EntryBadge(
                    text = label,
                    containerColor = when (type) {
                        0 -> MaterialTheme.colorScheme.tertiaryContainer
                        1 -> MaterialTheme.colorScheme.secondaryContainer
                        2 -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun EntryBadge(text: String, containerColor: Color) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
