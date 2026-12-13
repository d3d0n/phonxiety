package com.phonxiety.bridge.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.designsystem.component.ErrorCard
import com.phonxiety.bridge.designsystem.component.ListRow
import com.phonxiety.bridge.designsystem.component.PrimaryActionButton
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.StatusLabel
import com.phonxiety.bridge.designsystem.component.StatusTone

/** The daemon's own settings as a form; the save bar under it is [DaemonSaveBar]. */
@Composable
internal fun DaemonPage(daemon: DaemonSettingsUi, callbacks: SettingsCallbacks) {
    // The form is seven fields deep. The chain is declared once, in reading order, so the
    // keyboard's Next walks the form as it is drawn and the last field closes the keyboard.
    val fields = rememberFocusChain(DAEMON_FORM_FIELDS)
    val focusManager = LocalFocusManager.current
    Text(
        text = stringResource(R.string.settings_daemon_saves_diff),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
    daemon.error?.let {
        // A refused save keeps the edits; reloading would replace them, so the action repeats
        // the save. Only a failed read asks for a reload, which is the read that failed.
        val saveFailed = daemon.errorOnSave
        ErrorCard(
            title = stringResource(
                if (saveFailed) R.string.settings_daemon_save_error_title else R.string.settings_daemon_error_title
            ),
            message = stringResource(
                if (saveFailed) R.string.settings_daemon_save_error_message else R.string.settings_daemon_error_message
            ),
            kind = daemon.errorKind,
            output = it.asString(),
            actionLabel = stringResource(
                if (saveFailed) {
                    com.phonxiety.bridge.designsystem.R.string.designsystem_action_retry
                } else {
                    R.string.settings_daemon_reload
                }
            ),
            onAction = if (saveFailed) callbacks.onSaveDaemon else callbacks.onRefreshDaemon,
            modifier = Modifier.padding(vertical = 8.dp)
        )
    }
    if (daemon.restartRequiredFields.isNotEmpty()) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StatusLabel(
                text = pluralStringResource(
                    R.plurals.settings_daemon_restart_needed,
                    daemon.restartRequiredFields.size,
                    daemon.restartRequiredFields.size
                ),
                tone = StatusTone.WARNING
            )
            Text(
                text = daemonFieldLabels(daemon.restartRequiredFields),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (daemon.changesApplied.isNotEmpty()) {
        ListRow(
            headline = stringResource(R.string.settings_daemon_applied),
            supporting = daemonFieldLabels(daemon.changesApplied)
        )
    }

    Section(title = stringResource(R.string.settings_daemon_group_connection)) {
        FormField(
            label = stringResource(R.string.settings_daemon_relays),
            value = daemon.form.irohRelays,
            singleLine = false,
            hint = stringResource(R.string.settings_daemon_relays_hint),
            url = true,
            focus = fields[0]
        ) { value -> callbacks.onForm { it.copy(irohRelays = value) } }
    }

    RadioGroup(
        title = stringResource(R.string.settings_daemon_group_audio),
        choices = listOf(
            Choice("opus", stringResource(R.string.settings_codec_opus)),
            Choice("pcm", stringResource(R.string.settings_codec_pcm))
        ),
        selected = daemon.form.audioCodec,
        onSelect = { value -> callbacks.onForm { it.copy(audioCodec = value) } }
    ) {
        Paragraph(stringResource(R.string.settings_daemon_group_audio_hint))
        FormField(
            label = stringResource(R.string.settings_daemon_opus_bitrate),
            value = daemon.form.opusBitrate,
            numeric = true,
            hint = stringResource(R.string.settings_daemon_units_bits),
            isError = DaemonNumericField.OPUS_BITRATE in daemon.invalidFields,
            focus = fields[1]
        ) { value -> callbacks.onForm { it.copy(opusBitrate = value) } }
    }

    RadioGroup(
        title = stringResource(R.string.settings_daemon_backend),
        choices = listOf(
            Choice("codex", stringResource(R.string.settings_daemon_backend_codex)),
            Choice("gemini", stringResource(R.string.settings_daemon_backend_gemini)),
            Choice("deepgram", stringResource(R.string.settings_daemon_backend_deepgram))
        ),
        selected = daemon.form.voiceBackend,
        onSelect = { value -> callbacks.onForm { it.copy(voiceBackend = value) } }
    )

    Section(title = stringResource(R.string.settings_daemon_group_voice)) {
        FormField(
            label = stringResource(R.string.settings_daemon_language_hint),
            value = daemon.form.languageHint,
            hint = stringResource(R.string.settings_daemon_language_hint_support),
            focus = fields[2]
        ) { value -> callbacks.onForm { it.copy(languageHint = value) } }
        FormField(
            label = stringResource(R.string.settings_daemon_codex_voice),
            value = daemon.form.codexVoice,
            focus = fields[3]
        ) { value -> callbacks.onForm { it.copy(codexVoice = value) } }
        FormField(
            label = stringResource(R.string.settings_daemon_codex_model),
            value = daemon.form.codexTaskModel,
            focus = fields[4]
        ) { value -> callbacks.onForm { it.copy(codexTaskModel = value) } }
        FormField(
            label = stringResource(R.string.settings_daemon_gemini_voice),
            value = daemon.form.geminiVoice,
            focus = fields[5]
        ) { value -> callbacks.onForm { it.copy(geminiVoice = value) } }
        FormField(
            label = stringResource(R.string.settings_daemon_gemini_model),
            value = daemon.form.geminiModel,
            imeAction = ImeAction.Done,
            onDone = { focusManager.clearFocus() },
            focus = fields[6]
        ) { value -> callbacks.onForm { it.copy(geminiModel = value) } }
    }

    InlineTextButton(
        label = stringResource(
            if (daemon.loading) R.string.settings_connection_reading else R.string.settings_daemon_reload
        ),
        onClick = callbacks.onRefreshDaemon,
        enabled = !daemon.loading
    )
}

/** The save, pinned under the daemon form while there are unsaved or invalid edits. */
@Composable
internal fun DaemonSaveBar(daemon: DaemonSettingsUi, callbacks: SettingsCallbacks) {
    if (!daemon.dirty && !daemon.saving) return
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        PrimaryActionButton(
            label = stringResource(
                if (daemon.saving) R.string.settings_action_saving else R.string.settings_action_save_daemon
            ),
            onClick = callbacks.onSaveDaemon,
            enabled = daemon.dirty && daemon.valid,
            busy = daemon.saving,
            supportingText = if (daemon.valid) {
                null
            } else {
                stringResource(R.string.settings_message_unsaved_invalid)
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

/** The daemon's keys as this page labels them; a key the page does not show is named as sent. */
@Composable
private fun daemonFieldLabels(keys: List<String>): String {
    val labels = keys.map { key -> daemonFieldLabel(key)?.let { stringResource(it) } ?: key }
    return labels.joinToString(", ")
}

private fun daemonFieldLabel(key: String): Int? = when (key) {
    "iroh_relays" -> R.string.settings_daemon_relays
    "audio_codec" -> R.string.settings_daemon_group_audio
    "opus_bitrate" -> R.string.settings_daemon_opus_bitrate
    "voice_backend" -> R.string.settings_daemon_backend
    "language_hint" -> R.string.settings_daemon_language_hint
    "codex_voice" -> R.string.settings_daemon_codex_voice
    "codex_task_model" -> R.string.settings_daemon_codex_model
    "gemini_voice" -> R.string.settings_daemon_gemini_voice
    "gemini_model" -> R.string.settings_daemon_gemini_model
    else -> null
}
