package com.gbetton.ramonage.feature.route

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.Soot
import com.gbetton.ramonage.core.ui.theme.Stone200
import com.gbetton.ramonage.core.ui.theme.Stone300
import com.gbetton.ramonage.core.ui.theme.Stone400

/** What [MapPainter] draws over the map: [markers] are the located customers, by their number in the day. */
data class MapContent(
    val departure: Place? = null,
    val markers: Map<Int, Place> = emptyMap(),
    val road: List<Place> = emptyList(),
) {
    /** Every place to be seen. */
    val places get() = road + markers.values + listOfNotNull(departure)

    /** What a drawing needs, computed once: the map is drawn many times while it moves. */
    val roadPoints = road.map { it.toWorld() }

    /** The first customers last, so over the next ones, when they are close to each other. */
    val markersInOrder = markers.entries.sortedByDescending { it.key }.map { (number, place) ->
        number to
            place.toWorld()
    }
}

/** Draws the map of a day: its tiles, the road, the departure, each customer with its number, and the position. */
class MapPainter(private val attribution: String) {
    private val picture = Paint(Paint.FILTER_BITMAP_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
    private val digits =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Soot.toArgb() }
    private val path = Path()

    fun draw(canvas: Canvas, camera: MapCamera, content: MapContent, position: Place?, pictureOf: (Tile) -> Bitmap?) {
        canvas.drawColor(Stone200.toArgb())
        camera.tiles(canvas.width, canvas.height).forEach { tile ->
            val area = camera.areaOf(tile)
            pictureOf(tile)?.let { canvas.drawBitmap(it, null, area.toRect(), picture) }
        }
        drawRoad(canvas, camera, content.roadPoints)
        content.departure?.let { drawDot(canvas, camera, it, Dot(Soot.toArgb(), DEPARTURE_RADIUS)) }
        content.markersInOrder.forEach { (number, point) ->
            drawNumber(
                canvas,
                number,
                Disc(camera.screenX(point), camera.screenY(point), MARKER_RADIUS * camera.density),
            )
        }
        position?.let {
            val point = it.toWorld()
            fill.color = POSITION_HALO
            canvas.drawCircle(camera.screenX(point), camera.screenY(point), HALO_RADIUS * camera.density, fill)
            drawDot(canvas, camera, it, Dot(POSITION_COLOR, POSITION_RADIUS))
        }
        drawAttribution(canvas, camera)
    }

    private fun drawRoad(canvas: Canvas, camera: MapCamera, road: List<WorldPoint>) {
        if (road.isEmpty()) return
        path.rewind()
        road.forEachIndexed { index, point ->
            val x = camera.screenX(point)
            val y = camera.screenY(point)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        line.color = EmberBright.toArgb()
        line.strokeWidth = ROAD_WIDTH * camera.density
        canvas.drawPath(path, line)
    }

    /** The departure or the position: [dot], circled in white. */
    private fun drawDot(canvas: Canvas, camera: MapCamera, place: Place, dot: Dot) {
        val point = place.toWorld()
        fill.color = dot.color
        canvas.drawCircle(camera.screenX(point), camera.screenY(point), dot.radius * camera.density, fill)
        line.color = Color.WHITE
        line.strokeWidth = OUTLINE * camera.density
        canvas.drawCircle(camera.screenX(point), camera.screenY(point), dot.radius * camera.density, line)
    }

    private fun drawNumber(canvas: Canvas, number: Int, disc: Disc) {
        fill.color = EmberBright.toArgb()
        canvas.drawCircle(disc.x, disc.y, disc.radius, fill)
        line.color = Soot.toArgb()
        line.strokeWidth = disc.radius * OUTLINE / MARKER_RADIUS
        canvas.drawCircle(disc.x, disc.y, disc.radius, line)
        drawDigits(canvas, number, disc, Soot.toArgb())
    }

    private fun drawDigits(canvas: Canvas, number: Int, disc: Disc, color: Int) {
        digits.color = color
        digits.textSize = disc.radius * DIGITS
        canvas.drawText("$number", disc.x, disc.y - (digits.ascent() + digits.descent()) / 2, digits)
    }

    private fun drawAttribution(canvas: Canvas, camera: MapCamera) {
        small.textSize = ATTRIBUTION_SIZE * camera.density
        val space = ATTRIBUTION_SPACE * camera.density
        val right = camera.visible.right - space
        val bottom = camera.visible.bottom - space
        val left = right - small.measureText(attribution)
        fill.color = ATTRIBUTION_BACKGROUND
        canvas.drawRect(left - space, bottom + small.ascent() - space, right + space, bottom + space, fill)
        canvas.drawText(attribution, left, bottom, small)
    }

    /** The marker of the customer [number], for its line of the list; gray and empty when it is not on the map. */
    fun marker(number: Int, located: Boolean): Bitmap {
        val bitmap = createBitmap(MARKER_PICTURE, MARKER_PICTURE)
        val canvas = Canvas(bitmap)
        val center = MARKER_PICTURE / 2f
        val disc = Disc(center, center, center * MARKER_FILLING)
        if (located) {
            drawNumber(canvas, number, disc)
        } else {
            line.color = Stone400.toArgb()
            line.strokeWidth = disc.radius * OUTLINE / MARKER_RADIUS
            canvas.drawCircle(disc.x, disc.y, disc.radius, line)
            drawDigits(canvas, number, disc, Stone300.toArgb())
        }
        return bitmap
    }

    private data class Dot(val color: Int, val radius: Float)

    private data class Disc(val x: Float, val y: Float, val radius: Float)

    private fun Area.toRect() = RectF(left, top, right, bottom)

    private companion object {
        const val MARKER_RADIUS = 16f
        const val DEPARTURE_RADIUS = 8f
        const val POSITION_RADIUS = 10f

        /** The blue that maps use for where one is. */
        const val POSITION_COLOR = 0xFF2563EB.toInt()
        const val POSITION_HALO = 0x332563EB
        const val HALO_RADIUS = 24f
        const val OUTLINE = 2f
        const val ROAD_WIDTH = 5f

        /** The height of the digits in a marker, for a radius of 1. */
        const val DIGITS = 1.1f
        const val MARKER_PICTURE = 128
        const val MARKER_FILLING = 0.9f
        const val ATTRIBUTION_SIZE = 11f
        const val ATTRIBUTION_SPACE = 4f
        const val ATTRIBUTION_BACKGROUND = 0xB3FFFFFF.toInt()
    }
}
