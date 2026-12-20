package com.gbetton.ramonage.feature.route

import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

/** A square of the map at [zoom], as the back end gives them: the [column] from the west, the [row] from the north. */
data class Tile(val zoom: Int, val column: Int, val row: Int)

/** A point of the world in Web Mercator, from 0 to 1 eastwards and southwards. */
data class WorldPoint(val x: Double, val y: Double)

/** Where the place is in Web Mercator. */
fun Place.toWorld() = WorldPoint(
    x = (longitude + HALF_TURN) / TURN,
    y = (1 - asinh(tan(Math.toRadians(latitude))) / PI) / 2,
)

/** A rectangle of the screen, in pixels. */
data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    val centerX get() = (left + right) / 2
    val centerY get() = (top + bottom) / 2
}

/**
 * What the map shows: [center] in the middle of the [visible] part of the screen, the list hiding the rest.
 *
 * @param zoom the zoom level of the tiles, with the steps between two levels.
 * @param density how much larger than on a screen of 160 dpi everything is drawn, to be as readable.
 */
data class MapCamera(val center: WorldPoint, val zoom: Double, val visible: Area, val density: Float) {
    /** The size of the whole world, in pixels. */
    private val world get() = TILE_SIZE * density * 2.0.pow(zoom)

    fun screenX(point: WorldPoint): Float = (visible.centerX + (point.x - center.x) * world).toFloat()

    fun screenY(point: WorldPoint): Float = (visible.centerY + (point.y - center.y) * world).toFloat()

    /** The tiles that cover a screen of [width] by [height] pixels. */
    fun tiles(width: Int, height: Int): List<Tile> {
        val level = zoom.roundToInt().coerceIn(0, MAX_TILE_ZOOM)
        val count = 1 shl level

        // The tiles between two points of the screen, at [middle] pixels from the center of the map.
        fun range(size: Int, middle: Float, center: Double): IntRange {
            val first = floor((center - middle / world) * count).toInt()
            val last = floor((center + (size - middle) / world) * count).toInt()
            return first.coerceAtLeast(0)..last.coerceAtMost(count - 1)
        }
        return range(height, visible.centerY, center.y).flatMap { row ->
            range(width, visible.centerX, center.x).map { column -> Tile(level, column, row) }
        }
    }

    /** Where [tile] is drawn. */
    fun areaOf(tile: Tile): Area {
        val count = (1 shl tile.zoom).toDouble()
        val start = WorldPoint(tile.column / count, tile.row / count)
        val end = WorldPoint((tile.column + 1) / count, (tile.row + 1) / count)
        return Area(screenX(start), screenY(start), screenX(end), screenY(end))
    }

    /** The map moved by a finger that slid by [distanceX] and [distanceY] pixels, as Android counts them. */
    fun moved(distanceX: Float, distanceY: Float) = copy(
        center =
        WorldPoint(
            x = (center.x + distanceX / world).coerceIn(0.0, 1.0),
            y = (center.y + distanceY / world).coerceIn(0.0, 1.0),
        ),
    )

    /** The map [factor] times larger, the point at [focusX] and [focusY] staying in place. */
    fun scaled(focusX: Float, focusY: Float, factor: Float): MapCamera {
        val scaled = copy(zoom = (zoom + ln(factor.toDouble()) / ln(2.0)).coerceIn(MIN_ZOOM, MAX_ZOOM))
        val awayX = focusX - visible.centerX
        val awayY = focusY - visible.centerY
        return scaled.copy(
            center =
            WorldPoint(
                x = (center.x + awayX / world - awayX / scaled.world).coerceIn(0.0, 1.0),
                y = (center.y + awayY / world - awayY / scaled.world).coerceIn(0.0, 1.0),
            ),
        )
    }

    /** The map with [place] in the middle, close enough to see its streets. */
    fun centeredOn(place: Place) = copy(center = place.toWorld(), zoom = maxOf(zoom, CLOSEST))

    companion object {
        /** Every one of [places] in the [visible] part of the screen, as on the web; France without any. */
        fun around(places: List<Place>, visible: Area, density: Float): MapCamera {
            if (places.isEmpty()) return MapCamera(FRANCE.toWorld(), FRANCE_ZOOM, visible, density)
            val points = places.map { it.toWorld() }
            val left = points.minOf { it.x }
            val right = points.maxOf { it.x }
            val top = points.minOf { it.y }
            val bottom = points.maxOf { it.y }

            // The zoom at which a part of the world fills a length of the screen, the margins left out.
            fun zoom(pixels: Float, part: Double): Double {
                val room = (pixels - 2 * MARGIN * density).coerceAtLeast(1f)
                return if (part == 0.0) CLOSEST else ln(room / (part * TILE_SIZE * density)) / ln(2.0)
            }
            return MapCamera(
                center = WorldPoint((left + right) / 2, (top + bottom) / 2),
                zoom = minOf(zoom(visible.width, right - left), zoom(visible.height, bottom - top), CLOSEST)
                    .coerceAtLeast(MIN_ZOOM),
                visible = visible,
                density = density,
            )
        }
    }
}

private const val TURN = 360.0
private const val HALF_TURN = 180.0
private const val TILE_SIZE = 256

/** The closest tiles of the Plan IGN. */
private const val MAX_TILE_ZOOM = 19
private const val MIN_ZOOM = 3.0
private const val MAX_ZOOM = 19.0

/** The closest the map comes by itself, as on the web. */
private const val CLOSEST = 14.0

/** Around the customers, so that their markers are whole. */
private const val MARGIN = 48

/** The whole country, as on the web. */
private val FRANCE = Place(46.6, 2.4)
private const val FRANCE_ZOOM = 5.0
