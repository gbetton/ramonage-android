package com.gbetton.ramonage.feature.route

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.view.Surface
import android.view.ViewGroup
import androidx.car.app.AppManager
import androidx.car.app.SurfaceContainer
import androidx.car.app.testing.TestAppManager
import androidx.car.app.testing.TestCarContext
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.Stone200
import com.gbetton.ramonage.testing.MainDispatcherRule
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.ByteArrayOutputStream
import kotlin.time.Duration.Companion.minutes

// advanceTimeBy and runCurrent are still experimental in kotlinx-coroutines-test; they are the documented way
// to run coroutines.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CarMapTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
    private val repository = mockk<DayRouteRepository>()
    private val screen = createBitmap(WIDTH, HEIGHT)
    private val surface = surface()
    private val annecy = Place(45.899, 6.129)
    private val sevrier = Place(45.864, 6.143)
    private val content = MapContent(annecy, mapOf(1 to sevrier), listOf(annecy, sevrier))

    /** In the background: a tile that fails is asked again as long as the map shows. */
    private fun TestScope.map() = CarMap(carContext, repository, backgroundScope, dispatcher)

    /** Refuses that the app draws on it, as when a former process, now ended, did. */
    private fun surface() = mockk<Surface>(relaxed = true) {
        every { isValid } returns true
        every { lockCanvas(any()) } throws IllegalArgumentException()
        every { lockHardwareCanvas() } throws IllegalArgumentException()
    }

    private fun CarMap.open() {
        onSurfaceAvailable(SurfaceContainer(surface, WIDTH, HEIGHT, 160))
        refresh()
    }

    /** Draws the window on [screen] as Android does: only when it has asked for it. */
    private fun refresh() {
        val view = ShadowDialog.getLatestDialog().findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        view.layout(0, 0, WIDTH, HEIGHT)
        if (view.isDirty) view.draw(Canvas(screen))
    }

    private fun CarMap.colorAt(place: Place, dx: Int = 0): Int {
        val camera = camera!!
        return screen[camera.screenX(place.toWorld()).toInt() + dx, camera.screenY(place.toWorld()).toInt()]
    }

    private fun blueTile() = ByteArrayOutputStream().also {
        createBitmap(256, 256).apply { eraseColor(Color.BLUE) }.compress(Bitmap.CompressFormat.PNG, 100, it)
    }.toByteArray()

    @Test
    fun `draws the tiles once loaded, the road and the customers`() = runTest(dispatcher) {
        coEvery { repository.tile(any()) } returns ApiResult.Success(blueTile())
        val map = map()
        map.show(content, newDay = true)
        map.open()
        assertEquals(Stone200.toArgb(), screen[5, 5])
        runCurrent()
        refresh()

        assertEquals(Color.BLUE, screen[5, 5])
        assertEquals(EmberBright.toArgb(), map.colorAt(sevrier, dx = -11))
        val middle = Place((annecy.latitude + sevrier.latitude) / 2, (annecy.longitude + sevrier.longitude) / 2)
        assertEquals(EmberBright.toArgb(), map.colorAt(middle))
    }

    @Test
    fun `stops loading the tiles the map has left, and asks them again once back`() = runTest(dispatcher) {
        val answer = CompletableDeferred<ApiResult<ByteArray>>()
        val stopped = mutableListOf<Tile>()
        coEvery { repository.tile(any()) } coAnswers
            {
                try {
                    answer.await()
                } catch (error: CancellationException) {
                    stopped += firstArg<Tile>()
                    throw error
                }
            }
        val map = map()
        map.show(content, newDay = true)
        map.open()
        runCurrent()
        val first = map.camera!!.tiles(WIDTH, HEIGHT)

        map.onScroll(WIDTH * 10f, 0f)
        runCurrent()
        assertEquals(first.toSet(), stopped.toSet())

        map.onScroll(-WIDTH * 10f, 0f)
        refresh()
        answer.complete(ApiResult.Success(blueTile()))
        runCurrent()
        refresh()
        coVerify(exactly = 2) { repository.tile(first.first()) }
        assertEquals(Color.BLUE, screen[5, 5])
    }

    @Test
    fun `asks again after a while a tile that failed, only while the map shows`() = runTest(dispatcher) {
        coEvery { repository.tile(any()) } returns ApiResult.Failure(ApiError.Network)
        val map = map()
        map.open()
        runCurrent()
        val tile = map.camera!!.tiles(WIDTH, HEIGHT).first()
        map.position = annecy
        refresh()
        runCurrent()
        coVerify(exactly = 1) { repository.tile(tile) }

        coEvery { repository.tile(any()) } returns ApiResult.Success(blueTile())
        advanceTimeBy(1.minutes)
        refresh()
        assertEquals(Color.BLUE, screen[5, 5])

        coEvery { repository.tile(any()) } returns ApiResult.Failure(ApiError.Network)
        val hidden = map()
        hidden.open()
        runCurrent()
        hidden.onSurfaceDestroyed(mockk())
        clearMocks(repository, answers = false)
        advanceTimeBy(1.minutes)
        coVerify(exactly = 0) { repository.tile(any()) }
    }

    @Test
    fun `asks once a tile that is refused`() = runTest(dispatcher) {
        coEvery { repository.tile(any()) } returns ApiResult.Failure(ApiError.Http(404))
        val map = map()
        map.open()
        advanceTimeBy(1.minutes)
        map.position = annecy
        refresh()
        runCurrent()
        coVerify(exactly = 1) { repository.tile(map.camera!!.tiles(WIDTH, HEIGHT).first()) }
    }

    @Test
    fun `shows the day beside the list, until it is moved by hand`() = runTest(dispatcher) {
        coEvery { repository.tile(any()) } returns ApiResult.Failure(ApiError.Network)
        val map = map()
        map.onScroll(10f, 10f)
        assertNull(map.camera)
        map.open()
        map.show(content, newDay = true)
        map.onVisibleAreaChanged(Rect(300, 0, WIDTH, HEIGHT))
        assertEquals(550f, map.camera!!.visible.centerX, 0f)
        val fitted = map.camera

        map.onScroll(10f, 0f)
        map.onScale(-1f, -1f, 2f)
        val moved = map.camera
        assertNotEquals(fitted, moved)
        map.show(content.copy(road = emptyList()), newDay = false)
        assertEquals(moved, map.camera)

        map.show(content, newDay = true)
        assertEquals(fitted, map.camera)
    }

    @Test
    fun `shows the position, and centers on it as soon as it is known`() = runTest(dispatcher) {
        coEvery { repository.tile(any()) } returns ApiResult.Failure(ApiError.Network)
        val map = map()
        map.show(content, newDay = true)
        map.open()
        val fitted = map.camera
        val here = Place(45.88, 6.1)
        map.position = here
        assertEquals(fitted, map.camera)
        refresh()
        assertEquals(BLUE, map.colorAt(here))

        map.centerOnPosition()
        assertEquals(here.toWorld(), map.camera!!.center)
        map.show(content, newDay = true)
        assertEquals(fitted, map.camera)

        val late = map()
        late.open()
        late.centerOnPosition()
        late.position = here
        assertEquals(here.toWorld(), late.camera!!.center)
    }

    @Test
    fun `takes the surface of the car only while it shows`() = runTest(dispatcher) {
        coEvery { repository.tile(any()) } returns ApiResult.Failure(ApiError.Network)
        val manager = carContext.getCarService(AppManager::class.java) as TestAppManager
        val map = map()
        map.whileShown.onStart(mockk())
        assertSame(map, manager.surfaceCallback)
        map.open()
        val window = ShadowDialog.getLatestDialog()
        assertTrue(window.isShowing)

        map.onSurfaceDestroyed(mockk())
        assertFalse(window.isShowing)
        map.show(content, newDay = true)
        map.whileShown.onStop(mockk())
        assertNull(manager.surfaceCallback)
        assertSame(window, ShadowDialog.getLatestDialog())
    }

    @Test
    fun `releases each surface once it is replaced, destroyed or no longer shown`() = runTest(dispatcher) {
        coEvery { repository.tile(any()) } returns ApiResult.Failure(ApiError.Network)
        val surfaces = List(3) { surface() }
        val (replaced, destroyed, hidden) = surfaces.map { SurfaceContainer(it, WIDTH, HEIGHT, 160) }
        val map = map()

        map.onSurfaceAvailable(replaced)
        map.onSurfaceAvailable(destroyed)
        verify(exactly = 1) { surfaces[0].release() }
        verify(exactly = 0) { surfaces[1].release() }

        map.onSurfaceDestroyed(destroyed)
        verify(exactly = 1) { surfaces[1].release() }

        map.onSurfaceAvailable(hidden)
        map.whileShown.onStop(mockk())
        verify(exactly = 1) { surfaces[2].release() }
        assertTrue(displays().isEmpty())
    }

    /** The virtual displays left open. */
    private fun displays() = carContext.getSystemService(DisplayManager::class.java).displays.drop(1)

    @Test
    fun `draws nothing without a surface`() = runTest(dispatcher) {
        val map = map()
        map.onSurfaceAvailable(SurfaceContainer(null, 0, 0, 0))
        map.onSurfaceAvailable(SurfaceContainer(mockk { every { isValid } returns false }, WIDTH, HEIGHT, 160))
        assertNull(map.camera)
        assertNull(ShadowDialog.getLatestDialog())
    }

    private companion object {
        const val WIDTH = 800
        const val HEIGHT = 480
        const val BLUE = 0xFF2563EB.toInt()
    }
}
