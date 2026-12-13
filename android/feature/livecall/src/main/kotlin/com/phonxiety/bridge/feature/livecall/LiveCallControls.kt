package com.phonxiety.bridge.feature.livecall

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.data.bitrateKbps
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.UiText
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.designsystem.component.ErrorCard
import com.phonxiety.bridge.designsystem.component.KeyValueRow
import com.phonxiety.bridge.designsystem.component.LevelMeter
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.SheetScaffold
import com.phonxiety.bridge.designsystem.component.StatTile
import com.phonxiety.bridge.designsystem.component.StatusLabel
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.designsystem.resultText
import com.phonxiety.bridge.model.CallMark
import com.phonxiety.bridge.model.FailureKind
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** The marks the daemon accepts, in the order the chips show them. */
internal val MARK_KINDS: List<String> = listOf("agreed", "refused", "follow-up")

/** The grid's columns on a phone: two rows of three for a running call. */
private const val PHONE_CONTROL_COLUMNS = 3

/** The grid's columns where the width allows: every control of a running call on one row. */
private const val WIDE_CONTROL_COLUMNS = 6

/** From this width the six controls fit one row without squeezing their labels. */
private val WIDE_CONTROLS_MIN_WIDTH = 600.dp

/** What a disabled control's label and icon fade to; WCAG exempts inactive controls. */
private const val DISABLED_CONTENT_ALPHA = 0.38f

/**
 * What a control in the row opens. Pausing acts at once; every other control opens a modal sheet
 * holding what its section held, and the open sheet is saved state, so it survives rotation.
 */
internal enum class LiveCallSheet { INSTRUCTION, KEYPAD, MARKS, AUDIO, RESULT }

/**
 * Whether [this] sheet may be on screen for [state]. A control the daemon has not confirmed never
 * opens, and once the call has ended only the read-only sheets stay: there is nothing to tell,
 * dial or mark on a call that is over. A confirmed end shows its result and audio inline, so their
 * sheets stay only while that end is unconfirmed.
 */
internal fun LiveCallSheet.available(state: LiveCallUiState): Boolean = when (this) {
    LiveCallSheet.INSTRUCTION -> !state.ended && state.controls.instruction.isEnabled
    LiveCallSheet.KEYPAD -> !state.ended && state.controls.dtmf.isEnabled
    LiveCallSheet.MARKS -> !state.ended && state.controls.marks.isEnabled
    LiveCallSheet.AUDIO, LiveCallSheet.RESULT -> !state.ended || state.phase == "unknown"
}

/** One cell of the control grid, before it is drawn. */
private class ControlSpec(
    val icon: ImageVector,
    val label: String,
    val availability: ControlAvailability,
    val enabled: Boolean,
    val onClick: () -> Unit
)

/**
 * The call's controls as a small grid of icon-and-label buttons, pinned under the transcript:
 * rows of three on a phone, one row where the width allows. Every control stays in place whatever
 * `/info` says: one the daemon has not confirmed yet, or one this call does not support, is drawn
 * disabled and says why, both on the cell and in one caption line under the grid. An ended call
 * keeps only the read-only Audio and Result controls.
 */
@Composable
internal fun LiveCallControlRow(
    state: LiveCallUiState,
    onTogglePause: () -> Unit,
    onOpenSheet: (LiveCallSheet) -> Unit,
    modifier: Modifier = Modifier
) {
    val idle = !state.busy && !state.hangingUp
    val viewers = listOf(
        ControlSpec(
            icon = LevelsGlyph,
            label = stringResource(R.string.live_call_audio_title),
            availability = ControlAvailability.ENABLED,
            enabled = true,
            onClick = { onOpenSheet(LiveCallSheet.AUDIO) }
        ),
        ControlSpec(
            icon = Icons.AutoMirrored.Filled.List,
            label = stringResource(R.string.live_call_result_title),
            availability = ControlAvailability.ENABLED,
            enabled = true,
            onClick = { onOpenSheet(LiveCallSheet.RESULT) }
        )
    )
    val specs = if (state.ended) {
        viewers
    } else {
        listOf(
            ControlSpec(
                icon = if (state.muted) Icons.Filled.PlayArrow else PauseGlyph,
                label = stringResource(
                    if (state.muted) R.string.live_call_resume_agent else R.string.live_call_pause_agent
                ),
                availability = state.controls.pause,
                enabled = state.controls.pause.isEnabled && idle,
                onClick = onTogglePause
            ),
            ControlSpec(
                icon = Icons.Filled.Edit,
                label = stringResource(R.string.live_call_instruction_title),
                availability = state.controls.instruction,
                enabled = state.controls.instruction.isEnabled,
                onClick = { onOpenSheet(LiveCallSheet.INSTRUCTION) }
            ),
            ControlSpec(
                icon = DialpadGlyph,
                label = stringResource(R.string.live_call_keypad_title),
                availability = state.controls.dtmf,
                enabled = state.controls.dtmf.isEnabled,
                onClick = { onOpenSheet(LiveCallSheet.KEYPAD) }
            ),
            ControlSpec(
                icon = Icons.Filled.Star,
                label = stringResource(R.string.live_call_marks_title),
                availability = state.controls.marks,
                enabled = state.controls.marks.isEnabled,
                onClick = { onOpenSheet(LiveCallSheet.MARKS) }
            )
        ) + viewers
    }
    val checking = stringResource(R.string.live_call_control_checking)
    val unsupported = stringResource(R.string.live_call_control_unsupported)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= WIDE_CONTROLS_MIN_WIDTH) WIDE_CONTROL_COLUMNS else PHONE_CONTROL_COLUMNS
        Column(modifier = Modifier.fillMaxWidth()) {
            specs.chunked(columns).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEach { spec ->
                        CallControl(
                            icon = spec.icon,
                            label = spec.label,
                            onClick = spec.onClick,
                            enabled = spec.enabled,
                            reason = when (spec.availability) {
                                ControlAvailability.UNKNOWN -> checking
                                ControlAvailability.DISABLED -> unsupported
                                ControlAvailability.ENABLED -> null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // A short last row keeps the grid's columns instead of stretching its cells.
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            val availabilities = specs.map { it.availability }
            val pending = ControlAvailability.UNKNOWN in availabilities
            val caption = when {
                pending -> checking
                ControlAvailability.DISABLED in availabilities -> stringResource(R.string.live_call_controls_unsupported)
                else -> null
            }
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    // Each pending control already speaks this reason as its state: read once.
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (pending) Modifier.clearAndSetSemantics {} else Modifier)
                )
            }
        }
    }
}

/** A round icon over its label, one merged button; a disabled one carries its reason as state. */
@Composable
private fun CallControl(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    reason: String?,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val container = if (enabled) scheme.secondaryContainer else scheme.surfaceContainerHighest
    val iconTint = if (enabled) {
        scheme.onSecondaryContainer
    } else {
        scheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA)
    }
    val labelColor = if (enabled) scheme.onSurface else scheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA)
    val reasonState = if (reason != null) Modifier.semantics { stateDescription = reason } else Modifier
    Column(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(reasonState)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(container, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * The open control's modal sheet. Each holds what its section held before: the instruction with
 * its send button and captions, the keypad, the marks, the audio numbers, and the result with the
 * summary request. On a running call each ends with a quiet hang-up, [onHangUp], because the
 * sheet covers the pinned one; it is null once the call has ended.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveCallSheetHost(
    sheet: LiveCallSheet,
    state: LiveCallUiState,
    onDismiss: () -> Unit,
    onInstructionChange: (String) -> Unit,
    onSendInstruction: () -> Unit,
    onSummarize: () -> Unit,
    onDtmf: (String) -> Unit,
    onMark: (String) -> Unit,
    onHangUp: (() -> Unit)?
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        val frame = Modifier.verticalScroll(rememberScrollState())
        val padding = PaddingValues(start = 20.dp, top = 0.dp, end = 20.dp, bottom = 28.dp)
        val noInsets = WindowInsets(0)
        val hangUp: @Composable () -> Unit = {
            if (onHangUp != null) SheetHangUpAction(state = state, onHangUp = onHangUp)
        }
        when (sheet) {
            LiveCallSheet.INSTRUCTION -> SheetScaffold(
                title = stringResource(R.string.live_call_instruction_title),
                subtitle = stringResource(R.string.live_call_instruction_subtitle),
                modifier = frame,
                contentPadding = padding,
                navigationBarInsets = noInsets
            ) {
                InstructionContent(
                    state = state,
                    onInstructionChange = onInstructionChange,
                    onSendInstruction = onSendInstruction
                )
                hangUp()
            }

            LiveCallSheet.KEYPAD -> SheetScaffold(
                title = stringResource(R.string.live_call_keypad_title),
                modifier = frame,
                contentPadding = padding,
                navigationBarInsets = noInsets
            ) {
                KeypadContent(onDtmf = onDtmf, enabled = !state.busy && !state.hangingUp)
                hangUp()
            }

            LiveCallSheet.MARKS -> SheetScaffold(
                title = stringResource(R.string.live_call_marks_title),
                modifier = frame,
                contentPadding = padding,
                navigationBarInsets = noInsets
            ) {
                MarksContent(state = state, onMark = onMark)
                hangUp()
            }

            LiveCallSheet.AUDIO -> SheetScaffold(
                title = stringResource(R.string.live_call_audio_title),
                modifier = frame,
                contentPadding = padding,
                navigationBarInsets = noInsets
            ) {
                AudioContent(state)
                hangUp()
            }

            LiveCallSheet.RESULT -> SheetScaffold(
                title = stringResource(R.string.live_call_result_title),
                modifier = frame,
                contentPadding = padding,
                navigationBarInsets = noInsets
            ) {
                if (!state.ended) {
                    SummarizeAction(state = state, onSummarize = onSummarize)
                }
                ResultContent(state)
                hangUp()
            }
        }
    }
}

/**
 * The hang-up at the foot of a sheet: a text button in the error colour, secondary to the filled
 * one the sheet covers. It asks through the same confirmation, so nothing ends from here unasked.
 */
@Composable
private fun SheetHangUpAction(state: LiveCallUiState, onHangUp: () -> Unit) {
    TextButton(
        onClick = onHangUp,
        enabled = !state.busy && !state.hangingUp,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Text(stringResource(R.string.live_call_hang_up))
    }
}

/**
 * An ended call's result and audio numbers, under its transcript and in the same flat style: the
 * result is why the screen is open once the call is over, so it is on screen without a tap.
 */
@Composable
internal fun EndedDetails(state: LiveCallUiState, modifier: Modifier = Modifier) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        HorizontalDivider()
        if (hasResult(state)) {
            Section(title = stringResource(R.string.live_call_result_title)) {
                ResultContent(state)
            }
            HorizontalDivider()
        }
        Section(title = stringResource(R.string.live_call_audio_title)) {
            AudioContent(state)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioContent(state: LiveCallUiState) {
    // The negotiated codec comes from the call record; the numbers exist only while this phone's
    // own audio stream runs.
    val codec = state.audio.codec ?: state.audioCodec
    val streaming = state.audio.codec != null
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatTile(
            label = stringResource(R.string.live_call_codec),
            value = codec ?: MISSING_VALUE,
            mono = true
        )
        StatTile(
            label = stringResource(R.string.live_call_bitrate),
            value = bitrateKbps(state.audio.bitrate)?.toString() ?: MISSING_VALUE,
            mono = true,
            unit = if (state.audio.bitrate != null) UNIT_KILOBITS else null
        )
        StatTile(
            label = stringResource(R.string.live_call_playback_drops),
            value = if (streaming) {
                playbackDropMillis(state.audio.drops).toString()
            } else {
                MISSING_VALUE
            },
            mono = true,
            unit = if (streaming) UNIT_MILLISECONDS else null
        )
    }
    if (streaming) {
        Text(
            text = stringResource(R.string.live_call_playback_drops_caption),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    LevelMeter(
        label = stringResource(R.string.live_call_microphone),
        levelDbfs = state.audio.txLevelDbfs,
        modifier = Modifier.fillMaxWidth()
    )
    LevelMeter(
        label = stringResource(R.string.live_call_role_far_end),
        levelDbfs = state.audio.rxLevelDbfs,
        modifier = Modifier.fillMaxWidth()
    )
}

/** The border carries the field's edge; onSurfaceVariant keeps it far above the 3:1 floor. */
@Composable
private fun fieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedBorderColor = MaterialTheme.colorScheme.primary
)

@Composable
private fun InstructionContent(
    state: LiveCallUiState,
    onInstructionChange: (String) -> Unit,
    onSendInstruction: () -> Unit
) {
    Row(verticalAlignment = Alignment.Bottom) {
        OutlinedTextField(
            value = state.instruction,
            onValueChange = onInstructionChange,
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.live_call_instruction_label)) },
            placeholder = { Text(stringResource(R.string.live_call_instruction_placeholder)) },
            maxLines = 3,
            colors = fieldColors(),
            shape = MaterialTheme.shapes.medium
        )
        Spacer(Modifier.width(6.dp))
        IconButton(
            onClick = onSendInstruction,
            enabled = state.instruction.isNotBlank() && !state.busy && !state.hangingUp
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.live_call_send),
                modifier = Modifier.size(22.dp)
            )
        }
    }
    // Send stays off until there is something to send, and the caption says so.
    if (state.instruction.isBlank()) {
        Text(
            text = stringResource(R.string.live_call_instruction_reason),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * The summary request, inside the result it fills. Until `/info` answers, or when this call does
 * not support it, the button is disabled and the line under it says why.
 */
@Composable
private fun SummarizeAction(state: LiveCallUiState, onSummarize: () -> Unit) {
    val availability = state.controls.summarize
    FilledTonalButton(
        onClick = onSummarize,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        enabled = availability.isEnabled && !state.summarizing && !state.hangingUp
    ) {
        Text(
            stringResource(
                if (state.summarizing) R.string.live_call_summarising else R.string.live_call_summarise
            )
        )
    }
    when (availability) {
        ControlAvailability.ENABLED -> if (state.summarizing) {
            // Progress sits under the button that started it, and announces itself politely.
            val progressLabel = stringResource(R.string.live_call_summarising_progress)
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = progressLabel
                        liveRegion = LiveRegionMode.Polite
                    }
            )
        }

        ControlAvailability.UNKNOWN -> ControlReason(stringResource(R.string.live_call_control_checking))

        ControlAvailability.DISABLED -> ControlReason(stringResource(R.string.live_call_control_unsupported))
    }
}

@Composable
private fun ControlReason(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun hasResult(state: LiveCallUiState): Boolean = !state.summary.isNullOrBlank() || !state.summaryFields.isNullOrEmpty()

@Composable
private fun ResultContent(state: LiveCallUiState) {
    if (state.summary.isNullOrBlank()) {
        Text(
            text = stringResource(R.string.live_call_result_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Text(text = state.summary, style = MaterialTheme.typography.bodyLarge)
    }
    state.summaryFields.orEmpty().entries.forEach { (key, value) ->
        // A boolean answers a question; a sentence is read as a sentence. Only a technical
        // value keeps tabular mono.
        val display = resultText(
            raw = (value as? JsonPrimitive)?.contentOrNull ?: value.toString(),
            boolean = (value as? JsonPrimitive)?.booleanOrNull,
            missing = value is JsonNull
        )
        KeyValueRow(label = humanizeToken(key), value = display.text, mono = display.mono)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarksContent(state: LiveCallUiState, onMark: (String) -> Unit) {
    // Three chips stop fitting one row long before 200 % text; they wrap instead of clipping,
    // and each keeps the 48 dp touch target the accessibility gate asks for.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MARK_KINDS.forEach { kind ->
            FilterChip(
                selected = state.marks.any { it.mark == kind },
                onClick = { onMark(kind) },
                label = { Text(humanizeToken(kind)) },
                enabled = !state.busy && !state.hangingUp,
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
    }
    if (state.marks.isNotEmpty()) {
        // The marks made so far, in the order they were made.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.marks.forEach { mark: CallMark ->
                StatusLabel(
                    text = humanizeToken(mark.mark),
                    tone = if (mark.mark == "refused") StatusTone.NEGATIVE else StatusTone.NEUTRAL
                )
            }
        }
    }
}

@Composable
private fun KeypadContent(onDtmf: (String) -> Unit, enabled: Boolean) {
    val keyStyle = LocalPhonxietyType.current.code(MaterialTheme.typography.titleLarge)
    val keys = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("*", "0", "#")
    )
    keys.forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            row.forEach { key ->
                FilledTonalButton(
                    onClick = { onDtmf(key) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                    enabled = enabled
                ) {
                    Text(key, style = keyStyle)
                }
            }
        }
    }
}

/**
 * The call's own failure, with the daemon's code behind Details and one action beside it.
 *
 * A failed hang-up keeps its own title and message for as long as it lasts, because it describes
 * something different from a refused instruction or summary: the call is still up. What can be
 * done about it does change: while the phone's own call screen is available it is the first offer,
 * and once the platform refuses it the card retries the daemon-side hang-up instead. Never the
 * generic reload — that would report a fact, not end the call. Every other failure keeps the
 * daemon-side retry.
 */
@Composable
internal fun LiveCallError(
    message: UiText,
    code: String?,
    kind: FailureKind,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDoctor: () -> Unit = {},
    hangUpFailed: Boolean = false,
    onRetryHangUp: () -> Unit = {},
    onOpenCallScreen: (() -> Unit)? = null
) {
    val callScreen = if (hangUpFailed) onOpenCallScreen else null
    // The hang-up's own recovery is not a generic retry: the call is still up, so it offers the
    // platform's call screen or the daemon-side hang-up again. Everything else follows the kind.
    val bespokeLabel = when {
        callScreen != null -> stringResource(R.string.live_call_open_call_screen)
        hangUpFailed -> stringResource(R.string.live_call_hang_up)
        else -> null
    }
    ErrorCard(
        title = stringResource(
            if (hangUpFailed) R.string.live_call_hang_up_failed_title else R.string.live_call_action_failed_title
        ),
        message = message.asString(),
        kind = kind,
        output = code,
        actionLabel = bespokeLabel,
        onAction = when {
            callScreen != null -> callScreen
            hangUpFailed -> onRetryHangUp
            else -> null
        },
        onRetry = onReload,
        onOpenDoctor = onOpenDoctor,
        modifier = modifier
    )
}

/**
 * The hang-up: the screen's one filled button, in the error colours and tall enough to hit without
 * looking. Its confirmation is owned by the screen's state: the dialog is open exactly while
 * [LiveCallUiState.pendingHangUp] holds, so a configuration change keeps it and nothing is sent
 * before the user confirms.
 */
@Composable
internal fun HangUpButton(
    state: LiveCallUiState,
    onRequestHangUp: () -> Unit,
    onConfirmHangUp: () -> Unit,
    onDismissHangUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onRequestHangUp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        enabled = !state.busy && !state.hangingUp,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
        )
    ) {
        if (state.hangingUp) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onError
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.live_call_hanging_up), style = MaterialTheme.typography.titleMedium)
        } else {
            Text(stringResource(R.string.live_call_hang_up), style = MaterialTheme.typography.titleMedium)
        }
    }
    if (state.pendingHangUp) {
        val seconds = state.callSecondsElapsed
        AlertDialog(
            onDismissRequest = onDismissHangUp,
            title = { Text(stringResource(R.string.live_call_hang_up_title)) },
            text = {
                Text(
                    stringResource(
                        if (seconds != null && seconds < 3) {
                            R.string.live_call_hang_up_young
                        } else {
                            R.string.live_call_hang_up_body
                        }
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmHangUp) {
                    Text(stringResource(R.string.live_call_hang_up))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissHangUp) {
                    Text(stringResource(R.string.live_call_hang_up_keep))
                }
            }
        )
    }
}

/** Material's pause glyph: the core icon set has play but not pause. */
private val PauseGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "Pause",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(6f, 19f)
            horizontalLineTo(10f)
            verticalLineTo(5f)
            horizontalLineTo(6f)
            close()
            moveTo(14f, 5f)
            verticalLineTo(19f)
            horizontalLineTo(18f)
            verticalLineTo(5f)
            close()
        }
    }.build()
}

/** A dialpad: three rows of three keys and the zero under them, as dots. */
private val DialpadGlyph: ImageVector by lazy {
    val radius = 2f
    val centers = listOf(3f, 9f, 15f).flatMap { y -> listOf(6f, 12f, 18f).map { x -> x to y } } + (12f to 21f)
    ImageVector.Builder(
        name = "Dialpad",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            centers.forEach { (x, y) ->
                moveTo(x - radius, y)
                arcToRelative(radius, radius, 0f, true, true, radius * 2, 0f)
                arcToRelative(radius, radius, 0f, true, true, -radius * 2, 0f)
                close()
            }
        }
    }.build()
}

/** Level bars, short at the edges and tall in the middle: the audio numbers. */
private val LevelsGlyph: ImageVector by lazy {
    val bars = listOf(
        3f to (10f to 14f),
        7f to (6f to 18f),
        11f to (3f to 21f),
        15f to (7f to 17f),
        19f to (10f to 14f)
    )
    ImageVector.Builder(
        name = "Levels",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            bars.forEach { (left, span) ->
                moveTo(left, span.first)
                horizontalLineTo(left + 2f)
                verticalLineTo(span.second)
                horizontalLineTo(left)
                close()
            }
        }
    }.build()
}
