package io.github.deanalvero.cartocanvas.core

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.tan

public data class GeoCoordinate(val latitude: Double, val longitude: Double) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0) { "latitude out of range: $latitude" }
        require(longitude.isFinite()) { "longitude must be finite: $longitude" }
    }
}

public data class CameraPosition(
    val center: GeoCoordinate,
    val zoom: Double,
    val bearing: Double = 0.0,
    val pitch: Double = 0.0,
) {
    public companion object {
        public const val TOP_DOWN_PITCH: Double = 0.0
        public const val ISOMETRIC_BEARING: Double = 315.0
        public const val ISOMETRIC_PITCH: Double = 54.735610317245346
    }
}

public data class ScreenPoint(val x: Double, val y: Double)

public interface MapProjection {
    public val camera: CameraPosition
    public val widthPx: Double
    public val heightPx: Double

    public fun toScreen(point: GeoCoordinate, altitudeMeters: Double = 0.0): ScreenPoint

    public fun toGeo(point: ScreenPoint): GeoCoordinate

    public fun pixelsPerMeter(at: GeoCoordinate): Double
}

internal const val TILE_SIZE: Double = 256.0
internal const val MAX_LATITUDE: Double = 85.05112878
internal const val EARTH_RADIUS_METERS: Double = 6_378_137.0
internal const val EARTH_CIRCUMFERENCE_METERS: Double = 2.0 * PI * EARTH_RADIUS_METERS

public const val DEFAULT_OBLIQUE_LIFT: Double = 0.85
public const val MAX_CAMERA_PITCH_DEGREES: Double = 75.0

public class WebMercatorProjection(
    override val camera: CameraPosition,
    override val widthPx: Double,
    override val heightPx: Double,
    private val obliqueLift: Double = DEFAULT_OBLIQUE_LIFT,
) : MapProjection {

    private val worldSize = TILE_SIZE * 2.0.pow(camera.zoom)
    private val centerX = lonToWorldX(camera.center.longitude)
    private val centerY = latToWorldY(camera.center.latitude)
    private val cosB = cos(camera.bearing * PI / 180.0)
    private val sinB = sin(camera.bearing * PI / 180.0)
    private val pitchDegrees = camera.pitch.coerceIn(0.0, MAX_CAMERA_PITCH_DEGREES)
    private val pitchRadians = pitchDegrees * PI / 180.0
    private val cosPitch = cos(pitchRadians)
    private val sinPitch = sin(pitchRadians)

    override fun toScreen(point: GeoCoordinate, altitudeMeters: Double): ScreenPoint {
        var dx = lonToWorldX(point.longitude) - centerX
        if (dx > worldSize / 2.0) dx -= worldSize else if (dx < -worldSize / 2.0) dx += worldSize
        val dy = latToWorldY(point.latitude) - centerY
        val rx = dx * cosB + dy * sinB
        val ry = -dx * sinB + dy * cosB

        val heightExaggeration = obliqueLift / DEFAULT_OBLIQUE_LIFT
        val lift = altitudeMeters * pixelsPerMeter(point) * sinPitch * heightExaggeration
        return ScreenPoint(
            widthPx / 2.0 + rx,
            heightPx / 2.0 + ry * cosPitch - lift,
        )
    }

    override fun toGeo(point: ScreenPoint): GeoCoordinate {
        val sx = point.x - widthPx / 2.0
        val sy = (point.y - heightPx / 2.0) / cosPitch
        val dx = sx * cosB - sy * sinB
        val dy = sx * sinB + sy * cosB
        val worldX = centerX + dx
        val worldY = (centerY + dy).coerceIn(0.0, worldSize)
        val longitude = normalizeLongitude(worldX / worldSize * 360.0 - 180.0)
        val latitude = atan(sinh(PI - 2.0 * PI * worldY / worldSize)) * 180.0 / PI
        return GeoCoordinate(latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE), longitude)
    }

    override fun pixelsPerMeter(at: GeoCoordinate): Double {
        val cosLat = cos(at.latitude * PI / 180.0).coerceAtLeast(0.01)
        return worldSize / (EARTH_CIRCUMFERENCE_METERS * cosLat)
    }

    private fun lonToWorldX(longitude: Double): Double = lonToWorldX(longitude, worldSize)

    private fun latToWorldY(latitude: Double): Double = latToWorldY(latitude, worldSize)
}

internal fun lonToWorldX(longitude: Double, worldSize: Double): Double =
    (normalizeLongitude(longitude) + 180.0) / 360.0 * worldSize

internal fun latToWorldY(latitude: Double, worldSize: Double): Double {
    val radians = latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE) * PI / 180.0
    val mercator = ln(tan(PI / 4.0 + radians / 2.0))
    return (1.0 - mercator / PI) / 2.0 * worldSize
}

internal fun normalizeLongitude(value: Double): Double {
    val shifted = value + 180.0
    return shifted - floor(shifted / 360.0) * 360.0 - 180.0
}
