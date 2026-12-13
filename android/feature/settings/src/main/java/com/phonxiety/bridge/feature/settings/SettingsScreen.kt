package com.phonxiety.bridge.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phonxiety.bridge.PhoneCodec
import com.phonxiety.bridge.PhoneSettings
import com.phonxiety.bridge.designsystem.PhonxietyTheme
import com.phonxiety.bridge.designsystem.RegisterScrollToTop
import com.phonxiety.bridge.designsystem.UiText
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.designsystem.component.ListRow
import com.phonxiety.bridge.designsystem.component.ScreenScaffold
import com.phonxiety.bridge.net.ConnectionMode
import com.phonxiety.bridge.net.RelayModeSetting
import kotlinx.coroutines.launch

/** Every action the settings screen offers; the route wires them to [SettingsViewModel]. */
data class SettingsCallbacks(
    val onBack: () -> Unit = {},
    val onForm: ((DaemonForm) -> DaemonForm) -> Unit = {},
    val onSaveDaemon: () -> Unit = {},
    val onRefreshDaemon: () -> Unit = {},
    val onCodec: (String) -> Unit = {},
    val onMaxBitrate: (Int) -> Unit = {},
    val onWifiLowLatency: (Boolean) -> Unit = {},
    val onThermalAwareness: (Boolean) -> Unit = {},
    val onBatteryAwareness: (Boolean) -> Unit = {},
    val onLogLevel: (String) -> Unit = {},
    val onAutoTune: (Boolean) -> Unit = {},
    val onEvaluateNow: () -> Unit = {},
    val onRevertChange: (String) -> Unit = {},
    val onRevertEverything: () -> Unit = {},
    val onConnectionMode: (String) -> Unit = {},
    val onRelayMode: (String) -> Unit = {},
    val onRelayUrls: (String) -> Unit = {},
    val onRefreshCandidates: () -> Unit = {},
    val onOpenDoctor: () -> Unit = {},
    val onOpenUpdates: () -> Unit = {}
)

/** Settings and auto-tune; the daemon's values and the phone's own, side by side. */
@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenDoctor: () -> Unit,
    onOpenUpdates: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val message = state.message?.asString(resources)
    val undoLabel = stringResource(R.string.settings_autotune_undo)
    LaunchedEffect(state.message) {
        if (message == null) return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = message,
            actionLabel = if (state.undoAvailable) undoLabel else null,
            withDismissAction = false,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoRevertEverything()
        viewModel.consumeMessage()
    }
    SettingsScreen(
        state = state,
        callbacks = SettingsCallbacks(
            onBack = onBack,
            onForm = viewModel::updateForm,
            onSaveDaemon = viewModel::saveDaemonSettings,
            onRefreshDaemon = viewModel::refreshDaemonSettings,
            onCodec = viewModel::setCodec,
            onMaxBitrate = viewModel::setMaxBitrate,
            onWifiLowLatency = viewModel::setWifiLowLatency,
            onThermalAwareness = viewModel::setThermalAwareness,
            onBatteryAwareness = viewModel::setBatteryAwareness,
            onLogLevel = viewModel::setLogLevel,
            onAutoTune = viewModel::setAutoTuneEnabled,
            onEvaluateNow = viewModel::evaluateNow,
            onRevertChange = viewModel::revertChange,
            onRevertEverything = viewModel::revertEverything,
            onConnectionMode = viewModel::setConnectionMode,
            onRelayMode = viewModel::setRelayMode,
            onRelayUrls = viewModel::setRelayUrls,
            onRefreshCandidates = viewModel::refreshCandidates,
            onOpenDoctor = onOpenDoctor,
            onOpenUpdates = onOpenUpdates
        ),
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier
    )
}

/** The screen itself: a pure function of [state], so a screenshot can pin it. */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    modifier: Modifier = Modifier,
    callbacks: SettingsCallbacks = SettingsCallbacks(),
    snackbarHost: @Composable () -> Unit = {}
) {
    SettingsPages(
        state = state,
        initialPage = SettingsPage.OVERVIEW,
        modifier = modifier,
        callbacks = callbacks,
        snackbarHost = snackbarHost
    )
}

/** The overview and the subpages it opens; the title of each page is the row that opens it. */
internal enum class SettingsPage(val titleRes: Int) {
    OVERVIEW(R.string.settings_title),
    CONNECTION(R.string.settings_page_connection),
    AUDIO(R.string.settings_page_audio),
    DEVICE(R.string.settings_page_device),
    DAEMON(R.string.settings_page_daemon),
    AUTO_TUNE(R.string.settings_page_autotune)
}

/**
 * The screen opened at [initialPage]. The page is UI state only: it survives recreation, and the
 * back arrow and the system back return from a subpage to the overview.
 */
@Composable
internal fun SettingsPages(
    state: SettingsUiState,
    initialPage: SettingsPage,
    modifier: Modifier = Modifier,
    callbacks: SettingsCallbacks = SettingsCallbacks(),
    snackbarHost: @Composable () -> Unit = {}
) {
    var page by rememberSaveable { mutableStateOf(initialPage) }
    val toOverview: () -> Unit = { page = SettingsPage.OVERVIEW }
    BackHandler(enabled = page != SettingsPage.OVERVIEW, onBack = toOverview)
    // The overview keeps its scroll position across a visit to a subpage; each subpage starts at
    // its top. The section's re-tap scrolls the page on screen and, once a subpage is already at
    // its top, returns to the overview.
    val overviewScroll = rememberScrollState()
    val pageScroll = key(page) { rememberScrollState() }
    val scrollState = if (page == SettingsPage.OVERVIEW) overviewScroll else pageScroll
    val scope = rememberCoroutineScope()
    RegisterScrollToTop("settings") {
        if (page != SettingsPage.OVERVIEW && scrollState.value == 0) {
            page = SettingsPage.OVERVIEW
        } else {
            scope.launch { scrollState.animateScrollTo(0) }
        }
    }
    ScreenScaffold(
        title = stringResource(page.titleRes),
        modifier = modifier,
        onBack = if (page == SettingsPage.OVERVIEW) callbacks.onBack else toOverview,
        snackbarHost = snackbarHost
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(vertical = 8.dp)
            ) {
                when (page) {
                    SettingsPage.OVERVIEW -> Overview(state, onOpen = { page = it }, callbacks = callbacks)
                    SettingsPage.CONNECTION -> ConnectionPage(state.phone, state.connection, callbacks)
                    SettingsPage.AUDIO -> AudioPage(state.phone, callbacks)
                    SettingsPage.DEVICE -> DevicePage(state.phone, callbacks)
                    SettingsPage.DAEMON -> DaemonPage(state.daemon, callbacks)
                    SettingsPage.AUTO_TUNE -> AutoTunePage(state.autoTune, callbacks)
                }
            }
            // The daemon form is several screens tall, so a pending save stays reachable from
            // anywhere in it. Only that page offers the save.
            if (page == SettingsPage.DAEMON) DaemonSaveBar(state.daemon, callbacks)
        }
    }
}

/** One row per subpage, each with its current value, then the two screens without a tab. */
@Composable
private fun Overview(state: SettingsUiState, onOpen: (SettingsPage) -> Unit, callbacks: SettingsCallbacks) {
    val summaries = listOf(
        SettingsPage.CONNECTION to connectionSummary(state.phone),
        SettingsPage.AUDIO to audioSummary(state.phone),
        SettingsPage.DEVICE to stringResource(
            R.string.settings_summary_device,
            stringResource(logLevelLabel(state.phone.logLevel))
        ),
        SettingsPage.DAEMON to daemonSummary(state.daemon),
        SettingsPage.AUTO_TUNE to autoTuneSummary(state.autoTune)
    )
    summaries.forEach { (target, summary) ->
        ListRow(
            headline = stringResource(target.titleRes),
            supporting = summary,
            onClick = { onOpen(target) }
        )
    }
    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    ListRow(
        headline = stringResource(R.string.settings_overview_doctor),
        onClick = callbacks.onOpenDoctor
    )
    ListRow(
        headline = stringResource(R.string.settings_overview_updates),
        onClick = callbacks.onOpenUpdates
    )
}

@Composable
private fun connectionSummary(phone: PhoneSettings): String = stringResource(
    R.string.settings_summary_pair,
    stringResource(ConnectionMode.of(phone.connectionMode).labelRes()),
    stringResource(RelayModeSetting.of(phone.relayMode).labelRes())
)

@Composable
private fun audioSummary(phone: PhoneSettings): String = stringResource(
    R.string.settings_summary_audio,
    stringResource(phoneCodecLabel(phone.preferredCodec)),
    formatKbit(phone.maxBitrate)
)

@Composable
private fun daemonSummary(daemon: DaemonSettingsUi): String = when {
    // Without an answer the form holds defaults, which must not read as the daemon's state.
    daemon.error != null -> stringResource(
        if (daemon.errorOnSave) R.string.settings_daemon_save_error_title else R.string.settings_daemon_error_title
    )

    daemon.loading -> stringResource(R.string.settings_connection_reading)

    daemon.dirty -> stringResource(R.string.settings_summary_daemon_unsaved)

    else -> stringResource(
        R.string.settings_summary_daemon,
        daemonCodecLabel(daemon.values.audioCodec),
        formatKbit(daemon.values.opusBitrate),
        voiceBackendLabel(daemon.values.voiceBackend)
    )
}

@Composable
private fun autoTuneSummary(autoTune: AutoTuneUi): String {
    if (!autoTune.enabled) return stringResource(R.string.settings_summary_off)
    val applied = autoTune.changes.count { !it.reverted }
    return if (applied == 0) {
        stringResource(R.string.settings_summary_on)
    } else {
        pluralStringResource(R.plurals.settings_summary_autotune_applied, applied, applied)
    }
}

internal fun ConnectionMode.labelRes(): Int = when (this) {
    ConnectionMode.AUTO -> R.string.settings_mode_auto
    ConnectionMode.IROH_ONLY -> R.string.settings_mode_iroh
    ConnectionMode.LAN_ONLY -> R.string.settings_mode_lan
    ConnectionMode.TAILSCALE_ONLY -> R.string.settings_mode_tailscale
}

internal fun RelayModeSetting.labelRes(): Int = when (this) {
    RelayModeSetting.DEFAULT -> R.string.settings_relay_default
    RelayModeSetting.DAEMON -> R.string.settings_relay_daemon
    RelayModeSetting.CUSTOM -> R.string.settings_relay_custom
    RelayModeSetting.DISABLED -> R.string.settings_relay_disabled
}

internal fun phoneCodecLabel(codec: String): Int = when (PhoneCodec.normalize(codec)) {
    PhoneCodec.OPUS -> R.string.settings_codec_opus
    PhoneCodec.PCM -> R.string.settings_codec_pcm
    else -> R.string.settings_codec_auto
}

internal fun logLevelLabel(level: String): Int = when (level) {
    "debug" -> R.string.settings_loglevel_debug
    "info" -> R.string.settings_loglevel_info
    "warn" -> R.string.settings_loglevel_warn
    "error" -> R.string.settings_loglevel_error
    else -> R.string.settings_loglevel_info
}

/** A loaded screen with a pending change and one logged decision, for previews and screenshots. */
internal fun previewSettingsState(): SettingsUiState = SettingsUiState(
    daemon = DaemonSettingsUi(
        values = DaemonSettingsValues(irohRelays = listOf("https://relay.example")),
        form = DaemonForm(
            codexVoice = "sol",
            languageHint = "ru-RU",
            irohRelays = "https://relay.example"
        ),
        restartRequiredFields = listOf("language_hint")
    ),
    phone = PhoneSettings(
        preferredCodec = PhoneCodec.OPUS,
        maxBitrate = 32_000,
        wifiLowLatency = true,
        relayMode = "daemon",
        daemonRelayUrls = listOf("https://relay.example")
    ),
    connection = ConnectionUi(
        candidates = listOf(
            com.phonxiety.bridge.net.StoredCandidate("wss://192.168.1.10:18763/device", "a".repeat(64)),
            com.phonxiety.bridge.net.StoredCandidate("wss://100.64.0.9:18763/device", "a".repeat(64))
        )
    ),
    autoTune = AutoTuneUi(
        enabled = true,
        changes = listOf(
            AutoTuneLogEntry(
                id = "1",
                atMs = 1_764_146_000_000,
                key = TuneKey.MAX_BITRATE.key,
                from = "32000",
                to = "16000",
                reasonId = TuneReason.BITRATE_LOWER_P95_LOSS,
                reasonArgs = listOf("512\u00A0ms", "4%", "16\u00A0kbit/s")
            )
        ),
        suggestions = listOf(
            UiText.Res(
                R.string.settings_suggestion_relay_only,
                listOf("40\u00A0s")
            )
        ),
        lastEvaluatedAtMs = 1_764_146_120_000
    )
)

@Preview
@Composable
private fun SettingsScreenPreview() {
    PhonxietyTheme(dynamicColor = false) {
        SettingsScreen(state = previewSettingsState())
    }
}
