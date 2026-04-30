package su.some.gettexteditor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import su.some.gettexteditor.R
import su.some.gettexteditor.data.PoEntry

@Composable
fun EntryEditDialog(
    entry: PoEntry,
    pluralCount: Int,
    onConfirmSingular: (newMsgstr: String) -> Unit,
    onConfirmPlural: (newMsgstrPlurals: List<String>) -> Unit,
    onClearFuzzy: () -> Unit,
    onDismiss: () -> Unit
) {
    var editText by remember(entry.msgid, entry.msgctxt) { mutableStateOf(entry.msgstr) }
    val pluralTexts: SnapshotStateList<String>? = remember(entry.msgid, entry.msgctxt) {
        if (entry.isPlural) {
            val forms = entry.msgstrPlurals.toMutableList()
            while (forms.size < pluralCount) forms.add("")
            forms.toMutableStateList()
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_translation)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {

                // Context
                if (entry.msgctxt != null) {
                    Text(
                        text = stringResource(R.string.context_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = entry.msgctxt,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Source (singular)
                Text(
                    text = stringResource(R.string.source_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                SelectionContainer {
                    Text(
                        text = entry.msgid,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Source plural
                if (entry.isPlural && entry.msgidPlural != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.source_plural_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    SelectionContainer {
                        Text(
                            text = entry.msgidPlural,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Fuzzy warning
                if (entry.isFuzzy) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.fuzzy_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(onClick = onClearFuzzy) {
                            Text(stringResource(R.string.clear_fuzzy))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Translation field(s)
                if (entry.isPlural && pluralTexts != null) {
                    pluralTexts.forEachIndexed { i, form ->
                        Text(
                            text = stringResource(R.string.plural_form_label, i),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = form,
                            onValueChange = { pluralTexts[i] = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp),
                            placeholder = { Text(stringResource(R.string.enter_translation)) },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.None),
                            minLines = 2,
                            maxLines = 5
                        )
                        if (i < pluralTexts.lastIndex) Spacer(modifier = Modifier.height(8.dp))
                    }
                } else {
                    Text(
                        text = stringResource(R.string.translation_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 80.dp),
                        placeholder = { Text(stringResource(R.string.enter_translation)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.None),
                        minLines = 3,
                        maxLines = 8
                    )
                }

                // Notes / comments
                if (entry.comments.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.notes_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = entry.comments.joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (entry.isPlural && pluralTexts != null) {
                    onConfirmPlural(pluralTexts.toList())
                } else {
                    onConfirmSingular(editText)
                }
            }) {
                Text(stringResource(R.string.save_file))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
