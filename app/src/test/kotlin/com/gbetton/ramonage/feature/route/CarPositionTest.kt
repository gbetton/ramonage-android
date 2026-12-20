package com.gbetton.ramonage.feature.route

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.car.app.testing.TestCarContext
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class CarPositionTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val manager = shadowOf(application.getSystemService(LocationManager::class.java))
    private val places = mutableListOf<Place>()
    private val carContext = TestCarContext.createCarContext(application)
    private val position = CarPosition(carContext, places::add)

    private fun move(latitude: Double) {
        val location = Location(LocationManager.GPS_PROVIDER)
        location.latitude = latitude
        location.longitude = 6.1
        manager.simulateLocation(location)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `follows the car only while the screen shows`() {
        shadowOf(application).grantPermissions(ACCESS_FINE_LOCATION)
        // As on a phone without the provider that merges the others.
        manager.removeProvider(LocationManager.FUSED_PROVIDER)
        assertTrue(position.allowed)
        position.onStart(mockk())
        move(45.9)
        assertEquals(listOf(Place(45.9, 6.1)), places)

        position.onStop(mockk())
        move(45.8)
        assertEquals(1, places.size)
    }

    @Test
    fun `follows the car once allowed, unless the screen was left before the answer`() {
        manager.removeProvider(LocationManager.FUSED_PROVIDER)
        position.onStart(mockk())
        position.ask {}
        position.onStop(mockk())
        shadowOf(application).grantPermissions(ACCESS_FINE_LOCATION)
        val answer = carContext.lastPermissionRequestInfo!!.listener
        answer.onRequestPermissionsResult(listOf(ACCESS_FINE_LOCATION), emptyList())
        move(45.9)
        assertTrue(places.isEmpty())

        position.onStart(mockk())
        answer.onRequestPermissionsResult(listOf(ACCESS_FINE_LOCATION), emptyList())
        places.clear()
        move(45.8)
        assertEquals(listOf(Place(45.8, 6.1)), places)
    }

    @Test
    fun `follows nothing without the permission`() {
        position.onStart(mockk())
        move(45.9)

        assertFalse(position.allowed)
        assertTrue(places.isEmpty())
    }
}
