package com.gbetton.ramonage

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `starts on the state of the back end`() {
        compose.onNodeWithText("Ramonage Gestion").assertIsDisplayed()
        compose.onNodeWithText("Serveur Ramonage").assertIsDisplayed()
    }
}
