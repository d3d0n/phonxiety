package com.phonxiety.bridge.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.PhoneCodec
import com.phonxiety.bridge.PhoneSettings
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.designsystem.component.ErrorCard
import com.phonxiety.bridge.designsystem.component.ListRow
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.ToggleRow
import com.phonxiety.bridge.net.ConnectionMode
import com.phonxiety.bridge.net.RelayModeSetting
import com.phonxiety.bridge.net.RelayOptions
import kotlin.math.roundToInt

/** Connection: the transport, the iroh relays and the addresses the daemon reported. */
@Composable
internal fun ConnectionPage(phone: PhoneSettings, connection: ConnectionUi, callbacks: SettingsCallbacks) {
    RadioGroup(
        title = stringResource(R.string.settings_connection_transport),
        choices = ConnectionMode.entries.map { Choice(it, stringResource(it.labelRes())) },
        selected = ConnectionMode.of(phone.connectionMode),
        onSelect = { callbacks.onConnectionMode(it.wire) }
    ) {
        Paragraph(stringResource(R.string.settings_connection_help))
    }

    val relayMode = RelayModeSetting.of(phone.relayMode)
    RadioGroup(
        title = stringResource(R.string.settings_connection_relays),
        choices = RelayModeSetting.entries.map { Choice(it, stringResource(it.labelRes())) },
        selected = relayMode,
        onSelect = { callbacks.onRelayMode(it.wire) }
    ) {
        when (relayMode) {
            RelayModeSetting.CUSTOM -> FormField(
                label = stringResource(R.string.settings_connection_relays_custom),
                value = RelayOptions.join(phone.relayUrls),
                singleLine = false,
                url = true
            ) { callbacks.onRelayUrls(it) }

            RelayModeSetting.DAEMON -> {
                val daemonRelays = phone.daemonRelayUrls
                Paragraph(
                    if (daemonRelays.isEmpty()) {
                        stringResource(R.string.settings_connection_relays_none)
                    } else {
                        stringResource(R.string.settings_connection_relays_from_daemon, daemonRelays.joinToString())
                    }
                )
            }

            else -> Unit
        }
    }

    Section(title = stringResource(R.string.settings_connection_addresses)) {
        connection.error?.let {
            ErrorCard(
                title = stringResource(R.string.settings_connection_addresses_error_title),
                message = stringResource(R.string.settings_connection_addresses_error_message),
                kind = connection.errorKind,
                output = it.asString(),
                onRetry = callbacks.onRefreshCandidates,
                onOpenDoctor = callbacks.onOpenDoctor
            )
        }
        if (connection.candidates.isEmpty()) {
            Paragraph(stringResource(R.string.settings_connection_addresses_none))
        } else {
            ListRow(
                headline = pluralStringResource(
                    R.plurals.settings_connection_addresses_count,
                    connection.candidates.size,
                    connection.candidates.size
                ),
                supporting = stringResource(
                    R.string.settings_connection_addresses_split,
                    connection.lanCount,
                    connection.tailnetCount
                )
            )
        }
        InlineTextButton(
            label = stringResource(
                if (connection.refreshing) R.string.settings_connection_reading else R.string.settings_connection_reload
            ),
            onClick = callbacks.onRefreshCandidates,
            enabled = !connection.refreshing
        )
    }
}

/** Audio: the codec the phone asks for, its bitrate ceiling and the Wi-Fi lock. */
@Composable
internal fun AudioPage(phone: PhoneSettings, callbacks: SettingsCallbacks) {
    Text(
        text = stringResource(R.string.settings_audio_next_call),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
    RadioGroup(
        title = stringResource(R.string.settings_audio_codec),
        choices = listOf(
            Choice(PhoneCodec.AUTO, stringResource(R.string.settings_codec_auto)),
            Choice(PhoneCodec.OPUS, stringResource(R.string.settings_codec_opus)),
            Choice(PhoneCodec.PCM, stringResource(R.string.settings_codec_pcm))
        ),
        selected = PhoneCodec.normalize(phone.preferredCodec),
        onSelect = callbacks.onCodec
    )
    BitrateControl(phone, callbacks)
    Section(title = stringResource(R.string.settings_audio_group_wifi)) {
        ToggleRow(
            title = stringResource(R.string.settings_toggle_wifi_title),
            detail = stringResource(R.string.settings_toggle_wifi_detail),
            checked = phone.wifiLowLatency,
            onCheckedChange = callbacks.onWifiLowLatency
        )
        ToggleRow(
            title = stringResource(R.string.settings_toggle_thermal_title),
            detail = stringResource(R.string.settings_toggle_thermal_detail),
            checked = phone.thermalAwareness,
            onCheckedChange = callbacks.onThermalAwareness
        )
        ToggleRow(
            title = stringResource(R.string.settings_toggle_battery_title),
            detail = stringResource(R.string.settings_toggle_battery_detail, AutoTune.LOW_BATTERY_PERCENT),
            checked = phone.batteryAwareness,
            onCheckedChange = callbacks.onBatteryAwareness
        )
    }
}

/**
 * The bitrate ceiling: its name with the value at the end, then the slider. The slider's ticks
 * cannot land on every 4 kbit/s step the phone accepts, so the minus and plus buttons stay beside it.
 */
@Composable
private fun BitrateControl(phone: PhoneSettings, callbacks: SettingsCallbacks) {
    var slider by remember(phone.maxBitrate) { mutableFloatStateOf(phone.maxBitrate.toFloat()) }
    val name = stringResource(R.string.settings_audio_bitrate)
    val valueText = formatKbit(slider.roundToInt())
    Column(modifier = Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ListRow(headline = name, value = valueText, valueMono = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton(
                symbol = "−",
                label = stringResource(R.string.settings_audio_lower_bitrate),
                enabled = phone.maxBitrate > PhoneSettings.MIN_BITRATE
            ) {
                callbacks.onMaxBitrate((phone.maxBitrate - BITRATE_STEP).coerceAtLeast(PhoneSettings.MIN_BITRATE))
            }
            Slider(
                value = slider,
                onValueChange = { slider = it },
                onValueChangeFinished = {
                    callbacks.onMaxBitrate(
                        slider.roundToInt().coerceIn(PhoneSettings.MIN_BITRATE, PhoneSettings.MAX_BITRATE)
                    )
                },
                valueRange = PhoneSettings.MIN_BITRATE.toFloat()..PhoneSettings.MAX_BITRATE.toFloat(),
                steps = BITRATE_STEPS,
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = name
                        stateDescription = valueText
                    }
            )
            StepButton(
                symbol = "+",
                label = stringResource(R.string.settings_audio_raise_bitrate),
                enabled = phone.maxBitrate < PhoneSettings.MAX_BITRATE
            ) {
                callbacks.onMaxBitrate((phone.maxBitrate + BITRATE_STEP).coerceAtMost(PhoneSettings.MAX_BITRATE))
            }
        }
        Paragraph(
            stringResource(
                R.string.settings_audio_bitrate_range,
                formatKbit(PhoneSettings.MIN_BITRATE),
                formatKbit(PhoneSettings.MAX_BITRATE)
            )
        )
    }
}

@Composable
private fun StepButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = label },
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(symbol)
    }
}

/** Device: how much the in-app log viewer keeps. */
@Composable
internal fun DevicePage(phone: PhoneSettings, callbacks: SettingsCallbacks) {
    RadioGroup(
        title = stringResource(R.string.settings_device_log_level),
        choices = PhoneSettings.LOG_LEVELS.map { Choice(it, stringResource(logLevelLabel(it))) },
        selected = phone.logLevel,
        onSelect = callbacks.onLogLevel
    ) {
        Paragraph(stringResource(R.string.settings_device_help))
    }
}

private const val BITRATE_STEP = 4_000
private const val BITRATE_STEPS = 11
