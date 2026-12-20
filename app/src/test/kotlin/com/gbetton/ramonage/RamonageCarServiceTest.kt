package com.gbetton.ramonage

import android.content.Intent
import androidx.car.app.SessionInfo
import androidx.car.app.testing.SessionController
import androidx.car.app.testing.TestCarContext
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.feature.customers.CustomersCarScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

@RunWith(AndroidJUnit4::class)
class RamonageCarServiceTest {
    private val service = Robolectric.setupService(RamonageCarService::class.java)

    @Test
    fun `opens on the customers`() {
        val session = service.onCreateSession(SessionInfo.DEFAULT_SESSION_INFO)
        val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
        SessionController(session, carContext, Intent())

        assertTrue(session.onCreateScreen(Intent()) is CustomersCarScreen)
    }

    @Test
    fun `only accepts Android Auto`() {
        val validator = service.createHostValidator()

        assertEquals(setOf("com.google.android.projection.gearhead"), validator.allowedHosts.keys)
    }
}
