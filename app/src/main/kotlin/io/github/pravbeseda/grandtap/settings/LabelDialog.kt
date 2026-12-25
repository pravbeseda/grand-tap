package io.github.pravbeseda.grandtap.settings

import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.pravbeseda.grandtap.R

/** Saves only on the button: a half-typed name must not reach the home screen. */
@Composable
fun LabelDialog(
    label: String,
    onClose: () -> Unit,
    onSave: (String) -> Unit,
) {
    val draft = rememberTextFieldState(label)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.label)) },
        text = {
            OutlinedTextField(
                draft,
                lineLimits = TextFieldLineLimits.SingleLine,
                supportingText = { Text(stringResource(R.string.label_hint)) },
            )
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(android.R.string.cancel)) } },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(draft.text.toString())
                    onClose()
                },
                enabled = draft.text.isNotBlank(),
            ) { Text(stringResource(R.string.save)) }
        },
    )
}
