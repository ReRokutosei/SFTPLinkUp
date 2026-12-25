package linkup.tiny.dancer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import linkup.tiny.dancer.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun TextInputDialog(
    show: Boolean,
    title: String,
    initialValue: String,
    label: String = "",
    hint: String? = null,
    singleLine: Boolean = true,
    validator: (String) -> String? = { null },
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTextFieldState(initialValue)
    var errorText by remember(show, initialValue) { mutableStateOf<String?>(null) }

    LaunchedEffect(show, initialValue) {
        if (show) {
            state.edit { replace(0, length, initialValue) }
            errorText = null
        }
    }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect {
            errorText = null
        }
    }

    OverlayDialog(
        show = show,
        title = title,
        summary = hint,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TextField(
                state = state,
                label = label,
                lineLimits = if (singleLine) {
                    TextFieldLineLimits.SingleLine
                } else {
                    TextFieldLineLimits.MultiLine(minHeightInLines = 4, maxHeightInLines = 8)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (singleLine) Modifier else Modifier.heightIn(min = 120.dp)),
            )
            if (errorText != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = errorText.orEmpty(),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(R.string.action_save),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        val current = state.text.toString()
                        val err = validator(current)
                        if (err != null) {
                            errorText = err
                        } else {
                            onSave(current)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
