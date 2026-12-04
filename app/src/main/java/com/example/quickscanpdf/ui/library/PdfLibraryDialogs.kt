package com.example.quickscanpdf.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.quickscanpdf.R
import com.example.quickscanpdf.data.PdfDocument
import com.example.quickscanpdf.data.PdfFormatters

@Composable
fun SaveScanDialog(
    pendingScan: PendingScan,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var fileName by rememberSaveable(pendingScan.suggestedName) {
        mutableStateOf(pendingScan.suggestedName)
    }
    var showError by rememberSaveable { mutableStateOf(false) }

    val submit = {
        if (PdfFormatters.sanitizeBaseName(fileName).isEmpty()) {
            showError = true
        } else {
            onConfirm(fileName)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.dialog_save_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                val pagesLabel = if (pendingScan.pageCount == 1) {
                    stringResource(R.string.page_count_singular, 1)
                } else {
                    stringResource(R.string.page_count_plural, pendingScan.pageCount)
                }
                Text(
                    text = "PDF listo ($pagesLabel). Elige un nombre para guardarlo:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = fileName,
                    onValueChange = {
                        fileName = it
                        if (showError) showError = false
                    },
                    label = { Text(text = stringResource(R.string.dialog_save_label)) },
                    suffix = { Text(text = ".pdf") },
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) {
                        { Text(text = stringResource(R.string.error_empty_name)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = submit) {
                Text(text = stringResource(R.string.dialog_save_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.dialog_cancel))
            }
        },
    )
}

@Composable
fun RenameDocumentDialog(
    document: PdfDocument,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var newName by rememberSaveable(document.file.absolutePath) {
        mutableStateOf(document.displayName)
    }
    var showError by rememberSaveable { mutableStateOf(false) }

    val submit = {
        if (PdfFormatters.sanitizeBaseName(newName).isEmpty()) {
            showError = true
        } else {
            onConfirm(newName)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.dialog_rename_title)) },
        text = {
            OutlinedTextField(
                value = newName,
                onValueChange = {
                    newName = it
                    if (showError) showError = false
                },
                label = { Text(text = stringResource(R.string.dialog_save_label)) },
                suffix = { Text(text = ".pdf") },
                singleLine = true,
                isError = showError,
                supportingText = if (showError) {
                    { Text(text = stringResource(R.string.error_empty_name)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = submit) {
                Text(text = stringResource(R.string.dialog_rename_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.dialog_cancel))
            }
        },
    )
}

@Composable
fun DeleteDocumentDialog(
    document: PdfDocument,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.dialog_delete_title)) },
        text = {
            Text(
                text = stringResource(R.string.dialog_delete_message, document.displayName),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(text = stringResource(R.string.dialog_delete_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.dialog_cancel))
            }
        },
    )
}
