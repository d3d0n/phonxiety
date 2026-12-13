package com.phonxiety.bridge.feature.dashboard.cards

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.StatTone
import com.phonxiety.bridge.feature.dashboard.R
import com.phonxiety.bridge.feature.dashboard.shortEndpoint
import com.phonxiety.bridge.model.LinkKind
import com.phonxiety.bridge.model.LinkState

/**
 * The link's own details below the status header: how often it reconnected and which endpoint it
 * reached. The path, transport, latency and uptime are already the header's second line.
 */
@Composable
internal fun LinkSection(link: LinkState.Up) {
    Section(title = stringResource(R.string.dashboard_link_title)) {
        ValueRow(
            label = stringResource(R.string.dashboard_reconnects),
            value = link.reconnects.toString(),
            mono = true
        )
        link.address?.let { address ->
            ValueRow(
                label = stringResource(R.string.dashboard_endpoint),
                value = shortEndpoint(address),
                mono = true
            )
            EndpointDisclosure(address)
        }
    }
}

/**
 * The whole endpoint id on request. The row keeps the short form so it stays a row; a reader who
 * needs the key — to pair, or to compare with the computer — opens it here, selectable and
 * wrapped, in the code face.
 */
@Composable
internal fun EndpointDisclosure(address: String) {
    var shown by rememberSaveable(address) { mutableStateOf(false) }
    TextButton(onClick = { shown = !shown }) {
        Text(stringResource(if (shown) R.string.dashboard_endpoint_hide else R.string.dashboard_endpoint_show))
    }
    if (shown) {
        SelectionContainer {
            Text(
                text = address,
                style = LocalPhonxietyType.current.code(MaterialTheme.typography.bodySmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

/** A latency is coloured only when it is not normal: slow from 150 ms, bad past 400 ms. */
internal fun rttTone(rttMs: Long?): StatTone = when {
    rttMs == null || rttMs <= 150 -> StatTone.NEUTRAL
    rttMs <= 400 -> StatTone.WARNING
    else -> StatTone.NEGATIVE
}

/** The transport the daemon reports, in its own name. */
@Composable
internal fun linkKindLabel(kind: LinkKind): String = stringResource(
    when (kind) {
        LinkKind.IROH -> R.string.dashboard_link_kind_iroh
        LinkKind.WEBSOCKET -> R.string.dashboard_link_kind_websocket
        LinkKind.TAILSCALE -> R.string.dashboard_link_kind_tailscale
    }
)
