package com.gbetton.ramonage.feature.route

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapCameraTest {
    private val annecy = Place(45.899, 6.129)
    private val sevrier = Place(45.864, 6.143)

    // The right of an 800 x 480 screen, the list on its left.
    private val visible = Area(300f, 0f, 800f, 480f)

    private fun camera(vararg places: Place) = MapCamera.around(places.toList(), visible, density = 1f)

    @Test
    fun `puts a place where the tiles of the IGN have it`() {
        // 16,384 tiles on each side at zoom 14: Annecy is in the tile 8470, 5835.
        val world = annecy.toWorld()

        assertEquals(8470, (world.x * 16_384).toInt())
        assertEquals(5835, (world.y * 16_384).toInt())
    }

    @Test
    fun `shows every place beside the list, the only one in the middle`() {
        val both = camera(annecy, sevrier)
        for (point in listOf(annecy, sevrier).map { it.toWorld() }) {
            assertTrue(both.screenX(point) in 348f..752f)
            assertTrue(both.screenY(point) in 47.9f..432.1f)
        }

        val one = camera(annecy)
        assertEquals(14.0, one.zoom, 0.0)
        assertEquals(550f, one.screenX(annecy.toWorld()), 0.01f)
        assertEquals(240f, one.screenY(annecy.toWorld()), 0.01f)
    }

    @Test
    fun `shows France without any place`() {
        val camera = camera()

        assertEquals(5.0, camera.zoom, 0.0)
        assertEquals(Place(46.6, 2.4).toWorld(), camera.center)
    }

    @Test
    fun `covers the whole screen with tiles side by side`() {
        val camera = camera(annecy)
        val areas = camera.tiles(800, 480).map { camera.areaOf(it) }

        assertTrue(areas.minOf { it.left } <= 0f && areas.maxOf { it.right } >= 800f)
        assertTrue(areas.minOf { it.top } <= 0f && areas.maxOf { it.bottom } >= 480f)
        assertEquals(256f, areas.first().width, 0.1f)
    }

    @Test
    fun `asks no tile out of the world`() {
        val tiles = MapCamera(WorldPoint(0.0, 0.0), 3.0, visible, 1f).tiles(800, 480)

        assertTrue(tiles.all { it.column in 0..7 && it.row in 0..7 })
    }

    @Test
    fun `follows the finger`() {
        val camera = camera(annecy)
        val moved = camera.moved(100f, -50f)

        assertEquals(450f, moved.screenX(annecy.toWorld()), 0.01f)
        assertEquals(290f, moved.screenY(annecy.toWorld()), 0.01f)
    }

    @Test
    fun `zooms around the fingers, within the levels of the map`() {
        val camera = camera(annecy)
        val point = sevrier.toWorld()
        val x = camera.screenX(point)
        val y = camera.screenY(point)
        val zoomed = camera.scaled(x, y, 2f)

        assertEquals(15.0, zoomed.zoom, 0.0001)
        assertEquals(x, zoomed.screenX(point), 0.1f)
        assertEquals(y, zoomed.screenY(point), 0.1f)
        assertEquals(19.0, camera.scaled(x, y, 1_000f).zoom, 0.0)
        assertEquals(3.0, camera.scaled(x, y, 0.00001f).zoom, 0.0)
    }
}
