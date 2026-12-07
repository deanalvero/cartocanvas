package io.github.deanalvero.cartocanvas.demoapp.data

import io.github.deanalvero.cartocanvas.Shape3D
import io.github.deanalvero.cartocanvas.core.CameraPosition
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs

data class LegacySnapshot(
    val camera: CameraPosition,
    val shapes: List<Shape3D>,
)

object LegacySnapshotJson {
    private val json = Json { ignoreUnknownKeys = true }
    private val oldDefaultCenter = GeoCoordinate(30.3602697, -97.7423043)

    fun decode(raw: String): LegacySnapshot? = runCatching {
        val root = json.parseToJsonElement(raw).jsonObject
        LegacySnapshot(
            camera = root["camera"]?.jsonObject?.let(::camera) ?: CameraPosition(oldDefaultCenter, 16.5),
            shapes = root["shapes"]?.jsonArray?.map { shape(it.jsonObject) } ?: emptyList(),
        )
    }.getOrNull()

    private fun camera(o: JsonObject): CameraPosition {
        val c = o["center"]?.jsonObject
        return CameraPosition(
            center = if (c == null) oldDefaultCenter else GeoCoordinate(c.double("latitude"), c.double("longitude")),
            zoom = o.doubleOr("zoom", 16.5),
            bearing = o.doubleOr("bearing", 0.0),
            pitch = o.doubleOr("pitch", 0.0),
        )
    }

    private fun shape(o: JsonObject): Shape3D {
        val anchor = o["anchor"]!!.jsonObject
        return shapeOf(
            id = o["id"]!!.jsonPrimitive.content,
            type = o["type"]!!.jsonPrimitive.content,
            anchor = GeoCoordinate(anchor.double("latitude"), anchor.double("longitude")),
            widthMeters = o.doubleOr("widthMeters", 24.0),
            depthMeters = o.doubleOr("depthMeters", 20.0),
            heightMeters = o.doubleOr("heightMeters", 16.0),
            rotationDegrees = o.doubleOr("rotationDegrees", 0.0),
            colorHex = o["colorHex"]?.jsonPrimitive?.content ?: DEFAULT_SHAPE_COLOR_HEX,
            elevationMeters = o.doubleOr("elevationMeters", 0.0),
        )
    }

    private fun JsonObject.double(key: String): Double = this[key]!!.jsonPrimitive.double
    private fun JsonObject.doubleOr(key: String, default: Double): Double = this[key]?.jsonPrimitive?.double ?: default
}

internal fun LegacySnapshot.isUntouchedLegacyDefault(): Boolean {
    val previousDefaultCenters = listOf(
        GeoCoordinate(30.3602142, -97.7429507),
        DEFAULT_MAP_CENTER
    )
    val atKnownDefaultCenter = previousDefaultCenters.any { oldCenter ->
        abs(camera.center.latitude - oldCenter.latitude) < 1e-7 &&
            abs(camera.center.longitude - oldCenter.longitude) < 1e-7
    }
    return shapes.isEmpty() &&
        atKnownDefaultCenter &&
        abs(camera.zoom - 16.5) < 1e-7 &&
        abs(camera.bearing) < 1e-7 &&
        abs(camera.pitch) < 1e-7
}
