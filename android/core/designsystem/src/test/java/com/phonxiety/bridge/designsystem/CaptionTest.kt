package com.phonxiety.bridge.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Captions draw the text as given, in sentence case, and accessibility reads the same text. The
 * reference line renders the literal text in the caption style, so an image match proves the
 * caption does not change the casing on screen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class CaptionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun theCaptionDrawsAndAnnouncesTheTextAsGiven() {
        composeRule.setContent {
            PhonxietyTheme(darkTheme = true, dynamicColor = false) {
                Column {
                    Caption(text = "Microphone", modifier = Modifier.testTag("caption"))
                    Text(
                        text = "Microphone",
                        style = PhonxietyType().caption,
                        modifier = Modifier.testTag("reference")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("caption").assertTextEquals("Microphone")
        val rendered = composeRule.onNodeWithTag("caption").captureToImage().asAndroidBitmap()
        val reference = composeRule.onNodeWithTag("reference").captureToImage().asAndroidBitmap()
        assertTrue("the caption draws the text in its own casing", rendered.sameAs(reference))
    }
}
