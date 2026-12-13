package com.phonxiety.bridge.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.input.ImeAction
import com.phonxiety.bridge.PhoneCodec
import com.phonxiety.bridge.designsystem.LocalScrollToTop
import com.phonxiety.bridge.designsystem.PhonxietyTheme
import com.phonxiety.bridge.designsystem.ScrollToTopRegistry
import com.phonxiety.bridge.designsystem.UiText
import com.phonxiety.bridge.model.FailureKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * What the settings screen has to do: the overview opens each page and back returns to it, a whole
 * row toggles, a radio row selects, invalid numbers block saving, and only the daemon page saves.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenBehaviourTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun state(): SettingsUiState = previewSettingsState().let { state ->
        state.copy(
            phone = state.phone.copy(
                wifiLowLatency = false,
                thermalAwareness = false,
                batteryAwareness = false
            )
        )
    }

    private fun show(
        state: SettingsUiState = state(),
        callbacks: SettingsCallbacks = SettingsCallbacks(),
        registry: ScrollToTopRegistry? = null
    ) {
        val screen: @Composable () -> Unit = {
            PhonxietyTheme(dynamicColor = false) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsScreen(state = state, callbacks = callbacks)
                }
            }
        }
        composeRule.setContent {
            if (registry == null) {
                screen()
            } else {
                CompositionLocalProvider(LocalScrollToTop provides registry) { screen() }
            }
        }
    }

    /** Opens a subpage from its overview row; the row's headline is the page's title. */
    private fun open(title: String) {
        composeRule.onNodeWithText(title).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun theWholeToggleRowTogglesItsSetting() {
        val toggles = mutableListOf<Boolean>()
        show(callbacks = SettingsCallbacks(onBatteryAwareness = { toggles += it }))
        open(AUDIO)

        composeRule.onNodeWithText("Watch the battery").performScrollTo()
        composeRule.onNodeWithText("Watch the battery").assertIsOff()
        composeRule.onNodeWithText("Watch the battery").performClick()

        assertEquals(listOf(true), toggles)
    }

    @Test
    fun aRadioRowShowsTheCurrentChoiceAndSendsItsWireValue() {
        val codecs = mutableListOf<String>()
        show(callbacks = SettingsCallbacks(onCodec = { codecs += it }))
        open(AUDIO)

        composeRule.onNodeWithText("Opus").assertIsSelected()
        composeRule.onNodeWithText("PCM").performScrollTo().performClick()

        assertEquals(listOf(PhoneCodec.PCM), codecs)
    }

    @Test
    fun anInvalidNumberBlocksBothSaveActionsAndSaysWhy() {
        val state = state().let {
            it.copy(daemon = it.daemon.copy(form = it.daemon.form.copy(opusBitrate = "soon")))
        }
        show(state = state)
        open(DAEMON)

        composeRule.onNodeWithText("Enter a whole number").performScrollTo()
        composeRule.onNodeWithText("Enter a whole number").assertIsDisplayed()
        composeRule.onNodeWithText("Not saved. Enter a whole number for the highlighted fields.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Save daemon settings").assertIsNotEnabled()
    }

    @Test
    fun anInvalidFieldCountsAsEditedAndBlocksTheSave() {
        val clean = SettingsUiState(daemon = DaemonSettingsUi())
        assertEquals(false, clean.daemon.dirty)
        assertEquals(true, clean.daemon.valid)

        val invalid = clean.copy(daemon = clean.daemon.copy(form = clean.daemon.form.copy(opusBitrate = "soon")))
        assertEquals(true, invalid.daemon.dirty)
        assertEquals(false, invalid.daemon.valid)
        assertEquals(null, invalid.daemon.form.toValuesOrNull())
    }

    @Test
    fun unsavedDaemonEditsShowOnTheOverviewAndOnlyTheDaemonPageSaves() {
        // The preview's form differs from the daemon's values, so it holds unsaved edits.
        show()

        composeRule.onNodeWithText("Unsaved edits").assertIsDisplayed()
        composeRule.onNodeWithText("Save daemon settings").assertDoesNotExist()

        open(DAEMON)
        composeRule.onNodeWithText("Save daemon settings").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save daemon settings").assertDoesNotExist()
        composeRule.onNodeWithText("Unsaved edits").assertIsDisplayed()
    }

    @Test
    fun backFromASubpageReturnsToTheOverviewAndBackThereLeaves() {
        var backs = 0
        show(callbacks = SettingsCallbacks(onBack = { backs++ }))

        open(CONNECTION)
        composeRule.onNodeWithText("Transport").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Doctor").assertIsDisplayed()
        assertEquals("the arrow on a subpage returns to the overview", 0, backs)

        open(DEVICE)
        composeRule.onNodeWithText("Log level").assertIsDisplayed()
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Doctor").assertIsDisplayed()
        assertEquals("the system back on a subpage returns to the overview", 0, backs)

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals("the arrow on the overview leaves the screen", 1, backs)
    }

    @Test
    fun theSectionsReTapScrollsThePageThenReturnsToTheOverview() {
        val registry = ScrollToTopRegistry()
        show(registry = registry)
        open(DAEMON)

        val top = composeRule.onNodeWithText(DAEMON_PAGE_INTRO)
        composeRule.onNodeWithText("Reload from the daemon").performScrollTo()
        composeRule.waitForIdle()
        top.assertIsNotDisplayed()

        composeRule.runOnIdle { registry.dispatch("settings") }
        composeRule.waitForIdle()
        top.assertIsDisplayed()

        composeRule.runOnIdle { registry.dispatch("settings") }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Doctor").assertIsDisplayed()
    }

    @Test
    fun everyFormFieldDeclaresTheKeyboardActionTheFormNeeds() {
        show()
        open(DAEMON)

        field("Opus bitrate").performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ImeAction, ImeAction.Next))
        field("Gemini model").performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ImeAction, ImeAction.Done))
        // A multiline field keeps Enter for its newline instead of jumping onward.
        field("Relay URLs").performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ImeAction, ImeAction.Default))
    }

    @Test
    fun theLastFieldClosesTheFormWhenItsDoneIsPressed() {
        show()
        open(DAEMON)

        val last = field("Gemini model").performScrollTo()
        last.performClick()
        last.assertIsFocused()

        composeRule.runOnIdle {
            // The field's semantics action is the IME's own action; invoking it runs Done.
            last.fetchSemanticsNode().config[SemanticsActions.OnImeAction].action?.invoke()
        }
        composeRule.waitForIdle()
        last.assertIsNotFocused()
    }

    @Test
    fun retryingAFailedSaveSavesTheKeptEditsInsteadOfReloading() {
        var saves = 0
        var reloads = 0
        val edited = state().let {
            it.copy(
                daemon = it.daemon.copy(
                    form = it.daemon.form.copy(opusBitrate = "24000"),
                    error = UiText.Literal("the daemon is unreachable"),
                    errorKind = FailureKind.TRANSPORT,
                    errorOnSave = true
                )
            )
        }
        show(
            state = edited,
            callbacks = SettingsCallbacks(
                onSaveDaemon = { saves++ },
                onRefreshDaemon = { reloads++ }
            )
        )
        open(DAEMON)

        composeRule.onNodeWithText("Retry").performScrollTo().assertIsDisplayed().performClick()

        assertEquals("a failed save is retried as a save", 1, saves)
        assertEquals("a failed save does not throw the edits away", 0, reloads)
        composeRule.onNodeWithText("24000").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun retryingAFailedReadReloadsTheDaemonValues() {
        var saves = 0
        var reloads = 0
        val unread = state().let {
            it.copy(
                daemon = it.daemon.copy(
                    error = UiText.Literal("the daemon is unreachable"),
                    errorKind = FailureKind.TRANSPORT,
                    errorOnSave = false
                )
            )
        }
        show(
            state = unread,
            callbacks = SettingsCallbacks(
                onSaveDaemon = { saves++ },
                onRefreshDaemon = { reloads++ }
            )
        )
        open(DAEMON)

        composeRule
            .onNode(
                hasText("Reload from the daemon") and
                    hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
            )
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(1, reloads)
        assertEquals(0, saves)
    }

    private fun field(label: String) = composeRule.onNode(hasSetTextAction() and hasText(label))

    private companion object {
        const val CONNECTION = "Connection"
        const val AUDIO = "Audio"
        const val DEVICE = "Device"
        const val DAEMON = "Daemon settings"
        const val DAEMON_PAGE_INTRO = "A save sends only the keys that changed."
    }
}
