package com.phonxiety.bridge.feature.dashboard.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.BrandLockup
import com.phonxiety.bridge.designsystem.component.AnimatedValueText
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.designsystem.formatDuration
import com.phonxiety.bridge.feature.dashboard.R
import com.phonxiety.bridge.model.LinkState
import com.phonxiety.bridge.model.PathKind

/** The logo at the top of Home. */
@Composable
internal fun DashboardHeader() {
    BrandLockup(height = 22.dp)
}

/**
 * The one answer Home gives first: is the phone linked to the computer, and how. The state is a
 * word in a headline style beside a dot in its tone; under it one grey line carries the path, the
 * transport, the median latency and how long the link has been up. While the link is down the
 * line is the explanation instead, with the link test under it.
 */
@Composable
internal fun LinkStatusHeader(
    link: LinkState,
    paired: Boolean,
    nowEpochMs: Long,
    onRunLinkTest: () -> Unit
) {
    val (word, tone) = when {
        !paired -> stringResource(R.string.dashboard_status_not_paired) to StatusTone.NEUTRAL
        link is LinkState.Up -> stringResource(R.string.dashboard_status_linked) to StatusTone.POSITIVE
        link is LinkState.Connecting -> stringResource(R.string.dashboard_status_connecting) to StatusTone.WARNING
        else -> stringResource(R.string.dashboard_status_offline) to StatusTone.NEGATIVE
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToneDot(tone = tone, size = 12.dp)
            Spacer(Modifier.width(10.dp))
            AnimatedValueText(
                text = word,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (paired) {
            when (link) {
                is LinkState.Up -> LinkRoute(link, nowEpochMs)

                is LinkState.Connecting -> LinkDown(
                    explanation = stringResource(R.string.dashboard_connecting_trying, linkKindLabel(link.candidate)),
                    onRunLinkTest = onRunLinkTest
                )

                LinkState.Offline -> LinkDown(
                    explanation = stringResource(R.string.dashboard_link_offline),
                    onRunLinkTest = onRunLinkTest
                )
            }
        }
    }
}

/** "Direct · iroh · 41 ms · Up for 12 min"; a screen reader hears each fact with its name. */
@Composable
private fun LinkRoute(link: LinkState.Up, nowEpochMs: Long) {
    val path = when (link.path) {
        PathKind.DIRECT -> stringResource(R.string.dashboard_path_direct)
        PathKind.RELAY -> stringResource(R.string.dashboard_path_relay)
        PathKind.UNKNOWN -> null
    }
    val transport = linkKindLabel(link.kind)
    val latency = link.rttMs?.let { withUnit(it, UNIT_MILLISECONDS) }
    val upFor = stringResource(R.string.dashboard_up_for)
    val uptime = formatDuration(secondsBetween(link.sinceEpochMs, nowEpochMs))
    val line = joinLine(
        listOfNotNull(
            path?.let { LinePart(it) },
            LinePart(transport),
            latency?.let { LinePart(it, mono = true, tone = rttTone(link.rttMs)) },
            LinePart(uptime, mono = true, label = upFor)
        )
    )
    val latencyLabel = stringResource(R.string.dashboard_latency_median)
    val spoken = listOfNotNull(
        path,
        transport,
        latency?.let { "$latencyLabel $it" },
        "$upFor $uptime"
    ).joinToString(", ")
    Text(
        text = line,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { contentDescription = spoken }
    )
}

@Composable
private fun LinkDown(explanation: String, onRunLinkTest: () -> Unit) {
    Text(
        text = explanation,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    TextButton(onClick = onRunLinkTest) {
        Text(stringResource(R.string.dashboard_link_test))
    }
}
