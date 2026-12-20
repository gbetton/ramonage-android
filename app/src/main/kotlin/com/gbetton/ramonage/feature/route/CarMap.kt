package com.gbetton.ramonage.feature.route

import android.graphics.Rect
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.gbetton.ramonage.R
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * The map behind a screen of the car, drawn on the surface the car gives while the screen shows. It shows the whole
 * day, until it is moved or zoomed by hand.
 */
class CarMap(
    private val carContext: CarContext,
    repository: DayRouteRepository,
    scope: CoroutineScope,
    decoding: CoroutineDispatcher = Dispatchers.Default,
) : SurfaceCallback {
    val painter = MapPainter(carContext.getString(R.string.car_map_attribution))
    private val tiles = MapTiles(repository, scope, decoding, ::draw)

    /**
     * Where the map is drawn. The car gives the same surface again as another object, and refuses a drawing on it while
     * the former one is not released.
     */
    private var container: SurfaceContainer? = null
        set(value) {
            val former = field?.surface
            if (former !== value?.surface) former?.release()
            field = value
            if (value == null) tiles.keepOnly(emptyList())
        }
    private var visible: Area? = null
    private var content = MapContent()

    /** What is shown, null until the car gives its surface, and until it is fitted to the day again. */
    var camera: MapCamera? = null
        private set
    private var movedByHand = false
    private var centerOnceKnown = false

    /** Where the car is, null until it is known. */
    var position: Place? = null
        set(value) {
            field = value
            if (centerOnceKnown) centerOnPosition() else draw()
        }

    /** Takes the surface of the car while the screen shows. */
    val whileShown =
        object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(this@CarMap)
            }

            override fun onStop(owner: LifecycleOwner) {
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
                container = null
            }
        }

    /** Shows [content]; [newDay] when it is no longer the same day, whose map is then shown whole. */
    fun show(content: MapContent, newDay: Boolean) {
        if (newDay) {
            movedByHand = false
            centerOnceKnown = false
        }
        if (content == this.content && !newDay) return
        this.content = content
        fit()
    }

    /** Shows where the car is, at once or as soon as it is known. */
    fun centerOnPosition() {
        val place = position
        centerOnceKnown = place == null
        if (place != null) moveByHand { it.centeredOn(place) }
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        container = surfaceContainer
        fit()
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        container = null
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        val area = with(visibleArea) { Area(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()) }
        visible = area.takeIf { it.width > 0 && it.height > 0 }
        fit()
    }

    override fun onScroll(distanceX: Float, distanceY: Float) = moveByHand { it.moved(distanceX, distanceY) }

    /** A double tap gives no focus: the middle of the map. */
    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) = moveByHand {
        val focused = focusX >= 0 && focusY >= 0
        it.scaled(
            if (focused) focusX else it.visible.centerX,
            if (focused) focusY else it.visible.centerY,
            scaleFactor,
        )
    }

    private fun moveByHand(move: (MapCamera) -> MapCamera) {
        camera = camera?.let(move) ?: return
        movedByHand = true
        draw()
    }

    /** Shows the whole day in the part of the surface the car leaves free. */
    private fun fit() {
        val surface = container ?: return
        val area = visible ?: Area(0f, 0f, surface.width.toFloat(), surface.height.toFloat())
        val density = surface.dpi.coerceAtLeast(NORMAL_DPI) / NORMAL_DPI.toFloat()
        val moved = camera?.takeIf { movedByHand }
        camera = moved?.copy(visible = area) ?: MapCamera.around(content.places, area, density)
        draw()
    }

    private fun draw() {
        val camera = camera ?: return
        val surface = container?.surface?.takeIf { it.isValid } ?: return
        val canvas = surface.lockCanvas(null)
        try {
            tiles.keepOnly(camera.tiles(canvas.width, canvas.height))
            painter.draw(canvas, camera, content, position, tiles::picture)
        } finally {
            surface.unlockCanvasAndPost(canvas)
        }
    }

    private companion object {
        const val NORMAL_DPI = 160
    }
}
