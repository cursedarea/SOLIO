package com.example

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.ui.components.BiometricOverlay
import com.example.ui.theme.MyApplicationTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class BiometricOverlayTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun biometricOverlay_rendersCorrectlyAndAllowsBypassWithPIN() {
        var didUnlock = false

        composeTestRule.setContent {
            MyApplicationTheme {
                BiometricOverlay(
                    correctPasscode = "1234",
                    onUnlockSuccess = { didUnlock = true }
                )
            }
        }

        // Print semantics tree to log
        composeTestRule.onRoot().printToLog("SEMANTICS")

        // 1. Verify the biometric overlay screen is shown
        composeTestRule.onNodeWithTag("biometric_overlay_screen").assertExists()

        // 2. Verify status text is correct initially
        composeTestRule.onNodeWithText("TAP SENSOR", substring = true, ignoreCase = true).assertExists()

        // 3. Toggle biometric modes (Fingerprint -> FaceID)
        composeTestRule.onNodeWithTag("toggle_type_faceid").performClick()
        composeTestRule.onNodeWithText("TAP SCANNER", substring = true, ignoreCase = true).assertExists()

        // 4. Tap the bypass with pin button
        composeTestRule.onNodeWithTag("bypass_with_pin_button").performClick()

        // 5. Enter correct PIN (1234 or 0000) using the numeric pad
        composeTestRule.onNodeWithTag("pin_key_1").performClick()
        composeTestRule.onNodeWithTag("pin_key_2").performClick()
        composeTestRule.onNodeWithTag("pin_key_3").performClick()
        composeTestRule.onNodeWithTag("pin_key_4").performClick()

        // 6. Verify that onUnlockSuccess was triggered (AuthState.Success delay finishes)
        composeTestRule.mainClock.advanceTimeBy(1200L)
        composeTestRule.waitForIdle()
        assert(didUnlock)
    }
}
