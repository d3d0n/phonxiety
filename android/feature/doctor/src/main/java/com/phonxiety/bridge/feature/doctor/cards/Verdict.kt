package com.phonxiety.bridge.feature.doctor.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.LocalStatusColors
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.feature.doctor.DoctorCallbacks
import com.phonxiety.bridge.feature.doctor.DoctorSeverity
import com.phonxiety.bridge.feature.doctor.DoctorUiState
import com.phonxiety.bridge.feature.doctor.R

/** How the whole run reads; the icon and its colour follow it. */
private enum class VerdictTone { READING, POSITIVE, WARNING, NEGATIVE, NEUTRAL }

/**
 * One state for the whole run, the largest text on the screen: everything passes, how many checks
 * need a fix out of how many, or that the phone is being read or could not be read. Under it the
 * sentence that says what to expect, and the action that runs the checks again.
 */
@Composable
internal fun Verdict(state: DoctorUiState, callbacks: DoctorCallbacks) {
    val readError = state.readError
    val problems = state.rows.count { it.severity != DoctorSeverity.OK }
    val total = state.rows.size
    val failing = state.failing.size
    val (text, tone) = when {
        state.checking -> stringResource(R.string.doctor_summary_reading) to VerdictTone.READING

        readError != null -> stringResource(R.string.doctor_read_error_title) to VerdictTone.NEGATIVE

        total == 0 -> stringResource(R.string.doctor_status_not_checked) to VerdictTone.NEUTRAL

        problems == 0 -> Pair(
            pluralStringResource(R.plurals.doctor_summary_all_pass, total, total),
            VerdictTone.POSITIVE
        )

        failing > 0 -> Pair(
            pluralStringResource(R.plurals.doctor_verdict_needs_fix, failing, failing, total),
            if (state.overall == DoctorSeverity.FAIL) VerdictTone.NEGATIVE else VerdictTone.WARNING
        )

        // Only unread checks are left: say how many pass rather than claim they all do.
        else -> Pair(
            pluralStringResource(R.plurals.doctor_summary_passed, state.passed, state.passed, total),
            VerdictTone.NEUTRAL
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VerdictIcon(tone)
            Text(
                text = text,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f)
            )
        }
        when {
            state.checking -> Unit

            readError != null -> {
                Text(
                    text = stringResource(R.string.doctor_read_error_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ReadErrorOutput(readError.asString())
                TextButton(onClick = callbacks.onRefresh) {
                    Text(stringResource(R.string.doctor_action_run_checks))
                }
            }

            else -> {
                verdictSentence(state, problems)?.let { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = callbacks.onRefresh, enabled = state.running == null) {
                    Text(stringResource(R.string.doctor_action_run_checks))
                }
                if (state.running != null) {
                    Text(
                        text = stringResource(R.string.doctor_running, stringResource(state.running.labelRes)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun VerdictIcon(tone: VerdictTone) {
    if (tone == VerdictTone.READING) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
        return
    }
    val colors = LocalStatusColors.current
    val (icon: ImageVector, tint) = when (tone) {
        VerdictTone.POSITIVE -> Icons.Filled.CheckCircle to colors.positiveIndicator
        VerdictTone.WARNING -> Icons.Filled.Warning to colors.warning.content
        VerdictTone.NEGATIVE -> Icons.Filled.Warning to colors.negative.content
        else -> Icons.Filled.Info to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
}

/** What the phone printed when it could not be read: behind Details, in the code face. */
@Composable
private fun ReadErrorOutput(output: String) {
    var shown by rememberSaveable(output) { mutableStateOf(false) }
    TextButton(onClick = { shown = !shown }) {
        Text(stringResource(if (shown) R.string.doctor_details_hide else R.string.doctor_details_show))
    }
    if (shown) {
        SelectionContainer {
            Text(
                text = output,
                style = codeStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * The sentence under the verdict, only when there is something to say: nothing read yet or only
 * unread checks, a live call that holds fixes back, or what happens to the checks that need a fix.
 */
@Composable
private fun verdictSentence(state: DoctorUiState, problems: Int): String? = when {
    state.rows.isEmpty() -> stringResource(R.string.doctor_summary_line_unknown)
    problems == 0 -> null
    state.failing.isEmpty() -> stringResource(R.string.doctor_summary_line_unknown)
    state.callActive -> stringResource(R.string.doctor_summary_line_call)
    else -> stringResource(R.string.doctor_summary_line_needs_fix)
}
