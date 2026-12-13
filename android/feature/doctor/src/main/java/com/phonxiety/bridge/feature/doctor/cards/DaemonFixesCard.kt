package com.phonxiety.bridge.feature.doctor.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.component.ListRow
import com.phonxiety.bridge.designsystem.component.LoadingState
import com.phonxiety.bridge.designsystem.component.STACK_AT_FONT_SCALE
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.StatusLabel
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.feature.doctor.DaemonFixOffer
import com.phonxiety.bridge.feature.doctor.DoctorCallbacks
import com.phonxiety.bridge.feature.doctor.DoctorPolicy
import com.phonxiety.bridge.feature.doctor.DoctorUiState
import com.phonxiety.bridge.feature.doctor.FixClass
import com.phonxiety.bridge.feature.doctor.R

@Composable
internal fun DaemonFixesCard(state: DoctorUiState, callbacks: DoctorCallbacks) {
    Section(title = stringResource(R.string.doctor_card_daemon_fixes)) {
        when {
            state.checking -> LoadingState(stringResource(R.string.doctor_loading_report))

            state.daemonFixes.isEmpty() -> Text(
                text = stringResource(R.string.doctor_daemon_fixes_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            else -> state.daemonFixes.forEach { offer -> DaemonFixRow(offer, state, callbacks) }
        }
    }
}

/**
 * One fix the daemon offers: its words, its id in the code face and the button that runs it. At
 * 200 % text the button leaves the row's side and sits under it, so the words are not squeezed.
 */
@Composable
private fun DaemonFixRow(offer: DaemonFixOffer, state: DoctorUiState, callbacks: DoctorCallbacks) {
    val risk = DoctorPolicy.effectiveRisk(offer.plan, state.callActive)
    val stacked = LocalDensity.current.fontScale >= STACK_AT_FONT_SCALE
    val runLabel = stringResource(R.string.doctor_fix_run)
    val run: @Composable () -> Unit = {
        TextButton(
            onClick = { callbacks.onDaemonFix(offer.fix) },
            enabled = state.running == null && risk != FixClass.NEVER,
            modifier = Modifier.semantics {
                contentDescription = "$runLabel: ${offer.description ?: offer.fix}"
            }
        ) {
            Text(runLabel)
        }
    }
    Column(
        modifier = Modifier.padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ListRow(
            headline = offer.description?.replaceFirstChar { it.uppercase() } ?: offer.fix,
            // The id is the headline already when the daemon gave no words for it.
            value = if (offer.description != null) offer.fix else null,
            valueMono = true,
            modifier = Modifier.semantics(mergeDescendants = true) {},
            trailing = if (stacked) null else run
        )
        // The only warning that a tap runs this fix at once, with no dialog.
        if (risk == FixClass.AUTOMATIC) {
            StatusLabel(
                text = stringResource(R.string.doctor_risk_automatic),
                tone = StatusTone.WARNING
            )
        }
        if (risk == FixClass.NEVER) {
            Text(
                text = stringResource(R.string.doctor_blocked_in_call),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (stacked) run()
    }
}
