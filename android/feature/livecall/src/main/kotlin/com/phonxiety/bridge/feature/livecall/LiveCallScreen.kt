package com.phonxiety.bridge.feature.livecall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.component.ActionEmphasis
import com.phonxiety.bridge.designsystem.component.AnimatedValueText
import com.phonxiety.bridge.designsystem.component.EmptyState
import com.phonxiety.bridge.designsystem.component.LoadingState
import com.phonxiety.bridge.designsystem.component.PrimaryActionButton
import com.phonxiety.bridge.designsystem.component.STACK_AT_FONT_SCALE
import com.phonxiety.bridge.designsystem.component.StatusLabel
import com.phonxiety.bridge.designsystem.component.StatusPill
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.designsystem.farEndLabel
import com.phonxiety.bridge.designsystem.formatPhoneNumber
import com.phonxiety.bridge.model.CallId
import kotlinx.coroutines.delay

/** Past this width the transcript stops growing: a line longer than this is hard to follow. */
private val MAX_CONTENT_WIDTH = 720.dp

/** The share of the height an ended call's result may take under its transcript. */
private const val ENDED_DETAILS_HEIGHT_FRACTION = 0.46f

/** The live call entry point; the host only supplies navigation. */
@Composable
fun LiveCallRoute(
    callId: String,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenDoctor: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LiveCallViewModel = hiltViewModel()
) {
    LaunchedEffect(callId) { viewModel.bind(CallId(callId)) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val now by tickingNow()
    KeepScreenOn()
    LiveCallScreen(
        state = state,
        onBack = onBack,
        onInstructionChange = viewModel::onInstructionChange,
        onSendInstruction = viewModel::tellAgent,
        onTogglePause = viewModel::togglePause,
        onSummarize = viewModel::summarizeNow,
        onDtmf = viewModel::sendDtmf,
        onMark = viewModel::mark,
        onHangUp = viewModel::requestHangUp,
        onConfirmHangUp = viewModel::confirmHangUp,
        onDismissHangUp = viewModel::dismissHangUp,
        onReload = viewModel::reload,
        onOpenCallScreen = viewModel::openCallScreen,
        onRetryHangUp = viewModel::hangUp,
        onOpenDetail = onOpenDetail,
        onOpenDoctor = onOpenDoctor,
        nowEpochMs = now,
        modifier = modifier
    )
}

/**
 * The supervisor. The transcript is the screen: the number and the call's phase above it, and
 * pinned under it the controls the voice backend honours, the running time and the hang-up. Each
 * control opens its own sheet, so nothing but the conversation competes for the height.
 */
@Composable
fun LiveCallScreen(
    state: LiveCallUiState,
    onBack: () -> Unit,
    onInstructionChange: (String) -> Unit,
    onSendInstruction: () -> Unit,
    onTogglePause: () -> Unit,
    onSummarize: () -> Unit,
    onDtmf: (String) -> Unit,
    onMark: (String) -> Unit,
    onHangUp: () -> Unit,
    onConfirmHangUp: () -> Unit,
    onDismissHangUp: () -> Unit,
    onReload: () -> Unit,
    onOpenCallScreen: () -> Unit,
    onRetryHangUp: () -> Unit,
    onOpenDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDoctor: () -> Unit = {},
    nowEpochMs: Long = System.currentTimeMillis()
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            when {
                state.missing -> EmptyState(
                    title = stringResource(R.string.live_call_not_found_title),
                    message = stringResource(R.string.live_call_not_found_message),
                    modifier = Modifier.align(Alignment.TopCenter)
                )

                !state.loaded && state.loading -> LoadingState(
                    message = stringResource(R.string.live_call_loading),
                    modifier = Modifier.align(Alignment.Center)
                )

                else -> LiveCallBody(
                    state = state,
                    onBack = onBack,
                    onInstructionChange = onInstructionChange,
                    onSendInstruction = onSendInstruction,
                    onTogglePause = onTogglePause,
                    onSummarize = onSummarize,
                    onDtmf = onDtmf,
                    onMark = onMark,
                    onHangUp = onHangUp,
                    onConfirmHangUp = onConfirmHangUp,
                    onDismissHangUp = onDismissHangUp,
                    onReload = onReload,
                    onOpenCallScreen = onOpenCallScreen,
                    onRetryHangUp = onRetryHangUp,
                    onOpenDetail = onOpenDetail,
                    onOpenDoctor = onOpenDoctor,
                    nowEpochMs = nowEpochMs
                )
            }
        }
    }
}

@Composable
private fun LiveCallBody(
    state: LiveCallUiState,
    onBack: () -> Unit,
    onInstructionChange: (String) -> Unit,
    onSendInstruction: () -> Unit,
    onTogglePause: () -> Unit,
    onSummarize: () -> Unit,
    onDtmf: (String) -> Unit,
    onMark: (String) -> Unit,
    onHangUp: () -> Unit,
    onConfirmHangUp: () -> Unit,
    onDismissHangUp: () -> Unit,
    onReload: () -> Unit,
    onOpenCallScreen: () -> Unit,
    onRetryHangUp: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenDoctor: () -> Unit,
    nowEpochMs: Long
) {
    // The open sheet is saved state: a rotation keeps the keypad or the half-typed instruction up.
    var openSheet by rememberSaveable { mutableStateOf<LiveCallSheet?>(null) }
    // A failure raised from inside a sheet would be drawn under its scrim: the sheet steps aside.
    LaunchedEffect(state.error) {
        if (state.error != null) openSheet = null
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val endedDetailsMaxHeight = maxHeight * ENDED_DETAILS_HEIGHT_FRACTION
        Column(
            modifier = Modifier
                .widthIn(max = MAX_CONTENT_WIDTH)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Everything above the action row shares what the row leaves: the row is measured
            // whole first, so ending the call is never clipped by a tall header, card or grid, and
            // nothing squeezed above it can draw over it.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds()
            ) {
                LiveCallHeader(state = state, onBack = onBack)
                if (state.reconnecting) {
                    ReconnectingLine(onReload = onReload)
                }
                // A failure (a refused hang-up, a dropped instruction) is never inside a sheet: it
                // explains why the pinned action did not do what it promised. It is the first row
                // of the transcript's scroll, so however tall it is, it never squeezes the action.
                val errorCard: (@Composable () -> Unit)? = state.error?.let { message ->
                    {
                        LiveCallError(
                            message = message,
                            code = state.errorCode,
                            kind = state.errorKind,
                            onReload = onReload,
                            onOpenDoctor = onOpenDoctor,
                            hangUpFailed = state.hangUpFailed,
                            onRetryHangUp = onRetryHangUp,
                            onOpenCallScreen = if (state.callScreenAction) onOpenCallScreen else null
                        )
                    }
                }
                LiveTranscript(
                    state = state,
                    onReload = onReload,
                    errorCard = errorCard,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                when {
                    !state.ended -> {
                        // A paused agent is a claim about an established call: while the link is
                        // down, or before the phone has connected, the screen says nothing about it.
                        // Listening is the normal state and needs no label.
                        if (state.phase == "active" && !state.reconnecting && state.muted) {
                            StatusLabel(
                                text = stringResource(R.string.live_call_agent_paused),
                                tone = StatusTone.WARNING,
                                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                            )
                        }
                        LiveCallControlRow(
                            state = state,
                            onTogglePause = onTogglePause,
                            onOpenSheet = { openSheet = it }
                        )
                    }

                    // A call whose end was never confirmed has no result to lead with: its card and
                    // transcript are the content, and the audio and result wait behind their controls.
                    state.phase == "unknown" -> LiveCallControlRow(
                        state = state,
                        onTogglePause = onTogglePause,
                        onOpenSheet = { openSheet = it }
                    )

                    else -> EndedDetails(
                        state = state,
                        modifier = Modifier.heightIn(max = endedDetailsMaxHeight)
                    )
                }
            }
            // Pinned in every state: ending the call must never need a scroll.
            CallActionRow(
                state = state,
                nowEpochMs = nowEpochMs,
                onHangUp = onHangUp,
                onConfirmHangUp = onConfirmHangUp,
                onDismissHangUp = onDismissHangUp,
                onOpenDetail = onOpenDetail
            )
        }
    }
    val shownSheet = openSheet?.takeIf { it.available(state) }
    if (openSheet != null && shownSheet == null) {
        // A saved sheet whose control went away is cleared, so it cannot come back on its own
        // when the control returns.
        SideEffect { openSheet = null }
    }
    shownSheet?.let { sheet ->
        LiveCallSheetHost(
            sheet = sheet,
            state = state,
            onDismiss = { openSheet = null },
            onInstructionChange = onInstructionChange,
            onSendInstruction = onSendInstruction,
            onSummarize = onSummarize,
            onDtmf = onDtmf,
            onMark = onMark,
            // A running call stays endable from every sheet: the sheet steps aside for the same
            // confirmation the pinned button asks for.
            onHangUp = if (state.ended) {
                null
            } else {
                {
                    openSheet = null
                    onHangUp()
                }
            }
        )
    }
}

/**
 * The call timer and the one action that must always be reachable: hang up while the call runs,
 * open the record once it has ended. It lives outside the transcript, so no scroll hides it.
 *
 * Hang-up is the one control that never waits for `/info`: the end-of-call path works whether or
 * not the voice backend says it honours a hang-up, so a live call is always endable.
 *
 * The timer is the platform's elapsed format in the code face, animated in place; its spoken name
 * spells the duration out, because "1:09" is read as digits. At 200 % text it sits above the
 * action instead of squeezing the button's label.
 */
@Composable
private fun CallActionRow(
    state: LiveCallUiState,
    nowEpochMs: Long,
    onHangUp: () -> Unit,
    onConfirmHangUp: () -> Unit,
    onDismissHangUp: () -> Unit,
    onOpenDetail: (String) -> Unit
) {
    val seconds = elapsedSeconds(state, nowEpochMs)
    val stacked = LocalDensity.current.fontScale >= STACK_AT_FONT_SCALE
    val timer: @Composable () -> Unit = {
        if (seconds != null) {
            val spoken = spokenDuration(seconds)
            AnimatedValueText(
                text = formatTimer(state, nowEpochMs),
                style = LocalPhonxietyType.current.code(
                    if (stacked) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    tabular = true
                ),
                modifier = Modifier.semantics { contentDescription = spoken }
            )
        }
    }
    val action: @Composable (Modifier) -> Unit = { modifier ->
        if (state.ended) {
            PrimaryActionButton(
                label = stringResource(R.string.live_call_open_record),
                onClick = { onOpenDetail(state.callId) },
                modifier = modifier,
                emphasis = ActionEmphasis.TONAL
            )
        } else {
            HangUpButton(
                state = state,
                onRequestHangUp = onHangUp,
                onConfirmHangUp = onConfirmHangUp,
                onDismissHangUp = onDismissHangUp,
                modifier = modifier
            )
        }
    }
    if (stacked) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            timer()
            action(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            timer()
            action(Modifier.weight(1f))
        }
    }
}

/**
 * The number as the owner reads it, in the code face, with who is on the line and the codec under
 * it, and the call's phase as the screen's one pill. A dropped link turns the pill to
 * Reconnecting: it never says a call is live while the link it reports through is down.
 */
@Composable
private fun LiveCallHeader(state: LiveCallUiState, onBack: () -> Unit) {
    val stacked = LocalDensity.current.fontScale >= STACK_AT_FONT_SCALE
    val pill: @Composable (Modifier) -> Unit = { modifier ->
        StatusPill(
            label = statusLabel(state),
            tone = if (state.reconnecting) StatusTone.WARNING else phaseTone(state),
            pulse = state.reconnecting || (!state.ended && state.phase == "dialing"),
            modifier = modifier
        )
    }
    val destination = state.destination?.let(::formatPhoneNumber)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(com.phonxiety.bridge.designsystem.R.string.designsystem_action_back),
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = destination ?: stringResource(R.string.live_call_fallback_title),
                    style = if (destination != null) {
                        LocalPhonxietyType.current.code(MaterialTheme.typography.titleLarge, tabular = true)
                    } else {
                        MaterialTheme.typography.titleLarge
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                val detail = listOfNotNull(
                    state.farEnd?.takeIf { it.isNotBlank() }?.let { farEndLabel(it) },
                    state.audioCodec?.takeIf { it.isNotBlank() }
                        ?.let { stringResource(R.string.live_call_audio_codec, humanizeToken(it)) }
                ).joinToString(" · ")
                if (detail.isNotEmpty()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // At 200 % text the pill would squeeze the number to an ellipsis, so it drops under
            // the header at the app's stacking scale.
            if (!stacked) {
                Spacer(Modifier.width(8.dp))
                pill(Modifier)
            }
        }
        if (stacked) {
            pill(Modifier.padding(start = 48.dp, top = 4.dp))
        }
    }
}

/** The dropped link in one flat line, with the action that reads the record again. */
@Composable
private fun ReconnectingLine(onReload: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.live_call_reconnect_banner),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onReload) {
            Text(stringResource(R.string.live_call_reconnect_action))
        }
    }
}

/** Requests the wake lock the plan promises while this screen is visible. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }
}

/** One tick per second for the timer; the call record is the only source of the start time. */
@Composable
private fun tickingNow(): androidx.compose.runtime.State<Long> = produceState(initialValue = System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(1_000)
    }
}
