package com.phonxiety.bridge.feature.settings

import android.text.format.DateFormat
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.designsystem.component.ListRow
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.StatusLabel
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.designsystem.component.ToggleRow
import java.util.Date

/** Auto-tune: the switch, a manual check, and every change it made with a way back. */
@Composable
internal fun AutoTunePage(autoTune: AutoTuneUi, callbacks: SettingsCallbacks) {
    ToggleRow(
        title = stringResource(R.string.settings_autotune_toggle_title),
        detail = stringResource(R.string.settings_autotune_toggle_detail),
        checked = autoTune.enabled,
        onCheckedChange = callbacks.onAutoTune,
        modifier = Modifier.padding(vertical = 8.dp)
    )
    if (!autoTune.enabled) return
    val context = LocalContext.current
    val time = remember(context) { DateFormat.getTimeFormat(context) }
    InlineTextButton(
        label = stringResource(R.string.settings_autotune_evaluate),
        onClick = callbacks.onEvaluateNow
    )
    autoTune.lastEvaluatedAtMs?.let { at ->
        Paragraph(stringResource(R.string.settings_autotune_checked_at, time.format(Date(at))))
    }
    autoTune.suggestions.forEach { suggestion ->
        Text(
            text = suggestion.asString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
    Section(title = stringResource(R.string.settings_autotune_changes)) {
        if (autoTune.changes.isEmpty()) {
            Paragraph(stringResource(R.string.settings_autotune_none))
        }
        autoTune.changes.forEach { entry ->
            ListRow(
                headline = entry.title().asString(),
                supporting = stringResource(
                    R.string.settings_autotune_change_line,
                    time.format(Date(entry.atMs)),
                    entry.reasonText().asString()
                ),
                trailing = {
                    if (entry.reverted) {
                        StatusLabel(
                            text = stringResource(R.string.settings_autotune_reverted),
                            tone = StatusTone.NEUTRAL
                        )
                    } else {
                        TextButton(onClick = { callbacks.onRevertChange(entry.id) }) {
                            Text(stringResource(R.string.settings_autotune_revert))
                        }
                    }
                }
            )
        }
        if (autoTune.changes.isNotEmpty()) {
            InlineTextButton(
                label = stringResource(R.string.settings_autotune_revert_all),
                onClick = callbacks.onRevertEverything
            )
        }
    }
}
