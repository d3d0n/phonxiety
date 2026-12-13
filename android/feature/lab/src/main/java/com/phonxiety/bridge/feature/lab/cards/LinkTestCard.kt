package com.phonxiety.bridge.feature.lab.cards

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.LocalStatusColors
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.designsystem.component.ErrorCard
import com.phonxiety.bridge.designsystem.component.KeyValueRow
import com.phonxiety.bridge.designsystem.component.PrimaryActionButton
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.StatusLabel
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.feature.lab.LabCallbacks
import com.phonxiety.bridge.feature.lab.LinkTestUi
import com.phonxiety.bridge.feature.lab.LocalLabClock
import com.phonxiety.bridge.feature.lab.MILLIS_UNIT
import com.phonxiety.bridge.feature.lab.R
import com.phonxiety.bridge.feature.lab.RttHistoryChart
import com.phonxiety.bridge.feature.lab.codecLabel
import com.phonxiety.bridge.feature.lab.localTime
import com.phonxiety.bridge.feature.lab.millisText
import com.phonxiety.bridge.feature.lab.monoMillis
import com.phonxiety.bridge.feature.lab.percentText
import com.phonxiety.bridge.feature.lab.rateLabel
import com.phonxiety.bridge.feature.lab.tone
import com.phonxiety.bridge.feature.lab.transportLabel
import com.phonxiety.bridge.feature.lab.verdictLabel
import com.phonxiety.bridge.model.LinkTestResult

/** The codecs the link test offers; null lets the bridge pick. */
private val LINK_CODECS: List<String?> = listOf(null, "opus", "pcm")

/** The transports the link test offers, in the daemon's words. */
private val LINK_TRANSPORTS = listOf("stream", "datagram")

/** How many past runs the history lists as rows; the chart above them draws every stored run. */
private const val HISTORY_ROWS = 5

@Composable
internal fun LinkTestCard(link: LinkTestUi, callbacks: LabCallbacks) {
    val seconds = link.seconds.toInt()
    Section(
        title = stringResource(R.string.lab_link_title),
        subtitle = stringResource(R.string.lab_link_subtitle)
    ) {
        SegmentedChoice(
            label = stringResource(R.string.lab_link_codec),
            options = LINK_CODECS,
            selected = link.codec,
            onSelect = callbacks.onLinkCodec,
            optionLabel = { codecLabel(it) }
        )
        SegmentedChoice(
            label = stringResource(R.string.lab_link_transport),
            options = LINK_TRANSPORTS,
            selected = link.transport,
            onSelect = callbacks.onLinkTransport,
            optionLabel = { transportLabel(it) }
        )
        LabeledSlider(
            name = stringResource(R.string.lab_link_duration),
            valueText = stringResource(R.string.lab_link_duration_state, seconds),
            value = link.seconds,
            onValueChange = callbacks.onLinkSeconds,
            valueRange = 1f..30f
        )
        PrimaryActionButton(
            label = stringResource(if (link.running) R.string.lab_link_running else R.string.lab_link_run),
            onClick = callbacks.onRunLinkTest,
            enabled = !link.running,
            busy = link.running
        )
        if (link.running) {
            Text(
                text = stringResource(R.string.lab_link_sending, seconds),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        link.error?.let { failure ->
            ErrorCard(
                title = stringResource(R.string.lab_link_failed),
                message = failure.message.asString(),
                kind = failure.kind,
                output = failure.code,
                onRetry = callbacks.onRunLinkTest,
                onOpenDoctor = callbacks.onOpenDoctor
            )
        }
        link.last?.let { result ->
            HorizontalDivider()
            LinkResult(result)
        }
    }
}

/**
 * Past runs, newest first: the p95 trend with its newest value at the end, then one row per run.
 * Nothing at all before the first run.
 */
@Composable
internal fun LinkHistorySection(history: List<LinkTestResult>) {
    if (history.isEmpty()) return
    Section(title = stringResource(R.string.lab_history_title)) {
        RttHistoryChart(history.mapNotNull { it.p95 }.reversed())
        Column {
            history.take(HISTORY_ROWS).forEach { run -> HistoryRow(run) }
        }
    }
}

/**
 * The result of the last run: the p95 as the one large figure, coloured by the verdict, with the
 * verdict in words under it; every other measurement on its own labelled row.
 */
@Composable
private fun LinkResult(result: LinkTestResult) {
    val none = stringResource(R.string.lab_none)
    val tone = result.tone()
    val figureColor = toneColor(tone)
    val type = LocalPhonxietyType.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Text(
            text = stringResource(R.string.lab_stat_p95),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row {
            Text(
                text = result.p95?.toString() ?: none,
                style = type.code(MaterialTheme.typography.displayMedium, tabular = true),
                color = if (result.p95 != null) figureColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline()
            )
            if (result.p95 != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = MILLIS_UNIT,
                    style = type.code(MaterialTheme.typography.titleMedium),
                    color = figureColor,
                    modifier = Modifier.alignByBaseline()
                )
            }
        }
        StatusLabel(
            text = verdictLabel(result.verdict, result.healthy),
            tone = tone,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        Text(
            text = stringResource(R.string.lab_stat_p95_caption),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    KeyValueRow(
        label = stringResource(R.string.lab_stat_median),
        value = result.p50?.let(::monoMillis) ?: none,
        mono = true
    )
    KeyValueRow(
        label = stringResource(R.string.lab_stat_worst),
        value = result.max?.let(::monoMillis) ?: none,
        mono = true
    )
    KeyValueRow(
        label = stringResource(R.string.lab_stat_loss),
        value = result.loss?.let(::percentText) ?: none,
        mono = true
    )
    LinkTestDetails(result)
}

/** The verdict's colour for a figure: the tone's text colour, so it reads on the page background. */
@Composable
private fun toneColor(tone: StatusTone): Color {
    val status = LocalStatusColors.current
    return when (tone) {
        StatusTone.POSITIVE -> status.positive.content
        StatusTone.WARNING -> status.warning.content
        StatusTone.NEGATIVE -> status.negative.content
        StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
        StatusTone.ACCENT -> status.accent.content
    }
}

/** One past run: when as the headline, codec, p95 and loss under it, the verdict at the end. */
@Composable
private fun HistoryRow(run: LinkTestResult) {
    val none = stringResource(R.string.lab_none)
    val p95 = run.p95?.let(::millisText) ?: none
    val loss = run.loss?.let(::percentText) ?: none
    ResultRow(
        headline = localTime(run.at, LocalLabClock.current()) ?: none,
        supporting = monoValues(
            stringResource(R.string.lab_history_row, codecLabel(run.codec), p95, loss),
            p95,
            loss
        ),
        status = verdictLabel(run.verdict, run.healthy),
        tone = run.tone()
    )
}

/** Each measured fact on its own labelled row, so no value travels without its name. */
@Composable
private fun LinkTestDetails(result: LinkTestResult) {
    result.route?.takeIf { it.isNotBlank() }?.let {
        KeyValueRow(label = stringResource(R.string.lab_link_path), value = it)
    }
    result.transport?.let {
        KeyValueRow(label = stringResource(R.string.lab_link_transport), value = transportLabel(it))
    }
    result.throughputBps?.let {
        KeyValueRow(label = stringResource(R.string.lab_link_throughput), value = rateLabel(it), mono = true)
    }
    val frames = result.frames
    if (frames.sent > 0) {
        KeyValueRow(
            label = stringResource(R.string.lab_link_frames),
            value = stringResource(R.string.lab_link_frames_value, frames.echoed, frames.sent),
            mono = true
        )
    }
}
