package su.some.gettexteditor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import su.some.gettexteditor.EditorUiState
import su.some.gettexteditor.R
import su.some.gettexteditor.data.PoEntry

private enum class StatusFilter { ALL, UNTRANSLATED, FUZZY }
private enum class DiscardTarget { OPEN_FILE, NAVIGATE_BACK }
private enum class BadgeType { FUZZY, PLURAL, OBSOLETE, CONTEXT }

private fun PoEntry.isUntranslatedEntry(): Boolean =
    !isHeader && !isObsolete && when {
        isPlural -> msgstrPlurals.isEmpty() || msgstrPlurals.all { it.isEmpty() }
        else     -> msgstr.isEmpty()
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryListScreen(
    uiState: EditorUiState,
    onUpdateEntry: (index: Int, newMsgstr: String) -> Unit,
    onUpdateEntryPlurals: (index: Int, newMsgstrPlurals: List<String>) -> Unit,
    onClearFuzzy: (index: Int) -> Unit,
    onSave: () -> Unit,
    onOpenNewFile: () -> Unit,
    onNavigateBack: () -> Unit,
    onClearError: () -> Unit,
    onClearSaveSuccess: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(StatusFilter.ALL) }
    var pendingScrollToIndex by remember { mutableStateOf<Int?>(null) }

    var discardTarget by remember { mutableStateOf<DiscardTarget?>(null) }

    BackHandler(enabled = editingIndex == null && discardTarget == null) {
        if (uiState.isDirty) discardTarget = DiscardTarget.NAVIGATE_BACK
        else onNavigateBack()
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val filteredIndices = remember(searchQuery, statusFilter, uiState.entries) {
        val q = searchQuery.trim().lowercase()
        uiState.entries.mapIndexedNotNull { idx, e ->
            val matchesSearch = q.isEmpty() ||
                e.msgid.lowercase().contains(q) ||
                e.msgstr.lowercase().contains(q) ||
                e.msgstrPlurals.any { it.lowercase().contains(q) }
            val matchesStatus = when (statusFilter) {
                StatusFilter.ALL          -> true
                StatusFilter.UNTRANSLATED -> e.isUntranslatedEntry() && !e.isFuzzy
                StatusFilter.FUZZY        -> e.isFuzzy
            }
            if (matchesSearch && matchesStatus) idx else null
        }
    }

    fun goToNextUntranslated(startAfter: Int? = null) {
        val total = uiState.entries.size
        if (total == 0) return
        val start = if (startAfter != null) startAfter + 1 else 0
        val next = (start until start + total)
            .map { it % total }
            .firstOrNull { idx ->
                val e = uiState.entries[idx]
                !e.isHeader && !e.isObsolete && (e.isUntranslatedEntry() || e.isFuzzy)
            } ?: return

        val posInFiltered = filteredIndices.indexOf(next)
        if (posInFiltered >= 0) {
            coroutineScope.launch { listState.animateScrollToItem(posInFiltered) }
            editingIndex = next
        } else {
            statusFilter = StatusFilter.ALL
            searchQuery = ""
            pendingScrollToIndex = next
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearError()
        }
    }

    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            snackbarHostState.showSnackbar(context.getString(R.string.file_saved))
            onClearSaveSuccess()
        }
    }

    LaunchedEffect(uiState.fileUri) {
        searchQuery = ""
        statusFilter = StatusFilter.ALL
    }

    LaunchedEffect(pendingScrollToIndex, filteredIndices) {
        val target = pendingScrollToIndex ?: return@LaunchedEffect
        val pos = filteredIndices.indexOf(target)
        if (pos >= 0) {
            listState.animateScrollToItem(pos)
            editingIndex = target
            pendingScrollToIndex = null
        }
    }

    val hasNextUntranslated = remember(uiState.entries) {
        uiState.entries.any { !it.isHeader && !it.isObsolete && (it.isUntranslatedEntry() || it.isFuzzy) }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = uiState.fileName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(onClick = {
                            searchExpanded = !searchExpanded
                            if (!searchExpanded) {
                                searchQuery = ""
                                focusManager.clearFocus()
                            }
                        }) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = stringResource(
                                    if (searchExpanded) R.string.search_close else R.string.search_open
                                )
                            )
                        }
                        IconButton(onClick = onSave, enabled = uiState.isDirty && !uiState.isLoading) {
                            Icon(
                                painter = painterResource(R.drawable.ic_save),
                                contentDescription = stringResource(R.string.save_file)
                            )
                        }
                        IconButton(onClick = {
                            if (uiState.isDirty) discardTarget = DiscardTarget.OPEN_FILE
                            else onOpenNewFile()
                        }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_folder_open),
                                contentDescription = stringResource(R.string.open_another_file)
                            )
                        }
                    }
                )
                AnimatedVisibility(visible = searchExpanded) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        placeholder = { Text(stringResource(R.string.search_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = null)
                                }
                            }
                        }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = statusFilter == filter,
                            onClick = { statusFilter = filter },
                            label = {
                                Text(stringResource(when (filter) {
                                    StatusFilter.ALL          -> R.string.filter_all
                                    StatusFilter.UNTRANSLATED -> R.string.filter_untranslated
                                    StatusFilter.FUZZY        -> R.string.filter_fuzzy
                                }))
                            }
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (hasNextUntranslated && !uiState.isLoading) {
                ExtendedFloatingActionButton(
                    onClick = { goToNextUntranslated(startAfter = editingIndex) },
                    icon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) },
                    text = { Text(stringResource(R.string.next_untranslated)) }
                )
            }
        }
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                TranslationProgressHeader(entries = uiState.entries)
                HorizontalDivider()
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                if (filteredIndices.isEmpty() && uiState.entries.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.no_entries_match),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(
                    count = filteredIndices.size,
                    key = { pos -> filteredIndices[pos] }
                ) { pos ->
                    val index = filteredIndices[pos]
                    val entry = uiState.entries[index]
                    val isUntranslated = entry.isUntranslatedEntry()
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
    }

    if (discardTarget != null) {
        AlertDialog(
            onDismissRequest = { discardTarget = null },
            title = { Text(stringResource(R.string.unsaved_changes_title)) },
            text = { Text(stringResource(R.string.unsaved_changes_message)) },
            confirmButton = {
                TextButton(onClick = {
                    val target = discardTarget
                    discardTarget = null
                    when (target) {
                        DiscardTarget.OPEN_FILE -> onOpenNewFile()
                        DiscardTarget.NAVIGATE_BACK -> onNavigateBack()
                        null -> {}
                    }
                }) {
                    Text(stringResource(R.string.discard_changes))
                }
            },
            dismissButton = {
                TextButton(onClick = { discardTarget = null }) {
                    Text(stringResource(R.string.keep_editing))
                }
            }
        )
    }

    editingIndex?.let { idx ->
        val entry = uiState.entries.getOrNull(idx)
        if (entry != null) {
            EntryEditDialog(
                entry = entry,
                pluralCount = uiState.pluralCount,
                onConfirmSingular = { newMsgstr ->
                    val saved = idx
                    onUpdateEntry(idx, newMsgstr)
                    editingIndex = null
                    goToNextUntranslated(startAfter = saved)
                },
                onConfirmPlural = { newPlurals ->
                    val saved = idx
                    onUpdateEntryPlurals(idx, newPlurals)
                    editingIndex = null
                    goToNextUntranslated(startAfter = saved)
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
        val translatedText = stringResource(R.string.progress_translated, translated, total)
        val summary = if (fuzzyCount > 0)
            "$translatedText  ·  ${stringResource(R.string.progress_fuzzy, fuzzyCount)}"
        else
            translatedText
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
    val badges = buildList<Pair<String, BadgeType>> {
        if (entry.isFuzzy)    add(Pair(stringResource(R.string.badge_fuzzy),    BadgeType.FUZZY))
        if (entry.isPlural)   add(Pair(stringResource(R.string.badge_plural),   BadgeType.PLURAL))
        if (entry.isObsolete) add(Pair(stringResource(R.string.badge_obsolete), BadgeType.OBSOLETE))
        entry.msgctxt?.let    { add(Pair("ctx: ${it.take(20)}",                 BadgeType.CONTEXT)) }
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
                        BadgeType.FUZZY    -> MaterialTheme.colorScheme.tertiaryContainer
                        BadgeType.PLURAL   -> MaterialTheme.colorScheme.secondaryContainer
                        BadgeType.OBSOLETE -> MaterialTheme.colorScheme.surfaceVariant
                        BadgeType.CONTEXT  -> MaterialTheme.colorScheme.surfaceVariant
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
