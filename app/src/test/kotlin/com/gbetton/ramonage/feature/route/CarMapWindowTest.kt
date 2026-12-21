package com.gbetton.ramonage.feature.route

import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Surface
import android.view.WindowManager
import androidx.car.app.SurfaceContainer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CarMapWindowTest {
    private val surface = mockk<Surface>(relaxed = true) { every { isValid } returns true }
    private val size = SurfaceContainer(surface, 800, 480, 160)

    @Test
    fun `leaves the surface when Android gives no display`() {
        val manager =
            mockk<DisplayManager> {
                every { createVirtualDisplay(any(), any(), any(), any(), any(), any()) } returns null
            }
        val context = mockk<Context> { every { getSystemService(DisplayManager::class.java) } returns manager }

        assertNull(CarMapWindow.open(context, surface, size) {})
        verify(exactly = 1) { surface.release() }
    }

    @Test
    fun `leaves the surface and the display when the display is already gone`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val displays = context.getSystemService(DisplayManager::class.java)
        val before = displays.displays.size
        mockkConstructor(Presentation::class)
        try {
            every { anyConstructed<Presentation>().show() } throws WindowManager.InvalidDisplayException("gone")

            assertNull(CarMapWindow.open(context, surface, size) {})
        } finally {
            unmockkConstructor(Presentation::class)
        }
        verify(exactly = 1) { surface.release() }
        assertEquals(before, displays.displays.size)
    }
}
