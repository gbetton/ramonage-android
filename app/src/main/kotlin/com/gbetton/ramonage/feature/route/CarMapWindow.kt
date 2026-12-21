package com.gbetton.ramonage.feature.route

import android.app.Presentation
import android.content.Context
import android.graphics.Canvas
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.util.Log
import android.view.Surface
import android.view.View
import android.view.WindowManager
import androidx.car.app.SurfaceContainer

/**
 * A window over the whole surface of the car, on a virtual display. Android then draws on the surface, rather than
 * the app: it leaves the surface when the process of the app ends. A process that draws by itself keeps it even once
 * ended, and the next one, which the car gives the same surface, is refused.
 *
 * @property size the size and the density of the surface, as the car gives them.
 */
class CarMapWindow private constructor(
    private val surface: Surface,
    val size: SurfaceContainer,
    private val display: VirtualDisplay,
    private val presentation: Presentation,
    private val view: View,
) {
    fun redraw() = view.invalidate()

    /** Leaves the surface, which the car may give again. */
    fun release() {
        presentation.dismiss()
        display.release()
        surface.release()
    }

    companion object {
        private const val DISPLAY_NAME = "Ramonage map"

        /**
         * Opens a window on [surface]; null, the surface then left, when Android refuses it, for example because the
         * car has just taken the surface back.
         *
         * @param onDraw draws the content, at first and after each [redraw].
         */
        fun open(context: Context, surface: Surface, size: SurfaceContainer, onDraw: (Canvas) -> Unit): CarMapWindow? {
            val display: VirtualDisplay? =
                context
                    .getSystemService(DisplayManager::class.java)
                    .createVirtualDisplay(DISPLAY_NAME, size.width, size.height, size.dpi.coerceAtLeast(1), surface, 0)
            if (display == null) {
                surface.release()
                return null
            }
            val presentation = Presentation(context, display.display)
            val view =
                object : View(presentation.context) {
                    override fun onDraw(canvas: Canvas) = onDraw(canvas)
                }
            presentation.setContentView(view)
            val window = CarMapWindow(surface, size, display, presentation, view)
            return try {
                presentation.show()
                window
            } catch (error: WindowManager.InvalidDisplayException) {
                Log.w(DISPLAY_NAME, "The display of the map is already gone", error)
                window.release()
                null
            }
        }
    }
}
