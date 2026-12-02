package com.example.detectorulcreeps

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * Fereastra afișată la pornirea aplicației: detecția nu este sigură 100%. Textul este în resurse
 * (`disclaimer_title`, `disclaimer_text`), în toate limbile aplicației. Se închide doar cu butonul „Am înțeles”.
 */
@Composable
fun DisclaimerDialog(onAccept: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.disclaimer_title)) },
        text = { Text(stringResource(R.string.disclaimer_text)) },
        confirmButton = { TextButton(onClick = onAccept) { Text(stringResource(R.string.disclaimer_ok)) } },
    )
}
