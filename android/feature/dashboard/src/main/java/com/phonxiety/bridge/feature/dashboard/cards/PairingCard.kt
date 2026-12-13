package com.phonxiety.bridge.feature.dashboard.cards

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.phonxiety.bridge.designsystem.component.ListRow
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.feature.dashboard.R

/**
 * The pairing section and its confirmation. The confirmation is a value of the screen's state —
 * the caller's, not a `remember` here — so a rotation keeps the question open instead of dropping
 * it.
 */
@Composable
internal fun PairingSection(
    inCall: Boolean,
    confirming: Boolean,
    onOpenSetup: () -> Unit,
    onRequestUnpair: () -> Unit,
    onDismissUnpair: () -> Unit,
    onConfirmUnpair: () -> Unit
) {
    Section(
        title = stringResource(R.string.dashboard_pairing_title),
        subtitle = stringResource(R.string.dashboard_pairing_text)
    ) {
        ListRow(
            headline = stringResource(R.string.dashboard_pair_another),
            onClick = onOpenSetup
        )
        TextButton(
            onClick = onRequestUnpair,
            enabled = !inCall,
            colors = ButtonDefaults.textButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Text(stringResource(R.string.dashboard_unpair))
        }
        if (inCall) {
            Text(
                text = stringResource(R.string.dashboard_unpair_blocked),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = onDismissUnpair,
            title = { Text(stringResource(R.string.dashboard_unpair_title)) },
            text = { Text(stringResource(R.string.dashboard_unpair_body)) },
            confirmButton = {
                TextButton(onClick = onConfirmUnpair) {
                    Text(stringResource(R.string.dashboard_unpair))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissUnpair) {
                    Text(stringResource(R.string.dashboard_cancel))
                }
            }
        )
    }
}
