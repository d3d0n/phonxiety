package com.phonxiety.bridge.feature.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.phonxiety.bridge.BridgeConfig
import com.phonxiety.bridge.BridgeConfigLoader
import com.phonxiety.bridge.PhoneCodec
import com.phonxiety.bridge.PhonePreferences
import com.phonxiety.bridge.PhoneSettings
import com.phonxiety.bridge.data.ApiOutcome
import com.phonxiety.bridge.data.BridgeStateRepository
import com.phonxiety.bridge.designsystem.UiText
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.model.BridgeState
import com.phonxiety.bridge.model.ConnectionInfo
import com.phonxiety.bridge.model.DaemonInfo
import com.phonxiety.bridge.model.DeviceState
import com.phonxiety.bridge.model.LinkTestFrames
import com.phonxiety.bridge.model.LinkTestResult
import com.phonxiety.bridge.model.LinkTests
import com.phonxiety.bridge.model.PairingGate
import com.phonxiety.bridge.model.SettingsSnapshot
import com.phonxiety.bridge.model.SettingsUpdate
import com.phonxiety.bridge.net.CandidateMerge
import com.phonxiety.bridge.net.CandidateStore
import com.phonxiety.bridge.net.StoredCandidate
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsViewModelTest {
    private lateinit var context: Context
    private lateinit var api: FakeDaemonApi
    private lateinit var prefs: FakePhonePreferences
    private lateinit var bridge: FakeBridgeStateRepository
    private val json = Json { encodeDefaults = true }

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "settings").deleteRecursively()
        BridgeConfigLoader.delete(context)
        PairingGate.resetForTest()
        api = FakeDaemonApi()
        prefs = FakePhonePreferences()
        bridge = FakeBridgeStateRepository()
        api.settingsHandler = { ApiOutcome.Ok(200, snapshot(DaemonSettingsValues())) }
    }

    @After
    fun tearDown() {
        BridgeConfigLoader.delete(context)
        PairingGate.resetForTest()
        Dispatchers.resetMain()
    }

    private fun viewModel(): SettingsViewModel = SettingsViewModel(api, bridge, prefs, context)

    /**
     * Stores a pairing as the pair transaction and the service's startup do:
     * the write, the expectation and the store binding belong together.
     */
    private fun pair(config: BridgeConfig): String {
        val stored = BridgeConfigLoader.write(context, config)
        val identity = CandidateMerge.identity(stored)
        PairingGate.expect(identity)
        CandidateStore.of(context).rebind(identity, emptyList())
        return identity
    }

    private fun snapshot(values: DaemonSettingsValues): SettingsSnapshot = SettingsSnapshot(
        schema = 1,
        values = json.encodeToJsonElement(DaemonSettingsValues.serializer(), values).jsonObject,
        restartRequiredFields = listOf("language_hint", "codex_task_model")
    )

    private fun ok(values: DaemonSettingsValues, changed: List<String>): SettingsUpdate = SettingsUpdate(
        values = json.encodeToJsonElement(DaemonSettingsValues.serializer(), values).jsonObject,
        changed = changed,
        restartRequired = changed.any { it == "language_hint" },
        restartRequiredFields = changed.filter { it == "language_hint" }
    )

    @Test
    fun `the daemon form loads from the daemon and saves only the edited keys`() = runBlocking<Unit> {
        api.settingsHandler = {
            ApiOutcome.Ok(
                200,
                snapshot(
                    DaemonSettingsValues(
                        codexVoice = "sol",
                        opusBitrate = 32_000,
                        languageHint = "uz",
                        irohRelays = listOf("https://relay.example")
                    )
                )
            )
        }
        api.putSettingsHandler = { body ->
            val merged = DaemonSettingsValues(opusBitrate = body["opus_bitrate"]?.toString()?.toInt() ?: 32_000)
            ApiOutcome.Ok(200, ok(merged, body.keys.toList()))
        }
        val vm = viewModel()
        withTimeout(5_000) { vm.state.first { !it.daemon.loading } }
        assertEquals("sol", vm.state.value.daemon.form.codexVoice)
        assertEquals("uz", vm.state.value.daemon.form.languageHint)
        assertFalse(vm.state.value.daemon.dirty)

        vm.updateForm { it.copy(opusBitrate = "24000") }
        assertTrue(vm.state.value.daemon.dirty)
        vm.saveDaemonSettings()
        withTimeout(5_000) { vm.state.first { it.daemon.values.opusBitrate == 24_000 } }
        assertEquals(setOf("opus_bitrate"), api.putSettingsBodies.last().keys)
        assertEquals(24_000, vm.state.value.daemon.values.opusBitrate)
        assertEquals(emptyList<String>(), vm.state.value.daemon.restartRequiredFields)
    }

    @Test
    fun `a save the daemon refuses keeps the edits and is not a read failure`() = runBlocking<Unit> {
        api.putSettingsHandler = {
            ApiOutcome.Failure(400, "invalid_argument", "opus_bitrate must be between 6000 and 128000")
        }
        val vm = viewModel()
        withTimeout(5_000) { vm.state.first { !it.daemon.loading } }

        vm.updateForm { it.copy(opusBitrate = "1000") }
        vm.saveDaemonSettings()
        withTimeout(5_000) { vm.state.first { !it.daemon.saving && it.daemon.error != null } }

        val daemon = vm.state.value.daemon
        assertTrue("a refused save is reported as a save", daemon.errorOnSave)
        assertEquals("the edit stays in the form", "1000", daemon.form.opusBitrate)
        assertTrue("the edit is still pending", daemon.dirty)
        val details = requireNotNull(daemon.error).asString(context.resources)
        assertTrue("the daemon's reason stays available", details.contains("between 6000 and 128000"))
    }

    @Test
    fun `an invalid number is never sent and never reported as saved`() = runBlocking<Unit> {
        val vm = viewModel()
        withTimeout(5_000) { vm.state.first { !it.daemon.loading } }

        vm.updateForm { it.copy(opusBitrate = "soon") }
        assertTrue("the edit is visible to the user", vm.state.value.daemon.dirty)
        assertTrue("the field blocks the save", DaemonNumericField.OPUS_BITRATE in vm.state.value.daemon.invalidFields)
        assertEquals(null, vm.state.value.daemon.form.toValuesOrNull())

        vm.saveDaemonSettings()
        withTimeout(5_000) { vm.state.first { it.message != null } }

        assertTrue("nothing may reach the daemon", api.putSettingsBodies.isEmpty())
        val message = requireNotNull(vm.state.value.message).asString(context.resources)
        assertTrue(message.contains("Not saved"))
        assertFalse(message.contains("Saved."))
        assertEquals("32000", vm.state.value.daemon.values.opusBitrate.toString())
    }

    @Test
    fun `phone preferences are written where the engine reads them`() = runBlocking<Unit> {
        val vm = viewModel()
        vm.setCodec("opus")
        vm.setMaxBitrate(48_000)
        vm.setWifiLowLatency(true)
        vm.setLogLevel("debug")
        withTimeout(5_000) { vm.state.first { it.phone.logLevel == "debug" } }
        assertEquals(PhoneCodec.OPUS, prefs.settings.value.preferredCodec)
        assertEquals(48_000, prefs.settings.value.maxBitrate)
        assertTrue(prefs.settings.value.wifiLowLatency)
        assertEquals("debug", prefs.settings.value.logLevel)
    }

    @Test
    fun `connection mode, relays and daemon addresses are stored where the engine reads them`() = runBlocking<Unit> {
        val pin = "a".repeat(64)
        api.infoHandler = {
            ApiOutcome.Ok(
                200,
                DaemonInfo(
                    connection = ConnectionInfo(
                        devicePort = 18763,
                        certificate = pin,
                        lan = listOf("wss://192.168.1.10:18763/device"),
                        tailscale = listOf("wss://100.64.0.9:18763/device")
                    )
                )
            )
        }
        api.settingsHandler = { ApiOutcome.Ok(200, snapshot(DaemonSettingsValues(irohRelays = listOf("https://daemon.example")))) }
        // A pairing is stored, as it is whenever the service is up and answers.
        pair(BridgeConfig.Iroh("ticket", "device-token", certSha256 = pin))
        val vm = viewModel()
        withTimeout(5_000) { vm.state.first { it.connection.candidates.size == 2 } }

        vm.setConnectionMode("tailscale")
        vm.setRelayMode("custom")
        vm.setRelayUrls("https://mine.example\nnot a url")
        withTimeout(5_000) { vm.state.first { it.phone.relayUrls == listOf("https://mine.example") } }
        assertEquals("tailscale", prefs.settings.value.connectionMode)
        assertEquals("custom", prefs.settings.value.relayMode)
        assertEquals(listOf("https://mine.example"), prefs.settings.value.relayUrls)

        // The daemon relay mode reads the daemon's list, mirrored into the phone's preferences.
        withTimeout(5_000) { vm.state.first { it.phone.daemonRelayUrls.isNotEmpty() } }
        assertEquals(listOf("https://daemon.example"), prefs.settings.value.daemonRelayUrls)
        assertEquals(1, vm.state.value.connection.tailnetCount)
        assertEquals(1, vm.state.value.connection.lanCount)
    }

    @Test
    fun `a refresh never rebinds the store away from a newer pairing`() = runBlocking<Unit> {
        val pinA = "a".repeat(64)
        val pinB = "b".repeat(64)
        api.infoHandler = {
            ApiOutcome.Ok(
                200,
                DaemonInfo(connection = ConnectionInfo(certificate = pinA, lan = listOf("wss://192.0.2.10:18763/device")))
            )
        }
        // The stored pairing is A, but the store already belongs to a newer B
        // that learned its own fallback address.
        pair(BridgeConfig.Iroh("ticket", "device-token", certSha256 = pinA))
        val store = CandidateStore.of(context)
        val learnedByB = StoredCandidate("wss://192.0.2.20:18763/device", pinB)
        store.rebind("cert:$pinB", listOf(learnedByB))

        val vm = viewModel()
        withTimeout(5_000) { vm.state.first { !it.connection.refreshing && it.connection.candidates.isNotEmpty() } }
        vm.refreshCandidates()
        withTimeout(5_000) { vm.state.first { !it.connection.refreshing && it.connection.candidates.isNotEmpty() } }

        // A refresh merges under its own pairing; it never rebinds, so B's
        // identity and learned address survive A's answer.
        assertEquals("cert:$pinB", store.pairingIdentity())
        assertEquals(listOf(learnedByB.url), store.load().map { it.url })
    }

    @Test
    fun `auto-tune applies measured changes, logs them, reverts them all and offers an undo`() = runBlocking<Unit> {
        prefs.settings.value = PhoneSettings(
            preferredCodec = PhoneCodec.PCM,
            maxBitrate = 32_000,
            wifiLowLatency = true,
            autoTuneEnabled = true
        )
        bridge.flow.value = BridgeState(device = DeviceState(thermal = "SEVERE", batteryPercent = 80, charging = true))
        api.linkTestsHandler = {
            ApiOutcome.Ok(
                200,
                LinkTests(
                    tests = listOf(
                        LinkTestResult(
                            codec = "opus",
                            p50 = 210,
                            p95 = 512,
                            max = 610,
                            loss = 0.04,
                            frames = LinkTestFrames(sent = 150, echoed = 144),
                            throughputBps = 24_000,
                            healthy = false,
                            verdict = "poor"
                        )
                    )
                )
            )
        }
        val vm = viewModel()
        withTimeout(5_000) { vm.state.first { !it.daemon.loading } }
        vm.setAutoTuneEnabled(true)
        vm.evaluateNow()
        withTimeout(5_000) { vm.state.first { it.autoTune.changes.size >= 3 } }

        assertEquals("opus", prefs.settings.value.preferredCodec)
        assertEquals(16_000, prefs.settings.value.maxBitrate)
        assertFalse(prefs.settings.value.wifiLowLatency)
        val entries = vm.state.value.autoTune.changes
        val resources = context.resources
        assertTrue(entries.all { it.reasonText().asString(resources).isNotBlank() })
        assertTrue(entries.any { it.key == TuneKey.WIFI_LOW_LATENCY.key })

        // A second evaluation over the same evidence must not double-log anything.
        vm.evaluateNow()
        withTimeout(5_000) { vm.state.first { it.autoTune.lastEvaluatedAtMs != null } }
        assertEquals(entries.size, vm.state.value.autoTune.changes.size)

        vm.revertEverything()
        withTimeout(5_000) { vm.state.first { state -> state.autoTune.changes.all { it.reverted } } }
        assertEquals("pcm", prefs.settings.value.preferredCodec)
        assertEquals(32_000, prefs.settings.value.maxBitrate)
        assertTrue(prefs.settings.value.wifiLowLatency)
        assertTrue("the snackbar can put the changes back", vm.state.value.undoAvailable)

        // The bulk revert is undoable from its snackbar instead of being confirmed up front.
        vm.undoRevertEverything()
        withTimeout(5_000) { vm.state.first { state -> state.autoTune.changes.none { it.reverted } } }
        assertEquals("opus", prefs.settings.value.preferredCodec)
        assertEquals(16_000, prefs.settings.value.maxBitrate)
        assertFalse(prefs.settings.value.wifiLowLatency)
        assertFalse(vm.state.value.undoAvailable)
    }

    @Test
    fun `a bulk revert of repeated changes to one key ends at the value auto-tune first found`() = runBlocking<Unit> {
        prefs.settings.value = PhoneSettings(maxBitrate = 32_000)
        val log = AutoTuneLogStore(File(context.filesDir, "settings/auto-tune.json"))
        log.append(
            AutoTuneLogEntry(id = "first", atMs = 1, key = TuneKey.MAX_BITRATE.key, from = "32000", to = "16000", reasonId = TuneReason.BITRATE_LOWER_P95_LOSS)
        )
        log.append(
            AutoTuneLogEntry(id = "second", atMs = 2, key = TuneKey.MAX_BITRATE.key, from = "16000", to = "64000", reasonId = TuneReason.BITRATE_RICHER)
        )
        prefs.settings.value = PhoneSettings(maxBitrate = 64_000)
        val vm = viewModel()
        withTimeout(5_000) { vm.state.first { it.autoTune.changes.size == 2 } }

        vm.revertEverything()
        withTimeout(5_000) { vm.state.first { state -> state.autoTune.changes.all { it.reverted } } }
        assertEquals("the newest entry is not the value to restore", 32_000, prefs.settings.value.maxBitrate)

        vm.undoRevertEverything()
        withTimeout(5_000) { vm.state.first { state -> state.autoTune.changes.none { it.reverted } } }
        assertEquals(64_000, prefs.settings.value.maxBitrate)
    }

    @Test
    fun `undo restores a manual adjustment made before the bulk revert`() = runBlocking<Unit> {
        prefs.settings.value = PhoneSettings(maxBitrate = 32_000)
        val log = AutoTuneLogStore(File(context.filesDir, "settings/auto-tune.json"))
        log.append(
            AutoTuneLogEntry(id = "only", atMs = 1, key = TuneKey.MAX_BITRATE.key, from = "32000", to = "64000", reasonId = TuneReason.BITRATE_RICHER)
        )
        prefs.settings.value = PhoneSettings(maxBitrate = 64_000)
        val vm = viewModel()
        withTimeout(5_000) { vm.state.first { it.autoTune.changes.size == 1 } }

        // The user moves the value by hand after auto-tune; the revert and its undo must respect it.
        prefs.update { it.copy(maxBitrate = 48_000) }
        vm.revertEverything()
        withTimeout(5_000) { vm.state.first { state -> state.autoTune.changes.all { it.reverted } } }
        assertEquals(32_000, prefs.settings.value.maxBitrate)

        vm.undoRevertEverything()
        withTimeout(5_000) { vm.state.first { state -> state.autoTune.changes.none { it.reverted } } }
        assertEquals(48_000, prefs.settings.value.maxBitrate)
    }

    @Test
    fun `auto-tune off means no evaluation`() = runBlocking<Unit> {
        prefs.settings.value = PhoneSettings(wifiLowLatency = true, autoTuneEnabled = false)
        bridge.flow.value = BridgeState(device = DeviceState(thermal = "SEVERE"))
        api.linkTestsHandler = { ApiOutcome.Ok(200, LinkTests()) }
        val vm = viewModel()
        withTimeout(5_000) { vm.state.first { !it.daemon.loading } }
        vm.evaluateNow()
        kotlinx.coroutines.delay(200)
        assertTrue(vm.state.value.autoTune.changes.isEmpty())
        assertNull(vm.state.value.autoTune.lastEvaluatedAtMs)
        assertTrue(prefs.settings.value.wifiLowLatency)
    }
}

class FakeBridgeStateRepository(initial: BridgeState = BridgeState()) : BridgeStateRepository {
    val flow = MutableStateFlow(initial)
    override val state: StateFlow<BridgeState> = flow
}

class FakePhonePreferences(initial: PhoneSettings = PhoneSettings()) : PhonePreferences {
    override val settings = MutableStateFlow(initial)

    override suspend fun update(block: (PhoneSettings) -> PhoneSettings): PhoneSettings {
        val next = block(settings.value)
        settings.value = next
        return next
    }
}
