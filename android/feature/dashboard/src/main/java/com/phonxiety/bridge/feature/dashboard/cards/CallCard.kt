package com.phonxiety.bridge.feature.dashboard.cards

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.component.KeyValueRow
import com.phonxiety.bridge.designsystem.component.PrimaryActionButton
import com.phonxiety.bridge.designsystem.component.STACK_AT_FONT_SCALE
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.StatusPill
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.designsystem.formatElapsedTime
import com.phonxiety.bridge.designsystem.formatPhoneNumber
import com.phonxiety.bridge.feature.dashboard.R
import com.phonxiety.bridge.model.CallPhase
import com.phonxiety.bridge.model.CallState
import java.util.Date

/**
 * The call in progress: the one surface on Home, right under the status header. It names the
 * destination and the phase in the screen's only pill, counts the call, and carries the screen's
 * one primary action: open it.
 */
@Composable
internal fun LiveCallPanel(call: CallState, nowEpochMs: Long, onOpenLiveCall: (String) -> Unit) {
    val context = LocalContext.current
    val timing = callTiming(call)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val destination: @Composable (Modifier) -> Unit = { modifier ->
                Text(
                    text = formatPhoneNumber(call.destinationMasked),
                    style = LocalPhonxietyType.current.code(MaterialTheme.typography.titleLarge, tabular = true),
                    modifier = modifier
                )
            }
            val phase: @Composable () -> Unit = {
                StatusPill(
                    label = phaseLabel(call.phase),
                    tone = phaseTone(call.phase),
                    pulse = call.phase == CallPhase.DIALING
                )
            }
            // At large text the pill drops under the number instead of squeezing it.
            if (LocalDensity.current.fontScale >= STACK_AT_FONT_SCALE) {
                destination(Modifier.fillMaxWidth())
                phase()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    destination(
                        Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    phase()
                }
            }
            KeyValueRow(
                label = stringResource(timing.labelRes),
                value = timing.elapsedStartEpochMs
                    ?.let { formatElapsedTime(secondsBetween(it, timing.elapsedEndEpochMs ?: nowEpochMs)) }
                    ?: MISSING_VALUE,
                mono = true
            )
            KeyValueRow(
                label = stringResource(R.string.dashboard_connected_at),
                value = timing.connectedAtEpochMs?.let { timeOf(context, it) } ?: MISSING_VALUE,
                mono = true
            )
            PrimaryActionButton(
                label = stringResource(R.string.dashboard_open_live_call),
                onClick = { onOpenLiveCall(call.callId) }
            )
        }
    }
}

/**
 * The last call after it ended, kept for review as one plain row: the phase, the destination and
 * when it connected, and the duration it ended with.
 */
@Composable
internal fun LastCallSection(call: CallState, nowEpochMs: Long) {
    val context = LocalContext.current
    val timing = callTiming(call)
    val connectedAt = stringResource(R.string.dashboard_connected_at)
    Section(title = stringResource(R.string.dashboard_call_title)) {
        ValueRow(
            label = phaseLabel(call.phase),
            value = monoText(
                timing.elapsedStartEpochMs
                    ?.let { formatElapsedTime(secondsBetween(it, timing.elapsedEndEpochMs ?: nowEpochMs)) }
                    ?: MISSING_VALUE
            ),
            supporting = joinLine(
                listOfNotNull(
                    LinePart(formatPhoneNumber(call.destinationMasked), mono = true),
                    timing.connectedAtEpochMs?.let { LinePart(timeOf(context, it), mono = true, label = connectedAt) }
                )
            )
        )
    }
}

/**
 * What the call's timing row counts and how it names itself. The ring before the line connects
 * counts from placement and is labelled Dialing, the live screen's own word, so it never reads as
 * a call duration; the system's call chip also starts at the answer. From the connect the row is
 * the conversation's Duration and counts from the bridge's connect stamp, and "Connected at"
 * takes the same stamp, not the placement time. Once the call has ended the count stops at the
 * bridge's end stamp, so the last call keeps the duration it ended with.
 */
internal data class CallTiming(
    val labelRes: Int,
    val elapsedStartEpochMs: Long?,
    /** Where the count stops; null while the call is still running and the screen uses its clock. */
    val elapsedEndEpochMs: Long?,
    val connectedAtEpochMs: Long?
)

internal fun callTiming(call: CallState): CallTiming {
    val connected = call.connectedAtEpochMs
    return when {
        connected != null -> CallTiming(
            labelRes = R.string.dashboard_duration,
            elapsedStartEpochMs = connected,
            elapsedEndEpochMs = call.endedAtEpochMs.takeIf { call.phase == CallPhase.ENDED },
            connectedAtEpochMs = connected
        )

        call.phase == CallPhase.DIALING -> CallTiming(
            labelRes = R.string.dashboard_phase_dialing,
            elapsedStartEpochMs = call.startedAtEpochMs,
            elapsedEndEpochMs = null,
            connectedAtEpochMs = null
        )

        // Ending or ended without a connect: the line never carried a conversation, so there is
        // nothing to time and no connect to report.
        else -> CallTiming(
            labelRes = R.string.dashboard_duration,
            elapsedStartEpochMs = null,
            elapsedEndEpochMs = null,
            connectedAtEpochMs = null
        )
    }
}

@Composable
internal fun phaseLabel(phase: CallPhase): String = stringResource(
    when (phase) {
        CallPhase.DIALING -> R.string.dashboard_phase_dialing
        CallPhase.ACTIVE -> R.string.dashboard_phase_live
        CallPhase.ENDING -> R.string.dashboard_phase_ending
        CallPhase.ENDED -> R.string.dashboard_phase_ended
    }
)

internal fun phaseTone(phase: CallPhase): StatusTone = when (phase) {
    CallPhase.DIALING -> StatusTone.WARNING
    CallPhase.ACTIVE -> StatusTone.POSITIVE
    CallPhase.ENDING -> StatusTone.WARNING
    CallPhase.ENDED -> StatusTone.NEUTRAL
}

/** The device's own clock format, so 12- and 24-hour phones both read correctly. */
private fun timeOf(context: Context, epochMs: Long): String = DateFormat.getTimeFormat(context).format(Date(epochMs))
