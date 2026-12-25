package com.example.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.LocalFolioPalette

@Composable
fun MissingDocumentDialog(
    docName: String,
    onRelocate: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalFolioPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(
                text = stringResource(R.string.missing_doc_title),
                color = palette.ink
            )
        },
        text = {
            Text(
                text = stringResource(R.string.missing_doc_message, docName),
                color = palette.inkMuted
            )
        },
        dismissButton = {
            TextButton(
                onClick = onRemove,
                modifier = Modifier.testTag("missing_doc_remove_button")
            ) {
                Text(
                    text = stringResource(R.string.missing_doc_remove),
                    color = palette.danger
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onRelocate,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.canvas
                ),
                modifier = Modifier.testTag("missing_doc_relocate_button")
            ) {
                Text(stringResource(R.string.missing_doc_relocate))
            }
        }
    )
}
