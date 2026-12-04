package io.github.deanalvero.cartocanvas

import kotlinx.serialization.Serializable

@Serializable
data class GeoCoordinate(
    val latitude: Double,
    val longitude: Double
)

@Serializable
data class WorldPoint(
    val x: Double,
    val y: Double
)

@Serializable
data class TileCoordinate(
    val zoom: Int,
    val x: Int,
    val y: Int
)

@Serializable
enum class ShapeType { CUBE, CYLINDER, PYRAMID }

@Serializable
data class GeoShape3D(
    val id: String,
    val type: ShapeType,
    val anchor: GeoCoordinate,
    val widthMeters: Double = 24.0,
    val depthMeters: Double = 20.0,
    val heightMeters: Double = 16.0,
    val rotationDegrees: Double = 0.0,
    val colorHex: String = "#2563EB"
)

val DEFAULT_MAP_CENTER = GeoCoordinate(
    latitude = 30.3602142,
    longitude = -97.7429507
)

@Serializable
data class MapCameraState(
    val center: GeoCoordinate = DEFAULT_MAP_CENTER,
    val zoom: Double = 16.5
)

@Serializable
enum class MapTool {
    NAVIGATE, ADD_CUBE, ADD_CYLINDER, ADD_PYRAMID
}

@Serializable
data class EditorSnapshot(
    val camera: MapCameraState = MapCameraState(),
    val shapes: List<GeoShape3D> = emptyList(),
    val selectedId: String? = null,
    val tool: MapTool = MapTool.NAVIGATE
)
