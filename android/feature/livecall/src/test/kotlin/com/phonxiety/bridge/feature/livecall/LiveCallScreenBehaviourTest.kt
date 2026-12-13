package com.phonxiety.bridge.feature.livecall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import com.phonxiety.bridge.designsystem.PhonxietyTheme
import com.phonxiety.bridge.designsystem.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the screen does with its sheets and its pinned hang-up: a failure is never drawn under a
 * sheet, a running call can be ended from any sheet, a sheet whose control goes away stays gone,
 * and the hang-up is whole on the smallest phone at 200 % text and on a landscape phone with a
 * failure on screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class LiveCallScreenBehaviourTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val state = mutableStateOf(LiveCallSamples.live)

    private fun setScreen(fontScale: Float = 1f) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                PhonxietyTheme(dynamicColor = false) {
                    Box(
                        modifier = Modifier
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
                            onConfirmHangUp = {},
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
        }
    }

    private fun openKeypad() {
        composeRule.onNodeWithText("Keypad").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNode(KEYPAD_SHEET).assertExists()
    }

    @Test
    fun aFailureClosesTheOpenSheet() {
        setScreen()
        openKeypad()

        state.value = state.value.copy(error = UiText.Literal(FAILURE), errorCode = "link_down")
        composeRule.waitForIdle()

        composeRule.onNode(KEYPAD_SHEET).assertDoesNotExist()
        composeRule.onNodeWithText(FAILURE).assertIsDisplayed()
    }

    @Test
    fun hangUpCanBeStartedFromASheet() {
        setScreen()
        openKeypad()

        composeRule
            .onNode(hasText("Hang up") and hasAnyAncestor(KEYPAD_SHEET))
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        // The sheet steps aside for the same confirmation the pinned button asks for.
        assertEquals(true, state.value.pendingHangUp)
        composeRule.onNode(KEYPAD_SHEET).assertDoesNotExist()
        composeRule.onNodeWithText("Hang up now?").assertIsDisplayed()
    }

    @Test
    fun aSheetWhoseControlGoesAwayClosesAndDoesNotReturn() {
        setScreen()
        openKeypad()
        val controls = state.value.controls

        state.value = state.value.copy(controls = controls.copy(dtmf = ControlAvailability.DISABLED))
        composeRule.waitForIdle()
        composeRule.onNode(KEYPAD_SHEET).assertDoesNotExist()

        state.value = state.value.copy(controls = controls)
        composeRule.waitForIdle()
        composeRule.onNode(KEYPAD_SHEET).assertDoesNotExist()
        composeRule.onNodeWithText("#").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun hangUpIsWholeOnTheSmallestPhoneAtTwoHundredPercent() {
        setScreen(fontScale = 2f)
        assertHangUpIsWhole()
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-xxhdpi")
    fun hangUpIsWholeOnALandscapePhoneWithAFailure() {
        state.value = state.value.copy(error = UiText.Literal(FAILURE), errorCode = "link_down")
        setScreen()
        assertHangUpIsWhole()
        composeRule.onNodeWithText(FAILURE).assertIsDisplayed()
    }

    private fun assertHangUpIsWhole() {
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        val hangUp = composeRule.onNodeWithText("Hang up").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("the hang-up ends inside the screen", hangUp.bottom <= root.bottom)
        assertTrue("the hang-up starts inside the screen", hangUp.top >= root.top)
    }

    private companion object {
        const val NOW = 1_764_000_074_000L
        const val FAILURE = "the instruction did not reach the agent"

        val KEYPAD_SHEET = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Keypad")
    }
}
