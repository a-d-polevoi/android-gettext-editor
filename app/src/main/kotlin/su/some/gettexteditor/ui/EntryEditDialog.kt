package su.some.gettexteditor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import su.some.gettexteditor.R
import su.some.gettexteditor.data.PoEntry

@Composable
fun EntryEditDialog(
    entry: PoEntry,
    error: String?,
    onChange: (PoEntry) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 400.dp),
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
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(onClick = { onChange(entry.withoutFuzzy()) }) {
                            Text(stringResource(R.string.clear_fuzzy))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Translation field(s)
                if (entry.isPlural) {
                    entry.msgstrPlurals.forEachIndexed { i, form ->
                        Text(
                            text = stringResource(R.string.plural_form_label, i),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = form,
                            onValueChange = { value ->
                                val forms = entry.msgstrPlurals.toMutableList()
                                forms[i] = value
                                onChange(entry.copy(msgstrPlurals = forms))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp),
                            placeholder = { Text(stringResource(R.string.enter_translation)) },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.None),
                            minLines = 2,
                            maxLines = 5
                        )
                        if (i < entry.msgstrPlurals.lastIndex) Spacer(modifier = Modifier.height(8.dp))
                    }
                    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                } else {
                    Text(
                        text = stringResource(R.string.translation_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = entry.msgstr,
                        onValueChange = { onChange(entry.copy(msgstr = it)) },
                        isError = error != null,
                        supportingText = error?.let { { Text(it) } },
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
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.apply_edit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
