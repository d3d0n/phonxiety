package com.phonxiety.bridge.feature.calls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phonxiety.bridge.data.Speaker
import com.phonxiety.bridge.data.speakerOf
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.designsystem.component.EmptyState
import com.phonxiety.bridge.designsystem.component.ErrorCard
import com.phonxiety.bridge.designsystem.component.KeyValueRow
import com.phonxiety.bridge.designsystem.component.LoadingState
import com.phonxiety.bridge.designsystem.component.PrimaryActionButton
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.StatusLabel
import com.phonxiety.bridge.designsystem.component.StatusPill
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.designsystem.farEndLabel
import com.phonxiety.bridge.designsystem.formatDuration
import com.phonxiety.bridge.designsystem.formatElapsedTime
import com.phonxiety.bridge.designsystem.formatPhoneNumber
import com.phonxiety.bridge.designsystem.resultText
import com.phonxiety.bridge.model.CallId
import com.phonxiety.bridge.model.CallMark
import com.phonxiety.bridge.model.CallSnapshot
import com.phonxiety.bridge.model.FailureKind
import com.phonxiety.bridge.model.TranscriptTurn
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

@Composable
fun CallDetailRoute(
    callId: String,
    onBack: () -> Unit,
    onOpenLive: (String) -> Unit,
    onOpenDoctor: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CallDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(callId) { viewModel.bind(CallId(callId)) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    CallDetailScreen(
        state = state,
        onBack = onBack,
        onRefresh = viewModel::refresh,
        onLoadMoreTranscript = viewModel::loadMoreTranscript,
        onMark = viewModel::mark,
        onOpenLive = onOpenLive,
        onDownloadAudio = viewModel::downloadAudio,
        onTogglePlayback = viewModel::togglePlayback,
        onSeek = viewModel::seekTo,
        onShareAudio = {
            viewModel.audioFile()?.let { file ->
                CallSharing.shareFile(context, file, "audio/mp4", "phonxiety call ${state.callId}")
            }
        },
        onShareTranscript = {
            val file = CallSharing.transcriptFile(context, state.callId, state.transcript)
            CallSharing.shareFile(context, file, "text/plain", "phonxiety transcript ${state.callId}")
        },
        onRequestDelete = viewModel::requestDelete,
        onDismissDelete = viewModel::dismissDelete,
        onConfirmDelete = { viewModel.confirmDelete(onBack) },
        onOpenDoctor = onOpenDoctor,
        modifier = modifier
    )
}

@Composable
fun CallDetailScreen(
    state: CallDetailUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMoreTranscript: () -> Unit,
    onMark: (String) -> Unit,
    onOpenLive: (String) -> Unit,
    onDownloadAudio: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSeek: (Long) -> Unit,
    onShareAudio: () -> Unit,
    onShareTranscript: () -> Unit,
    onRequestDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDoctor: () -> Unit = {}
) {
    val snapshot = state.snapshot
    Surface(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        when {
            state.missing -> Column {
                DetailTopBar(state = state, onBack = onBack)
                EmptyState(
                    title = stringResource(R.string.call_detail_missing_title),
                    message = stringResource(R.string.call_detail_missing_body)
                )
            }

            snapshot == null && state.loading -> Column {
                DetailTopBar(state = state, onBack = onBack)
                LoadingState(message = stringResource(R.string.call_detail_loading))
            }

            snapshot == null -> Column {
                DetailTopBar(state = state, onBack = onBack)
                val failure = state.error
                ErrorCard(
                    title = stringResource(R.string.call_detail_read_failed),
                    message = failure?.message?.asString() ?: stringResource(R.string.call_detail_read_failed_body),
                    kind = failure?.kind ?: FailureKind.DAEMON,
                    output = failure?.code,
                    onRetry = onRefresh,
                    onOpenDoctor = onOpenDoctor,
                    modifier = Modifier.padding(16.dp)
                )
            }

            else -> CallDetailBody(
                state = state,
                snapshot = snapshot,
                onBack = onBack,
                onRefresh = onRefresh,
                onLoadMoreTranscript = onLoadMoreTranscript,
                onMark = onMark,
                onOpenLive = onOpenLive,
                onDownloadAudio = onDownloadAudio,
                onTogglePlayback = onTogglePlayback,
                onSeek = onSeek,
                onShareAudio = onShareAudio,
                onShareTranscript = onShareTranscript,
                onRequestDelete = onRequestDelete
            )
        }
    }
    // The question is the screen's, not the menu's: it stays drawn wherever the list is scrolled,
    // and it is still there after the composition is rebuilt.
    if (state.confirmingDelete) {
        DeleteConfirmationDialog(onDismiss = onDismissDelete, onConfirm = onConfirmDelete)
    }
}

@Composable
private fun DeleteConfirmationDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.call_detail_delete_confirm_title)) },
        text = { Text(stringResource(R.string.call_detail_delete_confirm_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.call_detail_delete_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.call_detail_delete_keep)) }
        }
    )
}

/**
 * The record top to bottom: what became of the call, what was said, how it was marked, what was
 * asked, and when. The recording is a player docked under the scroll, not a section inside it.
 */
@Composable
private fun CallDetailBody(
    state: CallDetailUiState,
    snapshot: CallSnapshot,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMoreTranscript: () -> Unit,
    onMark: (String) -> Unit,
    onOpenLive: (String) -> Unit,
    onDownloadAudio: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSeek: (Long) -> Unit,
    onShareAudio: () -> Unit,
    onShareTranscript: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var showDetails by rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize()) {
        DetailTopBar(state = state, onBack = onBack) {
            OverflowMenu(state = state, onShareTranscript = onShareTranscript, onRequestDelete = onRequestDelete)
        }
        // The menu closes on the confirmation, so the delete in flight shows here until it lands.
        if (state.deleting) {
            val deleting = stringResource(R.string.call_detail_deleting)
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = deleting }
            )
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            item { DetailCaption(state = state, snapshot = snapshot) }
            if (state.live) {
                item { LiveEntry(callId = state.callId, onOpenLive = onOpenLive) }
            }
            // A call the computer no longer has outranks a passing failure: one note, the one that holds.
            if (state.goneOnComputer) {
                item { GoneNote() }
            } else if (state.offline) {
                item { OfflineNote(onRefresh = onRefresh) }
            }
            item { ResultSection(state) }
            item { SectionDivider() }
            transcript(
                state = state,
                startedAt = snapshot.connectedAt ?: snapshot.createdAt,
                onLoadMore = onLoadMoreTranscript
            )
            item { SectionDivider() }
            item { MarksSection(state = state, onMark = onMark) }
            snapshot.request?.let { request ->
                item { SectionDivider() }
                item { BriefSection(request = request, resultFields = state.resultFields) }
            }
            item { SectionDivider() }
            item { TimingSection(snapshot) }
            item {
                TextButton(onClick = { showDetails = !showDetails }) {
                    Text(
                        stringResource(
                            if (showDetails) R.string.call_detail_details_hide else R.string.call_detail_details_show
                        )
                    )
                }
            }
            if (showDetails) {
                item { DetailsSection(snapshot) }
            }
        }
        if (state.hasRecording) {
            RecordingPlayer(
                audio = state.audio,
                onDownload = onDownloadAudio,
                onToggle = onTogglePlayback,
                onSeek = onSeek,
                onShare = onShareAudio
            )
        }
    }
}

/** Back, the number the call went to, and the screen's own actions. */
@Composable
private fun DetailTopBar(
    state: CallDetailUiState,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val number = state.snapshot?.destination?.let(::formatPhoneNumber)
    val titleStyle = MaterialTheme.typography.titleLarge.let { style ->
        if (number != null) LocalPhonxietyType.current.code(style) else style
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.call_detail_back)
            )
        }
        Text(
            text = number ?: stringResource(R.string.call_detail_fallback_title),
            style = titleStyle,
            maxLines = 3,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
                .semantics { heading() }
        )
        actions()
    }
}

/** Share and delete: occasional actions, kept off the record itself. Off while a delete runs. */
@Composable
private fun OverflowMenu(
    state: CallDetailUiState,
    onShareTranscript: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = !state.deleting) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.call_detail_more)
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.call_detail_share_transcript)) },
                onClick = {
                    open = false
                    onShareTranscript()
                },
                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                enabled = state.transcript.isNotEmpty()
            )
            val error = MaterialTheme.colorScheme.error
            DropdownMenuItem(
                text = { Text(stringResource(R.string.call_detail_delete_title)) },
                onClick = {
                    open = false
                    onRequestDelete()
                },
                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                colors = MenuDefaults.itemColors(textColor = error, leadingIconColor = error)
            )
        }
    }
}

/**
 * One line that reads as a sentence: who answered, what became of the call, how long it ran and
 * when it started. A failed outcome is coloured; a normal one is not.
 */
@Composable
private fun DetailCaption(state: CallDetailUiState, snapshot: CallSnapshot) {
    val live = state.live
    val outcome = outcomeLabel(snapshot.callOutcome)
    val phase = stateLabel(snapshot.state)
    val word = if (live) null else outcome ?: phase ?: stringResource(R.string.calls_status_unknown)
    // A finished call's state is news only when it is not the plain "ended" and the outcome word
    // is not already saying it: "Canceled" or "Failed" beside the outcome.
    val stateWord = phase
        .takeIf { !live && outcome != null && snapshot.state?.lowercase() != "ended" }
        ?.takeIf { it != word }
    val failure = failureColor(snapshot.callOutcome ?: snapshot.state)
    val farEnd = snapshot.farEnd?.takeIf { it.isNotBlank() }?.let { farEndLabel(it) }
    val duration = snapshot.computedDurationSeconds()?.let { formatElapsedTime(it.toLong()) }
    val started = snapshot.createdAt?.let(::formatDate)
    val mono = LocalPhonxietyType.current.code(MaterialTheme.typography.bodyMedium, tabular = true).toSpanStyle()
    val pieces = buildList<AnnotatedString> {
        farEnd?.let { add(AnnotatedString(it)) }
        word?.let { add(tinted(it, failure)) }
        stateWord?.let { add(tinted(it, failure)) }
        duration?.let { add(AnnotatedString(it, mono)) }
        started?.let { add(AnnotatedString(it)) }
    }
    val caption = buildAnnotatedString {
        pieces.forEachIndexed { index, piece ->
            if (index > 0) append(" · ")
            append(piece)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (live) {
            StatusPill(label = stringResource(R.string.calls_live), tone = StatusTone.ACCENT, pulse = true)
            Spacer(Modifier.width(8.dp))
        }
        if (caption.isNotEmpty()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun tinted(text: String, color: Color?): AnnotatedString = if (color == null) {
    AnnotatedString(text)
} else {
    AnnotatedString(text, SpanStyle(color = color))
}

/** A running call: the live screen is where it is heard and ended, so that is the one action. */
@Composable
private fun LiveEntry(callId: String, onOpenLive: (String) -> Unit) {
    PrimaryActionButton(
        label = stringResource(R.string.call_detail_open_live),
        onClick = { onOpenLive(callId) },
        supportingText = stringResource(R.string.call_detail_live_body),
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun OfflineNote(onRefresh: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.call_detail_offline),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onRefresh,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
            ) {
                Text(stringResource(R.string.call_detail_refresh))
            }
        }
    }
}

@Composable
private fun GoneNote() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = stringResource(R.string.call_detail_gone_on_computer),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ResultSection(state: CallDetailUiState) {
    val snapshot = state.snapshot
    val summary = snapshot?.summary
    val fields = state.summaryFields
    // Resolved before the slot: a null slot adds no row and no gap, an empty one still would.
    val statusLabel = resultLabel(snapshot?.resultStatus)
    val statusTone = if (snapshot?.resultStatus.equals("failed", ignoreCase = true)) StatusTone.NEGATIVE else StatusTone.NEUTRAL
    Section(
        title = stringResource(R.string.call_detail_result_title),
        subtitle = snapshot?.taskOutcome?.takeIf { it.isNotBlank() }?.let(::humanize),
        status = if (statusLabel != null) {
            { StatusLabel(text = statusLabel, tone = statusTone) }
        } else {
            null
        }
    ) {
        if (summary.isNullOrBlank() && fields.isEmpty()) {
            Text(
                text = stringResource(
                    if (state.live) R.string.call_detail_summary_pending else R.string.call_detail_summary_absent
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!summary.isNullOrBlank()) {
            Text(text = summary, style = MaterialTheme.typography.bodyLarge)
        }
        fields.entries.forEach { (key, value) ->
            // A boolean answers a question; a sentence is read as a sentence. Only a technical
            // value keeps tabular monospace.
            val display = resultText(
                raw = value.render(),
                boolean = (value as? JsonPrimitive)?.booleanOrNull,
                missing = value is JsonNull
            )
            KeyValueRow(label = humanize(key), value = display.text, mono = display.mono)
        }
        snapshot?.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

/**
 * The transcript as a script: one item per turn, so a long call scrolls without composing every
 * line at once. [startedAt] is when the call connected; each turn's time is counted from it.
 */
private fun LazyListScope.transcript(
    state: CallDetailUiState,
    startedAt: Double?,
    onLoadMore: () -> Unit
) {
    item {
        val count = state.transcript.size
        Section(
            title = stringResource(R.string.call_detail_transcript_title),
            subtitle = when {
                count == 0 -> stringResource(R.string.call_detail_transcript_empty)
                state.hasMoreTranscript -> pluralStringResource(R.plurals.call_detail_turns_first, count, count)
                else -> pluralStringResource(R.plurals.call_detail_turns, count, count)
            }
        ) {}
    }
    items(state.transcript) { turn -> TranscriptLine(turn = turn, startedAt = startedAt) }
    if (state.loadingTranscript || state.hasMoreTranscript) {
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                if (state.loadingTranscript) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (state.hasMoreTranscript) {
                    TextButton(onClick = onLoadMore, enabled = !state.loadingTranscript) {
                        Text(stringResource(R.string.call_detail_load_more_turns))
                    }
                }
            }
        }
    }
}

@Composable
private fun TranscriptLine(turn: TranscriptTurn, startedAt: Double?) {
    val speaker = speakerOf(turn.role)
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    val offset = turn.at?.let { at ->
        startedAt?.let { start -> formatElapsedTime((at - start).coerceAtLeast(0.0).toLong()) }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = when (speaker) {
                    Speaker.AGENT -> stringResource(R.string.call_detail_role_agent)
                    Speaker.FAR_END -> stringResource(R.string.call_detail_role_far_end)
                    Speaker.OTHER -> turn.role ?: "—"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (speaker == Speaker.AGENT) MaterialTheme.colorScheme.primary else variant
            )
            offset?.let {
                Text(
                    text = it,
                    style = LocalPhonxietyType.current.code(MaterialTheme.typography.labelMedium, tabular = true),
                    color = variant
                )
            }
        }
        Text(text = turn.text ?: "—", style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * The marks are values the owner toggles, so they stay chips. A row below names only what a chip
 * cannot show: a mark's note, its time, or a kind this build has no chip for.
 */
@Composable
private fun MarksSection(state: CallDetailUiState, onMark: (String) -> Unit) {
    Section(title = stringResource(R.string.call_detail_marks_title)) {
        FlowRowChips {
            DETAIL_MARKS.forEach { kind ->
                val selected = state.marks.any { it.mark == kind }
                FilterChip(
                    selected = selected,
                    onClick = { onMark(kind) },
                    label = { Text(markLabel(kind)) },
                    leadingIcon = { SelectedCheck(selected) },
                    enabled = !state.marking
                )
            }
        }
        state.marks
            .filter { it.note != null || it.at != null || it.mark !in DETAIL_MARKS }
            .forEach { mark: CallMark ->
                KeyValueRow(
                    label = mark.note ?: markLabel(mark.mark),
                    value = mark.at?.let(::formatDate) ?: markLabel(mark.mark)
                )
            }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowChips(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        content()
    }
}

@Composable
private fun BriefSection(request: JsonObject, resultFields: List<String>) {
    Section(title = stringResource(R.string.call_detail_brief_title)) {
        request.text("destination")?.let {
            KeyValueRow(label = stringResource(R.string.call_detail_number), value = formatPhoneNumber(it), mono = true)
        }
        request.text("goal")?.let { Text(text = it, style = MaterialTheme.typography.bodyLarge) }
        request.text("context")?.let { value ->
            KeyValueRow(label = stringResource(R.string.call_detail_context), value = value)
        }
        request.text("constraints")?.let { value ->
            KeyValueRow(label = stringResource(R.string.call_detail_constraints), value = value)
        }
        if (resultFields.isNotEmpty()) {
            KeyValueRow(
                label = stringResource(R.string.call_detail_reported_fields),
                value = resultFields.joinToString(", ") { humanize(it) }
            )
        }
        val limits = request["limits"] as? JsonObject
        limits?.text("max_duration_s")?.toLongOrNull()?.let {
            KeyValueRow(label = stringResource(R.string.call_detail_longest_call), value = formatDuration(it), mono = true)
        }
        limits?.text("ring_timeout_s")?.toLongOrNull()?.let {
            KeyValueRow(label = stringResource(R.string.call_detail_ring_timeout), value = formatDuration(it), mono = true)
        }
    }
}

@Composable
private fun TimingSection(snapshot: CallSnapshot) {
    Section(title = stringResource(R.string.call_detail_timing_title)) {
        snapshot.createdAt?.let { KeyValueRow(label = stringResource(R.string.call_detail_requested), value = formatDate(it)) }
        snapshot.connectedAt?.let { KeyValueRow(label = stringResource(R.string.call_detail_connected), value = formatDate(it)) }
        snapshot.endedAt?.let { KeyValueRow(label = stringResource(R.string.call_detail_ended), value = formatDate(it)) }
        val duration = snapshot.computedDurationSeconds()
        if (duration != null) {
            KeyValueRow(
                label = stringResource(R.string.call_detail_duration),
                value = formatElapsedTime(duration.toLong()),
                mono = true
            )
        }
        snapshot.disconnectCause?.let { cause ->
            KeyValueRow(
                label = stringResource(R.string.call_detail_disconnected_by),
                value = causeLabel(cause.text("reason"))
            )
        }
    }
}

/** The evidence behind the words: the id, the raw codes and the per-call counters. */
@Composable
private fun DetailsSection(snapshot: CallSnapshot) {
    Section(title = stringResource(R.string.call_detail_details_title)) {
        KeyValueRow(label = stringResource(R.string.call_detail_call_id), value = snapshot.callId, mono = true)
        snapshot.state?.let { KeyValueRow(label = stringResource(R.string.call_detail_raw_state), value = it, mono = true) }
        snapshot.callOutcome?.let { KeyValueRow(label = stringResource(R.string.call_detail_raw_outcome), value = it, mono = true) }
        snapshot.resultStatus?.let { KeyValueRow(label = stringResource(R.string.call_detail_raw_result), value = it, mono = true) }
        val counters = snapshot.counters
        if (counters != null && counters.isNotEmpty()) {
            HorizontalDivider()
            Text(
                text = stringResource(R.string.call_detail_counters_title),
                style = MaterialTheme.typography.titleSmall
            )
            counters.entries.forEach { (key, value) ->
                KeyValueRow(label = humanize(key), value = value.render(), mono = true)
            }
        }
    }
}

/**
 * The recording, docked under the scroll so it stays in reach while the transcript is read. Until
 * the file is on this phone the play button fetches it; then it plays, seeks and shares.
 */
@Composable
private fun RecordingPlayer(
    audio: CallAudioUiState,
    onDownload: () -> Unit,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onShare: () -> Unit
) {
    val onPhone = audio.filePath != null
    val caption = stringResource(recordingSubtitle(audio))
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = if (onPhone) onToggle else onDownload,
                        enabled = if (onPhone) audio.prepared else !audio.downloading
                    ) {
                        Icon(
                            imageVector = if (onPhone && audio.playing) PauseIcon else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(
                                when {
                                    !onPhone -> R.string.call_detail_recording_download
                                    audio.playing -> R.string.call_detail_recording_pause
                                    else -> R.string.call_detail_recording_play
                                }
                            )
                        )
                    }
                    if (onPhone) {
                        SeekBar(audio = audio, onSeek = onSeek, modifier = Modifier.weight(1f))
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(R.string.call_detail_share_audio)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.call_detail_recording_title),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(text = caption, style = MaterialTheme.typography.bodySmall, color = variant)
                            if (audio.downloading) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
                if (onPhone) {
                    PlaybackTimes(audio = audio, caption = caption)
                }
                audio.error?.let { failure ->
                    Column(modifier = Modifier.padding(start = PLAY_BUTTON_WIDTH + 12.dp, top = 4.dp)) {
                        Text(
                            text = failure.message.asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        failure.code?.let {
                            Text(
                                text = it,
                                style = LocalPhonxietyType.current.code(MaterialTheme.typography.labelSmall),
                                color = variant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekBar(audio: CallAudioUiState, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    val duration = (audio.durationMs ?: 0L).coerceAtLeast(1L)
    val name = stringResource(R.string.call_detail_recording_position)
    val positionState = stringResource(
        R.string.call_detail_recording_position_state,
        formatElapsedTime(audio.positionMs / 1000),
        formatElapsedTime((audio.durationMs ?: 0L) / 1000)
    )
    Slider(
        value = (audio.positionMs.toFloat() / duration).coerceIn(0f, 1f),
        onValueChange = { fraction -> onSeek((fraction * duration).toLong()) },
        modifier = modifier
            .padding(horizontal = 4.dp)
            .testTag(RECORDING_SEEK_TAG)
            .semantics {
                contentDescription = name
                stateDescription = positionState
            },
        enabled = audio.prepared
    )
}

/**
 * Position and length under the track, with the file's whereabouts between them. At large text
 * the caption takes its own line: between two times it would shrink to a word a line.
 */
@Composable
private fun PlaybackTimes(audio: CallAudioUiState, caption: String) {
    val stacked = LocalDensity.current.fontScale >= STACKED_AT_FONT_SCALE
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PLAY_BUTTON_WIDTH)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PlaybackTime(formatElapsedTime(audio.positionMs / 1000))
            if (stacked) {
                Spacer(Modifier.weight(1f))
            } else {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = variant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
            }
            PlaybackTime(formatElapsedTime((audio.durationMs ?: 0L) / 1000))
        }
        if (stacked) {
            Text(text = caption, style = MaterialTheme.typography.bodySmall, color = variant)
        }
    }
}

@Composable
private fun PlaybackTime(text: String) {
    Text(
        text = text,
        style = LocalPhonxietyType.current.code(MaterialTheme.typography.bodySmall, tabular = true),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Material's pause glyph: the core icon set has play but not pause. */
private val PauseIcon: ImageVector by lazy {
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

/** The recording's seek bar, for tests that measure it. */
internal const val RECORDING_SEEK_TAG = "call_detail_recording_seek"

/** The play button's touch target, so the times line up under the seek bar. */
private val PLAY_BUTTON_WIDTH = 48.dp

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

private fun JsonElement.render(): String = when (this) {
    is JsonPrimitive -> contentOrNull ?: toString()
    is JsonArray -> joinToString(", ") { it.render() }
    else -> toString()
}

/** The record carries the two timestamps; the length is their difference, not a stored field. */
internal fun CallSnapshot.computedDurationSeconds(): Double? {
    val connected = connectedAt ?: return null
    val ended = endedAt ?: return null
    return ((ended - connected).coerceAtLeast(0.0) * 10).toLong() / 10.0
}

internal val DETAIL_MARKS: List<String> = listOf("agreed", "refused", "follow-up")

/** Above this font scale the player's caption would squeeze between the two times, so it stacks. */
private const val STACKED_AT_FONT_SCALE = 1.5f
