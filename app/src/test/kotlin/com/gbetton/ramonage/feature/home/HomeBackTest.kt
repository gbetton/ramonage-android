package com.gbetton.ramonage.feature.home

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigationevent.DirectNavigationEventInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.ui.theme.AppTheme
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.customer
import com.gbetton.ramonage.feature.customers.customerCallbacks
import com.gbetton.ramonage.feature.customers.customerList
import com.gbetton.ramonage.feature.customers.shown
import com.gbetton.ramonage.feature.phone.RequestKind
import com.gbetton.ramonage.feature.settings.NotificationsChoice
import com.gbetton.ramonage.feature.settings.SettingsChoices
import com.gbetton.ramonage.feature.settings.SettingsContent
import com.gbetton.ramonage.feature.settings.ThemeChoice
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import com.gbetton.ramonage.feature.update.updateState
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The back gesture, sent as the system sends it. The screens are set on the activity as the app sets them: only then
 * do they receive it. Robolectric does not lay this content out as displayed: the tests check which screen is there.
 */
@RunWith(AndroidJUnit4::class)
class HomeBackTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var toOpen by mutableStateOf<RequestKind?>(null)

    @Before
    fun setUp() = compose.runOnUiThread {
        compose.activity.setContent {
            RamonageTheme {
                HomeContent(
                    customer = shown(customer()),
                    callbacks = customerCallbacks(),
                    settings = {
                        SettingsContent(
                            admin = SignedInAdmin("admin@example.com", "Alex Bernard"),
                            update = updateState(),
                            choices = SettingsChoices(
                                ThemeChoice(AppTheme.DARK) {
                                },
                                NotificationsChoice(emptySet()) {},
                            ),
                            onUpdate = {},
                            onSignOut = {},
                        )
                    },
                    requests =
                    RequestsTabs(
                        AppointmentRequestsTab(0, { _, _ -> }, { _, _, _ -> }),
                        RequestsTab(0) { Text("Visiteurs à rappeler") },
                        toOpen = toOpen,
                        onOpened = { toOpen = null },
                    ),
                    screens =
                    HomeScreens(
                        customerList = customerList(listOf(customer())),
                        customerForm = { _, _ ->
                            var asked by remember { mutableStateOf(false) }
                            // As the real form does after a change: the back gesture asks first.
                            BackHandler { asked = true }
                            Text(if (asked) "Question" else "Formulaire")
                        },
                        appointments = { _, _ -> },
                        appointmentForm = { _, _ -> },
                        customerHistory = { _, _ -> },
                        customerAppointments = { _, _ -> },
                    ),
                )
            }
        }
    }

    private fun back() {
        // Once the screen opened has settled: a back during its animation would close it as it opens.
        compose.waitForIdle()
        compose.runOnUiThread {
            val back = DirectNavigationEventInput()
            compose.activity.navigationEventDispatcher.addInput(back)
            back.backCompleted()
        }
        compose.waitForIdle()
    }

    @Test
    fun `goes back from the requests of a notification to the form open`() {
        compose.onNodeWithText("DURAND Camille").performClick()
        compose.onNodeWithText("Modifier").performClick()

        toOpen = RequestKind.CALLBACK
        compose.onNodeWithText("Visiteurs à rappeler").assertExists()
        back()

        compose.onNodeWithText("Formulaire").assertExists()
    }

    @Test
    fun `lets the form answer the back gesture`() {
        compose.onNodeWithText("DURAND Camille").performClick()
        compose.onNodeWithText("Modifier").performClick()

        back()

        compose.onNodeWithText("Question").assertExists()
        compose.onNodeWithText("Coordonnées").assertDoesNotExist()
    }

    @Test
    fun `goes back from the details to the list`() {
        compose.onNodeWithText("DURAND Camille").performClick()

        back()

        compose.onNodeWithText("DURAND Camille").assertExists()
        compose.onNodeWithText("Coordonnées").assertDoesNotExist()
    }
}
