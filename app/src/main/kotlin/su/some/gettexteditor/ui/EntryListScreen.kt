package su.some.gettexteditor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import su.some.gettexteditor.EditorUiState
import su.some.gettexteditor.R
import su.some.gettexteditor.data.PoEntry
import su.some.gettexteditor.data.nextUnfinished

private enum class StatusFilter { ALL, UNTRANSLATED, FUZZY }
private enum class DiscardTarget { OPEN_FILE, NAVIGATE_BACK }
private enum class BadgeType { FUZZY, PLURAL, OBSOLETE, CONTEXT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryListScreen(
    uiState: EditorUiState,
    onBeginEdit: (Int) -> Unit,
    onChangeDraft: (PoEntry) -> Unit,
    onConfirmEdit: () -> Boolean,
    onCancelEdit: () -> Unit,
    onSave: () -> Unit,
    onOpenNewFile: () -> Unit,
    onNavigateBack: () -> Unit,
    onClearError: () -> Unit,
    onClearSaveSuccess: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(StatusFilter.ALL) }
    var pendingScrollToIndex by remember { mutableStateOf<Int?>(null) }

    var discardTarget by remember { mutableStateOf<DiscardTarget?>(null) }

    BackHandler(enabled = uiState.draft == null && discardTarget == null) {
        if (uiState.isLoading) return@BackHandler
        if (uiState.isDirty) discardTarget = DiscardTarget.NAVIGATE_BACK
        else onNavigateBack()
    }

    val listState = rememberLazyListState()

    val filteredIndices = remember(searchQuery, statusFilter, uiState.entries, uiState.pluralCount) {
        val q = searchQuery.trim().lowercase()
        uiState.entries.mapIndexedNotNull { idx, e ->
            if (e.isCommentOnly) return@mapIndexedNotNull null
            val matchesSearch = q.isEmpty() ||
                e.msgid.lowercase().contains(q) ||
                e.msgidPlural?.lowercase()?.contains(q) == true ||
                e.msgctxt?.lowercase()?.contains(q) == true ||
                e.msgstr.lowercase().contains(q) ||
                e.msgstrPlurals.any { it.lowercase().contains(q) }
            val matchesStatus = when (statusFilter) {
                StatusFilter.ALL          -> true
                StatusFilter.UNTRANSLATED -> e.isUntranslated(uiState.pluralCount) && !e.isFuzzy
                StatusFilter.FUZZY        -> e.isFuzzy
            }
            if (matchesSearch && matchesStatus) idx else null
        }
    }

    fun goToNextUnfinished(startAfter: Int? = null) {
        val next = uiState.entries.nextUnfinished(uiState.pluralCount, startAfter) ?: return
        if (next !in filteredIndices) {
            statusFilter = StatusFilter.ALL
            searchQuery = ""
        }
        pendingScrollToIndex = next
    }

    val errorMessage = uiState.errorMessage?.text()
    LaunchedEffect(errorMessage) {
        errorMessage?.let {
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
            listState.scrollToItem(pos)
            onBeginEdit(target)
            pendingScrollToIndex = null
        }
    }

    val hasNextUnfinished = remember(uiState.entries, uiState.pluralCount) {
        uiState.entries.nextUnfinished(uiState.pluralCount) != null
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
                        IconButton(enabled = !uiState.isLoading, onClick = {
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
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.clear_search))
                                }
                            }
                        }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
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
            if (hasNextUnfinished && !uiState.isLoading) {
                val nextLabel = stringResource(R.string.next_unfinished)
                ExtendedFloatingActionButton(
                    onClick = { goToNextUnfinished() },
                    icon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = nextLabel) },
                    text = { Text(nextLabel) }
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
                TranslationProgressHeader(uiState.entries, uiState.pluralCount)
                HorizontalDivider()
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = if (hasNextUnfinished) 88.dp else 0.dp)
                ) {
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
                        val isUntranslated = entry.isUntranslated(uiState.pluralCount)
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
                                    text = if (entry.isHeader) stringResource(R.string.catalog_header) else entry.msgid,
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
                                onBeginEdit(index)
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
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 400.dp),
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

    uiState.draft?.let { draft ->
        EntryEditDialog(
            entry = draft.entry,
            error = draft.error?.text(),
            onChange = onChangeDraft,
            onConfirm = {
                if (onConfirmEdit() && !draft.entry.isHeader) {
                    goToNextUnfinished(startAfter = draft.index)
                }
            },
            onDismiss = onCancelEdit
        )
    }
}

@Composable
private fun TranslationProgressHeader(entries: List<PoEntry>, pluralCount: Int) {
    val translatableEntries = remember(entries) { entries.filter { it.isTranslatable } }
    val total = translatableEntries.size
    val translated = remember(translatableEntries, pluralCount) {
        translatableEntries.count { !it.isFuzzy && !it.isUntranslated(pluralCount) }
    }
    val fuzzyCount = remember(translatableEntries) { translatableEntries.count { it.isFuzzy } }
    val progress = if (total > 0) translated.toFloat() / total else 0f

    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val translatedText = pluralStringResource(R.plurals.progress_translated, total, translated, total)
        val summary = if (fuzzyCount > 0)
            "$translatedText  ·  ${pluralStringResource(R.plurals.progress_fuzzy, fuzzyCount, fuzzyCount)}"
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

@OptIn(ExperimentalLayoutApi::class)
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
        entry.msgctxt?.let { add(Pair(stringResource(R.string.badge_context, it.take(20)), BadgeType.CONTEXT)) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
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
