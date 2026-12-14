package com.phonxiety.bridge.feature.livecall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.phonxiety.bridge.designsystem.PhonxietyTheme
import com.phonxiety.bridge.designsystem.UiText
import com.phonxiety.bridge.designsystem.testing.Screenshot
import com.phonxiety.bridge.designsystem.testing.assertAccessible
import com.phonxiety.bridge.designsystem.testing.pinAnimationFrame
import com.phonxiety.bridge.model.AudioState
import com.phonxiety.bridge.model.CallMark
import com.phonxiety.bridge.model.CallPhase
import com.phonxiety.bridge.model.PartialTurn
import com.phonxiety.bridge.model.TranscriptTurn
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The live call: the overview at 411 dp light and dark and at 320 dp with 200 % text, the no-stream
 * overview in dark, the reconnecting, ended, paused, first-turn and preparing states at 411 dp
 * light, the keypad sheet at 411 dp and at 200 % text, the instruction, marks, audio and result
 * sheets at 411 dp light, the hang-up confirmation, and the unknown-status card at 411 dp light
 * and at 200 % text with and without its details open. Every capture also runs the accessibility
 * gate.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class LiveCallScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val originalLocale: Locale = Locale.getDefault()
    private val originalTimeZone: TimeZone = TimeZone.getDefault()

    @Before
    fun pinLocaleAndTimeZone() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreLocaleAndTimeZone() {
        TimeZone.setDefault(originalTimeZone)
        Locale.setDefault(originalLocale)
    }

    private fun setScreen(
        state: LiveCallUiState = LiveCallSamples.live,
        dark: Boolean = false,
        fontScale: Float = 1f,
        width: Dp = 411.dp,
        onHangUp: () -> Unit = {},
        onConfirmHangUp: () -> Unit = {},
        onDismissHangUp: () -> Unit = {},
        onSendInstruction: () -> Unit = {}
    ) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale)
            ) {
                PhonxietyTheme(darkTheme = dark, dynamicColor = false) {
                    Box(
                        modifier = Modifier
                            .testTag(SCREEN_TAG)
                            .width(width)
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        LiveCallScreen(
                            state = state,
                            onBack = {},
                            onInstructionChange = {},
                            onSendInstruction = onSendInstruction,
                            onTogglePause = {},
                            onSummarize = {},
                            onDtmf = {},
                            onMark = {},
                            onHangUp = onHangUp,
                            onConfirmHangUp = onConfirmHangUp,
                            onDismissHangUp = onDismissHangUp,
                            onReload = {},
                            onOpenCallScreen = {},
                            onRetryHangUp = {},
                            onOpenDetail = {},
                            nowEpochMs = NOW
                        )
                    }
                }
            }
        }
    }

    private fun render(name: String, beforeCapture: () -> Unit = {}, content: () -> Unit) {
        content()
        beforeCapture()
        composeRule.waitForIdle()
        composeRule.pinAnimationFrame()
        composeRule.onNodeWithTag(SCREEN_TAG).captureRoboImage("src/test/screenshots/live_call_$name.png")
        composeRule.onNodeWithTag(SCREEN_TAG).assertAccessible()
    }

    @Test
    @Category(Screenshot::class)
    fun widePhoneInLight() = render("411_light") { setScreen() }

    @Test
    @Category(Screenshot::class)
    fun widePhoneInDark() = render("411_dark") { setScreen(dark = true) }

    @Test
    @Category(Screenshot::class)
    fun smallScreenAtTwoHundredPercentInLight() = render("320_font200_light") { setScreen(fontScale = 2f, width = 320.dp) }

    /** The lower controls live in sheets now: the keypad's sheet stands for them. */
    @Test
    @Category(Screenshot::class)
    fun theKeypadSheet() = renderSheet("controls_lower_411_light", control = "Keypad") { setScreen() }

    @Test
    @Category(Screenshot::class)
    fun theKeypadSheetAtTwoHundredPercentInLight() = renderSheet("controls_lower_320_font200_light", control = "Keypad") {
        setScreen(fontScale = 2f, width = 320.dp)
    }

    @Test
    @Category(Screenshot::class)
    fun theInstructionSheet() = renderSheet("sheet_instruction_411_light", control = "Tell the agent") {
        setScreen(state = LiveCallSamples.live.copy(instruction = "Ask whether a window seat is free"))
    }

    @Test
    @Category(Screenshot::class)
    fun theMarksSheet() = renderSheet("sheet_marks_411_light", control = "Marks") { setScreen() }

    @Test
    @Category(Screenshot::class)
    fun theAudioSheet() = renderSheet("sheet_audio_411_light", control = "Audio") { setScreen() }

    @Test
    @Category(Screenshot::class)
    fun theResultSheet() = renderSheet("sheet_result_411_light", control = "Result so far") { setScreen() }

    @Test
    @Category(Screenshot::class)
    fun aDroppedLink() = render("reconnecting_411_light") {
        setScreen(state = LiveCallSamples.live.copy(reconnecting = true, partials = emptyList()))
    }

    @Test
    @Category(Screenshot::class)
    fun theEndedCallWithItsResult() = render("ended_411_light") { setScreen(state = LiveCallSamples.ended) }

    /**
     * The jump control follows the call: a live call jumps to the newest line, and a recorded end
     * jumps to its last one, because nothing on that screen is live any more.
     */
    @Test
    fun aLiveCallJumpsToTheNewestLine() {
        // At 200 % the transcript overflows its viewport, so it scrolls like a long conversation
        // does; at 411 dp the sample call fits and there is nothing to jump to.
        setScreen(fontScale = 2f, width = 320.dp)
        scrollTranscriptTo(LIVE_CAPTION)
        composeRule.onNodeWithText("Jump to live").assertExists()
        composeRule.onNodeWithText("Jump to the end").assertDoesNotExist()
    }

    @Test
    fun anEndedCallJumpsToItsLastLine() {
        setScreen(state = LiveCallSamples.ended)
        scrollTranscriptTo(ENDED_CAPTION)
        composeRule.onNodeWithText("Jump to the end").assertExists()
        composeRule.onNodeWithText("Jump to live").assertDoesNotExist()
    }

    @Test
    @Category(Screenshot::class)
    fun theEndedCallScrolledUp() = render(
        "ended_scrolled_411_light",
        beforeCapture = { scrollTranscriptTo(ENDED_CAPTION) }
    ) { setScreen(state = LiveCallSamples.ended) }

    /** An unconfirmed end is neither live nor recorded: the control just reaches the last turn. */
    @Test
    fun anUnconfirmedEndJumpsToItsLatestLine() {
        // At 200 % the transcript overflows its viewport, so a scroll shows the jump control.
        setScreen(state = unknownEndedCapture(UNCONFIRMED_REASON), fontScale = 2f, width = 320.dp)
        scrollTranscriptTo("Call status unknown")
        composeRule.onNodeWithText("Jump to latest").assertExists()
        composeRule.onNodeWithText("Jump to live").assertDoesNotExist()
        composeRule.onNodeWithText("Jump to the end").assertDoesNotExist()
    }

    @Test
    fun anEndedCallNeverFoldsItsResultAway() {
        setScreen(state = LiveCallSamples.ended)
        // The result is why the screen is open once the call is over: it is on screen without a
        // tap, and the running call's controls are gone.
        composeRule.onNodeWithText("Pause agent").assertDoesNotExist()
        composeRule
            .onNodeWithText("Table for two confirmed for Thursday at 21:00 under Rasulov.", substring = true)
            .assertExists()
        // A field the daemon left empty reads as words, never as the serialized "null".
        composeRule.onNodeWithText("Deposit").performScrollTo()
        composeRule.onNodeWithText("Not reported").assertExists()
        composeRule.onNodeWithText("null").assertDoesNotExist()
    }

    @Test
    @Category(Screenshot::class)
    fun aPausedAgentWithADraft() = render("paused_411_light") {
        setScreen(
            state = LiveCallSamples.live.copy(
                muted = true,
                instruction = "ask for Thursday",
                activity = "waiting"
            )
        )
    }

    @Test
    @Category(Screenshot::class)
    fun noAudioStreamShowsNoFabricatedZeros() = render("no_stream_411_dark") {
        setScreen(state = LiveCallSamples.live.copy(audio = AudioState()), dark = true)
    }

    @Test
    fun anAbsentStreamHasNoDropsFootnote() {
        setScreen(state = LiveCallSamples.live.copy(audio = AudioState()))
        openControl("Audio")
        composeRule
            .onNodeWithText("Playback audio this phone discarded on the current audio stream")
            .assertDoesNotExist()
        composeRule.onNodeWithText("Playback drops").assertExists()
    }

    @Test
    @Category(Screenshot::class)
    fun theHangUpConfirmation() {
        // The confirmation lives in the screen's state, so the capture opens with it pending.
        setScreen(state = LiveCallSamples.live.copy(pendingHangUp = true))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(SCREEN_TAG).assertAccessible()
        composeRule.onAllNodes(isDialog()).onLast().assertAccessible()
        composeRule.pinAnimationFrame()
        composeRule.onAllNodes(isDialog()).onLast()
            .captureRoboImage("src/test/screenshots/live_call_hangup_dialog_411_light.png")
    }

    @Test
    @Category(Screenshot::class)
    fun thePhoneIsDialingWhileTheRecordStillSaysPreparing() = render("preparing_dialing_411_light") {
        // Telecom dials before the daemon's snapshot answers: the header follows the phone.
        setScreen(state = LiveCallSamples.live.copy(state = "preparing", localPhase = CallPhase.DIALING))
    }

    @Test
    fun aDialingPhoneIsNotStillPreparing() {
        setScreen(state = LiveCallSamples.live.copy(state = "preparing", localPhase = CallPhase.ACTIVE))
        composeRule.onNodeWithText("Live").assertExists()
        composeRule.onNodeWithText("Preparing").assertDoesNotExist()
    }

    /**
     * The phone's own hang-up is not a recorded end: the record still says preparing, so the screen
     * keeps its running timer and offers Hang up rather than announcing an end it cannot show.
     */
    @Test
    fun aPhonesHangUpDoesNotEndAStalePreparingRecord() {
        setScreen(
            state = LiveCallSamples.live.copy(
                state = "preparing",
                localPhase = CallPhase.ENDED,
                partials = emptyList()
            )
        )
        composeRule.onNodeWithText("Preparing").assertExists()
        composeRule.onNodeWithText("Ended").assertDoesNotExist()
        composeRule.onNodeWithText("Hang up").assertExists()
        composeRule.onNodeWithText("Open record").assertDoesNotExist()
    }

    @Test
    fun aPreparingCallDoesNotClaimTheAgentIsListening() {
        setScreen(
            state = LiveCallSamples.live.copy(
                state = "preparing",
                localPhase = null,
                activity = null,
                turns = emptyList(),
                partials = emptyList(),
                summary = null
            )
        )
        composeRule.onNodeWithText("Preparing").assertExists()
        composeRule.onNodeWithText("Waiting for the first turn").assertExists()
    }

    /** The first words are on screen while they are spoken: a turn in progress, not a wait. */
    @Test
    @Category(Screenshot::class)
    fun theFirstPartialTurnIsInProgress() = render("first_turn_411_light") {
        setScreen(
            state = LiveCallSamples.live.copy(
                turns = emptyList(),
                partials = listOf(PartialTurn("assistant", "Good evening, I would like to book", null))
            )
        )
    }

    @Test
    @Category(Screenshot::class)
    fun theUnconfirmedEndExplainsItself() = render(
        "status_unknown_411_light",
        beforeCapture = { scrollTranscriptTo("Call status unknown") }
    ) { setScreen(state = unknownEndedCapture(UNCONFIRMED_REASON)) }

    @Test
    @Category(Screenshot::class)
    fun theUnconfirmedEndAtTwoHundredPercent() = render(
        "status_unknown_320_font200_light",
        beforeCapture = { scrollTranscriptTo("Call status unknown") }
    ) { setScreen(state = unknownEndedCapture(UNCONFIRMED_REASON), fontScale = 2f, width = 320.dp) }

    @Test
    @Category(Screenshot::class)
    fun theUnconfirmedEndExpandedAtTwoHundredPercent() = render(
        "status_unknown_expanded_320_font200_light",
        beforeCapture = {
            scrollTranscriptTo("Call status unknown")
            composeRule.onNodeWithText("Show details").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText(UNCONFIRMED_REASON).performScrollTo()
            composeRule.waitForIdle()
        }
    ) { setScreen(state = unknownEndedCapture(UNCONFIRMED_REASON), fontScale = 2f, width = 320.dp) }

    @Test
    fun anUnconfirmedEndSaysWhyAndKeepsItsEvidence() {
        setScreen(state = unknownEnded(UNCONFIRMED_REASON))
        composeRule.onNodeWithText("Call status unknown").assertExists()
        composeRule.onNodeWithText("The final call status could not be confirmed.").assertExists()
        // A refused acknowledgement leaves the phone connected: the card never claims a lost link.
        composeRule
            .onNodeWithText("The connection to the computer was lost.", substring = true)
            .assertDoesNotExist()
        // The call is never called over: no screen word says the end was recorded.
        composeRule.onNodeWithText("Ended", substring = false).assertDoesNotExist()
        composeRule.onNodeWithText("Refresh status").assertExists()
        // The daemon's own reason stays behind Details, verbatim.
        composeRule.onNodeWithText(UNCONFIRMED_REASON).assertDoesNotExist()
        composeRule.onNodeWithText("Show details").performClick()
        composeRule.onNodeWithText(UNCONFIRMED_REASON).assertExists()
    }

    @Test
    fun onlyTheDaemonsLinkLossNamesALostConnection() {
        setScreen(state = unknownEnded(LINK_LOST_ERROR))
        composeRule
            .onNodeWithText("The connection to the computer was lost. The final call status could not be confirmed.")
            .assertExists()
        // The raw code stays evidence, behind Details.
        composeRule.onNodeWithText(LINK_LOST_ERROR).assertDoesNotExist()
        composeRule.onNodeWithText("Show details").performClick()
        composeRule.onNodeWithText(LINK_LOST_ERROR).assertExists()
    }

    /**
     * The card is content, not a slab above it: at 320 dp and 200 % the transcript still scrolls,
     * Details still expands, and the pinned action never needs the scroll.
     */
    @Test
    fun theUnknownCardKeepsTheTranscriptAndThePinnedActionReachable() {
        setScreen(state = unknownEnded(UNCONFIRMED_REASON), fontScale = 2f, width = 320.dp)
        // The pinned action sits outside the transcript's scroll, so no scroll hides it.
        val screen = composeRule.onNodeWithTag(SCREEN_TAG).getUnclippedBoundsInRoot()
        val action = composeRule.onNodeWithText("Open the call record").getUnclippedBoundsInRoot()
        assertTrue("the pinned action starts inside the screen", action.top < screen.bottom)
        scrollTranscriptTo("Call status unknown")
        composeRule.onNodeWithText("Call status unknown").assertIsDisplayed()
        scrollTranscriptTo(UNCONFIRMED_EMPTY_CAPTION)
        composeRule.onNodeWithText(UNCONFIRMED_EMPTY_CAPTION).assertIsDisplayed()
        scrollTranscriptTo("Call status unknown")
        composeRule.onNodeWithText("Show details").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(UNCONFIRMED_REASON).assertExists()
        composeRule.onNodeWithText("Open the call record").assertExists()
    }

    /** The captures keep the real transcript, so the scroll that reaches the card is proven. */
    private fun unknownEndedCapture(reason: String): LiveCallUiState = LiveCallSamples.ended.copy(state = "unknown", statusUnknownError = reason)

    /**
     * The unconfirmed card without turns: the list opens on the card instead of the newest turn,
     * so a wording assertion does not need a scroll.
     */
    private fun unknownEnded(reason: String): LiveCallUiState = LiveCallSamples.ended.copy(state = "unknown", statusUnknownError = reason, turns = emptyList())

    /** The transcript composes by viewport: reach an item that is not on screen. */
    private fun scrollTranscriptTo(text: String) {
        composeRule.onNodeWithTag(TRANSCRIPT_LIST_TAG).performScrollToNode(hasText(text))
        composeRule.waitForIdle()
    }

    @Test
    fun aDroppedLinkNeverReadsAsALiveCall() {
        setScreen(state = LiveCallSamples.live.copy(reconnecting = true))
        composeRule.onNodeWithText("Reconnecting").assertExists()
        composeRule.onNodeWithText("Live").assertDoesNotExist()
    }

    @Test
    fun theInstructionFieldExplainsWhySendIsOff() {
        setScreen(state = LiveCallSamples.live.copy(instruction = ""))
        openControl("Tell the agent")
        composeRule.onNodeWithText("Type an instruction, then send.").assertExists()
    }

    /**
     * An unknown control stays in the row, disabled, and says why: it is never an enabled button
     * the daemon refuses. Hang-up is the exception, because ending a live call never depends on
     * `/info`.
     */
    @Test
    fun anUnknownControlIsDisabledWithItsReasonWhileHangUpIsOffered() {
        setScreen(state = LiveCallSamples.live.copy(controls = LiveControls()))
        composeRule.onNodeWithText("Hang up").assertIsEnabled()

        // Each disabled control speaks the reason as its state, so the caption under the grid is
        // drawn but not read a second time.
        composeRule.onAllNodesWithText("Waiting for the daemon to say what this call supports.").assertCountEquals(0)
        // The instruction's control does not open its sheet before its availability is known.
        composeRule
            .onNodeWithText("Tell the agent")
            .assertIsNotEnabled()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    "Waiting for the daemon to say what this call supports."
                )
            )
        composeRule.onNodeWithText("Instruction").assertDoesNotExist()
    }

    /** A control this call does not support stays visible, disabled, with its own reason. */
    @Test
    fun anUnsupportedControlStaysVisibleAndSaysWhy() {
        setScreen(state = LiveCallSamples.live.copy(controls = ALL_CONTROLS.copy(dtmf = ControlAvailability.DISABLED)))
        composeRule
            .onNodeWithText("Keypad")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Not supported on this call"))
        composeRule.onNodeWithText("The dimmed controls are not supported on this call.").assertIsDisplayed()
        composeRule.onNodeWithText("Marks").assertIsEnabled()
    }

    /**
     * The hang-up is offered however little `/info` said, so a system UI that covers the screen
     * never leaves the call without an end. The confirmation itself is proven on a real activity
     * recreation in [LiveCallRecreationTest].
     */
    @Test
    fun aRefusedControlStillOffersTheHangUp() {
        setScreen(state = LiveCallSamples.live.copy(controls = LiveControls(hangup = ControlAvailability.DISABLED)))
        composeRule.onNodeWithText("Hang up").assertIsEnabled()
    }

    /** Once `/info` confirms the control, the same screen offers it. */
    @Test
    fun aConfirmedControlIsOffered() {
        setScreen()
        composeRule.onNodeWithText("Hang up").assertIsEnabled()
    }

    @Test
    fun hangUpAsksFirstAndDismissingChangesNothing() {
        var hangUps = 0
        val state = mutableStateOf(LiveCallSamples.live)
        composeRule.setContent {
            PhonxietyTheme(dynamicColor = false) {
                Box(
                    modifier = Modifier
                        .testTag(SCREEN_TAG)
                        .width(411.dp)
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    LiveCallScreen(
                        state = state.value,
                        onBack = {},
                        onInstructionChange = {},
                        onSendInstruction = {},
                        onTogglePause = {},
                        onSummarize = {},
                        onDtmf = {},
                        onMark = {},
                        onHangUp = { state.value = state.value.copy(pendingHangUp = true) },
                        onConfirmHangUp = {
                            state.value = state.value.copy(pendingHangUp = false)
                            hangUps++
                        },
                        onDismissHangUp = { state.value = state.value.copy(pendingHangUp = false) },
                        onReload = {},
                        onOpenCallScreen = {},
                        onRetryHangUp = {},
                        onOpenDetail = {},
                        nowEpochMs = NOW
                    )
                }
            }
        }
        composeRule.onNodeWithText("Hang up").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Keep talking").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("nothing is sent before the confirmation", 0, hangUps)

        composeRule.onNodeWithText("Hang up").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onAllNodesWithText("Hang up").onLast().performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals(1, hangUps)
    }

    @Test
    fun sendingTheInstructionCallsTheAgent() {
        var sends = 0
        setScreen(state = LiveCallSamples.live.copy(instruction = "ask for Thursday"), onSendInstruction = { sends++ })
        openControl("Tell the agent")
        composeRule.onNodeWithContentDescription("Send instruction").performScrollTo().performClick()
        assertEquals(1, sends)
    }

    /**
     * The transcript is the screen: at 320 dp and 200 % text a real turn stays on screen, the audio
     * numbers wait behind their control, and the hang-up sits outside the transcript's scroll.
     */
    @Test
    fun theTranscriptKeepsAReadableViewportAtTwoHundredPercent() {
        setScreen(fontScale = 2f, width = 320.dp)
        composeRule.onNodeWithText("Let me check the…", substring = true).assertIsDisplayed()
        // Behind its control, the audio sheet is not composed at all.
        composeRule.onNodeWithText("Playback drops").assertDoesNotExist()
        val transcript = composeRule.onNodeWithTag(TRANSCRIPT_LIST_TAG).getUnclippedBoundsInRoot()
        val hangUp = composeRule.onNodeWithText("Hang up").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("the hang-up sits under the transcript, not in it", hangUp.top >= transcript.bottom)
        openControl("Audio")
        composeRule.onNodeWithText("Playback drops").assertExists()
    }

    /** The open sheet is saved state: recreating the screen brings the same sheet back. */
    @Test
    fun anOpenSheetSurvivesRecreation() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            PhonxietyTheme(dynamicColor = false) {
                LiveCallScreen(
                    state = LiveCallSamples.live,
                    onBack = {},
                    onInstructionChange = {},
                    onSendInstruction = {},
                    onTogglePause = {},
                    onSummarize = {},
                    onDtmf = {},
                    onMark = {},
                    onHangUp = {},
                    onConfirmHangUp = {},
                    onDismissHangUp = {},
                    onReload = {},
                    onOpenCallScreen = {},
                    onRetryHangUp = {},
                    onOpenDetail = {},
                    nowEpochMs = NOW
                )
            }
        }
        openControl("Keypad")
        composeRule.onNode(sheetTitled("Keypad")).assertExists()

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNode(sheetTitled("Keypad")).assertExists()
        composeRule.onNodeWithText("#").assertExists()
    }

    /** Every control but Pause opens a sheet; this taps the control with that label. */
    private fun openControl(label: String) {
        composeRule.onNodeWithText(label).performClick()
        composeRule.waitForIdle()
    }

    /** The sheet's frame names its pane after its title. */
    private fun sheetTitled(title: String): SemanticsMatcher = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    /**
     * A sheet is its own window: the capture and the gate run on the sheet, not on the screen. The
     * capture still holds the screen under the scrim, where blending rounds a few dozen pixels
     * differently between a Mac and the Linux runner (26 of 3.3 million), so it allows that much.
     */
    private fun renderSheet(name: String, control: String, content: () -> Unit) {
        content()
        openControl(control)
        composeRule.pinAnimationFrame()
        val sheet = composeRule.onNode(sheetTitled(control))
        sheet.captureRoboImage(
            filePath = "src/test/screenshots/live_call_$name.png",
            roborazziOptions = RoborazziOptions(
                compareOptions = RoborazziOptions.CompareOptions(changeThreshold = SCRIM_TOLERANCE)
            )
        )
        sheet.assertAccessible()
    }

    /**
     * A hang-up the daemon refuses leaves the call running: its failure is on the screen itself,
     * never inside a sheet, and the controls stay pinned beside it.
     */
    @Test
    fun aFailedHangUpStaysOnTheScreenBesideTheControls() {
        val state = mutableStateOf(LiveCallSamples.live)
        composeRule.setContent {
            PhonxietyTheme(dynamicColor = false) {
                Box(
                    modifier = Modifier
                        .testTag(SCREEN_TAG)
                        .width(411.dp)
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    LiveCallScreen(
                        state = state.value,
                        onBack = {},
                        onInstructionChange = {},
                        onSendInstruction = {},
                        onTogglePause = {},
                        onSummarize = {},
                        onDtmf = {},
                        onMark = {},
                        onHangUp = { state.value = state.value.copy(pendingHangUp = true) },
                        onConfirmHangUp = {
                            state.value = state.value.copy(
                                pendingHangUp = false,
                                hangingUp = false,
                                hangUpFailed = true,
                                callScreenAction = true,
                                error = UiText.Literal("the bridge service is not running"),
                                errorCode = "link_down"
                            )
                        },
                        onDismissHangUp = { state.value = state.value.copy(pendingHangUp = false) },
                        onReload = {},
                        onOpenCallScreen = {},
                        onRetryHangUp = {},
                        onOpenDetail = {},
                        nowEpochMs = NOW
                    )
                }
            }
        }
        composeRule.onNodeWithText("Hang up").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onAllNodesWithText("Hang up").onLast().performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        // No sheet is open, and the failure is on screen next to the pinned controls.
        composeRule.onNodeWithText("the bridge service is not running").assertIsDisplayed()
        composeRule.onNodeWithText("Keypad").assertIsDisplayed()
    }

    private companion object {
        const val SCREEN_TAG = "live_call_capture"
        const val NOW = 1_764_000_074_000L

        /** The line above the first turn of each sample. */
        const val LIVE_CAPTION = "5 turns"
        const val ENDED_CAPTION = "Ended · 5 turns"
        const val UNCONFIRMED_EMPTY_CAPTION = "The call's end was not confirmed · 0 turns"
    }
}

/** A call that has been going for a minute, with all three surfaces of the screen occupied. */
private const val UNCONFIRMED_REASON = "hangup_unconfirmed: the phone did not answer"

/** The share of a sheet capture's pixels that may differ: about 330 of 3.3 million. */
private const val SCRIM_TOLERANCE = 0.0001f

/** A voice backend that honours every control, as a fully featured daemon reports one. */
private val ALL_CONTROLS = LiveControls(
    instruction = ControlAvailability.ENABLED,
    pause = ControlAvailability.ENABLED,
    summarize = ControlAvailability.ENABLED,
    dtmf = ControlAvailability.ENABLED,
    marks = ControlAvailability.ENABLED,
    hangup = ControlAvailability.ENABLED
)

object LiveCallSamples {
    val live = LiveCallUiState(
        callId = "call-2026-11-26",
        loaded = true,
        destination = "+998901234567",
        farEnd = "Bella Napoli",
        state = "active",
        activity = "idle",
        turns = listOf(
            TranscriptTurn(1, "assistant", "Good evening, I would like to book a table for two on Thursday at eight.", 1_764_000_006.0, true),
            TranscriptTurn(2, "user", "Thursday at eight is full. We have seven or nine.", 1_764_000_014.0, true),
            TranscriptTurn(3, "assistant", "Nine would work. Two people, under the name Rasulov.", 1_764_000_021.0, true),
            TranscriptTurn(4, "user", "Nine it is. Anything else?", 1_764_000_031.0, true),
            TranscriptTurn(5, "assistant", "One question: is there a window seat?", 1_764_000_040.0, true)
        ),
        partials = listOf(PartialTurn("user", "Let me check the", null)),
        marks = listOf(CallMark("agreed", 1_764_000_041.0)),
        summary = "Table for two confirmed for Thursday at 21:00 under Rasulov.",
        audioCodec = "opus",
        connectedAtMs = 1_764_000_005_000L,
        createdAtMs = 1_764_000_000_000L,
        controls = ALL_CONTROLS,
        audio = AudioState(
            codec = "opus",
            bitrate = 32_000,
            rxLevelDbfs = -18f,
            txLevelDbfs = -26f,
            framesOut = 2_400,
            framesIn = 2_398,
            drops = 0
        )
    )

    val ended = live.copy(
        state = "ended",
        callOutcome = "answered",
        resultStatus = "ready",
        ended = true,
        endedAtMs = 1_764_000_052_000L,
        activity = "idle",
        partials = emptyList(),
        muted = false,
        summaryFields = JsonObject(
            mapOf(
                "reservation_time" to JsonPrimitive("Thursday 21:00"),
                "party_size" to JsonPrimitive("2"),
                "window_seat" to JsonPrimitive("requested"),
                "deposit" to JsonNull
            )
        ),
        marks = listOf(CallMark("agreed", 1_764_000_041.0), CallMark("follow-up", 1_764_000_050.0, "confirm the window seat"))
    )
}
