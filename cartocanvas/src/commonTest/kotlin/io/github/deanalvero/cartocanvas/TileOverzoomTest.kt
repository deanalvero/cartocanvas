package io.github.deanalvero.cartocanvas

import io.github.deanalvero.cartocanvas.core.CameraPosition
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.WebMercatorProjection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class TileOverzoomTest {
    @Test
    fun cameraZoomRangeUsesNativeTileMaximumPlusConfiguredOverzoom() {
        val source = OsmTileSource("CartoCanvasTest/1.0")

        assertEquals(2.0..23.0, source.cameraZoomRange())
        assertEquals(2.0..19.0, source.cameraZoomRange(extraZoomLevels = 0))
        assertEquals(2.0..21.0, source.cameraZoomRange(extraZoomLevels = 2))
        assertEquals(3.0..25.0, source.cameraZoomRange(extraZoomLevels = 6, minimumZoom = 3.0))
        assertFailsWith<IllegalArgumentException> {
            source.cameraZoomRange(extraZoomLevels = -1)
        }
    }

    @Test
    fun overzoomReusesVisibleTilesAtTheSourceMaximumZoom() {
        val center = GeoCoordinate(30.3602697, -97.7423043)
        val source = OsmTileSource("CartoCanvasTest/1.0")

        val maxZoomTiles = WebMercatorProjection(
            CameraPosition(center, 19.0), 800.0, 600.0
        ).visibleTilesFor(source)
        val overzoomTileSets = (20..23).map { cameraZoom ->
            WebMercatorProjection(
                CameraPosition(center, cameraZoom.toDouble()), 800.0, 600.0
            ).visibleTilesFor(source)
        }

        assertTrue(maxZoomTiles.isNotEmpty())
        assertTrue(overzoomTileSets.all { tiles -> tiles.isNotEmpty() })
        assertTrue((maxZoomTiles + overzoomTileSets.flatten()).all { it.zoom == 19 })
        assertTrue(overzoomTileSets.all { tiles -> maxZoomTiles.containsAll(tiles) })
    }
}
