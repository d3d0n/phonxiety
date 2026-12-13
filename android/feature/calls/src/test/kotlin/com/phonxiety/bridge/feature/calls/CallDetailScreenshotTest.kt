package com.phonxiety.bridge.feature.calls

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
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.phonxiety.bridge.designsystem.PhonxietyTheme
import com.phonxiety.bridge.designsystem.UiText
import com.phonxiety.bridge.designsystem.formatPhoneNumber
import com.phonxiety.bridge.designsystem.testing.Screenshot
import com.phonxiety.bridge.designsystem.testing.assertAccessible
import com.phonxiety.bridge.designsystem.testing.pinAnimationFrame
import com.phonxiety.bridge.model.CallId
import com.phonxiety.bridge.model.CallMark
import com.phonxiety.bridge.model.CallSnapshot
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
 * One call's record: the finished call at 411 dp light and dark and at 320 dp with 200 % text, the
 * running call, the offline copy, the lower sections, the long and missing result rows, the docked
 * recording player in each state at 411 dp light and at 320 dp with 200 % text, the overflow menu
 * and the delete dialog. Every capture runs the accessibility gate first.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class CallDetailScreenshotTest {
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
        state: CallDetailUiState,
        dark: Boolean = false,
        fontScale: Float = 1f,
        width: Dp = 411.dp,
        onDownloadAudio: () -> Unit = {},
        onShareTranscript: () -> Unit = {},
        onRequestDelete: () -> Unit = {},
        onDismissDelete: () -> Unit = {},
        onConfirmDelete: () -> Unit = {}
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
                        CallDetailScreen(
                            state = state,
                            onBack = {},
                            onRefresh = {},
                            onLoadMoreTranscript = {},
                            onMark = {},
                            onOpenLive = {},
                            onDownloadAudio = onDownloadAudio,
                            onTogglePlayback = {},
                            onSeek = {},
                            onShareAudio = {},
                            onShareTranscript = onShareTranscript,
                            onRequestDelete = onRequestDelete,
                            onDismissDelete = onDismissDelete,
                            onConfirmDelete = onConfirmDelete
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
        composeRule.onNodeWithTag(SCREEN_TAG).captureRoboImage("src/test/screenshots/call_detail_$name.png")
        composeRule.onNodeWithTag(SCREEN_TAG).assertAccessible()
    }

    @Test
    @Category(Screenshot::class)
    fun widePhoneInLight() = render("411_light") { setScreen(finished()) }

    @Test
    @Category(Screenshot::class)
    fun widePhoneInDark() = render("411_dark") { setScreen(finished(), dark = true) }

    @Test
    @Category(Screenshot::class)
    fun smallScreenAtTwoHundredPercentInLight() = render("320_font200_light") {
        setScreen(finished(), fontScale = 2f, width = 320.dp)
    }

    @Test
    @Category(Screenshot::class)
    fun aRunningCall() = render("live_411_light") {
        setScreen(
            CallDetailUiState(
                callId = "call-2",
                snapshot = detailSnapshot(callId = "call-2", live = true),
                transcript = listOf(TranscriptTurn(1, "agent", "Good evening…", 1_764_000_006.0, true)),
                loading = false
            )
        )
    }

    @Test
    @Category(Screenshot::class)
    fun theOfflineCopy() = render("offline_411_light") {
        setScreen(
            CallDetailUiState(
                callId = "call-3",
                snapshot = detailSnapshot(callId = "call-3", transcript = TRANSCRIPT.take(1)),
                transcript = TRANSCRIPT.take(1),
                loading = false,
                offline = true
            )
        )
    }

    @Test
    @Category(Screenshot::class)
    fun theLowerSections() = render(
        "lower_411_light",
        beforeCapture = {
            scrollToNode("Show technical details")
            composeRule.waitForIdle()
        }
    ) { setScreen(finished()) }

    @Test
    @Category(Screenshot::class)
    fun theLowerSectionsAtTwoHundredPercentInLight() = render(
        "lower_320_font200_light",
        beforeCapture = {
            scrollToNode("Show technical details")
            composeRule.waitForIdle()
        }
    ) { setScreen(finished(), fontScale = 2f, width = 320.dp) }

    @Test
    fun theDeleteConfirmation() {
        // The question is screen state now, so the capture starts with it open.
        setScreen(finished().copy(confirmingDelete = true))
        // Let the dialog's enter animation finish: a half-faded scrim is a different image.
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(SCREEN_TAG).assertAccessible()
        composeRule.onNodeWithText("Delete this call?").assertExists()
        // The open dialog is gated, not photographed: its scrim animates frame by frame, so a
        // recorded image of it would differ run to run and prove nothing.
        composeRule.onAllNodes(isDialog()).onLast().assertAccessible()
        composeRule.onNodeWithText("This can't be undone", substring = true).assertExists()
        composeRule.onNodeWithText("Keep it").assertExists()
    }

    @Test
    fun aRunningCallNeverSaysNoSummaryWasProduced() {
        setScreen(
            CallDetailUiState(
                callId = "call-2",
                snapshot = detailSnapshot(callId = "call-2", live = true),
                loading = false
            )
        )
        composeRule.onNodeWithText("The summary appears when the call ends.").assertExists()
        composeRule.onNodeWithText("No summary was produced.").assertDoesNotExist()
        // One pill for the phase: the header. The live card is titled by the same word.
        composeRule.onAllNodesWithText("Live").assertCountEquals(1)
    }

    @Test
    fun aFinishedCallWithoutASummarySaysSo() {
        setScreen(
            CallDetailUiState(
                callId = "call-4",
                snapshot = detailSnapshot(callId = "call-4", summary = null, fields = JsonObject(emptyMap())),
                loading = false
            )
        )
        composeRule.onNodeWithText("No summary was produced.").assertExists()
        composeRule.onNodeWithText("The summary appears when the call ends.").assertDoesNotExist()
    }

    @Test
    fun aResultWithoutAStatusLeavesNoEmptyRowAtTwoHundredPercent() {
        setScreen(
            finished().copy(snapshot = detailSnapshot().copy(resultStatus = null)),
            fontScale = 2f,
            width = 320.dp
        )
        scrollToNode("Table for two on Thursday")
        val subtitle = composeRule.onNodeWithText("Complete").getUnclippedBoundsInRoot()
        val summary = composeRule.onNodeWithText("Table for two on Thursday").getUnclippedBoundsInRoot()
        assertEquals(
            "the content follows the subtitle at the card's own spacing, with no empty status row",
            10f,
            (summary.top - subtitle.bottom).value,
            1f
        )
    }

    @Test
    @Category(Screenshot::class)
    fun aLongResultAnswerStacksUnderItsLabel() = render(
        "result_long_411_light",
        beforeCapture = {
            scrollToNode("Menu options heard")
            composeRule.waitForIdle()
        }
    ) { setScreen(longFieldCall()) }

    @Test
    @Category(Screenshot::class)
    fun aLongResultAnswerStacksAtTwoHundredPercentInLight() = render(
        "result_long_320_font200_light",
        beforeCapture = {
            scrollToNode("Menu options heard")
            composeRule.waitForIdle()
        }
    ) { setScreen(longFieldCall(), fontScale = 2f, width = 320.dp) }

    @Test
    @Category(Screenshot::class)
    fun anUnreportedResultFieldSaysSo() = render(
        "result_missing_411_light",
        beforeCapture = {
            scrollToNode("Salary expectation")
            composeRule.waitForIdle()
        }
    ) { setScreen(longFieldCall()) }

    @Test
    fun anUnreportedResultFieldIsWordsAndNotTheWordNull() {
        setScreen(longFieldCall())
        scrollToNode("Salary expectation")
        // The daemon's JSON null reads as the card's own words, in the row it belongs to.
        composeRule.onNodeWithText("Not reported").assertExists()
        composeRule.onNodeWithText("null").assertDoesNotExist()
    }

    @Test
    fun aBooleanResultReadsAsAWordAndASentenceStaysProse() {
        setScreen(longFieldCall())
        scrollToNode("Menu reacted")
        composeRule.onNodeWithText("Yes").assertExists()
        composeRule.onNodeWithText("true").assertDoesNotExist()
        val label = composeRule.onNodeWithText("Menu options heard").getUnclippedBoundsInRoot()
        val value = composeRule.onNodeWithText(LONG_RESULT_ANSWER).getUnclippedBoundsInRoot()
        assertTrue("the label keeps a readable width", (label.right - label.left).value > 100f)
        assertEquals("the value starts at the label's edge", label.left.value, value.left.value, 1f)
        assertTrue("the value sits under the label", value.top >= label.bottom)
    }

    @Test
    fun theHeaderShowsTheWholeNumberAndNoDanglingSeparator() {
        setScreen(finished())
        // The top bar and the brief both show the whole number, and neither is masked.
        scrollToNode("Number")
        composeRule.onAllNodesWithText(formatPhoneNumber("+998901234567"), substring = true)
            .assertCountEquals(2)
        composeRule.onNodeWithText("··", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Bella Napoli", substring = true).assertExists()
    }

    @Test
    fun everyInternationalNumberKeepsItsCountry() {
        val state = mutableStateOf(
            CallDetailUiState(callId = "call-1", snapshot = detailSnapshot(destination = "+998901234567"), loading = false)
        )
        composeRule.setContent {
            PhonxietyTheme(dynamicColor = false) {
                Box(Modifier.fillMaxSize()) {
                    CallDetailScreen(
                        state = state.value,
                        onBack = {},
                        onRefresh = {},
                        onLoadMoreTranscript = {},
                        onMark = {},
                        onOpenLive = {},
                        onDownloadAudio = {},
                        onTogglePlayback = {},
                        onSeek = {},
                        onShareAudio = {},
                        onShareTranscript = {},
                        onRequestDelete = {},
                        onDismissDelete = {},
                        onConfirmDelete = {}
                    )
                }
            }
        }
        for (e164 in listOf("+998901234567", "+14155550123", "+442071234567")) {
            composeRule.runOnIdle {
                state.value = state.value.copy(snapshot = detailSnapshot(destination = e164))
            }
            composeRule.onAllNodesWithText(formatPhoneNumber(e164), substring = true)
                .onFirst()
                .assertExists()
        }
    }

    @Test
    fun theCallIdSitsBehindTheDetailsDisclosure() {
        setScreen(finished())
        composeRule.onNodeWithText("Call ID").assertDoesNotExist()
        scrollToNode("Show technical details")
        composeRule.onNodeWithText("Show technical details").performClick()
        composeRule.waitForIdle()
        scrollToNode("Call ID")
        composeRule.onNodeWithText("Call ID").assertExists()
        composeRule.onNodeWithText("call-1").assertExists()
    }

    @Test
    fun everyDurationUsesTheElapsedFormatter() {
        setScreen(finished())
        // The call is an elapsed timer (MM:SS); its limits are prose durations with a no-break space.
        scrollToNode("Longest call")
        composeRule.onNodeWithText("15\u00A0min").assertExists()
        composeRule.onNodeWithText("1\u00A0min").assertExists()
        scrollToNode("Duration")
        composeRule.onNodeWithText("01:00").assertExists()
        composeRule.onNodeWithText("1m 00s").assertDoesNotExist()
        composeRule.onNodeWithText("60\u00A0s").assertDoesNotExist()
    }

    @Test
    fun theHeaderNamesTheFarEndTheWayTheListDoes() {
        setScreen(
            CallDetailUiState(
                callId = "call-1",
                snapshot = detailSnapshot(callId = "call-1").copy(farEnd = "person"),
                loading = false
            )
        )
        // One mapping for the far end: the caption reads "Person", never the daemon's key.
        composeRule.onNodeWithText("Person", substring = true).assertExists()
        composeRule.onNodeWithText("person", substring = true).assertDoesNotExist()
    }

    /**
     * The docked recording player in each state, across the decision-10 matrix. The player sits
     * outside the scroll, so the anchor only has to be on screen; nothing is scrolled to reach it.
     */
    private fun captureRecording(
        name: String,
        state: CallDetailUiState,
        anchor: SemanticsMatcher,
        dark: Boolean = false,
        fontScale: Float = 1f,
        width: Dp = 411.dp
    ) = render(
        name,
        beforeCapture = { composeRule.onNode(anchor).assertIsDisplayed() }
    ) { setScreen(state, dark = dark, fontScale = fontScale, width = width) }

    @Test
    @Category(Screenshot::class)
    fun theRecordingCardOffersTheDownloadWhileTheFileIsOnTheBridge() = captureRecording(
        "recording_remote_411_light",
        remoteRecording(),
        hasContentDescription(DOWNLOAD_BUTTON)
    )

    @Test
    @Category(Screenshot::class)
    fun theRemoteRecordingAtTwoHundredPercentInLight() = captureRecording(
        "recording_remote_320_font200_light",
        remoteRecording(),
        hasContentDescription(DOWNLOAD_BUTTON),
        fontScale = 2f,
        width = 320.dp
    )

    @Test
    @Category(Screenshot::class)
    fun theRecordingCardReportsTheTransferWhileItRuns() = captureRecording(
        "recording_downloading_411_light",
        finished(),
        hasText(DOWNLOADING_SUBTITLE)
    )

    @Test
    @Category(Screenshot::class)
    fun theRunningDownloadAtTwoHundredPercentInLight() = captureRecording(
        "recording_downloading_320_font200_light",
        finished(),
        hasText(DOWNLOADING_SUBTITLE),
        fontScale = 2f,
        width = 320.dp
    )

    @Test
    @Category(Screenshot::class)
    fun theRecordingCardSaysSavedOnlyOnceTheFileIsHere() = captureRecording(
        "recording_saved_411_light",
        savedRecording(),
        hasText(SAVED_SUBTITLE)
    )

    @Test
    @Category(Screenshot::class)
    fun theSavedRecordingAtTwoHundredPercentInLight() = captureRecording(
        "recording_saved_320_font200_light",
        savedRecording(),
        hasText(SAVED_SUBTITLE),
        fontScale = 2f,
        width = 320.dp
    )

    @Test
    fun theRecordingSubtitleFollowsTheDownload() {
        setScreen(finished().copy(audio = CallAudioUiState()))
        composeRule.onNodeWithText("Saved on this phone.").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Download the recording").assertExists()
    }

    @Test
    fun aRunningDownloadSaysSoInsteadOfClaimingTheFile() {
        setScreen(finished())
        composeRule.onNodeWithText("Downloading from the bridge…").assertIsDisplayed()
        composeRule.onNodeWithText("Saved on this phone.").assertDoesNotExist()
    }

    @Test
    fun aSavedRecordingSaysTheFileIsOnThisPhone() {
        setScreen(finished().copy(audio = CallAudioUiState(filePath = "/tmp/call-1.m4a", prepared = true)))
        composeRule.onNodeWithText("Saved on this phone.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Download the recording").assertDoesNotExist()
    }

    @Test
    fun theSeekBarKeepsItsWidthAtTwoHundredPercent() {
        setScreen(savedRecording(), fontScale = 2f, width = 320.dp)
        // The player is docked under the scroll: its seek bar is on screen without scrolling.
        val seek = composeRule.onNodeWithTag(RECORDING_SEEK_TAG).fetchSemanticsNode()
        val width = with(composeRule.density) { seek.size.width.toDp() }
        // Beside a 200 % time readout the bar used to shrink to its thumb.
        assertTrue("the seek bar is $width wide on a 320 dp screen", width >= 160.dp)
        composeRule.onNodeWithText("00:12").assertIsDisplayed()
        composeRule.onNodeWithText("03:00").assertIsDisplayed()
    }

    @Test
    fun theRecordingSliderIsNamedAndSeekableWithoutDragging() {
        setScreen(
            CallDetailUiState(
                callId = "call-1",
                snapshot = detailSnapshot(),
                loading = false,
                audio = CallAudioUiState(
                    filePath = "/tmp/call-1.m4a",
                    prepared = true,
                    positionMs = 12_000,
                    durationMs = 180_000
                )
            )
        )
        val slider = composeRule.onNodeWithContentDescription("Recording position")
        slider.assertExists()
        slider.assert(hasStateDescription("00:12 of 03:00"))
        // The seek works through its semantics action, not only by dragging the thumb.
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
    }

    @Test
    fun theDeleteActionOnlyAsksAndNeverDeletes() {
        var requests = 0
        var deletes = 0
        setScreen(finished(), onRequestDelete = { requests++ }, onConfirmDelete = { deletes++ })
        composeRule.onNodeWithContentDescription("More actions").performClick()
        // A semantics click starts no ripple, so the result does not depend on animation timing.
        composeRule.onNodeWithText("Delete").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals(1, requests)
        assertEquals(0, deletes)
    }

    @Test
    fun theOverflowMenuSharesTheTranscript() {
        var shares = 0
        setScreen(finished(), onShareTranscript = { shares++ })
        composeRule.onNodeWithContentDescription("More actions").performClick()
        composeRule.onNodeWithText("Share transcript").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals(1, shares)
    }

    @Test
    fun thePlayButtonFetchesARecordingStillOnTheBridge() {
        var downloads = 0
        setScreen(remoteRecording(), onDownloadAudio = { downloads++ })
        composeRule.onNodeWithContentDescription("Download the recording")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals(1, downloads)
    }

    @Test
    fun keepingTheCallDeletesNothing() {
        var dismissals = 0
        var deletes = 0
        setScreen(
            finished().copy(confirmingDelete = true),
            onDismissDelete = { dismissals++ },
            onConfirmDelete = { deletes++ }
        )
        composeRule.onNodeWithText("Keep it").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissals)
        assertEquals(0, deletes)
    }

    private fun hasStateDescription(value: String) = SemanticsMatcher.expectValue(
        SemanticsProperties.StateDescription,
        value
    )

    /** A lazy list composes by viewport, so the next section is reached through the list itself. */
    private fun scrollToNode(text: String) {
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(text))
    }

    private companion object {
        const val SCREEN_TAG = "call_detail_capture"

        val TRANSCRIPT = listOf(
            TranscriptTurn(1, "agent", "Good evening, I would like to book a table for two on Thursday at eight.", 1_764_000_006.0, true),
            TranscriptTurn(2, "far_end", "Thursday at eight is full. We have seven or nine.", 1_764_000_014.0, true),
            TranscriptTurn(3, "agent", "Nine would work. Two people, under the name Rasulov.", 1_764_000_021.0, true)
        )

        val MARKS = listOf(
            CallMark("agreed", 1_764_000_030.0),
            CallMark("follow-up", 1_764_000_040.0, "confirm the window seat")
        )

        fun finished(): CallDetailUiState = CallDetailUiState(
            callId = "call-1",
            snapshot = detailSnapshot(transcript = TRANSCRIPT, marks = MARKS),
            transcript = TRANSCRIPT,
            marks = MARKS,
            loading = false,
            hasMoreTranscript = true,
            audio = CallAudioUiState(downloading = true)
        )

        /** A result whose answers are a sentence, a boolean, a time, and one field left unreported. */
        fun longFieldCall(): CallDetailUiState = finished().copy(
            snapshot = detailSnapshot(
                fields = JsonObject(
                    mapOf(
                        "menu_options_heard" to JsonPrimitive(LONG_RESULT_ANSWER),
                        "menu_reacted" to JsonPrimitive(true),
                        "reservation_time" to JsonPrimitive("21:00"),
                        "salary_expectation" to JsonNull
                    )
                )
            )
        )

        /** The same call once its recording is on this phone, with the playhead where the user left it. */
        fun savedRecording(): CallDetailUiState = finished().copy(
            audio = CallAudioUiState(filePath = "/tmp/call-1.m4a", prepared = true, positionMs = 12_000, durationMs = 180_000)
        )

        /** The call whose recording is still on the bridge, so the card can only offer a download. */
        fun remoteRecording(): CallDetailUiState = finished().copy(audio = CallAudioUiState())

        const val LONG_RESULT_ANSWER =
            "Press one for reservations, two for the kitchen, and hold for the manager after six."
        const val DOWNLOAD_BUTTON = "Download the recording"
        const val DOWNLOADING_SUBTITLE = "Downloading from the bridge…"
        const val SAVED_SUBTITLE = "Saved on this phone."
    }
}
