package io.github.deanalvero.cartocanvas.core

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TileMathTest {
    private fun legacyVisibleTiles(center: GeoCoordinate, zoom: Double, w: Float, h: Float): Set<TileCoordinate> {
        fun normalizeLongitude(value: Double): Double {
            var longitude = value
            while (longitude > 180.0) longitude -= 360.0
            while (longitude < -180.0) longitude += 360.0
            return longitude
        }
        fun project(c: GeoCoordinate, z: Int): Pair<Double, Double> {
            val lat = c.latitude.coerceIn(-85.05112878, 85.05112878)
            val rad = lat * PI / 180.0
            val lon = normalizeLongitude(c.longitude)
            val worldSize = 256.0 * 2.0.pow(z)
            val x = (lon + 180.0) / 360.0 * worldSize
            val y = (1.0 - ln(tan(PI / 4.0 + rad / 2.0)) / PI) / 2.0 * worldSize
            return x to y
        }
        val z = floor(zoom).toInt().coerceIn(2, 20)
        val scale = 2.0.pow(zoom - z)
        val (cx, cy) = project(center, z)
        val halfWidth = w / (2.0 * scale)
        val halfHeight = h / (2.0 * scale)
        val minX = floor((cx - halfWidth) / 256.0).toInt()
        val maxX = floor((cx + halfWidth) / 256.0).toInt()
        val minY = floor((cy - halfHeight) / 256.0).toInt()
        val maxY = floor((cy + halfHeight) / 256.0).toInt()
        val count = 1 shl z
        val result = LinkedHashSet<TileCoordinate>()
        for (rawX in minX..maxX) for (y in minY..maxY) {
            if (y !in 0 until count) continue
            result += TileCoordinate(z, floorMod(rawX, count), y)
        }
        return result
    }

    private val centers = listOf(
        GeoCoordinate(30.3602697, -97.7423043),
        GeoCoordinate(0.0, 0.0),
        GeoCoordinate(-33.9, 151.2),
        GeoCoordinate(64.1, -21.9),
        GeoCoordinate(10.0, 179.99),
        GeoCoordinate(84.0, 10.0)
    )

    @Test
    fun matchesTheOriginalVisibleTilesAtBearingZero() {
        for (center in centers) for (zoom in listOf(2.0, 2.7, 5.5, 10.0, 16.5, 18.99, 19.0)) {
            for ((w, h) in listOf(800f to 600f, 360f to 740f, 1920f to 1080f)) {
                val proj = WebMercatorProjection(CameraPosition(center, zoom), w.toDouble(), h.toDouble())
                val z = floor(zoom).toInt().coerceIn(2, 19)
                assertEquals(legacyVisibleTiles(center, zoom, w, h), proj.visibleTiles(z), "center=$center zoom=$zoom ${w}x$h")
            }
        }
    }

    @Test
    fun everyViewportPixelIsCoveredWhenTheMapIsRotated() {
        val center = GeoCoordinate(30.3602697, -97.7423043)
        for (bearing in listOf(0.0, 17.0, 45.0, 90.0, 133.0, 275.0)) {
            val proj = WebMercatorProjection(CameraPosition(center, 16.5, bearing), 800.0, 600.0)
            val tiles = proj.visibleTiles(16)
            var x = 0.0
            while (x <= 800.0) {
                var y = 0.0
                while (y <= 600.0) {
                    val tile = tileAt(proj.toGeo(ScreenPoint(x, y)), 16)
                    assertTrue(tile in tiles, "pixel ($x,$y) at bearing $bearing is on $tile which is not in the set")
                    y += 40.0
                }
                x += 40.0
            }
        }
    }

    @Test
    fun rotatedViewportNeedsAtLeastAsManyTiles() {
        val center = GeoCoordinate(30.3602697, -97.7423043)
        val north = WebMercatorProjection(CameraPosition(center, 16.5, 0.0), 800.0, 600.0).visibleTiles(16)
        val diagonal = WebMercatorProjection(CameraPosition(center, 16.5, 45.0), 800.0, 600.0).visibleTiles(16)
        assertTrue(diagonal.containsAll(north))
        assertTrue(diagonal.size > north.size)
    }

    @Test
    fun everyViewportPixelIsCoveredAtIsometricPitchAndDifferentBearings() {
        val center = GeoCoordinate(30.3602697, -97.7423043)
        for (bearing in listOf(0.0, 45.0, 90.0, 213.0)) {
            val proj = WebMercatorProjection(
                CameraPosition(center, 16.5, bearing, CameraPosition.ISOMETRIC_PITCH),
                800.0,
                600.0,
            )
            val tiles = proj.visibleTiles(16)
            var x = 0.0
            while (x <= 800.0) {
                var y = 0.0
                while (y <= 600.0) {
                    val tile = tileAt(proj.toGeo(ScreenPoint(x, y)), 16)
                    assertTrue(tile in tiles, "pixel ($x,$y) at bearing $bearing is on $tile which is not in the set")
                    y += 30.0
                }
                x += 30.0
            }
        }
    }

    @Test
    fun placedTilesLandWhereProjectionSaysTheyAre() {
        val proj = WebMercatorProjection(CameraPosition(GeoCoordinate(30.3602697, -97.7423043), 16.5), 800.0, 600.0)
        val z = 16
        val placed = proj.placeTiles(z)
        val first = placed.first()
        val n = (1 shl z).toDouble()
        val lon = first.tile.x / n * 360.0 - 180.0
        val lat = kotlin.math.atan(kotlin.math.sinh(PI * (1 - 2 * first.tile.y / n))) * 180.0 / PI
        val projected = proj.toScreen(GeoCoordinate(lat, lon))
        assertEquals(projected.x, first.left, 1e-3)
        assertEquals(projected.y, first.top, 1e-3)
        assertEquals(256.0 * 2.0.pow(16.5 - z), first.size, 1e-9)
    }

    @Test
    fun overzoomScalesMaximumZoomTilesWithoutChangingTheirTileZoom() {
        val center = GeoCoordinate(30.3602697, -97.7423043)

        val expectedTileSizes = listOf(
            20.0 to 512.0,
            21.0 to 1024.0,
            22.0 to 2048.0,
            23.0 to 4096.0,
        )

        for ((cameraZoom, expectedTileSize) in expectedTileSizes) {
            val projection = WebMercatorProjection(
                CameraPosition(center, cameraZoom),
                800.0,
                600.0,
            )
            val placed = projection.placeTiles(19)

            assertTrue(placed.isNotEmpty())
            assertTrue(placed.all { it.tile.zoom == 19 })
            assertEquals(expectedTileSize, placed.first().size, 1e-9)
        }
    }

    @Test
    fun tileDrawingTransformMatchesThePitchedProjection() {
        val center = GeoCoordinate(30.3602697, -97.7423043)
        val bearing = 45.0
        val pitch = CameraPosition.ISOMETRIC_PITCH
        val width = 800.0
        val height = 600.0
        val projection = WebMercatorProjection(CameraPosition(center, 16.5, bearing, pitch), width, height)
        val placed = projection.placeTiles(16).first()

        val tileCount = (1 shl placed.tile.zoom).toDouble()
        val tileNorthWest = GeoCoordinate(
            latitude = kotlin.math.atan(kotlin.math.sinh(PI * (1.0 - 2.0 * placed.tile.y / tileCount))) * 180.0 / PI,
            longitude = placed.tile.x / tileCount * 360.0 - 180.0,
        )
        val actual = projection.toScreen(tileNorthWest)
        val b = bearing * PI / 180.0
        val pitchScaleY = kotlin.math.cos(pitch * PI / 180.0)
        val x = placed.left - width / 2.0
        val y = placed.top - height / 2.0
        val rotatedX = x * kotlin.math.cos(b) + y * kotlin.math.sin(b)
        val rotatedY = -x * kotlin.math.sin(b) + y * kotlin.math.cos(b)
        val transformed = ScreenPoint(
            width / 2.0 + rotatedX,
            height / 2.0 + rotatedY * pitchScaleY,
        )
        assertEquals(actual.x, transformed.x, 1e-3)
        assertEquals(actual.y, transformed.y, 1e-3)
    }

    @Test
    fun emptyViewportYieldsNoTiles() {
        val proj = WebMercatorProjection(CameraPosition(GeoCoordinate(0.0, 0.0), 5.0), 0.0, 0.0)
        assertTrue(proj.placeTiles(5).isEmpty())
    }
}
