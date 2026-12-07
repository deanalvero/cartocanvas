package io.github.deanalvero.cartocanvas.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.PI

public data class TileCoordinate(val zoom: Int, val x: Int, val y: Int)

public data class PlacedTile(
    val tile: TileCoordinate,
    val left: Double,
    val top: Double,
    val size: Double,
)

public fun MapProjection.placeTiles(tileZoom: Int): List<PlacedTile> {
    if (widthPx <= 0.0 || heightPx <= 0.0) return emptyList()
    val z = tileZoom.coerceIn(0, 30)
    val tileCount = 1 shl z
    val worldSize = TILE_SIZE * tileCount
    val scale = 2.0.pow(camera.zoom - z)
    val centerX = lonToWorldX(camera.center.longitude, worldSize)
    val centerY = latToWorldY(camera.center.latitude, worldSize)

    val bearing = camera.bearing * PI / 180.0
    val pitch = camera.pitch.coerceIn(0.0, MAX_CAMERA_PITCH_DEGREES) * PI / 180.0
    val pitchScaleY = cos(pitch).coerceAtLeast(1e-6)
    val halfW = widthPx / 2.0 / scale
    val halfH = heightPx / 2.0 / (scale * pitchScaleY)
    val halfX = abs(halfW * cos(bearing)) + abs(halfH * sin(bearing))
    val halfY = abs(halfW * sin(bearing)) + abs(halfH * cos(bearing))

    val minX = floor((centerX - halfX) / TILE_SIZE).toInt()
    val maxX = floor((centerX + halfX) / TILE_SIZE).toInt()
    val minY = floor((centerY - halfY) / TILE_SIZE).toInt()
    val maxY = floor((centerY + halfY) / TILE_SIZE).toInt()

    val size = TILE_SIZE * scale
    val result = ArrayList<PlacedTile>()
    for (rawX in minX..maxX) {
        for (y in minY..maxY) {
            if (y !in 0 until tileCount) continue
            result += PlacedTile(
                tile = TileCoordinate(z, floorMod(rawX, tileCount), y),
                left = (rawX * TILE_SIZE - centerX) * scale + widthPx / 2.0,
                top = (y * TILE_SIZE - centerY) * scale + heightPx / 2.0,
                size = size,
            )
        }
    }
    return result
}

public fun MapProjection.visibleTiles(tileZoom: Int): Set<TileCoordinate> =
    placeTiles(tileZoom).mapTo(LinkedHashSet()) { it.tile }

public fun tileAt(coordinate: GeoCoordinate, zoom: Int): TileCoordinate {
    require(zoom in 0..30) { "zoom must be in 0..30" }
    val count = 1 shl zoom
    val worldSize = TILE_SIZE * count
    return TileCoordinate(
        zoom = zoom,
        x = floorMod(floor(lonToWorldX(coordinate.longitude, worldSize) / TILE_SIZE).toInt(), count),
        y = floor(latToWorldY(coordinate.latitude, worldSize) / TILE_SIZE).toInt().coerceIn(0, count - 1),
    )
}

internal fun floorMod(value: Int, modulus: Int): Int {
    val remainder = value % modulus
    return if (remainder < 0) remainder + modulus else remainder
}
