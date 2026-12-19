package com.gbetton.ramonage

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `starts on the sign-in`() {
        // Once the device is found to remember nobody.
        compose.waitUntil(TIMEOUT_MS) {
            compose.onAllNodesWithText("Ramonage Gestion").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Ramonage Gestion").assertIsDisplayed()
        compose.onNodeWithText("Bienvenue").assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
