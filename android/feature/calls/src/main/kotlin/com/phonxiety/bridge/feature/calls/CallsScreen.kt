package com.phonxiety.bridge.feature.calls

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.RegisterScrollToTop
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.designsystem.component.EmptyState
import com.phonxiety.bridge.designsystem.component.ErrorCard
import com.phonxiety.bridge.designsystem.component.LoadingState
import com.phonxiety.bridge.designsystem.component.StatusPill
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.designsystem.farEndLabel
import com.phonxiety.bridge.designsystem.formatPhoneNumber
import com.phonxiety.bridge.model.CallSummary
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/** The history entry point; the host supplies navigation only. */
@Composable
fun CallsRoute(
    onOpenCall: (String) -> Unit,
    onOpenDoctor: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CallsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CallsScreen(
        state = state,
        onRefresh = viewModel::refresh,
        onLoadMore = viewModel::loadMore,
        onQueryChange = viewModel::setQuery,
        onOutcomeChange = viewModel::setOutcome,
        onFarEndChange = viewModel::setFarEnd,
        onClearFilters = viewModel::clearFilters,
        onOpenCall = onOpenCall,
        onOpenDoctor = onOpenDoctor,
        modifier = modifier
    )
}

/** The list: every call the bridge kept, filterable, searchable, and readable offline. */
@Composable
fun CallsScreen(
    state: CallsUiState,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onQueryChange: (String) -> Unit,
    onOutcomeChange: (String?) -> Unit,
    onFarEndChange: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenCall: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDoctor: () -> Unit = {}
) {
    // The history list is the screen's scroll surface, so the section's re-tap belongs here.
    // The list state outlives the list itself, so a dispatch while the page is still loading is a
    // safe no-op instead of a crash in the host.
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    RegisterScrollToTop("calls") {
        scope.launch { listState.animateScrollToItem(0) }
    }
    Surface(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(R.string.calls_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                    .semantics { heading() }
            )
            SearchField(query = state.filter.query, onQueryChange = onQueryChange)
            FilterRow(
                state = state,
                onOutcomeChange = onOutcomeChange,
                onFarEndChange = onFarEndChange,
                onClearFilters = onClearFilters
            )
            if (state.offline) {
                OfflineBanner(onRefresh = onRefresh)
            }
            val failure = state.error
            if (failure != null && !state.offline) {
                ErrorCard(
                    title = stringResource(R.string.calls_refresh_failed),
                    message = failure.message.asString(),
                    kind = failure.kind,
                    output = failure.code,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    onRetry = onRefresh,
                    onOpenDoctor = onOpenDoctor
                )
            }
            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    !state.loaded -> LoadingState(message = stringResource(R.string.calls_loading))

                    state.calls.isEmpty() -> EmptyState(
                        title = stringResource(
                            if (state.filtered) R.string.calls_empty_filtered_title else R.string.calls_empty_title
                        ),
                        message = stringResource(
                            if (state.filtered) R.string.calls_empty_filtered_body else R.string.calls_empty_body
                        ),
                        action = if (state.filtered) {
                            { TextButton(onClick = onClearFilters) { Text(stringResource(R.string.calls_filter_clear)) } }
                        } else {
                            null
                        }
                    )

                    else -> CallsList(
                        state = state,
                        listState = listState,
                        onOpenCall = onOpenCall,
                        onLoadMore = onLoadMore
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        placeholder = { Text(stringResource(R.string.calls_search)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.calls_clear_search),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        // The search filters what is already on screen as the reader types, so the keyboard's own
        // action finishes the search instead of inserting a newline or hopping to another field.
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Search,
            autoCorrectEnabled = false
        ),
        keyboardActions = searchKeyboardActions(focusManager, keyboard),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}

/**
 * The keyboard's Search action finishes the search: the field lets go and the keyboard goes with
 * it. Kept as two functions so the dismissal itself is testable without a real IME.
 */
internal fun searchKeyboardActions(
    focusManager: FocusManager,
    keyboard: SoftwareKeyboardController?
): KeyboardActions = KeyboardActions(onSearch = { dismissSearch(focusManager, keyboard) })

internal fun dismissSearch(focusManager: FocusManager, keyboard: SoftwareKeyboardController?) {
    focusManager.clearFocus()
    keyboard?.hide()
}

/**
 * One scrolling row of filters: the call's outcome, a thin rule, then what answered at the far end.
 * The chip label is the word a person reads; the stored value stays the daemon's key. The row
 * scrolls instead of wrapping, so the list keeps its height whatever the font scale. Clear
 * filters sits after the scroller, outside it, so appearing never shifts a chip.
 */
@Composable
private fun FilterRow(
    state: CallsUiState,
    onOutcomeChange: (String?) -> Unit,
    onFarEndChange: (String?) -> Unit,
    onClearFilters: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = state.filter.outcome == null,
                onClick = { onOutcomeChange(null) },
                label = { Text(stringResource(R.string.calls_filter_all)) },
                leadingIcon = { SelectedCheck(state.filter.outcome == null) }
            )
            state.outcomes.forEach { outcome ->
                val selected = state.filter.outcome == outcome
                FilterChip(
                    selected = selected,
                    onClick = { onOutcomeChange(if (selected) null else outcome) },
                    label = { Text(outcomeLabel(outcome) ?: humanize(outcome)) },
                    leadingIcon = { SelectedCheck(selected) }
                )
            }
            if (state.farEnds.isNotEmpty()) {
                VerticalDivider(modifier = Modifier.height(24.dp))
                state.farEnds.forEach { farEnd ->
                    val selected = state.filter.farEnd == farEnd
                    FilterChip(
                        selected = selected,
                        onClick = { onFarEndChange(if (selected) null else farEnd) },
                        label = { Text(farEndLabel(farEnd)) },
                        leadingIcon = { SelectedCheck(selected) }
                    )
                }
            }
        }
        // A loaded list with nothing matching shows the same action in its empty state: one button,
        // one word. Before the list has loaded (or after a failed refresh) only this row offers it,
        // on its own line under the chips so no chip moves and it is on screen without scrolling.
        if (state.filtered && (!state.loaded || state.calls.isNotEmpty())) {
            TextButton(onClick = onClearFilters, modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(stringResource(R.string.calls_filter_clear))
            }
        }
    }
}

/** Selection is a shape as well as a tint, so a chip never relies on colour alone. */
@Composable
internal fun SelectedCheck(selected: Boolean) {
    if (selected) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            modifier = Modifier.size(FilterChipDefaults.IconSize)
        )
    }
}

@Composable
private fun OfflineBanner(onRefresh: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.calls_offline),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onRefresh,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
            ) {
                Text(stringResource(R.string.calls_retry))
            }
        }
    }
}

@Composable
private fun CallsList(
    state: CallsUiState,
    listState: LazyListState,
    onOpenCall: (String) -> Unit,
    onLoadMore: () -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    ) {
        items(state.calls, key = { it.callId }) { call ->
            CallRow(call = call, onClick = { onOpenCall(call.callId) })
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
        if (state.loadingMore) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        } else if (state.hasMore) {
            // The sentinel is composed only when the reader reaches it, so the next page is
            // requested from the list itself instead of reading scroll geometry in composition.
            item {
                LaunchedEffect(state.calls.size) { onLoadMore() }
                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        } else {
            item {
                Text(
                    text = stringResource(R.string.calls_end_of_history),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
    }
}

/**
 * Two lines, three facts: the number with when it happened, then what became of the call and what
 * it was about. A recording is a glyph at the end, and only a live call carries a pill.
 */
@Composable
private fun CallRow(call: CallSummary, onClick: () -> Unit) {
    // At 200 % text the moment beside the number leaves it three groups a line, so it moves under.
    val stacked = LocalDensity.current.fontScale >= STACKED_AT_FONT_SCALE
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    val number = call.destination?.let(::formatPhoneNumber) ?: stringResource(R.string.calls_unknown_number)
    val numberStyle = LocalPhonxietyType.current.code(MaterialTheme.typography.titleMedium)
    val moment = call.createdAt?.let(::formatListMoment)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(
                onClickLabel = stringResource(R.string.calls_open_call),
                role = Role.Button,
                onClick = onClick
            )
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        if (stacked) {
            Text(text = number, style = numberStyle)
            moment?.let { Text(text = it, style = MaterialTheme.typography.bodySmall, color = variant) }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(text = number, style = numberStyle, modifier = Modifier.weight(1f))
                moment?.let {
                    Spacer(Modifier.width(8.dp))
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = variant)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (call.live) {
                StatusPill(
                    label = stringResource(R.string.calls_live),
                    tone = StatusTone.ACCENT,
                    pulse = true
                )
            } else {
                Text(
                    text = outcomeLabel(call.callOutcome)
                        ?: stateLabel(call.state)
                        ?: stringResource(R.string.calls_status_unknown),
                    style = MaterialTheme.typography.bodyMedium,
                    color = failureColor(call.callOutcome ?: call.state) ?: variant
                )
            }
            Text(
                text = " · ",
                style = MaterialTheme.typography.bodyMedium,
                color = variant
            )
            Text(
                text = call.summary ?: call.goal ?: stringResource(R.string.calls_no_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = variant,
                maxLines = 1,
                // A preview that stops mid-word looks broken; the ellipsis says the rest is one tap
                // away on the call's own screen.
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (call.hasRecording) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = RecordingGlyph,
                    contentDescription = stringResource(R.string.calls_recording_available),
                    tint = variant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

internal fun formatDate(epochSeconds: Double): String {
    val millis = (epochSeconds * 1000).toLong()
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
}

/** A list row's moment: the time for a call made today, the date for an older one. */
internal fun formatListMoment(epochSeconds: Double): String {
    val millis = (epochSeconds * 1000).toLong()
    val format = if (DateUtils.isToday(millis)) {
        DateFormat.getTimeInstance(DateFormat.SHORT)
    } else {
        DateFormat.getDateInstance(DateFormat.MEDIUM)
    }
    return format.format(Date(millis))
}

/** Material's microphone glyph: the core icon set has none. */
private val RecordingGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "Recording",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = addPathNodes(
            "M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3z" +
                "M17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11L5,11c0,3.41 2.72,6.23 6,6.72L11,21h2v-3.28" +
                "c3.28,-0.48 6,-3.3 6,-6.72h-1.7z"
        ),
        fill = SolidColor(Color.Black)
    ).build()
}

/** Above this font scale the moment beside a row's number would squeeze it, so it moves under. */
private const val STACKED_AT_FONT_SCALE = 1.5f
