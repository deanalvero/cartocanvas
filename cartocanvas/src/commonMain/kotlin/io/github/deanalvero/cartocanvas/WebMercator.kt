package io.github.deanalvero.cartocanvas

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

const val TILE_SIZE = 256.0
const val MAX_LATITUDE = 85.05112878
const val EARTH_CIRCUMFERENCE = 40075016.68557849

object WebMercator {
    fun project(coordinate: GeoCoordinate, zoom: Int): WorldPoint {
        val latitude = coordinate.latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE)
        val latitudeRadians = latitude * PI / 180.0
        val longitude = normalizeLongitude(coordinate.longitude)
        val worldSize = TILE_SIZE * 2.0.pow(zoom)
        val x = (longitude + 180.0) / 360.0 * worldSize
        val mercatorY = ln(tan(PI / 4.0 + latitudeRadians / 2.0))
        val y = (1.0 - mercatorY / PI) / 2.0 * worldSize
        return WorldPoint(x, y)
    }

    fun unproject(point: WorldPoint, zoom: Int): GeoCoordinate {
        val worldSize = TILE_SIZE * 2.0.pow(zoom)
        val x = ((point.x % worldSize) + worldSize) % worldSize
        val y = point.y.coerceIn(0.0, worldSize)
        val longitude = x / worldSize * 360.0 - 180.0
        val n = PI - 2.0 * PI * y / worldSize
        val latitude = atan((exp(n) - exp(-n)) / 2.0) * 180.0 / PI
        return GeoCoordinate(
            latitude = latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE),
            longitude = normalizeLongitude(longitude)
        )
    }

    fun tileAt(coordinate: GeoCoordinate, zoom: Int): TileCoordinate {
        require(zoom in 0..30)
        val point = project(coordinate, zoom)
        val count = 1 shl zoom
        return TileCoordinate(
            zoom = zoom,
            x = floor(point.x / TILE_SIZE).toInt().let { floorMod(it, count) },
            y = floor(point.y / TILE_SIZE).toInt().coerceIn(0, count - 1)
        )
    }
}

fun floorMod(value: Int, modulus: Int): Int {
    val remainder = value % modulus
    return if (remainder < 0) remainder + modulus else remainder
}

fun normalizeLongitude(value: Double): Double {
    var longitude = value
    while (longitude > 180.0) longitude -= 360.0
    while (longitude < -180.0) longitude += 360.0
    return longitude
}

fun normalizeDegrees(value: Double): Double {
    var result = value % 360.0
    if (result < 0.0) result += 360.0
    return result
}
